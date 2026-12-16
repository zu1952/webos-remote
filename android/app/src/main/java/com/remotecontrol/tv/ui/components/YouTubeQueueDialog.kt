package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.network.YouTubeVideoItem
import com.remotecontrol.tv.ui.YouTubeQueueUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeQueueDialog(
    state: YouTubeQueueUiState,
    onPlayVideo: (YouTubeVideoItem) -> Unit,
    onMoveItem: (fromIndex: Int, toIndex: Int) -> Unit,
    onMoveItemNext: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onPairWithTvCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var tvCodeInput by remember { mutableStateOf("") }
    var showManualCodeForm by remember { mutableStateOf(false) }
    var localItems by remember(state.items) { mutableStateOf(state.items) }
    var draggingVideoId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragAnchorRootY by remember { mutableFloatStateOf(0f) }
    val lazyListState = rememberLazyListState()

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.yt_queue_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (state.items.isNotEmpty()) {
                            Text(
                                text = state.queueTitle ?: stringResource(R.string.yt_queue_subtitle_fallback),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.canEdit) {
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Тяните ≡ для порядка • ← удалить • → далее",
                                        en = "Drag ≡ to reorder • ← remove • → play next",
                                        kk = "Реттеу үшін ≡ тартыңыз • ← өшіру • → келесі",
                                        ky = "Иреттөө үчүн ≡ тартыңыз • ← өчүрүү • → кийинки",
                                        uz = "Tartiblaş uçun ≡ torting • ← öçiriş • → keyingi"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!state.isLoading) {
                            IconButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh_queue)
                                )
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.action_close))
                        }
                    }
                }

                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.error != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = state.error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            FilledTonalButton(onClick = onRefresh) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                    state.items.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (state.needsTvCode || showManualCodeForm) {
                                val digitCount = tvCodeInput.count { it.isDigit() }
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = AppLocaleManager.tr(
                                                ru = "Подключение YouTube к ТВ (1 раз)",
                                                en = "Link YouTube to TV (one-time)",
                                                kk = "YouTube-ты ТД-ға қосу (1 рет)",
                                                ky = "YouTube'ту ТВга туташтыруу (1 жолу)",
                                                uz = "YouTube'ni TVga ulaş (1 marta)"
                                            ),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = AppLocaleManager.tr(
                                                ru = "YouTube на ТВ скрыл автоопределение. Чтобы показывались название видео и очередь, откройте на ТВ: YouTube → Настройки → Подключить по коду ТВ и введите 12 цифр:",
                                                en = "YouTube on TV hid auto-discovery. To see video titles and queue, open on TV: YouTube → Settings → Link with TV code and enter the 12 digits:",
                                                kk = "ТД-дағы YouTube автоанықтауды жасырды. Видео атауы мен кезекті көру үшін ТД-да ашыңыз: YouTube → Баптаулар → ТД коды арқылы қосу және 12 санды енгізіңіз:",
                                                ky = "ТВдагы YouTube автоаныктоону жашырды. Видеонун аты жана кезек көрүнүшү үчүн ТВда ачыңыз: YouTube → Жөндөөлөр → ТВ коду менен туташуу жана 12 санды киргизиңиз:",
                                                uz = "TVdagi YouTube avto-aniqlaşni yaşirdi. Video nomi va navbat körinişi uçun TVda oçing: YouTube → Sozlamalar → TV kodi bilan ulaş va 12 raqamni kiriting:"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = tvCodeInput,
                                            onValueChange = { tvCodeInput = it },
                                            singleLine = true,
                                            enabled = !state.isPairingTvCode,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            placeholder = { Text("123 456 789 012") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        state.pairingError?.let { err ->
                                            Text(
                                                text = err,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        Button(
                                            onClick = { onPairWithTvCode(tvCodeInput) },
                                            enabled = !state.isPairingTvCode && digitCount >= 9,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (state.isPairingTvCode) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(
                                                AppLocaleManager.tr(
                                                    ru = "Подключить",
                                                    en = "Link TV",
                                                    kk = "Қосу",
                                                    ky = "Туташтыруу",
                                                    uz = "Ulaş"
                                                )
                                            )
                                        }
                                    }
                                }
                                FilledTonalButton(
                                    onClick = onOpenSearch,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.yt_queue_find_video))
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.yt_queue_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onOpenSearch) {
                                    Text(stringResource(R.string.yt_queue_find_video))
                                }
                                TextButton(onClick = { showManualCodeForm = true }) {
                                    Text(
                                        AppLocaleManager.tr(
                                            ru = "Привязать по коду ТВ",
                                            en = "Link with TV code",
                                            kk = "ТД кодымен қосу",
                                            ky = "ТВ коду менен кошуу",
                                            uz = "TV kodi bilan ulaş"
                                        )
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        if (!state.actionError.isNullOrBlank()) {
                            Text(
                                text = state.actionError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        val currentCanEdit by rememberUpdatedState(state.canEdit)
                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(localItems, key = { _, it -> it.videoId }) { index, item ->
                                val isCurrent = item.videoId == state.currentVideoId
                                val isUpNext = item.videoId == state.upNextVideoId && !isCurrent
                                val badge = when {
                                    isCurrent -> stringResource(R.string.yt_queue_badge_playing)
                                    isUpNext -> stringResource(R.string.yt_queue_badge_up_next)
                                    else -> null
                                }
                                val isDragging = draggingVideoId == item.videoId
                                val latestIndex by rememberUpdatedState(index)
                                val currVideoIdx = localItems.indexOfFirst { it.videoId == state.currentVideoId }
                                val isAlreadyNext = currVideoIdx >= 0 && index == currVideoIdx + 1
                                val canRemove = localItems.size > 1
                                val canPlayNext = !isCurrent && !isAlreadyNext
                                val canReorder = state.canEdit && !isCurrent
                                var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                                val dismissState = rememberSwipeToDismissBoxState(
                                    positionalThreshold = { it * 0.35f },
                                    confirmValueChange = { value ->
                                        when (value) {
                                            SwipeToDismissBoxValue.EndToStart -> {
                                                if (state.canEdit && canRemove) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onRemoveItem(item.videoId)
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                            SwipeToDismissBoxValue.StartToEnd -> {
                                                if (state.canEdit && canPlayNext) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onMoveItemNext(item.videoId)
                                                }
                                                false
                                            }
                                            SwipeToDismissBoxValue.Settled -> true
                                        }
                                    }
                                )

                                Box(
                                    modifier = Modifier
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .graphicsLayer {
                                            translationY = if (isDragging) dragOffsetY else 0f
                                            scaleX = if (isDragging) 1.02f else 1f
                                            scaleY = if (isDragging) 1.02f else 1f
                                        }
                                ) {
                                    SwipeToDismissBox(
                                        state = dismissState,
                                        enableDismissFromEndToStart = state.canEdit && canRemove && draggingVideoId == null,
                                        enableDismissFromStartToEnd = state.canEdit && canPlayNext && draggingVideoId == null,
                                        backgroundContent = {
                                            val direction = dismissState.dismissDirection
                                            val isDeleteDir = direction == SwipeToDismissBoxValue.EndToStart
                                            val isNextDir = direction == SwipeToDismissBoxValue.StartToEnd
                                            val bgColor = when {
                                                isDeleteDir -> Color(0xFFDC2626)
                                                isNextDir -> Color(0xFF16A34A)
                                                else -> Color.Transparent
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(bgColor)
                                                    .padding(horizontal = 16.dp),
                                                contentAlignment = if (isDeleteDir) Alignment.CenterEnd else Alignment.CenterStart
                                            ) {
                                                if (isDeleteDir) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = AppLocaleManager.tr(
                                                                ru = "Удалить",
                                                                en = "Remove",
                                                                kk = "Өшіру",
                                                                ky = "Өчүрүү",
                                                                uz = "Öçiriş"
                                                            ),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color.White
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                } else if (isNextDir) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Text(
                                                            text = AppLocaleManager.tr(
                                                                ru = "Далее",
                                                                en = "Play next",
                                                                kk = "Келесі",
                                                                ky = "Кийинки",
                                                                uz = "Keyingi"
                                                            ),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        YouTubeVideoRow(
                                            item = item,
                                            highlighted = isCurrent,
                                            badgeText = badge,
                                            trailingContent = if (canReorder) {
                                                {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(width = 38.dp, height = 64.dp)
                                                            .onGloballyPositioned { handleCoords = it }
                                                            .pointerInput(state.canEdit, item.videoId) {
                                                                if (!currentCanEdit) return@pointerInput
                                                                detectDragGestures(
                                                                    onDragStart = { offset ->
                                                                        val rootY = handleCoords?.localToRoot(offset)?.y ?: return@detectDragGestures
                                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                        draggingVideoId = item.videoId
                                                                        dragStartIndex = latestIndex
                                                                        dragCurrentIndex = latestIndex
                                                                        dragOffsetY = 0f
                                                                        dragAnchorRootY = rootY
                                                                    },
                                                                    onDrag = { change, _ ->
                                                                        if (draggingVideoId != item.videoId) return@detectDragGestures
                                                                        change.consume()
                                                                        val rootY = handleCoords?.localToRoot(change.position)?.y ?: return@detectDragGestures
                                                                        dragOffsetY = rootY - dragAnchorRootY

                                                                        val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
                                                                        val draggedInfo = visibleItems.firstOrNull { it.key == item.videoId }
                                                                            ?: return@detectDragGestures
                                                                        val draggedCenter = draggedInfo.offset + draggedInfo.size / 2f + dragOffsetY

                                                                        if (dragOffsetY > 0f && dragCurrentIndex < localItems.lastIndex) {
                                                                            val nextInfo = visibleItems.firstOrNull { it.index == dragCurrentIndex + 1 }
                                                                            if (nextInfo != null && draggedCenter > nextInfo.offset + nextInfo.size / 2f) {
                                                                                val updated = localItems.toMutableList()
                                                                                val movedItem = updated.removeAt(dragCurrentIndex)
                                                                                updated.add(dragCurrentIndex + 1, movedItem)
                                                                                localItems = updated
                                                                                val delta = (nextInfo.offset - draggedInfo.offset).toFloat()
                                                                                dragAnchorRootY += delta
                                                                                dragOffsetY = rootY - dragAnchorRootY
                                                                                dragCurrentIndex += 1
                                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                            }
                                                                        } else if (dragOffsetY < 0f) {
                                                                            val minIndex = if (localItems.firstOrNull()?.videoId == state.currentVideoId) 1 else 0
                                                                            if (dragCurrentIndex > minIndex) {
                                                                                val prevInfo = visibleItems.firstOrNull { it.index == dragCurrentIndex - 1 }
                                                                                if (prevInfo != null && draggedCenter < prevInfo.offset + prevInfo.size / 2f) {
                                                                                    val updated = localItems.toMutableList()
                                                                                    val movedItem = updated.removeAt(dragCurrentIndex)
                                                                                    updated.add(dragCurrentIndex - 1, movedItem)
                                                                                    localItems = updated
                                                                                    val delta = (draggedInfo.offset - prevInfo.offset).toFloat()
                                                                                    dragAnchorRootY -= delta
                                                                                    dragOffsetY = rootY - dragAnchorRootY
                                                                                    dragCurrentIndex -= 1
                                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                                }
                                                                            }
                                                                        }
                                                                    },
                                                                    onDragEnd = {
                                                                        if (draggingVideoId == item.videoId) {
                                                                            val start = dragStartIndex
                                                                            val end = dragCurrentIndex
                                                                            draggingVideoId = null
                                                                            dragStartIndex = -1
                                                                            dragCurrentIndex = -1
                                                                            dragOffsetY = 0f
                                                                            dragAnchorRootY = 0f
                                                                            if (start >= 0 && end >= 0 && start != end) {
                                                                                onMoveItem(start, end)
                                                                            }
                                                                        }
                                                                    },
                                                                    onDragCancel = {
                                                                        draggingVideoId = null
                                                                        dragStartIndex = -1
                                                                        dragCurrentIndex = -1
                                                                        dragOffsetY = 0f
                                                                        dragAnchorRootY = 0f
                                                                        localItems = state.items
                                                                    }
                                                                )
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.DragHandle,
                                                            contentDescription = AppLocaleManager.tr(
                                                                ru = "Переместить",
                                                                en = "Reorder",
                                                                kk = "Реттеу",
                                                                ky = "Иреттөө",
                                                                uz = "Tartiblaş"
                                                            ),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                if (!isCurrent) {
                                                    onPlayVideo(item)
                                                }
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
