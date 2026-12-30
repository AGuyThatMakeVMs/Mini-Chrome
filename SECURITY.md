# Security Policy

## Supported versions

| Version | Supported |
| --- | --- |
| 2.1 | Yes |
| 2.0 and older | No |

## Reporting a vulnerability

Please **do not open a public issue** for security problems. Use GitHub's private vulnerability reporting: go to the repository's **Security** tab → **Report a vulnerability**. Include the affected version, the steps to reproduce and, if possible, a proof of concept.

This is a hobby project maintained in spare time, so answers may take a few days. You will be credited in the fix's changelog entry unless you prefer not to be.

## Scope

Mini Chrome is an unofficial, debug-signed app. Things that are **in scope**:

- a web page escaping the floating window, the tab sandbox or the selection bridge;
- files being sent to a site without the user picking them;
- camera or microphone access granted without the Android permission dialog;
- the accessibility service or the overlay service acting on input the user did not send;
- any leak of local data (favorites, history-free session URLs, saved settings) to a third party.

Things that are **out of scope**:

- the fact that the APK is debug-signed (all current releases are test builds);
- Google refusing sign-in inside a WebView, or sites that block WebViews;
- vulnerabilities in Android System WebView, the device's firmware or the sites you open;
- apps hiding overlays on Android 12+.

## Permissions the app requests

`SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `CAMERA`, and `WRITE_EXTERNAL_STORAGE` (only on Android 9 and older, for downloads). The app has no analytics, no ads and no third-party SDKs.
