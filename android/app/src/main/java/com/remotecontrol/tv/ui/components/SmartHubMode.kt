package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.TvApp
import com.remotecontrol.tv.core.model.TvChannel
import com.remotecontrol.tv.core.model.TvInput
import com.remotecontrol.tv.core.model.TvState
import com.remotecontrol.tv.core.profile.AppProfileCategory
import com.remotecontrol.tv.core.profile.AppProfileRegistry
import com.remotecontrol.tv.network.TvIconLoader

@Composable
fun SmartHubMode(
    tvState: TvState,
    onLaunchApp: (String) -> Unit,
    onSwitchInput: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenActiveApp: () -> Unit,
    onOpenUtilities: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showChannels by remember { mutableStateOf(false) }

    val activeProfile = remember(tvState.foregroundAppId) {
        AppProfileRegistry.resolve(tvState.foregroundAppId)
    }
    val activeAppTitle = remember(tvState.apps, tvState.foregroundAppId) {
        val tvAppTitle = tvState.apps.firstOrNull { it.id == tvState.foregroundAppId }?.title
        AppProfileRegistry.displayTitle(tvState.foregroundAppId, tvAppTitle)
    }
    val hasActiveApp = !tvState.foregroundAppId.isNullOrBlank() &&
        activeProfile.category != AppProfileCategory.HOME_LAUNCHER &&
        activeProfile.category != AppProfileCategory.LIVE_TV

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (hasActiveApp) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenActiveApp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.smarthub_active_app_banner, activeAppTitle),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.cd_open_active_app),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (tvState.inputs.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.smarthub_inputs_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = tvState.foregroundAppId == "com.webos.app.livetv",
                            onClick = { onLaunchApp("com.webos.app.livetv") },
                            label = { Text(stringResource(R.string.smarthub_live_tv)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.LiveTv,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    items(tvState.inputs, key = { it.id }) { input: TvInput ->
                        val isActive = tvState.foregroundAppId == input.appId && input.appId != null
                        FilterChip(
                            selected = isActive,
                            onClick = { onSwitchInput(input.id) },
                            label = { Text(input.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Input,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.smarthub_apps_title, tvState.apps.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenUtilities,
                        label = {
                            Text(
                                AppLocaleManager.tr(
                                    ru = "Утилиты",
                                    en = "Tools",
                                    fr = "Outils",
                                    es = "Herramientas",
                                    de = "Werkzeuge",
                                    ar = "الأدوات",
                                    zhHant = "工具",
                                    ko = "도구",
                                    ja = "ツール"
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                    if (tvState.channels.isNotEmpty()) {
                        FilterChip(
                            selected = showChannels,
                            onClick = { showChannels = !showChannels },
                            label = { Text(stringResource(R.string.smarthub_channels_chip, tvState.channels.size)) },
                            leadingIcon = {
                                Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }
        }

        if (!showChannels) {
            val rows = tvState.apps.chunked(3)
            if (rows.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.smarthub_loading_apps),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(rows) { rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (app in rowApps) {
                            AppTile(
                                app = app,
                                isActive = app.id == tvState.foregroundAppId,
                                onClick = { onLaunchApp(app.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowApps.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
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

@Composable
private fun AppTile(
    app: TvApp,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColors = listOf(
        Color(0xFF0EA5E9),
        Color(0xFF6366F1),
        Color(0xFFEC4899),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFF8B5CF6)
    )
    val displayTitle = AppProfileRegistry.displayTitle(app.id, app.title)
    val badgeColor = accentColors[(app.id.hashCode() and 0x7fffffff) % accentColors.size]
    var iconBitmap by remember(app.iconUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(app.iconUrl) {
        iconBitmap = TvIconLoader.load(app.iconUrl)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        tonalElevation = if (isActive) 4.dp else 1.dp,
        modifier = modifier
            .height(106.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = iconBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val initial = displayTitle.firstOrNull()?.uppercaseChar()?.toString()
                    if (initial != null) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    } else {
                        Icon(Icons.Default.Apps, contentDescription = null, tint = badgeColor)
                    }
                }
            }

            Text(
                text = displayTitle,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ChannelRow(
    channel: TvChannel,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = channel.number,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(48.dp)
            )
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
