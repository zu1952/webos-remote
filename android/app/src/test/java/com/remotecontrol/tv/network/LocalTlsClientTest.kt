package com.remotecontrol.tv.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.math.BigInteger
import java.security.Principal
import java.security.PublicKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSession
import javax.net.ssl.X509TrustManager

class LocalTlsClientTest {

    @Test
    fun recognizesPrivateLanIps() {
        assertTrue(LocalTlsClient.isPrivateLanIp("192.168.8.33"))
        assertTrue(LocalTlsClient.isPrivateLanIp("10.0.0.12"))
        assertTrue(LocalTlsClient.isPrivateLanIp("172.16.5.4"))
        assertTrue(LocalTlsClient.isPrivateLanIp("127.0.0.1"))
        assertFalse(LocalTlsClient.isPrivateLanIp("8.8.8.8"))
        assertFalse(LocalTlsClient.isPrivateLanIp("172.32.0.1"))
        assertFalse(LocalTlsClient.isPrivateLanIp("example.com"))
    }

    @Test
    fun tofuPinsLanCertificateOnFirstUseAndRejectsMismatch() {
        val pinStore = InMemoryCertPinStore()
        val rejectingPublicTm = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                throw CertificateException("Untrusted public cert")
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val tm = LocalLanTrustManager(rejectingPublicTm, pinStore)

        val certA = fakeCert(byteArrayOf(1, 2, 3, 4))
        val certB = fakeCert(byteArrayOf(5, 6, 7, 8))
        val lanEngine = fakeEngine("192.168.8.33")

        // First use saves the SHA-256 fingerprint
        tm.checkServerTrusted(arrayOf(certA), "RSA", lanEngine)
        val savedPin = pinStore.getTlsCertPin("192.168.8.33")
        assertEquals(LocalTlsClient.computeSha256Hex(certA), savedPin)

        // Same cert succeeds
        tm.checkServerTrusted(arrayOf(certA), "RSA", lanEngine)

        // Different cert on same LAN IP throws CertificateException
        assertNotEquals(
            LocalTlsClient.computeSha256Hex(certA),
            LocalTlsClient.computeSha256Hex(certB)
        )
        try {
            tm.checkServerTrusted(arrayOf(certB), "RSA", lanEngine)
            fail("Expected TlsPinMismatchException for pin mismatch")
        } catch (ex: TlsPinMismatchException) {
            assertEquals("192.168.8.33", ex.host)
        }

        // Public host delegates to default TrustManager and rejects untrusted cert
        try {
            tm.checkServerTrusted(arrayOf(certA), "RSA", fakeEngine("8.8.8.8"))
            fail("Expected CertificateException for untrusted public host")
        } catch (_: CertificateException) {
            // expected
        }
    }

    @Test
    fun httpClientForLocalTvHasFiniteTimeoutsAndNoWebSocketPing() {
        val client = LocalTlsClient.createHttpClientForLocalTv()
        assertEquals(6_000, client.readTimeoutMillis)
        assertEquals(10_000, client.callTimeoutMillis)
        assertEquals(0, client.pingIntervalMillis)
    }

    private fun fakeEngine(host: String): SSLEngine = object : SSLEngine(host, 3001) {
        override fun beginHandshake() = Unit
        override fun closeInbound() = Unit
        override fun closeOutbound() = Unit
        override fun getDelegatedTask(): Runnable? = null
        override fun getEnabledCipherSuites(): Array<String> = emptyArray()
        override fun getEnabledProtocols(): Array<String> = emptyArray()
        override fun getEnableSessionCreation(): Boolean = false
        override fun getHandshakeStatus(): javax.net.ssl.SSLEngineResult.HandshakeStatus =
            javax.net.ssl.SSLEngineResult.HandshakeStatus.NOT_HANDSHAKING
        override fun getNeedClientAuth(): Boolean = false
        override fun getSession(): SSLSession? = null
        override fun getSupportedCipherSuites(): Array<String> = emptyArray()
        override fun getSupportedProtocols(): Array<String> = emptyArray()
        override fun getUseClientMode(): Boolean = true
        override fun getWantClientAuth(): Boolean = false
        override fun isInboundDone(): Boolean = false
        override fun isOutboundDone(): Boolean = false
        override fun setEnabledCipherSuites(suites: Array<out String>?) = Unit
        override fun setEnabledProtocols(protocols: Array<out String>?) = Unit
        override fun setEnableSessionCreation(flag: Boolean) = Unit
        override fun setNeedClientAuth(need: Boolean) = Unit
        override fun setUseClientMode(mode: Boolean) = Unit
        override fun setWantClientAuth(want: Boolean) = Unit
        override fun unwrap(src: java.nio.ByteBuffer?, dsts: Array<out java.nio.ByteBuffer>?, offset: Int, length: Int) =
            throw UnsupportedOperationException()
        override fun wrap(srcs: Array<out java.nio.ByteBuffer>?, offset: Int, length: Int, dst: java.nio.ByteBuffer?) =
            throw UnsupportedOperationException()
        override fun getSSLParameters(): SSLParameters = SSLParameters()
    }

    private fun fakeCert(encodedBytes: ByteArray): X509Certificate = object : X509Certificate() {
        override fun getEncoded(): ByteArray = encodedBytes
        override fun checkValidity() = Unit
        override fun checkValidity(date: Date?) = Unit
        override fun getVersion(): Int = 3
        override fun getSerialNumber(): BigInteger = BigInteger.ONE
        override fun getIssuerDN(): Principal = Principal { "CN=TV" }
        override fun getSubjectDN(): Principal = Principal { "CN=TV" }
        override fun getNotBefore(): Date = Date(0)
        override fun getNotAfter(): Date = Date(Long.MAX_VALUE)
        override fun getTBSCertificate(): ByteArray = encodedBytes
        override fun getSignature(): ByteArray = encodedBytes
        override fun getSigAlgName(): String = "SHA256withRSA"
        override fun getSigAlgOID(): String = "1.2.840.113549.1.1.11"
        override fun getSigAlgParams(): ByteArray? = null
        override fun getIssuerUniqueID(): BooleanArray? = null
        override fun getSubjectUniqueID(): BooleanArray? = null
        override fun getKeyUsage(): BooleanArray? = null
        override fun getBasicConstraints(): Int = -1
        override fun verify(key: PublicKey?) = Unit
        override fun verify(key: PublicKey?, sigProvider: String?) = Unit
        override fun toString(): String = "FakeX509"
        override fun getPublicKey(): PublicKey = object : PublicKey {
            override fun getAlgorithm(): String = "RSA"
            override fun getFormat(): String = "X.509"
            override fun getEncoded(): ByteArray = encodedBytes
        }
        override fun hasUnsupportedCriticalExtension(): Boolean = false
        override fun getCriticalExtensionOIDs(): MutableSet<String> = mutableSetOf()
        override fun getNonCriticalExtensionOIDs(): MutableSet<String> = mutableSetOf()
        override fun getExtensionValue(oid: String?): ByteArray? = null
    }
}
