package com.lienche.lucent.data

/**
 * Unified 4-platform parser automatically routing:
 * 抖音 (Douyin) · 小红书 (Xiaohongshu) · B站 (Bilibili) · 微信视频号 (WeChat Channels)
 */
class UnifiedMediaParser(
    private val douyinParser: DouyinParser,
    private val xiaohongshuParser: XiaohongshuParser,
    private val bilibiliParser: BilibiliParser = BilibiliParser(),
    private val weChatChannelsParser: WeChatChannelsParser = WeChatChannelsParser(),
) {
    fun containsSupportedLink(input: String?): Boolean = detectPlatform(input) != null

    fun detectPlatform(input: String?): MediaPlatform? {
        if (input.isNullOrBlank()) return null
        return when {
            weChatChannelsParser.containsWeChatChannelsLink(input) -> MediaPlatform.WECHAT_CHANNELS
            bilibiliParser.containsBilibiliLink(input) -> MediaPlatform.BILIBILI
            xiaohongshuParser.containsXiaohongshuLink(input) -> MediaPlatform.XIAOHONGSHU
            douyinParser.containsDouyinLink(input) -> MediaPlatform.DOUYIN
            else -> null
        }
    }

    suspend fun parse(
        rawInput: String,
        preferHdStream: Boolean = true,
        enableFallbackApis: Boolean = true,
        yuanbaoCookie: String = "",
        bilibiliCookie: String = "",
    ): DouyinMedia {
        return when (detectPlatform(rawInput)) {
            MediaPlatform.WECHAT_CHANNELS -> weChatChannelsParser.parse(
                rawInput = rawInput,
                yuanbaoCookie = yuanbaoCookie,
            )
            MediaPlatform.BILIBILI -> bilibiliParser.parse(
                rawInput = rawInput,
                preferHdStream = preferHdStream,
                bilibiliCookie = bilibiliCookie,
            )
            MediaPlatform.XIAOHONGSHU -> xiaohongshuParser.parse(
                rawInput = rawInput,
                preferHdStream = preferHdStream,
            )
            else -> douyinParser.parse(
                rawInput = rawInput,
                preferHdStream = preferHdStream,
                enableFallbackApis = enableFallbackApis,
            )
        }
    }
}
