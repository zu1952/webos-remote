package com.remotecontrol.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RepeatableTonalButton(
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    shape: Shape = RoundedCornerShape(14.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    initialDelayMs: Long = 350L,
    repeatIntervalMs: Long = 130L,
    content: @Composable () -> Unit
) {
    val latestOnTrigger by rememberUpdatedState(onTrigger)
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }

    val active = isPressed || isHighlighted
    val animatedContainerColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else containerColor,
        label = "repeatableContainer"
    )
    val animatedContentColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.onPrimaryContainer else contentColor,
        label = "repeatableContent"
    )

    Surface(
        shape = shape,
        color = animatedContainerColor,
        contentColor = animatedContentColor,
        tonalElevation = if (active) 6.dp else 2.dp,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 46.dp)
            .clip(shape)
            .pointerInput(initialDelayMs, repeatIntervalMs) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        var repeated = false

                        val repeatJob = launch {
                            delay(initialDelayMs)
                            repeated = true
                            while (true) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnTrigger()
                                delay(repeatIntervalMs)
                            }
                        }
                        val up = try {
                            waitForUpOrCancellation()
                        } finally {
                            repeatJob.cancel()
                            isPressed = false
                        }
                        if (up != null && !repeated) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnTrigger()
                        }
                    }
                }
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides animatedContentColor) {
                content()
            }
        }
    }
}
