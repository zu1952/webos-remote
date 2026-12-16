package com.remotecontrol.tv.driver.ir

import org.junit.Assert.assertEquals
import org.junit.Test

class NecIrEncoderTest {

    @Test
    fun encodeNec32ProducesStandardLgPowerTimingPattern() {
        val toggle = NecIrEncoder.encodeNec32(NecIrEncoder.LG_POWER_TOGGLE_CODE)
        assertEquals(67, toggle.size)
        assertEquals(9000, toggle[0])
        assertEquals(4500, toggle[1])
        // MSB of 0x20DF10EF is 0 (0010...) -> 560, 560
        assertEquals(560, toggle[2])
        assertEquals(560, toggle[3])
        // Bit 29 (value 1) -> 560, 1690
        assertEquals(560, toggle[6])
        assertEquals(1690, toggle[7])
        // Stop mark
        assertEquals(560, toggle[66])

        val discreteOn = NecIrEncoder.encodeNec32(NecIrEncoder.LG_POWER_ON_CODE)
        assertEquals(67, discreteOn.size)
        assertEquals(9000, discreteOn[0])
        assertEquals(4500, discreteOn[1])
        assertEquals(560, discreteOn[66])
    }

    @Test
    fun pickCarrierHzSelectsPreferredOrNearestSupportedFrequency() {
        assertEquals(38000, NecIrEncoder.pickCarrierHz(emptyList()))
        assertEquals(38000, NecIrEncoder.pickCarrierHz(listOf(30000..40000)))
        assertEquals(38000, NecIrEncoder.pickCarrierHz(listOf(36000..36000, 38000..40000)))
        assertEquals(36000, NecIrEncoder.pickCarrierHz(listOf(30000..36000, 42000..56000)))
        assertEquals(39000, NecIrEncoder.pickCarrierHz(listOf(30000..35000, 39000..42000)))
    }
}
