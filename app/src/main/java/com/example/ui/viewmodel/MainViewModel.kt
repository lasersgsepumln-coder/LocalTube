package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.backup.BackupOptions
import com.example.backup.IntegrityCheckResult
import com.example.data.db.BackupRecordEntity
import com.example.data.db.BookmarkEntity
import com.example.data.db.ChatMessageEntity
import com.example.data.db.ChatSessionEntity
import com.example.data.db.LinkedFolderEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistVideoCrossRef
import com.example.data.db.SmartCollectionEntity
import com.example.data.db.VideoEntity
import com.example.data.db.WatchEventEntity
import com.example.data.preferences.AppTab
import com.example.data.preferences.HomeSection
import com.example.data.preferences.LocalTubePreferences
import com.example.data.repository.DuplicateGroup
import com.example.data.repository.LibraryStats
import com.example.data.repository.LocalTubeRepository
import com.example.data.repository.PlaylistWithVideos
import com.example.player.PlayerUiState
import com.example.player.TrackOption
import com.example.ui.util.buildWeeklyDayLabels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val prefsRepo = container.preferencesRepository
    private val library = container.mediaLibraryManager
    private val backupMgr = container.backupManager
    val playerController = container.playerController

    val preferences: StateFlow<LocalTubePreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalTubePreferences())

    val videos: StateFlow<List<VideoEntity>> = repo.videos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val linkedFolders: StateFlow<List<LinkedFolderEntity>> = repo.linkedFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartCollections: StateFlow<List<SmartCollectionEntity>> = repo.smartCollections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backups: StateFlow<List<BackupRecordEntity>> = repo.backups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playerState: StateFlow<PlayerUiState> = playerController.state

    val playlistsWithVideos: StateFlow<List<PlaylistWithVideos>> = combine(
        repo.playlists,
        repo.playlistRefs,
        repo.videos
    ) { pls, refs, vids ->
        val vidMap = vids.associateBy { it.id }
        val grouped = refs.groupBy { it.playlistId }
        pls.map { pl ->
            val ordered = grouped[pl.id]
                .orEmpty()
                .sortedBy { it.position }
                .mapNotNull { vidMap[it.videoId] }
            PlaylistWithVideos(pl, ordered)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateGroups: StateFlow<List<DuplicateGroup>> = videos
        .map { LocalTubeRepository.findDuplicates(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localRecommendations: StateFlow<List<VideoEntity>> = videos
        .map { LocalTubeRepository.computeLocalRecommendations(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryStats: StateFlow<LibraryStats> = combine(
        repo.videos,
        repo.playlists,
        repo.watchEvents
    ) { vids, pls, events ->
        val topCats = vids.groupingBy { it.category }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        val days = buildWeeklyDayLabels()
        val dayMs = 24L * 60L * 60L * 1000L
        val weekly = days.map { (startMs, label) ->
            val endMs = startMs + dayMs
            val mins = (events.filter { it.timestampMs in startMs until endMs }.sumOf { it.watchedMs } / 60_000L).toInt()
            label to mins
        }

        LibraryStats(
            totalVideos = vids.size,
            totalPlaylists = pls.size,
            playedVideos = vids.count { it.playCount > 0 },
            totalWatchTimeMs = events.sumOf { it.watchedMs },
            favoriteCount = vids.count { it.isFavorite },
            totalSizeBytes = vids.sumOf { it.fileSizeBytes },
            topCategories = topCats,
            weeklyMinutes = weekly
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        LibraryStats(0, 0, 0, 0L, 0, 0L, emptyList(), emptyList())
    )

    val activeVideoBookmarks: StateFlow<List<BookmarkEntity>> = playerState
        .map { it.currentVideo?.id }
        .flatMapLatest { vidId -> if (vidId != null) repo.observeBookmarks(vidId) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Status feedback / toast-like banner
    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // localAI state
    private val _aiMode = MutableStateFlow("GEMINI") // GEMINI or OFFLINE
    val aiMode: StateFlow<String> = _aiMode.asStateFlow()

    private val _activeGeminiSessionId = MutableStateFlow<Long?>(null)
    private val _activeOfflineSessionId = MutableStateFlow<Long?>(null)

    val geminiSessions: StateFlow<List<ChatSessionEntity>> = repo.observeChatSessions("GEMINI")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineSessions: StateFlow<List<ChatSessionEntity>> = repo.observeChatSessions("OFFLINE")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSessionMessages: StateFlow<List<ChatMessageEntity>> = combine(
        _aiMode,
        _activeGeminiSessionId,
        _activeOfflineSessionId
    ) { mode, gemId, offId ->
        if (mode == "GEMINI") gemId else offId
    }.flatMapLatest { sid ->
        if (sid != null) repo.observeChatMessages(sid) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()
    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.collect { p ->
                playerController.applyDefaults(p.defaultSpeed, p.autoPlayNext, p.subtitlesEnabled)
            }
        }
        viewModelScope.launch {
            val snap = prefsRepo.getSnapshot()
            _aiMode.value = snap.lastAiMode
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
    }

    // ---- Library Operations ----
    fun importVideos(uris: List<Uri>, copyToInternal: Boolean) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = library.importVideoUris(uris, copyToInternal)
            _isBusy.value = false
            val dupNote = if (res.duplicateCount > 0) " (${res.duplicateCount} posible(s) duplicado(s))" else ""
            _statusBanner.value = "Importados: ${res.addedCount}, omitidos: ${res.skippedCount}$dupNote"
        }
    }

    fun linkFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = library.linkAndScanFolder(treeUri)
            _isBusy.value = false
            _statusBanner.value = "Carpeta vinculada: ${res.addedCount} video(s) añadidos sin duplicar archivos."
        }
    }

    fun rescanFolder(folder: LinkedFolderEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = library.rescanFolder(folder)
            _isBusy.value = false
            _statusBanner.value = "Actualizada «${folder.displayName}»: ${res.addedCount} nuevos."
        }
    }

    fun deleteLinkedFolder(folder: LinkedFolderEntity) {
        viewModelScope.launch {
            repo.deleteLinkedFolder(folder)
            _statusBanner.value = "Carpeta desvinculada."
        }
    }

    fun updateVideoMetadata(
        video: VideoEntity,
        title: String,
        description: String,
        category: String,
        tagsCsv: String,
        customDateMs: Long,
        newThumbUri: Uri?
    ) {
        viewModelScope.launch {
            val savedThumb = if (newThumbUri != null) {
                library.saveCustomThumbnail(newThumbUri) ?: video.thumbnailPath
            } else {
                video.thumbnailPath
            }
            repo.updateVideo(
                video.copy(
                    title = title,
                    description = description,
                    category = category,
                    tagsCsv = tagsCsv,
                    customDateMs = customDateMs,
                    thumbnailPath = savedThumb
                )
            )
            _statusBanner.value = "Metadatos guardados localmente."
        }
    }

    fun toggleFavorite(video: VideoEntity) {
        viewModelScope.launch { repo.setFavorite(video.id, !video.isFavorite) }
    }

    fun toggleWatchLater(video: VideoEntity) {
        viewModelScope.launch { repo.setWatchLater(video.id, !video.isWatchLater) }
    }

    fun deleteVideo(video: VideoEntity) {
        viewModelScope.launch {
            library.removeInternalFileIfOwned(video)
            repo.deleteVideo(video)
            _statusBanner.value = "Video quitado de la biblioteca."
        }
    }

    fun removeDuplicatesKeepingFirst(group: DuplicateGroup) {
        viewModelScope.launch {
            val extras = group.videos.drop(1)
            extras.forEach { library.removeInternalFileIfOwned(it) }
            repo.deleteVideosByIds(extras.map { it.id })
            _statusBanner.value = "Se limpiaron ${extras.size} duplicado(s)."
        }
    }

    // ---- Player ----
    fun playVideo(video: VideoEntity, queue: List<VideoEntity> = listOf(video), shuffle: Boolean = false) {
        playerController.playVideo(
            video = video,
            queue = queue,
            startFullScreen = true,
            shuffle = shuffle,
            startBackgroundService = preferences.value.backgroundPlayEnabled
        )
    }

    fun addBookmark(timestampMs: Long, label: String) {
        val current = playerState.value.currentVideo ?: return
        viewModelScope.launch {
            repo.addBookmark(current.id, timestampMs, label)
            _statusBanner.value = "Marcador guardado."
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repo.deleteBookmark(bookmark) }
    }

    fun selectTrack(opt: TrackOption) = playerController.selectTrack(opt)
    fun disableSubtitlesTrack() = playerController.disableSubtitlesTrack()

    // ---- Playlists & Smart Collections ----
    fun createPlaylist(name: String, description: String = "", coverUri: Uri? = null) {
        viewModelScope.launch {
            val savedCover = coverUri?.let { library.saveCustomThumbnail(it) }
            repo.createPlaylist(name, description, savedCover)
            _statusBanner.value = "Playlist «$name» creada."
        }
    }

    fun renameOrUpdatePlaylist(playlist: PlaylistEntity, name: String, description: String, coverUri: Uri? = null) {
        viewModelScope.launch {
            val savedCover = if (coverUri != null) library.saveCustomThumbnail(coverUri) else playlist.coverPath
            repo.updatePlaylist(playlist.copy(name = name, description = description, coverPath = savedCover))
            _statusBanner.value = "Playlist actualizada."
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repo.deletePlaylist(playlist)
            _statusBanner.value = "Playlist eliminada."
        }
    }

    fun addVideoToPlaylist(playlistId: Long, videoId: Long) {
        viewModelScope.launch {
            repo.addVideoToPlaylist(playlistId, videoId)
            _statusBanner.value = "Video añadido a la playlist."
        }
    }

    fun createPlaylistAndAddVideo(name: String, videoId: Long) {
        viewModelScope.launch {
            val plId = repo.createPlaylist(name)
            repo.addVideoToPlaylist(plId, videoId)
            _statusBanner.value = "Playlist «$name» creada con el video."
        }
    }

    fun removeVideoFromPlaylist(playlistId: Long, videoId: Long) {
        viewModelScope.launch { repo.removeVideoFromPlaylist(playlistId, videoId) }
    }

    fun movePlaylistVideo(playlistId: Long, currentList: List<VideoEntity>, fromIndex: Int, toIndex: Int) {
        if (toIndex !in currentList.indices || fromIndex !in currentList.indices) return
        val mutable = currentList.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        viewModelScope.launch {
            repo.reorderPlaylistVideos(playlistId, mutable.map { it.id })
        }
    }

    fun addSmartCollection(name: String, ruleType: String, ruleValue: String) {
        viewModelScope.launch {
            repo.addSmartCollection(name, ruleType, ruleValue)
            _statusBanner.value = "Colección inteligente «$name» creada."
        }
    }

    fun deleteSmartCollection(col: SmartCollectionEntity) {
        viewModelScope.launch { repo.deleteSmartCollection(col) }
    }

    // ---- Preferences / Customization ----
    fun updatePreferences(transform: (LocalTubePreferences) -> LocalTubePreferences) {
        viewModelScope.launch { prefsRepo.update(transform) }
    }

    fun toggleHomeSectionVisibility(section: HomeSection) {
        updatePreferences { cur ->
            val next = cur.hiddenHomeSections.toMutableSet()
            if (section.key in next) next.remove(section.key) else next.add(section.key)
            cur.copy(hiddenHomeSections = next)
        }
    }

    fun moveHomeSection(fromIndex: Int, toIndex: Int) {
        updatePreferences { cur ->
            val list = cur.homeSectionOrder.toMutableList()
            if (fromIndex in list.indices && toIndex in list.indices) {
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
            }
            cur.copy(homeSectionOrder = list)
        }
    }

    fun moveTab(fromIndex: Int, toIndex: Int) {
        updatePreferences { cur ->
            val list = cur.tabOrder.toMutableList()
            if (fromIndex in list.indices && toIndex in list.indices) {
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
            }
            cur.copy(tabOrder = list)
        }
    }

    // ---- localAI ----
    fun switchAiMode(mode: String) {
        stopGeneration()
        _aiMode.value = mode
        _aiStreamState.value = AiStreamState.Idle
        updatePreferences { it.copy(lastAiMode = mode) }
    }

    fun startNewChat() {
        stopGeneration()
        _aiStreamState.value = AiStreamState.Idle
        val mode = _aiMode.value
        if (mode == "GEMINI") _activeGeminiSessionId.value = null else _activeOfflineSessionId.value = null
    }

    fun selectChatSession(session: ChatSessionEntity) {
        stopGeneration()
        _aiStreamState.value = AiStreamState.Idle
        if (session.mode == "GEMINI") _activeGeminiSessionId.value = session.id else _activeOfflineSessionId.value = session.id
    }

    fun deleteChatSession(session: ChatSessionEntity) {
        viewModelScope.launch {
            repo.deleteChatSession(session)
            if (session.mode == "GEMINI" && _activeGeminiSessionId.value == session.id) _activeGeminiSessionId.value = null
            if (session.mode == "OFFLINE" && _activeOfflineSessionId.value == session.id) _activeOfflineSessionId.value = null
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        if (_aiStreamState.value is AiStreamState.Loading || _aiStreamState.value is AiStreamState.Streaming) {
            _aiStreamState.value = AiStreamState.Idle
        }
    }

    fun sendAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        if (_aiMode.value == "OFFLINE") {
            sendOfflineCommand(clean)
        } else {
            sendGeminiMessage(clean)
        }
    }

    private fun sendGeminiMessage(prompt: String) {
        stopGeneration()
        generationJob = viewModelScope.launch {
            val selectedModel = preferences.value.geminiModelName
            val sid = _activeGeminiSessionId.value ?: repo.createChatSession(
                title = prompt.take(36),
                mode = "GEMINI",
                modelName = selectedModel
            ).also { _activeGeminiSessionId.value = it }

            val priorHistory = repo.getMessagesForSessionOnce(sid)
            repo.addChatMessage(sid, "user", prompt)

            _aiStreamState.value = AiStreamState.Loading
            try {
                val reply = container.geminiChatService.streamReply(
                    selectedModelName = selectedModel,
                    historyMessages = priorHistory,
                    userPrompt = prompt,
                    onChunk = { accumulated ->
                        _aiStreamState.value = AiStreamState.Streaming(accumulated)
                    }
                )
                if (reply.isNotBlank()) {
                    repo.addChatMessage(sid, "model", reply)
                    _aiStreamState.value = AiStreamState.Idle
                } else {
                    _aiStreamState.value = AiStreamState.Error("Gemini devolvió una respuesta vacía.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini streaming timed out", e)
                _aiStreamState.value = AiStreamState.Error("La respuesta tardó demasiado. Verifica tu conexión e inténtalo de nuevo.")
            } catch (e: CancellationException) {
                // User stopped generation or coroutine cancelled cooperatively
                _aiStreamState.value = AiStreamState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat error", e)
                _aiStreamState.value = AiStreamState.Error(
                    e.localizedMessage ?: "No se pudo conectar con Gemini API."
                )
            }
        }
    }

    private fun sendOfflineCommand(prompt: String) {
        viewModelScope.launch {
            val sid = _activeOfflineSessionId.value ?: repo.createChatSession(
                title = "Órdenes: ${prompt.take(26)}",
                mode = "OFFLINE",
                modelName = "local-bot"
            ).also { _activeOfflineSessionId.value = it }

            val prior = repo.getMessagesForSessionOnce(sid)
            val lastPendingMsg = prior.lastOrNull { it.pendingActionJson != null }
            repo.addChatMessage(sid, "user", prompt)

            val response = container.offlineCommandBot.handleCommand(prompt, lastPendingMsg?.pendingActionJson)
            if (lastPendingMsg != null && response.pendingActionJson == null) {
                repo.clearPendingAction(lastPendingMsg.id)
            }
            repo.addChatMessage(sid, "model", response.replyText, response.pendingActionJson)
        }
    }

    fun confirmOfflineAction(message: ChatMessageEntity) {
        val actionJson = message.pendingActionJson ?: return
        viewModelScope.launch {
            repo.clearPendingAction(message.id)
            val res = container.offlineCommandBot.executePendingAction(actionJson)
            repo.addChatMessage(message.sessionId, "model", res.replyText)
        }
    }

    fun cancelOfflineAction(message: ChatMessageEntity) {
        viewModelScope.launch {
            repo.clearPendingAction(message.id)
            repo.addChatMessage(message.sessionId, "model", "Acción cancelada. No se modificó tu biblioteca.")
        }
    }

    // ---- Backups ----
    fun createBackup(destUri: Uri, options: BackupOptions, mediaTreeUri: Uri?) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = backupMgr.createBackupToUri(destUri, options, mediaTreeUri)
            _isBusy.value = false
            _statusBanner.value = res.message
        }
    }

    fun restoreBackup(sourceUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = backupMgr.restoreBackupFromUri(sourceUri)
            _isBusy.value = false
            _statusBanner.value = res.message
        }
    }

    fun verifyBackup(record: BackupRecordEntity, onResult: (IntegrityCheckResult) -> Unit) {
        viewModelScope.launch {
            val res = backupMgr.verifyBackupIntegrity(record)
            onResult(res)
        }
    }

    fun deleteBackupRecord(record: BackupRecordEntity) {
        viewModelScope.launch { repo.deleteBackupRecord(record) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
