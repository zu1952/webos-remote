package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.model.RemoteKey
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TouchpadSurface(
    pointerReady: Boolean,
    onMove: (dx: Int, dy: Int) -> Unit,
    onClick: () -> Unit,
    onScroll: (dx: Int, dy: Int) -> Unit,
    modifier: Modifier = Modifier,
    pointerTitle: String? = null,
    sensitivity: Float = 1.4f,
    swipeMode: Boolean = false,
    onSwipeKey: ((RemoteKey) -> Unit)? = null
) {
    val resolvedPointerTitle = pointerTitle ?: stringResource(R.string.touchpad_magic_remote)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val swipeThresholdPx = with(density) { 44.dp.toPx() }
    val swipeScrollThresholdPx = with(density) { 36.dp.toPx() }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnScroll by rememberUpdatedState(onScroll)
    val currentOnSwipeKey by rememberUpdatedState(onSwipeKey)
    val currentSensitivity by rememberUpdatedState(sensitivity)
    var accX by remember { mutableFloatStateOf(0f) }
    var accY by remember { mutableFloatStateOf(0f) }
    var scrollAccY by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnClick()
                        }
                    )
                }
                .pointerInput(swipeMode) {
                    detectDragGestures(
                        onDragEnd = {
                            accX = 0f
                            accY = 0f
                        },
                        onDragCancel = {
                            accX = 0f
                            accY = 0f
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        val swipeCallback = currentOnSwipeKey
                        if (swipeMode && swipeCallback != null) {
                            accX += dragAmount.x
                            accY += dragAmount.y
                            if (abs(accX) >= swipeThresholdPx || abs(accY) >= swipeThresholdPx) {
                                val key = if (abs(accX) >= abs(accY)) {
                                    if (accX > 0f) RemoteKey.RIGHT else RemoteKey.LEFT
                                } else {
                                    if (accY > 0f) RemoteKey.DOWN else RemoteKey.UP
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                swipeCallback(key)
                                accX = 0f
                                accY = 0f
                            }
                        } else {
                            accX += dragAmount.x * currentSensitivity
                            accY += dragAmount.y * currentSensitivity
                            val dx = accX.roundToInt()
                            val dy = accY.roundToInt()
                            if (dx != 0 || dy != 0) {
                                currentOnMove(dx, dy)
                                accX -= dx
                                accY -= dy
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val isActive = pointerReady || swipeMode
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mouse,
                    contentDescription = null,
                    tint = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = when {
                        swipeMode -> stringResource(R.string.touchpad_swipe_title)
                        pointerReady -> resolvedPointerTitle
                        else -> stringResource(R.string.touchpad_connecting)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (swipeMode) {
                        stringResource(R.string.touchpad_swipe_hint)
                    } else {
                        stringResource(R.string.touchpad_cursor_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .width(56.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                .pointerInput(swipeMode) {
                    detectDragGestures(
                        onDragEnd = { scrollAccY = 0f },
                        onDragCancel = { scrollAccY = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        val swipeCallback = currentOnSwipeKey
                        if (swipeMode && swipeCallback != null) {
                            scrollAccY += dragAmount.y
                            if (abs(scrollAccY) >= swipeScrollThresholdPx) {
                                val key = if (scrollAccY > 0f) RemoteKey.DOWN else RemoteKey.UP
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                swipeCallback(key)
                                scrollAccY = 0f
                            }
                        } else {
                            scrollAccY += dragAmount.y
                            val step = (scrollAccY / 10f).roundToInt()
                            if (step != 0) {
                                currentOnScroll(0, -step * 25)
                                scrollAccY -= step * 10f
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = stringResource(R.string.touchpad_scroll),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.touchpad_scroll),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
