package com.lienche.lucent

import com.lienche.lucent.data.BilibiliParser
import com.lienche.lucent.data.DouyinMedia
import com.lienche.lucent.data.DouyinParser
import com.lienche.lucent.data.GitHubUpdateManager
import com.lienche.lucent.data.MediaPlatform
import com.lienche.lucent.data.MediaType
import com.lienche.lucent.data.UnifiedMediaParser
import com.lienche.lucent.data.WeChatChannelsParser
import com.lienche.lucent.data.XiaohongshuParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DouyinParserUnitTest {

    private val douyinParser = DouyinParser()
    private val xhsParser = XiaohongshuParser()
    private val biliParser = BilibiliParser()
    private val wxParser = WeChatChannelsParser()
    private val unifiedParser = UnifiedMediaParser(douyinParser, xhsParser, biliParser, wxParser)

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
    fun parseBilibiliShareTextAndJson_extractsMultiQualityMp4() {
        val share = "【液态玻璃动效解析-哔哩哔哩】 https://b23.tv/abc123X"
        assertEquals(MediaPlatform.BILIBILI, unifiedParser.detectPlatform(share))
        assertEquals("https://b23.tv/abc123X", biliParser.extractShareUrl(share))
        assertEquals("BV1GJ411x7h7", biliParser.extractBvid("https://www.bilibili.com/video/BV1GJ411x7h7/?p=2"))
        assertEquals(2, biliParser.extractPageNumber("https://www.bilibili.com/video/BV1GJ411x7h7/?p=2"))

        val viewJson = """
            {
              "code": 0,
              "data": {
                "bvid": "BV1GJ411x7h7",
                "cid": 137649199,
                "title": "液态玻璃设计精讲",
                "pic": "http://i0.hdslb.com/bfs/archive/cover.jpg",
                "duration": 212,
                "owner": { "name": "设计实验室", "face": "https://i0.hdslb.com/face.jpg" },
                "stat": { "like": 45600, "reply": 1200, "share": 890 },
                "dimension": { "width": 1920, "height": 1080 }
              }
            }
        """.trimIndent()
        val meta = biliParser.parseViewJson(viewJson, 1)
        assertNotNull(meta)
        assertEquals("BV1GJ411x7h7", meta!!.bvid)
        assertEquals("设计实验室", meta.authorName)

        val playJson = """
            {
              "code": 0,
              "data": {
                "quality": 64,
                "accept_quality": [64, 16],
                "accept_description": ["高清 720P", "流畅 360P"],
                "durl": [{
                  "size": 51973319,
                  "url": "https://upos-sz-mirrorcos.bilivideo.com/demo720.mp4",
                  "backup_url": ["https://upos-sz-mirrorhw.bilivideo.com/demo720.mp4"]
                }]
              }
            }
        """.trimIndent()
        val playRes = biliParser.parsePlayUrlJson(playJson, 1920, 1080)
        assertEquals(64, playRes.actualQuality)
        assertNotNull(playRes.option)
        assertEquals("高清 720P", playRes.option!!.label)
        assertEquals(51973319L, playRes.option!!.fileSizeBytes)
    }

    @Test
    fun parseWeChatChannelsLinkAndFeedJson_extractsRawH264AndH265() {
        val share = "快来看看这个精彩视频 https://weixin.qq.com/sph/A6e7uGh8J8 微信视频号"
        assertEquals(MediaPlatform.WECHAT_CHANNELS, unifiedParser.detectPlatform(share))
        assertEquals("A6e7uGh8J8", wxParser.extractSphId(share))

        val (token, eid) = wxParser.extractTokenAndEid(
            "https://channels.weixin.qq.com/finder-preview/pages/feed?token=TOK123&eid=export%2FUzFfBgAA",
        )
        assertEquals("TOK123", token)
        assertEquals("export/UzFfBgAA", eid)

        val feedJson = """
            {
              "errCode": 0,
              "data": {
                "authorInfo": {
                  "nickname": "光影纪实",
                  "headImgUrl": "https://wx.qlogo.cn/head/0"
                },
                "feedInfo": {
                  "description": "城市夜景航拍<br/>#延时摄影",
                  "coverUrl": "https://finder.video.qq.com/cover.jpg",
                  "likeCountFmt": "1.5万",
                  "commentCountFmt": "210",
                  "forwardCountFmt": "88",
                  "h264VideoInfo": {
                    "videoUrl": "https://finder.video.qq.com/251/stodownload?token=AAA&X-snsvideoflag=xWT111&sign=S1"
                  },
                  "h265VideoInfo": {
                    "videoUrl": "https://finder.video.qq.com/251/stodownload?token=BBB&X-snsvideoflag=xWT113&sign=S2"
                  },
                  "errMsg": { "type": 0 }
                }
              }
            }
        """.trimIndent()
        val media = wxParser.parseFeedInfoJson(
            rawFeedJson = feedJson,
            sphId = "A6e7uGh8J8",
            originalUrl = "https://weixin.qq.com/sph/A6e7uGh8J8",
            resolvedUrl = "https://channels.weixin.qq.com/finder-preview/pages/sph?id=A6e7uGh8J8",
        )
        assertNotNull(media)
        assertEquals(MediaPlatform.WECHAT_CHANNELS, media!!.platform)
        assertEquals(MediaType.VIDEO, media.type)
        assertEquals("光影纪实", media.authorName)
        assertEquals(15000L, media.likeCount)
        assertEquals(3, media.effectiveQualityOptions.size)
        assertEquals("原画无水印", media.effectiveQualityOptions[0].label)
        assertTrue(!media.effectiveQualityOptions[0].url.contains("X-snsvideoflag"))
        assertEquals("H.264 高清版", media.effectiveQualityOptions[1].label)
        assertEquals("H.265 省流版", media.effectiveQualityOptions[2].label)
    }

    @Test
    fun captionCleaningAndHashtagStripping_workAcrossPlatforms() {
        // Xiaohongshu [话题] tag cleanup
        assertEquals(
            "周末咖啡探店 #上海咖啡 #胶片摄影",
            xhsParser.cleanXhsHashtags("周末咖啡探店 #上海咖啡[话题]# #胶片摄影[话题]#"),
        )

        // Bilibili title + description combination
        val biliViewJson = """
            {
              "code": 0,
              "data": {
                "bvid": "BV1GJ411x7h7",
                "cid": 137649199,
                "title": "液态玻璃动效教程",
                "desc": "完整工程见评论区\n#Android #Compose",
                "pic": "https://i0.hdslb.com/cover.jpg",
                "duration": 180,
                "owner": { "name": "设计实验室" }
              }
            }
        """.trimIndent()
        val meta = biliParser.parseViewJson(biliViewJson, 1)
        assertNotNull(meta)
        assertEquals("完整工程见评论区\n#Android #Compose", meta!!.description)

        val media = DouyinMedia(
            awemeId = "bili_test",
            originalUrl = "https://b23.tv/demo",
            resolvedUrl = "https://www.bilibili.com/video/BV1GJ411x7h7",
            type = MediaType.VIDEO,
            title = meta.fullTitle,
            description = meta.description,
            safeFileName = "demo",
            platform = MediaPlatform.BILIBILI,
        )
        assertEquals("液态玻璃动效教程\n\n完整工程见评论区\n#Android #Compose", media.fullCaption)
        assertTrue(media.hasHashtags)
        assertEquals("液态玻璃动效教程\n\n完整工程见评论区", media.captionWithoutHashtags)
    }

    @Test
    fun semanticVersionComparison_worksCorrectly() {
        assertTrue(GitHubUpdateManager.compareSemanticVersions("v1.4.0", "1.3.0") > 0)
        assertTrue(GitHubUpdateManager.compareSemanticVersions("v1.3.0", "1.2.0") > 0)
        assertTrue(GitHubUpdateManager.compareSemanticVersions("v1.2.0", "1.1.0") > 0)
        assertTrue(GitHubUpdateManager.compareSemanticVersions("2.0.0", "1.9.9") > 0)
        assertEquals(0, GitHubUpdateManager.compareSemanticVersions("v1.4.0", "1.4.0"))
        assertTrue(GitHubUpdateManager.compareSemanticVersions("1.3.0", "1.4.0") < 0)
    }
}
