import Darwin
import Foundation
import Network

struct NetworkDiagnosticsReport: Equatable {
    let wifiConnected: Bool
    let vpnActive: Bool
    let localIpv4: String?
    let targetIp: String?
    let port3001Open: Bool?
    let port3000Open: Bool?
    let latencyMs: Int64?
}

enum NetworkDiagnostics {
    static func run(targetIp: String?) async -> NetworkDiagnosticsReport {
        let localIp = findLocalIpv4()
        let pathSnapshot = await captureNetworkPath()
        let wifiConnected = pathSnapshot.wifiOrEthernet || (localIp != nil)
        let vpnActive = pathSnapshot.vpn || hasActiveVpnInterface()

        let cleanTarget = targetIp?.trimmingCharacters(in: .whitespacesAndNewlines)
        let validTarget = (cleanTarget?.isEmpty == false) ? cleanTarget : nil

        var port3001: Bool? = nil
        var port3000: Bool? = nil
        var latencyMs: Int64? = nil

        if let ip = validTarget {
            async let probe3001 = Task.detached(priority: .utility) {
                probeTcpPort(ip: ip, port: 3001, timeoutMs: 1200)
            }.value
            async let probe3000 = Task.detached(priority: .utility) {
                probeTcpPort(ip: ip, port: 3000, timeoutMs: 1200)
            }.value

            let r3001 = await probe3001
            let r3000 = await probe3000
            port3001 = (r3001 != nil)
            port3000 = (r3000 != nil)
            latencyMs = [r3001, r3000].compactMap { $0 }.min()
        }

        return NetworkDiagnosticsReport(
            wifiConnected: wifiConnected,
            vpnActive: vpnActive,
            localIpv4: localIp,
            targetIp: validTarget,
            port3001Open: port3001,
            port3000Open: port3000,
            latencyMs: latencyMs
        )
    }

    static func probeTcpPort(ip: String, port: UInt16, timeoutMs: Int32 = 1200) -> Int64? {
        let startNs = DispatchTime.now().uptimeNanoseconds
        let fd = Darwin.socket(AF_INET, SOCK_STREAM, 0)
        guard fd >= 0 else { return nil }
        defer { Darwin.close(fd) }

        var nosig: Int32 = 1
        Darwin.setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &nosig, socklen_t(MemoryLayout<Int32>.size))

        let flags = Darwin.fcntl(fd, F_GETFL, 0)
        _ = Darwin.fcntl(fd, F_SETFL, flags | O_NONBLOCK)

        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        guard inet_pton(AF_INET, ip, &addr.sin_addr) == 1 else { return nil }

        let connectRes = withUnsafePointer(to: &addr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                Darwin.connect(fd, sockPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }

        if connectRes != 0 {
            if errno != EINPROGRESS { return nil }
            var pfd = pollfd(fd: fd, events: Int16(POLLOUT), revents: 0)
            let pollRes = Darwin.poll(&pfd, 1, timeoutMs)
            guard pollRes > 0 else { return nil }
            var soError: Int32 = 0
            var len = socklen_t(MemoryLayout<Int32>.size)
            Darwin.getsockopt(fd, SOL_SOCKET, SO_ERROR, &soError, &len)
            guard soError == 0 else { return nil }
        }

        let elapsedMs = Int64((DispatchTime.now().uptimeNanoseconds - startNs) / 1_000_000)
        return max(1, elapsedMs)
    }

    static func selectPreferredLanIpv4(_ candidates: [(name: String, ip: String)]) -> String? {
        let lanCandidates = candidates.filter { LocalTlsClient.isPrivateLanIp($0.ip) }
        if let en0 = lanCandidates.first(where: { $0.name == "en0" }) {
            return en0.ip
        }
        if let otherEn = lanCandidates.first(where: { $0.name.hasPrefix("en") }) {
            return otherEn.ip
        }
        let excludedPrefixes = ["pdp_ip", "utun", "ppp", "ipsec", "lo", "awdl", "llw", "bridge"]
        return lanCandidates.first { candidate in
            !excludedPrefixes.contains { candidate.name.hasPrefix($0) }
        }?.ip
    }

    static func findLocalIpv4() -> String? {
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let firstAddr = ifaddr else { return nil }
        defer { freeifaddrs(firstAddr) }

        var candidates: [(name: String, ip: String)] = []
        var ptr: UnsafeMutablePointer<ifaddrs>? = firstAddr
        while let current = ptr {
            let interface = current.pointee
            let flags = Int32(interface.ifa_flags)
            let isUp = (flags & IFF_UP) != 0
            let isLoopback = (flags & IFF_LOOPBACK) != 0

            if isUp && !isLoopback, let addr = interface.ifa_addr, addr.pointee.sa_family == UInt8(AF_INET) {
                var hostname = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                let res = getnameinfo(
                    addr,
                    socklen_t(addr.pointee.sa_len),
                    &hostname,
                    socklen_t(hostname.count),
                    nil,
                    0,
                    NI_NUMERICHOST
                )
                if res == 0 {
                    let ip = String(cString: hostname)
                    let name = String(cString: interface.ifa_name)
                    candidates.append((name: name, ip: ip))
                }
            }
            ptr = interface.ifa_next
        }
        return selectPreferredLanIpv4(candidates)
    }

    static func hasActiveVpnInterface() -> Bool {
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let firstAddr = ifaddr else { return false }
        defer { freeifaddrs(firstAddr) }

        var ptr: UnsafeMutablePointer<ifaddrs>? = firstAddr
        while let current = ptr {
            let interface = current.pointee
            let flags = Int32(interface.ifa_flags)
            let isUp = (flags & IFF_UP) != 0
            let isRunning = (flags & IFF_RUNNING) != 0
            let isPointToPoint = (flags & IFF_POINTOPOINT) != 0
            if isUp && isRunning && isPointToPoint, let addr = interface.ifa_addr {
                let family = addr.pointee.sa_family
                if family == UInt8(AF_INET) || family == UInt8(AF_INET6) {
                    let name = String(cString: interface.ifa_name)
                    if name.hasPrefix("utun") || name.hasPrefix("ppp") || name.hasPrefix("ipsec") {
                        var hostname = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                        if getnameinfo(addr, socklen_t(addr.pointee.sa_len), &hostname, socklen_t(hostname.count), nil, 0, NI_NUMERICHOST) == 0 {
                            let ip = String(cString: hostname).lowercased()
                            if !ip.isEmpty &&
                                !ip.hasPrefix("fe80") &&
                                !ip.hasPrefix("fc") &&
                                !ip.hasPrefix("fd") &&
                                !ip.hasPrefix("169.254") &&
                                !ip.hasPrefix("127.") &&
                                ip != "::1" {
                                return true
                            }
                        }
                    }
                }
            }
            ptr = interface.ifa_next
        }
        return false
    }

    private struct PathSnapshot {
        let wifiOrEthernet: Bool
        let vpn: Bool
    }

    private final class OnceFlag: @unchecked Sendable {
        private let lock = NSLock()
        private var finished = false

        func claim() -> Bool {
            lock.lock()
            defer { lock.unlock() }
            guard !finished else { return false }
            finished = true
            return true
        }
    }

    private static func captureNetworkPath() async -> PathSnapshot {
        await withCheckedContinuation { continuation in
            let monitor = NWPathMonitor()
            let queue = DispatchQueue(label: "net.diag.path")
            let once = OnceFlag()

            monitor.pathUpdateHandler = { path in
                guard once.claim() else { return }
                let wifi = path.usesInterfaceType(.wifi) || path.usesInterfaceType(.wiredEthernet)
                let vpn = path.availableInterfaces.contains { iface in
                    let n = iface.name.lowercased()
                    return n.hasPrefix("utun") || n.hasPrefix("ppp") || n.hasPrefix("ipsec")
                } && path.status == .satisfied
                monitor.cancel()
                continuation.resume(returning: PathSnapshot(wifiOrEthernet: wifi, vpn: vpn))
            }
            monitor.start(queue: queue)
            queue.asyncAfter(deadline: .now() + 0.5) {
                guard once.claim() else { return }
                monitor.cancel()
                continuation.resume(returning: PathSnapshot(wifiOrEthernet: false, vpn: false))
            }
        }
    }

    private static let outdatedCityReplacements: [String: String] = [
        // Kazakhstan
        "алма-ата": "Алматы",
        "alma-ata": "Almaty",
        "нур-султан": "Астана",
        "целиноград": "Астана",
        "акмола": "Астана",
        "nur-sultan": "Astana",
        "tselinograd": "Astana",
        "akmola": "Astana",
        "чимкент": "Шымкент",
        "chimkent": "Shymkent",
        "семипалатинск": "Семей",
        "semipalatinsk": "Semey",
        "актюбинск": "Актобе",
        "aktyubinsk": "Aktobe",
        "кустанай": "Костанай",
        "kustanay": "Kostanay",
        "джамбул": "Тараз",
        "жамбыл": "Тараз",
        "dzhambul": "Taraz",
        "zhambyl": "Taraz",
        "гурьев": "Атырау",
        "guryev": "Atyrau",
        "шевченко": "Актау",
        "shevchenko": "Aktau",
        "кзыл-орда": "Кызылорда",
        "kzyl-orda": "Kyzylorda",
        "талды-курган": "Талдыкорган",
        "taldy-kurgan": "Taldykorgan",
        "кокчетав": "Кокшетау",
        "kokchetav": "Kokshetau",
        "джезказган": "Жезказган",
        "dzhezkazgan": "Zhezkazgan",
        "капчагай": "Конаев",
        "капшагай": "Конаев",
        "kapchagay": "Konaev",
        "kapshagay": "Konaev",
        "новый узень": "Жанаозен",
        "зыряновск": "Алтай",
        "ермак": "Аксу",
        // Kyrgyzstan
        "фрунзе": "Бишкек",
        "frunze": "Bishkek",
        "пржевальск": "Каракол",
        "przhevalsk": "Karakol",
        "рыбачье": "Балыкчы",
        // Tajikistan
        "ленинабад": "Худжанд",
        "leninabad": "Khujand",
        "курган-тюбе": "Бохтар",
        "kurgan-tyube": "Bokhtar",
        "qurghonteppa": "Bokhtar",
        "ура-тюбе": "Истаравшан",
        "ura-tyube": "Istaravshan",
        "чкаловск": "Бустон",
        "кайраккум": "Гулистон",
        "орджоникидзеабад": "Вахдат",
        // Turkmenistan
        "красноводск": "Туркменбаши",
        "krasnovodsk": "Turkmenbashi",
        "чарджоу": "Туркменабат",
        "чарджев": "Туркменабат",
        "chardzhou": "Turkmenabat",
        "ташауз": "Дашогуз",
        "tashauz": "Dashoguz",
        "небит-даг": "Балканабат",
        "nebit-dag": "Balkanabat",
        // Caucasus & CIS
        "кировабад": "Гянджа",
        "али-байрамлы": "Ширван",
        "ленинакан": "Гюмри",
        "кировакан": "Ванадзор",
        "ленинград": "Санкт-Петербург",
        "свердловск": "Екатеринбург",
        "куйбышев": "Самара",
        "горький": "Нижний Новгород",
        "калинин": "Тверь",
        "днепропетровск": "Днепр",
        "кировоград": "Кропивницкий"
    ]

    private static let englishToCyrillicCityReplacements: [String: String] = [
        "almaty": "Алматы",
        "astana": "Астана",
        "shymkent": "Шымкент",
        "karaganda": "Караганда",
        "aktobe": "Актобе",
        "taraz": "Тараз",
        "pavlodar": "Павлодар",
        "ust-kamenogorsk": "Усть-Каменогорск",
        "oskemen": "Усть-Каменогорск",
        "semey": "Семей",
        "atyrau": "Атырау",
        "kostanay": "Костанай",
        "kyzylorda": "Кызылорда",
        "uralsk": "Уральск",
        "petropavl": "Петропавловск",
        "petropavlovsk": "Петропавловск",
        "aktau": "Актау",
        "temirtau": "Темиртау",
        "turkestan": "Туркестан",
        "kokshetau": "Кокшетау",
        "taldykorgan": "Талдыкорган",
        "ekibastuz": "Экибастуз",
        "konaev": "Конаев",
        "zhezkazgan": "Жезказган",
        "bishkek": "Бишкек",
        "osh": "Ош",
        "karakol": "Каракол",
        "tashkent": "Ташкент",
        "samarkand": "Самарканд",
        "bukhara": "Бухара",
        "dushanbe": "Душанбе",
        "khujand": "Худжанд",
        "ashgabat": "Ашхабад",
        "baku": "Баку",
        "yerevan": "Ереван",
        "tbilisi": "Тбилиси",
        "moscow": "Москва"
    ]

    static func normalizeCityName(_ raw: String, languageTag: String = "ru") -> String {
        let clean = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalized = outdatedCityReplacements[clean.lowercased()] ?? clean
        if !languageTag.lowercased().hasPrefix("en") {
            return englishToCyrillicCityReplacements[normalized.lowercased()] ?? normalized
        }
        return normalized
    }

    static func parseDetectedCityJson(_ data: Data, languageTag: String = "ru") -> String? {
        guard let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        if let success = obj["success"] as? Bool, !success { return nil }
        guard let rawCity = obj["city"] as? String else { return nil }
        let clean = rawCity.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty, clean.caseInsensitiveCompare("null") != .orderedSame else { return nil }
        return normalizeCityName(clean, languageTag: languageTag)
    }

    static func detectCity(languageTag: String) async -> String? {
        let lang = languageTag.lowercased().hasPrefix("en") ? "en" : "ru"
        guard let url = URL(string: "https://ipwho.is/?lang=\(lang)") else { return nil }
        var request = URLRequest(url: url)
        request.timeoutInterval = 4
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 4
        config.timeoutIntervalForResource = 5
        let session = URLSession(configuration: config)
        guard let (data, response) = try? await session.data(for: request),
              let http = response as? HTTPURLResponse,
              (200...299).contains(http.statusCode) else {
            return nil
        }
        return parseDetectedCityJson(data, languageTag: languageTag)
    }

    static func formatSummary(
        _ report: NetworkDiagnosticsReport,
        tvConnectionType: String? = nil,
        tvOnInternet: Bool? = nil,
        isTvConnected: Bool = false
    ) -> String {
        var parts: [String] = []
        parts.append(
            report.wifiConnected
                ? AppLocaleManager.tr(
                    ru: "Wi-Fi: Подключён",
                    en: "Wi-Fi: Connected",
                    fr: "Wi-Fi : Connecté",
                    es: "Wi-Fi: Conectado",
                    de: "WLAN: Verbunden",
                    ar: "Wi-Fi: متصل",
                    zhHant: "Wi-Fi：已連線",
                    ko: "Wi-Fi: 연결됨",
                    ja: "Wi-Fi：接続済み"
                )
                : AppLocaleManager.tr(
                    ru: "Wi-Fi: Нет",
                    en: "Wi-Fi: Off",
                    fr: "Wi-Fi : Désactivé",
                    es: "Wi-Fi: Desactivado",
                    de: "WLAN: Aus",
                    ar: "Wi-Fi: متوقف",
                    zhHant: "Wi-Fi：未連線",
                    ko: "Wi-Fi: 꺼짐",
                    ja: "Wi-Fi：オフ"
                )
        )
        parts.append(
            report.vpnActive
                ? AppLocaleManager.tr(
                    ru: "VPN: Вкл",
                    en: "VPN: On",
                    fr: "VPN : Activé",
                    es: "VPN: Activada",
                    de: "VPN: An",
                    ar: "VPN: مفعّل",
                    zhHant: "VPN：開啟",
                    ko: "VPN: 켜짐",
                    ja: "VPN：オン"
                )
                : AppLocaleManager.tr(
                    ru: "VPN: Выкл",
                    en: "VPN: Off",
                    fr: "VPN : Désactivé",
                    es: "VPN: Desactivada",
                    de: "VPN: Aus",
                    ar: "VPN: متوقف",
                    zhHant: "VPN：關閉",
                    ko: "VPN: 꺼짐",
                    ja: "VPN：オフ"
                )
        )
        if report.targetIp != nil || isTvConnected {
            let tvReachable = isTvConnected || (report.port3001Open == true || report.port3000Open == true)
            parts.append(
                tvReachable
                    ? AppLocaleManager.tr(
                        ru: "Связь с ТВ: ОК",
                        en: "TV connection: OK",
                        fr: "Connexion TV : OK",
                        es: "Conexión TV: OK",
                        de: "TV-Verbindung: OK",
                        ar: "الاتصال بالتلفاز: ممتاز",
                        zhHant: "電視連線：正常",
                        ko: "TV 연결: 정상",
                        ja: "テレビ接続：OK"
                    )
                    : AppLocaleManager.tr(
                        ru: "Связь с ТВ: Нет связи",
                        en: "TV connection: Unreachable",
                        fr: "Connexion TV : Inaccessible",
                        es: "Conexión TV: Sin respuesta",
                        de: "TV-Verbindung: Nicht erreichbar",
                        ar: "الاتصال بالتلفاز: غير متاح",
                        zhHant: "電視連線：無法連線",
                        ko: "TV 연결: 응답 없음",
                        ja: "テレビ接続：応答なし"
                    )
            )
        }
        if tvConnectionType != nil || tvOnInternet != nil {
            let connLabel: String?
            switch tvConnectionType {
            case "wifi":
                connLabel = "Wi-Fi"
            case "wired":
                connLabel = AppLocaleManager.tr(
                    ru: "Кабель",
                    en: "Ethernet",
                    fr: "Ethernet",
                    es: "Cable",
                    de: "LAN",
                    ar: "كابل",
                    zhHant: "有線網路",
                    ko: "유선",
                    ja: "有線"
                )
            default:
                connLabel = nil
            }
            let internetLabel: String?
            switch tvOnInternet {
            case .some(true):
                internetLabel = AppLocaleManager.tr(
                    ru: "интернет ОК",
                    en: "Internet OK",
                    fr: "Internet OK",
                    es: "Internet OK",
                    de: "Internet OK",
                    ar: "الإنترنت يعمل",
                    zhHant: "網際網路正常",
                    ko: "인터넷 정상",
                    ja: "ネット接続OK"
                )
            case .some(false):
                internetLabel = AppLocaleManager.tr(
                    ru: "нет интернета",
                    en: "no Internet",
                    fr: "pas d'Internet",
                    es: "sin Internet",
                    de: "kein Internet",
                    ar: "لا يوجد إنترنت",
                    zhHant: "無網際網路",
                    ko: "인터넷 없음",
                    ja: "ネット未接続"
                )
            case .none:
                internetLabel = nil
            }
            let tvNetValue: String?
            if let connLabel, let internetLabel {
                tvNetValue = "\(connLabel) (\(internetLabel))"
            } else {
                tvNetValue = connLabel ?? internetLabel
            }
            if let tvNetValue {
                parts.append(
                    AppLocaleManager.tr(
                        ru: "ТВ: \(tvNetValue)",
                        en: "TV: \(tvNetValue)",
                        fr: "TV : \(tvNetValue)",
                        es: "TV: \(tvNetValue)",
                        de: "TV: \(tvNetValue)",
                        ar: "التلفاز: \(tvNetValue)",
                        zhHant: "電視：\(tvNetValue)",
                        ko: "TV: \(tvNetValue)",
                        ja: "テレビ：\(tvNetValue)"
                    )
                )
            }
        }
        return parts.joined(separator: " | ")
    }
}
