# BookLife Desktop

A cross-platform desktop companion for reading logs, book notes, diaries, and Markdown writing — seamlessly synced with the **BookLife Android app** via Google Drive.

![BookLife Desktop Screenshot](docs/ss.png)

## Downloads & Companion App

- **Desktop (macOS & Windows)**: [GitHub Releases](https://github.com/dajkim76/BookLifeDesktop/releases) (`.dmg` for macOS, `.msi` for Windows)
- **Android App (Google Drive Sync Compatible)**: [Google Play](https://play.google.com/store/apps/details?id=com.mdiwebma.bookline)

## Supported Platforms

| Platform | Status | Distribution |
| --- | --- | --- |
| **macOS** | Supported | `.dmg` installer |
| **Windows** | Supported | `.msi` installer |
| **Android** | Supported | Syncs via Google Drive ([BookLife on Google Play](https://play.google.com/store/apps/details?id=com.mdiwebma.bookline)) |
| **Linux / iOS / Web** | Experimental (KMP targets) | Build from source |

## Supported Languages

- **Desktop UI & Shared Editor Resources**: English, Korean (supports System default)
- **Android App**: English, Korean, Japanese, Chinese, German, Spanish, French, Indonesian, Russian, Turkish, Arabic

## Key Features

- **Google Drive Sync**: Two-way sync of books, notes, diaries, writings, settings, and attached images across **macOS, Windows, and Android** using your own Google Drive (`appDataFolder`). Includes remote/local change badges, conflict handling, and sync info diagnostics.
- **Bookshelf & Reading Tracker**: Manage bookshelves and categories, reading status, star ratings, reading progress, favorites, tags, and drag-and-drop ordering for bookshelves, folders, and categories. Search and add books via Kakao, YES24, Google Books, Open Library, and National Library APIs.
- **Book Notes & Memo**: Write Markdown notes with page numbers, attached images, styled cards, and browse them all in a unified Book Notes view.
- **Calendar & Reading Timer**: Monthly calendar showing completed books, noted books, diaries, and continuous reading-log bars with customizable colors, plus a built-in reading timer.
- **Diary & Writing**: Enhanced Markdown editor based on [Hyphen](https://github.com/DenserMeerkat/hyphen), with live formatting toolbar, slash menu, heading outline, find & replace, tables, code blocks, checklists, focus mode, explicit save (`Cmd/Ctrl+S`), and a standalone external `.md` editor window.
- **Planning & Reports**: Mission/values, annual/monthly/weekly planning, daily routines, and reading statistics/reports.
- **Image Gallery & Viewer**: Browse all attached images across books, diaries, and writings with a fast lightbox viewer (keyboard navigation, thumbnails, preloading, delete) and macOS AVIF/HEIF decoding with disk caching.
- **Command Palette & Themes**: Quick search and navigation (`Cmd/Ctrl+K`), light/dark/system themes, and adjustable UI font scaling.
- **Backup, Export & Updates**: Local ZIP backup export and built-in GitHub Releases update checking for macOS and Windows.

## Installation & First Launch

### macOS
Download the latest `.dmg` from [Releases](https://github.com/dajkim76/BookLifeDesktop/releases) and drag **BookLife.app** into `/Applications`.
Because **BookLife** is not notarized with an Apple Developer ID, macOS Gatekeeper may block it on first launch. You can allow it using either method:

1. **System Settings**:
   - Try launching **BookLife** once (dismiss the warning dialog).
   - Open **System Settings → Privacy & Security**, scroll down to **Security**, and click **Open Anyway** next to the message about *BookLife*.
2. **Terminal (`xattr`)**:
   Remove the macOS quarantine attribute from the installed app bundle:
   ```bash
   xattr -cr "/Applications/BookLife.app"
   ```

### Windows
Download the latest `.msi` from [Releases](https://github.com/dajkim76/BookLifeDesktop/releases) and run the installer.
Because the installer is not code-signed, Windows Defender SmartScreen may show a warning on first launch — click **More info → Run anyway** to proceed.

> **Note:** AVIF and HEIF images are not supported on Windows and will not be displayed.
---

## Development

> **Note:** This repository does **not** include the `gsync-core` source code (`gsync-core/build.gradle.kts` references `../../BookLife/gsync-core` externally). As a result, this project cannot be built from source on its own without the companion `BookLife` repository.

This is a Kotlin Multiplatform project targeting Android, iOS, Web, Desktop (JVM).

* [/iosApp](./iosApp/iosApp) contains an iOS application. Even if you’re sharing your UI with Compose Multiplatform,
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* [/shared](./shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./shared/src/jvmMain/kotlin)
    folder is the appropriate location.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`
- Desktop app:
  - Hot reload: `./gradlew :desktopApp:hotRun --auto`
  - Standard run: `./gradlew :desktopApp:run`
- Web app:
  - Wasm target (faster, modern browsers): `./gradlew :webApp:wasmJsBrowserDevelopmentRun`
  - JS target (slower, supports older browsers): `./gradlew :webApp:jsBrowserDevelopmentRun`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :shared:testAndroidHostTest`
- Desktop tests: `./gradlew :shared:jvmTest`
- Web tests:
  - Wasm target: `./gradlew :shared:wasmJsTest`
  - JS target: `./gradlew :shared:jsTest`
- iOS tests: `./gradlew :shared:iosSimulatorArm64Test`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html),
[Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/),
[Kotlin/Wasm](https://kotl.in/wasm/)…

We would appreciate your feedback on Compose/Web and Kotlin/Wasm in the public Slack channel [#compose-web](https://slack-chats.kotlinlang.org/c/compose-web).
If you face any issues, please report them on [YouTrack](https://youtrack.jetbrains.com/newIssue?project=CMP).