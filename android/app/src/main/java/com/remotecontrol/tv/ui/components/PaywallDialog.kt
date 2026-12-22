package com.remotecontrol.tv.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.monetization.BillingPlan
import com.remotecontrol.tv.core.monetization.EntitlementState
import com.remotecontrol.tv.core.monetization.MonetizationConfig
import java.text.DateFormat
import java.util.Date

@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFFF59E0B).copy(alpha = 0.2f)
    ) {
        Text(
            text = "PRO",
            color = Color(0xFFFBBF24),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun TrialTopBanner(
    daysRemaining: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = Color(0xFF0EA5E9).copy(alpha = 0.16f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = AppLocaleManager.tr(
                    ru = "Pro Trial: осталось $daysRemaining дн.",
                    en = "Pro Trial: $daysRemaining days left",
                    fr = "Essai Pro : $daysRemaining j restants",
                    es = "Prueba Pro: quedan $daysRemaining días",
                    de = "Pro-Test: noch $daysRemaining Tage",
                    ar = "تجربة Pro: متبقي $daysRemaining أيام",
                    zhHant = "Pro 試用：剩餘 $daysRemaining 天",
                    ko = "Pro 체험: ${daysRemaining}일 남음",
                    ja = "Pro トライアル：残り $daysRemaining 日"
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun PaywallDialog(
    entitlement: EntitlementState,
    initialShowAllPlans: Boolean = false,
    onStartTrialMonthly: () -> Unit,
    onSelectPlan: (BillingPlan) -> Unit,
    onContinueFree: () -> Unit,
    onRestorePurchases: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showAllPlans by remember(initialShowAllPlans) { mutableStateOf(initialShowAllPlans) }
    var selectedPlan by remember { mutableStateOf(BillingPlan.YEARLY) }

    val monthlyPrice = entitlement.formattedPrice(BillingPlan.MONTHLY)
    val yearlyPrice = entitlement.formattedPrice(BillingPlan.YEARLY)
    val lifetimePrice = entitlement.formattedPrice(BillingPlan.LIFETIME)
    val trialEndDateLabel = remember {
        val date = Date(System.currentTimeMillis() + MonetizationConfig.TRIAL_DURATION_DAYS * MonetizationConfig.MS_PER_DAY)
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(date)
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val benefits = listOf(
        AppLocaleManager.tr(
            ru = "Управление несколькими телевизорами и переименование",
            en = "Multi-TV management & custom names",
            fr = "Gestion multi-TV et noms personnalisés",
            es = "Gestión multi-TV y nombres personalizados",
            de = "Multi-TV-Steuerung & eigene Namen",
            ar = "إدارة عدة تلفازات وتسميتها",
            zhHant = "多台電視管理與自訂名稱",
            ko = "여러 TV 관리 및 이름 지정",
            ja = "複数テレビの管理と名前変更"
        ),
        AppLocaleManager.tr(
            ru = "Не гасить экран + фоновое удержание соединения",
            en = "Keep screen awake + background keep-alive",
            fr = "Écran toujours allumé + maintien en arrière-plan",
            es = "Mantener pantalla encendida + conexión en segundo plano",
            de = "Bildschirm wach halten + Hintergrundverbindung",
            ar = "إبقاء الشاشة مضاءة + استمرار الاتصال بالخلفية",
            zhHant = "保持螢幕常亮 + 背景維持連線",
            ko = "화면 꺼짐 방지 + 백그라운드 연결 유지",
            ja = "画面常時点灯 + バックグラウンド接続維持"
        ),
        AppLocaleManager.tr(
            ru = "Виджет быстрого запуска и обложка видео на экране блокировки",
            en = "Lock Screen widget & now-playing cover art",
            fr = "Widget et pochette vidéo sur l'écran verrouillé",
            es = "Widget y portada en pantalla de bloqueo",
            de = "Sperrbildschirm-Widget & Videocover",
            ar = "ودجت شاشة القفل وصورة الفيديو قيد التشغيل",
            zhHant = "鎖定畫面小工具與影片封面",
            ko = "잠금 화면 위젯 및 재생 중인 영상 표지",
            ja = "ロック画面ウィジェットと再生中サムネイル"
        ),
        AppLocaleManager.tr(
            ru = "Тесты экрана (калибровка, битые пиксели) и таймер сна",
            en = "Screen tests (calibration, dead pixels) & sleep timer",
            fr = "Tests d'écran (calibrage, pixels morts) et minuterie",
            es = "Pruebas de pantalla (calibración, píxeles) y temporizador",
            de = "Bildschirmtests (Kalibrierung, Pixelfehler) & Sleep-Timer",
            ar = "اختبارات الشاشة (المعايرة والبكسلات) ومؤقت النوم",
            zhHant = "螢幕測試（校準、亮暗點）與睡眠定時器",
            ko = "화면 테스트(보정, 불량 화소) 및 취침 예약",
            ja = "画面テスト（キャリブレーション・ドット抜け）とタイマー"
        ),
        AppLocaleManager.tr(
            ru = "Настраиваемые кнопки переключения аудиовыхода",
            en = "Customizable quick audio output buttons",
            fr = "Boutons de sortie audio personnalisables",
            es = "Botones rápidos de salida de audio configurables",
            de = "Anpassbare Audio-Ausgangs-Schnellwahl",
            ar = "أزرار مخصصة لتبديل مخرج الصوت",
            zhHant = "可自訂音訊輸出快速切換鍵",
            ko = "사용자 지정 오디오 출력 전환 버튼",
            ja = "カスタマイズ可能な音声出力切替ボタン"
        ),
        AppLocaleManager.tr(
            ru = "Паспорт устройства для сервиса (модель, S/N) и без рекламы",
            en = "Auto TV passport for support & ad-free experience",
            fr = "Fiche TV automatique pour le support et sans pub",
            es = "Ficha automática del TV para soporte y sin anuncios",
            de = "Automatische TV-Infos für Support & werbefrei",
            ar = "بطاقة التلفاز التلقائية للدعم وبدون إعلانات",
            zhHant = "自動讀取電視資訊並完全無廣告",
            ko = "지원용 TV 정보 자동 읽기 및 광고 제거",
            ja = "サポート用テレビ情報自動取得＆広告非表示"
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0B1120), Color(0xFF111827))
                    )
                ),
            color = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (!showAllPlans) {
                                    AppLocaleManager.tr(
                                        ru = "webOS Remote PRO • 7 дней бесплатно",
                                        en = "webOS Remote PRO • 7-Day Free Trial",
                                        fr = "webOS Remote PRO • 7 jours gratuits",
                                        es = "webOS Remote PRO • 7 días gratis",
                                        de = "webOS Remote PRO • 7 Tage gratis",
                                        ar = "webOS Remote PRO • 7 أيام مجاناً",
                                        zhHant = "webOS Remote PRO • 7 天免費試用",
                                        ko = "webOS Remote PRO • 7일 무료 체험",
                                        ja = "webOS Remote PRO • 7日間無料"
                                    )
                                } else {
                                    "webOS Remote PRO"
                                },
                                color = Color(0xFFFBBF24),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Возможности webOS Remote PRO",
                                en = "webOS Remote PRO Features",
                                fr = "Fonctionnalités webOS Remote PRO",
                                es = "Funciones de webOS Remote PRO",
                                de = "webOS Remote PRO Funktionen",
                                ar = "ميزات webOS Remote PRO",
                                zhHant = "webOS Remote PRO 功能",
                                ko = "webOS Remote PRO 기능",
                                ja = "webOS Remote PRO の機能"
                            ),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = Color.White
                        )
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            benefits.forEach { text ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                            }
                        }
                    }

                    if (!showAllPlans) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0EA5E9).copy(alpha = 0.14f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "С сегодняшнего дня: 0 • Через 7 дней ($trialEndDateLabel): автопродление за $monthlyPrice/мес",
                                    en = "Today: 0 • In 7 days ($trialEndDateLabel): auto-renews at $monthlyPrice/mo",
                                    fr = "Aujourd'hui : 0 • Dans 7 jours ($trialEndDateLabel) : renouvellement à $monthlyPrice/mois",
                                    es = "Hoy: 0 • En 7 días ($trialEndDateLabel): se renueva a $monthlyPrice/mes",
                                    de = "Heute: 0 • In 7 Tagen ($trialEndDateLabel): verlängert sich für $monthlyPrice/Monat",
                                    ar = "اليوم: 0 • بعد 7 أيام ($trialEndDateLabel): يتجدد تلقائياً بـ $monthlyPrice/شهرياً",
                                    zhHant = "今天：0 • 7 天後（$trialEndDateLabel）：以 $monthlyPrice/月自動續訂",
                                    ko = "오늘: 0 • 7일 후($trialEndDateLabel): 월 ${monthlyPrice}로 자동 갱신",
                                    ja = "本日：0 • 7日後（$trialEndDateLabel）：$monthlyPrice/月で自動更新"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFE0F2FE),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }

                        Button(
                            onClick = onStartTrialMonthly,
                            enabled = !entitlement.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (entitlement.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Попробовать 7 дней бесплатно",
                                        en = "Try 7 Days Free",
                                        fr = "Essayer 7 jours gratuitement",
                                        es = "Probar 7 días gratis",
                                        de = "7 Tage kostenlos testen",
                                        ar = "جرّب 7 أيام مجاناً",
                                        zhHant = "免費試用 7 天",
                                        ko = "7일 무료 체험하기",
                                        ja = "7日間無料で試す"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }

                        TextButton(
                            onClick = { showAllPlans = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = AppLocaleManager.tr(
                                    ru = "Выбрать другой тариф (год или навсегда)",
                                    en = "Choose another plan (yearly or lifetime)",
                                    fr = "Choisir un autre forfait (annuel ou à vie)",
                                    es = "Elegir otro plan (anual o de por vida)",
                                    de = "Anderen Tarif wählen (jährlich oder dauerhaft)",
                                    ar = "اختر خطة أخرى (سنوي أو مدى الحياة)",
                                    zhHant = "選擇其他方案（年費或終身版）",
                                    ko = "다른 요금제 선택 (연간 또는 평생)",
                                    ja = "別のプランを選択（年額・買い切り）"
                                )
                            )
                        }
                    } else {
                        PlanOptionCard(
                            title = AppLocaleManager.tr(
                                ru = "Помесячный",
                                en = "Monthly",
                                fr = "Mensuel",
                                es = "Mensual",
                                de = "Monatlich",
                                ar = "شهري",
                                zhHant = "月費方案",
                                ko = "월간",
                                ja = "月額プラン"
                            ),
                            subtitle = AppLocaleManager.tr(
                                ru = "7 дней бесплатно, затем $monthlyPrice/мес",
                                en = "7-day free trial, then $monthlyPrice/mo",
                                fr = "7 jours gratuits, puis $monthlyPrice/mois",
                                es = "7 días gratis, luego $monthlyPrice/mes",
                                de = "7 Tage gratis, dann $monthlyPrice/Monat",
                                ar = "7 أيام مجاناً، ثم $monthlyPrice/شهرياً",
                                zhHant = "免費試用 7 天，之後 $monthlyPrice/月",
                                ko = "7일 무료 후 월 $monthlyPrice",
                                ja = "7日間無料、その後 $monthlyPrice/月"
                            ),
                            price = "$monthlyPrice",
                            badge = null,
                            selected = selectedPlan == BillingPlan.MONTHLY,
                            onClick = { selectedPlan = BillingPlan.MONTHLY }
                        )
                        PlanOptionCard(
                            title = AppLocaleManager.tr(
                                ru = "Годовой",
                                en = "Yearly",
                                fr = "Annuel",
                                es = "Anual",
                                de = "Jährlich",
                                ar = "سنوي",
                                zhHant = "年費方案",
                                ko = "연간",
                                ja = "年額プラン"
                            ),
                            subtitle = AppLocaleManager.tr(
                                ru = "Выгода ~58% • Лучший выбор",
                                en = "Save ~58% • Best value",
                                fr = "Économisez ~58% • Meilleure offre",
                                es = "Ahorra ~58% • Mejor valor",
                                de = "~58% sparen • Beste Wahl",
                                ar = "وفر ~58% • أفضل قيمة",
                                zhHant = "省下約 58% • 最划算",
                                ko = "약 58% 절약 • 추천",
                                ja = "約 58% お得 • おすすめ"
                            ),
                            price = yearlyPrice,
                            badge = "-58%",
                            selected = selectedPlan == BillingPlan.YEARLY,
                            onClick = { selectedPlan = BillingPlan.YEARLY }
                        )
                        PlanOptionCard(
                            title = AppLocaleManager.tr(
                                ru = "Навсегда (Lifetime)",
                                en = "Lifetime",
                                fr = "À vie (Lifetime)",
                                es = "De por vida (Lifetime)",
                                de = "Einmalig (Lifetime)",
                                ar = "مدى الحياة (Lifetime)",
                                zhHant = "終身版（一次買斷）",
                                ko = "평생 이용권 (Lifetime)",
                                ja = "買い切り (Lifetime)"
                            ),
                            subtitle = AppLocaleManager.tr(
                                ru = "Один платёж — без подписок",
                                en = "One-time purchase — no subscription",
                                fr = "Paiement unique — sans abonnement",
                                es = "Un solo pago — sin suscripción",
                                de = "Einmalzahlung — kein Abo",
                                ar = "دفعة واحدة — بدون اشتراك",
                                zhHant = "單次付款 — 無需訂閱",
                                ko = "한 번 결제로 영구 사용",
                                ja = "一度の支払いで永久利用"
                            ),
                            price = lifetimePrice,
                            badge = null,
                            selected = selectedPlan == BillingPlan.LIFETIME,
                            onClick = { selectedPlan = BillingPlan.LIFETIME }
                        )

                        Button(
                            onClick = { onSelectPlan(selectedPlan) },
                            enabled = !entitlement.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (entitlement.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = AppLocaleManager.tr(
                                        ru = "Оплатить",
                                        en = "Pay",
                                        fr = "Payer",
                                        es = "Pagar",
                                        de = "Bezahlen",
                                        ar = "ادفع",
                                        zhHant = "立即付款",
                                        ko = "결제하기",
                                        ja = "支払う"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onContinueFree,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Продолжить с рекламой (Free)",
                                en = "Continue with ads (Free)",
                                fr = "Continuer avec publicités (Free)",
                                es = "Continuar con anuncios (Free)",
                                de = "Mit Werbung fortfahren (Free)",
                                ar = "المتابعة مع الإعلانات (مجاني)",
                                zhHant = "使用含廣告免費版 (Free)",
                                ko = "광고와 함께 계속 (무료)",
                                ja = "広告ありで続行 (無料)"
                            )
                        )
                    }

                    entitlement.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Восстановить",
                                en = "Restore",
                                fr = "Restaurer",
                                es = "Restaurar",
                                de = "Wiederherstellen",
                                ar = "استعادة",
                                zhHant = "恢復購買",
                                ko = "복원",
                                ja = "復元"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = Color(0xFF60A5FA),
                            modifier = Modifier.clickable(onClick = onRestorePurchases)
                        )
                        Text("•", color = Color(0xFF64748B), fontSize = 11.sp)
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Условия",
                                en = "Terms",
                                fr = "Conditions",
                                es = "Términos",
                                de = "Bedingungen",
                                ar = "الشروط",
                                zhHant = "條款",
                                ko = "약관",
                                ja = "利用規約"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = Color(0xFF60A5FA),
                            modifier = Modifier.clickable { openUrl(MonetizationConfig.TERMS_URL) }
                        )
                        Text("•", color = Color(0xFF64748B), fontSize = 11.sp)
                        Text(
                            text = AppLocaleManager.tr(
                                ru = "Конфиденциальность",
                                en = "Privacy",
                                fr = "Confidentialité",
                                es = "Privacidad",
                                de = "Datenschutz",
                                ar = "الخصوصية",
                                zhHant = "隱私權",
                                ko = "개인정보",
                                ja = "プライバシー"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = Color(0xFF60A5FA),
                            modifier = Modifier.clickable { openUrl(MonetizationConfig.PRIVACY_URL) }
                        )
                    }
                    Text(
                        text = AppLocaleManager.tr(
                            ru = "Бесплатный период длится 7 дней. Далее подписка автоматически продлевается по цене $monthlyPrice/мес, если не отменить её не позднее чем за 24 часа до окончания текущего периода в настройках аккаунта.",
                            en = "Free trial lasts 7 days. Subscription auto-renews at $monthlyPrice/mo unless canceled at least 24 hours before the end of the current period in your account settings.",
                            fr = "L'essai gratuit dure 7 jours. L'abonnement se renouvelle à $monthlyPrice/mois sauf annulation 24 h avant la fin dans les paramètres du compte.",
                            es = "La prueba dura 7 días. La suscripción se renueva a $monthlyPrice/mes salvo cancelación al menos 24 horas antes en los ajustes de tu cuenta.",
                            de = "Die Testphase dauert 7 Tage. Das Abo verlängert sich für $monthlyPrice/Monat, sofern nicht 24 Stunden vor Ablauf in den Kontoeinstellungen gekündigt wird.",
                            ar = "تستمر الفترة التجريبية 7 أيام. يتجدد الاشتراك تلقائياً بـ $monthlyPrice/شهرياً ما لم يُلغَ قبل 24 ساعة من نهاية الفترة في إعدادات الحساب.",
                            zhHant = "免費試用期為 7 天。除非在目前週期結束前至少 24 小時於帳戶設定中取消，否則將以 $monthlyPrice/月自動續訂。",
                            ko = "무료 체험은 7일입니다. 기간 종료 최소 24시간 전에 계정 설정에서 해지하지 않으면 월 ${monthlyPrice}로 자동 갱신됩니다.",
                            ja = "無料期間は7日間です。期間終了の24時間前までにアカウント設定で解約しない限り、$monthlyPrice/月で自動更新されます。"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanOptionCard(
    title: String,
    subtitle: String,
    price: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) Color(0xFF38BDF8) else Color(0xFF334155)
    val bgColor = if (selected) Color(0xFF0EA5E9).copy(alpha = 0.14f) else Color(0xFF1E293B)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (badge != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.25f)
                    ) {
                        Text(
                            text = badge,
                            color = Color(0xFF34D399),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF94A3B8)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = price,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
fun LifetimeCancelReminderDialog(
    onOpenSubscriptions: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                AppLocaleManager.tr(
                    ru = "Версия Pro активирована навсегда!",
                    en = "Pro Activated Forever!",
                    fr = "Pro activé à vie !",
                    es = "¡Pro activado para siempre!",
                    de = "Pro dauerhaft aktiviert!",
                    ar = "تم تفعيل Pro مدى الحياة!",
                    zhHant = "Pro 已永久啟用！",
                    ko = "Pro 평생 이용권 활성화!",
                    ja = "Pro が永久有効になりました！"
                )
            )
        },
        text = {
            Text(
                AppLocaleManager.tr(
                    ru = "Не забудьте отменить вашу текущую подписку или пробный период, чтобы избежать повторных списаний.",
                    en = "Don't forget to cancel your current subscription or trial to avoid duplicate charges.",
                    fr = "N'oubliez pas d'annuler votre abonnement ou essai en cours pour éviter toute double facturation.",
                    es = "No olvides cancelar tu suscripción o prueba actual para evitar cargos duplicados.",
                    de = "Vergiss nicht, dein aktuelles Abo oder die Testphase zu kündigen, um doppelte Abbuchungen zu vermeiden.",
                    ar = "لا تنسَ إلغاء اشتراكك الحالي أو الفترة التجريبية لتجنب الرسوم المتكررة.",
                    zhHant = "請記得取消您目前的訂閱或試用，以避免重複扣款。",
                    ko = "중복 결제를 방지하려면 현재 구독 또는 체험을 해지하는 것을 잊지 마세요.",
                    ja = "二重課金を防ぐため、現在のサブスクリプションまたはトライアルを解約することをお忘れなく。"
                )
            )
        },
        confirmButton = {
            Button(onClick = {
                onOpenSubscriptions()
                onDismiss()
            }) {
                Text(
                    AppLocaleManager.tr(
                        ru = "Перейти к отмене",
                        en = "Go to Cancel",
                        fr = "Aller annuler",
                        es = "Ir a cancelar",
                        de = "Zur Kündigung",
                        ar = "الانتقال للإلغاء",
                        zhHant = "前往取消",
                        ko = "해지하러 가기",
                        ja = "解約へ進む"
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    AppLocaleManager.tr(
                        ru = "Позже",
                        en = "Later",
                        fr = "Plus tard",
                        es = "Más tarde",
                        de = "Später",
                        ar = "لاحقاً",
                        zhHant = "稍後",
                        ko = "나중에",
                        ja = "あとで"
                    )
                )
            }
        }
    )
}
