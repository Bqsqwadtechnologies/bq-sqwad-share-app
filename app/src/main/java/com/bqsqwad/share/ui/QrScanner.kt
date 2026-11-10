package com.bqsqwad.share.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Process-wide analyzer resources: CameraX may finish dispatching frames after a scanner screen is disposed. */
private object QrScannerResources {
    val analyzerExecutor: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "bq-qr-analyzer").apply { isDaemon = true }
        }
    }
    val scanner: BarcodeScanner by lazy {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build(),
        )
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
    val currentExpectedCode by rememberUpdatedState(expectedCode)
    val currentScanCallback by rememberUpdatedState(onCodeScanned)
    var torchEnabled by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        error = if (granted) null else "Camera permission was not granted. Allow it in Android settings to scan QR codes."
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
            if (error != null) {
                Button(onClick = { MediaPermissions.openAppSettings(context) }) { Text("Settings") }
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        }
        return
    }

    val executor = QrScannerResources.analyzerExecutor
    val scanner: BarcodeScanner = QrScannerResources.scanner
    val active = remember { AtomicBoolean(true) }
    val completed = remember { AtomicBoolean(false) }
    val processing = remember { AtomicBoolean(false) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageAnalysis by remember { mutableStateOf<ImageAnalysis?>(null) }
    var cameraAttempt by remember { mutableStateOf(0) }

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
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                imageAnalysis = analysis
                                analysis.setAnalyzer(executor) { proxy ->
                                    // CameraX may dispatch a queued frame after navigation. Check
                                    // the route and reserve the analyzer before reading proxy.image.
                                    val frameClosed = AtomicBoolean(false)
                                    fun closeFrame() {
                                        if (frameClosed.compareAndSet(false, true)) {
                                            runCatching { proxy.close() }
                                        }
                                    }

                                    if (!active.get() || completed.get() ||
                                        !processing.compareAndSet(false, true)
                                    ) {
                                        closeFrame()
                                    } else {
                                        try {
                                            if (!active.get() || completed.get()) {
                                                processing.set(false)
                                                closeFrame()
                                            } else {
                                                val mediaImage = proxy.image
                                                if (mediaImage == null) {
                                                    processing.set(false)
                                                    closeFrame()
                                                } else {
                                                    val rotation = proxy.imageInfo.rotationDegrees
                                                    val input = InputImage.fromMediaImage(mediaImage, rotation)
                                                    scanner.process(input)
                                                        .addOnSuccessListener(ContextCompat.getMainExecutor(viewContext)) { barcodes ->
                                                            if (!active.get() || completed.get()) return@addOnSuccessListener
                                                            val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                                                ?: return@addOnSuccessListener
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
                                                                is PairingPayload.ParseResult.Invalid -> {
                                                                    error = parsed.reason
                                                                }
                                                            }
                                                        }
                                                        .addOnFailureListener(ContextCompat.getMainExecutor(viewContext)) { failure ->
                                                            if (active.get()) error = failure.localizedMessage ?: "Unable to read QR code."
                                                        }
                                                        .addOnCompleteListener {
                                                            processing.set(false)
                                                            closeFrame()
                                                        }
                                                }
                                            }
                                        } catch (failure: Exception) {
                                            processing.set(false)
                                            closeFrame()
                                            ContextCompat.getMainExecutor(viewContext).execute {
                                                if (active.get()) {
                                                    error = failure.localizedMessage ?: "Unable to process camera frame."
                                                }
                                            }
                                        }
                                    }
                                }
                                // The AndroidView can be disposed while CameraX is still resolving
                                // its provider. Never bind a camera after leaving the scanner route.
                                if (!active.get() || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                    analysis.clearAnalyzer()
                                    return@addListener
                                }
                                provider.unbindAll()
                                val boundCamera = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                                if (!active.get() || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                    runCatching { provider.unbind(preview, analysis) }
                                    return@addListener
                                }
                                camera = boundCamera
                                torchAvailable = boundCamera.cameraInfo.hasFlashUnit()
                                if (torchEnabled && torchAvailable) boundCamera.cameraControl.enableTorch(true)
                            } catch (failure: Exception) {
                                if (active.get()) error = failure.localizedMessage ?: "Unable to start the camera. Tap retry."
                            }
                            }, ContextCompat.getMainExecutor(viewContext))
                        } catch (failure: Exception) {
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
        }
    }
}
