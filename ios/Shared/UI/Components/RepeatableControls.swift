import SwiftUI

struct RepeatableTonalButton<Content: View>: View {
    let isHighlighted: Bool
    let containerColor: Color
    let contentColor: Color
    let cornerRadius: CGFloat
    let initialDelaySeconds: Double
    let repeatIntervalSeconds: Double
    let onTrigger: () -> Void
    @ViewBuilder let content: () -> Content

    init(
        isHighlighted: Bool = false,
        containerColor: Color = RemoteTheme.surfaceVariant,
        contentColor: Color = RemoteTheme.onSurface,
        cornerRadius: CGFloat = 14,
        initialDelaySeconds: Double = 0.35,
        repeatIntervalSeconds: Double = 0.13,
        onTrigger: @escaping () -> Void,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.isHighlighted = isHighlighted
        self.containerColor = containerColor
        self.contentColor = contentColor
        self.cornerRadius = cornerRadius
        self.initialDelaySeconds = initialDelaySeconds
        self.repeatIntervalSeconds = repeatIntervalSeconds
        self.onTrigger = onTrigger
        self.content = content
    }

    var body: some View {
        Button(action: {}) {
            content()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(
            RepeatablePressButtonStyle(
                isHighlighted: isHighlighted,
                containerColor: containerColor,
                contentColor: contentColor,
                cornerRadius: cornerRadius,
                initialDelaySeconds: initialDelaySeconds,
                repeatIntervalSeconds: repeatIntervalSeconds,
                onTrigger: onTrigger
            )
        )
    }
}

private struct RepeatablePressButtonStyle: ButtonStyle {
    let isHighlighted: Bool
    let containerColor: Color
    let contentColor: Color
    let cornerRadius: CGFloat
    let initialDelaySeconds: Double
    let repeatIntervalSeconds: Double
    let onTrigger: () -> Void

    func makeBody(configuration: Configuration) -> some View {
        RepeatablePressBody(
            configuration: configuration,
            isHighlighted: isHighlighted,
            containerColor: containerColor,
            contentColor: contentColor,
            cornerRadius: cornerRadius,
            initialDelaySeconds: initialDelaySeconds,
            repeatIntervalSeconds: repeatIntervalSeconds,
            onTrigger: onTrigger
        )
    }

    private struct RepeatablePressBody: View {
        let configuration: Configuration
        let isHighlighted: Bool
        let containerColor: Color
        let contentColor: Color
        let cornerRadius: CGFloat
        let initialDelaySeconds: Double
        let repeatIntervalSeconds: Double
        let onTrigger: () -> Void

        @State private var repeatTask: Task<Void, Never>?

        var body: some View {
            let active = configuration.isPressed || isHighlighted
            configuration.label
                .foregroundColor(active ? RemoteTheme.onPrimaryContainer : contentColor)
                .background(
                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                        .fill(active ? RemoteTheme.primaryContainer : containerColor)
                )
                .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
                .animation(.easeOut(duration: 0.12), value: active)
                .onChange(of: configuration.isPressed) { pressed in
                    if pressed {
                        Haptics.tap()
                        onTrigger()
                        repeatTask?.cancel()
                        repeatTask = Task {
                            let initNs = UInt64(initialDelaySeconds * 1_000_000_000)
                            let stepNs = UInt64(repeatIntervalSeconds * 1_000_000_000)
                            try? await Task.sleep(nanoseconds: initNs)
                            while !Task.isCancelled {
                                await MainActor.run {
                                    Haptics.tap()
                                    onTrigger()
                                }
                                try? await Task.sleep(nanoseconds: stepNs)
                            }
                        }
                    } else {
                        repeatTask?.cancel()
                        repeatTask = nil
                    }
                }
                .onDisappear {
                    repeatTask?.cancel()
                    repeatTask = nil
                }
        }
    }
}

struct SlashDualIconContent: View {
    let primarySystemName: String
    let secondarySystemName: String
    let primaryTint: Color
    let secondaryTint: Color
    let slashColor: Color

    var body: some View {
        GeometryReader { geo in
            ZStack {
                Image(systemName: primarySystemName)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(primaryTint)
                    .position(x: geo.size.width * 0.30, y: geo.size.height * 0.32)

                Path { path in
                    path.move(to: CGPoint(x: geo.size.width * 0.64, y: geo.size.height * 0.30))
                    path.addLine(to: CGPoint(x: geo.size.width * 0.36, y: geo.size.height * 0.72))
                }
                .stroke(slashColor, style: StrokeStyle(lineWidth: 1.6, lineCap: .round))

                Image(systemName: secondarySystemName)
                    .font(.system(size: 11, weight: .medium))
                    .foregroundColor(secondaryTint)
                    .position(x: geo.size.width * 0.72, y: geo.size.height * 0.72)
            }
        }
    }
}

struct DualInputModeButton: View {
    let activeMode: SearchInputMode
    let onShortPress: () -> Void
    let onLongPressSwitch: (SearchInputMode) -> Void

    var body: some View {
        let isVoicePrimary = (activeMode == .voice)
        let primaryIcon = isVoicePrimary ? "mic.fill" : "keyboard"
        let secondaryIcon = isVoicePrimary ? "keyboard" : "mic.fill"

        RoundedRectangle(cornerRadius: 14, style: .continuous)
            .fill(RemoteTheme.secondaryContainer)
            .frame(width: 48, height: 48)
            .overlay(
                SlashDualIconContent(
                    primarySystemName: primaryIcon,
                    secondarySystemName: secondaryIcon,
                    primaryTint: RemoteTheme.primary,
                    secondaryTint: RemoteTheme.onSecondaryContainer.opacity(0.72),
                    slashColor: RemoteTheme.onSecondaryContainer.opacity(0.45)
                )
            )
            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .onTapGesture {
                Haptics.tap()
                onShortPress()
            }
            .onLongPressGesture(minimumDuration: 0.45) {
                Haptics.longPress()
                let next: SearchInputMode = isVoicePrimary ? .keyboard : .voice
                onLongPressSwitch(next)
            }
            .accessibilityLabel(isVoicePrimary ? Strings.cdVoiceHoldKeyboard : Strings.cdKeyboardHoldVoice)
    }
}
