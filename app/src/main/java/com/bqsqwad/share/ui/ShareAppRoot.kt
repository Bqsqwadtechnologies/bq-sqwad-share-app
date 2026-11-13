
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

private const val TERMS = "https://bqsqwadtechnologies.github.io/bq-sqwad-share-app/terms.html"
private const val PRIVACY = "https://bqsqwadtechnologies.github.io/bq-sqwad-share-app/privacy.html"

@Composable
fun ShareAppRoot(activity: Activity, vm: ShareViewModel, settings: UserSettings?, ads: AdManager) {
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    val adHistory by vm.history.collectAsState()
    val incomingTransfers by vm.incomingTransferCount.collectAsState()
    var historyAdTrackingReady by remember { mutableStateOf(false) }
    val previousAdTransferStates = remember { mutableMapOf<Long, String>() }
    var lastTransferInterstitialAt by remember { mutableStateOf(0L) }
    LaunchedEffect(adHistory, adsAllowed, settings?.adFreeUntil, incomingTransfers) {
        if (!historyAdTrackingReady) {
            adHistory.forEach { previousAdTransferStates[it.id] = it.status }
            historyAdTrackingReady = true
        } else if (adsAllowed && (settings?.adFreeUntil ?: 0L) <= System.currentTimeMillis()) {
            adHistory.forEach { item ->
                val previous = previousAdTransferStates[item.id]
                if (item.status == "DONE" && previous != "DONE" &&
                    incomingTransfers == 0 &&
                    System.currentTimeMillis() - lastTransferInterstitialAt >= 90_000L &&
                    adHistory.none { it.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE") } &&
                    (previous != null || item.createdAt >= System.currentTimeMillis() - 120_000L)
                ) {
                    delay(2_000L)
                    val stillSafeToShow = adsAllowed &&
                        (settings?.adFreeUntil ?: 0L) <= System.currentTimeMillis() &&
                        incomingTransfers == 0 &&
                        adHistory.none { it.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE") } &&
                        !activity.isFinishing && !activity.isDestroyed
                    if (stillSafeToShow && System.currentTimeMillis() - lastTransferInterstitialAt >= 90_000L) {
                        ads.showTransferComplete(activity, item.displayName.startsWith("outgoing-folder-", ignoreCase = true))
                        lastTransferInterstitialAt = System.currentTimeMillis()
                    }
                }
                previousAdTransferStates[item.id] = item.status
            }
        }
    }
    LaunchedEffect(Unit) {
        // Consent is handled by the UMP flow itself; do not block app access behind a self-declared age prompt.
        runCatching { ads.startConsent(activity) {} }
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
        } else {
            val nav = rememberNavController()
            val adFree = settings.adFreeUntil > System.currentTimeMillis()
            val backStackEntry by nav.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val connectedPeerIds by vm.connectedPeerIds.collectAsState()
            val securePairingReady by vm.chatSessionReady.collectAsState()
            val queuedUris by vm.pendingUris.collectAsState()
            val queuedLocalFiles by vm.pendingLocalFiles.collectAsState()
            val autoSendPending by vm.autoSendPending.collectAsState()
            LaunchedEffect(connectedPeerIds, queuedUris, queuedLocalFiles, autoSendPending) {
                val peer = connectedPeerIds.firstOrNull()
                if (autoSendPending && peer != null && (queuedUris.isNotEmpty() || queuedLocalFiles.isNotEmpty())) {
                    vm.sendQueuedFiles(peer)
                }
            }
            // Pairing completion is shared by both roles. Keep this navigation at the
            // app root so the receiver is redirected too, even after the QR route pops.
            val pairingRoutes = setOf("send", "receive", "scan", "bluetooth", "device-hub")
            LaunchedEffect(securePairingReady, connectedPeerIds, currentRoute) {
                if (securePairingReady && connectedPeerIds.isNotEmpty() && currentRoute in pairingRoutes) {
                    // Keep the connected handshake visible before returning from any pairing entry point.
                    delay(600L)
                    val routeAfterHandshake = nav.currentDestination?.route
                    if (vm.chatSessionReady.value &&
                        vm.connectedPeerIds.value.isNotEmpty() &&
                        routeAfterHandshake in pairingRoutes
                    ) {
                        nav.navigate("home") {
                            popUpTo("home") { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
            }
            val hasActiveTransfers = incomingTransfers > 0 || adHistory.any {
                it.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE")
            }
            LaunchedEffect(currentRoute, adsAllowed, adFree, hasActiveTransfers) {
                val allowAppOpen = currentRoute == "home" && adsAllowed && !adFree && !hasActiveTransfers
                ads.setAppOpenAllowed(allowAppOpen)
                if (allowAppOpen) {
                    delay(2_000L)
                    if (currentRoute == "home" && adsAllowed && !adFree && !hasActiveTransfers) {
                        ads.showAppOpenIfReady(activity)
                    }
                }
            }
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()
            var bannerDismissed by remember(currentRoute) { mutableStateOf(false) }
            // Ads are limited to browsing/information pages; connection and transfer flows stay clear.
            // Only place ads on browsing and informational pages with a suitable format.
            // Pairing, transfers, chat, settings, and the private vault remain ad-free.
            val adVisibleRoutes = setOf(
                "home", "search", "files", "history", "favorites", "storage-intelligence", "more",
                "team-sharing", "settings", "cleaner",
                "library/{section}", "media/{kind}",
            )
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
                                (if (connectedPeerIds.isNotEmpty()) "Send · Already connected" else "Send") to "send",
                                (if (connectedPeerIds.isNotEmpty()) "Receive · Already connected" else "Receive") to "receive",
                                "Bluetooth" to "bluetooth",
                                "Contacts" to "contacts",
                                "Computer/iPhone" to "computer",
                                "Phone Clone" to "clone",
                            ).forEach { (label, route) ->
                                NavigationDrawerItem(
                                    label = { Text(label) },
                                    selected = currentRoute == route,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        if (route in setOf("send", "receive") && connectedPeerIds.isNotEmpty()) {
                                            nav.navigate("home") {
                                                popUpTo("home") { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        } else {
                                            nav.navigate(route) { launchSingleTop = true }
                                        }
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
                            val wideLayout = LocalConfiguration.current.screenWidthDp >= 720
                            val bannerEnabled = !wideLayout && !adFree && adsAllowed && currentRoute in adVisibleRoutes && !bannerDismissed
                            if (bannerEnabled) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    BannerSlot(
                                        enabled = true,
                                        adUnitId = when (currentRoute) {
                                            "history", "settings" -> AdUnits.HISTORY_BANNER
                                            "more" -> AdUnits.MORE_BANNER
                                            "storage-intelligence", "cleaner" -> AdUnits.STORAGE_BANNER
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
                    val wideLayout = LocalConfiguration.current.screenWidthDp >= 720
                    val sideNativeUnit = when (currentRoute) {
                        "search", "files" -> AdUnits.FILES_NATIVE
                        "favorites" -> AdUnits.FAVORITES_NATIVE
                                                "team-sharing" -> AdUnits.TEAM_NATIVE
                        "library/{section}" -> if (backStackEntry?.arguments?.getString("section") == "apps") AdUnits.APPS_NATIVE else AdUnits.FILES_NATIVE
                        "media/{kind}" -> when (backStackEntry?.arguments?.getString("kind")) {
                            "photos" -> AdUnits.PHOTOS_NATIVE
                            "videos" -> AdUnits.VIDEOS_NATIVE
                            else -> AdUnits.MUSIC_NATIVE
                        }
                        else -> null
                    }
                    val sideBannerUnit = when (currentRoute) {
                        "home" -> AdUnits.HOME_BANNER
                        "history", "settings" -> AdUnits.HISTORY_BANNER
                        "more" -> AdUnits.MORE_BANNER
                        "storage-intelligence", "cleaner" -> AdUnits.STORAGE_BANNER
                        else -> null
                    }
                    val sideAdEnabled = wideLayout && !adFree && adsAllowed &&
                        currentRoute in adVisibleRoutes && !bannerDismissed &&
                        (sideNativeUnit != null || sideBannerUnit != null)
                    Row(Modifier.fillMaxSize().padding(adPadding)) {
                        Box(Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        nav,
                        startDestination = "home",
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable("home") { Home(nav, vm, ads, adFree) { scope.launch { drawerState.open() } } }
                        composable("search") { SearchScreen(nav, vm) }
                        composable("clone-picker") { FilesBrowser(nav, vm, initialTab = "files", showCategoryTabs = false, showSearch = false) }
                        composable("clone-app-picker") { FilesBrowser(nav, vm, initialTab = "apps", showCategoryTabs = false, showSearch = false) }
                        composable("files") {
                            AdSupportedBrowsePage(!wideLayout && !adFree && adsAllowed, AdUnits.FILES_NATIVE) {
                                FilesBrowser(nav, vm)
                            }
                        }
                        composable("send") { ConnectPanel(nav, vm, "Send files", autoSendOnConnect = true) }
                        composable("scan") {
                            var joined by remember { mutableStateOf(false) }
                            val secureReady by vm.chatSessionReady.collectAsState()
                            val joinBusy by vm.joinBusy.collectAsState()
                            val joinStatus by vm.joinStatus.collectAsState()
                            val pairingMessage by vm.incomingTransferMessage.collectAsState()
                            val wifiError by vm.wifiDirect.error.collectAsState()
                            val failed = joined && !joinBusy && !secureReady &&
                                (pairingMessage.isNotBlank() || !wifiError.isNullOrBlank())
                            if (joined) {
                                Column(
                                    Modifier.fillMaxSize().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    PairingAnimation(connected = secureReady, failed = failed)
                                    if (!secureReady && !failed) {
                                        Text(joinStatus.ifBlank { "Connecting to the other phone…" })
                                    }
                                    if (failed) {
                                        Text(
                                            pairingMessage.ifBlank { wifiError ?: "Could not establish the secure connection." },
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Button(
                                            onClick = {
                                                vm.stopReceiveSession()
                                                joined = false
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Scan again") }
                                    }
                                }
                                LaunchedEffect(secureReady) {
                                    if (secureReady) {
                                        delay(1_000L)
                                        if (vm.chatSessionReady.value && nav.currentDestination?.route == "scan") {
                                            nav.navigate("home") {
                                                popUpTo("home") { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                }
                            } else {
                                QrScanner(expectedCode = vm.scanCodeCheck.value) { payload ->
                                    val failure = runCatching { vm.joinFromQr(payload) }
                                        .getOrElse { it.localizedMessage?.takeIf(String::isNotBlank)
                                            ?: "Could not start the connection. Please scan again." }
                                    if (failure == null) joined = true
                                    failure
                                }
                            }
                        }
                        composable("receive") { ConnectPanel(nav, vm, "Receive files", autoSendOnConnect = false) }
                        composable("bluetooth") { BluetoothTransferScreen(vm) }
                        composable("contacts") { ContactTransferScreen(nav, vm) }
                        composable("picker") { Picker(nav, vm, ads, adFree) }
                        composable("history") { History(nav, vm, ads, adFree) }
                        composable("outgoing") { History(nav, vm, ads, adFree, "SEND") }
                        composable("incoming") { History(nav, vm, ads, adFree, "RECEIVE") }
                        composable("library/{section}") { entry ->
                            val section = entry.arguments?.getString("section").orEmpty()
                            val unit = if (section == "apps") AdUnits.APPS_NATIVE else AdUnits.FILES_NATIVE
                            AdSupportedBrowsePage(!wideLayout && !adFree && adsAllowed, unit) {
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
                            AdSupportedBrowsePage(!wideLayout && !adFree && adsAllowed, unit) {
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
                        composable("favorites") { AdSupportedBrowsePage(!wideLayout && !adFree && adsAllowed, AdUnits.FAVORITES_NATIVE) { Favorites(vm) } }
                        composable("chat") { Chat(vm) }
                        composable("team-sharing") {
                            AdSupportedBrowsePage(!wideLayout && !adFree && adsAllowed, AdUnits.TEAM_NATIVE) {
                                TeamSharingScreen(vm)
                            }
                        }
                        composable("more") { More() }
                        composable("debug") { Debug(ads) }
                    }
                        }
                        if (sideAdEnabled) {
                            Column(
                                Modifier.width(336.dp).fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.Top,
                            ) {
                                if (sideBannerUnit != null) {
                                    BannerSlot(enabled = true, adUnitId = sideBannerUnit, modifier = Modifier.width(320.dp))
                                } else if (sideNativeUnit != null) {
                                    NativeSlot(enabled = true, adUnitId = sideNativeUnit, modifier = Modifier.width(320.dp))
                                }
                                IconButton(onClick = { bannerDismissed = true }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss advertisement")
                                }
                            }
                        }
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
                        Text(if (locationEnabled) "On · required for Wi-Fi Direct discovery on older Android" else "Off · older Android needs this for Wi-Fi Direct discovery", style = MaterialTheme.typography.bodySmall)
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
                "Android controls these switches. BQ Sqwad Share uses native Wi-Fi Direct for local device discovery and encrypted file transfers.",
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
    val pageLabels = listOf("Apps", "Music", "Photos", "Contacts", "Files", "Videos", "Sent", "Received", "Storage")
    val pageIcons = listOf(
        Icons.Filled.Apps,
        Icons.Filled.MusicNote,
        Icons.Filled.PhotoLibrary,
        Icons.Filled.PersonAdd,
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
    var selectedHomePages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val context = LocalContext.current
    val homeHaptics = LocalHapticFeedback.current
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    val transferHistory by vm.history.collectAsState()
    val connectedPeers by vm.connectedPeerIds.collectAsState()
    val incomingCount by vm.incomingTransferCount.collectAsState()
    val queuedHomeUris by vm.pendingUris.collectAsState()
    val queuedHomeFiles by vm.pendingLocalFiles.collectAsState()
    val selectedTransferUris by vm.selectedTransferUris.collectAsState()
    val selectedTransferFiles by vm.selectedTransferFiles.collectAsState()
    val selectedTransferCount = selectedTransferUris.size + selectedTransferFiles.size
    val selectedTransferBytes by vm.selectedTransferBytes.collectAsState()
    val activeOutgoing = transferHistory.filter { it.direction.equals("SEND", true) && it.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE", "PAUSED") }
    val outgoingCount = activeOutgoing.size
    val activeIncoming = transferHistory.filter { it.direction.equals("RECEIVE", true) && it.status == "RECEIVING" }
    val remainingSendBytes = activeOutgoing.sumOf { (it.bytes - it.bytesDone).coerceAtLeast(0L) }

    LaunchedEffect(context) {
        try {
            installedApps = withContext(Dispatchers.IO) {
                MediaRepository.loadApps(context)
                    .distinctBy { it.packageName }
                    .sortedWith(compareBy<ShareAppItem> { it.isSystem }.thenBy { it.label.lowercase() })
            }
            selectedApps = emptySet()
        } catch (failure: kotlinx.coroutines.CancellationException) {
            throw failure
        } catch (failure: Exception) {
            installedApps = emptyList()
            selectedApps = emptySet()
            Toast.makeText(context, "Installed apps could not be loaded on this device.", Toast.LENGTH_LONG).show()
        }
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
                    val transferCount = when (index) { 6 -> outgoingCount; 7 -> incomingCount; else -> 0 }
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
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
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
                                Text("Apps on this device", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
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
                                        scope.launch {
                                            val appBundles = withContext(Dispatchers.IO) {
                                                chosen.mapNotNull { app ->
                                                    val apkFiles = app.apkPaths.map(::File).filter { it.isFile && it.canRead() }
                                                    if (apkFiles.isEmpty()) return@mapNotNull null
                                                    val safeName = app.packageName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                                    val bundle = File(context.cacheDir, "outgoing-$safeName.apks")
                                                    runCatching {
                                                        ZipOutputStream(bundle.outputStream().buffered()).use { zip ->
                                                            apkFiles.forEachIndexed { index, apk ->
                                                                val entryName = if (index == 0) "base.apk" else "splits/${apk.name}"
                                                                zip.putNextEntry(ZipEntry(entryName))
                                                                apk.inputStream().buffered().use { input -> input.copyTo(zip) }
                                                                zip.closeEntry()
                                                            }
                                                        }
                                                    }.getOrNull()?.let { bundle.takeIf { it.isFile && it.length() > 0L } }
                                                }
                                            }
                                            if (appBundles.isEmpty()) {
                                                Toast.makeText(context, "The selected apps do not have readable APK files.", Toast.LENGTH_LONG).show()
                                            } else {
                                                // One archive per selected app keeps split APKs together as one transfer.
                                                vm.queueLocalFiles(appBundles, autoSend = true)
                                                selectedApps = emptySet()
                                                if (connectedPeers.isEmpty()) {
                                                    nav.navigate("send") { launchSingleTop = true }
                                                }
                                            }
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
                                val userApps = installedApps.filterNot { it.isSystem }
                                val systemApps = installedApps.filter { it.isSystem }
                                val receivedNotInstalled = transferHistory
                                    .filter { it.direction.equals("RECEIVE", true) && it.status != "DELETED" }
                                    .filter { it.localPath?.let { path -> File(path).let { file -> file.isFile && file.canRead() && file.extension.lowercase() in setOf("apk", "apks") } } == true }
                                    .distinctBy { it.localPath }
                                    .filter { received ->
                                        val appLabel = received.displayName.removeSuffix(".apks").removeSuffix(".apk")
                                        installedApps.none { it.label.equals(appLabel, ignoreCase = true) }
                                    }
                                if (receivedNotInstalled.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "received-apks-heading") {
                                        Text("Received apps · Not installed", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                                    }
                                    items(receivedNotInstalled, key = { "received-apk:" + it.id }) { received ->
                                        Column(Modifier.fillMaxWidth().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Filled.PhoneAndroid, contentDescription = "Received app", modifier = Modifier.size(38.dp))
                                            Text(received.displayName.removeSuffix(".apk").removeSuffix(".apks").removePrefix("outgoing-"), style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                            Text("Not installed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            TextButton(onClick = {
                                                val receivedFile = received.localPath?.let(::File)
                                                if (receivedFile != null && receivedFile.extension.equals("apks", true)) installReceivedAppBundle(context, receivedFile)
                                                else openReceivedFile(context, received)
                                            }) { Text("Install") }
                                        }
                                    }
                                }
                                if (userApps.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "user-apps-heading") {
                                        Text("Installed apps", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                                    }
                                }
                                items(userApps, key = { it.packageName }) { app ->
                                    val isSelected = app.packageName in selectedApps
                                    val appIcon = remember(app.packageName) {
                                        runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap().asImageBitmap() }.getOrNull()
                                    }
                                    Column(
                                        Modifier.fillMaxWidth().animateContentSize().combinedClickable(
                                            onClick = {
                                                selectedApps = if (isSelected) selectedApps - app.packageName else selectedApps + app.packageName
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
                                        Text(
                                            "Installed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                        )
                                        Text(
                                            "Long press to send",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        )
                                    }
                                }
                                if (systemApps.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "system-apps-heading") {
                                        Text("System apps", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, top = 12.dp))
                                    }
                                    items(systemApps, key = { it.packageName }) { app ->
                                        val isSelected = app.packageName in selectedApps
                                        val appIcon = remember(app.packageName) {
                                            runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap().asImageBitmap() }.getOrNull()
                                        }
                                        Column(
                                            Modifier.fillMaxWidth().animateContentSize().combinedClickable(
                                                onClick = { selectedApps = if (isSelected) selectedApps - app.packageName else selectedApps + app.packageName },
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
                                                if (isSelected) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = androidx.compose.ui.graphics.Color(0xFF1976D2), modifier = Modifier.size(20.dp))
                                            }
                                            Text(app.label, style = MaterialTheme.typography.labelSmall, maxLines = 2, minLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                            Text("System app", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Long press to send", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                        }
                                    }
                                }
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    DismissibleNativeSlot(
                                        showAd = !adFree && adsAllowed,
                                        adUnitId = AdUnits.HOME_NATIVE,
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> MediaLibraryScreen(initialKind = "music", compact = true, activePage = pagerState.currentPage == page, nav = nav, vm = vm, onSelectionChanged = { selected -> selectedHomePages = if (selected) selectedHomePages + page else selectedHomePages - page })
                2 -> MediaLibraryScreen(initialKind = "photos", compact = true, activePage = pagerState.currentPage == page, nav = nav, vm = vm, onSelectionChanged = { selected -> selectedHomePages = if (selected) selectedHomePages + page else selectedHomePages - page })
                3 -> ContactTransferScreen(nav, vm)
                4 -> FilesBrowser(nav, vm, initialTab = "files", showCategoryTabs = false, showSearch = false, onSelectionChanged = { selected -> selectedHomePages = if (selected) selectedHomePages + page else selectedHomePages - page })
                5 -> MediaLibraryScreen(initialKind = "videos", compact = true, activePage = pagerState.currentPage == page, nav = nav, vm = vm, onSelectionChanged = { selected -> selectedHomePages = if (selected) selectedHomePages + page else selectedHomePages - page })
                6 -> FilesBrowser(nav, vm, initialTab = "sent", showCategoryTabs = false, showSearch = false, onSelectionChanged = { selected -> selectedHomePages = if (selected) selectedHomePages + page else selectedHomePages - page })
                7 -> FilesBrowser(nav, vm, initialTab = "received", showCategoryTabs = false, showSearch = false, onSelectionChanged = { selected -> selectedHomePages = if (selected) selectedHomePages + page else selectedHomePages - page })
                else -> StorageIntelligenceScreen(onOpenCleaner = { nav.navigate("cleaner") }, compact = true)
            }
            }
            if (activeIncoming.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeIncoming.take(3).forEach { item ->
                        Card(Modifier.fillMaxWidth().clickable { nav.navigate("incoming") { launchSingleTop = true } }) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TransferItemIcon(item)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text("Receiving · ${MediaRepository.formatBytes(item.bytesDone)} of ${MediaRepository.formatBytes(item.bytes)}", style = MaterialTheme.typography.bodySmall)
                                    val progress = if (item.bytes > 0L) (item.bytesDone.toFloat() / item.bytes.toFloat()).coerceIn(0f, 1f) else 0f
                                    LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
            HomeConnectionDock(
                remainingSendBytes = remainingSendBytes,
                selectedCount = selectedTransferCount,
                selectedBytes = selectedTransferBytes,
                onSendSelected = {
                    vm.sendSelectedTransferItems(autoSend = true)
                    if (connectedPeers.isNotEmpty()) nav.navigate("home") { launchSingleTop = true }
                    else nav.navigate("send") { launchSingleTop = true }
                },
                onClearSelection = { vm.clearSelectedTransferItems() },
                outgoingCount = outgoingCount,
                incomingCount = incomingCount,
                onSend = {
                    if (connectedPeers.isNotEmpty()) nav.navigate("picker") { launchSingleTop = true }
                    else nav.navigate("send") { launchSingleTop = true }
                },
                onReceive = {
                    if (connectedPeers.isNotEmpty()) nav.navigate("home") { launchSingleTop = true }
                    else nav.navigate("receive") { launchSingleTop = true }
                },
                onOutgoing = { nav.navigate("outgoing") { launchSingleTop = true } },
                onIncoming = { nav.navigate("incoming") { launchSingleTop = true } },
                connected = connectedPeers.isNotEmpty(),
                onDisconnect = { vm.disconnectWifiDirect() },
                visible = selectedTransferCount > 0 || (selectedHomePages.isEmpty() && queuedHomeUris.isEmpty() && queuedHomeFiles.isEmpty()),
            )
        }
        // Home's native placement is appended after the installed-app grid so it never
        // overlays app icons or blocks the Home page from opening.
    }
}

@Composable
private fun HomeConnectionDock(
    remainingSendBytes: Long,
    selectedCount: Int,
    selectedBytes: Long,
    onSendSelected: () -> Unit,
    onClearSelection: () -> Unit,
    outgoingCount: Int,
    incomingCount: Int,
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onOutgoing: () -> Unit,
    onIncoming: () -> Unit,
    connected: Boolean,
    onDisconnect: () -> Unit,
    visible: Boolean = true,
) {
    if (!visible && !connected && selectedCount == 0) return
    var actionsExpanded by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 0.dp, top = 4.dp).animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (selectedCount > 0) {
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("$selectedCount selected", style = MaterialTheme.typography.titleSmall)
                        Text(MediaRepository.formatBytes(selectedBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = onSendSelected) {
                        Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(if (connected) "SEND" else "CONNECT & SEND")
                    }
                    androidx.compose.material3.IconButton(onClick = onClearSelection) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear selection")
                    }
                }
            }
        }
        if (connected) {
            TransferPulseStatus(remainingSendBytes, outgoingCount, incomingCount, onOutgoing, onIncoming)
            // Once paired, remove the center logo and Receive control. Keep only Send.
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    Modifier.size(48.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .clickable(onClick = onSend),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = "Send files to connected phone",
                        modifier = Modifier.size(32.dp),
                        tint = androidx.compose.ui.graphics.Color.White,
                    )
                }
                Text("Send", style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = onDisconnect) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Disconnect")
                }
            }
        } else if (visible) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (actionsExpanded) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            Modifier.size(48.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable {
                                    actionsExpanded = false
                                    onSend()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Send — connect to another phone",
                                modifier = Modifier.size(32.dp),
                                tint = androidx.compose.ui.graphics.Color.White,
                            )
                        }
                        Text("Send", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Box(
                    Modifier.size(58.dp).clickable { actionsExpanded = !actionsExpanded },
                    contentAlignment = Alignment.Center,
                ) {
                    BrandLogo(Modifier.size(54.dp), stringResource(R.string.app_name))
                }
                if (actionsExpanded) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            Modifier.size(48.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable {
                                    actionsExpanded = false
                                    onReceive()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Receive — connect to another phone",
                                modifier = Modifier.size(32.dp),
                                tint = androidx.compose.ui.graphics.Color.White,
                            )
                        }
                        Text("Receive", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Text(
                if (actionsExpanded) "Tap the logo to close" else "Tap the logo to connect devices",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TransferPulseStatus(
    remainingSendBytes: Long,
    outgoingCount: Int,
    incomingCount: Int,
    onOutgoing: () -> Unit,
    onIncoming: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "transfer-pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            tween(1_050, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "transfer-pulse-scale",
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransferGlowCircle(
            Modifier.weight(1f),
            outgoingCount.toString(),
            (if (outgoingCount == 1) "1 file left" else "$outgoingCount files left") +
                " · " + MediaRepository.formatBytes(remainingSendBytes),
            pulse,
            onClick = onOutgoing,
        )
        TransferGlowCircle(Modifier.weight(1f), incomingCount.toString(), "Receive", pulse, onClick = onIncoming)
    }
}

@Composable
private fun TransferGlowCircle(
    modifier: Modifier,
    value: String,
    label: String,
    pulse: Float,
    onClick: () -> Unit,
) {
    Box(modifier.height(78.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        val primary = MaterialTheme.colorScheme.primary
        // Three complete blue rings create the soft, layered glow requested for active transfers.
        // This composable only exists while a send or receive is active, so the pulse stops on completion.
        androidx.compose.material3.CircularProgressIndicator(
            progress = { 1f },
            modifier = Modifier.size(78.dp).graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.16f },
            color = primary,
            strokeWidth = 3.dp,
        )
        androidx.compose.material3.CircularProgressIndicator(
            progress = { 1f },
            modifier = Modifier.size(68.dp).graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.34f },
            color = primary,
            strokeWidth = 2.5.dp,
        )
        androidx.compose.material3.CircularProgressIndicator(
            progress = { 1f },
            modifier = Modifier.size(58.dp).graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.88f },
            color = primary,
            strokeWidth = 2.5.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun PairingAnimation(connected: Boolean, failed: Boolean) {
    val transition = rememberInfiniteTransition(label = "pairing-characters")
    val step by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(260, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "walking-steps",
    )
    val handshakeMotion by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(180, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "handshake-motion",
    )
    val nodMotion by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "connected-nod",
    )
    val approach by animateFloatAsState(
        targetValue = if (connected) 22f else 66f,
        animationSpec = tween(durationMillis = if (connected) 700 else 350),
        label = "characters-approach",
    )
    val joinProgress by animateFloatAsState(
        targetValue = if (connected) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "handshake-reach",
    )
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.onSurface

    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            androidx.compose.foundation.Canvas(
                Modifier.fillMaxWidth().height(184.dp),
            ) {
                val u = density
                val midX = size.width / 2f
                val bodyW = 54f * u
                val bodyH = 88f * u
                val bodyY = size.height * 0.30f
                val centerGap = approach * u
                val leftX = midX - centerGap - bodyW / 2f
                val rightX = midX + centerGap + bodyW / 2f
                val walkOffset = if (connected || failed) 0f else step * 4f * u
                val shake = if (connected) handshakeMotion * 2.4f * u else 0f
                val nod = if (connected) nodMotion * 1.8f * u else 0f

                fun drawCharacter(centerX: Float, isLeft: Boolean) {
                    val left = centerX - bodyW / 2f
                    val top = bodyY + nod
                    val bodyTop = Offset(left, top)
                    val bodySize = Size(bodyW, bodyH)
                    drawRoundRect(
                        color = surface,
                        topLeft = bodyTop,
                        size = bodySize,
                        cornerRadius = CornerRadius(13f * u, 13f * u),
                    )
                    drawRoundRect(
                        color = primary,
                        topLeft = bodyTop,
                        size = bodySize,
                        cornerRadius = CornerRadius(13f * u, 13f * u),
                        style = Stroke(width = 3f * u),
                    )
                    drawRoundRect(
                        color = outline,
                        topLeft = Offset(centerX - 8f * u, top + 7f * u),
                        size = Size(16f * u, 2.8f * u),
                        cornerRadius = CornerRadius(2f * u, 2f * u),
                    )

                    val faceY = top + 42f * u
                    val eyeShift = 0f
                    drawCircle(ink, radius = 2.8f * u, center = Offset(centerX - 9f * u, faceY + eyeShift))
                    drawCircle(ink, radius = 2.8f * u, center = Offset(centerX + 9f * u, faceY + eyeShift))
                    drawLine(
                        color = primary,
                        start = Offset(centerX - 7f * u, faceY + 10f * u),
                        end = Offset(centerX + 7f * u, faceY + 10f * u),
                        strokeWidth = 2.6f * u,
                        cap = StrokeCap.Round,
                    )

                    val shoulderY = top + 57f * u
                    val innerEdge = if (isLeft) left + bodyW else left
                    val sign = if (isLeft) 1f else -1f
                    val shoulder = Offset(innerEdge, shoulderY)
                    val elbow = if (joinProgress > 0f) {
                        Offset(innerEdge + sign * (17f * u + 10f * u * joinProgress), shoulderY + 3f * u - shake)
                    } else {
                        Offset(innerEdge + sign * 8f * u, shoulderY + 19f * u + walkOffset)
                    }
                    val hand = if (joinProgress > 0f) {
                        Offset(
                            if (isLeft) midX - 1.5f * u else midX + 1.5f * u,
                            shoulderY + 4f * u - shake,
                        )
                    } else {
                        Offset(innerEdge + sign * 9f, shoulderY + 27f * u + walkOffset)
                    }
                    drawLine(primary, shoulder, elbow, strokeWidth = 5f * u, cap = StrokeCap.Round)
                    drawLine(primary, elbow, hand, strokeWidth = 5f * u, cap = StrokeCap.Round)
                    drawCircle(primary, radius = 4.2f * u, center = hand)

                    val legY = top + bodyH
                    val legSwing = if (connected || failed) 0f else walkOffset
                    drawLine(
                        primary,
                        Offset(centerX - 13f * u, legY - 1f * u),
                        Offset(centerX - 17f * u - legSwing, legY + 19f * u),
                        strokeWidth = 5f * u,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        primary,
                        Offset(centerX + 13f * u, legY - 1f),
                        Offset(centerX + 17f * u + legSwing, legY + 19f * u),
                        strokeWidth = 5f * u,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        ink,
                        Offset(centerX - 21f * u - legSwing, legY + 19f * u),
                        Offset(centerX - 12f * u - legSwing, legY + 19f * u),
                        strokeWidth = 4f * u,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        ink,
                        Offset(centerX + 12f * u + legSwing, legY + 19f * u),
                        Offset(centerX + 21f * u + legSwing, legY + 19f * u),
                        strokeWidth = 4f * u,
                        cap = StrokeCap.Round,
                    )
                }

                drawCharacter(leftX, isLeft = true)
                drawCharacter(rightX, isLeft = false)
                if (connected) {
                    drawCircle(
                        color = primary,
                        radius = 5f * u,
                        center = Offset(midX, bodyY + 57f * u + nod - shake),
                    )
                }
            }
            when {
                connected -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = primary)
                    Text("Connected", color = primary, style = MaterialTheme.typography.titleMedium)
                }
                failed -> Text("Connection interrupted", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                else -> Text("Walking to connect…", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                if (connected) "Secure link established. Opening Home on both phones."
                else if (failed) "Check Wi-Fi and scan the current code again."
                else "Keep both phones close while they meet and pair.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun nearbyPermissionGranted(context: Context): Boolean = runCatching {
    val permission = if (android.os.Build.VERSION.SDK_INT >= 33) {
        android.Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        android.Manifest.permission.ACCESS_FINE_LOCATION
    }
    context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}.getOrDefault(false)

private fun wifiEnabled(context: Context): Boolean = runCatching {
    (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
}.getOrDefault(false)

private fun locationServicesEnabled(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    if (android.os.Build.VERSION.SDK_INT >= 28) manager.isLocationEnabled
    else manager.isProviderEnabled(LocationManager.GPS_PROVIDER) || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
}.getOrDefault(false)

@Composable
private fun ConnectPanel(nav: NavHostController, vm: ShareViewModel, title: String, autoSendOnConnect: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    // Observe Navigation Compose's back stack. Pairing can finish while the QR
    // scanner is being popped, so reading currentBackStackEntry only once can
    // miss the send/receive destination and leave the UI on the connecting panel.
    val activeBackStackEntry by nav.currentBackStackEntryAsState()
    val activeRoute = activeBackStackEntry?.destination?.route
    val qr by vm.pairingQr.collectAsState()
    val hostBusy by vm.hostBusy.collectAsState()
    val joinBusy by vm.joinBusy.collectAsState()
    val joinStatus by vm.joinStatus.collectAsState()
    val expiresAt by vm.receiveExpiresAt.collectAsState()
    val secureReady by vm.chatSessionReady.collectAsState()
    val scanned by vm.scannedReceiveCode.collectAsState()
    val message by vm.incomingTransferMessage.collectAsState()
    val wifiError by vm.wifiDirect.error.collectAsState()
    val connectedPeers by vm.connectedPeerIds.collectAsState()
    val queuedUris by vm.pendingUris.collectAsState()
    val queuedFiles by vm.pendingLocalFiles.collectAsState()
    val autoSend by vm.autoSendPending.collectAsState()
    var permissionsOk by remember { mutableStateOf(AppPermissions.connectionGranted(context)) }
    var nearbyGranted by remember { mutableStateOf(nearbyPermissionGranted(context)) }
    var wifiIsEnabled by remember { mutableStateOf(wifiEnabled(context)) }
    var locationIsEnabled by remember { mutableStateOf(locationServicesEnabled(context)) }
    val locationRequired = android.os.Build.VERSION.SDK_INT <= 32
    val locationOk = !locationRequired || locationIsEnabled
    var hotspotIsActive by remember { mutableStateOf(vm.wifiDirect.isHotspotActive()) }
    var remainingSeconds by remember { mutableStateOf(0L) }
    val connectivityAdvice = remember(wifiIsEnabled, locationIsEnabled, hotspotIsActive, nearbyGranted) {
        ConnectivityAdvisor.evaluate(
            ConnectivitySnapshot(
                android.os.Build.VERSION.SDK_INT,
                wifiIsEnabled,
                hotspotIsActive,
                locationIsEnabled,
                nearbyGranted,
            ),
            if (autoSendOnConnect) ConnectionRole.HOST else ConnectionRole.JOINER,
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                permissionsOk = AppPermissions.connectionGranted(context)
                nearbyGranted = nearbyPermissionGranted(context)
                wifiIsEnabled = wifiEnabled(context)
                locationIsEnabled = locationServicesEnabled(context)
                hotspotIsActive = vm.wifiDirect.isHotspotActive()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionsOk = AppPermissions.connectionGranted(context)
    }

    // Only the Send screen advertises a session. Receive must never create a competing host.
    LaunchedEffect(permissionsOk, locationOk, autoSendOnConnect) {
        if (autoSendOnConnect && permissionsOk && locationOk && scanned.isBlank() && !secureReady && !joinBusy &&
            (qr.isBlank() || expiresAt <= System.currentTimeMillis())
        ) vm.startSendSession()
    }
    LaunchedEffect(expiresAt) {
        while (expiresAt > 0L) {
            remainingSeconds = ((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
            if (remainingSeconds <= 0L) { vm.expireReceiveSessionIfNeeded(); break }
            delay(1000L)
        }
    }
    DisposableEffect(nav) {
        onDispose {
            val route = nav.currentBackStackEntry?.destination?.route
            if (!vm.chatSessionReady.value && route !in setOf("scan", "picker", "receive", "send", "chat", "history")) {
                vm.stopReceiveSession()
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        connectivityAdvice.filter { it.action != SettingsAction.APP_PERMISSIONS }.forEach { advice ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(advice.message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                if (advice.action != SettingsAction.NONE) {
                    Button(onClick = {
                        when (advice.action) {
                            SettingsAction.WIFI -> context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                            SettingsAction.LOCATION -> context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            SettingsAction.APP_PERMISSIONS -> {
                                val missing = AppPermissions.missingConnection(context)
                                if (missing.isNotEmpty()) permissionLauncher.launch(missing)
                            }
                            SettingsAction.NONE -> Unit
                        }
                    }) {
                        Text(when (advice.action) {
                            SettingsAction.WIFI -> "Turn on Wi-Fi"
                            SettingsAction.LOCATION -> "Turn on Location"
                            SettingsAction.APP_PERMISSIONS -> "Allow nearby devices"
                            SettingsAction.NONE -> "Settings"
                        })
                    }
                }
            }
        }
        when {
            autoSendOnConnect && !locationOk -> {
                Text("Turn on Location using the control above to display your unique connection QR code.")
            }
            !autoSendOnConnect && (!wifiIsEnabled || !locationOk) -> {
                Text(if (locationRequired) "Turn on Wi-Fi and Location using the controls above before opening the scanner." else "Turn on Wi-Fi using the control above before opening the scanner.")
            }
            !permissionsOk -> {
                Text("Android requires Nearby devices access so BQ Sqwad Share can establish the local phone-to-phone connection.")
                Button(onClick = {
                    val missing = AppPermissions.missingConnection(context)
                    if (missing.isNotEmpty()) permissionLauncher.launch(missing) else permissionsOk = true
                }) { Text("Allow connection permission") }
                TextButton(onClick = { MediaPermissions.openAppSettings(context) }) { Text("Open Settings") }
            }
            secureReady -> {
                PairingAnimation(connected = true, failed = false)
                Text("Connected securely. Returning to Home…", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
            scanned.isNotBlank() -> {
                val failed = !joinBusy && !secureReady &&
                    (message.isNotBlank() || !wifiError.isNullOrBlank())
                PairingAnimation(connected = false, failed = failed)
                Text(
                    if (failed) "Connection failed" else joinStatus.ifBlank { "Connecting to the other phone…" },
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (failed) {
                    Text(
                        message.ifBlank { wifiError ?: "The secure data connection could not be established. Scan again." },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = {
                        vm.stopReceiveSession()
                        nav.navigate("scan") { launchSingleTop = true }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Scan again") }
                } else {
                    Text("Keep both phones close while they securely pair.")
                }
            }
            joinBusy -> {
                PairingAnimation(connected = false, failed = false)
                Text(joinStatus.ifBlank { "Connecting..." })
            }
            qr.isNotBlank() && autoSendOnConnect -> {
                val bitmap = remember(qr) { runCatching { qrBitmap(qr).asImageBitmap() }.getOrNull() }
                Text("Let the other phone scan this code", style = MaterialTheme.typography.bodyMedium)
                Card(Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (bitmap != null) {
                            Image(bitmap = bitmap, contentDescription = "Connection QR code", modifier = Modifier.size(QR_SIZE))
                        } else {
                            Text("The connection QR could not be rendered. Generate a fresh code and try again.", color = MaterialTheme.colorScheme.error)
                            Button(onClick = { vm.startSendSession() }) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Text("Generate QR again")
                            }
                        }
                        Text("CONNECTION CODE", style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Text(vm.sessionCode, style = MaterialTheme.typography.headlineLarge)
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("BQ Sqwad Share connection code", vm.sessionCode))
                                Toast.makeText(context, "Connection code copied.", Toast.LENGTH_SHORT).show()
                            }) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy connection code") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("Expires in %02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60), style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = { vm.startSendSession() }) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh QR code") }
                        }
                    }
                }
            }
            hostBusy -> {
                CircularProgressIndicator()
                Text("Preparing the connection...")
            }
            else -> {
                if (autoSendOnConnect) {
                    if (!locationOk) {
                        Text("Turn on Location using the control above to prepare your connection.")
                    } else {
                        Text("Preparing your unique connection QR code…")
                        Button(onClick = { vm.startSendSession() }, enabled = permissionsOk && !hostBusy) {
                            Text("Generate connection QR")
                        }
                    }
                } else {
                    Text("Ready to receive files")
                    Text(if (locationRequired) "Turn on Wi-Fi and Location, then scan the QR code displayed on the sending phone." else "Turn on Wi-Fi, then scan the QR code displayed on the sending phone.")
                    if (!wifiIsEnabled || !locationOk) {
                        Text(if (locationRequired) "Use the Wi-Fi and Location controls above, then open the scanner." else "Use the Wi-Fi control above, then open the scanner.")
                    }
                    if (wifiIsEnabled && locationOk && permissionsOk) {
                        Button(onClick = { nav.navigate("scan") }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                            Text("Open QR scanner")
                        }
                    }
                }
            }
        }
        // Do not surface stale Wi-Fi errors while a host session is being prepared
        // or after a valid QR payload has been generated. A real failure remains visible
        // once preparation has stopped and no QR code is available.
        if (qr.isBlank() && !hostBusy) {
            (message.takeIf { it.isNotBlank() } ?: wifiError)?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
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
    val connected by vm.connectedPeerIds.collectAsState()
    var confirmGroupSend by remember { mutableStateOf(false) }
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
                            vm.record(app.first + ".apk", "application/vnd.android.package-archive", 0, "SEND", "Wi-Fi Direct device", null)
                        })
                    }
                }
            }
            "clip" -> {
                var text by remember { mutableStateOf("") }
                androidx.compose.material3.OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.clipboard)) })
                Button(onClick = {
                    val id = vm.connectedPeerIds.value.firstOrNull()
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
                Toast.makeText(ctx, "Connect to the other phone over Wi-Fi Direct first, then send the selected files.", Toast.LENGTH_LONG).show()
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
private fun TransferItemIcon(item: TransferEntity) {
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

private fun loadTransferAppIcon(context: Context, item: TransferEntity): androidx.compose.ui.graphics.ImageBitmap? {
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

@Composable
private fun History(
    nav: NavHostController,
    vm: ShareViewModel,
    ads: AdManager,
    adFree: Boolean,
    directionFilter: String? = null,
) {
    val adsAllowed by ads.canRequestAdsState.collectAsState()
    val allHistory by vm.history.collectAsState()
    val history = allHistory.filter { directionFilter == null || it.direction.equals(directionFilter, true) }
    val connected by vm.connectedPeerIds.collectAsState()
    var retryItem by remember { mutableStateOf<TransferEntity?>(null) }
    Scaffold { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp)) {
            item {
                val queuedCount = history.count { it.direction.equals("SEND", true) && it.status == "QUEUED" }
                val activeCount = history.count { it.direction.equals("SEND", true) && it.status == "SENDING" }
                val waitingCount = history.count { it.direction.equals("SEND", true) && it.status == "WAITING_FOR_DEVICE" }
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            when (directionFilter) {
                                "SEND" -> "Outgoing transfers"
                                "RECEIVE" -> "Incoming transfers"
                                else -> "Transfer activity"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (directionFilter == null || directionFilter == "SEND") {
                            Text("$activeCount transferring · $queuedCount queued · $waitingCount waiting to retry")
                        }
                        Text("Files are queued and sent one at a time to keep the direct connection reliable.", style = MaterialTheme.typography.bodySmall)
                        if (connected.isNotEmpty()) {
                            OutlinedButton(onClick = { nav.navigate("picker") }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Text("Send more files")
                            }
                        }
                    }
                }
            }
            itemsIndexed(history, key = { _, it -> it.id }) { index, item ->
                if (index == 6) DismissibleNativeSlot(LocalConfiguration.current.screenWidthDp < 720 && !adFree && adsAllowed, AdUnits.HISTORY_NATIVE)
                Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TransferItemIcon(item)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                                Text("${item.status} · ${MediaRepository.formatBytes(item.bytesDone)} / ${MediaRepository.formatBytes(item.bytes)}", style = MaterialTheme.typography.bodySmall)
                                if (item.status in setOf("SENDING", "RECEIVING")) {
                                    val progress = if (item.bytes > 0L) (item.bytesDone.toFloat() / item.bytes.toFloat()).coerceIn(0f, 1f) else 0f
                                    LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        Text("Device: ${if (item.peerName == "wifi-direct-peer") "Wi-Fi Direct device" else item.peerName}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { vm.toggleFavorite(item) }) { Text(stringResource(R.string.favorites)) }
                            if (item.direction.equals("SEND", true) &&
                                item.status in setOf("SENDING", "QUEUED")
                            ) {
                                TextButton(onClick = { vm.pauseTransfer(item) }) { Text("Pause") }
                            }
                            if (item.direction.equals("SEND", true) && item.status == "PAUSED") {
                                TextButton(onClick = { retryItem = item }) { Text("Resume") }
                            }
                            if (item.direction.equals("SEND", true) &&
                                item.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE", "PAUSED")
                            ) {
                                TextButton(onClick = { vm.cancelTransfer(item) }) { Text("Cancel") }
                            }
                            if (item.direction.equals("RECEIVE", true) && item.status == "RECEIVING") {
                                TextButton(onClick = { vm.pauseIncomingTransfer(item) }) { Text("Pause") }
                                TextButton(onClick = { vm.rejectIncomingTransfer(item) }) { Text("Reject") }
                            }
                            if (item.direction.equals("RECEIVE", true) && item.status == "PAUSED") {
                                TextButton(onClick = { vm.resumeIncomingTransfer(item) }) { Text("Resume") }
                                TextButton(onClick = { vm.rejectIncomingTransfer(item) }) { Text("Reject") }
                            }
                            if (item.direction.equals("RECEIVE", true) && item.status == "DONE") {
                                TextButton(onClick = { vm.permanentlyDelete(item) }) { Text("Delete file") }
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
                            val label = "Wi-Fi Direct device"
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
    val connectedDevices by vm.connectedPeerIds.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                BrandLogo(Modifier.size(48.dp), stringResource(R.string.app_name))
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Transfer", style = MaterialTheme.typography.titleMedium)
                    Text("Wi-Fi Direct file sharing and connected-device transfers")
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
                            val deviceName = "Wi-Fi Direct device"
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(deviceName, style = MaterialTheme.typography.titleSmall)
                                    Text("Connected securely for this session", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { vm.disconnectWifiDirect() }) { Text("Disconnect") }
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        BrandLogo(Modifier.size(56.dp), "BQ Sqwad Share app logo")
                    }
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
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
                        runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                            .onFailure { Toast.makeText(ctx, "Android accessibility settings are unavailable on this device.", Toast.LENGTH_LONG).show() }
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
                    Text("Watch one rewarded video to unlock 24 hours without ads.")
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
                    TextButton(onClick = {
                        runCatching { ads.privacyOptions(activity) }
                            .onFailure { Toast.makeText(ctx, "Privacy options are not available right now.", Toast.LENGTH_LONG).show() }
                    }) { Text(stringResource(R.string.privacy_options)) }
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
        Text("Choose the items first, then connect to the other phone. Transfers remain local over Wi-Fi Direct.")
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

private fun installReceivedAppBundle(context: Context, archive: File) {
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
    val connected by vm.connectedPeerIds.collectAsState()
    val chatReady by vm.chatReadyEndpoints.collectAsState()
    val messages by vm.chatMessages.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.chat), style = MaterialTheme.typography.titleLarge)
        Text(if (connected.isEmpty()) stringResource(R.string.not_found) else "${connected.size} Wi-Fi Direct device(s) connected.")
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
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompanyIdentityLogo(Modifier.size(38.dp), stringResource(R.string.company))
                Text("Product of BQ Sqwad Technologies", style = MaterialTheme.typography.titleSmall)
            }
            BrandLogo(Modifier.size(56.dp), stringResource(R.string.app_name))
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("About BQ Sqwad Share", style = MaterialTheme.typography.titleLarge)
                Text("Share photos, videos, music, documents and folders directly over Wi-Fi Direct.")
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompanyIdentityLogo(Modifier.size(28.dp), stringResource(R.string.company))
                    Text("Contact BQ Sqwad Technologies", style = MaterialTheme.typography.titleMedium)
                }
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
        Text("Production placements: responsive side-rail ads on wide browsing pages and bottom banners on compact screens; native placements for Apps, History, Photos, Videos, Music, Files, Favorites and Team Sharing. Home uses its banner placement only.")
        Text("Rewarded ad ready=${ads.rewardedLoaded}. App-open and both transfer-completion interstitial formats are preloaded when consent permits.")
        BannerSlot(adsAllowed, AdUnits.HOME_BANNER)
    }
}

private fun qrBitmap(text: String): Bitmap {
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
