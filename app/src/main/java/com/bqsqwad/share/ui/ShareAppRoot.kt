
package com.bqsqwad.share.ui

import android.app.Activity
import android.content.Context
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.content.Intent
import android.content.ComponentName
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.delay

private const val TERMS = "https://bqsqwadtechnologies.github.io/bq-sqwad-share-app/terms.html"
private const val PRIVACY = "https://bqsqwadtechnologies.github.io/bq-sqwad-share-app/privacy.html"

@Composable
fun ShareAppRoot(activity: Activity, vm: ShareViewModel, settings: UserSettings?, ads: AdManager) {
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    val adHistory by vm.history.collectAsState()
    val incomingTransfers by vm.incomingTransferCount.collectAsState()
    var historyAdTrackingReady by remember { mutableStateOf(false) }
    val previousAdTransferStates = remember { mutableMapOf<Long, String>() }
    LaunchedEffect(adHistory, adsAllowed, settings?.adFreeUntil) {
        if (!historyAdTrackingReady) {
            adHistory.forEach { previousAdTransferStates[it.id] = it.status }
            historyAdTrackingReady = true
        } else if (adsAllowed && (settings?.adFreeUntil ?: 0L) <= System.currentTimeMillis()) {
            adHistory.forEach { item ->
                val previous = previousAdTransferStates[item.id]
                if (item.status == "DONE" && previous != "DONE" &&
                    incomingTransfers == 0 &&
                    adHistory.none { it.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE") } &&
                    (previous != null || item.createdAt >= System.currentTimeMillis() - 120_000L)
                ) {
                    ads.showTransferComplete(activity, item.displayName.startsWith("outgoing-folder-", ignoreCase = true))
                }
                previousAdTransferStates[item.id] = item.status
            }
        }
    }
    LaunchedEffect(settings?.ageConfirmed) {
        if (settings?.ageConfirmed == true) ads.startConsent(activity) {}
    }
    val dark = settings?.themeMode == "dark"
    val systemHaptics = LocalHapticFeedback.current
    val appHaptics = remember(settings?.haptics, systemHaptics) {
        if (settings?.haptics != false) systemHaptics
        else object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
        }
    }
    ShareTheme(dark = dark, accent = settings?.accent ?: "royal") {
        CompositionLocalProvider(LocalHapticFeedback provides appHaptics) {
        if (settings == null) {
            Column(Modifier.fillMaxSize().padding(24.dp)) { Text(stringResource(R.string.app_name)) }
        } else if (!settings.ageConfirmed) {
            AgeGate { vm.confirmAge() }
        } else {
            val nav = rememberNavController()
            val adFree = settings.adFreeUntil > System.currentTimeMillis()
            val backStackEntry by nav.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val hasActiveTransfers = incomingTransfers > 0 || adHistory.any {
                it.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE")
            }
            LaunchedEffect(currentRoute, adsAllowed, adFree, hasActiveTransfers) {
                ads.setAppOpenAllowed(currentRoute == "home" && adsAllowed && !adFree && !hasActiveTransfers)
            }
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()
            var bannerDismissed by remember(currentRoute) { mutableStateOf(false) }
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)
                        ) {
                            BrandHeader()
                            Text("SHARE", style = MaterialTheme.typography.labelLarge)
                            listOf(
                                "Send" to "send",
                                "Scan QR" to "scan",
                                "Receive" to "receive",
                                "Computer/iPhone" to "computer",
                                "Phone Clone" to "clone",
                            ).forEach { (label, route) ->
                                NavigationDrawerItem(
                                    label = { Text(label) },
                                    selected = currentRoute == route,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        nav.navigate(route) { launchSingleTop = true }
                                    },
                                )
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            Text("TOOLS", style = MaterialTheme.typography.labelLarge)
                            listOf(
                                "Storage Intelligence" to "storage-intelligence",
                                "Clean" to "cleaner",
                                "Favorites" to "favorites",
                                "Chat" to "chat",
                                "Folder Transfer" to "folder-transfer",
                                "Device Hub" to "device-hub",
                                "Team Sharing" to "team-sharing",
                                "Private Vault" to "private-vault",
                            ).forEach { (label, route) ->
                                NavigationDrawerItem(
                                    label = { Text(label) },
                                    selected = currentRoute == route,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        nav.navigate(route) { launchSingleTop = true }
                                    },
                                )
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            Text("MORE", style = MaterialTheme.typography.labelLarge)
                            listOf(
                                "Settings" to "settings",
                                "About" to "more",
                            ).forEach { (label, route) ->
                                NavigationDrawerItem(
                                    label = { Text(label) },
                                    selected = currentRoute == route,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        nav.navigate(route) { launchSingleTop = true }
                                    },
                                )
                            }
                        }
                    }
                },
            ) {
                Scaffold(
                    bottomBar = {
                        Column {
                            GlobalMusicBar()
                            // Keep ads on browsing/information pages only. Never show them
                            // during pairing, QR scanning, sending, receiving, or transfer flows.
                            val adVisibleRoutes = setOf(
                                "home", "files", "history", "settings", "favorites", "more", "storage-intelligence",
                                "chat", "device-hub", "cleaner", "folder-transfer", "team-sharing",
                                "library/{section}", "media/{kind}",
                            )
                            val bannerEnabled = !adFree && adsAllowed && currentRoute in adVisibleRoutes && !bannerDismissed
                            if (bannerEnabled) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    BannerSlot(
                                        enabled = true,
                                        adUnitId = when (currentRoute) {
                                            "history" -> AdUnits.HISTORY_BANNER
                                            "more" -> AdUnits.MORE_BANNER
                                            "storage-intelligence" -> AdUnits.STORAGE_BANNER
                                            else -> AdUnits.HOME_BANNER
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { bannerDismissed = true }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Dismiss advertisement")
                                    }
                                }
                            }
                        }
                    },
                ) { adPadding ->
                    NavHost(
                        nav,
                        startDestination = "home",
                        modifier = Modifier.padding(adPadding),
                    ) {
                        composable("home") { Home(nav, vm, ads, adFree) { scope.launch { drawerState.open() } } }
                        composable("search") { SearchScreen(nav, vm) }
                        composable("clone-picker") { FilesBrowser(nav, vm, initialTab = "files", showCategoryTabs = false, showSearch = false) }
                        composable("clone-app-picker") { FilesBrowser(nav, vm, initialTab = "apps", showCategoryTabs = false, showSearch = false) }
                        composable("files") {
                            AdSupportedBrowsePage(!adFree && adsAllowed, AdUnits.FILES_NATIVE) {
                                FilesBrowser(nav, vm)
                            }
                        }
                        composable("send") { Send(nav, vm) }
                        composable("scan") {
                            QrScanner { payload ->
                                runCatching {
                                    if (vm.setScannedReceiveCode(payload)) {
                                        nav.navigate("send") { launchSingleTop = true; popUpTo("scan") { inclusive = true } }
                                    } else {
                                        Toast.makeText(activity, "This receive QR code is invalid or expired.", Toast.LENGTH_LONG).show()
                                    }
                                }.onFailure {
                                    Toast.makeText(activity, "Could not open this QR session. Please scan again.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                        composable("receive") { Receive(nav, vm) }
                        composable("picker") { Picker(nav, vm, ads, adFree) }
                        composable("history") { History(vm, ads, adFree) }
                        composable("library/{section}") { entry ->
                            val section = entry.arguments?.getString("section").orEmpty()
                            val unit = if (section == "apps") AdUnits.APPS_NATIVE else AdUnits.FILES_NATIVE
                            AdSupportedBrowsePage(!adFree && adsAllowed, unit) {
                                FilesBrowser(nav, vm, initialTab = section)
                            }
                        }
                        composable("media/{kind}") { entry ->
                            val kind = entry.arguments?.getString("kind").orEmpty()
                            val unit = when (kind) {
                                "photos" -> AdUnits.PHOTOS_NATIVE
                                "videos" -> AdUnits.VIDEOS_NATIVE
                                else -> AdUnits.MUSIC_NATIVE
                            }
                            AdSupportedBrowsePage(!adFree && adsAllowed, unit) {
                                MediaLibraryScreen(initialKind = kind, nav = nav, vm = vm)
                            }
                        }
                        composable("settings") { Settings(nav, vm, ads, activity) }
                        composable("clone") { Gated(settings, ads, activity, vm, "clone") { Clone(nav) } }
                        composable("computer") { Gated(settings, ads, activity, vm, "computer") { Computer(vm) } }
                        composable("storage-intelligence") { StorageIntelligenceScreen(onOpenCleaner = { nav.navigate("cleaner") }) }
                        composable("cleaner") { Cleaner(vm) }
                        composable("folder-transfer") { FolderTransferScreen(nav, vm) }
                        composable("device-hub") { DeviceHubScreen(nav, vm) }
                        composable("private-vault") {
                            val biometricActivity = activity as? FragmentActivity
                            if (biometricActivity == null) Text("Private Vault requires a compatible Android activity.")
                            else PrivateVaultScreen(biometricActivity)
                        }
                        composable("favorites") { AdSupportedBrowsePage(!adFree && adsAllowed, AdUnits.FAVORITES_NATIVE) { Favorites(vm) } }
                        composable("chat") { Chat(vm) }
                        composable("team-sharing") {
                            AdSupportedBrowsePage(!adFree && adsAllowed, AdUnits.TEAM_NATIVE) {
                                TeamSharingScreen(vm)
                            }
                        }
                        composable("more") { More() }
                        composable("debug") { Debug(ads) }
                    }
                }
            }
        }
        }
    }
}
@Composable
private fun AdSupportedBrowsePage(
    showAd: Boolean,
    adUnitId: String,
    content: @Composable () -> Unit,
) {
    var dismissed by remember(adUnitId) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) { content() }
        if (showAd && !dismissed) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Advertisement", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { dismissed = true }) { Text("Dismiss") }
                }
                NativeSlot(true, adUnitId)
            }
        }
    }
}

@Composable
private fun DismissibleNativeSlot(showAd: Boolean, adUnitId: String) {
    var dismissed by remember(adUnitId) { mutableStateOf(false) }
    if (showAd && !dismissed) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Advertisement", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { dismissed = true }) { Text("Dismiss") }
            }
            NativeSlot(true, adUnitId)
        }
    }
}

@Composable
private fun WifiConnectionControls() {
    val context = LocalContext.current
    val wifiManager = remember(context) {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    }
    var wifiEnabled by remember { mutableStateOf(wifiManager.isWifiEnabled) }
    val wifiSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        wifiEnabled = wifiManager.isWifiEnabled
    }
    val locationManager = remember(context) {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }
    var locationEnabled by remember {
        mutableStateOf(
            android.os.Build.VERSION.SDK_INT > 32 ||
                runCatching { locationManager.isLocationEnabled }.getOrDefault(false),
        )
    }
    val locationSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        locationEnabled = android.os.Build.VERSION.SDK_INT > 32 ||
            runCatching { locationManager.isLocationEnabled }.getOrDefault(false)
    }
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Wi-Fi", style = MaterialTheme.typography.titleSmall)
                    Text(if (wifiEnabled) "On · ready for fast local transfers" else "Off · turn it on for faster transfers", style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = wifiEnabled,
                    onCheckedChange = {
                        val intent = if (android.os.Build.VERSION.SDK_INT >= 29) {
                            Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                        } else {
                            Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
                        }
                        runCatching { wifiSettings.launch(intent) }
                            .onFailure { Toast.makeText(context, "Open Android Wi-Fi settings to change Wi-Fi.", Toast.LENGTH_LONG).show() }
                    },
                )
            }
            if (android.os.Build.VERSION.SDK_INT <= 32) {
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Location services", style = MaterialTheme.typography.titleSmall)
                        Text(if (locationEnabled) "On · required by older Android nearby scanning" else "Off · older Android needs this for nearby scanning", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = locationEnabled,
                        onCheckedChange = {
                            runCatching { locationSettings.launch(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                                .onFailure { Toast.makeText(context, "Open Android Location settings to change this setting.", Toast.LENGTH_LONG).show() }
                        },
                    )
                }
            }
            Text(
                "Android controls these switches. BQ Sqwad Share uses Nearby Connections for discovery and prefers Wi-Fi for larger transfers; Bluetooth may still be used by Android for nearby discovery.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GlobalMusicBar() {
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
                IconButton(
                    enabled = canPrevious,
                    onClick = { active.seekToPreviousMediaItem() },
                ) {
                    Icon(
                        androidx.compose.material.icons.filled.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = if (canPrevious) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { if (playing) active.pause() else active.play() }) {
                    Icon(
                        if (playing) androidx.compose.material.icons.filled.Pause else androidx.compose.material.icons.filled.PlayArrow,
                        contentDescription = if (playing) "Pause music" else "Play music",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    enabled = canNext,
                    onClick = { active.seekToNextMediaItem() },
                ) {
                    Icon(
                        androidx.compose.material.icons.filled.SkipNext,
                        contentDescription = "Next track",
                        tint = if (canNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { active.stop(); active.clearMediaItems(); title = null; playing = false; canPrevious = false; canNext = false }) {
                    Icon(androidx.compose.material.icons.filled.Stop, contentDescription = "Stop music")
                }
            }
        }
    }
}
@Composable
private fun AgeGate(onYes: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        BrandHeader()
        Text(stringResource(R.string.age_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.age_body))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.perm_body))
        Spacer(Modifier.height(20.dp))
        Button(onClick = onYes, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(stringResource(R.string.age_confirm))
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
        BrandLogo(Modifier.size(56.dp), stringResource(R.string.app_name))
        Column(Modifier.padding(start = 12.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.company))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Home(nav: NavHostController, vm: ShareViewModel, ads: AdManager, adFree: Boolean, onMenu: () -> Unit) {
    val pageLabels = listOf("Apps", "Music", "Photos", "Files", "Videos", "Sent", "Received", "Storage")
    val pageIcons = listOf(
        Icons.Filled.Apps,
        Icons.Filled.MusicNote,
        Icons.Filled.PhotoLibrary,
        Icons.Filled.FolderOpen,
        Icons.Filled.VideoLibrary,
        Icons.Filled.Send,
        Icons.Filled.Download,
        Icons.Filled.PhoneAndroid,
    )
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageLabels.size })
    val scope = rememberCoroutineScope()
    var installedApps by remember { mutableStateOf<List<ShareAppItem>>(emptyList()) }
    var selectedApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showSystemApps by remember { mutableStateOf(false) }
    var systemAppsMenuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val homeHaptics = LocalHapticFeedback.current
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    val transferHistory by vm.history.collectAsState()
    val incomingCount by vm.incomingTransferCount.collectAsState()
    val outgoingCount = transferHistory.count { it.direction.equals("SEND", true) && it.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE") }

    LaunchedEffect(showSystemApps) {
        installedApps = withContext(Dispatchers.IO) {
            MediaRepository.loadApps(context, showSystemApps)
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }
        selectedApps = emptySet()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.IconButton(onClick = onMenu) {
                androidx.compose.material3.Icon(Icons.Filled.Menu, contentDescription = "Connection menu")
            }
            Text("BQ Sqwad Share", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = { nav.navigate("search") { launchSingleTop = true } }) {
                androidx.compose.material3.Icon(Icons.Filled.Search, contentDescription = "Open search")
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pageLabels.forEachIndexed { index, label ->
                val selected = pagerState.currentPage == index
                Column(
                    Modifier.width(58.dp).clickable { scope.launch { pagerState.animateScrollToPage(index) } }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    androidx.compose.material3.Icon(
                        pageIcons[index],
                        contentDescription = label,
                        modifier = Modifier.size(20.dp),
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val transferCount = when (index) { 5 -> outgoingCount; 6 -> incomingCount; else -> 0 }
                    if (transferCount > 0) {
                        Text(transferCount.toString(), style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.error))
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Box(
                        Modifier.padding(top = 1.dp).fillMaxWidth(0.55f).height(2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.primary, thickness = 2.dp)
                    }
                }
            }
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            key = { it },
        ) { page ->
            when (page) {
                0 -> {
                    when {
                        installedApps.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        else -> Column(Modifier.fillMaxSize()) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(if (showSystemApps) "System apps" else "Installed apps", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { systemAppsMenuExpanded = true }) { Text("App list ▾") }
                                DropdownMenu(expanded = systemAppsMenuExpanded, onDismissRequest = { systemAppsMenuExpanded = false }) {
                                    DropdownMenuItem(
                                        text = { Text(if (showSystemApps) "Show user apps" else "Show system apps") },
                                        onClick = {
                                            systemAppsMenuExpanded = false
                                            showSystemApps = !showSystemApps
                                        },
                                    )
                                }
                            }
                            if (selectedApps.isNotEmpty()) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("${selectedApps.size} selected", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = {
                                        val chosen = installedApps.filter { it.packageName in selectedApps }
                                        val apkFiles = chosen.flatMap { it.apkPaths }.map(::File).filter { it.isFile }
                                        if (apkFiles.isEmpty()) {
                                            Toast.makeText(context, "The selected apps do not have readable APK files.", Toast.LENGTH_LONG).show()
                                        } else {
                                            vm.queueLocalFiles(apkFiles, autoSend = true)
                                            nav.navigate("send")
                                        }
                                    }) {
                                        Icon(Icons.Filled.Send, contentDescription = "Send selected apps")
                                        Text("Send")
                                    }
                                    TextButton(onClick = { nav.navigate("receive") }) {
                                        Icon(Icons.Filled.Download, contentDescription = "Receive files")
                                        Text("Receive")
                                    }
                                    IconButton(onClick = { selectedApps = emptySet() }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(onClick = {
                                        selectedApps = if (selectedApps.size == installedApps.size) emptySet()
                                            else installedApps.map { it.packageName }.toSet()
                                    }) { Text(if (selectedApps.size == installedApps.size) "Clear all" else "Select all") }
                                }
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items( installedApps, key = { it.packageName }) { app ->
                                    val isSelected = app.packageName in selectedApps
                                    val appIcon = remember(app.packageName) {
                                        runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap().asImageBitmap() }.getOrNull()
                                    }
                                    Column(
                                        Modifier.fillMaxWidth().animateContentSize().combinedClickable(
                                            onClick = {
                                                if (selectedApps.isNotEmpty()) {
                                                    selectedApps = if (isSelected) selectedApps - app.packageName else selectedApps + app.packageName
                                                } else {
                                                    val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                                    if (launchIntent != null) runCatching { context.startActivity(launchIntent) }
                                                }
                                            },
                                            onLongClick = {
                                                selectedApps = selectedApps + app.packageName
                                                homeHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                        ).padding(horizontal = if (isSelected) 4.dp else 2.dp, vertical = if (isSelected) 3.dp else 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.TopEnd) {
                                            if (appIcon != null) Image(appIcon, contentDescription = app.label, modifier = Modifier.size(38.dp))
                                            else Icon(Icons.Filled.PhoneAndroid, contentDescription = app.label, modifier = Modifier.size(38.dp))
                                            if (isSelected) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = androidx.compose.ui.graphics.Color(0xFF1976D2), modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        Text(
                                            app.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 2,
                                            minLines = 2,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> MediaLibraryScreen(initialKind = "music", compact = true, activePage = pagerState.currentPage == page, nav = nav, vm = vm)
                2 -> MediaLibraryScreen(initialKind = "photos", compact = true, activePage = pagerState.currentPage == page, nav = nav, vm = vm)
                3 -> FilesBrowser(nav, vm, initialTab = "files", showCategoryTabs = false, showSearch = false)
                4 -> MediaLibraryScreen(initialKind = "videos", compact = true, activePage = pagerState.currentPage == page, nav = nav, vm = vm)
                5 -> FilesBrowser(nav, vm, initialTab = "sent", showCategoryTabs = false, showSearch = false)
                6 -> FilesBrowser(nav, vm, initialTab = "received", showCategoryTabs = false, showSearch = false)
                else -> StorageIntelligenceScreen(onOpenCleaner = { nav.navigate("cleaner") }, compact = true)
            }
            }
        }
        if (!adFree && adsAllowed) {
            DismissibleNativeSlot(true, AdUnits.HOME_NATIVE)
        }
    }

@Composable
private fun Send(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    val peers by vm.nearby.peers.collectAsState()
    val connected by vm.nearby.connected.collectAsState()
    val connecting by vm.nearby.connecting.collectAsState()
    val incoming by vm.nearby.incoming.collectAsState()
    val scannedCode by vm.scannedReceiveCode.collectAsState()
    val expiresAt by vm.receiveExpiresAt.collectAsState()
    val advertising by vm.nearby.advertising.collectAsState()
    val advertisingError by vm.nearby.advertisingError.collectAsState()
    var receiveCode by remember { mutableStateOf(scannedCode) }
    var showOwnQr by remember { mutableStateOf(false) }
    var qrRemainingSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(scannedCode) { if (scannedCode.isNotBlank()) receiveCode = scannedCode }
    val matchingPeers = peers
    val discoveryError by vm.nearby.discoveryError.collectAsState()
    val connectionError by vm.nearby.connectionError.collectAsState()
    val requiredPermissions = remember(showOwnQr) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (showOwnQr) arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_ADVERTISE, android.Manifest.permission.NEARBY_WIFI_DEVICES)
            else arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.NEARBY_WIFI_DEVICES)
        } else if (android.os.Build.VERSION.SDK_INT >= 31) {
            if (showOwnQr) arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_ADVERTISE)
            else arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    var permissionDenied by remember { mutableStateOf(false) }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val missing = MediaPermissions.missing(context, requiredPermissions)
        permissionDenied = missing.isNotEmpty()
        if (missing.isEmpty()) {
            if (showOwnQr && scannedCode.isBlank()) {
                vm.nearby.stopDiscovery()
                vm.startSendSession()
            } else vm.nearby.startDiscovery()
        }
    }
    LaunchedEffect(requiredPermissions, showOwnQr, scannedCode) {
        val missing = MediaPermissions.missing(context, requiredPermissions)
        permissionDenied = missing.isNotEmpty()
        if (missing.isEmpty()) {
            if (showOwnQr && scannedCode.isBlank()) {
                vm.nearby.stopDiscovery()
                vm.startSendSession()
            } else vm.nearby.startDiscovery()
        } else perms.launch(missing)
    }
    LaunchedEffect(scannedCode, matchingPeers, connected, connecting) {
        if (scannedCode.length == 6 && connected.isEmpty() && connecting.isEmpty()) {
            matchingPeers.firstOrNull { it.name == "BQ Sqwad Share code $scannedCode" }?.let { peer ->
                vm.nearby.requestConnection(peer.endpointId, peer.name)
            }
        }
    }
    LaunchedEffect(expiresAt, showOwnQr) {
        while (showOwnQr && expiresAt > 0L) {
            val remaining = ((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
            qrRemainingSeconds = remaining
            if (remaining <= 0L) {
                vm.expireReceiveSessionIfNeeded()
                break
            }
            delay(1000L)
        }
    }
    val senderQrCode = if (showOwnQr && advertising && expiresAt > System.currentTimeMillis() && qrRemainingSeconds > 0L) vm.sessionCode else ""
    val senderQrPayload = if (senderQrCode.isNotBlank()) "bqsqwad://share?code=$senderQrCode&expires=$expiresAt&key=${vm.keyText}&v=${vm.verification}" else ""
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        WifiConnectionControls()
        Text(stringResource(R.string.looking), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.privacy_note))
        if (permissionDenied) {
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nearby permission is missing")
                    Text("Allow Bluetooth scan and connection access so this phone can find other BQ Sqwad Share devices.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        val missing = MediaPermissions.missing(context, requiredPermissions)
                        if (missing.isNotEmpty()) perms.launch(missing) else if (showOwnQr && scannedCode.isBlank()) vm.startSendSession() else vm.nearby.startDiscovery()
                    }) { Text("Request missing permissions") }
                    TextButton(onClick = { MediaPermissions.openAppSettings(context) }) { Text("Open Android app settings") }
                }
            }
        }
        discoveryError?.let { error ->
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nearby discovery could not start")
                    Text(error, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { vm.nearby.startDiscovery() }) { Text("Retry discovery") }
                }
            }
        }
        connectionError?.let { error ->
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nearby connection could not be completed", style = MaterialTheme.typography.titleSmall)
                    Text(error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (showOwnQr && scannedCode.isBlank()) {
            if (senderQrCode.isNotBlank()) {
                Image(
                    bitmap = qrBitmap(senderQrPayload).asImageBitmap(),
                    contentDescription = "QR code for the receiver to scan",
                    modifier = Modifier.size(QR_SIZE),
                )
                Text("Let the receiving phone scan this code to connect to you.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Code: $senderQrCode", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("BQ Sqwad Share sender code", senderQrCode))
                        Toast.makeText(context, "Sender code copied.", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy") }
                }
                Text("Expires in %02d:%02d".format(qrRemainingSeconds / 60, qrRemainingSeconds % 60), style = MaterialTheme.typography.bodySmall)
            } else {
                Text("Preparing your QR code…")
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            }
            advertisingError?.let { error ->
                Text("Could not start the sender QR session: $error", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { vm.startSendSession() }) { Text("Generate a new QR code") }
            OutlinedButton(onClick = {
                vm.stopReceiveSession()
                showOwnQr = false
            }) { Text("Use nearby device list instead") }
        } else if (scannedCode.isNotBlank()) {
            Text("Connecting to the phone that displayed your scanned QR code.")
            Text("The sender will choose the files. This phone will receive them after the sender starts the transfer.", style = MaterialTheme.typography.bodySmall)
        } else {
            androidx.compose.material3.OutlinedTextField(
                value = receiveCode,
                onValueChange = {
                    val cleaned = it.filter(Char::isDigit).take(6)
                    receiveCode = cleaned
                    if (cleaned != scannedCode) vm.clearScannedChatSession()
                },
                label = { Text("Enter 6-digit receive code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (connecting.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Column {
                        Text("Connecting to device…", style = MaterialTheme.typography.titleSmall)
                        Text("Keep both devices nearby while the connection is established.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        incoming?.let { request ->
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Verify this connection", style = MaterialTheme.typography.titleSmall)
                    Text("Device: ${request.name}")
                    Text("Nearby verification digits: ${request.info}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Compare these digits with the receiving phone. Accept only if they match on both devices.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.nearby.accept(request.endpointId) }) {
                            Text(stringResource(R.string.accept))
                        }
                        OutlinedButton(onClick = { vm.nearby.reject(request.endpointId) }) {
                            Text(stringResource(R.string.decline))
                        }
                        TextButton(onClick = {
                            vm.block(request.name)
                            vm.nearby.reject(request.endpointId)
                        }) { Text(stringResource(R.string.block)) }
                    }
                }
            }
        }
        if (connected.isNotEmpty()) {
            Text("${connected.size} device(s) connected", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        if (!showOwnQr && matchingPeers.isEmpty()) Text("Searching for nearby devices… Keep both devices close and Wi-Fi enabled.", modifier = Modifier.padding(vertical = 12.dp))
        Text(
            "The session code selects a nearby receiver; nearby devices may see it, so it is not proof of identity. Compare the Nearby verification digits on both phones before accepting.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        matchingPeers.forEach { peer ->
            val isConnected = peer.endpointId in connected
            val isConnecting = peer.endpointId in connecting
            Card(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable(
                    enabled = receiveCode.length == 6 && !isConnected && !isConnecting,
                ) {
                    val displayName = "BQ Sqwad Share code $receiveCode"
                    vm.nearby.setExpectedReceiveCode(receiveCode)
                    vm.nearby.requestConnection(peer.endpointId, displayName)
                },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(peer.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            when {
                                isConnected -> "Connected · ready to share"
                                isConnecting -> "Connecting…"
                                else -> "Nearby device · tap to connect"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    when {
                        isConnected && scannedCode.isNotBlank() -> Text("Connected · waiting for sender", color = MaterialTheme.colorScheme.primary)
                        isConnected -> TextButton(onClick = { nav.navigate("picker") }) { Text("Choose files") }
                        isConnecting -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        else -> Text("Connect", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        if (scannedCode.isBlank() && !showOwnQr) {
            Button(onClick = { nav.navigate("scan") }, modifier = Modifier.height(48.dp)) { Text("Scan a receiver QR code") }
            OutlinedButton(
                onClick = {
                    showOwnQr = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (showOwnQr) "Refresh sender QR code" else "Show my QR code for the receiver") }
        }
    }
}

@Composable
private fun Receive(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    val incoming by vm.nearby.incoming.collectAsState()
    val connecting by vm.nearby.connecting.collectAsState()
    val incomingMessage by vm.incomingTransferMessage.collectAsState()
    val connectionError by vm.nearby.connectionError.collectAsState()
    val expiresAt by vm.receiveExpiresAt.collectAsState()
    val advertising by vm.nearby.advertising.collectAsState()
    val advertisingError by vm.nearby.advertisingError.collectAsState()
    var remainingSeconds by remember { mutableStateOf(0L) }
    var nearbyPermissionsGranted by remember { mutableStateOf(false) }
    val requiredReceivePermissions = remember {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_ADVERTISE, android.Manifest.permission.NEARBY_WIFI_DEVICES)
        } else if (android.os.Build.VERSION.SDK_INT >= 31) {
            arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    fun startReceivingSafely() {
        runCatching { vm.startReceiveSession() }.onFailure {
            Toast.makeText(context, "Could not start receiving. Check Nearby permissions and try again.", Toast.LENGTH_LONG).show()
        }
    }
    val receivePermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        nearbyPermissionsGranted = MediaPermissions.missing(context, requiredReceivePermissions).isEmpty()
        if (nearbyPermissionsGranted) startReceivingSafely()
        else Toast.makeText(context, "Allow the requested nearby-device permissions to receive files.", Toast.LENGTH_LONG).show()
    }
    LaunchedEffect(requiredReceivePermissions) {
        nearbyPermissionsGranted = MediaPermissions.missing(context, requiredReceivePermissions).isEmpty()
        if (nearbyPermissionsGranted) startReceivingSafely()
        else receivePermissions.launch(MediaPermissions.missing(context, requiredReceivePermissions))
    }
    DisposableEffect(Unit) {
        onDispose { vm.stopReceiveSession() }
    }
    LaunchedEffect(expiresAt) {
        while (expiresAt > 0L) {
            val remaining = ((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
            remainingSeconds = remaining
            if (remaining <= 0L) {
                vm.expireReceiveSessionIfNeeded()
                break
            }
            delay(1000L)
        }
    }
    val code = if (expiresAt > 0L && remainingSeconds > 0L && advertising) vm.sessionCode else ""
    val payload = if (code.isNotBlank()) "bqsqwad://share?code=$code&expires=$expiresAt&key=${vm.keyText}&v=${vm.verification}" else ""
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        WifiConnectionControls()
        Text(stringResource(R.string.show_qr), style = MaterialTheme.typography.titleLarge)
        OutlinedButton(
            onClick = { nav.navigate("scan") },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Scan a sender QR code instead") }
        if (!nearbyPermissionsGranted) {
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nearby permissions are needed to receive files.")
                    Button(onClick = {
                        val missing = MediaPermissions.missing(context, requiredReceivePermissions)
                        if (missing.isNotEmpty()) receivePermissions.launch(missing) else {
                            nearbyPermissionsGranted = true
                            startReceivingSafely()
                        }
                    }) { Text("Request missing permissions") }
                    TextButton(onClick = { MediaPermissions.openAppSettings(context) }) { Text("Open Android app settings") }
                }
            }
        }
        if (connecting.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                    Column {
                        Text("Connecting to sender…", style = MaterialTheme.typography.titleSmall)
                        Text("Keep this screen open while the devices establish their connection.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (incomingMessage.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(incomingMessage, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.dismissIncomingTransferMessage() }) { Text("Dismiss") }
                }
            }
        }
        connectionError?.let { error ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nearby connection could not be completed", style = MaterialTheme.typography.titleSmall)
                    Text(error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        advertisingError?.let { error ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nearby advertising could not start", style = MaterialTheme.typography.titleSmall)
                    Text(error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (code.isNotBlank()) {
            Box(
                Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = qrBitmap(payload).asImageBitmap(),
                    contentDescription = stringResource(R.string.show_qr),
                    modifier = Modifier.size(QR_SIZE),
                )
            }
            Text(stringResource(R.string.qr_help))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text("${stringResource(R.string.manual_code)}: $code", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("BQ Sqwad Share receive code", code))
                    Toast.makeText(context, "Receive code copied.", Toast.LENGTH_SHORT).show()
                }) { Text("Copy") }
            }
            Text("Code expires in %02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60))
        } else {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        advertisingError != null -> "The receive code is unavailable until Nearby advertising starts."
                        nearbyPermissionsGranted && expiresAt > 0L -> "Starting Nearby advertising…"
                        nearbyPermissionsGranted -> "No active receive session. Generate a new code to receive files."
                        else -> "Grant Nearby permissions to create a receive code."
                    }
                )
            }
        }
        if (nearbyPermissionsGranted) {
            Button(onClick = { startReceivingSafely() }) {
                Text(if (advertisingError != null) "Retry receive setup" else if (code.isBlank()) "Generate new code" else "Regenerate code")
            }
        } else {
            Button(onClick = { receivePermissions.launch(requiredReceivePermissions) }) {
                Text("Grant Nearby permissions")
            }
        }
        Text("${stringResource(R.string.verification)}: ${vm.verification}")
        incoming?.let { req ->
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.accept_title))
            Text("Device: ${req.name}\nNearby verification digits: ${req.info}")
            Text(
                "Compare these digits with the other phone before accepting. Accept only when they match.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row {
                Button(onClick = { vm.nearby.accept(req.endpointId) }) { Text(stringResource(R.string.accept)) }
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { vm.nearby.reject(req.endpointId) }) { Text(stringResource(R.string.decline)) }
                TextButton(onClick = { vm.block(req.name); vm.nearby.reject(req.endpointId) }) { Text(stringResource(R.string.block)) }
            }
        }
    }
}

@Composable
private fun Picker(nav: NavHostController, vm: ShareViewModel, ads: AdManager, adFree: Boolean) {
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    var tab by remember { mutableStateOf("files") }
    val ctx = LocalContext.current
    val picked = remember { mutableStateOf(listOf<Uri>()) }
    val queued by vm.pendingUris.collectAsState()
    val queuedLocal by vm.pendingLocalFiles.collectAsState()
    val autoSend by vm.autoSendPending.collectAsState()
    val connected by vm.nearby.connected.collectAsState()
    var confirmGroupSend by remember { mutableStateOf(false) }
    LaunchedEffect(connected, queued, queuedLocal, autoSend) {
        val endpointId = connected.firstOrNull()
        if (autoSend && endpointId != null && (queued.isNotEmpty() || queuedLocal.isNotEmpty())) {
            vm.sendQueuedFiles(endpointId)
            
            nav.popBackStack()
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        picked.value = uris
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("files" to R.string.files, "apps" to R.string.apps, "clip" to R.string.clipboard).forEach { (id, label) ->
                FilterChip(selected = tab == id, onClick = { tab = id }, label = { Text(stringResource(label)) })
            }
        }
        when (tab) {
            "apps" -> {
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    itemsIndexed(vm.installedApps(), key = { _, it -> it.second }) { index, app ->
                        Text("${app.first}\n${app.second}", modifier = Modifier.padding(vertical = 8.dp).clickable {
                            vm.record(app.first + ".apk", "application/vnd.android.package-archive", 0, "SEND", "nearby", null)
                        })
                    }
                }
            }
            "clip" -> {
                var text by remember { mutableStateOf("") }
                androidx.compose.material3.OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.clipboard)) })
                Button(onClick = {
                    val id = vm.nearby.connected.value.firstOrNull()
                    if (id == null) Toast.makeText(ctx, ctx.getString(R.string.not_found), Toast.LENGTH_SHORT).show()
                    else if (vm.sendTextToConnected(text)) text = "" else Toast.makeText(ctx, "Could not send clipboard text.", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.height(48.dp)) { Text(stringResource(R.string.send)) }
            }
            else -> {
                Button(onClick = { pick.launch(arrayOf("*/*")) }, modifier = Modifier.height(48.dp)) { Text(stringResource(R.string.pick_files)) }
                Text(stringResource(R.string.photos) + " · " + stringResource(R.string.videos) + " · " + stringResource(R.string.music) + " · " + stringResource(R.string.documents))
                picked.value.forEach { Text(it.lastPathSegment ?: it.toString(), modifier = Modifier.padding(vertical = 4.dp)) }
                if (queued.isNotEmpty()) Text("${queued.size} item(s) selected from Files", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button(onClick = {
            if (picked.value.isNotEmpty()) vm.queueFiles(picked.value)
            val endpointId = connected.firstOrNull()
            if (endpointId == null) {
                Toast.makeText(ctx, "Connect to a nearby device first, then send the selected files.", Toast.LENGTH_LONG).show()
            } else if (queued.isNotEmpty() || queuedLocal.isNotEmpty() || picked.value.isNotEmpty()) {
                vm.sendQueuedFiles(endpointId)
                
                nav.popBackStack()
            } else {
                Toast.makeText(ctx, "Choose at least one file to send.", Toast.LENGTH_SHORT).show()
            }
        }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(stringResource(R.string.send_selected)) }
        if (connected.size > 1) {
            OutlinedButton(
                onClick = {
                    if (picked.value.isNotEmpty()) vm.queueFiles(picked.value)
                    if (queued.isNotEmpty() || queuedLocal.isNotEmpty() || picked.value.isNotEmpty()) {
                        confirmGroupSend = true
                    } else {
                        Toast.makeText(ctx, "Choose at least one file to send.", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Send to all ${connected.size} connected devices") }
        }
    }
    if (confirmGroupSend) {
        AlertDialog(
            onDismissRequest = { confirmGroupSend = false },
            title = { Text("Send to multiple devices?") },
            text = { Text("The selected files will be sent separately to each of the ${connected.size} connected devices. This may use more data and storage.") },
            confirmButton = {
                Button(onClick = {
                    confirmGroupSend = false
                    vm.sendQueuedFilesToAll()
                    
                    nav.popBackStack()
                }) { Text("Send to all") }
            },
            dismissButton = { TextButton(onClick = { confirmGroupSend = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun History(vm: ShareViewModel, ads: AdManager, adFree: Boolean) {
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    val history by vm.history.collectAsState()
    val connected by vm.nearby.connected.collectAsState()
    val peers by vm.nearby.peers.collectAsState()
    var retryItem by remember { mutableStateOf<TransferEntity?>(null) }
    Scaffold { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp)) {
            item {
                val queuedCount = history.count { it.direction.equals("SEND", true) && it.status == "QUEUED" }
                val activeCount = history.count { it.direction.equals("SEND", true) && it.status == "SENDING" }
                val waitingCount = history.count { it.direction.equals("SEND", true) && it.status == "WAITING_FOR_DEVICE" }
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Transfer activity", style = MaterialTheme.typography.titleMedium)
                        Text("$activeCount transferring · $queuedCount queued · $waitingCount waiting to retry")
                        Text("Multiple files are sent in parallel in small batches to keep the connection responsive.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            itemsIndexed(history, key = { _, it -> it.id }) { index, item ->
                if (index == 6) DismissibleNativeSlot(!adFree && adsAllowed, AdUnits.HISTORY_NATIVE)
                Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                        Text("${item.status} · ${MediaRepository.formatBytes(item.bytesDone)} / ${MediaRepository.formatBytes(item.bytes)}")
                        Text("Device: ${item.peerName}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { vm.toggleFavorite(item) }) { Text(stringResource(R.string.favorites)) }
                            if (item.direction.equals("SEND", true) &&
                                item.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE")
                            ) {
                                TextButton(onClick = { vm.cancelTransfer(item) }) { Text("Cancel transfer") }
                            }
                            if (item.direction.equals("SEND", true) &&
                                item.status in setOf("FAILED", "WAITING_FOR_DEVICE", "FAILED_SOURCE_MISSING")
                            ) {
                                TextButton(onClick = { retryItem = item }) { Text("Retry") }
                            }
                        }
                    }
                }
            }
        }
    }
    retryItem?.let { item ->
        AlertDialog(
            onDismissRequest = { retryItem = null },
            title = { Text("Choose the receiving device") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Choose the device that should receive this file. Select the original receiver to continue its saved checkpoint.")
                    if (connected.isEmpty()) {
                        Text("No devices are connected. Connect to the intended receiver first.")
                    } else {
                        connected.forEach { endpointId ->
                            val label = peers.firstOrNull { it.endpointId == endpointId }?.name ?: "Nearby device " + endpointId.take(6)
                            TextButton(onClick = {
                                vm.retryTransfer(item, endpointId)
                                retryItem = null
                            }) { Text(label) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { retryItem = null }) { Text("Close") } },
        )
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryPage(section: String, vm: ShareViewModel, ads: AdManager, adFree: Boolean) {
    val history by vm.history.collectAsState()
    val apps = remember(section) { if (section == "apps") vm.installedApps() else emptyList() }
    val appContext = LocalContext.current
    var deleteReceivedItem by remember { mutableStateOf<TransferEntity?>(null) }
    val (free, total) = vm.storage()
    val title = section.replaceFirstChar { it.uppercase() }
    val rows = when (section) {
        "received" -> history.filter { it.direction.equals("RECEIVE", true) && it.status != "DELETED" }
        "sent" -> history.filter { it.direction.equals("SEND", true) && it.status != "DELETED" }
        "deleted" -> history.filter { it.status == "DELETED" }
        "music" -> history.filter { it.status != "DELETED" && (it.mime.startsWith("audio/") || it.displayName.substringAfterLast('.', "").lowercase() in setOf("mp3","m4a","aac","wav","ogg","flac")) }
        "pictures" -> history.filter { it.status != "DELETED" && (it.mime.startsWith("image/") || it.displayName.substringAfterLast('.', "").lowercase() in setOf("jpg","jpeg","png","gif","webp","heic")) }
        "videos" -> history.filter { it.status != "DELETED" && (it.mime.startsWith("video/") || it.displayName.substringAfterLast('.', "").lowercase() in setOf("mp4","mkv","mov","webm","3gp")) }
        else -> emptyList()
    }
    Scaffold { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
            item {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                if (section == "memory") {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Device storage", style = MaterialTheme.typography.titleMedium)
                            Text("${free / 1_048_576} MB available")
                            Text("${(total - free).coerceAtLeast(0) / 1_048_576} MB used")
                        }
                    }
                }
                if (section == "apps") {
                    Text("Installed apps", style = MaterialTheme.typography.titleMedium)
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                        userScrollEnabled = true,
                        contentPadding = PaddingValues(vertical = 12.dp),
                    ) {
                        items(apps, key = { it.second }) { app ->
                            val icon = remember(app.second) { runCatching { appContext.packageManager.getApplicationIcon(app.second).toBitmap().asImageBitmap() }.getOrNull() }
                            Card(Modifier.padding(4.dp)) {
                                Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (icon != null) Image(bitmap = icon, contentDescription = app.first, modifier = Modifier.size(42.dp))
                                    Text(app.first, style = MaterialTheme.typography.labelSmall, maxLines = 2)
                                }
                            }
                        }
                    }
                }
                if (section == "deleted") Text("Moving a record here keeps its file on this phone. Restore returns it to the list. Deleting a received record also deletes its received file; removing a sent record only removes its history entry.")
                else if (section != "memory" && section != "apps") Text("Long-press a transfer record to move it to Deleted.")
            }
            itemsIndexed(rows, key = { _, item -> item.id }) { _, item ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).combinedClickable(onClick = {}, onLongClick = { if (section != "deleted") vm.moveToDeleted(item) })) {
                    Column(Modifier.padding(12.dp)) {
                        Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                        Text("${item.bytes / 1024} KB · ${item.peerName}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (section == "deleted") {
                                TextButton(
                                    onClick = { vm.restoreFromDeleted(item) },
                                    enabled = item.localPath?.let { File(it).isFile } == true,
                                ) { Text("Restore") }
                                TextButton(onClick = { vm.permanentlyDelete(item) }) {
                                    Text(if (item.direction.equals("RECEIVE", true) && !item.localPath.isNullOrBlank()) "Delete file and record" else "Remove record")
                                }
                            } else {
                                if (section == "received" && !item.localPath.isNullOrBlank()) {
                                    TextButton(onClick = { openReceivedFile(appContext, item) }) { Text("Open") }
                                    TextButton(onClick = { deleteReceivedItem = item }) { Text("Delete file") }
                                }
                                TextButton(onClick = { vm.toggleFavorite(item) }) { Text("Favorite") }
                                TextButton(onClick = { vm.moveToDeleted(item) }) { Text("Move to Deleted") }
                            }
                        }
                    }
                }
            }
            if (rows.isEmpty() && section != "memory" && section != "apps") item { Text("No items in this section yet.") }
        }
    }
    deleteReceivedItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteReceivedItem = null },
            title = { Text("Delete received file?") },
            text = { Text("This permanently deletes ${item.displayName} from this phone and removes its transfer record.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.permanentlyDelete(item)
                    deleteReceivedItem = null
                }) { Text("Delete permanently") }
            },
            dismissButton = { TextButton(onClick = { deleteReceivedItem = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Settings(nav: NavHostController, vm: ShareViewModel, ads: AdManager, activity: Activity) {
    val settings by vm.settings.collectAsState(initial = null)
    val s = settings ?: return
    val ctx = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.notif(granted)
        if (!granted) {
            Toast.makeText(ctx, "Allow notifications in Android settings to receive completion alerts.", Toast.LENGTH_LONG).show()
        }
    }
    val hasNotificationPermission = android.os.Build.VERSION.SDK_INT < 33 ||
        ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val (freeBytes, totalBytes) = vm.storage()
    val connectedDevices by vm.nearby.connected.collectAsState()
    val discoveredPeers by vm.nearby.peers.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CompanyIdentityLogo(Modifier.size(48.dp), stringResource(R.string.company))
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Transfer", style = MaterialTheme.typography.titleMedium)
                    Text("Nearby sharing and connected-device transfers")
                    SwitchRow(stringResource(R.string.haptics), s.haptics) { vm.haptics(it) }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Relay participation", style = MaterialTheme.typography.titleMedium)
                    Text("This setting is an explicit permission for this phone to help forward other people's encrypted transfers when a working relay network is available. It is off by default and you can turn it off at any time.")
                    SwitchRow("Allow this device to help relay other people's transfers", s.relayParticipationEnabled) { vm.relayParticipation(it) }
                    Text(
                        if (s.relayParticipationEnabled)
                            "Permission saved. Relay forwarding is not active yet: this app currently has no connected multi-hop relay transport. No background relay or sensor monitoring is running."
                        else
                            "Relay participation is off. This phone will not volunteer to forward other people's files.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("Sending your own file does not silently enable third-party relay participation. When long-distance routing is implemented, your own transfer will use available relay hops only while your send session is active.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Connected devices · ${connectedDevices.size}", style = MaterialTheme.typography.titleMedium)
                    if (connectedDevices.isEmpty()) {
                        Text("No devices are connected.")
                    } else {
                        connectedDevices.forEach { endpointId ->
                            val deviceName = discoveredPeers.firstOrNull { it.endpointId == endpointId }?.name ?: "Nearby device"
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(deviceName, style = MaterialTheme.typography.titleSmall)
                                    Text("Connected securely for this session", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { vm.nearby.disconnect(endpointId) }) { Text("Disconnect") }
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    BrandLogo(Modifier.size(72.dp), "Current BQ Sqwad Share logo")
                    Text("Brand assets are stored separately: branding/app-identity/app-icon.png for the app icon and branding/company-identity/company-icon.png for the company logo. Replace the appropriate source file and regenerate branding assets when either identity changes.")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("light", "dark").forEach { mode ->
                            FilterChip(selected = s.themeMode == mode, onClick = { vm.theme(mode) }, label = { Text(mode) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("royal", "ocean", "ember", "violet").forEach { accent ->
                            FilterChip(selected = s.accent == accent, onClick = { vm.accent(accent) }, label = { Text(accent) })
                        }
                    }
                    Text("BQ Sqwad Share follows Android's system animation and accessibility preferences.")
                    TextButton(onClick = {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text("Open Android accessibility settings") }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Transfer completion notifications", style = MaterialTheme.typography.titleMedium)
                    Text("Android still shows the required foreground status while a transfer or receive session is active. This setting controls the completion alert after it ends.", style = MaterialTheme.typography.bodySmall)
                    SwitchRow("Show completion alert", s.notifications && hasNotificationPermission) { enabled ->
                        if (!enabled) {
                            vm.notif(false)
                        } else if (android.os.Build.VERSION.SDK_INT >= 33 && !hasNotificationPermission) {
                            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.notif(true)
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Storage and data", style = MaterialTheme.typography.titleMedium)
                    Text("${freeBytes / 1_048_576} MB free of ${totalBytes / 1_048_576} MB")
                    TextButton(onClick = { nav.navigate("history") }) { Text(stringResource(R.string.history)) }
                    TextButton(onClick = { vm.clearHistory() }) { Text(stringResource(R.string.clear_data)) }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ads and rewards", style = MaterialTheme.typography.titleMedium)
                    Text("Watch five rewarded videos to unlock 24 hours without ads (${s.adFreeRewardCount}/5).")
                    Button(onClick = {
                        ads.showAdFreeRewarded(
                            activity,
                            onReward = { vm.rewardAdFreeProgress() },
                            onUnavailable = {
                                Toast.makeText(ctx, "No rewarded ad is ready right now. Please try again later.", Toast.LENGTH_LONG).show()
                            },
                        )
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Watch rewarded video")
                    }
                    OutlinedButton(onClick = {
                        ads.showPremiumRewarded(
                            activity,
                            onReward = { vm.premiumDay() },
                            onUnavailable = {
                                Toast.makeText(ctx, "No rewarded ad is ready right now. Please try again later.", Toast.LENGTH_LONG).show()
                            },
                        )
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.unlock_premium))
                    }
                    TextButton(onClick = { ads.privacyOptions(activity) }) { Text(stringResource(R.string.privacy_options)) }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("About, legal and support", style = MaterialTheme.typography.titleMedium)
                    Text("Company information, policies and support.")
                    TextButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TERMS))) }
                            .onFailure { Toast.makeText(ctx, "No browser is available to open the Terms of Service.", Toast.LENGTH_LONG).show() }
                    }) { Text("Terms of Service") }
                    TextButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY))) }
                            .onFailure { Toast.makeText(ctx, "No browser is available to open the Privacy Policy.", Toast.LENGTH_LONG).show() }
                    }) { Text("Privacy Policy") }
                    TextButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:bqsqwadtechnologies@bqsqwadai.com"))) }
                            .onFailure { Toast.makeText(ctx, "No email app is available on this device.", Toast.LENGTH_LONG).show() }
                    }) { Text("Email BQ Sqwad Technologies") }
                    Button(onClick = { nav.navigate("more") { launchSingleTop = true } }) { Text("About BQ Sqwad Share") }
                    if (BuildConfig.DEBUG) TextButton(onClick = { nav.navigate("debug") }) { Text(stringResource(R.string.debug_ads)) }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun Gated(settings: UserSettings, ads: AdManager, activity: Activity, vm: ShareViewModel, which: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val open = settings.premiumUntil > System.currentTimeMillis()
    if (open) content() else Column(Modifier.padding(16.dp)) {
        Text(stringResource(R.string.unlock_premium))
        Button(onClick = {
            ads.showPremiumRewarded(
                activity,
                onReward = { vm.premiumDay() },
                onUnavailable = {
                    Toast.makeText(context, "No rewarded ad is ready right now. Please try again later.", Toast.LENGTH_LONG).show()
                },
            )
        }) { Text(stringResource(R.string.unlock_premium)) }
    }
}

@Composable
private fun Clone(nav: NavHostController) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.clone), style = MaterialTheme.typography.titleLarge)
        Text("Move selected photos, videos, music, documents, folders and APK installers to another nearby Android phone.")
        Text("This is a file migration tool, not a full phone backup. Android does not allow this app to copy another app's private data, account credentials or system settings.")
        Text("Choose the items first, then connect to the receiving phone. Transfers remain local and require both devices to be nearby.")
        Button(onClick = { nav.navigate("clone-app-picker") }, modifier = Modifier.fillMaxWidth()) {
            Text("Choose apps")
        }
        Button(onClick = { nav.navigate("clone-picker") }, modifier = Modifier.fillMaxWidth()) {
            Text("Choose files")
        }
        Button(onClick = { nav.navigate("send") }, modifier = Modifier.fillMaxWidth()) {
            Text("Find receiving phone")
        }
    }
}

@Composable
private fun Computer(vm: ShareViewModel) {
    val context = LocalContext.current
    var url by remember { mutableStateOf<String?>(null) }
    var selectedUris by remember { mutableStateOf(emptyList<Uri>()) }
    var includeInstaller by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf(vm.newComputerPin()) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        selectedUris = uris
        message = null
    }
    DisposableEffect(vm) {
        onDispose { vm.stopWeb() }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.computer), style = MaterialTheme.typography.titleLarge)
        Text("Choose files to make available to a computer browser on the same Wi-Fi network or your own hotspot.")
        Button(
            onClick = { picker.launch(arrayOf("*/*")) },
            enabled = !sharing,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Select files") }
        Text("${selectedUris.size} file(s) selected")
        SwitchRow("Include BQ Sqwad Share APK files (base and installed splits)", includeInstaller) { includeInstaller = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${stringResource(R.string.pin_label)} $pin", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = {
                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("BQ Sqwad Share access code", pin))
                Toast.makeText(context, "Access code copied.", Toast.LENGTH_SHORT).show()
            }) { Text("Copy code") }
        }
        Button(
            onClick = {
                scope.launch {
                    sharing = true
                    message = "Preparing selected files and starting local sharing…"
                    val result = runCatching {
                        vm.startWebFromUris(selectedUris, pin, includeInstaller)
                    }
                    sharing = false
                    result.fold(
                        { address ->
                            url = "$address/?pin=$pin"
                            message = "Local sharing is ready. Scan the QR code from a computer on this same Wi-Fi or hotspot."
                        },
                        { failure ->
                            url = null
                            message = failure.message ?: "Could not start local sharing."
                        },
                    )
                }
            },
            enabled = !sharing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (sharing) CircularProgressIndicator(modifier = Modifier.size(18.dp))
            else Text("Start local sharing")
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
        url?.let {
            Text(it)
            Image(
                bitmap = qrBitmap(it).asImageBitmap(),
                contentDescription = "QR code for this phone's local sharing page",
                modifier = Modifier.size(220.dp),
            )
            Text("The computer can download the selected files and upload files back to the phone. Uploads are saved in FromComputer and added to transfer history.")
        }
        Text(
            "Use a trusted private Wi-Fi network or your own hotspot. The browser connection uses local HTTP and is not suitable for public Wi-Fi.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(
            onClick = { vm.stopWeb(); url = null; message = "Local sharing stopped."; pin = vm.newComputerPin() },
            enabled = url != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.disconnect)) }
    }
}

private fun clearCacheSafely(directory: File) {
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
private fun Cleaner(vm: ShareViewModel) {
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
private fun Favorites(vm: ShareViewModel) {
    val fav by vm.favorites.collectAsState()
    Column(Modifier.padding(16.dp)) {
        Text(stringResource(R.string.favorites), style = MaterialTheme.typography.titleLarge)
        if (fav.isEmpty()) Text(stringResource(R.string.empty_recent))
        fav.forEach { Text(it.displayName) }
    }
}

@Composable
private fun Chat(vm: ShareViewModel) {
    var text by remember { mutableStateOf("") }
    val connected by vm.nearby.connected.collectAsState()
    val chatReady by vm.chatReadyEndpoints.collectAsState()
    val messages by vm.chatMessages.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.chat), style = MaterialTheme.typography.titleLarge)
        Text(if (connected.isEmpty()) stringResource(R.string.not_found) else "${connected.size} nearby device(s) connected.")
        Text(
            if (chatReady.isEmpty()) {
                "Scan the receiver's QR code before connecting to establish the encrypted chat session. Entering only the six-digit code is enough for file transfer, but not chat."
            } else {
                "Encrypted chat ready with ${chatReady.size} device(s)."
            },
            style = MaterialTheme.typography.bodySmall,
        )
        messages.forEach { message ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (message.outgoing) "You" else message.peer, style = MaterialTheme.typography.labelMedium)
                    Text(message.text)
                }
            }
        }
        androidx.compose.material3.OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(1000) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Message") },
        )
        Button(
            enabled = chatReady.isNotEmpty() && text.isNotBlank(),
            onClick = {
                if (vm.sendTextToConnected(text)) text = ""
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.group_send)) }
    }
}

@Composable
private fun More() {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CompanyIdentityLogo(Modifier.size(64.dp), stringResource(R.string.company))
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("About BQ Sqwad Share", style = MaterialTheme.typography.titleLarge)
                Text("Share photos, videos, music, documents and folders with nearby devices.")
                Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Legal information", style = MaterialTheme.typography.titleMedium)
                Text("Read how we handle information and the terms that apply when you use BQ Sqwad Share.")
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TERMS))) }
                        .onFailure { Toast.makeText(context, "No browser is available to open the Terms of Service.", Toast.LENGTH_LONG).show() }
                }) { Text("Terms of Service") }
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY))) }
                        .onFailure { Toast.makeText(context, "No browser is available to open the Privacy Policy.", Toast.LENGTH_LONG).show() }
                }) { Text("Privacy Policy") }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Contact BQ Sqwad Technologies", style = MaterialTheme.typography.titleMedium)
                Text("For support, privacy questions or feedback, contact our team.")
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:bqsqwadtechnologies@bqsqwadai.com"))) }
                        .onFailure { Toast.makeText(context, "No email app is available on this device.", Toast.LENGTH_LONG).show() }
                }) { Text("Contact support") }
            }
        }
    }
}

@Composable
private fun Debug(ads: AdManager) {
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    Column(Modifier.padding(16.dp)) {
        Text(stringResource(R.string.debug_ads), style = MaterialTheme.typography.titleLarge)
        Text("consent=${ads.consentResolved} canRequest=${adsAllowed}")
        Text("Production placements: Home, History, Settings, More, Storage, Chat, Device Hub, Folder Transfer and Team Sharing banners; native ads for Home, Apps, History, Photos, Videos, Music, Files, Favorites and Team Sharing.")
        Text("Rewarded ad ready=${ads.rewardedLoaded}. App-open and both transfer-completion interstitial formats are preloaded when consent permits.")
        BannerSlot(adsAllowed, AdUnits.HOME_BANNER)
        NativeSlot(adsAllowed, AdUnits.HOME_NATIVE)
    }
}

private fun qrBitmap(text: String): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 512, 512)
    val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    for (x in 0 until 512) for (y in 0 until 512) {
        bmp.setPixel(x, y, if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
    }
    return bmp
}
