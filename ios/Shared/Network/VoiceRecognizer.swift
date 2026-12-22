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
                    fr: "Autorisez la reconnaissance vocale dans les Réglages de l'iPhone",
                    es: "Permite el reconocimiento de voz en Ajustes del iPhone",
                    de: "Spracherkennung in den iPhone-Einstellungen erlauben",
                    ar: "اسمح بالتعرّف على الصوت في إعدادات iPhone",
                    zhHant: "請在 iPhone 設定中允許語音辨識",
                    ko: "iPhone 설정에서 음성 인식을 허용하세요",
                    ja: "iPhone の設定で音声認識を許可してください"
                )
                return
            }

            let micGranted = await self.requestMicrophonePermission()
            guard !Task.isCancelled, self.sessionGeneration == gen else { return }
            guard micGranted else {
                self.errorMessage = AppLocaleManager.tr(
                    ru: "Разрешите доступ к микрофону в Настройках iPhone",
                    en: "Allow Microphone access in iPhone Settings",
                    fr: "Autorisez l'accès au microphone dans les Réglages de l'iPhone",
                    es: "Permite el acceso al micrófono en Ajustes del iPhone",
                    de: "Mikrofonzugriff in den iPhone-Einstellungen erlauben",
                    ar: "اسمح بالوصول إلى الميكروفون في إعدادات iPhone",
                    zhHant: "請在 iPhone 設定中允許使用麥克風",
                    ko: "iPhone 설정에서 마이크 접근을 허용하세요",
                    ja: "iPhone の設定でマイクへのアクセスを許可してください"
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
        if tag == "ru" {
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
                fr: "La saisie vocale est actuellement indisponible",
                es: "La entrada de voz no está disponible en este momento",
                de: "Spracheingabe ist derzeit nicht verfügbar",
                ar: "الإدخال الصوتي غير متاح حالياً",
                zhHant: "目前無法使用語音輸入",
                ko: "현재 음성 입력을 사용할 수 없습니다",
                ja: "現在、音声入力は利用できません"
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
                    fr: "Le microphone est actuellement indisponible. Vérifiez la sortie audio et réessayez.",
                    es: "El micrófono no está disponible. Revisa la ruta de audio e inténtalo de nuevo.",
                    de: "Mikrofon derzeit nicht verfügbar. Prüfe das Audiogerät und versuche es erneut.",
                    ar: "الميكروفون غير متاح حالياً. تحقق من جهاز الصوت وأعد المحاولة.",
                    zhHant: "目前無法使用麥克風。請檢查音訊裝置後重試。",
                    ko: "현재 마이크를 사용할 수 없습니다. 오디오 장치를 확인하고 다시 시도하세요.",
                    ja: "現在マイクは利用できません。オーディオ機器を確認して再試行してください。"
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
                fr: "Impossible de démarrer la saisie vocale. Veuillez réessayer.",
                es: "No se pudo iniciar la entrada de voz. Inténtalo de nuevo.",
                de: "Spracheingabe konnte nicht gestartet werden. Bitte erneut versuchen.",
                ar: "تعذر بدء الإدخال الصوتي. يرجى المحاولة مرة أخرى.",
                zhHant: "無法啟動語音輸入，請再試一次。",
                ko: "음성 입력을 시작할 수 없습니다. 다시 시도하세요.",
                ja: "音声入力を開始できませんでした。もう一度お試しください。"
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
