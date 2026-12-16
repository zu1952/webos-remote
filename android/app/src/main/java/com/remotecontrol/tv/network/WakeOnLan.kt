package com.remotecontrol.tv.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object WakeOnLan {

    fun parseMacAddress(mac: String): ByteArray {
        val clean = mac.replace(":", "").replace("-", "").trim()
        require(clean.length == 12) { "Invalid MAC address: $mac" }
        return ByteArray(6) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }

    fun buildMagicPacket(mac: String): ByteArray {
        val macBytes = parseMacAddress(mac)
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) {
            packet[i] = 0xFF.toByte()
        }
        for (i in 0 until 16) {
            System.arraycopy(macBytes, 0, packet, 6 + i * 6, 6)
        }
        return packet
    }

    fun subnetBroadcastFor(ip: String): String? {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        if (nums.any { it !in 0..255 }) return null
        return "${nums[0]}.${nums[1]}.${nums[2]}.255"
    }

    suspend fun wake(mac: String, broadcastIp: String = "255.255.255.255", port: Int = 9) {
        withContext(Dispatchers.IO) {
            val payload = buildMagicPacket(mac)
            val address = InetAddress.getByName(broadcastIp)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val packet = DatagramPacket(payload, payload.size, address, port)
                socket.send(packet)
            }
        }
    }

    suspend fun wakeDevice(mac: String, targetIp: String?) {
        withContext(Dispatchers.IO) {
            val payload = buildMagicPacket(mac)
            val targets = listOfNotNull(
                targetIp?.let(::subnetBroadcastFor),
                "255.255.255.255"
            ).distinct()
            val ports = listOf(9, 7)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                repeat(4) { wave ->
                    for (host in targets) {
                        val address = InetAddress.getByName(host)
                        for (port in ports) {
                            runCatching {
                                socket.send(DatagramPacket(payload, payload.size, address, port))
                            }
                        }
                    }
                    if (wave < 3) delay(120L)
                }
            }
        }
    }
}
