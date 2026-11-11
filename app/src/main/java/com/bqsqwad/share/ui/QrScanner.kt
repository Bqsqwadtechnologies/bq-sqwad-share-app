package com.bqsqwad.share.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionFilter
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bqsqwad.share.common.PairingPayload
import com.bqsqwad.share.design.QR_SIZE
import com.bqsqwad.share.design.ScanFrame
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val qrResolutionFilter = ResolutionFilter { supportedSizes, _ ->
    val capped = supportedSizes.filter { it.width <= 1280 && it.height <= 720 }
    (capped.ifEmpty { supportedSizes.sortedBy { it.width.toLong() * it.height }.take(1) })
        .sortedBy { kotlin.math.abs(it.width * it.height - 1280 * 720) }
        .toMutableList()
}

private fun startGoogleScanner(
    context: Context,
    onRaw: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    runCatching {
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { barcode ->
                barcode.rawValue?.let(onRaw) ?: onError("Empty QR code.")
            }
            .addOnFailureListener { failure ->
                onError(failure.localizedMessage ?: "Google scanner is unavailable on this phone.")
            }
    }.onFailure { failure ->
        onError(failure.localizedMessage ?: "Google scanner could not be started.")
    }
}

/** Process-wide analyzer resources: CameraX may finish dispatching frames after a scanner screen is disposed. */
private object QrScannerResources {
    val analyzerExecutor: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "bq-qr-analyzer").apply { isDaemon = true }
        }
    }
}

@Composable
fun QrScanner(expectedCode: String = "", onCodeScanned: (String) -> String?) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var error by remember { mutableStateOf<String?>(null) }
    var modelReady by remember { mutableStateOf(false) }
    var modelChecking by remember { mutableStateOf(true) }
    var modelDownloading by remember { mutableStateOf(false) }
    var modelDownloaded by remember { mutableStateOf(false) }
    var modelDownloadError by remember { mutableStateOf<String?>(null) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalDownloadBytes by remember { mutableLongStateOf(0L) }
    var barcodeScanner by remember { mutableStateOf<BarcodeScanner?>(null) }
    val currentExpectedCode by rememberUpdatedState(expectedCode)
    val currentScanCallback by rememberUpdatedState(onCodeScanned)
    val completed = remember { AtomicBoolean(false) }
    val handleRaw: (String) -> Unit = { raw ->
        when (val parsed = PairingPayload.parse(raw)) {
            is PairingPayload.ParseResult.Ok -> {
                val code = parsed.payload.code
                if (currentExpectedCode.isNotBlank() && currentExpectedCode != code) {
                    error = "Connection code does not match this QR. Check the code and scan again."
                } else if (completed.compareAndSet(false, true)) {
                    val failure = runCatching { currentScanCallback(raw) }
                        .getOrElse { it.localizedMessage ?: "Could not start the connection. Please scan again." }
                    if (failure != null) {
                        completed.set(false)
                        error = failure
                    } else {
                        error = null
                    }
                }
            }
            PairingPayload.ParseResult.Expired -> {
                error = "This connection QR code has expired. Refresh it on the other phone."
            }
            is PairingPayload.ParseResult.Invalid -> error = parsed.reason
        }
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        error = if (granted) null else "Camera permission was not granted. Allow it in Android settings to scan QR codes."
    }

    fun hasValidatedInternet(): Boolean = runCatching {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return@runCatching false
        val capabilities = manager.getNetworkCapabilities(network) ?: return@runCatching false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)

    fun prepareScannerModel() {
        modelChecking = true
        modelDownloadError = null
        val moduleClient = ModuleInstall.getClient(context)
        val modelApi = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
        moduleClient.areModulesAvailable(modelApi)
            .addOnSuccessListener(ContextCompat.getMainExecutor(context)) { availability ->
                if (availability.areModulesAvailable()) {
                    barcodeScanner = modelApi
                    modelReady = true
                    modelDownloading = false
                    modelChecking = false
                } else if (!hasValidatedInternet()) {
                    modelChecking = false
                    modelDownloading = false
                    modelDownloadError = "Connect to the internet to download the QR scanning component. Please switch on mobile data or Wi-Fi, then tap Try again."
                } else {
                    modelDownloading = true
                    downloadedBytes = 0L
                    totalDownloadBytes = 0L
                    val listener = object : InstallStatusListener {
                        override fun onInstallStatusUpdated(update: ModuleInstallStatusUpdate) {
                            update.progressInfo?.let { progress ->
                                downloadedBytes = progress.bytesDownloaded
                                totalDownloadBytes = progress.totalBytesToDownload
                            }
                            when (update.installState) {
                                ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> {
                                    moduleClient.unregisterListener(this)
                                    modelDownloading = false
                                    modelChecking = false
                                    modelDownloaded = true
                                    barcodeScanner = modelApi
                                    modelReady = true
                                }
                                ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                                ModuleInstallStatusUpdate.InstallState.STATE_CANCELED -> {
                                    moduleClient.unregisterListener(this)
                                    modelDownloading = false
                                    modelChecking = false
                                    modelDownloadError = if (!hasValidatedInternet()) {
                                        "Your internet connection is unavailable. Switch on mobile data or Wi-Fi and try again."
                                    } else {
                                        "The QR scanning component could not be downloaded. Check your connection and try again."
                                    }
                                }
                            }
                        }
                    }
                    val request = ModuleInstallRequest.newBuilder()
                        .addApi(modelApi)
                        .setListener(listener)
                        .build()
                    moduleClient.installModules(request)
                        .addOnSuccessListener(ContextCompat.getMainExecutor(context)) { response ->
                            if (response.areModulesAlreadyInstalled()) {
                                moduleClient.unregisterListener(listener)
                                modelDownloading = false
                                modelChecking = false
                                barcodeScanner = modelApi
                                modelReady = true
                            }
                        }
                        .addOnFailureListener(ContextCompat.getMainExecutor(context)) { failure ->
                            moduleClient.unregisterListener(listener)
                            modelDownloading = false
                            modelChecking = false
                            modelDownloadError = if (!hasValidatedInternet()) {
                                "Your internet connection is unavailable. Switch on mobile data or Wi-Fi and try again."
                            } else {
                                failure.localizedMessage ?: "The QR scanning component could not be downloaded. Please try again."
                            }
                        }
                }
            }
            .addOnFailureListener(ContextCompat.getMainExecutor(context)) { failure ->
                modelChecking = false
                modelDownloadError = if (!hasValidatedInternet()) {
                    "Connect to the internet to download the QR scanning component. Please switch on mobile data or Wi-Fi, then tap Try again."
                } else {
                    failure.localizedMessage ?: "Could not check QR scanner availability. Please try again."
                }
            }
    }

    LaunchedEffect(Unit) { prepareScannerModel() }

    if (!modelReady) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("BQ SQWAD TECHNOLOGIES", style = MaterialTheme.typography.labelLarge)
            when {
                modelChecking -> Unit
                modelDownloading -> {
                    Text("Downloading the QR scanning component")
                    if (totalDownloadBytes > 0L) {
                        val progress = (downloadedBytes.toFloat() / totalDownloadBytes.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            "${(progress * 100).toInt()}%  •  ${formatDownloadSize(downloadedBytes)} of ${formatDownloadSize(totalDownloadBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("${formatDownloadSize(downloadedBytes)} downloaded")
                    }
                    Text("Please keep your internet connection on until the download finishes.")
                }
                else -> {
                    Text(modelDownloadError ?: "The QR scanning component needs to be downloaded once.")
                    Button(onClick = { prepareScannerModel() }) { Text("Try again") }
                }
            }
        }
        return
    }

    if (modelDownloaded) {
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(2200L)
            modelDownloaded = false
        }
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("BQ SQWAD TECHNOLOGIES", style = MaterialTheme.typography.labelLarge)
            Text("Download successful! You can now switch off your data and enjoy BQ Sqwad Share offline.")
        }
        return
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted) error = null
            }
            if (event == Lifecycle.Event.ON_PAUSE) {
                runCatching { camera?.cameraControl?.enableTorch(false) }
                torchEnabled = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Camera permission is required to scan a BQ Sqwad Share QR code.")
            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            Button(onClick = { startGoogleScanner(context, handleRaw) { error = it } }) {
                Text("Scan with Google scanner")
            }
            if (error != null) {
                Button(onClick = { MediaPermissions.openAppSettings(context) }) { Text("Settings") }
            }
        }
        return
    }

    val executor = QrScannerResources.analyzerExecutor
    // Some devices/ML Kit runtime combinations throw during client construction.
    // Keep that failure inside the scanner screen and offer the independent Play-services scanner.
    val scanner = barcodeScanner
    if (scanner == null) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("BQ SQWAD TECHNOLOGIES")
            Text("Preparing the QR scanner. Please wait.")
            Button(onClick = { prepareScannerModel() }) { Text("Retry") }
        }
        return
    }
    val active = remember { AtomicBoolean(true) }
    val processing = remember { AtomicBoolean(false) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageAnalysis by remember { mutableStateOf<ImageAnalysis?>(null) }
    var cameraAttempt by remember { mutableStateOf(0) }
    var cameraStartFailures by remember { mutableStateOf(0) }

    DisposableEffect(lifecycleOwner, scanner, executor) {
        active.set(true)
        onDispose {
            active.set(false)
            runCatching { camera?.cameraControl?.enableTorch(false) }
            // Stop CameraX from scheduling frames before releasing its use cases.
            // The executor and ML Kit scanner are process-wide and intentionally remain alive:
            // a queued CameraX frame must never target a shut-down executor or closed scanner.
            runCatching { imageAnalysis?.clearAnalyzer() }
            runCatching { cameraProvider?.unbindAll() }
            imageAnalysis = null
            camera = null
            cameraProvider = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        key(cameraAttempt) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    PreviewView(viewContext).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        try {
                            val providerFuture = ProcessCameraProvider.getInstance(viewContext.applicationContext)
                            providerFuture.addListener({
                            if (!active.get()) return@addListener
                            try {
                                val provider = providerFuture.get()
                                if (!active.get()) return@addListener
                                cameraProvider = provider
                                val preview = Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) }
                                val analysis = ImageAnalysis.Builder()
                                    .setResolutionSelector(
                                        ResolutionSelector.Builder()
                                            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                                            .setResolutionFilter(qrResolutionFilter)
                                            .build(),
                                    )
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                imageAnalysis = analysis
                                analysis.setAnalyzer(executor) { proxy ->
                                    val mediaImage = proxy.image
                                    if (mediaImage == null || !active.get() || completed.get() ||
                                        !processing.compareAndSet(false, true)
                                    ) {
                                        proxy.close()
                                    } else {
                                        val frameClosed = AtomicBoolean(false)
                                        fun closeFrame() {
                                            if (frameClosed.compareAndSet(false, true)) runCatching { proxy.close() }
                                        }
                                        try {
                                            val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                                            runCatching { scanner.process(input) }
                                                .onFailure { failure ->
                                                    processing.set(false)
                                                    closeFrame()
                                                    ContextCompat.getMainExecutor(viewContext).execute {
                                                        if (active.get()) error = failure.localizedMessage ?: "Unable to start QR recognition. Tap retry."
                                                    }
                                                }
                                                .getOrNull()
                                                ?.addOnSuccessListener(ContextCompat.getMainExecutor(viewContext)) { barcodes ->
                                                    if (!active.get() || completed.get()) return@addOnSuccessListener
                                                    val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                                         ?: return@addOnSuccessListener
                                                    handleRaw(raw)
                                                }
                                                .addOnFailureListener(ContextCompat.getMainExecutor(viewContext)) { failure ->
                                                    if (active.get()) error = failure.localizedMessage ?: "Unable to read QR code."
                                                }
                                                .addOnCompleteListener {
                                                    processing.set(false)
                                                    closeFrame()
                                                }
                                        } catch (failure: Exception) {
                                            processing.set(false)
                                            closeFrame()
                                            ContextCompat.getMainExecutor(viewContext).execute {
                                                if (active.get()) error = failure.localizedMessage ?: "Unable to process camera frame."
                                            }
                                        }
                                    }
                                }
                                runCatching { provider.unbindAll() }
                                val boundCamera = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                                camera = boundCamera
                                cameraStartFailures = 0
                                torchAvailable = boundCamera.cameraInfo.hasFlashUnit()
                                if (torchEnabled && torchAvailable) boundCamera.cameraControl.enableTorch(true)
                            } catch (failure: Throwable) {
                                if (failure is kotlinx.coroutines.CancellationException || failure is OutOfMemoryError) throw failure
                                cameraStartFailures += 1
                                if (active.get()) error = failure.localizedMessage ?: "Unable to start the camera. Tap retry."
                            }
                            }, ContextCompat.getMainExecutor(viewContext))
                        } catch (failure: Throwable) {
                            if (failure is kotlinx.coroutines.CancellationException || failure is OutOfMemoryError) throw failure
                            cameraStartFailures += 1
                            if (active.get()) error = failure.localizedMessage ?: "Camera is unavailable. Check camera permission and retry."
                        }
                    }
                },
            )
        }
        ScanFrame(Modifier.align(Alignment.Center).size(QR_SIZE))
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 20.dp)
                .background(androidx.compose.ui.graphics.Color(0xFF1565C0), androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                enabled = torchAvailable,
                onClick = {
                    val next = !torchEnabled
                    runCatching { camera?.cameraControl?.enableTorch(next) }
                        .onSuccess { torchEnabled = next }
                        .onFailure { error = "Torch could not be enabled on this camera." }
                },
            ) {
                Icon(
                    if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = if (torchEnabled) "Turn torch off" else "Turn torch on",
                    tint = androidx.compose.ui.graphics.Color.White,
                )
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Align the QR code inside the frame", color = MaterialTheme.colorScheme.onSurface)
            Text("The receive-page code checks the QR. The QR itself securely carries the pairing key.", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (error != null) {
                Button(onClick = {
                    runCatching { imageAnalysis?.clearAnalyzer() }
                    runCatching { cameraProvider?.unbindAll() }
                    imageAnalysis = null
                    camera = null
                    cameraProvider = null
                    error = null
                    completed.set(false)
                    processing.set(false)
                    cameraAttempt += 1
                }) { Text("Retry") }
            }
            if (error != null || cameraStartFailures >= 2) {
                Button(onClick = { startGoogleScanner(context, handleRaw) { error = it } }) {
                    Text("Scan with Google scanner")
                }
            }
        }
    }
}


private fun formatDownloadSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
    return String.format(java.util.Locale.US, "%.2f MB", kb / 1024.0)
}
