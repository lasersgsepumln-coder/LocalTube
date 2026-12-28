package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.db.BookmarkEntity
import com.example.player.PlayerUiState
import com.example.player.RepeatModeState
import com.example.player.TrackOption
import com.example.ui.theme.LocalStyleConfig
import com.example.ui.util.formatBytes
import com.example.ui.util.formatDurationMs

@Composable
fun MiniPlayerBar(
    state: PlayerUiState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val video = state.currentVideo ?: return
    val progress = if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val style = LocalStyleConfig.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(style.cornerRadius.coerceAtLeast(12.dp)))
            .clickable(onClick = onExpand),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (style.glassEnabled) 0.94f else 1f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        tonalElevation = 6.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoThumbnailBox(
                    video = video,
                    modifier = Modifier
                        .width(68.dp)
                        .height(40.dp),
                    cornerRadius = 8.dp,
                    showProgress = false,
                    showDurationBadge = false
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatDurationMs(state.positionMs)} / ${formatDurationMs(state.durationMs)} · ${video.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onNext, enabled = state.queue.size > 1) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Siguiente video",
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar reproductor",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenPlayerOverlay(
    exoPlayer: ExoPlayer,
    state: PlayerUiState,
    bookmarks: List<BookmarkEntity>,
    onMinimize: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onSelectTrack: (TrackOption) -> Unit,
    onDisableSubtitlesTrack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddBookmark: (Long, String) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val video = state.currentVideo ?: return
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var showControls by remember { mutableStateOf(true) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showTracksDialog by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkLabel by remember { mutableStateOf("") }

    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.55f
        )
    }

    BackHandler(onBack = onMinimize)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF050308)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Video Viewport with touch gestures (Left drag = Brightness, Right drag = Volume)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = { offset ->
                                if (offset.x < size.width / 2f) {
                                    onSeekBy(-10_000L)
                                    gestureHudText = "-10 s"
                                } else {
                                    onSeekBy(10_000L)
                                    gestureHudText = "+10 s"
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { gestureHudText = null },
                            onDragCancel = { gestureHudText = null }
                        ) { change, dragAmount ->
                            change.consume()
                            val delta = -dragAmount / size.height.coerceAtLeast(1).toFloat()
                            if (change.position.x < size.width / 2f && activity != null) {
                                currentBrightness = (currentBrightness + delta).coerceIn(0.05f, 1.0f)
                                val lp = activity.window.attributes
                                lp.screenBrightness = currentBrightness
                                activity.window.attributes = lp
                                gestureHudText = "Brillo ${(currentBrightness * 100).toInt()}%"
                            } else {
                                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val nextVol = (curVol + (delta * maxVolume * 1.4f).toInt()).coerceIn(0, maxVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                gestureHudText = "Volumen ${((nextVol.toFloat() / maxVolume) * 100).toInt()}%"
                            }
                        }
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            keepScreenOn = true
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) view.player = exoPlayer
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (state.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Gesture HUD overlay
                if (gestureHudText != null) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (gestureHudText!!.startsWith("Brillo")) Icons.Rounded.BrightnessMedium else Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(gestureHudText!!, color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Overlay controls
                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.55f),
                                        Color.Black.copy(alpha = 0.15f),
                                        Color.Black.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onMinimize) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "Minimizar", tint = Color.White)
                            }
                            Row {
                                IconButton(onClick = { showTracksDialog = true }) {
                                    Icon(Icons.Rounded.Subtitles, "Subtítulos y audio", tint = Color.White)
                                }
                                IconButton(onClick = { showSleepDialog = true }) {
                                    Icon(
                                        Icons.Rounded.Bedtime,
                                        "Temporizador",
                                        tint = if (state.sleepTimerRemainingSec > 0) MaterialTheme.colorScheme.primary else Color.White
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onSeekBy(-10_000L) }) {
                                Icon(Icons.Rounded.Replay10, "Retroceder 10 s", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onTogglePlay)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { onSeekBy(10_000L) }) {
                                Icon(Icons.Rounded.Forward10, "Adelantar 10 s", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${formatDurationMs(state.positionMs)} / ${formatDurationMs(state.durationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            Text(
                                "Arrastra izq: brillo · der: volumen",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            // Seekbar + transport controls
            val sliderValue = if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Slider(
                    value = sliderValue,
                    onValueChange = { frac ->
                        onSeekTo((frac * state.durationMs).toLong())
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (state.errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                    ) {
                        Text(
                            state.errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Transport row: shuffle, prev, play, next, repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            "Aleatorio",
                            tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onPrevious) {
                        Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    IconButton(onClick = onTogglePlay) {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            "Reproducir / Pausar",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(onClick = onNext, enabled = state.queue.size > 1) {
                        Icon(Icons.Rounded.SkipNext, "Siguiente", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    IconButton(onClick = onCycleRepeat) {
                        Icon(
                            if (state.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            "Repetir",
                            tint = if (state.repeatMode != RepeatModeState.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Video title & specs
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "${video.category} · ${video.resolutionLabel} · ${formatBytes(video.fileSizeBytes)}" +
                            if (state.sleepTimerRemainingSec > 0) " · Apagado en ${state.sleepTimerRemainingSec / 60}m ${state.sleepTimerRemainingSec % 60}s" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    if (video.description.isNotBlank()) {
                        Text(
                            text = video.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                // Quick action pills
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = video.isFavorite,
                        onClick = onToggleFavorite,
                        label = { Text(if (video.isFavorite) "Favorito" else "Favorito") },
                        leadingIcon = {
                            Icon(
                                if (video.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showSpeedDialog = true },
                        label = { Text("${state.playbackSpeed}x") },
                        leadingIcon = { Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(18.dp)) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showBookmarkDialog = true },
                        label = { Text("Marcador") },
                        leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(18.dp)) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onAddToPlaylist,
                        label = { Text("Playlist") },
                        leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, null, modifier = Modifier.size(18.dp)) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showTracksDialog = true },
                        label = { Text("Pistas") },
                        leadingIcon = { Icon(Icons.Rounded.Audiotrack, null, modifier = Modifier.size(18.dp)) }
                    )
                }

                // Bookmarks section
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                Text("Marcadores guardados (${bookmarks.size})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                if (bookmarks.isEmpty()) {
                    Text(
                        "Guarda momentos clave del video tocando «Marcador».",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                } else {
                    bookmarks.forEach { bm ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSeekTo(bm.timestampMs) },
                            color = Color.White.copy(alpha = 0.08f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    formatDurationMs(bm.timestampMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(bm.label, color = Color.White, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteBookmark(bm) }) {
                                    Icon(Icons.Rounded.DeleteOutline, "Eliminar marcador", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (state.queue.size > 1) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                    Text("Cola de reproducción (${state.queueIndex + 1}/${state.queue.size})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    state.queue.take(6).forEachIndexed { i, qv ->
                        Text(
                            text = "${if (i == state.queueIndex) "▶ " else "${i + 1}. "}${qv.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (i == state.queueIndex) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Velocidad de reproducción") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f).forEach { sp ->
                        FilterChip(
                            selected = state.playbackSpeed == sp,
                            onClick = {
                                onSetSpeed(sp)
                                showSpeedDialog = false
                            },
                            label = { Text("${sp}x") }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Temporizador de apagado") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Desactivar", 5 to "5 min", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min").forEach { (min, lbl) ->
                        FilterChip(
                            selected = min == 0 && state.sleepTimerRemainingSec == 0,
                            onClick = {
                                onSetSleepTimer(min)
                                showSleepDialog = false
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showTracksDialog) {
        AlertDialog(
            onDismissRequest = { showTracksDialog = false },
            title = { Text("Subtítulos y pistas de audio") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Subtítulos", style = MaterialTheme.typography.titleSmall)
                    FilterChip(
                        selected = !state.subtitlesEnabled,
                        onClick = { onDisableSubtitlesTrack(); showTracksDialog = false },
                        label = { Text("Desactivados") }
                    )
                    if (state.subtitleTracks.isEmpty()) {
                        Text("Este archivo no incluye pistas de subtítulos integradas.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.subtitleTracks.forEach { t ->
                            FilterChip(
                                selected = t.isSelected && state.subtitlesEnabled,
                                onClick = { onSelectTrack(t); showTracksDialog = false },
                                label = { Text(t.label) }
                            )
                        }
                    }
                    HorizontalDivider()
                    Text("Audio", style = MaterialTheme.typography.titleSmall)
                    if (state.audioTracks.isEmpty()) {
                        Text("Pista de audio principal predeterminada.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.audioTracks.forEach { t ->
                            FilterChip(
                                selected = t.isSelected,
                                onClick = { onSelectTrack(t); showTracksDialog = false },
                                label = { Text(t.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTracksDialog = false }) { Text("Listo") } }
        )
    }

    if (showBookmarkDialog) {
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text("Guardar marcador en ${formatDurationMs(state.positionMs)}") },
            text = {
                OutlinedTextField(
                    value = bookmarkLabel,
                    onValueChange = { bookmarkLabel = it },
                    label = { Text("Nota o momento") },
                    placeholder = { Text("Escena favorita, explicación clave...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val label = bookmarkLabel.trim().ifBlank { "Momento ${formatDurationMs(state.positionMs)}" }
                    onAddBookmark(state.positionMs, label)
                    bookmarkLabel = ""
                    showBookmarkDialog = false
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
