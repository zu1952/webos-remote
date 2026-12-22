# webOS Remote — Remote for webOS TV & Hub

Нативное приложение-пульт и набор сервисных утилит для телевизоров на **webOS Hub и LG webOS** (`dev.zu1952.webosremote`) для Android и iOS.

> Independent open-source project, not affiliated with LG Electronics.

---

## Основные возможности (Android + iOS)

- **3 режима управления:**
  - **Smart Hub:** установленные приложения ТВ с иконками, HDMI/AV-входы и ТВ-каналы.
  - **Экран приложения:** автоматическое переключение интерфейса под запущенное на ТВ приложение (видео, каналы, браузер, музыка), быстрый ввод текста, поиск и очередь воспроизведения YouTube (через Lounge API).
  - **Классический пульт + тачпад:** D-Pad, кнопки управления, цифровой блок и тачпад эмуляции Magic Remote / Air Mouse (`Pointer Socket`).
- **Утилиты и сервис:**
  - **Тест матрицы и подсветки** (`ScreenTestServer`) — запуск локальных тестовых паттернов в браузере ТВ (битые пиксели, засветы, DSE).
  - **Диагностика сети** (`NetworkDiagnostics`) — проверка подсети, портов `3001`/`3000`, пинга и состояния Wi-Fi / WoL.
  - **Таймер сна:** нативный таймер ТВ (если поддерживается прошивкой) или фоновый таймер через `AlarmManager` без Foreground Service.
  - **Быстрое переключение аудиовыхода** (`tv_speaker`, `headphone`, `bt_soundbar`, `external_arc`, `external_optical` и др.).
  - **Включение ТВ:** Wake-on-LAN (`WoL`) + ИК-передатчик (`ConsumerIrManager`, только Android с ИК-портом).
  - **Защита и безопасность:** TLS TOFU-пиннинг для самоподписанных сертификатов `wss://:3001`, карточка «Мой ТВ» (модель, S/N, версия ПО), пассивный детектор Google TV для предупреждения пользователей сторонних платформ.
- **Локализация:** English (`en`), Русский (`ru`), Français (`fr`), Español (`es`), Deutsch (`de`), العربية (الإمارات) (`ar-AE`), 繁體中文 (`zh-Hant`), 한국어 (`ko`), 日本語 (`ja`).

---

## Структура репозитория

1. **`android/`** — нативное Android-приложение (Kotlin + Jetpack Compose).
2. **`ios/`** — нативное iOS-приложение (SwiftUI, iOS 16+, без внешних зависимостей), таргет `SmartTVRemote` и модульные тесты `RemoteControlTests`.
3. **`tools/webos-probe/`** — диагностическая CLI-утилита на Node.js (без зависимостей) для проверки живого телевизора webOS / webOS Hub по локальной сети.

---

## 1. Android (`android/`)

### Тесты и отладочная сборка (Windows PowerShell)

Используйте `-PnoBumpVersion`, чтобы сборка не инкрементировала `VERSION_CODE` в `android/version.properties` без необходимости:

```powershell
cd android

# Прогон unit-тестов
.\gradlew.bat -PnoBumpVersion :app:testDebugUnitTest

# Сборка Debug APK
.\gradlew.bat -PnoBumpVersion :app:assembleDebug
```

Готовый APK появится в `android/app/build/outputs/apk/debug/app-debug.apk`.

### Установка по USB (`adb`)

```powershell
adb install -r android\app\build\outputs\apk\debug\app-debug.apk
```

### Релизная подпись

Для сборки подписанного `Release` APK/AAB задайте параметры в `android/local.properties` или переменных окружения:
`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`, затем выполните:

```powershell
cd android
.\gradlew.bat :app:bundleRelease
```

---

## 2. iOS (`ios/`)

### Облачная сборка через Expo EAS (Windows / Linux / macOS)

Установите EAS CLI (`npm i -g eas-cli`), выполните `eas login` и используйте скрипты из `package.json`:

```powershell
# Сборка под iOS Simulator + прогон XCTest (не требует Apple Developer аккаунта)
npm run ios:eas:sim

# Preview (Ad Hoc / Internal) и Production (App Store / TestFlight)
npm run ios:eas:preview
npm run ios:eas:prod

# Отправка собранного артефакта в App Store Connect
npm run ios:eas:submit
```

Для `ios:eas:prod` можно передать `EAS_PROJECT_ID` и `EXPO_APPLE_TEAM_ID` через переменные окружения.

### Локальная сборка в Xcode на Mac

Откройте `ios/RemoteControl.xcodeproj` в **Xcode 15+**, выберите схему `SmartTVRemote`, либо перегенерируйте проект через **XcodeGen**:

```bash
cd ios
xcodegen generate --spec project.yml
```

> **Примечание для iOS:** при отсутствии у Apple Developer аккаунта entitlement `com.apple.developer.networking.multicast` (см. `ios/Entitlements/Multicast.entitlements.example`), приложение автоматически использует быстрый TCP-поиск по локальной подсети (порты `3001`/`3000`) в дополнение к SSDP и ручному вводу IP.

---

## 3. Диагностика webOS ТВ с ПК (`tools/webos-probe/`)

Требуется только **Node.js** и нахождение ПК в одной Wi-Fi / LAN сети с телевизором. На ТВ должна быть включена опция **LG Connect Apps** (в настройках сети).

```powershell
# Поиск webOS ТВ в локальной сети по SSDP
node tools/webos-probe/probe.mjs --discover

# Подключение по IP, сопряжение и дамп поддерживаемых API в report.json
node tools/webos-probe/probe.mjs --ip 192.168.8.35

# Интерактивный режим (живые события и ручные команды)
node tools/webos-probe/probe.mjs --ip 192.168.8.35 --interactive
```

Ключи сопряжения (`tools/webos-probe/.webos-keys.json`) и отчёт (`tools/webos-probe/report.json`) исключены из Git через `.gitignore`.

---

## Лицензия

Проект распространяется под лицензией **GNU General Public License v3.0 (GPL-3.0)** — подробности в файле [LICENSE](LICENSE).
