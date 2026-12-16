package com.remotecontrol.tv.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SsdpDiscoveryTest {

    @Test
    fun parsesValidSsdp200Response() {
        val raw = """
            HTTP/1.1 200 OK
            CACHE-CONTROL: max-age=1800
            LOCATION: http://192.168.1.50:1908/
            SERVER: Linux/4.4.84 UPnP/1.0 LGE WebOS TV/1.0
            ST: urn:lge-com:service:webos-second-screen:1
            USN: uuid:1234::urn:lge-com:service:webos-second-screen:1
        """.trimIndent().replace("\n", "\r\n")

        val parsed = SsdpDiscovery.parseSsdpResponse("192.168.1.50", raw)
        assertNotNull(parsed)
        assertEquals("http://192.168.1.50:1908/", parsed!!.location)
        assertEquals("urn:lge-com:service:webos-second-screen:1", parsed.st)
    }

    @Test
    fun ignoresNonSsdpPackets() {
        assertNull(SsdpDiscovery.parseSsdpResponse("192.168.1.1", "GET / HTTP/1.1"))
    }

    @Test
    fun extractsXmlTags() {
        val xml = "<device><friendlyName>[LG] webOS TV UM7300</friendlyName><modelName>43UM7300PLB</modelName></device>"
        assertEquals("[LG] webOS TV UM7300", SsdpDiscovery.extractXmlTag(xml, "friendlyName"))
        assertEquals("43UM7300PLB", SsdpDiscovery.extractXmlTag(xml, "modelName"))
    }

    @Test
    fun parsesWebOsVersionFromServerHeader() {
        assertEquals(
            "webOS 23.0",
            SsdpDiscovery.parseWebOsVersionFromServerHeader("Linux/4.4.84 UPnP/1.0 LGE WebOS TV/23.0")
        )
        assertEquals(
            "webOS 7.3",
            SsdpDiscovery.parseWebOsVersionFromServerHeader("WebOS/7.3 UPnP/1.0")
        )
        assertNull(SsdpDiscovery.parseWebOsVersionFromServerHeader("Linux/4.19 UPnP/1.0 DLNADOC/1.50"))
    }
}
