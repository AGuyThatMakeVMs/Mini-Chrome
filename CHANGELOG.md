# Changelog

All notable changes to **Mini Chrome** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Nothing yet.

## [2.3] - 2026-12-30
The "lighter and quieter" update: same features as 2.2, but the app stops
polling when it has nothing to do, keeps heavy work off the main thread,
caches what was being re-read on every call, recycles WebViews, and ships a
smaller, minified APK (versionCode 6).
### Performance, CPU and battery
- **Rotation check is now event-driven.** Before, a check ran every 800 ms
  forever (75/min) even with no window open. Now `DisplayManager.DisplayListener`
  and `onConfigurationChanged` do the real detection; the timer is only a
  fallback every 5000 ms (12/min) and only while the service is running, the
  screen is on and at least one window exists. With no window open or with the
  screen off it is 0 checks/min.
- **Screen off pauses everything.** A `BroadcastReceiver` for `ACTION_SCREEN_OFF`
  / `ACTION_SCREEN_ON` (not exported) cancels the fallback, pauses the WebViews
  of visible windows (`WebView.onPause()`) and ignores display changes; on
  screen on it resumes them (`onResume()`), re-checks the display and re-arms
  the fallback. Windows restored while the screen is off start paused. The
  receiver is unregistered when the last window closes.
- **Transfers update by event, not by timer.** The panel used to be rebuilt
  from scratch every ~700 ms (~86/min) while open. It now listens to
  `DownloadsManager`; the timer is 1000 ms (60/min) and runs only while the
  panel is open **and** a download is actually running (0/min once everything
  finished). The panel is rebuilt only when a row is added/removed or its
  status/name changes; progress updates just rewrite the one `TextView` that
  changed (bench: 21.9–30.8 ms per refresh → 1.2–1.6 ms, ~145 views recreated →
  0 recreated, 1 text rewritten).
- **Shared background pool (`Bg`).** Search suggestions, password lookups and
  file pruning now use one fixed pool of 3 daemon threads instead of creating a
  new `Thread` per suggestion request (bench: 200 new threads 86.5–96.5 ms vs
  200 executor submits 5.0–6.7 ms, 13–19x faster).
- **Screen-off / hidden tabs.** Switching tabs pauses the old WebView and
  resumes the new one; closed tabs and temporary popup WebViews are destroyed
  and have their `MC` JavaScript interface removed first.
- **One interpolator** is shared by all open/close/minimise animations instead
  of allocating a new `DecelerateInterpolator` on every animation.
### Memory
- **In-memory caches** (invalidated when the stored raw value changes):
  search history, downloads list and the decrypted password list + key.
  Bench (Robolectric): `searchHistory(30)` 9.4–11.1 µs → 0.3–0.6 µs (~20–30x);
  `downloads(30)` 83–92 µs → 0.8 µs (~110x); `PasswordStore.list(10)`
  333–407 µs → 0.2–0.3 µs (~1300–1700x).
- **WebView cleanup:** closed tabs call `removeJavascriptInterface("MC")`
  before `destroy()`; temporary popup WebViews (target=_blank / window.open)
  are destroyed after their URL is captured; `destroy()` clears clients and
  listeners and unregisters the downloads listener.
- **Temporary uploads pruned:** on start the service deletes files older than
  24 h from the uploads folder and caps it at 200 MB (runs in the background).
### Smoothness
- **Large uploads are copied in the background.** Files up to 64 KB are still
  copied synchronously (same behaviour as 2.2); larger ones are copied on the
  background pool with progress reported every 64 KB, and the file picker shows
  a throttled "Copiando arquivo… N%" toast while waiting. The picker only
  returns the result when every copy has finished, so sites never receive an
  empty file.
- **JSON and password work off the main thread:** suggestion requests, saving a
  password after login and looking up saved passwords for a page now run in
  `Bg.io` and return to the UI thread through `Bg.post`.
### APK size and build
- **R8 minification** (release mode, min-api 26) replaces plain d8; rules keep
  only manifest components' constructors, `@JavascriptInterface` members and
  the attributes reflection needs.
- **Resource optimization:** `aapt2 optimize --shorten-resource-paths
  --collapse-resource-names --enable-sparse-encoding`, then `zipalign` and
  `apksigner` (v2 + v3 verified).
- **APK:** 168,928 → **144,179 bytes** (−24,749, −14.7%). `classes.dex`:
  249,596 → **179,088 bytes** (−70,508, −28.2%). 13 files, 84 classes in dex,
  `versionCode 6` / `versionName 2.3`.
- No change in pure-JVM hot paths (bench before/after within noise):
  `BrowserGeometry.refit` 28.4 ns/op, `downloads.toJson(60)` 69.4 µs,
  `fromJson(60)` 165.7 µs, `refresh(60)` 234.7 µs, `filterHistory(30)`
  0.79 µs, `pushHistory(30)` 2.25 µs, `parseSuggest` 1.23 µs, `merge` 1.48 µs,
  `parseFlatObject` 1.19 µs.
### Tests
- 280 JVM checks + 43 Robolectric tests pass. New: transfers panel updates a
  row in place and polls only while a download runs; screen off stops the
  rotation fallback and screen on resumes it; `FileStore` copies a large file in
  the background reporting progress.
- Benchmarks: `tools/bench.sh` (pure JVM) and `tools/bench-robo.sh`
  (Robolectric).
### Not measurable without a physical device
- Real CPU/battery drain, sustained frame rate, actual large-file copy time and
  progress toasts in the system picker, real screen-off/rotation/overlay
  behaviour, WebView memory savings, and the R8-minified APK running on a
  phone (verified here only by `dexdump`, `apksigner` and tests on unminified
  classes).

## [2.2] - 2026-12-30

The "fix what the phone found" update: file uploads no longer close the window
or arrive empty, several floating windows can be open at once, the window
survives rotation, the address bar suggests like Chrome, and the browser gains
Transfers, a password manager and system-browser Google sign-in.

### Added

- **Search suggestions (Chrome style).** Typing in the address bar opens a list
  inside the window with saved searches (history) and live Google suggestions
  (debounced request with a short timeout). Arrow Up/Down moves the highlight,
  Enter or tap chooses, "Limpar histórico" clears history, Esc/Back closes.
  Addresses never trigger suggestions; plain text does.
- **Transfers (downloads) panel.** Menu ⋮ → Transferências lists downloads with
  icon, name, size/date or progress/state, **Abrir** (when done), **Remover**,
  plus **Abrir pasta**, **Limpar lista** and ✕ in the header. Refreshes while
  open, is saved between sessions, and shows "Nenhuma transferência." when empty.
- **Password manager.** Detects login forms via JavaScript and offers a bar to
  **Preencher** (saved password) or **Salvar senha** (after signing in, with
  confirmation). Menu ⋮ → **Senhas salvas** lists site/user (never the password)
  with **Remover**, and **Salvar senha desta página** saves the filled fields.
  Passwords are stored with AES-GCM; the key lives in the Android Keystore
  (alias `mc_pass_key`), with a local random-key fallback when the device has
  no Keystore. Sites are keyed by host.
- **Google sign-in in the system browser.** Google login URLs
  (`accounts.google.com` and related) are opened in the system browser with a
  toast instead of failing inside the WebView.
- **Multiple floating windows (up to 4).** Each window has its own tabs (max 5),
  geometry, mini bar and saved session; new windows open cascaded at 90% size.
  Open via menu ⋮ → **Nova janela** or the **"＋ Nova janela"** link on the
  Start screen. Touching a window brings it to front and focuses it; closing
  one keeps the others; the limit shows "Limite de 4 janelas abertas. Feche uma
  para abrir outra.". The controller acts on the active window.
- **"Selecionar texto" menu item.** Tap it, then tap the text to select the
  paragraph/line at that point and show the Copy bar; "Nenhum texto encontrado
  aqui." when there is no text there.
- **Rotation handling.** DisplayManager listener plus a periodic check
  (0.8 s) recalculates every window's position/size (maximized ones refit, mini
  bars reposition) without recreating the WebView, so the page is preserved.
- **Own file provider (`MiniFilesProvider`).** `content://com.thedarkone.minichrome.files/…`
  (`exported=false`, `grantUriPermissions=true`) serves the copied upload files
  to the WebView with read permission.
- **New modules:** `MiniJson`, `Suggestions`, `Downloads`, `DownloadsManager`,
  `LoginScripts`, `PasswordStore`, `FileStore`, `MiniFilesProvider`; new icons
  (download, clock, key, trash, window); 39 new translated strings (126 total).

### Fixed

- **File uploads:** chosen files are copied to the app cache with their original
  name and MIME (duplicates get `_1`, `_2`…) and handed to the site through the
  app's own provider, so uploads are no longer empty and the temporary URI
  permission is not lost. The window stays hidden only while the picker is in
  front and returns visible, focused and touchable afterwards; pending requests
  expire after 3 minutes.
- **Copying text:** long-press selection now uses `caretRangeFromPoint` with a
  paragraph fallback, so titles, blocks and modern layouts can be selected;
  native WebView selection stays disabled to avoid the broken overlay menu.
- **Rotation:** the window no longer disappears or stays off-screen when the
  screen turns (e.g. entering a Roblox game in landscape); cutout mode is set
  and the layout is refitted on configuration changes.
- **Stability:** opening menu/bookmarks/tabs/passwords/transfers closes the other
  panels; Back closes suggestions/transfers/passwords first; download receiver
  and polling update Transfers; exceptions guarded in the service.

### Changed

- Start screen footer reads "Mini Chrome 2.2" and gained the "＋ Nova janela" link.
- Hidden controller diagnostics now shows `janelas: N` and `controle[source]`.
- `BrowserGeometry.refit` adjusts a window to a new screen size.
- Tests: JVM suite at 280 checks (MiniJson, Suggestions, Downloads, LoginScripts,
  BrowserGeometry.refit added); Robolectric suite at 40 tests (8 new: new window
  menu/limit, close one keeps others, minimize one keeps the other, rotation,
  suggestions, transfers panel, passwords save/fill/remove, FileStore).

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

[Unreleased]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/compare/v2.3...HEAD
[2.3]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v2.3
[2.2]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v2.2
[2.1]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v2.1
[2.0]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v2.0
[1.1]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v1.1
[1.0]: https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/tag/v1.0
