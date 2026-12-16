package com.remotecontrol.tv.driver.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import android.util.Log
import kotlin.math.abs

/**
 * Abstraction over Android IR blaster hardware for power wake fallback.
 */
interface TvIrTransmitter {
    fun hasIrEmitter(): Boolean
    fun transmitPowerOn(): Boolean
    fun transmitPowerToggle(): Boolean
}

/**
 * Standard 32-bit NEC IR frame encoder for LG / webOS TVs.
 */
object NecIrEncoder {

    const val LG_CARRIER_HZ = 38000
    const val LG_POWER_ON_CODE: Long = 0x20DF23DCL
    const val LG_POWER_TOGGLE_CODE: Long = 0x20DF10EFL

    private const val LEADER_MARK_US = 9000
    private const val LEADER_SPACE_US = 4500
    private const val BIT_MARK_US = 560
    private const val ONE_SPACE_US = 1690
    private const val ZERO_SPACE_US = 560
    private const val STOP_MARK_US = 560

    fun encodeNec32(code: Long): IntArray {
        val pattern = IntArray(67)
        pattern[0] = LEADER_MARK_US
        pattern[1] = LEADER_SPACE_US
        var idx = 2
        for (bit in 31 downTo 0) {
            val isOne = ((code ushr bit) and 1L) == 1L
            pattern[idx++] = BIT_MARK_US
            pattern[idx++] = if (isOne) ONE_SPACE_US else ZERO_SPACE_US
        }
        pattern[idx] = STOP_MARK_US
        return pattern
    }

    fun pickCarrierHz(ranges: List<IntRange>, preferredHz: Int = LG_CARRIER_HZ): Int {
        if (ranges.isEmpty()) return preferredHz
        if (ranges.any { preferredHz in it }) return preferredHz

        var bestHz = preferredHz
        var bestDistance = Int.MAX_VALUE
        for (range in ranges) {
            if (range.isEmpty()) continue
            val candidate = when {
                preferredHz < range.first -> range.first
                preferredHz > range.last -> range.last
                else -> preferredHz
            }
            val distance = abs(candidate - preferredHz)
            if (distance < bestDistance) {
                bestDistance = distance
                bestHz = candidate
            }
        }
        return bestHz
    }
}

class AndroidIrBlaster(context: Context) : TvIrTransmitter {

    private val irManager: ConsumerIrManager? by lazy {
        runCatching {
            context.applicationContext.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        }.getOrNull()
    }

    override fun hasIrEmitter(): Boolean {
        return runCatching { irManager?.hasIrEmitter() == true }.getOrDefault(false)
    }

    override fun transmitPowerOn(): Boolean = transmitNec(NecIrEncoder.LG_POWER_ON_CODE)

    override fun transmitPowerToggle(): Boolean = transmitNec(NecIrEncoder.LG_POWER_TOGGLE_CODE)

    private fun transmitNec(code: Long): Boolean {
        if (!hasIrEmitter()) return false
        val manager = irManager ?: return false
        return runCatching {
            val ranges = manager.carrierFrequencies
                ?.map { it.minFrequency..it.maxFrequency }
                .orEmpty()
            val freqHz = NecIrEncoder.pickCarrierHz(ranges, NecIrEncoder.LG_CARRIER_HZ)
            val pattern = NecIrEncoder.encodeNec32(code)
            manager.transmit(freqHz, pattern)
            Log.d(TAG, "Transmitted NEC IR code=0x${code.toString(16)} at ${freqHz}Hz")
            true
        }.onFailure { err ->
            Log.w(TAG, "IR transmit failed for code=0x${code.toString(16)}", err)
        }.getOrDefault(false)
    }

    companion object {
        private const val TAG = "AndroidIrBlaster"
    }
}
