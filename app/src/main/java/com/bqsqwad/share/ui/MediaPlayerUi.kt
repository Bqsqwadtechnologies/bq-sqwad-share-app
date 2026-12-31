package com.bqsqwad.share.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.bqsqwad.share.design.AuroraBackground
import com.bqsqwad.share.design.Bq
import com.bqsqwad.share.design.GhostButton
import com.bqsqwad.share.design.GradientButton
import com.bqsqwad.share.media.SharePlaybackService
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Collections

/* ------------------------------------------------------------------ */
/* Player connection and live state                                    */
/* ------------------------------------------------------------------ */

/** Connects to the shared playback service. Returns null until the controller is ready. */
@Composable
fun rememberPlaybackController(): MediaController? {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, SharePlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({ controller = runCatching { future.get() }.getOrNull() }, MoreExecutors.directExecutor())
        onDispose {
            controller = null
            MediaController.releaseFuture(future)
        }
    }
    return controller
}

/** Snapshot of the shared player that recomposes on every player event. */
@Stable
class PlaybackState {
    var isPlaying by mutableStateOf(false)
    var mediaId by mutableStateOf<String?>(null)
    var title by mutableStateOf<String?>(null)
    var artist by mutableStateOf<String?>(null)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var hasPrevious by mutableStateOf(false)
    var hasNext by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var speed by mutableFloatStateOf(1f)

    /** "music" or "videos" for items queued by the media library. */
    val category: String? get() = mediaId?.substringBefore(':', "")?.takeIf { it.isNotBlank() }

    /** Media IDs are "<category>:<content uri>", so the source survives the trip through the session. */
    val sourceUri: Uri? get() = mediaId?.substringAfter(':', "")?.takeIf { it.isNotBlank() }?.let(Uri::parse)
}

@Composable
fun rememberPlaybackState(player: Player?): PlaybackState {
    val state = remember { PlaybackState() }
    DisposableEffect(player) {
        val p = player ?: return@DisposableEffect onDispose { }
        fun sync() {
            state.isPlaying = p.isPlaying
            state.mediaId = p.currentMediaItem?.mediaId
            state.title = p.currentMediaItem?.mediaMetadata?.title?.toString()
            state.artist = p.currentMediaItem?.mediaMetadata?.artist?.toString()
            state.positionMs = p.currentPosition.coerceAtLeast(0L)
            state.durationMs = p.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            state.hasPrevious = p.hasPreviousMediaItem()
            state.hasNext = p.hasNextMediaItem()
            state.shuffle = p.shuffleModeEnabled
            state.repeatMode = p.repeatMode
            state.speed = p.playbackParameters.speed
        }
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = sync()
        }
        p.addListener(listener)
        sync()
        onDispose { p.removeListener(listener) }
    }
    LaunchedEffect(player, state.isPlaying) {
        val p = player ?: return@LaunchedEffect
        while (true) {
            state.positionMs = p.currentPosition.coerceAtLeast(0L)
            val duration = p.duration
            if (duration != C.TIME_UNSET && duration > 0L) state.durationMs = duration
            if (!state.isPlaying) break
            delay(500L)
        }
    }
    return state
}

/** "My Song.mp3" → "My Song". */
fun displayTitle(fileName: String): String {
    val dot = fileName.lastIndexOf('.')
    return if (dot > 0 && fileName.length - dot <= 6) fileName.substring(0, dot) else fileName
}

/* ------------------------------------------------------------------ */
/* Artwork                                                             */
/* ------------------------------------------------------------------ */

private object ArtworkCache {
    val images = LruCache<String, ImageBitmap>(96)
    val missing: MutableSet<String> = Collections.synchronizedSet(HashSet())
}

private fun loadAudioArt(context: Context, uri: Uri): ImageBitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 29) {
        context.contentResolver.loadThumbnail(uri, android.util.Size(360, 360), null).asImageBitmap()
    } else {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
        } finally {
            runCatching { retriever.release() }
        }
    }
}.getOrNull()

@Composable
private fun artBrush(seed: String?): Brush {
    val options = listOf(Bq.Hot, Bq.Primary, Bq.VioletBrush, Bq.Warm, Bq.Receive)
    return options[((seed?.hashCode() ?: 0) and Int.MAX_VALUE) % options.size]
}

/** Album art from the song itself, or a branded gradient tile when the song has none. */
@Composable
fun MusicArtwork(uri: Uri?, modifier: Modifier = Modifier, corner: Dp = 12.dp, iconSize: Dp = 22.dp) {
    val context = LocalContext.current
    val key = uri?.toString()
    var art by remember(key) { mutableStateOf(key?.let { ArtworkCache.images.get(it) }) }
    LaunchedEffect(key) {
        val k = key ?: return@LaunchedEffect
        if (art != null || k in ArtworkCache.missing || uri == null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) { loadAudioArt(context, uri) }
        if (loaded != null) {
            ArtworkCache.images.put(k, loaded)
            art = loaded
        } else {
            ArtworkCache.missing.add(k)
        }
    }
    Box(modifier.clip(RoundedCornerShape(corner)).background(artBrush(key)), contentAlignment = Alignment.Center) {
        val image = art
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
        }
    }
}

/** Three animated bars shown next to the song that is playing. */
@Composable
fun EqualizerBars(playing: Boolean, modifier: Modifier = Modifier, color: Color = Bq.Cyan) {
    val transition = rememberInfiniteTransition(label = "eq")
    val heights = listOf(520, 380, 640).map { ms ->
        transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(ms), RepeatMode.Reverse), label = "bar$ms")
    }
    Row(modifier.size(18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        heights.forEach { h ->
            Box(Modifier.weight(1f).fillMaxHeight(if (playing) h.value else 0.3f).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

fun formatClock(ms: Long): String = MediaRepository.formatDuration(ms)

/* ------------------------------------------------------------------ */
/* Round player buttons                                                */
/* ------------------------------------------------------------------ */

@Composable
private fun PlayPauseButton(playing: Boolean, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Bq.Primary).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (playing) "Pause" else "Play",
            tint = Color.White,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
private fun ControlIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, tint: Color = Bq.Text, size: Dp = 30.dp, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = label, tint = if (enabled) tint else Bq.Faint, modifier = Modifier.size(size))
    }
}

/* ------------------------------------------------------------------ */
/* Mini player that sits above the tab bar on every screen             */
/* ------------------------------------------------------------------ */

@Composable
fun MiniPlayerBar(onSend: ((Uri) -> Unit)? = null) {
    val player = rememberPlaybackController()
    val state = rememberPlaybackState(player)
    var expanded by remember { mutableStateOf(false) }
    val p = player ?: return
    if (state.title.isNullOrBlank() || state.category == "videos") return

    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(shape).background(Bq.Surface).border(1.dp, Bq.Stroke, shape)
            .clickable { expanded = true },
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            MusicArtwork(state.sourceUri, Modifier.size(44.dp), corner = 12.dp, iconSize = 20.dp)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(state.title.orEmpty(), style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.artist?.takeIf { it.isNotBlank() } ?: "BQ Sqwad Share", style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ControlIcon(Icons.Rounded.SkipPrevious, "Previous", enabled = state.hasPrevious || state.positionMs > 3_000L, size = 26.dp) { p.seekToPrevious() }
            PlayPauseButton(state.isPlaying, 40.dp) { if (p.isPlaying) p.pause() else p.play() }
            ControlIcon(Icons.Rounded.SkipNext, "Next", enabled = state.hasNext, size = 26.dp) { p.seekToNextMediaItem() }
            ControlIcon(Icons.Rounded.Close, "Stop music", tint = Bq.Muted, size = 20.dp) { p.stop(); p.clearMediaItems() }
        }
        val progress = if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(3.dp).background(Bq.Card)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(Bq.Primary))
        }
    }

    if (expanded) NowPlayingDialog(p, state, onClose = { expanded = false }, onSend = onSend)
}

/* ------------------------------------------------------------------ */
/* Full-screen music player                                            */
/* ------------------------------------------------------------------ */

@Composable
fun NowPlayingDialog(player: Player, state: PlaybackState, onClose: () -> Unit, onSend: ((Uri) -> Unit)? = null) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AuroraBackground(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ControlIcon(Icons.Rounded.KeyboardArrowDown, "Close player", size = 32.dp, onClick = onClose)
                    Text("NOW PLAYING", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Bq.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    val uri = state.sourceUri
                    ControlIcon(Icons.Rounded.Share, "Share song", enabled = uri != null, size = 24.dp) {
                        if (uri != null) shareWithAndroid(context, uri, "audio/*")
                    }
                }
                Spacer(Modifier.weight(0.6f))
                MusicArtwork(state.sourceUri, Modifier.fillMaxWidth().aspectRatio(1f), corner = 32.dp, iconSize = 96.dp)
                Spacer(Modifier.weight(0.5f))
                Column(Modifier.fillMaxWidth()) {
                    Text(state.title.orEmpty(), style = MaterialTheme.typography.headlineSmall, color = Bq.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(state.artist?.takeIf { it.isNotBlank() } ?: "Unknown artist", style = MaterialTheme.typography.bodyMedium, color = Bq.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(16.dp))
                var scrubbing by remember { mutableStateOf<Float?>(null) }
                val duration = state.durationMs.coerceAtLeast(1L)
                Slider(
                    value = scrubbing ?: (state.positionMs.toFloat() / duration).coerceIn(0f, 1f),
                    onValueChange = { scrubbing = it },
                    onValueChangeFinished = {
                        scrubbing?.let { player.seekTo((it * duration).toLong()) }
                        scrubbing = null
                    },
                    enabled = state.durationMs > 0L,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Bq.Cyan, inactiveTrackColor = Bq.Card),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth()) {
                    val shown = scrubbing?.let { (it * duration).toLong() } ?: state.positionMs
                    Text(formatClock(shown), style = MaterialTheme.typography.labelSmall, color = Bq.Muted)
                    Spacer(Modifier.weight(1f))
                    Text(if (state.durationMs > 0L) formatClock(state.durationMs) else "--:--", style = MaterialTheme.typography.labelSmall, color = Bq.Muted)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    ControlIcon(Icons.Rounded.Shuffle, if (state.shuffle) "Shuffle on" else "Shuffle off", tint = if (state.shuffle) Bq.Cyan else Bq.Muted, size = 26.dp) {
                        player.shuffleModeEnabled = !player.shuffleModeEnabled
                    }
                    ControlIcon(Icons.Rounded.SkipPrevious, "Previous", size = 38.dp) { player.seekToPrevious() }
                    PlayPauseButton(state.isPlaying, 76.dp) { if (player.isPlaying) player.pause() else player.play() }
                    ControlIcon(Icons.Rounded.SkipNext, "Next", enabled = state.hasNext, size = 38.dp) { player.seekToNextMediaItem() }
                    ControlIcon(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        when (state.repeatMode) { Player.REPEAT_MODE_ONE -> "Repeat one"; Player.REPEAT_MODE_ALL -> "Repeat all"; else -> "Repeat off" },
                        tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) Bq.Muted else Bq.Cyan,
                        size = 26.dp,
                    ) {
                        player.repeatMode = when (player.repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                    }
                }
                Spacer(Modifier.weight(0.6f))
                val uri = state.sourceUri
                if (onSend != null && uri != null) {
                    GhostButton("Send this song nearby", Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Rounded.Send, height = 48.dp) {
                        onClose()
                        onSend(uri)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Full-screen video player                                            */
/* ------------------------------------------------------------------ */

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerDialog(player: Player, title: String, onClose: () -> Unit, onSend: (() -> Unit)? = null, onShare: (() -> Unit)? = null) {
    val state = rememberPlaybackState(player)
    var chromeVisible by remember { mutableStateOf(true) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = true
                        controllerShowTimeoutMs = 3_000
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setShowNextButton(false)
                        setShowPreviousButton(false)
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
                            chromeVisible = visibility == android.view.View.VISIBLE
                        })
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
            )
            AnimatedVisibility(chromeVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
                        .statusBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlIcon(Icons.Rounded.Close, "Close video", tint = Color.White, size = 26.dp, onClick = onClose)
                    Text(title, Modifier.weight(1f).padding(horizontal = 4.dp), style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${trimSpeed(state.speed)}×",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))
                            .clickable {
                                val next = when (state.speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; 2f -> 0.75f; else -> 1f }
                                player.setPlaybackSpeed(next)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    if (onShare != null) ControlIcon(Icons.Rounded.Share, "Share video", tint = Color.White, size = 22.dp, onClick = onShare)
                    if (onSend != null) ControlIcon(Icons.AutoMirrored.Rounded.Send, "Send video nearby", tint = Color.White, size = 22.dp, onClick = onSend)
                }
            }
        }
    }
}

private fun trimSpeed(speed: Float): String = if (speed % 1f == 0f) speed.toInt().toString() else speed.toString().trimEnd('0')

/* ------------------------------------------------------------------ */
/* Full-screen photo viewer with swipe and pinch-to-zoom               */
/* ------------------------------------------------------------------ */

@Composable
fun PhotoViewerDialog(
    photos: List<ShareMediaItem>,
    startIndex: Int,
    onClose: () -> Unit,
    onSend: ((ShareMediaItem) -> Unit)?,
) {
    if (photos.isEmpty()) return
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, photos.lastIndex)) { photos.size }
    var chromeVisible by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !zoomed,
                key = { photos[it].key },
            ) { page ->
                ZoomableImage(
                    photos[page].uri,
                    photos[page].name,
                    onTap = { chromeVisible = !chromeVisible },
                    onZoomChanged = { if (page == pager.currentPage) zoomed = it },
                )
            }
            val current = photos[pager.currentPage.coerceIn(0, photos.lastIndex)]
            AnimatedVisibility(chromeVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                        .statusBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlIcon(Icons.Rounded.Close, "Close photo", tint = Color.White, size = 26.dp, onClick = onClose)
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(current.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${pager.currentPage + 1} of ${photos.size} · ${MediaRepository.formatBytes(current.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
            AnimatedVisibility(chromeVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                        .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GhostButton("Share", Modifier.weight(1f), icon = Icons.Rounded.Share, height = 48.dp, tint = Color.White) {
                        shareWithAndroid(context, current.uri, current.mimeType.ifBlank { "image/*" })
                    }
                    if (onSend != null) {
                        GradientButton("Send nearby", Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.Send, height = 48.dp) { onSend(current) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImage(uri: Uri, name: String, onTap: () -> Unit, onZoomChanged: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(scale > 1f) { onZoomChanged(scale > 1f) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pinching = event.changes.count { it.pressed } > 1
                        if (pinching || scale > 1f) {
                            val newScale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                            val maxX = size.width * (newScale - 1f) / 2f
                            val maxY = size.height * (newScale - 1f) / 2f
                            val moved = offset + event.calculatePan()
                            scale = newScale
                            offset = if (newScale > 1f) Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY)) else Offset.Zero
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = uri,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
        )
    }
}

/* ------------------------------------------------------------------ */
/* Selection bar                                                        */
/* ------------------------------------------------------------------ */

/** Floating bar shown while items are selected: count and size, quick actions, and one clear Send button. */
@Composable
fun SelectionSendBar(
    count: Int,
    totalBytes: Long,
    allSelected: Boolean,
    onToggleAll: () -> Unit,
    onDelete: (() -> Unit)?,
    onClear: () -> Unit,
    onSend: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(shape).background(Bq.Surface).border(1.dp, Bq.Blue.copy(alpha = 0.55f), shape)
            .padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ControlIcon(Icons.Rounded.Close, "Clear selection", tint = Bq.Muted, size = 22.dp, onClick = onClear)
        Column(Modifier.weight(1f)) {
            Text("$count selected", style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 1)
            Text(if (totalBytes > 0L) MediaRepository.formatBytes(totalBytes) else "Ready to send", style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 1)
        }
        ControlIcon(if (allSelected) Icons.Rounded.CheckCircle else Icons.Rounded.SelectAll, if (allSelected) "Unselect all" else "Select all", tint = if (allSelected) Bq.Cyan else Bq.Text, size = 22.dp, onClick = onToggleAll)
        if (onDelete != null) ControlIcon(Icons.Rounded.Delete, "Delete selected", tint = Bq.Red, size = 22.dp, onClick = onDelete)
        Spacer(Modifier.width(4.dp))
        GradientButton("Send", icon = Icons.AutoMirrored.Rounded.Send, height = 44.dp, enabled = onSend != null) { onSend?.invoke() }
    }
}

/** Round check badge used on selected thumbnails and rows. */
@Composable
fun SelectionBadge(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier.size(24.dp).clip(CircleShape)
            .background(if (selected) Bq.Blue else Color.Black.copy(alpha = 0.28f))
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Opens Android's own share sheet for one item. */
fun shareWithAndroid(context: Context, uri: Uri, mime: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { context.toast("No app can share this item.") }
}
