package com.remotecontrol.tv.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepTimerManagerTest {

    @Test
    fun computeRemainingSecRoundsUpAndClampsAtZero() {
        assertEquals(60, SleepTimerManager.computeRemainingSec(60_000L, 0L))
        assertEquals(60, SleepTimerManager.computeRemainingSec(59_001L, 0L))
        assertEquals(1, SleepTimerManager.computeRemainingSec(1L, 0L))
        assertEquals(0, SleepTimerManager.computeRemainingSec(1000L, 1000L))
        assertEquals(0, SleepTimerManager.computeRemainingSec(1000L, 5000L))
    }

    @Test
    fun computeWarningEpochMsSchedulesOnlyWhenLongerThanThreshold() {
        assertEquals(40_000L, SleepTimerManager.computeWarningEpochMs(100_000L, 0L))
        assertNull(SleepTimerManager.computeWarningEpochMs(60_000L, 0L))
        assertNull(SleepTimerManager.computeWarningEpochMs(65_000L, 0L))
        assertNull(SleepTimerManager.computeWarningEpochMs(10_000L, 20_000L))
    }

    @Test
    fun updateRemainingAndClearLocalStateManageSnapshotFlow() {
        SleepTimerManager.clearLocalState()
        assertNull(SleepTimerManager.state.value.endAtEpochMs)
        assertNull(SleepTimerManager.state.value.remainingSec)

        val futureEnd = System.currentTimeMillis() + 120_000L
        SleepTimerManager.updateRemaining(futureEnd, SleepTimerMode.APP_BACKGROUND, "tv-1")
        assertEquals(futureEnd, SleepTimerManager.state.value.endAtEpochMs)
        assertEquals(SleepTimerMode.APP_BACKGROUND, SleepTimerManager.state.value.mode)
        assertEquals("tv-1", SleepTimerManager.state.value.deviceId)

        SleepTimerManager.clearLocalState()
        assertNull(SleepTimerManager.state.value.endAtEpochMs)
        assertNull(SleepTimerManager.state.value.remainingSec)

        // Past timestamp clears local snapshot immediately
        SleepTimerManager.updateRemaining(System.currentTimeMillis() - 1000L, SleepTimerMode.TV_NATIVE, "tv-1")
        assertNull(SleepTimerManager.state.value.endAtEpochMs)
    }
}
