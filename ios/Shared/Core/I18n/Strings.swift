import Foundation

enum Strings {
    private static func t(
        _ ru: String,
        _ en: String,
        _ kk: String? = nil,
        _ ky: String? = nil,
        _ uz: String? = nil
    ) -> String {
        AppLocaleManager.tr(ru: ru, en: en, kk: kk ?? ru, ky: ky ?? ru, uz: uz ?? en)
    }

    static var titleSmartTvRemote: String { t("Пульт Smart TV", "Smart TV Remote", "Smart TV Пульт", "Smart TV Пульт", "Smart TV Pult") }
    static var splashSubtitle: String { t("ПУЛЬТ ДЛЯ ТВ", "TV REMOTE", "ТД ПУЛЬТІ", "ТВ ПУЛЬТУ", "TV PULTI") }
    static var splashSearching: String { t("Поиск телевизора...", "Searching for TV...", "Теледидар ізделуде...", "Сыналгы изделүүдө...", "Televizor qidirilmoqda...") }
    static var platformLabelRemote: String { t("Пульт", "Remote", "Пульт", "Пульт", "Pult") }

    static var modeDpad: String { t("Крестовина", "D-Pad", "Бағыттағыш", "Крестче", "Yönaltirgiç") }
    static var modeTouchpad: String { t("Тачпад", "Touchpad", "Тачпад", "Тачпад", "Taçpad") }
    static var modeNumpad: String { "0...9" }
    static var tabSmartHub: String { "Smart Hub" }
    static var tabRemote: String { t("Пульт", "Remote", "Пульт", "Пульт", "Pult") }

    static var actionClose: String { t("Закрыть", "Close", "Жабу", "Жабуу", "Yopiş") }
    static var actionCancel: String { t("Отмена", "Cancel", "Бас тарту", "Жокко чыгаруу", "Bekor qiliş") }
    static var actionDone: String { t("Готово", "Done", "Дайын", "Даяр", "Tayyor") }
    static var actionRetry: String { t("Повторить", "Retry", "Қайталау", "Кайталоо", "Qayta uriniş") }
    static var actionOpen: String { t("Открыть", "Open", "Ашу", "Ачуу", "Oçiş") }
    static var actionWaiting: String { t("Ожидание…", "Waiting…", "Күтуде…", "Күтүүдө…", "Kutilmoqda…") }
    static var actionDelete: String { t("Удалить", "Delete", "Жою", "Өчүрүү", "Öçiriş") }
    static var actionConnect: String { t("Подключить", "Connect", "Қосу", "Туташтыруу", "Ulaş") }
    static var actionConfirm: String { t("Подтвердить", "Confirm", "Растау", "Ырастоо", "Tasdiqlaş") }
    static var actionUnderstand: String { t("Понятно", "Got it", "Түсінікті", "Түшүнүктүү", "Tuşunarli") }
    static var actionSend: String { t("Отправить", "Send", "Жіберу", "Жөнөтүү", "Yuboriş") }
    static var actionClear: String { t("Очистить", "Clear", "Тазалау", "Тазалоо", "Tozalaş") }
    static var actionSearch: String { t("Найти", "Search", "Іздеу", "Издөө", "Qidiriş") }
    static var actionPowerOn: String { t("Включить", "Power On", "Қосу", "Күйгүзүү", "Yoqiş") }
    static var actionPowerOff: String { t("Выключить", "Power Off", "Өшіру", "Өчүрүү", "Öçiriş") }
    static var voicePrompt: String { t("Скажите запрос для ТВ", "Say your query for TV", "ТД үшін сұранысты айтыңыз", "ТВ үчүн сурамды айтыңыз", "TV uçun sörovni ayting") }

    static var languageTitle: String { t("Язык приложения", "App Language", "Қолданба тілі", "Колдонмо тили", "Ilova tili") }
    static var languageButtonCd: String { t("Язык", "Language", "Тіл", "Тил", "Til") }
    static var languageSystem: String { t("Системный (по языку телефона)", "System default", "Жүйелік (телефон тілі бойынша)", "Тутумдук (телефон тили боюнча)", "Tizimli (telefon tili böyiça)") }
    static func languageSystemSubtitle(_ label: String) -> String {
        t("Сейчас: \(label)", "Currently: \(label)", "Қазір: \(label)", "Азыр: \(label)", "Hozir: \(label)")
    }
    static let languageRussian = "Русский"
    static let languageKazakh = "Қазақша"
    static let languageKyrgyz = "Кыргызча"
    static let languageUzbek = "Özbekça"
    static let languageEnglish = "English"

    static var cdHelp: String { t("Справка", "Help", "Анықтама", "Жардам", "Yordam") }
    static var cdAddByIp: String { t("Добавить по IP", "Add by IP", "IP арқылы қосу", "IP аркылуу кошуу", "IP orqali qöşiş") }
    static var cdSearchTv: String { t("Поиск ТВ", "Scan TVs", "ТД іздеу", "ТВ издөө", "TV qidiriş") }
    static var discoveryHintTitle: String { t("Подключение к Smart TV", "Connecting to Smart TV", "Smart TV-ға қосылу", "Smart TV-га туташуу", "Smart TVga ulaniş") }
    static var discoveryHintBody: String {
        t(
            "1. Включите телевизор и убедитесь, что ТВ и телефон в одной Wi-Fi сети (VPN выключен).\n2. Нажмите «Найти ТВ» и выберите ваш телевизор.\n3. Подтвердите подключение на экране ТВ с помощью родного пульта.\n\nЧтобы позже включать выключенный ТВ с телефона: Настройки → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi.",
            "1. Turn on your TV and make sure your TV and phone are on the same Wi-Fi network (VPN off).\n2. Tap \"Find TV\" and select your TV.\n3. Confirm the connection on your TV screen using your TV remote.\n\nTo wake a powered-off TV later from your phone: Settings → All Settings → General → External Devices → TV On With Mobile → Turn on via Wi-Fi.",
            "1. Теледидарды қосыңыз және ТД мен телефон бір Wi-Fi желісінде екеніне көз жеткізіңіз (VPN өшірулі).\n2. «ТД табу» басып, теледидарыңызды таңдаңыз.\n3. Теледидар экранындағы қосылуды ТД-ның өз пультімен растаңыз.\n\nКейін өшірулі ТД-ны телефоннан қосу үшін: Баптаулар → Барлық баптаулар → Жалпы → Сыртқы құрылғылар → ТД-ны мобильді құрылғыдан қосу → Wi-Fi арқылы қосу.",
            "1. Сыналгыны күйгүзүңүз жана ТВ менен телефон бир Wi-Fi тармагында экенин текшериңиз (VPN өчүк).\n2. «ТВ табуу» басып, сыналгыңызды тандаңыз.\n3. Сыналгы экранындагы туташууну ТВнын өз пульту менен ырастаңыз.\n\nКийин өчүк ТВны телефондон күйгүзүү үчүн: Жөндөөлөр → Бардык жөндөөлөр → Жалпы → Сырткы түзмөктөр → ТВны мобилдик түзмөктөн күйгүзүү → Wi-Fi аркылуу күйгүзүү.",
            "1. Televizorni yoqing hamda TV va telefon bir xil Wi-Fi tarmoğida ekanligiga işonç hosil qiling (VPN öçiq).\n2. «TV topiş» tugmasini bosing va televizoringizni tanlang.\n3. Televizor ekranidagi ulanişni TVning öz pulti bilan tasdiqlang.\n\nKeyinroq öçirilgan TVni telefondan yoqiş uçun: Sozlamalar → Barça sozlamalar → Umumiy → Taşqi qurilmalar → TVni mobil qurilmadan yoqiş → Wi-Fi orqali yoqiş."
        )
    }
    static var discoverySearching: String { t("Поиск...", "Searching...", "Іздеу...", "Издөө...", "Qidirilmoqda...") }
    static var discoveryFindTv: String { t("Найти ТВ", "Find TV", "ТД табу", "ТВ табуу", "TV topiş") }
    static var discoveryEnterIp: String { t("Ввести IP", "Enter IP", "IP енгізу", "IP киргизүү", "IP kiritiş") }
    static var discoveryMyDevices: String { t("Мои устройства", "My Devices", "Менің құрылғыларым", "Менин түзмөктөрүм", "Mening qurilmalarim") }
    static var discoveryFoundNetwork: String { t("Найденные в сети", "Found on Network", "Желіден табылғандар", "Тармактан табылгандар", "Tarmoqda topilganlar") }
    static var cdActions: String { t("Действия", "Actions", "Әрекеттер", "Аракеттер", "Amallar") }
    static var addDialogTitle: String { t("Добавить ТВ по IP", "Add TV by IP", "ТД-ны IP арқылы қосу", "ТВны IP аркылуу кошуу", "TVni IP orqali qöşiş") }
    static var addDialogIpLabel: String { t("IP-адрес (например 192.168.8.35)", "IP Address (e.g. 192.168.8.35)", "IP мекенжайы (мысалы, 192.168.8.35)", "IP дареги (мисалы, 192.168.8.35)", "IP manzil (masalan, 192.168.8.35)") }
    static var addDialogNameLabel: String { t("Название (необязательно)", "Name (optional)", "Атауы (міндетті емес)", "Аталышы (милдеттүү эмес)", "Nomi (ixtiyoriy)") }
    static var addDialogMacLabel: String { t("MAC-адрес для WoL (необязательно)", "MAC Address for WoL (optional)", "WoL үшін MAC мекенжайы (міндетті емес)", "WoL үчүн MAC дареги (милдеттүү эмес)", "WoL uçun MAC manzil (ixtiyoriy)") }

    static var statusConnecting: String { t("Подключение...", "Connecting...", "Қосылуда...", "Туташууда...", "Ulanmoqda...") }
    static var statusOffWakeHint: String { t("Выключен • нажмите ⏻ чтобы включить", "Off • press ⏻ to turn on", "Өшірулі • қосу үшін ⏻ басыңыз", "Өчүк • күйгүзүү үчүн ⏻ басыңыз", "Öçirilgan • yoqiş uçun ⏻ bosing") }
    static var statusSleepWakeHint: String { t("В режиме сна • нажмите ⏻ чтобы включить", "In standby • press ⏻ to wake", "Күту режимінде • ояту үшін ⏻ басыңыз", "Уйку режиминде • ойготуу үчүн ⏻ басыңыз", "Kutiş rejimida • uyğotiş uçun ⏻ bosing") }
    static func statusNowApp(_ title: String) -> String {
        t("Сейчас: \(title)", "Now: \(title)", "Қазір: \(title)", "Азыр: \(title)", "Hozir: \(title)")
    }
    static var cdDevicesList: String { t("Список устройств", "Devices list", "Құрылғылар тізімі", "Түзмөктөр тизмеси", "Qurilmalar röyxati") }
    static var cdVolumeDown: String { t("Тише", "Volume down", "Дыбысты азайту", "Үндү азайтуу", "Ovozni pasaytiriş") }
    static var cdVolumeUp: String { t("Громче", "Volume up", "Дыбысты көбейту", "Үндү көбөйтүү", "Ovozni kötariş") }
    static var cdMute: String { t("Без звука", "Mute", "Дыбыссыз", "Үнсүз", "Ovozsiz") }
    static var cdSwitchToSpeakers: String { t("Переключить звук на динамики (удерживайте для настройки)", "Switch sound to speakers (hold to configure)", "Дыбысты динамиктерге ауыстыру (баптау үшін басып тұрыңыз)", "Үндү динамиктерге которуу (жөндөө үчүн басып туруңуз)", "Ovozni karnaylarga ötkaziş (sozlaş uçun bosib turing)") }
    static var cdSwitchToHeadphones: String { t("Переключить звук на наушники (удерживайте для настройки)", "Switch sound to headphones (hold to configure)", "Дыбысты құлаққапқа ауыстыру (баптау үшін басып тұрыңыз)", "Үндү кулакчынга которуу (жөндөө үчүн басып туруңуз)", "Ovozni quloqçinga ötkaziş (sozlaş uçun bosib turing)") }
    static var audioConfigTitle: String { t("Настройка аудио-кнопки", "Audio Button Setup", "Аудио түймесін баптау", "Аудио баскычын жөндөө", "Audio tugmasini sozlaş") }
    static func audioCurrentOnTv(_ label: String) -> String {
        t("Сейчас на ТВ: \(label)", "Current on TV: \(label)", "ТД-дағы ағымдағы: \(label)", "ТВдагы учурдагы: \(label)", "TVdagi joriy: \(label)")
    }
    static var audioRoleSpeakers: String { t("Динамики", "Speakers", "Динамиктер", "Динамиктер", "Karnaylar") }
    static var audioRoleHeadphones: String { t("Наушники", "Headphones", "Құлаққап", "Кулакчын", "Quloqçinlar") }
    static func audioOtherRoleHint(_ role: String) -> String {
        t("Сейчас назначен для «\(role)» (поменяются местами)", "Currently assigned to \"\(role)\" (will swap)", "Қазір «\(role)» үшін тағайындалған (орындары ауысады)", "Азыр «\(role)» үчүн дайындалган (орундары алмашат)", "Hozir \"\(role)\" uçun belgilangan (örni almaşadi)")
    }
    static var audioNowBadge: String { t("Сейчас", "Active", "Белсенді", "Активдүү", "Faol") }
    static var keyboardDialogTitle: String { t("Ввод текста на ТВ", "Type Text on TV", "ТД-да мәтін енгізу", "ТВга текст киргизүү", "TVga matn kiritiş") }
    static var keyboardDialogPlaceholder: String { t("Введите запрос или текст...", "Enter search query or text...", "Сұранысты немесе мәтінді енгізіңіз...", "Сурамды же текстти жазыңыз...", "Sörov yoki matn kiriting...") }
    static var keyboardDeleteCharTv: String { t("Удалить символ на ТВ", "Backspace on TV", "ТД-да таңбаны өшіру", "ТВдагы белгини өчүрүү", "TVda belgini öçiriş") }

    static var nowPlayingFallback: String { t("Сейчас воспроизводится", "Now playing", "Қазір ойнап тұр", "Азыр ойноп жатат", "Hozir ijro etilmoqda") }
    static var nowPlayingPaused: String { t("На паузе", "Paused", "Кідіртілді", "Тыным алынды", "Pauzada") }
    static var nowPlayingIdle: String { t("Ничего не воспроизводится", "Nothing playing", "Ештеңе ойнатылып жатқан жоқ", "Эч нерсе ойнотулбай жатат", "Heç narsa ijro etilmayapti") }
    static var nowPlayingStateActive: String { t("Сейчас играет", "Now playing", "Қазір ойнауда", "Азыр ойнотулууда", "Hozir ijro etilmoqda") }
    static var nowPlayingYtQueueHint: String { t("Нажмите, чтобы открыть очередь воспроизведения", "Tap to open playback queue", "Ойнату кезегін ашу үшін түртіңіз", "Ойнотуу кезегин ачуу үчүн басыңыз", "Ijro navbatini oçiş uçun bosing") }
    static var nowPlayingPlaybackControls: String { t("Управление воспроизведением", "Playback controls", "Ойнатуды басқару", "Ойнотууну башкаруу", "Ijroni boşqariş") }
    static var nowPlayingYtSearchHint: String { t("Найдите ролик через поиск", "Find a video using search", "Іздеу арқылы видео табыңыз", "Издөө аркылуу видео табыңыз", "Qidiruv orqali video toping") }
    static var nowPlayingPickOnTv: String { t("Выберите контент на экране ТВ", "Select content on the TV screen", "ТД экранынан контентті таңдаңыз", "ТВ экранынан контентти тандаңыз", "TV ekranidan kontentni tanlang") }
    static var cdSearchVideos: String { t("Поиск видео", "Search videos", "Видео іздеу", "Видео издөө", "Video qidiriş") }
    static var browserUrlPlaceholder: String { t("Введите URL или поисковый запрос...", "Enter URL or search query...", "URL немесе іздеу сұранысын енгізіңіз...", "URL же издөө сурамын жазыңыз...", "URL yoki qidiruv sörovini kiriting...") }
    static var cdSendToTv: String { t("Отправить на ТВ", "Send to TV", "ТД-ға жіберу", "ТВга жөнөтүү", "TVga yuboriş") }
    static var liveChannelMinus: String { t("Канал −", "Channel −", "Арна −", "Канал −", "Kanal −") }
    static var liveChannelPlus: String { t("Канал +", "Channel +", "Арна +", "Канал +", "Kanal +") }
    static var liveChannelList: String { t("Список каналов", "Channel List", "Арналар тізімі", "Каналдар тизмеси", "Kanallar röyxati") }
    static var cdInfo: String { t("Инфо", "Info", "Ақпарат", "Маалымат", "Maʼlumot") }
    static var cdPause: String { t("Пауза", "Pause", "Кідірту", "Тыным", "Pauza") }
    static var cdPlay: String { t("Воспроизвести", "Play", "Ойнату", "Ойнотуу", "Ijro etiş") }
    static var cdUp: String { t("Вверх", "Up", "Жоғары", "Өйдө", "Yuqoriga") }
    static var cdDown: String { t("Вниз", "Down", "Төмен", "Ылдый", "Pastga") }
    static var cdLeft: String { t("Влево", "Left", "Солға", "Солго", "Çapga") }
    static var cdRight: String { t("Вправо", "Right", "Оңға", "Оңго", "Öngga") }
    static var cdNextVideo: String { t("Следующее видео", "Next video", "Келесі видео", "Кийинки видео", "Keyingi video") }
    static var cdFastForward: String { t("Быстрая перемотка вперёд", "Fast forward", "Алға айналдыру", "Алдыга түрүү", "Oldinga ötkaziş") }
    static var cdSubtitles: String { t("Субтитры", "Subtitles", "Субтитрлер", "Субтитрлер", "Subtitrlar") }
    static var cdFastRewind: String { t("Быстрая перемотка назад", "Rewind", "Артқа айналдыру", "Артка түрүү", "Orqaga ötkaziş") }
    static var cdBack: String { t("Назад", "Back", "Артқа", "Артка", "Orqaga") }

    static func smartHubActiveAppBanner(_ title: String) -> String {
        t("Открыто: \(title) • Управление", "Open: \(title) • Controls", "Ашық: \(title) • Басқару", "Ачык: \(title) • Башкаруу", "Oçiq: \(title) • Boşqariş")
    }
    static var cdOpenActiveApp: String { t("К управлению приложением", "Open app controls", "Қолданбаны басқаруды ашу", "Колдонмону башкарууну ачуу", "Ilova boşqaruvini oçiş") }
    static var smartHubInputsTitle: String { t("Источники сигнала (HDMI / AV)", "Inputs (HDMI / AV)", "Сигнал көздері (HDMI / AV)", "Сигнал булактары (HDMI / AV)", "Signal manbalari (HDMI / AV)") }
    static var smartHubLiveTv: String { t("ТВ (Эфир)", "Live TV", "ТД (Эфир)", "ТВ (Эфир)", "TV (Efir)") }
    static func smartHubAppsTitle(_ count: Int) -> String {
        t("Приложения Smart TV (\(count))", "Smart TV Apps (\(count))", "Smart TV қолданбалары (\(count))", "Smart TV колдонмолору (\(count))", "Smart TV ilovalari (\(count))")
    }
    static func smartHubChannelsChip(_ count: Int) -> String {
        t("Каналы (\(count))", "Channels (\(count))", "Арналар (\(count))", "Каналдар (\(count))", "Kanallar (\(count))")
    }
    static var smartHubLoadingApps: String { t("Загрузка списка приложений с телевизора...", "Loading TV apps list...", "ТД қолданбалар тізімі жүктелуде...", "ТВ колдонмолор тизмеси жүктөлүүдө...", "TV ilovalari röyxati yuklanmoqda...") }

    static var cdInputs: String { t("Входы", "Inputs", "Кірістер", "Кириштер", "Kirişlar") }
    static var cdMic: String { t("Микрофон", "Microphone", "Микрофон", "Микрофон", "Mikrofon") }
    static var touchpadMagicRemote: String { t("Тачпад Air Mouse", "Air Mouse Touchpad", "Air Mouse тачпады", "Air Mouse тачпады", "Air Mouse taçpadi") }
    static var remoteChUp: String { t("Канал +", "CH +", "Арна +", "Канал +", "Kanal +") }
    static var remoteChDown: String { t("Канал −", "CH −", "Арна −", "Канал −", "Kanal −") }
    static var cdTvChannels: String { t("ТВ-каналы", "TV Channels", "ТД арналары", "ТВ каналдар", "TV kanallari") }
    static var cdStop: String { t("Стоп", "Stop", "Тоқтату", "Токтотуу", "Töxtatiş") }
    static var cdHome: String { t("Домой", "Home", "Басты бет", "Башкы бет", "Boş sahifa") }
    static var cdSettings: String { t("Настройки", "Settings", "Баптаулар", "Жөндөөлөр", "Sozlamalar") }
    static var cdExit: String { t("Выход", "Exit", "Шығу", "Чыгуу", "Çiqiş") }
    static var inputsDialogTitle: String { t("Выбор входа", "Select Input", "Кірісті таңдау", "Киришти тандоо", "Kirişni tanlaş") }
    static var statusActive: String { t("Активен", "Active", "Белсенді", "Активдүү", "Faol") }
    static var inputsOpenTvPanel: String { t("Открыть на ТВ", "Open on TV", "ТД-да ашу", "ТВдан ачуу", "TVda oçiş") }
    static var moreParamsTitle: String { t("Параметры", "More Actions", "Қосымша әрекеттер", "Кошумча аракеттер", "Qöşimça amallar") }
    static var paramInfo: String { t("Информация (Info)", "Info", "Ақпарат (Info)", "Маалымат (Info)", "Maʼlumot (Info)") }
    static var paramGuide: String { t("Телегид (Guide)", "Guide", "Бағдарлама (Guide)", "Телегид (Guide)", "Teledastur (Guide)") }
    static var paramSubtitles: String { t("Субтитры (CC)", "Subtitles (CC)", "Субтитрлер (CC)", "Субтитрлер (CC)", "Subtitrlar (CC)") }
    static var paramAudioTrack: String { t("Аудиодорожка (AD)", "Audio Track (AD)", "Аудиожол (AD)", "Аудиожол (AD)", "Audioyölak (AD)") }
    static var paramAllTvSettings: String { t("Все настройки ТВ", "All TV Settings", "Барлық ТД баптаулары", "Бардык ТВ жөндөөлөрү", "Barça TV sozlamalari") }

    static var touchpadSwipeTitle: String { t("Свайп-тачпад", "Swipe Touchpad", "Свайп-тачпад", "Свайп-тачпад", "Svayp-taçpad") }
    static var touchpadConnecting: String { t("Тачпад подключается...", "Touchpad connecting...", "Тачпад қосылуда...", "Тачпад туташууда...", "Taçpad ulanmoqda...") }
    static var touchpadSwipeHint: String { t("Свайп — навигация • Нажатие — OK", "Swipe to navigate • Tap for OK", "Сырғыту — навигация • Түрту — OK", "Сыдыруу — навигация • Басуу — OK", "Suriş — navigatsiya • Bosiş — OK") }
    static var touchpadCursorHint: String { t("Проведите для курсора • Нажмите для выбора", "Slide to move cursor • Tap to click", "Курсор үшін жылжытыңыз • Таңдау үшін түртіңіз", "Курсор үчүн жылдырыңыз • Тандоо үчүн басыңыз", "Kursor uçun suring • Tanlaş uçun bosing") }
    static var touchpadScroll: String { t("Скролл", "Scroll", "Айналдыру", "Айлантуу", "Aylantiriş") }

    static var cdVoiceHoldKeyboard: String { t("Голосовой ввод (удерживайте для клавиатуры)", "Voice input (hold for keyboard)", "Дауыспен енгізу (пернетақта үшін басып тұрыңыз)", "Үн менен киргизүү (баскычтоп үчүн басып туруңуз)", "Ovozli kiritiş (klaviatura uçun bosib turing)") }
    static var cdKeyboardHoldVoice: String { t("Клавиатура (удерживайте для микрофона)", "Keyboard (hold for mic)", "Пернетақта (микрофон үшін басып тұрыңыз)", "Баскычтоп (микрофон үчүн басып туруңуз)", "Klaviatura (mikrofon uçun bosib turing)") }
    static var ytSearchTitle: String { t("Поиск на YouTube", "YouTube Search", "YouTube-тан іздеу", "YouTube издөө", "YouTube qidiruvi") }
    static var ytSearchPlaceholder: String { t("Название видео...", "Video title...", "Видео атауы...", "Видеонун аталышы...", "Video nomi...") }
    static var ytSearchEmptyHint: String { t("Нажмите кнопку ввода (удерживайте для смены микрофона и клавиатуры), затем выберите ролик.", "Tap the input button (hold to switch mic/keyboard), then choose a video.", "Енгізу түймесін басыңыз (микрофон/пернетақтаны ауыстыру үшін басып тұрыңыз), содан кейін роликті таңдаңыз.", "Киргизүү баскычын басыңыз (микрофон/баскычтопту алмаштыруу үчүн басып туруңуз), андан кийин видеону тандаңыз.", "Kiritiş tugmasini bosing (mikrofon/klaviaturani almaştiriş uçun bosib turing), söng videoni tanlang.") }
    static func ytSearchNoResults(_ query: String) -> String {
        t("Ничего не найдено по запросу «\(query)».", "No results for \"\(query)\".", "«\(query)» сұранысы бойынша ештеңе табылмады.", "«\(query)» сурамы боюнча эч нерсе табылган жок.", "\"\(query)\" sörovi böyiça heç narsa topilmadi.")
    }
    static var ytQueueTitle: String { t("Очередь воспроизведения", "Playback Queue", "Ойнату кезегі", "Ойнотуу кезеги", "Ijro navbati") }
    static var ytQueueSubtitleFallback: String { t("Далее на YouTube", "Up next on YouTube", "YouTube-та келесі", "YouTube-та кийинки", "YouTubeda keyingi") }
    static var cdRefreshQueue: String { t("Обновить очередь", "Refresh queue", "Кезекті жаңарту", "Кезекти жаңыртуу", "Navbatni yangilaş") }
    static var ytQueueEmpty: String { t("Сейчас на YouTube ничего не воспроизводится.", "Nothing is currently playing on YouTube.", "Қазір YouTube-та ештеңе ойнатылып жатқан жоқ.", "Азыр YouTube-та эч нерсе ойнотулбай жатат.", "Hozir YouTubeda heç narsa ijro etilmayapti.") }
    static var ytQueueFindVideo: String { t("Найти видео", "Find Video", "Видео табу", "Видео табуу", "Video topiş") }
    static var ytQueueBadgePlaying: String { t("Сейчас играет", "Now playing", "Қазір ойнауда", "Азыр ойноодо", "Hozir ijro etilmoqda") }
    static var ytQueueBadgeUpNext: String { t("Далее на ТВ", "Up next on TV", "ТД-да келесі", "ТВда кийинки", "TVda keyingi") }
    static var cdServiceInfo: String { t("Сервис и инфо", "Service & Info", "Сервис және ақпарат", "Сервис жана маалымат", "Servis va maʼlumot") }
    static var cdCopySn: String { t("Скопировать S/N", "Copy S/N", "S/N көшіру", "S/N көчүрүү", "S/N nusxalaş") }
}
