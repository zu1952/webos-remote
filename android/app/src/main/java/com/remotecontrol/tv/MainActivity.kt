package com.remotecontrol.tv

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.monetization.BillingPlan
import com.remotecontrol.tv.core.monetization.MonetizationConfig
import com.remotecontrol.tv.core.storage.PairingStore
import com.remotecontrol.tv.ui.MainViewModel
import com.remotecontrol.tv.ui.components.BrandSplashOverlay
import com.remotecontrol.tv.ui.components.LifetimeCancelReminderDialog
import com.remotecontrol.tv.ui.components.MyTvSupportDialog
import com.remotecontrol.tv.ui.components.PaywallDialog
import com.remotecontrol.tv.ui.components.TvUtilitiesDialog
import com.remotecontrol.tv.ui.screens.ControlHostScreen
import com.remotecontrol.tv.ui.screens.DiscoveryScreen
import com.remotecontrol.tv.ui.theme.RemoteControlTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        val savedLang = PairingStore(newBase).getAppLanguage()
        AppLocaleManager.updateCurrent(savedLang)
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase, savedLang))
    }

    private fun changeAppLanguage(language: AppLanguage) {
        if (vm.setAppLanguage(language)) {
            recreate()
        }
    }

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spokenText.isNullOrEmpty()) {
                vm.onVoiceResult(spokenText)
            }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private fun startSleepTimerWithNotificationPermission(minutes: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.startSleepTimer(minutes)
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, AppLocaleManager.speechRecognitionLocale())
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
        }
        runCatching {
            voiceLauncher.launch(intent)
        }.onFailure {
            vm.setKeyboardSheetVisible(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            RemoteControlTheme {
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            vm.onAppResumed()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val shouldKeepAwake = uiState.keepScreenAwake && uiState.entitlement.hasProAccess
                LaunchedEffect(shouldKeepAwake) {
                    if (shouldKeepAwake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
                val active = uiState.activeDevice
                val showRemote = !uiState.showDevicePicker &&
                    active != null &&
                    uiState.tvState.status != ConnectionStatus.PAIRING_REQUIRED &&
                    (uiState.tvState.status == ConnectionStatus.CONNECTED || vm.hasSavedPairingKey(active))
                BackHandler(enabled = uiState.showDevicePicker && uiState.activeDevice != null) {
                    vm.closeDevicePicker()
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (showRemote) {
                        ControlHostScreen(
                            state = uiState,
                            onSelectMode = vm::selectMode,
                            onOpenActiveApp = vm::openActiveAppControls,
                            onOpenSmartHub = vm::openSmartHub,
                            onReconnect = {
                                val dev = uiState.tvState.device ?: uiState.activeDevice
                                if (dev != null) {
                                    vm.connect(dev)
                                }
                            },
                            onDisconnect = vm::disconnect,
                            onOpenDevicePicker = vm::openDevicePicker,
                            onSendKey = vm::sendKey,
                            onTogglePlayPause = vm::toggleMediaPlayPause,
                            onAppContextOk = vm::onAppContextOk,
                            onNextVideo = vm::nextVideo,
                            onLaunchApp = vm::launchApp,
                            onSwitchInput = vm::switchInput,
                            onOpenChannel = vm::openChannel,
                            onSetMute = vm::setMute,
                            onToggleSoundOutput = vm::toggleSoundOutput,
                            onOpenSoundOutputConfig = { vm.setSoundOutputDialogVisible(true) },
                            onCloseSoundOutputConfig = { vm.setSoundOutputDialogVisible(false) },
                            onUpdateSoundOutputRole = vm::updateSoundOutputRole,
                            onActivateSoundOutput = vm::activateSoundOutput,
                            onAddAudioPreset = vm::addAudioPreset,
                            onAddAudioPresetForOutput = vm::addAudioPresetForOutput,
                            onUpdateAudioPreset = vm::updateAudioPreset,
                            onDeleteAudioPreset = vm::deleteAudioPreset,
                            onSendText = vm::sendText,
                            onDeleteChar = vm::deleteCharacters,
                            onVoiceInput = ::startVoiceInput,
                            onToggleSearchInputMode = vm::toggleSearchInputMode,
                            onOpenYouTubeSearch = vm::openYouTubeSearch,
                            onCloseYouTubeSearch = vm::closeYouTubeSearch,
                            onSearchYouTube = vm::searchYouTube,
                            onOpenYouTubeQueue = vm::openYouTubeQueue,
                            onCloseYouTubeQueue = vm::closeYouTubeQueue,
                            onRefreshYouTubeQueue = vm::refreshYouTubeQueue,
                            onOpenSearchFromQueue = vm::openSearchFromQueue,
                            onPairYouTubeTvCode = vm::pairYouTubeWithTvCode,
                            onPlayYouTubeVideo = vm::playYouTubeVideo,
                            onPlayYouTubeQueueVideo = vm::playYouTubeQueueItem,
                            onEnqueueYouTubeVideo = vm::enqueueYouTubeVideo,
                            onMoveYouTubeQueueItem = vm::moveYouTubeQueueItem,
                            onMoveYouTubeQueueItemNext = vm::moveYouTubeQueueItemNext,
                            onRemoveYouTubeQueueItem = vm::removeYouTubeQueueItem,
                            onMovePointer = vm::movePointer,
                            onClickPointer = vm::clickPointer,
                            onScrollPointer = vm::scrollPointer,
                            onShowKeyboard = vm::setKeyboardSheetVisible,
                            onOpenSupport = { vm.setSupportSheetVisible(true) },
                            onOpenUtilities = { vm.setUtilitiesSheetVisible(true) },
                            onOpenTvSettings = vm::openTvSettings,
                            onDismissWolGuide = vm::dismissWolGuide,
                            onTrustNewCertificate = vm::trustNewCertificateAndReconnect,
                            onOpenPaywall = vm::openPaywall
                        )
                    } else {
                        DiscoveryScreen(
                            state = uiState,
                            canReturnToRemote = uiState.showDevicePicker && uiState.activeDevice != null,
                            onReturnToRemote = vm::closeDevicePicker,
                            onScan = vm::scanDevices,
                            onConnect = vm::connect,
                            onAddManual = vm::addAndConnectByIp,
                            onWake = vm::wakeDevice,
                            onRemoveSaved = vm::removeSavedDevice,
                            onRenameSaved = vm::renameSavedDevice,
                            onRunDiagnostics = vm::runNetworkDiagnostics,
                            onOpenSupport = { vm.setSupportSheetVisible(true) },
                            onSelectLanguage = ::changeAppLanguage,
                            onDismissWolGuide = vm::dismissWolGuide,
                            onTrustNewCertificate = vm::trustNewCertificateAndReconnect,
                            onOpenPaywall = vm::openPaywall
                        )
                    }

                    if (uiState.supportSheetVisible) {
                        MyTvSupportDialog(
                            device = uiState.tvState.device
                                ?: uiState.activeDevice
                                ?: uiState.savedDevices.firstOrNull(),
                            tvState = uiState.tvState,
                            isConnected = uiState.tvState.status == ConnectionStatus.CONNECTED,
                            diagnosticsReport = uiState.diagnosticsReport,
                            currentLanguage = uiState.appLanguage,
                            initialWhatsAppPhone = vm.getSupportWhatsAppPhone(),
                            savedCity = vm.getSavedSupportCity(),
                            entitlement = uiState.entitlement,
                            keepScreenAwake = uiState.keepScreenAwake,
                            backgroundKeepAlive = uiState.backgroundKeepAlive,
                            onToggleKeepScreenAwake = vm::setKeepScreenAwake,
                            onToggleBackgroundKeepAlive = vm::setBackgroundKeepAlive,
                            onOpenPaywall = vm::openPaywall,
                            onPurchasePlan = { plan -> vm.purchasePlan(this@MainActivity, plan) },
                            onRestorePurchases = vm::restorePurchases,
                            onSelectLanguage = ::changeAppLanguage,
                            onSaveWhatsAppPhone = vm::saveSupportWhatsAppPhone,
                            onSaveCity = vm::saveSupportCity,
                            onOpenTvSettings = vm::openTvSettings,
                            onDismiss = { vm.setSupportSheetVisible(false) }
                        )
                    }

                    if (uiState.utilitiesSheetVisible) {
                        TvUtilitiesDialog(
                            sleepTimerRemainingSec = uiState.sleepTimerRemainingSec,
                            sleepTimerMode = uiState.sleepTimerMode,
                            screenTestStatus = uiState.screenTestStatus,
                            activeScreenTestPattern = uiState.activeScreenTestPattern,
                            showProBadges = uiState.entitlement.showProBadges,
                            onStartSleepTimer = ::startSleepTimerWithNotificationPermission,
                            onCancelSleepTimer = vm::cancelSleepTimer,
                            onLaunchScreenTest = vm::launchScreenTest,
                            onSelectScreenTestPattern = vm::selectScreenTestPattern,
                            onStepScreenTest = vm::stepScreenTestPattern,
                            onCloseScreenTest = vm::closeScreenTest,
                            onDismiss = { vm.setUtilitiesSheetVisible(false) }
                        )
                    }

                    if (uiState.paywallVisible && !uiState.showSplash) {
                        PaywallDialog(
                            entitlement = uiState.entitlement,
                            initialShowAllPlans = uiState.paywallShowAllPlans,
                            onStartTrialMonthly = { vm.purchasePlan(this@MainActivity, BillingPlan.MONTHLY) },
                            onSelectPlan = { plan -> vm.purchasePlan(this@MainActivity, plan) },
                            onContinueFree = vm::continueFreeTier,
                            onRestorePurchases = vm::restorePurchases,
                            onDismiss = vm::dismissPaywall
                        )
                    }

                    if (uiState.lifetimeCancelReminderVisible) {
                        LifetimeCancelReminderDialog(
                            onOpenSubscriptions = {
                                runCatching {
                                    startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(MonetizationConfig.PLAY_SUBSCRIPTIONS_URL))
                                    )
                                }
                            },
                            onDismiss = vm::dismissLifetimeCancelReminder
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.showSplash,
                        exit = fadeOut(animationSpec = tween(durationMillis = 360))
                    ) {
                        BrandSplashOverlay(
                            brandName = uiState.detectedBrand,
                            isSearching = uiState.isScanning
                        )
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val status = vm.uiState.value.tvState.status
        if (status == ConnectionStatus.CONNECTED) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        vm.onHardwareVolumeKey(RemoteKey.VOLUME_UP)
                    }
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        vm.onHardwareVolumeKey(RemoteKey.VOLUME_DOWN)
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
