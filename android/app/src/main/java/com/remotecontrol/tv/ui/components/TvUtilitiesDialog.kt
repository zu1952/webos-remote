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
    showProBadges: Boolean = false,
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
                            fr = "Utilitaires TV",
                            es = "Utilidades del TV",
                            de = "TV-Dienstprogramme",
                            ar = "أدوات التلفاز",
                            zhHant = "電視工具",
                            ko = "TV 유틸리티",
                            ja = "テレビ ツール"
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (showProBadges) ProBadge()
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
                                        fr = "Test d'écran",
                                        es = "Prueba de pantalla",
                                        de = "Bildschirmtest",
                                        ar = "فحص الشاشة",
                                        zhHant = "螢幕檢測",
                                        ko = "화면 점검",
                                        ja = "画面チェック"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Выберите нужный тест — он откроется во весь экран телевизора.",
                                    en = "Choose a test to open fullscreen on your TV.",
                                    fr = "Choisissez un test à ouvrir en plein écran sur la TV.",
                                    es = "Elige una prueba para abrirla en pantalla completa en el TV.",
                                    de = "Wähle einen Test für die Vollbildansicht auf dem TV.",
                                    ar = "اختر اختباراً لفتحه بملء الشاشة على التلفاز.",
                                    zhHant = "選擇要在電視上全螢幕開啟的測試項目。",
                                    ko = "TV 전체 화면으로 열 테스트를 선택하세요.",
                                    ja = "テレビで全画面表示するテストを選択してください。"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            ScreenTestOptionRow(
                                icon = Icons.Default.GridOn,
                                title = AppLocaleManager.tr(
                                    ru = "Таблица калибровки",
                                    en = "Calibration Chart",
                                    fr = "Mire de calibrage",
                                    es = "Carta de calibración",
                                    de = "Kalibrierungstafel",
                                    ar = "مخطط المعايرة",
                                    zhHant = "校準圖表",
                                    ko = "보정 차트",
                                    ja = "キャリブレーションチャート"
                                ),
                                subtitle = AppLocaleManager.tr(
                                    ru = "Градации чёрного, градиент, шахматка и пропорции 1:1",
                                    en = "Black levels, gradient, sharpness grid & 1:1 aspect",
                                    fr = "Niveaux de noir, dégradé, grille de netteté et format 1:1",
                                    es = "Niveles de negro, degradado, cuadrícula de nitidez y aspecto 1:1",
                                    de = "Schwarzwerte, Verlauf, Schärferaster & 1:1-Format",
                                    ar = "درجات الأسود والتدرج وشبكة الحدة ونسبة 1:1",
                                    zhHant = "黑階、漸層、銳利度格線與 1:1 比例",
                                    ko = "블랙 레벨, 그라데이션, 선명도 격자 및 1:1 비율",
                                    ja = "黒レベル・グラデーション・解像度グリッド・1:1比率"
                                ),
                                isSelected = activeScreenTestPattern == ScreenTestPattern.CONTRAST_CALIBRATION,
                                onClick = { onLaunchScreenTest(ScreenTestPattern.CONTRAST_CALIBRATION) }
                            )

                            ScreenTestOptionRow(
                                icon = Icons.Default.Palette,
                                title = AppLocaleManager.tr(
                                    ru = "Проверка битых пикселей (заливки)",
                                    en = "Dead Pixel Check (Solid Fills)",
                                    fr = "Pixels morts (aplats de couleur)",
                                    es = "Píxeles muertos (colores sólidos)",
                                    de = "Pixelfehlertest (Vollfarben)",
                                    ar = "فحص البكسلات الميتة (ألوان كاملة)",
                                    zhHant = "亮暗點檢查（純色畫面）",
                                    ko = "불량 화소 확인 (단색 화면)",
                                    ja = "ドット抜けチェック（単色表示）"
                                ),
                                subtitle = AppLocaleManager.tr(
                                    ru = "Красный, зелёный, синий, белый, чёрный и серый — переключайте прямо с телефона",
                                    en = "Red, green, blue, white, black & gray — switch directly from your phone",
                                    fr = "Rouge, vert, bleu, blanc, noir et gris — changez directement depuis le téléphone",
                                    es = "Rojo, verde, azul, blanco, negro y gris — cambia desde el teléfono",
                                    de = "Rot, Grün, Blau, Weiß, Schwarz & Grau — direkt vom Smartphone umschalten",
                                    ar = "أحمر وأخضر وأزرق وأبيض وأسود ورمادي — بدّل مباشرة من هاتفك",
                                    zhHant = "紅、綠、藍、白、黑、灰 — 直接用手機切換",
                                    ko = "빨강, 초록, 파랑, 흰색, 검정, 회색 — 휴대폰에서 바로 전환",
                                    ja = "赤・緑・青・白・黒・グレーをスマホから直接切り替え"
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
                                        fr = "Minuterie de veille (arrêt auto)",
                                        es = "Temporizador (apagado automático)",
                                        de = "Sleep-Timer (Auto-Abschaltung)",
                                        ar = "مؤقت النوم (إيقاف تشغيل تلقائي)",
                                        zhHant = "睡眠定時器（自動關機）",
                                        ko = "취침 예약 (자동 전원 끄기)",
                                        ja = "スリープタイマー（自動電源オフ）"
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
                                        fr = "Minuterie TV",
                                        es = "Temporizador TV",
                                        de = "TV-Timer",
                                        ar = "مؤقت التلفاز",
                                        zhHant = "電視定時器",
                                        ko = "TV 타이머",
                                        ja = "テレビタイマー"
                                    )
                                } else {
                                    AppLocaleManager.tr(
                                        ru = "Фоновый таймер",
                                        en = "Background timer",
                                        fr = "Minuterie arrière-plan",
                                        es = "Temporizador en segundo plano",
                                        de = "Hintergrund-Timer",
                                        ar = "مؤقت بالخلفية",
                                        zhHant = "背景定時器",
                                        ko = "백그라운드 타이머",
                                        ja = "バックグラウンドタイマー"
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
                                                        fr = "Extinction dans $formatted",
                                                        es = "Apagado en $formatted",
                                                        de = "Ausschalten in $formatted",
                                                        ar = "الإغلاق خلال $formatted",
                                                        zhHant = "$formatted 後關機",
                                                        ko = "$formatted 후 종료",
                                                        ja = "$formatted 後にオフ"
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
                                                    fr = "${minutes} min",
                                                    es = "${minutes} min",
                                                    de = "${minutes} Min.",
                                                    ar = "$minutes د",
                                                    zhHant = "${minutes} 分",
                                                    ko = "${minutes}분",
                                                    ja = "${minutes}分"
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
                                fr = "← Précédent",
                                es = "← Anterior",
                                de = "← Zurück",
                                ar = "السابق →",
                                zhHant = "← 上一個",
                                ko = "← 이전",
                                ja = "← 前へ"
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
                                fr = "Suivant →",
                                es = "Siguiente →",
                                de = "Weiter →",
                                ar = "← التالي",
                                zhHant = "下一個 →",
                                ko = "다음 →",
                                ja = "次へ →"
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
                        fr = "Sur l'écran TV : Mire de calibrage",
                        es = "En pantalla del TV: Carta de calibración",
                        de = "Auf TV-Bildschirm: Kalibrierungstafel",
                        ar = "على شاشة التلفاز: مخطط المعايرة",
                        zhHant = "電視螢幕顯示：校準圖表",
                        ko = "TV 화면: 보정 차트",
                        ja = "テレビ画面：キャリブレーションチャート"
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
                        fr = "Fermer le test sur la TV",
                        es = "Cerrar prueba en el TV",
                        de = "Test auf TV schließen",
                        ar = "إغلاق الاختبار على التلفاز",
                        zhHant = "關閉電視上的測試",
                        ko = "TV에서 테스트 닫기",
                        ja = "テレビでテストを閉じる"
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
        fr = "Rouge",
        es = "Rojo",
        de = "Rot",
        ar = "أحمر",
        zhHant = "紅色",
        ko = "빨강",
        ja = "赤"
    )
    ScreenTestPattern.DEAD_PIXELS_GREEN -> AppLocaleManager.tr(
        ru = "Зелёный",
        en = "Green",
        fr = "Vert",
        es = "Verde",
        de = "Grün",
        ar = "أخضر",
        zhHant = "綠色",
        ko = "초록",
        ja = "緑"
    )
    ScreenTestPattern.DEAD_PIXELS_BLUE -> AppLocaleManager.tr(
        ru = "Синий",
        en = "Blue",
        fr = "Bleu",
        es = "Azul",
        de = "Blau",
        ar = "أزرق",
        zhHant = "藍色",
        ko = "파랑",
        ja = "青"
    )
    ScreenTestPattern.DEAD_PIXELS_WHITE -> AppLocaleManager.tr(
        ru = "Белый",
        en = "White",
        fr = "Blanc",
        es = "Blanco",
        de = "Weiß",
        ar = "أبيض",
        zhHant = "白色",
        ko = "흰색",
        ja = "白"
    )
    ScreenTestPattern.DEAD_PIXELS_BLACK -> AppLocaleManager.tr(
        ru = "Чёрный",
        en = "Black",
        fr = "Noir",
        es = "Negro",
        de = "Schwarz",
        ar = "أسود",
        zhHant = "黑色",
        ko = "검정",
        ja = "黒"
    )
    ScreenTestPattern.UNIFORMITY_GRAY -> AppLocaleManager.tr(
        ru = "Серый (5% / 15% / 50%)",
        en = "Gray (5% / 15% / 50%)",
        fr = "Gris (5% / 15% / 50%)",
        es = "Gris (5% / 15% / 50%)",
        de = "Grau (5% / 15% / 50%)",
        ar = "رمادي (5% / 15% / 50%)",
        zhHant = "灰色 (5% / 15% / 50%)",
        ko = "회색 (5% / 15% / 50%)",
        ja = "グレー (5% / 15% / 50%)"
    )
    ScreenTestPattern.CONTRAST_CALIBRATION -> AppLocaleManager.tr(
        ru = "Таблица калибровки",
        en = "Calibration Chart",
        fr = "Mire de calibrage",
        es = "Carta de calibración",
        de = "Kalibrierungstafel",
        ar = "مخطط المعايرة",
        zhHant = "校準圖表",
        ko = "보정 차트",
        ja = "キャリブレーションチャート"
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
