package com.remotecontrol.tv.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.AudioOutputPreset
import com.remotecontrol.tv.core.model.AudioPresetIcon
import com.remotecontrol.tv.core.model.AudioPresetLogic
import com.remotecontrol.tv.core.model.AudioPresetTemplate
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.model.ControlMode
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.SearchInputMode
import com.remotecontrol.tv.core.model.TvPlatform
import com.remotecontrol.tv.core.profile.AppProfileRegistry
import com.remotecontrol.tv.driver.webos.WebOsAudioOutputs
import com.remotecontrol.tv.network.YouTubeVideoItem
import com.remotecontrol.tv.ui.MainUiState
import com.remotecontrol.tv.ui.components.AdBanner
import com.remotecontrol.tv.ui.components.AppContextMode
import com.remotecontrol.tv.ui.components.ClassicRemoteMode
import com.remotecontrol.tv.ui.components.DualInputModeButton
import com.remotecontrol.tv.ui.components.RepeatableTonalButton
import com.remotecontrol.tv.ui.components.SlashDualIconContent
import com.remotecontrol.tv.ui.components.SmartHubMode
import com.remotecontrol.tv.ui.components.TrialTopBanner
import com.remotecontrol.tv.ui.components.YouTubeQueueDialog
import com.remotecontrol.tv.ui.components.YouTubeSearchDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlHostScreen(
    state: MainUiState,
    onSelectMode: (ControlMode) -> Unit,
    onOpenActiveApp: () -> Unit,
    onOpenSmartHub: () -> Unit,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenDevicePicker: () -> Unit = onDisconnect,
    onSendKey: (RemoteKey) -> Unit,
    onTogglePlayPause: () -> Unit,
    onAppContextOk: () -> Unit,
    onNextVideo: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onSwitchInput: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onSetMute: (Boolean) -> Unit,
    onToggleSoundOutput: () -> Unit,
    onOpenSoundOutputConfig: () -> Unit,
    onCloseSoundOutputConfig: () -> Unit,
    onUpdateSoundOutputRole: (isPersonal: Boolean, outputId: String) -> Unit,
    onActivateSoundOutput: (outputId: String) -> Unit = {},
    onAddAudioPreset: (AudioPresetTemplate) -> String = { "" },
    onAddAudioPresetForOutput: (String) -> String = { "" },
    onUpdateAudioPreset: (id: String, name: String?, icon: AudioPresetIcon?, outputId: String?) -> Unit = { _, _, _, _ -> },
    onDeleteAudioPreset: (id: String) -> Unit = {},
    onSendText: (String) -> Unit,
    onDeleteChar: () -> Unit,
    onVoiceInput: () -> Unit,
    onToggleSearchInputMode: () -> Unit,
    onOpenYouTubeSearch: () -> Unit,
    onCloseYouTubeSearch: () -> Unit,
    onSearchYouTube: (String) -> Unit,
    onOpenYouTubeQueue: () -> Unit,
    onCloseYouTubeQueue: () -> Unit,
    onRefreshYouTubeQueue: () -> Unit,
    onOpenSearchFromQueue: () -> Unit,
    onPairYouTubeTvCode: (String) -> Unit,
    onPlayYouTubeVideo: (YouTubeVideoItem) -> Unit,
    onPlayYouTubeQueueVideo: (YouTubeVideoItem) -> Unit = onPlayYouTubeVideo,
    onEnqueueYouTubeVideo: (YouTubeVideoItem, Boolean) -> Unit = { _, _ -> },
    onMoveYouTubeQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onMoveYouTubeQueueItemNext: (String) -> Unit = {},
    onRemoveYouTubeQueueItem: (String) -> Unit = {},
    onMovePointer: (Int, Int) -> Unit,
    onClickPointer: () -> Unit,
    onScrollPointer: (Int, Int) -> Unit,
    onShowKeyboard: (Boolean) -> Unit,
    onOpenSupport: () -> Unit,
    onOpenUtilities: () -> Unit,
    onOpenTvSettings: () -> Unit = {},
    onDismissWolGuide: () -> Unit = {},
    onTrustNewCertificate: () -> Unit = {},
    onOpenPaywall: (Boolean) -> Unit = {}
) {
    val tv = state.tvState
    val effectiveDevice = tv.device ?: state.activeDevice
    val effectiveTv = if (tv.device == null && effectiveDevice != null) {
        tv.copy(device = effectiveDevice)
    } else {
        tv
    }
    val profile = AppProfileRegistry.resolve(effectiveTv.foregroundAppId)
    val activeTitle = if (profile.category == com.remotecontrol.tv.core.profile.AppProfileCategory.LIVE_TV) {
        val matched = effectiveTv.currentChannelId?.let { id ->
            effectiveTv.channels.firstOrNull { it.id == id }
        }
        val num = (effectiveTv.currentChannelNumber?.takeIf { it.isNotBlank() } ?: matched?.number)?.trim().orEmpty()
        val name = (effectiveTv.currentChannelName?.takeIf { it.isNotBlank() } ?: matched?.name)?.trim().orEmpty()
        when {
            num.isNotEmpty() && name.isNotEmpty() -> "№$num $name"
            num.isNotEmpty() -> "№$num"
            name.isNotEmpty() -> name
            else -> AppProfileRegistry.displayTitle(
                effectiveTv.foregroundAppId,
                effectiveTv.apps.firstOrNull { it.id == effectiveTv.foregroundAppId }?.title
            )
        }
    } else {
        AppProfileRegistry.displayTitle(
            effectiveTv.foregroundAppId,
            effectiveTv.apps.firstOrNull { it.id == effectiveTv.foregroundAppId }?.title
        )
    }
    val isConnected = effectiveTv.status == ConnectionStatus.CONNECTED
    val isAwake = isConnected && effectiveTv.isPowerOn
    val hasActiveApp = isConnected &&
        !effectiveTv.foregroundAppId.isNullOrBlank() &&
        profile.category != com.remotecontrol.tv.core.profile.AppProfileCategory.HOME_LAUNCHER &&
        profile.category != com.remotecontrol.tv.core.profile.AppProfileCategory.LIVE_TV
    val effectiveMode = if (!isConnected) {
        ControlMode.CLASSIC_REMOTE
    } else {
        state.controlMode
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val headerModifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenDevicePicker)
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                    Column(modifier = headerModifier) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isAwake -> Color(0xFF22C55E)
                                            effectiveTv.status == ConnectionStatus.CONNECTING ||
                                                state.isReconnecting ||
                                                (isConnected && !effectiveTv.isPowerOn) -> Color(0xFFF59E0B)
                                            effectiveTv.status == ConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        }
                                    )
                            )
                            Text(
                                text = effectiveDevice?.name ?: "Smart TV",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_devices_list),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        val hasErrorStatus = effectiveTv.status == ConnectionStatus.ERROR &&
                            !effectiveTv.statusMessage.isNullOrBlank()
                        val sleepOrPowerHint = effectiveTv.statusMessage
                            ?.takeIf { it.isNotBlank() && effectiveTv.isPowerOrStandbyHint }
                        Text(
                            text = when {
                                effectiveTv.status == ConnectionStatus.CONNECTING || state.isReconnecting ->
                                    effectiveTv.statusMessage?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.status_connecting)
                                !isConnected -> sleepOrPowerHint
                                    ?: effectiveTv.statusMessage?.takeIf { hasErrorStatus }
                                    ?: stringResource(R.string.status_off_wake_hint)
                                !effectiveTv.isPowerOn ->
                                    effectiveTv.statusMessage?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.status_sleep_wake_hint)
                                hasErrorStatus -> effectiveTv.statusMessage
                                effectiveTv.isPowerOrStandbyHint && !effectiveTv.statusMessage.isNullOrBlank() ->
                                    effectiveTv.statusMessage
                                else -> stringResource(R.string.status_now_app, activeTitle)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasErrorStatus) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                },
                actions = {
                    val remainingSec = state.sleepTimerRemainingSec
                    if (remainingSec != null) {
                        val mins = ((remainingSec + 59) / 60).coerceAtLeast(1)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenUtilities)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "$mins мин",
                                        en = "${mins}m",
                                        fr = "${mins} min",
                                        es = "${mins} min",
                                        de = "${mins} Min.",
                                        ar = "$mins د",
                                        zhHant = "${mins} 分",
                                        ko = "${mins}분",
                                        ja = "${mins}分"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    IconButton(onClick = onOpenSupport) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = stringResource(R.string.cd_service_info)
                        )
                    }
                }
            )
        },
        bottomBar = {
            Column {
                if (effectiveMode != ControlMode.CLASSIC_REMOTE) {
                    CompactVolumeDock(
                        volume = effectiveTv.volume,
                        isMuted = effectiveTv.isMuted,
                        pressedVolumeKey = state.pressedVolumeKey,
                        showAudioOutputSwitch = effectiveDevice?.platform == TvPlatform.LG_WEBOS && isConnected,
                        currentSoundOutput = effectiveTv.soundOutput,
                        personalSoundOutput = state.personalSoundOutput,
                        audioPresets = state.audioPresets,
                        onVolumeDown = { onSendKey(RemoteKey.VOLUME_DOWN) },
                        onVolumeUp = { onSendKey(RemoteKey.VOLUME_UP) },
                        onToggleMute = { onSetMute(!effectiveTv.isMuted) },
                        onToggleSoundOutput = onToggleSoundOutput,
                        onOpenSoundOutputConfig = onOpenSoundOutputConfig
                    )
                }
                if (state.entitlement.showAds) {
                    AdBanner()
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.entitlement.trialDaysRemaining > 0) {
                TrialTopBanner(
                    daysRemaining = state.entitlement.trialDaysRemaining,
                    onClick = { onOpenPaywall(true) }
                )
            }
            if (isConnected) {
                val modes = listOf(
                    ControlMode.SMART_HUB to stringResource(R.string.tab_smart_hub),
                    ControlMode.CLASSIC_REMOTE to stringResource(R.string.tab_remote)
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    modes.forEachIndexed { index, (mode, label) ->
                        val isSelected = effectiveMode == mode
                        SegmentedButton(
                            selected = isSelected,
                            onClick = { onSelectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }

            if (effectiveTv.tlsPinMismatchHost != null && !effectiveTv.statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = effectiveTv.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(onClick = onTrustNewCertificate) {
                            Text(
                                AppLocaleManager.tr(
                                    ru = "Доверять новому сертификату",
                                    en = "Trust new certificate",
                                    fr = "Faire confiance au nouveau certificat",
                                    es = "Confiar en el nuevo certificado",
                                    de = "Neuem Zertifikat vertrauen",
                                    ar = "الوثوق بالشهادة الجديدة",
                                    zhHant = "信任新憑證",
                                    ko = "새 인증서 신뢰",
                                    ja = "新しい証明書を信頼"
                                )
                            )
                        }
                    }
                }
            }

            if (isConnected && !state.wolGuideDismissed && effectiveTv.wakeOnWifiEnabled != true) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Включение ТВ с телефона (Wake-on-LAN)",
                                    en = "Turn on TV from your phone (Wake-on-LAN)",
                                    fr = "Allumer la TV depuis le téléphone (Wake-on-LAN)",
                                    es = "Encender el TV desde el teléfono (Wake-on-LAN)",
                                    de = "TV vom Smartphone einschalten (Wake-on-LAN)",
                                    ar = "تشغيل التلفاز من هاتفك (Wake-on-LAN)",
                                    zhHant = "從手機開啟電視 (Wake-on-LAN)",
                                    ko = "휴대폰으로 TV 켜기 (Wake-on-LAN)",
                                    ja = "スマホからテレビを起動 (Wake-on-LAN)"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Настройки → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi.",
                                en = "Settings → All Settings → General → External Devices → TV On With Mobile → Turn On via Wi-Fi.",
                                fr = "Paramètres → Tous les paramètres → Général → Appareils externes → Allumage TV via mobile → Activer via Wi-Fi.",
                                es = "Ajustes → Todos los ajustes → General → Dispositivos externos → Encender TV con móvil → Activar mediante Wi-Fi.",
                                de = "Einstellungen → Alle Einstellungen → Allgemein → Externe Geräte → TV über Mobilgerät einschalten → Über WLAN einschalten.",
                                ar = "الإعدادات ← جميع الإعدادات ← عام ← الأجهزة الخارجية ← تشغيل التلفاز عبر الهاتف ← التشغيل عبر Wi-Fi.",
                                zhHant = "設定 → 所有設定 → 一般 → 外部裝置 → 以行動裝置開啟電視 → 透過 Wi-Fi 開啟。",
                                ko = "설정 → 전체 설정 → 일반 → 외부 기기 → 모바일로 TV 켜기 → Wi-Fi로 켜기.",
                                ja = "設定 → すべての設定 → 一般 → 外部機器 → モバイルでTVを起動 → Wi-Fi経由でオン。"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = onOpenTvSettings) {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Настройки ТВ",
                                        en = "TV Settings",
                                        fr = "Paramètres TV",
                                        es = "Ajustes del TV",
                                        de = "TV-Einstellungen",
                                        ar = "إعدادات التلفاز",
                                        zhHant = "電視設定",
                                        ko = "TV 설정",
                                        ja = "テレビ設定"
                                    )
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onDismissWolGuide) {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Понятно",
                                        en = "Got it",
                                        fr = "Compris",
                                        es = "Entendido",
                                        de = "Verstanden",
                                        ar = "حسناً",
                                        zhHant = "了解",
                                        ko = "확인",
                                        ja = "了解"
                                    )
                                )
                            }
                        }
                    }
                }
            }

            when (effectiveMode) {
                ControlMode.SMART_HUB -> SmartHubMode(
                    tvState = effectiveTv,
                    onLaunchApp = onLaunchApp,
                    onSwitchInput = onSwitchInput,
                    onOpenChannel = onOpenChannel,
                    onOpenActiveApp = onOpenActiveApp,
                    onOpenUtilities = onOpenUtilities,
                    modifier = Modifier.weight(1f)
                )
                ControlMode.APP_CONTEXT -> AppContextMode(
                    tvState = effectiveTv,
                    isPlaying = state.isMediaPlaying,
                    isPaused = state.isMediaPaused,
                    nowPlayingTitle = state.nowPlayingTitle,
                    nowPlayingSubtitle = state.nowPlayingSubtitle,
                    youtubeNeedsTvCode = state.youtubeQueue.needsTvCode,
                    touchpadSensitivity = state.touchpadSensitivity,
                    onSendKey = onSendKey,
                    onTogglePlayPause = onTogglePlayPause,
                    onNextVideo = onNextVideo,
                    onAppContextOk = onAppContextOk,
                    onSendText = onSendText,
                    onOpenYouTubeSearch = onOpenYouTubeSearch,
                    onOpenYouTubeQueue = onOpenYouTubeQueue,
                    onOpenChannel = onOpenChannel,
                    onMovePointer = onMovePointer,
                    onClickPointer = onClickPointer,
                    onScrollPointer = onScrollPointer,
                    modifier = Modifier.weight(1f)
                )
                ControlMode.CLASSIC_REMOTE -> ClassicRemoteMode(
                    tvState = effectiveTv,
                    pressedVolumeKey = state.pressedVolumeKey,
                    mediaPlaybackState = state.mediaPlaybackState,
                    touchpadSensitivity = state.touchpadSensitivity,
                    onSendKey = onSendKey,
                    onTogglePlayPause = onTogglePlayPause,
                    onSwitchInput = onSwitchInput,
                    onLaunchApp = onLaunchApp,
                    onOpenSmartHub = onOpenSmartHub,
                    onVoiceInput = onVoiceInput,
                    onMovePointer = onMovePointer,
                    onClickPointer = onClickPointer,
                    onScrollPointer = onScrollPointer,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (state.keyboardSheetVisible) {
        KeyboardInputDialog(
            inputMode = state.searchInputMode,
            onSendText = onSendText,
            onDeleteChar = onDeleteChar,
            onVoiceInput = onVoiceInput,
            onToggleInputMode = onToggleSearchInputMode,
            onDismiss = { onShowKeyboard(false) }
        )
    }

    if (state.youtubeSearch.visible) {
        YouTubeSearchDialog(
            state = state.youtubeSearch,
            inputMode = state.searchInputMode,
            onSearch = onSearchYouTube,
            onVoiceInput = onVoiceInput,
            onToggleInputMode = onToggleSearchInputMode,
            onPlayVideo = onPlayYouTubeVideo,
            onEnqueueVideo = onEnqueueYouTubeVideo,
            onDismiss = onCloseYouTubeSearch
        )
    }

    if (state.youtubeQueue.visible) {
        YouTubeQueueDialog(
            state = state.youtubeQueue,
            onPlayVideo = onPlayYouTubeQueueVideo,
            onMoveItem = onMoveYouTubeQueueItem,
            onMoveItemNext = onMoveYouTubeQueueItemNext,
            onRemoveItem = onRemoveYouTubeQueueItem,
            onRefresh = onRefreshYouTubeQueue,
            onOpenSearch = onOpenSearchFromQueue,
            onPairWithTvCode = onPairYouTubeTvCode,
            onDismiss = onCloseYouTubeQueue
        )
    }

    if (state.soundOutputDialogVisible) {
        AudioOutputConfigDialog(
            currentSoundOutput = effectiveTv.soundOutput,
            presets = state.audioPresets,
            onActivateOutput = onActivateSoundOutput,
            onAddPreset = onAddAudioPreset,
            onAddPresetForOutput = onAddAudioPresetForOutput,
            onUpdatePreset = onUpdateAudioPreset,
            onDeletePreset = onDeleteAudioPreset,
            onDismiss = onCloseSoundOutputConfig
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactVolumeDock(
    volume: Int,
    isMuted: Boolean,
    pressedVolumeKey: RemoteKey?,
    showAudioOutputSwitch: Boolean,
    currentSoundOutput: String?,
    personalSoundOutput: String,
    audioPresets: List<AudioOutputPreset> = AudioPresetLogic.defaultPresets(),
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSoundOutput: () -> Unit,
    onOpenSoundOutputConfig: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isPersonalActive = currentSoundOutput == personalSoundOutput

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(if (showAudioOutputSwitch) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RepeatableTonalButton(
                onTrigger = onVolumeDown,
                isHighlighted = pressedVolumeKey == RemoteKey.VOLUME_DOWN,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                        contentDescription = stringResource(R.string.cd_volume_down),
                        modifier = Modifier.size(24.dp)
                    )
                    Text("−", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isMuted) {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                modifier = Modifier
                    .weight(0.85f)
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleMute()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = stringResource(R.string.cd_mute),
                        tint = if (isMuted) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    if (!isMuted) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = volume.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            RepeatableTonalButton(
                onTrigger = onVolumeUp,
                isHighlighted = pressedVolumeKey == RemoteKey.VOLUME_UP,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("+", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_volume_up),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            if (showAudioOutputSwitch) {
                val activePair = AudioPresetLogic.activeAndNextPreset(audioPresets, currentSoundOutput)
                val activeIdx = activePair?.first ?: 0
                val isAlternateActive = activeIdx > 0 || (audioPresets.isEmpty() && currentSoundOutput == personalSoundOutput)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isAlternateActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    modifier = Modifier
                        .width(54.dp)
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .combinedClickable(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSoundOutput()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenSoundOutputConfig()
                            }
                        )
                ) {
                    val primaryIcon = activePair?.second?.let {
                        audioPresetIconVector(it, currentSoundOutput, isActive = true)
                    } ?: Icons.Default.Tv
                    val secondaryIcon = activePair?.third?.let {
                        audioPresetIconVector(it, currentSoundOutput, isActive = false)
                    } ?: Icons.Default.Headphones
                    val description = activePair?.third?.name ?: stringResource(R.string.cd_switch_to_headphones)
                    val primaryTint = if (isAlternateActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val secondaryTint = if (isAlternateActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.68f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    }
                    val slashColor = if (isAlternateActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.42f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    }

                    SlashDualIconContent(
                        primaryIcon = primaryIcon,
                        secondaryIcon = secondaryIcon,
                        contentDescription = description,
                        primaryTint = primaryTint,
                        secondaryTint = secondaryTint,
                        slashColor = slashColor
                    )
                }
            }
        }
    }
}

private val SoundbarTvIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SoundbarTvIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // TV screen outline
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(4f, 3f)
            lineTo(20f, 3f)
            curveTo(21.1f, 3f, 22f, 3.9f, 22f, 5f)
            lineTo(22f, 14f)
            curveTo(22f, 15.1f, 21.1f, 16f, 20f, 16f)
            lineTo(4f, 16f)
            curveTo(2.9f, 16f, 2f, 15.1f, 2f, 14f)
            lineTo(2f, 5f)
            curveTo(2f, 3.9f, 2.9f, 3f, 4f, 3f)
            close()
            moveTo(4f, 5f)
            lineTo(4f, 14f)
            lineTo(20f, 14f)
            lineTo(20f, 5f)
            lineTo(4f, 5f)
            close()
        }
        // Horizontal soundbar underneath
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(3.5f, 18f)
            lineTo(20.5f, 18f)
            curveTo(21.33f, 18f, 22f, 18.67f, 22f, 19.5f)
            curveTo(22f, 20.33f, 21.33f, 21f, 20.5f, 21f)
            lineTo(3.5f, 21f)
            curveTo(2.67f, 21f, 2f, 20.33f, 2f, 19.5f)
            curveTo(2f, 18.67f, 2.67f, 18f, 3.5f, 18f)
            close()
        }
    }.build()
}

private val HeadphonesBluetoothIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HeadphonesBluetoothIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Headphones arch & earcups (slightly shifted left/up to make room for BT rune)
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(10f, 2f)
            curveTo(5.03f, 2f, 1f, 6.03f, 1f, 11f)
            lineTo(1f, 17f)
            curveTo(1f, 18.66f, 2.34f, 20f, 4f, 20f)
            lineTo(6.5f, 20f)
            lineTo(6.5f, 12.5f)
            lineTo(3f, 12.5f)
            lineTo(3f, 11f)
            curveTo(3f, 7.13f, 6.13f, 4f, 10f, 4f)
            curveTo(13.87f, 4f, 17f, 7.13f, 17f, 11f)
            lineTo(17f, 12.5f)
            lineTo(13.5f, 12.5f)
            lineTo(13.5f, 16f)
            lineTo(15.5f, 16f)
            lineTo(15.5f, 14f)
            lineTo(19f, 14f)
            lineTo(19f, 11f)
            curveTo(19f, 6.03f, 14.97f, 2f, 10f, 2f)
            close()
        }
        // Bluetooth rune in lower-right
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
        ) {
            moveTo(17f, 16f)
            lineTo(22f, 20.5f)
            lineTo(19.5f, 22.5f)
            lineTo(19.5f, 13.5f)
            lineTo(22f, 15.5f)
            lineTo(17f, 20f)
        }
    }.build()
}

private fun audioPresetIconVector(
    preset: AudioOutputPreset,
    currentSoundOutput: String?,
    isActive: Boolean
): ImageVector = if (AudioPresetLogic.shouldShowBluetoothBadge(preset, currentSoundOutput, isActive)) {
    HeadphonesBluetoothIcon
} else {
    audioPresetIconVector(preset.icon)
}

private fun audioPresetIconVector(icon: AudioPresetIcon): ImageVector = when (icon) {
    AudioPresetIcon.TV -> Icons.Default.Tv
    AudioPresetIcon.HEADPHONES -> Icons.Default.Headphones
    AudioPresetIcon.SOUNDBAR -> SoundbarTvIcon
    AudioPresetIcon.HOME_THEATER -> Icons.Default.Theaters
    AudioPresetIcon.SPEAKER -> Icons.Default.Speaker
    AudioPresetIcon.CUSTOM -> Icons.Default.SettingsInputComponent
}

@Composable
private fun AudioOutputConfigDialog(
    currentSoundOutput: String?,
    presets: List<AudioOutputPreset>,
    onActivateOutput: (outputId: String) -> Unit,
    onAddPreset: (AudioPresetTemplate) -> String,
    onAddPresetForOutput: (outputId: String) -> String = { "" },
    onUpdatePreset: (id: String, name: String?, icon: AudioPresetIcon?, outputId: String?) -> Unit,
    onDeletePreset: (id: String) -> Unit,
    onDismiss: () -> Unit
) {
    val safePresets = remember(presets) {
        presets.ifEmpty { AudioPresetLogic.defaultPresets() }
    }
    var editingPresetId by remember { mutableStateOf<String?>(null) }
    var showAddMenu by remember { mutableStateOf(false) }

    val editingPreset = editingPresetId?.let { id ->
        safePresets.firstOrNull { it.id == id }
    }
    if (editingPresetId != null && editingPreset == null) {
        editingPresetId = null
    }

    val options = remember(currentSoundOutput) { WebOsAudioOutputs.optionsIncluding(currentSoundOutput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            if (editingPreset == null) {
                Text(stringResource(R.string.audio_config_title))
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { editingPresetId = null },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppLocaleManager.tr(
                                ru = "Назад",
                                en = "Back",
                                fr = "Retour",
                                es = "Atrás",
                                de = "Zurück",
                                ar = "رجوع",
                                zhHant = "返回",
                                ko = "뒤로",
                                ja = "戻る"
                            )
                        )
                    }
                    Text(
                        AppLocaleManager.tr(
                            ru = "Настройка режима",
                            en = "Edit mode",
                            fr = "Modifier le mode",
                            es = "Editar modo",
                            de = "Modus bearbeiten",
                            ar = "تعديل الوضع",
                            zhHant = "編輯模式",
                            ko = "모드 편집",
                            ja = "モードを編集"
                        )
                    )
                }
            }
        },
        text = {
            if (editingPreset == null) {
                // Step 1: Mode List
                val matchedIdx = AudioPresetLogic.matchingPresetIndex(safePresets, currentSoundOutput)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = AppLocaleManager.tr(
                            ru = "Нажатие на кнопку звука переключает режимы по кругу. Нажмите на режим, чтобы включить его сейчас.",
                            en = "Tapping the audio button cycles through these modes. Tap a mode to activate it now.",
                            fr = "Appuyer sur le bouton audio fait défiler ces modes. Touchez un mode pour l'activer.",
                            es = "Al pulsar el botón de audio se alternan estos modos. Toca uno para activarlo.",
                            de = "Tippen auf die Audio-Taste wechselt zwischen diesen Modi. Tippe zum Aktivieren.",
                            ar = "الضغط على زر الصوت يبدّل بين هذه الأوضاع. انقر على وضع لتفعيله الآن.",
                            zhHant = "點擊音訊按鈕會循環切換這些模式。點擊模式可立即啟用。",
                            ko = "오디오 버튼을 누르면 이 모드들이 순환 전환됩니다. 탭하여 바로 활성화하세요.",
                            ja = "音声ボタンをタップするとモードが切り替わります。タップして今すぐ有効化できます。"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!currentSoundOutput.isNullOrBlank() && matchedIdx < 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF22C55E).copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    Color(0xFF22C55E).copy(alpha = 0.45f),
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = AppLocaleManager.tr(
                                            ru = "Сейчас на ТВ: ${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            en = "Active on TV: ${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            fr = "Actif sur la TV : ${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            es = "Activo en TV: ${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            de = "Auf TV aktiv: ${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            ar = "نشط على التلفاز: ${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            zhHant = "電視目前輸出：${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            ko = "TV 현재 출력: ${WebOsAudioOutputs.labelFor(currentSoundOutput)}",
                                            ja = "テレビの現在の出力：${WebOsAudioOutputs.labelFor(currentSoundOutput)}"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = AppLocaleManager.tr(
                                            ru = "Этот выход ещё не добавлен в кнопку",
                                            en = "This output is not on the button yet",
                                            fr = "Cette sortie n'est pas encore sur le bouton",
                                            es = "Esta salida aún no está en el botón",
                                            de = "Dieser Ausgang ist noch nicht auf der Taste",
                                            ar = "هذا المخرج غير مضاف للزر بعد",
                                            zhHant = "此輸出尚未加入按鈕",
                                            ko = "이 출력은 아직 버튼에 없습니다",
                                            ja = "この出力はまだボタンに追加されていません"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = { onAddPresetForOutput(currentSoundOutput) }
                                ) {
                                    Text(
                                        text = AppLocaleManager.tr(
                                            ru = "+ Добавить",
                                            en = "+ Add",
                                            fr = "+ Ajouter",
                                            es = "+ Añadir",
                                            de = "+ Hinzu",
                                            ar = "+ إضافة",
                                            zhHant = "+ 新增",
                                            ko = "+ 추가",
                                            ja = "+ 追加"
                                        ),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        safePresets.forEachIndexed { index, preset ->
                            val isLive = index == matchedIdx
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (isLive) {
                                            Modifier.border(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(14.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onActivateOutput(preset.outputId) }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isLive) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surface
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = audioPresetIconVector(preset, currentSoundOutput, isLive),
                                                contentDescription = null,
                                                tint = if (isLive) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = preset.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isLive) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color(0xFF22C55E).copy(alpha = 0.2f)
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.audio_now_badge),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color(0xFF15803D),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = WebOsAudioOutputs.labelFor(preset.outputId),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { editingPresetId = preset.id }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = AppLocaleManager.tr(
                                                ru = "Изменить",
                                                en = "Edit",
                                                fr = "Modifier",
                                                es = "Editar",
                                                de = "Bearbeiten",
                                                ar = "تعديل",
                                                zhHant = "編輯",
                                                ko = "편집",
                                                ja = "編集"
                                            ),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showAddMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                AppLocaleManager.tr(
                                    ru = "Добавить режим",
                                    en = "Add mode",
                                    fr = "Ajouter un mode",
                                    es = "Añadir modo",
                                    de = "Modus hinzufügen",
                                    ar = "إضافة وضع",
                                    zhHant = "新增模式",
                                    ko = "모드 추가",
                                    ja = "モードを追加"
                                )
                            )
                        }
                        DropdownMenu(
                            expanded = showAddMenu,
                            onDismissRequest = { showAddMenu = false }
                        ) {
                            AudioPresetTemplate.entries.forEach { template ->
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = audioPresetIconVector(template.icon),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    text = { Text(template.defaultName()) },
                                    onClick = {
                                        showAddMenu = false
                                        val newId = onAddPreset(template)
                                        if (newId.isNotEmpty()) {
                                            editingPresetId = newId
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Step 2: Mode Editor
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: Device type (2x3 grid with labels)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Устройство",
                                en = "Device",
                                fr = "Appareil",
                                es = "Dispositivo",
                                de = "Gerät",
                                ar = "الجهاز",
                                zhHant = "裝置",
                                ko = "기기",
                                ja = "デバイス"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AudioPresetIcon.entries.chunked(3).forEach { rowIcons ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowIcons.forEach { iconOption ->
                                        val isIconSelected = editingPreset.icon == iconOption
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isIconSelected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .then(
                                                    if (isIconSelected) {
                                                        Modifier.border(
                                                            1.5.dp,
                                                            MaterialTheme.colorScheme.primary,
                                                            RoundedCornerShape(10.dp)
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable {
                                                    onUpdatePreset(editingPreset.id, null, iconOption, null)
                                                }
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = audioPresetIconVector(iconOption),
                                                    contentDescription = AudioPresetLogic.defaultNameFor(iconOption),
                                                    tint = if (isIconSelected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = AudioPresetLogic.defaultNameFor(iconOption),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (isIconSelected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section 2: Name
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Название",
                                en = "Name",
                                fr = "Nom",
                                es = "Nombre",
                                de = "Name",
                                ar = "الاسم",
                                zhHant = "名稱",
                                ko = "이름",
                                ja = "名前"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = editingPreset.name,
                            onValueChange = { newName ->
                                onUpdatePreset(editingPreset.id, newName, null, null)
                            },
                            singleLine = true,
                            trailingIcon = {
                                if (editingPreset.name.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onUpdatePreset(editingPreset.id, "", null, null) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Section 3: TV Audio Output
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Выход звука на ТВ",
                                en = "TV Audio Output",
                                fr = "Sortie audio TV",
                                es = "Salida de audio del TV",
                                de = "TV-Audioausgang",
                                ar = "مخرج صوت التلفاز",
                                zhHant = "電視音訊輸出",
                                ko = "TV 오디오 출력",
                                ja = "テレビの音声出力"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                        options.forEach { option ->
                            val isSelectedForTab = option.id == editingPreset.outputId
                            val isLiveOnTv = option.id == currentSoundOutput
                            val otherPreset = safePresets.firstOrNull {
                                it.id != editingPreset.id && it.outputId == option.id
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelectedForTab) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdatePreset(editingPreset.id, null, null, option.id)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelectedForTab,
                                        onClick = {
                                            onUpdatePreset(editingPreset.id, null, null, option.id)
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelectedForTab) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        if (otherPreset != null) {
                                            Text(
                                                text = stringResource(R.string.audio_other_role_hint, otherPreset.name),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isLiveOnTv) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF22C55E).copy(alpha = 0.2f),
                                            modifier = Modifier.padding(end = 6.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.audio_now_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF15803D),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Delete action
                    if (safePresets.size > AudioPresetLogic.MIN_PRESETS) {
                        TextButton(
                            onClick = {
                                onDeletePreset(editingPreset.id)
                                editingPresetId = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Удалить режим",
                                    en = "Delete mode",
                                    fr = "Supprimer le mode",
                                    es = "Eliminar modo",
                                    de = "Modus löschen",
                                    ar = "حذف الوضع",
                                    zhHant = "刪除模式",
                                    ko = "모드 삭제",
                                    ja = "モードを削除"
                                ),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (editingPreset != null) {
                        editingPresetId = null
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.action_done))
            }
        }
    )
}

@Composable
private fun KeyboardInputDialog(
    inputMode: SearchInputMode,
    onSendText: (String) -> Unit,
    onDeleteChar: () -> Unit,
    onVoiceInput: () -> Unit,
    onToggleInputMode: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (inputMode == SearchInputMode.KEYBOARD) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.keyboard_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text(stringResource(R.string.keyboard_dialog_placeholder)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                    )
                    DualInputModeButton(
                        activeMode = inputMode,
                        onShortPress = {
                            if (inputMode == SearchInputMode.VOICE) {
                                onVoiceInput()
                            } else {
                                focusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        },
                        onLongPressSwitch = { nextMode ->
                            onToggleInputMode()
                            if (nextMode == SearchInputMode.VOICE) {
                                onVoiceInput()
                            } else {
                                focusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDeleteChar) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.keyboard_delete_char_tv))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendText(text) },
                enabled = text.isNotEmpty()
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
