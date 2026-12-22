package com.remotecontrol.tv.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.remotecontrol.tv.MainActivity
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.storage.PairingStore
import com.remotecontrol.tv.core.storage.PersistedSleepTimer
import com.remotecontrol.tv.driver.webos.LgWebOsController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SleepTimerMode {
    APP_BACKGROUND,
    TV_NATIVE
}

data class SleepTimerSnapshot(
    val endAtEpochMs: Long? = null,
    val remainingSec: Int? = null,
    val mode: SleepTimerMode = SleepTimerMode.APP_BACKGROUND,
    val deviceId: String? = null
)

object SleepTimerManager {

    private const val TAG = "SleepTimerManager"
    const val ACTION_FIRE = "dev.zu1952.webosremote.action.SLEEP_TIMER_FIRE"
    const val ACTION_WARN = "dev.zu1952.webosremote.action.SLEEP_TIMER_WARN"
    const val ACTION_CANCEL = "dev.zu1952.webosremote.action.SLEEP_TIMER_CANCEL"

    private const val CHANNEL_ID = "tv_sleep_timer"
    private const val NOTIFICATION_ID = 4101
    private const val FIRE_REQUEST_CODE = 4102
    private const val WARN_REQUEST_CODE = 4103
    private const val CANCEL_REQUEST_CODE = 4104
    private const val OPEN_REQUEST_CODE = 4105
    private const val WARNING_LEAD_MS = 60_000L
    private const val MIN_DELAY_FOR_WARNING_MS = 65_000L

    private val lock = Any()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(SleepTimerSnapshot())
    val state: StateFlow<SleepTimerSnapshot> = _state.asStateFlow()

    @Volatile
    var activeTurnOffProvider: (suspend (deviceId: String) -> Boolean)? = null

    @Volatile
    var activeToastProvider: (suspend (deviceId: String, message: String) -> Boolean)? = null

    fun computeRemainingSec(endAtEpochMs: Long, nowEpochMs: Long): Int {
        val diff = endAtEpochMs - nowEpochMs
        if (diff <= 0L) return 0
        return ((diff + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    fun computeWarningEpochMs(endAtEpochMs: Long, nowEpochMs: Long): Long? {
        val remainingMs = endAtEpochMs - nowEpochMs
        return if (remainingMs > MIN_DELAY_FOR_WARNING_MS) {
            endAtEpochMs - WARNING_LEAD_MS
        } else {
            null
        }
    }

    fun updateRemaining(endAtEpochMs: Long, mode: SleepTimerMode, deviceId: String?) {
        val rem = computeRemainingSec(endAtEpochMs, System.currentTimeMillis())
        if (rem <= 0) {
            _state.value = SleepTimerSnapshot()
        } else {
            _state.value = SleepTimerSnapshot(
                endAtEpochMs = endAtEpochMs,
                remainingSec = rem,
                mode = mode,
                deviceId = deviceId
            )
        }
    }

    fun restoreFromStore(context: Context): SleepTimerSnapshot {
        val appContext = context.applicationContext
        val store = PairingStore(appContext)
        val persisted = store.getSleepTimer()
        if (persisted == null) {
            _state.value = SleepTimerSnapshot()
            return _state.value
        }
        val mode = if (persisted.mode == SleepTimerMode.TV_NATIVE.name) {
            SleepTimerMode.TV_NATIVE
        } else {
            SleepTimerMode.APP_BACKGROUND
        }
        val now = System.currentTimeMillis()
        val rem = computeRemainingSec(persisted.endAtEpochMs, now)
        if (rem <= 0) {
            if (mode == SleepTimerMode.TV_NATIVE) {
                store.clearSleepTimer()
                _state.value = SleepTimerSnapshot()
                return _state.value
            }
            // Background timer reached deadline while process wasn't running: trigger immediate fire if recent
            val overdueMs = now - persisted.endAtEpochMs
            if (overdueMs <= 10 * 60_000L) {
                backgroundScope.launch {
                    fireBackgroundTimerIfPending(appContext)
                }
            } else {
                cancel(appContext)
            }
            return _state.value
        }
        val snapshot = SleepTimerSnapshot(
            endAtEpochMs = persisted.endAtEpochMs,
            remainingSec = rem,
            mode = mode,
            deviceId = persisted.deviceId
        )
        _state.value = snapshot
        if (mode == SleepTimerMode.APP_BACKGROUND) {
            scheduleAlarms(appContext, persisted.endAtEpochMs)
            showTimerNotification(appContext, persisted.endAtEpochMs)
        }
        return snapshot
    }

    fun startBackgroundTimer(context: Context, deviceId: String, endAtEpochMs: Long) {
        val appContext = context.applicationContext
        synchronized(lock) {
            PairingStore(appContext).saveSleepTimer(
                PersistedSleepTimer(
                    endAtEpochMs = endAtEpochMs,
                    deviceId = deviceId,
                    mode = SleepTimerMode.APP_BACKGROUND.name
                )
            )
            updateRemaining(endAtEpochMs, SleepTimerMode.APP_BACKGROUND, deviceId)
            scheduleAlarms(appContext, endAtEpochMs)
            showTimerNotification(appContext, endAtEpochMs)
        }
    }

    fun startNativeTimer(context: Context, deviceId: String, endAtEpochMs: Long) {
        val appContext = context.applicationContext
        synchronized(lock) {
            cancelAlarms(appContext)
            dismissTimerNotification(appContext)
            PairingStore(appContext).saveSleepTimer(
                PersistedSleepTimer(
                    endAtEpochMs = endAtEpochMs,
                    deviceId = deviceId,
                    mode = SleepTimerMode.TV_NATIVE.name
                )
            )
            updateRemaining(endAtEpochMs, SleepTimerMode.TV_NATIVE, deviceId)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        synchronized(lock) {
            PairingStore(appContext).clearSleepTimer()
            _state.value = SleepTimerSnapshot()
            cancelAlarms(appContext)
            dismissTimerNotification(appContext)
        }
    }

    fun clearLocalState() {
        _state.value = SleepTimerSnapshot()
    }

    fun claimBackgroundTimerForFire(context: Context): PersistedSleepTimer? {
        val appContext = context.applicationContext
        return synchronized(lock) {
            val store = PairingStore(appContext)
            val persisted = store.getSleepTimer() ?: return@synchronized null
            if (persisted.mode != SleepTimerMode.APP_BACKGROUND.name) {
                return@synchronized null
            }
            store.clearSleepTimer()
            _state.value = SleepTimerSnapshot()
            cancelAlarms(appContext)
            dismissTimerNotification(appContext)
            persisted
        }
    }

    suspend fun fireBackgroundTimerIfPending(context: Context): Boolean {
        val appContext = context.applicationContext
        val claimed = claimBackgroundTimerForFire(appContext) ?: return false
        return executePowerOff(appContext, claimed.deviceId)
    }

    suspend fun sendWarningToast(context: Context, deviceId: String) {
        val appContext = context.applicationContext
        val store = PairingStore(appContext)
        AppLocaleManager.updateCurrent(store.getAppLanguage())
        val message = AppLocaleManager.tr(
            ru = "ТВ выключится через 1 минуту",
            en = "TV will turn off in 1 minute",
            fr = "La TV s'éteindra dans 1 minute",
            es = "El TV se apagará en 1 minuto",
            de = "TV schaltet sich in 1 Minute aus",
            ar = "سيُغلق التلفاز خلال دقيقة واحدة",
            zhHant = "電視將於 1 分鐘後關機",
            ko = "1분 후 TV가 꺼집니다",
            ja = "1分後にテレビの電源が切れます"
        )
        val handledByActive = runCatching {
            activeToastProvider?.invoke(deviceId, message) == true
        }.getOrDefault(false)
        if (handledByActive) return

        val device = store.getSavedDevices().firstOrNull { it.id == deviceId }
            ?: store.getSavedDevices().firstOrNull()
            ?: return
        val controller = LgWebOsController(store)
        try {
            controller.connect(device)
            if (controller.state.value.status == ConnectionStatus.CONNECTED) {
                controller.showToast(message)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Best effort only
        } finally {
            controller.close()
        }
    }

    suspend fun executePowerOff(context: Context, deviceId: String): Boolean {
        val activeSucceeded = runCatching {
            activeTurnOffProvider?.invoke(deviceId) == true
        }.getOrDefault(false)
        if (activeSucceeded) {
            Log.d(TAG, "Sleep timer turned off TV via active controller")
            return true
        }

        val appContext = context.applicationContext
        val store = PairingStore(appContext)
        val device = store.getSavedDevices().firstOrNull { it.id == deviceId }
            ?: store.getSavedDevices().firstOrNull()
        if (device == null) {
            Log.w(TAG, "Sleep timer fired, but no saved TV device found for $deviceId")
            return false
        }

        repeat(2) { attempt ->
            val controller = LgWebOsController(store)
            try {
                controller.connect(device)
                if (controller.state.value.status == ConnectionStatus.CONNECTED) {
                    val ok = controller.turnOffAndConfirm()
                    Log.d(TAG, "Sleep timer one-shot turnOff attempt=${attempt + 1} ok=$ok")
                    if (ok) return true
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "Sleep timer one-shot turnOff error: ${t.message}")
            } finally {
                controller.close()
            }
            if (attempt == 0) {
                delay(1000L)
            }
        }
        return false
    }

    private fun scheduleAlarms(context: Context, endAtEpochMs: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        scheduleSingleAlarm(am, endAtEpochMs, alarmPendingIntent(context, ACTION_FIRE, FIRE_REQUEST_CODE))

        val warnAt = computeWarningEpochMs(endAtEpochMs, System.currentTimeMillis())
        val warnPi = alarmPendingIntent(context, ACTION_WARN, WARN_REQUEST_CODE)
        if (warnAt != null) {
            scheduleSingleAlarm(am, warnAt, warnPi)
        } else {
            am.cancel(warnPi)
        }
    }

    private fun scheduleSingleAlarm(am: AlarmManager, triggerAtMs: Long, pi: PendingIntent) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }.onFailure {
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }
    }

    private fun cancelAlarms(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            am.cancel(alarmPendingIntent(context, ACTION_FIRE, FIRE_REQUEST_CODE))
            am.cancel(alarmPendingIntent(context, ACTION_WARN, WARN_REQUEST_CODE))
        }
    }

    private fun alarmPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context.applicationContext, SleepTimerAlarmReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun showTimerNotification(context: Context, endAtEpochMs: Long) {
        val appContext = context.applicationContext
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
        if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) return

        AppLocaleManager.updateCurrent(PairingStore(appContext).getAppLanguage())
        ensureNotificationChannel(nm)
        val notification = buildTimerNotification(appContext, endAtEpochMs)
        runCatching {
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun dismissTimerNotification(context: Context) {
        val nm = context.applicationContext.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            nm.cancel(NOTIFICATION_ID)
        }
    }

    private fun ensureNotificationChannel(nm: NotificationManager) {
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        val channelName = AppLocaleManager.tr(
            ru = "Таймер сна ТВ",
            en = "TV Sleep Timer",
            fr = "Minuterie de veille TV",
            es = "Temporizador del TV",
            de = "TV-Sleep-Timer",
            ar = "مؤقت نوم التلفاز",
            zhHant = "電視睡眠定時器",
            ko = "TV 취침 예약",
            ja = "テレビ スリープタイマー"
        )
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                channelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        } else if (existing.name != channelName) {
            existing.name = channelName
            nm.createNotificationChannel(existing)
        }
    }

    private fun buildTimerNotification(context: Context, endAtEpochMs: Long): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            OPEN_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelPendingIntent = alarmPendingIntent(context, ACTION_CANCEL, CANCEL_REQUEST_CODE)

        val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(endAtEpochMs))
        val title = AppLocaleManager.tr(
            ru = "Таймер сна ТВ",
            en = "TV Sleep Timer",
            fr = "Minuterie de veille TV",
            es = "Temporizador del TV",
            de = "TV-Sleep-Timer",
            ar = "مؤقت نوم التلفاز",
            zhHant = "電視睡眠定時器",
            ko = "TV 취침 예약",
            ja = "テレビ スリープタイマー"
        )
        val body = AppLocaleManager.tr(
            ru = "Выключение в $timeText",
            en = "TV turns off at $timeText",
            fr = "Extinction à $timeText",
            es = "El TV se apaga a las $timeText",
            de = "TV schaltet um $timeText aus",
            ar = "سيُغلق التلفاز في $timeText",
            zhHant = "將於 $timeText 關機",
            ko = "${timeText}에 TV 종료",
            ja = "$timeText に電源オフ"
        )
        val cancelLabel = AppLocaleManager.tr(
            ru = "Отменить",
            en = "Cancel",
            fr = "Annuler",
            es = "Cancelar",
            de = "Abbrechen",
            ar = "إلغاء",
            zhHant = "取消",
            ko = "취소",
            ja = "キャンセル"
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setWhen(endAtEpochMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, cancelLabel, cancelPendingIntent)
            .build()
    }
}
