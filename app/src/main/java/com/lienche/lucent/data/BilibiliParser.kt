package com.lienche.lucent.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Direct Bilibili (B站) watermark-free progressive MP4 video parser.
 *
 * Supports:
 * - Short links (`https://b23.tv/...`)
 * - Full web/mobile links (`bilibili.com/video/BV...`, `bilibili.com/video/av...`, with `?p=N` multi-part support)
 * - Standalone `BV1...` IDs or full share copy text
 * - Zero-login progressive muxed MP4 streams (Video + Audio combined, 720P / 360P out-of-the-box)
 * - Optional Bilibili `SESSDATA` / Cookie unlocks 1080P progressive MP4 directly!
 */
class BilibiliParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun containsBilibiliLink(input: String?): Boolean {
        if (input.isNullOrBlank()) return false
        val lower = input.lowercase()
        return lower.contains("bilibili.com") ||
            lower.contains("b23.tv") ||
            lower.contains("bili2233.cn") ||
            BVID_REGEX.containsMatchIn(input)
    }

    fun extractShareUrl(input: String): String? {
        val trimmed = input.trim()
        val urlMatch = URL_REGEX.findAll(trimmed)
            .map { it.value.trimEnd(',', '.', '，', '。', '；', ';', ')', ']', '}', '"', '\'', '！', '!', '】') }
            .firstOrNull { u ->
                val l = u.lowercase()
                l.contains("bilibili.com") || l.contains("b23.tv") || l.contains("bili2233.cn")
            }
        if (urlMatch != null) return urlMatch

        val bvid = extractBvid(trimmed)
        if (bvid != null) return "https://www.bilibili.com/video/$bvid"

        val aid = extractAid(trimmed)
        if (aid != null) return "https://www.bilibili.com/video/av$aid"

        return null
    }

    fun extractBvid(text: String): String? = BVID_REGEX.find(text)?.value

    fun extractAid(text: String): String? = AID_REGEX.find(text)?.groupValues?.getOrNull(1)

    fun extractPageNumber(url: String): Int =
        PAGE_REGEX.find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

    suspend fun parse(
        rawInput: String,
        preferHdStream: Boolean = true,
        bilibiliCookie: String = "",
    ): DouyinMedia = withContext(Dispatchers.IO) {
        val originalUrl = extractShareUrl(rawInput)
            ?: throw IllegalArgumentException("未识别到有效的 B站 视频链接或 BV 号")

        val resolvedUrl = if (originalUrl.contains("b23.tv", ignoreCase = true) ||
            originalUrl.contains("bili2233.cn", ignoreCase = true)
        ) {
            resolveRedirect(originalUrl)
        } else {
            originalUrl
        }

        val bvid = extractBvid(resolvedUrl) ?: extractBvid(originalUrl)
        val aid = extractAid(resolvedUrl) ?: extractAid(originalUrl)
        val pageNum = extractPageNumber(resolvedUrl)

        if (bvid.isNullOrBlank() && aid.isNullOrBlank()) {
            throw IllegalStateException("未在链接中找到 B站 BV/AV 视频编号（暂不支持番剧/直播间链接）")
        }

        val viewQuery = if (!bvid.isNullOrBlank()) "bvid=$bvid" else "aid=$aid"
        val viewBody = httpGet("https://api.bilibili.com/x/web-interface/view?$viewQuery", bilibiliCookie)
        val meta = parseViewJson(viewBody, pageNum)
            ?: throw IllegalStateException("无法获取 B站 视频详情，视频可能已下架或为仅限客户端内容")

        // Fetch progressive MP4 streams (fnval=1 -> Video + Audio muxed in one MP4!)
        val requestedQn = if (preferHdStream) 80 else 64
        val firstPlayBody = fetchPlayUrlJson(meta.bvid, meta.cid, requestedQn, bilibiliCookie)
        val qualityMap = LinkedHashMap<Int, VideoQualityOption>()

        val firstParsed = parsePlayUrlJson(firstPlayBody, meta.width, meta.height)
        firstParsed.option?.let { qualityMap[firstParsed.actualQuality] = it }

        // Probe additional distinct lower/higher progressive qualities reported in accept_quality
        val extraQns = firstParsed.acceptQualities
            .filter { qn -> qn in setOf(80, 64, 32, 16) && !qualityMap.containsKey(qn) }
            .sortedDescending()
            .take(3)

        for (qn in extraQns) {
            runCatching {
                val body = fetchPlayUrlJson(meta.bvid, meta.cid, qn, bilibiliCookie)
                val parsed = parsePlayUrlJson(body, meta.width, meta.height)
                if (parsed.option != null && !qualityMap.containsKey(parsed.actualQuality)) {
                    qualityMap[parsed.actualQuality] = parsed.option
                }
            }
        }

        val orderedOptions = qualityMap.entries
            .sortedByDescending { it.key }
            .map { it.value }
            .distinctBy { it.url }

        if (orderedOptions.isEmpty()) {
            throw IllegalStateException("未能提取到 B站 MP4 视频直链（可能需要登录或视频受区域限制）")
        }

        val primary = orderedOptions.first()
        val allUrls = orderedOptions.flatMap { listOf(it.url) + it.backupUrls }.distinct()

        DouyinMedia(
            awemeId = "bili_${meta.bvid}_p$pageNum",
            originalUrl = originalUrl,
            resolvedUrl = "https://www.bilibili.com/video/${meta.bvid}" + if (pageNum > 1) "?p=$pageNum" else "",
            type = MediaType.VIDEO,
            title = meta.fullTitle,
            description = meta.description,
            safeFileName = sanitizeFileName(meta.fullTitle, meta.bvid),
            platform = MediaPlatform.BILIBILI,
            authorName = meta.authorName,
            authorAvatarUrl = normalizeHttps(meta.authorAvatar),
            coverUrl = normalizeHttps(meta.coverUrl),
            videoUrl = primary.url,
            backupVideoUrls = allUrls.drop(1),
            qualityOptions = orderedOptions,
            durationMs = meta.durationSec * 1000L,
            width = primary.width.takeIf { it > 0 } ?: meta.width,
            height = primary.height.takeIf { it > 0 } ?: meta.height,
            likeCount = meta.likeCount,
            commentCount = meta.replyCount,
            shareCount = meta.shareCount,
            userAgent = DESKTOP_UA,
            engineUsed = if (bilibiliCookie.isNotBlank()) "B站授权引擎" else "B站直连引擎",
        )
    }

    internal data class BiliViewMeta(
        val bvid: String,
        val cid: Long,
        val fullTitle: String,
        val description: String,
        val authorName: String,
        val authorAvatar: String,
        val coverUrl: String,
        val durationSec: Long,
        val width: Int,
        val height: Int,
        val likeCount: Long,
        val replyCount: Long,
        val shareCount: Long,
    )

    internal fun parseViewJson(rawJson: String, pageNum: Int): BiliViewMeta? {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val code = root.intVal("code") ?: -1
        if (code != 0) {
            val msg = root.str("message").ifBlank { "错误码 $code" }
            throw IllegalStateException("B站接口返回异常：$msg")
        }
        val data = root["data"] as? JsonObject ?: return null
        val bvid = data.str("bvid").ifBlank { return null }
        val baseTitle = data.str("title").trim().ifBlank { "B站视频_$bvid" }
        val pages = (data["pages"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val pageObj = pages.getOrNull(pageNum - 1) ?: pages.firstOrNull()

        val cid = pageObj?.longVal("cid") ?: data.longVal("cid") ?: return null
        val partTitle = pageObj?.str("part").orEmpty().trim()
        val fullTitle = if (pages.size > 1 && partTitle.isNotBlank() && partTitle != baseTitle) {
            "$baseTitle (P$pageNum: $partTitle)"
        } else {
            baseTitle
        }

        val owner = data["owner"] as? JsonObject
        val stat = data["stat"] as? JsonObject
        val dim = (pageObj?.get("dimension") as? JsonObject) ?: (data["dimension"] as? JsonObject)
        val desc = data.str("desc").trim().takeUnless { it == "-" }.orEmpty()

        return BiliViewMeta(
            bvid = bvid,
            cid = cid,
            fullTitle = fullTitle,
            description = desc,
            authorName = owner?.str("name").orEmpty().ifBlank { "UP主" },
            authorAvatar = owner?.str("face").orEmpty(),
            coverUrl = data.str("pic"),
            durationSec = pageObj?.longVal("duration") ?: data.longVal("duration") ?: 0L,
            width = dim?.intVal("width") ?: 0,
            height = dim?.intVal("height") ?: 0,
            likeCount = stat?.longVal("like") ?: 0L,
            replyCount = stat?.longVal("reply") ?: 0L,
            shareCount = stat?.longVal("share") ?: 0L,
        )
    }

    internal data class PlayUrlParseResult(
        val actualQuality: Int,
        val acceptQualities: List<Int>,
        val option: VideoQualityOption?,
    )

    internal fun parsePlayUrlJson(
        rawJson: String,
        fallbackWidth: Int,
        fallbackHeight: Int,
    ): PlayUrlParseResult {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val data = root["data"] as? JsonObject ?: return PlayUrlParseResult(0, emptyList(), null)
        val actualQn = data.intVal("quality") ?: 0
        val acceptQualities = (data["accept_quality"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
            .orEmpty()
        val acceptDescs = (data["accept_description"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .orEmpty()

        val durl = (data["durl"] as? JsonArray)?.firstOrNull() as? JsonObject
            ?: return PlayUrlParseResult(actualQn, acceptQualities, null)
        val mainUrl = normalizeHttps(durl.str("url"))
        if (mainUrl.isBlank()) return PlayUrlParseResult(actualQn, acceptQualities, null)

        val backups = (durl["backup_url"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?.map { normalizeHttps(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val sizeBytes = durl.longVal("size") ?: 0L

        val descIdx = acceptQualities.indexOf(actualQn)
        val apiLabel = if (descIdx in acceptDescs.indices) acceptDescs[descIdx] else qnLabel(actualQn)
        val (estW, estH) = estimateDimensions(actualQn, fallbackWidth, fallbackHeight)

        val option = VideoQualityOption(
            id = "qn_$actualQn",
            label = apiLabel,
            resolutionText = if (estW > 0 && estH > 0) "${estW}×${estH}" else qnShortRes(actualQn),
            width = estW,
            height = estH,
            fileSizeBytes = sizeBytes,
            url = mainUrl,
            backupUrls = backups,
        )
        return PlayUrlParseResult(actualQn, acceptQualities, option)
    }

    private fun fetchPlayUrlJson(bvid: String, cid: Long, qn: Int, cookie: String): String {
        val url = "https://api.bilibili.com/x/player/playurl" +
            "?bvid=$bvid&cid=$cid&qn=$qn&fnval=1&platform=html5&high_quality=1"
        return httpGet(url, cookie)
    }

    private fun resolveRedirect(url: String): String {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                resp.request.url.toString()
            }
        }.getOrDefault(url)
    }

    private fun httpGet(url: String, cookie: String): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://www.bilibili.com/")
            .header("Accept", "application/json,text/plain,*/*")
        if (cookie.isNotBlank()) {
            val normalizedCookie = if (cookie.contains("=")) cookie.trim() else "SESSDATA=${cookie.trim()}"
            builder.header("Cookie", normalizedCookie)
        }
        client.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("B站请求失败 (HTTP ${resp.code})")
            return resp.body?.string() ?: throw IllegalStateException("B站响应为空")
        }
    }

    private fun qnLabel(qn: Int): String = when (qn) {
        116 -> "1080P 60帧"
        112 -> "1080P+ 高码率"
        80 -> "1080P 高清"
        64 -> "720P 高清"
        32 -> "480P 清晰"
        16 -> "360P 流畅"
        else -> "高清 MP4"
    }

    private fun qnShortRes(qn: Int): String = when (qn) {
        116, 112, 80 -> "1080P"
        64 -> "720P"
        32 -> "480P"
        16 -> "360P"
        else -> "MP4"
    }

    private fun estimateDimensions(qn: Int, origW: Int, origH: Int): Pair<Int, Int> {
        val targetShort = when (qn) {
            116, 112, 80 -> 1080
            64 -> 720
            32 -> 480
            16 -> 360
            else -> return origW to origH
        }
        if (origW <= 0 || origH <= 0) {
            return (targetShort * 16 / 9) to targetShort
        }
        val ratio = maxOf(origW, origH).toDouble() / minOf(origW, origH).toDouble()
        val targetLong = (targetShort * ratio).toInt()
        return if (origW >= origH) targetLong to targetShort else targetShort to targetLong
    }

    private fun normalizeHttps(url: String): String {
        val t = url.trim()
        return when {
            t.startsWith("//") -> "https:$t"
            t.startsWith("http://") -> t.replaceFirst("http://", "https://")
            else -> t
        }
    }

    private fun sanitizeFileName(title: String, bvid: String): String {
        val cleaned = title
            .replace(Regex("[\\\\/:*?\"<>|#\\n\\r\\t]"), "_")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("_+"), "_")
            .trim(' ', '.', '_')
            .take(56)
        return cleaned.ifBlank { "Lucent_Bili_$bvid" }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.longVal(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.intVal(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    companion object {
        private val URL_REGEX = Regex("https?://[^\\s<>\"'\\u4E00-\\u9FFF]+", RegexOption.IGNORE_CASE)
        private val BVID_REGEX = Regex("BV[0-9A-Za-z]{10}")
        private val AID_REGEX = Regex("(?:av|aid=)(\\d{4,15})", RegexOption.IGNORE_CASE)
        private val PAGE_REGEX = Regex("[?&]p=(\\d+)", RegexOption.IGNORE_CASE)
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
