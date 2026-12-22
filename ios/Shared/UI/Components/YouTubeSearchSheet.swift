import SwiftUI
import UIKit

struct YouTubeSearchSheet: View {
    let state: YouTubeSearchUiState
    let inputMode: SearchInputMode
    let onSearch: (String) -> Void
    let onVoiceInput: () -> Void
    let onToggleInputMode: () -> Void
    let onPlayVideo: (YouTubeVideoItem) -> Void
    let onEnqueueVideo: (YouTubeVideoItem, Bool) -> Void
    let onDismiss: () -> Void

    @State private var query: String = ""
    @FocusState private var isQueryFocused: Bool

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                HStack(spacing: 8) {
                    HStack {
                        TextField(Strings.ytSearchPlaceholder, text: $query)
                            .focused($isQueryFocused)
                            .submitLabel(.search)
                            .onSubmit {
                                if !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                                    onSearch(query)
                                }
                            }
                        if !query.isEmpty {
                            Button {
                                query = ""
                            } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .foregroundColor(RemoteTheme.onSurfaceVariant)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(Strings.actionClose)
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .fill(RemoteTheme.surfaceVariant)
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .stroke(RemoteTheme.outline, lineWidth: 1)
                    )

                    DualInputModeButton(
                        activeMode: inputMode,
                        onShortPress: {
                            if inputMode == .voice {
                                onVoiceInput()
                            } else {
                                isQueryFocused = true
                            }
                        },
                        onLongPressSwitch: { nextMode in
                            onToggleInputMode()
                            if nextMode == .voice {
                                onVoiceInput()
                            } else {
                                isQueryFocused = true
                            }
                        }
                    )

                    Button {
                        if !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            onSearch(query)
                        }
                    } label: {
                        let isDisabled = query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || state.isLoading
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(RemoteTheme.onPrimary)
                            .frame(width: 44, height: 48)
                            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.primary))
                            .opacity(isDisabled ? 0.45 : 1.0)
                    }
                    .buttonStyle(.plain)
                    .disabled(query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || state.isLoading)
                    .accessibilityLabel(Strings.cdSearchVideos)
                }

                if state.isLoading {
                    Spacer()
                    ProgressView()
                    Spacer()
                } else if let error = state.error {
                    Text(error)
                        .font(.subheadline)
                        .foregroundColor(RemoteTheme.error)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.vertical, 12)
                    Spacer()
                } else if state.results.isEmpty {
                    Text(state.query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                         ? Strings.ytSearchEmptyHint
                         : Strings.ytSearchNoResults(state.query))
                        .font(.subheadline)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.vertical, 16)
                    Spacer()
                } else {
                    ScrollView {
                        LazyVStack(spacing: 10) {
                            ForEach(state.results) { item in
                                HStack(spacing: 6) {
                                    YouTubeVideoRowView(item: item) {
                                        onPlayVideo(item)
                                    }

                                    if state.canQueueToTv {
                                        Menu {
                                            enqueueMenuItems(for: item)
                                        } label: {
                                            Image(systemName: "ellipsis")
                                                .rotationEffect(.degrees(90))
                                                .foregroundColor(RemoteTheme.onSurfaceVariant)
                                                .frame(width: 28, height: 44)
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                                .contextMenu {
                                    if state.canQueueToTv {
                                        enqueueMenuItems(for: item)
                                    }
                                }
                            }
                        }
                        .padding(.vertical, 4)
                    }
                }
            }
            .padding(16)
            .background(RemoteTheme.background)
            .navigationTitle(Strings.ytSearchTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.actionClose, action: onDismiss)
                }
            }
        }
        .preferredColorScheme(.dark)
        .onAppear {
            query = state.query
            if inputMode == .keyboard {
                isQueryFocused = true
            }
        }
        .onChange(of: state.query) { newVal in
            query = newVal
        }
    }

    @ViewBuilder
    private func enqueueMenuItems(for item: YouTubeVideoItem) -> some View {
        Button {
            onEnqueueVideo(item, true)
        } label: {
            Label(
                AppLocaleManager.tr(
                    ru: "Воспроизвести следующим",
                    en: "Play next",
                    fr: "Lire ensuite",
                    es: "Reproducir a continuación",
                    de: "Als Nächstes abspielen",
                    ar: "التشغيل تالياً",
                    zhHant: "下一部播放",
                    ko: "다음 동영상으로 재생",
                    ja: "次に再生"
                ),
                systemImage: "text.insert"
            )
        }
        Button {
            onEnqueueVideo(item, false)
        } label: {
            Label(
                AppLocaleManager.tr(
                    ru: "Добавить в очередь",
                    en: "Add to queue",
                    fr: "Ajouter à la file",
                    es: "Agregar a la cola",
                    de: "Zur Warteschlange hinzufügen",
                    ar: "إضافة إلى القائمة",
                    zhHant: "加入佇列",
                    ko: "대기열에 추가",
                    ja: "キューに追加"
                ),
                systemImage: "text.append"
            )
        }
    }
}

struct YouTubeVideoRowView: View {
    let item: YouTubeVideoItem
    var highlighted: Bool = false
    var badgeText: String? = nil
    var trailingPadding: CGFloat = 0
    var interactiveButton: Bool = true
    let onTap: () -> Void

    @State private var thumbnail: UIImage? = nil

    var body: some View {
        Group {
            if interactiveButton {
                Button {
                    Haptics.tap()
                    onTap()
                } label: {
                    rowCard
                }
                .buttonStyle(.plain)
            } else {
                rowCard
                    .contentShape(Rectangle())
            }
        }
        .task(id: item.thumbnailUrl) {
            thumbnail = await TvIconLoader.shared.load(urlString: item.thumbnailUrl)
        }
    }

    private var rowCard: some View {
        HStack(spacing: 10) {
                ZStack(alignment: .bottomTrailing) {
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(RemoteTheme.splashMid)
                    if let img = thumbnail {
                        Image(uiImage: img)
                            .resizable()
                            .aspectRatio(contentMode: .fill)
                            .frame(width: 120, height: 68)
                            .clipped()
                    } else {
                        Image(systemName: "play.fill")
                            .foregroundColor(RemoteTheme.primary)
                            .frame(width: 120, height: 68)
                    }
                    if !item.duration.isEmpty {
                        Text(item.duration)
                            .font(.caption2.weight(.semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 2)
                            .background(RoundedRectangle(cornerRadius: 4).fill(Color.black.opacity(0.78)))
                            .padding(4)
                    }
                }
                .frame(width: 120, height: 68)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

                VStack(alignment: .leading, spacing: 4) {
                    if let badge = badgeText, !badge.isEmpty {
                        Text(badge)
                            .font(.caption2.weight(.semibold))
                            .foregroundColor(highlighted ? RemoteTheme.onPrimary : RemoteTheme.onSecondaryContainer)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(
                                RoundedRectangle(cornerRadius: 6, style: .continuous)
                                    .fill(highlighted ? RemoteTheme.primary : RemoteTheme.secondaryContainer)
                            )
                    }
                    Text(item.title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)
                    Text(item.channelName)
                        .font(.caption)
                        .foregroundColor(highlighted ? RemoteTheme.onPrimaryContainer.opacity(0.85) : RemoteTheme.onSurfaceVariant)
                        .lineLimit(1)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.trailing, trailingPadding)
            }
            .padding(8)
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(highlighted ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
            )
        }
}
