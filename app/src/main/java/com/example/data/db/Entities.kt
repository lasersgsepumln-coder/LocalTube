package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["uri"], unique = true),
        Index(value = ["hashSha256"]),
        Index(value = ["category"])
    ]
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val uri: String,
    val originalFileName: String,
    val isInternalCopy: Boolean = false,
    val folderUri: String? = null,
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = "video/*",
    val hashSha256: String = "",
    val thumbnailPath: String? = null,
    val category: String = "Importados",
    val tagsCsv: String = "",
    val customDateMs: Long = System.currentTimeMillis(),
    val addedAtMs: Long = System.currentTimeMillis(),
    val lastPlayedAtMs: Long? = null,
    val progressMs: Long = 0L,
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
    val isWatchLater: Boolean = false,
    val isCompleted: Boolean = false
) {
    val tagsList: List<String>
        get() = tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "SD"

    val isUnfinished: Boolean
        get() = progressMs > 3000L && !isCompleted && (durationMs <= 0L || progressMs < (durationMs * 0.92).toLong())

    val progressFraction: Float
        get() = if (durationMs > 0L) (progressMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Entity(
    tableName = "linked_folders",
    indices = [Index(value = ["treeUri"], unique = true)]
)
data class LinkedFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val treeUri: String,
    val displayName: String,
    val addedAtMs: Long = System.currentTimeMillis(),
    val lastScannedAtMs: Long = System.currentTimeMillis(),
    val videoCount: Int = 0
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val coverPath: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_videos",
    primaryKeys = ["playlistId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["videoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("videoId")]
)
data class PlaylistVideoCrossRef(
    val playlistId: Long,
    val videoId: Long,
    val position: Int = 0
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["videoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("videoId")]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: Long,
    val timestampMs: Long,
    val label: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_collections")
data class SmartCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /**
     * Supported ruleType values:
     * - "DURATION_GT_MIN": ruleValue = minutes (e.g. "10")
     * - "DURATION_LT_MIN": ruleValue = minutes (e.g. "5")
     * - "ADDED_LAST_DAYS": ruleValue = days (e.g. "7")
     * - "CATEGORY": ruleValue = category name
     * - "UNWATCHED": ruleValue = ""
     * - "FOLDER": ruleValue = folderUri substring or displayName
     * - "TAG": ruleValue = tag text
     */
    val ruleType: String,
    val ruleValue: String = "",
    val iconKey: String = "auto_awesome",
    val isDefault: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: String, // "GEMINI" or "OFFLINE"
    val modelName: String = "gemini-4-hydrogen",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val role: String, // "user", "model", "system"
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val pendingActionJson: String? = null
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val destinationUri: String,
    val backupType: String, // "METADATA" or "FULL"
    val includesMedia: Boolean = false,
    val sizeBytes: Long = 0L,
    val sha256Checksum: String = "",
    val itemCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_events")
data class WatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: Long,
    val watchedMs: Long,
    val timestampMs: Long = System.currentTimeMillis()
)
