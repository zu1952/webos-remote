package com.remotecontrol.tv.network

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeSearchClientTest {

    @Test
    fun parsesInnerTubeVideoRenderersAndDeduplicates() {
        val sample = JSONObject(
            """
            {
              "contents": {
                "twoColumnSearchResultsRenderer": {
                  "primaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "videoRenderer": {
                                  "videoId": "abc12345",
                                  "title": { "runs": [ { "text": "Тестовое видео 4K" } ] },
                                  "ownerText": { "runs": [ { "text": "Demo Channel" } ] },
                                  "lengthText": { "simpleText": "12:34" },
                                  "thumbnail": {
                                    "thumbnails": [
                                      { "url": "https://i.ytimg.com/vi/abc12345/hqdefault.jpg" }
                                    ]
                                  }
                                }
                              },
                              {
                                "videoRenderer": {
                                  "videoId": "abc12345",
                                  "title": { "runs": [ { "text": "Duplicate" } ] }
                                }
                              },
                              {
                                "promotedSparklesWebRenderer": {
                                  "title": { "simpleText": "Ad" }
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
            """.trimIndent()
        )

        val results = YouTubeSearchClient.parseSearchJson(sample)
        assertEquals(1, results.size)
        val item = results.first()
        assertEquals("abc12345", item.videoId)
        assertEquals("Тестовое видео 4K", item.title)
        assertEquals("Demo Channel", item.channelName)
        assertEquals("12:34", item.duration)
        assertEquals("https://i.ytimg.com/vi/abc12345/hqdefault.jpg", item.thumbnailUrl)
    }

    @Test
    fun extractsYtInitialDataFromHtml() {
        val html = "<html><script>var ytInitialData = {\"a\":{\"b\":1}}; var other = 2;</script></html>"
        assertEquals("{\"a\":{\"b\":1}}", YouTubeSearchClient.extractYtInitialData(html))
    }

    @Test
    fun parsesWatchNextPlaylistPanelQueue() {
        val sample = JSONObject(
            """
            {
              "contents": {
                "twoColumnWatchNextResults": {
                  "playlist": {
                    "playlist": {
                      "title": "Джем – Тестовый микс",
                      "contents": [
                        {
                          "playlistPanelVideoRenderer": {
                            "videoId": "v1",
                            "title": { "simpleText": "Первый трек" },
                            "shortBylineText": { "runs": [ { "text": "Artist One" } ] },
                            "lengthText": { "simpleText": "3:15" },
                            "thumbnail": { "thumbnails": [ { "url": "https://i.ytimg.com/vi/v1/mqdefault.jpg" } ] }
                          }
                        },
                        {
                          "playlistPanelVideoRenderer": {
                            "videoId": "v2",
                            "title": { "runs": [ { "text": "Второй трек" } ] },
                            "longBylineText": { "runs": [ { "text": "Artist Two" } ] },
                            "lengthText": { "simpleText": "4:20" }
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
            """.trimIndent()
        )

        val queue = YouTubeSearchClient.parseWatchNextJson(sample)
        assertEquals("Джем – Тестовый микс", queue.queueTitle)
        assertEquals(2, queue.items.size)
        assertEquals("v1", queue.items[0].videoId)
        assertEquals("Первый трек", queue.items[0].title)
        assertEquals("Artist One", queue.items[0].channelName)
        assertEquals("3:15", queue.items[0].duration)
        assertEquals("v2", queue.items[1].videoId)
        assertEquals("Второй трек", queue.items[1].title)
        assertEquals("Artist Two", queue.items[1].channelName)
    }

    @Test
    fun parsesWatchNextSecondaryLockupAndLegacyCompactVideos() {
        val sample = JSONObject(
            """
            {
              "contents": {
                "twoColumnWatchNextResults": {
                  "secondaryResults": {
                    "secondaryResults": {
                      "results": [
                        {
                          "lockupViewModel": {
                            "contentId": "next_1",
                            "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                            "metadata": {
                              "lockupMetadataViewModel": {
                                "title": { "content": "Следующий ролик" },
                                "metadata": {
                                  "contentMetadataViewModel": {
                                    "metadataRows": [
                                      {
                                        "metadataParts": [
                                          { "text": { "content": "Канал А" } }
                                        ]
                                      }
                                    ]
                                  }
                                }
                              }
                            },
                            "contentImage": {
                              "thumbnailViewModel": {
                                "image": {
                                  "sources": [
                                    { "url": "https://i.ytimg.com/vi/next_1/hqdefault.jpg" }
                                  ]
                                },
                                "overlays": [
                                  {
                                    "thumbnailBottomOverlayViewModel": {
                                      "badges": [
                                        { "thumbnailBadgeViewModel": { "text": "10:05" } }
                                      ]
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        },
                        {
                          "lockupViewModel": {
                            "contentId": "RD_SKIP",
                            "contentType": "LOCKUP_CONTENT_TYPE_PLAYLIST",
                            "metadata": {
                              "lockupMetadataViewModel": {
                                "title": { "content": "Джем-плейлист" }
                              }
                            }
                          }
                        },
                        {
                          "compactVideoRenderer": {
                            "videoId": "legacy_2",
                            "title": { "simpleText": "Старый формат" },
                            "shortBylineText": { "runs": [ { "text": "Канал Б" } ] },
                            "lengthText": { "simpleText": "5:00" }
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
            """.trimIndent()
        )

        val queue = YouTubeSearchClient.parseWatchNextJson(sample)
        assertEquals(null, queue.queueTitle)
        assertEquals(2, queue.items.size)
        assertEquals("next_1", queue.items[0].videoId)
        assertEquals("Следующий ролик", queue.items[0].title)
        assertEquals("Канал А", queue.items[0].channelName)
        assertEquals("10:05", queue.items[0].duration)
        assertEquals("https://i.ytimg.com/vi/next_1/hqdefault.jpg", queue.items[0].thumbnailUrl)
        assertEquals("legacy_2", queue.items[1].videoId)
        assertEquals("Старый формат", queue.items[1].title)
    }
}
