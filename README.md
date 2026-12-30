# ForgeDesk

Android-лаунчер с поддержкой локальных папок-пакетов иконок, автоподстановкой иконок по имени приложения, гибкой настройкой рабочего стола и виджетов.  
Создан на базе открытого кода [Lawnchair](https://github.com/LawnchairLauncher/lawnchair) (лицензия Apache 2.0, см. [LICENSE.txt](LICENSE.txt)).

---

## Русский

### Основные возможности

- **Встроенное обновление:** в разделе «О программе» появилась проверка обновлений с GitHub Releases и загрузка свежего APK в один клик.
- **Витрина паков иконок с превью:** скачивайте нужные наборы иконок прямо из диалога выбора иконок (карточки с превью на RU/EN, числом иконок, размером, автором и прогрессом загрузки/распаковки). Установщик стал почти в 3 раза легче (`~16.4 МБ` вместо `44.8 МБ`), запуск — мгновенный.
- **Папки-пакеты иконок (`Pictures/IconPacks/`):** каждая подпапка отображается как отдельный набор иконок (также поддерживается подключение любой локальной папки).
- **Автоподстановка по имени:** кнопка «По именам» автоматически назначает иконки приложениям, если имя файла до `.` совпадает с названием приложения.
- **Удобное управление паками:** переключение по пронумерованным мини-папкам, отображение автора из `info.txt` (со ссылкой на Threads), удаление пака по долгому тапу.
- **Быстрое редактирование иконок:** пункт «Изменить» всегда доступен в контекстном меню приложения.
- **Настройка дока и поиска:** при отключении строки поиска док плавно опускается вниз на её место.
- **Подсказки прямо в настройках:** быстрые кнопки перехода к автозапуску, энергосбережению, ограниченным настройкам (Android 13–15) и доступу ко всем файлам.
- **Без лишних сетевых запросов:** вырезаны сторонние анонсы, баннеры и фоновая телеметрия upstream-сборки.

### Скриншоты

<p align="left">
  <img src="assets/screenshots/screen_01_home.jpg" width="180" alt="Главный экран">
  <img src="assets/screenshots/screen_02_settings.jpg" width="180" alt="Настройки">
  <img src="assets/screenshots/screen_03_widgets.jpg" width="180" alt="Виджеты">
  <img src="assets/screenshots/screen_04_menu.jpg" width="180" alt="Меню">
  <img src="assets/screenshots/screen_05_icon_packs.jpg" width="180" alt="Паки иконок">
  <img src="assets/screenshots/screen_06_edit_icon.jpg" width="180" alt="Редактирование иконки">
  <img src="assets/screenshots/screen_07_popup.jpg" width="180" alt="Контекстное меню">
</p>

### Установка

1. Скачайте `ForgeDesk-v1.4.4.apk` (или архив `ForgeDesk-v1.4.4-android-apk.zip`) со страницы [Releases](https://github.com/88888x88888x88888-ops/ForgeDesk/releases).
2. Установите APK на Android-устройство.
3. При первом запуске выберите **ForgeDesk** рабочим столом по умолчанию.
4. В диалоге выбора иконки нажмите кнопку загрузки (☁) — откроется витрина с превью, откуда нужные паки скачиваются прямо в `Pictures/IconPacks/`.

### Проверка подписи (SHA-256)

```text
52:21:28:1D:B2:50:B0:A8:0F:FF:56:96:87:F6:00:9D:73:26:F1:33:D7:41:1D:58:04:25:63:1C:FB:7B:72:0A
```

### Обратная связь и другие проекты

Утилита бесплатна и с открытым исходным кодом:

- Поставьте звезду (`★ Star`) этому репозиторию — это помогает другим пользователям найти утилиту.
- Загляните в наш общий каталог релизов: [88888x88888x88888-ops/apps-catalog](https://github.com/88888x88888x88888-ops/apps-catalog) ([Веб-витрина](https://88888x88888x88888-ops.github.io/apps-catalog/))
- Нашли баг или есть идея для новой функции? Создайте [Issue](https://github.com/88888x88888x88888-ops/ForgeDesk/issues).

---

## English

Android launcher with local folder-based icon packs, name-based auto-matching, and clean desktop customization.  
Built on top of open-source [Lawnchair](https://github.com/LawnchairLauncher/lawnchair) (Apache 2.0 License, see [LICENSE.txt](LICENSE.txt)).

### Key Features

- **Built-in updater:** check for updates and download the latest APK directly from the About screen via GitHub Releases.
- **Icon pack store with previews:** download only the icon packs you want right from the icon picker dialog (cards with RU/EN previews, icon count, size, author, and download/extract progress). APK size dropped almost 3× (`~16.4 MB` vs `44.8 MB`) with instant cold start.
- **Folder-based Icon Packs (`Pictures/IconPacks/`):** every subfolder acts as an icon pack (local folders via SAF are also supported).
- **Auto-match by app name:** one-tap `Auto-match` applies icons whose filename stem matches the installed app label.
- **Pack management:** numbered mini-folder tabs, author attribution from `info.txt`, and long-press to delete a pack.
- **Reliable icon editing:** the `Customize` action is always available via `LauncherApps` fallback even before opening the App Drawer.
- **Adaptive dock:** hiding the search bar smoothly drops the dock into its space.
- **One-tap system tips:** shortcuts in Settings for autostart, battery optimization, Android 13–15 restricted settings, and All-Files access.
- **No upstream promos or network noise:** removed upstream announcements, debug banners, and background live-info sync.

### Installation

1. Download `ForgeDesk-v1.4.4.apk` (or `ForgeDesk-v1.4.4-android-apk.zip`) from [Releases](https://github.com/88888x88888x88888-ops/ForgeDesk/releases).
2. Install the APK on your Android device.
3. Set **ForgeDesk** as your default Home app when prompted.
4. Open the icon picker and tap the download button (☁) to browse packs with previews and install them directly into `Pictures/IconPacks/`.

### Signature Verification (SHA-256)

```text
52:21:28:1D:B2:50:B0:A8:0F:FF:56:96:87:F6:00:9D:73:26:F1:33:D7:41:1D:58:04:25:63:1C:FB:7B:72:0A
```

### Feedback & Other Projects

- Give this repository a `★ Star` to help others discover the utility.
- Explore our catalog of other free releases: [88888x88888x88888-ops/apps-catalog](https://github.com/88888x88888x88888-ops/apps-catalog)
- Found a bug or have a feature idea? Open an [Issue](https://github.com/88888x88888x88888-ops/ForgeDesk/issues).

---

## License

Apache License 2.0 — see [LICENSE.txt](LICENSE.txt).  
Based on [Lawnchair](https://github.com/LawnchairLauncher/lawnchair) and AOSP Launcher3.
