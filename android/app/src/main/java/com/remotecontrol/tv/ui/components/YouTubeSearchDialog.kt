package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.SearchInputMode
import com.remotecontrol.tv.network.TvIconLoader
import com.remotecontrol.tv.network.YouTubeVideoItem
import com.remotecontrol.tv.ui.YouTubeSearchUiState

@Composable
fun SlashDualIconContent(
    primaryIcon: ImageVector,
    secondaryIcon: ImageVector,
    contentDescription: String,
    primaryTint: Color,
    secondaryTint: Color,
    slashColor: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Icon(
            imageVector = primaryIcon,
            contentDescription = contentDescription,
            tint = primaryTint,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 7.dp, top = 6.dp)
                .size(22.dp)
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(
                color = slashColor,
                start = Offset(size.width * 0.62f, size.height * 0.34f),
                end = Offset(size.width * 0.36f, size.height * 0.70f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Icon(
            imageVector = secondaryIcon,
            contentDescription = null,
            tint = secondaryTint,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 5.dp)
                .size(13.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DualInputModeButton(
    activeMode: SearchInputMode,
    onShortPress: () -> Unit,
    onLongPressSwitch: (SearchInputMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slashColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.45f)
    val secondaryTint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)
    val isVoicePrimary = activeMode == SearchInputMode.VOICE
    val primaryIcon = if (isVoicePrimary) Icons.Default.Mic else Icons.Default.Keyboard
    val secondaryIcon = if (isVoicePrimary) Icons.Default.Keyboard else Icons.Default.Mic
    val description = if (isVoicePrimary) {
        stringResource(R.string.cd_voice_hold_keyboard)
    } else {
        stringResource(R.string.cd_keyboard_hold_voice)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onShortPress()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val nextMode = if (isVoicePrimary) {
                        SearchInputMode.KEYBOARD
                    } else {
                        SearchInputMode.VOICE
                    }
                    onLongPressSwitch(nextMode)
                }
            )
    ) {
        SlashDualIconContent(
            primaryIcon = primaryIcon,
            secondaryIcon = secondaryIcon,
            contentDescription = description,
            primaryTint = MaterialTheme.colorScheme.primary,
            secondaryTint = secondaryTint,
            slashColor = slashColor
        )
    }
}

@Composable
fun YouTubeSearchDialog(
    state: YouTubeSearchUiState,
    inputMode: SearchInputMode,
    onSearch: (String) -> Unit,
    onVoiceInput: () -> Unit,
    onToggleInputMode: () -> Unit,
    onPlayVideo: (YouTubeVideoItem) -> Unit,
    onEnqueueVideo: (YouTubeVideoItem, Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var query by remember(state.query) { mutableStateOf(state.query) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (inputMode == SearchInputMode.KEYBOARD) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 24.dp)
                .heightIn(min = 320.dp, max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.yt_search_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_close))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.yt_search_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (query.isNotBlank()) onSearch(query)
                            }
                        ),
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.action_clear)
                                    )
                                }
                            }
                        },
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
                    IconButton(
                        onClick = { if (query.isNotBlank()) onSearch(query) },
                        enabled = query.isNotBlank() && !state.isLoading
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.action_search)
                        )
                    }
                }

                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.error != null -> {
                        Text(
                            text = state.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    state.results.isEmpty() -> {
                        Text(
                            text = if (state.query.isBlank()) {
                                stringResource(R.string.yt_search_empty_hint)
                            } else {
                                stringResource(R.string.yt_search_no_results, state.query)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.results, key = { it.videoId }) { item ->
                                var menuExpanded by remember(item.videoId) { mutableStateOf(false) }
                                Box {
                                    YouTubeVideoRow(
                                        item = item,
                                        onClick = { onPlayVideo(item) },
                                        onLongClick = if (state.canQueueToTv) {
                                            { menuExpanded = true }
                                        } else {
                                            null
                                        },
                                        trailingContent = if (state.canQueueToTv) {
                                            {
                                                IconButton(
                                                    onClick = { menuExpanded = true },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.MoreVert,
                                                        contentDescription = stringResource(R.string.cd_actions),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    AppLocaleManager.tr(
                                                        ru = "Воспроизвести следующим",
                                                        en = "Play next",
                                                        fr = "Lire ensuite",
                                                        es = "Reproducir a continuación",
                                                        de = "Als Nächstes abspielen",
                                                        ar = "التشغيل تالياً",
                                                        zhHant = "下一部播放",
                                                        ko = "다음 동영상으로 재생",
                                                        ja = "次に再生"
                                                    )
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onEnqueueVideo(item, true)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    AppLocaleManager.tr(
                                                        ru = "Добавить в очередь",
                                                        en = "Add to queue",
                                                        fr = "Ajouter à la file",
                                                        es = "Agregar a la cola",
                                                        de = "Zur Warteschlange hinzufügen",
                                                        ar = "إضافة إلى القائمة",
                                                        zhHant = "加入佇列",
                                                        ko = "대기열에 추가",
                                                        ja = "キューに追加"
                                                    )
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onEnqueueVideo(item, false)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YouTubeVideoRow(
    item: YouTubeVideoItem,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    badgeText: String? = null,
    onLongClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var thumbBitmap by remember(item.thumbnailUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(item.thumbnailUrl) {
        thumbBitmap = TvIconLoader.load(item.thumbnailUrl)
    }

    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            }
        )
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(clickModifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F172A)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (item.duration.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = item.duration,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (highlighted) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.channelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}
