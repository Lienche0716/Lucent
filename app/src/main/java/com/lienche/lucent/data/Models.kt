package com.lienche.lucent.data

import com.lienche.lucent.BuildConfig
import com.lienche.lucent.ui.theme.ThemeMode
import com.lienche.lucent.ui.theme.WallpaperStyle
import kotlinx.serialization.Serializable

@Serializable
enum class MediaPlatform(val displayName: String, val referer: String) {
    DOUYIN("抖音", "https://www.douyin.com/"),
    XIAOHONGSHU("小红书", "https://www.xiaohongshu.com/"),
    BILIBILI("B站", "https://www.bilibili.com/"),
    WECHAT_CHANNELS("视频号", "https://channels.weixin.qq.com/"),
}

@Serializable
enum class MediaType {
    VIDEO,
    IMAGE_SET,
}

@Serializable
data class VideoQualityOption(
    val id: String,
    val label: String,
    val resolutionText: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val url: String,
    val backupUrls: List<String> = emptyList(),
) {
    val subLabel: String
        get() = buildList {
            if (resolutionText.isNotBlank()) add(resolutionText)
            if (fileSizeBytes > 0L) add(formatFileSize(fileSizeBytes))
        }.joinToString(" · ")
}

@Serializable
data class DouyinMedia(
    val awemeId: String,
    val originalUrl: String,
    val resolvedUrl: String,
    val type: MediaType,
    val title: String,
    val description: String = "",
    val safeFileName: String,
    val platform: MediaPlatform = MediaPlatform.DOUYIN,
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val coverUrl: String = "",
    val videoUrl: String = "",
    val backupVideoUrls: List<String> = emptyList(),
    val qualityOptions: List<VideoQualityOption> = emptyList(),
    val imageUrls: List<String> = emptyList(),
    val backupImageUrls: List<String> = emptyList(),
    val livePhotoVideoUrls: List<String> = emptyList(),
    val musicTitle: String = "",
    val musicUrl: String = "",
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val shareCount: Long = 0L,
    val userAgent: String = "",
    val engineUsed: String = "直连引擎",
    val parsedAtMillis: Long = System.currentTimeMillis(),
) {
    val effectiveQualityOptions: List<VideoQualityOption>
        get() = if (qualityOptions.isNotEmpty()) {
            qualityOptions
        } else if (type == MediaType.VIDEO && videoUrl.isNotBlank()) {
            listOf(
                VideoQualityOption(
                    id = "original",
                    label = qualityTierLabel(width, height),
                    resolutionText = if (width > 0 && height > 0) "${width}×${height}" else "",
                    width = width,
                    height = height,
                    url = videoUrl,
                    backupUrls = backupVideoUrls,
                ),
            )
        } else {
            emptyList()
        }

    val resolutionLabel: String
        get() = when {
            width > 0 && height > 0 -> "${minOf(width, height)}p · ${width}×${height}"
            else -> if (type == MediaType.VIDEO) "高清无水印" else "${imageUrls.size} 张无水印原图"
        }

    val durationLabel: String
        get() {
            if (durationMs <= 0L) return ""
            val totalSec = (durationMs / 1000L).toInt()
            val m = totalSec / 60
            val s = totalSec % 60
            return "%d:%02d".format(m, s)
        }

    /**
     * Full copy-ready caption combining title and description (when distinct).
     */
    val fullCaption: String
        get() {
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            return when {
                cleanTitle.isNotBlank() && cleanDesc.isNotBlank() && !cleanTitle.contains(cleanDesc) && !cleanDesc.startsWith(cleanTitle) ->
                    "$cleanTitle\n\n$cleanDesc"
                cleanDesc.isNotBlank() && cleanDesc.length > cleanTitle.length -> cleanDesc
                else -> cleanTitle
            }
        }

    /**
     * Whether the caption contains #hashtags (enables optional "去话题复制" shortcut).
     */
    val hasHashtags: Boolean
        get() = HASHTAG_REGEX.containsMatchIn(fullCaption)

    /**
     * Clean copyable caption with #hashtag tokens stripped.
     */
    val captionWithoutHashtags: String
        get() = fullCaption
            .replace(HASHTAG_REGEX, "")
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
}

private val HASHTAG_REGEX = Regex("#[^#\\s\\n]+#?")

fun qualityTierLabel(width: Int, height: Int): String {
    val shortEdge = if (width > 0 && height > 0) minOf(width, height) else 0
    return when {
        shortEdge >= 2100 -> "4K 原画"
        shortEdge >= 1400 -> "2K 臻彩"
        shortEdge >= 1000 -> "1080P 超清"
        shortEdge >= 700 -> "720P 高清"
        shortEdge >= 480 -> "540P 流畅"
        shortEdge > 0 -> "${shortEdge}P"
        else -> "原画无水印"
    }
}

@Serializable
data class HistoryRecord(
    val media: DouyinMedia,
    val savedToGallery: Boolean = false,
    val savedPathHint: String = "",
    val savedAtMillis: Long = 0L,
)

@Serializable
data class AppSettings(
    val themeModeName: String = ThemeMode.DARK.name,
    val wallpaperStyleName: String = WallpaperStyle.ABYSSAL_SILK.name,
    val autoClipboardDetect: Boolean = true,
    val preferHdStream: Boolean = true,
    val enableFallbackApis: Boolean = true,
    val chromaticDispersion: Boolean = true,
    val refractionStrength: Float = 1.0f,
    val githubOwner: String = BuildConfig.GITHUB_OWNER,
    val githubRepo: String = BuildConfig.GITHUB_REPO,
    val autoCheckUpdates: Boolean = true,
    val useGithubMirror: Boolean = true,
    val githubMirrorPrefix: String = "https://gh-proxy.com/",
    val yuanbaoCookie: String = "",
    val bilibiliCookie: String = "",
) {
    val themeMode: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == themeModeName } ?: ThemeMode.DARK

    val wallpaperStyle: WallpaperStyle
        get() = WallpaperStyle.entries.firstOrNull { it.name == wallpaperStyleName } ?: WallpaperStyle.ABYSSAL_SILK

    val hasYuanbaoAuth: Boolean
        get() = yuanbaoCookie.isNotBlank()

    val hasBilibiliAuth: Boolean
        get() = bilibiliCookie.isNotBlank()
}

@Serializable
data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val htmlUrl: String,
    val sourceChannel: String = "GitHub",
)

fun formatCompactCount(count: Long): String {
    return when {
        count >= 100_000_000L -> String.format("%.1f亿", count / 100_000_000.0)
        count >= 10_000L -> String.format("%.1fw", count / 10_000.0)
        count >= 1_000L -> String.format("%.1fk", count / 1_000.0)
        else -> count.toString()
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "未知大小"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format("%.2f GB", bytes / gb)
        bytes >= mb -> String.format("%.1f MB", bytes / mb)
        bytes >= kb -> String.format("%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}
