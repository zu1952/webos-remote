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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.model.ControlMode
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.SearchInputMode
import com.remotecontrol.tv.core.model.TvPlatform
import com.remotecontrol.tv.core.profile.AppProfileRegistry
import com.remotecontrol.tv.driver.webos.WebOsAudioOutputs
import com.remotecontrol.tv.network.YouTubeVideoItem
import com.remotecontrol.tv.ui.MainUiState
import com.remotecontrol.tv.ui.components.AppContextMode
import com.remotecontrol.tv.ui.components.ClassicRemoteMode
import com.remotecontrol.tv.ui.components.DualInputModeButton
import com.remotecontrol.tv.ui.components.RepeatableTonalButton
import com.remotecontrol.tv.ui.components.SlashDualIconContent
import com.remotecontrol.tv.ui.components.SmartHubMode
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
    onTrustNewCertificate: () -> Unit = {}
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
                    val canReconnectHeader = !isConnected &&
                        effectiveTv.status != ConnectionStatus.CONNECTING &&
                        !state.isReconnecting &&
                        effectiveDevice != null
                    val headerModifier = when {
                        canReconnectHeader -> Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onReconnect)
                            .padding(vertical = 2.dp, horizontal = 2.dp)
                        hasActiveApp && effectiveMode != ControlMode.APP_CONTEXT -> Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenActiveApp)
                            .padding(vertical = 2.dp, horizontal = 2.dp)
                        else -> Modifier
                    }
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
                                            else -> MaterialTheme.colorScheme.error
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
                            color = if (hasErrorStatus || (!isConnected && sleepOrPowerHint != null)) {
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
                                        kk = "$mins мин",
                                        ky = "$mins мүн",
                                        uz = "$mins daq"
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
                    IconButton(onClick = onDisconnect) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.cd_devices_list)
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (effectiveMode != ControlMode.CLASSIC_REMOTE) {
                CompactVolumeDock(
                    volume = effectiveTv.volume,
                    isMuted = effectiveTv.isMuted,
                    pressedVolumeKey = state.pressedVolumeKey,
                    showAudioOutputSwitch = effectiveDevice?.platform == TvPlatform.LG_WEBOS && isConnected,
                    currentSoundOutput = effectiveTv.soundOutput,
                    personalSoundOutput = state.personalSoundOutput,
                    onVolumeDown = { onSendKey(RemoteKey.VOLUME_DOWN) },
                    onVolumeUp = { onSendKey(RemoteKey.VOLUME_UP) },
                    onToggleMute = { onSetMute(!effectiveTv.isMuted) },
                    onToggleSoundOutput = onToggleSoundOutput,
                    onOpenSoundOutputConfig = onOpenSoundOutputConfig
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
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
                                    kk = "Жаңа сертификатқа сену",
                                    ky = "Жаңы сертификатка ишенүү",
                                    uz = "Yangi sertifikatga işoniş"
                                )
                            )
                        }
                    }
                }
            }

            if (isConnected && !state.wolGuideDismissed && effectiveTv.wakeOnWifiEnabled != true) {
                val isExplicitlyDisabled = effectiveTv.wakeOnWifiEnabled == false
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isExplicitlyDisabled) {
                        Color(0xFFF59E0B).copy(alpha = 0.15f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    },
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
                                tint = if (isExplicitlyDisabled) Color(0xFFF59E0B) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Чтобы включать ТВ с телефона",
                                    en = "To turn on the TV from your phone",
                                    kk = "ТД-ны телефоннан қосу үшін",
                                    ky = "ТВны телефондон күйгүзүү үчүн",
                                    uz = "TVni telefondan yoqiş uçun"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Настройки → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi.",
                                en = "Settings → All Settings → General → External Devices → TV On With Mobile → Turn On via Wi-Fi.",
                                kk = "Баптаулар → Барлық баптаулар → Жалпы → Сыртқы құрылғылар → Мобильді құрылғыдан қосу → Wi-Fi арқылы қосу.",
                                ky = "Жөндөөлөр → Бардык жөндөөлөр → Жалпы → Тышкы түзмөктөр → Мобилдик түзмөктөн күйгүзүү → Wi-Fi аркылуу күйгүзүү.",
                                uz = "Sozlamalar → Barça sozlamalar → Umumiy → Taşqi qurilmalar → Mobil qurilmadan yoqiş → Wi-Fi orqali yoqiş."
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
                                        kk = "ТД баптаулары",
                                        ky = "ТВ жөндөөлөрү",
                                        uz = "TV sozlamalari"
                                    )
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onDismissWolGuide) {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Понятно",
                                        en = "Got it",
                                        kk = "Түсінікті",
                                        ky = "Түшүнүктүү",
                                        uz = "Tuşunarli"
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
            roomSoundOutput = state.roomSoundOutput,
            personalSoundOutput = state.personalSoundOutput,
            onSelectOutput = onUpdateSoundOutputRole,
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isPersonalActive) {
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
                    val primaryIcon = if (isPersonalActive) {
                        Icons.Default.Headphones
                    } else {
                        Icons.Default.Speaker
                    }
                    val secondaryIcon = if (isPersonalActive) {
                        Icons.Default.Speaker
                    } else {
                        Icons.Default.Headphones
                    }
                    val description = if (isPersonalActive) {
                        stringResource(R.string.cd_switch_to_speakers)
                    } else {
                        stringResource(R.string.cd_switch_to_headphones)
                    }
                    val primaryTint = if (isPersonalActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val secondaryTint = if (isPersonalActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.68f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    }
                    val slashColor = if (isPersonalActive) {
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

@Composable
private fun AudioOutputConfigDialog(
    currentSoundOutput: String?,
    roomSoundOutput: String,
    personalSoundOutput: String,
    onSelectOutput: (isPersonal: Boolean, outputId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingPersonal by remember { mutableStateOf(false) }
    val selectedId = if (editingPersonal) personalSoundOutput else roomSoundOutput
    val otherId = if (editingPersonal) roomSoundOutput else personalSoundOutput
    val otherRoleLabel = if (editingPersonal) {
        stringResource(R.string.audio_role_speakers)
    } else {
        stringResource(R.string.audio_role_headphones)
    }
    val options = remember(currentSoundOutput) { WebOsAudioOutputs.optionsIncluding(currentSoundOutput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.audio_config_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            R.string.audio_current_on_tv,
                            WebOsAudioOutputs.labelFor(currentSoundOutput)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !editingPersonal,
                        onClick = { editingPersonal = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Speaker,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    ) {
                        Text(stringResource(R.string.audio_role_speakers), maxLines = 1)
                    }
                    SegmentedButton(
                        selected = editingPersonal,
                        onClick = { editingPersonal = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    ) {
                        Text(stringResource(R.string.audio_role_headphones), maxLines = 1)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { option ->
                        val isSelectedForTab = option.id == selectedId
                        val isLiveOnTv = option.id == currentSoundOutput
                        val isOtherRole = option.id == otherId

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
                                .clickable { onSelectOutput(editingPersonal, option.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelectedForTab,
                                    onClick = { onSelectOutput(editingPersonal, option.id) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelectedForTab) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (isOtherRole) {
                                        Text(
                                            text = stringResource(R.string.audio_other_role_hint, otherRoleLabel),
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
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
