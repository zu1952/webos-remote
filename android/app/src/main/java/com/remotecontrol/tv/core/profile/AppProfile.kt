package com.remotecontrol.tv.core.profile

import com.remotecontrol.tv.core.i18n.AppLocaleManager

enum class AppProfileCategory {
    HOME_LAUNCHER,
    VIDEO_STREAMING,
    LIVE_TV,
    BROWSER,
    MUSIC,
    GENERIC_APP
}

enum class MediaSecondaryAction {
    NEXT_VIDEO,
    FAST_FORWARD
}

enum class MediaBottomLeftAction {
    SUBTITLES,
    REWIND
}

data class AppProfile(
    val category: AppProfileCategory,
    val displayName: String,
    val subtitle: String,
    val preferTouchpad: Boolean = false,
    val topRightAction: MediaSecondaryAction = MediaSecondaryAction.FAST_FORWARD,
    val bottomLeftAction: MediaBottomLeftAction = MediaBottomLeftAction.REWIND
)

private data class AppProfileSpec(
    val category: AppProfileCategory,
    val nameRu: String,
    val nameEn: String = nameRu,
    val subRu: String,
    val subEn: String,
    val preferTouchpad: Boolean = false,
    val topRightAction: MediaSecondaryAction = MediaSecondaryAction.FAST_FORWARD,
    val bottomLeftAction: MediaBottomLeftAction = MediaBottomLeftAction.REWIND
) {
    fun toProfile(): AppProfile = AppProfile(
        category = category,
        displayName = localizedText(nameRu, nameEn),
        subtitle = localizedText(subRu, subEn),
        preferTouchpad = preferTouchpad,
        topRightAction = topRightAction,
        bottomLeftAction = bottomLeftAction
    )
}

private data class MultiLangTuple(
    val kk: String,
    val ky: String,
    val uz: String
)

private val APP_TEXT_TRANSLATIONS: Map<String, MultiLangTuple> = mapOf(
    "ТВ-каналы" to MultiLangTuple("ТД арналары", "ТВ каналдар", "TV kanallari"),
    "Браузер" to MultiLangTuple("Браузер", "Браузер", "Brauzer"),
    "Фото и видео" to MultiLangTuple("Фото және видео", "Сүрөт жана видео", "Foto va video"),
    "Новинки кино" to MultiLangTuple("Жаңа фильмдер", "Жаңы тасмалар", "Yangi filmlar"),
    "Настройки" to MultiLangTuple("Баптаулар", "Жөндөөлөр", "Sozlamalar"),
    "Музыка" to MultiLangTuple("Музыка", "Музыка", "Musiqa"),
    "Главный экран телевизора" to MultiLangTuple("Теледидардың басты экраны", "Сыналгынын башкы экраны", "Televizorning boş ekrani"),
    "Главный экран приставки" to MultiLangTuple("Приставканың басты экраны", "Приставканын башкы экраны", "Pristavkaning boş ekrani"),
    "Эфирное и кабельное ТВ" to MultiLangTuple("Эфирлік және кабельдік ТД", "Эфирдик жана кабелдик ТВ", "Efir va kabel TV"),
    "Курсор и ввод URL" to MultiLangTuple("Курсор және URL енгізу", "Курсор жана URL киргизүү", "Kursor va URL kiritiş"),
    "Тачпад и адресная строка" to MultiLangTuple("Тачпад және мекенжай жолы", "Тачпад жана дарек сабы", "Taçpad va manzil satri"),
    "Внешний источник сигнала" to MultiLangTuple("Сыртқы сигнал көзі", "Сыртқы сигнал булагы", "Taşqi signal manbasi"),
    "Воспроизведение, поиск и качество" to MultiLangTuple("Ойнату, іздеу және сапа", "Ойнотуу, издөө жана сапат", "Ijro, qidiriş va sifat"),
    "Воспроизведение и поиск" to MultiLangTuple("Ойнату және іздеу", "Ойнотуу жана издөө", "Ijro va qidiriş"),
    "Плеер и перемотка" to MultiLangTuple("Плеер және айналдыру", "Плеер жана түрүү", "Pleyer va ötkaziş"),
    "Встроенный медиаплеер" to MultiLangTuple("Кіріктірілген медиаплеер", "Орнотулган медиаплеер", "Örnatilgan mediapleyer"),
    "Онлайн-кинотеатр" to MultiLangTuple("Онлайн-кинотеатр", "Онлайн-кинотеатр", "Onlayn-kinoteatr"),
    "Медиаплеер и плейлисты" to MultiLangTuple("Медиаплеер және ойнату тізімдері", "Медиаплеер жана ойнотмо тизмелер", "Mediapleyer va pleylistlar"),
    "Медиасервер" to MultiLangTuple("Медиасервер", "Медиасервер", "Mediaserver"),
    "ТВ-каналы и кино" to MultiLangTuple("ТД арналары мен кино", "ТВ каналдар жана кино", "TV kanallari va kino"),
    "ТВ-каналы и видео" to MultiLangTuple("ТД арналары мен видео", "ТВ каналдар жана видео", "TV kanallari va video"),
    "ТВ, кино и аудиокниги" to MultiLangTuple("ТД, кино және аудиокітаптар", "ТВ, кино жана аудиокитептер", "TV, kino va audiokitoblar"),
    "Видеосервис" to MultiLangTuple("Видеосервис", "Видеосервис", "Videoxizmat"),
    "Стримы и видео" to MultiLangTuple("Стримдер мен видео", "Стримдер жана видео", "Strimlar va video"),
    "Магазин приложений" to MultiLangTuple("Қолданбалар дүкені", "Колдонмолор дүкөнү", "Ilovalar dökoni"),
    "Системные настройки ТВ" to MultiLangTuple("ТД жүйелік баптаулары", "ТВ тутумдук жөндөөлөрү", "TV tizimli sozlamalari"),
    "Медиацентр" to MultiLangTuple("Медиаорталық", "Медиаборбор", "Mediamarkaz"),
    "Видеоплеер" to MultiLangTuple("Видеоплеер", "Видеоплеер", "Videopleyer"),
    "Видеоплеер и перемотка" to MultiLangTuple("Видеоплеер және айналдыру", "Видеоплеер жана түрүү", "Videopleyer va ötkaziş"),
    "Музыкальный плеер" to MultiLangTuple("Музыка ойнатқышы", "Музыка ойноткуч", "Musiqa pleyeri"),
    "Аудиоплеер ТВ" to MultiLangTuple("ТД аудиоплеері", "ТВ аудиоплеер", "TV audiopleyeri"),
    "Управление воспроизведением" to MultiLangTuple("Ойнатуды басқару", "Ойнотууну башкаруу", "Ijroni boşqariş"),
    "Панель управления домом" to MultiLangTuple("Үйді басқару тақтасы", "Үйдү башкаруу панели", "Uyni boşqariş paneli"),
    "Устройства и входы ТВ" to MultiLangTuple("ТД құрылғылары мен кірістері", "ТВ түзмөктөрү жана кириштери", "TV qurilmalari va kirişlari"),
    "Режим разработчика" to MultiLangTuple("Әзірлеуші режимі", "Иштеп чыгуучу режими", "Dasturçi rejimi")
)

private fun localizedText(ru: String, en: String): String {
    val extra = APP_TEXT_TRANSLATIONS[ru]
    return AppLocaleManager.tr(
        ru = ru,
        en = en,
        kk = extra?.kk ?: ru,
        ky = extra?.ky ?: ru,
        uz = extra?.uz ?: en
    )
}

object AppProfileRegistry {

    private val exactProfiles: Map<String, AppProfileSpec> = mapOf(
        // LG webOS system & launcher
        "com.webos.app.home" to AppProfileSpec(
            category = AppProfileCategory.HOME_LAUNCHER,
            nameRu = "Smart Hub",
            subRu = "Главный экран телевизора",
            subEn = "TV Home Screen"
        ),
        "com.webos.app.livetv" to AppProfileSpec(
            category = AppProfileCategory.LIVE_TV,
            nameRu = "ТВ-каналы",
            nameEn = "Live TV",
            subRu = "Эфирное и кабельное ТВ",
            subEn = "Broadcast & cable TV"
        ),
        "com.webos.app.browser" to AppProfileSpec(
            category = AppProfileCategory.BROWSER,
            nameRu = "Браузер",
            nameEn = "Web Browser",
            subRu = "Курсор и ввод URL",
            subEn = "Air Mouse pointer & URL bar",
            preferTouchpad = true
        ),
        "com.webos.app.homeconnect" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "Панель управления домом",
            nameEn = "Home Dashboard",
            subRu = "Устройства и входы ТВ",
            subEn = "TV devices & inputs"
        ),
        "com.webos.app.discovery" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "Apps",
            nameEn = "Apps",
            subRu = "Магазин приложений",
            subEn = "App store"
        ),
        "com.palm.app.settings" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "Настройки",
            nameEn = "Settings",
            subRu = "Системные настройки ТВ",
            subEn = "TV system settings"
        ),
        "com.palmdts.devmode" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "Developer Mode",
            nameEn = "Developer Mode",
            subRu = "Режим разработчика",
            subEn = "Developer tools"
        ),
        "com.webos.app.hdmi1" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "HDMI 1",
            subRu = "Внешний источник сигнала",
            subEn = "External input"
        ),
        "com.webos.app.hdmi2" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "HDMI 2",
            subRu = "Внешний источник сигнала",
            subEn = "External input"
        ),
        "com.webos.app.hdmi3" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "HDMI 3",
            subRu = "Внешний источник сигнала",
            subEn = "External input"
        ),
        "com.webos.app.hdmi4" to AppProfileSpec(
            category = AppProfileCategory.GENERIC_APP,
            nameRu = "HDMI 4",
            subRu = "Внешний источник сигнала",
            subEn = "External input"
        ),

        // Video streaming (LG webOS / webOS Hub app IDs)
        "youtube.leanback.v4" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "YouTube",
            subRu = "Воспроизведение, поиск и качество",
            subEn = "Playback, search & queue",
            topRightAction = MediaSecondaryAction.NEXT_VIDEO,
            bottomLeftAction = MediaBottomLeftAction.SUBTITLES
        ),
        "netflix" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Netflix",
            subRu = "Плеер и перемотка",
            subEn = "Player & seek"
        ),
        "amazon" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Prime Video",
            subRu = "Плеер и перемотка",
            subEn = "Player & seek"
        ),
        "com.webos.app.photovideo" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Фото и видео",
            nameEn = "Photo & Video",
            subRu = "Встроенный медиаплеер",
            subEn = "Built-in media player",
            topRightAction = MediaSecondaryAction.NEXT_VIDEO,
            bottomLeftAction = MediaBottomLeftAction.SUBTITLES
        ),
        "com.webos.app.mediadiscovery" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Media Player",
            subRu = "Встроенный медиаплеер",
            subEn = "Built-in media player",
            topRightAction = MediaSecondaryAction.NEXT_VIDEO,
            bottomLeftAction = MediaBottomLeftAction.SUBTITLES
        ),
        "com.685631.3411" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Кинопоиск",
            nameEn = "Кинопоиск",
            subRu = "Онлайн-кинотеатр",
            subEn = "Streaming cinema"
        ),
        "de.benzac.msx" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Media Station X",
            subRu = "Медиаплеер и плейлисты",
            subEn = "Media player & playlists",
            topRightAction = MediaSecondaryAction.NEXT_VIDEO,
            bottomLeftAction = MediaBottomLeftAction.SUBTITLES
        ),
        "cdp-30" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Plex",
            subRu = "Медиасервер",
            subEn = "Media server",
            topRightAction = MediaSecondaryAction.NEXT_VIDEO,
            bottomLeftAction = MediaBottomLeftAction.SUBTITLES
        ),
        "yota.play" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Okko",
            subRu = "Онлайн-кинотеатр",
            subEn = "Streaming cinema"
        ),
        "ivi" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "IVI",
            nameEn = "IVI",
            subRu = "Онлайн-кинотеатр",
            subEn = "Streaming cinema"
        ),
        "tv.beetv.webos" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "BeeTV",
            subRu = "ТВ-каналы и кино",
            subEn = "TV channels & movies"
        ),
        "tv.24h.freedommedia" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Freedom Media",
            subRu = "ТВ-каналы и видео",
            subEn = "TV channels & video"
        ),
        "megogo.hd" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "MEGOGO",
            subRu = "ТВ, кино и аудиокниги",
            subEn = "TV, cinema & audio"
        ),
        "tvigle" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Tvigle",
            nameEn = "Tvigle",
            subRu = "Онлайн-кинотеатр",
            subEn = "Streaming cinema"
        ),
        "com.27668.188461" to AppProfileSpec(
            category = AppProfileCategory.VIDEO_STREAMING,
            nameRu = "Новинки кино",
            nameEn = "Movie Releases",
            subRu = "Видеосервис",
            subEn = "Video streaming"
        ),
        "com.webos.app.music" to AppProfileSpec(
            category = AppProfileCategory.MUSIC,
            nameRu = "Музыка",
            nameEn = "Music",
            subRu = "Аудиоплеер ТВ",
            subEn = "TV audio player",
            topRightAction = MediaSecondaryAction.NEXT_VIDEO
        ),
        "spotify-beehive" to AppProfileSpec(
            category = AppProfileCategory.MUSIC,
            nameRu = "Spotify",
            subRu = "Управление воспроизведением",
            subEn = "Playback controls",
            topRightAction = MediaSecondaryAction.NEXT_VIDEO
        )
    )

    private val videoKeywords = listOf(
        "youtube", "smarttube", "netflix", "kinopoisk", "ivi", "okko", "kion", "wink", "megogo",
        "start", "premier", "twitch", "plex", "kodi", "vlc", "lampa", "hdrezka", "kinopub",
        "disney", "hbo", "appletv", "amediateka", "rutube", "vkvideo", "video"
    )

    private val nextTrackVideoKeywords = listOf("youtube", "smarttube", "plex", "kodi", "vlc")

    private val musicKeywords = listOf(
        "spotify", "music", "yandex.music", "deezer", "tidal", "soundcloud", "radio", "audio"
    )

    private val browserKeywords = listOf("browser", "chrome", "firefox", "silk", "webbrowser", "internet")

    private val nonCinemaAppKeywords = listOf(
        "youtube", "smarttube", "twitch", "rutube", "vkvideo",
        "photovideo", "mediadiscovery", "livetv", "browser",
        "home", "launcher", "music", "spotify"
    )

    private val onlineCinemaExactIds = setOf(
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
    )

    private val onlineCinemaKeywords = listOf(
        "kinopoisk", "ivi", "okko", "kion", "wink", "megogo", "start",
        "premier", "netflix", "disney", "hbo", "appletv", "amediateka",
        "lampa", "hdrezka", "kinopub", "beetv", "freedommedia", "tvigle",
        "primevideo"
    )

    fun isOnlineCinemaApp(appId: String?): Boolean {
        if (appId.isNullOrBlank()) return false
        val id = appId.trim().lowercase()
        if (id.isEmpty()) return false
        if (nonCinemaAppKeywords.any { id.contains(it) }) return false
        if (id in onlineCinemaExactIds) return true
        return onlineCinemaKeywords.any { id.contains(it) }
    }

    fun resolve(appId: String?): AppProfile {
        if (appId.isNullOrBlank()) {
            return AppProfile(
                category = AppProfileCategory.HOME_LAUNCHER,
                displayName = "Smart Hub",
                subtitle = localizedText("Главный экран телевизора", "TV Home Screen")
            )
        }

        val normalizedId = appId.trim()
        exactProfiles[normalizedId]?.let { return it.toProfile() }

        val lower = normalizedId.lowercase()
        return when {
            lower.contains("launcher") || lower.endsWith(".home") -> AppProfile(
                category = AppProfileCategory.HOME_LAUNCHER,
                displayName = "Smart Hub",
                subtitle = localizedText("Главный экран телевизора", "TV Home Screen")
            )
            lower.contains("livetv") -> AppProfile(
                category = AppProfileCategory.LIVE_TV,
                displayName = localizedText("ТВ-каналы", "Live TV"),
                subtitle = localizedText("Эфирное и кабельное ТВ", "Broadcast & cable TV")
            )
            browserKeywords.any { lower.contains(it) } -> AppProfile(
                category = AppProfileCategory.BROWSER,
                displayName = localizedText("Браузер", "Web Browser"),
                subtitle = localizedText("Тачпад и адресная строка", "Touchpad & URL bar"),
                preferTouchpad = true
            )
            videoKeywords.any { lower.contains(it) } -> AppProfile(
                category = AppProfileCategory.VIDEO_STREAMING,
                displayName = prettyAppName(normalizedId),
                subtitle = localizedText("Видеоплеер и перемотка", "Video player & seek"),
                topRightAction = if (nextTrackVideoKeywords.any { lower.contains(it) }) {
                    MediaSecondaryAction.NEXT_VIDEO
                } else {
                    MediaSecondaryAction.FAST_FORWARD
                },
                bottomLeftAction = if (nextTrackVideoKeywords.any { lower.contains(it) }) {
                    MediaBottomLeftAction.SUBTITLES
                } else {
                    MediaBottomLeftAction.REWIND
                }
            )
            musicKeywords.any { lower.contains(it) } -> AppProfile(
                category = AppProfileCategory.MUSIC,
                displayName = prettyAppName(normalizedId),
                subtitle = localizedText("Музыкальный плеер", "Music player"),
                topRightAction = MediaSecondaryAction.NEXT_VIDEO
            )
            else -> AppProfile(
                category = AppProfileCategory.GENERIC_APP,
                displayName = prettyAppName(normalizedId),
                subtitle = normalizedId
            )
        }
    }

    fun displayTitle(appId: String?, tvTitle: String? = null): String {
        val normalizedId = appId?.trim()?.lowercase().orEmpty()
        exactProfiles[normalizedId]?.let { return it.toProfile().displayName }
        return tvTitle?.trim()?.takeIf { it.isNotEmpty() } ?: resolve(appId).displayName
    }

    private fun prettyAppName(appId: String): String {
        val lastSegment = appId.substringAfterLast('.').ifBlank { appId }
        return lastSegment.replaceFirstChar { it.uppercase() }
    }
}
