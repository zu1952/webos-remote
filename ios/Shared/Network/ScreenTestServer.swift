import Foundation
import Network

enum ScreenTestPattern: String, CaseIterable {
    case deadPixelsRed = "red"
    case deadPixelsGreen = "green"
    case deadPixelsBlue = "blue"
    case deadPixelsWhite = "white"
    case deadPixelsBlack = "black"
    case uniformityGray = "gray"
    case contrastCalibration = "calibration"

    var key: String { rawValue }

    static let solidFillOrder: [ScreenTestPattern] = [
        .deadPixelsRed,
        .deadPixelsGreen,
        .deadPixelsBlue,
        .deadPixelsWhite,
        .deadPixelsBlack,
        .uniformityGray
    ]

    static func fromKey(_ raw: String?) -> ScreenTestPattern {
        let clean = raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? ""
        return allCases.first { $0.key == clean } ?? .contrastCalibration
    }

    static func stepSolidFill(current: ScreenTestPattern, delta: Int) -> ScreenTestPattern {
        guard let idx = solidFillOrder.firstIndex(of: current) else {
            return delta >= 0 ? solidFillOrder[0] : solidFillOrder[solidFillOrder.count - 1]
        }
        let count = solidFillOrder.count
        let nextIdx = ((idx + delta) % count + count) % count
        return solidFillOrder[nextIdx]
    }
}

final class ScreenTestServer {
    private let queue = DispatchQueue(label: "net.screentest.server")
    private let lock = NSLock()
    private var listener: NWListener?
    private var boundPort: UInt16?
    private var isStarting: Bool = false
    private var pendingStartCompletions: [(UInt16?) -> Void] = []

    private let patternLock = NSLock()
    private var activePattern: ScreenTestPattern = .contrastCalibration
    private var stateRevision: Int64 = 0

    func startAndBuildUrl(pattern: ScreenTestPattern) async -> String? {
        setPattern(pattern)
        guard let localIp = NetworkDiagnostics.findLocalIpv4() else { return nil }
        guard let port = await ensureStarted() else { return nil }
        let nonce = Int64(Date().timeIntervalSince1970 * 1000)
        return "http://\(localIp):\(port)/?pattern=\(pattern.key)&ts=\(nonce)"
    }

    @discardableResult
    func setPattern(_ pattern: ScreenTestPattern) -> Int64 {
        patternLock.lock()
        activePattern = pattern
        stateRevision += 1
        let rev = stateRevision
        patternLock.unlock()
        return rev
    }

    func currentPattern() -> ScreenTestPattern {
        patternLock.lock()
        let pattern = activePattern
        patternLock.unlock()
        return pattern
    }

    func buildStateJson() -> String {
        patternLock.lock()
        let pattern = activePattern
        let rev = stateRevision
        patternLock.unlock()
        return "{\"pattern\":\"\(pattern.key)\",\"rev\":\(rev)}"
    }

    func stop() {
        lock.lock()
        let active = listener
        listener = nil
        boundPort = nil
        isStarting = false
        let waiting = pendingStartCompletions
        pendingStartCompletions.removeAll()
        lock.unlock()
        active?.cancel()
        for completion in waiting {
            completion(nil)
        }
    }

    private func ensureStarted() async -> UInt16? {
        await withCheckedContinuation { continuation in
            lock.lock()
            if let existing = listener, existing.state == .ready, let port = boundPort {
                lock.unlock()
                continuation.resume(returning: port)
                return
            }

            pendingStartCompletions.append { port in
                continuation.resume(returning: port)
            }

            if isStarting {
                lock.unlock()
                return
            }

            let existingListener = listener
            listener = nil
            boundPort = nil
            isStarting = true
            lock.unlock()
            existingListener?.cancel()

            guard let newListener = try? NWListener(using: .tcp, on: .any) else {
                lock.lock()
                self.isStarting = false
                let waiting = self.pendingStartCompletions
                self.pendingStartCompletions.removeAll()
                lock.unlock()
                for cb in waiting { cb(nil) }
                return
            }

            lock.lock()
            self.listener = newListener
            lock.unlock()

            func finishAll(_ port: UInt16?, cancelListenerIfFailed: Bool = false) {
                self.lock.lock()
                let isCurrent = (self.listener === newListener)
                if port != nil && isCurrent {
                    self.boundPort = port
                } else if port == nil && isCurrent {
                    self.listener = nil
                    self.boundPort = nil
                }
                if isCurrent {
                    self.isStarting = false
                }
                let waiting = self.pendingStartCompletions
                self.pendingStartCompletions.removeAll()
                self.lock.unlock()
                if cancelListenerIfFailed && port == nil {
                    newListener.cancel()
                }
                for cb in waiting {
                    cb(port)
                }
            }

            newListener.stateUpdateHandler = { [weak self] state in
                guard self != nil else { return }
                switch state {
                case .ready:
                    finishAll(newListener.port?.rawValue)
                case .failed, .cancelled:
                    finishAll(nil)
                default:
                    break
                }
            }

            newListener.newConnectionHandler = { [weak self] connection in
                self?.handleClient(connection)
            }

            newListener.start(queue: queue)

            queue.asyncAfter(deadline: .now() + 2.5) { [weak self] in
                guard let self else { return }
                self.lock.lock()
                let stillStarting = self.isStarting && (self.listener === newListener) && self.boundPort == nil
                self.lock.unlock()
                if stillStarting {
                    finishAll(nil, cancelListenerIfFailed: true)
                }
            }
        }
    }

    private func handleClient(_ connection: NWConnection) {
        let clientQueue = DispatchQueue(label: "net.screentest.client.\(UUID().uuidString)")
        let timeoutWork = DispatchWorkItem {
            connection.cancel()
        }
        clientQueue.asyncAfter(deadline: .now() + 2.5, execute: timeoutWork)

        connection.start(queue: clientQueue)
        connection.receive(minimumIncompleteLength: 1, maximumLength: 4096) { [weak self] data, _, _, _ in
            guard let self else {
                timeoutWork.cancel()
                connection.cancel()
                return
            }
            let reqText = data.flatMap { String(data: $0, encoding: .utf8) } ?? ""
            let requestLine = reqText.components(separatedBy: .newlines).first ?? ""
            let path = Self.extractPathFromRequestLine(requestLine)
            let response: Data
            if path == "/favicon.ico" {
                let header =
                    "HTTP/1.1 204 No Content\r\n" +
                    "Content-Length: 0\r\n" +
                    "Connection: close\r\n\r\n"
                response = Data(header.utf8)
            } else if path == "/state" {
                let jsonData = Data(self.buildStateJson().utf8)
                let header =
                    "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: application/json; charset=utf-8\r\n" +
                    "Content-Length: \(jsonData.count)\r\n" +
                    "Cache-Control: no-store, max-age=0\r\n" +
                    "Connection: close\r\n\r\n"
                var buf = Data(header.utf8)
                buf.append(jsonData)
                response = buf
            } else {
                let patternKey = Self.extractPatternFromRequestLine(requestLine)
                let initialPattern: ScreenTestPattern = if let patternKey, !patternKey.isEmpty {
                    ScreenTestPattern.fromKey(patternKey)
                } else {
                    self.currentPattern()
                }
                let html = Self.buildHtmlPage(pattern: initialPattern)
                let htmlData = Data(html.utf8)
                let header =
                    "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: text/html; charset=utf-8\r\n" +
                    "Content-Length: \(htmlData.count)\r\n" +
                    "Cache-Control: no-store, max-age=0\r\n" +
                    "Connection: close\r\n\r\n"
                var buf = Data(header.utf8)
                buf.append(htmlData)
                response = buf
            }

            connection.send(content: response, completion: .contentProcessed { _ in
                timeoutWork.cancel()
                connection.cancel()
            })
        }
    }

    static func extractPathFromRequestLine(_ requestLine: String) -> String {
        let parts = requestLine.split(separator: " ", omittingEmptySubsequences: false)
        guard parts.count >= 2 else { return "/" }
        let target = String(parts[1])
        let path = target.split(separator: "?", maxSplits: 1, omittingEmptySubsequences: false).first.map(String.init) ?? "/"
        return path.isEmpty ? "/" : path
    }

    static func extractPatternFromRequestLine(_ requestLine: String) -> String? {
        let parts = requestLine.split(separator: " ", omittingEmptySubsequences: false)
        guard parts.count >= 2 else { return nil }
        let target = String(parts[1])
        guard let qIdx = target.firstIndex(of: "?") else { return nil }
        let query = target[target.index(after: qIdx)...]
        guard !query.isEmpty else { return nil }
        for param in query.split(separator: "&") {
            let kv = param.split(separator: "=", maxSplits: 1, omittingEmptySubsequences: false)
            if kv.count == 2 && kv[0] == "pattern" {
                return String(kv[1])
            }
        }
        return nil
    }

    private static func escapeJsString(_ raw: String) -> String {
        raw
            .replacingOccurrences(of: "\\", with: "\\\\")
            .replacingOccurrences(of: "'", with: "\\'")
            .replacingOccurrences(of: "\"", with: "\\\"")
            .replacingOccurrences(of: "\n", with: "\\n")
            .replacingOccurrences(of: "\r", with: "\\r")
            .replacingOccurrences(of: "<", with: "\\u003C")
    }

    private static func escapeHtml(_ raw: String) -> String {
        raw
            .replacingOccurrences(of: "&", with: "&amp;")
            .replacingOccurrences(of: "<", with: "&lt;")
            .replacingOccurrences(of: ">", with: "&gt;")
            .replacingOccurrences(of: "\"", with: "&quot;")
    }

    static func buildHtmlPage(pattern: ScreenTestPattern) -> String {
        let initialKey = pattern.key
        let lang = AppLocaleManager.effectiveTag()
        let dirAttr = lang.hasPrefix("ar") ? " dir=\"rtl\"" : ""
        let pageTitle = escapeHtml(
            AppLocaleManager.tr(
                ru: "Тест экрана и калибровка Smart TV",
                en: "Smart TV Screen Test & Calibration",
                fr: "Test d'écran et calibrage Smart TV",
                es: "Prueba de pantalla y calibración Smart TV",
                de: "Smart-TV-Bildschirmtest & Kalibrierung",
                ar: "اختبار الشاشة ومعايرة Smart TV",
                zhHant: "智慧電視螢幕測試與校準",
                ko: "스마트 TV 화면 테스트 및 보정",
                ja: "スマートTV画面テストとキャリブレーション"
            )
        )
        let labelRed = escapeJsString(
            AppLocaleManager.tr(
                ru: "Тест битых пикселей: КРАСНЫЙ",
                en: "Dead Pixel Test: RED",
                fr: "Test de pixels morts : ROUGE",
                es: "Prueba de píxeles muertos: ROJO",
                de: "Pixelfehlertest: ROT",
                ar: "اختبار البكسلات الميتة: أحمر",
                zhHant: "亮暗點測試：紅色",
                ko: "불량 화소 테스트: 빨강",
                ja: "ドット抜けテスト：赤"
            )
        )
        let labelGreen = escapeJsString(
            AppLocaleManager.tr(
                ru: "Тест битых пикселей: ЗЕЛЁНЫЙ",
                en: "Dead Pixel Test: GREEN",
                fr: "Test de pixels morts : VERT",
                es: "Prueba de píxeles muertos: VERDE",
                de: "Pixelfehlertest: GRÜN",
                ar: "اختبار البكسلات الميتة: أخضر",
                zhHant: "亮暗點測試：綠色",
                ko: "불량 화소 테스트: 초록",
                ja: "ドット抜けテスト：緑"
            )
        )
        let labelBlue = escapeJsString(
            AppLocaleManager.tr(
                ru: "Тест битых пикселей: СИНИЙ",
                en: "Dead Pixel Test: BLUE",
                fr: "Test de pixels morts : BLEU",
                es: "Prueba de píxeles muertos: AZUL",
                de: "Pixelfehlertest: BLAU",
                ar: "اختبار البكسلات الميتة: أزرق",
                zhHant: "亮暗點測試：藍色",
                ko: "불량 화소 테스트: 파랑",
                ja: "ドット抜けテスト：青"
            )
        )
        let labelWhite = escapeJsString(
            AppLocaleManager.tr(
                ru: "Тест битых пикселей: БЕЛЫЙ",
                en: "Dead Pixel Test: WHITE",
                fr: "Test de pixels morts : BLANC",
                es: "Prueba de píxeles muertos: BLANCO",
                de: "Pixelfehlertest: WEISS",
                ar: "اختبار البكسلات الميتة: أبيض",
                zhHant: "亮暗點測試：白色",
                ko: "불량 화소 테스트: 흰색",
                ja: "ドット抜けテスト：白"
            )
        )
        let labelBlack = escapeJsString(
            AppLocaleManager.tr(
                ru: "Тест засветов: ЧЁРНЫЙ",
                en: "Backlight Bleed Test: BLACK",
                fr: "Test de fuites de lumière : NOIR",
                es: "Prueba de fugas de luz: NEGRO",
                de: "Backlight-Bleed-Test: SCHWARZ",
                ar: "اختبار تسرب الإضاءة: أسود",
                zhHant: "漏光測試：黑色",
                ko: "빛샘 테스트: 검정",
                ja: "光漏れテスト：黒"
            )
        )
        let labelGray = escapeJsString(
            AppLocaleManager.tr(
                ru: "Равномерность / DSE: 5% • 15% • 50% СЕРЫЙ",
                en: "Uniformity / DSE Test: 5% • 15% • 50% GRAY",
                fr: "Test d'uniformité / DSE : 5% • 15% • 50% GRIS",
                es: "Prueba de uniformidad / DSE: 5% • 15% • 50% GRIS",
                de: "Gleichmäßigkeit / DSE: 5% • 15% • 50% GRAU",
                ar: "اختبار التجانس / DSE: 5% • 15% • 50% رمادي",
                zhHant: "均勻度 / DSE 測試：5% • 15% • 50% 灰",
                ko: "균일도 / DSE 테스트: 5% • 15% • 50% 회색",
                ja: "均一性 / DSE テスト：5% • 15% • 50% グレー"
            )
        )
        let labelCalibration = escapeJsString(
            AppLocaleManager.tr(
                ru: "Калибровка контраста и геометрии",
                en: "Contrast & Geometry Calibration",
                fr: "Calibrage du contraste et de la géométrie",
                es: "Calibración de contraste y geometría",
                de: "Kontrast- & Geometriekalibrierung",
                ar: "معايرة التباين والأبعاد",
                zhHant: "對比度與幾何校準",
                ko: "명암비 및 기하학 보정",
                ja: "コントラストと幾何学キャリブレーション"
            )
        )
        let hudExitHint = escapeJsString(
            AppLocaleManager.tr(
                ru: "  |  ← Выход",
                en: "  |  ← Exit",
                fr: "  |  ← Quitter",
                es: "  |  ← Salir",
                de: "  |  ← Beenden",
                ar: "  |  ← خروج",
                zhHant: "  |  ← 離開",
                ko: "  |  ← 나가기",
                ja: "  |  ← 終了"
            )
        )
        let hudNextHint = escapeJsString(
            AppLocaleManager.tr(
                ru: "  |  OK → Далее",
                en: "  |  OK → Next",
                fr: "  |  OK → Suivant",
                es: "  |  OK → Siguiente",
                de: "  |  OK → Weiter",
                ar: "  |  OK ← التالي",
                zhHant: "  |  OK → 下一個",
                ko: "  |  OK → 다음",
                ja: "  |  OK → 次へ"
            )
        )
        let aspectLabel = escapeJsString(
            escapeHtml(
                AppLocaleManager.tr(
                    ru: "1:1 Пропорции",
                    en: "1:1 Aspect",
                    fr: "Format 1:1",
                    es: "Aspecto 1:1",
                    de: "1:1 Format",
                    ar: "نسبة 1:1",
                    zhHant: "1:1 比例",
                    ko: "1:1 비율",
                    ja: "1:1 比率"
                )
            )
        )
        return """
<!DOCTYPE html>
<html lang="\(lang)"\(dirAttr)>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>\(pageTitle)</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    html, body {
      width: 100%;
      height: 100%;
      overflow: hidden;
      background: #000;
      color: #f8fafc;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      user-select: none;
    }
    #stage {
      width: 100vw;
      height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      cursor: none;
    }
    .cal-wrap {
      width: 100%;
      height: 100%;
      display: grid;
      grid-template-rows: 1fr 1fr 1fr;
      gap: 14px;
      padding: 28px;
      background: #0f172a;
    }
    .pluge-row {
      display: grid;
      grid-template-columns: repeat(8, 1fr);
      gap: 8px;
    }
    .pluge-box {
      display: flex;
      align-items: flex-end;
      justify-content: center;
      padding-bottom: 10px;
      font-size: 18px;
      font-weight: 700;
      border: 1px solid rgba(255,255,255,0.12);
    }
    .grad-bar {
      width: 100%;
      height: 100%;
      border: 1px solid rgba(255,255,255,0.2);
      background: linear-gradient(90deg, #000 0%, #fff 100%);
    }
    .grid-row {
      display: grid;
      grid-template-columns: 1fr 1fr 1fr;
      gap: 14px;
    }
    .checker {
      border: 1px solid rgba(255,255,255,0.2);
      background-image:
        linear-gradient(45deg, #fff 25%, transparent 25%),
        linear-gradient(-45deg, #fff 25%, transparent 25%),
        linear-gradient(45deg, transparent 75%, #fff 75%),
        linear-gradient(-45deg, transparent 75%, #fff 75%);
      background-size: 24px 24px;
      background-position: 0 0, 0 12px, 12px -12px, -12px 0;
      background-color: #000;
    }
    .color-bars {
      display: grid;
      grid-template-columns: repeat(6, 1fr);
      border: 1px solid rgba(255,255,255,0.2);
    }
    .circle-box {
      display: flex;
      align-items: center;
      justify-content: center;
      background: #020617;
      border: 1px solid rgba(255,255,255,0.2);
    }
    .circle-target {
      width: 180px;
      height: 180px;
      border-radius: 50%;
      border: 4px solid #38bdf8;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 18px;
      color: #cbd5e1;
    }
    .gray-grid {
      width: 100%;
      height: 100%;
      display: grid;
      grid-template-columns: 1fr 1fr 1fr;
    }
    .gray-panel {
      display: flex;
      align-items: flex-end;
      justify-content: center;
      padding: 24px;
      font-size: 24px;
      font-weight: 600;
      color: rgba(255,255,255,0.45);
    }
    #hud {
      position: fixed;
      bottom: 24px;
      left: 50%;
      transform: translateX(-50%);
      background: rgba(15, 23, 42, 0.85);
      border: 1px solid rgba(148, 163, 184, 0.35);
      border-radius: 999px;
      padding: 10px 22px;
      font-size: 18px;
      transition: opacity 0.4s ease;
      pointer-events: none;
    }
    #hud.hidden { opacity: 0; }
  </style>
</head>
<body>
  <div id="stage"></div>
  <div id="hud"></div>
  <script>
    var order = ['red', 'green', 'blue', 'white', 'black', 'gray'];
    var labels = {
      red: '\(labelRed)',
      green: '\(labelGreen)',
      blue: '\(labelBlue)',
      white: '\(labelWhite)',
      black: '\(labelBlack)',
      gray: '\(labelGray)',
      calibration: '\(labelCalibration)'
    };
    var idx = Math.max(0, order.indexOf('\(initialKey)'));
    var currentPattern = '\(initialKey)';
    var isCalibrationOnly = '\(initialKey)' === 'calibration';
    var hudTimer = null;
    var lastStepAt = 0;
    var lastRev = -1;
    var pollInFlight = false;

    function showHud(text) {
      var hud = document.getElementById('hud');
      hud.textContent = text + (isCalibrationOnly ? '\(hudExitHint)' : '\(hudNextHint)');
      hud.classList.remove('hidden');
      clearTimeout(hudTimer);
      hudTimer = setTimeout(function() { hud.classList.add('hidden'); }, 3000);
    }

    function renderPattern(key) {
      currentPattern = key;
      var stage = document.getElementById('stage');
      stage.style.background = '#000';
      if (key === 'red' || key === 'green' || key === 'blue' || key === 'white' || key === 'black') {
        var colors = { red: '#ff0000', green: '#00ff00', blue: '#0000ff', white: '#ffffff', black: '#000000' };
        stage.innerHTML = '';
        stage.style.background = colors[key];
      } else if (key === 'gray') {
        stage.innerHTML = '<div class="gray-grid">' +
          '<div class="gray-panel" style="background:#0d0d0d">5%</div>' +
          '<div class="gray-panel" style="background:#262626">15%</div>' +
          '<div class="gray-panel" style="background:#808080;color:#111">50%</div>' +
          '</div>';
      } else {
        var steps = [0, 8, 16, 32, 64, 128, 224, 255];
        var boxes = steps.map(function(v) {
          var fg = v > 120 ? '#000' : '#fff';
          return '<div class="pluge-box" style="background:rgb(' + v + ',' + v + ',' + v + ');color:' + fg + '">' + v + '</div>';
        }).join('');
        stage.innerHTML = '<div class="cal-wrap">' +
          '<div class="pluge-row">' + boxes + '</div>' +
          '<div class="grad-bar"></div>' +
          '<div class="grid-row">' +
            '<div class="checker"></div>' +
            '<div class="color-bars">' +
              '<div style="background:#ef4444"></div><div style="background:#22c55e"></div><div style="background:#3b82f6"></div>' +
              '<div style="background:#eab308"></div><div style="background:#06b6d4"></div><div style="background:#ec4899"></div>' +
            '</div>' +
            '<div class="circle-box"><div class="circle-target">\(aspectLabel)</div></div>' +
          '</div></div>';
      }
      showHud(labels[key] || key);
    }

    function applyServerPattern(key) {
      if (!key) return;
      if (key === 'calibration') {
        isCalibrationOnly = true;
        renderPattern('calibration');
      } else {
        var nextIdx = order.indexOf(key);
        if (nextIdx >= 0) {
          isCalibrationOnly = false;
          idx = nextIdx;
          renderPattern(order[idx]);
        }
      }
    }

    function pollState() {
      if (pollInFlight) return;
      pollInFlight = true;
      try {
        var xhr = new XMLHttpRequest();
        xhr.open('GET', '/state?ts=' + Date.now(), true);
        xhr.timeout = 1500;
        xhr.onreadystatechange = function() {
          if (xhr.readyState !== 4) return;
          pollInFlight = false;
          if (xhr.status === 200) {
            try {
              var data = JSON.parse(xhr.responseText);
              if (data && typeof data.rev === 'number' && data.rev !== lastRev) {
                var prevRev = lastRev;
                lastRev = data.rev;
                if (prevRev !== -1 || (data.pattern && data.pattern !== currentPattern)) {
                  applyServerPattern(data.pattern);
                }
              }
            } catch (e) {}
          }
        };
        xhr.onerror = function() { pollInFlight = false; };
        xhr.ontimeout = function() { pollInFlight = false; };
        xhr.send();
      } catch (e) {
        pollInFlight = false;
      }
    }

    function step(delta) {
      if (isCalibrationOnly) {
        showHud(labels.calibration);
        return;
      }
      var now = Date.now();
      if (now - lastStepAt < 180) return;
      lastStepAt = now;
      idx = (idx + delta + order.length) % order.length;
      renderPattern(order[idx]);
    }

    document.addEventListener('keydown', function(e) {
      if (e.keyCode === 37) step(-1);
      else if (e.keyCode === 39 || e.keyCode === 13 || e.keyCode === 32) step(1);
    });
    document.addEventListener('click', function() { step(1); });
    if (isCalibrationOnly) {
      renderPattern('calibration');
    } else {
      renderPattern(order[idx]);
    }
    setInterval(pollState, 250);
  </script>
</body>
</html>
"""
    }
}
