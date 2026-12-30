package com.bqsqwad.share.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import java.io.File
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.core.graphics.drawable.toBitmap
import androidx.core.content.FileProvider
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.data.TransferEntity
import com.bqsqwad.share.files.FileUtilities
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesBrowser(nav: NavHostController, vm: ShareViewModel, initialTab: String = "apps", showCategoryTabs: Boolean = true, showSearch: Boolean = true, externalSearchQuery: String? = null, onSelectionChanged: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val history by vm.history.collectAsState()
    val tabs = listOf("Apps", "Photos", "Videos", "Music", "Documents", "Files", "Received", "Sent")
    var tab by remember(initialTab) { mutableStateOf(initialTab.lowercase().let { key -> when (key) { "photos", "pictures" -> "Photos"; "videos" -> "Videos"; "music" -> "Music"; "documents" -> "Documents"; "files" -> "Files"; "received" -> "Received"; "sent" -> "Sent"; else -> "Apps" } }) }
    var refresh by remember { mutableStateOf(0) }
    var media by remember { mutableStateOf(emptyList<ShareMediaItem>()) }
    var apps by remember { mutableStateOf(emptyList<ShareAppItem>()) }
    val selected = remember { mutableStateMapOf<String, Long>() }
    val selectedUris = remember { mutableStateMapOf<String, Uri>() }
    val selectedFiles = remember { mutableStateMapOf<String, List<File>>() }
    LaunchedEffect(selected.size) { onSelectionChanged(selected.isNotEmpty()) }
    LaunchedEffect(selected.toMap(), selectedUris.toMap(), selectedFiles.toMap()) {
        val uris = selectedUris.values.toList()
        val files = selectedFiles.values.flatten()
        if (uris.isNotEmpty() || files.isNotEmpty()) vm.addSelectedTransferItems(uris, files)
    }
    LaunchedEffect(vm) {
        launch {
            vm.selectedTransferUris.collect { uris ->
                if (uris.isEmpty() && vm.selectedTransferFiles.value.isEmpty()) {
                    selected.clear()
                    selectedUris.clear()
                    selectedFiles.clear()
                }
            }
        }
        launch {
            vm.selectedTransferFiles.collect { files ->
                if (files.isEmpty() && vm.selectedTransferUris.value.isEmpty()) {
                    selected.clear()
                    selectedUris.clear()
                    selectedFiles.clear()
                }
            }
        }
    }
    var shareDialog by remember { mutableStateOf(false) }
    var deleteReceivedItem by remember { mutableStateOf<TransferEntity?>(null) }
    var previewItem by remember { mutableStateOf<ShareMediaItem?>(null) }
    var appInfo by remember { mutableStateOf<ShareAppItem?>(null) }
    var archiving by remember { mutableStateOf(false) }
    var extracting by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf(externalSearchQuery.orEmpty()) }
    LaunchedEffect(externalSearchQuery) { if (externalSearchQuery != null) searchText = externalSearchQuery }
    var sortBySize by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val requestMedia = rememberMediaPermissionRequest(tab) { refresh++ }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            val metadata = runCatching {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
                var size = 0L
                context.contentResolver.query(
                    uri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE),
                    null, null, null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                        if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex).coerceAtLeast(0L)
                    }
                }
                name to size
            }.getOrElse {
                Toast.makeText(context, "One selected file could not be accessed.", Toast.LENGTH_LONG).show()
                return@forEach
            }
            val key = "document:$uri"
            selected[key] = metadata.second
            selectedUris[key] = uri
        }
    }
    val visibleApps = remember(apps, searchText) { apps.filter { it.label.contains(searchText.trim(), true) || it.packageName.contains(searchText.trim(), true) } }
    val visibleMedia = remember(media, searchText, sortBySize) {
        media.filter { it.name.contains(searchText.trim(), ignoreCase = true) }
            .let { rows -> if (sortBySize) rows.sortedByDescending { it.sizeBytes } else rows.sortedBy { it.name.lowercase() } }
    }
    val received = when (tab) {
        "Received" -> history.filter { it.direction.equals("RECEIVE", true) && it.status != "DELETED" && it.displayName.contains(searchText.trim(), true) }
        "Sent" -> history.filter { it.direction.equals("SEND", true) && it.status != "DELETED" && it.displayName.contains(searchText.trim(), true) }
        else -> emptyList()
    }

    LaunchedEffect(tab, refresh) {
        try {
            when (tab) {
                "Apps" -> apps = withContext(Dispatchers.IO) { MediaRepository.loadApps(context) }
                "Received", "Sent" -> media = emptyList()
                else -> media = withContext(Dispatchers.IO) { MediaRepository.load(context, tab) }
            }
        } catch (failure: kotlinx.coroutines.CancellationException) {
            throw failure
        } catch (failure: Exception) {
            apps = emptyList()
            media = emptyList()
            Toast.makeText(context, "This library could not be opened. Check file permissions and try again.", Toast.LENGTH_LONG).show()
        }
    }

    fun select(key: String, size: Long) {
        if (selected.containsKey(key)) selected.remove(key) else selected[key] = size
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun selectLocal(key: String, files: List<File>, size: Long) {
        val wasSelected = selected.containsKey(key)
        select(key, size)
        if (wasSelected) selectedFiles.remove(key) else selectedFiles[key] = files.filter { it.isFile }
    }

    BackHandler(enabled = selected.isNotEmpty()) { selected.clear(); selectedUris.clear(); selectedFiles.clear() }

    val mediaPermissionNeeded = tab in listOf("Photos", "Videos", "Music") && !MediaPermissions.hasMedia(context, tab)
    val documentPickerNeeded = tab == "Files" || tab == "Documents"

    Column(Modifier.fillMaxSize()) {
        if (showCategoryTabs) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { label ->
                FilterChip(
                    selected = tab == label,
                    onClick = { tab = label; selected.clear(); selectedUris.clear(); selectedFiles.clear() },
                    label = { Text(label) },
                    leadingIcon = {
                        val icon = when (label) {
                            "Apps" -> Icons.Filled.Apps
                            "Photos" -> Icons.Filled.PhotoLibrary
                            "Videos" -> Icons.Filled.VideoLibrary
                            "Music" -> Icons.Filled.MusicNote
                            "Received" -> Icons.Filled.Download
                            "Sent" -> Icons.Filled.Send
                            else -> Icons.Filled.FolderOpen
                        }
                        androidx.compose.material3.Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
            }
        }
        }
        if (showSearch && tab != "Received" && tab != "Sent") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Search ${tab.lowercase()}") },
                )
                FilterChip(
                    selected = sortBySize,
                    onClick = { sortBySize = !sortBySize },
                    label = { Text(if (sortBySize) "Largest" else "A–Z") },
                )
            }
        }
        if (tab == "Apps") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text(
                    if (selected.isEmpty()) "Hold an app to select it. Then tap other apps to add them."
                    else "Tap more apps to select them, then choose Send below.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        when {
            mediaPermissionNeeded -> Column(Modifier.padding(20.dp)) {
                Text("Allow media access to browse $tab.")
                Button(onClick = requestMedia) { Text("Grant access") }
            }
            documentPickerNeeded -> Column(Modifier.weight(1f).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (tab == "Documents") "Choose documents from your device. Android will show its secure file picker, so BQ Sqwad Share does not need unrestricted storage access."
                    else "Choose files from your device using Android’s secure file picker. You can select multiple files and send them together.",
                )
                Button(onClick = {
                    documentPicker.launch(
                        if (tab == "Documents") arrayOf(
                            "application/pdf", "text/plain", "text/csv", "application/json",
                            "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            "application/zip",
                        ) else arrayOf("*/*"),
                    )
                }) { Text(if (tab == "Documents") "Browse documents" else "Browse files") }
                if (selectedUris.isNotEmpty()) {
                    Text("${selectedUris.size} item(s) selected · ${MediaRepository.formatBytes(selected.values.sum())}")
                    selectedUris.forEach { (key, uri) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(uri.lastPathSegment?.substringAfterLast("/") ?: "Selected file", Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = { selected.remove(key); selectedUris.remove(key) }) { Icon(Icons.Filled.Close, contentDescription = "Remove selected item") }
                        }
                    }
                }
            }
            else -> LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (tab !in listOf("Received", "Sent") && (visibleMedia.isNotEmpty() || visibleApps.isNotEmpty())) {
                    item(key = "bulk-selection") {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                selected.size.toString() + " selected · " + MediaRepository.formatBytes(selected.values.sum()),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            IconButton(onClick = {
                                if (tab == "Apps") {
                                    visibleApps.forEach { app ->
                                        val files = app.apkPaths.map(::File).filter { it.isFile }
                                        selected[app.packageName] = files.sumOf { it.length() }
                                        selectedFiles[app.packageName] = files
                                    }
                                } else {
                                    visibleMedia.forEach { item ->
                                        selected[item.key] = item.sizeBytes
                                        selectedUris[item.key] = item.uri
                                    }
                                }
                            }) { Icon(Icons.Filled.SelectAll, contentDescription = "Select all") }
                            IconButton(onClick = { selected.clear(); selectedUris.clear(); selectedFiles.clear() }) { Icon(Icons.Filled.Close, contentDescription = "Cancel selection") }
                        }
                    }
                }
                if (tab == "Apps") {
                    val installedApps = visibleApps.filterNot { it.isSystem }
                    val systemAppItems = visibleApps.filter { it.isSystem }
                    items(installedApps, key = { "installed:${it.packageName}" }) { app ->
                        val isSelected = selected.containsKey(app.packageName)
                        val appIcon = remember(app.packageName) {
                            runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap().asImageBitmap() }.getOrNull()
                        }
                        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).combinedClickable(
                            onClick = {
                                val appFiles = app.apkPaths.map(::File)
                                val appSize = app.apkPaths.sumOf { runCatching { File(it).length() }.getOrDefault(0L) }
                                if (selected.isNotEmpty()) selectLocal(app.packageName, appFiles, appSize)
                                else appInfo = app
                            },
                            onLongClick = {
                                if (!isSelected) selectLocal(
                                    app.packageName,
                                    app.apkPaths.map(::File),
                                    app.apkPaths.sumOf { runCatching { File(it).length() }.getOrDefault(0L) },
                                )
                            },
                        )) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (appIcon != null) Image(appIcon, contentDescription = app.label, modifier = Modifier.size(48.dp))
                                else Icon(Icons.Filled.Apps, contentDescription = "App icon", modifier = Modifier.size(48.dp))
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(app.label, style = MaterialTheme.typography.titleSmall)
                                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                                }
                                if (isSelected) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    if (systemAppItems.isNotEmpty()) {
                        item(key = "system-apps-subheading") {
                            Text(
                                "System Apps",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 18.dp, bottom = 6.dp),
                            )
                        }
                    }
                    items(systemAppItems, key = { "system:${it.packageName}" }) { app ->
                        val isSelected = selected.containsKey(app.packageName)
                        val appIcon = remember(app.packageName) {
                            runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap().asImageBitmap() }.getOrNull()
                        }
                        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).combinedClickable(
                            onClick = {
                                val appFiles = app.apkPaths.map(::File)
                                val appSize = app.apkPaths.sumOf { runCatching { File(it).length() }.getOrDefault(0L) }
                                if (selected.isNotEmpty()) selectLocal(app.packageName, appFiles, appSize)
                                else appInfo = app
                            },
                            onLongClick = {
                                if (!isSelected) selectLocal(
                                    app.packageName,
                                    app.apkPaths.map(::File),
                                    app.apkPaths.sumOf { runCatching { File(it).length() }.getOrDefault(0L) },
                                )
                            },
                        )) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (appIcon != null) Image(appIcon, contentDescription = app.label, modifier = Modifier.size(48.dp))
                                else Icon(Icons.Filled.Apps, contentDescription = "App icon", modifier = Modifier.size(48.dp))
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(app.label, style = MaterialTheme.typography.titleSmall)
                                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                                }
                                if (isSelected) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    if (visibleApps.isEmpty()) item { Text(if (searchText.isBlank()) "No apps found." else "No matching apps.", Modifier.padding(16.dp)) }
                } else if (tab == "Received" || tab == "Sent") {
                    items(received, key = { it.id }) { item ->
                        val key = "transfer:${item.id}"
                        val isSelected = selected.containsKey(key)
                        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).combinedClickable(
                            onClick = { selectLocal(key, listOfNotNull(item.localPath?.let(::File)), item.bytes) },
                            onLongClick = { if (!isSelected) selectLocal(key, listOfNotNull(item.localPath?.let(::File)), item.bytes) },
                        )) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(MediaRepository.formatBytes(item.bytes), style = MaterialTheme.typography.bodySmall)
                                }
                                if (tab == "Received") {
                                    TextButton(
                                        onClick = { openReceivedFile(context, item) },
                                        enabled = item.localPath?.let { File(it).isFile && File(it).canRead() } == true,
                                    ) { Text(receivedActionLabel(context, item)) }
                                    IconButton(onClick = { deleteReceivedItem = item }) { Icon(Icons.Filled.Delete, contentDescription = "Delete received item") }
                                }
                                if (isSelected) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                } else {
                    items(visibleMedia, key = { it.key }) { item ->
                        val isSelected = selected.containsKey(item.key)
                        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).combinedClickable(
                            onClick = {
                                if (selected.isNotEmpty() || selected.containsKey(item.key)) {
                                    val wasSelected = selected.containsKey(item.key)
                                    select(item.key, item.sizeBytes)
                                    if (wasSelected) selectedUris.remove(item.key) else selectedUris[item.key] = item.uri
                                } else if (tab == "Photos") {
                                    previewItem = item
                                } else runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(item.uri, item.mimeType)
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                }.onFailure { Toast.makeText(context, "No compatible app could open this item.", Toast.LENGTH_SHORT).show() }
                            },
                            onLongClick = { if (!isSelected) { select(item.key, item.sizeBytes); selectedUris[item.key] = item.uri } },
                        )) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
                                    if (tab == "Photos") {
                                        AsyncImage(
                                            model = item.uri,
                                            contentDescription = item.name,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                        )
                                    } else if (tab == "Videos") {
                                        VideoThumbnail(item.uri, item.name, Modifier.fillMaxSize())
                                    } else {
                                        Icon(
                                            imageVector = if (tab == "Music") Icons.Filled.MusicNote else Icons.Filled.FolderOpen,
                                            contentDescription = null,
                                            modifier = Modifier.size(42.dp),
                                        )
                                    }
                                    if (isSelected) {
                                        Surface(
                                            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(25.dp),
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                        ) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(2.dp),
                                            )
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                                    Text(MediaRepository.formatBytes(item.sizeBytes) + " · " + item.mimeType, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                if (isSelected) Text("✓", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (visibleMedia.isEmpty()) item { Text(if (searchText.isBlank()) "No items found in $tab." else "No matches for your search.", Modifier.padding(16.dp)) }
                }
            }
        }
        if (selected.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${selected.size} selected", style = MaterialTheme.typography.titleSmall)
                        Text(MediaRepository.formatBytes(selected.values.sum()), style = MaterialTheme.typography.bodySmall)
                    }
                    val selectedZip = selectedFiles.values.flatten().singleOrNull()?.takeIf {
                        it.isFile && it.extension.equals("zip", ignoreCase = true)
                    }
                    if (selectedZip != null) {
                        TextButton(
                            enabled = !extracting,
                            onClick = {
                                scope.launch {
                                    extracting = true
                                    try {
                                        val extracted = withContext(Dispatchers.IO) {
                                            val destination = File(
                                                File(context.getExternalFilesDir(null), "Extracted"),
                                                "${selectedZip.nameWithoutExtension}-${System.currentTimeMillis()}",
                                            )
                                            FileUtilities.extractZip(selectedZip, destination)
                                        }
                                        Toast.makeText(
                                            context,
                                            "Extracted ${extracted.size} file(s) to the app's Extracted folder.",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    } catch (error: Exception) {
                                        Toast.makeText(context, error.message ?: "Could not extract archive.", Toast.LENGTH_LONG).show()
                                    } finally {
                                        extracting = false
                                    }
                                }
                            },
                        ) { Icon(Icons.Filled.Unarchive, contentDescription = if (extracting) "Extracting" else "Unzip") }
                    }
                    TextButton(
                        enabled = !archiving && !extracting,
                        onClick = {
                            scope.launch {
                                archiving = true
                                val staged = mutableListOf<File>()
                                try {
                                    val inputs = withContext(Dispatchers.IO) {
                                        val local = selectedFiles.values.flatten().filter { it.isFile }
                                        val copied = selectedUris.values.mapIndexedNotNull { index, uri ->
                                            runCatching {
                                                val name = (uri.lastPathSegment?.substringAfterLast('/') ?: "shared-$index")
                                                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                                val target = File(context.cacheDir, "archive-source-${System.currentTimeMillis()}-$index-$name")
                                                context.contentResolver.openInputStream(uri)?.use { input ->
                                                    target.outputStream().use { output -> input.copyTo(output) }
                                                } ?: error("Unable to read selected item")
                                                staged += target
                                                target
                                            }.getOrNull()
                                        }
                                        (local + copied).distinctBy { it.absolutePath }
                                    }
                                    if (inputs.isEmpty()) error("No selected files could be read.")
                                    val archiveDirectory = File(context.getExternalFilesDir(null), "Archives")
                                    val archive = FileUtilities.createZip(
                                        inputs,
                                        File(archiveDirectory, "BQ-Share-${System.currentTimeMillis()}.zip"),
                                    )
                                    selected.clear()
                                    selectedUris.clear()
                                    selectedFiles.clear()
                                    selected[archive.absolutePath] = archive.length()
                                    selectedFiles[archive.absolutePath] = listOf(archive)
                                    Toast.makeText(context, "Archive created. Tap Send to share it.", Toast.LENGTH_LONG).show()
                                } catch (error: Exception) {
                                    Toast.makeText(context, error.message ?: "Could not create archive.", Toast.LENGTH_LONG).show()
                                } finally {
                                    withContext(Dispatchers.IO) { staged.forEach { runCatching { it.delete() } } }
                                    archiving = false
                                }
                            }
                        },
                    ) { Icon(Icons.Filled.FolderZip, contentDescription = if (archiving) "Creating archive" else "Create ZIP") }
                    IconButton(onClick = { selected.clear(); selectedUris.clear(); selectedFiles.clear(); vm.clearSelectedTransferItems() }) { Icon(Icons.Filled.Close, contentDescription = "Clear selection") }
                    Button(onClick = {
                        vm.replaceSelectedTransferItems(selectedUris.values.toList(), selectedFiles.values.flatten())
                        vm.sendSelectedTransferItems(autoSend = true)
                        nav.navigate("send")
                    }) { Icon(Icons.Filled.Send, contentDescription = null); Text(" Send ${selected.size}") }
                }
            }
        }
    }

    if (appInfo != null) {
        AlertDialog(
            onDismissRequest = { appInfo = null },
            title = { Text(appInfo?.label.orEmpty()) },
            text = {
                Text("Hold this app in the list to select it. You can select several installed apps and send their app files to another nearby phone. This does not open the Play Store.")
            },
            confirmButton = {
                TextButton(onClick = {
                    appInfo?.let { app ->
                        selectLocal(
                            app.packageName,
                            app.apkPaths.map(::File),
                            app.apkPaths.sumOf { runCatching { File(it).length() }.getOrDefault(0L) },
                        )
                    }
                    appInfo = null
                }) { Icon(Icons.Filled.CheckCircle, contentDescription = "Select app") }
            },
            dismissButton = { IconButton(onClick = { appInfo = null }) { Icon(Icons.Filled.Close, contentDescription = "Close app details") } },
        )
    }

    if (previewItem != null) {
        Dialog(onDismissRequest = { previewItem = null }) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(previewItem?.name.orEmpty(), modifier = Modifier.weight(1f), maxLines = 2)
                        IconButton(onClick = { previewItem = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close preview")
                        }
                    }
                    AsyncImage(
                        model = previewItem?.uri,
                        contentDescription = previewItem?.name,
                        modifier = Modifier.fillMaxWidth().height(560.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = {
                            previewItem?.let { item ->
                                if (selected.containsKey(item.key)) {
                                    selected.remove(item.key)
                                    selectedUris.remove(item.key)
                                } else {
                                    select(item.key, item.sizeBytes)
                                    selectedUris[item.key] = item.uri
                                }
                            }
                            previewItem = null
                        }) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Select photo", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (shareDialog) {
        AlertDialog(
            onDismissRequest = { shareDialog = false },
            title = { Text("Send selected items") },
            text = { Text("Send ${selected.size} selected item(s) directly to a nearby BQ Sqwad Share device.") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(onClick = {
                        vm.replaceSelectedTransferItems(selectedUris.values.toList(), selectedFiles.values.flatten())
                        vm.sendSelectedTransferItems(autoSend = true)
                        shareDialog = false
                        nav.navigate("send")
                    }) { Icon(Icons.Filled.Send, contentDescription = "Send nearby") }

                }
            },
            dismissButton = { IconButton(onClick = { shareDialog = false }) { Icon(Icons.Filled.Close, contentDescription = "Cancel send") } },
        )
    }

    deleteReceivedItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteReceivedItem = null },
            title = { Text("Delete received file?") },
            text = { Text("This permanently deletes ${item.displayName} from this phone and removes its transfer record.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.permanentlyDelete(item)
                    deleteReceivedItem = null
                }) { Icon(Icons.Filled.Delete, contentDescription = "Delete permanently") }
            },
            dismissButton = { IconButton(onClick = { deleteReceivedItem = null }) { Icon(Icons.Filled.Close, contentDescription = "Cancel delete") } },
        )
    }
}



private fun receivedActionLabel(context: Context, item: TransferEntity): String {
    val file = item.localPath?.let(::File)
    if (file?.extension.equals("apk", ignoreCase = true)) {
        val packageName = runCatching {
            file?.let { context.packageManager.getPackageArchiveInfo(it.absolutePath, 0)?.packageName }
        }.getOrNull()
        val installed = packageName?.let { name ->
            runCatching {
                if (Build.VERSION.SDK_INT >= 33) {
                    context.packageManager.getPackageInfo(name, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(name, 0)
                }
            }.isSuccess
        } ?: false
        return if (installed) "Installed" else "Install"
    }
    return when {
        item.localPath?.let { it.substringAfterLast('.', "").equals("vcf", true) } == true || item.mime.contains("vcard", true) -> "Add contact"
        item.mime.startsWith("video/") -> "Watch"
        item.mime.startsWith("image/") -> "View"
        item.mime.startsWith("audio/") -> "Play"
        item.mime == "application/pdf" || item.mime.startsWith("text/") -> "Read"
        else -> "Open"
    }
}

internal fun openReceivedFile(context: Context, item: TransferEntity) {
    val file = item.localPath?.let(::File)
    if (file == null || !file.isFile || !file.canRead()) {
        Toast.makeText(context, "This received file is no longer available.", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        if (file.extension.equals("apk", ignoreCase = true)) {
            val packageName = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)?.packageName
            val installed = packageName?.let { name ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= 33) {
                        context.packageManager.getPackageInfo(name, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageInfo(name, 0)
                    }
                }.isSuccess
            } ?: false
            if (installed && packageName != null) {
                val launch = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launch != null) {
                    context.startActivity(launch)
                    return
                }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val mime = when {
            file.extension.equals("vcf", true) -> "text/x-vcard"
            item.mime.contains("vcard", true) -> item.mime
            else -> item.mime.takeIf { it.isNotBlank() && it != "application/octet-stream" } ?: if (file.extension.equals("apk", true)) "application/vnd.android.package-archive" else "*/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Open with"))
    }.onFailure {
        Toast.makeText(context, "No compatible app could open this file.", Toast.LENGTH_SHORT).show()
    }
}
