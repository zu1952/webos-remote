package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.network.ScreenTestPattern
import com.remotecontrol.tv.service.SleepTimerMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvUtilitiesDialog(
    sleepTimerRemainingSec: Int?,
    sleepTimerMode: SleepTimerMode? = null,
    screenTestStatus: String?,
    activeScreenTestPattern: ScreenTestPattern? = null,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onLaunchScreenTest: (ScreenTestPattern) -> Unit,
    onSelectScreenTestPattern: (ScreenTestPattern) -> Unit = onLaunchScreenTest,
    onStepScreenTest: (Int) -> Unit = {},
    onCloseScreenTest: () -> Unit = {},
    onDismiss: () -> Unit
) {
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
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = AppLocaleManager.tr(
                            ru = "Утилиты ТВ",
                            en = "TV Utilities",
                            kk = "ТД утилиталары",
                            ky = "ТВ утилиталары",
                            uz = "TV utilitalari"
                        ),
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
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card 1: Matrix check (dead pixels, backlight bleed, DSE uniformity)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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
                                    imageVector = Icons.Default.Monitor,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Проверка экрана",
                                        en = "Screen Check",
                                        kk = "Экранды тексеру",
                                        ky = "Экранды текшерүү",
                                        uz = "Ekranni tekşiriş"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Выберите нужный тест — он откроется во весь экран телевизора.",
                                    en = "Choose a test to open fullscreen on your TV.",
                                    kk = "Қажетті тестті таңдаңыз — ол ТД экранында толық ашылады.",
                                    ky = "Керектүү тестти тандаңыз — ал ТВ экранында толук ачылат.",
                                    uz = "Kerakli testni tanlang — u TV ekranida töliq oçiladi."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            ScreenTestOptionRow(
                                icon = Icons.Default.GridOn,
                                title = AppLocaleManager.tr(
                                    ru = "Таблица калибровки",
                                    en = "Calibration Chart",
                                    kk = "Калибрлеу кестесі",
                                    ky = "Калибрлөө таблицасы",
                                    uz = "Kalibrlaş jadvali"
                                ),
                                subtitle = AppLocaleManager.tr(
                                    ru = "Градации чёрного, градиент, шахматка и пропорции 1:1",
                                    en = "Black levels, gradient, sharpness grid & 1:1 aspect",
                                    kk = "Қара деңгейлері, градиент, анықтық торы және 1:1",
                                    ky = "Кара деңгээлдери, градиент, тактык торчосу жана 1:1",
                                    uz = "Qora darajalari, gradient, aniqlik töri va 1:1"
                                ),
                                isSelected = activeScreenTestPattern == ScreenTestPattern.CONTRAST_CALIBRATION,
                                onClick = { onLaunchScreenTest(ScreenTestPattern.CONTRAST_CALIBRATION) }
                            )

                            ScreenTestOptionRow(
                                icon = Icons.Default.Palette,
                                title = AppLocaleManager.tr(
                                    ru = "Проверка битых пикселей (заливки)",
                                    en = "Dead Pixel Check (Solid Fills)",
                                    kk = "Өлі пиксельдерді тексеру (түстер)",
                                    ky = "Өлгөн пикселдерди текшерүү (түстөр)",
                                    uz = "Ölik piksellarni tekşiriş (ranglar)"
                                ),
                                subtitle = AppLocaleManager.tr(
                                    ru = "Красный, зелёный, синий, белый, чёрный и серый — переключайте прямо с телефона",
                                    en = "Red, green, blue, white, black & gray — switch directly from your phone",
                                    kk = "Қызыл, жасыл, көк, ақ, қара және сұр — тікелей телефоннан ауыстырыңыз",
                                    ky = "Кызыл, жашыл, көк, ак, кара жана боз — түз телефондон алмаштырыңыз",
                                    uz = "Qizil, yaşil, kök, oq, qora va kulrang — töğridan-töğri telefondan almaştiring"
                                ),
                                isSelected = activeScreenTestPattern != null &&
                                    activeScreenTestPattern != ScreenTestPattern.CONTRAST_CALIBRATION,
                                onClick = {
                                    val solidPattern = activeScreenTestPattern?.takeIf {
                                        it != ScreenTestPattern.CONTRAST_CALIBRATION
                                    } ?: ScreenTestPattern.DEAD_PIXELS_RED
                                    onLaunchScreenTest(solidPattern)
                                }
                            )

                            if (activeScreenTestPattern != null) {
                                ActiveScreenTestControls(
                                    activePattern = activeScreenTestPattern,
                                    onSelectPattern = onSelectScreenTestPattern,
                                    onStepPattern = onStepScreenTest,
                                    onCloseTest = onCloseScreenTest
                                )
                            }

                            if (!screenTestStatus.isNullOrBlank()) {
                                Text(
                                    text = screenTestStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Card 2: Sleep timer
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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
                                    imageVector = Icons.Default.Bedtime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Таймер сна (автовыключение ТВ)",
                                        en = "Sleep Timer (Auto Power Off)",
                                        kk = "Ұйқы таймері (ТД автоматты өшіру)",
                                        ky = "Уйку таймери (ТВны автоматтык өчүрүү)",
                                        uz = "Uyqu taymeri (TVni avtomatik öçiriş)"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (sleepTimerRemainingSec != null) {
                                val mins = sleepTimerRemainingSec / 60
                                val secs = sleepTimerRemainingSec % 60
                                val formatted = "%02d:%02d".format(mins, secs)
                                val modeBadge = if (sleepTimerMode == SleepTimerMode.TV_NATIVE) {
                                    AppLocaleManager.tr(
                                        ru = "Таймер ТВ",
                                        en = "TV timer",
                                        kk = "ТД таймері",
                                        ky = "ТВ таймери",
                                        uz = "TV taymeri"
                                    )
                                } else {
                                    AppLocaleManager.tr(
                                        ru = "Фоновый таймер",
                                        en = "Background timer",
                                        kk = "Фондық таймер",
                                        ky = "Фондук таймер",
                                        uz = "Fon taymeri"
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Timer,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = AppLocaleManager.tr(
                                                        ru = "Выключение через $formatted",
                                                        en = "Power off in $formatted",
                                                        kk = "Өшіруге қалды: $formatted",
                                                        ky = "Өчүрүүгө калды: $formatted",
                                                        uz = "Öçişga qoldi: $formatted"
                                                    ),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Text(
                                                    text = modeBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                )
                                            }
                                        }
                                        TextButton(onClick = onCancelSleepTimer) {
                                            Text(AppLocaleManager.tr("Отменить", "Cancel", "Бас тарту", "Жокко чыгаруу", "Bekor qiliş"))
                                        }
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onStartSleepTimer(minutes) },
                                        label = {
                                            Text(
                                                AppLocaleManager.tr(
                                                    ru = "$minutes мин",
                                                    en = "${minutes}m",
                                                    kk = "$minutes мин",
                                                    ky = "$minutes мүн",
                                                    uz = "$minutes daq"
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(AppLocaleManager.tr("Закрыть", "Close", "Жабу", "Жабуу", "Yopiş"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveScreenTestControls(
    activePattern: ScreenTestPattern,
    onSelectPattern: (ScreenTestPattern) -> Unit,
    onStepPattern: (Int) -> Unit,
    onCloseTest: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activePattern != ScreenTestPattern.CONTRAST_CALIBRATION) {
                val fills = ScreenTestPattern.solidFillOrder
                val currentIdx = fills.indexOf(activePattern).coerceAtLeast(0)
                Text(
                    text = "${currentIdx + 1} / ${fills.size} • ${localizedPatternName(activePattern)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    fills.forEach { pattern ->
                        val selected = pattern == activePattern
                        val swatchColor = swatchColorFor(pattern)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .then(
                                    if (selected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    } else {
                                        Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                                    }
                                )
                                .clickable { onSelectPattern(pattern) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        CircleShape
                                    )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onStepPattern(-1) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "← Назад",
                                en = "← Previous",
                                kk = "← Алдыңғы",
                                ky = "← Мурунку",
                                uz = "← Oldingi"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = { onStepPattern(1) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Далее →",
                                en = "Next →",
                                kk = "Келесі →",
                                ky = "Кийинки →",
                                uz = "Keyingi →"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text(
                    text = AppLocaleManager.tr(
                        ru = "На экране ТВ: Таблица калибровки",
                        en = "On TV screen: Calibration Chart",
                        kk = "ТД экранында: Калибрлеу кестесі",
                        ky = "ТВ экранында: Калибрлөө таблицасы",
                        uz = "TV ekranida: Kalibrlaş jadvali"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedButton(
                onClick = onCloseTest,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(18.dp)
                )
                Text(
                    text = AppLocaleManager.tr(
                        ru = "Закрыть тест на ТВ",
                        en = "Close Test on TV",
                        kk = "ТД-да тестті жабу",
                        ky = "ТВда тестти жабуу",
                        uz = "TVda testni yopiş"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun swatchColorFor(pattern: ScreenTestPattern): Color = when (pattern) {
    ScreenTestPattern.DEAD_PIXELS_RED -> Color(0xFFEF4444)
    ScreenTestPattern.DEAD_PIXELS_GREEN -> Color(0xFF22C55E)
    ScreenTestPattern.DEAD_PIXELS_BLUE -> Color(0xFF3B82F6)
    ScreenTestPattern.DEAD_PIXELS_WHITE -> Color(0xFFFFFFFF)
    ScreenTestPattern.DEAD_PIXELS_BLACK -> Color(0xFF111111)
    ScreenTestPattern.UNIFORMITY_GRAY -> Color(0xFF808080)
    ScreenTestPattern.CONTRAST_CALIBRATION -> Color(0xFF38BDF8)
}

private fun localizedPatternName(pattern: ScreenTestPattern): String = when (pattern) {
    ScreenTestPattern.DEAD_PIXELS_RED -> AppLocaleManager.tr(
        ru = "Красный",
        en = "Red",
        kk = "Қызыл",
        ky = "Кызыл",
        uz = "Qizil"
    )
    ScreenTestPattern.DEAD_PIXELS_GREEN -> AppLocaleManager.tr(
        ru = "Зелёный",
        en = "Green",
        kk = "Жасыл",
        ky = "Жашыл",
        uz = "Yaşil"
    )
    ScreenTestPattern.DEAD_PIXELS_BLUE -> AppLocaleManager.tr(
        ru = "Синий",
        en = "Blue",
        kk = "Көк",
        ky = "Көк",
        uz = "Kök"
    )
    ScreenTestPattern.DEAD_PIXELS_WHITE -> AppLocaleManager.tr(
        ru = "Белый",
        en = "White",
        kk = "Ақ",
        ky = "Ак",
        uz = "Oq"
    )
    ScreenTestPattern.DEAD_PIXELS_BLACK -> AppLocaleManager.tr(
        ru = "Чёрный",
        en = "Black",
        kk = "Қара",
        ky = "Кара",
        uz = "Qora"
    )
    ScreenTestPattern.UNIFORMITY_GRAY -> AppLocaleManager.tr(
        ru = "Серый (5% / 15% / 50%)",
        en = "Gray (5% / 15% / 50%)",
        kk = "Сұр (5% / 15% / 50%)",
        ky = "Боз (5% / 15% / 50%)",
        uz = "Kulrang (5% / 15% / 50%)"
    )
    ScreenTestPattern.CONTRAST_CALIBRATION -> AppLocaleManager.tr(
        ru = "Таблица калибровки",
        en = "Calibration Chart",
        kk = "Калибрлеу кестесі",
        ky = "Калибрлөө таблицасы",
        uz = "Kalibrlaş jadvali"
    )
}

@Composable
private fun ScreenTestOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
