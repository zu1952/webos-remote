import SwiftUI

struct VoiceInputSheet: View {
    @StateObject private var recognizer = VoiceRecognizer()
    let onResult: (String) -> Void
    let onFallbackKeyboard: () -> Void
    let onDismiss: () -> Void

    @State private var pulse = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 20) {
                Spacer()

                ZStack {
                    Circle()
                        .fill(RemoteTheme.primary.opacity(recognizer.isListening ? (pulse ? 0.30 : 0.14) : 0.10))
                        .frame(width: 112, height: 112)

                    Circle()
                        .fill(RemoteTheme.primaryContainer)
                        .frame(width: 76, height: 76)

                    Image(systemName: recognizer.isListening ? "mic.fill" : "mic.slash.fill")
                        .font(.system(size: 30, weight: .semibold))
                        .foregroundColor(RemoteTheme.primary)
                }
                .onTapGesture {
                    if recognizer.isListening {
                        recognizer.stopListening(deliverResult: true)
                    } else {
                        start()
                    }
                }

                Text(Strings.voicePrompt)
                    .font(.headline)
                    .foregroundColor(RemoteTheme.onSurface)

                if let error = recognizer.errorMessage {
                    Text(error)
                        .font(.caption)
                        .foregroundColor(RemoteTheme.error)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 16)

                    Button {
                        recognizer.stopListening(deliverResult: false)
                        onFallbackKeyboard()
                    } label: {
                        Text(Strings.keyboardDialogTitle)
                            .font(.subheadline.weight(.semibold))
                            .padding(.horizontal, 16)
                            .padding(.vertical, 10)
                            .background(RoundedRectangle(cornerRadius: 12).fill(RemoteTheme.secondaryContainer))
                            .foregroundColor(RemoteTheme.onSurface)
                    }
                    .buttonStyle(.plain)
                } else {
                    Text(recognizer.transcript.isEmpty ? "..." : recognizer.transcript)
                        .font(.body)
                        .foregroundColor(recognizer.transcript.isEmpty ? RemoteTheme.onSurfaceVariant : RemoteTheme.onSurface)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 20)
                }

                Spacer()

                HStack(spacing: 12) {
                    Button {
                        recognizer.stopListening(deliverResult: false)
                        onDismiss()
                    } label: {
                        Text(Strings.actionCancel)
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .background(RoundedRectangle(cornerRadius: 12).fill(RemoteTheme.surfaceVariant))
                            .foregroundColor(RemoteTheme.onSurface)
                    }
                    .buttonStyle(.plain)

                    let cleanTranscript = recognizer.transcript.trimmingCharacters(in: .whitespacesAndNewlines)
                    Button {
                        let text = recognizer.transcript.trimmingCharacters(in: .whitespacesAndNewlines)
                        recognizer.stopListening(deliverResult: false)
                        if !text.isEmpty {
                            onResult(text)
                        } else {
                            onDismiss()
                        }
                    } label: {
                        Text(Strings.actionSend)
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .background(RoundedRectangle(cornerRadius: 12).fill(RemoteTheme.primary))
                            .foregroundColor(RemoteTheme.onPrimary)
                            .opacity(cleanTranscript.isEmpty ? 0.45 : 1.0)
                    }
                    .buttonStyle(.plain)
                    .disabled(cleanTranscript.isEmpty)
                }
            }
            .padding(20)
            .background(RemoteTheme.background)
            .navigationTitle(Strings.cdMic)
            .navigationBarTitleDisplayMode(.inline)
        }
        .preferredColorScheme(.dark)
        .onAppear {
            withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) {
                pulse = true
            }
            start()
        }
        .onDisappear {
            recognizer.stopListening(deliverResult: false)
        }
    }

    private func start() {
        recognizer.startListening { spoken in
            onResult(spoken)
        }
    }
}
