package com.remotecontrol.tv.core.storage

import com.remotecontrol.tv.core.model.TvPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingStoreTest {

    @Test
    fun parseSavedDevicesJsonSkipsCorruptEntriesAndPreservesValidOnes() {
        val json = """
            [
              {"id":"lg_1","name":"Living Room","ip":"192.168.1.10","platform":"LG_WEBOS","serialNumber":null},
              {"id":"broken_only"},
              {"id":"lg_2","name":"Bedroom","ip":"192.168.1.20","platform":"LG_WEBOS","macAddress":"AA:BB:CC:11:22:33"}
            ]
        """.trimIndent()

        val devices = PairingStore.parseSavedDevicesJson(json)
        assertEquals(2, devices.size)
        assertEquals("lg_1", devices[0].id)
        assertEquals(TvPlatform.LG_WEBOS, devices[0].platform)
        assertNull(devices[0].serialNumber)
        assertEquals("lg_2", devices[1].id)
        assertEquals("AA:BB:CC:11:22:33", devices[1].macAddress)
    }
}
