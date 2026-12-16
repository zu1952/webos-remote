package com.remotecontrol.tv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvBrandFormatterTest {

    @Test
    fun normalizeBrandCleansCorporateSuffixesAndGenericValues() {
        assertEquals("LG", TvBrandFormatter.normalizeBrand("LG Electronics"))
        assertEquals("LG", TvBrandFormatter.normalizeBrand("LGE"))
        assertEquals("LG", TvBrandFormatter.normalizeBrand("[LG]"))
        assertEquals("AcmeTV", TvBrandFormatter.normalizeBrand("AcmeTV"))
        assertEquals("AcmeTV", TvBrandFormatter.normalizeBrand("AcmeTV Electronics Co., Ltd."))
        assertNull(TvBrandFormatter.normalizeBrand("webOS TV"))
        assertNull(TvBrandFormatter.normalizeBrand("Unknown"))
        assertNull(TvBrandFormatter.normalizeBrand("   "))
    }

    @Test
    fun pickPreferredBrandUpgradesGenericLgToOemBrandAndNeverDowngrades() {
        assertEquals("AcmeTV", TvBrandFormatter.pickPreferredBrand("LG", "AcmeTV"))
        assertEquals("AcmeTV", TvBrandFormatter.pickPreferredBrand("LG Electronics", "AcmeTV"))
        assertEquals("AcmeTV", TvBrandFormatter.pickPreferredBrand("AcmeTV", "LG"))
        assertEquals("AcmeTV", TvBrandFormatter.pickPreferredBrand("AcmeTV", "LG Electronics"))
        assertEquals("AcmeTV", TvBrandFormatter.pickPreferredBrand("AcmeTV", null))
        assertEquals("LG", TvBrandFormatter.pickPreferredBrand(null, "LG Electronics"))
    }

    @Test
    fun formatWebOsDeviceNameFormatsTrademarkSafeBrandAndFallback() {
        assertEquals("AcmeTV Smart TV", TvBrandFormatter.formatWebOsDeviceName("AcmeTV"))
        assertEquals("LG Smart TV", TvBrandFormatter.formatWebOsDeviceName("LG Electronics"))
        assertEquals("Smart TV", TvBrandFormatter.formatWebOsDeviceName(null))
    }

    @Test
    fun applyDetectedBrandRenamesGenericNamesAndPreservesCustomNames() {
        val generic = TvDevice(
            id = "lg_192.168.8.35",
            name = "Smart TV 65HUB1",
            ip = "192.168.8.35"
        )
        val updatedGeneric = TvBrandFormatter.applyDetectedBrand(
            device = generic,
            rawBrand = "AcmeTV",
            modelName = "65HUB1",
            serialNumber = "SKJY107",
            receiverType = "DVB"
        )
        assertEquals("AcmeTV", updatedGeneric.brand)
        assertEquals("AcmeTV Smart TV", updatedGeneric.name)
        assertEquals("65HUB1", updatedGeneric.modelName)
        assertEquals("SKJY107", updatedGeneric.serialNumber)
        assertEquals("DVB", updatedGeneric.receiverType)

        val oldLgGeneric = TvDevice(
            id = "lg_192.168.8.35",
            name = "LG webOS TV",
            brand = "LG",
            ip = "192.168.8.35"
        )
        val upgradedOem = TvBrandFormatter.applyDetectedBrand(oldLgGeneric, "AcmeTV")
        assertEquals("AcmeTV", upgradedOem.brand)
        assertEquals("AcmeTV Smart TV", upgradedOem.name)

        val customNamed = TvDevice(
            id = "lg_192.168.8.35",
            name = "Гостиная",
            ip = "192.168.8.35"
        )
        assertFalse(TvBrandFormatter.shouldAutoRename(customNamed.name, "AcmeTV"))
        val updatedCustom = TvBrandFormatter.applyDetectedBrand(customNamed, "AcmeTV", "65HUB1")
        assertEquals("AcmeTV", updatedCustom.brand)
        assertEquals("Гостиная", updatedCustom.name)
        assertEquals("65HUB1", updatedCustom.modelName)
        assertTrue(TvBrandFormatter.shouldAutoRename("192.168.8.35", "AcmeTV"))
    }
}
