package com.lienche.lucent.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Watermark-free Xiaohongshu (小红书 / RedNote) parser for Videos, Photo Carousels (图文), and Live Photos (实况).
 *
 * Extraction methodology inspired by JoeanAmier/XHS-Downloader:
 * 1. Follows `xhslink.com` short links while preserving full `xsec_token` / `xsec_source` query parameters
 * 2. Extracts SSR `window.__INITIAL_STATE__` (supports both Mobile H5 `noteData.data.noteData` and Desktop `note.noteDetailMap`)
 * 3. Resolves watermark-free master video (`sns-video-bd.xhscdn.com/{originVideoKey}` or highest-res `video.media.stream`)
 *    and watermark-free HD images (`ci.xiaohongshu.com/{token}?imageView2/format/jpeg` + `sns-img-bd.xhscdn.com/{token}`)
 * 4. Automatically falls back to on-device stealth WebView hydration if HTTP encounters anti-bot challenge
 */
class XiaohongshuParser(
    private val webViewExtractor: (suspend (url: String, userAgent: String) -> String?)? = null,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val list = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(list) {
                for (c in cookies) {
                    list.removeAll { it.name == c.name }
                    list.add(c)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            val result = mutableListOf<Cookie>()
            cookieStore.forEach { (host, cookies) ->
                if (url.host == host || url.host.endsWith(".$host") ||
                    (host.contains("xiaohongshu.com") && url.host.contains("xiaohongshu.com"))
                ) {
                    synchronized(cookies) {
                        cookies.removeAll { it.expiresAt < now }
                        result.addAll(cookies)
                    }
                }
            }
            return result
        }
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun containsXiaohongshuLink(input: String?): Boolean {
        if (input.isNullOrBlank()) return false
        val lower = input.lowercase()
        return lower.contains("xhslink.com") || lower.contains("xiaohongshu.com")
    }

    fun extractShareUrl(input: String): String? {
        val matches = URL_REGEX.findAll(input.trim()).map {
            it.value.trimEnd(',', '.', '，', '。', '；', ';', ')', ']', '}', '"', '\'', '！', '!', '】')
        }.toList()
        return matches.firstOrNull { url ->
            val lower = url.lowercase()
            lower.contains("xhslink.com") || lower.contains("xiaohongshu.com")
        }
    }

    fun extractNoteId(url: String): String? {
        for (regex in NOTE_ID_PATTERNS) {
            val id = regex.find(url)?.groupValues?.getOrNull(1)
            if (!id.isNullOrBlank()) return id
        }
        return null
    }

    suspend fun parse(
        rawInput: String,
        preferHdStream: Boolean = true,
    ): DouyinMedia = withContext(Dispatchers.IO) {
        val originalUrl = extractShareUrl(rawInput)
            ?: throw IllegalArgumentException("未识别到有效的小红书链接，请粘贴包含 xhslink.com 或 xiaohongshu.com 的分享文本")

        val errors = mutableListOf<String>()
        var resolvedUrl = originalUrl

        // Attempt 1: Desktop Chrome UA (usually serves clean SSR `note.noteDetailMap` with xsec_token preserved)
        // Attempt 2: Mobile Safari UA (serves H5 `noteData.data.noteData`)
        val uaCandidates = listOf(
            "桌面直连引擎" to DESKTOP_UA,
            "移动直连引擎" to MOBILE_UA,
        )

        for ((engineLabel, ua) in uaCandidates) {
            try {
                val (finalUrl, html) = fetchPageFollowingRedirects(originalUrl, ua)
                if (finalUrl.contains("xiaohongshu.com")) {
                    resolvedUrl = finalUrl
                }
                val stateJson = extractInitialStateJson(html)
                if (!stateJson.isNullOrBlank()) {
                    val parsed = parseInitialStateJson(
                        rawStateJson = stateJson,
                        originalUrl = originalUrl,
                        resolvedUrl = resolvedUrl,
                        userAgent = ua,
                        preferHdStream = preferHdStream,
                        engineUsed = engineLabel,
                    )
                    if (parsed != null) return@withContext parsed
                }
            } catch (e: Exception) {
                errors += "$engineLabel: ${e.message ?: e.javaClass.simpleName}"
            }
        }

        // Attempt 3: Built-in WebView hydration fallback (handles JS verification / dynamic state)
        if (webViewExtractor != null) {
            try {
                val stateJson = webViewExtractor.invoke(resolvedUrl, MOBILE_UA)
                    ?: webViewExtractor.invoke(resolvedUrl, DESKTOP_UA)
                if (!stateJson.isNullOrBlank()) {
                    val parsed = parseInitialStateJson(
                        rawStateJson = stateJson,
                        originalUrl = originalUrl,
                        resolvedUrl = resolvedUrl,
                        userAgent = MOBILE_UA,
                        preferHdStream = preferHdStream,
                        engineUsed = "内置浏览器引擎",
                    )
                    if (parsed != null) return@withContext parsed
                }
            } catch (e: Exception) {
                errors += "WebView: ${e.message ?: e.javaClass.simpleName}"
            }
        }

        val detail = errors.distinct().take(2).joinToString(" | ")
        throw IllegalStateException(
            if (detail.isNotBlank()) "小红书解析失败（可能触发安全校验或链接已失效）：$detail"
            else "未能从小红书页面提取到作品内容，请确认分享链接包含完整参数（如 xsec_token）",
        )
    }

    private fun fetchPageFollowingRedirects(url: String, userAgent: String): Pair<String, String> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Referer", "https://www.xiaohongshu.com/")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val finalUrl = resp.request.url.toString()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val html = resp.body?.string().orEmpty()
            return finalUrl to html
        }
    }

    internal fun extractInitialStateJson(html: String): String? {
        val direct = INITIAL_STATE_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
        if (!direct.isNullOrBlank()) {
            return cleanJsStateToJson(direct.trimEnd(';'))
        }
        val marker = "window.__INITIAL_STATE__"
        val markerIdx = html.lastIndexOf(marker)
        if (markerIdx < 0) return null
        val startBrace = html.indexOf('{', markerIdx)
        if (startBrace < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in startBrace until html.length) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return cleanJsStateToJson(html.substring(startBrace, i + 1))
                    }
                }
            }
        }
        return null
    }

    internal fun cleanJsStateToJson(raw: String): String {
        return raw
            .replace("new Map([])", "[]")
            .replace("new Set([])", "[]")
            .replace(":undefined", ":null")
            .replace(": undefined", ": null")
    }

    internal fun parseInitialStateJson(
        rawStateJson: String,
        originalUrl: String,
        resolvedUrl: String,
        userAgent: String,
        preferHdStream: Boolean,
        engineUsed: String,
    ): DouyinMedia? {
        val cleaned = cleanJsStateToJson(rawStateJson)
        val root = json.parseToJsonElement(cleaned).jsonObject

        // Path A: Mobile H5 -> noteData.data.noteData
        val mobileNote = (root["noteData"] as? JsonObject)
            ?.let { it["data"] as? JsonObject }
            ?.let { it["noteData"] as? JsonObject }
            ?.takeIf { it.isNotEmpty() }

        // Path B: Desktop SSR -> note.noteDetailMap[lastKey].note
        val desktopNote = (root["note"] as? JsonObject)
            ?.let { it["noteDetailMap"] as? JsonObject }
            ?.values
            ?.lastOrNull { v -> ((v as? JsonObject)?.get("note") as? JsonObject)?.isNotEmpty() == true }
            ?.let { (it as? JsonObject)?.get("note") as? JsonObject }

        val note = mobileNote ?: desktopNote ?: return null

        val noteId = note.str("noteId")
            .ifBlank { note.str("id") }
            .ifBlank { extractNoteId(resolvedUrl) ?: System.currentTimeMillis().toString() }

        val rawTitle = note.str("title").trim()
        val rawDesc = cleanXhsHashtags(note.str("desc").trim())
        val combinedTitle = when {
            rawTitle.isNotBlank() && rawDesc.isNotBlank() && !rawDesc.startsWith(rawTitle) -> "$rawTitle\n$rawDesc"
            rawTitle.isNotBlank() -> rawTitle
            rawDesc.isNotBlank() -> rawDesc
            else -> "小红书笔记_$noteId"
        }

        val userObj = note["user"] as? JsonObject
        val authorName = userObj?.str("nickname").orEmpty()
            .ifBlank { userObj?.str("nickName").orEmpty() }
            .ifBlank { "小红书创作者" }
        val authorAvatar = unescapeUrl(userObj?.str("avatar").orEmpty())

        val interact = note["interactInfo"] as? JsonObject
        val likeCount = parseChineseCount(interact?.str("likedCount"))
        val commentCount = parseChineseCount(interact?.str("commentCount"))
        val shareCount = parseChineseCount(interact?.str("shareCount"))

        val noteType = note.str("type").lowercase()
        val imageList = (note["imageList"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

        // Extract watermark-free HD images & Live Photo streams
        val primaryImages = mutableListOf<String>()
        val backupImages = mutableListOf<String>()
        val livePhotoVideos = mutableListOf<String>()

        for (img in imageList) {
            val token = extractImageToken(img)
            val rawFallback = unescapeUrl(
                img.str("urlDefault").ifBlank {
                    img.str("urlPre").ifBlank {
                        (img["infoList"] as? JsonArray)
                            ?.mapNotNull { it as? JsonObject }
                            ?.lastOrNull()?.str("url").orEmpty()
                    }
                },
            )
            if (!token.isNullOrBlank()) {
                primaryImages += "https://ci.xiaohongshu.com/$token?imageView2/format/jpeg"
                backupImages += "https://sns-img-bd.xhscdn.com/$token"
            } else if (rawFallback.isNotBlank()) {
                primaryImages += rawFallback
                backupImages += rawFallback
            }

            // Live Photo stream check
            val liveStream = extractLivePhotoUrl(img)
            if (!liveStream.isNullOrBlank()) {
                livePhotoVideos += liveStream
            }
        }

        val coverUrl = primaryImages.firstOrNull().orEmpty()

        // Video extraction (with multi-resolution quality options)
        val videoObj = note["video"] as? JsonObject
        val qualityOptions = extractWatermarkFreeVideoQualities(videoObj, preferHdStream)
        val videoCandidates = qualityOptions.flatMap { listOf(it.url) + it.backupUrls }.distinct()

        val isVideo = noteType == "video" || (videoCandidates.isNotEmpty() && primaryImages.size <= 1)

        if (isVideo && videoCandidates.isNotEmpty()) {
            val mediaObj = videoObj?.get("media") as? JsonObject
            val videoMeta = mediaObj?.get("video") as? JsonObject
            val capa = videoObj?.get("capa") as? JsonObject
            val durationSec = capa?.longVal("duration") ?: videoMeta?.longVal("duration") ?: 0L
            val durationMs = if (durationSec > 10_000L) durationSec else durationSec * 1000L
            val width = qualityOptions.firstOrNull()?.width?.takeIf { it > 0 } ?: videoMeta?.intVal("width") ?: 0
            val height = qualityOptions.firstOrNull()?.height?.takeIf { it > 0 } ?: videoMeta?.intVal("height") ?: 0

            return DouyinMedia(
                awemeId = "xhs_$noteId",
                originalUrl = originalUrl,
                resolvedUrl = resolvedUrl,
                type = MediaType.VIDEO,
                title = combinedTitle,
                safeFileName = sanitizeFileName(rawTitle.ifBlank { combinedTitle }, noteId),
                platform = MediaPlatform.XIAOHONGSHU,
                authorName = authorName,
                authorAvatarUrl = authorAvatar,
                coverUrl = coverUrl,
                videoUrl = videoCandidates.first(),
                backupVideoUrls = videoCandidates.drop(1),
                qualityOptions = qualityOptions,
                durationMs = durationMs,
                width = width,
                height = height,
                likeCount = likeCount,
                commentCount = commentCount,
                shareCount = shareCount,
                userAgent = userAgent,
                engineUsed = engineUsed,
            )
        }

        if (primaryImages.isEmpty()) return null

        return DouyinMedia(
            awemeId = "xhs_$noteId",
            originalUrl = originalUrl,
            resolvedUrl = resolvedUrl,
            type = MediaType.IMAGE_SET,
            title = combinedTitle,
            safeFileName = sanitizeFileName(rawTitle.ifBlank { combinedTitle }, noteId),
            platform = MediaPlatform.XIAOHONGSHU,
            authorName = authorName,
            authorAvatarUrl = authorAvatar,
            coverUrl = coverUrl,
            imageUrls = primaryImages,
            backupImageUrls = backupImages,
            livePhotoVideoUrls = livePhotoVideos,
            likeCount = likeCount,
            commentCount = commentCount,
            shareCount = shareCount,
            userAgent = userAgent,
            engineUsed = engineUsed,
        )
    }

    internal fun extractImageToken(img: JsonObject): String? {
        val fileId = img.str("fileId").trim()
        if (fileId.isNotBlank()) return fileId.trimStart('/')

        val traceId = img.str("traceId").trim()
        if (traceId.isNotBlank()) return traceId.trimStart('/')

        val urlCandidates = listOf(
            img.str("urlDefault"),
            img.str("urlPre"),
            img.str("url"),
        ).map { unescapeUrl(it) }.filter { it.isNotBlank() }

        for (u in urlCandidates) {
            val withoutQuery = u.substringBefore('?').substringBefore('!')
            val parts = withoutQuery.split("/")
            // Typical XHS CDN URL: https://sns-webpic-qc.xhscdn.com/20260101/.../1040g00831...
            if (parts.size >= 6) {
                val token = parts.drop(5).joinToString("/")
                if (token.isNotBlank()) return token
            }
            val spectrumIdx = withoutQuery.indexOf("/spectrum/")
            if (spectrumIdx > 0) {
                return withoutQuery.substring(spectrumIdx + 1)
            }
        }
        return null
    }

    private fun extractLivePhotoUrl(img: JsonObject): String? {
        val stream = img["stream"] as? JsonObject ?: return null
        for (codec in listOf("h264", "h265", "av1")) {
            val arr = stream[codec] as? JsonArray ?: continue
            val first = arr.firstOrNull() as? JsonObject ?: continue
            val master = unescapeUrl(first.str("masterUrl"))
            if (master.isNotBlank()) return master
            val backup = (first["backupUrls"] as? JsonArray)
                ?.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
                ?.let { unescapeUrl(it) }
            if (!backup.isNullOrBlank()) return backup
        }
        return null
    }

    private fun extractWatermarkFreeVideoQualities(
        videoObj: JsonObject?,
        preferHdStream: Boolean,
    ): List<VideoQualityOption> {
        if (videoObj == null) return emptyList()
        val options = mutableListOf<VideoQualityOption>()
        val mediaObj = videoObj["media"] as? JsonObject
        val videoMeta = mediaObj?.get("video") as? JsonObject
        val metaW = videoMeta?.intVal("width") ?: 0
        val metaH = videoMeta?.intVal("height") ?: 0

        // 1. Original watermark-free master video key
        val originKey = (videoObj["consumer"] as? JsonObject)?.str("originVideoKey").orEmpty().trim()
        if (originKey.isNotBlank()) {
            val cleanKey = unescapeUrl(originKey).trimStart('/')
            options += VideoQualityOption(
                id = "origin_master",
                label = if (metaW > 0 && metaH > 0) "${qualityTierLabel(metaW, metaH)} (原档)" else "原画无水印",
                resolutionText = if (metaW > 0 && metaH > 0) "${metaW}×${metaH}" else "",
                width = metaW,
                height = metaH,
                bitrate = Long.MAX_VALUE / 2,
                url = "https://sns-video-bd.xhscdn.com/$cleanKey",
                backupUrls = listOf("https://sns-video-hw.xhscdn.com/$cleanKey"),
            )
        }

        // 2. Media stream items deduplicated by resolution tier
        val streamObj = mediaObj?.get("stream") as? JsonObject
        val tierMap = LinkedHashMap<String, VideoQualityOption>()
        if (streamObj != null) {
            val streamItems = mutableListOf<JsonObject>()
            for (codec in listOf("h264", "h265", "av1")) {
                val arr = streamObj[codec] as? JsonArray ?: continue
                arr.mapNotNullTo(streamItems) { it as? JsonObject }
            }
            val ordered = streamItems.sortedByDescending { item ->
                val w = item.intVal("width") ?: 0
                val h = item.intVal("height") ?: 0
                val short = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
                val br = item.longVal("videoBitrate") ?: 0L
                short * 1_000_000_000L + br
            }
            for (item in ordered) {
                val backups = (item["backupUrls"] as? JsonArray)?.mapNotNull { elem ->
                    unescapeUrl((elem as? JsonPrimitive)?.contentOrNull.orEmpty()).takeIf { it.isNotBlank() }
                }.orEmpty()
                val master = unescapeUrl(item.str("masterUrl"))
                val urls = (backups + listOfNotNull(master.takeIf { it.isNotBlank() })).distinct()
                if (urls.isEmpty()) continue

                val w = item.intVal("width") ?: metaW
                val h = item.intVal("height") ?: metaH
                val short = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
                val tierId = when {
                    short >= 2100 -> "2160p"
                    short >= 1400 -> "1440p"
                    short >= 1000 -> "1080p"
                    short >= 700 -> "720p"
                    short >= 480 -> "540p"
                    short > 0 -> "${short}p"
                    else -> "stream"
                }
                val br = item.longVal("videoBitrate") ?: 0L
                val size = item.longVal("size") ?: 0L
                val existing = tierMap[tierId]
                if (existing == null || br > existing.bitrate) {
                    tierMap[tierId] = VideoQualityOption(
                        id = tierId,
                        label = qualityTierLabel(w, h),
                        resolutionText = if (w > 0 && h > 0) "${w}×${h}" else "",
                        width = w,
                        height = h,
                        bitrate = br,
                        fileSizeBytes = size,
                        url = urls.first(),
                        backupUrls = urls.drop(1),
                    )
                }
            }
        }

        val sortedTiers = if (preferHdStream) {
            tierMap.values.sortedByDescending { q ->
                val short = if (q.width > 0 && q.height > 0) minOf(q.width, q.height) else maxOf(q.width, q.height)
                short * 1_000_000_000L + q.bitrate
            }
        } else {
            tierMap.values.toList()
        }

        options.addAll(sortedTiers)
        return options.distinctBy { it.url }
    }

    private fun unescapeUrl(raw: String): String {
        if (raw.isBlank()) return ""
        val decoded = raw
            .replace("\\u002F", "/")
            .replace("\\u002f", "/")
            .replace("\\/", "/")
            .trim()
        return when {
            decoded.startsWith("//") -> "https:$decoded"
            decoded.startsWith("http://") -> decoded.replaceFirst("http://", "https://")
            else -> decoded
        }
    }

    internal fun parseChineseCount(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim().replace("+", "")
        return when {
            cleaned.endsWith("万") || cleaned.endsWith("w", ignoreCase = true) -> {
                val num = cleaned.dropLast(1).toDoubleOrNull() ?: 0.0
                (num * 10_000.0).toLong()
            }
            cleaned.endsWith("千") || cleaned.endsWith("k", ignoreCase = true) -> {
                val num = cleaned.dropLast(1).toDoubleOrNull() ?: 0.0
                (num * 1_000.0).toLong()
            }
            else -> cleaned.toLongOrNull() ?: 0L
        }
    }

    internal fun cleanXhsHashtags(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(XHS_TOPIC_TAG_REGEX, "#$1")
            .replace(Regex("[ \\t]+\\n"), "\n")
            .trim()
    }

    private fun sanitizeFileName(title: String, noteId: String): String {
        val cleaned = title
            .replace(Regex("[\\\\/:*?\"<>|#\\n\\r\\t]"), "_")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("_+"), "_")
            .trim(' ', '.', '_')
            .take(56)
        return cleaned.ifBlank { "Lucent_XHS_$noteId" }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.longVal(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.intVal(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    companion object {
        private val URL_REGEX = Regex("https?://[^\\s<>\"'\\u4E00-\\u9FFF]+", RegexOption.IGNORE_CASE)
        private val XHS_TOPIC_TAG_REGEX = Regex("#([^#\\n]+?)\\[话题\\]#")
        private val INITIAL_STATE_REGEX = Regex(
            """window\.__INITIAL_STATE__\s*=\s*(\{.*?\})\s*;?\s*</script>""",
            RegexOption.DOT_MATCHES_ALL,
        )
        private val NOTE_ID_PATTERNS = listOf(
            Regex("/explore/([a-zA-Z0-9]{16,32})"),
            Regex("/discovery/item/([a-zA-Z0-9]{16,32})"),
            Regex("/user/profile/[a-zA-Z0-9]+/([a-zA-Z0-9]{16,32})"),
        )
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MOBILE_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Mobile/15E148 Safari/604.1"
    }
}
