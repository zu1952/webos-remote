import XCTest
@testable import SmartTVRemote

final class YouTubeSearchClientTests: XCTestCase {
    private func jsonDict(_ raw: String) throws -> [String: Any] {
        let data = try XCTUnwrap(raw.data(using: .utf8))
        return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any])
    }

    func testParsesInnerTubeVideoRenderersAndDeduplicates() throws {
        let sample = try jsonDict("""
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
        """)
        let results = YouTubeSearchClient.parseSearchJson(sample)
        XCTAssertEqual(1, results.count)
        let item = try XCTUnwrap(results.first)
        XCTAssertEqual("abc12345", item.videoId)
        XCTAssertEqual("Тестовое видео 4K", item.title)
        XCTAssertEqual("Demo Channel", item.channelName)
        XCTAssertEqual("12:34", item.duration)
        XCTAssertEqual("https://i.ytimg.com/vi/abc12345/hqdefault.jpg", item.thumbnailUrl)
    }

    func testExtractsYtInitialDataFromHtml() {
        let html = #"<html><script>var ytInitialData = {"a":{"b":1}}; var other = 2;</script></html>"#
        XCTAssertEqual(#"{"a":{"b":1}}"#, YouTubeSearchClient.extractYtInitialData(html))
    }

    func testParsesWatchNextPlaylistAndLockupItems() throws {
        let playlistJson = try jsonDict("""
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
                        "lengthText": { "simpleText": "3:15" }
                      }
                    }
                  ]
                }
              }
            }
          }
        }
        """)
        let queue = YouTubeSearchClient.parseWatchNextJson(playlistJson)
        XCTAssertEqual("Джем – Тестовый микс", queue.queueTitle)
        XCTAssertEqual(1, queue.items.count)
        XCTAssertEqual("v1", queue.items[0].videoId)

        let lockupJson = try jsonDict("""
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
                                  { "metadataParts": [ { "text": { "content": "Канал А" } } ] }
                                ]
                              }
                            }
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
        """)
        let secQueue = YouTubeSearchClient.parseWatchNextJson(lockupJson)
        XCTAssertNil(secQueue.queueTitle)
        XCTAssertEqual(2, secQueue.items.count)
        XCTAssertEqual("next_1", secQueue.items[0].videoId)
        XCTAssertEqual("legacy_2", secQueue.items[1].videoId)
    }
}
