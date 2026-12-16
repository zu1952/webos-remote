package com.remotecontrol.tv.network

import okhttp3.OkHttpClient
import java.net.Socket
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

interface LocalCertPinStore {
    fun getTlsCertPin(host: String): String?
    fun saveTlsCertPin(host: String, sha256Hex: String)
    fun clearTlsCertPin(host: String)
}

class InMemoryCertPinStore : LocalCertPinStore {
    private val pins = ConcurrentHashMap<String, String>()
    override fun getTlsCertPin(host: String): String? = pins[host]
    override fun saveTlsCertPin(host: String, sha256Hex: String) {
        pins[host] = sha256Hex
    }
    override fun clearTlsCertPin(host: String) {
        pins.remove(host)
    }
}

class TlsPinMismatchException(
    val host: String,
    message: String
) : CertificateException(message)

internal class LocalLanTrustManager(
    private val defaultTrustManager: X509TrustManager,
    private val pinStore: LocalCertPinStore
) : X509ExtendedTrustManager() {

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        defaultTrustManager.checkClientTrusted(chain, authType)
    }

    override fun checkClientTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        socket: Socket?
    ) {
        defaultTrustManager.checkClientTrusted(chain, authType)
    }

    override fun checkClientTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        engine: SSLEngine?
    ) {
        defaultTrustManager.checkClientTrusted(chain, authType)
    }

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        defaultTrustManager.checkServerTrusted(chain, authType)
    }

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        socket: Socket?
    ) {
        val host = socket?.inetAddress?.hostAddress
        verifyServerWithHost(chain, authType, host)
    }

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        engine: SSLEngine?
    ) {
        val host = engine?.peerHost
        verifyServerWithHost(chain, authType, host)
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = defaultTrustManager.acceptedIssuers

    private fun verifyServerWithHost(
        chain: Array<out X509Certificate>?,
        authType: String?,
        host: String?
    ) {
        if (host.isNullOrBlank() || !LocalTlsClient.isPrivateLanIp(host)) {
            defaultTrustManager.checkServerTrusted(chain, authType)
            return
        }

        val leaf = chain?.firstOrNull()
            ?: throw CertificateException("Empty server certificate chain for LAN TV $host")

        val fingerprint = LocalTlsClient.computeSha256Hex(leaf)
        val existingPin = pinStore.getTlsCertPin(host)
        if (existingPin == null) {
            pinStore.saveTlsCertPin(host, fingerprint)
            return
        }
        if (!existingPin.equals(fingerprint, ignoreCase = true)) {
            throw TlsPinMismatchException(
                host = host,
                message = "LAN TV certificate pin mismatch for $host (expected $existingPin, got $fingerprint)"
            )
        }
    }
}

object LocalTlsClient {

    /**
     * Checks whether a host string is an RFC 1918 private LAN IPv4 address.
     * Self-signed certificates from local TVs are only TOFU-pinned for private LAN IPs.
     */
    fun isPrivateLanIp(host: String): Boolean {
        val parts = host.split(".")
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val (a, b, _, _) = octets
        return a == 10 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 127)
    }

    internal fun computeSha256Hex(cert: X509Certificate): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    internal fun defaultSystemTrustManager(): X509TrustManager {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as KeyStore?)
        return factory.trustManagers
            .filterIsInstance<X509TrustManager>()
            .firstOrNull()
            ?: throw IllegalStateException("No system X509TrustManager available")
    }

    private fun newLocalBuilder(pinStore: LocalCertPinStore): OkHttpClient.Builder {
        val trustManager = LocalLanTrustManager(
            defaultTrustManager = defaultSystemTrustManager(),
            pinStore = pinStore
        )

        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        }

        val defaultHostnameVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
        val localHostnameVerifier = HostnameVerifier { hostname, session ->
            isPrivateLanIp(hostname) || defaultHostnameVerifier.verify(hostname, session)
        }

        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier(localHostnameVerifier)
    }

    fun createForLocalTv(pinStore: LocalCertPinStore = InMemoryCertPinStore()): OkHttpClient =
        newLocalBuilder(pinStore)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()

    fun createHttpClientForLocalTv(
        pinStore: LocalCertPinStore = InMemoryCertPinStore(),
        connectTimeoutSec: Long = 5,
        readTimeoutSec: Long = 6,
        callTimeoutSec: Long = 10
    ): OkHttpClient =
        newLocalBuilder(pinStore)
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .callTimeout(callTimeoutSec, TimeUnit.SECONDS)
            .build()
}
