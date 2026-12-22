package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.TvState
import com.remotecontrol.tv.core.profile.AppProfileCategory
import com.remotecontrol.tv.core.profile.AppProfileRegistry
import com.remotecontrol.tv.core.profile.MediaBottomLeftAction
import com.remotecontrol.tv.core.profile.MediaSecondaryAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppContextMode(
    tvState: TvState,
    isPlaying: Boolean,
    isPaused: Boolean,
    nowPlayingTitle: String?,
    nowPlayingSubtitle: String?,
    youtubeNeedsTvCode: Boolean = false,
    touchpadSensitivity: Float = 1.4f,
    onSendKey: (RemoteKey) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextVideo: () -> Unit,
    onAppContextOk: () -> Unit,
    onSendText: (String) -> Unit,
    onOpenYouTubeSearch: () -> Unit,
    onOpenYouTubeQueue: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onMovePointer: (Int, Int) -> Unit,
    onClickPointer: () -> Unit,
    onScrollPointer: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = AppProfileRegistry.resolve(tvState.foregroundAppId)
    val isYouTube = tvState.foregroundAppId == "youtube.leanback.v4"
    val appDisplayTitle = AppProfileRegistry.displayTitle(
        tvState.foregroundAppId,
        tvState.apps.firstOrNull { it.id == tvState.foregroundAppId }?.title
    )
    val liveChannelTitle: String? = if (profile.category == AppProfileCategory.LIVE_TV) {
        val matched = tvState.currentChannelId?.let { id ->
            tvState.channels.firstOrNull { it.id == id }
        }
        val num = (tvState.currentChannelNumber?.takeIf { it.isNotBlank() } ?: matched?.number)?.trim().orEmpty()
        val name = (tvState.currentChannelName?.takeIf { it.isNotBlank() } ?: matched?.name)?.trim().orEmpty()
        when {
            num.isNotEmpty() && name.isNotEmpty() -> "№$num $name"
            num.isNotEmpty() -> "№$num"
            name.isNotEmpty() -> name
            else -> null
        }
    } else {
        null
    }
    var useTouchpad by remember(profile.category) { mutableStateOf(profile.preferTouchpad) }
    var textInput by remember { mutableStateOf("") }

    val cardTitle = when {
        !nowPlayingTitle.isNullOrBlank() -> nowPlayingTitle
        !liveChannelTitle.isNullOrBlank() -> liveChannelTitle
        isYouTube && isPlaying -> stringResource(R.string.now_playing_fallback)
        isYouTube && isPaused -> stringResource(R.string.now_playing_paused)
        else -> appDisplayTitle
    }
    val cardSubtitle = when {
        !nowPlayingTitle.isNullOrBlank() -> {
            val stateLabel = if (isPlaying) {
                stringResource(R.string.now_playing_state_active)
            } else {
                stringResource(R.string.now_playing_paused)
            }
            if (!nowPlayingSubtitle.isNullOrBlank()) "$stateLabel • $nowPlayingSubtitle" else stateLabel
        }
        profile.category == AppProfileCategory.LIVE_TV -> profile.subtitle
        isYouTube -> {
            if (youtubeNeedsTvCode) {
                AppLocaleManager.tr(
                    ru = "Нажмите, чтобы подключить YouTube по коду ТВ (1 раз)",
                    en = "Tap to link YouTube with TV code (one-time)",
                    fr = "Appuyez pour lier YouTube avec le code TV (une seule fois)",
                    es = "Toca para vincular YouTube con código de TV (una vez)",
                    de = "Tippen, um YouTube per TV-Code zu verknüpfen (einmalig)",
                    ar = "اضغط لربط YouTube برمز التلفاز (مرة واحدة)",
                    zhHant = "點擊透過電視代碼連結 YouTube（僅需一次）",
                    ko = "탭하여 TV 코드로 YouTube 연결(1회)",
                    ja = "タップしてテレビコードで YouTube を連携（初回のみ）"
                )
            } else if (isPlaying || isPaused) {
                stringResource(R.string.now_playing_yt_queue_hint)
            } else {
                stringResource(R.string.now_playing_yt_search_hint)
            }
        }
        isPlaying -> stringResource(R.string.now_playing_state_active)
        isPaused -> stringResource(R.string.now_playing_paused)
        profile.category == AppProfileCategory.BROWSER -> profile.subtitle
        else -> stringResource(R.string.now_playing_playback_controls)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = if (isYouTube) {
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenYouTubeQueue)
                } else {
                    Modifier.fillMaxWidth()
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cardTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = cardSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (youtubeNeedsTvCode) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isYouTube) {
                        FilledTonalIconButton(onClick = onOpenYouTubeSearch) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.cd_search_videos)
                            )
                        }
                    }
                }
            }
        }

        when (profile.category) {
            AppProfileCategory.VIDEO_STREAMING,
            AppProfileCategory.MUSIC,
            AppProfileCategory.GENERIC_APP,
            AppProfileCategory.HOME_LAUNCHER -> {
                item {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedButton(
                            selected = !useTouchpad,
                            onClick = { useTouchpad = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text(stringResource(R.string.mode_dpad), maxLines = 1)
                        }
                        SegmentedButton(
                            selected = useTouchpad,
                            onClick = { useTouchpad = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text(stringResource(R.string.mode_touchpad), maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (useTouchpad) {
                        TouchpadSurface(
                            pointerReady = tvState.pointerSupported,
                            onMove = onMovePointer,
                            onClick = onClickPointer,
                            onScroll = onScrollPointer,
                            sensitivity = touchpadSensitivity,
                            modifier = Modifier.height(250.dp)
                        )
                    } else {
                        VideoDPadGrid(
                            isPlaying = isPlaying,
                            topRightAction = profile.topRightAction,
                            bottomLeftAction = profile.bottomLeftAction,
                            onTogglePlayPause = onTogglePlayPause,
                            onNextVideo = onNextVideo,
                            onOk = onAppContextOk,
                            onSendKey = onSendKey
                        )
                    }
                }
            }

            AppProfileCategory.BROWSER -> {
                item {
                    QuickTextBar(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = stringResource(R.string.browser_url_placeholder),
                        onSend = {
                            onSendText(textInput)
                            textInput = ""
                        }
                    )
                }
                item {
                    TouchpadSurface(
                        pointerReady = tvState.pointerSupported,
                        onMove = onMovePointer,
                        onClick = onClickPointer,
                        onScroll = onScrollPointer,
                        sensitivity = touchpadSensitivity,
                        modifier = Modifier.height(270.dp)
                    )
                }
            }

            AppProfileCategory.LIVE_TV -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onSendKey(RemoteKey.CHANNEL_DOWN) },
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Text(stringResource(R.string.live_channel_minus))
                        }
                        FilledTonalButton(
                            onClick = { onSendKey(RemoteKey.INFO) },
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = stringResource(R.string.cd_info))
                        }
                        FilledTonalButton(
                            onClick = { onSendKey(RemoteKey.CHANNEL_UP) },
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Text(stringResource(R.string.live_channel_plus))
                        }
                    }
                }
                if (tvState.channels.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.live_channel_list),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(tvState.channels, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            isActive = channel.id == tvState.currentChannelId,
                            onClick = { onOpenChannel(channel.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoDPadGrid(
    isPlaying: Boolean,
    topRightAction: MediaSecondaryAction,
    bottomLeftAction: MediaBottomLeftAction,
    onTogglePlayPause: () -> Unit,
    onNextVideo: () -> Unit,
    onOk: () -> Unit,
    onSendKey: (RemoteKey) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val cornerShape = RoundedCornerShape(18.dp)
    val dpadShape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Row 1: Play/Pause (top-left) | Up (top-center) | Next Video or Fast Forward (top-right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(64.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) {
                        stringResource(R.string.cd_pause)
                    } else {
                        stringResource(R.string.cd_play)
                    },
                    modifier = Modifier.size(30.dp)
                )
            }

            RepeatableTonalButton(
                onTrigger = { onSendKey(RemoteKey.UP) },
                shape = dpadShape,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1.15f).height(64.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.cd_up),
                    modifier = Modifier.size(32.dp)
                )
            }

            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (topRightAction == MediaSecondaryAction.NEXT_VIDEO) {
                        onNextVideo()
                    } else {
                        onSendKey(RemoteKey.FAST_FORWARD)
                    }
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(64.dp)
            ) {
                Icon(
                    imageVector = if (topRightAction == MediaSecondaryAction.NEXT_VIDEO) {
                        Icons.Default.SkipNext
                    } else {
                        Icons.Default.FastForward
                    },
                    contentDescription = if (topRightAction == MediaSecondaryAction.NEXT_VIDEO) {
                        stringResource(R.string.cd_next_video)
                    } else {
                        stringResource(R.string.cd_fast_forward)
                    },
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Row 2: Left | OK | Right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RepeatableTonalButton(
                onTrigger = { onSendKey(RemoteKey.LEFT) },
                shape = dpadShape,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f).height(76.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_left),
                    modifier = Modifier.size(32.dp)
                )
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOk()
                },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1.15f).height(76.dp)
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
                modifier = Modifier.weight(1f).height(76.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_right),
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // Row 3: Subtitles or Rewind (bottom-left) | Down (bottom-center) | Back (bottom-right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val key = if (bottomLeftAction == MediaBottomLeftAction.SUBTITLES) {
                        RemoteKey.SUBTITLES
                    } else {
                        RemoteKey.REWIND
                    }
                    onSendKey(key)
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(64.dp)
            ) {
                Icon(
                    imageVector = if (bottomLeftAction == MediaBottomLeftAction.SUBTITLES) {
                        Icons.Default.Subtitles
                    } else {
                        Icons.Default.FastRewind
                    },
                    contentDescription = if (bottomLeftAction == MediaBottomLeftAction.SUBTITLES) {
                        stringResource(R.string.cd_subtitles)
                    } else {
                        stringResource(R.string.cd_fast_rewind)
                    },
                    modifier = Modifier.size(26.dp)
                )
            }

            RepeatableTonalButton(
                onTrigger = { onSendKey(RemoteKey.DOWN) },
                shape = dpadShape,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1.15f).height(64.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_down),
                    modifier = Modifier.size(32.dp)
                )
            }

            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey(RemoteKey.BACK)
                },
                shape = cornerShape,
                modifier = Modifier.weight(1f).height(64.dp)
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
private fun QuickTextBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onSend,
            enabled = value.isNotEmpty()
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.cd_send_to_tv)
            )
        }
    }
}
