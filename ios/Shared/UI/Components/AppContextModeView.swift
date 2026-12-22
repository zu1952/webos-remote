import SwiftUI

struct AppContextModeView: View {
    let tvState: TvState
    let isPlaying: Bool
    let isPaused: Bool
    let nowPlayingTitle: String?
    let nowPlayingSubtitle: String?
    var youtubeNeedsTvCode: Bool = false
    var touchpadSensitivity: Double = 1.4
    let onSendKey: (RemoteKey) -> Void
    let onTogglePlayPause: () -> Void
    let onNextVideo: () -> Void
    let onAppContextOk: () -> Void
    let onSendText: (String) -> Void
    let onOpenYouTubeSearch: () -> Void
    let onOpenYouTubeQueue: () -> Void
    let onOpenChannel: (String) -> Void
    let onMovePointer: (Int, Int) -> Void
    let onClickPointer: () -> Void
    let onScrollPointer: (Int, Int) -> Void

    @State private var useTouchpad: Bool = false
    @State private var textInput: String = ""

    private var profile: AppProfile {
        AppProfileRegistry.resolve(tvState.foregroundAppId)
    }

    private var isYouTube: Bool {
        tvState.foregroundAppId == "youtube.leanback.v4"
    }

    private var appDisplayTitle: String {
        AppProfileRegistry.displayTitle(
            for: tvState.foregroundAppId,
            tvTitle: tvState.apps.first(where: { $0.id == tvState.foregroundAppId })?.title
        )
    }

    private var liveChannelTitle: String? {
        guard profile.category == .liveTV else { return nil }
        let matched = tvState.currentChannelId.flatMap { id in
            tvState.channels.first(where: { $0.id == id })
        }
        let num = (tvState.currentChannelNumber?.isEmpty == false ? tvState.currentChannelNumber : matched?.number)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let name = (tvState.currentChannelName?.isEmpty == false ? tvState.currentChannelName : matched?.name)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !num.isEmpty && !name.isEmpty { return "№\(num) \(name)" }
        if !num.isEmpty { return "№\(num)" }
        if !name.isEmpty { return name }
        return nil
    }

    private var cardTitle: String {
        if let title = nowPlayingTitle, !title.isEmpty { return title }
        if let chTitle = liveChannelTitle, !chTitle.isEmpty { return chTitle }
        if isYouTube {
            if isPlaying { return Strings.nowPlayingFallback }
            if isPaused { return Strings.nowPlayingPaused }
        }
        return appDisplayTitle
    }

    private var cardSubtitle: String {
        if let title = nowPlayingTitle, !title.isEmpty {
            let stateLabel = isPlaying ? Strings.nowPlayingStateActive : Strings.nowPlayingPaused
            if let sub = nowPlayingSubtitle, !sub.isEmpty {
                return "\(stateLabel) • \(sub)"
            }
            return stateLabel
        }
        if profile.category == .liveTV {
            return profile.subtitle
        }
        if isYouTube {
            if youtubeNeedsTvCode {
                return AppLocaleManager.tr(
                    ru: "Нажмите, чтобы подключить YouTube по коду ТВ (1 раз)",
                    en: "Tap to link YouTube with TV code (one-time)",
                    fr: "Appuyez pour lier YouTube avec le code TV (une seule fois)",
                    es: "Toca para vincular YouTube con código de TV (una vez)",
                    de: "Tippen, um YouTube per TV-Code zu verknüpfen (einmalig)",
                    ar: "اضغط لربط YouTube برمز التلفاز (مرة واحدة)",
                    zhHant: "點擊透過電視代碼連結 YouTube（僅需一次）",
                    ko: "탭하여 TV 코드로 YouTube 연결(1회)",
                    ja: "タップしてテレビコードで YouTube を連携（初回のみ）"
                )
            }
            if isPlaying || isPaused {
                return Strings.nowPlayingYtQueueHint
            }
            return Strings.nowPlayingYtSearchHint
        }
        if isPlaying { return Strings.nowPlayingStateActive }
        if isPaused { return Strings.nowPlayingPaused }
        if profile.category == .browser { return profile.subtitle }
        return Strings.nowPlayingPlaybackControls
    }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                nowPlayingCard

                switch profile.category {
                case .videoStreaming, .music, .genericApp, .homeLauncher:
                    SegmentedTabSwitch(
                        leftTitle: Strings.modeDpad,
                        rightTitle: Strings.modeTouchpad,
                        isLeftSelected: !useTouchpad,
                        isRightSelected: useTouchpad,
                        onSelectLeft: { useTouchpad = false },
                        onSelectRight: { useTouchpad = true }
                    )

                    if useTouchpad {
                        TouchpadSurfaceView(
                            pointerReady: tvState.pointerSupported,
                            sensitivity: touchpadSensitivity,
                            onMove: onMovePointer,
                            onClick: onClickPointer,
                            onScroll: onScrollPointer,
                            height: 250
                        )
                    } else {
                        VideoDPadGridView(
                            isPlaying: isPlaying,
                            topRightAction: profile.topRightAction,
                            bottomLeftAction: profile.bottomLeftAction,
                            onTogglePlayPause: onTogglePlayPause,
                            onNextVideo: onNextVideo,
                            onOk: onAppContextOk,
                            onSendKey: onSendKey
                        )
                    }

                case .browser:
                    HStack(spacing: 8) {
                        TextField(Strings.browserUrlPlaceholder, text: $textInput)
                            .textFieldStyle(.plain)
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
                            .submitLabel(.send)
                            .onSubmit {
                                guard !textInput.isEmpty else { return }
                                onSendText(textInput)
                                textInput = ""
                            }

                        Button {
                            guard !textInput.isEmpty else { return }
                            Haptics.tap()
                            onSendText(textInput)
                            textInput = ""
                        } label: {
                            Image(systemName: "paperplane.fill")
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundColor(textInput.isEmpty ? RemoteTheme.onSurfaceVariant : RemoteTheme.primary)
                                .frame(width: 44, height: 44)
                                .background(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .fill(RemoteTheme.surfaceVariant)
                                )
                        }
                        .disabled(textInput.isEmpty)
                        .accessibilityLabel(Strings.cdSendToTv)
                    }

                    TouchpadSurfaceView(
                        pointerReady: tvState.pointerSupported,
                        sensitivity: touchpadSensitivity,
                        onMove: onMovePointer,
                        onClick: onClickPointer,
                        onScroll: onScrollPointer,
                        height: 270
                    )

                case .liveTV:
                    HStack(spacing: 10) {
                        Button {
                            Haptics.tap()
                            onSendKey(.channelDown)
                        } label: {
                            Text(Strings.liveChannelMinus)
                                .font(.subheadline.weight(.semibold))
                                .frame(maxWidth: .infinity)
                                .frame(height: 52)
                                .background(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .fill(RemoteTheme.surfaceVariant)
                                )
                        }
                        .buttonStyle(.plain)

                        Button {
                            Haptics.tap()
                            onSendKey(.info)
                        } label: {
                            Image(systemName: "info.circle")
                                .font(.system(size: 20))
                                .frame(width: 58, height: 52)
                                .background(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .fill(RemoteTheme.surfaceVariant)
                                )
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(Strings.cdInfo)

                        Button {
                            Haptics.tap()
                            onSendKey(.channelUp)
                        } label: {
                            Text(Strings.liveChannelPlus)
                                .font(.subheadline.weight(.semibold))
                                .frame(maxWidth: .infinity)
                                .frame(height: 52)
                                .background(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .fill(RemoteTheme.surfaceVariant)
                                )
                        }
                        .buttonStyle(.plain)
                    }
                    .foregroundColor(RemoteTheme.onSurface)

                    if !tvState.channels.isEmpty {
                        Text(Strings.liveChannelList)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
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
        .onAppear {
            useTouchpad = profile.preferTouchpad
        }
        .onChange(of: profile.category) { _ in
            useTouchpad = profile.preferTouchpad
        }
    }

    private var nowPlayingCard: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 3) {
                Text(cardTitle)
                    .font(.headline.weight(.bold))
                    .foregroundColor(RemoteTheme.onSurface)
                    .lineLimit(2)
                Text(cardSubtitle)
                    .font(.caption)
                    .foregroundColor(RemoteTheme.onSurfaceVariant)
                    .lineLimit(youtubeNeedsTvCode ? 2 : 1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            if isYouTube {
                Button {
                    Haptics.tap()
                    onOpenYouTubeSearch()
                } label: {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(RemoteTheme.onPrimaryContainer)
                        .frame(width: 40, height: 40)
                        .background(Circle().fill(RemoteTheme.primaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdSearchVideos)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .contentShape(Rectangle())
        .onTapGesture {
            if isYouTube {
                Haptics.tap()
                onOpenYouTubeQueue()
            }
        }
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(RemoteTheme.surfaceVariant)
        )
    }
}

private struct VideoDPadGridView: View {
    let isPlaying: Bool
    let topRightAction: MediaSecondaryAction
    let bottomLeftAction: MediaBottomLeftAction
    let onTogglePlayPause: () -> Void
    let onNextVideo: () -> Void
    let onOk: () -> Void
    let onSendKey: (RemoteKey) -> Void

    var body: some View {
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                Button {
                    Haptics.tap()
                    onTogglePlayPause()
                } label: {
                    Image(systemName: isPlaying ? "pause.fill" : "play.fill")
                        .font(.system(size: 24))
                        .foregroundColor(RemoteTheme.onPrimary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 64)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.primary))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(isPlaying ? Strings.cdPause : Strings.cdPlay)

                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.up) }
                ) {
                    Image(systemName: "chevron.up")
                        .font(.system(size: 24, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 64)
                .accessibilityLabel(Strings.cdUp)

                Button {
                    Haptics.tap()
                    if topRightAction == .nextVideo {
                        onNextVideo()
                    } else {
                        onSendKey(.fastForward)
                    }
                } label: {
                    Image(systemName: topRightAction == .nextVideo ? "forward.end.fill" : "forward.fill")
                        .font(.system(size: 22))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 64)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(topRightAction == .nextVideo ? Strings.cdNextVideo : Strings.cdFastForward)
            }

            HStack(spacing: 12) {
                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.left) }
                ) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 24, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 76)
                .accessibilityLabel(Strings.cdLeft)

                Button {
                    Haptics.tap()
                    onOk()
                } label: {
                    Text("OK")
                        .font(.title3.weight(.bold))
                        .foregroundColor(RemoteTheme.onPrimary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 76)
                        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(RemoteTheme.primary))
                }
                .buttonStyle(.plain)

                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.right) }
                ) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 24, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 76)
                .accessibilityLabel(Strings.cdRight)
            }

            HStack(spacing: 12) {
                Button {
                    Haptics.tap()
                    onSendKey(bottomLeftAction == .subtitles ? .subtitles : .rewind)
                } label: {
                    Image(systemName: bottomLeftAction == .subtitles ? "captions.bubble.fill" : "backward.fill")
                        .font(.system(size: 22))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 64)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(bottomLeftAction == .subtitles ? Strings.cdSubtitles : Strings.cdFastRewind)

                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.down) }
                ) {
                    Image(systemName: "chevron.down")
                        .font(.system(size: 24, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 64)
                .accessibilityLabel(Strings.cdDown)

                Button {
                    Haptics.tap()
                    onSendKey(.back)
                } label: {
                    Image(systemName: "arrow.uturn.backward")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 64)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdBack)
            }
        }
    }
}
