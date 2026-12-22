import Foundation

enum AppProfileCategory: Equatable {
    case homeLauncher
    case videoStreaming
    case liveTV
    case browser
    case music
    case genericApp
}

enum MediaSecondaryAction: Equatable {
    case nextVideo
    case fastForward
}

enum MediaBottomLeftAction: Equatable {
    case subtitles
    case rewind
}

struct AppProfile: Equatable {
    let category: AppProfileCategory
    let displayName: String
    let subtitle: String
    var preferTouchpad: Bool = false
    var topRightAction: MediaSecondaryAction = .fastForward
    var bottomLeftAction: MediaBottomLeftAction = .rewind
}

private struct AppProfileSpec {
    let category: AppProfileCategory
    let nameRu: String
    let nameEn: String
    let subRu: String
    let subEn: String
    var preferTouchpad: Bool = false
    var topRightAction: MediaSecondaryAction = .fastForward
    var bottomLeftAction: MediaBottomLeftAction = .rewind

    init(
        category: AppProfileCategory,
        nameRu: String,
        nameEn: String? = nil,
        subRu: String,
        subEn: String,
        preferTouchpad: Bool = false,
        topRightAction: MediaSecondaryAction = .fastForward,
        bottomLeftAction: MediaBottomLeftAction = .rewind
    ) {
        self.category = category
        self.nameRu = nameRu
        self.nameEn = nameEn ?? nameRu
        self.subRu = subRu
        self.subEn = subEn
        self.preferTouchpad = preferTouchpad
        self.topRightAction = topRightAction
        self.bottomLeftAction = bottomLeftAction
    }

    func toProfile() -> AppProfile {
        AppProfile(
            category: category,
            displayName: AppProfileRegistry.localizedText(nameRu, nameEn),
            subtitle: AppProfileRegistry.localizedText(subRu, subEn),
            preferTouchpad: preferTouchpad,
            topRightAction: topRightAction,
            bottomLeftAction: bottomLeftAction
        )
    }
}

private struct MultiLangTuple {
    let fr: String
    let es: String
    let de: String
    let ar: String
    let zhHant: String
    let ko: String
    let ja: String
}

enum AppProfileRegistry {
    private static let appTextTranslations: [String: MultiLangTuple] = [
        "ТВ-каналы": MultiLangTuple(fr: "TV en direct", es: "TV en vivo", de: "Live-TV", ar: "البث المباشر", zhHant: "直播電視", ko: "실시간 TV", ja: "ライブTV"),
        "Браузер": MultiLangTuple(fr: "Navigateur web", es: "Navegador web", de: "Webbrowser", ar: "متصفح الويب", zhHant: "網頁瀏覽器", ko: "웹 브라우저", ja: "ウェブブラウザ"),
        "Фото и видео": MultiLangTuple(fr: "Photo et vidéo", es: "Foto y video", de: "Foto & Video", ar: "الصور والفيديو", zhHant: "相片與影片", ko: "사진 및 동영상", ja: "写真・動画"),
        "Новинки кино": MultiLangTuple(fr: "Sorties cinéma", es: "Estrenos de cine", de: "Filmneuheiten", ar: "أحدث الأفلام", zhHant: "電影新片", ko: "최신 영화", ja: "新作映画"),
        "Настройки": MultiLangTuple(fr: "Paramètres", es: "Ajustes", de: "Einstellungen", ar: "الإعدادات", zhHant: "設定", ko: "설정", ja: "設定"),
        "Музыка": MultiLangTuple(fr: "Musique", es: "Música", de: "Musik", ar: "الموسيقى", zhHant: "音樂", ko: "음악", ja: "音楽"),
        "Главный экран телевизора": MultiLangTuple(fr: "Écran d'accueil TV", es: "Pantalla de inicio del TV", de: "TV-Startbildschirm", ar: "الشاشة الرئيسية للتلفاز", zhHant: "電視主畫面", ko: "TV 홈 화면", ja: "テレビのホーム画面"),
        "Главный экран приставки": MultiLangTuple(fr: "Écran d'accueil du boîtier", es: "Pantalla de inicio del decodificador", de: "Box-Startbildschirm", ar: "الشاشة الرئيسية للجهاز", zhHant: "機上盒主畫面", ko: "셋톱박스 홈 화면", ja: "ボックスのホーム画面"),
        "Эфирное и кабельное ТВ": MultiLangTuple(fr: "TV hertzienne et câble", es: "TV abierta y por cable", de: "Antennen- & Kabel-TV", ar: "التلفاز الهوائي والكابل", zhHant: "無線與有線電視", ko: "지상파 및 케이블 TV", ja: "地デジ・ケーブルTV"),
        "Курсор и ввод URL": MultiLangTuple(fr: "Curseur Air Mouse et URL", es: "Puntero Air Mouse y URL", de: "Air-Mouse-Zeiger & URL", ar: "مؤشر الماوس وإدخال الرابط", zhHant: "空中滑鼠游標與網址列", ko: "에어 마우스 포인터 및 URL", ja: "エアマウスカーソルとURL"),
        "Тачпад и адресная строка": MultiLangTuple(fr: "Pavé tactile et barre d'adresse", es: "Panel táctil y barra de direcciones", de: "Touchpad & Adressleiste", ar: "لوحة اللمس وشريط العنوان", zhHant: "觸控板與網址列", ko: "터치패드 및 주소창", ja: "タッチパッドとアドレスバー"),
        "Внешний источник сигнала": MultiLangTuple(fr: "Entrée externe", es: "Entrada externa", de: "Externer Eingang", ar: "مدخل خارجي", zhHant: "外部輸入源", ko: "외부 입력", ja: "外部入力"),
        "Воспроизведение, поиск и качество": MultiLangTuple(fr: "Lecture, recherche et file", es: "Reproducción, búsqueda y cola", de: "Wiedergabe, Suche & Liste", ar: "التشغيل والبحث والقائمة", zhHant: "播放、搜尋與佇列", ko: "재생, 검색 및 대기열", ja: "再生・検索・キュー"),
        "Воспроизведение и поиск": MultiLangTuple(fr: "Lecture et recherche", es: "Reproducción y búsqueda", de: "Wiedergabe & Suche", ar: "التشغيل والبحث", zhHant: "播放與搜尋", ko: "재생 및 검색", ja: "再生・検索"),
        "Плеер и перемотка": MultiLangTuple(fr: "Lecteur et recherche rapide", es: "Player y avance", de: "Player & Spulen", ar: "المشغّل والتقديم", zhHant: "播放器與快轉", ko: "플레이어 및 탐색", ja: "プレーヤーとシーク"),
        "Встроенный медиаплеер": MultiLangTuple(fr: "Lecteur multimédia intégré", es: "Reproductor integrado", de: "Integrierter Mediaplayer", ar: "مشغل الوسائط المدمج", zhHant: "內建媒體播放器", ko: "내장 미디어 플레이어", ja: "内蔵メディアプレーヤー"),
        "Онлайн-кинотеатр": MultiLangTuple(fr: "Cinéma en streaming", es: "Cine en streaming", de: "Streaming-Kino", ar: "سينما البث", zhHant: "線上電影院", ko: "스트리밍 영화관", ja: "オンラインシアター"),
        "Медиаплеер и плейлисты": MultiLangTuple(fr: "Lecteur et listes de lecture", es: "Reproductor y listas", de: "Mediaplayer & Playlists", ar: "مشغل الوسائط والقوائم", zhHant: "媒體播放器與播放清單", ko: "미디어 플레이어 및 재생목록", ja: "メディアプレーヤーとプレイリスト"),
        "Медиасервер": MultiLangTuple(fr: "Serveur multimédia", es: "Servidor multimedia", de: "Medienserver", ar: "خادم الوسائط", zhHant: "媒體伺服器", ko: "미디어 서버", ja: "メディアサーバー"),
        "ТВ-каналы и кино": MultiLangTuple(fr: "Chaînes TV et films", es: "Canales de TV y películas", de: "TV-Sender & Filme", ar: "قنوات التلفاز والأفلام", zhHant: "電視頻道與電影", ko: "TV 채널 및 영화", ja: "TVチャンネルと映画"),
        "ТВ-каналы и видео": MultiLangTuple(fr: "Chaînes TV et vidéo", es: "Canales de TV y video", de: "TV-Sender & Video", ar: "قنوات التلفاز والفيديو", zhHant: "電視頻道與影片", ko: "TV 채널 및 동영상", ja: "TVチャンネルと動画"),
        "ТВ, кино и аудиокниги": MultiLangTuple(fr: "TV, cinéma et audio", es: "TV, cine y audio", de: "TV, Kino & Audio", ar: "تلفاز وسينما وصوتيات", zhHant: "電視、電影與有聲書", ko: "TV, 영화 및 오디오", ja: "TV・映画・オーディオ"),
        "Видеосервис": MultiLangTuple(fr: "Service vidéo", es: "Servicio de video", de: "Videostreaming", ar: "خدمة فيديو", zhHant: "影音串流", ko: "비디오 스트리밍", ja: "動画配信"),
        "Стримы и видео": MultiLangTuple(fr: "Streams et vidéo", es: "Streams y video", de: "Streams & Video", ar: "البث والفيديو", zhHant: "直播與影片", ko: "스트림 및 동영상", ja: "配信と動画"),
        "Магазин приложений": MultiLangTuple(fr: "Boutique d'applications", es: "Tienda de aplicaciones", de: "App-Store", ar: "متجر التطبيقات", zhHant: "應用程式商店", ko: "앱 스토어", ja: "アプリストア"),
        "Системные настройки ТВ": MultiLangTuple(fr: "Paramètres système TV", es: "Ajustes del sistema del TV", de: "TV-Systemeinstellungen", ar: "إعدادات نظام التلفاز", zhHant: "電視系統設定", ko: "TV 시스템 설정", ja: "テレビのシステム設定"),
        "Медиацентр": MultiLangTuple(fr: "Centre multimédia", es: "Centro multimedia", de: "Mediacenter", ar: "مركز الوسائط", zhHant: "媒體中心", ko: "미디어 센터", ja: "メディアセンター"),
        "Видеоплеер": MultiLangTuple(fr: "Lecteur vidéo", es: "Reproductor de video", de: "Videoplayer", ar: "مشغل فيديو", zhHant: "影片播放器", ko: "동영상 플레이어", ja: "動画プレーヤー"),
        "Видеоплеер и перемотка": MultiLangTuple(fr: "Lecteur vidéo et avance", es: "Reproductor de video y avance", de: "Videoplayer & Spulen", ar: "مشغل الفيديو والتقديم", zhHant: "影片播放器與快轉", ko: "동영상 플레이어 및 탐색", ja: "動画プレーヤーとシーク"),
        "Музыкальный плеер": MultiLangTuple(fr: "Lecteur de musique", es: "Reproductor de música", de: "Musikplayer", ar: "مشغل موسيقى", zhHant: "音樂播放器", ko: "음악 플레이어", ja: "音楽プレーヤー"),
        "Аудиоплеер ТВ": MultiLangTuple(fr: "Lecteur audio TV", es: "Reproductor de audio TV", de: "TV-Audioplayer", ar: "مشغل صوت التلفاز", zhHant: "電視音訊播放器", ko: "TV 오디오 플레이어", ja: "テレビ用オーディオプレーヤー"),
        "Управление воспроизведением": MultiLangTuple(fr: "Contrôles de lecture", es: "Controles de reproducción", de: "Wiedergabesteuerung", ar: "التحكم في التشغيل", zhHant: "播放控制", ko: "재생 제어", ja: "再生コントロール"),
        "Панель управления домом": MultiLangTuple(fr: "Tableau de bord maison", es: "Panel del hogar", de: "Home-Dashboard", ar: "لوحة تحكم المنزل", zhHant: "家庭控制面板", ko: "홈 대시보드", ja: "ホームダッシュボード"),
        "Устройства и входы ТВ": MultiLangTuple(fr: "Appareils et entrées TV", es: "Dispositivos y entradas del TV", de: "TV-Geräte & Eingänge", ar: "أجهزة ومداخل التلفاز", zhHant: "電視裝置與輸入源", ko: "TV 기기 및 입력", ja: "テレビの機器と入力"),
        "Режим разработчика": MultiLangTuple(fr: "Outils développeur", es: "Herramientas de desarrollo", de: "Entwicklertools", ar: "أدوات المطور", zhHant: "開發者工具", ko: "개발자 도구", ja: "開発者ツール")
    ]

    fileprivate static func localizedText(_ ru: String, _ en: String) -> String {
        let extra = appTextTranslations[ru]
        return AppLocaleManager.tr(
            ru: ru,
            en: en,
            fr: extra?.fr ?? en,
            es: extra?.es ?? en,
            de: extra?.de ?? en,
            ar: extra?.ar ?? en,
            zhHant: extra?.zhHant ?? en,
            ko: extra?.ko ?? en,
            ja: extra?.ja ?? en
        )
    }

    private static let exactProfiles: [String: AppProfileSpec] = [
        "com.webos.app.home": AppProfileSpec(
            category: .homeLauncher,
            nameRu: "Smart Hub",
            subRu: "Главный экран телевизора",
            subEn: "TV Home Screen"
        ),
        "com.webos.app.livetv": AppProfileSpec(
            category: .liveTV,
            nameRu: "ТВ-каналы",
            nameEn: "Live TV",
            subRu: "Эфирное и кабельное ТВ",
            subEn: "Broadcast & cable TV"
        ),
        "com.webos.app.browser": AppProfileSpec(
            category: .browser,
            nameRu: "Браузер",
            nameEn: "Web Browser",
            subRu: "Курсор и ввод URL",
            subEn: "Air Mouse pointer & URL bar",
            preferTouchpad: true
        ),
        "com.webos.app.homeconnect": AppProfileSpec(
            category: .genericApp,
            nameRu: "Панель управления домом",
            nameEn: "Home Dashboard",
            subRu: "Устройства и входы ТВ",
            subEn: "TV devices & inputs"
        ),
        "com.webos.app.discovery": AppProfileSpec(
            category: .genericApp,
            nameRu: "Apps",
            nameEn: "Apps",
            subRu: "Магазин приложений",
            subEn: "App store"
        ),
        "com.palm.app.settings": AppProfileSpec(
            category: .genericApp,
            nameRu: "Настройки",
            nameEn: "Settings",
            subRu: "Системные настройки ТВ",
            subEn: "TV system settings"
        ),
        "com.palmdts.devmode": AppProfileSpec(
            category: .genericApp,
            nameRu: "Developer Mode",
            nameEn: "Developer Mode",
            subRu: "Режим разработчика",
            subEn: "Developer tools"
        ),
        "com.webos.app.hdmi1": AppProfileSpec(
            category: .genericApp,
            nameRu: "HDMI 1",
            subRu: "Внешний источник сигнала",
            subEn: "External input"
        ),
        "com.webos.app.hdmi2": AppProfileSpec(
            category: .genericApp,
            nameRu: "HDMI 2",
            subRu: "Внешний источник сигнала",
            subEn: "External input"
        ),
        "com.webos.app.hdmi3": AppProfileSpec(
            category: .genericApp,
            nameRu: "HDMI 3",
            subRu: "Внешний источник сигнала",
            subEn: "External input"
        ),
        "com.webos.app.hdmi4": AppProfileSpec(
            category: .genericApp,
            nameRu: "HDMI 4",
            subRu: "Внешний источник сигнала",
            subEn: "External input"
        ),
        "youtube.leanback.v4": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "YouTube",
            subRu: "Воспроизведение, поиск и качество",
            subEn: "Playback, search & queue",
            topRightAction: .nextVideo,
            bottomLeftAction: .subtitles
        ),
        "netflix": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Netflix",
            subRu: "Плеер и перемотка",
            subEn: "Player & seek"
        ),
        "amazon": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Prime Video",
            subRu: "Плеер и перемотка",
            subEn: "Player & seek"
        ),
        "com.webos.app.photovideo": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Фото и видео",
            nameEn: "Photo & Video",
            subRu: "Встроенный медиаплеер",
            subEn: "Built-in media player",
            topRightAction: .nextVideo,
            bottomLeftAction: .subtitles
        ),
        "com.webos.app.mediadiscovery": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Media Player",
            subRu: "Встроенный медиаплеер",
            subEn: "Built-in media player",
            topRightAction: .nextVideo,
            bottomLeftAction: .subtitles
        ),
        "com.685631.3411": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Кинопоиск",
            nameEn: "Кинопоиск",
            subRu: "Онлайн-кинотеатр",
            subEn: "Streaming cinema"
        ),
        "de.benzac.msx": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Media Station X",
            subRu: "Медиаплеер и плейлисты",
            subEn: "Media player & playlists",
            topRightAction: .nextVideo,
            bottomLeftAction: .subtitles
        ),
        "cdp-30": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Plex",
            subRu: "Медиасервер",
            subEn: "Media server",
            topRightAction: .nextVideo,
            bottomLeftAction: .subtitles
        ),
        "yota.play": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Okko",
            subRu: "Онлайн-кинотеатр",
            subEn: "Streaming cinema"
        ),
        "ivi": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "IVI",
            nameEn: "IVI",
            subRu: "Онлайн-кинотеатр",
            subEn: "Streaming cinema"
        ),
        "tv.beetv.webos": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "BeeTV",
            subRu: "ТВ-каналы и кино",
            subEn: "TV channels & movies"
        ),
        "tv.24h.freedommedia": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Freedom Media",
            subRu: "ТВ-каналы и видео",
            subEn: "TV channels & video"
        ),
        "megogo.hd": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "MEGOGO",
            subRu: "ТВ, кино и аудиокниги",
            subEn: "TV, cinema & audio"
        ),
        "tvigle": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Tvigle",
            nameEn: "Tvigle",
            subRu: "Онлайн-кинотеатр",
            subEn: "Streaming cinema"
        ),
        "com.27668.188461": AppProfileSpec(
            category: .videoStreaming,
            nameRu: "Новинки кино",
            nameEn: "Movie Releases",
            subRu: "Видеосервис",
            subEn: "Video streaming"
        ),
        "com.webos.app.music": AppProfileSpec(
            category: .music,
            nameRu: "Музыка",
            nameEn: "Music",
            subRu: "Аудиоплеер ТВ",
            subEn: "TV audio player",
            topRightAction: .nextVideo
        ),
        "spotify-beehive": AppProfileSpec(
            category: .music,
            nameRu: "Spotify",
            subRu: "Управление воспроизведением",
            subEn: "Playback controls",
            topRightAction: .nextVideo
        )
    ]

    private static let videoKeywords = [
        "youtube", "smarttube", "netflix", "kinopoisk", "ivi", "okko", "kion", "wink", "megogo",
        "start", "premier", "twitch", "plex", "kodi", "vlc", "lampa", "hdrezka", "kinopub",
        "disney", "hbo", "appletv", "amediateka", "rutube", "vkvideo", "video"
    ]

    private static let nextTrackVideoKeywords = ["youtube", "smarttube", "plex", "kodi", "vlc"]

    private static let musicKeywords = [
        "spotify", "music", "yandex.music", "deezer", "tidal", "soundcloud", "radio", "audio"
    ]

    private static let browserKeywords = ["browser", "chrome", "firefox", "silk", "webbrowser", "internet"]

    private static let nonCinemaAppKeywords = [
        "youtube", "smarttube", "twitch", "rutube", "vkvideo",
        "photovideo", "mediadiscovery", "livetv", "browser",
        "home", "launcher", "music", "spotify"
    ]

    private static let onlineCinemaExactIds: Set<String> = [
        "com.685631.3411",
        "ivi",
        "tv.beetv.webos",
        "tv.24h.freedommedia",
        "megogo.hd",
        "yota.play",
        "tvigle",
        "com.27668.188461",
        "netflix",
        "amazon",
        "cdp-30",
        "de.benzac.msx"
    ]

    private static let onlineCinemaKeywords = [
        "kinopoisk", "ivi", "okko", "kion", "wink", "megogo", "start",
        "premier", "netflix", "disney", "hbo", "appletv", "amediateka",
        "lampa", "hdrezka", "kinopub", "beetv", "freedommedia", "tvigle",
        "primevideo"
    ]

    static func isOnlineCinemaApp(_ appId: String?) -> Bool {
        guard let appId = appId?.trimmingCharacters(in: .whitespacesAndNewlines), !appId.isEmpty else {
            return false
        }
        let cleaned = appId.lowercased()
        if nonCinemaAppKeywords.contains(where: { cleaned.contains($0) }) { return false }
        if onlineCinemaExactIds.contains(cleaned) { return true }
        return onlineCinemaKeywords.contains(where: { cleaned.contains($0) })
    }

    static func resolve(_ appId: String?) -> AppProfile {
        guard let rawId = appId?.trimmingCharacters(in: .whitespacesAndNewlines), !rawId.isEmpty else {
            return AppProfile(
                category: .homeLauncher,
                displayName: "Smart Hub",
                subtitle: localizedText("Главный экран телевизора", "TV Home Screen")
            )
        }

        let normalizedId = rawId
        if let spec = exactProfiles[normalizedId] {
            return spec.toProfile()
        }

        let lower = normalizedId.lowercased()
        if lower.contains("launcher") || lower.hasSuffix(".home") {
            return AppProfile(
                category: .homeLauncher,
                displayName: "Smart Hub",
                subtitle: localizedText("Главный экран телевизора", "TV Home Screen")
            )
        }
        if lower.contains("livetv") {
            return AppProfile(
                category: .liveTV,
                displayName: localizedText("ТВ-каналы", "Live TV"),
                subtitle: localizedText("Эфирное и кабельное ТВ", "Broadcast & cable TV")
            )
        }
        if browserKeywords.contains(where: { lower.contains($0) }) {
            return AppProfile(
                category: .browser,
                displayName: localizedText("Браузер", "Web Browser"),
                subtitle: localizedText("Тачпад и адресная строка", "Touchpad & URL bar"),
                preferTouchpad: true
            )
        }
        if videoKeywords.contains(where: { lower.contains($0) }) {
            let isNextTrack = nextTrackVideoKeywords.contains(where: { lower.contains($0) })
            return AppProfile(
                category: .videoStreaming,
                displayName: prettyAppName(normalizedId),
                subtitle: localizedText("Видеоплеер и перемотка", "Video player & seek"),
                topRightAction: isNextTrack ? .nextVideo : .fastForward,
                bottomLeftAction: isNextTrack ? .subtitles : .rewind
            )
        }
        if musicKeywords.contains(where: { lower.contains($0) }) {
            return AppProfile(
                category: .music,
                displayName: prettyAppName(normalizedId),
                subtitle: localizedText("Музыкальный плеер", "Music player"),
                topRightAction: .nextVideo
            )
        }
        return AppProfile(
            category: .genericApp,
            displayName: prettyAppName(normalizedId),
            subtitle: normalizedId
        )
    }

    static func displayTitle(for appId: String?, tvTitle: String? = nil) -> String {
        let normalizedId = (appId ?? "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
        if let spec = exactProfiles[normalizedId] {
            return spec.toProfile().displayName
        }
        if let cleanTitle = tvTitle?.trimmingCharacters(in: .whitespacesAndNewlines), !cleanTitle.isEmpty {
            return cleanTitle
        }
        return resolve(appId).displayName
    }

    private static func prettyAppName(_ appId: String) -> String {
        let lastSegment: String
        if let dotIdx = appId.lastIndex(of: ".") {
            let suffix = String(appId[appId.index(after: dotIdx)...])
            lastSegment = suffix.isEmpty ? appId : suffix
        } else {
            lastSegment = appId
        }
        guard let first = lastSegment.first else { return lastSegment }
        return String(first).uppercased() + lastSegment.dropFirst()
    }
}
