package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.model.MediaPlaybackState
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.TvInput
import com.remotecontrol.tv.core.model.TvPlatform
import com.remotecontrol.tv.core.model.TvState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassicRemoteMode(
    tvState: TvState,
    pressedVolumeKey: RemoteKey?,
    mediaPlaybackState: MediaPlaybackState = MediaPlaybackState.IDLE,
    touchpadSensitivity: Float = 1.4f,
    onSendKey: (RemoteKey) -> Unit,
    onTogglePlayPause: () -> Unit = { onSendKey(RemoteKey.PLAY) },
    onSwitchInput: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenSmartHub: () -> Unit,
    onVoiceInput: () -> Unit,
    onMovePointer: (Int, Int) -> Unit,
    onClickPointer: () -> Unit,
    onScrollPointer: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTouchpad by remember { mutableStateOf(false) }
    var showNumpad by remember { mutableStateOf(false) }
    var showInputsDialog by remember { mutableStateOf(false) }
    var showMoreParamsDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val supportsTouchpad = tvState.pointerSupported ||
        tvState.device?.platform == TvPlatform.LG_WEBOS
    val effectiveShowTouchpad = showTouchpad && supportsTouchpad

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Row 1: Power (left edge) & Inputs/Source (right edge)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isDeviceOnline = tvState.status == ConnectionStatus.CONNECTED && tvState.isPowerOn
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSendKey(RemoteKey.POWER)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = if (isDeviceOnline) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.22f),
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFF22C55E).copy(alpha = 0.22f),
                            contentColor = Color(0xFF22C55E)
                        )
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = if (isDeviceOnline) {
                            stringResource(R.string.action_power_off)
                        } else {
                            stringResource(R.string.action_power_on)
                        }
                    )
                }

                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (showNumpad) {
                            showNumpad = false
                        } else {
                            showNumpad = true
                            showTouchpad = false
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = if (showNumpad) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    modifier = Modifier.weight(1.15f).height(48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.mode_numpad),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (tvState.device?.platform == TvPlatform.LG_WEBOS) {
                            showInputsDialog = true
                        } else {
                            onSendKey(RemoteKey.SOURCE)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Input, contentDescription = stringResource(R.string.cd_inputs))
                }
            }
        }

        // Row 2: Volume rocker (left), Mute + Mic column (center), Channel rocker (right)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteRockerPill(
                    upHighlighted = pressedVolumeKey == RemoteKey.VOLUME_UP,
                    downHighlighted = pressedVolumeKey == RemoteKey.VOLUME_DOWN,
                    onUp = { onSendKey(RemoteKey.VOLUME_UP) },
                    onDown = { onSendKey(RemoteKey.VOLUME_DOWN) },
                    upContent = {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    downContent = {
                        Text(
                            text = "−",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    centerBadgeColor = if (tvState.isMuted) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    centerContent = {
                        if (tvState.isMuted) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = stringResource(R.string.cd_mute),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                                    .size(16.dp)
                            )
                        } else {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = stringResource(R.string.cd_volume_up),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                if (tvState.status == ConnectionStatus.CONNECTED) {
                                    Text(
                                        text = tvState.volume.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                Column(
                    modifier = Modifier.weight(1.15f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendKey(RemoteKey.MUTE)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = if (tvState.isMuted) {
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.22f),
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.cd_mute)
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onVoiceInput()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = stringResource(R.string.cd_mic)
                        )
                    }
                }

                RemoteRockerPill(
                    upHighlighted = false,
                    downHighlighted = false,
                    onUp = { onSendKey(RemoteKey.CHANNEL_UP) },
                    onDown = { onSendKey(RemoteKey.CHANNEL_DOWN) },
                    upContent = {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.remote_ch_up),
                            modifier = Modifier.size(28.dp)
                        )
                    },
                    downContent = {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.remote_ch_down),
                            modifier = Modifier.size(28.dp)
                        )
                    },
                    centerBadgeColor = MaterialTheme.colorScheme.surface,
                    centerContent = {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = stringResource(R.string.cd_tv_channels),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "CH",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Toggle bar: D-Pad / Touchpad
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                if (supportsTouchpad) {
                    SegmentedButton(
                        selected = !effectiveShowTouchpad && !showNumpad,
                        onClick = {
                            showTouchpad = false
                            showNumpad = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text(stringResource(R.string.mode_dpad), maxLines = 1)
                    }
                    SegmentedButton(
                        selected = effectiveShowTouchpad,
                        onClick = {
                            showTouchpad = true
                            showNumpad = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text(stringResource(R.string.mode_touchpad), maxLines = 1)
                    }
                } else {
                    SegmentedButton(
                        selected = !showNumpad,
                        onClick = {
                            showTouchpad = false
                            showNumpad = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 1)
                    ) {
                        Text(stringResource(R.string.mode_dpad), maxLines = 1)
                    }
                }
            }
        }

        // Center area: 3x3 Classic D-Pad OR Touchpad OR Numpad
        item {
            when {
                effectiveShowTouchpad -> TouchpadSurface(
                    pointerReady = tvState.pointerSupported,
                    onMove = onMovePointer,
                    onClick = onClickPointer,
                    onScroll = onScrollPointer,
                    pointerTitle = stringResource(R.string.touchpad_magic_remote),
                    sensitivity = touchpadSensitivity
                )
                showNumpad -> NumpadGrid(
                    onSendKey = onSendKey,
                    onChannelList = {
                        onSendKey(RemoteKey.CHANNEL_LIST)
                        showNumpad = false
                        showTouchpad = false
                    },
                    onMoreParams = { showMoreParamsDialog = true }
                )
                else -> ClassicDPadGrid(onSendKey = onSendKey)
            }
        }

        // Media transport bar (4 spacious buttons: Rewind, Play/Pause, Stop, Fast-Forward)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { onSendKey(RemoteKey.REWIND) },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.FastRewind, contentDescription = stringResource(R.string.cd_fast_rewind))
                }
                val isActiveMedia = mediaPlaybackState == MediaPlaybackState.PLAYING ||
                    mediaPlaybackState == MediaPlaybackState.PAUSED
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                    colors = if (isActiveMedia) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    when (mediaPlaybackState) {
                        MediaPlaybackState.PLAYING -> Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = stringResource(R.string.cd_pause)
                        )
                        MediaPlaybackState.PAUSED -> Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play)
                        )
                        MediaPlaybackState.IDLE -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play),
                                modifier = Modifier.size(18.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.Pause,
                                contentDescription = stringResource(R.string.cd_pause),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                FilledTonalButton(
                    onClick = { onSendKey(RemoteKey.STOP) },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = stringResource(R.string.cd_stop))
                }
                FilledTonalButton(
                    onClick = { onSendKey(RemoteKey.FAST_FORWARD) },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.FastForward, contentDescription = stringResource(R.string.cd_fast_forward))
                }
            }
        }
    }

    if (showInputsDialog) {
        InputsPickerDialog(
            inputs = tvState.inputs,
            foregroundAppId = tvState.foregroundAppId,
            onSelectLiveTv = {
                showInputsDialog = false
                onLaunchApp("com.webos.app.livetv")
            },
            onSelectInput = { inputId ->
                showInputsDialog = false
                onSwitchInput(inputId)
            },
            onOpenTvPanel = {
                showInputsDialog = false
                showNumpad = false
                showTouchpad = false
                onLaunchApp("com.webos.app.homeconnect")
            },
            onDismiss = { showInputsDialog = false }
        )
    }

    if (showMoreParamsDialog) {
        MoreParamsDialog(
            onSendKey = { key ->
                showMoreParamsDialog = false
                showNumpad = false
                showTouchpad = false
                onSendKey(key)
            },
            onOpenSettings = {
                showMoreParamsDialog = false
                showNumpad = false
                showTouchpad = false
                if (tvState.device?.platform == TvPlatform.LG_WEBOS) {
                    onLaunchApp("com.palm.app.settings")
                } else {
                    onSendKey(RemoteKey.MENU)
                }
            },
            onDismiss = { showMoreParamsDialog = false }
        )
    }
}

@Composable
private fun ClassicDPadGrid(onSendKey: (RemoteKey) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val cornerShape = RoundedCornerShape(18.dp)
    val dpadShape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Row 1: Home (top-left) | Up (top-center) | Settings (top-right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey(RemoteKey.HOME)
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = stringResource(R.string.cd_home),
                    modifier = Modifier.size(26.dp)
                )
            }

            RepeatableTonalButton(
                onTrigger = { onSendKey(RemoteKey.UP) },
                shape = dpadShape,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1.15f).height(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.cd_up),
                    modifier = Modifier.size(30.dp)
                )
            }

            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey(RemoteKey.MENU)
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Row 2: Left | OK | Right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RepeatableTonalButton(
                onTrigger = { onSendKey(RemoteKey.LEFT) },
                shape = dpadShape,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f).height(70.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_left),
                    modifier = Modifier.size(30.dp)
                )
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey(RemoteKey.OK)
                },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1.15f).height(70.dp)
            ) {
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            RepeatableTonalButton(
                onTrigger = { onSendKey(RemoteKey.RIGHT) },
                shape = dpadShape,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f).height(70.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_right),
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Row 3: Exit (bottom-left) | Down (bottom-center) | Back (bottom-right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey(RemoteKey.EXIT)
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(60.dp)
            ) {
                Text(
                    text = "EXIT",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            RepeatableTonalButton(
                onTrigger = { onSendKey(RemoteKey.DOWN) },
                shape = dpadShape,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1.15f).height(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_down),
                    modifier = Modifier.size(30.dp)
                )
            }

            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey(RemoteKey.BACK)
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(60.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun InputsPickerDialog(
    inputs: List<TvInput>,
    foregroundAppId: String?,
    onSelectLiveTv: () -> Unit,
    onSelectInput: (String) -> Unit,
    onOpenTvPanel: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inputs_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val liveTvActive = foregroundAppId == "com.webos.app.livetv"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (liveTvActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSelectLiveTv)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.smarthub_live_tv),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (liveTvActive) FontWeight.Bold else FontWeight.Normal
                        )
                        if (liveTvActive) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.status_active),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                for (input in inputs) {
                    val isActive = input.appId != null && input.appId == foregroundAppId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectInput(input.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = input.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = stringResource(R.string.status_active),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenTvPanel) {
                Text(stringResource(R.string.inputs_open_tv_panel))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun NumpadGrid(
    onSendKey: (RemoteKey) -> Unit,
    onChannelList: () -> Unit,
    onMoreParams: () -> Unit
) {
    val rows = listOf(
        listOf(1 to RemoteKey.NUM_1, 2 to RemoteKey.NUM_2, 3 to RemoteKey.NUM_3),
        listOf(4 to RemoteKey.NUM_4, 5 to RemoteKey.NUM_5, 6 to RemoteKey.NUM_6),
        listOf(7 to RemoteKey.NUM_7, 8 to RemoteKey.NUM_8, 9 to RemoteKey.NUM_9)
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (row in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for ((digit, key) in row) {
                    FilledTonalButton(
                        onClick = { onSendKey(key) },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Text(digit.toString(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onChannelList,
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Text("List", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            FilledTonalButton(
                onClick = { onSendKey(RemoteKey.NUM_0) },
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Text("0", style = MaterialTheme.typography.titleMedium)
            }
            FilledTonalButton(
                onClick = onMoreParams,
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Text("...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MoreParamsDialog(
    onSendKey: (RemoteKey) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val actions = listOf(
        stringResource(R.string.param_info) to RemoteKey.INFO,
        stringResource(R.string.param_guide) to RemoteKey.GUIDE,
        stringResource(R.string.param_subtitles) to RemoteKey.SUBTITLES,
        stringResource(R.string.param_audio_track) to RemoteKey.AUDIO_TRACK
    )
    val colorButtons = listOf(
        Color(0xFFEF4444) to RemoteKey.RED,
        Color(0xFF22C55E) to RemoteKey.GREEN,
        Color(0xFFEAB308) to RemoteKey.YELLOW,
        Color(0xFF3B82F6) to RemoteKey.BLUE
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.more_params_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((label, key) in actions) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSendKey(key) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSettings)
                ) {
                    Text(
                        text = stringResource(R.string.param_all_tv_settings),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for ((btnColor, key) in colorButtons) {
                        Button(
                            onClick = { onSendKey(key) },
                            colors = ButtonDefaults.buttonColors(containerColor = btnColor),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun RemoteRockerPill(
    upHighlighted: Boolean,
    downHighlighted: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    upContent: @Composable () -> Unit,
    downContent: @Composable () -> Unit,
    centerBadgeColor: Color,
    centerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RepeatableTonalButton(
                onTrigger = onUp,
                isHighlighted = upHighlighted,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                content = upContent
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = centerBadgeColor,
                    content = centerContent
                )
            }
            RepeatableTonalButton(
                onTrigger = onDown,
                isHighlighted = downHighlighted,
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                content = downContent
            )
        }
    }
}
