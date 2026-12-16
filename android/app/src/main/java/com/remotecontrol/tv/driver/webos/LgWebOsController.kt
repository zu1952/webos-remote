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
                    kk = "${device.name} құрылғысына қосылу сәтсіз аяқталды. ТД қосулы екенін және бір Wi-Fi желісінде екенін тексеріңіз.",
                    ky = "${device.name} түзмөгүнө туташуу мүмкүн болгон жок. ТВ күйүп турганын жана бир Wi-Fi тармагында экенин текшериңиз.",
                    uz = "${device.name} ga ulanib bölmadi. TV yoqilganligini va bir xil Wi-Fi tarmoğida ekanligini tekşiring."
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
                kk = "${device.name} (${device.ip}) құрылғысына қосылуда...",
                ky = "${device.name} (${device.ip}) түзмөгүнө туташууда...",
                uz = "${device.name} (${device.ip}) ga ulanmoqda..."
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
                            kk = "ТД (${device.ip}) қауіпсіздік сертификаты өзгерді. Қайта қосылу үшін «Жаңа сертификатқа сену» түймесін басыңыз.",
                            ky = "ТВ (${device.ip}) коопсуздук сертификаты өзгөрдү. Кайра туташуу үчүн «Жаңы сертификатка ишенүү» баскычын басыңыз.",
                            uz = "TV (${device.ip}) xavfsizlik sertifikati özgardi. Qayta ulaniş uçun «Yangi sertifikatga işoniş» tugmasini bosing."
                        )
                    } else {
                        AppLocaleManager.tr(
                            ru = "Не удалось подключиться к ${device.name}. Проверьте, что ТВ включён и находится в той же Wi-Fi сети.",
                            en = "Failed to connect to ${device.name}. Make sure the TV is on and on the same Wi-Fi network.",
                            kk = "${device.name} құрылғысына қосылу сәтсіз аяқталды. ТД қосулы екенін және бір Wi-Fi желісінде екенін тексеріңіз.",
                            ky = "${device.name} түзмөгүнө туташуу мүмкүн болгон жок. ТВ күйүп турганын жана бир Wi-Fi тармагында экенин текшериңиз.",
                            uz = "${device.name} ga ulanib bölmadi. TV yoqilganligini va bir xil Wi-Fi tarmoğida ekanligini tekşiring."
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
                        kk = "Қосылды (${connectedUrl})",
                        ky = "Туташты (${connectedUrl})",
                        uz = "Ulandi (${connectedUrl})"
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
                kk = "ТД-да растауды күту уақыты аяқталды",
                ky = "ТВда ырастоону күтүү убактысы аяктады",
                uz = "TVda tasdiqlaşni kutiş vaqti tugadi"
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
                kk = "Жұптау сұранысы теледидарда қабылданбады",
                ky = "Жуптоо суранычы сыналгыда четке кагылды",
                uz = "Ulaş sörovi televizorda rad etildi"
            )
        }
        if (msg.contains("certificate pin mismatch", ignoreCase = true)) {
            return AppLocaleManager.tr(
                ru = "Сертификат ТВ изменился. Удалите ТВ из списка и подключитесь заново.",
                en = "TV certificate changed. Remove the TV from the list and connect again.",
                kk = "ТД сертификаты өзгерді. ТД-ны тізімнен өшіріп, қайта қосылыңыз.",
                ky = "ТВ сертификаты өзгөрдү. ТВны тизмеден өчүрүп, кайра туташыңыз.",
                uz = "TV sertifikati özgardi. TVni röyxatdan öçirib, qayta ulaning."
            )
        }
        return AppLocaleManager.tr(
            ru = "Ошибка сопряжения с телевизором",
            en = "TV pairing error",
            kk = "Теледидармен жұптау қатесі",
            ky = "Сыналгы менен жупташтыруу катасы",
            uz = "Televizor bilan boğlaş xatosi"
        )
    }

    override suspend fun wake(device: TvDevice) {
        val mac = device.macAddress?.takeIf { it.isNotBlank() }
        val activeIr = irTransmitter?.takeIf { it.hasIrEmitter() }
        val hasIr = activeIr != null

        val wifiWakeMsg = AppLocaleManager.tr(
            ru = "Включение по Wi-Fi (Wake-on-LAN)...",
            en = "Waking via Wi-Fi (Wake-on-LAN)...",
            kk = "Wi-Fi арқылы қосу (Wake-on-LAN)...",
            ky = "Wi-Fi аркылуу күйгүзүү (Wake-on-LAN)...",
            uz = "Wi-Fi orqali yoqiş (Wake-on-LAN)..."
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
                    kk = "Wi-Fi жауап бермеді — ИК-портты тексереміз (1/2)...",
                    ky = "Wi-Fi жооп берген жок — ИК-портту колдонобуз (1/2)...",
                    uz = "Wi-Fi javob bermadi — IQ-portni sinaymiz (1/2)..."
                )
            } else {
                AppLocaleManager.tr(
                    ru = "Отправка ИК-сигнала включения (1/2)...",
                    en = "Sending IR power-on signal (1/2)...",
                    kk = "Қосу ИК-сигналын жіберу (1/2)...",
                    ky = "Күйгүзүү ИК-сигналын жөнөтүү (1/2)...",
                    uz = "Yoqiş IQ-signalini yuboriş (1/2)..."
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
                kk = "Қуат ИК-сигналын жіберу (2/2)...",
                ky = "Кубат ИК-сигналын жөнөтүү (2/2)...",
                uz = "Quvvat IQ-signalini yuboriş (2/2)..."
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
                kk = "ТД Wi-Fi (WoL) және ИК-порт арқылы қосылмады. ТД-дағы «Wi-Fi арқылы қосу» баптауын тексеріңіз немесе телефонның ИК-портын теледидарға бағыттаңыз.",
                ky = "ТВ Wi-Fi (WoL) жана ИК-порт аркылуу күйгөн жок. ТВдан «Wi-Fi аркылуу күйгүзүү» опциясын текшериңиз же телефондун ИК-портун сыналгыга багыттаңыз.",
                uz = "TV Wi-Fi (WoL) va IQ-port orqali yoqilmadi. TVda \"Wi-Fi orqali yoqiş\" bandini tekşiring yoki telefonning IQ-portini televizorga qarating."
            )
            mac == null && hasIr -> AppLocaleManager.tr(
                ru = "ИК-сигнал отправлен (MAC для Wi-Fi WoL не сохранён). Направьте ИК-порт телефона на ТВ или подключитесь один раз при включённом ТВ для сохранения MAC.",
                en = "IR signal sent (MAC for Wi-Fi WoL is not saved). Point the IR blaster at the TV or connect once while the TV is on to save its MAC.",
                kk = "ИК-сигнал жіберілді (Wi-Fi WoL үшін MAC сақталмаған). ИК-портты ТД-ға бағыттаңыз немесе MAC сақтау үшін ТД қосулы кезде бір рет қосылыңыз.",
                ky = "ИК-сигнал жөнөтүлдү (Wi-Fi WoL үчүн MAC сакталган эмес). ИК-портту ТВга багыттаңыз же MAC сактоо үчүн ТВ күйүп турганда бир жолу туташыңыз.",
                uz = "IQ-signal yuborildi (Wi-Fi WoL uçun MAC saqlanmagan). IQ-portni TVga qarating yoki MACni saqlaş uçun TV yoqiq paytda bir marta ulaning."
            )
            mac != null -> AppLocaleManager.tr(
                ru = "Сигнал Wi-Fi (WoL) отправлен (ИК-порта на телефоне нет). Проверьте опцию «Включение по Wi-Fi / Mobile TV On» на ТВ.",
                en = "Wi-Fi (WoL) signal sent (this phone has no IR blaster). Make sure \"Turn On via Wi-Fi / Mobile TV On\" is enabled on the TV.",
                kk = "Wi-Fi (WoL) сигналы жіберілді (телефонда ИК-порт жоқ). ТД-да «Wi-Fi / Mobile TV On арқылы қосу» қосулы екенін тексеріңіз.",
                ky = "Wi-Fi (WoL) сигналы жөнөтүлдү (телефондо ИК-порт жок). ТВда «Wi-Fi / Mobile TV On аркылуу күйгүзүү» күйүк экенин текшериңиз.",
                uz = "Wi-Fi (WoL) signali yuborildi (telefonda IQ-port yöq). TVda \"Wi-Fi / Mobile TV On orqali yoqiş\" yoqilganligini tekşiring."
            )
            else -> AppLocaleManager.tr(
                ru = "MAC-адрес ТВ не сохранён, а ИК-порт на телефоне отсутствует. Включите ТВ один раз и подключитесь, либо укажите MAC в настройках устройства.",
                en = "TV MAC address is not saved and this phone has no IR blaster. Turn the TV on and connect once, or enter its MAC address manually.",
                kk = "ТД MAC мекенжайы сақталмаған және телефонда ИК-порт жоқ. ТД-ны бір рет қосып байланысыңыз немесе MAC мекенжайын құрылғы баптауына енгізіңіз.",
                ky = "ТВнын MAC дареги сакталган эмес жана телефондо ИК-порт жок. ТВны бир жолу күйгүзүп туташыңыз же түзмөктүн жөндөөлөрүнө MAC киргизиңиз.",
                uz = "TV MAC manzili saqlanmagan va telefonda IQ-port mavjud emas. TVni bir marta yoqib ulaning yoki qurilma sozlamalarida MAC manzilini kiriting."
            )
        }

        _state.update {
            it.copy(
                device = device,
                status = ConnectionStatus.ERROR,
                statusMessage = finalMessage,
                isPowerOrStandbyHint = true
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
                                    kk = "Байланыс жабылды",
                                    ky = "Байланыш жабылды",
                                    uz = "Aloqa yopildi"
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
                                    kk = "Теледидармен байланыс үзілді",
                                    ky = "Сыналгы менен байланыш үзүлдү",
                                    uz = "Televizor bilan aloqa uzildi"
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
                                    kk = "Теледидар экранындағы қосылуды ТД-ның өз пультімен растаңыз («Иә» / «Қабылдау»)",
                                    ky = "Сыналгы экранындагы туташууну ТВнын өз пульту менен ырастаңыз («Ооба» / «Кабыл алуу»)",
                                    uz = "Televizor ekranidagi ulanişni TVning öz pulti bilan tasdiqlang («Ha» / «Ruxsat beriş»)"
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
