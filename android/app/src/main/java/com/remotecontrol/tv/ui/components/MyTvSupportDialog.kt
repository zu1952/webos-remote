package com.remotecontrol.tv.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.brand.BrandConfig
import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.TvDevice
import com.remotecontrol.tv.core.model.TvState
import com.remotecontrol.tv.core.profile.AppProfileRegistry
import com.remotecontrol.tv.driver.webos.WebOsAudioOutputs
import com.remotecontrol.tv.network.NetworkDiagnostics
import com.remotecontrol.tv.network.NetworkDiagnosticsReport

private data class SupportIssueCategory(
    val id: String,
    val labelProvider: () -> String
)

private val supportIssueCategories = listOf(
    SupportIssueCategory("no_sound") {
        AppLocaleManager.tr("Нет звука", "No sound", "Дыбыс жоқ", "Үн жок", "Ovoz yöq")
    },
    SupportIssueCategory("no_picture") {
        AppLocaleManager.tr("Нет изображения", "No picture", "Бейне жоқ", "Сүрөт жок", "Tasvir yöq")
    },
    SupportIssueCategory("network") {
        AppLocaleManager.tr("Интернет и Wi-Fi", "Internet & Wi-Fi", "Интернет және Wi-Fi", "Интернет жана Wi-Fi", "Internet va Wi-Fi")
    },
    SupportIssueCategory("apps") {
        AppLocaleManager.tr("Приложения (YouTube и др.)", "Apps (YouTube, etc.)", "Қосымшалар (YouTube және т.б.)", "Тиркемелер (YouTube ж.б.)", "Ilovalar (YouTube va b.)")
    },
    SupportIssueCategory("remote") {
        AppLocaleManager.tr("Пульт", "Remote", "Пульт", "Пульт", "Pult")
    },
    SupportIssueCategory("warranty") {
        AppLocaleManager.tr("Гарантия", "Warranty", "Кепілдік", "Кепилдик", "Kafolat")
    }
)

@Composable
fun MyTvSupportDialog(
    device: TvDevice?,
    tvState: TvState? = null,
    isConnected: Boolean = false,
    diagnosticsReport: NetworkDiagnosticsReport?,
    currentLanguage: AppLanguage,
    initialWhatsAppPhone: String,
    savedCity: String? = null,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSaveWhatsAppPhone: (String) -> Unit,
    onSaveCity: (String) -> Unit = {},
    onOpenTvSettings: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showWolGuide by remember { mutableStateOf(false) }
    var whatsAppPhone by remember { mutableStateOf(initialWhatsAppPhone) }
    var city by remember {
        mutableStateOf(savedCity?.takeIf { it.isNotBlank() } ?: BrandConfig.defaultSupportCity)
    }
    var cityEditedByUser by remember { mutableStateOf(false) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var problemDescription by remember { mutableStateOf("") }

    LaunchedEffect(savedCity, currentLanguage) {
        if (savedCity.isNullOrBlank()) {
            val langTag = AppLocaleManager.effectiveTag(currentLanguage)
            val detected = NetworkDiagnostics.detectCity(langTag)
            if (!cityEditedByUser && !detected.isNullOrBlank()) {
                city = detected
            }
        }
    }
    val brandLabel = device?.brand?.takeIf { it.isNotBlank() }
        ?: BrandConfig.brandName.ifBlank { "Smart TV" }
    val currentLanguageLabel = when (currentLanguage) {
        AppLanguage.SYSTEM -> stringResource(R.string.language_system)
        AppLanguage.RU -> stringResource(R.string.language_russian)
        AppLanguage.KK -> stringResource(R.string.language_kazakh)
        AppLanguage.KY -> stringResource(R.string.language_kyrgyz)
        AppLanguage.UZ -> stringResource(R.string.language_uzbek)
        AppLanguage.EN -> stringResource(R.string.language_english)
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (BrandConfig.isBrandedOem) {
                            AppLocaleManager.tr(
                                ru = "Мой ${BrandConfig.brandName} • Сервис",
                                en = "My ${BrandConfig.brandName} • Service",
                                kk = "Менің ${BrandConfig.brandName} • Сервис",
                                ky = "Менин ${BrandConfig.brandName} • Сервис",
                                uz = "Mening ${BrandConfig.brandName} • Servis"
                            )
                        } else {
                            AppLocaleManager.tr(
                                ru = "Паспорт и сервис ТВ",
                                en = "TV Passport & Service",
                                kk = "ТД төлқұжаты және сервис",
                                ky = "ТВ паспорту жана сервис",
                                uz = "TV pasporti va servis"
                            )
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Паспорт телевизора",
                                        en = "TV Passport",
                                        kk = "Теледидар төлқұжаты",
                                        ky = "Сыналгы паспорту",
                                        uz = "Televizor pasporti"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (device != null) {
                                PassportRow(
                                    label = AppLocaleManager.tr("Бренд / Модель", "Brand / Model", "Бренд / Модель", "Бренд / Модель", "Brend / Model"),
                                    value = "$brandLabel ${device.modelName}".trim()
                                )
                                val serial = device.serialNumber?.takeIf { it.isNotBlank() }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    PassportRow(
                                        label = AppLocaleManager.tr("Серийный номер", "Serial Number", "Сериялық нөмір", "Сериялык номери", "Seriya raqami"),
                                        value = serial ?: AppLocaleManager.tr("Считывается при подключении", "Read after TV connects", "Қосылғанда оқылады", "Туташканда окулат", "Ulanganda öqiladi"),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (serial != null) {
                                        IconButton(
                                            onClick = { clipboard.setText(AnnotatedString(serial)) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = stringResource(R.string.cd_copy_sn),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                PassportRow(
                                    label = "IP / MAC",
                                    value = listOfNotNull(device.ip.takeIf { it.isNotBlank() }, device.macAddress)
                                        .joinToString(" • ")
                                )
                                device.receiverType?.takeIf { it.isNotBlank() }?.let { rec ->
                                    PassportRow(
                                        label = AppLocaleManager.tr("Тюнер", "Tuner", "Тюнер", "Тюнер", "Tyuner"),
                                        value = rec
                                    )
                                }
                            } else {
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Подключитесь к телевизору, чтобы автоматически считать модель и серийный номер.",
                                        en = "Connect to your TV to automatically read its model and serial number.",
                                        kk = "Модель мен сериялық нөмірді автоматты түрде оқу үшін теледидарға қосылыңыз.",
                                        ky = "Моделди жана сериялык номерди автоматтык түрдө окуу үчүн сыналгыга туташыңыз.",
                                        uz = "Model va seriya raqamini avtomatik öqiş uçun televizorga ulaning."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 2. WhatsApp Support & Warranty
                    val effectiveDiagnosticsReport = diagnosticsReport ?: if (isConnected) {
                        NetworkDiagnosticsReport(
                            wifiConnected = true,
                            vpnActive = false,
                            localIpv4 = null,
                            targetIp = device?.ip,
                            port3001Open = true,
                            port3000Open = null,
                            latencyMs = null
                        )
                    } else {
                        null
                    }
                    val diagnosticsSummary = effectiveDiagnosticsReport?.let {
                        NetworkDiagnostics.formatSummary(
                            report = it,
                            tvConnectionType = tvState?.tvConnectionType,
                            tvOnInternet = tvState?.tvOnInternet,
                            isTvConnected = isConnected
                        )
                    }
                    val tvActivitySummary = if (isConnected && tvState != null) {
                        val fgTitle = AppProfileRegistry.displayTitle(
                            appId = tvState.foregroundAppId,
                            tvTitle = tvState.apps.firstOrNull { it.id == tvState.foregroundAppId }?.title
                        )
                        val audioPart = tvState.soundOutput?.takeIf { it.isNotBlank() }?.let { out ->
                            val audioLabel = AppLocaleManager.tr("Звук", "Audio", "Дыбыс", "Үн", "Ovoz")
                            "$audioLabel: ${WebOsAudioOutputs.labelFor(out)}"
                        }
                        listOfNotNull(fgTitle.takeIf { it.isNotBlank() }, audioPart).joinToString(" | ")
                    } else {
                        null
                    }
                    val appVersionSummary = "${BrandConfig.appDisplayName} ${BrandConfig.fullVersionLabel}, Android ${Build.VERSION.RELEASE}"
                    val selectedCategoryLabel = supportIssueCategories
                        .firstOrNull { it.id == selectedCategoryId }
                        ?.labelProvider
                        ?.invoke()
                    val whatsAppUri = BrandConfig.buildSupportWhatsAppUri(
                        modelName = device?.modelName,
                        serialNumber = device?.serialNumber,
                        diagnosticsSummary = diagnosticsSummary,
                        problemDescription = problemDescription,
                        city = city,
                        macAddress = device?.macAddress,
                        tvActivitySummary = tvActivitySummary,
                        appVersionSummary = appVersionSummary,
                        issueCategory = selectedCategoryLabel,
                        phone = whatsAppPhone
                    )
                    val canSendWhatsApp = whatsAppPhone.count { it.isDigit() } >= 7 && whatsAppUri != null
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = whatsAppPhone,
                            onValueChange = { value -> whatsAppPhone = value },
                            label = {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Номер WhatsApp сервиса",
                                        en = "Service WhatsApp number",
                                        kk = "Сервис WhatsApp нөмірі",
                                        ky = "Сервис WhatsApp номери",
                                        uz = "Servis WhatsApp raqami"
                                    )
                                )
                            },
                            placeholder = { Text("+XX XXX XXX XX XX") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { value ->
                                city = value
                                cityEditedByUser = true
                            },
                            label = {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Город",
                                        en = "City",
                                        kk = "Қала",
                                        ky = "Шаар",
                                        uz = "Şahar"
                                    )
                                )
                            },
                            placeholder = {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Например: Алматы",
                                        en = "e.g. Almaty",
                                        kk = "Мысалы: Алматы",
                                        ky = "Мисалы: Бишкек",
                                        uz = "Masalan: Toşkent"
                                    )
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Тема обращения (необязательно)",
                                    en = "Issue topic (optional)",
                                    kk = "Мәселе тақырыбы (міндетті емес)",
                                    ky = "Көйгөйдүн темасы (милдеттүү эмес)",
                                    uz = "Muammo mavzusi (ixtiyoriy)"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                supportIssueCategories.forEach { cat ->
                                    val selected = (selectedCategoryId == cat.id)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedCategoryId = if (selected) null else cat.id
                                        },
                                        label = { Text(cat.labelProvider()) }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = problemDescription,
                            onValueChange = { problemDescription = it },
                            label = {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Описание проблемы",
                                        en = "Problem description",
                                        kk = "Мәселе сипаттамасы",
                                        ky = "Көйгөйдүн сүрөттөмөсү",
                                        uz = "Muammo tavsifi"
                                    )
                                )
                            },
                            placeholder = {
                                Text(
                                    AppLocaleManager.tr(
                                        ru = "Опишите, что случилось (необязательно)",
                                        en = "Describe the issue (optional)",
                                        kk = "Не болғанын жазыңыз (міндетті емес)",
                                        ky = "Эмне болгонун жазыңыз (милдеттүү эмес)",
                                        uz = "Nima bölganini yozing (ixtiyoriy)"
                                    )
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveWhatsAppPhone(whatsAppPhone)
                                onSaveCity(city)
                                whatsAppUri?.let(openUrl)
                            },
                            enabled = canSendWhatsApp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Отправить в WhatsApp",
                                    en = "Send via WhatsApp",
                                    kk = "WhatsApp-қа жіберу",
                                    ky = "WhatsApp-ка жөнөтүү",
                                    uz = "WhatsApp'ga yuboriş"
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (BrandConfig.warrantyUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = { openUrl(BrandConfig.warrantyUrl) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Гарантия и сайт",
                                        en = "Warranty & Website",
                                        kk = "Кепілдік және сайт",
                                        ky = "Кепилдик жана сайт",
                                        uz = "Kafolat va sayt"
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showWolGuide = !showWolGuide },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Как включить ТВ с телефона (WoL)",
                                en = "How to turn on TV from phone (WoL)",
                                kk = "ТД-ны телефоннан қосу (WoL)",
                                ky = "ТВны телефондон күйгүзүү (WoL)",
                                uz = "TVni telefondan yoqiş (WoL)"
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showWolGuide) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Настройки (⚙) → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi (Wake on Wi-Fi / Mobile TV On).\nНа некоторых моделях: Настройки → Подключение → Управление мобильным подключением.",
                                        en = "Settings (⚙) → All Settings → General → External Devices → TV On With Mobile → Turn On via Wi-Fi (Wake on Wi-Fi / Mobile TV On).\nOn some models: Settings → Connection → Mobile Connection Management.",
                                        kk = "Баптаулар (⚙) → Барлық баптаулар → Жалпы → Сыртқы құрылғылар → Мобильді құрылғыдан қосу → Wi-Fi арқылы қосу.\nКейбір үлгілерде: Баптаулар → Қосылу → Мобильді қосылымды басқару.",
                                        ky = "Жөндөөлөр (⚙) → Бардык жөндөөлөр → Жалпы → Тышкы түзмөктөр → Мобилдик түзмөктөн күйгүзүү → Wi-Fi аркылуу күйгүзүү.\nКээ бир моделдерде: Жөндөөлөр → Туташуу → Мобилдик туташууну башкаруу.",
                                        uz = "Sozlamalar (⚙) → Barça sozlamalar → Umumiy → Taşqi qurilmalar → Mobil qurilmadan yoqiş → Wi-Fi orqali yoqiş.\nAyrim modellarda: Sozlamalar → Ulaniş → Mobil ulanişni boşqariş."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isConnected) {
                                    OutlinedButton(
                                        onClick = {
                                            onOpenTvSettings()
                                            onDismiss()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            AppLocaleManager.tr(
                                                ru = "Открыть настройки ТВ",
                                                en = "Open TV Settings",
                                                kk = "ТД баптауларын ашу",
                                                ky = "ТВ жөндөөлөрүн ачуу",
                                                uz = "TV sozlamalarini oçiş"
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showLanguageDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.language_title)}: $currentLanguageLabel",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // 3. About & Privacy
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${BrandConfig.appDisplayName} v${BrandConfig.fullVersionLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { showPrivacyDialog = true }) {
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Конфиденциальность",
                                    en = "Privacy Policy",
                                    kk = "Құпиялылық",
                                    ky = "Купуялуулук",
                                    uz = "Maxfiylik"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = AppLocaleManager.tr("Закрыть", "Close", "Жабу", "Жабуу", "Yopiş"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguage = currentLanguage,
            onSelect = onSelectLanguage,
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@Composable
private fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = AppLocaleManager.tr(
                            ru = "Политика конфиденциальности",
                            en = "Privacy Policy",
                            kk = "Құпиялылық саясаты",
                            ky = "Купуялуулук саясаты",
                            uz = "Maxfiylik siyosati"
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrivacySection(
                        title = AppLocaleManager.tr(
                            ru = "1. Работа только в локальной сети",
                            en = "1. Local Wi-Fi operation only",
                            kk = "1. Тек жергілікті желіде жұмыс",
                            ky = "1. Жергиликтүү тармакта гана иштөө",
                            uz = "1. Faqat mahalliy tarmoqda işlaş"
                        ),
                        body = AppLocaleManager.tr(
                            ru = "${BrandConfig.appDisplayName} управляет телевизором напрямую по вашей домашней сети Wi-Fi. У приложения нет своих серверов, и оно не собирает персональные данные.",
                            en = "${BrandConfig.appDisplayName} controls your TV directly over your home Wi-Fi network. The app has no developer backend servers and does not collect personal data.",
                            kk = "${BrandConfig.appDisplayName} теледидарды үйіңіздегі Wi-Fi желісі арқылы тікелей басқарады. Қосымшаның өз серверлері жоқ және жеке деректерді жинамайды.",
                            ky = "${BrandConfig.appDisplayName} сыналгыны үйүңүздөгү Wi-Fi тармагы аркылуу түз башкарат. Колдонмонун өз серверлери жок жана жеке маалыматтарды чогултпайт.",
                            uz = "${BrandConfig.appDisplayName} televizorni uy Wi-Fi tarmoği orqali töğridan-töğri boşqaradi. Ilovaning öz serverlari yöq va şaxsiy maʼlumotlarni yiğmaydi."
                        )
                    )
                    PrivacySection(
                        title = AppLocaleManager.tr(
                            ru = "2. Хранение данных на устройстве",
                            en = "2. On-device storage only",
                            kk = "2. Құрылғыда сақталатын деректер",
                            ky = "2. Түзмөктө сакталган маалыматтар",
                            uz = "2. Qurilmada saqlanadigan maʼlumotlar"
                        ),
                        body = AppLocaleManager.tr(
                            ru = "На телефоне сохраняются только технические настройки: IP/MAC-адрес телевизора, ключ сопряжения, локальный отпечаток сертификата (TLS), выбранный язык и указанный вами номер WhatsApp сервиса. При удалении приложения все эти данные удаляются.",
                            en = "Only technical settings are stored on your phone: TV IP/MAC address, pairing key, local TLS certificate fingerprint, selected language, and your optional service WhatsApp number. Uninstalling the app deletes all stored data.",
                            kk = "Телефонда тек техникалық баптаулар сақталады: ТД IP/MAC мекенжайы, жұптау кілті, жергілікті TLS сертификат ізі, таңдалған тіл және сервис WhatsApp нөмірі. Қосымшаны өшіргенде барлығы жойылады.",
                            ky = "Телефондо техникалык жөндөөлөр гана сакталат: ТВ IP/MAC дареги, жупташтыруу ачкычы, жергиликтүү TLS сертификат изи, тандалган тил жана сервис WhatsApp номери. Колдонмону өчүргөндө баары өчүрүлөт.",
                            uz = "Telefonda faqat texnik sozlamalar saqlanadi: TV IP/MAC manzili, ulaniş kaliti, mahalliy TLS sertifikat izi, tanlangan til va servis WhatsApp raqami. Ilova öçirilganda barça maʼlumotlar öçib ketadi."
                        )
                    )
                    PrivacySection(
                        title = AppLocaleManager.tr(
                            ru = "3. Разрешения и внешние действия",
                            en = "3. Permissions & user-initiated actions",
                            kk = "3. Рұқсаттар мен сыртқы әрекеттер",
                            ky = "3. Уруксаттар жана тышкы аракеттер",
                            uz = "3. Ruxsatlar va taşqi harakatlar"
                        ),
                        body = AppLocaleManager.tr(
                            ru = "Микрофон используется только при нажатии кнопки голосового поиска через системное распознавание речи. Поиск и очередь YouTube обращаются к сервисам YouTube только при открытии этих функций. Сообщение в WhatsApp формируется и отправляется только по вашему нажатию на указанный вами номер.",
                            en = "The microphone is used only when you tap voice search via Android speech recognition. YouTube search/queue connects to YouTube only when using those controls. WhatsApp messages are opened only when you tap send to the phone number you entered.",
                            kk = "Микрофон тек дауыспен іздеуді басқанда жүйелік тану арқылы қолданылады. YouTube іздеуі мен кезегі тек сол бөлім ашылғанда қосылады. WhatsApp хабарламасы тек сіз батырманы басқанда енгізілген нөмірге жіберіледі.",
                            ky = "Микрофон үн издөөнү басканда гана системалык таануу аркылуу колдонулат. YouTube издөөсү жана кезеги ошол функция ачылганда гана иштейт. WhatsApp билдирүүсү сиз басканда гана көрсөтүлгөн номерге жөнөтүлөт.",
                            uz = "Mikrofon faqat ovozli qidiruv tugmasi bosilganda tizim nutq tanişi orqali işlatiladi. YouTube qidiruvi va navbati faqat şu bölim oçilganda ulanadi. WhatsApp xabari faqat siz bosganingizda kiritilgan raqamga yuboriladi."
                        )
                    )
                    PrivacySection(
                        title = AppLocaleManager.tr(
                            ru = "4. Без рекламы и трекеров",
                            en = "4. No ads or tracking",
                            kk = "4. Жарнамасыз және трекерлерсіз",
                            ky = "4. Жарнамасыз жана трекерсиз",
                            uz = "4. Reklamasiz va trekerlarsiz"
                        ),
                        body = AppLocaleManager.tr(
                            ru = "В приложении отсутствуют рекламные модули, скрытая телеметрия и сторонние аналитические SDK.",
                            en = "The app contains no ad networks, background telemetry, or third-party analytics SDKs.",
                            kk = "Қосымшада жарнама модульдері, жасырын телеметрия және бөгде аналитикалық SDK жоқ.",
                            ky = "Колдонмодо жарнама модулдары, жашыруун телеметрия жана тышкы аналитикалык SDK жок.",
                            uz = "Ilovada reklama modullari, yaşirin telemetriya va uçinçi tomon analitika SDK'lari mavjud emas."
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = AppLocaleManager.tr("Закрыть", "Close", "Жабу", "Жабуу", "Yopiş"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacySection(
    title: String,
    body: String
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PassportRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
