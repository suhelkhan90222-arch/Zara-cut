package com.example.core.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.core.model.MediaKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedMediaInfo(
    val uriString: String,
    val displayName: String,
    val mediaKind: MediaKind,
    val durationMs: Long,
    val width: Int,
    val height: Int
)

interface MediaMetadataReader {
    suspend fun inspectVisualMedia(uri: Uri): ExtractedMediaInfo
    suspend fun inspectAudioMedia(uri: Uri): ExtractedMediaInfo
    suspend fun getCachedThumbnail(uriString: String, timeUs: Long = 0L): Bitmap?
    suspend fun extractFreezeFrameToPrivateFile(uriString: String, timeMs: Long, clipTitle: String): ExtractedMediaInfo?
    suspend fun extractFrameToGallery(uriString: String, timeMs: Long, titlePrefix: String): Result<String>
}

@Singleton
class AndroidMediaMetadataReader @Inject constructor(
    @ApplicationContext private val context: Context
) : MediaMetadataReader {

    // Memory-bounded LRU cache for lightweight 160x90 video thumbnails (never caches full videos in RAM)
    private val thumbnailCache = object : LruCache<String, Bitmap>(48) {}

    override suspend fun inspectVisualMedia(uri: Uri): ExtractedMediaInfo = withContext(Dispatchers.IO) {
        takePersistablePermissionSafely(uri)
        val mimeType = context.contentResolver.getType(uri).orEmpty()
        val displayName = resolveDisplayName(uri)
        val isVideo = mimeType.startsWith("video/")

        if (!isVideo) {
            return@withContext ExtractedMediaInfo(
                uriString = uri.toString(),
                displayName = displayName,
                mediaKind = MediaKind.IMAGE,
                durationMs = 4_000L, // Default 4s duration for imported still images
                width = 1080,
                height = 1920
            )
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 5_000L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1080
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1920
            ExtractedMediaInfo(
                uriString = uri.toString(),
                displayName = displayName,
                mediaKind = MediaKind.VIDEO,
                durationMs = durationMs,
                width = width,
                height = height
            )
        } catch (_: Exception) {
            ExtractedMediaInfo(
                uriString = uri.toString(),
                displayName = displayName,
                mediaKind = MediaKind.VIDEO,
                durationMs = 5_000L,
                width = 1080,
                height = 1920
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    override suspend fun inspectAudioMedia(uri: Uri): ExtractedMediaInfo = withContext(Dispatchers.IO) {
        takePersistablePermissionSafely(uri)
        val displayName = resolveDisplayName(uri)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 10_000L
            ExtractedMediaInfo(
                uriString = uri.toString(),
                displayName = displayName,
                mediaKind = MediaKind.AUDIO,
                durationMs = durationMs,
                width = 0,
                height = 0
            )
        } catch (_: Exception) {
            ExtractedMediaInfo(
                uriString = uri.toString(),
                displayName = displayName,
                mediaKind = MediaKind.AUDIO,
                durationMs = 10_000L,
                width = 0,
                height = 0
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    override suspend fun getCachedThumbnail(uriString: String, timeUs: Long): Bitmap? =
        withContext(Dispatchers.IO) {
            val cacheKey = "${uriString}_$timeUs"
            thumbnailCache.get(cacheKey)?.let { return@withContext it }

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(uriString))
                val bitmap = retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    160,
                    90
                )
                if (bitmap != null) {
                    thumbnailCache.put(cacheKey, bitmap)
                }
                bitmap
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    override suspend fun extractFreezeFrameToPrivateFile(
        uriString: String,
        timeMs: Long,
        clipTitle: String
    ): ExtractedMediaInfo? = withContext(Dispatchers.IO) {
        val bitmap = decodeFullFrame(uriString, timeMs) ?: return@withContext null
        val freezeDir = File(context.filesDir, "freeze_frames").apply { mkdirs() }
        val file = File(freezeDir, "freeze_${UUID.randomUUID().toString().take(8)}.png")
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            ExtractedMediaInfo(
                uriString = Uri.fromFile(file).toString(),
                displayName = "${clipTitle.substringBeforeLast('.')} Freeze",
                mediaKind = MediaKind.IMAGE,
                durationMs = 2_000L,
                width = bitmap.width,
                height = bitmap.height
            )
        } catch (_: Exception) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    override suspend fun extractFrameToGallery(
        uriString: String,
        timeMs: Long,
        titlePrefix: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeFullFrame(uriString, timeMs)
                ?: throw IllegalStateException("Could not decode a video frame at the current position.")
            try {
                val cleanPrefix = titlePrefix.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "ZaraCut" }
                val fileName = "${cleanPrefix}_frame_${System.currentTimeMillis()}.jpg"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZaraCut AI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create gallery image entry.")
                resolver.openOutputStream(itemUri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                        throw IllegalStateException("Failed to encode frame JPEG.")
                    }
                } ?: throw IllegalStateException("Unable to open gallery output stream.")

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                "Pictures/ZaraCut AI/$fileName"
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun decodeFullFrame(uriString: String, timeMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriString))
            val timeUs = (timeMs * 1000L).coerceAtLeast(0L)
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun takePersistablePermissionSafely(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Media Clip" } ?: "Media Clip"
    }
}
