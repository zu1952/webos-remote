package com.remotecontrol.tv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPresetLogicTest {

    private val twoPresets = listOf(
        AudioOutputPreset("tv", "TV", AudioPresetIcon.TV, "tv_speaker"),
        AudioOutputPreset("hp", "Headphones", AudioPresetIcon.HEADPHONES, "bt_soundbar")
    )

    private val fourPresets = listOf(
        AudioOutputPreset("tv", "TV", AudioPresetIcon.TV, "tv_speaker"),
        AudioOutputPreset("hp", "Headphones", AudioPresetIcon.HEADPHONES, "bt_soundbar"),
        AudioOutputPreset("sb", "Soundbar", AudioPresetIcon.SOUNDBAR, "external_arc"),
        AudioOutputPreset("ht", "Home Theater", AudioPresetIcon.HOME_THEATER, "external_optical")
    )

    @Test
    fun cycleNextPreset_twoTabs() {
        assertEquals("bt_soundbar", AudioPresetLogic.cycleNextPreset(twoPresets, "tv_speaker")?.outputId)
        assertEquals("tv_speaker", AudioPresetLogic.cycleNextPreset(twoPresets, "bt_soundbar")?.outputId)
        assertEquals("tv_speaker", AudioPresetLogic.cycleNextPreset(twoPresets, "unknown_output")?.outputId)
        assertNull(AudioPresetLogic.cycleNextPreset(emptyList(), "tv_speaker"))
    }

    @Test
    fun cycleNextPreset_fourTabsWrapsAround() {
        assertEquals("bt_soundbar", AudioPresetLogic.cycleNextPreset(fourPresets, "tv_speaker")?.outputId)
        assertEquals("external_arc", AudioPresetLogic.cycleNextPreset(fourPresets, "bt_soundbar")?.outputId)
        assertEquals("external_optical", AudioPresetLogic.cycleNextPreset(fourPresets, "external_arc")?.outputId)
        assertEquals("tv_speaker", AudioPresetLogic.cycleNextPreset(fourPresets, "external_optical")?.outputId)
    }

    @Test
    fun activeAndNextPreset_handlesMatchesAndFallback() {
        val pairAtSb = AudioPresetLogic.activeAndNextPreset(fourPresets, "external_arc")!!
        assertEquals(2, pairAtSb.first)
        assertEquals("sb", pairAtSb.second.id)
        assertEquals("ht", pairAtSb.third.id)

        val pairUnknown = AudioPresetLogic.activeAndNextPreset(fourPresets, "something_else")!!
        assertEquals(0, pairUnknown.first)
        assertEquals("tv", pairUnknown.second.id)
        assertEquals("hp", pairUnknown.third.id)
    }

    @Test
    fun bluetoothFallbackAndBadge_behaveForFreeAndProModes() {
        val freePresets = listOf(
            AudioOutputPreset("tv", "TV", AudioPresetIcon.TV, "tv_speaker"),
            AudioOutputPreset("hp", "Headphones", AudioPresetIcon.HEADPHONES, "headphone")
        )
        // Free mode: bt_soundbar matches headphone tab and cycles back to tv_speaker
        assertEquals("tv_speaker", AudioPresetLogic.cycleNextPreset(freePresets, "bt_soundbar")?.outputId)
        val activeBt = AudioPresetLogic.activeAndNextPreset(freePresets, "bt_soundbar")!!
        assertEquals(1, activeBt.first)
        assertEquals("hp", activeBt.second.id)
        assertTrue(AudioPresetLogic.shouldShowBluetoothBadge(freePresets[1], "bt_soundbar", isActivePreset = true))
        assertFalse(AudioPresetLogic.shouldShowBluetoothBadge(freePresets[1], "headphone", isActivePreset = true))
        assertFalse(AudioPresetLogic.shouldShowBluetoothBadge(freePresets[1], "tv_speaker", isActivePreset = false))
        assertEquals("bt_soundbar", AudioPresetLogic.fallbackOutputFor(freePresets, freePresets[1]))
        assertNull(AudioPresetLogic.fallbackOutputFor(freePresets, freePresets[0]))

        // Pro mode: explicit bt_soundbar tab shows Bluetooth badge automatically and disables fallback
        val proWithBt = listOf(
            AudioOutputPreset("tv", "TV", AudioPresetIcon.TV, "tv_speaker"),
            AudioOutputPreset("hp", "Headphones", AudioPresetIcon.HEADPHONES, "headphone"),
            AudioOutputPreset("bt", "BT Headphones", AudioPresetIcon.HEADPHONES, "bt_soundbar")
        )
        assertNull(AudioPresetLogic.fallbackOutputFor(proWithBt, proWithBt[1]))
        assertTrue(AudioPresetLogic.shouldShowBluetoothBadge(proWithBt[2], "tv_speaker", isActivePreset = false))
    }
}
