package com.remotecontrol.tv.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.brand.BrandConfig
import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.ConnectionStatus
import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.ui.MainUiState
import com.remotecontrol.tv.ui.components.BrandHeaderTitle
import com.remotecontrol.tv.ui.components.LanguagePickerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoveryScreen(
    state: MainUiState,
    onScan: () -> Unit,
    onConnect: (TvDevice) -> Unit,
    onAddManual: (ip: String, name: String, mac: String?) -> Unit,
    onWake: (TvDevice) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onOpenSupport: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismissWolGuide: () -> Unit = {},
    onTrustNewCertificate: () -> Unit = {}
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val onlineKeys = remember(state.discoveredDevices) {
        state.discoveredDevices.map { "${it.platform}_${it.ip}" }.toSet()
    }
    val savedKeys = remember(state.savedDevices) {
        state.savedDevices.map { "${it.platform}_${it.ip}" }.toSet()
    }
    val newDiscovered = remember(state.discoveredDevices, savedKeys) {
        state.discoveredDevices.filterNot { "${it.platform}_${it.ip}" in savedKeys }
    }
    val showEmptyHint = state.savedDevices.isEmpty() && newDiscovered.isEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    BrandHeaderTitle(detectedBrand = state.detectedBrand)
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.cd_add_by_ip)
                        )
                    }
                    IconButton(onClick = onOpenSupport) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = stringResource(R.string.cd_service_info)
                        )
                    }
                    IconButton(onClick = { showLanguageDialog = true }) {
                        Icon(
                            Icons.Default.Language,
                            contentDescription = stringResource(R.string.language_button_cd)
                        )
                    }
                    IconButton(onClick = onScan, enabled = !state.isScanning) {
                        if (state.isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.cd_search_tv)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.tvState.status == ConnectionStatus.CONNECTING ||
                state.tvState.status == ConnectionStatus.PAIRING_REQUIRED ||
                state.tvState.status == ConnectionStatus.ERROR
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (state.tvState.status == ConnectionStatus.ERROR) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (state.tvState.status != ConnectionStatus.ERROR) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                }
                                Text(
                                    text = state.tvState.statusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (state.tvState.tlsPinMismatchHost != null) {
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
                }
            }

            if (showEmptyHint) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val hintTitle = if (BrandConfig.isBrandedOem) {
                                AppLocaleManager.tr(
                                    ru = "Подключение к ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                    en = "Connect to ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                    kk = "${BrandConfig.brandName} (${BrandConfig.supportedSeries}) ТД-ға қосылу",
                                    ky = "${BrandConfig.brandName} (${BrandConfig.supportedSeries}) ТВ-га туташуу",
                                    uz = "${BrandConfig.brandName} (${BrandConfig.supportedSeries}) TV-ga ulaniş"
                                )
                            } else {
                                stringResource(R.string.discovery_hint_title)
                            }
                            Text(
                                text = hintTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = stringResource(R.string.discovery_hint_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = onScan, enabled = !state.isScanning) {
                                    Text(
                                        text = if (state.isScanning) {
                                            stringResource(R.string.discovery_searching)
                                        } else {
                                            stringResource(R.string.discovery_find_tv)
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                OutlinedButton(onClick = { showAddDialog = true }) {
                                    Text(
                                        text = stringResource(R.string.discovery_enter_ip),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            state.scanMessage?.let { msg ->
                item {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.detectedGoogleTvNames.isNotEmpty()) {
                item {
                    val gtvList = state.detectedGoogleTvNames.joinToString(", ")
                    val brand = BrandConfig.brandName.ifBlank { "webOS Hub" }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFF59E0B).copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Обнаружен ТВ на Google TV ($gtvList)",
                                        en = "Google TV detected ($gtvList)",
                                        kk = "Google TV теледидары табылды ($gtvList)",
                                        ky = "Google TV сыналгысы табылды ($gtvList)",
                                        uz = "Google TV aniqlandi ($gtvList)"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Это приложение предназначено для телевизоров $brand на базе webOS Hub (серии ${BrandConfig.supportedSeries}). Для моделей на Google TV используйте приложение Google TV.",
                                    en = "This app is designed for $brand TVs running webOS Hub (${BrandConfig.supportedSeries}). For Google TV models, please use the Google TV app.",
                                    kk = "Бұл қолданба webOS Hub негізіндегі $brand теледидарларына (${BrandConfig.supportedSeries}) арналған. Google TV үлгілері үшін Google TV қолданбасын пайдаланыңыз.",
                                    ky = "Бул колдонмо webOS Hub негизиндеги $brand сыналгыларына (${BrandConfig.supportedSeries}) арналган. Google TV үлгүлөрү үчүн Google TV колдонмосун колдонуңуз.",
                                    uz = "Uşbu ilova webOS Hub asosidagi $brand televizorlari (${BrandConfig.supportedSeries}) uçun möljallangan. Google TV modellari uçun Google TV ilovasidan foydalaning."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    val openedMarket = runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.videos"))
                                        )
                                        true
                                    }.getOrDefault(false)
                                    if (!openedMarket) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.videos"))
                                            )
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Открыть Google TV",
                                        en = "Open Google TV",
                                        kk = "Google TV ашу",
                                        ky = "Google TV ачуу",
                                        uz = "Google TVni oçiş"
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (state.savedDevices.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.discovery_my_devices),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(state.savedDevices, key = { "saved_${it.platform}_${it.id}_${it.ip}" }) { device ->
                    DeviceCard(
                        device = device,
                        isOnline = "${device.platform}_${device.ip}" in onlineKeys,
                        isSaved = true,
                        onConnect = { onConnect(device) },
                        onWake = { onWake(device) },
                        onDelete = { onRemoveSaved(device.id) }
                    )
                }
            }

            if (newDiscovered.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.discovery_found_network),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(newDiscovered, key = { "disc_${it.platform}_${it.ip}" }) { device ->
                    DeviceCard(
                        device = device,
                        isOnline = true,
                        isSaved = false,
                        onConnect = { onConnect(device) },
                        onWake = null,
                        onDelete = null
                    )
                }
            }

            if (!state.wolGuideDismissed) {
                item {
                    WolSetupGuideCard(onDismiss = onDismissWolGuide)
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Диагностика сети",
                                    en = "Network Diagnostics",
                                    kk = "Желі диагностикасы",
                                    ky = "Тармак диагностикасы",
                                    uz = "Tarmoq diagnostikasi"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onRunDiagnostics,
                                enabled = !state.isRunningDiagnostics,
                                modifier = Modifier.size(32.dp)
                            ) {
                                if (state.isRunningDiagnostics) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = AppLocaleManager.tr(
                                            ru = "Проверить",
                                            en = "Check",
                                            kk = "Тексеру",
                                            ky = "Текшерүү",
                                            uz = "Tekşiriş"
                                        ),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        val report = state.diagnosticsReport
                        if (report != null) {
                            DiscoveryDiagLine(
                                ok = report.wifiConnected,
                                text = if (report.wifiConnected) {
                                    AppLocaleManager.tr(
                                        ru = "Wi-Fi подключён (${report.localIpv4 ?: "LAN"})",
                                        en = "Wi-Fi connected (${report.localIpv4 ?: "LAN"})",
                                        kk = "Wi-Fi қосылған (${report.localIpv4 ?: "LAN"})",
                                        ky = "Wi-Fi туташкан (${report.localIpv4 ?: "LAN"})",
                                        uz = "Wi-Fi ulangan (${report.localIpv4 ?: "LAN"})"
                                    )
                                } else {
                                    AppLocaleManager.tr(
                                        ru = "Wi-Fi не подключён",
                                        en = "Wi-Fi is not connected",
                                        kk = "Wi-Fi қосылмаған",
                                        ky = "Wi-Fi туташкан эмес",
                                        uz = "Wi-Fi ulanmagan"
                                    )
                                }
                            )
                            DiscoveryDiagLine(
                                ok = !report.vpnActive,
                                text = if (report.vpnActive) {
                                    AppLocaleManager.tr(
                                        ru = "Активен VPN — отключите его для поиска ТВ",
                                        en = "Active VPN — turn it off to find TV",
                                        kk = "VPN қосулы — ТД табу үшін өшіріңіз",
                                        ky = "VPN күйүк — ТВ табуу үчүн өчүрүңүз",
                                        uz = "VPN faol — TV topiş uçun öçiring"
                                    )
                                } else {
                                    AppLocaleManager.tr(
                                        ru = "VPN отключён",
                                        en = "VPN is off",
                                        kk = "VPN өшірулі",
                                        ky = "VPN өчүк",
                                        uz = "VPN öçiq"
                                    )
                                }
                            )
                            if (report.targetIp != null) {
                                val reachable = report.port3001Open == true || report.port3000Open == true
                                val msUnit = AppLocaleManager.tr(
                                    ru = "мс",
                                    en = "ms",
                                    kk = "мс",
                                    ky = "мс",
                                    uz = "ms"
                                )
                                val pingSuffix = report.latencyMs?.let { " ($it $msUnit)" }.orEmpty()
                                DiscoveryDiagLine(
                                    ok = reachable,
                                    text = if (reachable) {
                                        AppLocaleManager.tr(
                                            ru = "ТВ ${report.targetIp} доступен$pingSuffix",
                                            en = "TV ${report.targetIp} reachable$pingSuffix",
                                            kk = "ТД ${report.targetIp} қолжетімді$pingSuffix",
                                            ky = "ТВ ${report.targetIp} жеткиликтүү$pingSuffix",
                                            uz = "TV ${report.targetIp} mavjud$pingSuffix"
                                        )
                                    } else {
                                        AppLocaleManager.tr(
                                            ru = "ТВ ${report.targetIp} не отвечает (возможно выключен)",
                                            en = "TV ${report.targetIp} not responding (may be off)",
                                            kk = "ТД ${report.targetIp} жауап бермейді (өшірулі болуы мүмкін)",
                                            ky = "ТВ ${report.targetIp} жооп бербейт (өчүк болушу мүмкүн)",
                                            uz = "TV ${report.targetIp} javob bermayapti (öçirilgan bölişi mumkin)"
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAddDialog) {
        AddTvDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { ip, name, mac ->
                showAddDialog = false
                onAddManual(ip, name, mac)
            }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguage = state.appLanguage,
            onSelect = onSelectLanguage,
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
private fun DeviceCard(
    device: TvDevice,
    isOnline: Boolean,
    isSaved: Boolean,
    onConnect: () -> Unit,
    onWake: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onConnect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Tv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isOnline) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E))
                        )
                    }
                    val modelPart = device.modelName.takeIf { it.isNotBlank() } ?: "Smart TV"
                    val subtitle = buildString {
                        append(modelPart)
                        append(" • ")
                        append(device.ip)
                        device.serialNumber?.takeIf { it.isNotBlank() }?.let { sn ->
                            append(" • S/N ")
                            append(sn)
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onWake != null) {
                FilledTonalIconButton(
                    onClick = onWake,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = stringResource(R.string.action_power_on),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }

            Button(
                onClick = onConnect,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.action_open))
            }

            if (isSaved && (onWake != null || onDelete != null)) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.cd_actions))
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (onWake != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_power_on)) },
                                onClick = {
                                    menuExpanded = false
                                    onWake()
                                }
                            )
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete)) },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private val MAC_COLON_DASH_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")
private val MAC_PLAIN_HEX_REGEX = Regex("^[0-9A-Fa-f]{12}$")

private fun isValidIpv4Address(raw: String): Boolean {
    val clean = raw.trim()
    val parts = clean.split(".")
    if (parts.size != 4) return false
    return parts.all { part ->
        part.isNotEmpty() && part.all { it.isDigit() } && (part.toIntOrNull()?.let { it in 0..255 } == true)
    }
}

private fun isValidOptionalMac(raw: String): Boolean {
    val clean = raw.trim()
    if (clean.isEmpty()) return true
    return MAC_COLON_DASH_REGEX.matches(clean) || MAC_PLAIN_HEX_REGEX.matches(clean)
}

@Composable
private fun AddTvDialog(
    onDismiss: () -> Unit,
    onConfirm: (ip: String, name: String, mac: String?) -> Unit
) {
    var ip by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }

    val ipTrimmed = ip.trim()
    val ipInvalid = ipTrimmed.isNotEmpty() && !isValidIpv4Address(ipTrimmed)
    val macInvalid = !isValidOptionalMac(mac)
    val canConfirm = isValidIpv4Address(ipTrimmed) && !macInvalid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text(stringResource(R.string.add_dialog_ip_label)) },
                    isError = ipInvalid,
                    supportingText = if (ipInvalid) {
                        {
                            Text(
                                AppLocaleManager.tr(
                                    ru = "Введите корректный IPv4, например 192.168.1.50",
                                    en = "Enter a valid IPv4 address, e.g. 192.168.1.50",
                                    kk = "Дұрыс IPv4 енгізіңіз, мысалы 192.168.1.50",
                                    ky = "Туура IPv4 киргизиңиз, мисалы 192.168.1.50",
                                    uz = "Töğri IPv4 kiriting, masalan 192.168.1.50"
                                )
                            )
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Smart TV") },
                    label = { Text(stringResource(R.string.add_dialog_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it },
                    label = { Text(stringResource(R.string.add_dialog_mac_label)) },
                    isError = macInvalid,
                    supportingText = if (macInvalid) {
                        {
                            Text(
                                AppLocaleManager.tr(
                                    ru = "Формат MAC: AA:BB:CC:11:22:33",
                                    en = "MAC format: AA:BB:CC:11:22:33",
                                    kk = "MAC пішімі: AA:BB:CC:11:22:33",
                                    ky = "MAC форматы: AA:BB:CC:11:22:33",
                                    uz = "MAC formati: AA:BB:CC:11:22:33"
                                )
                            )
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(ipTrimmed, name, mac.trim().takeIf { it.isNotEmpty() }) },
                enabled = canConfirm
            ) {
                Text(stringResource(R.string.action_connect))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun WolSetupGuideCard(
    onDismiss: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PowerSettingsNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = AppLocaleManager.tr(
                        ru = "Включение ТВ с телефона (Wake-on-LAN)",
                        en = "Turn on TV from phone (Wake-on-LAN)",
                        kk = "ТД-ны телефоннан қосу (Wake-on-LAN)",
                        ky = "ТВны телефондон күйгүзүү (Wake-on-LAN)",
                        uz = "TVni telefondan yoqiş (Wake-on-LAN)"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = AppLocaleManager.tr(
                    ru = "Чтобы включать выключенный телевизор из приложения, один раз включите опцию на ТВ:",
                    en = "To power on your TV while it is off, enable this setting once on the TV:",
                    kk = "Өшірулі теледидарды қосымшадан қосу үшін ТД-да осы баптауды бір рет қосыңыз:",
                    ky = "Өчүп турган сыналгыны колдонмодон күйгүзүү үчүн ТВда бул жөндөөнү бир жолу күйгүзүңүз:",
                    uz = "Öçirilgan televizorni ilovadan yoqiş uçun TVda uşbu sozlamani bir marta yoqing:"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = AppLocaleManager.tr(
                    ru = "1. Настройки (⚙) → Все настройки → Общие → Внешние устройства\n2. Включение ТВ с мобильного → Включить через Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nНа некоторых моделях: Настройки → Подключение → Управление мобильным подключением.",
                    en = "1. Settings (⚙) → All Settings → General → External Devices\n2. TV On With Mobile → Turn On via Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nOn some models: Settings → Connection → Mobile Connection Management.",
                    kk = "1. Баптаулар (⚙) → Барлық баптаулар → Жалпы → Сыртқы құрылғылар\n2. ТД-ны мобильді құрылғыдан қосу → Wi-Fi арқылы қосу (Wake on Wi-Fi / Mobile TV On)\nКейбір үлгілерде: Баптаулар → Қосылу → Мобильді қосылымды басқару.",
                    ky = "1. Жөндөөлөр (⚙) → Бардык жөндөөлөр → Жалпы → Тышкы түзмөктөр\n2. Мобилдик түзмөктөн ТВ күйгүзүү → Wi-Fi аркылуу күйгүзүү (Wake on Wi-Fi / Mobile TV On)\nКээ бир моделдерде: Жөндөөлөр → Туташуу → Мобилдик туташууну башкаруу.",
                    uz = "1. Sozlamalar (⚙) → Barça sozlamalar → Umumiy → Taşqi qurilmalar\n2. Mobil qurilmadan TVni yoqiş → Wi-Fi orqali yoqiş (Wake on Wi-Fi / Mobile TV On)\nAyrim modellarda: Sozlamalar → Ulaniş → Mobil ulanişni boşqariş."
                ),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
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

@Composable
private fun DiscoveryDiagLine(
    ok: Boolean,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) Color(0xFF22C55E) else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
        )
    }
}
