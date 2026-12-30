# Changelog

All notable changes to **Mini Chrome** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Nothing yet.

## [2.1] - 2026-12-30

The "real browser" update: sites can now receive files, use the camera and
microphone, and text can be selected and copied with Mini Chrome's own bar.

### Added

- **File uploads from websites.** `input type="file"` now opens the Android
  file picker from the floating window (through a transparent helper activity).
  The picker respects the types the site asks for (`image/*`, PDF, any file),
  supports multiple files when the site allows it, and returns `content://` URIs
  to the page. Cancelling returns `null`, so the site never gets stuck.
- **Camera capture from the file picker** on Android 10+ when the site asks for
  capture and accepts images only (depends on a compatible camera app).
- **Camera and microphone for websites.** `RESOURCE_VIDEO_CAPTURE` and
  `RESOURCE_AUDIO_CAPTURE` requests (for example ChatGPT voice mode) are granted
  after the Android permission dialog. Other resources (location, protected
  capture) stay denied.
- **Select and copy text.** Long-press a word on a page to get Mini Chrome's own
  bar (**Copy**, **Select all**, **Close**); drag to extend the selection.
  Long-press the address bar for **Copy**, **Paste**, **Select all** and
  **Close**. "Copied" is shown after copying.
- **Hidden controller diagnostics.** Tap the "Mini Chrome 2.1" footer on the
  Start screen 7 times to open a panel that shows the raw controller events
  arriving in the app.

### Changed

- **Controller handling revised.** Every button now goes through the overlay
  service before local handling, **SELECT** focuses the address bar, the **Z/RZ**
  axes also move the cursor, and a repeated button with the same event is
  ignored so one press does not fire twice.
- The optional accessibility service now forwards **all** controller buttons
  (A/B/X/Y/SELECT/L1/R1/D-pad) while the window is open, in addition to START
  when the window is minimized or closed.
- 87 UI strings in Portuguese (Brazil), English and Spanish, including the new
  file picker, permission and selection messages.

## [2.0] - 2026-12-30

The big rewrite: Mini Chrome became **only a floating browser window**, with a
proper Chrome-style look and a much smaller APK (about 120 KB instead of
2.9 MB).

### Added

- **Start screen** with the Chrome-style logo, a big **Start** button, the
  window state (open, minimized, closed) and a discreet "More options" menu
  (language, redo setup, accessibility).
- **First-run setup:** pick a language (Português (Brasil), English, Español),
  then a quick setup with cards for overlay permission, notifications, home page
  (Google, YouTube, Roblox, Wikipedia) and the optional accessibility service.
- **Floating window in Chrome dark style:** title bar with Chrome logo and
  "Mini Chrome", **minimize**, **maximize/restore** and **close**; drag by the
  title; double-tap the title to maximize.
- **Resize from all four edges and the corner grip** (minimum 240 × 280 dp);
  position, size and maximized state are saved.
- **Tabs (up to 5)** with favicon, page title and close button; open tabs and
  the active tab are restored with the session.
- **Chrome-style address bar** with lock/search icon, **voice search**,
  **Google Lens** and **star (favorites)**; typed text without spaces opens as
  `https://…`, anything else is searched on Google; a thin blue progress line
  shows loading.
- **Favorites** panel and menu (**New tab**, **Favorites**, **Forward**,
  **Home**, **Reload**, **Close window**).
- **Friendly error page** with a short reason (no connection, host not found,
  timeout, invalid certificate…) and a **Try again** button. Non-web links
  (`mailto:`, `tel:`, `intent:`) are handed to Android.
- **Downloads** of `http`/`https` files through Android's DownloadManager
  (saved to the Downloads folder, with the page's cookies and user agent).
- **Animations** for opening, minimizing, restoring and closing the window, a
  floating **mini bar** when minimized, and a **"Do you really want to close?"**
  confirmation.
- **Foreground notification** ("Mini Chrome active") with **Turn off** and
  **Browser** actions.
- **Open links with Mini Chrome:** `http`/`https` intent filter so the app
  appears in Android's browser chooser.
- **Optional controller support:** left stick as a cursor, A to click, buttons
  for back/forward/tabs/address bar, START to open or minimize the window, plus
  an optional accessibility service so the buttons reach the app while the
  window is not focused.
- **Three languages** (pt-BR, English, Español) for every screen and dialog.

### Removed

- The **MM2 values panel**, **trade comparison**, **crosshair overlay**,
  **floating bubble** and the bundled item database (293 items and images) from
  the 1.x series. Mini Chrome no longer bundles any Roblox/MM2 content; use the
  window to open [darkvalues-mm2.pages.dev](https://darkvalues-mm2.pages.dev) or
  any other site.

## [1.1] - 2026-12-30

### Added

- **Start screen (`StartActivity`)** with a two-step onboarding ("Get Mini Chrome
  ready in 2 steps"): allow "Display over other apps", then turn on the floating
  bubble.
- **Language selection** on first run: Português (Brasil), English and Español,
  with the panels, dialogs, bubble tips and notification texts translated
  (new `L` dictionary class).
- Start screen menu to redo the setup and to open Android's settings.

### Changed

- The app now opens on the Start screen instead of going straight to the values
  panel; the old main screen is still used for setup.

## [1.0] - 2026-12-29

First public test build: **"Floating browser + MM2 values over the game"**.

### Added

- **Floating bubble** over other apps: tap to open the values panel, hold to
  open the Mini Chrome browser window, drag to move (it snaps to the screen
  edges).
- **Offline MM2 values panel** with 293 items and item images bundled in the APK
  (snapshot of 2026-12-29, source Supreme Values, values page
  [darkvalues-mm2.pages.dev](https://darkvalues-mm2.pages.dev)). Search, sort,
  item details with value, demand, rarity, stability and recent changes.
- **Trade comparison:** add items to both sides, swap sides, ratio bar and
  fairness hints ("almost fair trade", etc.).
- **Optional crosshair overlay** ("mira") for MM2 with styles such as center
  dot and full crosshair; works only while the bubble is enabled.
- **Floating Mini Chrome window:** Chrome-style title bar, tabs (up to 5),
  address bar, back/forward/reload/home, drag by the title, resize by the corner,
  minimize to a small floating bar, maximize/restore and close confirmation.
- Foreground service with a notification and actions to keep the overlay alive.
- Portuguese (Brazil) interface only.

[Unreleased]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/compare/v2.1...HEAD
[2.1]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v2.1
[2.0]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v2.0
[1.1]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v1.1
[1.0]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v1.0
