import SwiftUI
import UIKit

struct SmartHubModeView: View {
    let tvState: TvState
    let onLaunchApp: (String) -> Void
    let onSwitchInput: (String) -> Void
    let onOpenChannel: (String) -> Void
    let onOpenActiveApp: () -> Void
    let onOpenUtilities: () -> Void

    @State private var showChannels = false

    private var activeProfile: AppProfile {
        AppProfileRegistry.resolve(tvState.foregroundAppId)
    }

    private var activeAppTitle: String {
        AppProfileRegistry.displayTitle(
            for: tvState.foregroundAppId,
            tvTitle: tvState.apps.first(where: { $0.id == tvState.foregroundAppId })?.title
        )
    }

    private var hasActiveApp: Bool {
        guard let fg = tvState.foregroundAppId, !fg.isEmpty else { return false }
        return activeProfile.category != .homeLauncher && activeProfile.category != .liveTV
    }

    private let appColumns = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10)
    ]

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 14) {
                if hasActiveApp {
                    Button(action: onOpenActiveApp) {
                        HStack {
                            Text(Strings.smartHubActiveAppBanner(activeAppTitle))
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(RemoteTheme.onPrimaryContainer)
                                .lineLimit(1)
                            Spacer()
                            Image(systemName: "arrow.right")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(RemoteTheme.onPrimaryContainer)
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 12)
                        .background(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill(RemoteTheme.primaryContainer.opacity(0.65))
                        )
                    }
                    .buttonStyle(.plain)
                }

                if !tvState.inputs.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(Strings.smartHubInputsTitle)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)

                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                FilterChipButton(
                                    title: Strings.smartHubLiveTv,
                                    systemImage: "tv",
                                    isSelected: tvState.foregroundAppId == "com.webos.app.livetv"
                                ) {
                                    onLaunchApp("com.webos.app.livetv")
                                }

                                ForEach(tvState.inputs) { input in
                                    let isActive = (tvState.foregroundAppId == input.appId && input.appId != nil)
                                    FilterChipButton(
                                        title: input.label,
                                        useInputIcon: true,
                                        isSelected: isActive
                                    ) {
                                        onSwitchInput(input.id)
                                    }
                                }
                            }
                        }
                    }
                }

                HStack {
                    Text(Strings.smartHubAppsTitle(tvState.apps.count))
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                    Spacer()
                    HStack(spacing: 6) {
                        FilterChipButton(
                            title: AppLocaleManager.tr(
                                ru: "Утилиты",
                                en: "Tools",
                                fr: "Outils",
                                es: "Herramientas",
                                de: "Werkzeuge",
                                ar: "الأدوات",
                                zhHant: "工具",
                                ko: "도구",
                                ja: "ツール"
                            ),
                            systemImage: "slider.horizontal.3",
                            isSelected: false
                        ) {
                            onOpenUtilities()
                        }

                        if !tvState.channels.isEmpty {
                            FilterChipButton(
                                title: Strings.smartHubChannelsChip(tvState.channels.count),
                                systemImage: "tv",
                                isSelected: showChannels
                            ) {
                                showChannels.toggle()
                            }
                        }
                    }
                }

                if !showChannels {
                    if tvState.apps.isEmpty {
                        Text(Strings.smartHubLoadingApps)
                            .font(.subheadline)
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                            .padding(.top, 4)
                    } else {
                        LazyVGrid(columns: appColumns, spacing: 10) {
                            ForEach(tvState.apps) { app in
                                AppTileView(
                                    app: app,
                                    isActive: app.id == tvState.foregroundAppId,
                                    onTap: { onLaunchApp(app.id) }
                                )
                            }
                        }
                    }
                } else {
                    LazyVStack(spacing: 8) {
                        ForEach(tvState.channels) { channel in
                            ChannelRowView(
                                channel: channel,
                                isActive: channel.id == tvState.currentChannelId,
                                onTap: { onOpenChannel(channel.id) }
                            )
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
        }
    }
}

struct FilterChipButton: View {
    let title: String
    var systemImage: String? = nil
    var useInputIcon: Bool = false
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            HStack(spacing: 6) {
                if useInputIcon {
                    TvInputSourceIcon(size: 13, lineWidth: 1.5)
                } else if let systemImage {
                    Image(systemName: systemImage)
                        .font(.system(size: 13, weight: .medium))
                }
                Text(title)
                    .font(.caption.weight(.semibold))
                    .lineLimit(1)
            }
            .foregroundColor(isSelected ? RemoteTheme.onPrimaryContainer : RemoteTheme.onSurface)
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(isSelected ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .stroke(isSelected ? RemoteTheme.primary.opacity(0.6) : RemoteTheme.outline.opacity(0.6), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }
}

private struct AppTileView: View {
    let app: TvApp
    let isActive: Bool
    let onTap: () -> Void

    @State private var loadedImage: UIImage? = nil

    private static let accentColors: [Color] = [
        Color(hex: 0x0EA5E9),
        Color(hex: 0x6366F1),
        Color(hex: 0xEC4899),
        Color(hex: 0x10B981),
        Color(hex: 0xF59E0B),
        Color(hex: 0x8B5CF6)
    ]

    private var displayTitle: String {
        AppProfileRegistry.displayTitle(for: app.id, tvTitle: app.title)
    }

    private var badgeColor: Color {
        var hash = 0
        for scalar in app.id.unicodeScalars {
            hash = 31 &* hash &+ Int(scalar.value)
        }
        let idx = (hash & Int.max) % Self.accentColors.count
        return Self.accentColors[idx]
    }

    var body: some View {
        Button {
            Haptics.tap()
            onTap()
        } label: {
            VStack(alignment: .leading, spacing: 0) {
                ZStack {
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(badgeColor.opacity(0.22))
                    if let img = loadedImage {
                        Image(uiImage: img)
                            .resizable()
                            .aspectRatio(contentMode: .fill)
                            .frame(width: 44, height: 44)
                            .clipped()
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    } else if let initial = displayTitle.first {
                        Text(String(initial).uppercased())
                            .font(.headline.weight(.bold))
                            .foregroundColor(badgeColor)
                    } else {
                        Image(systemName: "square.grid.2x2")
                            .foregroundColor(badgeColor)
                    }
                }
                .frame(width: 44, height: 44)

                Spacer()

                Text(displayTitle)
                    .font(.system(size: 12, weight: .medium))
                    .foregroundColor(RemoteTheme.onSurface)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .frame(height: 86)
            .padding(10)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(isActive ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
            )
        }
        .buttonStyle(.plain)
        .task(id: app.iconUrl) {
            loadedImage = await TvIconLoader.shared.load(urlString: app.iconUrl)
        }
    }
}

struct ChannelRowView: View {
    let channel: TvChannel
    let isActive: Bool
    let onTap: () -> Void

    var body: some View {
        Button {
            Haptics.tap()
            onTap()
        } label: {
            HStack(spacing: 10) {
                Text(channel.number)
                    .font(.headline.weight(.bold))
                    .foregroundColor(RemoteTheme.primary)
                    .frame(width: 48, alignment: .leading)
                Text(channel.name)
                    .font(.body)
                    .foregroundColor(RemoteTheme.onSurface)
                    .lineLimit(1)
                Spacer()
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(isActive ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
            )
        }
        .buttonStyle(.plain)
    }
}
