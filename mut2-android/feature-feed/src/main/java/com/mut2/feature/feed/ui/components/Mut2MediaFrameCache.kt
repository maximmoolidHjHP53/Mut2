package com.mut2.feature.feed.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Instagram-style two-tier (RAM LRU + Disk) video first-frame cache.
 * Extracts lightweight 720px frames off the main thread so paused or loading videos
 * never show blank dark boxes.
 */
object Mut2MediaFrameCache {
    private val memCache = object : LruCache<String, ImageBitmap>(64) {}

    private fun hashKey(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
    }

    fun getMemory(url: String): ImageBitmap? = memCache.get(url)

    suspend fun getOrExtractVideoFrame(context: Context, videoUrl: String): ImageBitmap? {
        memCache.get(videoUrl)?.let { return it }

        return withContext(Dispatchers.IO) {
            val key = hashKey(videoUrl)
            val dir = File(context.cacheDir, "video_thumbs").apply { mkdirs() }
            val diskFile = File(dir, "$key.jpg")

            // 1. Check disk cache first (0 network cost)
            if (diskFile.exists() && diskFile.length() > 0L) {
                val bmp = BitmapFactory.decodeFile(diskFile.absolutePath)
                if (bmp != null) {
                    return@withContext bmp.asImageBitmap().also { memCache.put(videoUrl, it) }
                }
            }

            // 2. Extract first frame via MediaMetadataRetriever & scale to Instagram feed width (720px)
            val retriever = MediaMetadataRetriever()
            try {
                if (videoUrl.startsWith("http://") || videoUrl.startsWith("https://")) {
                    retriever.setDataSource(videoUrl, HashMap())
                } else {
                    retriever.setDataSource(videoUrl)
                }
                val raw = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                    ?: return@withContext null

                val targetW = 720
                val scaled = if (raw.width > targetW) {
                    val targetH = ((raw.height.toFloat() / raw.width.toFloat()) * targetW).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(raw, targetW, targetH, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else {
                    raw
                }

                runCatching {
                    FileOutputStream(diskFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                }
                scaled.asImageBitmap().also { memCache.put(videoUrl, it) }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
