import SwiftUI

struct ProBadge: View {
    var body: some View {
        Text("PRO")
            .font(.system(size: 10, weight: .bold))
            .foregroundColor(Color(red: 0.98, green: 0.75, blue: 0.14))
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(
                RoundedRectangle(cornerRadius: 6, style: .continuous)
                    .fill(Color(red: 0.96, green: 0.62, blue: 0.04).opacity(0.2))
            )
    }
}

struct TrialTopBanner: View {
    let daysRemaining: Int
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 6) {
                Image(systemName: "star.fill")
                    .font(.caption)
                    .foregroundColor(Color(red: 0.98, green: 0.75, blue: 0.14))
                Text(
                    AppLocaleManager.tr(
                        ru: "Pro Trial: осталось \(daysRemaining) дн.",
                        en: "Pro Trial: \(daysRemaining) days left",
                        fr: "Essai Pro : \(daysRemaining) j restants",
                        es: "Prueba Pro: quedan \(daysRemaining) días",
                        de: "Pro-Test: noch \(daysRemaining) Tage",
                        ar: "تجربة Pro: متبقي \(daysRemaining) أيام",
                        zhHant: "Pro 試用：剩餘 \(daysRemaining) 天",
                        ko: "Pro 체험: \(daysRemaining)일 남음",
                        ja: "Pro トライアル：残り \(daysRemaining) 日"
                    )
                )
                .font(.caption.weight(.semibold))
                .foregroundColor(RemoteTheme.onSurface)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 7)
            .background(Color(red: 0.05, green: 0.65, blue: 0.91).opacity(0.16))
        }
        .buttonStyle(.plain)
    }
}

struct PaywallSheet: View {
    let entitlement: EntitlementState
    let initialShowAllPlans: Bool
    let onStartTrialMonthly: () -> Void
    let onSelectPlan: (BillingPlan) -> Void
    let onContinueFree: () -> Void
    let onRestorePurchases: () -> Void
    let onDismiss: () -> Void

    @State private var showAllPlans: Bool
    @State private var selectedPlan: BillingPlan = .yearly
    @Environment(\.openURL) private var openURL

    init(
        entitlement: EntitlementState,
        initialShowAllPlans: Bool = false,
        onStartTrialMonthly: @escaping () -> Void,
        onSelectPlan: @escaping (BillingPlan) -> Void,
        onContinueFree: @escaping () -> Void,
        onRestorePurchases: @escaping () -> Void,
        onDismiss: @escaping () -> Void
    ) {
        self.entitlement = entitlement
        self.initialShowAllPlans = initialShowAllPlans
        self.onStartTrialMonthly = onStartTrialMonthly
        self.onSelectPlan = onSelectPlan
        self.onContinueFree = onContinueFree
        self.onRestorePurchases = onRestorePurchases
        self.onDismiss = onDismiss
        _showAllPlans = State(initialValue: initialShowAllPlans)
    }

    private var trialEndDateLabel: String {
        let date = Date().addingTimeInterval(TimeInterval(MonetizationConfig.trialDurationDays * 86_400))
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        return formatter.string(from: date)
    }

    private var benefits: [String] {
        [
            AppLocaleManager.tr(
                ru: "Управление несколькими телевизорами",
                en: "Control multiple TVs",
                fr: "Contrôle de plusieurs TV",
                es: "Control de varios televisores",
                de: "Mehrere Fernseher steuern",
                ar: "التحكم بعدة تلفازات",
                zhHant: "控制多台電視",
                ko: "여러 TV 제어",
                ja: "複数テレビの操作"
            ),
            AppLocaleManager.tr(
                ru: "Удержание экрана от выключения",
                en: "Keep screen awake",
                fr: "Garder l'écran allumé",
                es: "Mantener la pantalla encendida",
                de: "Bildschirm aktiv halten",
                ar: "إبقاء الشاشة مضاءة",
                zhHant: "保持螢幕常亮",
                ko: "화면 꺼짐 방지",
                ja: "画面の自動消灯を防止"
            ),
            AppLocaleManager.tr(
                ru: "Виджет на экране блокировки",
                en: "Lock screen widget",
                fr: "Widget sur l'écran verrouillé",
                es: "Widget en pantalla de bloqueo",
                de: "Sperrbildschirm-Widget",
                ar: "ودجت على شاشة القفل",
                zhHant: "鎖定畫面小工具",
                ko: "잠금 화면 위젯",
                ja: "ロック画面ウィジェット"
            ),
            AppLocaleManager.tr(
                ru: "Калибровка экрана ТВ и тест на битые пиксели",
                en: "TV screen calibration & dead pixel test",
                fr: "Calibrage d'écran TV et test pixels morts",
                es: "Calibración de pantalla TV y test de píxeles",
                de: "TV-Bildschirmkalibrierung & Pixelfehlertest",
                ar: "معايرة شاشة التلفاز وفحص البكسلات الميتة",
                zhHant: "電視螢幕校準與壞點測試",
                ko: "TV 화면 보정 및 불량 화소 테스트",
                ja: "テレビ画面キャリブレーション＆ドット抜けテスト"
            ),
            AppLocaleManager.tr(
                ru: "Создание пресетов быстрого переключения аудио",
                en: "Quick audio switching presets",
                fr: "Préréglages rapides de sortie audio",
                es: "Preajustes rápidos de salida de audio",
                de: "Schnellwahl-Presets für Audioausgänge",
                ar: "إعدادات مسبقة لتبديل الصوت سريعاً",
                zhHant: "快速切換音訊輸出預設",
                ko: "빠른 오디오 전환 프리셋 생성",
                ja: "音声出力クイック切替プリセット"
            ),
            AppLocaleManager.tr(
                ru: "Встроенная форма обращения в сервис",
                en: "Built-in service support form",
                fr: "Formulaire intégré de contact SAV",
                es: "Formulario integrado de soporte técnico",
                de: "Integriertes Service-Kontaktformular",
                ar: "نموذج مدمج للتواصل مع الصيانة",
                zhHant: "內建售後服務聯絡表單",
                ko: "내장 서비스 문의 양식",
                ja: "内蔵サービス問い合わせフォーム"
            )
        ]
    }

    var body: some View {
        let monthlyPrice = entitlement.formattedPrice(.monthly)
        let yearlyPrice = entitlement.formattedPrice(.yearly)
        let lifetimePrice = entitlement.formattedPrice(.lifetime)

        VStack(spacing: 12) {
            HStack {
                Spacer()
                Button(action: onDismiss) {
                    Image(systemName: "xmark.circle.fill")
                        .font(.title2)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                }
            }

            ScrollView {
                VStack(spacing: 14) {
                    Text(
                        !showAllPlans
                            ? AppLocaleManager.tr(
                                ru: "webOS Remote PRO • 7 дней бесплатно",
                                en: "webOS Remote PRO • 7-Day Free Trial",
                                fr: "webOS Remote PRO • 7 jours gratuits",
                                es: "webOS Remote PRO • 7 días gratis",
                                de: "webOS Remote PRO • 7 Tage gratis",
                                ar: "webOS Remote PRO • 7 أيام مجاناً",
                                zhHant: "webOS Remote PRO • 7 天免費試用",
                                ko: "webOS Remote PRO • 7일 무료 체험",
                                ja: "webOS Remote PRO • 7日間無料"
                            )
                            : "webOS Remote PRO"
                    )
                        .font(.caption.weight(.bold))
                        .foregroundColor(Color(red: 0.98, green: 0.75, blue: 0.14))
                        .padding(.horizontal, 12)
                        .padding(.vertical, 5)
                        .background(
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .fill(Color(red: 0.96, green: 0.62, blue: 0.04).opacity(0.2))
                        )

                    Text(
                        AppLocaleManager.tr(
                            ru: "Возможности webOS Remote PRO",
                            en: "webOS Remote PRO Features",
                            fr: "Fonctionnalités webOS Remote PRO",
                            es: "Funciones de webOS Remote PRO",
                            de: "webOS Remote PRO Funktionen",
                            ar: "ميزات webOS Remote PRO",
                            zhHant: "webOS Remote PRO 功能",
                            ko: "webOS Remote PRO 기능",
                            ja: "webOS Remote PRO の機能"
                        )
                    )
                    .font(.title2.weight(.bold))
                    .multilineTextAlignment(.center)
                    .foregroundColor(.white)

                    VStack(alignment: .leading, spacing: 10) {
                        ForEach(benefits, id: \.self) { text in
                            HStack(alignment: .top, spacing: 10) {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundColor(Color(red: 0.06, green: 0.73, blue: 0.51))
                                Text(text)
                                    .font(.subheadline)
                                    .foregroundColor(Color(white: 0.9))
                                Spacer()
                            }
                        }
                    }
                    .padding(14)
                    .background(
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .fill(RemoteTheme.surfaceVariant)
                    )

                    if !showAllPlans {
                        Text(
                            AppLocaleManager.tr(
                                ru: "С сегодняшнего дня: 0 • Через 7 дней (\(trialEndDateLabel)): автопродление за \(monthlyPrice)/мес",
                                en: "Today: 0 • In 7 days (\(trialEndDateLabel)): auto-renews at \(monthlyPrice)/mo",
                                fr: "Aujourd'hui : 0 • Dans 7 jours (\(trialEndDateLabel)) : renouvellement à \(monthlyPrice)/mois",
                                es: "Hoy: 0 • En 7 días (\(trialEndDateLabel)): se renueva a \(monthlyPrice)/mes",
                                de: "Heute: 0 • In 7 Tagen (\(trialEndDateLabel)): verlängert sich für \(monthlyPrice)/Monat",
                                ar: "اليوم: 0 • بعد 7 أيام (\(trialEndDateLabel)): يتجدد تلقائياً بـ \(monthlyPrice)/شهرياً",
                                zhHant: "今天：0 • 7 天後（\(trialEndDateLabel)）：以 \(monthlyPrice)/月自動續訂",
                                ko: "오늘: 0 • 7일 후(\(trialEndDateLabel)): 월 \(monthlyPrice)로 자동 갱신",
                                ja: "本日：0 • 7日後（\(trialEndDateLabel)）：\(monthlyPrice)/月で自動更新"
                            )
                        )
                        .font(.caption.weight(.medium))
                        .multilineTextAlignment(.center)
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(14)
                        .background(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill(RemoteTheme.primary.opacity(0.16))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .stroke(RemoteTheme.primary.opacity(0.45), lineWidth: 1)
                                )
                        )

                        Button(action: onStartTrialMonthly) {
                            Group {
                                if entitlement.isBusy {
                                    ProgressView().tint(.black)
                                } else {
                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Попробовать 7 дней бесплатно",
                                            en: "Try 7 Days Free",
                                            fr: "Essayer 7 jours gratuitement",
                                            es: "Probar 7 días gratis",
                                            de: "7 Tage kostenlos testen",
                                            ar: "جرّب 7 أيام مجاناً",
                                            zhHant: "免費試用 7 天",
                                            ko: "7일 무료 체험하기",
                                            ja: "7日間無料で試す"
                                        )
                                    )
                                    .font(.headline)
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .frame(height: 50)
                            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.primary))
                            .foregroundColor(RemoteTheme.onPrimary)
                        }
                        .disabled(entitlement.isBusy)

                        Button {
                            showAllPlans = true
                        } label: {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Выбрать другой тариф (год или навсегда)",
                                    en: "Choose another plan (yearly or lifetime)",
                                    fr: "Choisir un autre forfait (annuel ou à vie)",
                                    es: "Elegir otro plan (anual o de por vida)",
                                    de: "Anderen Tarif wählen (jährlich oder dauerhaft)",
                                    ar: "اختر خطة أخرى (سنوي أو مدى الحياة)",
                                    zhHant: "選擇其他方案（年費或終身版）",
                                    ko: "다른 요금제 선택 (연간 또는 평생)",
                                    ja: "別のプランを選択（年額・買い切り）"
                                )
                            )
                            .font(.subheadline)
                            .foregroundColor(RemoteTheme.primary)
                        }
                    } else {
                        planCard(
                            title: AppLocaleManager.tr(
                                ru: "Помесячный", en: "Monthly", fr: "Mensuel", es: "Mensual",
                                de: "Monatlich", ar: "شهري", zhHant: "月費方案", ko: "월간", ja: "月額プラン"
                            ),
                            subtitle: AppLocaleManager.tr(
                                ru: "7 дней бесплатно, затем \(monthlyPrice)/мес",
                                en: "7-day free trial, then \(monthlyPrice)/mo",
                                fr: "7 jours gratuits, puis \(monthlyPrice)/mois",
                                es: "7 días gratis, luego \(monthlyPrice)/mes",
                                de: "7 Tage gratis, dann \(monthlyPrice)/Monat",
                                ar: "7 أيام مجاناً، ثم \(monthlyPrice)/شهرياً",
                                zhHant: "免費試用 7 天，之後 \(monthlyPrice)/月",
                                ko: "7일 무료 후 월 \(monthlyPrice)",
                                ja: "7日間無料、その後 \(monthlyPrice)/月"
                            ),
                            price: monthlyPrice,
                            badge: nil,
                            selected: selectedPlan == .monthly
                        ) { selectedPlan = .monthly }

                        planCard(
                            title: AppLocaleManager.tr(
                                ru: "Годовой", en: "Yearly", fr: "Annuel", es: "Anual",
                                de: "Jährlich", ar: "سنوي", zhHant: "年費方案", ko: "연간", ja: "年額プラン"
                            ),
                            subtitle: AppLocaleManager.tr(
                                ru: "Выгода ~58% • Лучший выбор",
                                en: "Save ~58% • Best value",
                                fr: "Économisez ~58% • Meilleure offre",
                                es: "Ahorra ~58% • Mejor valor",
                                de: "~58% sparen • Beste Wahl",
                                ar: "وفر ~58% • أفضل قيمة",
                                zhHant: "省下約 58% • 最划算",
                                ko: "약 58% 절약 • 추천",
                                ja: "約 58% お得 • おすすめ"
                            ),
                            price: yearlyPrice,
                            badge: "-58%",
                            selected: selectedPlan == .yearly
                        ) { selectedPlan = .yearly }

                        planCard(
                            title: AppLocaleManager.tr(
                                ru: "Навсегда (Lifetime)", en: "Lifetime", fr: "À vie (Lifetime)",
                                es: "De por vida (Lifetime)", de: "Einmalig (Lifetime)",
                                ar: "مدى الحياة (Lifetime)", zhHant: "終身版（一次買斷）",
                                ko: "평생 이용권 (Lifetime)", ja: "買い切り (Lifetime)"
                            ),
                            subtitle: AppLocaleManager.tr(
                                ru: "Один платёж — без подписок",
                                en: "One-time purchase — no subscription",
                                fr: "Paiement unique — sans abonnement",
                                es: "Un solo pago — sin suscripción",
                                de: "Einmalzahlung — kein Abo",
                                ar: "دفعة واحدة — بدون اشتراك",
                                zhHant: "單次付款 — 無需訂閱",
                                ko: "한 번 결제로 영구 사용",
                                ja: "一度の支払いで永久利用"
                            ),
                            price: lifetimePrice,
                            badge: nil,
                            selected: selectedPlan == .lifetime
                        ) { selectedPlan = .lifetime }

                        Button {
                            onSelectPlan(selectedPlan)
                        } label: {
                            Group {
                                if entitlement.isBusy {
                                    ProgressView().tint(.black)
                                } else {
                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Оплатить", en: "Pay", fr: "Payer", es: "Pagar",
                                            de: "Bezahlen", ar: "ادفع", zhHant: "立即付款", ko: "결제하기", ja: "支払う"
                                        )
                                    )
                                    .font(.headline)
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .frame(height: 50)
                            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.primary))
                            .foregroundColor(RemoteTheme.onPrimary)
                        }
                        .disabled(entitlement.isBusy)
                    }

                    Button(action: onContinueFree) {
                        Text(
                            AppLocaleManager.tr(
                                ru: "Продолжить с рекламой (Free)",
                                en: "Continue with ads (Free)",
                                fr: "Continuer avec publicités (Free)",
                                es: "Continuar con anuncios (Free)",
                                de: "Mit Werbung fortfahren (Free)",
                                ar: "المتابعة مع الإعلانات (مجاني)",
                                zhHant: "使用含廣告免費版 (Free)",
                                ko: "광고와 함께 계속 (무료)",
                                ja: "広告ありで続行 (無料)"
                            )
                        )
                        .font(.subheadline.weight(.medium))
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .overlay(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .stroke(RemoteTheme.outline, lineWidth: 1)
                        )
                        .foregroundColor(RemoteTheme.onSurface)
                    }

                    if let err = entitlement.errorMessage, !err.isEmpty {
                        Text(err)
                            .font(.caption)
                            .foregroundColor(RemoteTheme.error)
                            .multilineTextAlignment(.center)
                    }
                }
            }

            VStack(spacing: 4) {
                HStack(spacing: 12) {
                    Button(
                        AppLocaleManager.tr(
                            ru: "Восстановить", en: "Restore", fr: "Restaurer", es: "Restaurar",
                            de: "Wiederherstellen", ar: "استعادة", zhHant: "恢復購買", ko: "복원", ja: "復元"
                        ),
                        action: onRestorePurchases
                    )
                    Text("•").foregroundColor(RemoteTheme.onSurfaceVariant)
                    Button(
                        AppLocaleManager.tr(
                            ru: "Условия", en: "Terms", fr: "Conditions", es: "Términos",
                            de: "Bedingungen", ar: "الشروط", zhHant: "條款", ko: "약관", ja: "利用規約"
                        )
                    ) { openURL(MonetizationConfig.termsUrl) }
                    Text("•").foregroundColor(RemoteTheme.onSurfaceVariant)
                    Button(
                        AppLocaleManager.tr(
                            ru: "Конфиденциальность", en: "Privacy", fr: "Confidentialité", es: "Privacidad",
                            de: "Datenschutz", ar: "الخصوصية", zhHant: "隱私權", ko: "개인정보", ja: "プライバシー"
                        )
                    ) { openURL(MonetizationConfig.privacyUrl) }
                }
                .font(.caption2)
                .foregroundColor(RemoteTheme.primary)

                Text(
                    AppLocaleManager.tr(
                        ru: "Бесплатный период длится 7 дней. Далее подписка автоматически продлевается по цене \(monthlyPrice)/мес, если не отменить её не позднее чем за 24 часа до окончания текущего периода в настройках аккаунта.",
                        en: "Free trial lasts 7 days. Subscription auto-renews at \(monthlyPrice)/mo unless canceled at least 24 hours before the end of the current period in your account settings.",
                        fr: "L'essai gratuit dure 7 jours. L'abonnement se renouvelle à \(monthlyPrice)/mois sauf annulation 24 h avant la fin dans les paramètres du compte.",
                        es: "La prueba dura 7 días. La suscripción se renueva a \(monthlyPrice)/mes salvo cancelación al menos 24 horas antes en los ajustes de tu cuenta.",
                        de: "Die Testphase dauert 7 Tage. Das Abo verlängert sich für \(monthlyPrice)/Monat, sofern nicht 24 Stunden vor Ablauf in den Kontoeinstellungen gekündigt wird.",
                        ar: "تستمر الفترة التجريبية 7 أيام. يتجدد الاشتراك تلقائياً بـ \(monthlyPrice)/شهرياً ما لم يُلغَ قبل 24 ساعة من نهاية الفترة في إعدادات الحساب.",
                        zhHant: "免費試用期為 7 天。除非在目前週期結束前至少 24 小時於帳戶設定中取消，否則將以 \(monthlyPrice)/月自動續訂。",
                        ko: "무료 체험은 7일입니다. 기간 종료 최소 24시간 전에 계정 설정에서 해지하지 않으면 월 \(monthlyPrice)로 자동 갱신됩니다.",
                        ja: "無料期間は7日間です。期間終了の24時間前までにアカウント設定で解約しない限り、\(monthlyPrice)/月で自動更新されます。"
                    )
                )
                .font(.system(size: 10))
                .foregroundColor(RemoteTheme.onSurfaceVariant)
                .multilineTextAlignment(.center)
            }
        }
        .padding(20)
        .background(RemoteTheme.background.ignoresSafeArea())
        .preferredColorScheme(.dark)
    }

    private func planCard(
        title: String,
        subtitle: String,
        price: String,
        badge: String?,
        selected: Bool,
        onTap: @escaping () -> Void
    ) -> some View {
        Button(action: onTap) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 8) {
                        Text(title)
                            .font(.subheadline.weight(.bold))
                            .foregroundColor(.white)
                        if let badge {
                            Text(badge)
                                .font(.system(size: 10, weight: .bold))
                                .foregroundColor(Color(red: 0.2, green: 0.83, blue: 0.6))
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(
                                    RoundedRectangle(cornerRadius: 6, style: .continuous)
                                        .fill(Color(red: 0.06, green: 0.73, blue: 0.51).opacity(0.25))
                                )
                        }
                    }
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                }
                Spacer()
                Text(price)
                    .font(.headline)
                    .foregroundColor(.white)
            }
            .padding(14)
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(selected ? RemoteTheme.primary.opacity(0.14) : RemoteTheme.surfaceVariant)
                    .overlay(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .stroke(selected ? RemoteTheme.primary : RemoteTheme.outline, lineWidth: selected ? 2 : 1)
                    )
            )
        }
        .buttonStyle(.plain)
    }
}
