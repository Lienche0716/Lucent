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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Multi-layer resilient Douyin watermark-free media parser.
 *
 * Layer 1 (Primary): Direct mobile share page SSR (`iesdouyin.com` `window._ROUTER_DATA`)
 * Layer 2 (Fallback): `iesdouyin.com` iteminfo endpoint
 * Layer 3 (Fallback): On-device off-screen Chromium WebView hydration extractor (handles WAF/JS shell)
 * Layer 4 (Optional Fallback): Public parser API (`tikwm.com`) when direct access is temporarily limited
 *
 * Supports both Watermark-Free HD Videos and Photo Carousels (图文/图集).
 */
class DouyinParser(
    private val webViewExtractor: (suspend (url: String, userAgent: String) -> String?)? = null,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host
            val list = cookieStore.getOrPut(host) { mutableListOf() }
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
                if (url.host == host || url.host.endsWith(".$host") || host.endsWith(".douyin.com") && url.host.endsWith("douyin.com")) {
                    synchronized(cookies) {
                        cookies.removeAll { it.expiresAt < now }
                        result.addAll(cookies)
                    }
                }
            }
            return result
        }
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val noRedirectClient: OkHttpClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /**
     * Extracts the first Douyin / iesdouyin / short share URL (or raw 19-digit aweme ID) from pasted text.
     */
    fun extractShareUrl(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        // Direct numeric aweme ID support
        if (Regex("^\\d{15,22}$").matches(trimmed)) {
            return "https://www.iesdouyin.com/share/video/$trimmed/"
        }

        val matches = URL_REGEX.findAll(trimmed).map { match ->
            match.value.trimEnd(',', '.', '，', '。', '；', ';', ')', ']', '}', '"', '\'', '！', '!')
        }.toList()

        return matches.firstOrNull { url ->
            val lower = url.lowercase()
            lower.contains("douyin.com") || lower.contains("iesdouyin.com") || lower.contains("tiktok.com")
        } ?: matches.firstOrNull()
    }

    fun containsDouyinLink(input: String?): Boolean {
        if (input.isNullOrBlank()) return false
        val lower = input.lowercase()
        return lower.contains("douyin.com") || lower.contains("iesdouyin.com")
    }

    fun extractAwemeId(url: String): String? {
        val decoded = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrDefault(url)
        for (regex in AWEME_ID_PATTERNS) {
            val found = regex.find(decoded)?.groupValues?.getOrNull(1)
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    suspend fun parse(
        rawInput: String,
        preferHdStream: Boolean = true,
        enableFallbackApis: Boolean = true,
    ): DouyinMedia = withContext(Dispatchers.IO) {
        val extractedUrl = extractShareUrl(rawInput)
            ?: throw IllegalArgumentException("未识别到有效的抖音链接，请复制完整分享口令或链接")

        val userAgent = randomMobileUserAgent()
        val resolvedUrl = resolveRedirects(extractedUrl, userAgent)
        val awemeId = extractAwemeId(resolvedUrl) ?: extractAwemeId(extractedUrl)
        val isNoteHint = resolvedUrl.contains("/note/", ignoreCase = true) ||
            resolvedUrl.contains("/slides/", ignoreCase = true)

        val failureReasons = mutableListOf<String>()

        // Layer 1: Direct iesdouyin share page SSR _ROUTER_DATA
        if (!awemeId.isNullOrBlank()) {
            val candidateShareUrls = if (isNoteHint) {
                listOf(
                    "https://www.iesdouyin.com/share/slides/$awemeId/",
                    "https://www.iesdouyin.com/share/note/$awemeId/",
                    "https://www.iesdouyin.com/share/video/$awemeId/",
                )
            } else {
                listOf(
                    "https://www.iesdouyin.com/share/video/$awemeId/",
                    "https://www.iesdouyin.com/share/slides/$awemeId/",
                )
            }

            for (shareUrl in candidateShareUrls) {
                try {
                    val html = fetchHtml(shareUrl, userAgent)
                    val routerJson = extractRouterDataJson(html)
                    if (routerJson != null) {
                        val parsed = parseRouterDataJson(
                            routerJson = routerJson,
                            awemeId = awemeId,
                            originalUrl = extractedUrl,
                            resolvedUrl = resolvedUrl,
                            userAgent = userAgent,
                            preferHdStream = preferHdStream,
                            engineUsed = "直连引擎 (SSR)",
                        )
                        if (parsed != null) return@withContext parsed
                    }
                } catch (e: DeletedOrPrivateVideoException) {
                    throw e
                } catch (e: Exception) {
                    failureReasons += "SSR: ${e.message ?: e.javaClass.simpleName}"
                }
            }

            // Layer 2: iesdouyin iteminfo v2 endpoint
            try {
                val parsed = parseViaItemInfo(
                    awemeId = awemeId,
                    originalUrl = extractedUrl,
                    resolvedUrl = resolvedUrl,
                    userAgent = userAgent,
                    preferHdStream = preferHdStream,
                )
                if (parsed != null) return@withContext parsed
            } catch (e: Exception) {
                failureReasons += "ItemInfo: ${e.message ?: e.javaClass.simpleName}"
            }

            // Layer 3: Built-in WebView hydration fallback (bypasses JS-shell/WAF without third-party servers)
            if (webViewExtractor != null) {
                try {
                    val targetUrl = if (isNoteHint) {
                        "https://www.iesdouyin.com/share/slides/$awemeId/"
                    } else {
                        "https://www.iesdouyin.com/share/video/$awemeId/"
                    }
                    val routerJson = webViewExtractor.invoke(targetUrl, userAgent)
                    if (!routerJson.isNullOrBlank()) {
                        val parsed = parseRouterDataJson(
                            routerJson = routerJson,
                            awemeId = awemeId,
                            originalUrl = extractedUrl,
                            resolvedUrl = resolvedUrl,
                            userAgent = userAgent,
                            preferHdStream = preferHdStream,
                            engineUsed = "内置浏览器引擎",
                        )
                        if (parsed != null) return@withContext parsed
                    }
                } catch (e: DeletedOrPrivateVideoException) {
                    throw e
                } catch (e: Exception) {
                    failureReasons += "WebView: ${e.message ?: e.javaClass.simpleName}"
                }
            }
        }

        // Layer 4: Public fallback API (optional)
        if (enableFallbackApis) {
            try {
                val parsed = parseViaTikwm(
                    originalUrl = extractedUrl,
                    resolvedUrl = resolvedUrl,
                    fallbackId = awemeId ?: System.currentTimeMillis().toString(),
                    userAgent = userAgent,
                    preferHdStream = preferHdStream,
                )
                if (parsed != null) return@withContext parsed
            } catch (e: Exception) {
                failureReasons += "备用接口: ${e.message ?: e.javaClass.simpleName}"
            }
        }

        val detail = failureReasons.distinct().take(2).joinToString(" | ")
        throw IllegalStateException(
            if (detail.isNotBlank()) "解析失败：$detail" else "未能提取到视频信息，请确认链接有效或稍后重试",
        )
    }

    private fun resolveRedirects(startUrl: String, userAgent: String, maxHops: Int = 6): String {
        var current = startUrl
        repeat(maxHops) {
            val req = Request.Builder()
                .url(current)
                .header("User-Agent", userAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .get()
                .build()
            val location = runCatching {
                noRedirectClient.newCall(req).execute().use { resp ->
                    val loc = resp.header("Location")
                    if (loc != null && loc.startsWith("/")) {
                        "${resp.request.url.scheme}://${resp.request.url.host}$loc"
                    } else {
                        loc
                    }
                }
            }.getOrNull() ?: return current

            current = location
            // Stop early once we have a canonical video/note URL with an ID
            if (extractAwemeId(current) != null && !current.contains("v.douyin.com")) {
                return current
            }
        }
        return current
    }

    private fun fetchHtml(url: String, userAgent: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Referer", "https://www.douyin.com/")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            return resp.body?.string() ?: throw IllegalStateException("页面内容为空")
        }
    }

    internal fun extractRouterDataJson(html: String): String? {
        val directMatch = ROUTER_DATA_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
        if (!directMatch.isNullOrBlank()) {
            return directMatch.trimEnd(';')
        }
        // Fallback: brace-balanced scan after window._ROUTER_DATA =
        val marker = "window._ROUTER_DATA"
        val markerIdx = html.indexOf(marker)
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
                        return html.substring(startBrace, i + 1)
                    }
                }
            }
        }
        return null
    }

    internal fun parseRouterDataJson(
        routerJson: String,
        awemeId: String,
        originalUrl: String,
        resolvedUrl: String,
        userAgent: String,
        preferHdStream: Boolean,
        engineUsed: String,
    ): DouyinMedia? {
        val root = json.parseToJsonElement(routerJson).jsonObject
        val loaderData = root["loaderData"]?.jsonObject ?: return null

        // Locate any page object inside loaderData that contains videoInfoRes
        val videoInfoRes = listOf(
            "video_(id)/page",
            "note_(id)/page",
            "slides_(id)/page",
        ).firstNotNullOfOrNull { key ->
            loaderData[key]?.jsonObject?.get("videoInfoRes")?.jsonObject
        } ?: loaderData.values.firstNotNullOfOrNull { elem ->
            (elem as? JsonObject)?.get("videoInfoRes") as? JsonObject
        } ?: return null

        val itemList = videoInfoRes["item_list"]?.jsonArray
        if (itemList == null || itemList.isEmpty()) {
            val filterList = videoInfoRes["filter_list"]?.jsonArray
            val reason = filterList?.firstOrNull()?.jsonObject?.get("filter_reason")?.jsonPrimitive?.contentOrNull
            if (reason == "SYSTEM_ITEM_NOT_EXIST" || reason == "ITEM_DELETED" || reason == "PRIVATE") {
                throw DeletedOrPrivateVideoException("该作品不存在、已被作者删除或设为私密 ($reason)")
            }
            return null
        }

        val item = itemList[0].jsonObject
        return parseAwemeItem(
            item = item,
            fallbackId = awemeId,
            originalUrl = originalUrl,
            resolvedUrl = resolvedUrl,
            userAgent = userAgent,
            preferHdStream = preferHdStream,
            engineUsed = engineUsed,
        )
    }

    private fun parseViaItemInfo(
        awemeId: String,
        originalUrl: String,
        resolvedUrl: String,
        userAgent: String,
        preferHdStream: Boolean,
    ): DouyinMedia? {
        val apiUrl = "https://www.iesdouyin.com/web/api/v2/aweme/iteminfo/?item_ids=$awemeId"
        val body = fetchHtml(apiUrl, userAgent)
        val root = json.parseToJsonElement(body).jsonObject
        val itemList = root["item_list"]?.jsonArray ?: return null
        if (itemList.isEmpty()) return null
        return parseAwemeItem(
            item = itemList[0].jsonObject,
            fallbackId = awemeId,
            originalUrl = originalUrl,
            resolvedUrl = resolvedUrl,
            userAgent = userAgent,
            preferHdStream = preferHdStream,
            engineUsed = "直连引擎 (API)",
        )
    }

    private fun parseAwemeItem(
        item: JsonObject,
        fallbackId: String,
        originalUrl: String,
        resolvedUrl: String,
        userAgent: String,
        preferHdStream: Boolean,
        engineUsed: String,
    ): DouyinMedia? {
        val id = item.str("aweme_id").ifBlank { fallbackId }
        val desc = item.str("desc").trim().ifBlank { "抖音作品_$id" }
        val author = item["author"] as? JsonObject
        val authorName = author?.str("nickname").orEmpty().ifBlank { "抖音创作者" }
        val authorAvatar = author?.get("avatar_thumb")?.asUrlList()?.firstOrNull()
            ?: author?.get("avatar_medium")?.asUrlList()?.firstOrNull()
            ?: ""

        val stats = item["statistics"] as? JsonObject
        val likeCount = stats?.longVal("digg_count") ?: 0L
        val commentCount = stats?.longVal("comment_count") ?: 0L
        val shareCount = stats?.longVal("share_count") ?: 0L

        val music = item["music"] as? JsonObject
        val musicTitle = music?.str("title").orEmpty()
        val musicUrl = music?.get("play_url")?.asUrlList()?.firstOrNull().orEmpty()

        // Check Photo Carousel (图文 / slides / notes) first
        val imagesArray = item["images"] as? JsonArray
        val imageUrls = buildList {
            imagesArray?.forEach { imgElem ->
                val imgObj = imgElem as? JsonObject ?: return@forEach
                val urls = imgObj["url_list"]?.asStringList().orEmpty()
                val best = urls.firstOrNull { !it.contains(".heic", ignoreCase = true) && !it.contains(".webp", ignoreCase = true) }
                    ?: urls.firstOrNull { !it.contains(".heic", ignoreCase = true) }
                    ?: urls.firstOrNull()
                if (!best.isNullOrBlank()) add(normalizeHttps(best))
            }
        }

        val videoObj = item["video"] as? JsonObject
        val coverUrl = videoObj?.get("origin_cover")?.asUrlList()?.firstOrNull()
            ?: videoObj?.get("cover")?.asUrlList()?.firstOrNull()
            ?: imageUrls.firstOrNull()
            ?: ""

        if (imageUrls.isNotEmpty()) {
            return DouyinMedia(
                awemeId = id,
                originalUrl = originalUrl,
                resolvedUrl = resolvedUrl,
                type = MediaType.IMAGE_SET,
                title = desc,
                safeFileName = sanitizeFileName(desc, id),
                authorName = authorName,
                authorAvatarUrl = normalizeHttps(authorAvatar),
                coverUrl = normalizeHttps(coverUrl),
                imageUrls = imageUrls,
                musicTitle = musicTitle,
                musicUrl = normalizeHttps(musicUrl),
                likeCount = likeCount,
                commentCount = commentCount,
                shareCount = shareCount,
                userAgent = userAgent,
                engineUsed = engineUsed,
            )
        }

        // Video extraction: collect rich multi-resolution quality options + flat candidates
        val candidates = LinkedHashSet<String>()
        val qualityByTier = LinkedHashMap<String, VideoQualityOption>()

        val bitRates = videoObj?.get("bit_rate") as? JsonArray
        val sortedBitRates = bitRates
            ?.mapNotNull { it as? JsonObject }
            ?.sortedByDescending { br ->
                val brPlay = br["play_addr"] as? JsonObject
                val w = brPlay?.intVal("width") ?: 0
                val h = brPlay?.intVal("height") ?: 0
                val shortEdge = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
                val bitRateVal = br.longVal("bit_rate") ?: 0L
                shortEdge * 1_000_000_000L + bitRateVal
            }
            .orEmpty()

        sortedBitRates.forEach { br ->
            val brPlay = br["play_addr"] as? JsonObject ?: return@forEach
            val urls = brPlay["url_list"]?.asStringList()?.map { toWatermarkFreeUrl(it) }?.filter { it.isNotBlank() }.orEmpty()
            if (urls.isEmpty()) return@forEach
            urls.forEach { candidates.add(it) }

            val w = brPlay.intVal("width") ?: 0
            val h = brPlay.intVal("height") ?: 0
            val shortEdge = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
            val tierId = when {
                shortEdge >= 2100 -> "2160p"
                shortEdge >= 1400 -> "1440p"
                shortEdge >= 1000 -> "1080p"
                shortEdge >= 700 -> "720p"
                shortEdge >= 480 -> "540p"
                shortEdge > 0 -> "${shortEdge}p"
                else -> br.str("gear_name").ifBlank { "original" }
            }
            val dataSize = brPlay.longVal("data_size") ?: 0L
            val bitrateVal = br.longVal("bit_rate") ?: 0L
            val existing = qualityByTier[tierId]
            if (existing == null || bitrateVal > existing.bitrate) {
                qualityByTier[tierId] = VideoQualityOption(
                    id = tierId,
                    label = qualityTierLabel(w, h),
                    resolutionText = if (w > 0 && h > 0) "${w}×${h}" else "",
                    width = w,
                    height = h,
                    bitrate = bitrateVal,
                    fileSizeBytes = dataSize,
                    url = urls.first(),
                    backupUrls = urls.drop(1),
                )
            }
        }

        val playAddr = videoObj?.get("play_addr") as? JsonObject
        val uri = playAddr?.str("uri").orEmpty()
        val mainPlayUrls = playAddr?.get("url_list")?.asStringList()
            ?.map { toWatermarkFreeUrl(it) }?.filter { it.isNotBlank() }.orEmpty()
        mainPlayUrls.forEach { candidates.add(it) }

        val durationMs = videoObj?.longVal("duration") ?: item.longVal("duration") ?: 0L
        val width = playAddr?.intVal("width") ?: videoObj?.intVal("width") ?: 0
        val height = playAddr?.intVal("height") ?: videoObj?.intVal("height") ?: 0
        val mainDataSize = playAddr?.longVal("data_size") ?: 0L
        val nativeShortEdge = if (width > 0 && height > 0) minOf(width, height) else maxOf(width, height)

        if (mainPlayUrls.isNotEmpty() && qualityByTier.isEmpty()) {
            val nativeId = when {
                nativeShortEdge >= 2100 -> "2160p"
                nativeShortEdge >= 1400 -> "1440p"
                nativeShortEdge >= 1000 -> "1080p"
                nativeShortEdge >= 700 -> "720p"
                else -> "original"
            }
            qualityByTier[nativeId] = VideoQualityOption(
                id = nativeId,
                label = qualityTierLabel(width, height),
                resolutionText = if (width > 0 && height > 0) "${width}×${height}" else "",
                width = width,
                height = height,
                fileSizeBytes = mainDataSize,
                url = mainPlayUrls.first(),
                backupUrls = mainPlayUrls.drop(1),
            )
        }

        // For high-resolution Douyin videos (e.g. 4K / 2K / 1080p) where SSR only returns a single play_addr,
        // also provide selectable lower resolution tiers via Douyin's official `ratio=` endpoint with native fallback.
        if (uri.isNotBlank()) {
            val ratioSpecs = listOf(
                Triple(1080, "1080p", "1080P 超清"),
                Triple(720, "720p", "720P 高清"),
                Triple(540, "540p", "540P 省流"),
            )
            val fallbackUrls = mainPlayUrls
            for ((edgeThreshold, ratioKey, label) in ratioSpecs) {
                val ratioUrl = "https://www.iesdouyin.com/aweme/v1/play/?video_id=$uri&ratio=$ratioKey&line=0"
                if (ratioKey == "1080p" && preferHdStream) {
                    candidates.add(ratioUrl)
                }
                val shouldOfferTier = (nativeShortEdge == 0 && ratioKey == "1080p") ||
                    (nativeShortEdge > edgeThreshold + 80)
                if (shouldOfferTier && !qualityByTier.containsKey(ratioKey)) {
                    qualityByTier[ratioKey] = VideoQualityOption(
                        id = ratioKey,
                        label = label,
                        resolutionText = ratioKey.uppercase(),
                        width = if (width >= height) (edgeThreshold * 16 / 9) else edgeThreshold,
                        height = if (height >= width) (edgeThreshold * 16 / 9) else edgeThreshold,
                        url = ratioUrl,
                        backupUrls = fallbackUrls,
                    )
                }
            }
            if (candidates.isEmpty()) {
                val ratio = if (preferHdStream) "1080p" else "720p"
                candidates.add("https://www.iesdouyin.com/aweme/v1/play/?video_id=$uri&ratio=$ratio&line=0")
            }
        }

        val orderedQualities = qualityByTier.values
            .sortedByDescending { q ->
                val short = if (q.width > 0 && q.height > 0) minOf(q.width, q.height) else maxOf(q.width, q.height)
                short * 1_000_000_000L + q.bitrate
            }

        val cleanCandidates = buildList {
            if (preferHdStream) {
                orderedQualities.firstOrNull()?.let { add(it.url) }
            }
            addAll(candidates)
        }.distinct().filter { it.isNotBlank() }
        if (cleanCandidates.isEmpty()) return null

        val topWidth = orderedQualities.firstOrNull()?.width?.takeIf { it > 0 } ?: width
        val topHeight = orderedQualities.firstOrNull()?.height?.takeIf { it > 0 } ?: height

        return DouyinMedia(
            awemeId = id,
            originalUrl = originalUrl,
            resolvedUrl = resolvedUrl,
            type = MediaType.VIDEO,
            title = desc,
            safeFileName = sanitizeFileName(desc, id),
            authorName = authorName,
            authorAvatarUrl = normalizeHttps(authorAvatar),
            coverUrl = normalizeHttps(coverUrl),
            videoUrl = cleanCandidates.first(),
            backupVideoUrls = cleanCandidates.drop(1),
            qualityOptions = orderedQualities,
            musicTitle = musicTitle,
            musicUrl = normalizeHttps(musicUrl),
            durationMs = durationMs,
            width = topWidth,
            height = topHeight,
            likeCount = likeCount,
            commentCount = commentCount,
            shareCount = shareCount,
            userAgent = userAgent,
            engineUsed = engineUsed,
        )
    }

    private fun parseViaTikwm(
        originalUrl: String,
        resolvedUrl: String,
        fallbackId: String,
        userAgent: String,
        preferHdStream: Boolean,
    ): DouyinMedia? {
        val encoded = URLEncoder.encode(originalUrl, "UTF-8")
        val apiUrl = "https://www.tikwm.com/api/?url=$encoded&hd=1"
        val req = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()
        val body = httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            resp.body?.string() ?: return null
        }
        val root = json.parseToJsonElement(body).jsonObject
        if ((root["code"] as? JsonPrimitive)?.intOrNull != 0) {
            throw IllegalStateException(root.str("msg").ifBlank { "接口返回失败" })
        }
        val data = root["data"] as? JsonObject ?: return null
        val id = data.str("id").ifBlank { fallbackId }
        val title = data.str("title").trim().ifBlank { "抖音作品_$id" }
        val author = data["author"] as? JsonObject
        val authorName = author?.str("nickname").orEmpty().ifBlank { "抖音创作者" }
        val authorAvatar = author?.str("avatar").orEmpty()
        val cover = data.str("origin_cover").ifBlank { data.str("cover") }

        val images = (data["images"] as? JsonArray)?.mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() }
        }.orEmpty()

        if (images.isNotEmpty()) {
            return DouyinMedia(
                awemeId = id,
                originalUrl = originalUrl,
                resolvedUrl = resolvedUrl,
                type = MediaType.IMAGE_SET,
                title = title,
                safeFileName = sanitizeFileName(title, id),
                authorName = authorName,
                authorAvatarUrl = normalizeHttps(authorAvatar),
                coverUrl = normalizeHttps(cover),
                imageUrls = images.map { normalizeHttps(it) },
                likeCount = data.longVal("digg_count") ?: 0L,
                commentCount = data.longVal("comment_count") ?: 0L,
                shareCount = data.longVal("share_count") ?: 0L,
                userAgent = userAgent,
                engineUsed = "备用云端引擎",
            )
        }

        val candidates = buildList {
            if (preferHdStream) data.str("hdplay").takeIf { it.isNotBlank() }?.let { add(normalizeHttps(it)) }
            data.str("play").takeIf { it.isNotBlank() }?.let { add(normalizeHttps(it)) }
            if (!preferHdStream) data.str("hdplay").takeIf { it.isNotBlank() }?.let { add(normalizeHttps(it)) }
        }
        if (candidates.isEmpty()) return null

        val durationSec = data.longVal("duration") ?: 0L
        return DouyinMedia(
            awemeId = id,
            originalUrl = originalUrl,
            resolvedUrl = resolvedUrl,
            type = MediaType.VIDEO,
            title = title,
            safeFileName = sanitizeFileName(title, id),
            authorName = authorName,
            authorAvatarUrl = normalizeHttps(authorAvatar),
            coverUrl = normalizeHttps(cover),
            videoUrl = candidates.first(),
            backupVideoUrls = candidates.drop(1),
            musicTitle = (data["music_info"] as? JsonObject)?.str("title").orEmpty(),
            musicUrl = normalizeHttps(data.str("music")),
            durationMs = durationSec * 1000L,
            likeCount = data.longVal("digg_count") ?: 0L,
            commentCount = data.longVal("comment_count") ?: 0L,
            shareCount = data.longVal("share_count") ?: 0L,
            userAgent = userAgent,
            engineUsed = "备用云端引擎",
        )
    }

    internal fun toWatermarkFreeUrl(url: String): String {
        val httpsUrl = normalizeHttps(url)
        return httpsUrl
            .replace("/playwm/", "/play/")
            .replace("playwm", "play")
    }

    private fun normalizeHttps(url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://") -> trimmed.replaceFirst("http://", "https://")
            else -> trimmed
        }
    }

    internal fun sanitizeFileName(desc: String, awemeId: String): String {
        val cleaned = desc
            .replace(Regex("[\\\\/:*?\"<>|#\\n\\r\\t]"), "_")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("_+"), "_")
            .trim(' ', '.', '_')
            .take(56)
        return cleaned.ifBlank { "Lucent_$awemeId" }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.longVal(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.intVal(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonElement.asUrlList(): List<String> {
        val obj = this as? JsonObject ?: return emptyList()
        return obj["url_list"]?.asStringList().orEmpty()
    }

    private fun JsonElement.asStringList(): List<String> {
        val arr = this as? JsonArray ?: return emptyList()
        return arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
    }

    class DeletedOrPrivateVideoException(message: String) : IllegalStateException(message)

    companion object {
        private val URL_REGEX = Regex("https?://[^\\s<>\"'\\u4E00-\\u9FFF]+", RegexOption.IGNORE_CASE)
        private val ROUTER_DATA_REGEX = Regex("""window\._ROUTER_DATA\s*=\s*(\{.*?\})\s*;?\s*</script>""", RegexOption.DOT_MATCHES_ALL)
        private val AWEME_ID_PATTERNS = listOf(
            Regex("/(?:video|note|slides)/(\\d{15,22})"),
            Regex("modal_id=(\\d{15,22})"),
            Regex("aweme_id=(\\d{15,22})"),
            Regex("item_ids=(\\d{15,22})"),
            Regex("/(\\d{18,22})(?:[/?#]|$)"),
        )

        fun randomMobileUserAgent(): String {
            val iosVersions = listOf("16_6", "17_2", "17_4", "17_6", "18_1", "18_3")
            val v = iosVersions.random()
            val dotV = v.replace('_', '.')
            return "Mozilla/5.0 (iPhone; CPU iPhone OS $v like Mac OS X) " +
                "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/$dotV Mobile/15E148 Safari/604.1"
        }
    }
}
