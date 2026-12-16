package com.remotecontrol.tv.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeOnLanTest {

    @Test
    fun buildsValid102ByteMagicPacket() {
        val packet = WakeOnLan.buildMagicPacket("AA:BB:CC:11:22:33")
        assertEquals(102, packet.size)
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }
        val expectedMac = byteArrayOf(
            0xAA.toByte(),
            0xBB.toByte(),
            0xCC.toByte(),
            0x11,
            0x22,
            0x33
        )
        for (rep in 0 until 16) {
            val offset = 6 + rep * 6
            for (j in 0 until 6) {
                assertEquals(expectedMac[j], packet[offset + j])
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedMac() {
        WakeOnLan.buildMagicPacket("invalid-mac")
    }

    @Test
    fun validatesPrivateLanIpAddresses() {
        assertTrue(LocalTlsClient.isPrivateLanIp("192.168.1.50"))
        assertTrue(LocalTlsClient.isPrivateLanIp("10.0.0.12"))
        assertTrue(LocalTlsClient.isPrivateLanIp("172.16.5.4"))
        assertFalse(LocalTlsClient.isPrivateLanIp("8.8.8.8"))
        assertFalse(LocalTlsClient.isPrivateLanIp("172.32.0.1"))
    }

    @Test
    fun derivesSubnetBroadcastIp() {
        assertEquals("192.168.8.255", WakeOnLan.subnetBroadcastFor("192.168.8.33"))
        assertNull(WakeOnLan.subnetBroadcastFor("not-an-ip"))
        assertNull(WakeOnLan.subnetBroadcastFor("4C:24:CE:66:1D:51"))
    }
}
