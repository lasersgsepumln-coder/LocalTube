package com.example.library

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.example.data.db.LinkedFolderEntity
import com.example.data.db.VideoEntity
import com.example.data.repository.LocalTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

private const val TAG = "MediaLibraryManager"

data class ImportResult(
    val addedCount: Int,
    val skippedCount: Int,
    val duplicateCount: Int,
    val errors: List<String>
)

class MediaLibraryManager(
    private val context: Context,
    private val repository: LocalTubeRepository
) {
    private val thumbnailsDir: File by lazy {
        File(context.filesDir, "thumbnails").apply { mkdirs() }
    }
    private val internalVideosDir: File by lazy {
        File(context.filesDir, "videos").apply { mkdirs() }
    }

    suspend fun importVideoUris(
        uris: List<Uri>,
        copyToInternal: Boolean,
        defaultCategory: String = "Importados"
    ): ImportResult = withContext(Dispatchers.IO) {
        var added = 0
        var skipped = 0
        var duplicates = 0
        val errors = mutableListOf<String>()

        val existingHashes = repository.getAllVideosOnce().mapNotNull { it.hashSha256.takeIf(String::isNotBlank) }.toMutableSet()

        for (uri in uris) {
            try {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                    // Some temporary providers do not support persistable grants; copy mode handles this cleanly.
                }

                val targetUri: Uri
                val isInternal: Boolean
                if (copyToInternal) {
                    val copiedFile = copyUriToInternal(uri)
                    if (copiedFile == null) {
                        errors.add("No se pudo copiar un archivo seleccionado.")
                        continue
                    }
                    targetUri = Uri.fromFile(copiedFile)
                    isInternal = true
                } else {
                    targetUri = uri
                    isInternal = false
                }

                if (repository.getVideoByUri(targetUri.toString()) != null) {
                    skipped++
                    continue
                }

                val displayName = queryDisplayName(uri) ?: "Video local"
                val sizeBytes = if (isInternal) File(targetUri.path ?: "").length() else queryFileSize(uri)
                val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
                val hash = computeFastSha256(targetUri, sizeBytes)
                if (hash.isNotBlank() && hash in existingHashes) {
                    duplicates++
                }
                if (hash.isNotBlank()) existingHashes.add(hash)

                val meta = extractMetadataAndThumbnail(targetUri, displayName)
                val cleanTitle = displayName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                    .ifBlank { displayName }

                val entity = VideoEntity(
                    title = cleanTitle,
                    description = "",
                    uri = targetUri.toString(),
                    originalFileName = displayName,
                    isInternalCopy = isInternal,
                    folderUri = null,
                    fileSizeBytes = sizeBytes,
                    durationMs = meta.durationMs,
                    width = meta.width,
                    height = meta.height,
                    mimeType = mimeType,
                    hashSha256 = hash,
                    thumbnailPath = meta.thumbnailPath,
                    category = defaultCategory,
                    customDateMs = System.currentTimeMillis(),
                    addedAtMs = System.currentTimeMillis()
                )
                repository.insertVideo(entity)
                added++
            } catch (e: Exception) {
                Log.e(TAG, "Error importing uri $uri", e)
                errors.add(e.localizedMessage ?: "Error al importar video")
            }
        }
        ImportResult(added, skipped, duplicates, errors)
    }

    suspend fun linkAndScanFolder(treeUri: Uri): ImportResult = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Folder permission was not persistable", e)
        }

        val docTree = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ImportResult(0, 0, 0, listOf("No se pudo abrir la carpeta."))

        val folderName = docTree.name ?: "Carpeta local"
        val folderId = repository.insertLinkedFolder(
            LinkedFolderEntity(treeUri = treeUri.toString(), displayName = folderName)
        )

        val result = scanDocumentFolder(docTree, treeUri.toString())
        repository.updateLinkedFolderStats(folderId, result.addedCount + result.skippedCount)
        result
    }

    suspend fun rescanFolder(folder: LinkedFolderEntity): ImportResult = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folder.treeUri)
        val docTree = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ImportResult(0, 0, 0, listOf("Carpeta no disponible: ${folder.displayName}"))
        val result = scanDocumentFolder(docTree, folder.treeUri)
        repository.updateLinkedFolderStats(folder.id, result.addedCount + result.skippedCount)
        result
    }

    private suspend fun scanDocumentFolder(docTree: DocumentFile, treeUriStr: String): ImportResult {
        var added = 0
        var skipped = 0
        var duplicates = 0
        val errors = mutableListOf<String>()
        val existingHashes = repository.getAllVideosOnce().mapNotNull { it.hashSha256.takeIf(String::isNotBlank) }.toMutableSet()

        val videoFiles = mutableListOf<DocumentFile>()
        collectVideoFiles(docTree, videoFiles, depth = 0, maxDepth = 3)

        for (file in videoFiles) {
            try {
                val fileUri = file.uri
                if (repository.getVideoByUri(fileUri.toString()) != null) {
                    skipped++
                    continue
                }
                val displayName = file.name ?: "Video"
                val sizeBytes = file.length()
                val mimeType = file.type ?: "video/*"
                val hash = computeFastSha256(fileUri, sizeBytes)
                if (hash.isNotBlank() && hash in existingHashes) duplicates++
                if (hash.isNotBlank()) existingHashes.add(hash)

                val meta = extractMetadataAndThumbnail(fileUri, displayName)
                val cleanTitle = displayName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                    .ifBlank { displayName }

                repository.insertVideo(
                    VideoEntity(
                        title = cleanTitle,
                        uri = fileUri.toString(),
                        originalFileName = displayName,
                        isInternalCopy = false,
                        folderUri = treeUriStr,
                        fileSizeBytes = sizeBytes,
                        durationMs = meta.durationMs,
                        width = meta.width,
                        height = meta.height,
                        mimeType = mimeType,
                        hashSha256 = hash,
                        thumbnailPath = meta.thumbnailPath,
                        category = "Importados",
                        customDateMs = file.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis(),
                        addedAtMs = System.currentTimeMillis()
                    )
                )
                added++
            } catch (e: Exception) {
                Log.e(TAG, "Error scanning file ${file.name}", e)
                errors.add("Error con ${file.name}: ${e.localizedMessage}")
            }
        }
        return ImportResult(added, skipped, duplicates, errors)
    }

    private fun collectVideoFiles(dir: DocumentFile, out: MutableList<DocumentFile>, depth: Int, maxDepth: Int) {
        if (depth > maxDepth) return
        val children = dir.listFiles()
        for (child in children) {
            if (child.isDirectory) {
                collectVideoFiles(child, out, depth + 1, maxDepth)
            } else if (child.isFile) {
                val mime = child.type.orEmpty().lowercase()
                val ext = child.name.orEmpty().substringAfterLast('.', "").lowercase()
                if (mime.startsWith("video/") || ext in VIDEO_EXTENSIONS) {
                    out.add(child)
                }
            }
        }
    }

    suspend fun saveCustomThumbnail(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val outFile = File(thumbnailsDir, "thumb_custom_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            outFile.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save custom thumbnail", e)
            null
        }
    }

    suspend fun removeInternalFileIfOwned(video: VideoEntity) = withContext(Dispatchers.IO) {
        if (video.isInternalCopy) {
            runCatching {
                val path = Uri.parse(video.uri).path
                if (path != null) {
                    val f = File(path)
                    if (f.exists() && f.canonicalPath.startsWith(internalVideosDir.canonicalPath)) {
                        f.delete()
                    }
                }
            }
        }
        video.thumbnailPath?.let { path ->
            runCatching {
                val tf = File(path)
                if (tf.exists() && tf.canonicalPath.startsWith(thumbnailsDir.canonicalPath)) {
                    tf.delete()
                }
            }
        }
    }

    private fun copyUriToInternal(uri: Uri): File? {
        val rawName = queryDisplayName(uri) ?: "video_${System.currentTimeMillis()}.mp4"
        val ext = rawName.substringAfterLast('.', "mp4").lowercase().take(5)
        val outFile = File(internalVideosDir, "vid_${UUID.randomUUID()}.$ext")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return null
            outFile
        } catch (e: Exception) {
            Log.e(TAG, "Copy to internal failed", e)
            outFile.delete()
            null
        }
    }

    private data class ExtractedMeta(
        val durationMs: Long = 0L,
        val width: Int = 0,
        val height: Int = 0,
        val thumbnailPath: String? = null
    )

    private fun extractMetadataAndThumbnail(uri: Uri, seedName: String): ExtractedMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0

            val frameTimeUs = if (duration > 4000L) (duration * 200L) else 0L
            val frame = retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime

            val thumbPath = frame?.let { bmp ->
                val outFile = File(thumbnailsDir, "thumb_${seedName.hashCode()}_${System.nanoTime()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    val scaled = if (bmp.width > 640) {
                        val ratio = 640f / bmp.width
                        Bitmap.createScaledBitmap(bmp, 640, (bmp.height * ratio).toInt().coerceAtLeast(1), true)
                    } else {
                        bmp
                    }
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                    if (scaled !== bmp) scaled.recycle()
                }
                bmp.recycle()
                outFile.absolutePath
            }
            ExtractedMeta(duration, width, height, thumbPath)
        } catch (e: Exception) {
            Log.w(TAG, "Metadata extraction failed for $uri", e)
            ExtractedMeta()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun computeFastSha256(uri: Uri, fileSize: Long): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(fileSize.toString().toByteArray())
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(128 * 1024)
                val read = input.read(buffer)
                if (read > 0) digest.update(buffer, 0, read)
            }
            digest.digest().joinToString("") { "%02x".format(it) }.take(24)
        } catch (e: Exception) {
            Log.w(TAG, "Fast SHA-256 failed", e)
            ""
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    companion object {
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts")
    }
}
