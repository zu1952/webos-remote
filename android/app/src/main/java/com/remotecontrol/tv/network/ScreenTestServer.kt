package com.remotecontrol.tv.network

import android.content.Context
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket

enum class ScreenTestPattern(val key: String) {
    DEAD_PIXELS_RED("red"),
    DEAD_PIXELS_GREEN("green"),
    DEAD_PIXELS_BLUE("blue"),
    DEAD_PIXELS_WHITE("white"),
    DEAD_PIXELS_BLACK("black"),
    UNIFORMITY_GRAY("gray"),
    CONTRAST_CALIBRATION("calibration");

    companion object {
        val solidFillOrder: List<ScreenTestPattern> = listOf(
            DEAD_PIXELS_RED,
            DEAD_PIXELS_GREEN,
            DEAD_PIXELS_BLUE,
            DEAD_PIXELS_WHITE,
            DEAD_PIXELS_BLACK,
            UNIFORMITY_GRAY
        )

        fun fromKey(raw: String?): ScreenTestPattern {
            val clean = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.key == clean } ?: CONTRAST_CALIBRATION
        }

        fun stepSolidFill(current: ScreenTestPattern, delta: Int): ScreenTestPattern {
            val idx = solidFillOrder.indexOf(current)
            if (idx < 0) {
                return if (delta >= 0) solidFillOrder.first() else solidFillOrder.last()
            }
            val nextIdx = (idx + delta).mod(solidFillOrder.size)
            return solidFillOrder[nextIdx]
        }
    }
}

/**
 * Lightweight local HTTP server on the phone that serves offline HTML5 screen test
 * and calibration patterns to the TV's web browser (`com.webos.app.browser`).
 */
class ScreenTestServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptJob: Job? = null

    private val stateLock = Any()
    private var activePattern: ScreenTestPattern = ScreenTestPattern.CONTRAST_CALIBRATION
    private var stateRevision: Long = 0L

    fun startAndBuildUrl(pattern: ScreenTestPattern, context: Context? = null): String? {
        setPattern(pattern)
        val localIp = NetworkDiagnostics.findLocalIpv4(context) ?: return null
        val port = ensureStarted() ?: return null
        val nonce = System.currentTimeMillis()
        return "http://$localIp:$port/?pattern=${pattern.key}&ts=$nonce"
    }

    fun setPattern(pattern: ScreenTestPattern): Long {
        return synchronized(stateLock) {
            activePattern = pattern
            stateRevision += 1L
            stateRevision
        }
    }

    fun currentPattern(): ScreenTestPattern = synchronized(stateLock) { activePattern }

    fun buildStateJson(): String {
        val (pattern, rev) = synchronized(stateLock) {
            activePattern to stateRevision
        }
        return """{"pattern":"${pattern.key}","rev":$rev}"""
    }

    @Synchronized
    private fun ensureStarted(): Int? {
        val existing = serverSocket
        if (existing != null && !existing.isClosed) {
            return existing.localPort
        }
        return runCatching {
            val socket = ServerSocket(0)
            serverSocket = socket
            acceptJob = scope.launch {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch { handleClient(client) }
                }
            }
            socket.localPort
        }.getOrNull()
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            runCatching {
                sock.soTimeout = 2000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val requestLine = reader.readLine().orEmpty()
                if (requestLine.isNotEmpty()) {
                    var headerLine = reader.readLine()
                    var headerCount = 0
                    while (!headerLine.isNullOrEmpty() && headerCount < 64) {
                        headerLine = reader.readLine()
                        headerCount++
                    }
                }
                val out = sock.getOutputStream()
                when (extractPathFromRequestLine(requestLine)) {
                    "/favicon.ico" -> {
                        val header = (
                            "HTTP/1.1 204 No Content\r\n" +
                                "Content-Length: 0\r\n" +
                                "Connection: close\r\n\r\n"
                            ).toByteArray(Charsets.US_ASCII)
                        out.write(header)
                        out.flush()
                    }
                    "/state" -> {
                        val jsonBytes = buildStateJson().toByteArray(Charsets.UTF_8)
                        val header = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: application/json; charset=utf-8\r\n")
                            append("Content-Length: ${jsonBytes.size}\r\n")
                            append("Cache-Control: no-store, max-age=0\r\n")
                            append("Connection: close\r\n\r\n")
                        }.toByteArray(Charsets.US_ASCII)
                        out.write(header)
                        out.write(jsonBytes)
                        out.flush()
                    }
                    else -> {
                        val patternKey = extractPatternFromRequestLine(requestLine)
                        val initialPattern = if (!patternKey.isNullOrBlank()) {
                            ScreenTestPattern.fromKey(patternKey)
                        } else {
                            currentPattern()
                        }
                        val htmlBytes = buildHtmlPage(initialPattern).toByteArray(Charsets.UTF_8)
                        val header = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: text/html; charset=utf-8\r\n")
                            append("Content-Length: ${htmlBytes.size}\r\n")
                            append("Cache-Control: no-store, max-age=0\r\n")
                            append("Connection: close\r\n\r\n")
                        }.toByteArray(Charsets.US_ASCII)
                        out.write(header)
                        out.write(htmlBytes)
                        out.flush()
                    }
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    companion object {
        internal fun extractPathFromRequestLine(requestLine: String): String {
            val target = requestLine.split(" ").getOrNull(1) ?: return "/"
            val path = target.substringBefore("?")
            return if (path.isEmpty()) "/" else path
        }

        internal fun extractPatternFromRequestLine(requestLine: String): String? {
            val target = requestLine.split(" ").getOrNull(1) ?: return null
            val query = target.substringAfter("?", "")
            if (query.isEmpty()) return null
            return query.split("&")
                .map { it.split("=", limit = 2) }
                .firstOrNull { it[0] == "pattern" }
                ?.getOrNull(1)
        }

        private fun escapeJsString(raw: String): String = raw
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("<", "\\u003C")

        private fun escapeHtml(raw: String): String = raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        fun buildHtmlPage(pattern: ScreenTestPattern): String {
            val initialKey = pattern.key
            val lang = AppLocaleManager.effectiveTag()
            val pageTitle = escapeHtml(
                AppLocaleManager.tr(
                    ru = "Тест экрана и калибровка Smart TV",
                    en = "Smart TV Screen Test & Calibration",
                    kk = "Smart TV экранын тексеру және калибрлеу",
                    ky = "Smart TV экранын текшерүү жана калибрлөө",
                    uz = "Smart TV ekranini tekşiriş va kalibrlaş"
                )
            )
            val labelRed = escapeJsString(
                AppLocaleManager.tr(
                    ru = "Тест битых пикселей: КРАСНЫЙ",
                    en = "Dead Pixel Test: RED",
                    kk = "Өлі пиксельдер: ҚЫЗЫЛ",
                    ky = "Өлгөн пикселдер: КЫЗЫЛ",
                    uz = "Ölik piksellar testi: QIZIL"
                )
            )
            val labelGreen = escapeJsString(
                AppLocaleManager.tr(
                    ru = "Тест битых пикселей: ЗЕЛЁНЫЙ",
                    en = "Dead Pixel Test: GREEN",
                    kk = "Өлі пиксельдер: ЖАСЫЛ",
                    ky = "Өлгөн пикселдер: ЖАШЫЛ",
                    uz = "Ölik piksellar testi: YAŞIL"
                )
            )
            val labelBlue = escapeJsString(
                AppLocaleManager.tr(
                    ru = "Тест битых пикселей: СИНИЙ",
                    en = "Dead Pixel Test: BLUE",
                    kk = "Өлі пиксельдер: КӨК",
                    ky = "Өлгөн пикселдер: КӨК",
                    uz = "Ölik piksellar testi: KÖK"
                )
            )
            val labelWhite = escapeJsString(
                AppLocaleManager.tr(
                    ru = "Тест битых пикселей: БЕЛЫЙ",
                    en = "Dead Pixel Test: WHITE",
                    kk = "Өлі пиксельдер: АҚ",
                    ky = "Өлгөн пикселдер: АК",
                    uz = "Ölik piksellar testi: OQ"
                )
            )
            val labelBlack = escapeJsString(
                AppLocaleManager.tr(
                    ru = "Тест засветов: ЧЁРНЫЙ",
                    en = "Backlight Bleed Test: BLACK",
                    kk = "Жарық түсуін тексеру: ҚАРА",
                    ky = "Жарык өтүшүн текшерүү: КАРА",
                    uz = "Yoruğlik sizişi testi: QORA"
                )
            )
            val labelGray = escapeJsString(
                AppLocaleManager.tr(
                    ru = "Равномерность / DSE: 5% • 15% • 50% СЕРЫЙ",
                    en = "Uniformity / DSE Test: 5% • 15% • 50% GRAY",
                    kk = "Біркелкілік / DSE: 5% • 15% • 50% СҰР",
                    ky = "Бирдейлик / DSE: 5% • 15% • 50% БОЗ",
                    uz = "Bir xillik / DSE testi: 5% • 15% • 50% KULRANG"
                )
            )
            val labelCalibration = escapeJsString(
                AppLocaleManager.tr(
                    ru = "Калибровка контраста и геометрии",
                    en = "Contrast & Geometry Calibration",
                    kk = "Контраст және геометрияны калибрлеу",
                    ky = "Контраст жана геометрияны калибрлөө",
                    uz = "Kontrast va geometriya kalibrlaş"
                )
            )
            val hudExitHint = escapeJsString(
                AppLocaleManager.tr(
                    ru = "  |  ← Выход",
                    en = "  |  ← Exit",
                    kk = "  |  ← Шығу",
                    ky = "  |  ← Чыгуу",
                    uz = "  |  ← Çiqiş"
                )
            )
            val hudNextHint = escapeJsString(
                AppLocaleManager.tr(
                    ru = "  |  OK → Далее",
                    en = "  |  OK → Next",
                    kk = "  |  OK → Келесі",
                    ky = "  |  OK → Кийинки",
                    uz = "  |  OK → Keyingi"
                )
            )
            val aspectLabel = escapeJsString(
                escapeHtml(
                    AppLocaleManager.tr(
                        ru = "1:1 Пропорции",
                        en = "1:1 Aspect",
                        kk = "1:1 Пропорция",
                        ky = "1:1 Пропорция",
                        uz = "1:1 Nisbat"
                    )
                )
            )
            return """
<!DOCTYPE html>
<html lang="$lang">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$pageTitle</title>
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
      red: '$labelRed',
      green: '$labelGreen',
      blue: '$labelBlue',
      white: '$labelWhite',
      black: '$labelBlack',
      gray: '$labelGray',
      calibration: '$labelCalibration'
    };
    var idx = Math.max(0, order.indexOf('$initialKey'));
    var currentPattern = '$initialKey';
    var isCalibrationOnly = '$initialKey' === 'calibration';
    var hudTimer = null;
    var lastStepAt = 0;
    var lastRev = -1;
    var pollInFlight = false;

    function showHud(text) {
      var hud = document.getElementById('hud');
      hud.textContent = text + (isCalibrationOnly ? '$hudExitHint' : '$hudNextHint');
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
            '<div class="circle-box"><div class="circle-target">$aspectLabel</div></div>' +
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
            """.trimIndent()
        }
    }
}
