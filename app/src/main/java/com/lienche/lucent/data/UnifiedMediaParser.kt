package com.lienche.lucent.data

/**
 * Unified multi-platform parser automatically routing Douyin (抖音) and Xiaohongshu (小红书) links.
 */
class UnifiedMediaParser(
    private val douyinParser: DouyinParser,
    private val xiaohongshuParser: XiaohongshuParser,
) {
    fun containsSupportedLink(input: String?): Boolean {
        return xiaohongshuParser.containsXiaohongshuLink(input) || douyinParser.containsDouyinLink(input)
    }

    fun detectPlatform(input: String?): MediaPlatform? {
        return when {
            xiaohongshuParser.containsXiaohongshuLink(input) -> MediaPlatform.XIAOHONGSHU
            douyinParser.containsDouyinLink(input) -> MediaPlatform.DOUYIN
            else -> null
        }
    }

    suspend fun parse(
        rawInput: String,
        preferHdStream: Boolean = true,
        enableFallbackApis: Boolean = true,
    ): DouyinMedia {
        return if (xiaohongshuParser.containsXiaohongshuLink(rawInput)) {
            xiaohongshuParser.parse(rawInput, preferHdStream = preferHdStream)
        } else {
            douyinParser.parse(
                rawInput = rawInput,
                preferHdStream = preferHdStream,
                enableFallbackApis = enableFallbackApis,
            )
        }
    }
}
