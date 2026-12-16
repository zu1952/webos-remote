package com.remotecontrol.tv.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.remotecontrol.tv.core.storage.PairingStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class SleepTimerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        when (intent?.action) {
            SleepTimerManager.ACTION_CANCEL -> {
                SleepTimerManager.cancel(appContext)
                return
            }

            SleepTimerManager.ACTION_WARN -> {
                val persisted = PairingStore(appContext).getSleepTimer() ?: return
                if (persisted.mode != SleepTimerMode.APP_BACKGROUND.name) return
                if (SleepTimerManager.computeRemainingSec(persisted.endAtEpochMs, System.currentTimeMillis()) <= 0) {
                    return
                }

                val pendingResult = goAsync()
                val wakeLock = acquireShortWakeLock(appContext, "RemoteControl:SleepTimerWarn", 10_000L)
                receiverScope.launch {
                    try {
                        withTimeoutOrNull(7_000L) {
                            SleepTimerManager.sendWarningToast(appContext, persisted.deviceId)
                        }
                    } finally {
                        releaseWakeLock(wakeLock)
                        pendingResult.finish()
                    }
                }
            }

            else -> {
                val claimed = SleepTimerManager.claimBackgroundTimerForFire(appContext) ?: return
                val pendingResult = goAsync()
                val wakeLock = acquireShortWakeLock(appContext, "RemoteControl:SleepTimerFire", 12_000L)
                receiverScope.launch {
                    try {
                        withTimeoutOrNull(9_000L) {
                            SleepTimerManager.executePowerOff(appContext, claimed.deviceId)
                        }
                    } finally {
                        releaseWakeLock(wakeLock)
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun acquireShortWakeLock(
        context: Context,
        tag: String,
        timeoutMs: Long
    ): PowerManager.WakeLock? {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        return pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag).apply {
            setReferenceCounted(false)
            runCatching { acquire(timeoutMs) }
        }
    }

    private fun releaseWakeLock(wakeLock: PowerManager.WakeLock?) {
        if (wakeLock?.isHeld == true) {
            runCatching { wakeLock.release() }
        }
    }

    private companion object {
        val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
