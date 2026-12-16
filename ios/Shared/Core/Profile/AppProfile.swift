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
    let kk: String
    let ky: String
    let uz: String
}

enum AppProfileRegistry {
    private static let appTextTranslations: [String: MultiLangTuple] = [
        "ТВ-каналы": MultiLangTuple(kk: "ТД арналары", ky: "ТВ каналдар", uz: "TV kanallari"),
        "Браузер": MultiLangTuple(kk: "Браузер", ky: "Браузер", uz: "Brauzer"),
        "Фото и видео": MultiLangTuple(kk: "Фото және видео", ky: "Сүрөт жана видео", uz: "Foto va video"),
        "Новинки кино": MultiLangTuple(kk: "Жаңа фильмдер", ky: "Жаңы тасмалар", uz: "Yangi filmlar"),
        "Настройки": MultiLangTuple(kk: "Баптаулар", ky: "Жөндөөлөр", uz: "Sozlamalar"),
        "Музыка": MultiLangTuple(kk: "Музыка", ky: "Музыка", uz: "Musiqa"),
        "Главный экран телевизора": MultiLangTuple(kk: "Теледидардың басты экраны", ky: "Сыналгынын башкы экраны", uz: "Televizorning boş ekrani"),
        "Главный экран приставки": MultiLangTuple(kk: "Приставканың басты экраны", ky: "Приставканын башкы экраны", uz: "Pristavkaning boş ekrani"),
        "Эфирное и кабельное ТВ": MultiLangTuple(kk: "Эфирлік және кабельдік ТД", ky: "Эфирдик жана кабелдик ТВ", uz: "Efir va kabel TV"),
        "Курсор и ввод URL": MultiLangTuple(kk: "Курсор және URL енгізу", ky: "Курсор жана URL киргизүү", uz: "Kursor va URL kiritiş"),
        "Тачпад и адресная строка": MultiLangTuple(kk: "Тачпад және мекенжай жолы", ky: "Тачпад жана дарек сабы", uz: "Taçpad va manzil satri"),
        "Внешний источник сигнала": MultiLangTuple(kk: "Сыртқы сигнал көзі", ky: "Сыртқы сигнал булагы", uz: "Taşqi signal manbasi"),
        "Воспроизведение, поиск и качество": MultiLangTuple(kk: "Ойнату, іздеу және сапа", ky: "Ойнотуу, издөө жана сапат", uz: "Ijro, qidiriş va sifat"),
        "Воспроизведение и поиск": MultiLangTuple(kk: "Ойнату және іздеу", ky: "Ойнотуу жана издөө", uz: "Ijro va qidiriş"),
        "Плеер и перемотка": MultiLangTuple(kk: "Плеер және айналдыру", ky: "Плеер жана түрүү", uz: "Pleyer va ötkaziş"),
        "Встроенный медиаплеер": MultiLangTuple(kk: "Кіріктірілген медиаплеер", ky: "Орнотулган медиаплеер", uz: "Örnatilgan mediapleyer"),
        "Онлайн-кинотеатр": MultiLangTuple(kk: "Онлайн-кинотеатр", ky: "Онлайн-кинотеатр", uz: "Onlayn-kinoteatr"),
        "Медиаплеер и плейлисты": MultiLangTuple(kk: "Медиаплеер және ойнату тізімдері", ky: "Медиаплеер жана ойнотмо тизмелер", uz: "Mediapleyer va pleylistlar"),
        "Медиасервер": MultiLangTuple(kk: "Медиасервер", ky: "Медиасервер", uz: "Mediaserver"),
        "ТВ-каналы и кино": MultiLangTuple(kk: "ТД арналары мен кино", ky: "ТВ каналдар жана кино", uz: "TV kanallari va kino"),
        "ТВ-каналы и видео": MultiLangTuple(kk: "ТД арналары мен видео", ky: "ТВ каналдар жана видео", uz: "TV kanallari va video"),
        "ТВ, кино и аудиокниги": MultiLangTuple(kk: "ТД, кино және аудиокітаптар", ky: "ТВ, кино жана аудиокитептер", uz: "TV, kino va audiokitoblar"),
        "Видеосервис": MultiLangTuple(kk: "Видеосервис", ky: "Видеосервис", uz: "Videoxizmat"),
        "Стримы и видео": MultiLangTuple(kk: "Стримдер мен видео", ky: "Стримдер жана видео", uz: "Strimlar va video"),
        "Магазин приложений": MultiLangTuple(kk: "Қолданбалар дүкені", ky: "Колдонмолор дүкөнү", uz: "Ilovalar dökoni"),
        "Системные настройки ТВ": MultiLangTuple(kk: "ТД жүйелік баптаулары", ky: "ТВ тутумдук жөндөөлөрү", uz: "TV tizimli sozlamalari"),
        "Медиацентр": MultiLangTuple(kk: "Медиаорталық", ky: "Медиаборбор", uz: "Mediamarkaz"),
        "Видеоплеер": MultiLangTuple(kk: "Видеоплеер", ky: "Видеоплеер", uz: "Videopleyer"),
        "Видеоплеер и перемотка": MultiLangTuple(kk: "Видеоплеер және айналдыру", ky: "Видеоплеер жана түрүү", uz: "Videopleyer va ötkaziş"),
        "Музыкальный плеер": MultiLangTuple(kk: "Музыка ойнатқышы", ky: "Музыка ойноткуч", uz: "Musiqa pleyeri"),
        "Аудиоплеер ТВ": MultiLangTuple(kk: "ТД аудиоплеері", ky: "ТВ аудиоплеер", uz: "TV audiopleyeri"),
        "Управление воспроизведением": MultiLangTuple(kk: "Ойнатуды басқару", ky: "Ойнотууну башкаруу", uz: "Ijroni boşqariş"),
        "Панель управления домом": MultiLangTuple(kk: "Үйді басқару тақтасы", ky: "Үйдү башкаруу панели", uz: "Uyni boşqariş paneli"),
        "Устройства и входы ТВ": MultiLangTuple(kk: "ТД құрылғылары мен кірістері", ky: "ТВ түзмөктөрү жана кириштери", uz: "TV qurilmalari va kirişlari"),
        "Режим разработчика": MultiLangTuple(kk: "Әзірлеуші режимі", ky: "Иштеп чыгуучу режими", uz: "Dasturçi rejimi")
    ]

    fileprivate static func localizedText(_ ru: String, _ en: String) -> String {
        let extra = appTextTranslations[ru]
        return AppLocaleManager.tr(
            ru: ru,
            en: en,
            kk: extra?.kk ?? ru,
            ky: extra?.ky ?? ru,
            uz: extra?.uz ?? en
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
