package com.bqsqwad.share.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.ads.AdManager
import com.bqsqwad.share.ads.AdUnits
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.ButtonRow
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GlassCard
import com.bqsqwad.share.design.GradientButton
import com.bqsqwad.share.design.IconBubble
import com.bqsqwad.share.design.LinearBar
import com.bqsqwad.share.design.ListRow
import com.bqsqwad.share.design.SectionTitle
import com.bqsqwad.share.design.StatPill
import com.bqsqwad.share.design.ToolTile

/** Lets other screens open the Files tab on a given category. */
object FilesTabState { var pending by mutableStateOf<String?>(null) }

@Composable
fun HomeScreen(nav: NavHostController, vm: ShareViewModel, @Suppress("UNUSED_PARAMETER") ads: AdManager, inlineAds: Boolean) {
    val peers by vm.connectedPeerIds.collectAsState()
    val history by vm.history.collectAsState()
    val moved by vm.moved.collectAsState()
    val (free, total) = remember { vm.storage() }
    val connected = peers.isNotEmpty()
    val active = history.filter { it.status in setOf("SENDING", "RECEIVING") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandLogo(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)), "BQ Sqwad Share")
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("BQ Sqwad Share", style = MaterialTheme.typography.titleLarge, color = Bq.Text)
                Text("by BQ Sqwad Technologies", style = MaterialTheme.typography.labelSmall, color = Bq.Muted)
            }
            RoundIcon(Icons.Rounded.Search, "Search files") { nav.go(Routes.SEARCH) }
            Spacer(Modifier.width(8.dp))
            RoundIcon(Icons.AutoMirrored.Rounded.Chat, "Chat with connected phone") { nav.go(Routes.CHAT) }
        }

        // Hero
        GlassCard(
            Modifier.fillMaxWidth(), corner = 30.dp, padding = 22.dp,
            brush = Brush.linearGradient(listOf(Color(0xFF13245C), Color(0xFF0B1A47), Color(0xFF0A2B4D))),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (connected) Bq.Mint else Bq.Cyan))
                Text(
                    if (connected) "Connected to ${peers.size} phone${if (peers.size > 1) "s" else ""} · encrypted" else "Offline sharing · uses no mobile data",
                    style = MaterialTheme.typography.labelMedium, color = Bq.Muted, modifier = Modifier.padding(start = 8.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(if (connected) "Ready when you are." else "Share anything.\nNo internet needed.", style = MaterialTheme.typography.displaySmall, color = Bq.Text)
            Spacer(Modifier.height(6.dp))
            Text(
                if (connected) "Pick files and they fly straight to the other phone." else "Apps, photos, videos, music and whole folders, phone to phone over Wi-Fi Direct.",
                style = MaterialTheme.typography.bodyMedium, color = Bq.Muted,
            )
            Spacer(Modifier.height(20.dp))
            if (connected) {
                ButtonRow {
                    GradientButton("Send files", Modifier.weight(1f), icon = Icons.Rounded.Send) { FilesTabState.pending = "apps"; nav.goTab(Routes.FILES) }
                    GhostButton("Disconnect", Modifier.weight(1f), icon = Icons.Rounded.LinkOff) { vm.disconnectWifiDirect() }
                }
            } else {
                ButtonRow {
                    GradientButton("Send", Modifier.weight(1f), icon = Icons.Rounded.Send) { nav.go(Routes.SEND) }
                    GradientButton("Receive", Modifier.weight(1f), brush = Bq.Receive, icon = Icons.Rounded.CallReceived) { nav.go(Routes.RECEIVE) }
                }
            }
        }

        if (active.isNotEmpty()) {
            val done = active.sumOf { it.bytesDone }; val all = active.sumOf { it.bytes }
            GlassCard(Modifier.fillMaxWidth(), onClick = { nav.goTab(Routes.TRANSFERS) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Rounded.WifiTethering, Bq.Receive, 40.dp, 20.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("${active.size} transfer${if (active.size > 1) "s" else ""} in progress", style = MaterialTheme.typography.titleSmall, color = Bq.Text)
                        Text("${MediaRepository.formatBytes(done)} of ${MediaRepository.formatBytes(all)}", style = MaterialTheme.typography.bodySmall, color = Bq.Muted)
                    }
                    Text("${(percent(done, all) * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = Bq.Cyan)
                }
                Spacer(Modifier.height(10.dp))
                LinearBar(percent(done, all), Modifier.fillMaxWidth(), Bq.Receive)
            }
        }

        // Categories
        SectionTitle("Pick what to share")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(
                Triple("Apps", Icons.Rounded.Android, Bq.Success) to "apps",
                Triple("Photos", Icons.Rounded.Photo, Bq.Hot) to "photos",
                Triple("Videos", Icons.Rounded.Videocam, Bq.Warm) to "videos",
                Triple("Music", Icons.Rounded.MusicNote, Bq.VioletBrush) to "music",
                Triple("Files", Icons.AutoMirrored.Rounded.InsertDriveFile, Bq.Primary) to "files",
                Triple("Contacts", Icons.Rounded.Contacts, Bq.Receive) to "contacts",
            ).forEach { (t, key) ->
                Column(
                    Modifier.width(64.dp).clip(RoundedCornerShape(16.dp)).clickable { FilesTabState.pending = key; nav.goTab(Routes.FILES) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconBubble(t.second, t.third, 54.dp, 26.dp, 18.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(t.first, style = MaterialTheme.typography.labelMedium, color = Bq.Text, maxLines = 1)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatPill(MediaRepository.formatBytes(moved), "Shared so far", Modifier.weight(1f))
            StatPill("0 MB", "Mobile data used", Modifier.weight(1f))
            StatPill(MediaRepository.formatBytes(free), "Free space", Modifier.weight(1f))
        }

        SectionTitle("Beyond sharing")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolTile("Courier Pack", "Encrypted bundle for any route", Icons.Rounded.Inventory2, Bq.Hot, Modifier.weight(1f), badge = "NEW") { nav.go(Routes.COURIER) }
            ToolTile("Share to PC", "Any browser, no cable", Icons.Rounded.Laptop, Bq.Primary, Modifier.weight(1f)) { nav.go(Routes.COMPUTER) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolTile("Phone Clone", "Move to a new phone", Icons.Rounded.PhonelinkSetup, Bq.Warm, Modifier.weight(1f)) { nav.go(Routes.CLONE) }
            ToolTile("Group share", "Many phones at once", Icons.Rounded.Groups, Bq.Receive, Modifier.weight(1f)) { nav.go(Routes.TEAM) }
        }

        FeedAd(inlineAds, AdUnits.HOME_NATIVE, large = true)

        val recent = history.filter { it.status != "DELETED" }.take(4)
        if (recent.isNotEmpty()) {
            SectionTitle("Recent") {
                Text("See all", style = MaterialTheme.typography.labelLarge, color = Bq.Cyan, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { nav.goTab(Routes.TRANSFERS) }.padding(6.dp))
            }
            GlassCard(Modifier.fillMaxWidth(), padding = 6.dp) {
                recent.forEach { item ->
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TransferItemIcon(item)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(item.displayName.removePrefix("outgoing-"), style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (item.direction.equals("SEND", true)) "Sent · " else "Received · ") + MediaRepository.formatBytes(item.bytes),
                                style = MaterialTheme.typography.bodySmall, color = Bq.Muted,
                            )
                        }
                    }
                }
            }
        } else {
            GlassCard(Modifier.fillMaxWidth()) {
                ListRow("Your files stay private", "Transfers are encrypted and go phone to phone, never through our servers.", Icons.Rounded.Shield, Bq.Success)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Bq.Card)) {
        Icon(icon, label, tint = Bq.Text, modifier = Modifier.size(21.dp))
    }
}
