package com.lienche.lucent.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lienche.lucent.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * GitHub Releases powered in-app auto-updater.
 *
 * Checks `https://api.github.com/repos/{owner}/{repo}/releases/latest`, compares semantic versions,
 * renders changelog / release notes, downloads the APK with progress (supporting optional proxy mirror
 * for Mainland China networks), and launches Android's package installer via FileProvider.
 */
class GitHubUpdateManager(
    private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun checkForUpdate(
        owner: String,
        repo: String,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.isEmpty() || cleanRepo.isEmpty()) {
            return@withContext UpdateCheckResult.Error("GitHub 仓库配置为空")
        }

        val apiUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest"
        val req = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Lucent-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        try {
            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@withContext UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        latestTag = null,
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("检查更新失败 (HTTP ${resp.code})")
                }
                val body = resp.body?.string() ?: return@withContext UpdateCheckResult.Error("更新接口响应为空")
                val release = parseReleaseJson(body)
                    ?: return@withContext UpdateCheckResult.Error("无法解析版本发布信息")

                val cmp = compareSemanticVersions(release.versionName, currentVersion)
                if (cmp > 0) {
                    UpdateCheckResult.UpdateAvailable(release)
                } else {
                    UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        latestTag = release.tagName,
                    )
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("网络请求失败：${e.message ?: "请检查网络连接"}")
        }
    }

    internal fun parseReleaseJson(rawJson: String): GitHubReleaseInfo? {
        val obj = json.parseToJsonElement(rawJson).jsonObject
        val tag = obj.str("tag_name").ifBlank { return null }
        val normalizedVer = normalizeVersion(tag)
        val title = obj.str("name").ifBlank { tag }
        val changelog = obj.str("body").trim().ifBlank { "包含体验优化与问题修复。" }
        val publishedAt = obj.str("published_at").take(10)
        val htmlUrl = obj.str("html_url")

        val assets = (obj["assets"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val apkAssets = assets.filter { it.str("name").endsWith(".apk", ignoreCase = true) }
        val preferredApk = apkAssets.firstOrNull {
            val n = it.str("name").lowercase()
            n.contains("release") || n.contains("universal") || n.contains("arm64")
        } ?: apkAssets.firstOrNull()

        return GitHubReleaseInfo(
            tagName = tag,
            versionName = normalizedVer,
            releaseTitle = title,
            changelog = changelog,
            apkDownloadUrl = preferredApk?.str("browser_download_url").orEmpty(),
            apkFileName = preferredApk?.str("name").orEmpty().ifBlank { "Lucent-$tag.apk" },
            apkSizeBytes = preferredApk?.longVal("size") ?: 0L,
            publishedAt = publishedAt,
            htmlUrl = htmlUrl,
        )
    }

    suspend fun downloadApk(
        release: GitHubReleaseInfo,
        useMirror: Boolean,
        mirrorPrefix: String,
        onProgress: (DownloadProgress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (release.apkDownloadUrl.isBlank()) {
            throw IllegalStateException("该版本未附带 APK 安装包，请前往 GitHub Release 页面查看")
        }

        val effectiveUrl = if (useMirror && mirrorPrefix.isNotBlank()) {
            val cleanPrefix = if (mirrorPrefix.endsWith("/")) mirrorPrefix else "$mirrorPrefix/"
            "$cleanPrefix${release.apkDownloadUrl}"
        } else {
            release.apkDownloadUrl
        }

        val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.cacheDir, "updates").also { it.mkdirs() }
        if (!targetDir.exists()) targetDir.mkdirs()

        // Clean older downloaded APKs
        targetDir.listFiles()?.filter { it.name.endsWith(".apk") }?.forEach { it.delete() }
        val outFile = File(targetDir, release.apkFileName)

        val req = Request.Builder()
            .url(effectiveUrl)
            .header("User-Agent", "Lucent-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("APK 下载失败 (HTTP ${resp.code})")
            }
            val body = resp.body ?: throw IllegalStateException("APK 数据为空")
            val totalBytes = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes

            val buffer = ByteArray(16 * 1024)
            var written = 0L
            var lastEmitTime = System.currentTimeMillis()
            var lastEmitBytes = 0L

            try {
                FileOutputStream(outFile).use { out ->
                    body.byteStream().use { input ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            written += read

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastEmitTime
                            if (elapsed >= 120L) {
                                val speed = if (elapsed > 0) ((written - lastEmitBytes) * 1000L) / elapsed else 0L
                                val frac = if (totalBytes > 0) {
                                    (written.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                                } else 0f
                                val speedText = if (speed >= 1024 * 1024) {
                                    String.format("%.1f MB/s", speed / (1024.0 * 1024.0))
                                } else {
                                    "${speed / 1024} KB/s"
                                }
                                onProgress(
                                    DownloadProgress(
                                        fraction = frac,
                                        bytesDownloaded = written,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speed,
                                        statusText = "${formatFileSize(written)} / ${formatFileSize(totalBytes)} · $speedText",
                                    ),
                                )
                                lastEmitTime = now
                                lastEmitBytes = written
                            }
                        }
                        out.flush()
                    }
                }
            } catch (e: Exception) {
                runCatching { outFile.delete() }
                throw e
            }

            onProgress(
                DownloadProgress(
                    fraction = 1f,
                    bytesDownloaded = written,
                    totalBytes = totalBytes,
                    statusText = "安装包准备就绪",
                ),
            )
            outFile
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallPermissionIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchApkInstaller(apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.longVal(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    companion object {
        fun normalizeVersion(version: String): String {
            return version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
        }

        /**
         * Returns > 0 if [remote] is newer than [local], 0 if equal, < 0 if older.
         */
        fun compareSemanticVersions(remote: String, local: String): Int {
            val rParts = normalizeVersion(remote).split('.').map { it.toIntOrNull() ?: 0 }
            val lParts = normalizeVersion(local).split('.').map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(rParts.size, lParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val l = lParts.getOrElse(i) { 0 }
                if (r != l) return r.compareTo(l)
            }
            return 0
        }
    }
}
