package com.bqsqwad.share.ui

import android.app.Activity
import android.net.Uri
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.BuildConfig
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.ads.AdManager
import com.bqsqwad.share.data.UserSettings
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.ButtonRow
import com.bqsqwad.share.design.EmptyState
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GlassCard
import com.bqsqwad.share.design.GradientButton
import com.bqsqwad.share.design.IconBubble
import com.bqsqwad.share.design.ListRow
import com.bqsqwad.share.design.ToggleRow
import com.bqsqwad.share.design.TopBar
import kotlinx.coroutines.launch

/** Pro tools open for 24 hours after an optional rewarded video. */
@Composable
fun PremiumGate(nav: NavHostController, s: UserSettings, ads: AdManager, activity: Activity, vm: ShareViewModel, feature: String, content: @Composable () -> Unit) {
    if (s.premiumUntil > System.currentTimeMillis()) { content(); return }
    val context = LocalContext.current
    PageScaffold(feature, "Pro tool", onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.TEAM_NATIVE) {
        Centered {
            Spacer(Modifier.height(24.dp))
            IconBubble(Icons.Rounded.WorkspacePremium, Bq.Warm, 96.dp, 46.dp, 30.dp)
            Text("Unlock $feature free", style = MaterialTheme.typography.headlineSmall, color = Bq.Text)
            Muted("Watch one short video to open all Pro tools (Share to PC and Phone Clone) for 24 hours.", center = true)
        }
        ButtonRow {
            GhostButton("Not now", Modifier.weight(1f)) { nav.popBackStack() }
            GradientButton("Watch & unlock", Modifier.weight(1f), brush = Bq.Warm) {
                ads.showPremiumRewarded(activity, onReward = { vm.premiumDay() }, onUnavailable = { context.toast("No video ready yet. Try again in a moment.") })
            }
        }
    }
}

@Composable
fun ComputerScreen(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    var url by remember { mutableStateOf<String?>(null) }
    var uris by remember { mutableStateOf(emptyList<Uri>()) }
    var includeApp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf(vm.newComputerPin()) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris = it; message = null }
    DisposableEffect(Unit) { onDispose { vm.stopWeb() } }
    PageScaffold("Share to PC", "Any browser on the same Wi-Fi or your hotspot", onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.FILES_NATIVE) {
        if (url == null) {
            GlassCard(Modifier.fillMaxWidth()) {
                ListRow("${uris.size} file${if (uris.size == 1) "" else "s"} selected", "Downloads from the phone, uploads back to it", Icons.Rounded.Laptop, Bq.Primary)
                ToggleRow("Include this app's installer", "Lets the computer pass BQ Sqwad Share on", includeApp) { includeApp = it }
            }
            ButtonRow {
                GhostButton("Choose files", Modifier.weight(1f), Icons.Rounded.AttachFile, enabled = !busy) { picker.launch(arrayOf("*/*")) }
                GradientButton(if (busy) "Starting…" else "Start sharing", Modifier.weight(1f), enabled = !busy) {
                    scope.launch {
                        busy = true; message = null
                        runCatching { vm.startWebFromUris(uris, pin, includeApp) }
                            .onSuccess { url = "$it/?pin=$pin" }
                            .onFailure { message = it.message ?: "Could not start local sharing." }
                        busy = false
                    }
                }
            }
        } else {
            val qr = remember(url) { runCatching { qrBitmap(url!!).asImageBitmap() }.getOrNull() }
            GlassCard(Modifier.fillMaxWidth(), corner = 28.dp) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).padding(12.dp)) {
                        if (qr != null) Image(qr, "QR code for the sharing page", Modifier.size(200.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Open on the computer", style = MaterialTheme.typography.labelSmall, color = Bq.Muted)
                    Text(url!!.substringBefore("/?"), style = MaterialTheme.typography.titleLarge, color = Bq.Cyan)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Access code  $pin", style = MaterialTheme.typography.titleMedium, color = Bq.Text)
                        IconButton(onClick = {
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("Access code", pin)); context.toast("Code copied")
                        }) { Icon(Icons.Rounded.ContentCopy, "Copy code", tint = Bq.Cyan) }
                    }
                }
            }
            Muted("Files uploaded from the computer are saved in FromComputer and listed under Transfers.")
            ButtonRow { GhostButton("Stop sharing", Modifier.weight(1f), Icons.Rounded.Stop, tint = Bq.Red) { vm.stopWeb(); url = null; pin = vm.newComputerPin() } }
        }
        message?.let { Text(it, color = Bq.Red, style = MaterialTheme.typography.bodySmall) }
        Muted("Use a private Wi-Fi or your own hotspot. The page uses local HTTP, so avoid public Wi-Fi.")
    }
}

@Composable
fun CloneScreen(nav: NavHostController) {
    PageScaffold("Phone Clone", "Move to your new phone in three steps", onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.APPS_NATIVE) {
        listOf(
            Triple("1  Choose apps", "Installed apps travel as installable packages.", Icons.Rounded.Android),
            Triple("2  Choose files", "Photos, videos, music, documents and folders.", Icons.Rounded.Folder),
            Triple("3  Connect the new phone", "On the new phone tap Receive and scan.", Icons.Rounded.PhonelinkSetup),
        ).forEach { (t, s, i) -> GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) { ListRow(t, s, i, Bq.Warm) } }
        ButtonRow {
            GhostButton("Apps", Modifier.weight(1f), Icons.Rounded.Android) { nav.go("clone-app-picker") }
            GhostButton("Files", Modifier.weight(1f), Icons.Rounded.Folder) { nav.go("clone-picker") }
        }
        ButtonRow { GradientButton("Find new phone", Modifier.weight(1f), brush = Bq.Warm) { nav.go(Routes.SEND) } }
        Muted("Android does not let any app copy other apps' private data, accounts or system settings. Those stay on the old phone.")
    }
}

@Composable
fun ChatScreen(nav: NavHostController, vm: ShareViewModel) {
    var text by remember { mutableStateOf("") }
    val ready by vm.chatReadyEndpoints.collectAsState()
    val messages by vm.chatMessages.collectAsState()
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("Secure chat", if (ready.isEmpty()) "Connect by QR to start chatting" else "Encrypted · ${ready.size} phone${if (ready.size > 1) "s" else ""}", onBack = { nav.popBackStack() })
        if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                EmptyState(Icons.AutoMirrored.Rounded.Send, "No messages yet", "Chat travels over the same encrypted link as your files. Nothing goes through the internet.") {
                    if (ready.isEmpty()) GradientButton("Connect", Modifier.weight(1f)) { nav.go(Routes.SEND) }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), reverseLayout = true) {
                items(messages.reversed(), key = { it.id }) { m ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.outgoing) Arrangement.End else Arrangement.Start) {
                        Column(
                            Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (m.outgoing) Bq.Primary else androidx.compose.ui.graphics.SolidColor(Bq.CardStrong)).padding(horizontal = 14.dp, vertical = 10.dp),
                        ) { Text(m.text, color = Bq.Text, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                text, { text = it.take(1000) }, Modifier.weight(1f), placeholder = { Text("Message", color = Bq.Faint) },
                shape = RoundedCornerShape(24.dp), maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Bq.Cyan, unfocusedBorderColor = Bq.Stroke, focusedTextColor = Bq.Text, unfocusedTextColor = Bq.Text, cursorColor = Bq.Cyan),
            )
            Spacer(Modifier.size(8.dp))
            GradientButton("Send", enabled = ready.isNotEmpty() && text.isNotBlank(), height = 52.dp) { if (vm.sendTextToConnected(text)) text = "" }
        }
    }
}

@Composable
fun FavoritesScreen(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    val fav by vm.favorites.collectAsState()
    PageScaffold("Favourites", "${fav.size} starred", onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.FAVORITES_NATIVE) {
        if (fav.isEmpty()) EmptyState(Icons.Rounded.Favorite, "No favourites yet", "Tap the heart on any transfer to keep it here.")
        fav.forEach { item ->
            GlassCard(Modifier.fillMaxWidth(), padding = 12.dp, onClick = { if (!item.localPath.isNullOrBlank()) openReceivedFile(context, item) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TransferItemIcon(item)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(item.displayName.removePrefix("outgoing-"), style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Muted(MediaRepository.formatBytes(item.bytes))
                    }
                    IconButton(onClick = { vm.toggleFavorite(item) }) { Icon(Icons.Rounded.Favorite, "Remove favourite", tint = Bq.Pink) }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(nav: NavHostController) {
    val context = LocalContext.current
    PageScaffold("About", null, onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.HOME_NATIVE) {
        Centered {
            BrandLogo(Modifier.size(88.dp).clip(RoundedCornerShape(26.dp)), "BQ Sqwad Share")
            Text("BQ Sqwad Share", style = MaterialTheme.typography.headlineMedium, color = Bq.Text)
            Muted("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            Row(verticalAlignment = Alignment.CenterVertically) {
                CompanyIdentityLogo(Modifier.size(24.dp), "BQ Sqwad Technologies")
                Text("  A product of BQ Sqwad Technologies", style = MaterialTheme.typography.labelLarge, color = Bq.Muted)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Share without limits", style = MaterialTheme.typography.titleMedium, color = Bq.Text)
            Spacer(Modifier.height(6.dp))
            Muted("Phone-to-phone over Wi-Fi Direct with encryption, Bluetooth when Wi-Fi isn't available, browser sharing with computers, and Courier Packs: encrypted bundles you can send by any route you choose.")
        }
        ButtonRow {
            GhostButton("Privacy", Modifier.weight(1f), height = 46.dp) { context.openUrl(PRIVACY_URL) }
            GhostButton("Terms", Modifier.weight(1f), height = 46.dp) { context.openUrl(TERMS_URL) }
            GhostButton("Support", Modifier.weight(1f), height = 46.dp) { context.emailSupport() }
        }
    }
}
