package com.bqsqwad.share.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.BuildConfig
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.ads.AdManager
import com.bqsqwad.share.data.UserSettings
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.ButtonRow
import com.bqsqwad.share.design.Chip
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GlassCard
import com.bqsqwad.share.design.GradientButton
import com.bqsqwad.share.design.ListRow
import com.bqsqwad.share.design.SectionTitle
import com.bqsqwad.share.design.StatPill
import com.bqsqwad.share.design.ToggleRow

@Composable
fun MeScreen(nav: NavHostController, vm: ShareViewModel, ads: AdManager, activity: Activity, s: UserSettings) {
    val context = LocalContext.current
    val history by vm.history.collectAsState()
    val moved by vm.moved.collectAsState()
    val peers by vm.connectedPeerIds.collectAsState()
    val privacyRequired by ads.privacyOptionsRequired.collectAsState()
    val now = System.currentTimeMillis()
    val adFreeLeft = (s.adFreeUntil - now).coerceAtLeast(0)
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.notif(granted); if (!granted) context.toast("Allow notifications in Android settings to get completion alerts.", true)
    }
    val hasNotif = android.os.Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

    PageScaffold("Me", "Your sharing, your settings") {
        GlassCard(Modifier.fillMaxWidth(), corner = 28.dp, brush = Bq.Hero) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandLogo(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)), "BQ Sqwad Share")
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(android.os.Build.MODEL ?: "This phone", style = MaterialTheme.typography.titleLarge, color = Bq.Text)
                    Text(if (peers.isEmpty()) "Visible only while you share" else "Connected to ${peers.size} phone${if (peers.size > 1) "s" else ""}", style = MaterialTheme.typography.bodySmall, color = Bq.Muted)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill(MediaRepository.formatBytes(moved), "Shared", Modifier.weight(1f))
                StatPill(history.count { it.direction.equals("SEND", true) && it.status == "DONE" }.toString(), "Sent", Modifier.weight(1f))
                StatPill(history.count { it.direction.equals("RECEIVE", true) && it.status == "DONE" }.toString(), "Received", Modifier.weight(1f))
            }
            if (peers.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                ButtonRow { GhostButton("Disconnect", Modifier.weight(1f), Icons.Rounded.LinkOff, 44.dp) { vm.disconnectWifiDirect() } }
            }
        }

        // Rewarded ads: always opt-in.
        GlassCard(Modifier.fillMaxWidth()) {
            ListRow(
                if (adFreeLeft > 0) "Ad-free for ${adFreeLeft / 3_600_000}h ${(adFreeLeft % 3_600_000) / 60_000}m" else "Go ad-free for 24 hours",
                "Watch one short video. Optional, any time.", Icons.Rounded.Block, Bq.Success,
            )
            Spacer(Modifier.height(8.dp))
            ButtonRow {
                GradientButton("Remove ads", Modifier.weight(1f), brush = Bq.Success, height = 46.dp) {
                    ads.showAdFreeRewarded(activity, onReward = { vm.rewardAdFreeProgress(); context.toast("Enjoy 24 hours without ads.") }, onUnavailable = { context.toast("No video ready yet. Try again in a moment.") })
                }
                GradientButton("Unlock Pro tools", Modifier.weight(1f), brush = Bq.Warm, icon = Icons.Rounded.WorkspacePremium, height = 46.dp) {
                    ads.showPremiumRewarded(activity, onReward = { vm.premiumDay(); context.toast("Share to PC and Phone Clone unlocked for 24 hours.") }, onUnavailable = { context.toast("No video ready yet. Try again in a moment.") })
                }
            }
        }

        SectionTitle("Appearance")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("dark", "Midnight", Icons.Rounded.DarkMode), Triple("light", "Daylight", Icons.Rounded.LightMode), Triple("system", "Auto", Icons.Rounded.BrightnessAuto)).forEach { (id, label, icon) ->
                ThemeSwatch(label, icon, id, s.themeMode == id, Modifier.weight(1f)) { vm.theme(id) }
            }
        }

        SectionTitle("Accent")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("royal" to "Royal blue", "violet" to "Violet", "mint" to "Mint", "ember" to "Ember").forEach { (id, label) ->
                Chip(label, s.accent == id) { vm.accent(id) }
            }
        }

        SectionTitle("Preferences")
        GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow("Vibration feedback", "Gentle taps when you select and send", s.haptics) { vm.haptics(it) }
            ToggleRow("Completion alerts", "Notify me when a transfer finishes", s.notifications && hasNotif) { on ->
                if (!on) vm.notif(false)
                else if (android.os.Build.VERSION.SDK_INT >= 33 && !hasNotif) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else vm.notif(true)
            }
            ToggleRow("Help relay for others", "Off by default. Allows encrypted relaying when available.", s.relayParticipationEnabled) { vm.relayParticipation(it) }
        }

        SectionTitle("Privacy & support")
        GlassCard(Modifier.fillMaxWidth(), padding = 6.dp) {
            if (privacyRequired || BuildConfig.DEBUG) ListRow("Ad privacy choices", "Change your ad consent", Icons.Rounded.PrivacyTip, Bq.VioletBrush, onClick = {
                runCatching { ads.privacyOptions(activity) }.onFailure { context.toast("Privacy options are not available right now.") }
            })
            ListRow("Privacy Policy", null, Icons.Rounded.Policy, Bq.Primary, onClick = { context.openUrl(PRIVACY_URL) })
            ListRow("Terms of Service", null, Icons.Rounded.Description, Bq.Primary, onClick = { context.openUrl(TERMS_URL) })
            ListRow("Contact support", SUPPORT_EMAIL, Icons.Rounded.Email, Bq.Receive, onClick = { context.emailSupport() })
            ListRow("Rate BQ Sqwad Share", "Tell others what you think", Icons.Rounded.Star, Bq.Warm, onClick = { context.openUrl("https://play.google.com/store/apps/details?id=${context.packageName}") })
            ListRow("About", "Version ${BuildConfig.VERSION_NAME}", Icons.Rounded.Info, Bq.Primary, onClick = { nav.go(Routes.ABOUT) })
            if (BuildConfig.DEBUG) ListRow("Ad diagnostics", "Debug builds only", Icons.Rounded.Info, Bq.Danger, onClick = { nav.go(Routes.DEBUG) })
        }
        ButtonRow { GhostButton("Clear transfer history", Modifier.weight(1f), height = 44.dp, tint = Bq.Red) { vm.clearHistory(); context.toast("History cleared. Your files were kept.") } }
    }
}


/** Mini preview of each theme so people see what they pick. */
@Composable
private fun ThemeSwatch(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, id: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val bg = when (id) { "light" -> Color(0xFFF3F6FC); "dark" -> Color(0xFF050A1A); else -> Color(0xFF7A869F) }
    val card = when (id) { "light" -> Color.White; "dark" -> Color(0xFF16224A); else -> Color(0xFFDDE4F1) }
    androidx.compose.foundation.layout.Column(
        modifier.clip(shape).background(Bq.Card)
            .border(if (selected) 2.dp else 1.dp, if (selected) Bq.Blue else Bq.Stroke, shape)
            .clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(12.dp))
                .background(if (id == "system") Brush.horizontalGradient(0.5f to Color(0xFF050A1A), 0.5f to Color(0xFFF3F6FC)) else Brush.linearGradient(listOf(bg, bg))),
        ) {
            androidx.compose.foundation.layout.Box(Modifier.padding(8.dp).fillMaxWidth(0.7f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(card))
            androidx.compose.foundation.layout.Box(Modifier.align(Alignment.BottomStart).padding(8.dp).size(width = 34.dp, height = 14.dp).clip(RoundedCornerShape(7.dp)).background(Bq.Primary))
            if (selected) androidx.compose.material3.Icon(Icons.Rounded.CheckCircle, null, tint = Bq.Blue, modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(18.dp).background(Color.White, RoundedCornerShape(50)))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(icon, null, tint = if (selected) Bq.Blue else Bq.Muted, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Bq.Text, maxLines = 1)
        }
    }
}
