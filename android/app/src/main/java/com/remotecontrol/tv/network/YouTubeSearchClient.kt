package com.remotecontrol.tv.network

import com.remotecontrol.tv.core.i18n.AppLocaleManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class YouTubeVideoItem(
    val videoId: String,
    val title: String,
    val channelName: String,
    val duration: String,
    val thumbnailUrl: String
)

data class YouTubeQueueResult(
    val queueTitle: String? = null,
    val items: List<YouTubeVideoItem> = emptyList()
)

object YouTubeSearchClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun search(query: String): List<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()

        val innerTubeResults = runCatching { searchViaInnerTube(clean) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
            .orEmpty()
        if (innerTubeResults.isNotEmpty()) {
            return@withContext innerTubeResults
        }

        searchViaHtmlFallback(clean)
    }

    suspend fun fetchUpNextQueue(
        videoId: String,
        playlistId: String? = null
    ): YouTubeQueueResult = withContext(Dispatchers.IO) {
        val cleanVideoId = videoId.trim()
        if (cleanVideoId.isEmpty()) return@withContext YouTubeQueueResult()
        val cleanPlaylistId = playlistId?.trim()?.takeIf { it.isNotEmpty() }

        if (cleanPlaylistId != null) {
            val playlistQueue = runCatching {
                fetchWatchNextInternal(cleanVideoId, cleanPlaylistId)
            }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (playlistQueue != null && playlistQueue.items.isNotEmpty()) {
                return@withContext playlistQueue
            }
        }

        fetchWatchNextInternal(cleanVideoId, null)
    }

    private fun buildInnerTubeWebContext(): JSONObject {
        return JSONObject().put(
            "client",
            JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", "2.20250101.00.00")
                .put("hl", AppLocaleManager.youtubeHl())
                .put("gl", AppLocaleManager.youtubeGl())
        )
    }

    private fun acceptLanguageHeader(): String = AppLocaleManager.acceptLanguageHeader()

    private fun fetchWatchNextInternal(videoId: String, playlistId: String?): YouTubeQueueResult {
        val bodyJson = JSONObject()
            .put("context", buildInnerTubeWebContext())
            .put("videoId", videoId)
        if (!playlistId.isNullOrBlank()) {
            bodyJson.put("playlistId", playlistId)
        }

        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept-Language", acceptLanguageHeader())
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val raw = resp.body?.string() ?: return YouTubeQueueResult()
            return parseWatchNextJson(JSONObject(raw))
        }
    }

    private fun searchViaInnerTube(query: String): List<YouTubeVideoItem> {
        val bodyJson = JSONObject()
            .put("context", buildInnerTubeWebContext())
            .put("query", query)

        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept-Language", acceptLanguageHeader())
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val raw = resp.body?.string() ?: return emptyList()
            return parseSearchJson(JSONObject(raw))
        }
    }

    private fun searchViaHtmlFallback(query: String): List<YouTubeVideoItem> {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val hl = AppLocaleManager.youtubeHl()
        val req = Request.Builder()
            .url("https://www.youtube.com/results?search_query=$encoded&hl=$hl")
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept-Language", acceptLanguageHeader())
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string() ?: return emptyList()
            val jsonText = extractYtInitialData(html) ?: return emptyList()
            return parseSearchJson(JSONObject(jsonText))
        }
    }

    fun extractYtInitialData(html: String): String? {
        val marker = "var ytInitialData = "
        val startIdx = html.indexOf(marker)
        if (startIdx == -1) return null
        val jsonStart = startIdx + marker.length
        var depth = 0
        var inString = false
        var escaped = false
        for (i in jsonStart until html.length) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return html.substring(jsonStart, i + 1)
                    }
                }
            }
        }
        return null
    }

    fun parseSearchJson(root: JSONObject): List<YouTubeVideoItem> {
        val collected = linkedMapOf<String, YouTubeVideoItem>()
        collectVideoRenderers(root, collected)
        return collected.values.take(20)
    }

    private fun collectVideoRenderers(node: Any?, out: MutableMap<String, YouTubeVideoItem>) {
        if (out.size >= 20 || node == null) return
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("videoRenderer")
                if (renderer != null) {
                    parseVideoRenderer(renderer)?.let { item ->
                        out.putIfAbsent(item.videoId, item)
                    }
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < 20) {
                    val key = keys.next()
                    if (key == "videoRenderer") continue
                    collectVideoRenderers(node.opt(key), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= 20) break
                    collectVideoRenderers(node.opt(i), out)
                }
            }
        }
    }

    private fun parseVideoRenderer(renderer: JSONObject): YouTubeVideoItem? =
        parseStandardVideoItem(
            renderer = renderer,
            bylineKeys = listOf("ownerText", "longBylineText"),
            fallbackThumbVariant = "mqdefault"
        )

    private fun parseStandardVideoItem(
        renderer: JSONObject,
        bylineKeys: List<String> = listOf("shortBylineText", "longBylineText"),
        fallbackThumbVariant: String = "mqdefault"
    ): YouTubeVideoItem? {
        val videoId = renderer.optString("videoId").trim()
        if (videoId.isEmpty()) return null
        val title = readTextField(renderer.optJSONObject("title")).trim()
        if (title.isEmpty()) return null

        val channel = bylineKeys.asSequence()
            .map { readTextField(renderer.optJSONObject(it)) }
            .firstOrNull { it.isNotBlank() }
            ?: "YouTube"
        val duration = readTextField(renderer.optJSONObject("lengthText"))
        val thumb = renderer.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?.let { arr ->
                if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null
            }
            ?.takeIf { it.startsWith("http") }
            ?: "https://i.ytimg.com/vi/$videoId/$fallbackThumbVariant.jpg"

        return YouTubeVideoItem(
            videoId = videoId,
            title = title,
            channelName = channel,
            duration = duration,
            thumbnailUrl = thumb
        )
    }

    fun parseWatchNextJson(root: JSONObject): YouTubeQueueResult {
        val twoColumn = root.optJSONObject("contents")
            ?.optJSONObject("twoColumnWatchNextResults")
            ?: return YouTubeQueueResult()

        val playlistObj = twoColumn.optJSONObject("playlist")?.optJSONObject("playlist")
        if (playlistObj != null) {
            val playlistTitle = readTextField(playlistObj.optJSONObject("title"))
                .ifBlank { playlistObj.optString("title").trim() }
                .takeIf { it.isNotBlank() }
            val contents = playlistObj.optJSONArray("contents")
            if (contents != null && contents.length() > 0) {
                val items = linkedMapOf<String, YouTubeVideoItem>()
                for (i in 0 until contents.length()) {
                    if (items.size >= 25) break
                    val panel = contents.optJSONObject(i)?.optJSONObject("playlistPanelVideoRenderer") ?: continue
                    parseStandardVideoItem(panel)?.let { item ->
                        items.putIfAbsent(item.videoId, item)
                    }
                }
                if (items.isNotEmpty()) {
                    return YouTubeQueueResult(
                        queueTitle = playlistTitle,
                        items = items.values.toList()
                    )
                }
            }
        }

        val secondaryResults = twoColumn.optJSONObject("secondaryResults")
            ?.optJSONObject("secondaryResults")
            ?.optJSONArray("results")
            ?: return YouTubeQueueResult()

        val upNextItems = linkedMapOf<String, YouTubeVideoItem>()
        for (i in 0 until secondaryResults.length()) {
            if (upNextItems.size >= 20) break
            val entry = secondaryResults.optJSONObject(i) ?: continue
            val item = entry.optJSONObject("lockupViewModel")?.let(::parseLockupVideoModel)
                ?: entry.optJSONObject("compactVideoRenderer")?.let { parseStandardVideoItem(it) }
                ?: continue
            upNextItems.putIfAbsent(item.videoId, item)
        }
        return YouTubeQueueResult(
            queueTitle = null,
            items = upNextItems.values.toList()
        )
    }

    private fun parseLockupVideoModel(lockup: JSONObject): YouTubeVideoItem? {
        val contentType = lockup.optString("contentType").trim()
        if (contentType.isNotEmpty() && contentType != "LOCKUP_CONTENT_TYPE_VIDEO") {
            return null
        }
        val videoId = lockup.optString("contentId").trim()
        if (videoId.isEmpty()) return null

        val metadataVm = lockup.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
        val title = metadataVm?.optJSONObject("title")?.optString("content")?.trim().orEmpty()
        if (title.isEmpty()) return null

        val channel = metadataVm
            ?.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
            ?.optJSONObject(0)
            ?.optJSONArray("metadataParts")
            ?.optJSONObject(0)
            ?.optJSONObject("text")
            ?.optString("content")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "YouTube"

        val thumbVm = lockup.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")
        val thumb = thumbVm
            ?.optJSONObject("image")
            ?.optJSONArray("sources")
            ?.let { arr ->
                if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null
            }
            ?.takeIf { it.startsWith("http") }
            ?: "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"

        val duration = extractBadgeText(thumbVm?.optJSONArray("overlays"))

        return YouTubeVideoItem(
            videoId = videoId,
            title = title,
            channelName = channel,
            duration = duration,
            thumbnailUrl = thumb
        )
    }

    private fun extractBadgeText(overlays: JSONArray?): String {
        if (overlays == null) return ""
        for (i in 0 until overlays.length()) {
            val badges = overlays.optJSONObject(i)
                ?.optJSONObject("thumbnailBottomOverlayViewModel")
                ?.optJSONArray("badges") ?: continue
            for (j in 0 until badges.length()) {
                val badge = badges.optJSONObject(j)?.optJSONObject("thumbnailBadgeViewModel") ?: continue
                val text = badge.optString("text").trim()
                if (text.isNotEmpty()) return text
            }
        }
        return ""
    }

    private fun readTextField(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
}
