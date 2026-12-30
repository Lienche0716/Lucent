package com.lienche.lucent.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class DownloadProgress(
    val fraction: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val statusText: String = "",
)

data class SavedMediaResult(
    val uri: Uri,
    val displayLocation: String,
    val savedCount: Int = 1,
)

/**
 * Streams watermark-free Douyin & Xiaohongshu videos and HD images directly into the
 * device's system Gallery (Movies/Lucent and Pictures/Lucent) via Android MediaStore.
 */
class MediaGalleryDownloader(
    private val context: Context,
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun saveVideoToGallery(
        media: DouyinMedia,
        selectedQuality: VideoQualityOption? = null,
        onProgress: (DownloadProgress) -> Unit,
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val urls = buildList {
            if (selectedQuality != null) {
                if (selectedQuality.url.isNotBlank()) add(selectedQuality.url)
                addAll(selectedQuality.backupUrls.filter { it.isNotBlank() })
            }
            if (media.videoUrl.isNotBlank()) add(media.videoUrl)
            addAll(media.backupVideoUrls.filter { it.isNotBlank() })
        }.distinct()

        if (urls.isEmpty()) {
            throw IllegalStateException("无可用的无水印视频下载地址")
        }

        val ua = media.userAgent.ifBlank { DouyinParser.randomMobileUserAgent() }
        val referer = media.platform.referer
        val qualitySuffix = selectedQuality?.id?.takeIf { it.isNotBlank() && it != "original" }?.let { "_$it" }.orEmpty()
        val qualityHint = selectedQuality?.label?.let { " ($it)" }.orEmpty()
        var lastError: Exception? = null

        for ((idx, candidateUrl) in urls.withIndex()) {
            coroutineContext.ensureActive()
            try {
                onProgress(
                    DownloadProgress(
                        fraction = 0f,
                        statusText = if (idx == 0) "正在连接无水印视频流$qualityHint..." else "切换备用线路 (${idx + 1}/${urls.size})...",
                    ),
                )
                return@withContext streamVideoUrlToGallery(
                    videoUrl = candidateUrl,
                    fileBaseName = "${media.safeFileName}$qualitySuffix",
                    userAgent = ua,
                    referer = referer,
                    onProgress = onProgress,
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("视频下载失败，请稍后重试")
    }

    private suspend fun streamVideoUrlToGallery(
        videoUrl: String,
        fileBaseName: String,
        userAgent: String,
        referer: String,
        onProgress: (DownloadProgress) -> Unit,
    ): SavedMediaResult {
        val req = Request.Builder()
            .url(videoUrl)
            .header("User-Agent", userAgent)
            .header("Referer", referer)
            .header("Accept", "*/*")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("下载请求失败 (HTTP ${resp.code})")
            }
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                throw IllegalStateException("该线路返回了非视频内容，正在尝试备用线路")
            }

            val body = resp.body ?: throw IllegalStateException("视频响应为空")
            val totalBytes = body.contentLength()
            val timestamp = System.currentTimeMillis() % 100_000
            val fileName = "${fileBaseName}_$timestamp.mp4"

            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveVideoApi29Plus(fileName, body.byteStream(), totalBytes, onProgress)
            } else {
                saveVideoLegacy(fileName, body.byteStream(), totalBytes, onProgress)
            }
        }
    }

    private suspend fun saveVideoApi29Plus(
        fileName: String,
        inputStream: InputStream,
        totalBytes: Long,
        onProgress: (DownloadProgress) -> Unit,
    ): SavedMediaResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Lucent")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("无法创建相册视频记录")

        try {
            val written = resolver.openOutputStream(uri)?.use { out ->
                copyWithProgress(inputStream, out, totalBytes, onProgress)
            } ?: throw IllegalStateException("无法写入相册文件")

            if (written < 4_096L) {
                throw IllegalStateException("下载内容异常过小 (${written}B)")
            }

            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            onProgress(
                DownloadProgress(
                    fraction = 1f,
                    bytesDownloaded = written,
                    totalBytes = if (totalBytes > 0) totalBytes else written,
                    statusText = "已保存到系统相册",
                ),
            )
            return SavedMediaResult(
                uri = uri,
                displayLocation = "相册 / Movies/Lucent/$fileName",
            )
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun saveVideoLegacy(
        fileName: String,
        inputStream: InputStream,
        totalBytes: Long,
        onProgress: (DownloadProgress) -> Unit,
    ): SavedMediaResult {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            "Lucent",
        )
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, fileName)
        try {
            val written = FileOutputStream(outFile).use { out ->
                copyWithProgress(inputStream, out, totalBytes, onProgress)
            }
            if (written < 4_096L) {
                throw IllegalStateException("下载内容异常过小 (${written}B)")
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(outFile.absolutePath),
                arrayOf("video/mp4"),
                null,
            )
            onProgress(
                DownloadProgress(
                    fraction = 1f,
                    bytesDownloaded = written,
                    totalBytes = if (totalBytes > 0) totalBytes else written,
                    statusText = "已保存到系统相册",
                ),
            )
            return SavedMediaResult(
                uri = Uri.fromFile(outFile),
                displayLocation = "相册 / Movies/Lucent/$fileName",
            )
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            throw e
        }
    }

    suspend fun saveImageToGallery(
        imageUrl: String,
        fileBaseName: String,
        userAgent: String = DouyinParser.randomMobileUserAgent(),
        referer: String = MediaPlatform.DOUYIN.referer,
        backupUrl: String? = null,
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val candidates = listOfNotNull(imageUrl.takeIf { it.isNotBlank() }, backupUrl?.takeIf { it.isNotBlank() }).distinct()
        var lastErr: Exception? = null
        for (url in candidates) {
            try {
                return@withContext downloadSingleImage(url, fileBaseName, userAgent, referer)
            } catch (e: Exception) {
                lastErr = e
            }
        }
        throw lastErr ?: IllegalStateException("图片保存失败")
    }

    private fun downloadSingleImage(
        imageUrl: String,
        fileBaseName: String,
        userAgent: String,
        referer: String,
    ): SavedMediaResult {
        val req = Request.Builder()
            .url(imageUrl)
            .header("User-Agent", userAgent)
            .header("Referer", referer)
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("图片下载失败 (HTTP ${resp.code})")
            val body = resp.body ?: throw IllegalStateException("图片内容为空")
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            val ext = when {
                contentType.contains("png") -> "png"
                contentType.contains("webp") -> "webp"
                else -> "jpg"
            }
            val mime = when (ext) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            val fileName = "${fileBaseName}_${System.currentTimeMillis() % 100_000}.$ext"
            val bytes = body.bytes()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lucent")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("无法创建相册图片记录")
                try {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: throw IllegalStateException("无法写入图片")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return SavedMediaResult(uri = uri, displayLocation = "相册 / Pictures/Lucent/$fileName")
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "Lucent",
                )
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                file.writeBytes(bytes)
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
                return SavedMediaResult(uri = Uri.fromFile(file), displayLocation = "相册 / Pictures/Lucent/$fileName")
            }
        }
    }

    suspend fun saveAllImagesToGallery(
        media: DouyinMedia,
        onProgress: (DownloadProgress) -> Unit,
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val urls = media.imageUrls
        if (urls.isEmpty()) throw IllegalStateException("没有可保存的无水印图片")
        val ua = media.userAgent.ifBlank { DouyinParser.randomMobileUserAgent() }
        val referer = media.platform.referer
        var lastUri: Uri = Uri.EMPTY

        urls.forEachIndexed { index, url ->
            coroutineContext.ensureActive()
            onProgress(
                DownloadProgress(
                    fraction = index.toFloat() / urls.size.toFloat(),
                    statusText = "正在保存第 ${index + 1} / ${urls.size} 张无水印原图...",
                ),
            )
            val backup = media.backupImageUrls.getOrNull(index)
            val saved = saveImageToGallery(
                imageUrl = url,
                fileBaseName = "${media.safeFileName}_${index + 1}",
                userAgent = ua,
                referer = referer,
                backupUrl = backup,
            )
            lastUri = saved.uri
        }

        onProgress(
            DownloadProgress(
                fraction = 1f,
                statusText = "全部 ${urls.size} 张无水印原图已存入相册",
            ),
        )
        SavedMediaResult(
            uri = lastUri,
            displayLocation = "相册 / Pictures/Lucent（共 ${urls.size} 张）",
            savedCount = urls.size,
        )
    }

    private suspend fun copyWithProgress(
        input: InputStream,
        output: java.io.OutputStream,
        totalBytes: Long,
        onProgress: (DownloadProgress) -> Unit,
    ): Long {
        val buffer = ByteArray(16 * 1024)
        var written = 0L
        var lastEmitTime = System.currentTimeMillis()
        var lastEmitBytes = 0L

        input.use { stream ->
            while (true) {
                coroutineContext.ensureActive()
                val read = stream.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
                written += read

                val now = System.currentTimeMillis()
                val elapsed = now - lastEmitTime
                if (elapsed >= 120L) {
                    val deltaBytes = written - lastEmitBytes
                    val speed = if (elapsed > 0) (deltaBytes * 1000L) / elapsed else 0L
                    val fraction = if (totalBytes > 0L) {
                        (written.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                    } else {
                        0f
                    }
                    val speedLabel = if (speed >= 1024 * 1024) {
                        String.format("%.1f MB/s", speed / (1024.0 * 1024.0))
                    } else {
                        "${speed / 1024} KB/s"
                    }
                    val sizeLabel = if (totalBytes > 0L) {
                        "${formatFileSize(written)} / ${formatFileSize(totalBytes)}"
                    } else {
                        formatFileSize(written)
                    }
                    onProgress(
                        DownloadProgress(
                            fraction = fraction,
                            bytesDownloaded = written,
                            totalBytes = totalBytes,
                            speedBytesPerSec = speed,
                            statusText = "$sizeLabel · $speedLabel",
                        ),
                    )
                    lastEmitTime = now
                    lastEmitBytes = written
                }
            }
            output.flush()
        }
        return written
    }
}
