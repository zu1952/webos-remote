package com.remotecontrol.tv.driver.webos

import android.util.Log
import com.remotecontrol.tv.core.controller.TvController
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.model.MediaPlaybackState
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.TvBrandFormatter
import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.core.model.TvState
import com.remotecontrol.tv.core.storage.PairingStore
import com.remotecontrol.tv.driver.ir.TvIrTransmitter
import com.remotecontrol.tv.network.LocalTlsClient
import com.remotecontrol.tv.network.TlsPinMismatchException
import com.remotecontrol.tv.network.WakeOnLan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class LgWebOsController(
    private val pairingStore: PairingStore,
    private val httpClient: OkHttpClient = LocalTlsClient.createForLocalTv(pairingStore),
    private val irTransmitter: TvIrTransmitter? = null
) : TvController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(TvState())
    override val state: StateFlow<TvState> = _state.asStateFlow()

    private val seq = AtomicInteger(1)
    private val pendingRequests = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val subscriptions = ConcurrentHashMap<String, (JSONObject) -> Unit>()

    private val socketLock = Any()

    @Volatile
    private var mainSocket: WebSocket? = null

    @Volatile
    private var currentDevice: TvDevice? = null

    private val deviceLock = Any()

    @Volatile
    private var registerDeferred: CompletableDeferred<String>? = null

    @Volatile
    private var mediaRefreshJob: Job? = null

    @Volatile
    private var sessionJob: Job? = null

    private val pointerClient = WebOsPointerClient(httpClient) { ready ->
        _state.update { it.copy(pointerSupported = ready) }
    }

    fun updateDeviceBrand(rawBrand: String?, modelName: String? = null) {
        updateDeviceMetadata(rawBrand = rawBrand, modelName = modelName)
    }

    fun updateDeviceMetadata(
        rawBrand: String?,
        modelName: String? = null,
        serialNumber: String? = null,
        receiverType: String? = null,
        expectedDeviceId: String? = null
    ) {
        val updated = synchronized(deviceLock) {
            val dev = currentDevice ?: return@synchronized null
            if (expectedDeviceId != null && dev.id != expectedDeviceId) return@synchronized null
            val next = TvBrandFormatter.applyDetectedBrand(
                device = dev,
                rawBrand = rawBrand,
                modelName = modelName,
                serialNumber = serialNumber,
                receiverType = receiverType
            )
            if (next != dev) {
                currentDevice = next
                pairingStore.saveDevice(next)
                next
            } else {
                null
            }
        }
        if (updated != null) {
            _state.update { it.copy(device = updated) }
        }
    }

    private fun updateDeviceMac(mac: String, expectedDeviceId: String?) {
        val updated = synchronized(deviceLock) {
            val dev = currentDevice ?: return@synchronized null
            if (expectedDeviceId != null && dev.id != expectedDeviceId) return@synchronized null
            if (mac == dev.macAddress) return@synchronized null
            val next = dev.copy(macAddress = mac)
            currentDevice = next
            pairingStore.saveDevice(next)
            next
        }
        if (updated != null) {
            _state.update { it.copy(device = updated) }
        }
    }

    private fun updateDeviceSwVersion(swVersion: String, expectedDeviceId: String?) {
        val clean = swVersion.trim()
        if (clean.isEmpty()) return
        val updated = synchronized(deviceLock) {
            val dev = currentDevice ?: return@synchronized null
            if (expectedDeviceId != null && dev.id != expectedDeviceId) return@synchronized null
            if (dev.swVersion == clean) return@synchronized null
            val next = dev.copy(swVersion = clean)
            currentDevice = next
            pairingStore.saveDevice(next)
            next
        }
        _state.update { current ->
            current.copy(
                device = updated ?: current.device,
                swVersion = clean
            )
        }
    }

    fun setRelocatingStatus(device: TvDevice, message: String) {
        _state.update { current ->
            current.copy(
                device = device,
                status = ConnectionStatus.CONNECTING,
                statusMessage = message,
                isPowerOrStandbyHint = false,
                isHostUnreachable = false
            )
        }
    }

    fun setStandbyStatus(device: TvDevice) {
        _state.update { current ->
            current.copy(
                device = device,
                status = ConnectionStatus.DISCONNECTED,
                isPowerOrStandbyHint = true,
                isHostUnreachable = false,
                tlsPinMismatchHost = null,
                statusMessage = AppLocaleManager.tr(
                    ru = "ТВ выключен · Нажмите ⏻, чтобы включить",
                    en = "TV is off · Tap ⏻ to turn on",
                    fr = "TV éteinte · Appuyez sur ⏻ pour allumer",
                    es = "TV apagado · Pulsa ⏻ para encender",
                    de = "TV ist aus · Tippe auf ⏻ zum Einschalten",
                    ar = "التلفاز مغلق · اضغط ⏻ للتشغيل",
                    zhHant = "電視已關機 · 點擊 ⏻ 開機",
                    ko = "TV 꺼짐 · ⏻ 버튼을 눌러 켜세요",
                    ja = "テレビはオフです · ⏻ を押してオンにする"
                )
            )
        }
    }

    fun setWakeErrorStatus(device: TvDevice, message: String) {
        _state.update { current ->
            current.copy(
                device = device,
                status = ConnectionStatus.ERROR,
                statusMessage = message,
                isPowerOrStandbyHint = true,
                isHostUnreachable = false,
                tlsPinMismatchHost = null
            )
        }
    }

    fun setHostUnreachableError(device: TvDevice) {
        _state.update { current ->
            current.copy(
                device = device,
                status = ConnectionStatus.ERROR,
                isPowerOrStandbyHint = false,
                isHostUnreachable = true,
                tlsPinMismatchHost = null,
                statusMessage = AppLocaleManager.tr(
                    ru = "Не удалось подключиться к ${device.name}. Проверьте, что ТВ включён и находится в той же Wi-Fi сети.",
                    en = "Failed to connect to ${device.name}. Make sure the TV is on and on the same Wi-Fi network.",
                    fr = "Impossible de se connecter à ${device.name}. Vérifiez que la TV est allumée et sur le même réseau Wi-Fi.",
                    es = "No se pudo conectar a ${device.name}. Asegúrate de que el TV esté encendido y en la misma red Wi-Fi.",
                    de = "Verbindung zu ${device.name} fehlgeschlagen. Stelle sicher, dass der TV eingeschaltet und im selben WLAN ist.",
                    ar = "تعذر الاتصال بـ ${device.name}. تأكد من تشغيل التلفاز واتصاله بنفس شبكة Wi-Fi.",
                    zhHant = "無法連線至 ${device.name}。請確認電視已開機且與手機位於同一 Wi-Fi 網路。",
                    ko = "${device.name}에 연결하지 못했습니다. TV가 켜져 있고 같은 Wi-Fi 네트워크에 연결되어 있는지 확인하세요.",
                    ja = "${device.name} に接続できませんでした。テレビの電源が入っており、同じ Wi-Fi ネットワークに接続されているか確認してください。"
                )
            )
        }
    }

    override suspend fun connect(device: TvDevice) {
        disconnect()
        currentDevice = device
        _state.value = TvState(
            device = device,
            status = ConnectionStatus.CONNECTING,
            statusMessage = AppLocaleManager.tr(
                ru = "Подключение к ${device.name} (${device.ip})...",
                en = "Connecting to ${device.name} (${device.ip})...",
                fr = "Connexion à ${device.name} (${device.ip})...",
                es = "Conectando a ${device.name} (${device.ip})...",
                de = "Verbindung zu ${device.name} (${device.ip})...",
                ar = "جارٍ الاتصال بـ ${device.name} (${device.ip})...",
                zhHant = "正在連線至 ${device.name} (${device.ip})...",
                ko = "${device.name} (${device.ip})에 연결 중...",
                ja = "${device.name} (${device.ip}) に接続中..."
            )
        )

        val candidates = buildCandidateEndpoints(device)
        var connectedUrl: String? = null
        var lastError: Throwable? = null
        var pinMismatchDetected = false

        for (url in candidates) {
            try {
                openMainSocket(url)
                connectedUrl = url
                break
            } catch (t: Throwable) {
                lastError = t
                if (isTlsPinMismatch(t)) {
                    pinMismatchDetected = true
                }
                val old = synchronized(socketLock) {
                    val s = mainSocket
                    mainSocket = null
                    s
                }
                old?.cancel()
                if (t is CancellationException && t !is TimeoutCancellationException) {
                    throw t
                }
            }
        }

        if (connectedUrl == null) {
            _state.update {
                it.copy(
                    status = ConnectionStatus.ERROR,
                    isPowerOrStandbyHint = false,
                    isHostUnreachable = !pinMismatchDetected,
                    tlsPinMismatchHost = if (pinMismatchDetected) device.ip else null,
                    statusMessage = if (pinMismatchDetected) {
                        AppLocaleManager.tr(
                            ru = "Сертификат безопасности ТВ (${device.ip}) изменился. Нажмите «Доверять новому сертификату» для переподключения.",
                            en = "TV (${device.ip}) security certificate changed. Tap \"Trust new certificate\" to reconnect.",
                            fr = "Le certificat de sécurité de la TV (${device.ip}) a changé. Appuyez sur « Faire confiance au nouveau certificat » pour vous reconnecter.",
                            es = "El certificado de seguridad del TV (${device.ip}) cambió. Toca \"Confiar en el nuevo certificado\" para reconectar.",
                            de = "Das Sicherheitszertifikat des TV (${device.ip}) hat sich geändert. Tippe auf \"Neuem Zertifikat vertrauen\", um neu zu verbinden.",
                            ar = "تغيّرت شهادة أمان التلفاز (${device.ip}). اضغط على «الوثوق بالشهادة الجديدة» لإعادة الاتصال.",
                            zhHant = "電視 (${device.ip}) 的安全性憑證已變更。點擊「信任新憑證」以重新連線。",
                            ko = "TV (${device.ip}) 보안 인증서가 변경되었습니다. 다시 연결하려면 \"새 인증서 신뢰\"를 탭하세요.",
                            ja = "テレビ (${device.ip}) のセキュリティ証明書が変更されました。再接続するには「新しい証明書を信頼」をタップしてください。"
                        )
                    } else {
                        AppLocaleManager.tr(
                            ru = "Не удалось подключиться к ${device.name}. Проверьте, что ТВ включён и находится в той же Wi-Fi сети.",
                            en = "Failed to connect to ${device.name}. Make sure the TV is on and on the same Wi-Fi network.",
                            fr = "Impossible de se connecter à ${device.name}. Vérifiez que la TV est allumée et sur le même réseau Wi-Fi.",
                            es = "No se pudo conectar a ${device.name}. Asegúrate de que el TV esté encendido y en la misma red Wi-Fi.",
                            de = "Verbindung zu ${device.name} fehlgeschlagen. Stelle sicher, dass der TV eingeschaltet und im selben WLAN ist.",
                            ar = "تعذر الاتصال بـ ${device.name}. تأكد من تشغيل التلفاز واتصاله بنفس شبكة Wi-Fi.",
                            zhHant = "無法連線至 ${device.name}。請確認電視已開機且與手機位於同一 Wi-Fi 網路。",
                            ko = "${device.name}에 연결하지 못했습니다. TV가 켜져 있고 같은 Wi-Fi 네트워크에 연결되어 있는지 확인하세요.",
                            ja = "${device.name} に接続できませんでした。テレビの電源が入っており、同じ Wi-Fi ネットワークに接続されているか確認してください。"
                        )
                    }
                )
            }
            return
        }

        _state.update { it.copy(activeEndpoint = connectedUrl) }

        try {
            val savedKey = pairingStore.getClientKey(device.id)
                ?: pairingStore.getClientKey("lg_${device.ip}")
            val issuedKey = performRegistration(savedKey)

            val updatedDevice = device.copy(
                useTls = connectedUrl.startsWith("wss://"),
                port = if (connectedUrl.startsWith("wss://")) 3001 else 3000
            )
            currentDevice = updatedDevice
            pairingStore.saveClientKey(updatedDevice.id, issuedKey)
            pairingStore.saveClientKey("lg_${updatedDevice.ip}", issuedKey)
            pairingStore.saveDevice(updatedDevice)

            _state.update {
                it.copy(
                    device = updatedDevice,
                    status = ConnectionStatus.CONNECTED,
                    isPowerOrStandbyHint = false,
                    isHostUnreachable = false,
                    tlsPinMismatchHost = null,
                    swVersion = updatedDevice.swVersion?.takeIf { sw -> sw.isNotBlank() } ?: it.swVersion,
                    statusMessage = AppLocaleManager.tr(
                        ru = "Подключено (${connectedUrl})",
                        en = "Connected (${connectedUrl})",
                        fr = "Connecté (${connectedUrl})",
                        es = "Conectado (${connectedUrl})",
                        de = "Verbunden (${connectedUrl})",
                        ar = "متصل (${connectedUrl})",
                        zhHant = "已連線 (${connectedUrl})",
                        ko = "연결됨 (${connectedUrl})",
                        ja = "接続済み (${connectedUrl})"
                    )
                )
            }

            initializeSessionData()
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) throw t
            _state.update {
                it.copy(
                    status = ConnectionStatus.ERROR,
                    isPowerOrStandbyHint = false,
                    isHostUnreachable = false,
                    statusMessage = localizedPairingError(t)
                )
            }
            disconnectInternal(keepErrorState = true)
        }
    }

    private fun isTlsPinMismatch(t: Throwable?): Boolean {
        var cur = t
        var depth = 0
        while (cur != null && depth < 12) {
            if (cur is TlsPinMismatchException) return true
            if (cur.message?.contains("certificate pin mismatch", ignoreCase = true) == true) return true
            cur = cur.cause
            depth++
        }
        return false
    }

    private fun localizedPairingError(t: Throwable): String {
        if (t is TimeoutCancellationException) {
            return AppLocaleManager.tr(
                ru = "Время ожидания подтверждения на ТВ истекло",
                en = "TV pairing prompt timed out",
                fr = "Délai d'attente de la confirmation TV dépassé",
                es = "Se agotó el tiempo de confirmación en el TV",
                de = "Zeitüberschreitung bei der TV-Bestätigung",
                ar = "انتهت مهلة تأكيد الاقتران على التلفاز",
                zhHant = "等待電視確認配對逾時",
                ko = "TV 페어링 확인 시간이 초과되었습니다",
                ja = "テレビでのペアリング確認がタイムアウトしました"
            )
        }
        val msg = t.message.orEmpty()
        if (msg.contains("rejected", ignoreCase = true) ||
            msg.contains("denied", ignoreCase = true) ||
            msg.contains("403")
        ) {
            return AppLocaleManager.tr(
                ru = "Запрос на сопряжение отклонён на телевизоре",
                en = "Pairing request was rejected on the TV",
                fr = "La demande d'association a été refusée sur la TV",
                es = "La solicitud de vinculación fue rechazada en el TV",
                de = "Kopplungsanfrage wurde auf dem TV abgelehnt",
                ar = "تم رفض طلب الاقتران على التلفاز",
                zhHant = "配對請求已在電視上被拒絕",
                ko = "TV에서 페어링 요청이 거부되었습니다",
                ja = "ペアリング要求がテレビで拒否されました"
            )
        }
        if (msg.contains("certificate pin mismatch", ignoreCase = true)) {
            return AppLocaleManager.tr(
                ru = "Сертификат ТВ изменился. Удалите ТВ из списка и подключитесь заново.",
                en = "TV certificate changed. Remove the TV from the list and connect again.",
                fr = "Le certificat TV a changé. Supprimez la TV de la liste et reconnectez-vous.",
                es = "El certificado del TV cambió. Elimina el TV de la lista y vuelve a conectarte.",
                de = "Das TV-Zertifikat hat sich geändert. Entferne den TV aus der Liste und verbinde dich erneut.",
                ar = "تغيّرت شهادة التلفاز. احذف التلفاز من القائمة وأعد الاتصال.",
                zhHant = "電視憑證已變更。請從清單移除電視後重新連線。",
                ko = "TV 인증서가 변경되었습니다. 목록에서 TV를 삭제하고 다시 연결하세요.",
                ja = "テレビの証明書が変更されました。リストからテレビを削除して再接続してください。"
            )
        }
        return AppLocaleManager.tr(
            ru = "Ошибка сопряжения с телевизором",
            en = "TV pairing error",
            fr = "Erreur d'association TV",
            es = "Error de vinculación con el TV",
            de = "TV-Kopplungsfehler",
            ar = "خطأ في الاقتران بالتلفاز",
            zhHant = "電視配對錯誤",
            ko = "TV 페어링 오류",
            ja = "テレビのペアリングエラー"
        )
    }

    override suspend fun wake(device: TvDevice) {
        val mac = device.macAddress?.takeIf { it.isNotBlank() }
        val activeIr = irTransmitter?.takeIf { it.hasIrEmitter() }
        val hasIr = activeIr != null

        val wifiWakeMsg = AppLocaleManager.tr(
            ru = "Включение по Wi-Fi (Wake-on-LAN)...",
            en = "Waking via Wi-Fi (Wake-on-LAN)...",
            fr = "Allumage via Wi-Fi (Wake-on-LAN)...",
            es = "Encendiendo por Wi-Fi (Wake-on-LAN)...",
            de = "Einschalten über WLAN (Wake-on-LAN)...",
            ar = "التشغيل عبر Wi-Fi (Wake-on-LAN)...",
            zhHant = "正在透過 Wi-Fi 喚醒 (Wake-on-LAN)...",
            ko = "Wi-Fi로 켜는 중 (Wake-on-LAN)...",
            ja = "Wi-Fi で起動中 (Wake-on-LAN)..."
        )

        // Channel 1: Wi-Fi (Wake-on-LAN / direct WebSocket reconnect)
        if (mac != null) {
            _state.value = TvState(
                device = device,
                status = ConnectionStatus.CONNECTING,
                statusMessage = wifiWakeMsg,
                isPowerOrStandbyHint = true
            )
            try {
                WakeOnLan.wakeDevice(mac, device.ip)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Ignore WoL socket failures and continue wake sequence
            }

            val wifiAttempts = if (hasIr) 3 else 4
            val wifiDelayMs = 2500L
            repeat(wifiAttempts) { attempt ->
                delay(wifiDelayMs)
                connect(device)
                if (_state.value.status == ConnectionStatus.CONNECTED) return
                if (attempt < wifiAttempts - 1) {
                    _state.update {
                        it.copy(
                            device = device,
                            status = ConnectionStatus.CONNECTING,
                            statusMessage = wifiWakeMsg,
                            isPowerOrStandbyHint = true
                        )
                    }
                }
            }
        } else {
            connect(device)
            if (_state.value.status == ConnectionStatus.CONNECTED) return
        }

        // Channel 2: Built-in phone IR blaster (if available and Wi-Fi did not wake the TV)
        if (activeIr != null) {
            val irStageMessage = if (mac != null) {
                AppLocaleManager.tr(
                    ru = "Wi-Fi не ответил — пробуем ИК-порт (1/2)...",
                    en = "Wi-Fi did not respond — trying IR blaster (1/2)...",
                    fr = "Le Wi-Fi n'a pas répondu — essai infrarouge (1/2)...",
                    es = "Wi-Fi no respondió — probando infrarrojo (1/2)...",
                    de = "WLAN antwortet nicht — versuche IR-Sender (1/2)...",
                    ar = "لم تستجب شبكة Wi-Fi — جارٍ تجربة الأشعة تحت الحمراء (1/2)...",
                    zhHant = "Wi-Fi 無回應 — 嘗試紅外線發射器 (1/2)...",
                    ko = "Wi-Fi 응답 없음 — IR 송신기 시도 중 (1/2)...",
                    ja = "Wi-Fi 応答なし — 赤外線を試行中 (1/2)..."
                )
            } else {
                AppLocaleManager.tr(
                    ru = "Отправка ИК-сигнала включения (1/2)...",
                    en = "Sending IR power-on signal (1/2)...",
                    fr = "Envoi du signal IR d'allumage (1/2)...",
                    es = "Enviando señal IR de encendido (1/2)...",
                    de = "Sende IR-Einschaltsignal (1/2)...",
                    ar = "جارٍ إرسال إشارة التشغيل بالأشعة تحت الحمراء (1/2)...",
                    zhHant = "正在傳送紅外線開機訊號 (1/2)...",
                    ko = "IR 전원 켜기 신호 전송 중 (1/2)...",
                    ja = "赤外線電源オン信号を送信中 (1/2)..."
                )
            }
            _state.value = TvState(
                device = device,
                status = ConnectionStatus.CONNECTING,
                statusMessage = irStageMessage,
                isPowerOrStandbyHint = true
            )
            activeIr.transmitPowerOn()
            delay(2500L)
            connect(device)
            if (_state.value.status == ConnectionStatus.CONNECTED) return

            val toggleMessage = AppLocaleManager.tr(
                ru = "Отправка ИК-сигнала питания (2/2)...",
                en = "Sending IR power signal (2/2)...",
                fr = "Envoi du signal IR d'alimentation (2/2)...",
                es = "Enviando señal IR de energía (2/2)...",
                de = "Sende IR-Power-Signal (2/2)...",
                ar = "جارٍ إرسال إشارة الطاقة بالأشعة تحت الحمراء (2/2)...",
                zhHant = "正在傳送紅外線電源訊號 (2/2)...",
                ko = "IR 전원 신호 전송 중 (2/2)...",
                ja = "赤外線電源信号を送信中 (2/2)..."
            )
            _state.value = TvState(
                device = device,
                status = ConnectionStatus.CONNECTING,
                statusMessage = toggleMessage,
                isPowerOrStandbyHint = true
            )
            activeIr.transmitPowerToggle()
            repeat(2) { attempt ->
                delay(2500L)
                connect(device)
                if (_state.value.status == ConnectionStatus.CONNECTED) return
                if (attempt == 0) {
                    _state.update {
                        it.copy(
                            device = device,
                            status = ConnectionStatus.CONNECTING,
                            statusMessage = toggleMessage,
                            isPowerOrStandbyHint = true
                        )
                    }
                }
            }
        }

        val finalMessage = when {
            mac != null && hasIr -> AppLocaleManager.tr(
                ru = "ТВ не включился по Wi-Fi (WoL) и ИК-порту. Проверьте опцию «Включение по Wi-Fi» на ТВ или направьте ИК-порт телефона на телевизор.",
                en = "TV did not wake via Wi-Fi (WoL) or IR blaster. Check \"Turn On via Wi-Fi\" on the TV or point your phone's IR blaster at the TV.",
                fr = "La TV ne s'est pas allumée via Wi-Fi (WoL) ou IR. Vérifiez « Allumage via Wi-Fi » sur la TV ou pointez le port IR vers la TV.",
                es = "El TV no se encendió por Wi-Fi (WoL) ni IR. Revisa \"Activar mediante Wi-Fi\" en el TV o apunta el infrarrojo hacia el TV.",
                de = "TV wachte weder per WLAN (WoL) noch IR auf. Prüfe \"Über WLAN einschalten\" am TV oder richte den IR-Sender auf den TV.",
                ar = "لم يعمل التلفاز عبر Wi-Fi (WoL) أو الأشعة تحت الحمراء. تحقق من خيار «التشغيل عبر Wi-Fi» أو وجّه الهاتف نحو التلفاز.",
                zhHant = "電視未透過 Wi-Fi (WoL) 或紅外線喚醒。請檢查電視的「透過 Wi-Fi 開啟」設定，或將紅外線對準電視。",
                ko = "Wi-Fi(WoL) 및 IR로 TV가 켜지지 않았습니다. TV의 \"Wi-Fi로 켜기\" 설정을 확인하거나 IR을 TV로 향하게 하세요.",
                ja = "Wi-Fi (WoL) および赤外線でテレビを起動できませんでした。テレビの「Wi-Fi経由でオン」を確認するか、赤外線をテレビに向けてください。"
            )
            mac == null && hasIr -> AppLocaleManager.tr(
                ru = "ИК-сигнал отправлен (MAC для Wi-Fi WoL не сохранён). Направьте ИК-порт телефона на ТВ или подключитесь один раз при включённом ТВ для сохранения MAC.",
                en = "IR signal sent (MAC for Wi-Fi WoL is not saved). Point the IR blaster at the TV or connect once while the TV is on to save its MAC.",
                fr = "Signal IR envoyé (MAC Wi-Fi WoL non enregistré). Pointez le port IR vers la TV ou connectez-vous une fois TV allumée pour enregistrer la MAC.",
                es = "Señal IR enviada (MAC para Wi-Fi WoL no guardada). Apunta el infrarrojo al TV o conéctate una vez encendido para guardar la MAC.",
                de = "IR-Signal gesendet (MAC für WLAN-WoL nicht gespeichert). Richte den IR-Sender auf den TV oder verbinde dich einmal im eingeschalteten Zustand.",
                ar = "تم إرسال إشارة IR (عنوان MAC لـ WoL غير محفوظ). وجّه الهاتف نحو التلفاز أو اتصل مرة واحدة أثناء تشغيله لحفظ MAC.",
                zhHant = "已傳送紅外線訊號（尚未儲存 Wi-Fi WoL 的 MAC）。請將紅外線對準電視，或在電視開機時連線一次以儲存 MAC。",
                ko = "IR 신호 전송됨(Wi-Fi WoL용 MAC 미저장). IR을 TV로 향하게 하거나 TV가 켜져 있을 때 한 번 연결해 MAC을 저장하세요.",
                ja = "赤外線信号を送信しました（Wi-Fi WoL 用 MAC 未保存）。赤外線をテレビに向けるか、電源オン時に一度接続して MAC を保存してください。"
            )
            mac != null -> AppLocaleManager.tr(
                ru = "Сигнал Wi-Fi (WoL) отправлен (ИК-порта на телефоне нет). Проверьте опцию «Включение по Wi-Fi / Mobile TV On» на ТВ.",
                en = "Wi-Fi (WoL) signal sent (this phone has no IR blaster). Make sure \"Turn On via Wi-Fi / Mobile TV On\" is enabled on the TV.",
                fr = "Signal Wi-Fi (WoL) envoyé (pas de port IR sur ce téléphone). Vérifiez que « Allumage via Wi-Fi / Mobile TV On » est activé sur la TV.",
                es = "Señal Wi-Fi (WoL) enviada (este teléfono no tiene infrarrojo). Asegúrate de activar \"Activar mediante Wi-Fi / Mobile TV On\" en el TV.",
                de = "WLAN-Signal (WoL) gesendet (kein IR-Sender). Stelle sicher, dass \"Über WLAN einschalten / Mobile TV On\" am TV aktiv ist.",
                ar = "تم إرسال إشارة Wi-Fi (WoL) (الهاتف بدون IR). تأكد من تفعيل خيار «التشغيل عبر Wi-Fi / Mobile TV On» على التلفاز.",
                zhHant = "已傳送 Wi-Fi (WoL) 訊號（此手機無紅外線）。請確認電視已開啟「透過 Wi-Fi 開啟 / Mobile TV On」。",
                ko = "Wi-Fi(WoL) 신호 전송됨(이 휴대폰에는 IR 없음). TV에서 \"Wi-Fi로 켜기 / Mobile TV On\"이 켜져 있는지 확인하세요.",
                ja = "Wi-Fi (WoL) 信号を送信しました（このスマホに赤外線はありません）。テレビの「Wi-Fi経由でオン / Mobile TV On」が有効か確認してください。"
            )
            else -> AppLocaleManager.tr(
                ru = "MAC-адрес ТВ не сохранён, а ИК-порт на телефоне отсутствует. Включите ТВ один раз и подключитесь, либо укажите MAC в настройках устройства.",
                en = "TV MAC address is not saved and this phone has no IR blaster. Turn the TV on and connect once, or enter its MAC address manually.",
                fr = "Adresse MAC de la TV non enregistrée et pas de port IR. Allumez la TV et connectez-vous une fois, ou saisissez son adresse MAC.",
                es = "La MAC del TV no está guardada y no hay infrarrojo. Enciende el TV y conéctate una vez, o ingresa la MAC manualmente.",
                de = "TV-MAC nicht gespeichert und kein IR-Sender vorhanden. Schalte den TV ein und verbinde dich einmal oder gib die MAC manuell ein.",
                ar = "عنوان MAC غير محفوظ والهاتف بدون IR. شغّل التلفاز واتصل مرة واحدة أو أدخل عنوان MAC يدوياً.",
                zhHant = "尚未儲存電視 MAC 位址且此手機無紅外線。請開啟電視並連線一次，或手動輸入 MAC 位址。",
                ko = "TV MAC 주소가 저장되지 않았고 IR 송신기도 없습니다. TV를 켜고 한 번 연결하거나 MAC 주소를 직접 입력하세요.",
                ja = "テレビの MAC アドレスが未保存で、赤外線もありません。テレビをオンにして一度接続するか、MAC アドレスを手動で入力してください。"
            )
        }

        _state.update {
            it.copy(
                device = device,
                status = ConnectionStatus.ERROR,
                statusMessage = finalMessage,
                isPowerOrStandbyHint = true,
                isHostUnreachable = (mac != null || hasIr)
            )
        }
    }

    override suspend fun disconnect() {
        disconnectInternal(keepErrorState = false)
    }

    fun close() {
        disconnectInternal(keepErrorState = false)
        scope.cancel()
    }

    private fun disconnectInternal(keepErrorState: Boolean) {
        sessionJob?.cancel()
        sessionJob = null
        mediaRefreshJob?.cancel()
        mediaRefreshJob = null
        pointerClient.close()
        val oldSocket = synchronized(socketLock) {
            val s = mainSocket
            mainSocket = null
            s
        }
        oldSocket?.close(1000, "Disconnect")
        subscriptions.clear()
        pendingRequests.values.forEach { it.cancel() }
        pendingRequests.clear()
        registerDeferred?.cancel()
        registerDeferred = null

        if (!keepErrorState) {
            currentDevice = null
            _state.value = TvState(status = ConnectionStatus.DISCONNECTED)
        }
    }

    private fun buildCandidateEndpoints(device: TvDevice): List<String> {
        val ip = device.ip
        device.port?.let { port ->
            val proto = if (device.useTls || port == 3001) "wss" else "ws"
            val altProto = if (proto == "wss") "ws" else "wss"
            val altPort = if (port == 3001) 3000 else 3001
            return listOf("$proto://$ip:$port", "$altProto://$ip:$altPort")
        }
        return listOf("wss://$ip:3001", "ws://$ip:3000")
    }

    private suspend fun openMainSocket(url: String) {
        val openDeferred = CompletableDeferred<Unit>()
        val request = Request.Builder().url(url).build()

        synchronized(socketLock) {
            mainSocket = httpClient.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        val isCurrent = synchronized(socketLock) { mainSocket === webSocket }
                        if (!isCurrent) {
                            webSocket.cancel()
                            return
                        }
                        openDeferred.complete(Unit)
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val isCurrent = synchronized(socketLock) { mainSocket === webSocket }
                        if (!isCurrent) return
                        handleIncomingMessage(text)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        if (!openDeferred.isCompleted) {
                            openDeferred.completeExceptionally(IllegalStateException("Closed: $reason"))
                        }
                        val isCurrent = synchronized(socketLock) {
                            if (mainSocket === webSocket) {
                                mainSocket = null
                                true
                            } else {
                                false
                            }
                        }
                        if (!isCurrent) return
                        _state.update {
                            if (it.status == ConnectionStatus.ERROR) it
                            else it.copy(
                                status = ConnectionStatus.DISCONNECTED,
                                isPowerOrStandbyHint = false,
                                statusMessage = AppLocaleManager.tr(
                                    ru = "Соединение закрыто",
                                    en = "Connection closed",
                                    fr = "Connexion fermée",
                                    es = "Conexión cerrada",
                                    de = "Verbindung geschlossen",
                                    ar = "تم إغلاق الاتصال",
                                    zhHant = "連線已關閉",
                                    ko = "연결이 종료되었습니다",
                                    ja = "接続が閉じられました"
                                ),
                                pointerSupported = false
                            )
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (!openDeferred.isCompleted) {
                            openDeferred.completeExceptionally(t)
                        }
                        val isCurrent = synchronized(socketLock) {
                            if (mainSocket === webSocket) {
                                mainSocket = null
                                true
                            } else {
                                false
                            }
                        }
                        if (!isCurrent) return
                        registerDeferred?.completeExceptionally(t)
                        _state.update {
                            it.copy(
                                status = ConnectionStatus.ERROR,
                                isPowerOrStandbyHint = false,
                                statusMessage = AppLocaleManager.tr(
                                    ru = "Связь с телевизором прервана",
                                    en = "Connection to TV lost",
                                    fr = "Connexion à la TV perdue",
                                    es = "Se perdió la conexión con el TV",
                                    de = "Verbindung zum TV unterbrochen",
                                    ar = "انقطع الاتصال بالتلفاز",
                                    zhHant = "與電視的連線中斷",
                                    ko = "TV와의 연결이 끊어졌습니다",
                                    ja = "テレビとの接続が切れました"
                                ),
                                pointerSupported = false
                            )
                        }
                    }
                }
            )
        }

        withTimeout(4500L) {
            openDeferred.await()
        }
    }

    private suspend fun performRegistration(savedClientKey: String?): String {
        val regId = "reg_${seq.getAndIncrement()}"
        val deferred = CompletableDeferred<String>()
        registerDeferred = deferred

        val msg = WebOsProtocol.buildRegisterMessage(regId, savedClientKey)
        mainSocket?.send(msg) ?: throw IllegalStateException("WebSocket is not open")

        return withTimeout(45_000L) {
            deferred.await()
        }
    }

    private fun handleIncomingMessage(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val id = json.optString("id")
        val type = json.optString("type")
        val payload = json.optJSONObject("payload") ?: JSONObject()

        if (id.startsWith("reg_")) {
            when (type) {
                "response" -> {
                    if (payload.optString("pairingType") == "PROMPT") {
                        _state.update {
                            it.copy(
                                status = ConnectionStatus.PAIRING_REQUIRED,
                                isPowerOrStandbyHint = false,
                                statusMessage = AppLocaleManager.tr(
                                    ru = "Подтвердите подключение на экране ТВ с помощью родного пульта («Да» / «Принять»)",
                                    en = "Confirm the connection on your TV screen using your TV remote (\"Yes\" / \"Allow\")",
                                    fr = "Confirmez la connexion sur l'écran de la TV avec sa télécommande (« Oui » / « Autoriser »)",
                                    es = "Confirma la conexión en la pantalla del TV con su control remoto (\"Sí\" / \"Permitir\")",
                                    de = "Bestätige die Verbindung auf dem TV-Bildschirm mit der Original-Fernbedienung (\"Ja\" / \"Zulassen\")",
                                    ar = "أكّد الاتصال على شاشة التلفاز باستخدام ريموت التلفاز («نعم» / «سماح»)",
                                    zhHant = "請使用電視遙控器在電視螢幕上確認連線（「是」/「允許」）",
                                    ko = "TV 리모컨을 사용하여 TV 화면에서 연결을 확인하세요(\"예\" / \"허용\")",
                                    ja = "テレビのリモコンを使ってテレビ画面で接続を承認してください（「はい」/「許可」）"
                                )
                            )
                        }
                    }
                    val key = payload.optString("client-key")
                    if (key.isNotBlank()) {
                        registerDeferred?.complete(key)
                    }
                }
                "registered" -> {
                    val key = payload.optString("client-key")
                    if (key.isNotBlank()) {
                        registerDeferred?.complete(key)
                    } else {
                        registerDeferred?.completeExceptionally(
                            IllegalStateException("TV did not return client-key")
                        )
                    }
                }
                "error" -> {
                    registerDeferred?.completeExceptionally(
                        IllegalStateException(json.optString("error", "Pairing rejected"))
                    )
                }
            }
            return
        }

        pendingRequests.remove(id)?.let { deferred ->
            if (type == "error") {
                deferred.completeExceptionally(
                    IllegalStateException(json.optString("error", "SSAP error"))
                )
            } else {
                deferred.complete(payload)
            }
            return
        }

        if (type == "error") {
            Log.d("LgWebOsController", "Subscription $id error: ${json.optString("error")}")
            return
        }

        subscriptions[id]?.invoke(payload)
    }

    fun refreshMediaPlaybackState() {
        scope.launch {
            runCatching {
                val mediaPayload = request("ssap://com.webos.media/getForegroundAppInfo")
                applyMediaPayload(mediaPayload)
            }
        }
    }

    private fun scheduleMediaStateRefresh(delayMs: Long = 600L) {
        mediaRefreshJob?.cancel()
        mediaRefreshJob = scope.launch {
            delay(delayMs)
            runCatching {
                val mediaPayload = request("ssap://com.webos.media/getForegroundAppInfo")
                applyMediaPayload(mediaPayload)
            }
        }
    }

    fun refreshForegroundAndMediaState() {
        scope.launch {
            runCatching {
                val fg = request("ssap://com.webos.applicationManager/getForegroundAppInfo")
                WebOsProtocol.parseForegroundAppId(fg)?.let { appId ->
                    _state.update { it.copy(foregroundAppId = appId) }
                }
            }
            refreshMediaPlaybackState()
        }
    }

    private fun applyMediaPayload(payload: JSONObject) {
        val fgId = _state.value.foregroundAppId
        val playbackState = WebOsProtocol.parseMediaPlaybackState(payload, fgId)
        val playing = playbackState?.let { it == MediaPlaybackState.PLAYING }
        val title = WebOsProtocol.parseMediaTitle(payload, fgId)
        Log.d("LgWebOsController", "Media event: state=$playbackState playing=$playing title=$title payload=$payload")
        if (playbackState != null || title != null) {
            _state.update { current ->
                val isIdle = playbackState == MediaPlaybackState.IDLE
                current.copy(
                    mediaPlaybackState = playbackState ?: current.mediaPlaybackState,
                    isMediaPlaying = playing ?: current.isMediaPlaying,
                    nowPlayingTitle = if (isIdle) null else (title ?: current.nowPlayingTitle),
                    nowPlayingSubtitle = if (isIdle) null else current.nowPlayingSubtitle
                )
            }
        }
    }

    private suspend fun initializeSessionData() {
        // Subscribe to real-time updates first
        subscribe("ssap://com.webos.applicationManager/getForegroundAppInfo") { payload ->
            val appId = WebOsProtocol.parseForegroundAppId(payload)
            if (appId != null) {
                val appChanged = appId != _state.value.foregroundAppId
                val inlinePlayback = WebOsProtocol.parseMediaPlaybackState(payload, appId)
                val inlinePlayState = inlinePlayback?.let { it == MediaPlaybackState.PLAYING }
                val inlineTitle = WebOsProtocol.parseMediaTitle(payload, appId)
                _state.update { current ->
                    current.copy(
                        foregroundAppId = appId,
                        mediaPlaybackState = if (appChanged) inlinePlayback else (inlinePlayback ?: current.mediaPlaybackState),
                        isMediaPlaying = if (appChanged) inlinePlayState else (inlinePlayState ?: current.isMediaPlaying),
                        nowPlayingTitle = if (appChanged) inlineTitle else (inlineTitle ?: current.nowPlayingTitle),
                        nowPlayingSubtitle = if (appChanged) null else current.nowPlayingSubtitle
                    )
                }
                if (appChanged) {
                    refreshMediaPlaybackState()
                }
            }
        }

        subscribe("ssap://com.webos.media/getForegroundAppInfo") { payload ->
            applyMediaPayload(payload)
        }

        subscribe("ssap://audio/getVolume") { payload ->
            WebOsProtocol.parseVolume(payload)?.let { vol ->
                _state.update {
                    it.copy(
                        volume = vol.volume,
                        isMuted = vol.muted,
                        soundOutput = vol.soundOutput ?: it.soundOutput
                    )
                }
            }
        }

        subscribe("ssap://audio/getSoundOutput") { payload ->
            WebOsProtocol.parseSoundOutput(payload)?.let { output ->
                _state.update { it.copy(soundOutput = output) }
            }
        }

        subscribe("ssap://com.webos.service.ime/registerRemoteKeyboard") { payload ->
            WebOsProtocol.parseKeyboardFocus(payload)?.let { focused ->
                _state.update { it.copy(isKeyboardOpen = focused) }
            }
        }

        subscribe("ssap://tv/getCurrentChannel") { payload ->
            WebOsProtocol.parseCurrentChannel(payload)?.let { ch ->
                _state.update { current ->
                    current.copy(
                        currentChannelId = ch.id.ifEmpty { current.currentChannelId },
                        currentChannelNumber = ch.number.ifEmpty { null },
                        currentChannelName = ch.name.ifEmpty { null }
                    )
                }
            }
        }

        // Fetch catalog & initial device info
        val sessionDeviceId = synchronized(deviceLock) { currentDevice?.id }
        refreshCatalog()
        sessionJob?.cancel()
        sessionJob = scope.launch {
            launch {
                runCatching {
                    val res = request("ssap://com.webos.service.networkinput/getPointerInputSocket")
                    val socketPath = res.optString("socketPath")
                    if (socketPath.isNotBlank()) {
                        pointerClient.connect(socketPath)
                    }
                }
            }
            launch {
                var detectedModel: String? = null
                var detectedBrand: String? = null
                var detectedSerial: String? = null
                var detectedReceiver: String? = null

                runCatching {
                    val sysInfo = request("ssap://system/getSystemInfo")
                    val parsed = WebOsProtocol.parseSystemInfo(sysInfo)
                    detectedModel = parsed.modelName
                    detectedBrand = parsed.brandName
                    detectedSerial = parsed.serialNumber
                    detectedReceiver = parsed.receiverType
                }

                var propsSwVersion: String? = null
                runCatching {
                    val keysPayload = JSONObject().put(
                        "keys",
                        JSONArray(
                            listOf(
                                "modelName",
                                "brandName",
                                "manufacturer",
                                "firmwareVersion",
                                "sdkVersion",
                                "boardType"
                            )
                        )
                    )
                    val sysProps = request("ssap://com.webos.service.tv.systemproperty/getSystemInfo", keysPayload)
                    val parsedProps = WebOsProtocol.parseSystemInfo(sysProps)
                    if (detectedModel.isNullOrBlank()) {
                        detectedModel = parsedProps.modelName
                    }
                    detectedBrand = TvBrandFormatter.pickPreferredBrand(detectedBrand, parsedProps.brandName)
                    propsSwVersion = WebOsProtocol.parseSoftwareInfo(sysProps)
                }

                if (!detectedBrand.isNullOrBlank() ||
                    !detectedModel.isNullOrBlank() ||
                    !detectedSerial.isNullOrBlank() ||
                    !detectedReceiver.isNullOrBlank()
                ) {
                    updateDeviceMetadata(
                        rawBrand = detectedBrand,
                        modelName = detectedModel,
                        serialNumber = detectedSerial,
                        receiverType = detectedReceiver,
                        expectedDeviceId = sessionDeviceId
                    )
                }

                val updateSwVersion = runCatching {
                    val swPayload = request("ssap://com.webos.service.update/getCurrentSWInformation")
                    WebOsProtocol.parseSoftwareInfo(swPayload)
                }.getOrNull()
                val resolvedSw = updateSwVersion ?: propsSwVersion
                if (!resolvedSw.isNullOrBlank()) {
                    updateDeviceSwVersion(resolvedSw, sessionDeviceId)
                }
            }
            launch {
                val infoPayload = runCatching {
                    request("ssap://com.webos.service.connectionmanager/getinfo")
                }.getOrNull()
                val statusPayload = runCatching {
                    request("ssap://com.webos.service.connectionmanager/getstatus")
                }.getOrNull()
                val infoMac = infoPayload?.let(WebOsProtocol::parseMacAddress)
                val statusMac = statusPayload?.let(WebOsProtocol::parseMacAddress)
                val mac = infoMac ?: statusMac
                Log.d("LgWebOsController", "Resolved LG MAC=$mac")
                if (!mac.isNullOrBlank()) {
                    updateDeviceMac(mac = mac, expectedDeviceId = sessionDeviceId)
                }
                val wolEnabled = statusPayload?.let(WebOsProtocol::parseWakeOnWifiEnabled)
                val tvNet = statusPayload?.let(WebOsProtocol::parseTvNetworkStatus)
                if (wolEnabled != null || tvNet != null) {
                    _state.update { current ->
                        current.copy(
                            wakeOnWifiEnabled = wolEnabled ?: current.wakeOnWifiEnabled,
                            tvConnectionType = tvNet?.connectionType ?: current.tvConnectionType,
                            tvOnInternet = tvNet?.onInternet ?: current.tvOnInternet
                        )
                    }
                }
            }
        }
    }

    override suspend fun refreshCatalog() {
        scope.launch {
            runCatching {
                val appsPayload = request("ssap://com.webos.applicationManager/listLaunchPoints")
                val apps = WebOsProtocol.parseLaunchPoints(appsPayload)
                _state.update { it.copy(apps = apps) }
            }
        }
        scope.launch {
            runCatching {
                val inputsPayload = request("ssap://tv/getExternalInputList")
                val inputs = WebOsProtocol.parseInputs(inputsPayload)
                _state.update { it.copy(inputs = inputs) }
            }
        }
        scope.launch {
            runCatching {
                val channelsPayload = request("ssap://tv/getChannelList")
                val channels = WebOsProtocol.parseChannels(channelsPayload)
                _state.update { it.copy(channels = channels) }
            }
        }
        scope.launch {
            runCatching {
                val currentPayload = request("ssap://tv/getCurrentChannel")
                WebOsProtocol.parseCurrentChannel(currentPayload)?.let { ch ->
                    _state.update { current ->
                        current.copy(
                            currentChannelId = ch.id.ifEmpty { current.currentChannelId },
                            currentChannelNumber = ch.number.ifEmpty { null },
                            currentChannelName = ch.name.ifEmpty { null }
                        )
                    }
                }
            }
        }
        scope.launch {
            runCatching {
                val fg = request("ssap://com.webos.applicationManager/getForegroundAppInfo")
                WebOsProtocol.parseForegroundAppId(fg)?.let { appId ->
                    _state.update { it.copy(foregroundAppId = appId) }
                }
            }
        }
        scope.launch {
            runCatching {
                val volPayload = request("ssap://audio/getVolume")
                WebOsProtocol.parseVolume(volPayload)?.let { vol ->
                    _state.update {
                        it.copy(
                            volume = vol.volume,
                            isMuted = vol.muted,
                            soundOutput = vol.soundOutput ?: it.soundOutput
                        )
                    }
                }
            }
        }
        scope.launch {
            runCatching {
                val outputPayload = request("ssap://audio/getSoundOutput")
                WebOsProtocol.parseSoundOutput(outputPayload)?.let { output ->
                    _state.update { it.copy(soundOutput = output) }
                }
            }
        }
        refreshMediaPlaybackState()
    }

    override suspend fun sendKey(key: RemoteKey) {
        when (key) {
            RemoteKey.POWER -> runCatching { request("ssap://system/turnOff") }
            RemoteKey.VOLUME_UP -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://audio/volumeUp") }
            }
            RemoteKey.VOLUME_DOWN -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://audio/volumeDown") }
            }
            RemoteKey.MUTE -> {
                if (!sendPointerOrFallback(key)) setMute(!_state.value.isMuted)
            }
            RemoteKey.CHANNEL_UP -> runCatching { request("ssap://tv/channelUp") }
            RemoteKey.CHANNEL_DOWN -> runCatching { request("ssap://tv/channelDown") }
            RemoteKey.PLAY -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://media.controls/play") }
                if (_state.value.mediaPlaybackState == MediaPlaybackState.PAUSED) {
                    _state.update { it.copy(isMediaPlaying = true, mediaPlaybackState = MediaPlaybackState.PLAYING) }
                }
                scheduleMediaStateRefresh()
            }
            RemoteKey.PAUSE -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://media.controls/pause") }
                if (_state.value.mediaPlaybackState == MediaPlaybackState.PLAYING) {
                    _state.update { it.copy(isMediaPlaying = false, mediaPlaybackState = MediaPlaybackState.PAUSED) }
                }
                scheduleMediaStateRefresh()
            }
            RemoteKey.STOP -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://media.controls/stop") }
                if (_state.value.mediaPlaybackState != null || _state.value.isMediaPlaying != null) {
                    _state.update {
                        it.copy(
                            isMediaPlaying = false,
                            mediaPlaybackState = MediaPlaybackState.IDLE,
                            nowPlayingTitle = null,
                            nowPlayingSubtitle = null
                        )
                    }
                }
                scheduleMediaStateRefresh()
            }
            RemoteKey.REWIND -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://media.controls/rewind") }
            }
            RemoteKey.FAST_FORWARD -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://media.controls/fastForward") }
            }
            RemoteKey.NEXT_TRACK -> {
                if (!sendPointerOrFallback(key)) runCatching { request("ssap://media.controls/fastForward") }
            }
            RemoteKey.HOME -> {
                if (!sendPointerOrFallback(key)) launchApp("com.webos.app.home")
            }
            RemoteKey.MENU -> {
                if (!sendPointerOrFallback(key)) launchApp("com.palm.app.settings")
            }
            RemoteKey.SOURCE -> {
                val firstInput = _state.value.inputs.firstOrNull()
                if (firstInput != null) switchInput(firstInput.id)
            }
            RemoteKey.LIVE_TV -> launchApp("com.webos.app.livetv")
            else -> sendPointerOrFallback(key)
        }
    }

    private fun sendPointerOrFallback(key: RemoteKey): Boolean {
        val buttonName = WebOsProtocol.mapPointerButtonName(key) ?: return false
        return pointerClient.sendButton(buttonName)
    }

    override suspend fun launchApp(appId: String) {
        runCatching {
            request("ssap://system.launcher/launch", JSONObject().put("id", appId))
        }
    }

    override suspend fun playYouTubeVideo(videoId: String, playlistId: String?) {
        val cleanId = videoId.trim()
        if (cleanId.isEmpty()) return
        runCatching {
            request(
                "ssap://system.launcher/launch",
                WebOsProtocol.buildYouTubeVideoPayload(cleanId, playlistId)
            )
            scope.launch {
                delay(1200L)
                refreshMediaPlaybackState()
            }
        }
    }

    override suspend fun switchInput(inputId: String) {
        runCatching {
            request("ssap://tv/switchInput", JSONObject().put("inputId", inputId))
        }
    }

    override suspend fun openChannel(channelId: String) {
        runCatching {
            request("ssap://tv/openChannel", JSONObject().put("channelId", channelId))
            _state.update { current ->
                val matched = current.channels.firstOrNull { it.id == channelId }
                current.copy(
                    currentChannelId = channelId,
                    currentChannelNumber = matched?.number?.takeIf { it.isNotBlank() } ?: current.currentChannelNumber,
                    currentChannelName = matched?.name?.takeIf { it.isNotBlank() } ?: current.currentChannelName
                )
            }
        }
    }

    override suspend fun setVolume(volume: Int) {
        val clamped = volume.coerceIn(0, 100)
        runCatching {
            request("ssap://audio/setVolume", JSONObject().put("volume", clamped))
        }
    }

    override suspend fun setMute(mute: Boolean) {
        runCatching {
            request("ssap://audio/setMute", JSONObject().put("mute", mute))
        }
    }

    override suspend fun refreshSoundOutput() {
        runCatching {
            val outputPayload = request("ssap://audio/getSoundOutput")
            WebOsProtocol.parseSoundOutput(outputPayload)?.let { output ->
                _state.update { it.copy(soundOutput = output) }
            }
        }
    }

    override suspend fun setSoundOutput(output: String) {
        val clean = output.trim()
        if (clean.isEmpty()) return
        runCatching {
            request("ssap://audio/changeSoundOutput", JSONObject().put("output", clean))
            _state.update { it.copy(soundOutput = clean) }
            scope.launch {
                delay(250L)
                runCatching {
                    val actual = request("ssap://audio/getSoundOutput")
                    WebOsProtocol.parseSoundOutput(actual)?.let { confirmed ->
                        _state.update { it.copy(soundOutput = confirmed) }
                    }
                }
            }
        }
    }

    override suspend fun setSoundOutputWithFallback(primary: String, fallback: String?) {
        val cleanPrimary = primary.trim()
        val cleanFallback = fallback?.trim()?.takeIf { it.isNotEmpty() && it != cleanPrimary }
        if (cleanPrimary.isEmpty()) return
        if (cleanFallback == null) {
            setSoundOutput(cleanPrimary)
            return
        }
        runCatching {
            request("ssap://audio/changeSoundOutput", JSONObject().put("output", cleanPrimary))
            delay(300L)
            val confirmedPrimary = runCatching {
                val actual = request("ssap://audio/getSoundOutput")
                WebOsProtocol.parseSoundOutput(actual)
            }.getOrNull()
            if (confirmedPrimary != null) {
                _state.update { it.copy(soundOutput = confirmedPrimary) }
            }
            if (confirmedPrimary == cleanPrimary) {
                return
            }
            request("ssap://audio/changeSoundOutput", JSONObject().put("output", cleanFallback))
            delay(300L)
            val confirmedFallback = runCatching {
                val actual = request("ssap://audio/getSoundOutput")
                WebOsProtocol.parseSoundOutput(actual)
            }.getOrNull()
            if (confirmedFallback != null) {
                _state.update { it.copy(soundOutput = confirmedFallback) }
            }
        }
    }

    override suspend fun sendText(text: String, replace: Boolean) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        runCatching {
            request(
                "ssap://com.webos.service.ime/insertText",
                JSONObject()
                    .put("text", clean)
                    .put("replace", if (replace) 1 else 0)
            )
            delay(180L)
            request("ssap://com.webos.service.ime/sendEnterKey")
        }
    }

    override suspend fun deleteCharacters(count: Int) {
        runCatching {
            request("ssap://com.webos.service.ime/deleteCharacters", JSONObject().put("count", count))
        }
    }

    override suspend fun movePointer(dx: Int, dy: Int) {
        pointerClient.move(dx, dy)
    }

    override suspend fun clickPointer() {
        pointerClient.click()
    }

    override suspend fun scrollPointer(dx: Int, dy: Int) {
        pointerClient.scroll(dx, dy)
    }

    override suspend fun showToast(message: String) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        runCatching {
            request(
                "ssap://system.notifications/createToast",
                JSONObject().put("message", clean)
            )
        }
    }

    override suspend fun openUrlInBrowser(url: String) {
        val clean = url.trim()
        if (clean.isEmpty()) return
        runCatching {
            request(
                "ssap://system.launcher/launch",
                WebOsProtocol.buildBrowserUrlPayload(clean)
            )
        }
    }

    override suspend fun openStoreApp(appId: String) {
        val clean = appId.trim()
        if (clean.isEmpty()) return
        runCatching {
            request(
                "ssap://system.launcher/launch",
                WebOsProtocol.buildStoreLaunchPayload(clean)
            )
        }
    }

    override suspend fun getSystemSettings(
        category: String,
        keys: List<String>
    ): Map<String, String>? {
        return runCatching {
            val payload = JSONObject().put("category", category)
            if (keys.isNotEmpty()) {
                payload.put("keys", JSONArray(keys))
            }
            val response = request("ssap://settings/getSystemSettings", payload)
            WebOsProtocol.parseSystemSettings(response)
        }.getOrNull()
    }

    override suspend fun setSystemSettings(
        category: String,
        settings: Map<String, Any>
    ): Boolean {
        return runCatching {
            val settingsJson = JSONObject()
            settings.forEach { (k, v) -> settingsJson.put(k, v) }
            val payload = JSONObject()
                .put("category", category)
                .put("settings", settingsJson)
            val response = request("ssap://settings/setSystemSettings", payload)
            !response.has("returnValue") || response.optBoolean("returnValue", true)
        }.getOrDefault(false)
    }

    override suspend fun turnOffAndConfirm(): Boolean {
        return runCatching {
            val response = request("ssap://system/turnOff")
            !response.has("returnValue") || response.optBoolean("returnValue", true)
        }.getOrDefault(false)
    }

    override suspend fun setNativeSleepTimer(minutes: Int?): Boolean {
        val allowedMinutes = setOf(10, 20, 30, 60, 90, 120, 180, 240)
        val targetValue = when {
            minutes == null -> "off"
            minutes in allowedMinutes -> minutes.toString()
            else -> return false
        }
        val wrote = setSystemSettings("time", mapOf("sleepTimer" to targetValue))
        if (!wrote) return false
        val verified = getSystemSettings("time", listOf("sleepTimer"))?.get("sleepTimer")
        return verified != null && verified.equals(targetValue, ignoreCase = true)
    }

    private suspend fun request(
        uri: String,
        payload: JSONObject = JSONObject(),
        timeoutMs: Long = 5000L
    ): JSONObject {
        val id = "req_${seq.getAndIncrement()}"
        val deferred = CompletableDeferred<JSONObject>()
        pendingRequests[id] = deferred

        val sent = mainSocket?.send(WebOsProtocol.buildRequestMessage(id, uri, payload)) ?: false
        if (!sent) {
            pendingRequests.remove(id)
            throw IllegalStateException("TV socket is disconnected")
        }

        return try {
            withTimeout(timeoutMs) { deferred.await() }
        } finally {
            pendingRequests.remove(id)
        }
    }

    private fun subscribe(uri: String, onEvent: (JSONObject) -> Unit): String {
        val id = "sub_${seq.getAndIncrement()}"
        subscriptions[id] = onEvent
        mainSocket?.send(WebOsProtocol.buildRequestMessage(id, uri, JSONObject(), type = "subscribe"))
        return id
    }
}
