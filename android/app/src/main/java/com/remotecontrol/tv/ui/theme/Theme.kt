package com.remotecontrol.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.remotecontrol.tv.core.brand.BrandConfig

private fun buildRemoteColorScheme() = darkColorScheme(
    primary = Color(BrandConfig.primaryAccentHex),
    onPrimary = if (BrandConfig.isBrandedOem) Color(0xFFFFFFFF) else Color(0xFF06202E),
    primaryContainer = if (BrandConfig.isBrandedOem) Color(0xFF4C0519) else Color(0xFF0C4A6E),
    onPrimaryContainer = if (BrandConfig.isBrandedOem) Color(0xFFFFE4E6) else Color(0xFFE0F2FE),
    secondary = Color(BrandConfig.secondaryAccentHex),
    onSecondary = if (BrandConfig.isBrandedOem) Color(0xFF06202E) else Color(0xFF1E1B4B),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    error = Color(0xFFF87171)
)

@Composable
fun RemoteControlTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = buildRemoteColorScheme(),
        content = content
    )
}
