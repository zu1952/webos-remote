package com.remotecontrol.tv.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.remotecontrol.tv.core.brand.BrandConfig
import com.remotecontrol.tv.core.controller.TvController
import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.monetization.BillingManager
import com.remotecontrol.tv.core.monetization.BillingPlan
import com.remotecontrol.tv.core.monetization.EntitlementState
import com.remotecontrol.tv.core.model.AudioOutputPreset
import com.remotecontrol.tv.core.model.AudioPresetIcon
import com.remotecontrol.tv.core.model.AudioPresetLogic
import com.remotecontrol.tv.core.model.AudioPresetTemplate
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.model.ControlMode
import com.remotecontrol.tv.core.model.MediaPlaybackState
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.SearchInputMode
import com.remotecontrol.tv.core.model.TvBrandFormatter
import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.core.model.TvFormFactor
import com.remotecontrol.tv.core.model.TvPlatform
import com.remotecontrol.tv.core.model.TvState
import com.remotecontrol.tv.core.profile.AppProfileCategory
import com.remotecontrol.tv.core.profile.AppProfileRegistry
import com.remotecontrol.tv.core.profile.SessionModeResolver
import com.remotecontrol.tv.core.storage.PairingStore
import com.remotecontrol.tv.driver.ir.AndroidIrBlaster
import com.remotecontrol.tv.driver.webos.LgWebOsController
import com.remotecontrol.tv.network.NetworkDiagnostics
import com.remotecontrol.tv.network.NetworkDiagnosticsReport
import com.remotecontrol.tv.network.PassiveOtherTvDetector
import com.remotecontrol.tv.network.ScreenTestPattern
import com.remotecontrol.tv.network.ScreenTestServer
import com.remotecontrol.tv.network.SsdpDiscovery
import com.remotecontrol.tv.network.YouTubeLoungeClient
import com.remotecontrol.tv.network.YouTubeSearchClient
import com.remotecontrol.tv.network.YouTubeVideoItem
import com.remotecontrol.tv.service.RemoteKeepAliveService
import com.remotecontrol.tv.service.SleepTimerManager
import com.remotecontrol.tv.service.SleepTimerMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class YouTubeSearchUiState(
    val visible: Boolean = false,
    val query: String = "",
    val results: List<YouTubeVideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val canQueueToTv: Boolean = false
)

data class YouTubeQueueUiState(
    val visible: Boolean = false,
    val queueTitle: String? = null,
    val currentVideoId: String? = null,
    val upNextVideoId: String? = null,
    val items: List<YouTubeVideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val needsTvCode: Boolean = false,
    val isPairingTvCode: Boolean = false,
    val pairingError: String? = null,
    val canEdit: Boolean = false,
    val actionError: String? = null
)

data class MainUiState(
    val tvState: TvState = TvState(),
    val discoveredDevices: List<TvDevice> = emptyList(),
    val savedDevices: List<TvDevice> = emptyList(),
    val activeDevice: TvDevice? = null,
    val isScanning: Boolean = false,
    val scanMessage: String? = null,
    val controlMode: ControlMode = ControlMode.CLASSIC_REMOTE,
    val autoSwitchMode: Boolean = true,
    val keyboardSheetVisible: Boolean = false,
    val isReconnecting: Boolean = false,
    val youtubeSearch: YouTubeSearchUiState = YouTubeSearchUiState(),
    val youtubeQueue: YouTubeQueueUiState = YouTubeQueueUiState(),
    val pressedVolumeKey: RemoteKey? = null,
    val mediaPlaybackState: MediaPlaybackState = MediaPlaybackState.IDLE,
    val isMediaPlaying: Boolean = false,
    val isMediaPaused: Boolean = false,
    val nowPlayingTitle: String? = null,
    val nowPlayingSubtitle: String? = null,
    val roomSoundOutput: String = PairingStore.DEFAULT_ROOM_SOUND_OUTPUT,
    val personalSoundOutput: String = PairingStore.DEFAULT_PERSONAL_SOUND_OUTPUT,
    val audioPresets: List<AudioOutputPreset> = AudioPresetLogic.defaultPresets(),
    val soundOutputDialogVisible: Boolean = false,
    val searchInputMode: SearchInputMode = SearchInputMode.VOICE,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val showSplash: Boolean = true,
    val detectedBrand: String? = null,
    val hasIrBlaster: Boolean = false,
    val detectedGoogleTvNames: List<String> = emptyList(),
    val touchpadSensitivity: Float = PairingStore.DEFAULT_TOUCHPAD_SENSITIVITY,
    val diagnosticsReport: NetworkDiagnosticsReport? = null,
    val isRunningDiagnostics: Boolean = false,
    val supportSheetVisible: Boolean = false,
    val utilitiesSheetVisible: Boolean = false,
    val sleepTimerRemainingSec: Int? = null,
    val sleepTimerMode: SleepTimerMode? = null,
    val screenTestStatus: String? = null,
    val activeScreenTestPattern: ScreenTestPattern? = null,
    val wolGuideDismissed: Boolean = false,
    val showDevicePicker: Boolean = false,
    val entitlement: EntitlementState = EntitlementState(),
    val paywallVisible: Boolean = false,
    val paywallShowAllPlans: Boolean = false,
    val lifetimeCancelReminderVisible: Boolean = false,
    val keepScreenAwake: Boolean = false,
    val backgroundKeepAlive: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val pairingStore = PairingStore(application)
    private val ssdpDiscovery = SsdpDiscovery(application)
    private val irBlaster = AndroidIrBlaster(application)
    private val hasIrBlasterAvailable = irBlaster.hasIrEmitter()
    private val lgWebOsController = LgWebOsController(
        pairingStore = pairingStore,
        irTransmitter = irBlaster
    )
    private val activeTvState: StateFlow<TvState> = lgWebOsController.state

    private fun activeController(): TvController = lgWebOsController

    private val initialSavedDevice = pairingStore.getSavedDevices().firstOrNull()
    private val initialDeviceId = initialSavedDevice?.id ?: "default"

    private val discoveredDevices = MutableStateFlow<List<TvDevice>>(emptyList())
    private val savedDevices = MutableStateFlow(pairingStore.getSavedDevices())
    private val activeDevice = MutableStateFlow<TvDevice?>(initialSavedDevice)
    private val isScanning = MutableStateFlow(false)
    private val scanMessage = MutableStateFlow<String?>(null)
    private val detectedGoogleTvNames = MutableStateFlow<List<String>>(emptyList())
    private val controlMode = MutableStateFlow(
        SessionModeResolver.initialModeBeforeConnect(
            savedMode = pairingStore.getLastControlMode(initialDeviceId)
        )
    )
    private val autoSwitchMode = MutableStateFlow(true)
    private val keyboardSheetVisible = MutableStateFlow(false)
    private val isReconnecting = MutableStateFlow(false)
    private val youtubeSearchState = MutableStateFlow(YouTubeSearchUiState())
    private val youtubeQueueState = MutableStateFlow(YouTubeQueueUiState())
    private val pressedVolumeKey = MutableStateFlow<RemoteKey?>(null)
    private val localMediaPlaybackState = MutableStateFlow(MediaPlaybackState.IDLE)
    private val localNowPlaying = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val roomSoundOutput = MutableStateFlow(pairingStore.getRoomSoundOutput(initialDeviceId))
    private val personalSoundOutput = MutableStateFlow(pairingStore.getPersonalSoundOutput(initialDeviceId))
    private val audioPresets = MutableStateFlow(pairingStore.getAudioPresets(initialDeviceId))
    private val soundOutputDialogVisible = MutableStateFlow(false)
    private val searchInputMode = MutableStateFlow(pairingStore.getSearchInputMode())
    private val appLanguage = MutableStateFlow(pairingStore.getAppLanguage())
    private val showSplash = MutableStateFlow(true)
    private val touchpadSensitivity = MutableStateFlow(pairingStore.getTouchpadSensitivity())
    private val diagnosticsReport = MutableStateFlow<NetworkDiagnosticsReport?>(null)
    private val isRunningDiagnostics = MutableStateFlow(false)
    private val supportSheetVisible = MutableStateFlow(false)
    private val utilitiesSheetVisible = MutableStateFlow(false)
    private val screenTestStatus = MutableStateFlow<String?>(null)
    private val activeScreenTestPattern = MutableStateFlow<ScreenTestPattern?>(null)
    private var screenTestBrowserSeen: Boolean = false
    private val wolGuideDismissed = MutableStateFlow(pairingStore.isWolGuideDismissed())
    private val showDevicePicker = MutableStateFlow(false)
    private val billingManager = BillingManager(application, pairingStore)
    private val paywallVisible = MutableStateFlow(!pairingStore.isPaywallOnboardingShown() && !billingManager.entitlement.value.hasProAccess)
    private val paywallShowAllPlans = MutableStateFlow(false)
    private val keepScreenAwake = MutableStateFlow(pairingStore.getKeepScreenAwake())
    private val backgroundKeepAlive = MutableStateFlow(pairingStore.getBackgroundKeepAlive())
    private val screenTestServer = ScreenTestServer()

    private var sleepTimerTickJob: Job? = null
    private var connectionJob: Job? = null
    private var youtubeSearchJob: Job? = null

    private var lastAutoSwitchedAppId: String? = null
    private var lastTvKeyboardOpen: Boolean = false
    private var pendingSessionRestore: Boolean = false
    private var lastPlaybackAppId: String? = null
    private var lastConnectedDevice: TvDevice? = pairingStore.getSavedDevices().firstOrNull()
    private var userDisconnected: Boolean = false
    private var pendingText: String? = null
    private var pendingYouTubeVideoId: String? = null
    private var volumeHighlightJob: Job? = null
    private var youtubeLoungeJob: Job? = null
    private var youtubeLoungeKey: String? = null
    private var youtubeLoungeDeviceId: String? = null
    private var currentYoutubeVideoId: String? = null
    private var currentYoutubeListId: String? = null
    private var currentYoutubeQueueIds: List<String> = emptyList()
    private var currentYoutubeUpNextId: String? = null
    private var youtubeQueueLoadJob: Job? = null
    private var lastLocalQueueMutationAtMs: Long = 0L

    private val discoveryBundle = combine(
        discoveredDevices,
        savedDevices,
        activeDevice,
        isScanning,
        scanMessage
    ) { discovered, saved, active, scanning, msg ->
        DiscoverySlice(discovered, saved, active, scanning, msg)
    }

    private val youtubeBundle = combine(
        youtubeSearchState,
        youtubeQueueState
    ) { ytSearch, ytQueue ->
        ytSearch to ytQueue
    }

    private val reconnectingBundle = combine(
        isReconnecting,
        showSplash
    ) { rec, splash ->
        rec to splash
    }

    private val modeBundle = combine(
        controlMode,
        autoSwitchMode,
        keyboardSheetVisible,
        reconnectingBundle,
        youtubeBundle
    ) { mode, autoSwitch, kbVisible, recPair, ytPair ->
        ModeSlice(mode, autoSwitch, kbVisible, recPair.first, recPair.second, ytPair.first, ytPair.second)
    }

    private val supportBundle = combine(
        detectedGoogleTvNames,
        touchpadSensitivity,
        diagnosticsReport,
        isRunningDiagnostics,
        supportSheetVisible
    ) { gtvNames, sensitivity, diagReport, diagRunning, sheetOpen ->
        SupportSlice(gtvNames, sensitivity, diagReport, diagRunning, sheetOpen)
    }

    private val prefsBundle = combine(
        roomSoundOutput,
        personalSoundOutput,
        audioPresets,
        soundOutputDialogVisible,
        combine(searchInputMode, appLanguage) { inputMode, lang -> inputMode to lang }
    ) { roomOut, personalOut, presets, dialogVisible, (inputMode, lang) ->
        AudioAndInputSlice(roomOut, personalOut, presets, dialogVisible, inputMode, lang)
    }

    private val controlsBundle = combine(
        pressedVolumeKey,
        localMediaPlaybackState,
        localNowPlaying,
        prefsBundle
    ) { key, playbackState, nowPlaying, audioInput ->
        ControlsSlice(
            pressedKey = key,
            playbackState = playbackState,
            title = nowPlaying.first,
            subtitle = nowPlaying.second,
            audioAndInput = audioInput
        )
    }

    private val utilitiesBundle = combine(
        utilitiesSheetVisible,
        SleepTimerManager.state,
        screenTestStatus,
        activeScreenTestPattern,
        combine(wolGuideDismissed, showDevicePicker) { wol, picker -> wol to picker }
    ) { sheetOpen, timerSnapshot, testMsg, activePattern, flags ->
        UtilitiesSlice(sheetOpen, timerSnapshot.remainingSec, timerSnapshot.mode, testMsg, activePattern, flags.first, flags.second)
    }

    private val monetizationBundle = combine(
        billingManager.entitlement,
        paywallVisible,
        paywallShowAllPlans,
        billingManager.lifetimeCancelReminder,
        combine(keepScreenAwake, backgroundKeepAlive) { a, b -> a to b }
    ) { ent, pwVisible, pwAll, ltReminder, flags ->
        MonetizationSlice(ent, pwVisible, pwAll, ltReminder, flags.first, flags.second)
    }

    private val sessionExtrasBundle = combine(
        supportBundle,
        utilitiesBundle,
        monetizationBundle
    ) { support, utilities, monetization ->
        Triple(support, utilities, monetization)
    }

    val uiState: StateFlow<MainUiState> = combine(
        activeTvState,
        discoveryBundle,
        modeBundle,
        controlsBundle,
        sessionExtrasBundle
    ) { tv, disc, mode, controls, extrasTriple ->
        val support = extrasTriple.first
        val utilities = extrasTriple.second
        val mon = extrasTriple.third
        val resolvedBrand = BrandConfig.brandName.takeIf { it.isNotBlank() }
            ?: tv.device?.brand?.takeIf { it.isNotBlank() }
            ?: disc.active?.brand?.takeIf { it.isNotBlank() }
            ?: disc.saved.firstOrNull { !it.brand.isNullOrBlank() }?.brand
            ?: disc.discovered.firstOrNull { !it.brand.isNullOrBlank() }?.brand

        val resolvedPlaybackState = tv.mediaPlaybackState ?: controls.playbackState

        MainUiState(
            tvState = tv,
            discoveredDevices = disc.discovered,
            savedDevices = disc.saved,
            activeDevice = disc.active,
            isScanning = disc.scanning,
            scanMessage = disc.message,
            controlMode = mode.mode,
            autoSwitchMode = mode.autoSwitch,
            keyboardSheetVisible = mode.kbVisible,
            isReconnecting = mode.reconnecting,
            youtubeSearch = mode.ytSearch,
            youtubeQueue = mode.ytQueue,
            pressedVolumeKey = controls.pressedKey,
            mediaPlaybackState = resolvedPlaybackState,
            isMediaPlaying = resolvedPlaybackState == MediaPlaybackState.PLAYING,
            isMediaPaused = resolvedPlaybackState == MediaPlaybackState.PAUSED,
            nowPlayingTitle = tv.nowPlayingTitle ?: controls.title,
            nowPlayingSubtitle = tv.nowPlayingSubtitle ?: controls.subtitle,
            roomSoundOutput = controls.audioAndInput.roomSoundOutput,
            personalSoundOutput = controls.audioAndInput.personalSoundOutput,
            audioPresets = controls.audioAndInput.audioPresets,
            soundOutputDialogVisible = controls.audioAndInput.soundOutputDialogVisible,
            searchInputMode = controls.audioAndInput.searchInputMode,
            appLanguage = controls.audioAndInput.appLanguage,
            showSplash = mode.showSplash,
            detectedBrand = resolvedBrand,
            hasIrBlaster = hasIrBlasterAvailable,
            detectedGoogleTvNames = support.detectedGoogleTvNames,
            touchpadSensitivity = support.touchpadSensitivity,
            diagnosticsReport = support.diagnosticsReport,
            isRunningDiagnostics = support.isRunningDiagnostics,
            supportSheetVisible = support.supportSheetVisible,
            utilitiesSheetVisible = utilities.utilitiesSheetVisible,
            sleepTimerRemainingSec = utilities.sleepTimerRemainingSec,
            sleepTimerMode = utilities.sleepTimerMode,
            screenTestStatus = utilities.screenTestStatus,
            activeScreenTestPattern = utilities.activeScreenTestPattern,
            wolGuideDismissed = utilities.wolGuideDismissed,
            showDevicePicker = utilities.showDevicePicker,
            entitlement = mon.entitlement,
            paywallVisible = mon.paywallVisible,
            paywallShowAllPlans = mon.paywallShowAllPlans,
            lifetimeCancelReminderVisible = mon.lifetimeCancelReminderVisible,
            keepScreenAwake = mon.keepScreenAwake,
            backgroundKeepAlive = mon.backgroundKeepAlive
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(
            savedDevices = pairingStore.getSavedDevices(),
            activeDevice = initialSavedDevice,
            controlMode = controlMode.value,
            roomSoundOutput = roomSoundOutput.value,
            personalSoundOutput = personalSoundOutput.value,
            searchInputMode = searchInputMode.value,
            appLanguage = appLanguage.value,
            showSplash = showSplash.value,
            detectedBrand = BrandConfig.brandName.takeIf { it.isNotBlank() } ?: initialSavedDevice?.brand,
            hasIrBlaster = hasIrBlasterAvailable,
            touchpadSensitivity = touchpadSensitivity.value,
            wolGuideDismissed = wolGuideDismissed.value,
            entitlement = billingManager.entitlement.value,
            paywallVisible = paywallVisible.value,
            keepScreenAwake = keepScreenAwake.value,
            backgroundKeepAlive = backgroundKeepAlive.value
        )
    )

    init {
        AppLocaleManager.updateCurrent(appLanguage.value)
        billingManager.startConnection()
        RemoteKeepAliveService.onPlayPauseAction = { toggleMediaPlayPause() }
        RemoteKeepAliveService.onNextAction = { nextVideo() }
        viewModelScope.launch {
            uiState.collect { st ->
                syncKeepAliveService(st)
            }
        }
        SleepTimerManager.activeTurnOffProvider = { targetDeviceId ->
            val tv = activeTvState.value
            val currentId = tv.device?.id
            if (tv.status == ConnectionStatus.CONNECTED && (currentId == null || currentId == targetDeviceId)) {
                activeController().turnOffAndConfirm()
            } else {
                false
            }
        }
        SleepTimerManager.activeToastProvider = { targetDeviceId, msg ->
            val tv = activeTvState.value
            val currentId = tv.device?.id
            if (tv.status == ConnectionStatus.CONNECTED && (currentId == null || currentId == targetDeviceId)) {
                activeController().showToast(msg)
                true
            } else {
                false
            }
        }
        val restoredTimer = SleepTimerManager.restoreFromStore(getApplication())
        if (restoredTimer.remainingSec != null && restoredTimer.endAtEpochMs != null) {
            startSleepTimerUiTicker(
                endAtEpochMs = restoredTimer.endAtEpochMs,
                mode = restoredTimer.mode,
                deviceId = restoredTimer.deviceId ?: initialDeviceId
            )
        }
        observeTvContext()
        runNetworkDiagnostics()
        scanDevices()
        savedDevices.value.firstOrNull()?.let { saved ->
            isReconnecting.value = true
            connect(saved)
            if (saved.platform == TvPlatform.LG_WEBOS &&
                (saved.brand.isNullOrBlank() || saved.brand.equals("LG", ignoreCase = true))
            ) {
                viewModelScope.launch {
                    val info = YouTubeLoungeClient.fetchDialDeviceInfo(getApplication(), saved.ip)
                    if (info != null) {
                        applyBrandForIp(saved.ip, info.brand, info.model)
                    }
                }
            }
        }
        viewModelScope.launch {
            if (!BrandConfig.brandName.isBlank() || !initialSavedDevice?.brand.isNullOrBlank()) {
                delay(1450L)
                showSplash.value = false
            } else {
                var elapsed = 0L
                var brandAppearedAt: Long? = null
                while (elapsed < 2800L) {
                    val currentBrand = activeTvState.value.device?.brand?.takeIf { it.isNotBlank() }
                        ?: activeDevice.value?.brand?.takeIf { it.isNotBlank() }
                        ?: savedDevices.value.firstOrNull { !it.brand.isNullOrBlank() }?.brand
                        ?: discoveredDevices.value.firstOrNull { !it.brand.isNullOrBlank() }?.brand

                    if (currentBrand != null && brandAppearedAt == null) {
                        brandAppearedAt = elapsed
                    }
                    if (brandAppearedAt != null && elapsed >= 1550L && (elapsed - brandAppearedAt) >= 850L) {
                        break
                    }
                    if (brandAppearedAt == null && !isScanning.value && elapsed >= 1650L) {
                        break
                    }
                    delay(100L)
                    elapsed += 100L
                }
                showSplash.value = false
            }
        }
    }

    private fun observeTvContext() {
        viewModelScope.launch {
            activeTvState.collect { tv ->
                savedDevices.value = pairingStore.getSavedDevices()
                if (tv.device != null && !userDisconnected) {
                    activeDevice.value = tv.device
                }

                when (tv.status) {
                    ConnectionStatus.CONNECTED -> {
                        isReconnecting.value = false
                        userDisconnected = false
                        tv.device?.let {
                            if (lastConnectedDevice?.id != it.id) {
                                loadSoundOutputRoles(it.id)
                            }
                            lastConnectedDevice = it
                            activeDevice.value = it
                        }
                        if (tv.wakeOnWifiEnabled == true && !wolGuideDismissed.value) {
                            dismissWolGuide()
                        }
                        val queued = pendingText
                        if (!queued.isNullOrBlank()) {
                            pendingText = null
                            launch {
                                delay(200L)
                                activeController().sendText(queued)
                            }
                        }
                        val queuedVideo = pendingYouTubeVideoId
                        if (!queuedVideo.isNullOrBlank()) {
                            pendingYouTubeVideoId = null
                            launch {
                                delay(200L)
                                activeController().playYouTubeVideo(queuedVideo)
                            }
                        }
                    }
                    ConnectionStatus.ERROR, ConnectionStatus.DISCONNECTED -> {
                        isReconnecting.value = false
                    }
                    ConnectionStatus.PAIRING_REQUIRED -> {
                        isReconnecting.value = false
                    }
                    ConnectionStatus.CONNECTING -> Unit
                }

                if (tv.isKeyboardOpen && !lastTvKeyboardOpen) {
                    keyboardSheetVisible.value = true
                }
                lastTvKeyboardOpen = tv.isKeyboardOpen

                val currentApp = tv.foregroundAppId
                if (currentApp != lastPlaybackAppId) {
                    lastPlaybackAppId = currentApp
                    localMediaPlaybackState.value = tv.mediaPlaybackState ?: MediaPlaybackState.IDLE
                    localNowPlaying.value = tv.nowPlayingTitle to tv.nowPlayingSubtitle
                    resetYouTubeQueueState()
                } else {
                    if (tv.mediaPlaybackState != null) {
                        localMediaPlaybackState.value = tv.mediaPlaybackState
                    }
                    if (tv.mediaPlaybackState == MediaPlaybackState.IDLE) {
                        localNowPlaying.value = null to null
                        localMediaPlaybackState.value = MediaPlaybackState.IDLE
                    }
                }

                val targetLoungeKey = if (
                    tv.status == ConnectionStatus.CONNECTED &&
                    tv.foregroundAppId in YOUTUBE_APP_IDS &&
                    tv.device?.platform == TvPlatform.LG_WEBOS &&
                    !tv.device.ip.isBlank()
                ) {
                    "${tv.device.ip}|${tv.foregroundAppId}"
                } else {
                    null
                }
                if (targetLoungeKey != youtubeLoungeKey) {
                    youtubeLoungeJob?.cancel()
                    youtubeLoungeKey = targetLoungeKey
                    if (targetLoungeKey != null) {
                        val tvDevice = tv.device!!
                        youtubeLoungeDeviceId = tvDevice.id
                        startYouTubeLoungeObserver(tvDevice.ip, tvDevice.id)
                    } else {
                        youtubeLoungeJob = null
                        youtubeLoungeDeviceId = null
                    }
                }

                if (tv.status == ConnectionStatus.CONNECTED) {
                    val appId = tv.foregroundAppId
                    if (activeScreenTestPattern.value != null) {
                        if (appId == "com.webos.app.browser") {
                            screenTestBrowserSeen = true
                            lastAutoSwitchedAppId = appId
                        } else if (screenTestBrowserSeen && !appId.isNullOrBlank()) {
                            activeScreenTestPattern.value = null
                            screenTestBrowserSeen = false
                            screenTestStatus.value = null
                            screenTestServer.stop()
                        }
                    }

                    if (activeScreenTestPattern.value == null) {
                        if (pendingSessionRestore && !appId.isNullOrBlank()) {
                            pendingSessionRestore = false
                            lastAutoSwitchedAppId = appId
                            val devId = tv.device?.id ?: activeDevice.value?.id ?: "default"
                            val restoredMode = SessionModeResolver.resolveOnForegroundApp(
                                savedMode = pairingStore.getLastControlMode(devId),
                                savedContextAppId = pairingStore.getLastContextAppId(devId),
                                liveForegroundAppId = appId
                            )
                            setControlMode(restoredMode, persist = true, contextAppId = appId)
                            if (restoredMode == ControlMode.APP_CONTEXT || restoredMode == ControlMode.CLASSIC_REMOTE) {
                                lgWebOsController.refreshMediaPlaybackState()
                            }
                        } else if (autoSwitchMode.value && !appId.isNullOrBlank() && appId != lastAutoSwitchedAppId) {
                            lastAutoSwitchedAppId = appId
                            val profile = AppProfileRegistry.resolve(appId)
                            when (profile.category) {
                                AppProfileCategory.LIVE_TV,
                                AppProfileCategory.GENERIC_APP -> {
                                    setControlMode(ControlMode.CLASSIC_REMOTE, persist = true, contextAppId = null)
                                }
                                AppProfileCategory.HOME_LAUNCHER -> {
                                    if (controlMode.value != ControlMode.CLASSIC_REMOTE) {
                                        setControlMode(ControlMode.SMART_HUB, persist = true, contextAppId = null)
                                    }
                                }
                                else -> {
                                    if (controlMode.value != ControlMode.CLASSIC_REMOTE) {
                                        setControlMode(ControlMode.APP_CONTEXT, persist = true, contextAppId = appId)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun onAppResumed() {
        billingManager.refreshEntitlement()
        val restored = SleepTimerManager.restoreFromStore(getApplication())
        if (restored.remainingSec != null && restored.endAtEpochMs != null) {
            startSleepTimerUiTicker(
                endAtEpochMs = restored.endAtEpochMs,
                mode = restored.mode,
                deviceId = restored.deviceId ?: currentDeviceKeyId()
            )
        }
        if (userDisconnected) return
        val target = lastConnectedDevice ?: return
        val status = lgWebOsController.state.value.status
        if (status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.ERROR) {
            isReconnecting.value = true
            connect(target)
        } else if (status == ConnectionStatus.CONNECTED) {
            lgWebOsController.refreshForegroundAndMediaState()
            refreshCatalog()
            if (autoSwitchMode.value) {
                val liveAppId = activeTvState.value.foregroundAppId?.trim()?.takeIf { it.isNotEmpty() }
                if (activeScreenTestPattern.value != null && liveAppId == "com.webos.app.browser") {
                    screenTestBrowserSeen = true
                    lastAutoSwitchedAppId = liveAppId
                } else {
                    if (activeScreenTestPattern.value != null && screenTestBrowserSeen && liveAppId != null) {
                        activeScreenTestPattern.value = null
                        screenTestBrowserSeen = false
                        screenTestStatus.value = null
                        screenTestServer.stop()
                    }
                    if (liveAppId != null) {
                        val targetMode = SessionModeResolver.resolveForLiveForegroundApp(liveAppId)
                        lastAutoSwitchedAppId = liveAppId
                        if (controlMode.value != ControlMode.CLASSIC_REMOTE || targetMode == ControlMode.CLASSIC_REMOTE) {
                            setControlMode(
                                targetMode,
                                persist = true,
                                contextAppId = if (targetMode == ControlMode.APP_CONTEXT) liveAppId else null
                            )
                        }
                    } else if (controlMode.value != ControlMode.CLASSIC_REMOTE && activeScreenTestPattern.value == null) {
                        pendingSessionRestore = true
                    }
                }
            }
        }
    }

    fun scanDevices() {
        runNetworkDiagnostics()
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            scanMessage.value = null
            coroutineScope {
                val gtvDeferred = async {
                    runCatching {
                        PassiveOtherTvDetector.detectGoogleTvDevices(getApplication())
                    }.getOrDefault(emptyList())
                }
                val ssdpDeferred = async {
                    runCatching { ssdpDiscovery.discoverLgWebOs() }
                }

                val ssdpResult = ssdpDeferred.await()
                val gtvNames = gtvDeferred.await()
                detectedGoogleTvNames.value = gtvNames

                ssdpResult.onSuccess { found ->
                    val unique = found.distinctBy { "${it.platform}_${it.ip}" }
                    discoveredDevices.value = unique
                    reconcileSavedDeviceIps(unique)
                    for (dev in unique) {
                        if (!dev.brand.isNullOrBlank() || dev.modelName.isNotBlank()) {
                            applyBrandForIp(dev.ip, dev.brand, dev.modelName)
                        }
                    }
                    if (!userDisconnected && activeDevice.value == null) {
                        when {
                            savedDevices.value.isEmpty() && unique.size == 1 -> {
                                connect(unique.first())
                            }
                            savedDevices.value.size == 1 && !showDevicePicker.value -> {
                                connect(savedDevices.value.first())
                            }
                        }
                    }
                    scanMessage.value = if (found.isEmpty() && savedDevices.value.isEmpty()) {
                        AppLocaleManager.tr(
                            ru = "Телевизоры на Wi-Fi не найдены. Проверьте сеть, отключите VPN или введите IP вручную.",
                            en = "No TVs found on Wi-Fi. Check your network, turn off VPN, or enter an IP manually.",
                            fr = "Aucune TV trouvée sur le Wi-Fi. Vérifiez votre réseau, désactivez le VPN ou saisissez une IP manuellement.",
                            es = "No se encontraron TV en Wi-Fi. Revisa tu red, desactiva la VPN o ingresa una IP manualmente.",
                            de = "Keine TVs im WLAN gefunden. Prüfe dein Netzwerk, schalte VPN aus oder gib eine IP manuell ein.",
                            ar = "لم يتم العثور على تلفاز على شبكة Wi-Fi. تحقق من الشبكة أو أوقف VPN أو أدخل IP يدوياً.",
                            zhHant = "在 Wi-Fi 上找不到電視。請檢查網路、關閉 VPN 或手動輸入 IP。",
                            ko = "Wi-Fi에서 TV를 찾을 수 없습니다. 네트워크를 확인하거나 VPN을 끄거나 IP를 직접 입력하세요.",
                            ja = "Wi-Fi 上にテレビが見つかりませんでした。ネットワークを確認し、VPN をオフにするか IP を手動入力してください。"
                        )
                    } else {
                        null
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    scanMessage.value = AppLocaleManager.tr(
                        ru = "Ошибка поиска ТВ. Проверьте Wi-Fi и попробуйте снова.",
                        en = "TV scan failed. Check your Wi-Fi and try again.",
                        fr = "Échec de la recherche TV. Vérifiez votre Wi-Fi et réessayez.",
                        es = "Error al buscar TV. Revisa tu Wi-Fi y vuelve a intentarlo.",
                        de = "TV-Suche fehlgeschlagen. Prüfe dein WLAN und versuche es erneut.",
                        ar = "فشل البحث عن التلفاز. تحقق من شبكة Wi-Fi وحاول مرة أخرى.",
                        zhHant = "搜尋電視失敗。請檢查 Wi-Fi 後重試。",
                        ko = "TV 검색에 실패했습니다. Wi-Fi를 확인하고 다시 시도하세요.",
                        ja = "テレビの検索に失敗しました。Wi-Fi を確認して再試行してください。"
                    )
                }
            }
            isScanning.value = false
        }
    }

    fun addAndConnectByIp(ip: String, name: String, mac: String?) {
        val cleanIp = ip.trim()
        if (cleanIp.isEmpty()) return
        val existing = pairingStore.getSavedDevices()
        val cleanMac = mac?.trim()?.takeIf { it.isNotBlank() }
        val normMac = PairingStore.normalizeMac(cleanMac)
        val existingDevice = existing.firstOrNull { it.ip == cleanIp }
        val isNewDevice = existing.none {
            it.ip == cleanIp ||
                (normMac != null &&
                    it.platform == TvPlatform.LG_WEBOS &&
                    PairingStore.normalizeMac(it.macAddress) == normMac)
        }
        if (isNewDevice && existing.isNotEmpty() && !billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        showDevicePicker.value = false
        val trimmedName = name.trim()
        val device = if (existingDevice != null) {
            val updated = existingDevice.copy(
                name = if (trimmedName.isNotEmpty()) trimmedName else existingDevice.name,
                macAddress = cleanMac ?: existingDevice.macAddress
            )
            pairingStore.saveDevice(updated)
            savedDevices.value = pairingStore.getSavedDevices()
            updated
        } else {
            TvDevice(
                id = "lg_$cleanIp",
                name = trimmedName.ifBlank { "Smart TV" },
                ip = cleanIp,
                macAddress = cleanMac,
                platform = TvPlatform.LG_WEBOS,
                formFactor = TvFormFactor.SMART_TV
            )
        }
        if (cleanMac != null) {
            connectOrWakeManual(device, tryWakeOnFailure = true)
        } else if (existingDevice == null) {
            connectOrWakeManual(device, tryWakeOnFailure = false)
        } else {
            connect(device)
        }
        viewModelScope.launch {
            val info = YouTubeLoungeClient.fetchDialDeviceInfo(getApplication(), cleanIp)
            if (info != null) {
                applyBrandForIp(cleanIp, info.brand, info.model)
            }
        }
    }

    private fun connectOrWakeManual(device: TvDevice, tryWakeOnFailure: Boolean = true) {
        showDevicePicker.value = false
        connectionJob?.cancel()
        userDisconnected = false
        lastConnectedDevice = device
        activeDevice.value = device
        loadSoundOutputRoles(device.id)
        lastAutoSwitchedAppId = null
        lastPlaybackAppId = null
        lastTvKeyboardOpen = false
        localMediaPlaybackState.value = MediaPlaybackState.IDLE
        localNowPlaying.value = null to null
        youtubeSearchJob?.cancel()
        youtubeSearchJob = null
        youtubeLoungeJob?.cancel()
        youtubeLoungeJob = null
        youtubeLoungeKey = null
        resetYouTubeQueueState()
        activeScreenTestPattern.value = null
        screenTestBrowserSeen = false
        screenTestStatus.value = null
        pendingSessionRestore = true
        controlMode.value = SessionModeResolver.initialModeBeforeConnect(
            savedMode = pairingStore.getLastControlMode(device.id)
        )
        connectionJob = viewModelScope.launch {
            lgWebOsController.connect(device)
            if (!userDisconnected) {
                val st = lgWebOsController.state.value
                if (st.status == ConnectionStatus.ERROR && st.isHostUnreachable) {
                    if (tryWakeOnFailure) {
                        lgWebOsController.wake(device)
                    } else {
                        lgWebOsController.setWakeErrorStatus(
                            device,
                            AppLocaleManager.tr(
                                ru = "ТВ по адресу ${device.ip} не найден и не добавлен. Проверьте IP-адрес, включите ТВ и убедитесь, что телефон в той же сети Wi-Fi. Чтобы включить выключенный ТВ, укажите его MAC-адрес.",
                                en = "No TV found at ${device.ip} (not added). Check the IP address, turn the TV on, and make sure your phone is on the same Wi-Fi network. To wake a powered-off TV, enter its MAC address.",
                                fr = "Aucune TV trouvée à l'adresse ${device.ip} (non ajoutée). Vérifiez l'IP, allumez la TV et vérifiez que vous êtes sur le même Wi-Fi. Pour allumer une TV éteinte, saisissez son adresse MAC.",
                                es = "No se encontró ningún TV en ${device.ip} (no agregado). Revisa la IP, enciende el TV y asegúrate de estar en la misma red Wi-Fi. Para encender un TV apagado, ingresa su dirección MAC.",
                                de = "Kein TV unter ${device.ip} gefunden (nicht hinzugefügt). Prüfe die IP, schalte den TV ein und stelle sicher, dass du im selben WLAN bist. Zum Einschalten per WoL gib die MAC-Adresse ein.",
                                ar = "لم يتم العثور على تلفاز على العنوان ${device.ip} (لم تتم الإضافة). تحقق من IP وشغّل التلفاز وتأكد من الاتصال بنفس شبكة Wi-Fi. لتشغيل تلفاز مغلق، أدخل عنوان MAC.",
                                zhHant = "找不到位於 ${device.ip} 的電視（未新增）。請檢查 IP 位址、開啟電視並確認位於相同 Wi-Fi 網路。若要喚醒已關機的電視，請輸入其 MAC 位址。",
                                ko = "${device.ip}에서 TV를 찾을 수 없어 추가되지 않았습니다. IP 주소를 확인하고 TV를 켠 뒤 같은 Wi-Fi 네트워크인지 확인하세요. 꺼진 TV를 켜려면 MAC 주소를 입력하세요.",
                                ja = "${device.ip} にテレビが見つからなかったため追加されませんでした。IP アドレスとテレビの電源、同じ Wi-Fi ネットワークか確認してください。電源オフのテレビを起動するには MAC アドレスを入力してください。"
                            )
                        )
                    }
                }
            }
        }
    }

    fun hasSavedPairingKey(device: TvDevice): Boolean {
        val key1 = pairingStore.getClientKey(device.id)?.trim()
        val key2 = pairingStore.getClientKey("lg_${device.ip}")?.trim()
        return !key1.isNullOrEmpty() || !key2.isNullOrEmpty()
    }

    private fun applyBrandForIp(ip: String, rawBrand: String?, modelName: String? = null) {
        val normalizedBrand = TvBrandFormatter.normalizeBrand(rawBrand)
        val cleanModel = modelName?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedBrand == null && cleanModel == null) return

        val existingSaved = pairingStore.getSavedDevices()
            .firstOrNull { it.platform == TvPlatform.LG_WEBOS && it.ip == ip }
        if (existingSaved != null) {
            val updated = TvBrandFormatter.applyDetectedBrand(existingSaved, normalizedBrand, cleanModel)
            if (updated != existingSaved) {
                pairingStore.saveDevice(updated)
                savedDevices.value = pairingStore.getSavedDevices()
            }
        }

        activeDevice.value?.let { current ->
            if (current.platform == TvPlatform.LG_WEBOS && current.ip == ip) {
                val updated = TvBrandFormatter.applyDetectedBrand(current, normalizedBrand, cleanModel)
                if (updated != current) {
                    activeDevice.value = updated
                }
            }
        }

        lastConnectedDevice?.let { current ->
            if (current.platform == TvPlatform.LG_WEBOS && current.ip == ip) {
                val updated = TvBrandFormatter.applyDetectedBrand(current, normalizedBrand, cleanModel)
                if (updated != current) {
                    lastConnectedDevice = updated
                }
            }
        }

        discoveredDevices.update { list ->
            list.map { dev ->
                if (dev.platform == TvPlatform.LG_WEBOS && dev.ip == ip) {
                    TvBrandFormatter.applyDetectedBrand(dev, normalizedBrand, cleanModel)
                } else {
                    dev
                }
            }
        }

        val lgDevice = lgWebOsController.state.value.device
        if (lgDevice?.ip == ip) {
            lgWebOsController.updateDeviceBrand(normalizedBrand, cleanModel)
        }
    }

    fun removeSavedDevice(deviceId: String) {
        val isActiveTarget = activeDevice.value?.id == deviceId ||
            lgWebOsController.state.value.device?.id == deviceId
        if (isActiveTarget) {
            connectionJob?.cancel()
            connectionJob = null
            viewModelScope.launch {
                lgWebOsController.disconnect()
            }
        }
        pairingStore.removeDevice(deviceId)
        savedDevices.value = pairingStore.getSavedDevices()
        if (lastConnectedDevice?.id == deviceId) {
            lastConnectedDevice = null
        }
        if (activeDevice.value?.id == deviceId) {
            activeDevice.value = null
        }
    }

    fun openDevicePicker() {
        showDevicePicker.value = true
        scanDevices()
    }

    fun closeDevicePicker() {
        showDevicePicker.value = false
    }

    fun connect(device: TvDevice) {
        val existing = pairingStore.getSavedDevices()
        val normMac = PairingStore.normalizeMac(device.macAddress)
        val isNewDevice = existing.none {
            it.id == device.id ||
                it.ip == device.ip ||
                (normMac != null &&
                    it.platform == device.platform &&
                    PairingStore.normalizeMac(it.macAddress) == normMac)
        }
        if (isNewDevice && existing.isNotEmpty() && !billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        showDevicePicker.value = false
        connectionJob?.cancel()
        userDisconnected = false
        lastConnectedDevice = device
        activeDevice.value = device
        loadSoundOutputRoles(device.id)
        lastAutoSwitchedAppId = null
        lastPlaybackAppId = null
        lastTvKeyboardOpen = false
        localMediaPlaybackState.value = MediaPlaybackState.IDLE
        localNowPlaying.value = null to null
        youtubeSearchJob?.cancel()
        youtubeSearchJob = null
        youtubeLoungeJob?.cancel()
        youtubeLoungeJob = null
        youtubeLoungeKey = null
        resetYouTubeQueueState()
        activeScreenTestPattern.value = null
        screenTestBrowserSeen = false
        screenTestStatus.value = null
        pendingSessionRestore = true
        controlMode.value = SessionModeResolver.initialModeBeforeConnect(
            savedMode = pairingStore.getLastControlMode(device.id)
        )
        connectionJob = viewModelScope.launch {
            lgWebOsController.connect(device)
            if (!userDisconnected) {
                tryRelocateAndReconnect(device)
            }
        }
    }

    fun disconnect() {
        showDevicePicker.value = false
        connectionJob?.cancel()
        connectionJob = null
        userDisconnected = true
        activeDevice.value = null
        isReconnecting.value = false
        pendingSessionRestore = false
        lastPlaybackAppId = null
        lastTvKeyboardOpen = false
        localMediaPlaybackState.value = MediaPlaybackState.IDLE
        localNowPlaying.value = null to null
        youtubeSearchJob?.cancel()
        youtubeSearchJob = null
        youtubeLoungeJob?.cancel()
        youtubeLoungeJob = null
        youtubeLoungeKey = null
        resetYouTubeQueueState()
        utilitiesSheetVisible.value = false
        activeScreenTestPattern.value = null
        screenTestBrowserSeen = false
        screenTestStatus.value = null
        screenTestServer.stop()
        RemoteKeepAliveService.stop(getApplication())
        viewModelScope.launch {
            lgWebOsController.disconnect()
        }
        scanDevices()
    }

    override fun onCleared() {
        super.onCleared()
        connectionJob?.cancel()
        connectionJob = null
        youtubeLoungeJob?.cancel()
        youtubeLoungeJob = null
        youtubeQueueLoadJob?.cancel()
        youtubeQueueLoadJob = null
        sleepTimerTickJob?.cancel()
        sleepTimerTickJob = null
        screenTestServer.stop()
        RemoteKeepAliveService.onPlayPauseAction = null
        RemoteKeepAliveService.onNextAction = null
        RemoteKeepAliveService.stop(getApplication())
        billingManager.endConnection()
        lgWebOsController.close()
    }

    fun wakeDevice(device: TvDevice) {
        showDevicePicker.value = false
        connectionJob?.cancel()
        userDisconnected = false
        lastConnectedDevice = device
        activeDevice.value = device
        loadSoundOutputRoles(device.id)
        lastAutoSwitchedAppId = null
        lastPlaybackAppId = null
        lastTvKeyboardOpen = false
        localMediaPlaybackState.value = MediaPlaybackState.IDLE
        localNowPlaying.value = null to null
        youtubeSearchJob?.cancel()
        youtubeSearchJob = null
        youtubeLoungeJob?.cancel()
        youtubeLoungeJob = null
        youtubeLoungeKey = null
        resetYouTubeQueueState()
        activeScreenTestPattern.value = null
        screenTestBrowserSeen = false
        screenTestStatus.value = null
        pendingSessionRestore = true
        controlMode.value = SessionModeResolver.initialModeBeforeConnect(
            savedMode = pairingStore.getLastControlMode(device.id)
        )
        connectionJob = viewModelScope.launch {
            lgWebOsController.wake(device)
            if (!userDisconnected) {
                val wakeError = lgWebOsController.state.value.statusMessage
                tryRelocateAndReconnect(device, fallbackWakeError = wakeError)
            }
        }
    }

    private suspend fun tryRelocateAndReconnect(
        device: TvDevice,
        fallbackWakeError: String? = null
    ) {
        if (device.platform != TvPlatform.LG_WEBOS) return
        val isSavedDevice = pairingStore.getSavedDevices().any {
            it.id == device.id || it.ip == device.ip
        }
        if (!isSavedDevice) return
        val currentState = lgWebOsController.state.value
        if (currentState.status != ConnectionStatus.ERROR || !currentState.isHostUnreachable) return

        lgWebOsController.setRelocatingStatus(
            device,
            AppLocaleManager.tr(
                ru = "Поиск нового IP-адреса ТВ в сети...",
                en = "Searching for TV's new IP on Wi-Fi...",
                fr = "Recherche de la nouvelle IP de la TV sur le Wi-Fi...",
                es = "Buscando la nueva IP del TV en Wi-Fi...",
                de = "Suche neue IP des TVs im WLAN...",
                ar = "جارٍ البحث عن عنوان IP الجديد للتلفاز...",
                zhHant = "正在 Wi-Fi 中搜尋電視的新 IP...",
                ko = "Wi-Fi에서 TV의 새 IP 검색 중...",
                ja = "Wi-Fi 上でテレビの新しい IP を検索中..."
            )
        )

        val ssdpFound = runCatching {
            ssdpDiscovery.discoverLgWebOs(timeoutMs = 2200, forceSubnetSweep = false)
        }.getOrDefault(emptyList())
        var match = PairingStore.findRelocatedMatch(
            target = device,
            discovered = ssdpFound,
            savedDevices = pairingStore.getSavedDevices(),
            allowSingleTvFallback = true
        )

        if (match == null && !userDisconnected) {
            val sweepFound = runCatching {
                ssdpDiscovery.discoverLgWebOs(timeoutMs = 1000, forceSubnetSweep = true)
            }.getOrDefault(emptyList())
            match = PairingStore.findRelocatedMatch(
                target = device,
                discovered = sweepFound,
                savedDevices = pairingStore.getSavedDevices(),
                allowSingleTvFallback = true
            )
        }

        if (userDisconnected) return

        if (match != null) {
            val migrated = pairingStore.migrateDeviceIp(
                oldDevice = device,
                newIp = match.ip,
                discovered = match
            )
            savedDevices.value = pairingStore.getSavedDevices()
            activeDevice.value = migrated
            lastConnectedDevice = migrated
            loadSoundOutputRoles(migrated.id)
            lgWebOsController.connect(migrated)
        } else {
            val report = diagnosticsReport.value
            val wifiOk = report?.wifiConnected ?: true
            val vpnOff = !(report?.vpnActive ?: false)
            val hasSavedIdentity = !device.macAddress.isNullOrBlank() ||
                pairingStore.getClientKey(device.id) != null ||
                pairingStore.getClientKey("lg_${device.ip}") != null
            if (fallbackWakeError != null) {
                lgWebOsController.setWakeErrorStatus(device, fallbackWakeError)
            } else if (wifiOk && vpnOff && hasSavedIdentity) {
                lgWebOsController.setStandbyStatus(device)
            } else {
                lgWebOsController.setHostUnreachableError(device)
            }
        }
    }

    private fun reconcileSavedDeviceIps(discovered: List<TvDevice>) {
        if (discovered.isEmpty()) return
        var currentSaved = pairingStore.getSavedDevices()
        var changed = false
        for (saved in currentSaved.toList()) {
            if (discovered.any { it.platform == saved.platform && it.ip == saved.ip }) continue
            val match = PairingStore.findRelocatedMatch(
                target = saved,
                discovered = discovered,
                savedDevices = currentSaved,
                allowSingleTvFallback = true
            ) ?: continue
            val migrated = pairingStore.migrateDeviceIp(
                oldDevice = saved,
                newIp = match.ip,
                discovered = match
            )
            currentSaved = pairingStore.getSavedDevices()
            if (activeDevice.value?.id == saved.id || activeDevice.value?.ip == saved.ip) {
                activeDevice.value = migrated
            }
            if (lastConnectedDevice?.id == saved.id || lastConnectedDevice?.ip == saved.ip) {
                lastConnectedDevice = migrated
            }
            changed = true
        }
        if (changed) {
            savedDevices.value = currentSaved
        }
    }

    fun trustNewCertificateAndReconnect() {
        val tv = activeTvState.value
        val target = tv.device ?: activeDevice.value ?: lastConnectedDevice ?: return
        val host = tv.tlsPinMismatchHost?.takeIf { it.isNotBlank() } ?: target.ip
        pairingStore.clearTlsCertPin(host)
        connect(target)
    }

    private fun setControlMode(
        mode: ControlMode,
        persist: Boolean = true,
        contextAppId: String? = activeTvState.value.foregroundAppId
    ) {
        val dev = activeTvState.value.device ?: activeDevice.value
        controlMode.value = mode
        if (persist && dev != null) {
            pairingStore.saveLastSessionState(dev.id, mode, contextAppId)
        }
    }

    fun selectMode(mode: ControlMode) {
        pendingSessionRestore = false
        setControlMode(mode, persist = true)
        if (mode == ControlMode.APP_CONTEXT || mode == ControlMode.CLASSIC_REMOTE) {
            lgWebOsController.refreshMediaPlaybackState()
        }
    }

    fun openActiveAppControls() {
        pendingSessionRestore = false
        setControlMode(ControlMode.APP_CONTEXT, persist = true)
        lgWebOsController.refreshMediaPlaybackState()
    }

    fun openSmartHub() {
        pendingSessionRestore = false
        setControlMode(ControlMode.SMART_HUB, persist = true, contextAppId = null)
        viewModelScope.launch {
            activeController().launchApp("com.webos.app.home")
        }
    }

    fun toggleAutoSwitchMode() {
        autoSwitchMode.update { !it }
    }

    fun setKeyboardSheetVisible(visible: Boolean) {
        keyboardSheetVisible.value = visible
    }

    fun setSupportSheetVisible(visible: Boolean) {
        supportSheetVisible.value = visible
        if (visible && !isRunningDiagnostics.value) {
            runNetworkDiagnostics()
        }
    }

    fun runNetworkDiagnostics() {
        if (isRunningDiagnostics.value) return
        viewModelScope.launch {
            isRunningDiagnostics.value = true
            val targetIp = activeTvState.value.device?.ip
                ?: activeDevice.value?.ip
                ?: savedDevices.value.firstOrNull()?.ip
            diagnosticsReport.value = runCatching {
                NetworkDiagnostics.run(getApplication(), targetIp)
            }.getOrNull()
            isRunningDiagnostics.value = false
        }
    }

    fun sendKey(key: RemoteKey) {
        if (key == RemoteKey.POWER) {
            val tv = activeTvState.value
            if (tv.status != ConnectionStatus.CONNECTED || !tv.isPowerOn) {
                (tv.device ?: activeDevice.value)?.let { wakeDevice(it) }
                return
            }
        }
        when (key) {
            RemoteKey.PLAY -> {
                if (activeTvState.value.mediaPlaybackState == null &&
                    localMediaPlaybackState.value == MediaPlaybackState.PAUSED
                ) {
                    localMediaPlaybackState.value = MediaPlaybackState.PLAYING
                }
            }
            RemoteKey.PAUSE -> {
                if (activeTvState.value.mediaPlaybackState == null &&
                    localMediaPlaybackState.value == MediaPlaybackState.PLAYING
                ) {
                    localMediaPlaybackState.value = MediaPlaybackState.PAUSED
                }
            }
            RemoteKey.STOP -> {
                localMediaPlaybackState.value = MediaPlaybackState.IDLE
                localNowPlaying.value = null to null
            }
            else -> Unit
        }
        viewModelScope.launch { activeController().sendKey(key) }
    }

    fun toggleMediaPlayPause() {
        val currentState = activeTvState.value.mediaPlaybackState ?: localMediaPlaybackState.value
        val sendPlay = currentState != MediaPlaybackState.PLAYING
        if (activeTvState.value.mediaPlaybackState == null) {
            localMediaPlaybackState.value = when (currentState) {
                MediaPlaybackState.PLAYING -> MediaPlaybackState.PAUSED
                MediaPlaybackState.PAUSED -> MediaPlaybackState.PLAYING
                MediaPlaybackState.IDLE -> MediaPlaybackState.IDLE
            }
        }
        viewModelScope.launch {
            activeController().sendKey(if (sendPlay) RemoteKey.PLAY else RemoteKey.PAUSE)
        }
    }

    fun onAppContextOk() {
        if (activeTvState.value.mediaPlaybackState == null) {
            localMediaPlaybackState.value = MediaPlaybackState.PLAYING
        }
        viewModelScope.launch {
            activeController().sendKey(RemoteKey.OK)
            delay(700L)
            lgWebOsController.refreshMediaPlaybackState()
        }
    }

    fun onHardwareVolumeKey(key: RemoteKey) {
        sendKey(key)
        pressedVolumeKey.value = key
        volumeHighlightJob?.cancel()
        volumeHighlightJob = viewModelScope.launch {
            delay(220L)
            pressedVolumeKey.value = null
        }
    }

    fun stopAndExitVideo() {
        localMediaPlaybackState.value = MediaPlaybackState.IDLE
        localNowPlaying.value = null to null
        viewModelScope.launch {
            activeController().sendKey(RemoteKey.PAUSE)
            delay(120L)
            activeController().sendKey(RemoteKey.BACK)
        }
    }

    fun nextVideo() {
        viewModelScope.launch {
            val tv = activeTvState.value
            val isYouTubeWebOs = tv.device?.platform == TvPlatform.LG_WEBOS &&
                tv.foregroundAppId in YOUTUBE_APP_IDS
            val sentViaLounge = if (isYouTubeWebOs) {
                YouTubeLoungeClient.sendNextVideo()
            } else {
                false
            }
            if (!sentViaLounge) {
                activeController().sendKey(RemoteKey.NEXT_TRACK)
            }
        }
    }

    fun launchApp(appId: String) {
        if (appId != activeTvState.value.foregroundAppId) {
            localMediaPlaybackState.value = MediaPlaybackState.IDLE
            localNowPlaying.value = null to null
        }
        viewModelScope.launch {
            activeController().launchApp(appId)
            val profile = AppProfileRegistry.resolve(appId)
            when (profile.category) {
                AppProfileCategory.LIVE_TV -> setControlMode(
                    mode = ControlMode.CLASSIC_REMOTE,
                    persist = true,
                    contextAppId = null
                )
                AppProfileCategory.HOME_LAUNCHER -> setControlMode(
                    mode = ControlMode.SMART_HUB,
                    persist = true,
                    contextAppId = null
                )
                else -> if (autoSwitchMode.value && controlMode.value != ControlMode.CLASSIC_REMOTE) {
                    setControlMode(
                        mode = ControlMode.APP_CONTEXT,
                        persist = true,
                        contextAppId = appId
                    )
                }
            }
        }
    }

    fun switchInput(inputId: String) {
        viewModelScope.launch { activeController().switchInput(inputId) }
    }

    fun openChannel(channelId: String) {
        viewModelScope.launch { activeController().openChannel(channelId) }
    }

    fun setVolume(volume: Int) {
        viewModelScope.launch { activeController().setVolume(volume) }
    }

    fun setMute(mute: Boolean) {
        viewModelScope.launch { activeController().setMute(mute) }
    }

    private fun currentDeviceKeyId(): String =
        activeTvState.value.device?.id ?: activeDevice.value?.id ?: "default"

    private fun loadSoundOutputRoles(deviceId: String) {
        roomSoundOutput.value = pairingStore.getRoomSoundOutput(deviceId)
        personalSoundOutput.value = pairingStore.getPersonalSoundOutput(deviceId)
        audioPresets.value = pairingStore.getAudioPresets(deviceId)
    }

    fun toggleSoundOutput() {
        val current = activeTvState.value.soundOutput
        val presets = audioPresets.value
        val targetPreset = AudioPresetLogic.cycleNextPreset(presets, current) ?: return
        val fallback = AudioPresetLogic.fallbackOutputFor(presets, targetPreset)
        viewModelScope.launch {
            activeController().setSoundOutputWithFallback(targetPreset.outputId, fallback)
        }
    }

    fun activateSoundOutput(outputId: String) {
        viewModelScope.launch {
            activeController().setSoundOutput(outputId)
        }
    }

    fun addAudioPreset(template: AudioPresetTemplate): String {
        val deviceId = currentDeviceKeyId()
        val newPreset = AudioOutputPreset(
            id = "preset_${System.currentTimeMillis()}_${(100..999).random()}",
            name = template.defaultName(),
            icon = template.icon,
            outputId = template.defaultOutputId
        )
        val updated = audioPresets.value + newPreset
        audioPresets.value = updated
        pairingStore.saveAudioPresets(deviceId, updated)
        return newPreset.id
    }

    fun addAudioPresetForOutput(outputId: String): String {
        val clean = outputId.trim()
        if (clean.isEmpty()) return ""
        val existing = audioPresets.value.firstOrNull { it.outputId == clean }
        if (existing != null) return existing.id
        val (icon, name) = AudioPresetLogic.suggestedTemplateForOutput(clean)
        val deviceId = currentDeviceKeyId()
        val newPreset = AudioOutputPreset(
            id = "preset_${System.currentTimeMillis()}_${(100..999).random()}",
            name = name,
            icon = icon,
            outputId = clean
        )
        val updated = audioPresets.value + newPreset
        audioPresets.value = updated
        pairingStore.saveAudioPresets(deviceId, updated)
        return newPreset.id
    }

    fun updateAudioPreset(
        id: String,
        name: String? = null,
        icon: AudioPresetIcon? = null,
        outputId: String? = null
    ) {
        val deviceId = currentDeviceKeyId()
        val updated = AudioPresetLogic.applyUpdate(
            presets = audioPresets.value,
            id = id,
            name = name,
            icon = icon,
            outputId = outputId
        )
        audioPresets.value = updated
        pairingStore.saveAudioPresets(deviceId, updated)
        if (updated.size >= 2) {
            roomSoundOutput.value = updated[0].outputId
            personalSoundOutput.value = updated[1].outputId
        }
    }

    fun deleteAudioPreset(id: String) {
        val current = audioPresets.value
        if (current.size <= AudioPresetLogic.MIN_PRESETS) return
        val deviceId = currentDeviceKeyId()
        val updated = current.filterNot { it.id == id }
        if (updated.size < AudioPresetLogic.MIN_PRESETS) return
        audioPresets.value = updated
        pairingStore.saveAudioPresets(deviceId, updated)
    }

    fun setSoundOutputDialogVisible(visible: Boolean) {
        if (visible && !billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        soundOutputDialogVisible.value = visible
        if (visible) {
            viewModelScope.launch { activeController().refreshSoundOutput() }
        }
    }

    fun updateSoundOutputRole(isPersonal: Boolean, outputId: String) {
        val deviceId = currentDeviceKeyId()
        var room = roomSoundOutput.value
        var personal = personalSoundOutput.value
        if (isPersonal) {
            if (outputId == room) {
                room = personal
            }
            personal = outputId
        } else {
            if (outputId == personal) {
                personal = room
            }
            room = outputId
        }
        roomSoundOutput.value = room
        personalSoundOutput.value = personal
        pairingStore.saveSoundOutputRoles(deviceId, room, personal)
    }

    fun toggleSearchInputMode() {
        val next = if (searchInputMode.value == SearchInputMode.VOICE) {
            SearchInputMode.KEYBOARD
        } else {
            SearchInputMode.VOICE
        }
        searchInputMode.value = next
        pairingStore.saveSearchInputMode(next)
    }

    fun setAppLanguage(language: AppLanguage): Boolean {
        if (language == appLanguage.value) return false
        pairingStore.saveAppLanguage(language)
        AppLocaleManager.updateCurrent(language)
        appLanguage.value = language
        return true
    }

    fun onVoiceResult(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        val tv = activeTvState.value
        val useYouTubeSearch = !keyboardSheetVisible.value && (
            youtubeSearchState.value.visible ||
                (tv.foregroundAppId in YOUTUBE_APP_IDS && !tv.isKeyboardOpen)
            )
        if (useYouTubeSearch) {
            searchYouTube(clean)
        } else {
            sendText(clean)
        }
    }

    fun openYouTubeSearch() {
        youtubeQueueLoadJob?.cancel()
        youtubeQueueState.update { it.copy(visible = false) }
        youtubeSearchState.update {
            it.copy(
                visible = true,
                error = null,
                canQueueToTv = YouTubeLoungeClient.isSessionActive()
            )
        }
    }

    fun closeYouTubeSearch() {
        youtubeSearchJob?.cancel()
        youtubeSearchJob = null
        youtubeSearchState.update { it.copy(visible = false, isLoading = false) }
    }

    fun openYouTubeQueue() {
        youtubeSearchState.update { it.copy(visible = false) }
        youtubeQueueState.update {
            it.copy(visible = true, error = null, pairingError = null, actionError = null)
        }
        loadYouTubeQueue()
    }

    fun refreshYouTubeQueue() {
        loadYouTubeQueue()
    }

    fun closeYouTubeQueue() {
        youtubeQueueLoadJob?.cancel()
        youtubeQueueState.update { it.copy(visible = false, pairingError = null, actionError = null) }
    }

    fun openSearchFromQueue() {
        closeYouTubeQueue()
        openYouTubeSearch()
    }

    fun pairYouTubeWithTvCode(rawCode: String) {
        val digits = rawCode.filter { it.isDigit() }
        if (digits.length < 9) {
            youtubeQueueState.update {
                it.copy(
                    pairingError = AppLocaleManager.tr(
                        ru = "Введите 12-значный код с экрана ТВ",
                        en = "Enter the 12-digit code shown on your TV",
                        fr = "Saisissez le code à 12 chiffres affiché sur la TV",
                        es = "Ingresa el código de 12 dígitos que aparece en el TV",
                        de = "Gib den 12-stelligen Code vom TV-Bildschirm ein",
                        ar = "أدخل الرمز المكون من 12 رقماً المعروض على التلفاز",
                        zhHant = "請輸入電視螢幕上顯示的 12 位數字代碼",
                        ko = "TV 화면에 표시된 12자리 코드를 입력하세요",
                        ja = "テレビ画面に表示された 12 桁のコードを入力してください"
                    )
                )
            }
            return
        }
        val deviceId = activeTvState.value.device?.id
            ?: activeDevice.value?.id
            ?: youtubeLoungeDeviceId
            ?: "default"
        val tvIp = activeTvState.value.device?.ip ?: activeDevice.value?.ip
        youtubeQueueState.update { it.copy(isPairingTvCode = true, pairingError = null) }
        viewModelScope.launch {
            val paired = YouTubeLoungeClient.pairWithTvCode(digits)
            if (paired != null) {
                pairingStore.saveYouTubeScreenId(deviceId, paired.screenId)
                youtubeQueueState.update {
                    it.copy(
                        needsTvCode = false,
                        isPairingTvCode = false,
                        pairingError = null
                    )
                }
                if (!tvIp.isNullOrBlank()) {
                    startYouTubeLoungeObserver(tvIp = tvIp, deviceId = deviceId)
                }
            } else {
                youtubeQueueState.update {
                    it.copy(
                        isPairingTvCode = false,
                        pairingError = AppLocaleManager.tr(
                            ru = "Код не подошёл или истёк. Откройте на ТВ: YouTube → Настройки → Подключить по коду ТВ.",
                            en = "Code invalid or expired. On TV open: YouTube → Settings → Link with TV code.",
                            fr = "Code invalide ou expiré. Sur la TV ouvrez : YouTube → Paramètres → Associer avec un code TV.",
                            es = "Código inválido o caducado. En el TV abre: YouTube → Ajustes → Vincular con código de TV.",
                            de = "Code ungültig oder abgelaufen. Öffne am TV: YouTube → Einstellungen → Mit TV-Code verknüpfen.",
                            ar = "الرمز غير صالح أو منتهي الصلاحية. افتح على التلفاز: YouTube ← الإعدادات ← الربط برمز التلفاز.",
                            zhHant = "代碼無效或已過期。請在電視上開啟：YouTube → 設定 → 使用電視代碼連結。",
                            ko = "코드가 잘못되었거나 만료되었습니다. TV에서 YouTube → 설정 → TV 코드로 연결을 여세요.",
                            ja = "コードが無効または期限切れです。テレビで YouTube → 設定 → テレビコードでリンク を開いてください。"
                        )
                    )
                }
            }
        }
    }

    private fun startYouTubeLoungeObserver(tvIp: String, deviceId: String) {
        youtubeLoungeJob?.cancel()
        youtubeLoungeDeviceId = deviceId
        val savedScreenId = pairingStore.getYouTubeScreenId(deviceId)
        youtubeLoungeJob = viewModelScope.launch {
            YouTubeLoungeClient.observeYouTube(
                context = getApplication(),
                tvIp = tvIp,
                savedScreenId = savedScreenId,
                onDialInfo = { dialInfo ->
                    if (!dialInfo.brand.isNullOrBlank() || !dialInfo.model.isNullOrBlank()) {
                        applyBrandForIp(tvIp, dialInfo.brand, dialInfo.model)
                    }
                },
                onScreenIdResolved = { resolvedId ->
                    pairingStore.saveYouTubeScreenId(deviceId, resolvedId)
                },
                onScreenIdInvalidated = {
                    pairingStore.clearYouTubeScreenId(deviceId)
                },
                onPairingRequired = { required ->
                    youtubeQueueState.update { it.copy(needsTvCode = required) }
                }
            ) { update ->
                val prevVideoId = currentYoutubeVideoId
                val prevListId = currentYoutubeListId
                val currentListIds = youtubeQueueState.value.items.map { it.videoId }
                val normalizedServerQueue = YouTubeLoungeClient.sliceQueueFromCurrent(
                    videoIds = update.queueVideoIds,
                    currentVideoId = update.videoId
                )
                val serverQueueMatchesCurrent = update.queueVideoIds.size >= 2 &&
                    normalizedServerQueue == currentListIds
                if (serverQueueMatchesCurrent) {
                    lastLocalQueueMutationAtMs = 0L
                }
                val inMutationGrace = (System.currentTimeMillis() - lastLocalQueueMutationAtMs) < 2500L
                val ignoreStaleQueueUpdate = youtubeQueueState.value.visible &&
                    inMutationGrace &&
                    !serverQueueMatchesCurrent &&
                    !YouTubeLoungeClient.isRealPlaylistId(update.listId)

                currentYoutubeListId = update.listId
                if (!ignoreStaleQueueUpdate) {
                    currentYoutubeVideoId = update.videoId
                    currentYoutubeQueueIds = update.queueVideoIds
                    currentYoutubeUpNextId = update.upNextVideoId
                }

                if (!update.videoId.isNullOrBlank()) {
                    if (!update.title.isNullOrBlank()) {
                        localNowPlaying.value = update.title to update.channelName
                    }
                    when (update.isPlaying) {
                        true -> localMediaPlaybackState.value = MediaPlaybackState.PLAYING
                        false -> localMediaPlaybackState.value = MediaPlaybackState.PAUSED
                        null -> Unit
                    }
                    youtubeQueueState.update { it.copy(needsTvCode = false) }
                } else if (update.isPlaying == false) {
                    localNowPlaying.value = null to null
                    localMediaPlaybackState.value = MediaPlaybackState.IDLE
                }

                if (youtubeQueueState.value.visible && !ignoreStaleQueueUpdate) {
                    val videoChanged = update.videoId != prevVideoId
                    val listChanged = update.listId != prevListId
                    val alreadyInList = !update.videoId.isNullOrBlank() &&
                        youtubeQueueState.value.items.any { it.videoId == update.videoId }
                    val serverQueueChanged = update.queueVideoIds.size >= 2 &&
                        normalizedServerQueue != currentListIds
                    val meaningfulListChange = listChanged &&
                        !serverQueueMatchesCurrent &&
                        (YouTubeLoungeClient.isRealPlaylistId(update.listId) ||
                            YouTubeLoungeClient.isRealPlaylistId(prevListId))
                    youtubeQueueState.update { state ->
                        val trimmed = if (videoChanged && !update.videoId.isNullOrBlank()) {
                            val idx = state.items.indexOfFirst { item -> item.videoId == update.videoId }
                            if (idx > 0) state.items.subList(idx, state.items.size) else state.items
                        } else {
                            state.items
                        }
                        state.copy(
                            items = trimmed,
                            currentVideoId = update.videoId,
                            upNextVideoId = update.upNextVideoId,
                            canEdit = YouTubeLoungeClient.isSessionActive() && trimmed.size > 1
                        )
                    }
                    if ((videoChanged && !alreadyInList) || meaningfulListChange || serverQueueChanged) {
                        loadYouTubeQueue()
                    }
                }
                if (youtubeSearchState.value.visible) {
                    youtubeSearchState.update {
                        it.copy(canQueueToTv = YouTubeLoungeClient.isSessionActive())
                    }
                }
            }
        }
    }

    private fun resetYouTubeQueueState() {
        currentYoutubeVideoId = null
        currentYoutubeListId = null
        currentYoutubeQueueIds = emptyList()
        currentYoutubeUpNextId = null
        lastLocalQueueMutationAtMs = 0L
        youtubeQueueLoadJob?.cancel()
        youtubeQueueLoadJob = null
        youtubeQueueState.value = YouTubeQueueUiState()
    }

    private fun loadYouTubeQueue() {
        val videoId = currentYoutubeVideoId
        val listId = currentYoutubeListId
        val loungeIds = currentYoutubeQueueIds
        val upNextId = currentYoutubeUpNextId
        val nowTitle = localNowPlaying.value.first
        val nowChannel = localNowPlaying.value.second

        if (videoId.isNullOrBlank() && loungeIds.isEmpty()) {
            youtubeQueueLoadJob?.cancel()
            youtubeQueueState.update {
                it.copy(
                    queueTitle = null,
                    currentVideoId = null,
                    upNextVideoId = null,
                    items = emptyList(),
                    isLoading = false,
                    error = null
                )
            }
            return
        }

        youtubeQueueLoadJob?.cancel()
        youtubeQueueState.update {
            it.copy(
                currentVideoId = videoId,
                upNextVideoId = upNextId,
                isLoading = it.items.isEmpty(),
                error = null
            )
        }

        youtubeQueueLoadJob = viewModelScope.launch {
            runCatching {
                val isPlaylist = YouTubeLoungeClient.isRealPlaylistId(listId)
                suspend fun resolveLoungeItems(): List<YouTubeVideoItem> {
                    val uniqueIds = YouTubeLoungeClient.sliceQueueFromCurrent(
                        videoIds = loungeIds,
                        currentVideoId = videoId,
                        limit = 20
                    )
                    return coroutineScope {
                        uniqueIds.map { id ->
                            async {
                                resolveQueueItem(
                                    id = id,
                                    fallbackTitle = if (id == videoId) nowTitle else null,
                                    fallbackChannel = if (id == videoId) nowChannel else null
                                )
                            }
                        }.mapNotNull { it.await() }
                    }
                }

                if (!isPlaylist && loungeIds.size >= 2) {
                    null to resolveLoungeItems()
                } else {
                    val targetVideoId = videoId ?: loungeIds.first()
                    val queueResult = YouTubeSearchClient.fetchUpNextQueue(
                        videoId = targetVideoId,
                        playlistId = listId
                    )
                    if (isPlaylist &&
                        queueResult.queueTitle == null &&
                        loungeIds.size >= 2 &&
                        (videoId == null || videoId in loungeIds)
                    ) {
                        null to resolveLoungeItems()
                    } else {
                        val ordered = linkedMapOf<String, YouTubeVideoItem>()
                        val existingCurrent = queueResult.items.firstOrNull { it.videoId == targetVideoId }
                        if (existingCurrent == null) {
                            resolveQueueItem(
                                id = targetVideoId,
                                fallbackTitle = nowTitle,
                                fallbackChannel = nowChannel
                            )?.let { ordered[targetVideoId] = it }
                        }
                        if (existingCurrent != null) {
                            for (item in queueResult.items) {
                                ordered.putIfAbsent(item.videoId, item)
                            }
                            if (!isPlaylist &&
                                !upNextId.isNullOrBlank() &&
                                upNextId != targetVideoId &&
                                ordered.containsKey(targetVideoId)
                            ) {
                                val upNextItem = ordered.remove(upNextId)
                                    ?: resolveQueueItem(upNextId, null, null)
                                if (upNextItem != null) {
                                    val rebuilt = linkedMapOf<String, YouTubeVideoItem>()
                                    for ((id, item) in ordered) {
                                        rebuilt[id] = item
                                        if (id == targetVideoId) {
                                            rebuilt[upNextId] = upNextItem
                                        }
                                    }
                                    ordered.clear()
                                    ordered.putAll(rebuilt)
                                }
                            }
                        } else {
                            if (!isPlaylist && !upNextId.isNullOrBlank() && upNextId != targetVideoId) {
                                val upNextItem = queueResult.items.firstOrNull { it.videoId == upNextId }
                                    ?: resolveQueueItem(upNextId, null, null)
                                if (upNextItem != null) {
                                    ordered.putIfAbsent(upNextId, upNextItem)
                                }
                            }
                            for (item in queueResult.items) {
                                ordered.putIfAbsent(item.videoId, item)
                            }
                        }
                        val rawList = ordered.values.toList()
                        val currentIdx = rawList.indexOfFirst { it.videoId == targetVideoId }
                        val finalList = if (currentIdx > 0) {
                            rawList.subList(currentIdx, rawList.size)
                        } else {
                            rawList
                        }
                        queueResult.queueTitle to finalList
                    }
                }
            }.onSuccess { (queueTitle, items) ->
                youtubeQueueState.update {
                    it.copy(
                        queueTitle = queueTitle,
                        currentVideoId = currentYoutubeVideoId ?: videoId,
                        upNextVideoId = currentYoutubeUpNextId ?: upNextId,
                        items = items,
                        isLoading = false,
                        error = null,
                        canEdit = YouTubeLoungeClient.isSessionActive() && items.size > 1,
                        actionError = null
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) return@launch
                youtubeQueueState.update {
                    it.copy(
                        isLoading = false,
                        error = AppLocaleManager.tr(
                            ru = "Не удалось загрузить очередь воспроизведения. Проверьте интернет.",
                            en = "Could not load playback queue. Check your connection.",
                            fr = "Impossible de charger la file de lecture. Vérifiez votre connexion.",
                            es = "No se pudo cargar la cola de reproducción. Revisa tu conexión.",
                            de = "Wiedergabeliste konnte nicht geladen werden. Prüfe deine Verbindung.",
                            ar = "تعذر تحميل قائمة التشغيل. تحقق من اتصالك بالإنترنت.",
                            zhHant = "無法載入播放佇列。請檢查網路連線。",
                            ko = "재생 대기열을 불러오지 못했습니다. 연결을 확인하세요.",
                            ja = "再生キューを読み込めませんでした。接続を確認してください。"
                        )
                    )
                }
            }
        }
    }

    private suspend fun resolveQueueItem(
        id: String,
        fallbackTitle: String?,
        fallbackChannel: String?
    ): YouTubeVideoItem? {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return null
        val meta = YouTubeLoungeClient.fetchVideoMetadata(cleanId)
        val title = meta?.first?.takeIf { it.isNotBlank() }
            ?: fallbackTitle?.takeIf { it.isNotBlank() }
            ?: return null
        val channel = meta?.second?.takeIf { it.isNotBlank() }
            ?: fallbackChannel?.takeIf { it.isNotBlank() }
            ?: "YouTube"
        return YouTubeVideoItem(
            videoId = cleanId,
            title = title,
            channelName = channel,
            duration = "",
            thumbnailUrl = "https://i.ytimg.com/vi/$cleanId/mqdefault.jpg"
        )
    }

    fun moveYouTubeQueueItem(fromIndex: Int, toIndex: Int) {
        val currentState = youtubeQueueState.value
        val currentItems = currentState.items
        if (fromIndex !in currentItems.indices) return
        val activeId = (currentState.currentVideoId ?: currentYoutubeVideoId)
            ?.takeIf { id -> currentItems.any { it.videoId == id } }
            ?: currentItems.firstOrNull()?.videoId
            ?: return
        val pinnedCurrentAtZero = currentItems.firstOrNull()?.videoId == activeId
        if (pinnedCurrentAtZero && fromIndex == 0) return
        val minIndex = if (pinnedCurrentAtZero) 1 else 0
        val safeToIndex = toIndex.coerceIn(minIndex, currentItems.lastIndex)
        if (fromIndex == safeToIndex) return

        val reordered = currentItems.toMutableList()
        val moved = reordered.removeAt(fromIndex)
        reordered.add(safeToIndex, moved)

        val newIds = reordered.map { it.videoId }
        val activeIndex = newIds.indexOf(activeId).coerceAtLeast(0)
        val nextUpNext = newIds.getOrNull(activeIndex + 1)

        currentYoutubeQueueIds = newIds
        currentYoutubeListId = null
        currentYoutubeUpNextId = nextUpNext
        lastLocalQueueMutationAtMs = System.currentTimeMillis()

        youtubeQueueState.update {
            it.copy(
                items = reordered,
                currentVideoId = activeId,
                upNextVideoId = nextUpNext,
                canEdit = YouTubeLoungeClient.isSessionActive() && reordered.size > 1,
                actionError = null
            )
        }

        viewModelScope.launch {
            val ok = YouTubeLoungeClient.setPlaylistQueue(
                videoId = activeId,
                videoIds = newIds,
                currentIndex = activeIndex
            )
            if (!ok) {
                youtubeQueueState.update {
                    it.copy(
                        actionError = AppLocaleManager.tr(
                            ru = "Не удалось обновить порядок очереди на ТВ",
                            en = "Could not update queue order on TV",
                            fr = "Impossible de mettre à jour l'ordre de la file sur la TV",
                            es = "No se pudo actualizar el orden de la cola en el TV",
                            de = "Reihenfolge der Warteschlange auf dem TV konnte nicht aktualisiert werden",
                            ar = "تعذر تحديث ترتيب القائمة على التلفاز",
                            zhHant = "無法更新電視上的佇列順序",
                            ko = "TV에서 대기열 순서를 업데이트하지 못했습니다",
                            ja = "テレビ上のキュー順序を更新できませんでした"
                        )
                    )
                }
                loadYouTubeQueue()
            }
        }
    }

    fun moveYouTubeQueueItemNext(videoId: String) {
        val currentState = youtubeQueueState.value
        val items = currentState.items
        val fromIndex = items.indexOfFirst { it.videoId == videoId }
        if (fromIndex < 0) return
        val currId = currentState.currentVideoId ?: currentYoutubeVideoId
        val currIdx = currId?.let { cid -> items.indexOfFirst { it.videoId == cid } } ?: -1
        if (fromIndex == currIdx) return
        val targetIndex = if (currIdx >= 0) {
            if (fromIndex < currIdx) currIdx else (currIdx + 1).coerceAtMost(items.lastIndex)
        } else {
            0
        }
        moveYouTubeQueueItem(fromIndex, targetIndex)
    }

    fun removeYouTubeQueueItem(videoId: String) {
        val currentState = youtubeQueueState.value
        val items = currentState.items
        val removedIndex = items.indexOfFirst { it.videoId == videoId }
        if (removedIndex < 0 || items.size <= 1) return

        val hadServerQueue = currentYoutubeQueueIds.size >= 2 && videoId in currentYoutubeQueueIds
        val remaining = items.filterNot { it.videoId == videoId }
        val remainingIds = remaining.map { it.videoId }
        val currId = currentState.currentVideoId ?: currentYoutubeVideoId
        val wasCurrent = (videoId == currId)
        val nextActiveItem = if (wasCurrent) {
            remaining[removedIndex.coerceAtMost(remaining.lastIndex)]
        } else {
            remaining.firstOrNull { it.videoId == currId } ?: remaining.first()
        }
        val activeId = nextActiveItem.videoId
        val activeIndex = remainingIds.indexOf(activeId).coerceAtLeast(0)
        val nextUpNext = remainingIds.getOrNull(activeIndex + 1)

        currentYoutubeQueueIds = remainingIds
        currentYoutubeListId = null
        currentYoutubeUpNextId = nextUpNext
        lastLocalQueueMutationAtMs = System.currentTimeMillis()
        if (wasCurrent) {
            currentYoutubeVideoId = activeId
            localMediaPlaybackState.value = MediaPlaybackState.PLAYING
            localNowPlaying.value = nextActiveItem.title to nextActiveItem.channelName
        }

        youtubeQueueState.update {
            it.copy(
                items = remaining,
                currentVideoId = activeId,
                upNextVideoId = nextUpNext,
                canEdit = YouTubeLoungeClient.isSessionActive() && remaining.size > 1,
                actionError = null
            )
        }

        viewModelScope.launch {
            val ok = if (wasCurrent) {
                YouTubeLoungeClient.setPlaylistQueue(
                    videoId = activeId,
                    videoIds = remainingIds,
                    currentIndex = activeIndex,
                    currentTimeSec = 0
                )
            } else if (hadServerQueue) {
                YouTubeLoungeClient.removeVideoFromQueue(videoId) ||
                    YouTubeLoungeClient.setPlaylistQueue(
                        videoId = activeId,
                        videoIds = remainingIds,
                        currentIndex = activeIndex
                    )
            } else {
                YouTubeLoungeClient.setPlaylistQueue(
                    videoId = activeId,
                    videoIds = remainingIds,
                    currentIndex = activeIndex
                )
            }
            if (!ok) {
                youtubeQueueState.update {
                    it.copy(
                        actionError = AppLocaleManager.tr(
                            ru = "Не удалось удалить видео из очереди на ТВ",
                            en = "Could not remove video from TV queue",
                            fr = "Impossible de retirer la vidéo de la file sur la TV",
                            es = "No se pudo quitar el video de la cola del TV",
                            de = "Video konnte nicht aus der TV-Warteschlange entfernt werden",
                            ar = "تعذرت إزالة الفيديو من قائمة التلفاز",
                            zhHant = "無法從電視佇列移除影片",
                            ko = "TV 대기열에서 동영상을 삭제하지 못했습니다",
                            ja = "テレビのキューから動画を削除できませんでした"
                        )
                    )
                }
                loadYouTubeQueue()
            }
        }
    }

    fun enqueueYouTubeVideo(video: YouTubeVideoItem, playNext: Boolean) {
        viewModelScope.launch {
            val ok = if (playNext) {
                YouTubeLoungeClient.insertVideoNext(video.videoId)
            } else {
                YouTubeLoungeClient.addVideoToQueue(video.videoId)
            }
            if (ok) {
                val toastText = if (playNext) {
                    AppLocaleManager.tr(
                        ru = "Далее: ${video.title}",
                        en = "Playing next: ${video.title}",
                        fr = "À suivre : ${video.title}",
                        es = "Siguiente: ${video.title}",
                        de = "Als Nächstes: ${video.title}",
                        ar = "التالي: ${video.title}",
                        zhHant = "下一部：${video.title}",
                        ko = "다음 재생: ${video.title}",
                        ja = "次に再生：${video.title}"
                    )
                } else {
                    AppLocaleManager.tr(
                        ru = "Добавлено в очередь: ${video.title}",
                        en = "Added to queue: ${video.title}",
                        fr = "Ajouté à la file : ${video.title}",
                        es = "Agregado a la cola: ${video.title}",
                        de = "Zur Warteschlange hinzugefügt: ${video.title}",
                        ar = "تمت الإضافة إلى القائمة: ${video.title}",
                        zhHant = "已加入佇列：${video.title}",
                        ko = "대기열에 추가됨: ${video.title}",
                        ja = "キューに追加：${video.title}"
                    )
                }
                activeController().showToast(toastText)
            }
        }
    }

    fun searchYouTube(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        youtubeSearchJob?.cancel()
        youtubeSearchState.update {
            it.copy(
                visible = true,
                query = clean,
                isLoading = true,
                error = null,
                canQueueToTv = YouTubeLoungeClient.isSessionActive()
            )
        }
        youtubeSearchJob = viewModelScope.launch {
            runCatching { YouTubeSearchClient.search(clean) }
                .onSuccess { items ->
                    youtubeSearchState.update {
                        it.copy(results = items, isLoading = false, error = null)
                    }
                }
                .onFailure { err ->
                    if (err is CancellationException) return@launch
                    youtubeSearchState.update {
                        it.copy(
                            isLoading = false,
                            error = AppLocaleManager.tr(
                                ru = "Ошибка поиска YouTube. Проверьте интернет и попробуйте снова.",
                                en = "YouTube search failed. Check your connection and try again.",
                                fr = "Échec de la recherche YouTube. Vérifiez votre connexion et réessayez.",
                                es = "Error en la búsqueda de YouTube. Revisa tu conexión e inténtalo de nuevo.",
                                de = "YouTube-Suche fehlgeschlagen. Prüfe deine Verbindung und versuche es erneut.",
                                ar = "فشل بحث YouTube. تحقق من اتصالك وحاول مرة أخرى.",
                                zhHant = "YouTube 搜尋失敗。請檢查連線後重試。",
                                ko = "YouTube 검색에 실패했습니다. 연결을 확인하고 다시 시도하세요.",
                                ja = "YouTube 検索に失敗しました。接続を確認して再試行してください。"
                            )
                        )
                    }
                }
        }
    }

    fun playYouTubeVideo(video: YouTubeVideoItem) {
        youtubeSearchState.update { it.copy(visible = false) }
        youtubeQueueState.update { it.copy(visible = false) }
        currentYoutubeVideoId = video.videoId
        currentYoutubeListId = null
        currentYoutubeQueueIds = emptyList()
        currentYoutubeUpNextId = null
        localMediaPlaybackState.value = MediaPlaybackState.PLAYING
        localNowPlaying.value = video.title to video.channelName
        setControlMode(
            mode = ControlMode.APP_CONTEXT,
            persist = true,
            contextAppId = "youtube.leanback.v4"
        )
        viewModelScope.launch {
            val tv = activeTvState.value
            if (tv.status == ConnectionStatus.CONNECTED) {
                val handledViaLounge = tv.foregroundAppId in YOUTUBE_APP_IDS &&
                    YouTubeLoungeClient.isSessionActive() &&
                    YouTubeLoungeClient.playSingleVideo(video.videoId)
                if (!handledViaLounge) {
                    activeController().playYouTubeVideo(video.videoId)
                }
            } else {
                pendingYouTubeVideoId = video.videoId
                onAppResumed()
            }
        }
    }

    fun playYouTubeQueueItem(video: YouTubeVideoItem) {
        val queueItems = youtubeQueueState.value.items
        val listId = currentYoutubeListId
        val loungeQueueIds = currentYoutubeQueueIds
        val targetIndex = queueItems.indexOfFirst { it.videoId == video.videoId }
        val trimmedItems = if (targetIndex > 0) {
            queueItems.subList(targetIndex, queueItems.size)
        } else {
            queueItems
        }
        val nextUpNextId = trimmedItems.getOrNull(1)?.videoId

        youtubeSearchState.update { it.copy(visible = false) }
        currentYoutubeVideoId = video.videoId
        currentYoutubeUpNextId = nextUpNextId
        if (trimmedItems.size >= 2 && !YouTubeLoungeClient.isRealPlaylistId(listId)) {
            currentYoutubeListId = null
            currentYoutubeQueueIds = trimmedItems.map { it.videoId }
        } else if (video.videoId !in loungeQueueIds && !YouTubeLoungeClient.isRealPlaylistId(listId)) {
            currentYoutubeListId = null
            currentYoutubeQueueIds = emptyList()
        }
        lastLocalQueueMutationAtMs = System.currentTimeMillis()
        youtubeQueueState.update {
            it.copy(
                items = trimmedItems,
                currentVideoId = video.videoId,
                upNextVideoId = nextUpNextId,
                canEdit = YouTubeLoungeClient.isSessionActive() && trimmedItems.size > 1,
                actionError = null
            )
        }
        localMediaPlaybackState.value = MediaPlaybackState.PLAYING
        localNowPlaying.value = video.title to video.channelName
        setControlMode(
            mode = ControlMode.APP_CONTEXT,
            persist = true,
            contextAppId = "youtube.leanback.v4"
        )
        viewModelScope.launch {
            val tv = activeTvState.value
            if (tv.status == ConnectionStatus.CONNECTED) {
                val handledViaLounge = if (
                    tv.foregroundAppId in YOUTUBE_APP_IDS &&
                    YouTubeLoungeClient.isSessionActive()
                ) {
                    when {
                        YouTubeLoungeClient.isRealPlaylistId(listId) && loungeQueueIds.size < 2 -> {
                            YouTubeLoungeClient.setPlaylistByListId(
                                videoId = video.videoId,
                                listId = listId!!,
                                currentIndex = null,
                                currentTimeSec = 0
                            )
                        }
                        trimmedItems.size >= 2 -> {
                            YouTubeLoungeClient.setPlaylistQueue(
                                videoId = video.videoId,
                                videoIds = trimmedItems.map { it.videoId },
                                currentIndex = 0,
                                currentTimeSec = 0
                            )
                        }
                        else -> YouTubeLoungeClient.playSingleVideo(video.videoId)
                    }
                } else {
                    false
                }
                if (!handledViaLounge) {
                    activeController().playYouTubeVideo(video.videoId, playlistId = listId)
                }
            } else {
                pendingYouTubeVideoId = video.videoId
                onAppResumed()
            }
        }
    }

    fun sendText(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        keyboardSheetVisible.value = false
        viewModelScope.launch {
            if (activeTvState.value.status == ConnectionStatus.CONNECTED) {
                activeController().sendText(clean)
            } else {
                pendingText = clean
                onAppResumed()
            }
        }
    }

    fun deleteCharacters() {
        viewModelScope.launch { activeController().deleteCharacters(1) }
    }

    fun movePointer(dx: Int, dy: Int) {
        viewModelScope.launch { activeController().movePointer(dx, dy) }
    }

    fun clickPointer() {
        viewModelScope.launch { activeController().clickPointer() }
    }

    fun scrollPointer(dx: Int, dy: Int) {
        viewModelScope.launch { activeController().scrollPointer(dx, dy) }
    }

    fun refreshCatalog() {
        viewModelScope.launch { activeController().refreshCatalog() }
    }

    fun setUtilitiesSheetVisible(visible: Boolean) {
        if (visible && !billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        utilitiesSheetVisible.value = visible
    }

    fun openPaywall(showAllPlans: Boolean = false) {
        billingManager.clearError()
        paywallShowAllPlans.value = showAllPlans
        paywallVisible.value = true
    }

    fun dismissPaywall() {
        paywallVisible.value = false
    }

    fun continueFreeTier() {
        billingManager.continueFree()
        paywallVisible.value = false
    }

    fun purchasePlan(activity: Activity?, plan: BillingPlan) {
        billingManager.launchPurchase(activity, plan)
        if (billingManager.entitlement.value.hasProAccess) {
            paywallVisible.value = false
        }
    }

    fun restorePurchases() {
        billingManager.restorePurchases()
    }

    fun dismissLifetimeCancelReminder() {
        billingManager.dismissLifetimeCancelReminder()
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        if (enabled && !billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        keepScreenAwake.value = enabled
        pairingStore.saveKeepScreenAwake(enabled)
    }

    fun setBackgroundKeepAlive(enabled: Boolean) {
        if (enabled && !billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        backgroundKeepAlive.value = enabled
        pairingStore.saveBackgroundKeepAlive(enabled)
    }

    fun renameSavedDevice(deviceId: String, newName: String) {
        if (!billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        val renamed = pairingStore.renameDevice(deviceId, newName) ?: return
        savedDevices.value = pairingStore.getSavedDevices()
        if (activeDevice.value?.id == deviceId) {
            activeDevice.value = renamed
        }
        if (lastConnectedDevice?.id == deviceId) {
            lastConnectedDevice = renamed
        }
    }

    private fun syncKeepAliveService(state: MainUiState) {
        val hasPro = state.entitlement.hasProAccess
        val isConnected = state.tvState.status == ConnectionStatus.CONNECTED
        val hasPlayingMedia = !state.nowPlayingTitle.isNullOrBlank() || state.isMediaPlaying || state.isMediaPaused
        val shouldRun = hasPro && isConnected && (state.backgroundKeepAlive || hasPlayingMedia)
        if (!shouldRun) {
            RemoteKeepAliveService.stop(getApplication())
            return
        }
        val tvName = state.tvState.device?.name ?: state.activeDevice?.name ?: "Smart TV"
        val title = state.nowPlayingTitle?.takeIf { it.isNotBlank() } ?: tvName
        val subtitle = state.nowPlayingSubtitle?.takeIf { it.isNotBlank() } ?: tvName
        val artworkUrl = currentYoutubeVideoId?.takeIf { it.isNotBlank() }?.let {
            "https://i.ytimg.com/vi/$it/hqdefault.jpg"
        }
        RemoteKeepAliveService.startOrUpdate(
            context = getApplication(),
            title = title,
            subtitle = subtitle,
            isPlaying = state.isMediaPlaying,
            artworkUrl = artworkUrl
        )
    }

    fun getSupportWhatsAppPhone(): String {
        val defaultPhone = BrandConfig.supportWhatsAppPhone
            .trim()
            .takeIf { it.isNotEmpty() }
            ?.let { if (it.startsWith("+")) it else "+$it" }
            .orEmpty()
        return pairingStore.getSupportWhatsAppPhone(defaultPhone)
    }

    fun saveSupportWhatsAppPhone(phone: String) {
        pairingStore.saveSupportWhatsAppPhone(phone)
    }

    fun getSavedSupportCity(): String? = pairingStore.getSupportCity()

    fun saveSupportCity(city: String) {
        pairingStore.saveSupportCity(city)
    }

    fun dismissWolGuide() {
        wolGuideDismissed.value = true
        pairingStore.setWolGuideDismissed(true)
    }

    fun openTvSettings() {
        viewModelScope.launch {
            activeController().launchApp("com.palm.app.settings")
        }
    }

    fun startSleepTimer(minutes: Int) {
        if (!billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        val clampedMinutes = minutes.coerceAtLeast(1)
        val totalMs = clampedMinutes * 60_000L
        val endAtEpochMs = System.currentTimeMillis() + totalMs
        val deviceId = currentDeviceKeyId()
        sleepTimerTickJob?.cancel()
        sleepTimerTickJob = null

        viewModelScope.launch {
            val isConnected = activeTvState.value.status == ConnectionStatus.CONNECTED
            val nativeAccepted = if (isConnected) {
                activeController().setNativeSleepTimer(clampedMinutes)
            } else {
                false
            }
            if (nativeAccepted) {
                SleepTimerManager.startNativeTimer(getApplication(), deviceId, endAtEpochMs)
                startSleepTimerUiTicker(endAtEpochMs, SleepTimerMode.TV_NATIVE, deviceId)
                activeController().showToast(
                    AppLocaleManager.tr(
                        ru = "Таймер сна ТВ: выключение через $clampedMinutes мин",
                        en = "TV sleep timer: turns off in ${clampedMinutes}m",
                        fr = "Minuterie TV : extinction dans ${clampedMinutes} min",
                        es = "Temporizador del TV: se apaga en ${clampedMinutes} min",
                        de = "TV-Sleep-Timer: schaltet in ${clampedMinutes} Min. aus",
                        ar = "مؤقت نوم التلفاز: الإغلاق خلال $clampedMinutes د",
                        zhHant = "電視睡眠定時器：${clampedMinutes} 分鐘後關機",
                        ko = "TV 취침 예약: ${clampedMinutes}분 후 꺼짐",
                        ja = "テレビ スリープタイマー：${clampedMinutes} 分後にオフ"
                    )
                )
            } else {
                SleepTimerManager.startBackgroundTimer(getApplication(), deviceId, endAtEpochMs)
                startSleepTimerUiTicker(endAtEpochMs, SleepTimerMode.APP_BACKGROUND, deviceId)
                if (isConnected) {
                    activeController().showToast(
                        AppLocaleManager.tr(
                            ru = "Таймер сна: выключение через $clampedMinutes мин",
                            en = "Sleep timer: TV will turn off in ${clampedMinutes}m",
                            fr = "Minuterie de veille : extinction dans ${clampedMinutes} min",
                            es = "Temporizador: el TV se apagará en ${clampedMinutes} min",
                            de = "Sleep-Timer: TV schaltet in ${clampedMinutes} Min. aus",
                            ar = "مؤقت النوم: سيُغلق التلفاز خلال $clampedMinutes د",
                            zhHant = "睡眠定時器：電視將於 ${clampedMinutes} 分鐘後關機",
                            ko = "취침 예약: ${clampedMinutes}분 후 TV 꺼짐",
                            ja = "スリープタイマー：${clampedMinutes} 分後にテレビがオフになります"
                        )
                    )
                }
            }
        }
    }

    private fun startSleepTimerUiTicker(
        endAtEpochMs: Long,
        mode: SleepTimerMode,
        deviceId: String
    ) {
        sleepTimerTickJob?.cancel()
        sleepTimerTickJob = viewModelScope.launch {
            while (true) {
                if (SleepTimerManager.state.value.endAtEpochMs != endAtEpochMs) {
                    break
                }
                val rem = SleepTimerManager.computeRemainingSec(endAtEpochMs, System.currentTimeMillis())
                if (rem <= 0) {
                    if (mode == SleepTimerMode.TV_NATIVE) {
                        pairingStore.clearSleepTimer()
                        SleepTimerManager.clearLocalState()
                    } else {
                        withContext(Dispatchers.IO) {
                            SleepTimerManager.fireBackgroundTimerIfPending(getApplication())
                        }
                    }
                    break
                }
                SleepTimerManager.updateRemaining(endAtEpochMs, mode, deviceId)
                delay(1000L)
            }
        }
    }

    fun cancelSleepTimer() {
        val currentMode = SleepTimerManager.state.value.mode
        sleepTimerTickJob?.cancel()
        sleepTimerTickJob = null
        SleepTimerManager.cancel(getApplication())
        if (currentMode == SleepTimerMode.TV_NATIVE && activeTvState.value.status == ConnectionStatus.CONNECTED) {
            viewModelScope.launch {
                activeController().setNativeSleepTimer(null)
            }
        }
    }

    fun launchScreenTest(pattern: ScreenTestPattern) {
        if (!billingManager.entitlement.value.hasProAccess) {
            openPaywall(showAllPlans = false)
            return
        }
        screenTestStatus.value = null
        val fgAppId = activeTvState.value.foregroundAppId
        if (activeScreenTestPattern.value != null &&
            screenTestBrowserSeen &&
            fgAppId == "com.webos.app.browser"
        ) {
            screenTestServer.setPattern(pattern)
            activeScreenTestPattern.value = pattern
            return
        }
        viewModelScope.launch {
            val url = withContext(Dispatchers.IO) {
                screenTestServer.startAndBuildUrl(pattern, getApplication())
            }
            if (url == null) {
                screenTestStatus.value = AppLocaleManager.tr(
                    ru = "Не удалось определить локальный IP Wi-Fi для запуска теста",
                    en = "Could not resolve local Wi-Fi IP for screen test",
                    fr = "Impossible de déterminer l'IP Wi-Fi locale pour le test d'écran",
                    es = "No se pudo obtener la IP Wi-Fi local para la prueba de pantalla",
                    de = "Lokale WLAN-IP für Bildschirmtest konnte nicht ermittelt werden",
                    ar = "تعذر تحديد عنوان IP المحلي لشبكة Wi-Fi لبدء اختبار الشاشة",
                    zhHant = "無法取得本機 Wi-Fi IP 以啟動螢幕測試",
                    ko = "화면 테스트를 위한 로컬 Wi-Fi IP를 확인할 수 없습니다",
                    ja = "画面テスト用のローカル Wi-Fi IP を取得できませんでした"
                )
                return@launch
            }
            activeScreenTestPattern.value = pattern
            screenTestBrowserSeen = (activeTvState.value.foregroundAppId == "com.webos.app.browser")
            lastAutoSwitchedAppId = "com.webos.app.browser"
            activeController().openUrlInBrowser(url)
        }
    }

    fun selectScreenTestPattern(pattern: ScreenTestPattern) {
        launchScreenTest(pattern)
    }

    fun stepScreenTestPattern(delta: Int) {
        val current = activeScreenTestPattern.value ?: ScreenTestPattern.DEAD_PIXELS_RED
        val next = ScreenTestPattern.stepSolidFill(current, delta)
        launchScreenTest(next)
    }

    fun closeScreenTest() {
        activeScreenTestPattern.value = null
        screenTestBrowserSeen = false
        screenTestStatus.value = null
        screenTestServer.stop()
        utilitiesSheetVisible.value = false
        pendingSessionRestore = false
        lastAutoSwitchedAppId = "com.webos.app.home"
        setControlMode(ControlMode.SMART_HUB, persist = true, contextAppId = null)
        viewModelScope.launch {
            if (activeTvState.value.pointerSupported) {
                activeController().sendKey(RemoteKey.EXIT)
            } else {
                activeController().launchApp("com.webos.app.home")
            }
        }
    }

    private data class AudioAndInputSlice(
        val roomSoundOutput: String,
        val personalSoundOutput: String,
        val audioPresets: List<AudioOutputPreset>,
        val soundOutputDialogVisible: Boolean,
        val searchInputMode: SearchInputMode,
        val appLanguage: AppLanguage
    )

    private data class ControlsSlice(
        val pressedKey: RemoteKey?,
        val playbackState: MediaPlaybackState,
        val title: String?,
        val subtitle: String?,
        val audioAndInput: AudioAndInputSlice
    )

    private data class DiscoverySlice(
        val discovered: List<TvDevice>,
        val saved: List<TvDevice>,
        val active: TvDevice?,
        val scanning: Boolean,
        val message: String?
    )

    private data class ModeSlice(
        val mode: ControlMode,
        val autoSwitch: Boolean,
        val kbVisible: Boolean,
        val reconnecting: Boolean,
        val showSplash: Boolean,
        val ytSearch: YouTubeSearchUiState,
        val ytQueue: YouTubeQueueUiState
    )

    private data class SupportSlice(
        val detectedGoogleTvNames: List<String>,
        val touchpadSensitivity: Float,
        val diagnosticsReport: NetworkDiagnosticsReport?,
        val isRunningDiagnostics: Boolean,
        val supportSheetVisible: Boolean
    )

    private data class UtilitiesSlice(
        val utilitiesSheetVisible: Boolean,
        val sleepTimerRemainingSec: Int?,
        val sleepTimerMode: SleepTimerMode?,
        val screenTestStatus: String?,
        val activeScreenTestPattern: ScreenTestPattern?,
        val wolGuideDismissed: Boolean,
        val showDevicePicker: Boolean
    )

    private data class MonetizationSlice(
        val entitlement: EntitlementState,
        val paywallVisible: Boolean,
        val paywallShowAllPlans: Boolean,
        val lifetimeCancelReminderVisible: Boolean,
        val keepScreenAwake: Boolean,
        val backgroundKeepAlive: Boolean
    )

    companion object {
        private val YOUTUBE_APP_IDS = setOf(
            "youtube.leanback.v4"
        )
    }
}
