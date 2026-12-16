package com.remotecontrol.tv.network

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class DialYouTubeInfo(
    val state: String,
    val screenId: String?,
    val loungeToken: String?,
    val brand: String? = null,
    val model: String? = null,
    val hasObfuscatedId: Boolean = false,
    val dialAppUrl: String? = null
)

data class YouTubePairedScreen(
    val screenId: String,
    val loungeToken: String? = null,
    val name: String? = null
)

data class YouTubeNowPlaying(
    val videoId: String?,
    val title: String?,
    val channelName: String?,
    val isPlaying: Boolean?,
    val listId: String? = null,
    val queueVideoIds: List<String> = emptyList(),
    val upNextVideoId: String? = null
)

sealed class LoungeEvent {
    data class Session(
        val sid: String? = null,
        val gsessionid: String? = null,
        val aid: Long? = null
    ) : LoungeEvent()

    data class NowPlaying(
        val videoId: String?,
        val state: String?,
        val aid: Long? = null,
        val listId: String? = null,
        val videoIds: List<String> = emptyList(),
        val currentIndex: Int? = null,
        val currentTimeSec: Double? = null
    ) : LoungeEvent()

    data class PlaylistModified(
        val videoId: String? = null,
        val listId: String? = null,
        val videoIds: List<String> = emptyList(),
        val currentIndex: Int? = null,
        val aid: Long? = null
    ) : LoungeEvent()

    data class AutoplayUpNext(
        val videoId: String?,
        val aid: Long? = null
    ) : LoungeEvent()

    data class StateChange(
        val state: String?,
        val aid: Long? = null,
        val currentTimeSec: Double? = null
    ) : LoungeEvent()
}

data class LoungeQueueState(
    val videoId: String? = null,
    val listId: String? = null,
    val queueVideoIds: List<String> = emptyList(),
    val upNextVideoId: String? = null,
    val hasActiveRemoteQueue: Boolean = false,
    val remoteQueueIds: List<String> = emptyList(),
    val lastPromotedPlaylistKey: String? = null
)

data class PlaylistPromotionRequest(
    val videoId: String,
    val listId: String,
    val currentIndex: Int? = null,
    val currentTimeSec: Int = 0
)

data class LoungeStateReduction(
    val state: LoungeQueueState,
    val promotePlaylist: PlaylistPromotionRequest? = null
)

object YouTubeLoungeClient {

    private const val TAG = "YouTubeLoungeClient"
    private const val CLIENT_NAME = "webOS Remote"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val shortClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val longPollClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    private val metadataCache = ConcurrentHashMap<String, Pair<String, String>>()

    private class ActiveLoungeSession(
        val clientUuid: String,
        val token: String,
        val sid: String,
        val gsessionid: String,
        @Volatile var lastAid: Long = 0L,
        @Volatile var lastKnownTimeSec: Double = 0.0,
        @Volatile var lastTimeUpdatedAtMs: Long = System.currentTimeMillis(),
        @Volatile var isPlaying: Boolean = false,
        @Volatile var hasActiveRemoteQueue: Boolean = false,
        @Volatile var remoteQueueIds: List<String> = emptyList(),
        @Volatile var remoteQueueDirtyFromCommand: Boolean = false,
        val ridCounter: AtomicInteger = AtomicInteger(1),
        val ofsCounter: AtomicInteger = AtomicInteger(0)
    ) {
        fun estimatedCurrentTimeSec(nowMs: Long = System.currentTimeMillis()): Int {
            val base = lastKnownTimeSec.coerceAtLeast(0.0)
            val elapsedSec = if (isPlaying) {
                ((nowMs - lastTimeUpdatedAtMs).coerceAtLeast(0L) / 1000.0)
            } else {
                0.0
            }
            return (base + elapsedSec).toInt().coerceAtLeast(0)
        }
    }

    @Volatile
    private var activeSession: ActiveLoungeSession? = null

    fun isSessionActive(): Boolean = activeSession != null

    fun isRealPlaylistId(listId: String?): Boolean {
        val clean = listId?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        return !clean.startsWith("RQ", ignoreCase = true)
    }

    fun sliceQueueFromCurrent(
        videoIds: List<String>,
        currentVideoId: String?,
        limit: Int = 20
    ): List<String> {
        val cleaned = videoIds.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanCurrent = currentVideoId?.trim()?.takeIf { it.isNotEmpty() }
        val fromCurrent = if (cleanCurrent != null) {
            val idx = cleaned.lastIndexOf(cleanCurrent)
            if (idx >= 0) cleaned.subList(idx, cleaned.size) else cleaned
        } else {
            cleaned
        }
        val unique = fromCurrent.distinct()
        return if (cleanCurrent != null && cleanCurrent !in unique) {
            (listOf(cleanCurrent) + unique).take(limit)
        } else {
            unique.take(limit)
        }
    }

    fun buildSetPlaylistByListIdParams(
        videoId: String,
        listId: String,
        currentIndex: Int? = null,
        currentTimeSec: Int = 0
    ): LinkedHashMap<String, String> = linkedMapOf<String, String>().apply {
        put("videoId", videoId.trim())
        put("listId", listId.trim())
        if (currentIndex != null && currentIndex >= 0) {
            put("currentIndex", currentIndex.toString())
        }
        put("currentTime", currentTimeSec.coerceAtLeast(0).toString())
    }

    fun reduceQueueState(
        prev: LoungeQueueState,
        event: LoungeEvent
    ): LoungeStateReduction {
        return when (event) {
            is LoungeEvent.NowPlaying -> {
                val rawVideoId = event.videoId?.trim()?.takeIf { it.isNotEmpty() }
                if (rawVideoId == null) {
                    LoungeStateReduction(LoungeQueueState())
                } else {
                    val videoChanged = rawVideoId != prev.videoId
                    val nextListId = event.listId?.trim()?.takeIf { it.isNotEmpty() }
                        ?: if (videoChanged) null else prev.listId
                    val listChanged = nextListId != prev.listId
                    val realPlaylist = isRealPlaylistId(nextListId)
                    val staleRemoteOverlap = realPlaylist &&
                        prev.hasActiveRemoteQueue &&
                        event.videoIds.size >= 2 &&
                        (event.videoIds == prev.remoteQueueIds ||
                            (rawVideoId !in event.videoIds && event.videoIds.any { it in prev.remoteQueueIds }))
                    val promotionKey = if (nextListId != null) "$nextListId|$rawVideoId" else null
                    val withinStartWindow = (event.currentTimeSec ?: 0.0) <= 5.0
                    val shouldPromote = prev.hasActiveRemoteQueue &&
                        realPlaylist &&
                        (listChanged || staleRemoteOverlap) &&
                        withinStartWindow &&
                        promotionKey != prev.lastPromotedPlaylistKey

                    val nextQueueIds = when {
                        shouldPromote || staleRemoteOverlap -> emptyList()
                        event.videoIds.isNotEmpty() -> event.videoIds
                        listChanged -> emptyList()
                        videoChanged && prev.queueVideoIds.isNotEmpty() && rawVideoId !in prev.queueVideoIds -> emptyList()
                        else -> prev.queueVideoIds
                    }

                    val nextUpNext = if (
                        listChanged ||
                        prev.upNextVideoId == rawVideoId ||
                        (videoChanged && rawVideoId !in nextQueueIds)
                    ) {
                        null
                    } else {
                        prev.upNextVideoId
                    }

                    val nextHasRemoteQueue: Boolean
                    val nextRemoteQueueIds: List<String>
                    val nextPromotedKey: String?
                    when {
                        shouldPromote -> {
                            nextHasRemoteQueue = false
                            nextRemoteQueueIds = emptyList()
                            nextPromotedKey = promotionKey
                        }
                        !realPlaylist && nextQueueIds.size >= 2 -> {
                            nextHasRemoteQueue = true
                            nextRemoteQueueIds = nextQueueIds
                            nextPromotedKey = prev.lastPromotedPlaylistKey
                        }
                        realPlaylist -> {
                            nextHasRemoteQueue = false
                            nextRemoteQueueIds = emptyList()
                            nextPromotedKey = prev.lastPromotedPlaylistKey
                        }
                        else -> {
                            nextHasRemoteQueue = prev.hasActiveRemoteQueue && nextQueueIds.size >= 2
                            nextRemoteQueueIds = if (nextHasRemoteQueue) prev.remoteQueueIds else emptyList()
                            nextPromotedKey = prev.lastPromotedPlaylistKey
                        }
                    }

                    val promoteReq = if (shouldPromote && nextListId != null) {
                        PlaylistPromotionRequest(
                            videoId = rawVideoId,
                            listId = nextListId,
                            currentIndex = event.currentIndex,
                            currentTimeSec = (event.currentTimeSec?.toInt() ?: 0).coerceAtLeast(0)
                        )
                    } else {
                        null
                    }

                    LoungeStateReduction(
                        state = LoungeQueueState(
                            videoId = rawVideoId,
                            listId = nextListId,
                            queueVideoIds = nextQueueIds,
                            upNextVideoId = nextUpNext,
                            hasActiveRemoteQueue = nextHasRemoteQueue,
                            remoteQueueIds = nextRemoteQueueIds,
                            lastPromotedPlaylistKey = nextPromotedKey
                        ),
                        promotePlaylist = promoteReq
                    )
                }
            }

            is LoungeEvent.PlaylistModified -> {
                val rawVideoId = event.videoId?.trim()?.takeIf { it.isNotEmpty() } ?: prev.videoId
                val nextListId = event.listId?.trim()?.takeIf { it.isNotEmpty() } ?: prev.listId
                val listChanged = event.listId != null && nextListId != prev.listId
                val realPlaylist = isRealPlaylistId(nextListId)
                val staleRemoteOverlap = realPlaylist &&
                    prev.hasActiveRemoteQueue &&
                    event.videoIds.size >= 2 &&
                    (event.videoIds == prev.remoteQueueIds ||
                        (rawVideoId != null && rawVideoId !in event.videoIds && event.videoIds.any { it in prev.remoteQueueIds }))
                val promotionKey = if (nextListId != null && rawVideoId != null) "$nextListId|$rawVideoId" else null
                val shouldPromote = prev.hasActiveRemoteQueue &&
                    realPlaylist &&
                    rawVideoId != null &&
                    (listChanged || staleRemoteOverlap) &&
                    promotionKey != prev.lastPromotedPlaylistKey

                val nextQueueIds = when {
                    shouldPromote || staleRemoteOverlap -> emptyList()
                    event.videoIds.isNotEmpty() -> event.videoIds
                    listChanged -> emptyList()
                    else -> prev.queueVideoIds
                }

                val nextUpNext = if (listChanged || (rawVideoId != null && prev.upNextVideoId == rawVideoId)) {
                    null
                } else {
                    prev.upNextVideoId
                }

                val nextHasRemoteQueue: Boolean
                val nextRemoteQueueIds: List<String>
                val nextPromotedKey: String?
                when {
                    shouldPromote -> {
                        nextHasRemoteQueue = false
                        nextRemoteQueueIds = emptyList()
                        nextPromotedKey = promotionKey
                    }
                    !realPlaylist && nextQueueIds.size >= 2 -> {
                        nextHasRemoteQueue = true
                        nextRemoteQueueIds = nextQueueIds
                        nextPromotedKey = prev.lastPromotedPlaylistKey
                    }
                    realPlaylist -> {
                        nextHasRemoteQueue = false
                        nextRemoteQueueIds = emptyList()
                        nextPromotedKey = prev.lastPromotedPlaylistKey
                    }
                    else -> {
                        nextHasRemoteQueue = prev.hasActiveRemoteQueue && nextQueueIds.size >= 2
                        nextRemoteQueueIds = if (nextHasRemoteQueue) prev.remoteQueueIds else emptyList()
                        nextPromotedKey = prev.lastPromotedPlaylistKey
                    }
                }

                val promoteReq = if (shouldPromote && nextListId != null && rawVideoId != null) {
                    PlaylistPromotionRequest(
                        videoId = rawVideoId,
                        listId = nextListId,
                        currentIndex = event.currentIndex,
                        currentTimeSec = 0
                    )
                } else {
                    null
                }

                LoungeStateReduction(
                    state = prev.copy(
                        videoId = rawVideoId,
                        listId = nextListId,
                        queueVideoIds = nextQueueIds,
                        upNextVideoId = nextUpNext,
                        hasActiveRemoteQueue = nextHasRemoteQueue,
                        remoteQueueIds = nextRemoteQueueIds,
                        lastPromotedPlaylistKey = nextPromotedKey
                    ),
                    promotePlaylist = promoteReq
                )
            }

            is LoungeEvent.AutoplayUpNext -> {
                LoungeStateReduction(prev.copy(upNextVideoId = event.videoId))
            }

            is LoungeEvent.Session, is LoungeEvent.StateChange -> LoungeStateReduction(prev)
        }
    }

    suspend fun sendNextVideo(): Boolean = sendCommand("next")

    suspend fun addVideoToQueue(videoId: String): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        val clean = videoId.trim()
        if (clean.isEmpty()) return@withContext false
        val ok = sendCommandInternal(session, "addVideo", mapOf("videoId" to clean))
        if (ok) {
            session.hasActiveRemoteQueue = true
            session.remoteQueueDirtyFromCommand = true
        }
        ok
    }

    suspend fun insertVideoNext(videoId: String): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        val clean = videoId.trim()
        if (clean.isEmpty()) return@withContext false
        val ok = sendCommandInternal(session, "insertVideo", mapOf("videoId" to clean))
        if (ok) {
            session.hasActiveRemoteQueue = true
            session.remoteQueueDirtyFromCommand = true
        }
        ok
    }

    suspend fun removeVideoFromQueue(videoId: String): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        val clean = videoId.trim()
        if (clean.isEmpty()) return@withContext false
        val ok = sendCommandInternal(session, "removeVideo", mapOf("videoId" to clean))
        if (ok) {
            session.hasActiveRemoteQueue = true
            session.remoteQueueDirtyFromCommand = true
        }
        ok
    }

    suspend fun setPlaylistQueue(
        videoId: String,
        videoIds: List<String>,
        currentIndex: Int,
        currentTimeSec: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        val cleanVideoId = videoId.trim()
        val cleanIds = videoIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanVideoId.isEmpty() || cleanIds.isEmpty()) return@withContext false
        val safeIndex = currentIndex.coerceIn(0, cleanIds.lastIndex)
        val timeSec = (currentTimeSec ?: session.estimatedCurrentTimeSec()).coerceAtLeast(0)
        val ok = sendCommandInternal(
            session = session,
            command = "setPlaylist",
            params = linkedMapOf(
                "videoId" to cleanVideoId,
                "videoIds" to cleanIds.joinToString(","),
                "currentIndex" to safeIndex.toString(),
                "currentTime" to timeSec.toString(),
                "listId" to ""
            )
        )
        if (ok) {
            session.hasActiveRemoteQueue = cleanIds.size >= 2
            session.remoteQueueIds = if (cleanIds.size >= 2) cleanIds else emptyList()
            session.remoteQueueDirtyFromCommand = true
        }
        ok
    }

    suspend fun setPlaylistByListId(
        videoId: String,
        listId: String,
        currentIndex: Int? = null,
        currentTimeSec: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        val cleanVideoId = videoId.trim()
        val cleanListId = listId.trim()
        if (cleanVideoId.isEmpty() || cleanListId.isEmpty()) return@withContext false
        val timeSec = (currentTimeSec ?: session.estimatedCurrentTimeSec()).coerceAtLeast(0)
        val ok = sendCommandInternal(
            session = session,
            command = "setPlaylist",
            params = buildSetPlaylistByListIdParams(
                videoId = cleanVideoId,
                listId = cleanListId,
                currentIndex = currentIndex,
                currentTimeSec = timeSec
            )
        )
        if (ok) {
            session.hasActiveRemoteQueue = false
            session.remoteQueueIds = emptyList()
            session.remoteQueueDirtyFromCommand = true
        }
        ok
    }

    suspend fun playSingleVideo(videoId: String): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        val clean = videoId.trim()
        if (clean.isEmpty()) return@withContext false
        val ok = sendCommandInternal(
            session = session,
            command = "setPlaylist",
            params = linkedMapOf(
                "videoId" to clean,
                "videoIds" to clean,
                "currentIndex" to "0",
                "currentTime" to "0",
                "listId" to ""
            )
        )
        if (ok) {
            session.hasActiveRemoteQueue = false
            session.remoteQueueIds = emptyList()
            session.remoteQueueDirtyFromCommand = true
        }
        ok
    }

    suspend fun clearPlaylist(): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        val ok = sendCommandInternal(session, "clearPlaylist")
        if (ok) {
            session.hasActiveRemoteQueue = false
            session.remoteQueueIds = emptyList()
            session.remoteQueueDirtyFromCommand = true
        }
        ok
    }

    suspend fun sendCommand(
        command: String,
        params: Map<String, String> = emptyMap()
    ): Boolean = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext false
        sendCommandInternal(session, command, params)
    }

    fun buildCommandFormParams(
        ofs: Int,
        command: String,
        params: Map<String, String> = emptyMap()
    ): List<Pair<String, String>> = buildList {
        add("count" to "1")
        add("ofs" to ofs.toString())
        add("req0__sc" to command)
        for ((k, v) in params) {
            add("req0_$k" to v)
        }
    }

    private fun sendCommandInternal(
        session: ActiveLoungeSession,
        command: String,
        params: Map<String, String> = emptyMap()
    ): Boolean {
        return runCatching {
            val reqUrl = buildLoungeBindUrl(
                clientUuid = session.clientUuid,
                token = session.token,
                rid = session.ridCounter.incrementAndGet().toString(),
                sid = session.sid,
                gsessionid = session.gsessionid,
                aid = session.lastAid
            )
            val formBuilder = FormBody.Builder()
            for ((k, v) in buildCommandFormParams(session.ofsCounter.getAndIncrement(), command, params)) {
                formBuilder.add(k, v)
            }
            val body = formBuilder.build()
            val req = Request.Builder()
                .url(reqUrl)
                .header("X-YouTube-LoungeId-Token", session.token)
                .header("Origin", "https://www.youtube.com")
                .header("User-Agent", USER_AGENT)
                .post(body)
                .build()
            shortClient.newCall(req).execute().use { resp ->
                Log.d(TAG, "Lounge cmd $command -> HTTP ${resp.code}")
                resp.isSuccessful
            }
        }.onFailure { err ->
            Log.d(TAG, "Lounge cmd $command error: ${err.message}")
        }.getOrDefault(false)
    }

    fun parseDialXml(xml: String): DialYouTubeInfo? {
        if (xml.isBlank()) return null
        fun extractTag(tag: String): String? {
            val regex = Regex(
                "<(?:[A-Za-z0-9_-]+:)?$tag(?:\\s[^>]*)?>([^<]*)</(?:[A-Za-z0-9_-]+:)?$tag>",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        }

        val state = extractTag("state") ?: return null
        val screenId = extractTag("screenId")
        val loungeToken = extractTag("loungeToken")
        val brand = extractTag("brand")
        val model = extractTag("model")
        val hasObfuscatedId = extractTag("oisi") != null || extractTag("yumi") != null
        return DialYouTubeInfo(
            state = state,
            screenId = screenId,
            loungeToken = loungeToken,
            brand = brand,
            model = model,
            hasObfuscatedId = hasObfuscatedId
        )
    }

    fun parsePairedScreenJson(raw: String): YouTubePairedScreen? {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val screen = json.optJSONObject("screen") ?: return null
        val screenId = screen.optString("screenId").trim().takeIf { it.isNotEmpty() } ?: return null
        val loungeToken = screen.optString("loungeToken").trim().takeIf { it.isNotEmpty() }
        val name = screen.optString("name").trim().takeIf { it.isNotEmpty() }
        return YouTubePairedScreen(
            screenId = screenId,
            loungeToken = loungeToken,
            name = name
        )
    }

    private fun fetchScreenByPairingCode(pairingCode: String): YouTubePairedScreen? {
        return runCatching {
            val form = FormBody.Builder()
                .add("pairing_code", pairingCode)
                .build()
            val req = Request.Builder()
                .url("https://www.youtube.com/api/lounge/pairing/get_screen")
                .header("Origin", "https://www.youtube.com")
                .header("User-Agent", USER_AGENT)
                .post(form)
                .build()
            shortClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                Log.d(TAG, "get_screen -> HTTP ${resp.code}, len=${raw.length}")
                if (!resp.isSuccessful) return@use null
                parsePairedScreenJson(raw)
            }
        }.onFailure { err ->
            Log.d(TAG, "get_screen error: ${err.message}")
        }.getOrNull()
    }

    suspend fun pairWithTvCode(pairingCode: String): YouTubePairedScreen? = withContext(Dispatchers.IO) {
        val digits = pairingCode.filter { it.isDigit() }
        if (digits.length < 9) return@withContext null
        fetchScreenByPairingCode(digits)
    }

    suspend fun smoothPairViaDial(dialYouTubeUrl: String): YouTubePairedScreen? = withContext(Dispatchers.IO) {
        val targetUrl = dialYouTubeUrl.trim()
        if (targetUrl.isEmpty()) return@withContext null
        val pairingUuid = UUID.randomUUID().toString()
        val posted = runCatching {
            val body = "pairingCode=$pairingUuid&theme=cl"
                .toRequestBody("text/plain; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(targetUrl)
                .header("Origin", "https://www.youtube.com")
                .header("User-Agent", USER_AGENT)
                .post(body)
                .build()
            shortClient.newCall(req).execute().use { resp ->
                Log.d(TAG, "smoothPairViaDial POST $targetUrl -> HTTP ${resp.code}")
                resp.isSuccessful
            }
        }.onFailure { err ->
            Log.d(TAG, "smoothPairViaDial POST error: ${err.message}")
        }.getOrDefault(false)

        if (!posted) return@withContext null

        val backoffMs = listOf(700L, 1100L, 1600L, 2200L)
        for (waitMs in backoffMs) {
            delay(waitMs)
            if (!currentCoroutineContext().isActive) break
            val paired = fetchScreenByPairingCode(pairingUuid)
            if (paired != null) {
                Log.d(TAG, "smoothPairViaDial resolved permanent screenId")
                return@withContext paired
            }
        }
        null
    }

    fun mapLoungeStateToPlaying(state: String?): Boolean? = when (state?.trim()) {
        "1" -> true
        "2", "0", "-1" -> false
        else -> null
    }

    fun parseOEmbedJson(raw: String): Pair<String, String>? {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val title = json.optString("title").trim()
        if (title.isEmpty()) return null
        val author = json.optString("author_name").trim()
        return title to author
    }

    fun parseBrowserChannelChunks(raw: String): List<LoungeEvent> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val events = mutableListOf<LoungeEvent>()
        var idx = 0
        while (idx < trimmed.length) {
            val start = trimmed.indexOf('[', idx)
            if (start == -1) break
            val end = findMatchingJsonArrayEnd(trimmed, start)
            if (end == -1) break
            val jsonSlice = trimmed.substring(start, end + 1)
            runCatching { JSONArray(jsonSlice) }.getOrNull()?.let { rootArray ->
                extractEventsFromChunkArray(rootArray, events)
            }
            idx = end + 1
        }
        return events
    }

    private fun findMatchingJsonArrayEnd(text: String, start: Int): Int {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val ch = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '[') depth++
                else if (ch == ']') {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return -1
    }

    private fun extractEventsFromChunkArray(root: JSONArray, out: MutableList<LoungeEvent>) {
        if (root.length() == 0) return
        val first = root.opt(0)
        if (first is Number || (first is String && first.toLongOrNull() != null)) {
            if (root.length() == 2 && root.opt(1) is JSONArray) {
                parseEnvelope(root, out)
                return
            }
        }
        for (i in 0 until root.length()) {
            val item = root.optJSONArray(i) ?: continue
            parseEnvelope(item, out)
        }
    }

    private fun parseVideoIdList(raw: String): List<String> =
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    private fun parseEnvelope(envelope: JSONArray, out: MutableList<LoungeEvent>) {
        if (envelope.length() < 2) return
        val aid = when (val idVal = envelope.opt(0)) {
            is Number -> idVal.toLong()
            is String -> idVal.toLongOrNull()
            else -> null
        }
        val payload = envelope.optJSONArray(1) ?: return
        val cmd = payload.optCleanString(0) ?: return
        when (cmd) {
            "c" -> {
                val sid = payload.optCleanString(1)
                out.add(LoungeEvent.Session(sid = sid, aid = aid))
            }
            "S" -> {
                val gsessionid = payload.optCleanString(1)
                out.add(LoungeEvent.Session(gsessionid = gsessionid, aid = aid))
            }
            "nowPlaying" -> {
                val obj = payload.optJSONObject(1) ?: JSONObject()
                val videoId = obj.optCleanString("videoId")
                val state = obj.optCleanString("state")
                val listId = obj.optCleanString("listId")
                val videoIds = parseVideoIdList(obj.optCleanString("videoIds").orEmpty())
                val currentIndex = obj.optCleanString("currentIndex")?.toIntOrNull()
                val currentTimeSec = obj.optCleanString("currentTime")?.toDoubleOrNull()
                out.add(
                    LoungeEvent.NowPlaying(
                        videoId = videoId,
                        state = state,
                        aid = aid,
                        listId = listId,
                        videoIds = videoIds,
                        currentIndex = currentIndex,
                        currentTimeSec = currentTimeSec
                    )
                )
            }
            "playlistModified" -> {
                val obj = payload.optJSONObject(1) ?: JSONObject()
                val videoId = obj.optCleanString("videoId")
                val listId = obj.optCleanString("listId")
                val videoIds = parseVideoIdList(obj.optCleanString("videoIds").orEmpty())
                val currentIndex = obj.optCleanString("currentIndex")?.toIntOrNull()
                out.add(
                    LoungeEvent.PlaylistModified(
                        videoId = videoId,
                        listId = listId,
                        videoIds = videoIds,
                        currentIndex = currentIndex,
                        aid = aid
                    )
                )
            }
            "autoplayUpNext" -> {
                val obj = payload.optJSONObject(1) ?: JSONObject()
                val videoId = obj.optCleanString("videoId")
                out.add(LoungeEvent.AutoplayUpNext(videoId = videoId, aid = aid))
            }
            "onStateChange" -> {
                val obj = payload.optJSONObject(1) ?: JSONObject()
                val state = obj.optCleanString("state")
                val currentTimeSec = obj.optCleanString("currentTime")?.toDoubleOrNull()
                out.add(LoungeEvent.StateChange(state = state, aid = aid, currentTimeSec = currentTimeSec))
            }
            else -> {
                if (aid != null) {
                    out.add(LoungeEvent.Session(aid = aid))
                }
            }
        }
    }

    private fun JSONObject.optCleanString(key: String): String? {
        if (isNull(key)) return null
        val raw = optString(key, "").trim()
        return raw.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    private fun JSONArray.optCleanString(index: Int): String? {
        if (index < 0 || index >= length() || isNull(index)) return null
        val raw = optString(index, "").trim()
        return raw.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    suspend fun fetchDialDeviceInfo(context: Context, tvIp: String): DialYouTubeInfo? =
        discoverDialYouTube(context, tvIp, requireLoungeId = false)

    @Suppress("DEPRECATION")
    suspend fun discoverDialYouTube(
        context: Context,
        tvIp: String,
        requireLoungeId: Boolean = true
    ): DialYouTubeInfo? =
        withContext(Dispatchers.IO) {
            val cleanIp = tvIp.trim()
            if (cleanIp.isEmpty()) return@withContext null

            val appBaseUrls = linkedSetOf<String>()
            val wifiManager =
                context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val multicastLock = wifiManager?.createMulticastLock("RemoteControlDialLock")?.apply {
                setReferenceCounted(false)
                runCatching { acquire() }
            }

            try {
                val locations = linkedSetOf<String>()
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.soTimeout = 350
                    val searchTargets = listOf(
                        "urn:dial-multiscreen-org:service:dial:1",
                        "ssdp:all"
                    )
                    val mcast = InetAddress.getByName("239.255.255.250")
                    val direct = runCatching { InetAddress.getByName(cleanIp) }.getOrNull()
                    for (st in searchTargets) {
                        val query = (
                            "M-SEARCH * HTTP/1.1\r\n" +
                                "HOST: 239.255.255.250:1900\r\n" +
                                "MAN: \"ssdp:discover\"\r\n" +
                                "MX: 1\r\n" +
                                "ST: $st\r\n\r\n"
                            ).toByteArray(Charsets.UTF_8)
                        runCatching { socket.send(DatagramPacket(query, query.size, mcast, 1900)) }
                        if (direct != null) {
                            runCatching { socket.send(DatagramPacket(query, query.size, direct, 1900)) }
                        }
                    }

                    val deadline = System.currentTimeMillis() + 1400L
                    val buf = ByteArray(4096)
                    while (System.currentTimeMillis() < deadline) {
                        val packet = DatagramPacket(buf, buf.size)
                        try {
                            socket.receive(packet)
                            if (packet.address?.hostAddress == cleanIp) {
                                val raw = String(packet.data, 0, packet.length, Charsets.UTF_8)
                                Regex("(?im)^LOCATION:\\s*(.+)$").find(raw)?.groupValues?.getOrNull(1)
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() }
                                    ?.let { locations.add(it) }
                            }
                        } catch (_: SocketTimeoutException) {
                            // Continue until deadline
                        }
                    }
                }
                Log.d(TAG, "DIAL SSDP locations for $cleanIp: $locations")

                for (loc in locations) {
                    try {
                        val req = Request.Builder().url(loc).get().build()
                        withCancellableCall(shortClient.newCall(req)) { call ->
                            call.execute().use { resp ->
                                val appUrl = resp.header("Application-URL")?.trim()?.takeIf { it.isNotEmpty() }
                                Log.d(TAG, "DIAL GET $loc -> HTTP ${resp.code}, Application-URL=$appUrl")
                                appUrl?.let { appBaseUrls.add(it.trimEnd('/')) }
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Throwable) {
                        Log.d(TAG, "DIAL GET $loc failed: ${err.message}")
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                Log.d(TAG, "DIAL SSDP discovery error: ${err.message}")
            } finally {
                if (multicastLock?.isHeld == true) {
                    runCatching { multicastLock.release() }
                }
            }

            val candidateYtUrls = linkedSetOf<String>()
            for (base in appBaseUrls) {
                candidateYtUrls.add("$base/YouTube")
            }
            if (candidateYtUrls.isEmpty()) {
                candidateYtUrls.add("http://$cleanIp:36866/apps/YouTube")
                candidateYtUrls.add("http://$cleanIp:1504/ws/apps/YouTube")
                candidateYtUrls.add("http://$cleanIp:3000/dial/apps/YouTube")
            }
            Log.d(TAG, "Candidate DIAL YouTube URLs: $candidateYtUrls")

            for (ytUrl in candidateYtUrls) {
                val info = try {
                    val req = Request.Builder()
                        .url(ytUrl)
                        .header("Origin", "https://www.youtube.com")
                        .header("User-Agent", USER_AGENT)
                        .get()
                        .build()
                    withCancellableCall(shortClient.newCall(req)) { call ->
                        call.execute().use { resp ->
                            val body = resp.body?.string().orEmpty()
                            Log.d(TAG, "DIAL YouTube $ytUrl -> HTTP ${resp.code}: ${body.take(500)}")
                            if (!resp.isSuccessful) return@use null
                            parseDialXml(body)?.copy(dialAppUrl = ytUrl)
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    Log.d(TAG, "DIAL YouTube $ytUrl failed: ${err.message}")
                    null
                }
                if (info != null) {
                    val hasTargetInfo = if (requireLoungeId) {
                        !info.screenId.isNullOrBlank() || !info.loungeToken.isNullOrBlank()
                    } else {
                        !info.brand.isNullOrBlank() ||
                            !info.model.isNullOrBlank() ||
                            !info.screenId.isNullOrBlank() ||
                            info.hasObfuscatedId ||
                            info.state.equals("running", ignoreCase = true)
                    }
                    if (hasTargetInfo) {
                        return@withContext info
                    }
                }
            }
            null
        }

    suspend fun fetchLoungeToken(screenId: String): String? = withContext(Dispatchers.IO) {
        val clean = screenId.trim()
        if (clean.isEmpty()) return@withContext null
        runCatching {
            val form = FormBody.Builder()
                .add("screen_ids", clean)
                .build()
            val req = Request.Builder()
                .url("https://www.youtube.com/api/lounge/pairing/get_lounge_token_batch")
                .header("Origin", "https://www.youtube.com")
                .header("User-Agent", USER_AGENT)
                .post(form)
                .build()
            shortClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                Log.d(TAG, "fetchLoungeToken -> HTTP ${resp.code}, len=${raw.length}")
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(raw)
                json.optJSONArray("screens")
                    ?.optJSONObject(0)
                    ?.optString("loungeToken")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
        }.onFailure { err ->
            Log.d(TAG, "fetchLoungeToken error: ${err.message}")
        }.getOrNull()
    }

    suspend fun fetchVideoMetadata(videoId: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isEmpty()) return@withContext null
        metadataCache[cleanId]?.let { return@withContext it }
        runCatching {
            val url = "https://www.youtube.com/oembed".toHttpUrl().newBuilder()
                .addQueryParameter("url", "https://www.youtube.com/watch?v=$cleanId")
                .addQueryParameter("format", "json")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            shortClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                Log.d(TAG, "fetchVideoMetadata($cleanId) -> HTTP ${resp.code}")
                if (!resp.isSuccessful) return@use null
                val parsed = parseOEmbedJson(raw)
                if (parsed != null) {
                    metadataCache[cleanId] = parsed
                }
                parsed
            }
        }.onFailure { err ->
            Log.d(TAG, "fetchVideoMetadata($cleanId) error: ${err.message}")
        }.getOrNull()
    }

    private fun buildLoungeBindUrl(
        clientUuid: String,
        token: String,
        rid: String,
        sid: String? = null,
        gsessionid: String? = null,
        aid: Long? = null,
        ci: String? = null
    ): HttpUrl {
        val builder = "https://www.youtube.com/api/lounge/bc/bind".toHttpUrl().newBuilder()
            .addQueryParameter("device", "REMOTE_CONTROL")
            .addQueryParameter("id", clientUuid)
            .addQueryParameter("name", CLIENT_NAME)
            .addQueryParameter("app", "youtube-desktop")
            .addQueryParameter("theme", "cl")
            .addQueryParameter("mdx-version", "3")
            .addQueryParameter("loungeIdToken", token)
            .addQueryParameter("VER", "8")
            .addQueryParameter("v", "2")
            .addQueryParameter("RID", rid)
            .addQueryParameter("CVER", "1")
            .addQueryParameter("TYPE", "xmlhttp")
            .addQueryParameter("t", "1")
        if (sid != null) builder.addQueryParameter("SID", sid)
        if (gsessionid != null) builder.addQueryParameter("gsessionid", gsessionid)
        if (aid != null) builder.addQueryParameter("AID", aid.toString())
        if (ci != null) builder.addQueryParameter("CI", ci)
        return builder.build()
    }

    suspend fun observeYouTube(
        context: Context,
        tvIp: String,
        savedScreenId: String? = null,
        onDialInfo: ((DialYouTubeInfo) -> Unit)? = null,
        onScreenIdResolved: ((String) -> Unit)? = null,
        onScreenIdInvalidated: (() -> Unit)? = null,
        onPairingRequired: ((Boolean) -> Unit)? = null,
        onUpdate: (YouTubeNowPlaying) -> Unit
    ) = withContext(Dispatchers.IO) {
        val clientUuid = UUID.randomUUID().toString()
        var cachedScreenId = savedScreenId?.trim()?.takeIf { it.isNotEmpty() }
        var usingSavedScreenId = cachedScreenId != null
        var savedIdFailures = 0

        fun handleSavedScreenIdFailure(): Boolean {
            if (!usingSavedScreenId) return false
            savedIdFailures += 1
            if (savedIdFailures >= 2) {
                cachedScreenId = null
                usingSavedScreenId = false
                savedIdFailures = 0
                onScreenIdInvalidated?.invoke()
                onPairingRequired?.invoke(true)
                return true
            }
            return false
        }

        while (currentCoroutineContext().isActive) {
            var dialToken: String? = null
            if (cachedScreenId == null) {
                usingSavedScreenId = false
                savedIdFailures = 0
                val dialInfo = discoverDialYouTube(context, tvIp, requireLoungeId = false)
                if (dialInfo != null) {
                    onDialInfo?.invoke(dialInfo)
                }
                val discoveredScreenId = dialInfo?.screenId?.trim()?.takeIf { it.isNotEmpty() }
                if (discoveredScreenId != null) {
                    cachedScreenId = discoveredScreenId
                    dialToken = dialInfo.loungeToken?.takeIf { it.isNotBlank() }
                    onScreenIdResolved?.invoke(discoveredScreenId)
                    onPairingRequired?.invoke(false)
                } else {
                    val dialAppUrl = dialInfo?.dialAppUrl?.takeIf { it.isNotBlank() }
                    val smoothPaired = if (
                        dialAppUrl != null &&
                        dialInfo.state.equals("running", ignoreCase = true)
                    ) {
                        smoothPairViaDial(dialAppUrl)
                    } else {
                        null
                    }
                    if (smoothPaired != null) {
                        cachedScreenId = smoothPaired.screenId
                        dialToken = smoothPaired.loungeToken?.takeIf { it.isNotBlank() }
                        onScreenIdResolved?.invoke(smoothPaired.screenId)
                        onPairingRequired?.invoke(false)
                    } else {
                        val needsPairing = dialInfo?.hasObfuscatedId == true ||
                            dialInfo?.state.equals("running", ignoreCase = true)
                        onPairingRequired?.invoke(needsPairing)
                        Log.d(
                            TAG,
                            "No screenId yet via DIAL/smooth-pairing for $tvIp (obfuscated=${dialInfo?.hasObfuscatedId == true}), retrying in 6s"
                        )
                        delay(6000L)
                        continue
                    }
                }
            } else {
                onPairingRequired?.invoke(false)
            }

            val screenId = cachedScreenId ?: continue
            val token = dialToken ?: fetchLoungeToken(screenId)
            if (token.isNullOrBlank()) {
                Log.d(TAG, "No loungeToken for screenId=$screenId, retrying")
                if (handleSavedScreenIdFailure()) {
                    delay(500L)
                } else {
                    delay(4000L)
                }
                continue
            }

            var sid: String? = null
            var gsessionid: String? = null
            var lastAid = 0L
            var currentTitle: String? = null
            var currentChannel: String? = null
            var currentPlaying: Boolean? = null
            var queueState = LoungeQueueState()
            var lastKnownTimeSec = 0.0
            var lastTimeUpdatedAtMs = System.currentTimeMillis()
            var boundSession: ActiveLoungeSession? = null

            fun emitSnapshot() {
                onUpdate(
                    YouTubeNowPlaying(
                        videoId = queueState.videoId,
                        title = currentTitle,
                        channelName = currentChannel,
                        isPlaying = currentPlaying,
                        listId = queueState.listId,
                        queueVideoIds = queueState.queueVideoIds,
                        upNextVideoId = queueState.upNextVideoId
                    )
                )
            }

            suspend fun applyEvents(events: List<LoungeEvent>) {
                for (ev in events) {
                    Log.d(TAG, "LoungeEvent: $ev")
                    boundSession?.let { s ->
                        if (s.remoteQueueDirtyFromCommand) {
                            queueState = queueState.copy(
                                hasActiveRemoteQueue = s.hasActiveRemoteQueue,
                                remoteQueueIds = s.remoteQueueIds
                            )
                            s.remoteQueueDirtyFromCommand = false
                        }
                    }
                    when (ev) {
                        is LoungeEvent.Session -> {
                            ev.sid?.let { sid = it }
                            ev.gsessionid?.let { gsessionid = it }
                            ev.aid?.let { if (it > lastAid) lastAid = it }
                        }
                        is LoungeEvent.NowPlaying -> {
                            ev.aid?.let { if (it > lastAid) lastAid = it }
                            val mappedPlaying = mapLoungeStateToPlaying(ev.state)
                            val prevVideoId = queueState.videoId
                            if (ev.currentTimeSec != null) {
                                lastKnownTimeSec = ev.currentTimeSec
                                lastTimeUpdatedAtMs = System.currentTimeMillis()
                            } else if (ev.videoId != prevVideoId) {
                                lastKnownTimeSec = 0.0
                                lastTimeUpdatedAtMs = System.currentTimeMillis()
                            }
                            val reduction = reduceQueueState(queueState, ev)
                            queueState = reduction.state
                            val nextVideoId = queueState.videoId
                            if (nextVideoId == null) {
                                currentTitle = null
                                currentChannel = null
                                currentPlaying = mappedPlaying ?: false
                                lastKnownTimeSec = 0.0
                                emitSnapshot()
                            } else {
                                if (nextVideoId != prevVideoId) {
                                    val meta = fetchVideoMetadata(nextVideoId)
                                    currentTitle = meta?.first
                                    currentChannel = meta?.second
                                    Log.d(TAG, "Resolved oEmbed title=${meta?.first} channel=${meta?.second}")
                                }
                                if (mappedPlaying != null) {
                                    currentPlaying = mappedPlaying
                                }
                                emitSnapshot()
                            }
                            boundSession?.let { s ->
                                s.lastKnownTimeSec = lastKnownTimeSec
                                s.lastTimeUpdatedAtMs = lastTimeUpdatedAtMs
                                s.isPlaying = currentPlaying == true
                                s.hasActiveRemoteQueue = queueState.hasActiveRemoteQueue
                                s.remoteQueueIds = queueState.remoteQueueIds
                                reduction.promotePlaylist?.let { promo ->
                                    Log.d(TAG, "Promoting playlist listId=${promo.listId} over stale queue")
                                    sendCommandInternal(
                                        session = s,
                                        command = "setPlaylist",
                                        params = buildSetPlaylistByListIdParams(
                                            videoId = promo.videoId,
                                            listId = promo.listId,
                                            currentIndex = promo.currentIndex,
                                            currentTimeSec = promo.currentTimeSec
                                        )
                                    )
                                }
                            }
                        }
                        is LoungeEvent.PlaylistModified -> {
                            ev.aid?.let { if (it > lastAid) lastAid = it }
                            val prevVideoId = queueState.videoId
                            val reduction = reduceQueueState(queueState, ev)
                            queueState = reduction.state
                            val nextVideoId = queueState.videoId
                            if (nextVideoId != null && nextVideoId != prevVideoId) {
                                val meta = fetchVideoMetadata(nextVideoId)
                                currentTitle = meta?.first
                                currentChannel = meta?.second
                            }
                            emitSnapshot()
                            boundSession?.let { s ->
                                s.hasActiveRemoteQueue = queueState.hasActiveRemoteQueue
                                s.remoteQueueIds = queueState.remoteQueueIds
                                reduction.promotePlaylist?.let { promo ->
                                    Log.d(TAG, "Promoting playlist (playlistModified) listId=${promo.listId} over stale queue")
                                    sendCommandInternal(
                                        session = s,
                                        command = "setPlaylist",
                                        params = buildSetPlaylistByListIdParams(
                                            videoId = promo.videoId,
                                            listId = promo.listId,
                                            currentIndex = promo.currentIndex,
                                            currentTimeSec = promo.currentTimeSec
                                        )
                                    )
                                }
                            }
                        }
                        is LoungeEvent.AutoplayUpNext -> {
                            ev.aid?.let { if (it > lastAid) lastAid = it }
                            queueState = reduceQueueState(queueState, ev).state
                            emitSnapshot()
                        }
                        is LoungeEvent.StateChange -> {
                            ev.aid?.let { if (it > lastAid) lastAid = it }
                            val mapped = mapLoungeStateToPlaying(ev.state)
                            if (ev.currentTimeSec != null) {
                                lastKnownTimeSec = ev.currentTimeSec
                                lastTimeUpdatedAtMs = System.currentTimeMillis()
                            }
                            if (mapped != null) {
                                currentPlaying = mapped
                                emitSnapshot()
                            }
                            boundSession?.let { s ->
                                s.lastKnownTimeSec = lastKnownTimeSec
                                s.lastTimeUpdatedAtMs = lastTimeUpdatedAtMs
                                s.isPlaying = currentPlaying == true
                            }
                        }
                    }
                }
            }

            val bindInitUrl = buildLoungeBindUrl(
                clientUuid = clientUuid,
                token = token,
                rid = "1"
            )

            val initOk = try {
                val initReq = Request.Builder()
                    .url(bindInitUrl)
                    .header("X-YouTube-LoungeId-Token", token)
                    .header("Origin", "https://www.youtube.com")
                    .header("User-Agent", USER_AGENT)
                    .post(FormBody.Builder().add("count", "0").build())
                    .build()
                withCancellableCall(shortClient.newCall(initReq)) { call ->
                    call.execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        Log.d(
                            TAG,
                            "bindInit -> HTTP ${resp.code}, hasReceiver=${raw.contains("LOUNGE_SCREEN")}, body=${raw.take(400)}"
                        )
                        if (!resp.isSuccessful) return@use false
                        applyEvents(parseBrowserChannelChunks(raw))
                        sid != null && gsessionid != null
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                Log.d(TAG, "bindInit error: ${err.message}")
                false
            }

            val sessionSid = sid
            val sessionGsid = gsessionid
            if (!initOk || sessionSid == null || sessionGsid == null) {
                if (handleSavedScreenIdFailure()) {
                    delay(500L)
                } else {
                    delay(3500L)
                }
                continue
            }
            usingSavedScreenId = false
            savedIdFailures = 0

            val session = ActiveLoungeSession(
                clientUuid = clientUuid,
                token = token,
                sid = sessionSid,
                gsessionid = sessionGsid,
                lastAid = lastAid,
                lastKnownTimeSec = lastKnownTimeSec,
                lastTimeUpdatedAtMs = lastTimeUpdatedAtMs,
                isPlaying = currentPlaying == true
            )
            boundSession = session
            activeSession = session

            suspend fun applyEventsAndSync(events: List<LoungeEvent>) {
                applyEvents(events)
                session.lastAid = lastAid
            }

            coroutineScope {
                val getNowPlayingJob = launch {
                    delay(300L)
                    sendCommandInternal(session, "getNowPlaying")
                }

                try {
                    while (currentCoroutineContext().isActive) {
                        val pollUrl = buildLoungeBindUrl(
                            clientUuid = clientUuid,
                            token = token,
                            rid = "rpc",
                            sid = sessionSid,
                            gsessionid = sessionGsid,
                            aid = lastAid,
                            ci = "0"
                        )

                        val keepSession = try {
                            val pollReq = Request.Builder()
                                .url(pollUrl)
                                .header("X-YouTube-LoungeId-Token", token)
                                .header("Origin", "https://www.youtube.com")
                                .header("User-Agent", USER_AGENT)
                                .get()
                                .build()
                            withCancellableCall(longPollClient.newCall(pollReq)) { call ->
                                call.execute().use { resp ->
                                    Log.d(TAG, "bc/bind GET -> HTTP ${resp.code}")
                                    if (!resp.isSuccessful) return@use false
                                    val source = resp.body?.source() ?: return@use false
                                    streamBrowserChannelBlocks(source) { block ->
                                        applyEventsAndSync(parseBrowserChannelChunks(block))
                                    }
                                    true
                                }
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (err: Throwable) {
                            Log.d(TAG, "bc/bind GET error: ${err.message}")
                            false
                        }

                        if (!keepSession) break
                    }
                } finally {
                    getNowPlayingJob.cancel()
                    if (activeSession === session) {
                        activeSession = null
                    }
                }
            }

            if (currentCoroutineContext().isActive) {
                delay(3000L)
            }
        }
    }

    private suspend fun <T> withCancellableCall(
        call: okhttp3.Call,
        block: suspend (okhttp3.Call) -> T
    ): T {
        val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                call.cancel()
            }
        }
        return try {
            block(call)
        } finally {
            handle?.dispose()
        }
    }

    private suspend fun streamBrowserChannelBlocks(
        source: BufferedSource,
        onBlock: suspend (String) -> Unit
    ) {
        val blockBuilder = StringBuilder()
        while (currentCoroutineContext().isActive) {
            val line = source.readUtf8Line() ?: break
            if (!currentCoroutineContext().isActive) break
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.all { it.isDigit() } && blockBuilder.isEmpty()) {
                continue
            }
            blockBuilder.append(line).append('\n')
            val text = blockBuilder.toString().trim()
            val start = text.indexOf('[')
            if (start != -1 && findMatchingJsonArrayEnd(text, start) != -1) {
                blockBuilder.setLength(0)
                if (currentCoroutineContext().isActive) {
                    onBlock(text)
                }
            }
        }
        if (blockBuilder.isNotEmpty() && currentCoroutineContext().isActive) {
            onBlock(blockBuilder.toString())
        }
    }
}
