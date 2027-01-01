package com.bqsqwad.share.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.common.ConnectionRole
import com.bqsqwad.share.common.ConnectivityAdvisor
import com.bqsqwad.share.common.ConnectivitySnapshot
import com.bqsqwad.share.common.SettingsAction
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.ButtonRow
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GlassCard
import com.bqsqwad.share.design.GradientButton
import com.bqsqwad.share.design.IconBubble
import kotlinx.coroutines.delay

/** Live readiness of the radios and permissions a local connection needs, refreshed on resume. */
private class Readiness(context: Context, vm: ShareViewModel) {
    var permissions by mutableStateOf(AppPermissions.connectionGranted(context))
    var nearby by mutableStateOf(nearbyPermissionGranted(context))
    var wifi by mutableStateOf(wifiEnabled(context))
    var location by mutableStateOf(locationServicesEnabled(context))
    var hotspot by mutableStateOf(vm.wifiDirect.isHotspotActive())
    val locationRequired = android.os.Build.VERSION.SDK_INT <= 32
    val locationOk get() = !locationRequired || location
    fun refresh(context: Context, vm: ShareViewModel) {
        permissions = AppPermissions.connectionGranted(context); nearby = nearbyPermissionGranted(context)
        wifi = wifiEnabled(context); location = locationServicesEnabled(context); hotspot = vm.wifiDirect.isHotspotActive()
    }
}

@Composable
private fun rememberReadiness(vm: ShareViewModel): Readiness {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val r = remember { Readiness(context, vm) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) r.refresh(context, vm) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return r
}

@Composable
private fun ReadinessCards(r: Readiness, role: ConnectionRole, vm: ShareViewModel) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r.refresh(context, vm) }
    val advice = remember(r.wifi, r.location, r.hotspot, r.nearby) {
        ConnectivityAdvisor.evaluate(ConnectivitySnapshot(android.os.Build.VERSION.SDK_INT, r.wifi, r.hotspot, r.location, r.nearby), role)
    }
    val items = buildList {
        if (!r.permissions) add(Triple("Allow nearby devices", "Needed to find the other phone directly.", SettingsAction.APP_PERMISSIONS))
        advice.filter { it.action != SettingsAction.APP_PERMISSIONS && it.action != SettingsAction.NONE }.forEach {
            add(Triple(if (it.action == SettingsAction.WIFI) "Turn on Wi-Fi" else "Turn on Location", it.message, it.action))
        }
    }
    items.forEach { (title, body, action) ->
        GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(
                    when (action) { SettingsAction.WIFI -> Icons.Rounded.Wifi; SettingsAction.LOCATION -> Icons.Rounded.LocationOn; else -> Icons.Rounded.NearMe },
                    Bq.Warm, 38.dp, 19.dp,
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = Bq.Text)
                    Text(body, style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 3)
                }
                GradientButton("Fix", height = 40.dp) {
                    when (action) {
                        SettingsAction.WIFI -> runCatching {
                            context.startActivity(if (android.os.Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS))
                        }
                        SettingsAction.LOCATION -> runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                        else -> {
                            val missing = AppPermissions.missingConnection(context)
                            if (missing.isNotEmpty()) launcher.launch(missing) else MediaPermissions.openAppSettings(context)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlternativeRoutes(nav: NavHostController) {
    Muted("No Wi-Fi Direct? Other ways to share:", Modifier.fillMaxWidth(), center = true)
    ButtonRow {
        GhostButton("Bluetooth", Modifier.weight(1f), icon = Icons.Rounded.Bluetooth, height = 46.dp) { nav.go(Routes.BLUETOOTH) }
        GhostButton("Courier Pack", Modifier.weight(1f), icon = Icons.Rounded.Inventory2, height = 46.dp) { nav.go(Routes.COURIER) }
    }
}

@Composable
fun SendScreen(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    val r = rememberReadiness(vm)
    val qr by vm.pairingQr.collectAsState()
    val hostBusy by vm.hostBusy.collectAsState()
    val joinBusy by vm.joinBusy.collectAsState()
    val expiresAt by vm.receiveExpiresAt.collectAsState()
    val secureReady by vm.chatSessionReady.collectAsState()
    val scanned by vm.scannedReceiveCode.collectAsState()
    val message by vm.incomingTransferMessage.collectAsState()
    val wifiError by vm.wifiDirect.error.collectAsState()
    val peers by vm.connectedPeerIds.collectAsState()
    val queuedUris by vm.pendingUris.collectAsState()
    val queuedFiles by vm.pendingLocalFiles.collectAsState()
    var remaining by remember { mutableStateOf(0L) }
    val queued = queuedUris.size + queuedFiles.size

    LaunchedEffect(peers) {
        if (peers.isNotEmpty() && !secureReady) return@LaunchedEffect
        if (peers.isNotEmpty()) { delay(400); nav.navigate(Routes.TRANSFERS) { popUpTo(Routes.HOME); launchSingleTop = true } }
    }
    LaunchedEffect(r.permissions, r.locationOk) {
        if (peers.isEmpty() && r.permissions && r.locationOk && scanned.isBlank() && !secureReady && !joinBusy &&
            (qr.isBlank() || expiresAt <= System.currentTimeMillis())
        ) vm.startSendSession()
    }
    LaunchedEffect(expiresAt) {
        while (expiresAt > 0L) {
            remaining = (expiresAt - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L
            if (remaining <= 0L) { vm.expireReceiveSessionIfNeeded(); break }
            delay(1000L)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val next = nav.currentBackStackEntry?.destination?.route
            if (!vm.chatSessionReady.value && next !in setOf(Routes.SCAN, Routes.RECEIVE, Routes.SEND, Routes.TRANSFERS, Routes.CHAT)) vm.stopReceiveSession()
        }
    }

    PageScaffold("Send", if (queued > 0) "$queued item${if (queued > 1) "s" else ""} ready to go" else "Show this code to the receiver", onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.APPS_NATIVE) {
        ReadinessCards(r, ConnectionRole.HOST, vm)
        when {
            secureReady -> Centered {
                PairingVisual(PairState.Connected)
                Text("Connected securely", style = MaterialTheme.typography.headlineSmall, color = Bq.Mint)
                Muted(if (queued > 0) "Sending now…" else "Opening transfers…")
            }
            !r.permissions || !r.locationOk -> Centered {
                PairingVisual(PairState.Waiting, 180.dp)
                Muted("Fix the item above and your connection code appears here.", center = true)
            }
            qr.isNotBlank() -> {
                val bitmap = remember(qr) { runCatching { qrBitmap(qr).asImageBitmap() }.getOrNull() }
                GlassCard(Modifier.fillMaxWidth(), corner = 28.dp, padding = 20.dp) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White).padding(14.dp)) {
                            if (bitmap != null) Image(bitmap, "Connection QR code", Modifier.size(232.dp))
                            else Box(Modifier.size(232.dp), contentAlignment = Alignment.Center) { Text("QR unavailable", color = Color.Black) }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("CONNECTION CODE", style = MaterialTheme.typography.labelSmall, color = Bq.Muted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(vm.sessionCode.chunked(3).joinToString(" "), style = MaterialTheme.typography.displaySmall, color = Bq.Text)
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("BQ Sqwad Share code", vm.sessionCode))
                                context.toast("Code copied")
                            }) { Icon(Icons.Rounded.ContentCopy, "Copy code", tint = Bq.Cyan) }
                        }
                        Muted("Expires in %02d:%02d".format(remaining / 60, remaining % 60))
                    }
                }
                ButtonRow {
                    GhostButton("New code", Modifier.weight(1f), icon = Icons.Rounded.Refresh, height = 46.dp) { vm.startSendSession() }
                    GradientButton("Add files", Modifier.weight(1f), height = 46.dp) { FilesTabState.pending = "apps"; nav.goTab(Routes.FILES) }
                }
                GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Text("On the other phone", style = MaterialTheme.typography.titleSmall, color = Bq.Text)
                    Muted("Open BQ Sqwad Share → Receive → Scan. The phones connect directly. No internet, no mobile data.")
                }
            }
            hostBusy -> Centered {
                PairingVisual(PairState.Waiting)
                Muted("Preparing a private Wi-Fi Direct link…")
            }
            else -> Centered {
                PairingVisual(PairState.Failed, 160.dp)
                Text(message.ifBlank { wifiError ?: "Could not prepare a connection code." }, color = Bq.Red, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                ButtonRow { GradientButton("Try again", Modifier.weight(1f), icon = Icons.Rounded.Refresh) { vm.startSendSession() } }
            }
        }
        AlternativeRoutes(nav)
    }
}

@Composable
fun ReceiveScreen(nav: NavHostController, vm: ShareViewModel) {
    val r = rememberReadiness(vm)
    val secureReady by vm.chatSessionReady.collectAsState()
    val scanned by vm.scannedReceiveCode.collectAsState()
    val joinBusy by vm.joinBusy.collectAsState()
    val joinStatus by vm.joinStatus.collectAsState()
    val message by vm.incomingTransferMessage.collectAsState()
    val wifiError by vm.wifiDirect.error.collectAsState()
    val ready = r.permissions && r.wifi && r.locationOk
    PageScaffold("Receive", "Scan the sender's code to connect", onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.FILES_NATIVE) {
        ReadinessCards(r, ConnectionRole.JOINER, vm)
        when {
            secureReady -> Centered {
                PairingVisual(PairState.Connected)
                Text("Connected securely", style = MaterialTheme.typography.headlineSmall, color = Bq.Mint)
                Muted("Files will appear in Transfers as they arrive.")
            }
            scanned.isNotBlank() || joinBusy -> {
                val failed = !joinBusy && (message.isNotBlank() || !wifiError.isNullOrBlank())
                Centered {
                    PairingVisual(if (failed) PairState.Failed else PairState.Connecting)
                    Text(if (failed) "Connection failed" else joinStatus.ifBlank { "Connecting…" }, style = MaterialTheme.typography.titleLarge, color = if (failed) Bq.Red else Bq.Text)
                    Muted(if (failed) message.ifBlank { wifiError ?: "Scan again with the phones close together." } else "Keep both phones close together.", center = true)
                }
                if (failed) ButtonRow {
                    GradientButton("Scan again", Modifier.weight(1f), icon = Icons.Rounded.QrCodeScanner) { vm.stopReceiveSession(); nav.go(Routes.SCAN) }
                }
            }
            else -> {
                Centered {
                    PairingVisual(PairState.Waiting)
                    Text("Ready to receive", style = MaterialTheme.typography.headlineSmall, color = Bq.Text)
                    Muted("On the sending phone tap Send. A QR code appears. Scan it here.", center = true)
                }
                ButtonRow {
                    GradientButton("Scan QR code", Modifier.weight(1f), brush = Bq.Receive, icon = Icons.Rounded.QrCodeScanner, enabled = ready) { nav.go(Routes.SCAN) }
                }
            }
        }
        AlternativeRoutes(nav)
    }
}

@Composable
fun ScanScreen(nav: NavHostController, vm: ShareViewModel) {
    var joined by remember { mutableStateOf(false) }
    val secureReady by vm.chatSessionReady.collectAsState()
    val joinBusy by vm.joinBusy.collectAsState()
    val joinStatus by vm.joinStatus.collectAsState()
    val message by vm.incomingTransferMessage.collectAsState()
    val wifiError by vm.wifiDirect.error.collectAsState()
    val failed = joined && !joinBusy && !secureReady && (message.isNotBlank() || !wifiError.isNullOrBlank())
    if (!joined) {
        Column(Modifier.fillMaxSize()) {
            com.bqsqwad.share.design.TopBar("Scan code", "Point at the QR on the sending phone", onBack = { nav.popBackStack() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                QrScanner(expectedCode = vm.scanCodeCheck.value) { payload ->
                    val failure = runCatching { vm.joinFromQr(payload) }
                        .getOrElse { it.localizedMessage?.takeIf(String::isNotBlank) ?: "Could not start the connection. Please scan again." }
                    if (failure == null) joined = true
                    failure
                }
            }
        }
        return
    }
    PageScaffold("Connecting", null, onBack = { nav.popBackStack() }) {
        Centered {
            PairingVisual(when { secureReady -> PairState.Connected; failed -> PairState.Failed; else -> PairState.Connecting })
            Text(
                when { secureReady -> "Connected securely"; failed -> "Connection failed"; else -> joinStatus.ifBlank { "Connecting to the other phone…" } },
                style = MaterialTheme.typography.titleLarge, color = when { secureReady -> Bq.Mint; failed -> Bq.Red; else -> Bq.Text }, textAlign = TextAlign.Center,
            )
            if (failed) Muted(message.ifBlank { wifiError ?: "Could not establish the secure connection." }, center = true)
            else if (!secureReady) CircularProgressIndicator(Modifier.size(22.dp), color = Bq.Cyan, strokeWidth = 2.dp)
        }
        if (failed) ButtonRow {
            GhostButton("Cancel", Modifier.weight(1f)) { vm.stopReceiveSession(); nav.popBackStack() }
            GradientButton("Scan again", Modifier.weight(1f), icon = Icons.Rounded.QrCodeScanner) { vm.stopReceiveSession(); joined = false }
        }
    }
}

@Composable
fun Centered(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}
