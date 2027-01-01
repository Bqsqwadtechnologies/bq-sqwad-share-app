package com.bqsqwad.share.ui

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.ads.AdManager
import com.bqsqwad.share.ads.AdUnits
import com.bqsqwad.share.ads.BannerSlot
import com.bqsqwad.share.data.UserSettings
import com.bqsqwad.share.design.AuroraBackground
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.ShareTheme
import com.bqsqwad.share.vault.PrivateVaultScreen
import kotlinx.coroutines.delay

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(Routes.HOME) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun ShareAppRoot(activity: Activity, vm: ShareViewModel, settings: UserSettings?, ads: AdManager) {
    LaunchedEffect(Unit) { runCatching { ads.startConsent(activity) } }
    val systemHaptics = LocalHapticFeedback.current
    val haptics = remember(settings?.haptics, systemHaptics) {
        if (settings?.haptics != false) systemHaptics else object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
        }
    }
    val dark = com.bqsqwad.share.design.resolveDark(settings?.themeMode)
    androidx.compose.runtime.SideEffect {
        runCatching {
            androidx.core.view.WindowInsetsControllerCompat(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            activity.window.decorView.setBackgroundColor(if (dark) 0xFF050A1A.toInt() else 0xFFF3F6FC.toInt())
        }
    }
    ShareTheme(dark = dark, accent = settings?.accent ?: "royal") {
        CompositionLocalProvider(LocalHapticFeedback provides haptics) {
            if (settings == null) AuroraBackground(Modifier.fillMaxSize()) {} else Shell(activity, vm, settings, ads)
        }
    }
}

@Composable
private fun Shell(activity: Activity, vm: ShareViewModel, settings: UserSettings, ads: AdManager) {
    val nav = rememberNavController()
    val openRequest by com.bqsqwad.share.transfer.TransferService.openRequests.collectAsState()
    LaunchedEffect(openRequest) {
        if (openRequest == com.bqsqwad.share.transfer.TransferService.OPEN_TRANSFERS) {
            runCatching { nav.navigate(Routes.TRANSFERS) { launchSingleTop = true } }
            com.bqsqwad.share.transfer.TransferService.openRequests.value = null
        } else if (openRequest == com.bqsqwad.share.OPEN_COURIER) {
            runCatching { nav.navigate(Routes.COURIER) { launchSingleTop = true } }
            com.bqsqwad.share.transfer.TransferService.openRequests.value = null
        }
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val canRequestAds by ads.canRequestAdsState.collectAsState()
    val history by vm.history.collectAsState()
    val incoming by vm.incomingTransferCount.collectAsState()
    val peers by vm.connectedPeerIds.collectAsState()
    val secureReady by vm.chatSessionReady.collectAsState()
    val queuedUris by vm.pendingUris.collectAsState()
    val queuedFiles by vm.pendingLocalFiles.collectAsState()
    val autoSend by vm.autoSendPending.collectAsState()
    val joinBusy by vm.joinBusy.collectAsState()

    val now = System.currentTimeMillis()
    LaunchedEffect(Unit) { ads.setAdFree(false) }
    val transferring = incoming > 0 || history.any { it.status in setOf("SENDING", "RECEIVING", "QUEUED") }
    val busy = route == null || route in Routes.adFree || transferring || joinBusy
    LaunchedEffect(busy) { ads.setBusy(busy) }
    // Banners and native ads show on every page; full-screen ads respect `busy`.
    val inlineAds = canRequestAds

    // Natural-break interstitial when the user moves between main areas (capped inside AdManager).
    var lastRoute by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(route) {
        val previous = lastRoute
        lastRoute = route
        if (previous != null && previous != route && route != null && route !in Routes.adFree) {
            delay(350)
            ads.maybeShowBreak(activity)
        }
    }

    // Interstitial after a transfer has fully finished.
    val seen = remember { mutableMapOf<Long, String>() }
    var primed by remember { mutableStateOf(false) }
    LaunchedEffect(history) {
        if (!primed) { history.forEach { seen[it.id] = it.status }; primed = true; return@LaunchedEffect }
        var finished: Boolean? = null
        history.forEach { item ->
            val before = seen[item.id]
            if (item.status == "DONE" && before != null && before != "DONE") finished = item.displayName.startsWith("outgoing-folder-", true)
            seen[item.id] = item.status
        }
        val folder = finished ?: return@LaunchedEffect
        delay(2_500)
        if (vm.incomingTransferCount.value == 0 && vm.history.value.none { it.status in setOf("SENDING", "RECEIVING", "QUEUED") }) {
            ads.setBusy(false)
            ads.showTransferComplete(activity, folder)
        }
    }

    // Send queued files the moment a device connects.
    LaunchedEffect(peers, queuedUris, queuedFiles, autoSend) {
        val peer = peers.firstOrNull()
        if (autoSend && peer != null && (queuedUris.isNotEmpty() || queuedFiles.isNotEmpty())) vm.sendQueuedFiles(peer)
    }
    // Once paired, both phones land on Transfers so they see progress immediately.
    LaunchedEffect(secureReady, peers, route) {
        if (secureReady && peers.isNotEmpty() && route in setOf(Routes.SEND, Routes.RECEIVE, Routes.SCAN, Routes.DEVICE_HUB)) {
            delay(1_100)
            if (vm.chatSessionReady.value && nav.currentDestination?.route in setOf(Routes.SEND, Routes.RECEIVE, Routes.SCAN, Routes.DEVICE_HUB)) {
                nav.navigate(Routes.TRANSFERS) { popUpTo(Routes.HOME); launchSingleTop = true }
            }
        }
    }

    val activeCount = history.count { it.status in setOf("SENDING", "RECEIVING", "QUEUED", "WAITING_FOR_DEVICE") }
    val showTabs = route in Routes.tabs
    val bannerUnit = when (route) {
        null, Routes.DEBUG -> null
        Routes.HOME, Routes.FILES, Routes.SEARCH, Routes.FAVORITES -> AdUnits.HOME_BANNER
        Routes.TRANSFERS, "outgoing", "incoming" -> AdUnits.HISTORY_BANNER
        Routes.STORAGE, Routes.CLEANER, Routes.VAULT -> AdUnits.STORAGE_BANNER
        else -> AdUnits.MORE_BANNER
    }
    // Hide the banner while the keyboard is open so it never sits right under a text field.
    val keyboardOpen = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0

    androidx.compose.runtime.CompositionLocalProvider(LocalAdsOn provides canRequestAds) {
    AuroraBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.fillMaxSize()) {
                    composable(Routes.HOME) { HomeScreen(nav, vm, ads, inlineAds) }
                    composable(Routes.FILES) { FilesTab(nav, vm) }
                    composable(Routes.TRANSFERS) { TransfersScreen(nav, vm, inlineAds) }
                    composable(Routes.TOOLS) { ToolsScreen(nav, vm, inlineAds) }
                    composable(Routes.ME) { MeScreen(nav, vm, ads, activity, settings) }
                    composable(Routes.SEND) { SendScreen(nav, vm) }
                    composable(Routes.RECEIVE) { ReceiveScreen(nav, vm) }
                    composable(Routes.SCAN) { ScanScreen(nav, vm) }
                    composable(Routes.COURIER) { CourierScreen(nav, vm) }
                    composable(Routes.COMPUTER) { PremiumGate(nav, settings, ads, activity, vm, "Share to PC") { ComputerScreen(nav, vm) } }
                    composable(Routes.CLONE) { PremiumGate(nav, settings, ads, activity, vm, "Phone Clone") { CloneScreen(nav) } }
                    composable(Routes.CHAT) { ChatScreen(nav, vm) }
                    composable(Routes.FAVORITES) { FavoritesScreen(nav, vm) }
                    composable(Routes.ABOUT) { AboutScreen(nav) }
                    composable(Routes.BLUETOOTH) { Wrapped(nav, "Bluetooth share", "No Wi-Fi needed · slower, works everywhere") { BluetoothTransferScreen(vm) } }
                    composable(Routes.CONTACTS) { Wrapped(nav, "Contacts", "Send contact cards to a nearby phone") { ContactTransferScreen(nav, vm) } }
                    composable(Routes.FOLDER) { Wrapped(nav, "Folder transfer", "Send whole folders, structure intact") { FolderTransferScreen(nav, vm) } }
                    composable(Routes.DEVICE_HUB) { Wrapped(nav, "Device hub", "Nearby phones and trusted devices") { DeviceHubScreen(nav, vm) } }
                    composable(Routes.TEAM) { Wrapped(nav, "Group share", "Send to several phones at once") { TeamSharingScreen(vm) } }
                    composable(Routes.STORAGE) { Wrapped(nav, "Storage insight", "See what fills this phone") { StorageIntelligenceScreen(onOpenCleaner = { nav.go(Routes.CLEANER) }) } }
                    composable(Routes.CLEANER) { Wrapped(nav, "Deep clean", "Free space safely") { Cleaner(vm) } }
                    composable(Routes.SEARCH) { Wrapped(nav, "Search", "Find any file on this phone") { SearchScreen(nav, vm) } }
                    composable(Routes.VAULT) {
                        val fa = activity as? FragmentActivity
                        Wrapped(nav, "Private vault", "Locked with your fingerprint or screen lock") {
                            if (fa == null) Muted("Private Vault needs a compatible Android activity.") else PrivateVaultScreen(fa)
                        }
                    }
                    composable("library/{section}") { e -> Wrapped(nav, "Library", null) { FilesBrowser(nav, vm, initialTab = e.arguments?.getString("section").orEmpty()) } }
                    composable("media/{kind}") { e -> Wrapped(nav, "Media", null) { MediaLibraryScreen(initialKind = e.arguments?.getString("kind").orEmpty(), nav = nav, vm = vm) } }
                    composable("clone-picker") { Wrapped(nav, "Choose files", null) { FilesBrowser(nav, vm, initialTab = "files", showCategoryTabs = false, showSearch = false) } }
                    composable("clone-app-picker") { Wrapped(nav, "Choose apps", null) { FilesBrowser(nav, vm, initialTab = "apps", showCategoryTabs = false, showSearch = false) } }
                    composable("outgoing") { TransfersScreen(nav, vm, inlineAds, initialFilter = "SEND") }
                    composable("incoming") { TransfersScreen(nav, vm, inlineAds, initialFilter = "RECEIVE") }
                    composable("picker") { FilesTab(nav, vm) }
                    composable(Routes.DEBUG) { Wrapped(nav, "Ad diagnostics", null) { Debug(ads) } }
                }
            }
            MiniPlayerBar(onSend = { uri -> vm.queueFiles(listOf(uri), autoSend = true); nav.go(Routes.SEND) })
            if (bannerUnit != null && inlineAds && !keyboardOpen) key(bannerUnit) { BannerSlot(enabled = true, adUnitId = bannerUnit) }
            AnimatedVisibility(showTabs, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                TabBar(route, activeCount) { target -> if (target != route) nav.goTab(target) }
            }
        }
    }
    }
}

@Composable
private fun Wrapped(nav: NavHostController, title: String, subtitle: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        com.bqsqwad.share.design.TopBar(title, subtitle, onBack = { nav.popBackStack() })
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun TabBar(route: String?, activeTransfers: Int, onSelect: (String) -> Unit) {
    val tabs = listOf(
        Tab(Routes.HOME, "Home", Icons.Rounded.Home),
        Tab(Routes.FILES, "Files", Icons.Rounded.Folder),
        Tab(Routes.TRANSFERS, "Transfers", Icons.Rounded.SwapVert),
        Tab(Routes.TOOLS, "Tools", Icons.Rounded.Dashboard),
        Tab(Routes.ME, "Me", Icons.Rounded.Person),
    )
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Bq.Bg.copy(alpha = 0.92f), Bq.Bg)))
            .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(26.dp)).background(Bq.Surface.copy(alpha = 0.96f)).border(1.dp, Bq.Stroke, RoundedCornerShape(26.dp))
            .height(66.dp).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val selected = route == tab.route
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                    .clickable(remember { MutableInteractionSource() }, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(tab.route)
                    }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        Modifier.height(30.dp).clip(RoundedCornerShape(15.dp))
                            .background(if (selected) Bq.Primary else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Icon(tab.icon, tab.label, tint = if (selected) Color.White else Bq.Muted, modifier = Modifier.size(21.dp)) }
                    if (tab.route == Routes.TRANSFERS && activeTransfers > 0) {
                        Box(Modifier.size(16.dp).clip(RoundedCornerShape(8.dp)).background(Bq.Pink), contentAlignment = Alignment.Center) {
                            Text(activeTransfers.coerceAtMost(9).toString(), style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
                Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (selected) Bq.Text else Bq.Faint, maxLines = 1)
            }
        }
    }
}
