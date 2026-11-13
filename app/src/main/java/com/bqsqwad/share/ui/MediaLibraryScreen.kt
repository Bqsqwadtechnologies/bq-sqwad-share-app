package com.bqsqwad.share.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.bqsqwad.share.media.SharePlaybackService
import com.bqsqwad.share.R
import com.bqsqwad.share.ShareViewModel
import androidx.navigation.NavHostController
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaLibraryScreen(initialKind: String = "music", compact: Boolean = false, initialSearchQuery: String = "", activePage: Boolean = true, nav: NavHostController? = null, vm: ShareViewModel? = null, onSelectionChanged: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(initialKind.takeIf { it == "photos" || it == "videos" || it == "music" } ?: "music") }
    var selectedPhoto by remember { mutableStateOf<ShareMediaItem?>(null) }
    var videoFullScreen by remember { mutableStateOf(false) }
    val selectedMediaKeys = remember { mutableStateListOf<String>() }
    LaunchedEffect(selectedMediaKeys.size) { onSelectionChanged(selectedMediaKeys.isNotEmpty()) }
    LaunchedEffect(vm) {
        vm?.selectedTransferUris?.collect { uris -> if (uris.isEmpty()) selectedMediaKeys.clear() }
    }
    var media by remember { mutableStateOf<List<ShareMediaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(false) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentIndex by remember { mutableStateOf(-1) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(Player.REPEAT_MODE_OFF) }
    var searchQuery by remember { mutableStateOf(initialSearchQuery) }
    LaunchedEffect(initialSearchQuery) { searchQuery = initialSearchQuery }
    var playbackSpeed by remember { mutableStateOf(1f) }

    fun hasMediaPermission(): Boolean = MediaPermissions.hasMedia(context, kind)

    val deleteSelectedLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val deletedKeys = selectedMediaKeys.toSet()
            media = media.filterNot { it.key in deletedKeys }
            selectedMediaKeys.clear()
        }
    }



    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionGranted = hasMediaPermission()
    }

    fun requestMediaPermissions() {
        if (hasMediaPermission()) {
            permissionGranted = true
        } else {
            permissionLauncher.launch(MediaPermissions.missing(context, MediaPermissions.list(kind)))
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                permissionGranted = hasMediaPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(kind) {
        selectedPhoto = null
        permissionGranted = hasMediaPermission()
    }

    LaunchedEffect(permissionGranted, kind) {
        if (permissionGranted) {
            loading = true
            try {
                media = withContext(Dispatchers.IO) { MediaRepository.load(context, kind) }
            } catch (failure: kotlinx.coroutines.CancellationException) {
                throw failure
            } catch (failure: Exception) {
                media = emptyList()
                android.widget.Toast.makeText(context, "This media library could not be opened. Check permission and try again.", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                loading = false
            }
        } else {
            media = emptyList()
            loading = false
        }
    }

    val controllerFuture = remember(context) {
        val token = SessionToken(context, ComponentName(context, SharePlaybackService::class.java))
        MediaController.Builder(context, token).buildAsync()
    }
    DisposableEffect(controllerFuture) {
        controllerFuture.addListener(
            { controller = runCatching { controllerFuture.get() }.getOrNull() },
            MoreExecutors.directExecutor(),
        )
        onDispose {
            controller = null
            MediaController.releaseFuture(controllerFuture)
        }
    }

    DisposableEffect(controller) {
        val player = controller
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = player.currentMediaItemIndex
            }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                shuffle = shuffleModeEnabled
            }
            override fun onRepeatModeChanged(repeatModeValue: Int) {
                repeatMode = repeatModeValue
            }
        }
        player.addListener(listener)
        isPlaying = player.isPlaying
        currentIndex = player.currentMediaItemIndex
        onDispose { player.removeListener(listener) }
    }

    val visibleMedia = media.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    LaunchedEffect(selectedMediaKeys.toList(), visibleMedia) {
        val chosen = visibleMedia.filter { it.key in selectedMediaKeys }.map { it.uri }
        if (chosen.isNotEmpty()) vm?.addSelectedTransferItems(chosen, emptyList())
    }

    LaunchedEffect(activePage, kind, controller) {
        val player = controller ?: return@LaunchedEffect
        if (activePage && (kind == "videos" || kind == "music")) {
            val playingCategory = player.currentMediaItem?.mediaId?.substringBefore(':')
            if (playingCategory != null && playingCategory != kind) player.pause()
        }
    }

    DisposableEffect(controller, activePage, kind) {
        val player = controller
        if (player == null || !activePage || (kind != "music" && kind != "videos")) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val playingCategory = mediaItem?.mediaId?.substringBefore(':')
                if (playingCategory != null && playingCategory != kind) player.pause()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    fun shareMedia(item: ShareMediaItem) {
        if (vm == null || nav == null) {
            android.widget.Toast.makeText(context, "Nearby sending is unavailable here.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        vm.queueFiles(listOf(item.uri), autoSend = true)
        nav.navigate("send")
    }

    fun switchMediaPage(direction: Int) {
        val pages = listOf("music", "videos", "photos")
        val next = (pages.indexOf(kind) + direction).coerceIn(0, pages.lastIndex)
        if (pages[next] != kind) kind = pages[next]
    }

    fun playFrom(index: Int, shuffleAll: Boolean = false) {
        val player = controller ?: return
        if (visibleMedia.isEmpty()) return
        val selectedItems = if (kind == "videos") listOf(visibleMedia[index.coerceIn(0, visibleMedia.lastIndex)]) else visibleMedia
        val queue = selectedItems.map { item ->
            MediaItem.Builder()
                .setMediaId("${item.category}:" + item.key)
                .setUri(item.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.name)
                        .setArtist("BQ Sqwad Share")
                        .setArtworkUri(Uri.parse("android.resource://" + context.packageName + "/" + R.drawable.brand_logo))
                        .build(),
                )
                .build()
        }
        player.setMediaItems(queue, if (kind == "videos") 0 else index.coerceIn(0, queue.lastIndex), 0L)
        player.shuffleModeEnabled = shuffleAll
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.prepare()
        player.play()
        if (kind == "videos") videoFullScreen = true
    }

    Column(
        Modifier.fillMaxSize().then(
            if (compact) Modifier else Modifier.pointerInput(kind) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> drag += amount },
                    onDragEnd = {
                        if (drag < -72f) switchMediaPage(1)
                        else if (drag > 72f) switchMediaPage(-1)
                        drag = 0f
                    },
                )
            },
        ).padding(if (compact) 8.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
    ) {
        if (!compact) {
            Text(when (kind) { "music" -> "Music"; "videos" -> "Videos"; else -> "Photos" }, style = MaterialTheme.typography.headlineMedium)
            Text("Swipe left or right to switch between your media.")
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(when (kind) { "music" -> "Search music"; "photos" -> "Search photos"; else -> "Search videos" }) },
            )
        }
        if (!compact) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = kind == "music",
                onClick = { kind = "music" },
                label = { Text("Music") },
                leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.MusicNote, null) },
            )
            FilterChip(
                selected = kind == "videos",
                onClick = { kind = "videos" },
                label = { Text("Videos") },
                leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.VideoLibrary, null) },
            )
            FilterChip(
                selected = kind == "photos",
                onClick = { kind = "photos"; selectedPhoto = null },
                label = { Text("Photos") },
                leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.PhotoLibrary, null) },
            )
        }

        if (!permissionGranted) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Allow access to the media you want to play.")
                    Button(onClick = { requestMediaPermissions() }) { Text("Request media access") }
                    TextButton(onClick = { MediaPermissions.openAppSettings(context) }) { Text("Open Android app settings") }
                }
            }
        } else if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (media.isEmpty()) {
            Text(when (kind) { "music" -> "No music was found on this device."; "photos" -> "No photos were found on this device."; else -> "No videos were found on this device." })
        } else if (kind != "photos") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { playFrom(0) }, enabled = controller != null) {
                    androidx.compose.material3.Icon(Icons.Filled.PlayArrow, null)
                    Text("Play all")
                }
                OutlinedButton(onClick = { playFrom(0, true) }, enabled = controller != null) {
                    androidx.compose.material3.Icon(Icons.Filled.Shuffle, null)
                    Text("Shuffle")
                }
            }
        }


        val activePlayer = controller
        val activeVideo = activePlayer?.currentMediaItem?.mediaId?.startsWith("videos:") == true
        if (activePlayer != null && kind == "videos" && activeVideo && !videoFullScreen) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(220.dp),
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        player = activePlayer
                        useController = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { it.player = activePlayer },
            )
            OutlinedButton(
                onClick = {
                    playbackSpeed = when (playbackSpeed) {
                        1f -> 1.25f
                        1.25f -> 1.5f
                        1.5f -> 2f
                        else -> 1f
                    }
                    activePlayer.setPlaybackSpeed(playbackSpeed)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Video speed · ${playbackSpeed}×") }
        } else if (kind == "videos") {
            Text("Select a video to play here.", style = MaterialTheme.typography.bodySmall)
        } else if (activePlayer != null && kind == "music") {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = "Music artwork",
                        modifier = Modifier.size(34.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Now playing", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (activePlayer.currentMediaItem?.mediaId?.startsWith("music:") == true)
                                activePlayer.currentMediaItem?.mediaMetadata?.title?.toString() ?: "Choose a song"
                            else "Choose a song",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                    }
                    TextButton(
                        onClick = {
                            if (activePlayer.currentMediaItem?.mediaId?.startsWith("music:") == true) activePlayer.seekToPreviousMediaItem()
                            else playFrom(0)
                        },
                        enabled = media.isNotEmpty(),
                    ) { Text("Previous") }
                    Button(
                        onClick = {
                            if (activePlayer.currentMediaItem?.mediaId?.startsWith("music:") == true) {
                                if (activePlayer.isPlaying) activePlayer.pause() else activePlayer.play()
                            } else {
                                playFrom(0)
                            }
                        },
                        enabled = media.isNotEmpty(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) { Text(if (isPlaying) "Pause" else "Play") }
                    TextButton(
                        onClick = {
                            if (activePlayer.currentMediaItem?.mediaId?.startsWith("music:") == true) activePlayer.seekToNextMediaItem()
                            else playFrom(0)
                        },
                        enabled = media.isNotEmpty(),
                    ) { Text("Next") }
                }
            }
        }

        if (permissionGranted && visibleMedia.isNotEmpty()) {
            Text("${visibleMedia.size} ${when (kind) { "music" -> "songs"; "photos" -> "photos"; else -> "videos" }}", style = MaterialTheme.typography.titleMedium)
            if (selectedMediaKeys.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${selectedMediaKeys.size} selected", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = {
                        val chosen = visibleMedia.filter { it.key in selectedMediaKeys }
                        if (chosen.isNotEmpty() && vm != null && nav != null) {
                            vm.replaceSelectedTransferItems(chosen.map { it.uri }, emptyList())
                            vm.sendSelectedTransferItems(autoSend = true)
                            nav.navigate("send")
                        }
                    }, enabled = vm != null && nav != null) { androidx.compose.material3.Icon(Icons.Filled.Send, contentDescription = "Send") }
                    IconButton(onClick = { nav?.navigate("receive") }, enabled = nav != null) { androidx.compose.material3.Icon(Icons.Filled.Download, contentDescription = "Receive") }
                    TextButton(onClick = {
                        val chosen = visibleMedia.filter { it.key in selectedMediaKeys }
                        if (chosen.isNotEmpty()) {
                            runCatching {
                                if (Build.VERSION.SDK_INT >= 30) {
                                    val request = MediaStore.createDeleteRequest(context.contentResolver, chosen.map { it.uri })
                                    deleteSelectedLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                                } else {
                                    chosen.forEach { context.contentResolver.delete(it.uri, null, null) }
                                    val deletedKeys = selectedMediaKeys.toSet()
                                    media = media.filterNot { it.key in deletedKeys }
                                    selectedMediaKeys.clear()
                                }
                            }.onFailure {
                                android.widget.Toast.makeText(context, "Android could not approve deleting these items.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = "Delete selected media") }
                    IconButton(onClick = { selectedMediaKeys.clear(); vm?.clearSelectedTransferItems() }) { androidx.compose.material3.Icon(Icons.Filled.Close, contentDescription = "Cancel selection") }
                }
                IconButton(onClick = {
                    if (selectedMediaKeys.size == visibleMedia.size) selectedMediaKeys.clear()
                    else { selectedMediaKeys.clear(); selectedMediaKeys.addAll(visibleMedia.map { it.key }) }
                }) {
                    androidx.compose.material3.Icon(
                        if (selectedMediaKeys.size == visibleMedia.size) Icons.Filled.Close else Icons.Filled.SelectAll,
                        contentDescription = if (selectedMediaKeys.size == visibleMedia.size) "Clear selection" else "Select all",
                    )
                }
            }
            if (kind == "photos") {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(visibleMedia.chunked(3), key = { _, row -> row.first().key }) { _, row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { photo ->
                                val photoSelected = photo.key in selectedMediaKeys
                                Box(
                                    Modifier.weight(1f).height(if (compact) 142.dp else 156.dp).combinedClickable(
                                        onClick = {
                                            if (selectedMediaKeys.isNotEmpty()) {
                                                if (photoSelected) selectedMediaKeys.remove(photo.key) else selectedMediaKeys.add(photo.key)
                                            } else selectedPhoto = photo
                                        },
                                        onLongClick = { if (!photoSelected) selectedMediaKeys.add(photo.key) },
                                    ),
                                ) {
                                    AsyncImage(
                                        model = photo.uri,
                                        contentDescription = photo.name,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (photoSelected) {
                                        androidx.compose.material3.Surface(
                                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp),
                                            shape = androidx.compose.foundation.shape.CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                        ) {
                                            androidx.compose.material3.Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(visibleMedia, key = { _, item -> item.key }) { index, item ->
                        val selected = item.key in selectedMediaKeys
                        Card(
                            Modifier.fillMaxWidth().animateContentSize().combinedClickable(
                                onClick = {
                                    if (selectedMediaKeys.isNotEmpty()) {
                                        if (selected) selectedMediaKeys.remove(item.key) else selectedMediaKeys.add(item.key)
                                    } else {
                                        playFrom(index)
                                    }
                                },
                                onLongClick = {
                                    if (selected) selectedMediaKeys.remove(item.key) else selectedMediaKeys.add(item.key)
                                },
                            ),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(if (selected) 6.dp else 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (kind == "videos") {
                                    VideoThumbnail(item.uri, item.name, Modifier.size(width = if (selected) 96.dp else 104.dp, height = if (selected) 58.dp else 64.dp))
                                } else {
                                    androidx.compose.material3.Icon(Icons.Filled.MusicNote, contentDescription = "Music", modifier = Modifier.size(if (selected) 30.dp else 34.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(if (kind == "videos") MediaRepository.formatDuration(item.durationMs) else "Audio", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                if (selected) {
                                    androidx.compose.material3.Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = androidx.compose.ui.graphics.Color(0xFF1976D2),
                                        modifier = Modifier.size(24.dp),
                                    )
                                } else {
                                    IconButton(onClick = { shareMedia(item) }) { androidx.compose.material3.Icon(Icons.Filled.Share, contentDescription = "Share media") }
                                }
                            }
                        }
                    }
                }
            }
        } else if (permissionGranted && media.isNotEmpty() && visibleMedia.isEmpty()) {
            Text("No media matches your search.")
        }
        selectedPhoto?.let { photo ->
            Dialog(onDismissRequest = { selectedPhoto = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Center) {
                    AsyncImage(model = photo.uri, contentDescription = photo.name, modifier = Modifier.fillMaxWidth().weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { shareMedia(photo) }) { androidx.compose.material3.Icon(Icons.Filled.Share, contentDescription = "Share photo") }
                        IconButton(onClick = { selectedPhoto = null }) { androidx.compose.material3.Icon(Icons.Filled.Close, contentDescription = "Close photo preview") }
                    }
                }
            }
        }
        if (videoFullScreen && activePlayer != null && kind == "videos" && activeVideo) {
            Dialog(
                onDismissRequest = { videoFullScreen = false },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewContext ->
                            PlayerView(viewContext).apply {
                                player = activePlayer
                                useController = true
                                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        update = { it.player = activePlayer },
                    )
                    androidx.compose.material3.IconButton(
                        onClick = { videoFullScreen = false },
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    ) { Text("×", color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.headlineMedium) }
                }
            }
        }

    }
}
