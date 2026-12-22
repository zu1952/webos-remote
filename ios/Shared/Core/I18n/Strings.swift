import Foundation

enum Strings {
    private static func t(
        _ ru: String,
        _ en: String,
        _ fr: String? = nil,
        _ es: String? = nil,
        _ de: String? = nil,
        _ ar: String? = nil,
        _ zhHant: String? = nil,
        _ ko: String? = nil,
        _ ja: String? = nil
    ) -> String {
        AppLocaleManager.tr(
            ru: ru,
            en: en,
            fr: fr ?? en,
            es: es ?? en,
            de: de ?? en,
            ar: ar ?? en,
            zhHant: zhHant ?? en,
            ko: ko ?? en,
            ja: ja ?? en
        )
    }

    static var titleSmartTvRemote: String { t("Пульт Smart TV", "Smart TV Remote", "Télécommande Smart TV", "Control Smart TV", "Smart-TV-Fernbedienung", "ريموت Smart TV", "智慧電視遙控器", "스마트 TV 리모컨", "スマートTVリモコン") }
    static var splashSubtitle: String { t("ПУЛЬТ ДЛЯ ТВ", "TV REMOTE", "TÉLÉCOMMANDE TV", "CONTROL REMOTO TV", "TV-FERNBEDIENUNG", "جهاز تحكم التلفاز", "電視遙控器", "TV 리모컨", "TVリモコン") }
    static var splashSearching: String { t("Поиск телевизора...", "Searching for TV...", "Recherche du téléviseur...", "Buscando televisor...", "Suche nach Fernseher...", "جارٍ البحث عن التلفاز...", "正在搜尋電視...", "TV 검색 중...", "テレビを検索中...") }
    static var platformLabelRemote: String { t("Пульт", "Remote", "Télécommande", "Control", "Fernbedienung", "ريموت", "遙控器", "리모컨", "リモコン") }

    static var modeDpad: String { t("Крестовина", "D-Pad", "Flèches", "Cruceta", "Steuerkreuz", "الأسهم", "方向鍵", "방향키", "十字キー") }
    static var modeTouchpad: String { t("Тачпад", "Touchpad", "Pavé tactile", "Panel táctil", "Touchpad", "لوحة اللمس", "觸控板", "터치패드", "タッチパッド") }
    static var modeNumpad: String { "0...9" }
    static var tabSmartHub: String { "Smart Hub" }
    static var tabRemote: String { t("Пульт", "Remote", "Télécommande", "Control", "Fernbedienung", "الريموت", "遙控器", "리모컨", "リモコン") }

    static var actionClose: String { t("Закрыть", "Close", "Fermer", "Cerrar", "Schließen", "إغلاق", "關閉", "닫기", "閉じる") }
    static var actionCancel: String { t("Отмена", "Cancel", "Annuler", "Cancelar", "Abbrechen", "إلغاء", "取消", "취소", "キャンセル") }
    static var actionDone: String { t("Готово", "Done", "Terminé", "Listo", "Fertig", "تم", "完成", "완료", "完了") }
    static var actionRetry: String { t("Повторить", "Retry", "Réessayer", "Reintentar", "Wiederholen", "إعادة المحاولة", "重試", "다시 시도", "再試行") }
    static var actionOpen: String { t("Открыть", "Open", "Ouvrir", "Abrir", "Öffnen", "فتح", "開啟", "열기", "開く") }
    static var actionWaiting: String { t("Ожидание…", "Waiting…", "En attente…", "Esperando…", "Warten…", "جارٍ الانتظار…", "等待中…", "대기 중…", "待機中…") }
    static var actionDelete: String { t("Удалить", "Delete", "Supprimer", "Eliminar", "Löschen", "حذف", "刪除", "삭제", "削除") }
    static var actionConnect: String { t("Подключить", "Connect", "Connecter", "Conectar", "Verbinden", "اتصال", "連線", "연결", "接続") }
    static var actionConfirm: String { t("Подтвердить", "Confirm", "Confirmer", "Confirmar", "Bestätigen", "تأكيد", "確認", "확인", "確認") }
    static var actionUnderstand: String { t("Понятно", "Got it", "Compris", "Entendido", "Verstanden", "حسناً", "了解", "확인", "了解") }
    static var actionSend: String { t("Отправить", "Send", "Envoyer", "Enviar", "Senden", "إرسال", "傳送", "보내기", "送信") }
    static var actionClear: String { t("Очистить", "Clear", "Effacer", "Limpiar", "Leeren", "مسح", "清除", "지우기", "クリア") }
    static var actionSearch: String { t("Найти", "Search", "Rechercher", "Buscar", "Suchen", "بحث", "搜尋", "검색", "検索") }
    static var actionPowerOn: String { t("Включить", "Power On", "Allumer", "Encender", "Einschalten", "تشغيل", "開機", "전원 켜기", "電源オン") }
    static var actionPowerOff: String { t("Выключить", "Power Off", "Éteindre", "Apagar", "Ausschalten", "إيقاف", "關機", "전원 끄기", "電源オフ") }
    static var voicePrompt: String { t("Скажите запрос для ТВ", "Say your query for TV", "Dictez votre recherche pour la TV", "Di tu búsqueda para el TV", "Suchanfrage für den TV sprechen", "تحدث بعبارة البحث للتلفاز", "請說出要搜尋的內容", "TV 검색어를 말씀하세요", "テレビで検索する内容と話してください") }

    static var languageTitle: String { t("Язык приложения", "App Language", "Langue de l'application", "Idioma de la aplicación", "App-Sprache", "لغة التطبيق", "應用程式語言", "앱 언어", "アプリの言語") }
    static var languageButtonCd: String { t("Язык", "Language", "Langue", "Idioma", "Sprache", "اللغة", "語言", "언어", "言語") }
    static var languageSystem: String { t("Системный (по языку телефона)", "System default", "Langue du système", "Predeterminado del sistema", "Systemstandard", "لغة النظام الافتراضية", "跟隨系統", "시스템 기본값", "システム設定に従う") }
    static func languageSystemSubtitle(_ label: String) -> String {
        t("Сейчас: \(label)", "Currently: \(label)", "Actuellement : \(label)", "Actual: \(label)", "Aktuell: \(label)", "الحالية: \(label)", "目前：\(label)", "현재: \(label)", "現在：\(label)")
    }
    static let languageEnglish = "English"
    static let languageRussian = "Русский"
    static let languageFrench = "Français"
    static let languageSpanish = "Español"
    static let languageGerman = "Deutsch"
    static let languageArabic = "العربية (الإمارات)"
    static let languageChineseTraditional = "繁體中文"
    static let languageKorean = "한국어"
    static let languageJapanese = "日本語"

    static var cdHelp: String { t("Справка", "Help", "Aide", "Ayuda", "Hilfe", "مساعدة", "說明", "도움말", "ヘルプ") }
    static var cdAddByIp: String { t("Добавить по IP", "Add by IP", "Ajouter par IP", "Agregar por IP", "Per IP hinzufügen", "إضافة عبر IP", "透過 IP 新增", "IP로 추가", "IPで追加") }
    static var cdSearchTv: String { t("Поиск ТВ", "Scan TVs", "Rechercher des TV", "Buscar televisores", "TVs suchen", "البحث عن التلفاز", "搜尋電視", "TV 검색", "テレビを検索") }
    static var discoveryHintTitle: String { t("Подключение к Smart TV", "Connecting to Smart TV", "Connexion au Smart TV", "Conectar al Smart TV", "Mit Smart TV verbinden", "الاتصال بتلفاز Smart TV", "連線至智慧電視", "스마트 TV 연결", "スマートTVへの接続") }
    static var discoveryHintBody: String { t("1. Включите телевизор и убедитесь, что ТВ и телефон в одной Wi-Fi сети (VPN выключен).\n2. Нажмите «Найти ТВ» и выберите ваш телевизор.\n3. Подтвердите подключение на экране ТВ.\n\nЧтобы позже включать выключенный ТВ с телефона: Настройки → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi.", "1. Turn on your TV and make sure your TV and phone are on the same Wi-Fi network (VPN off).\n2. Tap \"Find TV\" and select your TV.\n3. Accept the pairing prompt on your TV screen.\n\nTo wake a powered-off TV later from your phone: Settings → All Settings → General → External Devices → TV On With Mobile → Turn on via Wi-Fi.", "1. Allumez votre TV et vérifiez que la TV et le téléphone sont sur le même réseau Wi-Fi (VPN désactivé).\n2. Appuyez sur « Trouver la TV » et sélectionnez votre téléviseur.\n3. Acceptez la demande d'association sur l'écran de la TV.\n\nPour allumer la TV éteinte depuis votre téléphone plus tard : Paramètres → Tous les paramètres → Général → Appareils externes → Allumage TV via mobile → Activer via Wi-Fi.", "1. Enciende tu TV y asegúrate de que el TV y el teléfono estén en la misma red Wi-Fi (VPN desactivada).\n2. Toca \"Buscar TV\" y selecciona tu televisor.\n3. Acepta la solicitud de vinculación en la pantalla del TV.\n\nPara encender el TV apagado desde tu teléfono más tarde: Ajustes → Todos los ajustes → General → Dispositivos externos → Encender TV con móvil → Activar mediante Wi-Fi.", "1. Schalte deinen TV ein und stelle sicher, dass TV und Smartphone im selben WLAN sind (VPN aus).\n2. Tippe auf \"TV suchen\" und wähle deinen Fernseher aus.\n3. Bestätige die Kopplung auf dem TV-Bildschirm.\n\nUm einen ausgeschalteten TV später per Smartphone einzuschalten: Einstellungen → Alle Einstellungen → Allgemein → Externe Geräte → TV über Mobilgerät einschalten → Über WLAN einschalten.", "1. شغّل التلفاز وتأكد من اتصال التلفاز والهاتف بنفس شبكة Wi-Fi (مع إيقاف VPN).\n2. اضغط على «البحث عن التلفاز» واختر تلفازك.\n3. وافق على طلب الاقتران على شاشة التلفاز.\n\nلتشغيل التلفاز لاحقاً من هاتفك وهو مغلق: الإعدادات ← جميع الإعدادات ← عام ← الأجهزة الخارجية ← تشغيل التلفاز عبر الهاتف ← التشغيل عبر Wi-Fi.", "1. 開啟電視，並確認電視與手機連接至同一個 Wi-Fi 網路（請關閉 VPN）。\n2. 點擊「尋找電視」並選擇您的電視。\n3. 在電視螢幕上確認配對請求。\n\n若之後想從手機喚醒已關機的電視：設定 → 所有設定 → 一般 → 外部裝置 → 以行動裝置開啟電視 → 透過 Wi-Fi 開啟。", "1. TV를 켜고 TV와 휴대폰이 같은 Wi-Fi 네트워크에 연결되어 있는지 확인하세요(VPN 끄기).\n2. \"TV 찾기\"를 눌러 TV를 선택하세요.\n3. TV 화면에서 페어링 요청을 수락하세요.\n\n나중에 꺼진 TV를 휴대폰으로 켜려면: 설정 → 전체 설정 → 일반 → 외부 기기 → 모바일로 TV 켜기 → Wi-Fi로 켜기.", "1. テレビの電源を入れ、テレビとスマートフォンが同じWi-Fiネットワークに接続されていることを確認してください（VPNオフ）。\n2. 「テレビを探す」をタップし、お使いのテレビを選択してください。\n3. テレビ画面でペアリングを承認してください。\n\n電源オフのテレビをスマホから起動するには：設定 → すべての設定 → 一般 → 外部機器 → モバイルでTVを起動 → Wi-Fi経由でオン。") }
    static var discoverySearching: String { t("Поиск...", "Searching...", "Recherche...", "Buscando...", "Suche...", "جارٍ البحث...", "搜尋中...", "검색 중...", "検索中...") }
    static var discoveryFindTv: String { t("Найти ТВ", "Find TV", "Trouver la TV", "Buscar TV", "TV suchen", "البحث عن التلفاز", "尋找電視", "TV 찾기", "テレビを探す") }
    static var discoveryEnterIp: String { t("Ввести IP", "Enter IP", "Saisir l'IP", "Ingresar IP", "IP eingeben", "إدخال IP", "輸入 IP", "IP 입력", "IPを入力") }
    static var discoveryMyDevices: String { t("Мои устройства", "My Devices", "Mes appareils", "Mis dispositivos", "Meine Geräte", "أجهزتي", "我的裝置", "내 기기", "マイデバイス") }
    static var discoveryFoundNetwork: String { t("Найденные в сети", "Found on Network", "Trouvés sur le réseau", "Encontrados en la red", "Im Netzwerk gefunden", "الأجهزة المكتشفة", "在網路中找到", "네트워크에서 발견됨", "ネットワーク上で検出") }
    static var cdActions: String { t("Действия", "Actions", "Actions", "Acciones", "Aktionen", "إجراءات", "操作", "작업", "操作") }
    static var addDialogTitle: String { t("Добавить ТВ по IP", "Add TV by IP", "Ajouter une TV par IP", "Agregar TV por IP", "TV per IP hinzufügen", "إضافة تلفاز عبر IP", "透過 IP 新增電視", "IP로 TV 추가", "IPでテレビを追加") }
    static var addDialogIpLabel: String { t("IP-адрес (например 192.168.8.35)", "IP Address (e.g. 192.168.8.35)", "Adresse IP (ex. 192.168.8.35)", "Dirección IP (ej. 192.168.8.35)", "IP-Adresse (z. B. 192.168.8.35)", "عنوان IP (مثال: 192.168.8.35)", "IP 位址（例如 192.168.8.35）", "IP 주소 (예: 192.168.8.35)", "IPアドレス（例：192.168.8.35）") }
    static var addDialogNameLabel: String { t("Название (необязательно)", "Name (optional)", "Nom (facultatif)", "Nombre (opcional)", "Name (optional)", "الاسم (اختياري)", "名稱（選填）", "이름 (선택 사항)", "名前（任意）") }
    static var addDialogMacLabel: String { t("MAC-адрес для WoL (необязательно)", "MAC Address for WoL (optional)", "Adresse MAC pour WoL (facultatif)", "Dirección MAC para WoL (opcional)", "MAC-Adresse für WoL (optional)", "عنوان MAC لـ WoL (اختياري)", "WoL 用 MAC 位址（選填）", "WoL용 MAC 주소 (선택 사항)", "WoL用MACアドレス（任意）") }

    static var statusConnecting: String { t("Подключение...", "Connecting...", "Connexion...", "Conectando...", "Verbindung wird hergestellt...", "جارٍ الاتصال...", "連線中...", "연결 중...", "接続中...") }
    static var statusOffWakeHint: String { t("Выключен • нажмите ⏻ чтобы включить", "Off • press ⏻ to turn on", "Éteint • appuyez sur ⏻ pour allumer", "Apagado • pulsa ⏻ para encender", "Aus • ⏻ drücken zum Einschalten", "مطفأ • اضغط ⏻ للتشغيل", "已關機 • 按 ⏻ 開機", "꺼짐 • ⏻ 버튼을 눌러 켜기", "オフ • ⏻ を押してオンにする") }
    static var statusSleepWakeHint: String { t("В режиме сна • нажмите ⏻ чтобы включить", "In standby • press ⏻ to wake", "En veille • appuyez sur ⏻ pour réveiller", "En espera • pulsa ⏻ para despertar", "Standby • ⏻ drücken zum Aufwecken", "في وضع السكون • اضغط ⏻ للإيقاظ", "待機中 • 按 ⏻ 喚醒", "대기 중 • ⏻ 버튼을 눌러 깨우기", "スタンバイ中 • ⏻ を押して起動") }
    static func statusNowApp(_ title: String) -> String {
        t("Сейчас: \(title)", "Now: \(title)", "En cours : \(title)", "Ahora: \(title)", "Aktiv: \(title)", "الآن: \(title)", "目前：\(title)", "현재: \(title)", "現在：\(title)")
    }
    static var cdDevicesList: String { t("Список устройств", "Devices list", "Liste des appareils", "Lista de dispositivos", "Geräteliste", "قائمة الأجهزة", "裝置清單", "기기 목록", "デバイス一覧") }
    static var cdVolumeDown: String { t("Тише", "Volume down", "Baisser le volume", "Bajar volumen", "Leiser", "خفض الصوت", "降低音量", "볼륨 낮추기", "音量を下げる") }
    static var cdVolumeUp: String { t("Громче", "Volume up", "Monter le volume", "Subir volumen", "Lauter", "رفع الصوت", "提高音量", "볼륨 높이기", "音量を上げる") }
    static var cdMute: String { t("Без звука", "Mute", "Muet", "Silenciar", "Stummschalten", "كتم الصوت", "靜音", "음소거", "消音") }
    static var cdSwitchToSpeakers: String { t("Переключить звук на динамики (удерживайте для настройки)", "Switch sound to speakers (hold to configure)", "Basculer le son sur les haut-parleurs (maintenir pour configurer)", "Cambiar audio a altavoces (mantén pulsado para configurar)", "Ton auf Lautsprecher umschalten (halten zum Einrichten)", "تحويل الصوت إلى السماعات (اضغط مطولاً للإعداد)", "切換聲音至揚聲器（長按進行設定）", "스피커로 전환 (길게 눌러 설정)", "スピーカーに切り替え（長押しで設定）") }
    static var cdSwitchToHeadphones: String { t("Переключить звук на наушники (удерживайте для настройки)", "Switch sound to headphones (hold to configure)", "Basculer le son sur le casque (maintenir pour configurer)", "Cambiar audio a auriculares (mantén pulsado para configurar)", "Ton auf Kopfhörer umschalten (halten zum Einrichten)", "تحويل الصوت إلى سماعات الرأس (اضغط مطولاً للإعداد)", "切換聲音至耳機（長按進行設定）", "헤드폰으로 전환 (길게 눌러 설정)", "ヘッドホンに切り替え（長押しで設定）") }
    static var audioConfigTitle: String { t("Настройка аудио-кнопки", "Audio Button Setup", "Configuration du bouton audio", "Configuración del botón de audio", "Audio-Tasten-Einrichtung", "إعداد زر الصوت", "音訊按鈕設定", "오디오 버튼 설정", "音声ボタンの設定") }
    static func audioCurrentOnTv(_ label: String) -> String {
        t("Сейчас на ТВ: \(label)", "Current on TV: \(label)", "Actuel sur la TV : \(label)", "Actual en el TV: \(label)", "Aktuell am TV: \(label)", "الحالي على التلفاز: \(label)", "電視目前輸出：\(label)", "현재 TV 출력: \(label)", "テレビの現在の出力：\(label)")
    }
    static var audioRoleSpeakers: String { t("Динамики", "Speakers", "Haut-parleurs", "Altavoces", "Lautsprecher", "السماعات", "揚聲器", "스피커", "スピーカー") }
    static var audioRoleHeadphones: String { t("Наушники", "Headphones", "Casque", "Auriculares", "Kopfhörer", "سماعات الرأس", "耳機", "헤드폰", "ヘッドホン") }
    static func audioOtherRoleHint(_ role: String) -> String {
        t("Сейчас назначен для «\(role)» (поменяются местами)", "Currently assigned to \"\(role)\" (will swap)", "Actuellement attribué à « \(role) » (sera inversé)", "Asignado actualmente a \"\(role)\" (se intercambiarán)", "Derzeit \"\(role)\" zugewiesen (wird getauscht)", "مُعيّن حالياً لـ «\(role)» (سيتم التبديل)", "目前已指派給「\(role)」（將會互換）", "현재 \"\(role)\"에 지정됨 (서로 바뀜)", "現在「\(role)」に割り当て中（入れ替わります）")
    }
    static var audioNowBadge: String { t("Сейчас", "Active", "Actif", "Activo", "Aktiv", "نشط", "使用中", "사용 중", "使用中") }
    static var keyboardDialogTitle: String { t("Ввод текста на ТВ", "Type Text on TV", "Saisir du texte sur la TV", "Escribir texto en el TV", "Text auf dem TV eingeben", "كتابة نص على التلفاز", "在電視上輸入文字", "TV에 텍스트 입력", "テレビにテキストを入力") }
    static var keyboardDialogPlaceholder: String { t("Введите запрос или текст...", "Enter search query or text...", "Saisissez une recherche ou du texte...", "Ingresa una búsqueda o texto...", "Suchbegriff oder Text eingeben...", "أدخل عبارة بحث أو نصاً...", "輸入搜尋關鍵字或文字...", "검색어 또는 텍스트 입력...", "検索語やテキストを入力...") }
    static var keyboardDeleteCharTv: String { t("Удалить символ на ТВ", "Backspace on TV", "Effacer un caractère sur la TV", "Borrar carácter en el TV", "Zeichen auf dem TV löschen", "حذف حرف على التلفاز", "在電視上刪除字元", "TV에서 한 글자 지우기", "テレビで1文字削除") }

    static var nowPlayingFallback: String { t("Сейчас воспроизводится", "Now playing", "Lecture en cours", "Reproduciendo ahora", "Wird abgespielt", "قيد التشغيل الآن", "正在播放", "재생 중", "再生中") }
    static var nowPlayingPaused: String { t("На паузе", "Paused", "En pause", "En pausa", "Pausiert", "متوقف مؤقتاً", "已暫停", "일시 정지", "一時停止中") }
    static var nowPlayingIdle: String { t("Ничего не воспроизводится", "Nothing playing", "Aucune lecture en cours", "Nada en reproducción", "Keine Wiedergabe", "لا يوجد تشغيل حالياً", "目前沒有播放內容", "재생 중인 항목 없음", "再生中の項目はありません") }
    static var nowPlayingStateActive: String { t("Сейчас играет", "Now playing", "Lecture en cours", "Reproduciendo", "Wird abgespielt", "يعمل الآن", "正在播放", "재생 중", "再生中") }
    static var nowPlayingYtQueueHint: String { t("Нажмите, чтобы открыть очередь воспроизведения", "Tap to open playback queue", "Appuyez pour ouvrir la file d'attente", "Toca para abrir la cola de reproducción", "Tippen, um die Wiedergabeliste zu öffnen", "اضغط لفتح قائمة التشغيل", "點擊開啟播放佇列", "탭하여 재생 대기열 열기", "タップして再生キューを開く") }
    static var nowPlayingPlaybackControls: String { t("Управление воспроизведением", "Playback controls", "Contrôles de lecture", "Controles de reproducción", "Wiedergabesteuerung", "التحكم في التشغيل", "播放控制", "재생 제어", "再生コントロール") }
    static var nowPlayingYtSearchHint: String { t("Найдите ролик через поиск", "Find a video using search", "Trouvez une vidéo via la recherche", "Encuentra un video mediante la búsqueda", "Video über die Suche finden", "اعثر على فيديو عبر البحث", "透過搜尋尋找影片", "검색으로 동영상 찾기", "検索して動画を見つける") }
    static var nowPlayingPickOnTv: String { t("Выберите контент на экране ТВ", "Select content on the TV screen", "Sélectionnez le contenu sur l'écran de la TV", "Selecciona contenido en la pantalla del TV", "Inhalt auf dem TV-Bildschirm auswählen", "اختر المحتوى على شاشة التلفاز", "請在電視螢幕上選擇內容", "TV 화면에서 콘텐츠 선택", "テレビ画面でコンテンツを選択してください") }
    static var cdSearchVideos: String { t("Поиск видео", "Search videos", "Rechercher des vidéos", "Buscar videos", "Videos suchen", "البحث عن فيديو", "搜尋影片", "동영상 검색", "動画を検索") }
    static var browserUrlPlaceholder: String { t("Введите URL или поисковый запрос...", "Enter URL or search query...", "Saisissez une URL ou une recherche...", "Ingresa una URL o búsqueda...", "URL oder Suchbegriff eingeben...", "أدخل رابطاً أو عبارة بحث...", "輸入網址或搜尋關鍵字...", "URL 또는 검색어 입력...", "URLまたは検索語を入力...") }
    static var cdSendToTv: String { t("Отправить на ТВ", "Send to TV", "Envoyer vers la TV", "Enviar al TV", "An TV senden", "إرسال إلى التلفاز", "傳送至電視", "TV로 보내기", "テレビに送信") }
    static var liveChannelMinus: String { t("Канал −", "Channel −", "Chaîne −", "Canal −", "Kanal −", "القناة −", "頻道 −", "채널 −", "チャンネル −") }
    static var liveChannelPlus: String { t("Канал +", "Channel +", "Chaîne +", "Canal +", "Kanal +", "القناة +", "頻道 +", "채널 +", "チャンネル +") }
    static var liveChannelList: String { t("Список каналов", "Channel List", "Liste des chaînes", "Lista de canales", "Senderliste", "قائمة القنوات", "頻道清單", "채널 목록", "チャンネル一覧") }
    static var cdInfo: String { t("Инфо", "Info", "Info", "Info", "Info", "معلومات", "資訊", "정보", "情報") }
    static var cdPause: String { t("Пауза", "Pause", "Pause", "Pausa", "Pause", "إيقاف مؤقت", "暫停", "일시 정지", "一時停止") }
    static var cdPlay: String { t("Воспроизвести", "Play", "Lecture", "Reproducir", "Wiedergabe", "تشغيل", "播放", "재생", "再生") }
    static var cdUp: String { t("Вверх", "Up", "Haut", "Arriba", "Hoch", "أعلى", "上", "위", "上") }
    static var cdDown: String { t("Вниз", "Down", "Bas", "Abajo", "Runter", "أسفل", "下", "아래", "下") }
    static var cdLeft: String { t("Влево", "Left", "Gauche", "Izquierda", "Links", "يسار", "左", "왼쪽", "左") }
    static var cdRight: String { t("Вправо", "Right", "Droite", "Derecha", "Rechts", "يمين", "右", "오른쪽", "右") }
    static var cdNextVideo: String { t("Следующее видео", "Next video", "Vidéo suivante", "Siguiente video", "Nächstes Video", "الفيديو التالي", "下一部影片", "다음 동영상", "次の動画") }
    static var cdFastForward: String { t("Быстрая перемотка вперёд", "Fast forward", "Avance rapide", "Avance rápido", "Vorspulen", "تقديم سريع", "快轉", "빨리 감기", "早送り") }
    static var cdSubtitles: String { t("Субтитры", "Subtitles", "Sous-titres", "Subtítulos", "Untertitel", "الترجمة", "字幕", "자막", "字幕") }
    static var cdFastRewind: String { t("Быстрая перемотка назад", "Rewind", "Retour rapide", "Rebobinar", "Zurückspulen", "ترجيع سريع", "倒轉", "되감기", "巻き戻し") }
    static var cdBack: String { t("Назад", "Back", "Retour", "Atrás", "Zurück", "رجوع", "返回", "뒤로", "戻る") }

    static func smartHubActiveAppBanner(_ title: String) -> String {
        t("Открыто: \(title) • Управление", "Open: \(title) • Controls", "Ouvert : \(title) • Contrôles", "Abierto: \(title) • Controles", "Geöffnet: \(title) • Steuerung", "مفتوح: \(title) • التحكم", "已開啟：\(title) • 控制", "열림: \(title) • 제어", "開いているアプリ：\(title) • 操作")
    }
    static var cdOpenActiveApp: String { t("К управлению приложением", "Open app controls", "Ouvrir les contrôles de l'application", "Abrir controles de la app", "App-Steuerung öffnen", "فتح عناصر التحكم في التطبيق", "開啟應用程式控制", "앱 제어 열기", "アプリの操作を開く") }
    static var smartHubInputsTitle: String { t("Источники сигнала (HDMI / AV)", "Inputs (HDMI / AV)", "Entrées (HDMI / AV)", "Entradas (HDMI / AV)", "Eingänge (HDMI / AV)", "المداخل (HDMI / AV)", "輸入源 (HDMI / AV)", "입력 (HDMI / AV)", "入力（HDMI / AV）") }
    static var smartHubLiveTv: String { t("ТВ (Эфир)", "Live TV", "TV en direct", "TV en vivo", "Live-TV", "البث المباشر", "直播電視", "실시간 TV", "ライブTV") }
    static func smartHubAppsTitle(_ count: Int) -> String {
        t("Приложения Smart TV (\(count))", "Smart TV Apps (\(count))", "Applications Smart TV (\(count))", "Aplicaciones Smart TV (\(count))", "Smart TV Apps (\(count))", "تطبيقات Smart TV (\(count))", "智慧電視應用程式 (\(count))", "스마트 TV 앱 (\(count))", "スマートTVアプリ（\(count)）")
    }
    static func smartHubChannelsChip(_ count: Int) -> String {
        t("Каналы (\(count))", "Channels (\(count))", "Chaînes (\(count))", "Canales (\(count))", "Sender (\(count))", "القنوات (\(count))", "頻道 (\(count))", "채널 (\(count))", "チャンネル（\(count)）")
    }
    static var smartHubLoadingApps: String { t("Загрузка списка приложений с телевизора...", "Loading TV apps list...", "Chargement des applications TV...", "Cargando lista de aplicaciones del TV...", "TV-App-Liste wird geladen...", "جارٍ تحميل قائمة تطبيقات التلفاز...", "正在載入電視應用程式清單...", "TV 앱 목록 불러오는 중...", "テレビのアプリ一覧を読み込み中...") }

    static var cdInputs: String { t("Входы", "Inputs", "Entrées", "Entradas", "Eingänge", "المداخل", "輸入源", "입력", "入力") }
    static var cdMic: String { t("Микрофон", "Microphone", "Microphone", "Micrófono", "Mikrofon", "الميكروفون", "麥克風", "마이크", "マイク") }
    static var touchpadMagicRemote: String { t("Тачпад Air Mouse", "Air Mouse Touchpad", "Pavé tactile Air Mouse", "Panel táctil Air Mouse", "Air Mouse Touchpad", "لوحة لمس Air Mouse", "空中滑鼠觸控板", "에어 마우스 터치패드", "エアマウスタッチパッド") }
    static var remoteChUp: String { t("Канал +", "CH +", "CH +", "CH +", "CH +", "CH +", "CH +", "CH +", "CH +") }
    static var remoteChDown: String { t("Канал −", "CH −", "CH −", "CH −", "CH −", "CH −", "CH −", "CH −", "CH −") }
    static var cdTvChannels: String { t("ТВ-каналы", "TV Channels", "Chaînes TV", "Canales de TV", "TV-Sender", "قنوات التلفاز", "電視頻道", "TV 채널", "テレビチャンネル") }
    static var cdStop: String { t("Стоп", "Stop", "Arrêter", "Detener", "Stopp", "إيقاف", "停止", "정지", "停止") }
    static var cdHome: String { t("Домой", "Home", "Accueil", "Inicio", "Startseite", "الرئيسية", "首頁", "홈", "ホーム") }
    static var cdSettings: String { t("Настройки", "Settings", "Paramètres", "Ajustes", "Einstellungen", "الإعدادات", "設定", "설정", "設定") }
    static var cdExit: String { t("Выход", "Exit", "Quitter", "Salir", "Beenden", "خروج", "離開", "나가기", "終了") }
    static var inputsDialogTitle: String { t("Выбор входа", "Select Input", "Sélectionner l'entrée", "Seleccionar entrada", "Eingang auswählen", "اختر المدخل", "選擇輸入源", "입력 선택", "入力を選択") }
    static var statusActive: String { t("Активен", "Active", "Actif", "Activo", "Aktiv", "نشط", "使用中", "사용 중", "使用中") }
    static var inputsOpenTvPanel: String { t("Открыть на ТВ", "Open on TV", "Ouvrir sur la TV", "Abrir en el TV", "Auf TV öffnen", "فتح على التلفاز", "在電視上開啟", "TV에서 열기", "テレビで開く") }
    static var moreParamsTitle: String { t("Параметры", "More Actions", "Plus d'actions", "Más acciones", "Weitere Aktionen", "إجراءات إضافية", "更多操作", "추가 작업", "その他の操作") }
    static var paramInfo: String { t("Информация (Info)", "Info", "Info", "Info", "Info", "معلومات", "資訊", "정보", "情報") }
    static var paramGuide: String { t("Телегид (Guide)", "Guide", "Guide", "Guía", "Programmführer", "الدليل", "節目表", "편성표", "番組表") }
    static var paramSubtitles: String { t("Субтитры (CC)", "Subtitles (CC)", "Sous-titres (CC)", "Subtítulos (CC)", "Untertitel (CC)", "الترجمة (CC)", "字幕 (CC)", "자막 (CC)", "字幕（CC）") }
    static var paramAudioTrack: String { t("Аудиодорожка (AD)", "Audio Track (AD)", "Piste audio (AD)", "Pista de audio (AD)", "Audiospur (AD)", "المسار الصوتي (AD)", "音軌 (AD)", "오디오 트랙 (AD)", "音声トラック（AD）") }
    static var paramAllTvSettings: String { t("Все настройки ТВ", "All TV Settings", "Tous les paramètres TV", "Todos los ajustes del TV", "Alle TV-Einstellungen", "جميع إعدادات التلفاز", "所有電視設定", "모든 TV 설정", "すべてのテレビ設定") }

    static var touchpadSwipeTitle: String { t("Свайп-тачпад", "Swipe Touchpad", "Pavé directionnel", "Panel de gestos", "Wisch-Touchpad", "لوحة الإيماءات", "滑動觸控板", "스와이프 터치패드", "スワイプタッチパッド") }
    static var touchpadConnecting: String { t("Тачпад подключается...", "Touchpad connecting...", "Connexion du pavé tactile...", "Conectando panel táctil...", "Touchpad wird verbunden...", "جارٍ اتصال لوحة اللمس...", "觸控板連線中...", "터치패드 연결 중...", "タッチパッドに接続中...") }
    static var touchpadSwipeHint: String { t("Свайп — навигация • Нажатие — OK", "Swipe to navigate • Tap for OK", "Balayez pour naviguer • Appuyez pour OK", "Desliza para navegar • Toca para OK", "Wischen zum Navigieren • Tippen für OK", "اسحب للتنقل • انقر لـ OK", "滑動瀏覽 • 點擊確認 (OK)", "밀어서 이동 • 탭하여 OK", "スワイプで操作 • タップで決定") }
    static var touchpadCursorHint: String { t("Проведите для курсора • Нажмите для выбора", "Slide to move cursor • Tap to click", "Glissez pour déplacer le curseur • Appuyez pour cliquer", "Desliza para mover el cursor • Toca para clic", "Streichen für Cursor • Tippen zum Klicken", "اسحب لتحريك المؤشر • انقر للضغط", "滑動移動游標 • 點擊操作", "드래그하여 커서 이동 • 탭하여 클릭", "なぞってカーソル移動 • タップでクリック") }
    static var touchpadScroll: String { t("Скролл", "Scroll", "Défiler", "Desplazar", "Scrollen", "تمرير", "捲動", "스크롤", "スクロール") }

    static var cdVoiceHoldKeyboard: String { t("Голосовой ввод (удерживайте для клавиатуры)", "Voice input (hold for keyboard)", "Saisie vocale (maintenir pour le clavier)", "Entrada de voz (mantén para teclado)", "Spracheingabe (halten für Tastatur)", "الإدخال الصوتي (اضغط مطولاً للوحة المفاتيح)", "語音輸入（長按切換鍵盤）", "음성 입력 (길게 눌러 키보드)", "音声入力（長押しでキーボード）") }
    static var cdKeyboardHoldVoice: String { t("Клавиатура (удерживайте для микрофона)", "Keyboard (hold for mic)", "Clavier (maintenir pour le micro)", "Teclado (mantén para micrófono)", "Tastatur (halten für Mikrofon)", "لوحة المفاتيح (اضغط مطولاً للميكروفون)", "鍵盤（長按切換麥克風）", "키보드 (길게 눌러 마이크)", "キーボード（長押しでマイク）") }
    static var ytSearchTitle: String { t("Поиск на YouTube", "YouTube Search", "Recherche YouTube", "Búsqueda en YouTube", "YouTube-Suche", "بحث YouTube", "YouTube 搜尋", "YouTube 검색", "YouTube 検索") }
    static var ytSearchPlaceholder: String { t("Название видео...", "Video title...", "Titre de la vidéo...", "Título del video...", "Videotitel...", "عنوان الفيديو...", "影片標題...", "동영상 제목...", "動画タイトル...") }
    static var ytSearchEmptyHint: String { t("Нажмите кнопку ввода (удерживайте для смены микрофона и клавиатуры), затем выберите ролик.", "Tap the input button (hold to switch mic/keyboard), then choose a video.", "Appuyez sur le bouton de saisie (maintenez pour changer micro/clavier), puis choisissez une vidéo.", "Toca el botón de entrada (mantén para cambiar micrófono/teclado) y elige un video.", "Eingabetaste antippen (halten zum Wechseln von Mikrofon/Tastatur), dann Video wählen.", "اضغط على زر الإدخال (اضغط مطولاً للتبديل بين الميكروفون ولوحة المفاتيح)، ثم اختر فيديو.", "點擊輸入按鈕（長按切換麥克風/鍵盤），然後選擇影片。", "입력 버튼을 탭하고(길게 눌러 마이크/키보드 전환), 동영상을 선택하세요.", "入力ボタンをタップし（長押しでマイク/キーボード切替）、動画を選んでください。") }
    static func ytSearchNoResults(_ query: String) -> String {
        t("Ничего не найдено по запросу «\(query)».", "No results for \"\(query)\".", "Aucun résultat pour « \(query) ».", "Sin resultados para \"\(query)\".", "Keine Ergebnisse für \"\(query)\".", "لا توجد نتائج لـ «\(query)».", "找不到「\(query)」的結果。", "\"\(query)\"에 대한 결과가 없습니다.", "「\(query)」の結果はありません。")
    }
    static var ytQueueTitle: String { t("Очередь воспроизведения", "Playback Queue", "File de lecture", "Cola de reproducción", "Wiedergabeliste", "قائمة التشغيل", "播放佇列", "재생 대기열", "再生キュー") }
    static var ytQueueSubtitleFallback: String { t("Далее на YouTube", "Up next on YouTube", "À suivre sur YouTube", "A continuación en YouTube", "Als Nächstes auf YouTube", "التالي على YouTube", "YouTube 即將播放", "YouTube 다음 동영상", "YouTube で次に再生") }
    static var cdRefreshQueue: String { t("Обновить очередь", "Refresh queue", "Actualiser la file", "Actualizar cola", "Liste aktualisieren", "تحديث القائمة", "重新整理佇列", "대기열 새로 고침", "キューを更新") }
    static var ytQueueEmpty: String { t("Сейчас на YouTube ничего не воспроизводится.", "Nothing is currently playing on YouTube.", "Rien n'est en cours de lecture sur YouTube.", "No se está reproduciendo nada en YouTube.", "Auf YouTube wird derzeit nichts abgespielt.", "لا يوجد شيء قيد التشغيل على YouTube حالياً.", "YouTube 目前沒有播放任何內容。", "현재 YouTube에서 재생 중인 항목이 없습니다.", "YouTube で再生中の動画はありません。") }
    static var ytQueueFindVideo: String { t("Найти видео", "Find Video", "Trouver une vidéo", "Buscar video", "Video finden", "البحث عن فيديو", "尋找影片", "동영상 찾기", "動画を探す") }
    static var ytQueueBadgePlaying: String { t("Сейчас играет", "Now playing", "En cours", "Reproduciendo", "Läuft jetzt", "يعمل الآن", "正在播放", "재생 중", "再生中") }
    static var ytQueueBadgeUpNext: String { t("Далее на ТВ", "Up next on TV", "À suivre sur la TV", "A continuación en TV", "Als Nächstes am TV", "التالي على التلفاز", "電視即將播放", "TV 다음 재생", "テレビで次に再生") }
    static var cdServiceInfo: String { t("Сервис и инфо", "Service & Info", "Service et infos", "Servicio e información", "Service & Info", "الخدمة والمعلومات", "服務與資訊", "서비스 및 정보", "サービスと情報") }
    static var cdCopySn: String { t("Скопировать S/N", "Copy S/N", "Copier S/N", "Copiar S/N", "S/N kopieren", "نسخ S/N", "複製 S/N", "S/N 복사", "S/N をコピー") }
}
