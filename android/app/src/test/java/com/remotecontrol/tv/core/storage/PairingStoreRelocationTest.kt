package com.remotecontrol.tv.core.storage

import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.core.model.TvPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingStoreRelocationTest {

    private fun tv(
        ip: String,
        brand: String? = null,
        model: String = "",
        serial: String? = null,
        mac: String? = null
    ) = TvDevice(
        id = "lg_$ip",
        name = brand?.let { "$it Smart TV" } ?: "Smart TV",
        brand = brand,
        modelName = model,
        serialNumber = serial,
        ip = ip,
        macAddress = mac,
        platform = TvPlatform.LG_WEBOS
    )

    @Test
    fun returnsNullWhenTargetIpStillPresentInDiscovered() {
        val target = tv(ip = "192.168.8.35", brand = "AcmeTV", model = "65HUB1")
        val discovered = listOf(
            tv(ip = "192.168.8.35", brand = "AcmeTV", model = "65HUB1"),
            tv(ip = "192.168.8.64", brand = "AcmeTV", model = "65HUB1")
        )
        assertNull(
            PairingStore.findRelocatedMatch(
                target = target,
                discovered = discovered,
                savedDevices = listOf(target)
            )
        )
    }

    @Test
    fun matchesByMacAddressEvenWhenModelAndBrandDiffer() {
        val target = tv(
            ip = "192.168.8.35",
            brand = "AcmeTV",
            model = "65HUB1",
            mac = "dc:ec:4f:fd:58:ff"
        )
        val moved = tv(
            ip = "192.168.8.64",
            brand = "LG",
            model = "OTHER",
            mac = "DC-EC-4F-FD-58-FF"
        )
        val other = tv(ip = "192.168.8.90", brand = "AcmeTV", model = "65HUB1", mac = "AA:BB:CC:DD:EE:FF")
        val matched = PairingStore.findRelocatedMatch(
            target = target,
            discovered = listOf(other, moved),
            savedDevices = listOf(target)
        )
        assertEquals("192.168.8.64", matched?.ip)
    }

    @Test
    fun matchesBySerialNumber() {
        val target = tv(
            ip = "192.168.8.35",
            brand = "AcmeTV",
            model = "65HUB1",
            serial = "SKJY107"
        )
        val moved = tv(
            ip = "192.168.8.64",
            brand = "AcmeTV",
            model = "65HUB1",
            serial = "skjy107"
        )
        val other = tv(ip = "192.168.8.65", brand = "AcmeTV", model = "65HUB1", serial = "OTHER1")
        val matched = PairingStore.findRelocatedMatch(
            target = target,
            discovered = listOf(other, moved),
            savedDevices = listOf(target)
        )
        assertEquals("192.168.8.64", matched?.ip)
    }

    @Test
    fun matchesByUniqueModelInMultiTvHomeWhenOtherTvIsSaved() {
        val target = tv(ip = "192.168.8.35", brand = "AcmeTV", model = "65HUB1")
        val secondSaved = tv(ip = "192.168.8.40", brand = "AcmeTV", model = "55UQ90")
        val movedTarget = tv(ip = "192.168.8.64", brand = "AcmeTV", model = "65HUB1")
        val secondOnline = tv(ip = "192.168.8.40", brand = "AcmeTV", model = "55UQ90")
        // Notice: target.ip (35) is absent, secondSaved (40) is filtered out because it belongs to another saved TV
        val matched = PairingStore.findRelocatedMatch(
            target = target,
            discovered = listOf(secondOnline, movedTarget),
            savedDevices = listOf(target, secondSaved)
        )
        assertEquals("192.168.8.64", matched?.ip)
    }

    @Test
    fun rejectsCandidateWithConflictingModelName() {
        val target = tv(ip = "192.168.8.35", brand = "AcmeTV", model = "65HUB1")
        val differentModel = tv(ip = "192.168.8.64", brand = "AcmeTV", model = "55UQ90")
        assertNull(
            PairingStore.findRelocatedMatch(
                target = target,
                discovered = listOf(differentModel),
                savedDevices = listOf(target)
            )
        )
    }

    @Test
    fun matchesBySingleTvFallbackWhenSweepHasEmptyBrandAndModel() {
        val target = tv(
            ip = "192.168.8.35",
            brand = "AcmeTV",
            model = "65HUB1",
            serial = "SKJY107",
            mac = "DC:EC:4F:FD:58:FF"
        )
        val sweptUnknown = tv(ip = "192.168.8.64", brand = null, model = "")
        val matched = PairingStore.findRelocatedMatch(
            target = target,
            discovered = listOf(sweptUnknown),
            savedDevices = listOf(target),
            allowSingleTvFallback = true
        )
        assertEquals("192.168.8.64", matched?.ip)
    }

    @Test
    fun doesNotGuessBlindlyInTwoTvHomeWithAmbiguousEmptyModelCandidates() {
        val tv1 = tv(ip = "192.168.8.35", brand = "AcmeTV", model = "65HUB1")
        val tv2 = tv(ip = "192.168.8.40", brand = "LG", model = "65C3")
        val sweptUnknown = tv(ip = "192.168.8.64", brand = null, model = "")
        assertNull(
            PairingStore.findRelocatedMatch(
                target = tv1,
                discovered = listOf(sweptUnknown),
                savedDevices = listOf(tv1, tv2),
                allowSingleTvFallback = true
            )
        )
    }
}
