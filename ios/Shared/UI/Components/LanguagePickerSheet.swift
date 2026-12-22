import SwiftUI

struct LanguagePickerSheet: View {
    let currentLanguage: AppLanguage
    let onSelect: (AppLanguage) -> Void
    let onDismiss: () -> Void

    private var systemResolvedLabel: String {
        switch AppLocaleManager.resolveEffectiveTag(
            language: .system,
            systemLanguageTag: AppLocaleManager.systemLanguageTag()
        ) {
        case "ru": return Strings.languageRussian
        case "fr": return Strings.languageFrench
        case "es": return Strings.languageSpanish
        case "de": return Strings.languageGerman
        case "ar-AE": return Strings.languageArabic
        case "zh-Hant": return Strings.languageChineseTraditional
        case "ko": return Strings.languageKorean
        case "ja": return Strings.languageJapanese
        default: return Strings.languageEnglish
        }
    }

    private var options: [(AppLanguage, String, String?)] {
        [
            (.system, Strings.languageSystem, Strings.languageSystemSubtitle(systemResolvedLabel)),
            (.en, Strings.languageEnglish, nil),
            (.ru, Strings.languageRussian, nil),
            (.fr, Strings.languageFrench, nil),
            (.es, Strings.languageSpanish, nil),
            (.de, Strings.languageGerman, nil),
            (.ar, Strings.languageArabic, nil),
            (.zhHant, Strings.languageChineseTraditional, nil),
            (.ko, Strings.languageKorean, nil),
            (.ja, Strings.languageJapanese, nil)
        ]
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 6) {
                    ForEach(options, id: \.0) { language, title, subtitle in
                        let isSelected = (language == currentLanguage)
                        Button {
                            onDismiss()
                            onSelect(language)
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: isSelected ? "largecircle.fill.circle" : "circle")
                                    .foregroundColor(isSelected ? RemoteTheme.primary : RemoteTheme.onSurfaceVariant)
                                    .font(.system(size: 18))

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(title)
                                        .font(.body.weight(isSelected ? .semibold : .regular))
                                        .foregroundColor(RemoteTheme.onSurface)
                                    if let subtitle, !subtitle.isEmpty {
                                        Text(subtitle)
                                            .font(.caption)
                                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                                    }
                                }
                                Spacer()
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .background(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .fill(isSelected ? RemoteTheme.secondaryContainer.opacity(0.7) : Color.clear)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(16)
            }
            .background(RemoteTheme.background)
            .navigationTitle(Strings.languageTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.actionClose, action: onDismiss)
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}
