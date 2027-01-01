package com.bqsqwad.share.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bqsqwad.share.ads.NativeSlot
import com.bqsqwad.share.design.AuroraBackground
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.RadarPulse
import com.bqsqwad.share.design.TopBar

const val PRIVACY_URL = "https://bqsqwadtechnologies.github.io/privacy-policy-/privacy.html"
const val TERMS_URL = "https://bqsqwadtechnologies.github.io/privacy-policy-/bq-sqwad-share-terms.html"
const val SUPPORT_EMAIL = "bqsqwadtechnologies@bqsqwadai.com"

object Routes {
    const val HOME = "home"
    const val FILES = "files"
    const val TRANSFERS = "history"
    const val TOOLS = "tools"
    const val ME = "me"
    const val SEND = "send"
    const val RECEIVE = "receive"
    const val SCAN = "scan"
    const val COURIER = "courier"
    const val COMPUTER = "computer"
    const val CLONE = "clone"
    const val CHAT = "chat"
    const val VAULT = "private-vault"
    const val BLUETOOTH = "bluetooth"
    const val CONTACTS = "contacts"
    const val FOLDER = "folder-transfer"
    const val DEVICE_HUB = "device-hub"
    const val TEAM = "team-sharing"
    const val STORAGE = "storage-intelligence"
    const val CLEANER = "cleaner"
    const val FAVORITES = "favorites"
    const val SEARCH = "search"
    const val ABOUT = "about"
    const val DEBUG = "debug"

    val tabs = listOf(HOME, FILES, TRANSFERS, TOOLS, ME)
    /** Full-screen ads never interrupt these pages (pairing, scanning, typing, private files). Banners and native ads still show. */
    val adFree = setOf(SEND, RECEIVE, SCAN, COURIER, COMPUTER, CHAT, VAULT, BLUETOOTH, CONTACTS, FOLDER, DEVICE_HUB, DEBUG)
}

fun Context.toast(text: String, long: Boolean = false) =
    Toast.makeText(this, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

fun Context.openUrl(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.onFailure { toast("No browser is available on this device.") }
}

fun Context.emailSupport(subject: String = "BQ Sqwad Share") {
    runCatching {
        startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL?subject=" + Uri.encode(subject))))
    }.onFailure { toast("No email app is available on this device.") }
}

/** Standard full-screen page: aurora background, top bar and a scrolling column. */
@Composable
fun PageScaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scroll: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
    nativeUnit: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    AuroraBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(title, subtitle, onBack, actions)
            val m = Modifier.fillMaxWidth().weight(1f)
            Column(
                (if (scroll) m.verticalScroll(rememberScrollState()) else m).padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                content()
                if (nativeUnit != null) { Spacer(Modifier.height(8.dp)); FeedAd(false, nativeUnit) }
                if (scroll) Spacer(Modifier.height(24.dp).navigationBarsPadding())
            }
        }
    }
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, center: Boolean = false) =
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = Bq.Muted, textAlign = if (center) TextAlign.Center else null)

@Composable
fun Title(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.typography.titleMedium, color = Bq.Text)

/** Native ad in a list, with breathing room. Renders nothing when ads are off or none loaded. */
/** True whenever consent allows ads; set once in the app shell. */
val LocalAdsOn = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun FeedAd(enabled: Boolean, unit: String, large: Boolean = false) {
    if (!enabled && !LocalAdsOn.current) return
    NativeSlot(enabled = true, adUnitId = unit, modifier = Modifier.padding(vertical = 2.dp), large = large)
}

enum class PairState { Waiting, Connecting, Connected, Failed }

/** Two phones with a pulsing link: the shared pairing visual for send, receive and scan. */
@Composable
fun PairingVisual(state: PairState, size: Dp = 220.dp) {
    val t = rememberInfiniteTransition(label = "pair")
    val beat by t.animateFloat(0.92f, 1.06f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "beat")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (state == PairState.Waiting || state == PairState.Connecting) RadarPulse(Modifier.fillMaxSize(), color = if (state == PairState.Waiting) Bq.Cyan else Bq.Mint)
        val (brush, icon) = when (state) {
            PairState.Connected -> Bq.Success to Icons.Rounded.Check
            PairState.Failed -> Bq.Danger to Icons.Rounded.Close
            else -> Bq.Primary to Icons.Rounded.PhoneAndroid
        }
        Box(
            Modifier.size(size * 0.36f).scale(if (state == PairState.Connected || state == PairState.Failed) 1f else beat).clip(CircleShape).background(brush),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.17f)) }
    }
}

fun percent(done: Long, total: Long): Float = if (total > 0L) (done.toFloat() / total).coerceIn(0f, 1f) else 0f

fun formatSpeed(bytesPerSecond: Double): String = when {
    bytesPerSecond >= 1_048_576 -> "%.1f MB/s".format(bytesPerSecond / 1_048_576)
    bytesPerSecond >= 1024 -> "%.0f KB/s".format(bytesPerSecond / 1024)
    else -> "%.0f B/s".format(bytesPerSecond)
}

fun formatEta(seconds: Long): String = when {
    seconds <= 0 -> "almost done"
    seconds < 60 -> "${seconds}s left"
    seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s left"
    else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
}

fun isActive(status: String) = status in setOf("SENDING", "RECEIVING", "QUEUED", "WAITING_FOR_DEVICE", "PAUSED")
