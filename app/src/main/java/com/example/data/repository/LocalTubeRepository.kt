package com.example.data.repository

import com.example.data.db.BackupRecordEntity
import com.example.data.db.BookmarkEntity
import com.example.data.db.ChatMessageEntity
import com.example.data.db.ChatSessionEntity
import com.example.data.db.LinkedFolderEntity
import com.example.data.db.LocalTubeDao
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistVideoCrossRef
import com.example.data.db.SmartCollectionEntity
import com.example.data.db.VideoEntity
import com.example.data.db.WatchEventEntity
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

data class PlaylistWithVideos(
    val playlist: PlaylistEntity,
    val videos: List<VideoEntity>
)

data class DuplicateGroup(
    val hash: String,
    val videos: List<VideoEntity>
)

data class LibraryStats(
    val totalVideos: Int,
    val totalPlaylists: Int,
    val playedVideos: Int,
    val totalWatchTimeMs: Long,
    val favoriteCount: Int,
    val totalSizeBytes: Long,
    val topCategories: List<Pair<String, Int>>,
    val weeklyMinutes: List<Pair<String, Int>> // Last 7 days: ("Lun", 24)
)

class LocalTubeRepository(private val dao: LocalTubeDao) {

    val videos: Flow<List<VideoEntity>> = dao.observeAllVideos()
    val linkedFolders: Flow<List<LinkedFolderEntity>> = dao.observeLinkedFolders()
    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val playlistRefs: Flow<List<PlaylistVideoCrossRef>> = dao.observeAllPlaylistRefs()
    val smartCollections: Flow<List<SmartCollectionEntity>> = dao.observeSmartCollections()
    val backups: Flow<List<BackupRecordEntity>> = dao.observeBackups()
    val watchEvents: Flow<List<WatchEventEntity>> = dao.observeWatchEvents()

    fun observeBookmarks(videoId: Long): Flow<List<BookmarkEntity>> = dao.observeBookmarksForVideo(videoId)
    fun observeChatSessions(mode: String): Flow<List<ChatSessionEntity>> = dao.observeChatSessionsByMode(mode)
    fun observeChatMessages(sessionId: Long): Flow<List<ChatMessageEntity>> = dao.observeMessagesForSession(sessionId)

    suspend fun getAllVideosOnce(): List<VideoEntity> = dao.getAllVideosOnce()
    suspend fun getVideoById(id: Long): VideoEntity? = dao.getVideoById(id)
    suspend fun getVideoByUri(uri: String): VideoEntity? = dao.getVideoByUri(uri)
    suspend fun insertVideo(video: VideoEntity): Long = dao.insertVideo(video)
    suspend fun updateVideo(video: VideoEntity) = dao.updateVideo(video)
    suspend fun deleteVideo(video: VideoEntity) = dao.deleteVideo(video)
    suspend fun deleteVideosByIds(ids: List<Long>) = dao.deleteVideosByIds(ids)

    suspend fun setFavorite(videoId: Long, favorite: Boolean) = dao.setFavorite(videoId, favorite)
    suspend fun setWatchLater(videoId: Long, watchLater: Boolean) = dao.setWatchLater(videoId, watchLater)
    suspend fun setCategory(videoId: Long, category: String) = dao.setCategory(videoId, category)

    suspend fun updatePlaybackProgress(videoId: Long, progressMs: Long, isCompleted: Boolean) {
        dao.updatePlaybackProgress(videoId, progressMs, System.currentTimeMillis(), isCompleted)
    }

    suspend fun recordPlayStart(videoId: Long) {
        dao.incrementPlayCount(videoId, System.currentTimeMillis())
    }

    suspend fun recordWatchDuration(videoId: Long, watchedMs: Long) {
        if (watchedMs >= 2000L) {
            dao.insertWatchEvent(WatchEventEntity(videoId = videoId, watchedMs = watchedMs))
        }
    }

    // Linked folders
    suspend fun insertLinkedFolder(folder: LinkedFolderEntity): Long = dao.insertLinkedFolder(folder)
    suspend fun updateLinkedFolderStats(id: Long, count: Int) = dao.updateLinkedFolderStats(id, count, System.currentTimeMillis())
    suspend fun deleteLinkedFolder(folder: LinkedFolderEntity) = dao.deleteLinkedFolder(folder)

    // Playlists
    suspend fun getPlaylistsOnce(): List<PlaylistEntity> = dao.getPlaylistsOnce()
    suspend fun getAllPlaylistRefsOnce(): List<PlaylistVideoCrossRef> = dao.getAllPlaylistRefsOnce()

    suspend fun createPlaylist(name: String, description: String = "", coverPath: String? = null): Long {
        val now = System.currentTimeMillis()
        return dao.insertPlaylist(
            PlaylistEntity(name = name.trim(), description = description.trim(), coverPath = coverPath, createdAtMs = now, updatedAtMs = now)
        )
    }

    suspend fun updatePlaylist(playlist: PlaylistEntity) {
        dao.updatePlaylist(playlist.copy(updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun deletePlaylist(playlist: PlaylistEntity) = dao.deletePlaylist(playlist)

    suspend fun addVideoToPlaylist(playlistId: Long, videoId: Long) {
        val existing = dao.getRefsForPlaylist(playlistId)
        if (existing.any { it.videoId == videoId }) return
        val nextPos = (existing.maxOfOrNull { it.position } ?: -1) + 1
        dao.insertPlaylistVideoRef(PlaylistVideoCrossRef(playlistId, videoId, nextPos))
    }

    suspend fun addVideosToPlaylist(playlistId: Long, videoIds: List<Long>) {
        val existing = dao.getRefsForPlaylist(playlistId)
        val existingIds = existing.map { it.videoId }.toMutableSet()
        var nextPos = (existing.maxOfOrNull { it.position } ?: -1) + 1
        videoIds.forEach { vid ->
            if (existingIds.add(vid)) {
                dao.insertPlaylistVideoRef(PlaylistVideoCrossRef(playlistId, vid, nextPos++))
            }
        }
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long) {
        dao.removeVideoFromPlaylist(playlistId, videoId)
    }

    suspend fun reorderPlaylistVideos(playlistId: Long, orderedVideoIds: List<Long>) {
        orderedVideoIds.forEachIndexed { index, videoId ->
            dao.updatePlaylistVideoPosition(playlistId, videoId, index)
        }
    }

    // Bookmarks
    suspend fun getAllBookmarksOnce(): List<BookmarkEntity> = dao.getAllBookmarksOnce()
    suspend fun addBookmark(videoId: Long, timestampMs: Long, label: String): Long =
        dao.insertBookmark(BookmarkEntity(videoId = videoId, timestampMs = timestampMs, label = label.trim()))
    suspend fun deleteBookmark(bookmark: BookmarkEntity) = dao.deleteBookmark(bookmark)

    // Smart Collections
    suspend fun getSmartCollectionsOnce(): List<SmartCollectionEntity> = dao.getSmartCollectionsOnce()
    suspend fun addSmartCollection(name: String, ruleType: String, ruleValue: String, iconKey: String = "auto_awesome"): Long =
        dao.insertSmartCollection(SmartCollectionEntity(name = name.trim(), ruleType = ruleType, ruleValue = ruleValue.trim(), iconKey = iconKey))
    suspend fun deleteSmartCollection(collection: SmartCollectionEntity) = dao.deleteSmartCollection(collection)

    // Chat
    suspend fun createChatSession(title: String, mode: String, modelName: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertChatSession(
            ChatSessionEntity(title = title, mode = mode, modelName = modelName, createdAtMs = now, updatedAtMs = now)
        )
    }

    suspend fun getMessagesForSessionOnce(sessionId: Long): List<ChatMessageEntity> = dao.getMessagesForSessionOnce(sessionId)

    suspend fun addChatMessage(
        sessionId: Long,
        role: String,
        text: String,
        pendingActionJson: String? = null
    ): Long {
        dao.touchChatSession(sessionId, System.currentTimeMillis())
        return dao.insertChatMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                text = text,
                timestampMs = System.currentTimeMillis(),
                pendingActionJson = pendingActionJson
            )
        )
    }

    suspend fun updateChatSessionMeta(id: Long, title: String) =
        dao.updateChatSessionMeta(id, title, System.currentTimeMillis())

    suspend fun clearPendingAction(messageId: Long) = dao.clearPendingAction(messageId)
    suspend fun deleteChatSession(session: ChatSessionEntity) = dao.deleteChatSession(session)

    // Backups
    suspend fun insertBackupRecord(record: BackupRecordEntity): Long = dao.insertBackup(record)
    suspend fun deleteBackupRecord(record: BackupRecordEntity) = dao.deleteBackup(record)

    companion object {
        val STANDARD_CATEGORIES = listOf(
            "Importados",
            "Tutoriales",
            "Música",
            "Gaming",
            "Documentales",
            "Cine y Series",
            "Personal",
            "Archivo"
        )

        fun evaluateSmartCollection(rule: SmartCollectionEntity, videos: List<VideoEntity>): List<VideoEntity> {
            val now = System.currentTimeMillis()
            return when (rule.ruleType) {
                "DURATION_GT_MIN" -> {
                    val min = rule.ruleValue.toLongOrNull() ?: 10L
                    videos.filter { it.durationMs > TimeUnit.MINUTES.toMillis(min) }
                }
                "DURATION_LT_MIN" -> {
                    val min = rule.ruleValue.toLongOrNull() ?: 3L
                    videos.filter { it.durationMs in 1L..TimeUnit.MINUTES.toMillis(min) }
                }
                "ADDED_LAST_DAYS" -> {
                    val days = rule.ruleValue.toLongOrNull() ?: 7L
                    val cutoff = now - TimeUnit.DAYS.toMillis(days)
                    videos.filter { it.addedAtMs >= cutoff }
                }
                "CATEGORY" -> {
                    videos.filter { it.category.equals(rule.ruleValue, ignoreCase = true) }
                }
                "UNWATCHED" -> {
                    videos.filter { it.playCount == 0 && it.progressMs < 3000L }
                }
                "FOLDER" -> {
                    videos.filter {
                        (it.folderUri ?: "").contains(rule.ruleValue, ignoreCase = true)
                    }
                }
                "TAG" -> {
                    videos.filter { v ->
                        v.tagsList.any { it.contains(rule.ruleValue, ignoreCase = true) } ||
                            v.title.contains(rule.ruleValue, ignoreCase = true)
                    }
                }
                else -> emptyList()
            }
        }

        /**
         * Purely local recommendation engine derived strictly from user library data.
         */
        fun computeLocalRecommendations(videos: List<VideoEntity>): List<VideoEntity> {
            if (videos.isEmpty()) return emptyList()
            val favCategories = videos.filter { it.isFavorite || it.playCount > 0 }
                .groupingBy { it.category }.eachCount()
            val favTags = videos.filter { it.isFavorite || it.playCount > 0 }
                .flatMap { it.tagsList.map { t -> t.lowercase() } }
                .groupingBy { it }.eachCount()

            return videos.sortedByDescending { video ->
                var score = 0
                if (video.isUnfinished) score += 40
                if (video.playCount == 0) score += 25 // Promote unwatched local gems
                if (video.isWatchLater) score += 20
                if (video.isFavorite) score += 10
                score += (favCategories[video.category] ?: 0) * 12
                score += video.tagsList.sumOf { (favTags[it.lowercase()] ?: 0) * 10 }
                // Freshness bonus (within 7 days)
                val ageDays = TimeUnit.MILLISECONDS.toDays((System.currentTimeMillis() - video.addedAtMs).coerceAtLeast(0L))
                if (ageDays <= 7) score += (14 - ageDays.toInt() * 2).coerceAtLeast(0)
                score
            }.take(12)
        }

        fun findDuplicates(videos: List<VideoEntity>): List<DuplicateGroup> {
            return videos
                .filter { it.hashSha256.isNotBlank() }
                .groupBy { it.hashSha256 }
                .filter { (_, list) -> list.size > 1 }
                .map { (hash, list) -> DuplicateGroup(hash, list.sortedBy { it.addedAtMs }) }
        }
    }
}
