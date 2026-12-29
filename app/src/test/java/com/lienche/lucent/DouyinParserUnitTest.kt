package com.lienche.lucent

import com.lienche.lucent.data.DouyinParser
import com.lienche.lucent.data.GitHubUpdateManager
import com.lienche.lucent.data.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DouyinParserUnitTest {

    private val parser = DouyinParser()

    @Test
    fun extractShareUrl_parsesMessyDouyinShareText() {
        val shareText = "5.89 复制打开抖音，看看【极光摄影的作品】液态玻璃美学展示 https://v.douyin.com/iR8xK2Ab/ 02/14 p@q.rS"
        val url = parser.extractShareUrl(shareText)
        assertEquals("https://v.douyin.com/iR8xK2Ab/", url)
    }

    @Test
    fun extractShareUrl_handlesDirectAwemeId() {
        val url = parser.extractShareUrl("7456789012345678901")
        assertEquals("https://www.iesdouyin.com/share/video/7456789012345678901/", url)
    }

    @Test
    fun extractAwemeId_handlesVideoNoteSlidesAndModalId() {
        assertEquals(
            "7456789012345678901",
            parser.extractAwemeId("https://www.iesdouyin.com/share/video/7456789012345678901/?region=CN"),
        )
        assertEquals(
            "7456789012345678902",
            parser.extractAwemeId("https://www.douyin.com/jingxuan?modal_id=7456789012345678902"),
        )
        assertEquals(
            "7456789012345678903",
            parser.extractAwemeId("https://www.iesdouyin.com/share/slides/7456789012345678903/"),
        )
    }

    @Test
    fun toWatermarkFreeUrl_replacesPlayWmWithPlay() {
        val wm = "http://aweme.snssdk.com/aweme/v1/playwm/?video_id=v0200fg10000abc&ratio=720p"
        val clean = parser.toWatermarkFreeUrl(wm)
        assertEquals("https://aweme.snssdk.com/aweme/v1/play/?video_id=v0200fg10000abc&ratio=720p", clean)
    }

    @Test
    fun parseRouterDataJson_extractsHdVideoAndMetadata() {
        val sampleHtml = """
            <html><body><script>
            window._ROUTER_DATA = {
              "loaderData": {
                "video_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [{
                      "aweme_id": "7499999999999999999",
                      "desc": "清晨海边日出 #风景",
                      "author": {
                        "nickname": "光影旅人",
                        "avatar_thumb": { "url_list": ["https://p3.douyinpic.com/avatar.jpeg"] }
                      },
                      "statistics": { "digg_count": 125400, "comment_count": 3200, "share_count": 980 },
                      "music": { "title": "Ocean Breeze", "play_url": { "url_list": ["https://sf.douyin.com/bgm.mp3"] } },
                      "video": {
                        "duration": 18500,
                        "width": 1080,
                        "height": 1920,
                        "cover": { "url_list": ["https://p3.douyinpic.com/cover.jpeg"] },
                        "play_addr": {
                          "uri": "v0200fg10000hd",
                          "width": 1080,
                          "height": 1920,
                          "url_list": ["https://aweme.snssdk.com/aweme/v1/playwm/?video_id=v0200fg10000hd"]
                        }
                      }
                    }]
                  }
                }
              }
            };
            </script></body></html>
        """.trimIndent()

        val jsonStr = parser.extractRouterDataJson(sampleHtml)
        assertNotNull(jsonStr)

        val media = parser.parseRouterDataJson(
            routerJson = jsonStr!!,
            awemeId = "7499999999999999999",
            originalUrl = "https://v.douyin.com/demo/",
            resolvedUrl = "https://www.iesdouyin.com/share/video/7499999999999999999/",
            userAgent = "TestUA",
            preferHdStream = true,
            engineUsed = "直连引擎 (SSR)",
        )
        assertNotNull(media)
        assertEquals(MediaType.VIDEO, media!!.type)
        assertEquals("光影旅人", media.authorName)
        assertEquals("清晨海边日出 #风景", media.title)
        assertEquals(125400L, media.likeCount)
        assertEquals("0:18", media.durationLabel)
        assertTrue(media.videoUrl.contains("/play/"))
        assertTrue(!media.videoUrl.contains("playwm"))
    }

    @Test
    fun parseRouterDataJson_extractsPhotoCarousel() {
        val sampleJson = """
            {
              "loaderData": {
                "note_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [{
                      "aweme_id": "7488888888888888888",
                      "desc": "秋日胶片图文集",
                      "author": { "nickname": "胶片日记" },
                      "images": [
                        { "url_list": ["https://p3.douyinpic.com/img1.webp", "https://p3.douyinpic.com/img1.jpeg"] },
                        { "url_list": ["https://p3.douyinpic.com/img2.jpeg"] }
                      ]
                    }]
                  }
                }
              }
            }
        """.trimIndent()

        val media = parser.parseRouterDataJson(
            routerJson = sampleJson,
            awemeId = "7488888888888888888",
            originalUrl = "https://v.douyin.com/note/",
            resolvedUrl = "https://www.iesdouyin.com/share/slides/7488888888888888888/",
            userAgent = "TestUA",
            preferHdStream = true,
            engineUsed = "直连引擎 (SSR)",
        )
        assertNotNull(media)
        assertEquals(MediaType.IMAGE_SET, media!!.type)
        assertEquals(2, media.imageUrls.size)
        assertEquals("https://p3.douyinpic.com/img1.jpeg", media.imageUrls[0])
    }

    @Test
    fun semanticVersionComparison_worksCorrectly() {
        assertTrue(GitHubUpdateManager.compareSemanticVersions("v1.0.1", "1.0.0") > 0)
        assertTrue(GitHubUpdateManager.compareSemanticVersions("v1.2.0", "1.1.9") > 0)
        assertTrue(GitHubUpdateManager.compareSemanticVersions("2.0.0", "1.9.9") > 0)
        assertEquals(0, GitHubUpdateManager.compareSemanticVersions("v1.0.0", "1.0.0"))
        assertTrue(GitHubUpdateManager.compareSemanticVersions("1.0.0", "1.0.1") < 0)
    }
}
