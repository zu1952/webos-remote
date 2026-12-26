import Foundation

struct PersistedSleepTimer: Equatable {
    let endAtEpochMs: Int64
    let deviceId: String
    let mode: String
}

final class PairingStore: LocalCertPinStore, @unchecked Sendable {
    static let defaultRoomSoundOutput = "tv_speaker"
    static let defaultPersonalSoundOutput = "headphone"
    static let defaultTouchpadSensitivity: Double = 1.4
    static let minTouchpadSensitivity: Double = 0.7
    static let maxTouchpadSensitivity: Double = 2.5

    private static let keyDevices = "saved_devices"
    private static let keyClientPrefix = "client_key_"
    private static let keyTlsPinPrefix = "tls_pin_"
    private static let keyRoomAudioPrefix = "room_sound_output_"
    private static let keyPersonalAudioPrefix = "personal_sound_output_"
    private static let keyAudioPresetsPrefix = "audio_presets_"
    private static let keyLastModePrefix = "last_control_mode_"
    private static let keyLastAppPrefix = "last_context_app_"
    private static let keyYouTubeScreenIdPrefix = "youtube_screen_id_"
    private static let keySearchInputMode = "search_input_mode"
    private static let keyAppLanguage = "app_language"
    private static let keyAutoCinemaMode = "auto_cinema_mode"
    private static let keyTouchpadSensitivity = "touchpad_sensitivity"
    private static let keySupportWhatsAppPhone = "support_whatsapp_phone"
    private static let keySupportCity = "support_city"
    private static let keyWolGuideDismissed = "wol_guide_dismissed"
    private static let keySleepTimerEndAtMs = "sleep_timer_end_at_ms"
    private static let keySleepTimerDeviceId = "sleep_timer_device_id"
    private static let keySleepTimerMode = "sleep_timer_mode"
    private static let keyKeepScreenAwake = "keep_screen_awake"
    private static let keySubscriptionTier = "subscription_tier"
    private static let keyTrialEndEpochMs = "trial_end_epoch_ms"
    private static let keyPaywallOnboardingShown = "paywall_onboarding_shown"

    private let defaults: UserDefaults
    private let lock = NSLock()

    init(userDefaults: UserDefaults = UserDefaults(suiteName: "remote_control_store") ?? .standard) {
        self.defaults = userDefaults
    }

    func getClientKey(deviceKeyId: String) -> String? {
        lock.lock(); defer { lock.unlock() }
        return defaults.string(forKey: "\(Self.keyClientPrefix)\(deviceKeyId)")
    }

    func saveClientKey(deviceKeyId: String, clientKey: String) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(clientKey, forKey: "\(Self.keyClientPrefix)\(deviceKeyId)")
    }

    func getTlsCertPin(host: String) -> String? {
        lock.lock(); defer { lock.unlock() }
        guard let value = defaults.string(forKey: "\(Self.keyTlsPinPrefix)\(host)"), !value.isEmpty else {
            return nil
        }
        return value
    }

    func saveTlsCertPin(host: String, sha256Hex: String) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(sha256Hex, forKey: "\(Self.keyTlsPinPrefix)\(host)")
    }

    func clearTlsCertPin(host: String) {
        lock.lock(); defer { lock.unlock() }
        defaults.removeObject(forKey: "\(Self.keyTlsPinPrefix)\(host)")
    }

    func getTouchpadSensitivity() -> Double {
        lock.lock(); defer { lock.unlock() }
        if defaults.object(forKey: Self.keyTouchpadSensitivity) == nil {
            return Self.defaultTouchpadSensitivity
        }
        let val = defaults.double(forKey: Self.keyTouchpadSensitivity)
        return min(max(val, Self.minTouchpadSensitivity), Self.maxTouchpadSensitivity)
    }

    func saveTouchpadSensitivity(_ value: Double) {
        lock.lock(); defer { lock.unlock() }
        let clamped = min(max(value, Self.minTouchpadSensitivity), Self.maxTouchpadSensitivity)
        defaults.set(clamped, forKey: Self.keyTouchpadSensitivity)
    }

    func getRoomSoundOutput(deviceId: String) -> String {
        lock.lock(); defer { lock.unlock() }
        guard let val = defaults.string(forKey: "\(Self.keyRoomAudioPrefix)\(deviceId)"), !val.isEmpty else {
            return Self.defaultRoomSoundOutput
        }
        return val
    }

    func getPersonalSoundOutput(deviceId: String) -> String {
        lock.lock(); defer { lock.unlock() }
        guard let val = defaults.string(forKey: "\(Self.keyPersonalAudioPrefix)\(deviceId)"), !val.isEmpty else {
            return Self.defaultPersonalSoundOutput
        }
        return val
    }

    func saveSoundOutputRoles(deviceId: String, roomOutput: String, personalOutput: String) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(roomOutput, forKey: "\(Self.keyRoomAudioPrefix)\(deviceId)")
        defaults.set(personalOutput, forKey: "\(Self.keyPersonalAudioPrefix)\(deviceId)")
    }

    func getAudioPresets(deviceId: String) -> [AudioOutputPreset] {
        lock.lock(); defer { lock.unlock() }
        if let data = defaults.data(forKey: "\(Self.keyAudioPresetsPrefix)\(deviceId)"),
           let decoded = try? JSONDecoder().decode([AudioOutputPreset].self, from: data),
           decoded.count >= AudioPresetLogic.minPresets {
            return decoded
        }
        let legacyRoom = defaults.string(forKey: "\(Self.keyRoomAudioPrefix)\(deviceId)")
            .flatMap { $0.isEmpty ? nil : $0 } ?? Self.defaultRoomSoundOutput
        let legacyPersonal = defaults.string(forKey: "\(Self.keyPersonalAudioPrefix)\(deviceId)")
            .flatMap { $0.isEmpty ? nil : $0 } ?? Self.defaultPersonalSoundOutput
        return AudioPresetLogic.defaultPresets(
            tvOutputId: legacyRoom,
            headphonesOutputId: legacyPersonal
        )
    }

    func saveAudioPresets(deviceId: String, presets: [AudioOutputPreset]) {
        lock.lock(); defer { lock.unlock() }
        if let data = try? JSONEncoder().encode(presets) {
            defaults.set(data, forKey: "\(Self.keyAudioPresetsPrefix)\(deviceId)")
        }
    }

    func getSearchInputMode() -> SearchInputMode {
        lock.lock(); defer { lock.unlock() }
        guard let raw = defaults.string(forKey: Self.keySearchInputMode),
              let mode = SearchInputMode(rawValue: raw) else {
            return .voice
        }
        return mode
    }

    func saveSearchInputMode(_ mode: SearchInputMode) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(mode.rawValue, forKey: Self.keySearchInputMode)
    }

    func getAppLanguage() -> AppLanguage {
        lock.lock(); defer { lock.unlock() }
        guard let raw = defaults.string(forKey: Self.keyAppLanguage),
              let lang = AppLanguage(rawValue: raw) else {
            return .system
        }
        return lang
    }

    func saveAppLanguage(_ language: AppLanguage) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(language.rawValue, forKey: Self.keyAppLanguage)
    }

    func getAutoCinemaMode() -> Bool {
        lock.lock(); defer { lock.unlock() }
        if defaults.object(forKey: Self.keyAutoCinemaMode) == nil {
            return true
        }
        return defaults.bool(forKey: Self.keyAutoCinemaMode)
    }

    func saveAutoCinemaMode(_ enabled: Bool) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(enabled, forKey: Self.keyAutoCinemaMode)
    }

    func getSupportWhatsAppPhone(defaultPhone: String) -> String {
        lock.lock(); defer { lock.unlock() }
        if let saved = defaults.string(forKey: Self.keySupportWhatsAppPhone)?
            .trimmingCharacters(in: .whitespacesAndNewlines),
           !saved.isEmpty {
            return saved
        }
        return defaultPhone
    }

    func saveSupportWhatsAppPhone(_ phone: String) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(phone.trimmingCharacters(in: .whitespacesAndNewlines), forKey: Self.keySupportWhatsAppPhone)
    }

    func getSupportCity() -> String? {
        lock.lock(); defer { lock.unlock() }
        guard let saved = defaults.string(forKey: Self.keySupportCity)?
            .trimmingCharacters(in: .whitespacesAndNewlines),
              !saved.isEmpty else {
            return nil
        }
        return saved
    }

    func saveSupportCity(_ city: String) {
        lock.lock(); defer { lock.unlock() }
        let clean = city.trimmingCharacters(in: .whitespacesAndNewlines)
        if clean.isEmpty {
            defaults.removeObject(forKey: Self.keySupportCity)
        } else {
            defaults.set(clean, forKey: Self.keySupportCity)
        }
    }

    func isWolGuideDismissed() -> Bool {
        lock.lock(); defer { lock.unlock() }
        return defaults.bool(forKey: Self.keyWolGuideDismissed)
    }

    func setWolGuideDismissed(_ dismissed: Bool) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(dismissed, forKey: Self.keyWolGuideDismissed)
    }

    func getKeepScreenAwake() -> Bool {
        lock.lock(); defer { lock.unlock() }
        return defaults.bool(forKey: Self.keyKeepScreenAwake)
    }

    func saveKeepScreenAwake(_ enabled: Bool) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(enabled, forKey: Self.keyKeepScreenAwake)
    }

    func getSubscriptionTier() -> String? {
        lock.lock(); defer { lock.unlock() }
        guard let val = defaults.string(forKey: Self.keySubscriptionTier), !val.isEmpty else {
            return nil
        }
        return val
    }

    func saveSubscriptionTier(_ tier: String) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(tier, forKey: Self.keySubscriptionTier)
    }

    func getTrialEndEpochMs() -> Int64 {
        lock.lock(); defer { lock.unlock() }
        return Int64(defaults.double(forKey: Self.keyTrialEndEpochMs))
    }

    func saveTrialEndEpochMs(_ endMs: Int64) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(Double(endMs), forKey: Self.keyTrialEndEpochMs)
    }

    func isPaywallOnboardingShown() -> Bool {
        lock.lock(); defer { lock.unlock() }
        return defaults.bool(forKey: Self.keyPaywallOnboardingShown)
    }

    func setPaywallOnboardingShown(_ shown: Bool) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(shown, forKey: Self.keyPaywallOnboardingShown)
    }

    func getSleepTimer() -> PersistedSleepTimer? {
        lock.lock(); defer { lock.unlock() }
        let endAt = Int64(defaults.double(forKey: Self.keySleepTimerEndAtMs))
        guard endAt > 0 else { return nil }
        let deviceId = defaults.string(forKey: Self.keySleepTimerDeviceId)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let mode = defaults.string(forKey: Self.keySleepTimerMode)?.trimmingCharacters(in: .whitespacesAndNewlines)
        return PersistedSleepTimer(
            endAtEpochMs: endAt,
            deviceId: (deviceId?.isEmpty == false) ? deviceId! : "default",
            mode: (mode?.isEmpty == false) ? mode! : "APP_BACKGROUND"
        )
    }

    func saveSleepTimer(_ timer: PersistedSleepTimer) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(Double(timer.endAtEpochMs), forKey: Self.keySleepTimerEndAtMs)
        defaults.set(timer.deviceId, forKey: Self.keySleepTimerDeviceId)
        defaults.set(timer.mode, forKey: Self.keySleepTimerMode)
    }

    func clearSleepTimer() {
        lock.lock(); defer { lock.unlock() }
        defaults.removeObject(forKey: Self.keySleepTimerEndAtMs)
        defaults.removeObject(forKey: Self.keySleepTimerDeviceId)
        defaults.removeObject(forKey: Self.keySleepTimerMode)
    }

    func getYouTubeScreenId(deviceId: String) -> String? {
        lock.lock(); defer { lock.unlock() }
        guard let val = defaults.string(forKey: "\(Self.keyYouTubeScreenIdPrefix)\(deviceId)")?.trimmingCharacters(in: .whitespacesAndNewlines),
              !val.isEmpty else {
            return nil
        }
        return val
    }

    func saveYouTubeScreenId(deviceId: String, screenId: String) {
        let clean = screenId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        lock.lock(); defer { lock.unlock() }
        defaults.set(clean, forKey: "\(Self.keyYouTubeScreenIdPrefix)\(deviceId)")
    }

    func clearYouTubeScreenId(deviceId: String) {
        lock.lock(); defer { lock.unlock() }
        defaults.removeObject(forKey: "\(Self.keyYouTubeScreenIdPrefix)\(deviceId)")
    }

    func getLastControlMode(deviceId: String) -> ControlMode? {
        lock.lock(); defer { lock.unlock() }
        guard let raw = defaults.string(forKey: "\(Self.keyLastModePrefix)\(deviceId)") else { return nil }
        return ControlMode(rawValue: raw)
    }

    func getLastContextAppId(deviceId: String) -> String? {
        lock.lock(); defer { lock.unlock() }
        guard let val = defaults.string(forKey: "\(Self.keyLastAppPrefix)\(deviceId)"), !val.isEmpty else {
            return nil
        }
        return val
    }

    func saveLastSessionState(deviceId: String, mode: ControlMode, contextAppId: String? = nil) {
        lock.lock(); defer { lock.unlock() }
        defaults.set(mode.rawValue, forKey: "\(Self.keyLastModePrefix)\(deviceId)")
        if mode == .appContext {
            if let clean = contextAppId?.trimmingCharacters(in: .whitespacesAndNewlines), !clean.isEmpty {
                defaults.set(clean, forKey: "\(Self.keyLastAppPrefix)\(deviceId)")
            }
        } else {
            defaults.removeObject(forKey: "\(Self.keyLastAppPrefix)\(deviceId)")
        }
    }

    private struct LossyTvDevice: Decodable {
        let value: TvDevice?

        init(from decoder: Decoder) {
            self.value = try? TvDevice(from: decoder)
        }
    }

    static func decodeSavedDevicesLossy(from data: Data) -> [TvDevice] {
        guard let decoded = try? JSONDecoder().decode([LossyTvDevice].self, from: data) else {
            return []
        }
        return decoded.compactMap(\.value)
    }

    func getSavedDevices() -> [TvDevice] {
        lock.lock(); defer { lock.unlock() }
        guard let data = defaults.data(forKey: Self.keyDevices) else { return [] }
        return Self.decodeSavedDevicesLossy(from: data)
    }

    static func normalizeMac(_ mac: String?) -> String? {
        guard let clean = mac?.trimmingCharacters(in: .whitespacesAndNewlines), !clean.isEmpty else {
            return nil
        }
        return clean.uppercased().replacingOccurrences(of: "-", with: ":")
    }

    func saveDevice(_ device: TvDevice) {
        lock.lock(); defer { lock.unlock() }
        var current = defaults.data(forKey: Self.keyDevices).map { Self.decodeSavedDevicesLossy(from: $0) } ?? []
        let targetMac = Self.normalizeMac(device.macAddress)
        let existingMatch = current.first {
            $0.id == device.id ||
                $0.ip == device.ip ||
                (targetMac != nil &&
                    $0.platform == device.platform &&
                    Self.normalizeMac($0.macAddress) == targetMac)
        }

        var merged = device
        if let existing = existingMatch, existing.id != device.id {
            let deviceNameTrimmed = device.name.trimmingCharacters(in: .whitespacesAndNewlines)
            if (deviceNameTrimmed.isEmpty || deviceNameTrimmed.caseInsensitiveCompare("Smart TV") == .orderedSame),
               !existing.name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                merged.name = existing.name
            }
            if merged.brand?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true {
                merged.brand = existing.brand
            }
            if merged.modelName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                merged.modelName = existing.modelName
            }
            if merged.serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true {
                merged.serialNumber = existing.serialNumber
            }
            if merged.receiverType?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true {
                merged.receiverType = existing.receiverType
            }
            if merged.macAddress?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true {
                merged.macAddress = existing.macAddress
            }
            if merged.swVersion?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true {
                merged.swVersion = existing.swVersion
            }

            let perDevicePrefixes = [
                Self.keyClientPrefix,
                Self.keyRoomAudioPrefix,
                Self.keyPersonalAudioPrefix,
                Self.keyAudioPresetsPrefix,
                Self.keyLastModePrefix,
                Self.keyLastAppPrefix,
                Self.keyYouTubeScreenIdPrefix
            ]
            for prefix in perDevicePrefixes {
                let oldObj = defaults.object(forKey: "\(prefix)\(existing.id)")
                let newObj = defaults.object(forKey: "\(prefix)\(device.id)")
                let oldHasValue: Bool = {
                    if let str = oldObj as? String { return !str.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
                    if let data = oldObj as? Data { return !data.isEmpty }
                    return false
                }()
                let newHasValue: Bool = {
                    if let str = newObj as? String { return !str.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
                    if let data = newObj as? Data { return !data.isEmpty }
                    return false
                }()
                if !newHasValue && oldHasValue, let oldObj {
                    defaults.set(oldObj, forKey: "\(prefix)\(device.id)")
                }
                defaults.removeObject(forKey: "\(prefix)\(existing.id)")
            }
            if existing.ip != device.ip && !existing.ip.isEmpty {
                defaults.removeObject(forKey: "\(Self.keyTlsPinPrefix)\(existing.ip)")
            }
        }

        current.removeAll {
            $0.ip == merged.ip ||
                $0.id == merged.id ||
                (targetMac != nil &&
                    $0.platform == merged.platform &&
                    Self.normalizeMac($0.macAddress) == targetMac)
        }
        current.insert(merged, at: 0)
        if let data = try? JSONEncoder().encode(current) {
            defaults.set(data, forKey: Self.keyDevices)
        }
    }

    @discardableResult
    func renameDevice(deviceId: String, newName: String) -> TvDevice? {
        let clean = newName.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return nil }
        lock.lock(); defer { lock.unlock() }
        var current = defaults.data(forKey: Self.keyDevices).map { Self.decodeSavedDevicesLossy(from: $0) } ?? []
        guard let index = current.firstIndex(where: { $0.id == deviceId }) else { return nil }
        current[index].name = clean
        if let data = try? JSONEncoder().encode(current) {
            defaults.set(data, forKey: Self.keyDevices)
        }
        return current[index]
    }

    func removeDevice(_ deviceId: String) {
        lock.lock(); defer { lock.unlock() }
        let existing = defaults.data(forKey: Self.keyDevices).map { Self.decodeSavedDevicesLossy(from: $0) } ?? []
        let removedIp = existing.first(where: { $0.id == deviceId })?.ip
        let updated = existing.filter { $0.id != deviceId }
        if let data = try? JSONEncoder().encode(updated) {
            defaults.set(data, forKey: Self.keyDevices)
        }
        defaults.removeObject(forKey: "\(Self.keyClientPrefix)\(deviceId)")
        defaults.removeObject(forKey: "\(Self.keyRoomAudioPrefix)\(deviceId)")
        defaults.removeObject(forKey: "\(Self.keyPersonalAudioPrefix)\(deviceId)")
        defaults.removeObject(forKey: "\(Self.keyLastModePrefix)\(deviceId)")
        defaults.removeObject(forKey: "\(Self.keyLastAppPrefix)\(deviceId)")
        defaults.removeObject(forKey: "\(Self.keyYouTubeScreenIdPrefix)\(deviceId)")
        if let ip = removedIp, !ip.isEmpty {
            defaults.removeObject(forKey: "\(Self.keyTlsPinPrefix)\(ip)")
        }
    }

    func migrateDeviceIp(oldDevice: TvDevice, newIp: String, discovered: TvDevice? = nil) -> TvDevice {
        let cleanIp = newIp.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanIp.isEmpty, cleanIp != oldDevice.ip else { return oldDevice }

        let newId = "lg_\(cleanIp)"
        var baseMerged = oldDevice
        baseMerged.id = newId
        baseMerged.ip = cleanIp
        if baseMerged.macAddress?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true,
           let dMac = discovered?.macAddress?.trimmingCharacters(in: .whitespacesAndNewlines), !dMac.isEmpty {
            baseMerged.macAddress = dMac
        }
        if baseMerged.serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true,
           let dSerial = discovered?.serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines), !dSerial.isEmpty {
            baseMerged.serialNumber = dSerial
        }
        if baseMerged.receiverType?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true,
           let dRec = discovered?.receiverType?.trimmingCharacters(in: .whitespacesAndNewlines), !dRec.isEmpty {
            baseMerged.receiverType = dRec
        }
        if let dSw = discovered?.swVersion?.trimmingCharacters(in: .whitespacesAndNewlines), !dSw.isEmpty {
            baseMerged.swVersion = dSw
        }
        if let dPort = discovered?.port {
            baseMerged.port = dPort
        }
        let dModel = discovered?.modelName.trimmingCharacters(in: .whitespacesAndNewlines)
        let migrated = TvBrandFormatter.applyDetectedBrand(
            device: baseMerged,
            rawBrand: discovered?.brand,
            modelName: (dModel?.isEmpty == false) ? dModel : nil,
            serialNumber: discovered?.serialNumber,
            receiverType: discovered?.receiverType
        )

        lock.lock(); defer { lock.unlock() }
        let legacyIpKeyId = "lg_\(oldDevice.ip)"
        let oldKey = defaults.string(forKey: "\(Self.keyClientPrefix)\(oldDevice.id)")?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let legacyKey = defaults.string(forKey: "\(Self.keyClientPrefix)\(legacyIpKeyId)")?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedOldKey = (oldKey?.isEmpty == false) ? oldKey : ((legacyKey?.isEmpty == false) ? legacyKey : nil)
        let existingNewKey = defaults.string(forKey: "\(Self.keyClientPrefix)\(newId)")?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        if (existingNewKey?.isEmpty ?? true), let resolvedOldKey {
            defaults.set(resolvedOldKey, forKey: "\(Self.keyClientPrefix)\(newId)")
        }

        let perDevicePrefixes = [
            Self.keyRoomAudioPrefix,
            Self.keyPersonalAudioPrefix,
            Self.keyAudioPresetsPrefix,
            Self.keyLastModePrefix,
            Self.keyLastAppPrefix,
            Self.keyYouTubeScreenIdPrefix
        ]
        if oldDevice.id != newId {
            for prefix in perDevicePrefixes {
                let oldObj = defaults.object(forKey: "\(prefix)\(oldDevice.id)")
                let newObj = defaults.object(forKey: "\(prefix)\(newId)")
                let oldHasValue: Bool = {
                    if let str = oldObj as? String { return !str.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
                    if let data = oldObj as? Data { return !data.isEmpty }
                    return false
                }()
                let newHasValue: Bool = {
                    if let str = newObj as? String { return !str.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
                    if let data = newObj as? Data { return !data.isEmpty }
                    return false
                }()
                if !newHasValue && oldHasValue, let oldObj {
                    defaults.set(oldObj, forKey: "\(prefix)\(newId)")
                }
                defaults.removeObject(forKey: "\(prefix)\(oldDevice.id)")
            }
            defaults.removeObject(forKey: "\(Self.keyClientPrefix)\(oldDevice.id)")
        }
        if legacyIpKeyId != newId {
            defaults.removeObject(forKey: "\(Self.keyClientPrefix)\(legacyIpKeyId)")
        }
        defaults.removeObject(forKey: "\(Self.keyTlsPinPrefix)\(oldDevice.ip)")

        let migratedMac = Self.normalizeMac(migrated.macAddress)
        var current = defaults.data(forKey: Self.keyDevices).map { Self.decodeSavedDevicesLossy(from: $0) } ?? []
        current.removeAll {
            $0.id == oldDevice.id ||
                $0.ip == oldDevice.ip ||
                $0.id == newId ||
                $0.ip == cleanIp ||
                (migratedMac != nil &&
                    $0.platform == migrated.platform &&
                    Self.normalizeMac($0.macAddress) == migratedMac)
        }
        current.insert(migrated, at: 0)
        if let data = try? JSONEncoder().encode(current) {
            defaults.set(data, forKey: Self.keyDevices)
        }
        return migrated
    }

    static func findRelocatedMatch(
        target: TvDevice,
        discovered: [TvDevice],
        savedDevices: [TvDevice],
        allowSingleTvFallback: Bool = true
    ) -> TvDevice? {
        if discovered.contains(where: { $0.platform == target.platform && $0.ip == target.ip }) {
            return nil
        }
        let otherSavedIps = Set(
            savedDevices
                .filter { $0.id != target.id && $0.ip != target.ip }
                .map(\.ip)
        )
        let candidates = discovered.filter {
            $0.platform == target.platform &&
                $0.ip != target.ip &&
                !otherSavedIps.contains($0.ip)
        }
        guard !candidates.isEmpty else { return nil }

        func normMac(_ s: String?) -> String {
            (s ?? "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
                .uppercased()
                .replacingOccurrences(of: "-", with: ":")
        }

        func norm(_ s: String?) -> String {
            (s ?? "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
                .lowercased()
        }

        func hasModelConflict(_ a: TvDevice, _ b: TvDevice) -> Bool {
            let ma = a.modelName.trimmingCharacters(in: .whitespacesAndNewlines)
            let mb = b.modelName.trimmingCharacters(in: .whitespacesAndNewlines)
            return !ma.isEmpty && !mb.isEmpty && ma.caseInsensitiveCompare(mb) != .orderedSame
        }

        // Tier 1: Exact MAC address match
        let targetMac = normMac(target.macAddress)
        if !targetMac.isEmpty {
            let macMatches = candidates.filter { normMac($0.macAddress) == targetMac }
            if let first = macMatches.first { return first }
        }

        // Tier 2: Exact serial number match
        let targetSerial = norm(target.serialNumber)
        if !targetSerial.isEmpty {
            let serialMatches = candidates.filter { norm($0.serialNumber) == targetSerial }
            if let first = serialMatches.first { return first }
        }

        let compatible = candidates.filter { !hasModelConflict(target, $0) }
        guard !compatible.isEmpty else { return nil }

        // Tier 3: Unique modelName match
        let targetModel = target.modelName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !targetModel.isEmpty {
            let modelMatches = compatible.filter {
                $0.modelName.trimmingCharacters(in: .whitespacesAndNewlines)
                    .caseInsensitiveCompare(targetModel) == .orderedSame
            }
            if modelMatches.count == 1 { return modelMatches[0] }
        }

        // Tier 4: Unique brand match
        let targetBrand = target.brand?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !targetBrand.isEmpty {
            let otherSharesBrand = savedDevices.contains {
                $0.id != target.id &&
                    $0.ip != target.ip &&
                    $0.platform == target.platform &&
                    ($0.brand?.trimmingCharacters(in: .whitespacesAndNewlines)
                        .caseInsensitiveCompare(targetBrand) == .orderedSame)
            }
            if !otherSharesBrand {
                let brandMatches = compatible.filter {
                    $0.brand?.trimmingCharacters(in: .whitespacesAndNewlines)
                        .caseInsensitiveCompare(targetBrand) == .orderedSame
                }
                if brandMatches.count == 1 { return brandMatches[0] }
            }
        }

        // Tier 5: Single-TV home fallback
        let samePlatformSavedCount = savedDevices.filter { $0.platform == target.platform }.count
        if allowSingleTvFallback && samePlatformSavedCount <= 1 && compatible.count == 1 {
            let candidate = compatible[0]
            let candidateBrand = candidate.brand?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let explicitNonLgConflict = !targetBrand.isEmpty &&
                !candidateBrand.isEmpty &&
                targetBrand.caseInsensitiveCompare("LG") != .orderedSame &&
                candidateBrand.caseInsensitiveCompare("LG") != .orderedSame &&
                targetBrand.caseInsensitiveCompare(candidateBrand) != .orderedSame
            if !explicitNonLgConflict {
                return candidate
            }
        }

        return nil
    }
}
