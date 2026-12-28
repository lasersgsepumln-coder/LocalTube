package com.example.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.db.VideoEntity
import com.example.data.repository.LocalTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "LocalTubePlayer"

enum class RepeatModeState { OFF, ALL, ONE }

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val trackGroup: androidx.media3.common.TrackGroup,
    val label: String,
    val isSelected: Boolean,
    val isText: Boolean
)

data class PlayerUiState(
    val currentVideo: VideoEntity? = null,
    val queue: List<VideoEntity> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isFullScreen: Boolean = false,
    val isMiniVisible: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val autoPlayNext: Boolean = true,
    val subtitlesEnabled: Boolean = true,
    val sleepTimerRemainingSec: Int = 0,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val errorMessage: String? = null
)

class LocalTubePlayerController(
    private val context: Context,
    private val repository: LocalTubeRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastSavedPositionMs: Long = 0L
    private var accumulatedWatchMs: Long = 0L
    private var backgroundServiceStarted = false

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    startProgressTicker()
                } else {
                    persistCurrentProgress()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: _state.value.durationMs
                _state.update { it.copy(isBuffering = buffering, durationMs = dur) }
                if (playbackState == Player.STATE_ENDED) {
                    handleTrackEnded()
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                extractTracks(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "ExoPlayer error", error)
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "No se pudo reproducir este archivo (${error.errorCodeName}). Verifica que siga accesible."
                    )
                }
            }
        })
    }

    fun applyDefaults(defaultSpeed: Float, autoPlayNext: Boolean, subtitlesEnabled: Boolean) {
        _state.update {
            it.copy(
                playbackSpeed = if (it.currentVideo == null) defaultSpeed else it.playbackSpeed,
                autoPlayNext = autoPlayNext,
                subtitlesEnabled = subtitlesEnabled
            )
        }
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .build()
    }

    fun playVideo(
        video: VideoEntity,
        queue: List<VideoEntity> = listOf(video),
        startFullScreen: Boolean = true,
        startFromMs: Long? = null,
        shuffle: Boolean = false,
        startBackgroundService: Boolean = true
    ) {
        persistCurrentProgress()

        val activeQueue = if (shuffle && queue.size > 1) {
            val rest = queue.filter { it.id != video.id }.shuffled()
            listOf(video) + rest
        } else {
            queue.ifEmpty { listOf(video) }
        }
        val idx = activeQueue.indexOfFirst { it.id == video.id }.coerceAtLeast(0)

        val resumePos = startFromMs ?: if (video.isUnfinished) video.progressMs else 0L
        lastSavedPositionMs = resumePos
        accumulatedWatchMs = 0L

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(video.uri))
            .setMediaId(video.id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(video.title)
                    .setArtist(video.category)
                    .build()
            )
            .build()

        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        exoPlayer.prepare()
        if (resumePos > 0L) {
            exoPlayer.seekTo(resumePos)
        }
        exoPlayer.playWhenReady = true

        _state.update {
            it.copy(
                currentVideo = video,
                queue = activeQueue,
                queueIndex = idx,
                isFullScreen = startFullScreen,
                isMiniVisible = true,
                positionMs = resumePos,
                durationMs = video.durationMs,
                shuffleEnabled = shuffle,
                errorMessage = null,
                audioTracks = emptyList(),
                subtitleTracks = emptyList()
            )
        }

        scope.launch(Dispatchers.IO) {
            repository.recordPlayStart(video.id)
        }

        if (startBackgroundService && !backgroundServiceStarted) {
            runCatching {
                context.startService(Intent(context, LocalTubePlaybackService::class.java))
                backgroundServiceStarted = true
            }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: _state.value.durationMs
        val clamped = positionMs.coerceIn(0L, dur.coerceAtLeast(0L))
        exoPlayer.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        exoPlayer.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun toggleShuffle() {
        val cur = _state.value
        val nextShuffle = !cur.shuffleEnabled
        val currentVid = cur.currentVideo
        val nextQueue = if (nextShuffle && currentVid != null && cur.queue.size > 1) {
            listOf(currentVid) + cur.queue.filter { it.id != currentVid.id }.shuffled()
        } else {
            cur.queue
        }
        val nextIdx = currentVid?.let { v -> nextQueue.indexOfFirst { it.id == v.id }.coerceAtLeast(0) } ?: -1
        _state.update { it.copy(shuffleEnabled = nextShuffle, queue = nextQueue, queueIndex = nextIdx) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun playNext(): Boolean {
        val cur = _state.value
        if (cur.queue.isEmpty()) return false
        val nextIdx = cur.queueIndex + 1
        return when {
            nextIdx < cur.queue.size -> {
                playVideo(cur.queue[nextIdx], cur.queue, startFullScreen = cur.isFullScreen, startFromMs = 0L, shuffle = false)
                true
            }
            cur.repeatMode == RepeatModeState.ALL -> {
                playVideo(cur.queue.first(), cur.queue, startFullScreen = cur.isFullScreen, startFromMs = 0L, shuffle = false)
                true
            }
            else -> false
        }
    }

    fun playPrevious() {
        if (exoPlayer.currentPosition > 4000L) {
            seekTo(0L)
            return
        }
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        val prevIdx = if (cur.queueIndex > 0) cur.queueIndex - 1 else cur.queue.lastIndex
        playVideo(cur.queue[prevIdx], cur.queue, startFullScreen = cur.isFullScreen, startFromMs = 0L, shuffle = false)
    }

    fun setFullScreen(fullScreen: Boolean) {
        _state.update { it.copy(isFullScreen = fullScreen) }
    }

    fun dismissMiniPlayer() {
        persistCurrentProgress()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        cancelSleepTimer()
        _state.update {
            it.copy(
                currentVideo = null,
                isPlaying = false,
                isFullScreen = false,
                isMiniVisible = false,
                positionMs = 0L,
                durationMs = 0L,
                errorMessage = null
            )
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        _state.update { it.copy(sleepTimerRemainingSec = minutes * 60) }
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            exoPlayer.pause()
            persistCurrentProgress()
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimerRemainingSec = 0) }
    }

    fun toggleSubtitles(enabled: Boolean) {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
        _state.update { it.copy(subtitlesEnabled = enabled) }
    }

    fun selectTrack(option: TrackOption) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (option.isText) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            _state.update { it.copy(subtitlesEnabled = true) }
        }
        builder.setOverrideForType(TrackSelectionOverride(option.trackGroup, listOf(option.trackIndex)))
        exoPlayer.trackSelectionParameters = builder.build()
        extractTracks(exoPlayer.currentTracks)
    }

    fun disableSubtitlesTrack() {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        _state.update { it.copy(subtitlesEnabled = false) }
        extractTracks(exoPlayer.currentTracks)
    }

    private fun extractTracks(tracks: Tracks) {
        val audio = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()
        tracks.groups.forEachIndexed { gIdx, group ->
            val type = group.type
            if (type == C.TRACK_TYPE_AUDIO || type == C.TRACK_TYPE_TEXT) {
                for (tIdx in 0 until group.length) {
                    val format = group.getTrackFormat(tIdx)
                    val lang = format.language?.takeIf { it.isNotBlank() && it != "und" } ?: "Pista ${tIdx + 1}"
                    val label = format.label?.takeIf { it.isNotBlank() } ?: lang.uppercase()
                    val selected = group.isTrackSelected(tIdx)
                    val opt = TrackOption(gIdx, tIdx, group.mediaTrackGroup, label, selected, type == C.TRACK_TYPE_TEXT)
                    if (type == C.TRACK_TYPE_AUDIO) audio.add(opt) else subs.add(opt)
                }
            }
        }
        _state.update { it.copy(audioTracks = audio, subtitleTracks = subs) }
    }

    private fun handleTrackEnded() {
        val current = _state.value.currentVideo
        if (current != null) {
            val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: current.durationMs
            scope.launch(Dispatchers.IO) {
                repository.updatePlaybackProgress(current.id, dur, isCompleted = true)
                if (accumulatedWatchMs >= 2000L) {
                    repository.recordWatchDuration(current.id, accumulatedWatchMs)
                    accumulatedWatchMs = 0L
                }
            }
        }
        val state = _state.value
        when {
            state.repeatMode == RepeatModeState.ONE -> {
                exoPlayer.seekTo(0L)
                exoPlayer.play()
            }
            state.autoPlayNext -> {
                playNext()
            }
        }
    }

    private fun startProgressTicker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            var tickCount = 0
            while (exoPlayer.isPlaying) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: _state.value.durationMs
                _state.update { it.copy(positionMs = pos, durationMs = dur) }
                accumulatedWatchMs += 500L
                tickCount++
                if (tickCount % 6 == 0) {
                    persistCurrentProgress()
                }
                delay(500L)
            }
        }
    }

    fun persistCurrentProgress() {
        val video = _state.value.currentVideo ?: return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: video.durationMs
        val isCompleted = dur > 0L && pos >= (dur * 0.92).toLong()
        val deltaWatch = accumulatedWatchMs
        if (kotlin.math.abs(pos - lastSavedPositionMs) >= 1000L || deltaWatch >= 2000L) {
            lastSavedPositionMs = pos
            accumulatedWatchMs = 0L
            scope.launch(Dispatchers.IO) {
                repository.updatePlaybackProgress(video.id, pos, isCompleted)
                if (deltaWatch >= 2000L) {
                    repository.recordWatchDuration(video.id, deltaWatch)
                }
            }
        }
    }

    fun release() {
        persistCurrentProgress()
        progressJob?.cancel()
        cancelSleepTimer()
        exoPlayer.release()
    }
}
