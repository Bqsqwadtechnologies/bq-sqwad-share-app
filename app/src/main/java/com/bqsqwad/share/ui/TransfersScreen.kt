package com.bqsqwad.share.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.ads.AdUnits
import com.bqsqwad.share.data.TransferEntity
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.ButtonRow
import com.bqsqwad.share.design.Chip
import com.bqsqwad.share.design.EmptyState
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GlassCard
import com.bqsqwad.share.design.GradientButton
import com.bqsqwad.share.design.LinearBar
import com.bqsqwad.share.design.StatPill
import com.bqsqwad.share.design.TopBar
import kotlinx.coroutines.delay

private data class Sample(val bytes: Long, val at: Long)

@Composable
fun TransfersScreen(nav: NavHostController, vm: ShareViewModel, inlineAds: Boolean, initialFilter: String? = null) {
    val context = LocalContext.current
    val all by vm.history.collectAsState()
    val peers by vm.connectedPeerIds.collectAsState()
    var filter by rememberSaveable { mutableStateOf(initialFilter ?: "ALL") }
    var retryItem by remember { mutableStateOf<TransferEntity?>(null) }
    var detailsItem by remember { mutableStateOf<TransferEntity?>(null) }
    var deleteItem by remember { mutableStateOf<TransferEntity?>(null) }

    // Live speed: sample total active bytes once a second.
    val samples = remember { mutableStateMapOf<Long, Sample>() }
    var speed by remember { mutableStateOf(0.0) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            var rate = 0.0
            vm.history.value.filter { it.status in setOf("SENDING", "RECEIVING") }.forEach { t ->
                val prev = samples[t.id]
                if (prev != null && now > prev.at) rate += (t.bytesDone - prev.bytes).coerceAtLeast(0) * 1000.0 / (now - prev.at)
                samples[t.id] = Sample(t.bytesDone, now)
            }
            speed = if (speed == 0.0) rate else speed * 0.6 + rate * 0.4
            delay(1000)
        }
    }

    val visible = all.filter { it.status != "DELETED" }.filter {
        when (filter) {
            "ACTIVE" -> isActive(it.status)
            "SEND", "RECEIVE" -> it.direction.equals(filter, true)
            else -> true
        }
    }
    val active = all.filter { it.status in setOf("SENDING", "RECEIVING") }
    val remainingBytes = active.sumOf { (it.bytes - it.bytesDone).coerceAtLeast(0) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Transfers", if (peers.isEmpty()) "Not connected" else "Connected to ${peers.size} phone${if (peers.size > 1) "s" else ""}") {
            if (peers.isNotEmpty()) RoundIcon(Icons.Rounded.Add, "Send more files") { FilesTabState.pending = "apps"; nav.goTab(Routes.FILES) }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatPill(if (active.isEmpty()) "—" else formatSpeed(speed), "Live speed", Modifier.weight(1f))
                    StatPill(if (active.isEmpty() || speed < 1) "—" else formatEta((remainingBytes / speed).toLong()), "Time left", Modifier.weight(1f))
                    StatPill(all.count { it.status == "DONE" }.toString(), "Completed", Modifier.weight(1f))
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All", "ACTIVE" to "Active", "SEND" to "Sent", "RECEIVE" to "Received").forEach { (id, label) ->
                        Chip(label, filter == id) { filter = id }
                    }
                }
            }
            if (visible.isEmpty()) item {
                EmptyState(Icons.Rounded.SwapVert, "Nothing here yet", "Connect to a nearby phone and your transfers show up here with live speed.") {
                    GradientButton("Send", Modifier.weight(1f)) { nav.go(Routes.SEND) }
                    GradientButton("Receive", Modifier.weight(1f), brush = Bq.Receive) { nav.go(Routes.RECEIVE) }
                }
            }
            itemsIndexed(visible, key = { _, it -> it.id }) { index, item ->
                if (index == 4) FeedAd(inlineAds, AdUnits.HISTORY_NATIVE)
                TransferCard(
                    item,
                    onFavorite = { vm.toggleFavorite(item) },
                    onPause = { if (item.direction.equals("SEND", true)) vm.pauseTransfer(item) else vm.pauseIncomingTransfer(item) },
                    onResume = { if (item.direction.equals("SEND", true)) retryItem = item else vm.resumeIncomingTransfer(item) },
                    onCancel = { if (item.direction.equals("SEND", true)) vm.cancelTransfer(item) else vm.rejectIncomingTransfer(item) },
                    onRetry = { retryItem = item },
                    onOpen = { openReceivedFile(context, item) },
                    onDelete = { deleteItem = item },
                    onInstall = {
                        val f = item.localPath?.let { java.io.File(it) }
                        if (f != null && com.bqsqwad.share.files.AppArchives.isAppArchive(f)) installReceivedAppBundle(context, f) else openReceivedFile(context, item)
                    },
                    onHold = { detailsItem = item },
                )
            }
        }
    }

    detailsItem?.let { item ->
        val f = item.localPath?.let { java.io.File(it) }
        val isApp = f != null && com.bqsqwad.share.files.AppArchives.isAppArchive(f)
        val available = f?.isFile == true
        AlertDialog(
            onDismissRequest = { detailsItem = null },
            containerColor = Bq.Surface,
            title = { Text(item.displayName.removePrefix("outgoing-"), color = Bq.Text, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Muted((if (item.direction.equals("SEND", true)) "Sent" else "Received") + " · " + MediaRepository.formatBytes(item.bytes))
                    if (!item.direction.equals("SEND", true)) {
                        Text("Saved in", style = MaterialTheme.typography.labelMedium, color = Bq.Text)
                        Muted(if (available) com.bqsqwad.share.files.PublicStorage.describeLocation(item.localPath) else "This file is no longer on this phone.")
                        if (isApp && available) Muted("Tap Install to add this app to your phone.")
                    }
                }
            },
            confirmButton = {
                if (!item.direction.equals("SEND", true) && available) TextButton(onClick = {
                    detailsItem = null
                    if (isApp) installReceivedAppBundle(context, f!!) else openReceivedFile(context, item)
                }) { Text(if (isApp) "Install" else "Open", color = Bq.Cyan) }
            },
            dismissButton = { TextButton(onClick = { detailsItem = null }) { Text("Close", color = Bq.Muted) } },
        )
    }
    retryItem?.let { item ->
        AlertDialog(
            onDismissRequest = { retryItem = null },
            containerColor = Bq.Surface,
            title = { Text("Continue transfer", color = Bq.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Muted(if (peers.isEmpty()) "Connect to the receiving phone first. The transfer resumes from where it stopped." else "Choose the phone to continue with. The original receiver resumes from its saved checkpoint.")
                    peers.forEachIndexed { i, id ->
                        GhostButton("Phone ${i + 1}", Modifier.fillMaxWidth(), height = 44.dp) { vm.retryTransfer(item, id); retryItem = null }
                    }
                }
            },
            confirmButton = {
                if (peers.isEmpty()) TextButton(onClick = { retryItem = null; nav.go(Routes.SEND) }) { Text("Connect", color = Bq.Cyan) }
            },
            dismissButton = { TextButton(onClick = { retryItem = null }) { Text("Close", color = Bq.Muted) } },
        )
    }
    deleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteItem = null },
            containerColor = Bq.Surface,
            title = { Text("Delete received file?", color = Bq.Text) },
            text = { Muted("This permanently deletes ${item.displayName} from this phone.") },
            confirmButton = { TextButton(onClick = { vm.permanentlyDelete(item); deleteItem = null }) { Text("Delete", color = Bq.Red) } },
            dismissButton = { TextButton(onClick = { deleteItem = null }) { Text("Cancel", color = Bq.Muted) } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransferCard(
    item: TransferEntity,
    onFavorite: () -> Unit, onPause: () -> Unit, onResume: () -> Unit, onCancel: () -> Unit,
    onRetry: () -> Unit, onOpen: () -> Unit, onDelete: () -> Unit, onInstall: () -> Unit,
    onHold: () -> Unit = {},
) {
    val send = item.direction.equals("SEND", true)
    val (label, color) = when (item.status) {
        "SENDING" -> "Sending" to Bq.Cyan
        "RECEIVING" -> "Receiving" to Bq.Mint
        "QUEUED" -> "Queued" to Bq.Muted
        "WAITING_FOR_DEVICE" -> "Waiting for phone" to Bq.Yellow
        "PAUSED" -> "Paused" to Bq.Yellow
        "DONE" -> (if (send) "Sent" else "Received") to Bq.Mint
        "FAILED", "FAILED_SOURCE_MISSING" -> "Failed" to Bq.Red
        "CANCELLED", "REJECTED" -> "Cancelled" to Bq.Faint
        else -> item.status.lowercase().replaceFirstChar { it.uppercase() } to Bq.Muted
    }
    val isApp = item.displayName.endsWith(".apk", true) || item.displayName.endsWith(".apks", true)
    GlassCard(
        Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = onHold),
        padding = 14.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TransferItemIcon(item)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.displayName.removePrefix("outgoing-"), style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "$label · " + if (item.status in setOf("SENDING", "RECEIVING", "PAUSED")) "${MediaRepository.formatBytes(item.bytesDone)} of ${MediaRepository.formatBytes(item.bytes)}" else MediaRepository.formatBytes(item.bytes),
                    style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1,
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(if (item.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favourite", tint = if (item.favorite) Bq.Pink else Bq.Faint)
            }
        }
        if (item.status in setOf("SENDING", "RECEIVING", "PAUSED")) {
            Spacer(Modifier.height(10.dp))
            LinearBar(percent(item.bytesDone, item.bytes), Modifier.fillMaxWidth(), if (send) Bq.Primary else Bq.Receive)
        }
        val actions = buildList<@Composable androidx.compose.foundation.layout.RowScope.() -> Unit> {
            when {
                item.status in setOf("SENDING", "QUEUED", "RECEIVING") -> {
                    add { GhostButton("Pause", Modifier.weight(1f), Icons.Rounded.Pause, 40.dp, onClick = onPause) }
                    add { GhostButton("Cancel", Modifier.weight(1f), Icons.Rounded.Close, 40.dp, tint = Bq.Red, onClick = onCancel) }
                }
                item.status == "PAUSED" -> {
                    add { GradientButton("Resume", Modifier.weight(1f), icon = Icons.Rounded.PlayArrow, height = 40.dp, onClick = onResume) }
                    add { GhostButton("Cancel", Modifier.weight(1f), Icons.Rounded.Close, 40.dp, tint = Bq.Red, onClick = onCancel) }
                }
                send && item.status in setOf("FAILED", "WAITING_FOR_DEVICE", "FAILED_SOURCE_MISSING") ->
                    add { GradientButton("Retry", Modifier.weight(1f), icon = Icons.Rounded.Refresh, height = 40.dp, onClick = onRetry) }
                !send && item.status == "DONE" && !item.localPath.isNullOrBlank() -> {
                    add { GradientButton(if (isApp) "Install" else "Open", Modifier.weight(1f), icon = Icons.Rounded.OpenInNew, height = 40.dp, onClick = if (isApp) onInstall else onOpen) }
                    add { GhostButton("Delete", Modifier.weight(1f), Icons.Rounded.Delete, 40.dp, onClick = onDelete) }
                }
            }
        }
        if (actions.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            ButtonRow(spacing = 8.dp) { actions.forEach { it() } }
        }
    }
}
