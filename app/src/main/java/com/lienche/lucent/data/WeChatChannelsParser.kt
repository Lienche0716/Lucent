package com.lienche.lucent.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/**
 * WeChat Channels (微信视频号) watermark-free parser.
 *
 * Protocol design inspired by ltaoo/wx_channels_download & ga-ven/douyin-wx-video-download (MIT):
 * 1. Normalizes `https://weixin.qq.com/sph/<id>` or `channels.weixin.qq.com/finder-preview/pages/sph?id=<id>`
 *    (and also supports direct `finder.video.qq.com` video stream links without login!)
 * 2. Step 1: Exchanges share URL via user's own authorized `yuanbao.tencent.com` web session
 *    (`POST /api/weixin/get_parse_result`) to obtain authorized `token` (`generalToken`) & `eid` (`exportId`).
 * 3. Step 2: Queries `POST https://channels.weixin.qq.com/finder-preview/api/feed/get_feed_info`
 *    to retrieve rich metadata + multi-tier streams (`原画去标志版`, `H.264 高清版`, `H.265 省流版`) & photo sets!
 */
class WeChatChannelsParser {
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

    private val rng = SecureRandom()

    fun containsWeChatChannelsLink(input: String?): Boolean {
        if (input.isNullOrBlank()) return false
        val lower = input.lowercase()
        return lower.contains("weixin.qq.com/sph/") ||
            lower.contains("channels.weixin.qq.com") ||
            lower.contains("finder.video.qq.com")
    }

    fun extractSphId(input: String): String? {
        val text = input.trim()
        for (regex in SPH_ID_PATTERNS) {
            val found = regex.find(text)?.groupValues?.getOrNull(1)
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    fun extractDirectFinderVideoUrl(input: String): String? {
        return URL_REGEX.findAll(input.trim())
            .map { it.value.trimEnd(',', '.', '，', '。', '；', ';', ')', ']', '}', '"', '\'') }
            .firstOrNull { it.contains("finder.video.qq.com", ignoreCase = true) }
    }

    suspend fun parse(
        rawInput: String,
        yuanbaoCookie: String,
    ): DouyinMedia = withContext(Dispatchers.IO) {
        // Direct finder.video.qq.com CDN link works without any login!
        val directFinderUrl = extractDirectFinderVideoUrl(rawInput)
        if (!directFinderUrl.isNullOrBlank() && extractSphId(rawInput) == null) {
            val rawCleanUrl = stripSnsVideoFlag(directFinderUrl)
            val options = buildList {
                if (rawCleanUrl != directFinderUrl) {
                    add(
                        VideoQualityOption(
                            id = "raw_master",
                            label = "原画无水印",
                            resolutionText = "原始流",
                            url = rawCleanUrl,
                            backupUrls = listOf(directFinderUrl),
                        ),
                    )
                }
                add(
                    VideoQualityOption(
                        id = "default_stream",
                        label = "标准高清流",
                        resolutionText = "直链",
                        url = directFinderUrl,
                    ),
                )
            }
            return@withContext DouyinMedia(
                awemeId = "wx_direct_${System.currentTimeMillis()}",
                originalUrl = directFinderUrl,
                resolvedUrl = directFinderUrl,
                type = MediaType.VIDEO,
                title = "微信视频号直链作品",
                safeFileName = "Lucent_WeChat_${System.currentTimeMillis() % 100_000}",
                platform = MediaPlatform.WECHAT_CHANNELS,
                authorName = "微信视频号",
                videoUrl = options.first().url,
                backupVideoUrls = options.drop(1).map { it.url },
                qualityOptions = options,
                userAgent = DESKTOP_UA,
                engineUsed = "视频号直链",
            )
        }

        val sphId = extractSphId(rawInput)
            ?: throw IllegalArgumentException("未识别到有效的微信视频号链接（需包含 weixin.qq.com/sph/ 或 channels.weixin.qq.com）")

        val shareUrl = "https://weixin.qq.com/sph/$sphId"
        val previewUrl = "https://channels.weixin.qq.com/finder-preview/pages/sph?id=$sphId"

        if (yuanbaoCookie.isBlank()) {
            throw YuanbaoLoginRequiredException(
                "微信视频号官方预览页限制匿名直连，需先登录一次「腾讯元宝」网页端获取你的个人解析授权（仅存本机，几秒即可完成）",
            )
        }

        // Step 1: Exchange share link for authorized generalToken & exportId via Yuanbao API
        val (exportId, generalToken) = requestYuanbaoParseToken(previewUrl, yuanbaoCookie)

        // Step 2: Query WeChat Channels official finder-preview get_feed_info API
        val feedJson = requestChannelsFeedInfo(exportId, generalToken)

        parseFeedInfoJson(
            rawFeedJson = feedJson,
            sphId = sphId,
            originalUrl = shareUrl,
            resolvedUrl = previewUrl,
        ) ?: throw IllegalStateException("未能从微信视频号响应中提取到可下载的媒体流")
    }

    private fun requestYuanbaoParseToken(previewUrl: String, cookie: String): Pair<String, String> {
        val bodyJson = buildJsonObject {
            put("type", "video_channel_url")
            put("url", previewUrl)
            put("scene", 1)
        }.toString()

        val req = Request.Builder()
            .url(YUANBAO_PARSE_URL)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Origin", "https://yuanbao.tencent.com")
            .header("Referer", "https://yuanbao.tencent.com/chat/naQivTmsDa/cf4d0079-ed1b-4c55-a3f3-2ca1379727d1")
            .header("User-Agent", DESKTOP_UA)
            .header("x-agentid", "naQivTmsDa/cf4d0079-ed1b-4c55-a3f3-2ca1379727d1")
            .header("x-instance-id", "5")
            .header("x-language", "zh-CN")
            .header("x-platform", "mac")
            .header("x-requested-with", "XMLHttpRequest")
            .header("x-source", "web")
            .header("x-web-third-source", "main")
            .header("x-webdriver", "0")
            .header("x-webversion", "2.69.0")
            .header("Cookie", cookie.trim())
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(req).execute().use { resp ->
            val respText = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw YuanbaoLoginRequiredException("腾讯元宝登录态已过期或失效，请点击下方按钮重新登录授权")
            }
            if (resp.code !in 200..299) {
                throw IllegalStateException("腾讯元宝解析接口返回 HTTP ${resp.code}")
            }
            val root = runCatching { json.parseToJsonElement(respText).jsonObject }.getOrNull()
                ?: throw IllegalStateException("腾讯元宝返回了非 JSON 响应，请重新登录授权")

            val errObj = root["error"] as? JsonObject
            val errCode = errObj?.str("code").orEmpty().ifBlank { root.str("code") }
            if (errCode in setOf("20000", "20001", "20036", "401", "1001")) {
                throw YuanbaoLoginRequiredException("腾讯元宝登录凭据已失效（$errCode），请重新登录授权")
            }

            val data = root["data"] as? JsonObject
                ?: throw YuanbaoLoginRequiredException("腾讯元宝未返回有效解析数据，请确认已成功登录元宝账号")

            val playableUrl = data.str("playable_url")
            val wxExportId = data.str("wx_export_id")
            val (token, eidFromUrl) = extractTokenAndEid(playableUrl)
            val finalExportId = eidFromUrl.ifBlank { wxExportId }
            if (token.isBlank() || finalExportId.isBlank()) {
                throw IllegalStateException("未能从视频号授权信息中提取到有效播放凭据，请检查链接是否为公开视频号作品")
            }
            return finalExportId to token
        }
    }

    private fun requestChannelsFeedInfo(exportId: String, generalToken: String): String {
        val rid = generateRid()
        val pageUrlEncoded = URLEncoder.encode("https://channels.weixin.qq.com/finder-preview/pages/feed", "UTF-8")
        val apiUrl = "$CHANNELS_FEED_URL?_rid=$rid&_pageUrl=$pageUrlEncoded"
        val referer = "https://channels.weixin.qq.com/finder-preview/pages/feed" +
            "?entry_card_type=48&comment_scene=39&appid=0" +
            "&token=${URLEncoder.encode(generalToken, "UTF-8")}" +
            "&entry_scene=0&eid=${URLEncoder.encode(exportId, "UTF-8")}"

        val bodyJson = buildJsonObject {
            put(
                "baseReq",
                buildJsonObject {
                    put("generalToken", generalToken)
                },
            )
            put("exportId", exportId)
        }.toString()

        val req = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Origin", "https://channels.weixin.qq.com")
            .header("Referer", referer)
            .header("User-Agent", DESKTOP_UA)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(req).execute().use { resp ->
            val respText = resp.body?.string().orEmpty()
            // Note: WeChat Channels endpoint frequently returns HTTP 201 Created on success!
            if (resp.code !in 200..299) {
                throw IllegalStateException("微信视频号接口返回异常 (HTTP ${resp.code})")
            }
            return respText
        }
    }

    internal fun parseFeedInfoJson(
        rawFeedJson: String,
        sphId: String,
        originalUrl: String,
        resolvedUrl: String,
    ): DouyinMedia? {
        val root = json.parseToJsonElement(rawFeedJson).jsonObject
        val topErrCode = root.intVal("errCode") ?: 0
        if (topErrCode != 0) {
            throw IllegalStateException("微信视频号报错 ($topErrCode)：${root.str("errMsg")}")
        }
        val data = root["data"] as? JsonObject ?: return null

        val feedInfo = data["feedInfo"] as? JsonObject ?: return null
        val errMsgObj = feedInfo["errMsg"] as? JsonObject
        if (errMsgObj != null) {
            val type = errMsgObj.intVal("type") ?: 0
            val title = stripHtml(errMsgObj.str("title"))
            val content = stripHtml(errMsgObj.str("content"))
            if (type != 0 || title.isNotBlank() || content.isNotBlank()) {
                val msg = listOf(title, content).filter { it.isNotBlank() }.joinToString("：")
                throw IllegalStateException(msg.ifBlank { "该视频号作品暂不可播放或已被删除" })
            }
        }

        val authorInfo = data["authorInfo"] as? JsonObject
        val authorName = authorInfo?.str("nickname").orEmpty().ifBlank { "视频号创作者" }
        val authorAvatar = normalizeHttps(authorInfo?.str("headImgUrl").orEmpty())

        val desc = stripHtml(feedInfo.str("description")).ifBlank { "微信视频号_$sphId" }
        val coverUrl = normalizeHttps(feedInfo.str("coverUrl"))
        val likeCount = parseChineseCount(feedInfo.str("likeCountFmt"))
        val commentCount = parseChineseCount(feedInfo.str("commentCountFmt"))
        val shareCount = parseChineseCount(feedInfo.str("forwardCountFmt"))

        // Check photo posts (picInfo)
        val picUrls = (feedInfo["picInfo"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.str("url") }
            ?.map { normalizeHttps(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        // Enumerate video quality options (Raw un-flagged H.264 -> H.264 HD -> H.265 Compact)
        val qualityOptions = enumerateStreams(feedInfo)

        if (qualityOptions.isNotEmpty()) {
            val first = qualityOptions.first()
            val allUrls = qualityOptions.flatMap { listOf(it.url) + it.backupUrls }.distinct()
            return DouyinMedia(
                awemeId = "wx_$sphId",
                originalUrl = originalUrl,
                resolvedUrl = resolvedUrl,
                type = MediaType.VIDEO,
                title = desc,
                safeFileName = sanitizeFileName(desc, sphId),
                platform = MediaPlatform.WECHAT_CHANNELS,
                authorName = authorName,
                authorAvatarUrl = authorAvatar,
                coverUrl = coverUrl,
                videoUrl = first.url,
                backupVideoUrls = allUrls.drop(1),
                qualityOptions = qualityOptions,
                width = first.width,
                height = first.height,
                likeCount = likeCount,
                commentCount = commentCount,
                shareCount = shareCount,
                userAgent = DESKTOP_UA,
                engineUsed = "视频号引擎",
            )
        }

        if (picUrls.isNotEmpty()) {
            return DouyinMedia(
                awemeId = "wx_$sphId",
                originalUrl = originalUrl,
                resolvedUrl = resolvedUrl,
                type = MediaType.IMAGE_SET,
                title = desc,
                safeFileName = sanitizeFileName(desc, sphId),
                platform = MediaPlatform.WECHAT_CHANNELS,
                authorName = authorName,
                authorAvatarUrl = authorAvatar,
                coverUrl = coverUrl.ifBlank { picUrls.first() },
                imageUrls = picUrls,
                likeCount = likeCount,
                commentCount = commentCount,
                shareCount = shareCount,
                userAgent = DESKTOP_UA,
                engineUsed = "视频号引擎",
            )
        }

        return null
    }

    internal fun enumerateStreams(feedInfo: JsonObject): List<VideoQualityOption> {
        val options = mutableListOf<VideoQualityOption>()
        val seenUrls = LinkedHashSet<String>()

        fun addOption(id: String, label: String, resText: String, url: String, w: Int = 0, h: Int = 0, size: Long = 0L, backup: List<String> = emptyList()) {
            val clean = normalizeHttps(url)
            if (clean.isBlank() || !seenUrls.add(clean)) return
            options += VideoQualityOption(
                id = id,
                label = label,
                resolutionText = resText,
                width = w,
                height = h,
                fileSizeBytes = size,
                url = clean,
                backupUrls = backup.map { normalizeHttps(it) }.filter { it.isNotBlank() && it != clean },
            )
        }

        val h264Obj = feedInfo["h264VideoInfo"] as? JsonObject
        val h265Obj = feedInfo["h265VideoInfo"] as? JsonObject

        val h264Url = pickVideoUrl(h264Obj)
        if (h264Url.isNotBlank()) {
            val rawMaster = stripSnsVideoFlag(h264Url)
            if (rawMaster != h264Url) {
                addOption(
                    id = "wx_raw_h264",
                    label = "原画无水印",
                    resText = "H.264 原始流",
                    url = rawMaster,
                    backup = listOf(h264Url),
                )
            }
            addOption(
                id = "wx_h264",
                label = "H.264 高清版",
                resText = "高兼容性",
                url = h264Url,
            )
        }

        val h265Url = pickVideoUrl(h265Obj)
        if (h265Url.isNotBlank()) {
            addOption(
                id = "wx_h265",
                label = "H.265 省流版",
                resText = "HEVC 省空间",
                url = h265Url,
            )
        }

        val fallbackUrl = pickVideoUrl(feedInfo)
        if (fallbackUrl.isNotBlank()) {
            addOption(
                id = "wx_default",
                label = "默认高清流",
                resText = "MP4",
                url = fallbackUrl,
            )
        }

        return options
    }

    internal fun stripSnsVideoFlag(url: String): String {
        val idx = url.indexOf('?')
        if (idx < 0) return url
        val base = url.substring(0, idx)
        val query = url.substring(idx + 1)
        val filtered = query.split('&').filterNot { param ->
            param.substringBefore('=').equals("X-snsvideoflag", ignoreCase = true)
        }
        return if (filtered.isEmpty()) base else "$base?${filtered.joinToString("&")}"
    }

    internal fun extractTokenAndEid(playableUrl: String): Pair<String, String> {
        val qIdx = playableUrl.indexOf('?')
        if (qIdx < 0) return "" to ""
        val query = playableUrl.substring(qIdx + 1).substringBefore('#')
        var token = ""
        var eid = ""
        for (part in query.split('&')) {
            val kv = part.split('=', limit = 2)
            if (kv.size != 2) continue
            val k = kv[0]
            val v = runCatching { URLDecoder.decode(kv[1], "UTF-8") }.getOrDefault(kv[1])
            when (k) {
                "token" -> token = v
                "eid" -> eid = v
            }
        }
        return token to eid
    }

    private fun pickVideoUrl(obj: JsonObject?): String {
        if (obj == null) return ""
        return obj.str("videoUrl").ifBlank {
            obj.str("url").ifBlank { obj.str("mediaUrl") }
        }.trim()
    }

    private fun generateRid(): String {
        val ts = (System.currentTimeMillis() / 1000L).toString(16)
        val hex = StringBuilder(8)
        repeat(8) { hex.append("0123456789abcdef"[rng.nextInt(16)]) }
        return "$ts-$hex"
    }

    private fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&nbsp;", " ")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun parseChineseCount(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim().replace("+", "").replace(",", "")
        return when {
            cleaned.endsWith("亿") -> ((cleaned.dropLast(1).toDoubleOrNull() ?: 0.0) * 100_000_000.0).toLong()
            cleaned.endsWith("万") || cleaned.endsWith("w", ignoreCase = true) ->
                ((cleaned.dropLast(1).toDoubleOrNull() ?: 0.0) * 10_000.0).toLong()
            cleaned.endsWith("千") || cleaned.endsWith("k", ignoreCase = true) ->
                ((cleaned.dropLast(1).toDoubleOrNull() ?: 0.0) * 1_000.0).toLong()
            else -> cleaned.toLongOrNull() ?: 0L
        }
    }

    private fun normalizeHttps(url: String): String {
        val t = url.trim()
        return when {
            t.startsWith("//") -> "https:$t"
            t.startsWith("http://") -> t.replaceFirst("http://", "https://")
            else -> t
        }
    }

    private fun sanitizeFileName(desc: String, sphId: String): String {
        val cleaned = desc
            .replace(Regex("[\\\\/:*?\"<>|#\\n\\r\\t]"), "_")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("_+"), "_")
            .trim(' ', '.', '_')
            .take(56)
        return cleaned.ifBlank { "Lucent_WeChat_$sphId" }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.intVal(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    class YuanbaoLoginRequiredException(message: String) : IllegalStateException(message)

    companion object {
        private const val YUANBAO_PARSE_URL = "https://yuanbao.tencent.com/api/weixin/get_parse_result"
        private const val CHANNELS_FEED_URL = "https://channels.weixin.qq.com/finder-preview/api/feed/get_feed_info"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val URL_REGEX = Regex("https?://[^\\s<>\"'\\u4E00-\\u9FFF]+", RegexOption.IGNORE_CASE)
        private val SPH_ID_PATTERNS = listOf(
            Regex("weixin\\.qq\\.com/sph/([A-Za-z0-9_-]{6,64})", RegexOption.IGNORE_CASE),
            Regex("channels\\.weixin\\.qq\\.com/finder-preview/pages/sph\\?[^#\\s]*?\\bid=([A-Za-z0-9_-]{6,64})", RegexOption.IGNORE_CASE),
        )
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36"
    }
}
