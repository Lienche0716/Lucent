package com.lienche.lucent

import com.lienche.lucent.data.DouyinParser
import com.lienche.lucent.data.GitHubUpdateManager
import com.lienche.lucent.data.MediaPlatform
import com.lienche.lucent.data.MediaType
import com.lienche.lucent.data.UnifiedMediaParser
import com.lienche.lucent.data.XiaohongshuParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DouyinParserUnitTest {

    private val douyinParser = DouyinParser()
    private val xhsParser = XiaohongshuParser()
    private val unifiedParser = UnifiedMediaParser(douyinParser, xhsParser)

    @Test
    fun extractShareUrl_parsesMessyDouyinShareText() {
        val shareText = "5.89 复制打开抖音，看看【极光摄影的作品】液态玻璃美学展示 https://v.douyin.com/iR8xK2Ab/ 02/14 p@q.rS"
        val url = douyinParser.extractShareUrl(shareText)
        assertEquals("https://v.douyin.com/iR8xK2Ab/", url)
        assertEquals(MediaPlatform.DOUYIN, unifiedParser.detectPlatform(shareText))
    }

    @Test
    fun extractShareUrl_parsesXiaohongshuShareText() {
        val shareText = "74 【极简玻璃建筑摄影 - 旅拍日记 | 小红书 - 你的生活兴趣社区】 😆 AbC123 😆 http://xhslink.com/a/K9mP2xQ4zW8b"
        val url = xhsParser.extractShareUrl(shareText)
        assertEquals("http://xhslink.com/a/K9mP2xQ4zW8b", url)
        assertEquals(MediaPlatform.XIAOHONGSHU, unifiedParser.detectPlatform(shareText))
    }

    @Test
    fun extractAwemeId_handlesVideoNoteSlidesAndModalId() {
        assertEquals(
            "7456789012345678901",
            douyinParser.extractAwemeId("https://www.iesdouyin.com/share/video/7456789012345678901/?region=CN"),
        )
        assertEquals(
            "7456789012345678902",
            douyinParser.extractAwemeId("https://www.douyin.com/jingxuan?modal_id=7456789012345678902"),
        )
        assertEquals(
            "7456789012345678903",
            douyinParser.extractAwemeId("https://www.iesdouyin.com/share/slides/7456789012345678903/"),
        )
    }

    @Test
    fun toWatermarkFreeUrl_replacesPlayWmWithPlay() {
        val wm = "http://aweme.snssdk.com/aweme/v1/playwm/?video_id=v0200fg10000abc&ratio=720p"
        val clean = douyinParser.toWatermarkFreeUrl(wm)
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

        val jsonStr = douyinParser.extractRouterDataJson(sampleHtml)
        assertNotNull(jsonStr)

        val media = douyinParser.parseRouterDataJson(
            routerJson = jsonStr!!,
            awemeId = "7499999999999999999",
            originalUrl = "https://v.douyin.com/demo/",
            resolvedUrl = "https://www.iesdouyin.com/share/video/7499999999999999999/",
            userAgent = "TestUA",
            preferHdStream = true,
            engineUsed = "直连引擎 (SSR)",
        )
        assertNotNull(media)
        assertEquals(MediaPlatform.DOUYIN, media!!.platform)
        assertEquals(MediaType.VIDEO, media.type)
        assertEquals("光影旅人", media.authorName)
        assertEquals("0:18", media.durationLabel)
        assertTrue(media.videoUrl.contains("/play/"))
        assertTrue(!media.videoUrl.contains("playwm"))
    }

    @Test
    fun parseXiaohongshuDesktopVideo_extractsOriginVideoKey() {
        val sampleHtml = """
            <html><script>window.__INITIAL_STATE__={
              "note": {
                "noteDetailMap": {
                  "676abc1234567890": {
                    "note": {
                      "noteId": "676abc1234567890",
                      "type": "video",
                      "title": "冬日雪山延时摄影",
                      "desc": "无滤镜实拍",
                      "emptyField": undefined,
                      "user": {
                        "nickname": "山野光影",
                        "avatar": "https:\u002F\u002Fsns-avatar-qc.xhscdn.com\u002Fava.jpg"
                      },
                      "interactInfo": {
                        "likedCount": "1.2万",
                        "commentCount": "356",
                        "shareCount": "89"
                      },
                      "imageList": [
                        { "fileId": "1040g00831covertoken" }
                      ],
                      "video": {
                        "capa": { "duration": 24 },
                        "consumer": { "originVideoKey": "stream\u002F140\u002Fmaster_no_wm.mp4" },
                        "media": {
                          "video": { "width": 1080, "height": 1920 },
                          "stream": {
                            "h264": [
                              {
                                "height": 1080,
                                "videoBitrate": 4200,
                                "masterUrl": "https:\u002F\u002Fsns-video-qc.xhscdn.com\u002Fstream.mp4"
                              }
                            ]
                          }
                        }
                      }
                    }
                  }
                }
              }
            };</script></html>
        """.trimIndent()

        val stateJson = xhsParser.extractInitialStateJson(sampleHtml)
        assertNotNull(stateJson)

        val media = xhsParser.parseInitialStateJson(
            rawStateJson = stateJson!!,
            originalUrl = "http://xhslink.com/a/demo",
            resolvedUrl = "https://www.xiaohongshu.com/explore/676abc1234567890?xsec_token=abc",
            userAgent = "TestUA",
            preferHdStream = true,
            engineUsed = "桌面直连引擎",
        )
        assertNotNull(media)
        assertEquals(MediaPlatform.XIAOHONGSHU, media!!.platform)
        assertEquals(MediaType.VIDEO, media.type)
        assertEquals("山野光影", media.authorName)
        assertEquals(12000L, media.likeCount)
        assertEquals("https://sns-video-bd.xhscdn.com/stream/140/master_no_wm.mp4", media.videoUrl)
        assertEquals("https://ci.xiaohongshu.com/1040g00831covertoken?imageView2/format/jpeg", media.coverUrl)
    }

    @Test
    fun parseXiaohongshuMobilePhotoSetAndLivePhoto_extractsCleanImages() {
        val sampleState = """
            {
              "noteData": {
                "data": {
                  "noteData": {
                    "noteId": "677def9876543210",
                    "type": "normal",
                    "title": "极简建筑光影",
                    "desc": "周末打卡",
                    "user": { "nickName": "建筑美学" },
                    "interactInfo": { "likedCount": "2.5k", "commentCount": "45" },
                    "imageList": [
                      {
                        "urlDefault": "http://sns-webpic-qc.xhscdn.com/202612301020/abcdef123456/1040g00831photo1!nd_dft_wlteh_webp_3",
                        "stream": { "h264": [{ "masterUrl": "https://sns-video-qc.xhscdn.com/live1.mp4" }] }
                      },
                      {
                        "fileId": "spectrum/1040g00831photo2"
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val media = xhsParser.parseInitialStateJson(
            rawStateJson = sampleState,
            originalUrl = "http://xhslink.com/a/photo",
            resolvedUrl = "https://www.xiaohongshu.com/discovery/item/677def9876543210",
            userAgent = "TestUA",
            preferHdStream = true,
            engineUsed = "移动直连引擎",
        )
        assertNotNull(media)
        assertEquals(MediaPlatform.XIAOHONGSHU, media!!.platform)
        assertEquals(MediaType.IMAGE_SET, media.type)
        assertEquals(2, media.imageUrls.size)
        assertEquals("https://ci.xiaohongshu.com/1040g00831photo1?imageView2/format/jpeg", media.imageUrls[0])
        assertEquals("https://ci.xiaohongshu.com/spectrum/1040g00831photo2?imageView2/format/jpeg", media.imageUrls[1])
        assertEquals(1, media.livePhotoVideoUrls.size)
        assertEquals(2500L, media.likeCount)
    }

    @Test
    fun parseRouterDataJson_synthesizesMultiQualityTiersFor4KVideo() {
        val sample4k = """
            {
              "loaderData": {
                "video_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [{
                      "aweme_id": "7499999999999999991",
                      "desc": "4K 桌面端深度评测",
                      "author": { "nickname": "K森动画" },
                      "video": {
                        "duration": 351000,
                        "width": 3840,
                        "height": 2160,
                        "play_addr": {
                          "uri": "v0200fg100004kdemo",
                          "width": 3840,
                          "height": 2160,
                          "url_list": ["https://aweme.snssdk.com/aweme/v1/playwm/?video_id=v0200fg100004kdemo"]
                        }
                      }
                    }]
                  }
                }
              }
            }
        """.trimIndent()

        val media = douyinParser.parseRouterDataJson(
            routerJson = sample4k,
            awemeId = "7499999999999999991",
            originalUrl = "https://v.douyin.com/4kdemo/",
            resolvedUrl = "https://www.iesdouyin.com/share/video/7499999999999999991/",
            userAgent = "TestUA",
            preferHdStream = true,
            engineUsed = "直连引擎 (SSR)",
        )
        assertNotNull(media)
        val qualities = media!!.effectiveQualityOptions
        assertTrue(qualities.size >= 4)
        assertEquals("4K 原画", qualities[0].label)
        assertEquals("1080P 超清", qualities[1].label)
        assertEquals("720P 高清", qualities[2].label)
        assertEquals("540P 省流", qualities[3].label)
    }

    @Test
    fun semanticVersionComparison_worksCorrectly() {
        assertTrue(GitHubUpdateManager.compareSemanticVersions("v1.2.0", "1.1.0") > 0)
        assertTrue(GitHubUpdateManager.compareSemanticVersions("v1.1.0", "1.0.0") > 0)
        assertTrue(GitHubUpdateManager.compareSemanticVersions("2.0.0", "1.9.9") > 0)
        assertEquals(0, GitHubUpdateManager.compareSemanticVersions("v1.2.0", "1.2.0"))
        assertTrue(GitHubUpdateManager.compareSemanticVersions("1.1.0", "1.2.0") < 0)
    }
}
