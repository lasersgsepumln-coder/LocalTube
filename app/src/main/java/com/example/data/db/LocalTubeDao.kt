package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalTubeDao {

    // Videos
    @Query("SELECT * FROM videos ORDER BY addedAtMs DESC")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos ORDER BY addedAtMs DESC")
    suspend fun getAllVideosOnce(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getVideoById(id: Long): VideoEntity?

    @Query("SELECT * FROM videos WHERE uri = :uri LIMIT 1")
    suspend fun getVideoByUri(uri: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideo(video: VideoEntity): Long

    @Update
    suspend fun updateVideo(video: VideoEntity)

    @Delete
    suspend fun deleteVideo(video: VideoEntity)

    @Query("DELETE FROM videos WHERE id IN (:ids)")
    suspend fun deleteVideosByIds(ids: List<Long>)

    @Query("UPDATE videos SET progressMs = :progressMs, lastPlayedAtMs = :lastPlayedAtMs, isCompleted = :isCompleted WHERE id = :videoId")
    suspend fun updatePlaybackProgress(videoId: Long, progressMs: Long, lastPlayedAtMs: Long, isCompleted: Boolean)

    @Query("UPDATE videos SET playCount = playCount + 1, lastPlayedAtMs = :timestamp WHERE id = :videoId")
    suspend fun incrementPlayCount(videoId: Long, timestamp: Long)

    @Query("UPDATE videos SET isFavorite = :favorite WHERE id = :videoId")
    suspend fun setFavorite(videoId: Long, favorite: Boolean)

    @Query("UPDATE videos SET isWatchLater = :watchLater WHERE id = :videoId")
    suspend fun setWatchLater(videoId: Long, watchLater: Boolean)

    @Query("UPDATE videos SET category = :category WHERE id = :videoId")
    suspend fun setCategory(videoId: Long, category: String)

    // Linked folders
    @Query("SELECT * FROM linked_folders ORDER BY addedAtMs DESC")
    fun observeLinkedFolders(): Flow<List<LinkedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinkedFolder(folder: LinkedFolderEntity): Long

    @Query("UPDATE linked_folders SET videoCount = :count, lastScannedAtMs = :scannedAt WHERE id = :id")
    suspend fun updateLinkedFolderStats(id: Long, count: Int, scannedAt: Long)

    @Delete
    suspend fun deleteLinkedFolder(folder: LinkedFolderEntity)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC")
    suspend fun getPlaylistsOnce(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Delete
    suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Query("SELECT * FROM playlist_videos ORDER BY playlistId, position ASC")
    fun observeAllPlaylistRefs(): Flow<List<PlaylistVideoCrossRef>>

    @Query("SELECT * FROM playlist_videos ORDER BY playlistId, position ASC")
    suspend fun getAllPlaylistRefsOnce(): List<PlaylistVideoCrossRef>

    @Query("SELECT * FROM playlist_videos WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getRefsForPlaylist(playlistId: Long): List<PlaylistVideoCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistVideoRef(ref: PlaylistVideoCrossRef)

    @Query("DELETE FROM playlist_videos WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long)

    @Query("DELETE FROM playlist_videos WHERE playlistId = :playlistId")
    suspend fun clearPlaylistVideos(playlistId: Long)

    @Query("UPDATE playlist_videos SET position = :position WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun updatePlaylistVideoPosition(playlistId: Long, videoId: Long, position: Int)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE videoId = :videoId ORDER BY timestampMs ASC")
    fun observeBookmarksForVideo(videoId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAtMs DESC")
    suspend fun getAllBookmarksOnce(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    // Smart Collections
    @Query("SELECT * FROM smart_collections ORDER BY isDefault DESC, createdAtMs ASC")
    fun observeSmartCollections(): Flow<List<SmartCollectionEntity>>

    @Query("SELECT * FROM smart_collections")
    suspend fun getSmartCollectionsOnce(): List<SmartCollectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmartCollection(collection: SmartCollectionEntity): Long

    @Delete
    suspend fun deleteSmartCollection(collection: SmartCollectionEntity)

    // Chat Sessions & Messages
    @Query("SELECT * FROM chat_sessions WHERE mode = :mode ORDER BY updatedAtMs DESC")
    fun observeChatSessionsByMode(mode: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestampMs ASC, id ASC")
    fun observeMessagesForSession(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestampMs ASC, id ASC")
    suspend fun getMessagesForSessionOnce(sessionId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatSession(session: ChatSessionEntity): Long

    @Query("UPDATE chat_sessions SET title = :title, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun updateChatSessionMeta(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE chat_sessions SET updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun touchChatSession(id: Long, updatedAt: Long)

    @Delete
    suspend fun deleteChatSession(session: ChatSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET pendingActionJson = NULL WHERE id = :messageId")
    suspend fun clearPendingAction(messageId: Long)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun clearSessionMessages(sessionId: Long)

    // Backups
    @Query("SELECT * FROM backup_records ORDER BY createdAtMs DESC")
    fun observeBackups(): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(record: BackupRecordEntity): Long

    @Delete
    suspend fun deleteBackup(record: BackupRecordEntity)

    // Watch events (real local stats)
    @Query("SELECT * FROM watch_events ORDER BY timestampMs DESC")
    fun observeWatchEvents(): Flow<List<WatchEventEntity>>

    @Insert
    suspend fun insertWatchEvent(event: WatchEventEntity)
}
