package com.remotecontrol.tv.network

import android.content.Context
import android.net.wifi.WifiManager
import com.remotecontrol.tv.core.model.TvBrandFormatter
import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.core.model.TvPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

data class SsdpAdvertisement(
    val sourceIp: String,
    val location: String?,
    val st: String,
    val usn: String,
    val server: String
)

class SsdpDiscovery(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .build()

    private val probeWsClient by lazy {
        LocalTlsClient.createHttpClientForLocalTv(
            connectTimeoutSec = 2,
            readTimeoutSec = 2,
            callTimeoutSec = 2
        )
    }

    suspend fun discoverLgWebOs(
        timeoutMs: Int = 3000,
        forceSubnetSweep: Boolean = false
    ): List<TvDevice> = withContext(Dispatchers.IO) {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("RemoteControlSsdpLock")?.apply {
            setReferenceCounted(false)
            acquire()
        }

        val adsByIp = linkedMapOf<String, SsdpAdvertisement>()
        val locationsByIp = linkedMapOf<String, LinkedHashSet<String>>()
        try {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 450

                val multicastAddr = InetAddress.getByName(SSDP_MULTICAST_IP)
                val searchTargets = listOf(LG_SSDP_ST, DIAL_SSDP_ST, "ssdp:all")
                for (st in searchTargets) {
                    val payload = buildMSearchPacket(st).toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(payload, payload.size, multicastAddr, SSDP_PORT)
                    socket.send(packet)
                }

                val deadline = System.currentTimeMillis() + timeoutMs
                val buffer = ByteArray(4096)
                while (System.currentTimeMillis() < deadline) {
                    val receivePacket = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(receivePacket)
                        val raw = String(receivePacket.data, 0, receivePacket.length, Charsets.UTF_8)
                        val sourceIp = receivePacket.address?.hostAddress ?: continue
                        val parsed = parseSsdpResponse(sourceIp, raw) ?: continue
                        parsed.location?.takeIf { it.isNotBlank() }?.let { loc ->
                            locationsByIp.getOrPut(sourceIp) { linkedSetOf() }.add(loc)
                        }
                        val isLgHint = parsed.st.contains("webos-second-screen", ignoreCase = true) ||
                            parsed.usn.contains("lge-com", ignoreCase = true) ||
                            parsed.server.contains("webos", ignoreCase = true)
                        if (isLgHint || !adsByIp.containsKey(sourceIp)) {
                            if (isLgHint || parsed.location != null) {
                                adsByIp[sourceIp] = parsed
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        // continue until deadline
                    }
                }
            }
        } finally {
            if (multicastLock?.isHeld == true) {
                multicastLock.release()
            }
        }

        val devices = mutableListOf<TvDevice>()
        val candidateIps = mutableSetOf<String>()
        for (ad in adsByIp.values) {
            val mergedXml = fetchMergedDeviceXml(locationsByIp[ad.sourceIp].orEmpty())
            val isLg = ad.st.contains("webos-second-screen", ignoreCase = true) ||
                ad.usn.contains("lge-com", ignoreCase = true) ||
                ad.server.contains("webos", ignoreCase = true) ||
                (mergedXml?.manufacturer?.contains("LG", ignoreCase = true) == true) ||
                (mergedXml?.friendlyName?.contains("LG", ignoreCase = true) == true)

            if (isLg) {
                candidateIps.add(ad.sourceIp)
                var detectedBrand = TvBrandFormatter.normalizeBrand(mergedXml?.manufacturer)
                var dialModel: String? = null
                if (detectedBrand == null || detectedBrand.equals("LG", ignoreCase = true)) {
                    val dialInfo = probeDialInfo(ad.sourceIp, mergedXml?.applicationUrl)
                    if (dialInfo != null) {
                        detectedBrand = TvBrandFormatter.pickPreferredBrand(detectedBrand, dialInfo.brand)
                        dialModel = dialInfo.model?.trim()?.takeIf { it.isNotEmpty() }
                    }
                }
                val model = dialModel ?: mergedXml?.modelName.orEmpty()
                val displayName = if (detectedBrand != null) {
                    TvBrandFormatter.formatWebOsDeviceName(detectedBrand)
                } else {
                    mergedXml?.friendlyName?.ifBlank { null } ?: "Smart TV"
                }
                devices.add(
                    TvDevice(
                        id = "lg_${ad.sourceIp}",
                        name = displayName,
                        brand = detectedBrand,
                        modelName = model,
                        ip = ad.sourceIp,
                        platform = TvPlatform.LG_WEBOS
                    )
                )
            }
        }

        if (devices.isEmpty() || forceSubnetSweep) {
            val localIp = NetworkDiagnostics.findLocalIpv4(context)
            if (localIp != null) {
                val probed = sweepLocalSubnetForWebOs(localIp, excluding = candidateIps)
                for (candidate in probed) {
                    val dialInfo = probeDialInfo(candidate.ip, null)
                    if (dialInfo == null) {
                        val verified = verifyWebOsCandidate(candidate.ip, candidate.port)
                        if (!verified) continue
                    }
                    val brand = TvBrandFormatter.normalizeBrand(dialInfo?.brand)
                    val model = dialInfo?.model?.trim().orEmpty()
                    val displayName = TvBrandFormatter.formatWebOsDeviceName(brand)
                    if (candidateIps.add(candidate.ip)) {
                        devices.add(
                            TvDevice(
                                id = "lg_${candidate.ip}",
                                name = displayName,
                                brand = brand,
                                modelName = model,
                                ip = candidate.ip,
                                platform = TvPlatform.LG_WEBOS,
                                useTls = candidate.port == 3001,
                                port = candidate.port
                            )
                        )
                    }
                }
            }
        }
        devices
    }

    private data class SweptCandidate(val ip: String, val port: Int)

    private suspend fun sweepLocalSubnetForWebOs(
        localIp: String,
        excluding: Set<String>
    ): List<SweptCandidate> = coroutineScope {
        val parts = localIp.split('.')
        if (parts.size != 4) return@coroutineScope emptyList()
        val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
        val hosts = (1..254)
            .map { "$prefix.$it" }
            .filter { it != localIp && it !in excluding }
        if (hosts.isEmpty()) return@coroutineScope emptyList()

        val semaphore = Semaphore(48)
        hosts.map { host ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    if (probeTcpPort(host, 3001, timeoutMs = 350)) {
                        SweptCandidate(host, 3001)
                    } else if (probeTcpPort(host, 3000, timeoutMs = 350)) {
                        SweptCandidate(host, 3000)
                    } else {
                        null
                    }
                }
            }
        }.awaitAll().filterNotNull().sortedBy { it.ip }
    }

    private fun probeTcpPort(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private suspend fun verifyWebOsCandidate(ip: String, port: Int): Boolean {
        if (port == 3000) {
            return probePlainWebSocketUpgrade(ip, port, timeoutMs = 1100)
        }
        val deferred = CompletableDeferred<Boolean>()
        val req = Request.Builder().url("wss://$ip:$port").build()
        val ws = probeWsClient.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    deferred.complete(true)
                    webSocket.close(1000, null)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    val code = response?.code
                    deferred.complete(code in listOf(101, 400, 403, 426))
                }
            }
        )
        return try {
            withTimeoutOrNull(1500L) { deferred.await() } ?: false
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            ws.cancel()
        }
    }

    private fun probePlainWebSocketUpgrade(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.soTimeout = timeoutMs
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                val upgradeReq =
                    "GET / HTTP/1.1\r\n" +
                        "Host: $ip:$port\r\n" +
                        "Upgrade: websocket\r\n" +
                        "Connection: Upgrade\r\n" +
                        "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n" +
                        "Sec-WebSocket-Version: 13\r\n\r\n"
                socket.getOutputStream().write(upgradeReq.toByteArray(Charsets.UTF_8))
                socket.getOutputStream().flush()
                val buf = ByteArray(512)
                val read = socket.getInputStream().read(buf)
                if (read <= 0) return false
                val raw = String(buf, 0, read, Charsets.UTF_8)
                isWebOsUpgradeResponse(raw)
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun fetchMergedDeviceXml(locations: Collection<String>): XmlDeviceInfo? {
        var friendlyName: String? = null
        var modelName: String? = null
        var manufacturer: String? = null
        var applicationUrl: String? = null
        for (loc in locations) {
            val info = fetchDeviceXml(loc) ?: continue
            if (friendlyName.isNullOrBlank()) friendlyName = info.friendlyName
            if (modelName.isNullOrBlank()) modelName = info.modelName
            if (manufacturer.isNullOrBlank()) manufacturer = info.manufacturer
            if (applicationUrl.isNullOrBlank()) applicationUrl = info.applicationUrl
        }
        if (friendlyName == null && modelName == null && manufacturer == null && applicationUrl == null) {
            return null
        }
        return XmlDeviceInfo(
            friendlyName = friendlyName,
            modelName = modelName,
            manufacturer = manufacturer,
            applicationUrl = applicationUrl
        )
    }

    private fun probeDialInfo(ip: String, applicationUrl: String?): DialYouTubeInfo? {
        val candidateUrls = linkedSetOf<String>()
        applicationUrl?.trimEnd('/')?.takeIf { it.isNotBlank() }?.let { base ->
            candidateUrls.add("$base/YouTube")
        }
        candidateUrls.add("http://$ip:36866/apps/YouTube")
        for (url in candidateUrls) {
            val info = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Origin", "https://www.youtube.com")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string() ?: return@use null
                    YouTubeLoungeClient.parseDialXml(body)
                }
            }.getOrNull()
            if (info != null && (!info.brand.isNullOrBlank() || !info.model.isNullOrBlank())) {
                return info
            }
        }
        return null
    }

    private fun fetchDeviceXml(url: String): XmlDeviceInfo? {
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                val appUrl = resp.header("Application-URL")?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
                if (!resp.isSuccessful) {
                    return@use if (appUrl != null) {
                        XmlDeviceInfo(null, null, null, appUrl)
                    } else {
                        null
                    }
                }
                val body = resp.body?.string() ?: return null
                XmlDeviceInfo(
                    friendlyName = extractXmlTag(body, "friendlyName"),
                    modelName = extractXmlTag(body, "modelName"),
                    manufacturer = extractXmlTag(body, "manufacturer"),
                    applicationUrl = appUrl
                )
            }
        }.getOrNull()
    }

    private data class XmlDeviceInfo(
        val friendlyName: String?,
        val modelName: String?,
        val manufacturer: String?,
        val applicationUrl: String? = null
    )

    companion object {
        private const val SSDP_MULTICAST_IP = "239.255.255.250"
        private const val SSDP_PORT = 1900
        const val LG_SSDP_ST = "urn:lge-com:service:webos-second-screen:1"
        const val DIAL_SSDP_ST = "urn:dial-multiscreen-org:service:dial:1"

        fun buildMSearchPacket(st: String): String =
            "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: $SSDP_MULTICAST_IP:$SSDP_PORT\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 2\r\n" +
                "ST: $st\r\n\r\n"

        fun parseSsdpResponse(sourceIp: String, raw: String): SsdpAdvertisement? {
            if (!raw.startsWith("HTTP/1.1 200", ignoreCase = true) &&
                !raw.startsWith("NOTIFY", ignoreCase = true)
            ) {
                return null
            }
            val headers = mutableMapOf<String, String>()
            raw.lineSequence().drop(1).forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    headers[line.substring(0, idx).trim().lowercase()] =
                        line.substring(idx + 1).trim()
                }
            }
            return SsdpAdvertisement(
                sourceIp = sourceIp,
                location = headers["location"],
                st = headers["st"].orEmpty(),
                usn = headers["usn"].orEmpty(),
                server = headers["server"].orEmpty()
            )
        }

        fun extractXmlTag(xml: String, tag: String): String? {
            val regex = Regex("<$tag[^>]*>([\\s\\S]*?)</$tag>", RegexOption.IGNORE_CASE)
            return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()
        }

        fun isWebOsUpgradeResponse(raw: String): Boolean {
            val firstLine = raw.lineSequence().firstOrNull().orEmpty()
            if (firstLine.contains("101") ||
                firstLine.contains("400") ||
                firstLine.contains("403") ||
                firstLine.contains("426")
            ) {
                return true
            }
            return raw.contains("webos", ignoreCase = true) ||
                raw.contains("lge", ignoreCase = true)
        }

        fun parseWebOsVersionFromServerHeader(server: String): String? {
            val regex = Regex("webos(?:\\s+tv)?[/\\s]+([0-9]+(?:\\.[0-9]+)*)", RegexOption.IGNORE_CASE)
            val version = regex.find(server)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
            return "webOS $version"
        }
    }
}
