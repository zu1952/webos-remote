package com.remotecontrol.tv.core.storage

import android.content.Context
import android.content.SharedPreferences
import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.model.AudioOutputPreset
import com.remotecontrol.tv.core.model.AudioPresetIcon
import com.remotecontrol.tv.core.model.AudioPresetLogic
import com.remotecontrol.tv.core.model.ControlMode
import com.remotecontrol.tv.core.model.SearchInputMode
import com.remotecontrol.tv.core.model.TvBrandFormatter
import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.core.model.TvFormFactor
import com.remotecontrol.tv.core.model.TvPlatform
import com.remotecontrol.tv.network.LocalCertPinStore
import org.json.JSONArray
import org.json.JSONObject

data class PersistedSleepTimer(
    val endAtEpochMs: Long,
    val deviceId: String,
    val mode: String
)

class PairingStore(context: Context) : LocalCertPinStore {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getClientKey(deviceKeyId: String): String? =
        prefs.getString("$KEY_CLIENT_PREFIX$deviceKeyId", null)

    fun saveClientKey(deviceKeyId: String, clientKey: String) {
        prefs.edit().putString("$KEY_CLIENT_PREFIX$deviceKeyId", clientKey).apply()
    }

    override fun getTlsCertPin(host: String): String? =
        prefs.getString("$KEY_TLS_PIN_PREFIX$host", null)?.takeIf { it.isNotBlank() }

    override fun saveTlsCertPin(host: String, sha256Hex: String) {
        prefs.edit().putString("$KEY_TLS_PIN_PREFIX$host", sha256Hex).apply()
    }

    override fun clearTlsCertPin(host: String) {
        prefs.edit().remove("$KEY_TLS_PIN_PREFIX$host").apply()
    }

    fun getTouchpadSensitivity(): Float =
        prefs.getFloat(KEY_TOUCHPAD_SENSITIVITY, DEFAULT_TOUCHPAD_SENSITIVITY)
            .coerceIn(MIN_TOUCHPAD_SENSITIVITY, MAX_TOUCHPAD_SENSITIVITY)

    fun saveTouchpadSensitivity(value: Float) {
        val clamped = value.coerceIn(MIN_TOUCHPAD_SENSITIVITY, MAX_TOUCHPAD_SENSITIVITY)
        prefs.edit().putFloat(KEY_TOUCHPAD_SENSITIVITY, clamped).apply()
    }

    fun getRoomSoundOutput(deviceId: String): String =
        prefs.getString("$KEY_ROOM_AUDIO_PREFIX$deviceId", null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_ROOM_SOUND_OUTPUT

    fun getPersonalSoundOutput(deviceId: String): String =
        prefs.getString("$KEY_PERSONAL_AUDIO_PREFIX$deviceId", null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_PERSONAL_SOUND_OUTPUT

    fun saveSoundOutputRoles(deviceId: String, roomOutput: String, personalOutput: String) {
        prefs.edit()
            .putString("$KEY_ROOM_AUDIO_PREFIX$deviceId", roomOutput)
            .putString("$KEY_PERSONAL_AUDIO_PREFIX$deviceId", personalOutput)
            .apply()
    }

    fun getAudioPresets(deviceId: String): List<AudioOutputPreset> {
        val raw = prefs.getString("$KEY_AUDIO_PRESETS_PREFIX$deviceId", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val icon = runCatching {
                            AudioPresetIcon.valueOf(obj.optString("icon").takeIf { it.isNotBlank() } ?: AudioPresetIcon.CUSTOM.name)
                        }.getOrDefault(AudioPresetIcon.CUSTOM)
                        val outputId = obj.optString("outputId").takeIf { it.isNotBlank() } ?: continue
                        add(AudioOutputPreset(id = id, name = name, icon = icon, outputId = outputId))
                    }
                }
            }.getOrDefault(emptyList())
            if (parsed.size >= AudioPresetLogic.MIN_PRESETS) {
                return parsed
            }
        }
        val legacyRoom = prefs.getString("$KEY_ROOM_AUDIO_PREFIX$deviceId", null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_ROOM_SOUND_OUTPUT
        val legacyPersonal = prefs.getString("$KEY_PERSONAL_AUDIO_PREFIX$deviceId", null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_PERSONAL_SOUND_OUTPUT
        return AudioPresetLogic.defaultPresets(
            tvOutputId = legacyRoom,
            headphonesOutputId = legacyPersonal
        )
    }

    fun saveAudioPresets(deviceId: String, presets: List<AudioOutputPreset>) {
        val arr = JSONArray()
        presets.forEach { preset ->
            arr.put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("icon", preset.icon.name)
                    put("outputId", preset.outputId)
                }
            )
        }
        prefs.edit()
            .putString("$KEY_AUDIO_PRESETS_PREFIX$deviceId", arr.toString())
            .apply()
    }

    fun getSearchInputMode(): SearchInputMode {
        val raw = prefs.getString(KEY_SEARCH_INPUT_MODE, null)
        return runCatching {
            if (raw.isNullOrBlank()) SearchInputMode.VOICE else SearchInputMode.valueOf(raw)
        }.getOrDefault(SearchInputMode.VOICE)
    }

    fun saveSearchInputMode(mode: SearchInputMode) {
        prefs.edit().putString(KEY_SEARCH_INPUT_MODE, mode.name).apply()
    }

    fun getAppLanguage(): AppLanguage {
        val raw = prefs.getString(KEY_APP_LANGUAGE, null)
        return runCatching {
            if (raw.isNullOrBlank()) AppLanguage.SYSTEM else AppLanguage.valueOf(raw)
        }.getOrDefault(AppLanguage.SYSTEM)
    }

    fun saveAppLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, language.name).commit()
    }

    fun getAutoCinemaMode(): Boolean = prefs.getBoolean(KEY_AUTO_CINEMA_MODE, true)

    fun saveAutoCinemaMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CINEMA_MODE, enabled).apply()
    }

    fun getSupportWhatsAppPhone(defaultPhone: String): String =
        prefs.getString(KEY_SUPPORT_WHATSAPP_PHONE, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: defaultPhone

    fun saveSupportWhatsAppPhone(phone: String) {
        prefs.edit().putString(KEY_SUPPORT_WHATSAPP_PHONE, phone.trim()).apply()
    }

    fun getSupportCity(): String? =
        prefs.getString(KEY_SUPPORT_CITY, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    fun saveSupportCity(city: String) {
        val clean = city.trim()
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_SUPPORT_CITY).apply()
        } else {
            prefs.edit().putString(KEY_SUPPORT_CITY, clean).apply()
        }
    }

    fun isWolGuideDismissed(): Boolean = prefs.getBoolean(KEY_WOL_GUIDE_DISMISSED, false)

    fun setWolGuideDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_WOL_GUIDE_DISMISSED, dismissed).apply()
    }

    fun getKeepScreenAwake(): Boolean = prefs.getBoolean(KEY_KEEP_SCREEN_AWAKE, false)

    fun saveKeepScreenAwake(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_AWAKE, enabled).apply()
    }

    fun getBackgroundKeepAlive(): Boolean = prefs.getBoolean(KEY_BACKGROUND_KEEP_ALIVE, false)

    fun saveBackgroundKeepAlive(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_KEEP_ALIVE, enabled).apply()
    }

    fun getSubscriptionTier(): String? =
        prefs.getString(KEY_SUBSCRIPTION_TIER, null)?.takeIf { it.isNotBlank() }

    fun saveSubscriptionTier(tier: String) {
        prefs.edit().putString(KEY_SUBSCRIPTION_TIER, tier).apply()
    }

    fun getTrialEndEpochMs(): Long = prefs.getLong(KEY_TRIAL_END_EPOCH_MS, 0L)

    fun saveTrialEndEpochMs(endMs: Long) {
        prefs.edit().putLong(KEY_TRIAL_END_EPOCH_MS, endMs).apply()
    }

    fun isPaywallOnboardingShown(): Boolean = prefs.getBoolean(KEY_PAYWALL_ONBOARDING_SHOWN, false)

    fun setPaywallOnboardingShown(shown: Boolean) {
        prefs.edit().putBoolean(KEY_PAYWALL_ONBOARDING_SHOWN, shown).apply()
    }

    fun getSleepTimer(): PersistedSleepTimer? {
        val endAt = prefs.getLong(KEY_SLEEP_TIMER_END_AT_MS, 0L)
        if (endAt <= 0L) return null
        val deviceId = prefs.getString(KEY_SLEEP_TIMER_DEVICE_ID, null)?.takeIf { it.isNotBlank() } ?: "default"
        val mode = prefs.getString(KEY_SLEEP_TIMER_MODE, null)?.takeIf { it.isNotBlank() } ?: "APP_BACKGROUND"
        return PersistedSleepTimer(endAtEpochMs = endAt, deviceId = deviceId, mode = mode)
    }

    fun saveSleepTimer(timer: PersistedSleepTimer) {
        prefs.edit()
            .putLong(KEY_SLEEP_TIMER_END_AT_MS, timer.endAtEpochMs)
            .putString(KEY_SLEEP_TIMER_DEVICE_ID, timer.deviceId)
            .putString(KEY_SLEEP_TIMER_MODE, timer.mode)
            .apply()
    }

    fun clearSleepTimer() {
        prefs.edit()
            .remove(KEY_SLEEP_TIMER_END_AT_MS)
            .remove(KEY_SLEEP_TIMER_DEVICE_ID)
            .remove(KEY_SLEEP_TIMER_MODE)
            .apply()
    }

    fun getYouTubeScreenId(deviceId: String): String? =
        prefs.getString("$KEY_YOUTUBE_SCREEN_ID_PREFIX$deviceId", null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    fun saveYouTubeScreenId(deviceId: String, screenId: String) {
        val clean = screenId.trim()
        if (clean.isEmpty()) return
        prefs.edit().putString("$KEY_YOUTUBE_SCREEN_ID_PREFIX$deviceId", clean).apply()
    }

    fun clearYouTubeScreenId(deviceId: String) {
        prefs.edit().remove("$KEY_YOUTUBE_SCREEN_ID_PREFIX$deviceId").apply()
    }

    fun getLastControlMode(deviceId: String): ControlMode? {
        val raw = prefs.getString("$KEY_LAST_MODE_PREFIX$deviceId", null) ?: return null
        return runCatching { ControlMode.valueOf(raw) }.getOrNull()
    }

    fun getLastContextAppId(deviceId: String): String? =
        prefs.getString("$KEY_LAST_APP_PREFIX$deviceId", null)?.takeIf { it.isNotBlank() }

    fun saveLastSessionState(deviceId: String, mode: ControlMode, contextAppId: String? = null) {
        val editor = prefs.edit().putString("$KEY_LAST_MODE_PREFIX$deviceId", mode.name)
        if (mode == ControlMode.APP_CONTEXT) {
            val cleanAppId = contextAppId?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanAppId != null) {
                editor.putString("$KEY_LAST_APP_PREFIX$deviceId", cleanAppId)
            }
        } else {
            editor.remove("$KEY_LAST_APP_PREFIX$deviceId")
        }
        editor.apply()
    }

    fun getSavedDevices(): List<TvDevice> {
        val raw = prefs.getString(KEY_DEVICES, null) ?: return emptyList()
        return parseSavedDevicesJson(raw)
    }

    fun saveDevice(device: TvDevice) {
        val current = getSavedDevices()
        val targetMac = normalizeMac(device.macAddress)
        val existingMatch = current.firstOrNull {
            it.id == device.id ||
                it.ip == device.ip ||
                (targetMac != null &&
                    it.platform == device.platform &&
                    normalizeMac(it.macAddress) == targetMac)
        }

        val merged = if (existingMatch != null && existingMatch.id != device.id) {
            val useExistingName = device.name.isBlank() || device.name.equals("Smart TV", ignoreCase = true)
            val resolvedName = if (useExistingName && existingMatch.name.isNotBlank()) {
                existingMatch.name
            } else {
                device.name
            }
            val mergedDevice = device.copy(
                name = resolvedName,
                brand = device.brand?.takeIf { it.isNotBlank() } ?: existingMatch.brand,
                modelName = device.modelName.takeIf { it.isNotBlank() } ?: existingMatch.modelName,
                serialNumber = device.serialNumber?.takeIf { it.isNotBlank() } ?: existingMatch.serialNumber,
                receiverType = device.receiverType?.takeIf { it.isNotBlank() } ?: existingMatch.receiverType,
                macAddress = device.macAddress?.takeIf { it.isNotBlank() } ?: existingMatch.macAddress,
                swVersion = device.swVersion?.takeIf { it.isNotBlank() } ?: existingMatch.swVersion
            )

            val editor = prefs.edit()
            val perDevicePrefixes = listOf(
                KEY_CLIENT_PREFIX,
                KEY_ROOM_AUDIO_PREFIX,
                KEY_PERSONAL_AUDIO_PREFIX,
                KEY_AUDIO_PRESETS_PREFIX,
                KEY_LAST_MODE_PREFIX,
                KEY_LAST_APP_PREFIX,
                KEY_YOUTUBE_SCREEN_ID_PREFIX
            )
            for (prefix in perDevicePrefixes) {
                val oldVal = prefs.getString("$prefix${existingMatch.id}", null)?.takeIf { it.isNotBlank() }
                val newVal = prefs.getString("$prefix${device.id}", null)?.takeIf { it.isNotBlank() }
                if (newVal == null && oldVal != null) {
                    editor.putString("$prefix${device.id}", oldVal)
                }
                editor.remove("$prefix${existingMatch.id}")
            }
            if (existingMatch.ip != device.ip && existingMatch.ip.isNotBlank()) {
                editor.remove("$KEY_TLS_PIN_PREFIX${existingMatch.ip}")
            }
            editor.apply()
            mergedDevice
        } else {
            device
        }

        val updated = current
            .filterNot {
                it.ip == merged.ip ||
                    it.id == merged.id ||
                    (targetMac != null &&
                        it.platform == merged.platform &&
                        normalizeMac(it.macAddress) == targetMac)
            }
            .toMutableList()
        updated.add(0, merged)
        persistDevices(updated)
    }

    fun renameDevice(deviceId: String, newName: String): TvDevice? {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return null
        val devices = getSavedDevices()
        val index = devices.indexOfFirst { it.id == deviceId }
        if (index < 0) return null
        val updatedDevice = devices[index].copy(name = cleanName)
        val updatedList = devices.toMutableList()
        updatedList[index] = updatedDevice
        persistDevices(updatedList)
        return updatedDevice
    }

    fun removeDevice(deviceId: String) {
        val existing = getSavedDevices()
        val removedIp = existing.firstOrNull { it.id == deviceId }?.ip
        val updated = existing.filterNot { it.id == deviceId }
        persistDevices(updated)
        val editor = prefs.edit()
            .remove("$KEY_CLIENT_PREFIX$deviceId")
            .remove("$KEY_ROOM_AUDIO_PREFIX$deviceId")
            .remove("$KEY_PERSONAL_AUDIO_PREFIX$deviceId")
            .remove("$KEY_LAST_MODE_PREFIX$deviceId")
            .remove("$KEY_LAST_APP_PREFIX$deviceId")
            .remove("$KEY_YOUTUBE_SCREEN_ID_PREFIX$deviceId")
        if (!removedIp.isNullOrBlank()) {
            editor.remove("$KEY_TLS_PIN_PREFIX$removedIp")
        }
        editor.apply()
    }

    fun migrateDeviceIp(
        oldDevice: TvDevice,
        newIp: String,
        discovered: TvDevice? = null
    ): TvDevice {
        val cleanIp = newIp.trim()
        if (cleanIp.isEmpty() || cleanIp == oldDevice.ip) {
            return oldDevice
        }
        val newId = "lg_$cleanIp"
        val baseMerged = oldDevice.copy(
            id = newId,
            ip = cleanIp,
            macAddress = oldDevice.macAddress?.takeIf { it.isNotBlank() } ?: discovered?.macAddress,
            serialNumber = oldDevice.serialNumber?.takeIf { it.isNotBlank() } ?: discovered?.serialNumber,
            receiverType = oldDevice.receiverType?.takeIf { it.isNotBlank() } ?: discovered?.receiverType,
            swVersion = discovered?.swVersion?.takeIf { it.isNotBlank() } ?: oldDevice.swVersion,
            port = discovered?.port ?: oldDevice.port
        )
        val migrated = TvBrandFormatter.applyDetectedBrand(
            device = baseMerged,
            rawBrand = discovered?.brand,
            modelName = discovered?.modelName?.takeIf { it.isNotBlank() },
            serialNumber = discovered?.serialNumber,
            receiverType = discovered?.receiverType
        )

        val editor = prefs.edit()
        val legacyIpKeyId = "lg_${oldDevice.ip}"
        val oldKey = prefs.getString("$KEY_CLIENT_PREFIX${oldDevice.id}", null)?.takeIf { it.isNotBlank() }
            ?: prefs.getString("$KEY_CLIENT_PREFIX$legacyIpKeyId", null)?.takeIf { it.isNotBlank() }
        val existingNewKey = prefs.getString("$KEY_CLIENT_PREFIX$newId", null)?.takeIf { it.isNotBlank() }
        if (existingNewKey == null && oldKey != null) {
            editor.putString("$KEY_CLIENT_PREFIX$newId", oldKey)
        }

        val perDevicePrefixes = listOf(
            KEY_ROOM_AUDIO_PREFIX,
            KEY_PERSONAL_AUDIO_PREFIX,
            KEY_AUDIO_PRESETS_PREFIX,
            KEY_LAST_MODE_PREFIX,
            KEY_LAST_APP_PREFIX,
            KEY_YOUTUBE_SCREEN_ID_PREFIX
        )
        if (oldDevice.id != newId) {
            for (prefix in perDevicePrefixes) {
                val oldVal = prefs.getString("$prefix${oldDevice.id}", null)?.takeIf { it.isNotBlank() }
                val newVal = prefs.getString("$prefix$newId", null)?.takeIf { it.isNotBlank() }
                if (newVal == null && oldVal != null) {
                    editor.putString("$prefix$newId", oldVal)
                }
                editor.remove("$prefix${oldDevice.id}")
            }
            editor.remove("$KEY_CLIENT_PREFIX${oldDevice.id}")
        }
        if (legacyIpKeyId != newId) {
            editor.remove("$KEY_CLIENT_PREFIX$legacyIpKeyId")
        }
        editor.remove("$KEY_TLS_PIN_PREFIX${oldDevice.ip}")
        editor.apply()

        val migratedMac = normalizeMac(migrated.macAddress)
        val updated = getSavedDevices()
            .filterNot {
                it.id == oldDevice.id ||
                    it.ip == oldDevice.ip ||
                    it.id == newId ||
                    it.ip == cleanIp ||
                    (migratedMac != null &&
                        it.platform == migrated.platform &&
                        normalizeMac(it.macAddress) == migratedMac)
            }
            .toMutableList()
        updated.add(0, migrated)
        persistDevices(updated)
        return migrated
    }

    private fun persistDevices(devices: List<TvDevice>) {
        val arr = JSONArray()
        for (d in devices) {
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("brand", d.brand ?: "")
                    put("modelName", d.modelName)
                    put("serialNumber", d.serialNumber ?: "")
                    put("receiverType", d.receiverType ?: "")
                    put("ip", d.ip)
                    put("macAddress", d.macAddress ?: "")
                    put("platform", d.platform.name)
                    put("formFactor", d.formFactor.name)
                    put("useTls", d.useTls)
                    put("port", d.port ?: -1)
                    put("swVersion", d.swVersion ?: "")
                }
            )
        }
        prefs.edit().putString(KEY_DEVICES, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "remote_control_store"
        private const val KEY_DEVICES = "saved_devices"
        private const val KEY_CLIENT_PREFIX = "client_key_"
        private const val KEY_TLS_PIN_PREFIX = "tls_pin_"
        private const val KEY_ROOM_AUDIO_PREFIX = "room_sound_output_"
        private const val KEY_AUDIO_PRESETS_PREFIX = "audio_presets_"
        private const val KEY_PERSONAL_AUDIO_PREFIX = "personal_sound_output_"
        private const val KEY_LAST_MODE_PREFIX = "last_control_mode_"
        private const val KEY_LAST_APP_PREFIX = "last_context_app_"
        private const val KEY_YOUTUBE_SCREEN_ID_PREFIX = "youtube_screen_id_"
        private const val KEY_SEARCH_INPUT_MODE = "search_input_mode"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_AUTO_CINEMA_MODE = "auto_cinema_mode"
        private const val KEY_TOUCHPAD_SENSITIVITY = "touchpad_sensitivity"
        private const val KEY_SUPPORT_WHATSAPP_PHONE = "support_whatsapp_phone"
        private const val KEY_SUPPORT_CITY = "support_city"
        private const val KEY_WOL_GUIDE_DISMISSED = "wol_guide_dismissed"
        private const val KEY_SLEEP_TIMER_END_AT_MS = "sleep_timer_end_at_ms"
        private const val KEY_SLEEP_TIMER_DEVICE_ID = "sleep_timer_device_id"
        private const val KEY_SLEEP_TIMER_MODE = "sleep_timer_mode"
        private const val KEY_KEEP_SCREEN_AWAKE = "keep_screen_awake"
        private const val KEY_BACKGROUND_KEEP_ALIVE = "background_keep_alive"
        private const val KEY_SUBSCRIPTION_TIER = "subscription_tier"
        private const val KEY_TRIAL_END_EPOCH_MS = "trial_end_epoch_ms"
        private const val KEY_PAYWALL_ONBOARDING_SHOWN = "paywall_onboarding_shown"
        const val DEFAULT_ROOM_SOUND_OUTPUT = "tv_speaker"
        const val DEFAULT_PERSONAL_SOUND_OUTPUT = "headphone"
        const val DEFAULT_TOUCHPAD_SENSITIVITY = 1.4f
        const val MIN_TOUCHPAD_SENSITIVITY = 0.7f
        const val MAX_TOUCHPAD_SENSITIVITY = 2.5f

        fun normalizeMac(mac: String?): String? =
            mac?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()?.replace('-', ':')

        fun findRelocatedMatch(
            target: TvDevice,
            discovered: List<TvDevice>,
            savedDevices: List<TvDevice>,
            allowSingleTvFallback: Boolean = true
        ): TvDevice? {
            if (discovered.any { it.platform == target.platform && it.ip == target.ip }) {
                return null
            }
            val otherSavedIps = savedDevices
                .filter { it.id != target.id && it.ip != target.ip }
                .map { it.ip }
                .toSet()
            val candidates = discovered.filter {
                it.platform == target.platform &&
                    it.ip != target.ip &&
                    it.ip !in otherSavedIps
            }
            if (candidates.isEmpty()) return null

            fun normMac(s: String?): String =
                s?.trim()?.uppercase()?.replace('-', ':').orEmpty()

            fun norm(s: String?): String =
                s?.trim()?.lowercase().orEmpty()

            fun hasModelConflict(a: TvDevice, b: TvDevice): Boolean {
                val ma = a.modelName.trim()
                val mb = b.modelName.trim()
                return ma.isNotEmpty() && mb.isNotEmpty() && !ma.equals(mb, ignoreCase = true)
            }

            // Tier 1: Exact MAC address match
            val targetMac = normMac(target.macAddress)
            if (targetMac.isNotEmpty()) {
                val macMatches = candidates.filter { normMac(it.macAddress) == targetMac }
                if (macMatches.size == 1) return macMatches.first()
                if (macMatches.isNotEmpty()) return macMatches.first()
            }

            // Tier 2: Exact serial number match
            val targetSerial = norm(target.serialNumber)
            if (targetSerial.isNotEmpty()) {
                val serialMatches = candidates.filter { norm(it.serialNumber) == targetSerial }
                if (serialMatches.isNotEmpty()) return serialMatches.first()
            }

            val compatible = candidates.filterNot { hasModelConflict(target, it) }
            if (compatible.isEmpty()) return null

            // Tier 3: Unique modelName match
            val targetModel = target.modelName.trim()
            if (targetModel.isNotEmpty()) {
                val modelMatches = compatible.filter {
                    it.modelName.trim().equals(targetModel, ignoreCase = true)
                }
                if (modelMatches.size == 1) return modelMatches.first()
            }

            // Tier 4: Unique brand match (only if no other saved device on same platform shares that brand)
            val targetBrand = target.brand?.trim().orEmpty()
            if (targetBrand.isNotEmpty()) {
                val otherSharesBrand = savedDevices.any {
                    it.id != target.id &&
                        it.ip != target.ip &&
                        it.platform == target.platform &&
                        it.brand?.trim()?.equals(targetBrand, ignoreCase = true) == true
                }
                if (!otherSharesBrand) {
                    val brandMatches = compatible.filter {
                        it.brand?.trim()?.equals(targetBrand, ignoreCase = true) == true
                    }
                    if (brandMatches.size == 1) return brandMatches.first()
                }
            }

            // Tier 5: Single-TV home fallback
            val samePlatformSavedCount = savedDevices.count { it.platform == target.platform }
            if (allowSingleTvFallback && samePlatformSavedCount <= 1 && compatible.size == 1) {
                val candidate = compatible.first()
                val candidateBrand = candidate.brand?.trim().orEmpty()
                val explicitNonLgConflict = targetBrand.isNotEmpty() &&
                    candidateBrand.isNotEmpty() &&
                    !targetBrand.equals("LG", ignoreCase = true) &&
                    !candidateBrand.equals("LG", ignoreCase = true) &&
                    !targetBrand.equals(candidateBrand, ignoreCase = true)
                if (!explicitNonLgConflict) {
                    return candidate
                }
            }

            return null
        }

        internal fun parseSavedDevicesJson(raw: String): List<TvDevice> {
            fun JSONObject.optClean(key: String): String? {
                if (isNull(key)) return null
                val clean = optString(key, "").trim()
                return clean.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            }

            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val device = runCatching {
                            val obj = arr.optJSONObject(i) ?: return@runCatching null
                            val id = obj.optClean("id") ?: return@runCatching null
                            val name = obj.optClean("name") ?: return@runCatching null
                            val ip = obj.optClean("ip") ?: return@runCatching null
                            val modelName = obj.optClean("modelName") ?: ""
                            val platform = runCatching {
                                TvPlatform.valueOf(obj.optClean("platform") ?: TvPlatform.LG_WEBOS.name)
                            }.getOrNull() ?: return@runCatching null
                            val formFactor = runCatching {
                                TvFormFactor.valueOf(obj.optClean("formFactor") ?: TvFormFactor.SMART_TV.name)
                            }.getOrElse {
                                TvFormFactor.SMART_TV
                            }
                            TvDevice(
                                id = id,
                                name = name,
                                brand = obj.optClean("brand"),
                                modelName = modelName,
                                serialNumber = obj.optClean("serialNumber"),
                                receiverType = obj.optClean("receiverType"),
                                ip = ip,
                                macAddress = obj.optClean("macAddress"),
                                platform = platform,
                                formFactor = formFactor,
                                useTls = obj.optBoolean("useTls", false),
                                port = obj.optInt("port", -1).takeIf { it > 0 },
                                swVersion = obj.optClean("swVersion")
                            )
                        }.getOrNull()
                        if (device != null) {
                            add(device)
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
