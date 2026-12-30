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
    data class UpToDate(val currentVersion: String, val latestTag: String?, val channel: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Multi-route resilient GitHub Releases in-app auto-updater.
 *
 * Automatically fails over across 5 live-verified channels so update detection works reliably
 * both globally and directly from Mainland China mobile networks without VPN:
 * 1. GitHub Releases API (`api.github.com/repos/{owner}/{repo}/releases/latest`)
 * 2. Cloudflare-backed jsDelivr CDN manifest (`testingcf.jsdelivr.net/gh/{owner}/{repo}@main/update.json`)
 * 3. `gh-proxy.com` raw manifest (`gh-proxy.com/https://raw.githubusercontent.com/{owner}/{repo}/main/update.json`)
 * 4. jsDelivr primary CDN (`cdn.jsdelivr.net/gh/{owner}/{repo}@main/update.json`)
 * 5. `ghproxy.net` raw manifest (`ghproxy.net/https://raw.githubusercontent.com/{owner}/{repo}/main/update.json`)
 * 6. `gh-proxy.com` GitHub Releases Atom feed (`releases.atom`) as zero-config fallback
 */
class GitHubUpdateManager(
    private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val checkClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun checkForUpdate(
        owner: String,
        repo: String,
        currentVersion: String = BuildConfig.VERSION_NAME,
        preferMirror: Boolean = true,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.isEmpty() || cleanRepo.isEmpty()) {
            return@withContext UpdateCheckResult.Error("GitHub 仓库配置为空")
        }

        val channels: List<Pair<String, () -> GitHubReleaseInfo?>> = buildList {
            val apiChannel = "GitHub API" to {
                fetchGitHubApiRelease(cleanOwner, cleanRepo)
            }
            val cfJsDelivr = "jsDelivr 极速节点" to {
                fetchManifestRelease(
                    "https://testingcf.jsdelivr.net/gh/$cleanOwner/$cleanRepo@main/update.json",
                    "jsDelivr 极速节点",
                )
            }
            val ghProxyRaw = "gh-proxy 节点" to {
                fetchManifestRelease(
                    "https://gh-proxy.com/https://raw.githubusercontent.com/$cleanOwner/$cleanRepo/main/update.json",
                    "gh-proxy 节点",
                )
            }
            val ghProxyAtom = "GitHub Atom 镜像" to {
                fetchAtomRelease(
                    "https://gh-proxy.com/https://github.com/$cleanOwner/$cleanRepo/releases.atom",
                    cleanOwner,
                    cleanRepo,
                    "GitHub Atom 镜像",
                )
            }
            val jsDelivrMain = "jsDelivr 主节点" to {
                fetchManifestRelease(
                    "https://cdn.jsdelivr.net/gh/$cleanOwner/$cleanRepo@main/update.json",
                    "jsDelivr 主节点",
                )
            }
            val ghProxyNet = "ghproxy.net 节点" to {
                fetchManifestRelease(
                    "https://ghproxy.net/https://raw.githubusercontent.com/$cleanOwner/$cleanRepo/main/update.json",
                    "ghproxy.net 节点",
                )
            }

            if (preferMirror) {
                add(apiChannel)
                add(cfJsDelivr)
                add(ghProxyRaw)
                add(ghProxyAtom)
                add(jsDelivrMain)
                add(ghProxyNet)
            } else {
                add(apiChannel)
                add(jsDelivrMain)
                add(cfJsDelivr)
                add(ghProxyRaw)
                add(ghProxyAtom)
            }
        }

        val errors = mutableListOf<String>()
        var latestRelease: GitHubReleaseInfo? = null

        for ((channelName, fetcher) in channels) {
            try {
                val info = fetcher()
                if (info != null) {
                    latestRelease = info
                    break
                }
            } catch (e: Exception) {
                errors += "$channelName(${e.message?.take(30) ?: e.javaClass.simpleName})"
            }
        }

        val release = latestRelease ?: return@withContext UpdateCheckResult.Error(
            "所有更新线路均暂不可达，请检查网络后重试（${errors.take(2).joinToString(" / ")}）",
        )

        val cmp = compareSemanticVersions(release.versionName, currentVersion)
        if (cmp > 0) {
            UpdateCheckResult.UpdateAvailable(release)
        } else {
            UpdateCheckResult.UpToDate(
                currentVersion = currentVersion,
                latestTag = release.tagName,
                channel = release.sourceChannel,
            )
        }
    }

    private fun fetchGitHubApiRelease(owner: String, repo: String): GitHubReleaseInfo? {
        val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Lucent-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        checkClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val body = resp.body?.string() ?: return null
            return parseReleaseJson(body, sourceChannel = "GitHub API")
        }
    }

    private fun fetchManifestRelease(url: String, channelName: String): GitHubReleaseInfo? {
        val cacheBuster = if (url.contains('?')) "&t=${System.currentTimeMillis() / 60_000}" else "?t=${System.currentTimeMillis() / 60_000}"
        val req = Request.Builder()
            .url(url + cacheBuster)
            .header("User-Agent", "Lucent-Android/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json,text/plain,*/*")
            .get()
            .build()
        checkClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val body = resp.body?.string() ?: return null
            return parseManifestJson(body, sourceChannel = channelName)
        }
    }

    private fun fetchAtomRelease(url: String, owner: String, repo: String, channelName: String): GitHubReleaseInfo? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Lucent-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        checkClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val xml = resp.body?.string() ?: return null
            val tagMatch = Regex("/releases/tag/([^\"<\\s]+)").find(xml) ?: return null
            val tag = tagMatch.groupValues[1]
            val title = Regex("<entry>.*?<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
                .find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { "琉璃 Lucent $tag" }
            val apkName = "Lucent-$tag-release.apk"
            return GitHubReleaseInfo(
                tagName = tag,
                versionName = normalizeVersion(tag),
                releaseTitle = title,
                changelog = "检测到新版本 $tag，请点击下载更新或查看 GitHub Release 详情。",
                apkDownloadUrl = "https://github.com/$owner/$repo/releases/download/$tag/$apkName",
                apkFileName = apkName,
                apkSizeBytes = 0L,
                publishedAt = "",
                htmlUrl = "https://github.com/$owner/$repo/releases/tag/$tag",
                sourceChannel = channelName,
            )
        }
    }

    internal fun parseReleaseJson(rawJson: String, sourceChannel: String = "GitHub API"): GitHubReleaseInfo? {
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
            sourceChannel = sourceChannel,
        )
    }

    internal fun parseManifestJson(rawJson: String, sourceChannel: String): GitHubReleaseInfo? {
        val obj = json.parseToJsonElement(rawJson).jsonObject
        val tag = obj.str("tagName").ifBlank { obj.str("tag_name") }.ifBlank { return null }
        val ver = obj.str("versionName").ifBlank { normalizeVersion(tag) }
        return GitHubReleaseInfo(
            tagName = tag,
            versionName = normalizeVersion(ver),
            releaseTitle = obj.str("releaseTitle").ifBlank { "琉璃 Lucent $tag" },
            changelog = obj.str("changelog").trim().ifBlank { "包含新功能与体验优化。" },
            apkDownloadUrl = obj.str("apkDownloadUrl").ifBlank { obj.str("apkUrl") },
            apkFileName = obj.str("apkFileName").ifBlank { "Lucent-$tag-release.apk" },
            apkSizeBytes = obj.longVal("apkSizeBytes") ?: 0L,
            publishedAt = obj.str("publishedAt").take(10),
            htmlUrl = obj.str("htmlUrl"),
            sourceChannel = sourceChannel,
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

        val candidateUrls = buildList {
            val cleanCustom = mirrorPrefix.trim().takeIf { it.startsWith("http") }?.let {
                if (it.endsWith("/")) it else "$it/"
            }
            if (useMirror) {
                if (cleanCustom != null) add("$cleanCustom${release.apkDownloadUrl}")
                add("https://gh-proxy.com/${release.apkDownloadUrl}")
                add("https://ghproxy.net/${release.apkDownloadUrl}")
                add(release.apkDownloadUrl)
            } else {
                add(release.apkDownloadUrl)
                if (cleanCustom != null) add("$cleanCustom${release.apkDownloadUrl}")
                add("https://gh-proxy.com/${release.apkDownloadUrl}")
            }
        }.distinct()

        val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.cacheDir, "updates").also { it.mkdirs() }
        if (!targetDir.exists()) targetDir.mkdirs()
        targetDir.listFiles()?.filter { it.name.endsWith(".apk") }?.forEach { it.delete() }
        val outFile = File(targetDir, release.apkFileName)

        var lastError: Exception? = null
        for ((idx, downloadUrl) in candidateUrls.withIndex()) {
            coroutineContext.ensureActive()
            try {
                onProgress(
                    DownloadProgress(
                        fraction = 0f,
                        statusText = if (idx == 0) "正在连接下载线路..." else "切换备用加速线路 (${idx + 1}/${candidateUrls.size})...",
                    ),
                )
                return@withContext streamApkToFile(downloadUrl, outFile, release.apkSizeBytes, onProgress)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                runCatching { outFile.delete() }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("APK 下载失败，请稍后重试或点击详情页手动下载")
    }

    private suspend fun streamApkToFile(
        url: String,
        outFile: File,
        fallbackTotalBytes: Long,
        onProgress: (DownloadProgress) -> Unit,
    ): File {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Lucent-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        downloadClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (contentType.contains("text/html")) {
                throw IllegalStateException("镜像线路返回非 APK 页面")
            }
            val body = resp.body ?: throw IllegalStateException("APK 数据为空")
            val totalBytes = body.contentLength().takeIf { it > 0 } ?: fallbackTotalBytes

            val buffer = ByteArray(16 * 1024)
            var written = 0L
            var lastEmitTime = System.currentTimeMillis()
            var lastEmitBytes = 0L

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

            if (written < 100_000L) {
                throw IllegalStateException("安装包不完整 (${written}B)")
            }

            onProgress(
                DownloadProgress(
                    fraction = 1f,
                    bytesDownloaded = written,
                    totalBytes = totalBytes,
                    statusText = "安装包准备就绪",
                ),
            )
            return outFile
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
