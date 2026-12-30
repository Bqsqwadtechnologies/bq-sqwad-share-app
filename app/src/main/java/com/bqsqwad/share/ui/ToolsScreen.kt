package com.bqsqwad.share.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.ads.AdUnits
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.SectionTitle
import com.bqsqwad.share.design.ToolTile

private data class ToolDef(val title: String, val sub: String, val icon: ImageVector, val brush: Brush, val route: String, val badge: String? = null)

@Composable
fun ToolsScreen(nav: NavHostController, @Suppress("UNUSED_PARAMETER") vm: ShareViewModel, inlineAds: Boolean) {
    val share = listOf(
        ToolDef("Courier Pack", "Encrypted bundle, any route", Icons.Rounded.Inventory2, Bq.Hot, Routes.COURIER, "NEW"),
        ToolDef("Share to PC", "Any browser on the same Wi-Fi", Icons.Rounded.Laptop, Bq.Primary, Routes.COMPUTER),
        ToolDef("Phone Clone", "Move to a new phone", Icons.Rounded.PhonelinkSetup, Bq.Warm, Routes.CLONE),
        ToolDef("Group share", "Many phones at once", Icons.Rounded.Groups, Bq.Receive, Routes.TEAM),
        ToolDef("Folder transfer", "Whole folders, intact", Icons.Rounded.FolderZip, Bq.VioletBrush, Routes.FOLDER),
        ToolDef("Bluetooth", "No Wi-Fi? Still works", Icons.Rounded.Bluetooth, Bq.Primary, Routes.BLUETOOTH),
        ToolDef("Contacts", "Send contact cards", Icons.Rounded.Contacts, Bq.Success, Routes.CONTACTS),
        ToolDef("Device hub", "Nearby & trusted phones", Icons.Rounded.Devices, Bq.Receive, Routes.DEVICE_HUB),
        ToolDef("Secure chat", "Message a connected phone", Icons.AutoMirrored.Rounded.Chat, Bq.VioletBrush, Routes.CHAT),
    )
    val phone = listOf(
        ToolDef("Storage insight", "What fills your phone", Icons.Rounded.PieChart, Bq.Warm, Routes.STORAGE),
        ToolDef("Deep clean", "Free space safely", Icons.Rounded.CleaningServices, Bq.Success, Routes.CLEANER),
        ToolDef("Private vault", "Fingerprint-locked files", Icons.Rounded.Lock, Bq.Hot, Routes.VAULT),
        ToolDef("Favourites", "Files you starred", Icons.Rounded.Favorite, Bq.Danger, Routes.FAVORITES),
        ToolDef("Search", "Find any file fast", Icons.Rounded.Search, Bq.Primary, Routes.SEARCH),
    )
    PageScaffold("Tools", "Everything beyond simple sharing") {
        SectionTitle("Share smarter")
        Grid(share, nav)
        FeedAd(inlineAds, AdUnits.TEAM_NATIVE)
        SectionTitle("Phone care")
        Grid(phone, nav)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun Grid(items: List<ToolDef>, nav: NavHostController) {
    items.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { t -> ToolTile(t.title, t.sub, t.icon, t.brush, Modifier.weight(1f).heightIn(min = 124.dp), t.badge) { nav.go(t.route) } }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}
