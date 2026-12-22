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
    val fr: String,
    val es: String,
    val de: String,
    val ar: String,
    val zhHant: String,
    val ko: String,
    val ja: String
)

private val APP_TEXT_TRANSLATIONS: Map<String, MultiLangTuple> = mapOf(
    "ТВ-каналы" to MultiLangTuple("TV en direct", "TV en vivo", "Live-TV", "البث المباشر", "直播電視", "실시간 TV", "ライブTV"),
    "Браузер" to MultiLangTuple("Navigateur web", "Navegador web", "Webbrowser", "متصفح الويب", "網頁瀏覽器", "웹 브라우저", "ウェブブラウザ"),
    "Фото и видео" to MultiLangTuple("Photo et vidéo", "Foto y video", "Foto & Video", "الصور والفيديو", "相片與影片", "사진 및 동영상", "写真・動画"),
    "Новинки кино" to MultiLangTuple("Sorties cinéma", "Estrenos de cine", "Filmneuheiten", "أحدث الأفلام", "電影新片", "최신 영화", "新作映画"),
    "Настройки" to MultiLangTuple("Paramètres", "Ajustes", "Einstellungen", "الإعدادات", "設定", "설정", "設定"),
    "Музыка" to MultiLangTuple("Musique", "Música", "Musik", "الموسيقى", "音樂", "음악", "音楽"),
    "Главный экран телевизора" to MultiLangTuple("Écran d'accueil TV", "Pantalla de inicio del TV", "TV-Startbildschirm", "الشاشة الرئيسية للتلفاز", "電視主畫面", "TV 홈 화면", "テレビのホーム画面"),
    "Главный экран приставки" to MultiLangTuple("Écran d'accueil du boîtier", "Pantalla de inicio del decodificador", "Box-Startbildschirm", "الشاشة الرئيسية للجهاز", "機上盒主畫面", "셋톱박스 홈 화면", "ボックスのホーム画面"),
    "Эфирное и кабельное ТВ" to MultiLangTuple("TV hertzienne et câble", "TV abierta y por cable", "Antennen- & Kabel-TV", "التلفاز الهوائي والكابل", "無線與有線電視", "지상파 및 케이블 TV", "地デジ・ケーブルTV"),
    "Курсор и ввод URL" to MultiLangTuple("Curseur Air Mouse et URL", "Puntero Air Mouse y URL", "Air-Mouse-Zeiger & URL", "مؤشر الماوس وإدخال الرابط", "空中滑鼠游標與網址列", "에어 마우스 포인터 및 URL", "エアマウスカーソルとURL"),
    "Тачпад и адресная строка" to MultiLangTuple("Pavé tactile et barre d'adresse", "Panel táctil y barra de direcciones", "Touchpad & Adressleiste", "لوحة اللمس وشريط العنوان", "觸控板與網址列", "터치패드 및 주소창", "タッチパッドとアドレスバー"),
    "Внешний источник сигнала" to MultiLangTuple("Entrée externe", "Entrada externa", "Externer Eingang", "مدخل خارجي", "外部輸入源", "외부 입력", "外部入力"),
    "Воспроизведение, поиск и качество" to MultiLangTuple("Lecture, recherche et file", "Reproducción, búsqueda y cola", "Wiedergabe, Suche & Liste", "التشغيل والبحث والقائمة", "播放、搜尋與佇列", "재생, 검색 및 대기열", "再生・検索・キュー"),
    "Воспроизведение и поиск" to MultiLangTuple("Lecture et recherche", "Reproducción y búsqueda", "Wiedergabe & Suche", "التشغيل والبحث", "播放與搜尋", "재생 및 검색", "再生・検索"),
    "Плеер и перемотка" to MultiLangTuple("Lecteur et recherche rapide", "Player y avance", "Player & Spulen", "المشغّل والتقديم", "播放器與快轉", "플레이어 및 탐색", "プレーヤーとシーク"),
    "Встроенный медиаплеер" to MultiLangTuple("Lecteur multimédia intégré", "Reproductor integrado", "Integrierter Mediaplayer", "مشغل الوسائط المدمج", "內建媒體播放器", "내장 미디어 플레이어", "内蔵メディアプレーヤー"),
    "Онлайн-кинотеатр" to MultiLangTuple("Cinéma en streaming", "Cine en streaming", "Streaming-Kino", "سينما البث", "線上電影院", "스트리밍 영화관", "オンラインシアター"),
    "Медиаплеер и плейлисты" to MultiLangTuple("Lecteur et listes de lecture", "Reproductor y listas", "Mediaplayer & Playlists", "مشغل الوسائط والقوائم", "媒體播放器與播放清單", "미디어 플레이어 및 재생목록", "メディアプレーヤーとプレイリスト"),
    "Медиасервер" to MultiLangTuple("Serveur multimédia", "Servidor multimedia", "Medienserver", "خادم الوسائط", "媒體伺服器", "미디어 서버", "メディアサーバー"),
    "ТВ-каналы и кино" to MultiLangTuple("Chaînes TV et films", "Canales de TV y películas", "TV-Sender & Filme", "قنوات التلفاز والأفلام", "電視頻道與電影", "TV 채널 및 영화", "TVチャンネルと映画"),
    "ТВ-каналы и видео" to MultiLangTuple("Chaînes TV et vidéo", "Canales de TV y video", "TV-Sender & Video", "قنوات التلفاز والفيديو", "電視頻道與影片", "TV 채널 및 동영상", "TVチャンネルと動画"),
    "ТВ, кино и аудиокниги" to MultiLangTuple("TV, cinéma et audio", "TV, cine y audio", "TV, Kino & Audio", "تلفاز وسينما وصوتيات", "電視、電影與有聲書", "TV, 영화 및 오디오", "TV・映画・オーディオ"),
    "Видеосервис" to MultiLangTuple("Service vidéo", "Servicio de video", "Videostreaming", "خدمة فيديو", "影音串流", "비디오 스트리밍", "動画配信"),
    "Стримы и видео" to MultiLangTuple("Streams et vidéo", "Streams y video", "Streams & Video", "البث والفيديو", "直播與影片", "스트림 및 동영상", "配信と動画"),
    "Магазин приложений" to MultiLangTuple("Boutique d'applications", "Tienda de aplicaciones", "App-Store", "متجر التطبيقات", "應用程式商店", "앱 스토어", "アプリストア"),
    "Системные настройки ТВ" to MultiLangTuple("Paramètres système TV", "Ajustes del sistema del TV", "TV-Systemeinstellungen", "إعدادات نظام التلفاز", "電視系統設定", "TV 시스템 설정", "テレビのシステム設定"),
    "Медиацентр" to MultiLangTuple("Centre multimédia", "Centro multimedia", "Mediacenter", "مركز الوسائط", "媒體中心", "미디어 센터", "メディアセンター"),
    "Видеоплеер" to MultiLangTuple("Lecteur vidéo", "Reproductor de video", "Videoplayer", "مشغل فيديو", "影片播放器", "동영상 플레이어", "動画プレーヤー"),
    "Видеоплеер и перемотка" to MultiLangTuple("Lecteur vidéo et avance", "Reproductor de video y avance", "Videoplayer & Spulen", "مشغل الفيديو والتقديم", "影片播放器與快轉", "동영상 플레이어 및 탐색", "動画プレーヤーとシーク"),
    "Музыкальный плеер" to MultiLangTuple("Lecteur de musique", "Reproductor de música", "Musikplayer", "مشغل موسيقى", "音樂播放器", "음악 플레이어", "音楽プレーヤー"),
    "Аудиоплеер ТВ" to MultiLangTuple("Lecteur audio TV", "Reproductor de audio TV", "TV-Audioplayer", "مشغل صوت التلفاز", "電視音訊播放器", "TV 오디오 플레이어", "テレビ用オーディオプレーヤー"),
    "Управление воспроизведением" to MultiLangTuple("Contrôles de lecture", "Controles de reproducción", "Wiedergabesteuerung", "التحكم في التشغيل", "播放控制", "재생 제어", "再生コントロール"),
    "Панель управления домом" to MultiLangTuple("Tableau de bord maison", "Panel del hogar", "Home-Dashboard", "لوحة تحكم المنزل", "家庭控制面板", "홈 대시보드", "ホームダッシュボード"),
    "Устройства и входы ТВ" to MultiLangTuple("Appareils et entrées TV", "Dispositivos y entradas del TV", "TV-Geräte & Eingänge", "أجهزة ومداخل التلفاز", "電視裝置與輸入源", "TV 기기 및 입력", "テレビの機器と入力"),
    "Режим разработчика" to MultiLangTuple("Outils développeur", "Herramientas de desarrollo", "Entwicklertools", "أدوات المطور", "開發者工具", "개발자 도구", "開発者ツール")
)

private fun localizedText(ru: String, en: String): String {
    val extra = APP_TEXT_TRANSLATIONS[ru]
    return AppLocaleManager.tr(
        ru = ru,
        en = en,
        fr = extra?.fr ?: en,
        es = extra?.es ?: en,
        de = extra?.de ?: en,
        ar = extra?.ar ?: en,
        zhHant = extra?.zhHant ?: en,
        ko = extra?.ko ?: en,
        ja = extra?.ja ?: en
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
