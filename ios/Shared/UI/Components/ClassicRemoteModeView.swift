import SwiftUI

struct ClassicRemoteModeView: View {
    let tvState: TvState
    var mediaPlaybackState: MediaPlaybackState = .idle
    var touchpadSensitivity: Double = 1.4
    let onSendKey: (RemoteKey) -> Void
    let onTogglePlayPause: () -> Void
    let onSwitchInput: (String) -> Void
    let onLaunchApp: (String) -> Void
    let onOpenSmartHub: () -> Void
    let onVoiceInput: () -> Void
    let onMovePointer: (Int, Int) -> Void
    let onClickPointer: () -> Void
    let onScrollPointer: (Int, Int) -> Void

    @State private var showTouchpad = false
    @State private var showNumpad = false
    @State private var showInputsSheet = false
    @State private var showMoreParamsSheet = false

    private var supportsTouchpad: Bool {
        tvState.pointerSupported || tvState.device?.platform == .lgWebOS
    }

    private var effectiveShowTouchpad: Bool {
        showTouchpad && supportsTouchpad
    }

    private var isDeviceOnline: Bool {
        tvState.status == .connected && tvState.isPowerOn
    }

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                // Row 1: Power & Inputs
                HStack(spacing: 10) {
                    Button {
                        Haptics.tap()
                        onSendKey(.power)
                    } label: {
                        Image(systemName: "power")
                            .font(.system(size: 20, weight: .semibold))
                            .foregroundColor(isDeviceOnline ? RemoteTheme.error : RemoteTheme.success)
                            .frame(maxWidth: .infinity)
                            .frame(height: 48)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill((isDeviceOnline ? RemoteTheme.error : RemoteTheme.success).opacity(0.22))
                            )
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(isDeviceOnline ? Strings.actionPowerOff : Strings.actionPowerOn)

                    Button {
                        Haptics.tap()
                        if showNumpad {
                            showNumpad = false
                        } else {
                            showNumpad = true
                            showTouchpad = false
                        }
                    } label: {
                        Text(Strings.modeNumpad)
                            .font(.subheadline.weight(.bold))
                            .lineLimit(1)
                            .foregroundColor(showNumpad ? RemoteTheme.onPrimaryContainer : RemoteTheme.onSurface)
                            .frame(maxWidth: .infinity)
                            .frame(height: 48)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(showNumpad ? RemoteTheme.primaryContainer : RemoteTheme.secondaryContainer)
                            )
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Strings.modeNumpad)

                    Button {
                        Haptics.tap()
                        if tvState.device?.platform == .lgWebOS {
                            showInputsSheet = true
                        } else {
                            onSendKey(.source)
                        }
                    } label: {
                        TvInputSourceIcon(size: 19, lineWidth: 1.9)
                            .foregroundColor(RemoteTheme.onSurface)
                            .frame(maxWidth: .infinity)
                            .frame(height: 48)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(RemoteTheme.secondaryContainer)
                            )
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Strings.cdInputs)
                }

                // Row 2: Volume rocker, Mute/Mic column, Channel rocker
                HStack(spacing: 10) {
                    RemoteRockerPill(
                        upHighlighted: false,
                        downHighlighted: false,
                        onUp: { onSendKey(.volumeUp) },
                        onDown: { onSendKey(.volumeDown) },
                        centerBadgeColor: tvState.isMuted ? RemoteTheme.error.opacity(0.20) : RemoteTheme.surface,
                        upContent: {
                            Text("+")
                                .font(.title2.weight(.bold))
                        },
                        centerContent: {
                            if tvState.isMuted {
                                Image(systemName: "speaker.slash.fill")
                                    .font(.system(size: 12))
                                    .foregroundColor(RemoteTheme.error)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 2)
                            } else {
                                HStack(spacing: 5) {
                                    Image(systemName: "speaker.wave.2.fill")
                                        .font(.system(size: 12))
                                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                                    if tvState.status == .connected {
                                        Text("\(tvState.volume)")
                                            .font(.caption.weight(.semibold))
                                            .foregroundColor(RemoteTheme.onSurface)
                                    }
                                }
                                .padding(.horizontal, 10)
                                .padding(.vertical, 2)
                            }
                        },
                        downContent: {
                            Text("−")
                                .font(.title2.weight(.bold))
                        }
                    )
                    .frame(maxWidth: .infinity)

                    VStack(spacing: 10) {
                        Button {
                            Haptics.tap()
                            onSendKey(.mute)
                        } label: {
                            Image(systemName: "speaker.slash.fill")
                                .font(.system(size: 18))
                                .foregroundColor(tvState.isMuted ? RemoteTheme.error : RemoteTheme.onSurface)
                                .frame(maxWidth: .infinity)
                                .frame(height: 54)
                                .background(
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .fill(tvState.isMuted ? RemoteTheme.error.opacity(0.22) : RemoteTheme.secondaryContainer)
                                )
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(Strings.cdMute)

                        Button {
                            Haptics.tap()
                            onVoiceInput()
                        } label: {
                            Image(systemName: "mic.fill")
                                .font(.system(size: 18))
                                .foregroundColor(RemoteTheme.onSurface)
                                .frame(maxWidth: .infinity)
                                .frame(height: 54)
                                .background(
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .fill(RemoteTheme.secondaryContainer)
                                )
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(Strings.cdMic)
                    }
                    .frame(maxWidth: .infinity)

                    RemoteRockerPill(
                        upHighlighted: false,
                        downHighlighted: false,
                        onUp: { onSendKey(.channelUp) },
                        onDown: { onSendKey(.channelDown) },
                        centerBadgeColor: RemoteTheme.surface,
                        upContent: {
                            Image(systemName: "chevron.up")
                                .font(.system(size: 20, weight: .semibold))
                        },
                        centerContent: {
                            HStack(spacing: 5) {
                                Image(systemName: "tv")
                                    .font(.system(size: 12))
                                    .foregroundColor(RemoteTheme.onSurfaceVariant)
                                Text("CH")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(RemoteTheme.onSurfaceVariant)
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 2)
                        },
                        downContent: {
                            Image(systemName: "chevron.down")
                                .font(.system(size: 20, weight: .semibold))
                        }
                    )
                    .frame(maxWidth: .infinity)
                }

                // Toggle bar: D-Pad / Touchpad
                if supportsTouchpad {
                    SegmentedTabSwitch(
                        leftTitle: Strings.modeDpad,
                        rightTitle: Strings.modeTouchpad,
                        isLeftSelected: !effectiveShowTouchpad && !showNumpad,
                        isRightSelected: effectiveShowTouchpad,
                        onSelectLeft: {
                            showTouchpad = false
                            showNumpad = false
                        },
                        onSelectRight: {
                            showTouchpad = true
                            showNumpad = false
                        }
                    )
                } else {
                    Button {
                        Haptics.tap()
                        showTouchpad = false
                        showNumpad = false
                    } label: {
                        HStack(spacing: 6) {
                            if !showNumpad {
                                Image(systemName: "checkmark")
                                    .font(.system(size: 12, weight: .bold))
                            }
                            Text(Strings.modeDpad)
                                .font(.subheadline.weight(.semibold))
                                .lineLimit(1)
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .contentShape(Rectangle())
                        .foregroundColor(!showNumpad ? RemoteTheme.onSecondaryContainer : RemoteTheme.onSurface)
                        .background(!showNumpad ? RemoteTheme.secondaryContainer : Color.clear)
                    }
                    .buttonStyle(.plain)
                    .frame(height: 40)
                    .background(RemoteTheme.background)
                    .clipShape(Capsule())
                    .overlay(
                        Capsule()
                            .stroke(Color(hex: 0x475569), lineWidth: 1)
                    )
                }

                // Center area
                if effectiveShowTouchpad {
                    TouchpadSurfaceView(
                        pointerReady: tvState.pointerSupported,
                        pointerTitle: Strings.touchpadMagicRemote,
                        sensitivity: touchpadSensitivity,
                        onMove: onMovePointer,
                        onClick: onClickPointer,
                        onScroll: onScrollPointer
                    )
                } else if showNumpad {
                    NumpadGridView(
                        onSendKey: onSendKey,
                        onChannelList: {
                            onSendKey(.channelList)
                            showNumpad = false
                            showTouchpad = false
                        },
                        onMoreParams: { showMoreParamsSheet = true }
                    )
                } else {
                    ClassicDPadGridView(onSendKey: onSendKey)
                }

                // Media transport bar
                HStack(spacing: 10) {
                    Button {
                        Haptics.tap()
                        onSendKey(.rewind)
                    } label: {
                        Image(systemName: "backward.fill")
                            .font(.system(size: 18))
                            .foregroundColor(RemoteTheme.onSurface)
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.secondaryContainer))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Strings.cdFastRewind)

                    let isActiveMedia = (mediaPlaybackState == .playing || mediaPlaybackState == .paused)
                    Button {
                        Haptics.tap()
                        onTogglePlayPause()
                    } label: {
                        Group {
                            switch mediaPlaybackState {
                            case .playing:
                                Image(systemName: "pause.fill")
                                    .font(.system(size: 18))
                            case .paused:
                                Image(systemName: "play.fill")
                                    .font(.system(size: 18))
                            case .idle:
                                HStack(spacing: 2) {
                                    Image(systemName: "play.fill").font(.system(size: 14))
                                    Image(systemName: "pause.fill").font(.system(size: 14))
                                }
                            }
                        }
                        .foregroundColor(isActiveMedia ? RemoteTheme.onPrimaryContainer : RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .background(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill(isActiveMedia ? RemoteTheme.primaryContainer : RemoteTheme.secondaryContainer)
                        )
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(mediaPlaybackState == .playing ? Strings.cdPause : Strings.cdPlay)

                    Button {
                        Haptics.tap()
                        onSendKey(.stop)
                    } label: {
                        Image(systemName: "stop.fill")
                            .font(.system(size: 18))
                            .foregroundColor(RemoteTheme.onSurface)
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.secondaryContainer))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Strings.cdStop)

                    Button {
                        Haptics.tap()
                        onSendKey(.fastForward)
                    } label: {
                        Image(systemName: "forward.fill")
                            .font(.system(size: 18))
                            .foregroundColor(RemoteTheme.onSurface)
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.secondaryContainer))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Strings.cdFastForward)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
        }
        .sheet(isPresented: $showInputsSheet) {
            InputsPickerSheet(
                inputs: tvState.inputs,
                foregroundAppId: tvState.foregroundAppId,
                onSelectLiveTv: {
                    showInputsSheet = false
                    onLaunchApp("com.webos.app.livetv")
                },
                onSelectInput: { inputId in
                    showInputsSheet = false
                    onSwitchInput(inputId)
                },
                onOpenTvPanel: {
                    showInputsSheet = false
                    showNumpad = false
                    showTouchpad = false
                    onLaunchApp("com.webos.app.homeconnect")
                },
                onDismiss: { showInputsSheet = false }
            )
        }
        .sheet(isPresented: $showMoreParamsSheet) {
            MoreParamsSheet(
                onSendKey: { key in
                    showMoreParamsSheet = false
                    showNumpad = false
                    showTouchpad = false
                    onSendKey(key)
                },
                onOpenSettings: {
                    showMoreParamsSheet = false
                    showNumpad = false
                    showTouchpad = false
                    if tvState.device?.platform == .lgWebOS {
                        onLaunchApp("com.palm.app.settings")
                    } else {
                        onSendKey(.menu)
                    }
                },
                onDismiss: { showMoreParamsSheet = false }
            )
        }
    }
}

private struct ClassicDPadGridView: View {
    let onSendKey: (RemoteKey) -> Void

    var body: some View {
        VStack(spacing: 10) {
            HStack(spacing: 10) {
                Button {
                    Haptics.tap()
                    onSendKey(.home)
                } label: {
                    Image(systemName: "house.fill")
                        .font(.system(size: 20))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 60)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdHome)

                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.up) }
                ) {
                    Image(systemName: "chevron.up")
                        .font(.system(size: 22, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 60)
                .accessibilityLabel(Strings.cdUp)

                Button {
                    Haptics.tap()
                    onSendKey(.menu)
                } label: {
                    Image(systemName: "gearshape.fill")
                        .font(.system(size: 20))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 60)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdSettings)
            }

            HStack(spacing: 10) {
                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.left) }
                ) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 22, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 70)
                .accessibilityLabel(Strings.cdLeft)

                Button {
                    Haptics.tap()
                    onSendKey(.ok)
                } label: {
                    Text("OK")
                        .font(.title3.weight(.bold))
                        .foregroundColor(RemoteTheme.onPrimary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 70)
                        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(RemoteTheme.primary))
                }
                .buttonStyle(.plain)

                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.right) }
                ) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 22, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 70)
                .accessibilityLabel(Strings.cdRight)
            }

            HStack(spacing: 10) {
                Button {
                    Haptics.tap()
                    onSendKey(.exit)
                } label: {
                    Text("EXIT")
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 60)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdExit)

                RepeatableTonalButton(
                    containerColor: RemoteTheme.surfaceVariant,
                    cornerRadius: 18,
                    onTrigger: { onSendKey(.down) }
                ) {
                    Image(systemName: "chevron.down")
                        .font(.system(size: 22, weight: .semibold))
                }
                .frame(maxWidth: .infinity)
                .frame(height: 60)
                .accessibilityLabel(Strings.cdDown)

                Button {
                    Haptics.tap()
                    onSendKey(.back)
                } label: {
                    Image(systemName: "arrow.uturn.backward")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 60)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdBack)
            }
        }
    }
}

private struct NumpadGridView: View {
    let onSendKey: (RemoteKey) -> Void
    let onChannelList: () -> Void
    let onMoreParams: () -> Void

    private let rows: [[(Int, RemoteKey)]] = [
        [(1, .num1), (2, .num2), (3, .num3)],
        [(4, .num4), (5, .num5), (6, .num6)],
        [(7, .num7), (8, .num8), (9, .num9)]
    ]

    var body: some View {
        VStack(spacing: 8) {
            ForEach(0..<rows.count, id: \.self) { rowIdx in
                HStack(spacing: 8) {
                    ForEach(rows[rowIdx], id: \.0) { digit, key in
                        Button {
                            Haptics.tap()
                            onSendKey(key)
                        } label: {
                            Text("\(digit)")
                                .font(.title3.weight(.semibold))
                                .foregroundColor(RemoteTheme.onSurface)
                                .frame(maxWidth: .infinity)
                                .frame(height: 52)
                                .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.secondaryContainer))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            HStack(spacing: 8) {
                Button {
                    Haptics.tap()
                    onChannelList()
                } label: {
                    Text("List")
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 52)
                        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)

                Button {
                    Haptics.tap()
                    onSendKey(.num0)
                } label: {
                    Text("0")
                        .font(.title3.weight(.semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 52)
                        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)

                Button {
                    Haptics.tap()
                    onMoreParams()
                } label: {
                    Text("...")
                        .font(.title3.weight(.bold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .frame(height: 52)
                        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
            }
        }
    }
}

private struct RemoteRockerPill<UpContent: View, CenterContent: View, DownContent: View>: View {
    let upHighlighted: Bool
    let downHighlighted: Bool
    let onUp: () -> Void
    let onDown: () -> Void
    let centerBadgeColor: Color
    @ViewBuilder let upContent: () -> UpContent
    @ViewBuilder let centerContent: () -> CenterContent
    @ViewBuilder let downContent: () -> DownContent

    var body: some View {
        VStack(spacing: 0) {
            RepeatableTonalButton(
                isHighlighted: upHighlighted,
                containerColor: RemoteTheme.surfaceVariant,
                cornerRadius: 14,
                onTrigger: onUp,
                content: upContent
            )
            .frame(height: 46)

            centerContent()
                .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(centerBadgeColor))
                .frame(height: 26)

            RepeatableTonalButton(
                isHighlighted: downHighlighted,
                containerColor: RemoteTheme.surfaceVariant,
                cornerRadius: 14,
                onTrigger: onDown,
                content: downContent
            )
            .frame(height: 46)
        }
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(RemoteTheme.surfaceVariant))
    }
}

private struct InputsPickerSheet: View {
    let inputs: [TvInput]
    let foregroundAppId: String?
    let onSelectLiveTv: () -> Void
    let onSelectInput: (String) -> Void
    let onOpenTvPanel: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 8) {
                    let liveActive = (foregroundAppId == "com.webos.app.livetv")
                    inputRow(title: Strings.smartHubLiveTv, active: liveActive, action: onSelectLiveTv)
                    ForEach(inputs) { input in
                        let isActive = (input.appId != nil && input.appId == foregroundAppId)
                        inputRow(title: input.label, active: isActive) {
                            onSelectInput(input.id)
                        }
                    }
                }
                .padding(16)
            }
            .background(RemoteTheme.background)
            .navigationTitle(Strings.inputsDialogTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(Strings.actionClose, action: onDismiss)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.inputsOpenTvPanel, action: onOpenTvPanel)
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func inputRow(title: String, active: Bool, action: @escaping () -> Void) -> some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            HStack {
                Text(title)
                    .font(.body.weight(active ? .bold : .regular))
                    .foregroundColor(RemoteTheme.onSurface)
                Spacer()
                if active {
                    Image(systemName: "checkmark")
                        .foregroundColor(RemoteTheme.primary)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(active ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
            )
        }
        .buttonStyle(.plain)
    }
}

private struct MoreParamsSheet: View {
    let onSendKey: (RemoteKey) -> Void
    let onOpenSettings: () -> Void
    let onDismiss: () -> Void

    private var actions: [(String, RemoteKey)] {
        [
            (Strings.paramInfo, .info),
            (Strings.paramGuide, .guide),
            (Strings.paramSubtitles, .subtitles),
            (Strings.paramAudioTrack, .audioTrack)
        ]
    }

    private let colorButtons: [(Color, RemoteKey)] = [
        (Color(hex: 0xEF4444), .red),
        (Color(hex: 0x22C55E), .green),
        (Color(hex: 0xEAB308), .yellow),
        (Color(hex: 0x3B82F6), .blue)
    ]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 8) {
                    ForEach(actions, id: \.0) { label, key in
                        Button {
                            Haptics.tap()
                            onSendKey(key)
                        } label: {
                            Text(label)
                                .font(.body)
                                .foregroundColor(RemoteTheme.onSurface)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 12)
                                .background(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .fill(RemoteTheme.surfaceVariant)
                                )
                        }
                        .buttonStyle(.plain)
                    }

                    Button {
                        Haptics.tap()
                        onOpenSettings()
                    } label: {
                        Text(Strings.paramAllTvSettings)
                            .font(.body)
                            .foregroundColor(RemoteTheme.onSurface)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 12)
                            .background(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .fill(RemoteTheme.surfaceVariant)
                            )
                    }
                    .buttonStyle(.plain)

                    HStack(spacing: 8) {
                        ForEach(0..<colorButtons.count, id: \.self) { idx in
                            let (btnColor, key) = colorButtons[idx]
                            Button {
                                Haptics.tap()
                                onSendKey(key)
                            } label: {
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .fill(btnColor)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 36)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.top, 4)
                }
                .padding(16)
            }
            .background(RemoteTheme.background)
            .navigationTitle(Strings.moreParamsTitle)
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
