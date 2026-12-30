
package com.bqsqwad.share.ui

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.provider.Settings
import com.bqsqwad.share.common.ConnectivityAdvisor
import com.bqsqwad.share.common.ConnectivitySnapshot
import com.bqsqwad.share.common.ConnectionRole
import com.bqsqwad.share.common.SettingsAction
import android.content.Intent
import android.content.ComponentName
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.fragment.app.FragmentActivity
import com.bqsqwad.share.vault.PrivateVaultScreen
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bqsqwad.share.BuildConfig
import com.bqsqwad.share.R
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.data.TransferEntity
import com.bqsqwad.share.ads.AdManager
import com.bqsqwad.share.ads.BannerSlot
import com.bqsqwad.share.ads.NativeSlot
import com.bqsqwad.share.ads.AdUnits
import com.bqsqwad.share.media.SharePlaybackService
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.bqsqwad.share.data.UserSettings
import com.bqsqwad.share.design.ShareTheme
import com.bqsqwad.share.design.QR_SIZE
import com.bqsqwad.share.design.ActionTile
import com.bqsqwad.share.design.GradientHero
import com.bqsqwad.share.design.SectionTitle
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.delay

@Composable
internal fun GlobalMusicBar() {
    val context = LocalContext.current
    var player by remember { mutableStateOf<MediaController?>(null) }
    var playing by remember { mutableStateOf(false) }
    var canPrevious by remember { mutableStateOf(false) }
    var canNext by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf<String?>(null) }
    val future = remember(context) {
        val token = SessionToken(context, ComponentName(context, SharePlaybackService::class.java))
        MediaController.Builder(context, token).buildAsync()
    }
    DisposableEffect(future) {
        future.addListener({ player = runCatching { future.get() }.getOrNull() }, MoreExecutors.directExecutor())
        onDispose { player = null; MediaController.releaseFuture(future) }
    }
    DisposableEffect(player) {
        val active = player ?: return@DisposableEffect onDispose { }
        fun refresh() {
            playing = active.isPlaying
            canPrevious = active.hasPreviousMediaItem()
            canNext = active.hasNextMediaItem()
            title = active.currentMediaItem?.mediaMetadata?.title?.toString()
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { refresh() }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) { refresh() }
            override fun onPlaybackStateChanged(playbackState: Int) { refresh() }
        }
        active.addListener(listener)
        refresh()
        onDispose { active.removeListener(listener) }
    }
    val active = player
    if (active != null && !title.isNullOrBlank()) {
        Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(Icons.Filled.MusicNote, contentDescription = "Music", modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("Now playing", style = MaterialTheme.typography.labelSmall)
                    Text(title ?: "", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                }
                OutlinedButton(
                    enabled = canPrevious,
                    onClick = { active.seekToPreviousMediaItem() },
                ) { Text("Prev") }
                Button(onClick = { if (playing) active.pause() else active.play() }) {
                    Text(if (playing) "Pause" else "Play")
                }
                OutlinedButton(
                    enabled = canNext,
                    onClick = { active.seekToNextMediaItem() },
                ) { Text("Next") }
                TextButton(onClick = {
                    active.stop()
                    active.clearMediaItems()
                    title = null
                    playing = false
                    canPrevious = false
                    canNext = false
                }) { Text("Stop") }
            }
        }
    }
}
internal fun nearbyPermissionGranted(context: Context): Boolean = runCatching {
    val permission = if (android.os.Build.VERSION.SDK_INT >= 33) {
        android.Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        android.Manifest.permission.ACCESS_FINE_LOCATION
    }
    context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}.getOrDefault(false)

internal fun wifiEnabled(context: Context): Boolean = runCatching {
    (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
}.getOrDefault(false)

internal fun locationServicesEnabled(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    if (android.os.Build.VERSION.SDK_INT >= 28) manager.isLocationEnabled
    else manager.isProviderEnabled(LocationManager.GPS_PROVIDER) || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
}.getOrDefault(false)

@Composable
internal fun TransferItemIcon(item: TransferEntity) {
    val context = LocalContext.current
    var appIcon by remember(item.id, item.localPath) {
        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    LaunchedEffect(item.id, item.localPath, item.mime) {
        appIcon = withContext(Dispatchers.IO) { loadTransferAppIcon(context, item) }
    }
    Box(
        Modifier.size(46.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (appIcon != null) {
            Image(appIcon!!, contentDescription = "${item.displayName} app icon", modifier = Modifier.size(38.dp))
        } else {
            val icon = when {
                item.mime == "application/vnd.android.package-archive" ||
                    item.displayName.endsWith(".apk", true) || item.displayName.endsWith(".apks", true) -> Icons.Filled.Android
                item.mime.startsWith("image/") -> Icons.Filled.PhotoLibrary
                item.mime.startsWith("video/") -> Icons.Filled.VideoLibrary
                item.mime.startsWith("audio/") -> Icons.Filled.MusicNote
                else -> Icons.Filled.FolderOpen
            }
            Icon(icon, contentDescription = "${item.displayName} file type", modifier = Modifier.size(27.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

internal fun loadTransferAppIcon(context: Context, item: TransferEntity): androidx.compose.ui.graphics.ImageBitmap? {
    val source = item.localPath?.let(::File)?.takeIf { it.isFile && it.canRead() } ?: return null
    val apk = if (source.extension.equals("apks", true)) {
        runCatching {
            ZipFile(source).use { zip ->
                val entry = zip.getEntry("base.apk")
                    ?: zip.entries().asSequence().firstOrNull { !it.isDirectory && it.name.endsWith(".apk", true) }
                if (entry == null) null else {
                    val extracted = File(context.cacheDir, "transfer-icon-${item.id}.apk")
                    zip.getInputStream(entry).use { input -> extracted.outputStream().use(input::copyTo) }
                    extracted
                }
            }
        }.getOrNull() ?: return null
    } else if (source.extension.equals("apk", true)) source else return null

    return try {
        val archiveInfo = context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0) ?: return null
        val applicationInfo = archiveInfo.applicationInfo ?: return null
        applicationInfo.sourceDir = apk.absolutePath
        applicationInfo.publicSourceDir = apk.absolutePath
        context.packageManager.getApplicationIcon(applicationInfo).toBitmap().asImageBitmap()
    } catch (_: Exception) {
        null
    } finally {
        if (apk != source) runCatching { apk.delete() }
    }
}

internal fun installReceivedAppBundle(context: Context, archive: File) {
    if (android.os.Build.VERSION.SDK_INT >= 26 &&
        !context.packageManager.canRequestPackageInstalls()
    ) {
        Toast.makeText(
            context,
            "Allow BQ Sqwad Share to install apps, then tap Install again.",
            Toast.LENGTH_LONG,
        ).show()
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return
    }

    var session: android.content.pm.PackageInstaller.Session? = null
    try {
        require(archive.isFile && archive.canRead()) { "The received app bundle is unavailable." }
        val installer = context.packageManager.packageInstaller
        val sessionId = installer.createSession(
            android.content.pm.PackageInstaller.SessionParams(
                android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL,
            ),
        )
        session = installer.openSession(sessionId)
        var apkCount = 0
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                    val originalName = entry.name.substringAfterLast('/').ifBlank { "split-$apkCount.apk" }
                    val installName = if (apkCount == 0) "base.apk" else originalName
                    session.openWrite(installName, 0L, -1L).use { output ->
                        zip.copyTo(output)
                        session.fsync(output)
                    }
                    apkCount++
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        require(apkCount > 0) { "No APK files were found in this app bundle." }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, com.bqsqwad.share.MainActivity::class.java)
        val pendingFlags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or
            (if (android.os.Build.VERSION.SDK_INT >= 31) android.app.PendingIntent.FLAG_MUTABLE else 0)
        val callback = android.app.PendingIntent.getActivity(context, sessionId, launchIntent, pendingFlags)
        session.commit(callback.intentSender)
        Toast.makeText(context, "App installation started. Follow the Android installer prompts.", Toast.LENGTH_LONG).show()
    } catch (failure: Exception) {
        runCatching { session?.abandon() }
        Toast.makeText(
            context,
            failure.message ?: "Could not install this received app bundle.",
            Toast.LENGTH_LONG,
        ).show()
    } finally {
        runCatching { session?.close() }
    }
}

internal fun clearCacheSafely(directory: File) {
    directory.listFiles()?.forEach { child ->
        runCatching {
            if (child.isDirectory) {
                clearCacheSafely(child)
                if (child.listFiles()?.isEmpty() == true) child.delete()
            } else if (!child.name.startsWith("outgoing-")) {
                child.delete()
            }
        }
    }
}

@Composable
internal fun Cleaner(vm: ShareViewModel) {
    val context = LocalContext.current
    val history by vm.history.collectAsState()
    val dupes = history.groupBy { it.displayName }.filter { it.value.size > 1 }
    val cacheRoots = remember(context) { listOfNotNull(context.cacheDir, context.externalCacheDir).distinctBy { it.absolutePath } }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var cleaning by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var cleanedBytes by remember { mutableStateOf<Long?>(null) }
    var storedFiles by remember { mutableStateOf(emptyList<File>()) }
    val scope = rememberCoroutineScope()

    suspend fun scanCache(): Long = withContext(Dispatchers.IO) {
        cacheRoots.sumOf { root ->
            runCatching {
                if (!root.exists()) 0L
                else root.walkTopDown().filter { it.isFile && !it.name.startsWith("outgoing-") }.sumOf { file -> file.length() }
            }.getOrDefault(0L)
        }
    }

    suspend fun scanStoredFiles(): List<File> = withContext(Dispatchers.IO) {
        val root = context.getExternalFilesDir(null)
        if (root == null || !root.exists()) emptyList()
        else root.walkTopDown().filter { it.isFile && it.canRead() }.toList()
    }

    LaunchedEffect(cacheRoots) {
        scanning = true
        cacheBytes = scanCache()
        storedFiles = scanStoredFiles()
        scanning = false
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Deep Clean", style = MaterialTheme.typography.headlineSmall)
        Text("Scan temporary files created by BQ Sqwad Share and safely clear its app cache.")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("App cache", style = MaterialTheme.typography.titleMedium)
                Text(
                    cacheBytes?.let { MediaRepository.formatBytes(it) } ?: if (scanning) "Scanning…" else "Not scanned",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text("Only temporary cache belonging to this app is included. Photos, videos, downloads, received files, app data and other apps are never deleted.")
                if (scanning || cleaning) LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !scanning && !cleaning,
                        onClick = {
                            scope.launch {
                                scanning = true
                                cacheBytes = scanCache()
                                storedFiles = scanStoredFiles()
                                scanning = false
                            }
                        },
                    ) { Text("Scan again") }
                    Button(
                        enabled = (cacheBytes ?: 0L) > 0L && !scanning && !cleaning,
                        onClick = { showConfirm = true },
                    ) { Text("Clean cache") }
                }
                cleanedBytes?.let {
                    Text("Cleaned ${MediaRepository.formatBytes(it)} of temporary cache.")
                }
            }
        }
        Text("Storage review", style = MaterialTheme.typography.titleMedium)
        Text("Large transfers and repeated names are shown as review suggestions only. Nothing in your personal storage is removed automatically.")
        history.filter { it.bytes > 50_000_000 }.take(20).forEach { item ->
            Text("• ${item.displayName} · ${MediaRepository.formatBytes(item.bytes)}")
        }
        dupes.entries.take(20).forEach { (name, rows) ->
            Text("• $name appears ${rows.size} times in transfer history")
        }
        Text("Largest files stored by this app", style = MaterialTheme.typography.titleMedium)
        if (storedFiles.isEmpty()) {
            Text("No app-stored files found.")
        } else {
            storedFiles.sortedByDescending { it.length() }.take(10).forEach { file ->
                Text("• ${file.name} · ${MediaRepository.formatBytes(file.length())}")
            }
        }
        Text("These are review-only details. Deep Clean does not remove received files, archives or extracted content.")
        if (history.isEmpty()) Text("No transfer history to review.")
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Clear temporary cache?") },
            text = { Text("This removes only files inside this app's cache folders. It does not delete received files, photos, videos, downloads, personal documents, or data belonging to other apps.") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    scope.launch {
                        cleaning = true
                        val before = cacheBytes ?: scanCache()
                        withContext(Dispatchers.IO) {
                            cacheRoots.forEach { root ->
                                runCatching { clearCacheSafely(root) }
                            }
                        }
                        val after = scanCache()
                        cleanedBytes = (before - after).coerceAtLeast(0L)
                        cacheBytes = after
                        cleaning = false
                    }
                }) { Text("Clear app cache") }
            },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("Cancel") } },
        )
    }
}
@Composable
internal fun Debug(ads: AdManager) {
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    Column(Modifier.padding(16.dp)) {
        Text(stringResource(R.string.debug_ads), style = MaterialTheme.typography.titleLarge)
        Text("consent=${ads.consentResolved} canRequest=${adsAllowed}")
        Text("Production placements: responsive side-rail ads on wide browsing pages and bottom banners on compact screens; native placements for Apps, History, Photos, Videos, Music, Files, Favorites and Team Sharing. Home uses its banner placement only.")
        Text("Rewarded ad ready=${ads.rewardedLoaded}. App-open and both transfer-completion interstitial formats are preloaded when consent permits.")
        BannerSlot(adsAllowed, AdUnits.HOME_BANNER)
    }
}

internal fun qrBitmap(text: String): Bitmap {
    val hints = mapOf(
        com.google.zxing.EncodeHintType.MARGIN to 1,
        com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M,
    )
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 640, 640, hints)
    val width = matrix.width
    val height = matrix.height
    val pixels = IntArray(width * height) { index ->
        if (matrix.get(index % width, index / width)) AndroidColor.BLACK else AndroidColor.WHITE
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

