import Combine
import Foundation

enum WebOsControllerError: Error, LocalizedError {
    case socketDisconnected
    case closed(String)
    case timeout
    case pairingError(String)

    var errorDescription: String? {
        switch self {
        case .socketDisconnected: return "TV socket is disconnected"
        case .closed(let reason): return "Closed: \(reason)"
        case .timeout: return "Timed out"
        case .pairingError(let msg): return msg
        }
    }
}

final class LgWebOsController: NSObject, TvController, URLSessionWebSocketDelegate, @unchecked Sendable {
    private let pairingStore: PairingStore
    private lazy var webSocketSession: URLSession = LocalTlsClient.createWebSocketSession(pinStore: pairingStore) { [weak self] host in
        guard let self else { return }
        self.ioLock.lock()
        self.lastTlsPinMismatchHost = host
        self.ioLock.unlock()
    }

    private let stateSubject = CurrentValueSubject<TvState, Never>(TvState())
    var statePublisher: AnyPublisher<TvState, Never> { stateSubject.eraseToAnyPublisher() }
    var currentState: TvState { stateSubject.value }

    private let stateLock = NSLock()
    private let ioLock = NSLock()

    private var seq: Int = 1
    private var pendingRequests: [String: CheckedContinuation<[String: Any], Error>] = [:]
    private var subscriptions: [String: ([String: Any]) -> Void] = [:]

    private var mainSocket: URLSessionWebSocketTask?
    private var openContinuation: CheckedContinuation<Void, Error>?
    private var registerContinuation: CheckedContinuation<String, Error>?
    private var currentDevice: TvDevice?
    private var lastTlsPinMismatchHost: String?
    private var pingTask: Task<Void, Never>?
    private var mediaRefreshTask: Task<Void, Never>?

    private lazy var pointerClient = WebOsPointerClient(session: webSocketSession) { [weak self] ready in
        self?.updateState { $0.pointerSupported = ready }
    }

    init(pairingStore: PairingStore) {
        self.pairingStore = pairingStore
        super.init()
    }

    private func updateState(_ transform: (inout TvState) -> Void) {
        stateLock.lock()
        var next = stateSubject.value
        transform(&next)
        stateSubject.send(next)
        stateLock.unlock()
    }

    private func replaceState(_ next: TvState) {
        stateLock.lock()
        stateSubject.send(next)
        stateLock.unlock()
    }

    private func nextId(prefix: String) -> String {
        ioLock.lock()
        let num = seq
        seq += 1
        ioLock.unlock()
        return "\(prefix)\(num)"
    }

    func updateDeviceBrand(rawBrand: String?, modelName: String? = nil) {
        updateDeviceMetadata(rawBrand: rawBrand, modelName: modelName)
    }

    func updateDeviceMetadata(
        rawBrand: String?,
        modelName: String? = nil,
        serialNumber: String? = nil,
        receiverType: String? = nil,
        expectedDeviceId: String? = nil
    ) {
        ioLock.lock()
        guard let dev = currentDevice,
              expectedDeviceId == nil || dev.id == expectedDeviceId else {
            ioLock.unlock()
            return
        }

        let updated = TvBrandFormatter.applyDetectedBrand(
            device: dev,
            rawBrand: rawBrand,
            modelName: modelName,
            serialNumber: serialNumber,
            receiverType: receiverType
        )
        let changed = (updated != dev)
        if changed {
            currentDevice = updated
        }
        ioLock.unlock()
        if changed {
            pairingStore.saveDevice(updated)
            updateState { $0.device = updated }
        }
    }

    private func updateDeviceMac(_ mac: String, expectedDeviceId: String?) {
        ioLock.lock()
        guard let dev = currentDevice,
              expectedDeviceId == nil || dev.id == expectedDeviceId,
              dev.macAddress != mac else {
            ioLock.unlock()
            return
        }
        var updated = dev
        updated.macAddress = mac
        currentDevice = updated
        ioLock.unlock()
        pairingStore.saveDevice(updated)
        updateState { $0.device = updated }
    }

    private func updateDeviceSwVersion(_ swVersion: String, expectedDeviceId: String?) {
        let clean = swVersion.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        ioLock.lock()
        guard let dev = currentDevice,
              expectedDeviceId == nil || dev.id == expectedDeviceId else {
            ioLock.unlock()
            return
        }
        var updated = dev
        let changed = (dev.swVersion != clean)
        if changed {
            updated.swVersion = clean
            currentDevice = updated
        }
        ioLock.unlock()
        if changed {
            pairingStore.saveDevice(updated)
        }
        updateState { state in
            if changed {
                state.device = updated
            }
            state.swVersion = clean
        }
    }

    func setRelocatingStatus(device: TvDevice, message: String) {
        updateState {
            $0.device = device
            $0.status = .connecting
            $0.statusMessage = message
            $0.isPowerOrStandbyHint = false
            $0.isHostUnreachable = false
        }
    }

    func setStandbyStatus(device: TvDevice) {
        updateState {
            $0.device = device
            $0.status = .disconnected
            $0.isPowerOrStandbyHint = true
            $0.isHostUnreachable = false
            $0.tlsPinMismatchHost = nil
            $0.statusMessage = AppLocaleManager.tr(
                ru: "ТВ выключен · Нажмите ⏻, чтобы включить",
                en: "TV is off · Tap ⏻ to turn on",
                fr: "TV éteinte · Appuyez sur ⏻ pour allumer",
                es: "TV apagado · Pulsa ⏻ para encender",
                de: "TV ist aus · Tippe auf ⏻ zum Einschalten",
                ar: "التلفاز مغلق · اضغط ⏻ للتشغيل",
                zhHant: "電視已關機 · 點擊 ⏻ 開機",
                ko: "TV 꺼짐 · ⏻ 버튼을 눌러 켜세요",
                ja: "テレビはオフです · ⏻ を押してオンにする"
            )
        }
    }

    func setWakeErrorStatus(device: TvDevice, message: String) {
        updateState {
            $0.device = device
            $0.status = .error
            $0.statusMessage = message
            $0.isPowerOrStandbyHint = true
            $0.isHostUnreachable = false
            $0.tlsPinMismatchHost = nil
        }
    }

    func setHostUnreachableError(device: TvDevice) {
        updateState {
            $0.device = device
            $0.status = .error
            $0.isPowerOrStandbyHint = false
            $0.isHostUnreachable = true
            $0.tlsPinMismatchHost = nil
            $0.statusMessage = AppLocaleManager.tr(
                ru: "Не удалось подключиться к \(device.name). Проверьте, что ТВ включён и находится в той же Wi-Fi сети.",
                en: "Failed to connect to \(device.name). Make sure the TV is on and on the same Wi-Fi network.",
                fr: "Impossible de se connecter à \(device.name). Vérifiez que la TV est allumée et sur le même réseau Wi-Fi.",
                es: "No se pudo conectar a \(device.name). Asegúrate de que el TV esté encendido y en la misma red Wi-Fi.",
                de: "Verbindung zu \(device.name) fehlgeschlagen. Stelle sicher, dass der TV eingeschaltet und im selben WLAN ist.",
                ar: "تعذر الاتصال بـ \(device.name). تأكد من تشغيل التلفاز واتصاله بنفس شبكة Wi-Fi.",
                zhHant: "無法連線至 \(device.name)。請確認電視已開機且與手機位於同一 Wi-Fi 網路。",
                ko: "\(device.name)에 연결하지 못했습니다. TV가 켜져 있고 같은 Wi-Fi 네트워크에 연결되어 있는지 확인하세요.",
                ja: "\(device.name) に接続できませんでした。テレビの電源が入っており、同じ Wi-Fi ネットワークに接続されているか確認してください。"
            )
        }
    }

    func connect(device: TvDevice) async {
        await disconnect()
        ioLock.withLock {
            currentDevice = device
            lastTlsPinMismatchHost = nil
        }

        replaceState(
            TvState(
                device: device,
                status: .connecting,
                statusMessage: AppLocaleManager.tr(
                    ru: "Подключение к \(device.name) (\(device.ip))...",
                    en: "Connecting to \(device.name) (\(device.ip))...",
                    fr: "Connexion à \(device.name) (\(device.ip))...",
                    es: "Conectando a \(device.name) (\(device.ip))...",
                    de: "Verbindung zu \(device.name) (\(device.ip))...",
                    ar: "جارٍ الاتصال بـ \(device.name) (\(device.ip))...",
                    zhHant: "正在連線至 \(device.name) (\(device.ip))...",
                    ko: "\(device.name) (\(device.ip))에 연결 중...",
                    ja: "\(device.name) (\(device.ip)) に接続中..."
                )
            )
        )

        let candidates = buildCandidateEndpoints(device)
        var connectedUrl: String? = nil

        for url in candidates {
            if Task.isCancelled {
                await disconnect()
                return
            }
            do {
                try await openMainSocket(urlString: url)
                connectedUrl = url
                break
            } catch {
                let sock: URLSessionWebSocketTask? = ioLock.withLock {
                    let existing = mainSocket
                    mainSocket = nil
                    return existing
                }
                sock?.cancel(with: .goingAway, reason: nil)
            }
        }

        if Task.isCancelled {
            await disconnect()
            return
        }

        guard let connectedUrl else {
            let pinMismatch = ioLock.withLock { lastTlsPinMismatchHost == device.ip }
            updateState {
                $0.status = .error
                $0.isPowerOrStandbyHint = false
                $0.isHostUnreachable = !pinMismatch
                $0.tlsPinMismatchHost = pinMismatch ? device.ip : nil
                $0.statusMessage = pinMismatch
                    ? AppLocaleManager.tr(
                        ru: "Сертификат безопасности ТВ (\(device.ip)) изменился. Нажмите «Доверять новому сертификату» для переподключения.",
                        en: "TV (\(device.ip)) security certificate changed. Tap \"Trust new certificate\" to reconnect.",
                        fr: "Le certificat de sécurité de la TV (\(device.ip)) a changé. Appuyez sur « Faire confiance au nouveau certificat » pour vous reconnecter.",
                        es: "El certificado de seguridad del TV (\(device.ip)) cambió. Toca \"Confiar en el nuevo certificado\" para reconectar.",
                        de: "Das Sicherheitszertifikat des TV (\(device.ip)) hat sich geändert. Tippe auf \"Neuem Zertifikat vertrauen\", um neu zu verbinden.",
                        ar: "تغيّرت شهادة أمان التلفاز (\(device.ip)). اضغط على «الوثوق بالشهادة الجديدة» لإعادة الاتصال.",
                        zhHant: "電視 (\(device.ip)) 的安全性憑證已變更。點擊「信任新憑證」以重新連線。",
                        ko: "TV (\(device.ip)) 보안 인증서가 변경되었습니다. 다시 연결하려면 \"새 인증서 신뢰\"를 탭하세요.",
                        ja: "テレビ (\(device.ip)) のセキュリティ証明書が変更されました。再接続するには「新しい証明書を信頼」をタップしてください。"
                    )
                    : AppLocaleManager.tr(
                        ru: "Не удалось подключиться к \(device.name). Проверьте, что ТВ включён и находится в той же Wi-Fi сети.",
                        en: "Failed to connect to \(device.name). Make sure the TV is on and on the same Wi-Fi network.",
                        fr: "Impossible de se connecter à \(device.name). Vérifiez que la TV est allumée et sur le même réseau Wi-Fi.",
                        es: "No se pudo conectar a \(device.name). Asegúrate de que el TV esté encendido y en la misma red Wi-Fi.",
                        de: "Verbindung zu \(device.name) fehlgeschlagen. Stelle sicher, dass der TV eingeschaltet und im selben WLAN ist.",
                        ar: "تعذر الاتصال بـ \(device.name). تأكد من تشغيل التلفاز واتصاله بنفس شبكة Wi-Fi.",
                        zhHant: "無法連線至 \(device.name)。請確認電視已開機且與手機位於同一 Wi-Fi 網路。",
                        ko: "\(device.name)에 연결하지 못했습니다. TV가 켜져 있고 같은 Wi-Fi 네트워크에 연결되어 있는지 확인하세요.",
                        ja: "\(device.name) に接続できませんでした。テレビの電源が入っており、同じ Wi-Fi ネットワークに接続されているか確認してください。"
                    )
            }
            return
        }

        updateState { $0.activeEndpoint = connectedUrl }

        do {
            let savedKey = pairingStore.getClientKey(deviceKeyId: device.id)
                ?? pairingStore.getClientKey(deviceKeyId: "lg_\(device.ip)")
            let issuedKey = try await performRegistration(savedClientKey: savedKey)

            var updatedDevice = device
            updatedDevice.useTls = connectedUrl.hasPrefix("wss://")
            updatedDevice.port = connectedUrl.hasPrefix("wss://") ? 3001 : 3000

            ioLock.withLock {
                currentDevice = updatedDevice
                lastTlsPinMismatchHost = nil
            }
            pairingStore.saveClientKey(deviceKeyId: updatedDevice.id, clientKey: issuedKey)
            pairingStore.saveClientKey(deviceKeyId: "lg_\(updatedDevice.ip)", clientKey: issuedKey)
            pairingStore.saveDevice(updatedDevice)

            updateState {
                $0.device = updatedDevice
                $0.status = .connected
                $0.isPowerOrStandbyHint = false
                $0.isHostUnreachable = false
                $0.tlsPinMismatchHost = nil
                if let sw = updatedDevice.swVersion, !sw.isEmpty {
                    $0.swVersion = sw
                }
                $0.statusMessage = AppLocaleManager.tr(
                    ru: "Подключено (\(connectedUrl))",
                    en: "Connected (\(connectedUrl))",
                    fr: "Connecté (\(connectedUrl))",
                    es: "Conectado (\(connectedUrl))",
                    de: "Verbunden (\(connectedUrl))",
                    ar: "متصل (\(connectedUrl))",
                    zhHant: "已連線 (\(connectedUrl))",
                    ko: "연결됨 (\(connectedUrl))",
                    ja: "接続済み (\(connectedUrl))"
                )
            }

            await initializeSessionData()
        } catch {
            updateState {
                $0.status = .error
                $0.isPowerOrStandbyHint = false
                $0.isHostUnreachable = false
                $0.statusMessage = localizedPairingError(error)
            }
            disconnectInternal(keepErrorState: true)
        }
    }

    private func localizedPairingError(_ error: Error) -> String {
        if case WebOsControllerError.timeout = error {
            return AppLocaleManager.tr(
                ru: "Время ожидания подтверждения на ТВ истекло",
                en: "TV pairing prompt timed out",
                fr: "Délai d'attente de la confirmation TV dépassé",
                es: "Se agotó el tiempo de confirmación en el TV",
                de: "Zeitüberschreitung bei der TV-Bestätigung",
                ar: "انتهت مهلة تأكيد الاقتران على التلفاز",
                zhHant: "等待電視確認配對逾時",
                ko: "TV 페어링 확인 시간이 초과되었습니다",
                ja: "テレビでのペアリング確認がタイムアウトしました"
            )
        }
        let msg = error.localizedDescription
        if msg.localizedCaseInsensitiveContains("rejected") ||
            msg.localizedCaseInsensitiveContains("denied") ||
            msg.contains("403") {
            return AppLocaleManager.tr(
                ru: "Запрос на сопряжение отклонён на телевизоре",
                en: "Pairing request was rejected on the TV",
                fr: "La demande d'association a été refusée sur la TV",
                es: "La solicitud de vinculación fue rechazada en el TV",
                de: "Kopplungsanfrage wurde auf dem TV abgelehnt",
                ar: "تم رفض طلب الاقتران على التلفاز",
                zhHant: "配對請求已在電視上被拒絕",
                ko: "TV에서 페어링 요청이 거부되었습니다",
                ja: "ペアリング要求がテレビで拒否されました"
            )
        }
        if msg.localizedCaseInsensitiveContains("certificate pin mismatch") {
            return AppLocaleManager.tr(
                ru: "Сертификат ТВ изменился. Удалите ТВ из списка и подключитесь заново.",
                en: "TV certificate changed. Remove the TV from the list and connect again.",
                fr: "Le certificat TV a changé. Supprimez la TV de la liste et reconnectez-vous.",
                es: "El certificado del TV cambió. Elimina el TV de la lista y vuelve a conectarte.",
                de: "Das TV-Zertifikat hat sich geändert. Entferne den TV aus der Liste und verbinde dich erneut.",
                ar: "تغيّرت شهادة التلفاز. احذف التلفاز من القائمة وأعد الاتصال.",
                zhHant: "電視憑證已變更。請從清單移除電視後重新連線。",
                ko: "TV 인증서가 변경되었습니다. 목록에서 TV를 삭제하고 다시 연결하세요.",
                ja: "テレビの証明書が変更されました。リストからテレビを削除して再接続してください。"
            )
        }
        return AppLocaleManager.tr(
            ru: "Ошибка сопряжения с телевизором",
            en: "TV pairing error",
            fr: "Erreur d'association TV",
            es: "Error de vinculación con el TV",
            de: "TV-Kopplungsfehler",
            ar: "خطأ في الاقتران بالتلفاز",
            zhHant: "電視配對錯誤",
            ko: "TV 페어링 오류",
            ja: "テレビのペアリングエラー"
        )
    }

    func wake(device: TvDevice) async {
        let mac = device.macAddress?.trimmingCharacters(in: .whitespacesAndNewlines)
        let validMac = (mac?.isEmpty == false) ? mac : nil

        let wifiWakeMsg = AppLocaleManager.tr(
            ru: "Включение по Wi-Fi (Wake-on-LAN)...",
            en: "Waking via Wi-Fi (Wake-on-LAN)...",
            fr: "Allumage via Wi-Fi (Wake-on-LAN)...",
            es: "Encendiendo por Wi-Fi (Wake-on-LAN)...",
            de: "Einschalten über WLAN (Wake-on-LAN)...",
            ar: "التشغيل عبر Wi-Fi (Wake-on-LAN)...",
            zhHant: "正在透過 Wi-Fi 喚醒 (Wake-on-LAN)...",
            ko: "Wi-Fi로 켜는 중 (Wake-on-LAN)...",
            ja: "Wi-Fi で起動中 (Wake-on-LAN)..."
        )

        if let macAddr = validMac {
            replaceState(
                TvState(
                    device: device,
                    status: .connecting,
                    statusMessage: wifiWakeMsg,
                    isPowerOrStandbyHint: true
                )
            )
            await WakeOnLan.wakeDevice(mac: macAddr, targetIp: device.ip)

            let attempts = 4
            for attempt in 0..<attempts {
                if Task.isCancelled { return }
                try? await Task.sleep(nanoseconds: 2_500_000_000)
                if Task.isCancelled { return }
                await connect(device: device)
                if Task.isCancelled || currentState.status == .connected { return }
                if attempt < attempts - 1 {
                    updateState {
                        $0.device = device
                        $0.status = .connecting
                        $0.statusMessage = wifiWakeMsg
                        $0.isPowerOrStandbyHint = true
                    }
                }
            }
        } else {
            if Task.isCancelled { return }
            await connect(device: device)
            if Task.isCancelled || currentState.status == .connected { return }
        }

        if Task.isCancelled { return }

        let finalMessage: String
        if validMac != nil {
            finalMessage = AppLocaleManager.tr(
                ru: "Сигнал Wi-Fi (WoL) отправлен. Проверьте опцию «Включение по Wi-Fi / Mobile TV On» на ТВ.",
                en: "Wi-Fi (WoL) signal sent. Make sure \"Turn On via Wi-Fi / Mobile TV On\" is enabled on the TV.",
                fr: "Signal Wi-Fi (WoL) envoyé. Vérifiez que « Allumage via Wi-Fi / Mobile TV On » est activé sur la TV.",
                es: "Señal Wi-Fi (WoL) enviada. Asegúrate de activar \"Activar mediante Wi-Fi / Mobile TV On\" en el TV.",
                de: "WLAN-Signal (WoL) gesendet. Stelle sicher, dass \"Über WLAN einschalten / Mobile TV On\" am TV aktiv ist.",
                ar: "تم إرسال إشارة Wi-Fi (WoL). تأكد من تفعيل خيار «التشغيل عبر Wi-Fi / Mobile TV On» على التلفاز.",
                zhHant: "已傳送 Wi-Fi (WoL) 訊號。請確認電視已開啟「透過 Wi-Fi 開啟 / Mobile TV On」。",
                ko: "Wi-Fi(WoL) 신호 전송됨. TV에서 \"Wi-Fi로 켜기 / Mobile TV On\"이 켜져 있는지 확인하세요.",
                ja: "Wi-Fi (WoL) 信号を送信しました。テレビの「Wi-Fi経由でオン / Mobile TV On」が有効か確認してください。"
            )
        } else {
            finalMessage = AppLocaleManager.tr(
                ru: "MAC-адрес ТВ не сохранён. Включите ТВ один раз и подключитесь, либо укажите MAC при добавлении.",
                en: "TV MAC address is not saved. Turn the TV on and connect once, or enter its MAC address manually.",
                fr: "Adresse MAC de la TV non enregistrée. Allumez la TV et connectez-vous une fois, ou saisissez son adresse MAC.",
                es: "La MAC del TV no está guardada. Enciende el TV y conéctate una vez, o ingresa la MAC manualmente.",
                de: "TV-MAC nicht gespeichert. Schalte den TV ein und verbinde dich einmal oder gib die MAC manuell ein.",
                ar: "عنوان MAC غير محفوظ. شغّل التلفاز واتصل مرة واحدة أو أدخل عنوان MAC يدوياً.",
                zhHant: "尚未儲存電視 MAC 位址。請開啟電視並連線一次，或手動輸入 MAC 位址。",
                ko: "TV MAC 주소가 저장되지 않았습니다. TV를 켜고 한 번 연결하거나 MAC 주소를 직접 입력하세요.",
                ja: "テレビの MAC アドレスが未保存です。テレビをオンにして一度接続するか、MAC アドレスを手動で入力してください。"
            )
        }

        updateState {
            $0.device = device
            $0.status = .error
            $0.statusMessage = finalMessage
            $0.isPowerOrStandbyHint = true
            $0.isHostUnreachable = (validMac != nil)
        }
    }

    func disconnect() async {
        disconnectInternal(keepErrorState: false)
    }

    func shutdown() {
        disconnectInternal(keepErrorState: true)
        webSocketSession.invalidateAndCancel()
    }

    private func disconnectInternal(keepErrorState: Bool) {
        pingTask?.cancel()
        pingTask = nil
        mediaRefreshTask?.cancel()
        mediaRefreshTask = nil
        pointerClient.close()

        ioLock.lock()
        let sock = mainSocket
        mainSocket = nil
        lastTlsPinMismatchHost = nil
        let openCont = openContinuation
        openContinuation = nil
        let regCont = registerContinuation
        registerContinuation = nil
        let pending = pendingRequests
        pendingRequests.removeAll()
        subscriptions.removeAll()
        ioLock.unlock()

        sock?.cancel(with: .normalClosure, reason: nil)
        openCont?.resume(throwing: WebOsControllerError.socketDisconnected)
        regCont?.resume(throwing: WebOsControllerError.socketDisconnected)
        for (_, cont) in pending {
            cont.resume(throwing: WebOsControllerError.socketDisconnected)
        }

        if !keepErrorState {
            replaceState(TvState(status: .disconnected))
        }
    }

    private func buildCandidateEndpoints(_ device: TvDevice) -> [String] {
        let ip = device.ip
        if let port = device.port {
            let proto = (device.useTls || port == 3001) ? "wss" : "ws"
            let altProto = (proto == "wss") ? "ws" : "wss"
            let altPort = (port == 3001) ? 3000 : 3001
            return ["\(proto)://\(ip):\(port)", "\(altProto)://\(ip):\(altPort)"]
        }
        return ["wss://\(ip):3001", "ws://\(ip):3000"]
    }

    private func openMainSocket(urlString: String) async throws {
        guard let url = URL(string: urlString) else {
            throw WebOsControllerError.socketDisconnected
        }

        let task = webSocketSession.webSocketTask(with: url)
        task.delegate = self

        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, Error>) in
            ioLock.lock()
            self.mainSocket = task
            self.openContinuation = continuation
            ioLock.unlock()

            task.resume()
            self.receiveLoop(for: task)

            DispatchQueue.global().asyncAfter(deadline: .now() + 4.5) { [weak self] in
                guard let self else { return }
                self.ioLock.lock()
                if self.mainSocket === task, let pendingOpen = self.openContinuation {
                    self.openContinuation = nil
                    self.mainSocket = nil
                    self.ioLock.unlock()
                    task.cancel(with: .goingAway, reason: nil)
                    pendingOpen.resume(throwing: WebOsControllerError.timeout)
                } else {
                    self.ioLock.unlock()
                }
            }
        }

        startPingLoop(for: task)
    }

    private func startPingLoop(for task: URLSessionWebSocketTask) {
        pingTask?.cancel()
        pingTask = Task.detached(priority: .utility) { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 20_000_000_000)
                guard !Task.isCancelled else { break }
                guard let self else { break }
                let isCurrent = self.ioLock.withLock { self.mainSocket === task }
                guard isCurrent else { break }
                task.sendPing { [weak self] error in
                    if let error {
                        self?.handleSocketFailure(task: task, error: error)
                    }
                }
            }
        }
    }

    private func performRegistration(savedClientKey: String?) async throws -> String {
        let regId = nextId(prefix: "reg_")
        let msg = WebOsProtocol.buildRegisterMessage(id: regId, clientKey: savedClientKey)

        return try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<String, Error>) in
            ioLock.lock()
            let sock = mainSocket
            guard let sock else {
                ioLock.unlock()
                continuation.resume(throwing: WebOsControllerError.socketDisconnected)
                return
            }
            registerContinuation = continuation
            ioLock.unlock()

            sock.send(.string(msg)) { [weak self] err in
                if let err {
                    guard let self else { return }
                    self.ioLock.lock()
                    let cont = (self.mainSocket === sock) ? self.registerContinuation : nil
                    if self.mainSocket === sock {
                        self.registerContinuation = nil
                    }
                    self.ioLock.unlock()
                    cont?.resume(throwing: err)
                }
            }

            DispatchQueue.global().asyncAfter(deadline: .now() + 45.0) { [weak self] in
                guard let self else { return }
                self.ioLock.lock()
                if self.mainSocket === sock, let pendingReg = self.registerContinuation {
                    self.registerContinuation = nil
                    self.ioLock.unlock()
                    pendingReg.resume(throwing: WebOsControllerError.timeout)
                } else {
                    self.ioLock.unlock()
                }
            }
        }
    }

    private func receiveLoop(for task: URLSessionWebSocketTask) {
        task.receive { [weak self] result in
            guard let self else { return }
            switch result {
            case .success(let message):
                switch message {
                case .string(let text):
                    self.handleIncomingMessage(text)
                case .data(let data):
                    if let text = String(data: data, encoding: .utf8) {
                        self.handleIncomingMessage(text)
                    }
                @unknown default:
                    break
                }
                self.receiveLoop(for: task)
            case .failure(let error):
                self.handleSocketFailure(task: task, error: error)
            }
        }
    }

    private func handleSocketFailure(task: URLSessionWebSocketTask, error: Error) {
        ioLock.lock()
        let isCurrent = (mainSocket === task)
        if !isCurrent {
            ioLock.unlock()
            return
        }
        let openCont = openContinuation
        openContinuation = nil
        let regCont = registerContinuation
        registerContinuation = nil
        let pending = pendingRequests
        pendingRequests.removeAll()
        mainSocket = nil
        ioLock.unlock()

        pingTask?.cancel()
        pingTask = nil
        pointerClient.close()

        if let openCont {
            openCont.resume(throwing: error)
            return
        }
        regCont?.resume(throwing: error)
        for (_, cont) in pending {
            cont.resume(throwing: error)
        }

        updateState {
            if $0.status == .error { return }
            $0.status = .error
            $0.isPowerOrStandbyHint = false
            $0.statusMessage = AppLocaleManager.tr(
                ru: "Связь с телевизором прервана",
                en: "Connection to TV lost",
                fr: "Connexion à la TV perdue",
                es: "Se perdió la conexión con el TV",
                de: "Verbindung zum TV unterbrochen",
                ar: "انقطع الاتصال بالتلفاز",
                zhHant: "與電視的連線中斷",
                ko: "TV와의 연결이 끊어졌습니다",
                ja: "テレビとの接続が切れました"
            )
            $0.pointerSupported = false
        }
    }

    func urlSession(
        _ session: URLSession,
        webSocketTask: URLSessionWebSocketTask,
        didOpenWithProtocol protocol: String?
    ) {
        ioLock.lock()
        let isCurrent = (mainSocket === webSocketTask)
        let cont = isCurrent ? openContinuation : nil
        if isCurrent { openContinuation = nil }
        ioLock.unlock()
        cont?.resume(returning: ())
    }

    func urlSession(
        _ session: URLSession,
        webSocketTask: URLSessionWebSocketTask,
        didCloseWith closeCode: URLSessionWebSocketTask.CloseCode,
        reason: Data?
    ) {
        let reasonStr = reason.flatMap { String(data: $0, encoding: .utf8) } ?? ""
        ioLock.lock()
        let isCurrent = (mainSocket === webSocketTask)
        if !isCurrent {
            ioLock.unlock()
            return
        }
        let openCont = openContinuation
        openContinuation = nil
        let regCont = registerContinuation
        registerContinuation = nil
        let pending = pendingRequests
        pendingRequests.removeAll()
        mainSocket = nil
        ioLock.unlock()

        pingTask?.cancel()
        pingTask = nil
        pointerClient.close()

        let closedError = WebOsControllerError.closed(reasonStr)
        if let openCont {
            openCont.resume(throwing: closedError)
            return
        }
        regCont?.resume(throwing: closedError)
        for (_, cont) in pending {
            cont.resume(throwing: closedError)
        }

        updateState {
            if $0.status == .error { return }
            $0.status = .disconnected
            $0.isPowerOrStandbyHint = false
            $0.statusMessage = AppLocaleManager.tr(
                ru: "Соединение закрыто",
                en: "Connection closed",
                fr: "Connexion fermée",
                es: "Conexión cerrada",
                de: "Verbindung geschlossen",
                ar: "تم إغلاق الاتصال",
                zhHant: "連線已關閉",
                ko: "연결이 종료되었습니다",
                ja: "接続が閉じられました"
            )
            $0.pointerSupported = false
        }
    }

    private func handleIncomingMessage(_ raw: String) {
        guard let data = raw.data(using: .utf8),
              let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] else {
            return
        }

        let id = (json["id"] as? String) ?? ""
        let type = (json["type"] as? String) ?? ""
        let payload = (json["payload"] as? [String: Any]) ?? [:]

        if id.hasPrefix("reg_") {
            switch type {
            case "response":
                if (payload["pairingType"] as? String) == "PROMPT" {
                    updateState {
                        $0.status = .pairingRequired
                        $0.isPowerOrStandbyHint = false
                        $0.statusMessage = AppLocaleManager.tr(
                            ru: "Подтвердите подключение на экране ТВ с помощью родного пульта («Да» / «Принять»)",
                            en: "Confirm the connection on your TV screen using your TV remote (\"Yes\" / \"Allow\")",
                            fr: "Confirmez la connexion sur l'écran de la TV avec sa télécommande (« Oui » / « Autoriser »)",
                            es: "Confirma la conexión en la pantalla del TV con su control remoto (\"Sí\" / \"Permitir\")",
                            de: "Bestätige die Verbindung auf dem TV-Bildschirm mit der Original-Fernbedienung (\"Ja\" / \"Zulassen\")",
                            ar: "أكّد الاتصال على شاشة التلفاز باستخدام ريموت التلفاز («نعم» / «سماح»)",
                            zhHant: "請使用電視遙控器在電視螢幕上確認連線（「是」/「允許」）",
                            ko: "TV 리모컨을 사용하여 TV 화면에서 연결을 확인하세요(\"예\" / \"허용\")",
                            ja: "テレビのリモコンを使ってテレビ画面で接続を承認してください（「はい」/「許可」）"
                        )
                    }
                }
                if let key = (payload["client-key"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
                   !key.isEmpty {
                    ioLock.lock()
                    let cont = registerContinuation
                    registerContinuation = nil
                    ioLock.unlock()
                    cont?.resume(returning: key)
                }
            case "registered":
                ioLock.lock()
                let cont = registerContinuation
                registerContinuation = nil
                ioLock.unlock()
                if let key = (payload["client-key"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
                   !key.isEmpty {
                    cont?.resume(returning: key)
                } else {
                    cont?.resume(throwing: WebOsControllerError.pairingError("TV did not return client-key"))
                }
            case "error":
                let errMsg = (json["error"] as? String) ?? "Pairing rejected"
                ioLock.lock()
                let cont = registerContinuation
                registerContinuation = nil
                ioLock.unlock()
                cont?.resume(throwing: WebOsControllerError.pairingError(errMsg))
            default:
                break
            }
            return
        }

        ioLock.lock()
        let pendingCont = pendingRequests.removeValue(forKey: id)
        ioLock.unlock()
        if let pendingCont {
            if type == "error" {
                let errMsg = (json["error"] as? String) ?? "SSAP error"
                pendingCont.resume(throwing: WebOsControllerError.pairingError(errMsg))
            } else {
                pendingCont.resume(returning: payload)
            }
            return
        }

        if type == "error" { return }

        ioLock.lock()
        let handler = subscriptions[id]
        ioLock.unlock()
        handler?(payload)
    }

    func refreshMediaPlaybackState() {
        Task { [weak self] in
            guard let self else { return }
            if let mediaPayload = try? await self.request("ssap://com.webos.media/getForegroundAppInfo") {
                self.applyMediaPayload(mediaPayload)
            }
        }
    }

    private func scheduleMediaStateRefresh(delayMs: UInt64 = 600) {
        mediaRefreshTask?.cancel()
        mediaRefreshTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: delayMs * 1_000_000)
            guard !Task.isCancelled, let self else { return }
            if let mediaPayload = try? await self.request("ssap://com.webos.media/getForegroundAppInfo") {
                self.applyMediaPayload(mediaPayload)
            }
        }
    }

    func refreshForegroundAndMediaState() {
        Task { [weak self] in
            guard let self else { return }
            if let fg = try? await self.request("ssap://com.webos.applicationManager/getForegroundAppInfo"),
               let appId = WebOsProtocol.parseForegroundAppId(fg) {
                self.updateState { $0.foregroundAppId = appId }
            }
            self.refreshMediaPlaybackState()
        }
    }

    private func applyMediaPayload(_ payload: [String: Any]) {
        let fgId = currentState.foregroundAppId
        let playbackState = WebOsProtocol.parseMediaPlaybackState(payload, foregroundAppId: fgId)
        let playing = playbackState.map { $0 == .playing }
        let title = WebOsProtocol.parseMediaTitle(payload, foregroundAppId: fgId)
        if playbackState != nil || title != nil {
            updateState { current in
                let isIdle = (playbackState == .idle)
                current.mediaPlaybackState = playbackState ?? current.mediaPlaybackState
                current.isMediaPlaying = playing ?? current.isMediaPlaying
                current.nowPlayingTitle = isIdle ? nil : (title ?? current.nowPlayingTitle)
                current.nowPlayingSubtitle = isIdle ? nil : current.nowPlayingSubtitle
            }
        }
    }

    private func initializeSessionData() async {
        subscribe("ssap://com.webos.applicationManager/getForegroundAppInfo") { [weak self] payload in
            guard let self, let appId = WebOsProtocol.parseForegroundAppId(payload) else { return }
            let appChanged = appId != self.currentState.foregroundAppId
            let inlinePlayback = WebOsProtocol.parseMediaPlaybackState(payload, foregroundAppId: appId)
            let inlinePlayState = inlinePlayback.map { $0 == .playing }
            let inlineTitle = WebOsProtocol.parseMediaTitle(payload, foregroundAppId: appId)

            self.updateState { current in
                current.foregroundAppId = appId
                current.mediaPlaybackState = appChanged ? inlinePlayback : (inlinePlayback ?? current.mediaPlaybackState)
                current.isMediaPlaying = appChanged ? inlinePlayState : (inlinePlayState ?? current.isMediaPlaying)
                current.nowPlayingTitle = appChanged ? inlineTitle : (inlineTitle ?? current.nowPlayingTitle)
                if appChanged {
                    current.nowPlayingSubtitle = nil
                }
            }
            if appChanged {
                self.refreshMediaPlaybackState()
            }
        }

        subscribe("ssap://com.webos.media/getForegroundAppInfo") { [weak self] payload in
            self?.applyMediaPayload(payload)
        }

        subscribe("ssap://audio/getVolume") { [weak self] payload in
            guard let vol = WebOsProtocol.parseVolume(payload) else { return }
            self?.updateState {
                $0.volume = vol.volume
                $0.isMuted = vol.muted
                if let out = vol.soundOutput {
                    $0.soundOutput = out
                }
            }
        }

        subscribe("ssap://audio/getSoundOutput") { [weak self] payload in
            if let output = WebOsProtocol.parseSoundOutput(payload) {
                self?.updateState { $0.soundOutput = output }
            }
        }

        subscribe("ssap://com.webos.service.ime/registerRemoteKeyboard") { [weak self] payload in
            if let focused = WebOsProtocol.parseKeyboardFocus(payload) {
                self?.updateState { $0.isKeyboardOpen = focused }
            }
        }

        subscribe("ssap://tv/getCurrentChannel") { [weak self] payload in
            guard let ch = WebOsProtocol.parseCurrentChannel(payload) else { return }
            self?.updateState {
                if !ch.id.isEmpty {
                    $0.currentChannelId = ch.id
                }
                $0.currentChannelNumber = ch.number.isEmpty ? nil : ch.number
                $0.currentChannelName = ch.name.isEmpty ? nil : ch.name
            }
        }

        Task { [weak self] in
            guard let self else { return }
            if let res = try? await self.request("ssap://com.webos.service.networkinput/getPointerInputSocket"),
               let socketPath = (res["socketPath"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
               !socketPath.isEmpty {
                self.pointerClient.connect(socketPath: socketPath)
            }
        }

        let sessionDeviceId = ioLock.withLock { currentDevice?.id }

        await refreshCatalog()

        Task { [weak self] in
            guard let self else { return }
            var detectedModel: String?
            var detectedBrand: String?
            var detectedSerial: String?
            var detectedReceiver: String?

            if let sysInfo = try? await self.request("ssap://system/getSystemInfo") {
                let parsed = WebOsProtocol.parseSystemInfo(sysInfo)
                detectedModel = parsed.modelName
                detectedBrand = parsed.brandName
                detectedSerial = parsed.serialNumber
                detectedReceiver = parsed.receiverType
            }

            var propsSwVersion: String?
            if let sysProps = try? await self.request(
                "ssap://com.webos.service.tv.systemproperty/getSystemInfo",
                payload: ["keys": ["modelName", "brandName", "manufacturer", "firmwareVersion", "sdkVersion", "boardType"]]
            ) {
                let parsedProps = WebOsProtocol.parseSystemInfo(sysProps)
                if detectedModel == nil || detectedModel?.isEmpty == true {
                    detectedModel = parsedProps.modelName
                }
                detectedBrand = TvBrandFormatter.pickPreferredBrand(detectedBrand, parsedProps.brandName)
                propsSwVersion = WebOsProtocol.parseSoftwareInfo(sysProps)
            }

            if (detectedBrand?.isEmpty == false) ||
                (detectedModel?.isEmpty == false) ||
                (detectedSerial?.isEmpty == false) ||
                (detectedReceiver?.isEmpty == false) {
                self.updateDeviceMetadata(
                    rawBrand: detectedBrand,
                    modelName: detectedModel,
                    serialNumber: detectedSerial,
                    receiverType: detectedReceiver,
                    expectedDeviceId: sessionDeviceId
                )
            }

            let swPayload = try? await self.request("ssap://com.webos.service.update/getCurrentSWInformation")
            let resolvedSw = swPayload.flatMap(WebOsProtocol.parseSoftwareInfo) ?? propsSwVersion
            if let resolvedSw, !resolvedSw.isEmpty {
                self.updateDeviceSwVersion(resolvedSw, expectedDeviceId: sessionDeviceId)
            }
        }

        Task { [weak self] in
            guard let self else { return }
            let infoPayload = try? await self.request("ssap://com.webos.service.connectionmanager/getinfo")
            let statusPayload = try? await self.request("ssap://com.webos.service.connectionmanager/getstatus")
            let infoMac = infoPayload.flatMap(WebOsProtocol.parseMacAddress)
            let statusMac = statusPayload.flatMap(WebOsProtocol.parseMacAddress)
            if let mac = infoMac ?? statusMac, !mac.isEmpty {
                self.updateDeviceMac(mac, expectedDeviceId: sessionDeviceId)
            }
            let wolEnabled = statusPayload.flatMap(WebOsProtocol.parseWakeOnWifiEnabled)
            let tvNet = statusPayload.flatMap(WebOsProtocol.parseTvNetworkStatus)
            if wolEnabled != nil || tvNet != nil {
                self.updateState { state in
                    if let wolEnabled { state.wakeOnWifiEnabled = wolEnabled }
                    if let conn = tvNet?.connectionType { state.tvConnectionType = conn }
                    if let net = tvNet?.onInternet { state.tvOnInternet = net }
                }
            }
        }
    }

    func refreshCatalog() async {
        Task { [weak self] in
            guard let self else { return }
            if let payload = try? await self.request("ssap://com.webos.applicationManager/listLaunchPoints") {
                let apps = WebOsProtocol.parseLaunchPoints(payload)
                self.updateState { $0.apps = apps }
            }
        }
        Task { [weak self] in
            guard let self else { return }
            if let payload = try? await self.request("ssap://tv/getExternalInputList") {
                let inputs = WebOsProtocol.parseInputs(payload)
                self.updateState { $0.inputs = inputs }
            }
        }
        Task { [weak self] in
            guard let self else { return }
            if let payload = try? await self.request("ssap://tv/getChannelList") {
                let channels = WebOsProtocol.parseChannels(payload)
                self.updateState { $0.channels = channels }
            }
        }
        Task { [weak self] in
            guard let self else { return }
            if let payload = try? await self.request("ssap://tv/getCurrentChannel"),
               let ch = WebOsProtocol.parseCurrentChannel(payload) {
                self.updateState {
                    if !ch.id.isEmpty {
                        $0.currentChannelId = ch.id
                    }
                    $0.currentChannelNumber = ch.number.isEmpty ? nil : ch.number
                    $0.currentChannelName = ch.name.isEmpty ? nil : ch.name
                }
            }
        }
        Task { [weak self] in
            guard let self else { return }
            if let fg = try? await self.request("ssap://com.webos.applicationManager/getForegroundAppInfo"),
               let appId = WebOsProtocol.parseForegroundAppId(fg) {
                self.updateState { $0.foregroundAppId = appId }
            }
        }
        Task { [weak self] in
            guard let self else { return }
            if let payload = try? await self.request("ssap://audio/getVolume"),
               let vol = WebOsProtocol.parseVolume(payload) {
                self.updateState {
                    $0.volume = vol.volume
                    $0.isMuted = vol.muted
                    if let out = vol.soundOutput { $0.soundOutput = out }
                }
            }
        }
        Task { [weak self] in
            guard let self else { return }
            if let payload = try? await self.request("ssap://audio/getSoundOutput"),
               let output = WebOsProtocol.parseSoundOutput(payload) {
                self.updateState { $0.soundOutput = output }
            }
        }
        refreshMediaPlaybackState()
    }

    func sendKey(_ key: RemoteKey) async {
        switch key {
        case .power:
            _ = try? await request("ssap://system/turnOff")
        case .volumeUp:
            if !sendPointerOrFallback(key) { _ = try? await request("ssap://audio/volumeUp") }
        case .volumeDown:
            if !sendPointerOrFallback(key) { _ = try? await request("ssap://audio/volumeDown") }
        case .mute:
            if !sendPointerOrFallback(key) { await setMute(!currentState.isMuted) }
        case .channelUp:
            _ = try? await request("ssap://tv/channelUp")
        case .channelDown:
            _ = try? await request("ssap://tv/channelDown")
        case .play:
            if !sendPointerOrFallback(key) { _ = try? await request("ssap://media.controls/play") }
            if currentState.mediaPlaybackState == .paused {
                updateState {
                    $0.isMediaPlaying = true
                    $0.mediaPlaybackState = .playing
                }
            }
            scheduleMediaStateRefresh()
        case .pause:
            if !sendPointerOrFallback(key) { _ = try? await request("ssap://media.controls/pause") }
            if currentState.mediaPlaybackState == .playing {
                updateState {
                    $0.isMediaPlaying = false
                    $0.mediaPlaybackState = .paused
                }
            }
            scheduleMediaStateRefresh()
        case .stop:
            if !sendPointerOrFallback(key) { _ = try? await request("ssap://media.controls/stop") }
            if currentState.mediaPlaybackState != nil || currentState.isMediaPlaying != nil {
                updateState {
                    $0.isMediaPlaying = false
                    $0.mediaPlaybackState = .idle
                    $0.nowPlayingTitle = nil
                    $0.nowPlayingSubtitle = nil
                }
            }
            scheduleMediaStateRefresh()
        case .rewind:
            if !sendPointerOrFallback(key) { _ = try? await request("ssap://media.controls/rewind") }
        case .fastForward, .nextTrack:
            if !sendPointerOrFallback(key) { _ = try? await request("ssap://media.controls/fastForward") }
        case .home:
            if !sendPointerOrFallback(key) { await launchApp("com.webos.app.home") }
        case .menu:
            if !sendPointerOrFallback(key) { await launchApp("com.palm.app.settings") }
        case .source:
            if let firstInput = currentState.inputs.first {
                await switchInput(firstInput.id)
            }
        case .liveTv:
            await launchApp("com.webos.app.livetv")
        default:
            _ = sendPointerOrFallback(key)
        }
    }

    private func sendPointerOrFallback(_ key: RemoteKey) -> Bool {
        guard let buttonName = WebOsProtocol.mapPointerButtonName(key) else { return false }
        return pointerClient.sendButton(buttonName)
    }

    func launchApp(_ appId: String) async {
        _ = try? await request("ssap://system.launcher/launch", payload: ["id": appId])
    }

    func playYouTubeVideo(_ videoId: String, playlistId: String? = nil) async {
        let cleanId = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanId.isEmpty else { return }
        if (try? await request(
            "ssap://system.launcher/launch",
            payload: WebOsProtocol.buildYouTubeVideoPayload(videoId: cleanId, playlistId: playlistId)
        )) != nil {
            Task { [weak self] in
                try? await Task.sleep(nanoseconds: 1_200_000_000)
                self?.refreshMediaPlaybackState()
            }
        }
    }

    func switchInput(_ inputId: String) async {
        _ = try? await request("ssap://tv/switchInput", payload: ["inputId": inputId])
    }

    func openChannel(_ channelId: String) async {
        if (try? await request("ssap://tv/openChannel", payload: ["channelId": channelId])) != nil {
            updateState { state in
                state.currentChannelId = channelId
                if let matched = state.channels.first(where: { $0.id == channelId }) {
                    state.currentChannelNumber = matched.number.isEmpty ? nil : matched.number
                    state.currentChannelName = matched.name.isEmpty ? nil : matched.name
                }
            }
        }
    }

    func setVolume(_ volume: Int) async {
        let clamped = min(max(volume, 0), 100)
        _ = try? await request("ssap://audio/setVolume", payload: ["volume": clamped])
    }

    func setMute(_ mute: Bool) async {
        _ = try? await request("ssap://audio/setMute", payload: ["mute": mute])
    }

    func refreshSoundOutput() async {
        if let actual = try? await request("ssap://audio/getSoundOutput"),
           let output = WebOsProtocol.parseSoundOutput(actual) {
            updateState { $0.soundOutput = output }
        }
    }

    func setSoundOutput(_ output: String) async {
        let clean = output.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        if (try? await request("ssap://audio/changeSoundOutput", payload: ["output": clean])) != nil {
            updateState { $0.soundOutput = clean }
            Task { [weak self] in
                try? await Task.sleep(nanoseconds: 250_000_000)
                guard let self else { return }
                if let actual = try? await self.request("ssap://audio/getSoundOutput"),
                   let confirmed = WebOsProtocol.parseSoundOutput(actual) {
                    self.updateState { $0.soundOutput = confirmed }
                }
            }
        }
    }

    func setSoundOutputWithFallback(primary: String, fallback: String?) async {
        let cleanPrimary = primary.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanFallback = fallback?.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanPrimary.isEmpty else { return }
        guard let fb = cleanFallback, !fb.isEmpty, fb != cleanPrimary else {
            await setSoundOutput(cleanPrimary)
            return
        }
        _ = try? await request("ssap://audio/changeSoundOutput", payload: ["output": cleanPrimary])
        try? await Task.sleep(nanoseconds: 300_000_000)
        let confirmedPrimary: String? = (try? await request("ssap://audio/getSoundOutput")).flatMap {
            WebOsProtocol.parseSoundOutput($0)
        }
        if let confirmedPrimary {
            updateState { $0.soundOutput = confirmedPrimary }
        }
        if confirmedPrimary == cleanPrimary {
            return
        }
        _ = try? await request("ssap://audio/changeSoundOutput", payload: ["output": fb])
        try? await Task.sleep(nanoseconds: 300_000_000)
        if let actual = try? await request("ssap://audio/getSoundOutput"),
           let confirmedFallback = WebOsProtocol.parseSoundOutput(actual) {
            updateState { $0.soundOutput = confirmedFallback }
        }
    }

    func sendText(_ text: String, replace: Bool = false) async {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        if (try? await request(
            "ssap://com.webos.service.ime/insertText",
            payload: ["text": clean, "replace": replace ? 1 : 0]
        )) != nil {
            try? await Task.sleep(nanoseconds: 180_000_000)
            _ = try? await request("ssap://com.webos.service.ime/sendEnterKey")
        }
    }

    func deleteCharacters(_ count: Int = 1) async {
        _ = try? await request("ssap://com.webos.service.ime/deleteCharacters", payload: ["count": count])
    }

    func movePointer(dx: Int, dy: Int) async {
        pointerClient.move(dx: dx, dy: dy)
    }

    func clickPointer() async {
        pointerClient.click()
    }

    func scrollPointer(dx: Int, dy: Int) async {
        pointerClient.scroll(dx: dx, dy: dy)
    }

    func showToast(_ message: String) async {
        let clean = message.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        _ = try? await request("ssap://system.notifications/createToast", payload: ["message": clean])
    }

    func openUrlInBrowser(_ url: String) async {
        let clean = url.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        _ = try? await request(
            "ssap://system.launcher/launch",
            payload: WebOsProtocol.buildBrowserUrlPayload(url: clean)
        )
    }

    func openStoreApp(_ appId: String) async {
        let clean = appId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        _ = try? await request(
            "ssap://system.launcher/launch",
            payload: WebOsProtocol.buildStoreLaunchPayload(appId: clean)
        )
    }

    func getSystemSettings(category: String, keys: [String]) async -> [String: String]? {
        var payload: [String: Any] = ["category": category]
        if !keys.isEmpty {
            payload["keys"] = keys
        }
        guard let response = try? await request("ssap://settings/getSystemSettings", payload: payload) else {
            return nil
        }
        return WebOsProtocol.parseSystemSettings(response)
    }

    func setSystemSettings(category: String, settings: [String: Any]) async -> Bool {
        let payload: [String: Any] = [
            "category": category,
            "settings": settings
        ]
        guard let response = try? await request("ssap://settings/setSystemSettings", payload: payload) else {
            return false
        }
        if let ret = response["returnValue"] as? Bool {
            return ret
        }
        return true
    }

    func turnOffAndConfirm() async -> Bool {
        guard let response = try? await request("ssap://system/turnOff") else {
            return false
        }
        if let ret = response["returnValue"] as? Bool {
            return ret
        }
        return true
    }

    func setNativeSleepTimer(minutes: Int?) async -> Bool {
        let allowedMinutes: Set<Int> = [10, 20, 30, 60, 90, 120, 180, 240]
        let targetValue: String
        if let mins = minutes {
            guard allowedMinutes.contains(mins) else { return false }
            targetValue = String(mins)
        } else {
            targetValue = "off"
        }
        let wrote = await setSystemSettings(category: "time", settings: ["sleepTimer": targetValue])
        guard wrote else { return false }
        let verified = await getSystemSettings(category: "time", keys: ["sleepTimer"])?["sleepTimer"]
        return verified?.caseInsensitiveCompare(targetValue) == .orderedSame
    }

    private func request(
        _ uri: String,
        payload: [String: Any] = [:],
        timeoutSeconds: Double = 5.0
    ) async throws -> [String: Any] {
        let id = nextId(prefix: "req_")
        let msg = WebOsProtocol.buildRequestMessage(id: id, uri: uri, payload: payload)

        return try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<[String: Any], Error>) in
            ioLock.lock()
            guard let sock = mainSocket else {
                ioLock.unlock()
                continuation.resume(throwing: WebOsControllerError.socketDisconnected)
                return
            }
            pendingRequests[id] = continuation
            ioLock.unlock()

            sock.send(.string(msg)) { [weak self] err in
                if let err {
                    self?.ioLock.lock()
                    let cont = self?.pendingRequests.removeValue(forKey: id)
                    self?.ioLock.unlock()
                    cont?.resume(throwing: err)
                }
            }

            DispatchQueue.global().asyncAfter(deadline: .now() + timeoutSeconds) { [weak self] in
                guard let self else { return }
                self.ioLock.lock()
                let cont = self.pendingRequests.removeValue(forKey: id)
                self.ioLock.unlock()
                cont?.resume(throwing: WebOsControllerError.timeout)
            }
        }
    }

    @discardableResult
    private func subscribe(_ uri: String, onEvent: @escaping ([String: Any]) -> Void) -> String {
        let id = nextId(prefix: "sub_")
        let msg = WebOsProtocol.buildRequestMessage(id: id, uri: uri, payload: [:], type: "subscribe")
        ioLock.lock()
        subscriptions[id] = onEvent
        let sock = mainSocket
        ioLock.unlock()
        sock?.send(.string(msg)) { _ in }
        return id
    }
}
