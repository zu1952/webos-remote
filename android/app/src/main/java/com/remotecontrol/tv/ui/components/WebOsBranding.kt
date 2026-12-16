package com.remotecontrol.tv.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.brand.BrandConfig

@Composable
fun BrandHeaderTitle(
    detectedBrand: String?,
    modifier: Modifier = Modifier
) {
    val oemBrand = BrandConfig.brandName.trim().takeIf { it.isNotEmpty() }
    val resolvedBrand = oemBrand ?: detectedBrand?.trim()?.takeIf { it.isNotEmpty() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        if (resolvedBrand != null) {
            Text(
                text = resolvedBrand,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.platform_label_remote),
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Text(
                text = BrandConfig.appDisplayName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BrandSplashOverlay(
    brandName: String? = null,
    isSearching: Boolean = false
) {
    val primaryAccent = Color(BrandConfig.primaryAccentHex)
    val secondaryAccent = Color(BrandConfig.secondaryAccentHex)
    val oemBrand = BrandConfig.brandName.trim().takeIf { it.isNotEmpty() }
    val cleanBrand = oemBrand ?: brandName?.trim()?.takeIf { it.isNotEmpty() }
    val entranceScale = remember { Animatable(0.86f) }
    val entranceAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        entranceAlpha.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        entranceScale.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
    }

    val pulseTransition = rememberInfiniteTransition(label = "brand_splash_pulse")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.52f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF070B16),
                        Color(0xFF0F172A),
                        Color(0xFF1A0B1E)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = glowAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f,
                center = center
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(entranceScale.value)
                .alpha(entranceAlpha.value)
                .padding(horizontal = 24.dp)
        ) {
            Canvas(modifier = Modifier.size(92.dp)) {
                val stroke = 4.dp.toPx()
                val frameW = size.width * 0.78f
                val frameH = size.height * 0.54f
                val left = (size.width - frameW) / 2f
                val top = size.height * 0.18f

                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(primaryAccent, secondaryAccent)
                    ),
                    topLeft = Offset(left, top),
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = stroke)
                )

                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(primaryAccent, secondaryAccent)
                    ),
                    start = Offset(size.width * 0.34f, top + frameH + 10.dp.toPx()),
                    end = Offset(size.width * 0.66f, top + frameH + 10.dp.toPx()),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )

                drawArc(
                    color = secondaryAccent,
                    startAngle = 215f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.33f, top + frameH * 0.25f),
                    size = Size(size.width * 0.34f, frameH * 0.55f),
                    style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round)
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = cleanBrand ?: "SMART TV",
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
                color = Color.White
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.splash_subtitle),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 4.sp,
                color = Color(0xFF94A3B8)
            )
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.White.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 44.dp)
                .alpha(entranceAlpha.value)
        ) {
            AnimatedContent(
                targetState = cleanBrand,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "splash_bottom_brand"
            ) { brand ->
                val caption = when {
                    isSearching -> stringResource(R.string.splash_searching)
                    brand != null -> "$brand Smart TV"
                    else -> BrandConfig.appDisplayName
                }
                Text(
                    text = caption,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                    color = Color(0xFFCBD5E1),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
    }
}
