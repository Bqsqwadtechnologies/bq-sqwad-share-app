package com.bqsqwad.share.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.courier.CourierPack
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.ButtonRow
import com.bqsqwad.share.design.Chip
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GlassCard
import com.bqsqwad.share.design.GradientButton
import com.bqsqwad.share.design.LinearBar
import com.bqsqwad.share.design.ListRow
import java.io.File
import java.net.URLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun field(value: String, onChange: (String) -> Unit, label: String, mono: Boolean = false, single: Boolean = true, trailing: @Composable (() -> Unit)? = null) =
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = single, shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyLarge.let { if (mono) it.copy(fontFamily = FontFamily.Monospace) else it },
        trailingIcon = trailing,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Bq.Cyan, unfocusedBorderColor = Bq.Stroke, focusedTextColor = Bq.Text, unfocusedTextColor = Bq.Text,
            focusedLabelColor = Bq.Cyan, unfocusedLabelColor = Bq.Muted, cursorColor = Bq.Cyan,
        ),
    )

@Composable
fun CourierScreen(nav: NavHostController, vm: ShareViewModel) {
    var mode by rememberSaveable { mutableStateOf("seal") }
    val incoming by CourierPack.incoming.collectAsState()
    LaunchedEffect(incoming) { if (incoming != null) mode = "open" }
    PageScaffold("Courier Pack", "Encrypted bundles that travel any way you like", onBack = { nav.popBackStack() }, nativeUnit = com.bqsqwad.share.ads.AdUnits.FILES_NATIVE) {
        GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
            ListRow("How it works", "Seal files with a passcode. Send the pack by memory card, USB drive, Bluetooth, email or any messenger. Only someone with the passcode can open it.", Icons.Rounded.Inventory2, Bq.Hot)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Seal a pack", mode == "seal", icon = Icons.Rounded.Lock) { mode = "seal" }
            Chip("Open a pack", mode == "open", icon = Icons.Rounded.LockOpen) { mode = "open" }
        }
        if (mode == "seal") SealPanel(vm) else OpenPanel(vm)
    }
}

@Composable
private fun SealPanel(vm: ShareViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf(emptyList<Uri>()) }
    var pass by rememberSaveable { mutableStateOf(CourierPack.suggestPasscode()) }
    var note by rememberSaveable { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(-1f) }
    var sealed by remember { mutableStateOf<CourierPack.Sealed?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) { uris = it; sealed = null } }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(CourierPack.MIME)) { target ->
        val src = sealed?.file ?: return@rememberLauncherForActivityResult
        if (target != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(target)?.use { out -> src.inputStream().use { it.copyTo(out) } } }.isSuccess }
            context.toast(if (ok) "Pack saved." else "Could not save the pack there.")
        }
    }

    val s = sealed
    if (s == null) {
        GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
            ListRow(if (uris.isEmpty()) "No files chosen" else "${uris.size} file${if (uris.size > 1) "s" else ""} chosen", "Any type, any size", Icons.Rounded.AttachFile, Bq.Primary)
        }
        field(pass, { pass = it.take(64) }, "Passcode", mono = true) {
            IconButton(onClick = { pass = CourierPack.suggestPasscode() }) { Icon(Icons.Rounded.Refresh, "New passcode", tint = Bq.Cyan) }
        }
        field(note, { note = it.take(500) }, "Note for the receiver (optional)", single = false)
        if (progress >= 0f) LinearBar(progress, Modifier.fillMaxWidth(), Bq.Hot)
        error?.let { Text(it, color = Bq.Red, style = MaterialTheme.typography.bodySmall) }
        ButtonRow {
            GhostButton("Choose files", Modifier.weight(1f), Icons.Rounded.AttachFile, enabled = progress < 0f) { picker.launch(arrayOf("*/*")) }
            GradientButton(if (progress >= 0f) "Sealing ${(progress * 100).toInt()}%" else "Seal pack", Modifier.weight(1f), brush = Bq.Hot, icon = Icons.Rounded.Lock,
                enabled = uris.isNotEmpty() && pass.trim().length >= CourierPack.MIN_PASSCODE && progress < 0f) {
                error = null; progress = 0f
                scope.launch {
                    runCatching { CourierPack.seal(context, uris, emptyList(), pass, note, android.os.Build.MODEL ?: "") { p -> progress = p } }
                        .onSuccess { sealed = it }
                        .onFailure { error = it.message ?: "Could not seal the pack." }
                    progress = -1f
                }
            }
        }
        Muted("Packs use AES-256 encryption with a key made from your passcode. We never see your files or the passcode.")
    } else {
        GlassCard(Modifier.fillMaxWidth(), brush = Bq.Hot, corner = 26.dp) {
            Text("Pack sealed", style = MaterialTheme.typography.headlineSmall, color = Bq.Text)
            Text("${s.items.size} file${if (s.items.size > 1) "s" else ""} · ${MediaRepository.formatBytes(s.bytes)}", color = Bq.Text.copy(alpha = 0.85f))
            Spacer(Modifier.height(12.dp))
            Text("PASSCODE", style = MaterialTheme.typography.labelSmall, color = Bq.Text.copy(alpha = 0.8f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(pass, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace), color = Bq.Text, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Courier passcode", pass)); context.toast("Passcode copied")
                }) { Icon(Icons.Rounded.ContentCopy, "Copy passcode", tint = Bq.Text) }
            }
        }
        Muted("Tip: send the passcode a different way from the pack, for example by phone call or SMS.")
        ButtonRow {
            GradientButton("Send pack", Modifier.weight(1f), icon = Icons.Rounded.Share) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", s.file)
                val send = Intent(Intent.ACTION_SEND).setType(CourierPack.MIME).putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_TEXT, "Open this with BQ Sqwad Share → Tools → Courier Pack. Ask me for the passcode.")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { context.startActivity(Intent.createChooser(send, "Send Courier Pack via")) }.onFailure { context.toast("No app available to send the pack.") }
            }
            GhostButton("Save to…", Modifier.weight(1f), Icons.Rounded.Save) { saver.launch(s.file.name) }
        }
        ButtonRow { GhostButton("Seal another", Modifier.weight(1f), height = 44.dp) { sealed = null; uris = emptyList(); note = ""; pass = CourierPack.suggestPasscode() } }
    }
}

@Composable
private fun OpenPanel(vm: ShareViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pack by remember { mutableStateOf<Uri?>(null) }
    var pass by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(-1f) }
    var opened by remember { mutableStateOf<CourierPack.Opened?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var packName by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) { pack = it; opened = null; error = null } }
    val incoming by CourierPack.incoming.collectAsState()
    LaunchedEffect(incoming) {
        incoming?.let { pack = it; opened = null; error = null; pass = ""; CourierPack.incoming.value = null }
    }
    LaunchedEffect(pack) {
        packName = pack?.let { u -> withContext(Dispatchers.IO) { CourierPack.displayName(context, u) } }
    }
    val o = opened
    if (o == null) {
        GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
            ListRow(packName ?: "No pack chosen", if (pack == null) "Choose the .bqpack file you received" else "Enter the passcode the sender gave you", Icons.Rounded.Inventory2, Bq.Hot)
        }
        field(pass, { pass = it.take(64) }, "Passcode", mono = true)
        if (progress >= 0f) LinearBar(progress, Modifier.fillMaxWidth(), Bq.Receive)
        error?.let { Text(it, color = Bq.Red, style = MaterialTheme.typography.bodySmall) }
        ButtonRow {
            GhostButton("Choose pack", Modifier.weight(1f), Icons.Rounded.AttachFile, enabled = progress < 0f) { picker.launch(arrayOf("*/*")) }
            GradientButton(if (progress >= 0f) "Opening ${(progress * 100).toInt()}%" else "Unlock", Modifier.weight(1f), brush = Bq.Receive, icon = Icons.Rounded.LockOpen,
                enabled = pack != null && pass.isNotBlank() && progress < 0f) {
                error = null; progress = 0f
                scope.launch {
                    runCatching { CourierPack.open(context, pack!!, pass) { p -> progress = p } }
                        .onSuccess { r ->
                            opened = r
                            r.files.forEach { f -> vm.record(f.name, mimeOf(f), f.length(), "RECEIVE", "Courier Pack", f.absolutePath) }
                        }
                        .onFailure { error = it.message ?: "Could not open the pack." }
                    progress = -1f
                }
            }
        }
    } else {
        GlassCard(Modifier.fillMaxWidth(), brush = Bq.Receive, corner = 26.dp) {
            Text("Unlocked", style = MaterialTheme.typography.headlineSmall, color = Bq.OnAccent)
            Text("${o.files.size} file${if (o.files.size != 1) "s" else ""}" + (if (o.sender.isNotBlank()) " from ${o.sender}" else ""), color = Bq.OnAccent)
            if (o.note.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text("“${o.note}”", color = Bq.OnAccent, style = MaterialTheme.typography.bodyMedium) }
        }
        GlassCard(Modifier.fillMaxWidth(), padding = 6.dp) {
            o.files.forEach { f ->
                ListRow(f.name, MediaRepository.formatBytes(f.length()), Icons.Rounded.OpenInNew, Bq.Primary, onClick = { openFile(context, f) })
            }
        }
        Muted("Saved in Courier on this phone and listed under Transfers → Received.")
        ButtonRow { GhostButton("Open another", Modifier.weight(1f), height = 44.dp) { opened = null; pack = null; pass = "" } }
    }
}

private fun mimeOf(f: File) = URLConnection.guessContentTypeFromName(f.name) ?: "application/octet-stream"

private fun openFile(context: android.content.Context, f: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }.onFailure { context.toast("No app on this phone can open ${f.name}.") }
}
