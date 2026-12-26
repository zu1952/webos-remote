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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import com.remotecontrol.tv.ui.components.AdBanner
import com.remotecontrol.tv.ui.components.BrandHeaderTitle
import com.remotecontrol.tv.ui.components.LanguagePickerDialog
import com.remotecontrol.tv.ui.components.ProBadge
import com.remotecontrol.tv.ui.components.TrialTopBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoveryScreen(
    state: MainUiState,
    canReturnToRemote: Boolean = false,
    onReturnToRemote: () -> Unit = {},
    onScan: () -> Unit,
    onConnect: (TvDevice) -> Unit,
    onAddManual: (ip: String, name: String, mac: String?) -> Unit,
    onWake: (TvDevice) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onRenameSaved: (deviceId: String, newName: String) -> Unit = { _, _ -> },
    onRunDiagnostics: () -> Unit,
    onOpenSupport: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismissWolGuide: () -> Unit = {},
    onTrustNewCertificate: () -> Unit = {},
    onOpenPaywall: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var renameTargetDevice by remember { mutableStateOf<TvDevice?>(null) }
    var searchTriggeredForNewTv by remember { mutableStateOf(false) }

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
            Column {
                TopAppBar(
                    navigationIcon = {
                        if (canReturnToRemote) {
                            IconButton(onClick = onReturnToRemote) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = AppLocaleManager.tr(
                                        ru = "Назад к пульту",
                                        en = "Back to remote",
                                        fr = "Retour à la télécommande",
                                        es = "Volver al mando",
                                        de = "Zurück zur Fernbedienung",
                                        ar = "العودة إلى الريموت",
                                        zhHant = "返回遙控器",
                                        ko = "리모컨으로 돌아가기",
                                        ja = "リモコンに戻る"
                                    )
                                )
                            }
                        }
                    },
                    title = {
                        BrandHeaderTitle(detectedBrand = state.detectedBrand)
                    },
                    actions = {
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
                if (state.entitlement.trialDaysRemaining > 0) {
                    TrialTopBanner(
                        daysRemaining = state.entitlement.trialDaysRemaining,
                        onClick = { onOpenPaywall(true) }
                    )
                }
            }
        },
        bottomBar = {
            if (state.entitlement.showAds) {
                AdBanner()
            }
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
                                            fr = "Faire confiance au nouveau certificat",
                                            es = "Confiar en el nuevo certificado",
                                            de = "Neuem Zertifikat vertrauen",
                                            ar = "الوثوق بالشهادة الجديدة",
                                            zhHant = "信任新憑證",
                                            ko = "새 인증서 신뢰",
                                            ja = "新しい証明書を信頼"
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
                                    fr = "Connexion à ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                    es = "Conectar a ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                    de = "Mit ${BrandConfig.brandName} (${BrandConfig.supportedSeries}) verbinden",
                                    ar = "الاتصال بـ ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                    zhHant = "連線至 ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                    ko = "${BrandConfig.brandName} (${BrandConfig.supportedSeries}) 연결",
                                    ja = "${BrandConfig.brandName} (${BrandConfig.supportedSeries}) に接続"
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
                                        fr = "Google TV détecté ($gtvList)",
                                        es = "Google TV detectado ($gtvList)",
                                        de = "Google TV erkannt ($gtvList)",
                                        ar = "تم اكتشاف Google TV ($gtvList)",
                                        zhHant = "偵測到 Google TV ($gtvList)",
                                        ko = "Google TV 감지됨 ($gtvList)",
                                        ja = "Google TV を検出しました ($gtvList)"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Это приложение предназначено для телевизоров $brand на базе webOS Hub (серии ${BrandConfig.supportedSeries}). Для моделей на Google TV используйте приложение Google TV.",
                                    en = "This app is designed for $brand TVs running webOS Hub (${BrandConfig.supportedSeries}). For Google TV models, please use the Google TV app.",
                                    fr = "Cette application est conçue pour les TV $brand sous webOS Hub (${BrandConfig.supportedSeries}). Pour Google TV, utilisez l'application Google TV.",
                                    es = "Esta aplicación es para TV $brand con webOS Hub (${BrandConfig.supportedSeries}). Para modelos Google TV, usa la app Google TV.",
                                    de = "Diese App ist für $brand-TVs mit webOS Hub (${BrandConfig.supportedSeries}). Nutze für Google TV die Google TV-App.",
                                    ar = "هذا التطبيق مخصص لأجهزة تلفاز $brand بنظام webOS Hub (${BrandConfig.supportedSeries}). لطرازات Google TV، يرجى استخدام تطبيق Google TV.",
                                    zhHant = "此應用程式專為搭載 webOS Hub 的 $brand 電視（${BrandConfig.supportedSeries}）設計。Google TV 機型請使用 Google TV 應用程式。",
                                    ko = "이 앱은 webOS Hub 기반 $brand TV(${BrandConfig.supportedSeries})용입니다. Google TV 모델은 Google TV 앱을 사용하세요.",
                                    ja = "このアプリは webOS Hub 搭載の $brand テレビ（${BrandConfig.supportedSeries}）向けです。Google TV モデルでは Google TV アプリをご利用ください。"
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
                                        fr = "Ouvrir Google TV",
                                        es = "Abrir Google TV",
                                        de = "Google TV öffnen",
                                        ar = "فتح Google TV",
                                        zhHant = "開啟 Google TV",
                                        ko = "Google TV 열기",
                                        ja = "Google TV を開く"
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
                        showProBadges = state.entitlement.showProBadges,
                        onConnect = { onConnect(device) },
                        onWake = { onWake(device) },
                        onRename = {
                            if (state.entitlement.hasProAccess) {
                                renameTargetDevice = device
                            } else {
                                onOpenPaywall(false)
                            }
                        },
                        onDelete = { onRemoveSaved(device.id) }
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !state.isScanning) {
                                searchTriggeredForNewTv = true
                                onScan()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (state.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.isScanning) {
                                        stringResource(R.string.discovery_searching)
                                    } else {
                                        AppLocaleManager.tr(
                                            ru = "Поиск нового ТВ",
                                            en = "Search for a new TV",
                                            fr = "Rechercher une nouvelle TV",
                                            es = "Buscar nuevo TV",
                                            de = "Neuen TV suchen",
                                            ar = "البحث عن تلفاز جديد",
                                            zhHant = "搜尋新電視",
                                            ko = "새 TV 검색",
                                            ja = "新しいテレビを検索"
                                        )
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Найти ещё один телевизор в сети Wi-Fi",
                                        en = "Find another TV on your Wi-Fi network",
                                        fr = "Trouver une autre TV sur votre réseau Wi-Fi",
                                        es = "Encuentra otro TV en tu red Wi-Fi",
                                        de = "Einen weiteren TV im WLAN finden",
                                        ar = "اعثر على تلفاز آخر على شبكة Wi-Fi",
                                        zhHant = "在 Wi-Fi 網路上尋找另一台電視",
                                        ko = "Wi-Fi 네트워크에서 다른 TV 찾기",
                                        ja = "Wi-Fi 上で別のテレビを探す"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (searchTriggeredForNewTv && !state.isScanning && newDiscovered.isEmpty()) {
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
                                        fr = "Connexion à ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                        es = "Conectar a ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                        de = "Mit ${BrandConfig.brandName} (${BrandConfig.supportedSeries}) verbinden",
                                        ar = "الاتصال بـ ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                        zhHant = "連線至 ${BrandConfig.brandName} (${BrandConfig.supportedSeries})",
                                        ko = "${BrandConfig.brandName} (${BrandConfig.supportedSeries}) 연결",
                                        ja = "${BrandConfig.brandName} (${BrandConfig.supportedSeries}) に接続"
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
                                    fr = "Diagnostic réseau",
                                    es = "Diagnóstico de red",
                                    de = "Netzwerkdiagnose",
                                    ar = "تشخيص الشبكة",
                                    zhHant = "網路診斷",
                                    ko = "네트워크 진단",
                                    ja = "ネットワーク診断"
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
                                            fr = "Vérifier",
                                            es = "Comprobar",
                                            de = "Prüfen",
                                            ar = "فحص",
                                            zhHant = "檢查",
                                            ko = "확인",
                                            ja = "確認"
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
                                        fr = "Wi-Fi connecté (${report.localIpv4 ?: "LAN"})",
                                        es = "Wi-Fi conectado (${report.localIpv4 ?: "LAN"})",
                                        de = "WLAN verbunden (${report.localIpv4 ?: "LAN"})",
                                        ar = "Wi-Fi متصل (${report.localIpv4 ?: "LAN"})",
                                        zhHant = "Wi-Fi 已連線 (${report.localIpv4 ?: "LAN"})",
                                        ko = "Wi-Fi 연결됨 (${report.localIpv4 ?: "LAN"})",
                                        ja = "Wi-Fi 接続済み (${report.localIpv4 ?: "LAN"})"
                                    )
                                } else {
                                    AppLocaleManager.tr(
                                        ru = "Wi-Fi не подключён",
                                        en = "Wi-Fi is not connected",
                                        fr = "Wi-Fi non connecté",
                                        es = "Wi-Fi no conectado",
                                        de = "WLAN nicht verbunden",
                                        ar = "Wi-Fi غير متصل",
                                        zhHant = "Wi-Fi 未連線",
                                        ko = "Wi-Fi 연결 안 됨",
                                        ja = "Wi-Fi 未接続"
                                    )
                                }
                            )
                            DiscoveryDiagLine(
                                ok = !report.vpnActive,
                                text = if (report.vpnActive) {
                                    AppLocaleManager.tr(
                                        ru = "Активен VPN — отключите его для поиска ТВ",
                                        en = "Active VPN — turn it off to find TV",
                                        fr = "VPN actif — désactivez-le pour trouver la TV",
                                        es = "VPN activa — desactívala para encontrar el TV",
                                        de = "VPN aktiv — zum Suchen ausschalten",
                                        ar = "VPN نشط — أوقفه للعثور على التلفاز",
                                        zhHant = "VPN 運作中 — 請關閉以尋找電視",
                                        ko = "VPN 활성 — TV를 찾으려면 끄세요",
                                        ja = "VPN 有効 — テレビ検出のためオフにしてください"
                                    )
                                } else {
                                    AppLocaleManager.tr(
                                        ru = "VPN отключён",
                                        en = "VPN is off",
                                        fr = "VPN désactivé",
                                        es = "VPN desactivada",
                                        de = "VPN ist aus",
                                        ar = "VPN متوقف",
                                        zhHant = "VPN 已關閉",
                                        ko = "VPN 꺼짐",
                                        ja = "VPN オフ"
                                    )
                                }
                            )
                            if (report.targetIp != null) {
                                val reachable = report.port3001Open == true || report.port3000Open == true
                                val msUnit = AppLocaleManager.tr(
                                    ru = "мс",
                                    en = "ms",
                                    fr = "ms",
                                    es = "ms",
                                    de = "ms",
                                    ar = "مللي ثانية",
                                    zhHant = "毫秒",
                                    ko = "ms",
                                    ja = "ms"
                                )
                                val pingSuffix = report.latencyMs?.let { " ($it $msUnit)" }.orEmpty()
                                val isStandby = !reachable && report.wifiConnected && !report.vpnActive
                                DiscoveryDiagLine(
                                    ok = reachable,
                                    isNeutral = isStandby,
                                    text = if (reachable) {
                                        AppLocaleManager.tr(
                                            ru = "ТВ ${report.targetIp} доступен$pingSuffix",
                                            en = "TV ${report.targetIp} reachable$pingSuffix",
                                            fr = "TV ${report.targetIp} accessible$pingSuffix",
                                            es = "TV ${report.targetIp} accesible$pingSuffix",
                                            de = "TV ${report.targetIp} erreichbar$pingSuffix",
                                            ar = "التلفاز ${report.targetIp} متاح$pingSuffix",
                                            zhHant = "電視 ${report.targetIp} 可連線$pingSuffix",
                                            ko = "TV ${report.targetIp} 연결 가능$pingSuffix",
                                            ja = "テレビ ${report.targetIp} に到達可能$pingSuffix"
                                        )
                                    } else if (isStandby) {
                                        AppLocaleManager.tr(
                                            ru = "ТВ ${report.targetIp} в режиме ожидания (выключен)",
                                            en = "TV ${report.targetIp} is in standby (off)",
                                            fr = "TV ${report.targetIp} en veille (éteinte)",
                                            es = "TV ${report.targetIp} en espera (apagado)",
                                            de = "TV ${report.targetIp} im Standby (aus)",
                                            ar = "التلفاز ${report.targetIp} في وضع الاستعداد (مغلق)",
                                            zhHant = "電視 ${report.targetIp} 待機中（已關機）",
                                            ko = "TV ${report.targetIp} 대기 모드 (꺼짐)",
                                            ja = "テレビ ${report.targetIp} はスタンバイ中（オフ）"
                                        )
                                    } else {
                                        AppLocaleManager.tr(
                                            ru = "ТВ ${report.targetIp} не отвечает (возможно выключен)",
                                            en = "TV ${report.targetIp} not responding (may be off)",
                                            fr = "TV ${report.targetIp} ne répond pas (peut-être éteinte)",
                                            es = "TV ${report.targetIp} no responde (puede estar apagado)",
                                            de = "TV ${report.targetIp} antwortet nicht (evtl. ausgeschaltet)",
                                            ar = "التلفاز ${report.targetIp} لا يستجيب (قد يكون مغلقاً)",
                                            zhHant = "電視 ${report.targetIp} 無回應（可能已關機）",
                                            ko = "TV ${report.targetIp} 응답 없음 (꺼져 있을 수 있음)",
                                            ja = "テレビ ${report.targetIp} が応答しません（電源オフの可能性）"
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

    renameTargetDevice?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTargetDevice = null },
            title = {
                Text(
                    AppLocaleManager.tr(
                        ru = "Переименовать ТВ",
                        en = "Rename TV",
                        fr = "Renommer la TV",
                        es = "Renombrar TV",
                        de = "TV umbenennen",
                        ar = "إعادة تسمية التلفاز",
                        zhHant = "重新命名電視",
                        ko = "TV 이름 변경",
                        ja = "テレビの名前を変更"
                    )
                )
            },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.add_dialog_name_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenameSaved(target.id, trimmed)
                        }
                        renameTargetDevice = null
                    }
                ) {
                    Text(stringResource(R.string.action_done))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetDevice = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DeviceCard(
    device: TvDevice,
    isOnline: Boolean,
    isSaved: Boolean,
    showProBadges: Boolean = false,
    onConnect: () -> Unit,
    onWake: (() -> Unit)?,
    onRename: (() -> Unit)? = null,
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
                        if (onRename != null) {
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            AppLocaleManager.tr(
                                                ru = "Переименовать",
                                                en = "Rename",
                                                fr = "Renommer",
                                                es = "Renombrar",
                                                de = "Umbenennen",
                                                ar = "إعادة التسمية",
                                                zhHant = "重新命名",
                                                ko = "이름 변경",
                                                ja = "名前変更"
                                            )
                                        )
                                        if (showProBadges) ProBadge()
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    onRename()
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
                                    fr = "Saisissez une adresse IPv4 valide, ex. 192.168.1.50",
                                    es = "Ingresa una dirección IPv4 válida, ej. 192.168.1.50",
                                    de = "Gib eine gültige IPv4-Adresse ein, z. B. 192.168.1.50",
                                    ar = "أدخل عنوان IPv4 صالحاً، مثل 192.168.1.50",
                                    zhHant = "請輸入有效的 IPv4 位址，例如 192.168.1.50",
                                    ko = "올바른 IPv4 주소를 입력하세요 (예: 192.168.1.50)",
                                    ja = "有効な IPv4 アドレスを入力してください（例：192.168.1.50）"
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
                                    fr = "Format MAC : AA:BB:CC:11:22:33",
                                    es = "Formato MAC: AA:BB:CC:11:22:33",
                                    de = "MAC-Format: AA:BB:CC:11:22:33",
                                    ar = "تنسيق MAC: AA:BB:CC:11:22:33",
                                    zhHant = "MAC 格式：AA:BB:CC:11:22:33",
                                    ko = "MAC 형식: AA:BB:CC:11:22:33",
                                    ja = "MAC 形式：AA:BB:CC:11:22:33"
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
                        fr = "Allumer la TV depuis le téléphone (Wake-on-LAN)",
                        es = "Encender TV desde el teléfono (Wake-on-LAN)",
                        de = "TV vom Smartphone einschalten (Wake-on-LAN)",
                        ar = "تشغيل التلفاز من الهاتف (Wake-on-LAN)",
                        zhHant = "從手機開啟電視 (Wake-on-LAN)",
                        ko = "휴대폰으로 TV 켜기 (Wake-on-LAN)",
                        ja = "スマホからテレビを起動 (Wake-on-LAN)"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = AppLocaleManager.tr(
                    ru = "Чтобы включать выключенный телевизор из приложения, один раз включите опцию на ТВ:",
                    en = "To power on your TV while it is off, enable this setting once on the TV:",
                    fr = "Pour allumer votre TV éteinte depuis l'application, activez ce réglage une fois sur la TV :",
                    es = "Para encender el TV apagado desde la app, activa este ajuste una vez en el TV:",
                    de = "Um den ausgeschalteten TV über die App einzuschalten, aktiviere diese Option einmalig am TV:",
                    ar = "لتشغيل التلفاز وهو مغلق من التطبيق، فعّل هذا الإعداد مرة واحدة على التلفاز:",
                    zhHant = "若要從應用程式開啟已關機的電視，請在電視上啟用此設定一次：",
                    ko = "꺼져 있는 TV를 앱에서 켜려면 TV에서 이 설정을 한 번 켜세요:",
                    ja = "電源オフのテレビをアプリから起動するには、テレビでこの設定を一度有効にしてください："
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = AppLocaleManager.tr(
                    ru = "1. Настройки (⚙) → Все настройки → Общие → Внешние устройства\n2. Включение ТВ с мобильного → Включить через Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nНа некоторых моделях: Настройки → Подключение → Управление мобильным подключением.",
                    en = "1. Settings (⚙) → All Settings → General → External Devices\n2. TV On With Mobile → Turn On via Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nOn some models: Settings → Connection → Mobile Connection Management.",
                    fr = "1. Paramètres (⚙) → Tous les paramètres → Général → Appareils externes\n2. Allumage TV via mobile → Activer via Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nSur certains modèles : Paramètres → Connexion → Gestion de la connexion mobile.",
                    es = "1. Ajustes (⚙) → Todos los ajustes → General → Dispositivos externos\n2. Encender TV con móvil → Activar mediante Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nEn algunos modelos: Ajustes → Conexión → Gestión de conexión móvil.",
                    de = "1. Einstellungen (⚙) → Alle Einstellungen → Allgemein → Externe Geräte\n2. TV über Mobilgerät einschalten → Über WLAN einschalten (Wake on Wi-Fi / Mobile TV On)\nBei manchen Modellen: Einstellungen → Verbindung → Verwaltung mobiler Verbindungen.",
                    ar = "1. الإعدادات (⚙) ← جميع الإعدادات ← عام ← الأجهزة الخارجية\n2. تشغيل التلفاز عبر الهاتف ← التشغيل عبر Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nفي بعض الطرازات: الإعدادات ← الاتصال ← إدارة اتصال الهاتف.",
                    zhHant = "1. 設定 (⚙) → 所有設定 → 一般 → 外部裝置\n2. 以行動裝置開啟電視 → 透過 Wi-Fi 開啟 (Wake on Wi-Fi / Mobile TV On)\n部分機型：設定 → 連線 → 行動連線管理。",
                    ko = "1. 설정 (⚙) → 전체 설정 → 일반 → 외부 기기\n2. 모바일로 TV 켜기 → Wi-Fi로 켜기 (Wake on Wi-Fi / Mobile TV On)\n일부 모델: 설정 → 연결 → 모바일 연결 관리.",
                    ja = "1. 設定 (⚙) → すべての設定 → 一般 → 外部機器\n2. モバイルでTVを起動 → Wi-Fi経由でオン (Wake on Wi-Fi / Mobile TV On)\n一部モデル：設定 → 接続 → モバイル接続管理。"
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
                            fr = "Compris",
                            es = "Entendido",
                            de = "Verstanden",
                            ar = "حسناً",
                            zhHant = "了解",
                            ko = "확인",
                            ja = "了解"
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
    text: String,
    isNeutral: Boolean = false
) {
    val tint = when {
        ok -> Color(0xFF22C55E)
        isNeutral -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.error
    }
    val textColor = when {
        ok -> MaterialTheme.colorScheme.onSurface
        isNeutral -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.error
    }
    val icon = when {
        ok -> Icons.Default.CheckCircle
        isNeutral -> Icons.Default.PowerSettingsNew
        else -> Icons.Default.Warning
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = textColor
        )
    }
}
