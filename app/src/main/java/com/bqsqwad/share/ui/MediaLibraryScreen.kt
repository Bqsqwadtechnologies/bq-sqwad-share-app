package com.bqsqwad.share.ui

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.bqsqwad.share.R
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.Chip
import com.bqsqwad.share.design.EmptyState
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GradientButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val MEDIA_PAGES = listOf("music", "videos", "photos")

/**
 * Music, videos and photos on this phone.
 *
 * Tap plays or opens an item, long-press starts selecting. While anything is selected a floating
 * bar shows the count and one Send button. Music keeps playing through [MiniPlayerBar].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaLibraryScreen(
    initialKind: String = "music",
    compact: Boolean = false,
    initialSearchQuery: String = "",
    activePage: Boolean = true,
    nav: NavHostController? = null,
    vm: ShareViewModel? = null,
    onSelectionChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(initialKind.takeIf { it in MEDIA_PAGES } ?: "music") }
    var media by remember { mutableStateOf<List<ShareMediaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(MediaPermissions.hasMedia(context, kind)) }
    var searchQuery by remember { mutableStateOf(initialSearchQuery) }
    LaunchedEffect(initialSearchQuery) { searchQuery = initialSearchQuery }
    var photoViewerIndex by remember { mutableStateOf<Int?>(null) }
    var openVideo by remember { mutableStateOf<ShareMediaItem?>(null) }

    val player = rememberPlaybackController()
    val playback = rememberPlaybackState(player)

    // ---------- Selection, kept in step with the app-wide send selection ----------
    val selectedKeys = remember { mutableStateListOf<String>() }
    var contributed by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    LaunchedEffect(selectedKeys.size) { onSelectionChanged(selectedKeys.isNotEmpty()) }
    LaunchedEffect(vm) {
        vm?.selectedTransferUris?.collect { uris -> if (uris.isEmpty()) selectedKeys.clear() }
    }
    LaunchedEffect(selectedKeys.toList(), media) {
        val model = vm ?: return@LaunchedEffect
        val chosen = media.filter { it.key in selectedKeys }.map { it.uri }.toSet()
        if (chosen == contributed) return@LaunchedEffect
        val removed = contributed - chosen
        val merged = (model.selectedTransferUris.value.filterNot { it in removed } + chosen).distinct()
        contributed = chosen
        model.replaceSelectedTransferItems(merged, model.selectedTransferFiles.value)
    }
    val sharedUris by (vm?.selectedTransferUris?.collectAsState() ?: remember { mutableStateOf(emptyList<Uri>()) })
    val sharedFiles by (vm?.selectedTransferFiles?.collectAsState() ?: remember { mutableStateOf(emptyList<java.io.File>()) })
    val sharedBytes by (vm?.selectedTransferBytes?.collectAsState() ?: remember { mutableStateOf(0L) })

    fun toggle(item: ShareMediaItem) {
        if (item.key in selectedKeys) selectedKeys.remove(item.key) else selectedKeys.add(item.key)
    }

    // ---------- Permissions and loading ----------
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionGranted = MediaPermissions.hasMedia(context, kind)
    }
    fun requestMediaPermissions() {
        if (MediaPermissions.hasMedia(context, kind)) permissionGranted = true
        else permissionLauncher.launch(MediaPermissions.missing(context, MediaPermissions.list(kind)))
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, kind) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) permissionGranted = MediaPermissions.hasMedia(context, kind)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(kind) {
        photoViewerIndex = null
        permissionGranted = MediaPermissions.hasMedia(context, kind)
    }
    LaunchedEffect(permissionGranted, kind) {
        if (!permissionGranted) { media = emptyList(); loading = false; return@LaunchedEffect }
        loading = true
        try {
            media = withContext(Dispatchers.IO) { MediaRepository.load(context, kind) }
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            media = emptyList()
            context.toast("This media library could not be opened. Check permission and try again.", long = true)
        } finally {
            loading = false
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val deleted = selectedKeys.toSet()
            media = media.filterNot { it.key in deleted }
            selectedKeys.clear()
        }
    }
    fun deleteSelected() {
        val chosen = media.filter { it.key in selectedKeys }
        if (chosen.isEmpty()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) {
                val request = MediaStore.createDeleteRequest(context.contentResolver, chosen.map { it.uri })
                deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            } else {
                chosen.forEach { context.contentResolver.delete(it.uri, null, null) }
                val deleted = selectedKeys.toSet()
                media = media.filterNot { it.key in deleted }
                selectedKeys.clear()
            }
        }.onFailure { context.toast("Android could not approve deleting these items.", long = true) }
    }

    // Pause a video or song from another page when this page becomes the active one.
    LaunchedEffect(activePage, kind, player) {
        val p = player ?: return@LaunchedEffect
        if (activePage && kind != "photos") {
            val playing = p.currentMediaItem?.mediaId?.substringBefore(':')
            if (playing != null && playing != kind && playing == "videos") p.pause()
        }
    }

    val visibleMedia = remember(media, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) media else media.filter { it.name.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
    }

    // ---------- Actions ----------
    fun sendOne(item: ShareMediaItem) {
        if (vm == null || nav == null) { context.toast("Nearby sending is unavailable here."); return }
        vm.queueFiles(listOf(item.uri), autoSend = true)
        nav.navigate(Routes.SEND)
    }
    fun sendSelection() {
        if (vm == null || nav == null) return
        vm.sendSelectedTransferItems(autoSend = true)
        selectedKeys.clear()
        contributed = emptySet()
        nav.navigate(Routes.SEND)
    }
    fun clearSelection() {
        selectedKeys.clear()
    }
    fun mediaItemFor(item: ShareMediaItem): MediaItem = MediaItem.Builder()
        .setMediaId("${item.category}:${item.key}")
        .setUri(item.uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(displayTitle(item.name))
                .setArtist(item.artist.ifBlank { if (item.category == "music") "Unknown artist" else "BQ Sqwad Share" })
                .setArtworkUri(Uri.parse("android.resource://" + context.packageName + "/" + R.drawable.brand_logo))
                .build(),
        )
        .build()
    fun playMusic(index: Int, shuffle: Boolean = false) {
        val p = player ?: return
        if (visibleMedia.isEmpty()) return
        p.setMediaItems(visibleMedia.map(::mediaItemFor), index.coerceIn(0, visibleMedia.lastIndex), 0L)
        p.shuffleModeEnabled = shuffle
        p.repeatMode = Player.REPEAT_MODE_OFF
        p.setPlaybackSpeed(1f)
        p.prepare()
        p.play()
    }
    fun playVideo(item: ShareMediaItem) {
        val p = player ?: return
        p.setMediaItem(mediaItemFor(item))
        p.shuffleModeEnabled = false
        p.repeatMode = Player.REPEAT_MODE_OFF
        p.setPlaybackSpeed(1f)
        p.prepare()
        p.play()
        openVideo = item
    }
    fun switchPage(direction: Int) {
        val next = (MEDIA_PAGES.indexOf(kind) + direction).coerceIn(0, MEDIA_PAGES.lastIndex)
        if (MEDIA_PAGES[next] != kind) { kind = MEDIA_PAGES[next]; selectedKeys.clear() }
    }

    val selecting = selectedKeys.isNotEmpty()
    val bottomPad = if (selecting) 96.dp else 16.dp

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().then(
                if (compact) Modifier else Modifier.pointerInput(kind) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, amount -> drag += amount },
                        onDragEnd = {
                            if (drag < -90f) switchPage(1) else if (drag > 90f) switchPage(-1)
                            drag = 0f
                        },
                    )
                },
            ),
        ) {
            if (!compact) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Chip("Music", kind == "music", icon = Icons.Rounded.MusicNote) { kind = "music"; selectedKeys.clear() }
                    Chip("Videos", kind == "videos", icon = Icons.Rounded.Videocam) { kind = "videos"; selectedKeys.clear() }
                    Chip("Photos", kind == "photos", icon = Icons.Rounded.Photo) { kind = "photos"; selectedKeys.clear() }
                }
            }
            if (permissionGranted && media.isNotEmpty()) {
                SearchField(
                    value = searchQuery,
                    onChange = { searchQuery = it },
                    hint = when (kind) { "music" -> "Search songs or artists"; "videos" -> "Search videos"; else -> "Search photos" },
                    modifier = Modifier.padding(horizontal = if (compact) 12.dp else 20.dp).padding(bottom = 8.dp),
                )
            }

            when {
                !permissionGranted -> EmptyState(
                    icon = when (kind) { "music" -> Icons.Rounded.MusicNote; "videos" -> Icons.Rounded.Videocam; else -> Icons.Rounded.Photo },
                    title = "Allow access to your ${if (kind == "music") "music" else kind}",
                    body = "BQ Sqwad Share needs permission to show, play and send the ${if (kind == "music") "songs" else kind} on this phone.",
                ) {
                    GhostButton("Settings", Modifier.weight(1f), icon = Icons.Rounded.Settings, height = 46.dp) { MediaPermissions.openAppSettings(context) }
                    GradientButton("Allow access", Modifier.weight(1f), height = 46.dp) { requestMediaPermissions() }
                }
                loading -> Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Bq.Cyan, strokeWidth = 3.dp)
                }
                media.isEmpty() -> EmptyState(
                    icon = when (kind) { "music" -> Icons.Rounded.MusicNote; "videos" -> Icons.Rounded.Videocam; else -> Icons.Rounded.Photo },
                    title = when (kind) { "music" -> "No music yet"; "videos" -> "No videos yet"; else -> "No photos yet" },
                    body = "Anything you save or receive on this phone shows up here.",
                )
                visibleMedia.isEmpty() -> EmptyState(Icons.Rounded.Search, "Nothing matches", "Try a different word.")
                kind == "music" -> MusicList(
                    songs = visibleMedia,
                    selectedKeys = selectedKeys,
                    playingKey = playback.mediaId?.takeIf { playback.category == "music" }?.substringAfter(':'),
                    isPlaying = playback.isPlaying,
                    canPlay = player != null,
                    bottomPad = bottomPad,
                    onPlayAll = { playMusic(0) },
                    onShuffle = { playMusic((visibleMedia.indices).random(), shuffle = true) },
                    onTap = { index, item -> if (selecting) toggle(item) else playMusic(index) },
                    onLongPress = { toggle(it) },
                    onSend = { sendOne(it) },
                )
                kind == "videos" -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottomPad),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) { CountLine("${visibleMedia.size} videos") }
                    itemsIndexed(visibleMedia, key = { _, item -> item.key }) { _, item ->
                        val selected = item.key in selectedKeys
                        VideoCard(
                            item,
                            selected = selected,
                            selecting = selecting,
                            modifier = Modifier.combinedClickable(
                                onClick = { if (selecting) toggle(item) else playVideo(item) },
                                onLongClick = { toggle(item) },
                            ),
                        )
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = bottomPad),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.padding(horizontal = 8.dp)) { CountLine("${visibleMedia.size} photos") } }
                    itemsIndexed(visibleMedia, key = { _, item -> item.key }) { index, photo ->
                        val selected = photo.key in selectedKeys
                        PhotoTile(
                            photo,
                            selected = selected,
                            selecting = selecting,
                            modifier = Modifier.combinedClickable(
                                onClick = { if (selecting) toggle(photo) else photoViewerIndex = index },
                                onLongClick = { toggle(photo) },
                            ),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selecting,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val allSelected = visibleMedia.isNotEmpty() && visibleMedia.all { it.key in selectedKeys }
            val total = if (vm != null) sharedUris.size + sharedFiles.size else selectedKeys.size
            val bytes = if (vm != null) sharedBytes else media.filter { it.key in selectedKeys }.sumOf { it.sizeBytes }
            SelectionSendBar(
                count = total.coerceAtLeast(selectedKeys.size),
                totalBytes = bytes,
                allSelected = allSelected,
                onToggleAll = {
                    if (allSelected) visibleMedia.forEach { selectedKeys.remove(it.key) }
                    else visibleMedia.forEach { if (it.key !in selectedKeys) selectedKeys.add(it.key) }
                },
                onDelete = { deleteSelected() },
                onClear = { clearSelection() },
                onSend = if (vm != null && nav != null) ({ sendSelection() }) else null,
            )
        }
    }

    photoViewerIndex?.let { start ->
        PhotoViewerDialog(
            photos = visibleMedia,
            startIndex = start,
            onClose = { photoViewerIndex = null },
            onSend = if (vm != null && nav != null) ({ photo -> photoViewerIndex = null; sendOne(photo) }) else null,
        )
    }
    val video = openVideo
    val p = player
    if (video != null && p != null) {
        VideoPlayerDialog(
            player = p,
            title = displayTitle(video.name),
            onClose = {
                p.stop()
                p.clearMediaItems()
                openVideo = null
            },
            onShare = { shareWithAndroid(context, video.uri, video.mimeType.ifBlank { "video/*" }) },
            onSend = if (vm != null && nav != null) ({
                p.stop()
                p.clearMediaItems()
                openVideo = null
                sendOne(video)
            }) else null,
        )
    }
}

/* ------------------------------------------------------------------ */
/* Pieces                                                               */
/* ------------------------------------------------------------------ */

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(50),
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = { Text(hint, style = MaterialTheme.typography.bodyMedium, color = Bq.Faint) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Bq.Muted) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = Bq.Muted) }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Bq.Blue,
            unfocusedBorderColor = Bq.Stroke,
            focusedContainerColor = Bq.Card,
            unfocusedContainerColor = Bq.Card,
            focusedTextColor = Bq.Text,
            unfocusedTextColor = Bq.Text,
            cursorColor = Bq.Cyan,
        ),
    )
}

@Composable
private fun CountLine(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = Bq.Muted, modifier = Modifier.padding(vertical = 4.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.MusicList(
    songs: List<ShareMediaItem>,
    selectedKeys: List<String>,
    playingKey: String?,
    isPlaying: Boolean,
    canPlay: Boolean,
    bottomPad: androidx.compose.ui.unit.Dp,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTap: (Int, ShareMediaItem) -> Unit,
    onLongPress: (ShareMediaItem) -> Unit,
    onSend: (ShareMediaItem) -> Unit,
) {
    val selecting = selectedKeys.isNotEmpty()
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "music-actions") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientButton("Play all", Modifier.weight(1f), icon = Icons.Rounded.PlayArrow, height = 46.dp, enabled = canPlay, onClick = onPlayAll)
                GhostButton("Shuffle", Modifier.weight(1f), icon = Icons.Rounded.Shuffle, height = 46.dp, enabled = canPlay, onClick = onShuffle)
            }
        }
        item(key = "music-count") { Box(Modifier.padding(horizontal = 6.dp)) { CountLine("${songs.size} songs") } }
        itemsIndexed(songs, key = { _, song -> song.key }) { index, song ->
            val selected = song.key in selectedKeys
            val current = song.key == playingKey
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape)
                    .background(if (selected) Bq.Blue.copy(alpha = 0.16f) else if (current) Bq.Card else Color.Transparent)
                    .then(if (selected) Modifier.border(1.dp, Bq.Blue.copy(alpha = 0.6f), shape) else Modifier)
                    .combinedClickable(onClick = { onTap(index, song) }, onLongClick = { onLongPress(song) })
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicArtwork(song.uri, Modifier.size(50.dp), corner = 12.dp, iconSize = 22.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        displayTitle(song.name),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (current) Bq.Cyan else Bq.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val details = listOfNotNull(
                        song.artist.ifBlank { null },
                        song.durationMs.takeIf { it > 0L }?.let(MediaRepository::formatDuration),
                        MediaRepository.formatBytes(song.sizeBytes),
                    ).joinToString(" · ")
                    Text(details, style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                when {
                    selecting -> SelectionBadge(selected)
                    current -> EqualizerBars(isPlaying, Modifier.padding(horizontal = 12.dp))
                    else -> IconButton(onClick = { onSend(song) }) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send song", tint = Bq.Muted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCard(item: ShareMediaItem, selected: Boolean, selecting: Boolean, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(if (selected) 0.94f else 1f, label = "videoScale")
    Column(modifier.scale(scale)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(14.dp))
                .then(if (selected) Modifier.border(2.dp, Bq.Blue, RoundedCornerShape(14.dp)) else Modifier),
        ) {
            VideoThumbnail(item.uri, item.name, Modifier.fillMaxSize())
            if (item.durationMs > 0L) {
                Text(
                    MediaRepository.formatDuration(item.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (selecting) SelectionBadge(selected, Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(displayTitle(item.name), style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(MediaRepository.formatBytes(item.sizeBytes), style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 1)
    }
}

@Composable
private fun PhotoTile(photo: ShareMediaItem, selected: Boolean, selecting: Boolean, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(if (selected) 0.86f else 1f, label = "photoScale")
    Box(modifier.fillMaxWidth().aspectRatio(1f).background(Bq.Card)) {
        AsyncImage(
            model = photo.uri,
            contentDescription = photo.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().scale(scale).clip(RoundedCornerShape(if (selected) 10.dp else 2.dp)),
        )
        if (selecting) SelectionBadge(selected, Modifier.align(Alignment.TopEnd).padding(6.dp))
    }
}
