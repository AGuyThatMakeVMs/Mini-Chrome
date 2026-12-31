<div align="center">

<img src="docs/assets/icon.png" width="128" height="128" alt="Mini Chrome icon">

# Mini Chrome

**A tiny floating browser window for Android.**  
Open any website in a draggable, resizable, Chrome-style window that floats over your other apps — with tabs, favorites, voice search, search suggestions, transfers, a password manager and three languages.

[![Latest release](https://img.shields.io/github/v/release/AGuyThatMakeVMs/Mini-Chrome?style=flat-square&color=4285F4&label=release)](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/latest)
[![Build](https://github.com/AGuyThatMakeVMs/Mini-Chrome/actions/workflows/build.yml/badge.svg)](https://github.com/AGuyThatMakeVMs/Mini-Chrome/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-green?style=flat-square)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](#install)
[![APK size](https://img.shields.io/badge/APK-141%20KB-blue?style=flat-square)](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/latest)
[![Languages](https://img.shields.io/badge/languages-EN%20%7C%20PT--BR%20%7C%20ES-orange?style=flat-square)](#languages)

<a href="https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/latest"><img src="https://img.shields.io/badge/Download%20APK-v2.3-4285F4?style=for-the-badge&logo=android&logoColor=white" alt="Download the latest APK"></a>

[Website](https://minichrome.pages.dev/) · [Changelog](CHANGELOG.md) · [Releases](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases) · [Guia em português](docs/LEIA-ME.md)

</div>

![Mini Chrome banner](docs/assets/banner.png)

## What is Mini Chrome?

Mini Chrome is a small, self-contained Android browser that does not live in a full-screen app. Tap **Start** on its start screen and a Chrome-style window appears **on top of the Android home screen and of whatever app you are using**. You can move it by the title bar, resize it from any edge or corner, minimize it to a thin floating bar, maximize it, or close it with a confirmation.

It is written in plain Java against the Android SDK (no Gradle, no third-party libraries), the whole APK is about **141 KB** (144,179 bytes), and it speaks **English, Portuguese (Brazil) and Spanish**. Since 2.2 you can keep up to **four floating windows** open at the same time, each with its own tabs and mini bar.

<p align="center">
  <img src="docs/assets/illustration.svg" alt="Illustration of the Mini Chrome floating window over a phone home screen" width="820">
  <br>
  <sub>Illustration of the floating window — not a screenshot.</sub>
</p>

## Features

### A real floating window

- **Chrome-style dark window** with a title bar: logo, **minimize** (—), **maximize / restore** (□ / ❐) and **close** (✕).
- **Drag** the window by its title bar; **double-tap** the title to maximize or restore.
- **Resize** from all four edges and from the corner grip. Minimum size 240 × 280 dp; the window never leaves the screen.
- **Up to 4 windows at once (new in 2.2):** each window has its own tabs (up to 5), position, size, mini bar and saved session. Open another from **⋮ → New window** or the **＋ New window** link on the start screen; touching a window brings it to the front; closing one keeps the others.
- **Saved geometry:** position, size, maximized state, open tabs and the active tab of each window come back next time.
- **Rotation-safe (new in 2.2):** when the phone turns (for example entering a Roblox game in landscape) every window is refitted on screen without reloading the page.
- **Animations** when opening, minimizing, restoring and closing; a **floating mini bar** takes over when the window is minimized.
- **Close confirmation** ("Do you really want to close?") instead of closing by accident.

### Browsing

- **Up to 5 tabs per window**, each with favicon, page title and close button; a tab strip with a **+** button.
- **Chrome-style address bar** with the familiar icons: **lock / globe**, **microphone** (voice search), **Google Lens** and **star** (favorites). Typing `example.com` opens `https://example.com`; anything else is searched on Google.
- **Search suggestions (new in 2.2):** typing plain text opens a Chrome-style list with your saved searches and live Google suggestions. Use **↑/↓**, **Enter** or tap to choose; **Clear history** empties the saved searches; **Esc/Back** closes the list. Addresses never trigger suggestions.
- **Toolbar:** back, forward, reload / stop, home, tabs and the **⋮ menu** (New tab, Favorites, Forward, Home, Reload, Close window).
- **Favorites** saved on the device.
- **Progress line** while pages load and a **friendly error page** (no connection, host not found, timeout, certificate problem…) with a **Try again** button.
- **Downloads** of `http`/`https` files handled by Android's DownloadManager (saved to your Downloads folder) and listed in the **Transfers** panel (new in 2.2): icon, name, size or progress, **Open**, **Remove**, **Open folder**, **Clear list**.
- **Links to other apps** (`mailto:`, `tel:`, `intent:`) are handed to Android.
- **Home page** choice: Google (default), YouTube, Roblox or Wikipedia.
- **Open links with Mini Chrome:** the app registers for `http`/`https` links, so it shows up in Android's "Open with" chooser.
- **Google sign-in in the system browser (new in 2.2):** Google login pages (`accounts.google.com` and related) are handed to your system browser instead of failing inside the WebView.

### Start screen and first-run setup

- Language picker on first launch (Português (Brasil), English, Español), then a **quick setup** with cards for:
  - **Display over other apps** (required — this is what lets the window float);
  - **Notifications** (Android 13+, keeps the "Mini Chrome active" notification);
  - **Home page**;
  - **Accessibility service** (optional — see controller support below).
- **Start screen** with the app logo, a big **Start** button, the live window state (open / minimized / closed), a **＋ New window** link (new in 2.2) and a discreet **More options** menu (Language, Redo setup, Accessibility).
- **Foreground notification** "Mini Chrome active" with **Turn off** and **Browser** actions; tapping it opens the start screen.

### Controller and accessibility (optional)

- A **gamepad works as a mouse**: the left stick moves an on-screen cursor, **A** clicks, other buttons handle back, forward, tabs, home, address bar and closing.
- **START** opens or minimizes the window. With the optional **accessibility service** enabled, START also works while the window is minimized or closed, and every button reaches the app even when the window is not focused.
- **Hidden diagnostics:** tap the "Mini Chrome 2.3" footer on the start screen 7 times to see the raw controller events the app is receiving, the number of open windows (`janelas: N`) and which source sent the last event (`controle[source]`).

### Sites, files and text

- **File uploads:** the attachment button of any site (for example ChatGPT) opens Android's file picker, respects the accepted types, supports multiple files and camera capture (Android 10+) when the site asks for it. Since 2.2 the chosen files are **copied into the app cache with their original name and MIME type** and served to the site through Mini Chrome's own provider (`MiniFilesProvider`), so uploads are no longer empty; the window comes back visible and focused after the picker, and pending requests expire after 3 minutes.
- **Camera and microphone for sites** after the Android permission dialog (for example voice chat).
- **Select and copy text** with Mini Chrome's own bar: long-press a word on a page (**Copy**, **Select all**, **Close**), drag to extend the selection, or long-press the address bar (**Copy**, **Paste**, **Select all**). New in 2.2: the **⋮ → Select text** menu item lets you tap a paragraph to select it, and long-press selection works on more layouts (titles, blocks).

### Passwords (new in 2.2)

- **Password manager:** Mini Chrome detects login forms and offers a bar to **Fill** with a saved password or **Save password** after you sign in (with confirmation). **⋮ → Saved passwords** lists site and user (never the password) with **Remove**, and **Save password for this page** stores the filled fields.
- **Encrypted on the device:** passwords are encrypted with AES-GCM using a key kept in the Android Keystore (`mc_pass_key`), with a local random-key fallback on devices without a Keystore. Sites are matched by host. Nothing is synced anywhere.

### Small and private

- **~141 KB APK** (R8-minified since 2.3), no ads, no analytics, no third-party SDKs, no accounts.
- Only the permissions it actually uses: overlay, foreground service, notifications, internet, network state, microphone, camera and legacy storage (Android 9 and older, for downloads).
- **Offline build:** the whole app compiles from this repository with `aapt2`, `javac`, `R8`, `aapt2 optimize`, `zipalign` and `apksigner`.

### Languages

| Language | Code | UI strings |
| --- | --- | --- |
| English | `en` | 126 |
| Português (Brasil) | `pt-BR` | 126 |
| Español | `es` | 126 |

## Install

1. Download the latest APK from the [**Releases**](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/latest) page (`MiniChrome-v2.3-debug.apk`).
2. Open the file on your phone and allow **"Install unknown apps"** for the app you downloaded it with (Files, Chrome, etc.).
3. Tap **Install**. The APK is **debug-signed**, so Android may ask for an extra confirmation.
4. Open **Mini Chrome**, pick your language, allow **"Display over other apps"**, then tap **Start**.

> Updating from an older Mini Chrome (1.0, 1.1, 2.0, 2.1, 2.2) should work because all releases use the same debug key. If Android refuses, uninstall the old version first.

## Version history

| Version | Date | APK size | Highlights | Download |
| --- | --- | --- | --- | --- |
| **2.3** | 2026-12-30 | 141 KB | Optimisation: event-driven rotation check and transfers, pause on screen off, 3-thread background pool, in-memory caches, WebView cleanup, background large uploads with progress, partial transfers update, R8 minify + aapt2 resource optimisation | [APK](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/download/v2.3/MiniChrome-v2.3-debug.apk) |
| **2.2** | 2026-12-30 | 165 KB | Up to 4 floating windows, rotation fix, uploads fix, search suggestions, Transfers, encrypted password manager, system-browser Google sign-in | [APK](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/download/v2.2/MiniChrome-v2.2-debug.apk) |
| **2.1** | 2026-12-30 | 137 KB | File uploads, camera/mic for sites, text selection & copy, revised controller, hidden diagnostics | [APK](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/download/v2.1/MiniChrome-v2.1-debug.apk) |
| **2.0** | 2026-12-30 | 117 KB | Rewrite: floating browser only — start screen, tabs, favorites, address bar icons, animations, mini bar, controller support | [APK](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/download/v2.0/MiniChrome-v2.0-debug.apk) |
| **1.1** | 2026-12-30 | 2.84 MB | Start screen with 2-step setup, language picker (PT / EN / ES) | [APK](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/download/v1.1/MiniChrome-v1.1-debug.apk) |
| **1.0** | 2026-12-29 | 2.83 MB | First build: floating bubble + offline MM2 values panel + trade comparison + crosshair + mini browser window | [APK](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/download/v1.0/MiniChrome-v1.0-debug.apk) |

See [CHANGELOG.md](CHANGELOG.md) for the full, itemized history. The 1.x series bundled an MM2 values panel; since **2.0** Mini Chrome is a browser only.

## Build from source

### Requirements

- Linux or macOS with `bash` (on Windows use WSL).
- **JDK 11 or newer** (`javac`, `keytool`, `java`).
- **Android SDK** with:
  - platform **android-35** (`platforms/android-35/android.jar`);
  - **build-tools 35.0.0** (`aapt2`, `d8`, `zipalign`, `apksigner`);
  - **cmdline-tools** with `r8.jar` (used for minification; if it is missing, `build.sh` falls back to `d8` without minifying and prints a warning);
  - `zip` and `unzip`.
- Set `ANDROID_SDK_ROOT` (or `ANDROID_HOME`) to your SDK. If you keep it at `/workspace/android-sdk` nothing needs to be set.

No Gradle, no Android Studio and no Maven dependencies are required.

### Steps

```bash
git clone https://github.com/AGuyThatMakeVMs/Mini-Chrome.git
cd Mini-Chrome
./build.sh
```

`build.sh` compiles the resources with `aapt2`, compiles the Java sources with `javac`, converts them to `classes.dex` with `R8` (minified, rules in `proguard-rules.pro`), shrinks resources with `aapt2 optimize`, aligns the APK with `zipalign`, creates a `debug.keystore` on the first run (it is git-ignored) and signs the result with `apksigner`.

The APK is written next to the project folder as `../MiniChrome-v2.3-debug.apk`. Choose another destination with `OUT`:

```bash
OUT=/tmp/MiniChrome.apk ./build.sh
```

If `build-tools/35.0.0` or `platforms/android-35` is missing, the script falls back to the newest installed build-tools and platform. On ARM64 machines it automatically uses `qemu-x86_64-static` for the x86-only `aapt2` and `zipalign`.

### Automated build (GitHub Actions)

Every push and pull request runs [`.github/workflows/build.yml`](.github/workflows/build.yml), which uses the Android SDK that ships with GitHub's Ubuntu runners (adding `platforms;android-35` and `build-tools;35.0.0` if they are missing), runs `./build.sh` on a clean checkout and uploads the APK as a workflow artifact. The workflow does not publish releases; releases are attached manually.

### Project website (Cloudflare Pages + GitHub Pages mirror)

The site lives at **[minichrome.pages.dev](https://minichrome.pages.dev/)**, deployed from the `docs/` folder to the Cloudflare Pages project `minichrome`. The same folder is mirrored to the **`gh-pages` branch**, so [aguythatmakevms.github.io/Mini-Chrome](https://aguythatmakevms.github.io/Mini-Chrome/) keeps serving an identical copy. After editing anything in `docs/`, deploy it to Pages again and copy the folder to `gh-pages` so both addresses stay in sync.

The page has English and Portuguese versions (EN/PT switch in the header, saved in `localStorage`), its own Open Graph preview image at `docs/assets/og-mini-chrome.jpg` (1200x630, used by WhatsApp, Discord, Telegram and X link previews) and illustrated mockups in `docs/assets/shot-*.jpg`.

For search engines, `docs/robots.txt` allows every crawler and lists two sitemaps: `docs/sitemap.xml` (one URL, the home `https://minichrome.pages.dev/`) and `docs/sitemap_index.xml` (a sitemap index that points to `sitemap.xml`). When the page changes, bump `<lastmod>` in both files to the new date. Each language has its own canonical URL: `/` for English and `/?lang=pt` for Portuguese; the small Cloudflare Pages worker in `docs/_worker.js` rewrites the `canonical` and `og:url` tags on the server for `/?lang=pt`, and the page script does the same in the browser when the language is switched. Deploy the folder with `wrangler pages deploy docs --project-name minichrome --branch main` so the worker is compiled and uploaded with the assets.

### Tests

The repository also contains plain-JVM tests (`test/BrowserLogicTest.java`) and Robolectric smoke tests (`test-robolectric/UiSmokeTest.java`), run by `tools/run-tests.sh`. That script expects a local Maven cache with Robolectric and a previous `./build.sh`; it is meant for development machines, not for CI.

## Project structure

```text
Mini-Chrome/
├── AndroidManifest.xml          # permissions, StartActivity (launcher + http/https links), OverlayService,
│                                # optional KeyAccessibilityService, transparent FileChooser/Permission activities,
│                                # MiniFilesProvider (content://com.thedarkone.minichrome.files)
├── build.sh                     # aapt2 + javac + R8 + aapt2 optimize + zipalign + apksigner, no Gradle
├── proguard-rules.pro           # R8 keep rules (manifest components, @JavascriptInterface, reflection)
├── src/com/thedarkone/minichrome/
│   ├── StartActivity.java       # start screen, language picker, quick setup, links, menu, diagnostics trigger
│   ├── OverlayService.java      # foreground service: up to 4 windows (tabs, geometry, mini bar, session), z-order/focus,
│   │                            # animations, notification, file picker, site permissions, controller, diagnostics, rotation
│   ├── BrowserWindow.java       # the Chrome-style window: title bar, tabs, toolbar, address bar, suggestions, WebView, menus,
│   │                            # selection, Transfers, passwords/autofill, Google sign-in handoff, onShowFileChooser, onPermissionRequest
│   ├── Suggestions.java         # v2.2: Google suggestions URL, search history, URL vs search rules
│   ├── Downloads.java           # v2.2: download entries, states, size/date, JSON, update/remove
│   ├── DownloadsManager.java    # v2.2: DownloadManager + receiver + polling + saved list (Transfers)
│   ├── LoginScripts.java        # v2.2: JavaScript to detect/fill/read login forms, site key, Google login URL detection
│   ├── PasswordStore.java       # v2.2: AES-GCM passwords (Android Keystore, local random-key fallback)
│   ├── FileStore.java           # v2.2: safe/unique file names, MIME by extension, copy chosen uploads
│   ├── MiniFilesProvider.java   # v2.2: ContentProvider that serves uploaded files to the WebView
│   ├── MiniJson.java            # v2.2: minimal JSON helpers, no dependencies
│   ├── Bg.java                  # v2.3: shared background pool (3 daemon threads) and UI-thread post helper
│   ├── AddressBar.java          # smart input: URL vs Google search, schemes, normalization
│   ├── BrowserGeometry.java     # window bounds, resize, clamping to the screen, refit on rotation
│   ├── Settings.java            # language, home page, favorites, search history, downloads, per-window geometry/session, diagnostics
│   ├── MiniBar.java             # floating bar shown while the window is minimized
│   ├── ConfirmDialog.java       # "Do you really want to close?" dialog (PT / EN / ES)
│   ├── FileChooser*.java        # v2.1: file picker intent, transparent activity, pending callback, MIME rules
│   ├── Permission*.java         # v2.1: camera/microphone requests from websites
│   ├── SelectionScripts.java    # v2.1: JavaScript for word selection, extend, select all, read, clear
│   ├── KeyAccessibilityService.java # optional: START and controller buttons while the window is unfocused
│   ├── MouseCursorView.java     # on-screen cursor for the gamepad
│   ├── IconView.java, ChromeLogo.java, ChromeLogoView.java, Ui.java # vector icons, logo and UI helpers
│   └── L.java                   # 126 UI strings in pt-BR, English and Español
├── res/                         # strings (notification), colors, styles, accessibility config, launcher icons
├── assets/                      # empty since 2.0 (kept so aapt2 -A works)
├── test/                        # JVM unit tests (280 checks: address bar, geometry/refit, languages, file chooser rules,
│                                # selection, MiniJson, Suggestions, Downloads, LoginScripts) + Bench.java (JVM benchmarks)
├── test-robolectric/            # Robolectric UI smoke tests (43 tests, including multiple windows, rotation, suggestions,
│                                # transfers, passwords, screen-off pause, in-place transfers, background file copy) + BenchRobo.java
├── tools/                       # run-tests.sh, bench.sh / bench-robo.sh (benchmarks), make_icon.py, extract-data.js
├── docs/                        # project site (index.html + assets) and Portuguese user guide (LEIA-ME.md);
│                                # the gh-pages branch mirrors this folder for GitHub Pages
├── CHANGELOG.md                 # Keep a Changelog history
├── CONTRIBUTING.md · SECURITY.md · LICENSE (MIT)
└── .github/workflows/build.yml  # CI: builds the debug APK on push / pull request
```

## Limitations and known issues

- **Google sign-in does not work inside the WebView.** Google blocks sign-in from embedded WebViews ("This browser or app may not be secure"). Since 2.2, Google login URLs are opened in your system browser instead (with a short notice), so the login happens outside the floating window; form logins, cookies, pop-ups and SSO of other sites work inside Mini Chrome. Some captchas that require Chrome or Custom Tabs may not appear.
- **Depends on Android System WebView.** If it is outdated or disabled, pages will not load.
- **Android 8.0 (API 26) or newer** is required.
- **Some apps hide overlays.** On Android 12+ apps can ask the system to hide overlays (banking apps and some games do); the Mini Chrome window disappears while they are in the foreground.
- **The keyboard can cover the bottom of the window.** The window asks for `adjustResize`, but Android does not always resize floating overlays. Drag the window up by its title bar.
- **Not a full default browser on Android 12+.** Mini Chrome registers for `http`/`https` links and appears in the browser chooser, but it does not use Android's `RoleManager`; "Open with → Always" works on any device.
- **Controller mapping varies by gamepad.** Sticks are treated as a mouse (no gesture scrolling, no on-screen keyboard from the controller); some pads send the D-pad as a HAT axis; button names differ between brands. START may not be delivered by some devices while the screen is locked or in apps that capture the button. The hidden diagnostics panel helps to see what is arriving.
- **START while minimized or closed needs the optional accessibility service.** Without it, START only minimizes an open window and buttons only reach the app while the window is focused.
- **Camera from the file picker** only works on Android 10+, only when the site requests capture and accepts images only, and only if a compatible camera app is installed.
- **File uploads** work through the site's attachment button; drag-and-drop of files and pasting images are not supported. Since 2.2 the chosen file is copied into the app's cache, so very large files take a moment to copy and use space in the cache until Android clears it. Since 2.3 files larger than 64 KB are copied in the background while the picker shows a throttled "Copying file… N%" notice; temporary uploads older than 24 h are pruned on start and the folder is capped at 200 MB.
- **Camera and microphone for sites** depend on the Android permission and on the device's WebView. Location and protected capture requests stay denied.
- **Text selection** uses Mini Chrome's own bar (the native Android action menu does not work well in a floating window). Pages without selectable text (canvas, images, buttons) may not respond to a long press or to **Select text**; "Select all" takes the body text.
- **Password manager is local and simple.** Passwords are encrypted on the device and matched by host; there is no sync, no import/export and no master password. On devices without an Android Keystore it falls back to a locally stored random key. It fills classic login forms; sites with unusual or multi-step logins may not be detected.
- **Search suggestions need the network.** Live Google suggestions are fetched over HTTPS with a short timeout; offline, only your saved searches appear. History is stored on the device and can be cleared from the suggestion list.
- **Four windows share one process.** Each window keeps its own WebView tabs (up to 5 per window, 4 windows); opening many tabs across several windows costs memory and battery. The controller acts on the active window.
- **Tabs are real WebViews.** Five tabs per window cost memory and CPU; background tabs are paused while the window is minimized and the limit is 5 tabs per window. Since 2.3 hidden tabs are paused when you switch tabs and closed tabs have their WebView destroyed.
- **Rotation detection relies on events, with a slow fallback.** Since 2.3 the display listener and `onConfigurationChanged` do the work and a 5 s check only runs while at least one window exists and the screen is on. On devices that do not report rotation events reliably, a rotation can take up to 5 s to be picked up; with the screen off nothing is checked or paused until you turn it on.
- **Debug-signed test builds.** All releases so far are debug APKs, not Play Store builds.
- **No physical-device testing was recorded for the 2.3 build** in the development environment: it was validated with a real build, `apksigner`, `aapt2`, `dexdump`, 280 JVM checks, 43 Robolectric tests and JVM/Robolectric benchmarks. Real CPU/battery use, frame rate, large-file copy time in the system picker, screen-off/rotation behaviour, WebView memory savings and the R8-minified APK on a phone still need a real device. See the [Portuguese guide](docs/LEIA-ME.md) for exactly which paths are covered by tests and which still need a real phone (for example the system file picker, live Google suggestions, the Android Keystore and rotation on a real device).

## Credits

- Created and maintained by **[AGuyThatMakeVMs](https://github.com/AGuyThatMakeVMs)** (TheDarkOne).
- The 1.x builds bundled MM2 item data from **Supreme Values**, presented on [darkvalues-mm2.pages.dev](https://darkvalues-mm2.pages.dev). Since 2.0 no Roblox/MM2 content is included.
- Icons and logo are drawn in code (`tools/make_icon.py`, `ChromeLogo.java`, `IconView.java`).

## Português

**Mini Chrome** é um navegador Android em **janela flutuante**: toque em **Iniciar** e uma janela no estilo Chrome abre por cima da tela inicial e dos outros apps, com barra de título (minimizar, maximizar, fechar), abas (até 5 por janela), barra de endereço com ícones do Chrome, favoritos, pesquisa por voz, Google Lens, animações, barrinha flutuante ao minimizar e três idiomas (Português do Brasil, English, Español). A versão 2.3 é uma passada de **otimização** (menos verificações em segundo plano, pausa com a tela apagada, pool único de threads, caches em memória, WebViews liberados, uploads grandes em segundo plano com progresso, painel de transferências atualizado só na linha alterada e APK 14,7% menor com R8). A versão 2.2 adicionou **até 4 janelas flutuantes ao mesmo tempo**, correção da rotação da tela, correção do envio de arquivos, **sugestões de pesquisa estilo Chrome**, painel de **Transferências**, **gerenciador de senhas criptografado** e login do Google abrindo no navegador do sistema. A versão 2.1 tinha adicionado envio de arquivos para sites, câmera/microfone para sites, seleção e cópia de texto e controle revisado.

- Baixe o APK em [Releases](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/latest).
- Guia completo em português: [docs/LEIA-ME.md](docs/LEIA-ME.md).
- Histórico de versões: [CHANGELOG.md](CHANGELOG.md).
- Página do projeto: [minichrome.pages.dev](https://minichrome.pages.dev/) (espelho no GitHub Pages: [aguythatmakevms.github.io/Mini-Chrome](https://aguythatmakevms.github.io/Mini-Chrome/)).

Para compilar: `./build.sh` (precisa de JDK 11+ e Android SDK com `android-35` e `build-tools/35.0.0`).

## Disclaimer

Mini Chrome is an **unofficial, fan-made app**. It is **not affiliated with, endorsed by or connected to Google, Chrome, Roblox or Supreme Values**. "Chrome" and the Chrome logo are trademarks of Google LLC; the in-app logo is a hand-drawn lookalike used only to describe the browser style. Use it at your own risk and respect the terms of service of the sites you open.

Licensed under the [MIT License](LICENSE).
