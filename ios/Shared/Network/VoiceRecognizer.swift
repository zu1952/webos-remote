import AVFoundation
import Foundation
import Speech

@MainActor
final class VoiceRecognizer: ObservableObject {
    @Published var isListening: Bool = false
    @Published var transcript: String = ""
    @Published var errorMessage: String? = nil

    private var audioEngine: AVAudioEngine?
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest?
    private var recognitionTask: SFSpeechRecognitionTask?
    private var silenceTimer: Timer?
    private var startTask: Task<Void, Never>?
    private var sessionGeneration: UInt64 = 0
    private var isAudioSessionActive: Bool = false
    private var onFinalResult: ((String) -> Void)?

    func startListening(onResult: @escaping (String) -> Void) {
        stopListening(deliverResult: false)
        transcript = ""
        errorMessage = nil
        onFinalResult = onResult

        sessionGeneration &+= 1
        let gen = sessionGeneration
        startTask = Task { @MainActor [weak self] in
            guard let self, !Task.isCancelled, self.sessionGeneration == gen else { return }

            let speechStatus = await self.requestSpeechAuthorization()
            guard !Task.isCancelled, self.sessionGeneration == gen else { return }
            guard speechStatus == .authorized else {
                self.errorMessage = AppLocaleManager.tr(
                    ru: "Разрешите распознавание речи в Настройках iPhone",
                    en: "Allow Speech Recognition in iPhone Settings",
                    kk: "iPhone баптауларында сөзді тануға рұқсат беріңіз",
                    ky: "iPhone жөндөөлөрүнөн үн таанууга уруксат бериңиз",
                    uz: "iPhone sozlamalarida nutqni tanişga ruxsat bering"
                )
                return
            }

            let micGranted = await self.requestMicrophonePermission()
            guard !Task.isCancelled, self.sessionGeneration == gen else { return }
            guard micGranted else {
                self.errorMessage = AppLocaleManager.tr(
                    ru: "Разрешите доступ к микрофону в Настройках iPhone",
                    en: "Allow Microphone access in iPhone Settings",
                    kk: "iPhone баптауларында микрофонға рұқсат беріңіз",
                    ky: "iPhone жөндөөлөрүнөн микрофонго уруксат бериңиз",
                    uz: "iPhone sozlamalarida mikrofonga ruxsat bering"
                )
                return
            }

            self.beginRecognitionSession(generation: gen)
        }
    }

    func stopListening(deliverResult: Bool = true) {
        sessionGeneration &+= 1
        startTask?.cancel()
        startTask = nil

        silenceTimer?.invalidate()
        silenceTimer = nil

        if let engine = audioEngine {
            if engine.isRunning {
                engine.stop()
            }
            engine.inputNode.removeTap(onBus: 0)
        }
        audioEngine = nil

        recognitionRequest?.endAudio()
        recognitionRequest = nil

        recognitionTask?.cancel()
        recognitionTask = nil

        if isAudioSessionActive {
            isAudioSessionActive = false
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }

        let wasListening = isListening
        isListening = false

        let text = transcript.trimmingCharacters(in: .whitespacesAndNewlines)
        let callback = onFinalResult
        onFinalResult = nil

        if deliverResult && wasListening && !text.isEmpty {
            callback?(text)
        }
    }

    private func resolveAvailableRecognizer() -> SFSpeechRecognizer? {
        var candidates: [Locale] = [Locale(identifier: AppLocaleManager.speechRecognitionLocale())]
        let tag = AppLocaleManager.effectiveTag()
        if tag == "kk" || tag == "ky" || tag == "uz" || tag == "ru" {
            candidates.append(Locale(identifier: "ru-RU"))
        }
        candidates.append(Locale.current)
        candidates.append(Locale(identifier: "en-US"))

        var seenIds = Set<String>()
        for locale in candidates {
            guard seenIds.insert(locale.identifier).inserted else { continue }
            if let candidate = SFSpeechRecognizer(locale: locale), candidate.isAvailable {
                return candidate
            }
        }
        return nil
    }

    private func beginRecognitionSession(generation: UInt64) {
        guard sessionGeneration == generation else { return }
        guard let recognizer = resolveAvailableRecognizer() else {
            errorMessage = AppLocaleManager.tr(
                ru: "Голосовой ввод сейчас недоступен",
                en: "Voice input is currently unavailable",
                kk: "Дауыспен енгізу қазір қолжетімсіз",
                ky: "Үн менен киргизүү азыр жеткиликсиз",
                uz: "Ovozli kiritiş hozir mavjud emas"
            )
            return
        }

        let audioSession = AVAudioSession.sharedInstance()
        do {
            try audioSession.setCategory(.record, mode: .measurement, options: .duckOthers)
            try audioSession.setActive(true, options: .notifyOthersOnDeactivation)
            isAudioSessionActive = true

            let engine = AVAudioEngine()
            let request = SFSpeechAudioBufferRecognitionRequest()
            request.shouldReportPartialResults = true

            let inputNode = engine.inputNode
            let recordingFormat = inputNode.outputFormat(forBus: 0)
            guard recordingFormat.sampleRate > 0, recordingFormat.channelCount > 0 else {
                isAudioSessionActive = false
                try? audioSession.setActive(false, options: .notifyOthersOnDeactivation)
                isListening = false
                errorMessage = AppLocaleManager.tr(
                    ru: "Микрофон сейчас недоступен. Проверьте аудиоустройство и повторите.",
                    en: "Microphone audio format is currently unavailable. Check your audio route and retry.",
                    kk: "Микрофон қазір қолжетімсіз. Аудио құрылғыны тексеріп, қайта көріңіз.",
                    ky: "Микрофон азыр жеткиликсиз. Аудио түзмөгүн текшерип, кайра аракет кылыңыз.",
                    uz: "Mikrofon hozir mavjud emas. Audio qurilmani tekşirib, qayta urinib köring."
                )
                return
            }

            inputNode.installTap(onBus: 0, bufferSize: 1024, format: recordingFormat) { buffer, _ in
                request.append(buffer)
            }

            engine.prepare()
            try engine.start()

            self.audioEngine = engine
            self.recognitionRequest = request
            self.isListening = true

            self.recognitionTask = recognizer.recognitionTask(with: request) { [weak self] result, error in
                Task { @MainActor [weak self] in
                    guard let self, self.sessionGeneration == generation else { return }
                    if let result {
                        self.transcript = result.bestTranscription.formattedString
                        self.resetSilenceTimer()
                        if result.isFinal {
                            self.stopListening(deliverResult: true)
                        }
                    } else if error != nil {
                        if self.isListening {
                            self.stopListening(deliverResult: true)
                        }
                    }
                }
            }
        } catch {
            if isAudioSessionActive {
                isAudioSessionActive = false
                try? audioSession.setActive(false, options: .notifyOthersOnDeactivation)
            }
            isListening = false
            errorMessage = AppLocaleManager.tr(
                ru: "Не удалось запустить голосовой ввод. Повторите попытку.",
                en: "Could not start voice input. Please try again.",
                kk: "Дауыспен енгізуді іске қосу мүмкін болмады. Қайта көріңіз.",
                ky: "Үн менен киргизүүнү иштетүү мүмкүн болгон жок. Кайра аракет кылыңыз.",
                uz: "Ovozli kiritişni işga tuşirib bölmadi. Qayta urinib köring."
            )
        }
    }

    private func resetSilenceTimer() {
        silenceTimer?.invalidate()
        silenceTimer = Timer.scheduledTimer(withTimeInterval: 1.8, repeats: false) { [weak self] _ in
            Task { @MainActor [weak self] in
                guard let self, self.isListening else { return }
                let clean = self.transcript.trimmingCharacters(in: .whitespacesAndNewlines)
                if !clean.isEmpty {
                    self.stopListening(deliverResult: true)
                }
            }
        }
    }

    private func requestSpeechAuthorization() async -> SFSpeechRecognizerAuthorizationStatus {
        await withCheckedContinuation { continuation in
            SFSpeechRecognizer.requestAuthorization { status in
                continuation.resume(returning: status)
            }
        }
    }

    private func requestMicrophonePermission() async -> Bool {
        await withCheckedContinuation { continuation in
            AVAudioSession.sharedInstance().requestRecordPermission { granted in
                continuation.resume(returning: granted)
            }
        }
    }
}
