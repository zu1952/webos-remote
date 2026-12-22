import SwiftUI

#if canImport(GoogleMobileAds)
import GoogleMobileAds

struct AdBannerView: UIViewRepresentable {
    var adUnitId: String = "ca-app-pub-3940256099942544/2934735716"

    func makeUIView(context: Context) -> GADBannerView {
        let banner = GADBannerView(adSize: GADAdSizeBanner)
        banner.adUnitID = adUnitId
        if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
           let root = windowScene.windows.first?.rootViewController {
            banner.rootViewController = root
        }
        banner.load(GADRequest())
        return banner
    }

    func updateUIView(_ uiView: GADBannerView, context: Context) {}
}
#else
struct AdBannerView: View {
    var body: some View {
        HStack(spacing: 8) {
            Text("AD")
                .font(.system(size: 10, weight: .bold))
                .foregroundColor(.white)
                .padding(.horizontal, 5)
                .padding(.vertical, 2)
                .background(RoundedRectangle(cornerRadius: 4).fill(Color.gray.opacity(0.45)))
            Text(
                AppLocaleManager.tr(
                    ru: "Реклама (отключается в Pro)",
                    en: "Ad Banner (removed in Pro)",
                    fr: "Publicité (supprimée dans Pro)",
                    es: "Anuncio (eliminado en Pro)",
                    de: "Werbung (in Pro entfernt)",
                    ar: "إعلان (يُزال في Pro)",
                    zhHant: "廣告（Pro 版無廣告）",
                    ko: "광고 (Pro에서 제거됨)",
                    ja: "広告（Pro 版で非表示）"
                )
            )
            .font(.caption)
            .foregroundColor(RemoteTheme.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 50)
        .background(Color(red: 0.04, green: 0.07, blue: 0.13))
    }
}
#endif
