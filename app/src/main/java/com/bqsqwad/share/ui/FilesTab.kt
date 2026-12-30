package com.bqsqwad.share.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.design.Chip
import com.bqsqwad.share.design.TopBar

@Composable
fun FilesTab(nav: NavHostController, vm: ShareViewModel) {
    var tab by rememberSaveable { mutableStateOfSaveable("apps") }
    LaunchedEffect(FilesTabState.pending) { FilesTabState.pending?.let { tab = it; FilesTabState.pending = null } }
    val tabs = listOf(
        Triple("apps", "Apps", Icons.Rounded.Android),
        Triple("photos", "Photos", Icons.Rounded.Photo),
        Triple("videos", "Videos", Icons.Rounded.Videocam),
        Triple("music", "Music", Icons.Rounded.MusicNote),
        Triple("files", "Files", Icons.AutoMirrored.Rounded.InsertDriveFile),
        Triple("contacts", "Contacts", Icons.Rounded.Contacts),
        Triple("received", "Received", Icons.Rounded.CallReceived),
        Triple("sent", "Sent", Icons.Rounded.CallMade),
    )
    Column(Modifier.fillMaxSize()) {
        TopBar("Files", "Tap to select · tap Send when ready") { RoundIcon(Icons.Rounded.Search, "Search") { nav.go(Routes.SEARCH) } }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { tabs.forEach { (id, label, icon) -> Chip(label, tab == id, icon = icon) { tab = id } } }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(tab) {
                when (tab) {
                    "photos", "videos", "music" -> MediaLibraryScreen(initialKind = tab, compact = true, nav = nav, vm = vm)
                    "contacts" -> ContactTransferScreen(nav, vm)
                    else -> FilesBrowser(nav, vm, initialTab = tab, showCategoryTabs = false, showSearch = tab == "files" || tab == "apps")
                }
            }
        }
    }
}

private fun mutableStateOfSaveable(v: String) = androidx.compose.runtime.mutableStateOf(v)
