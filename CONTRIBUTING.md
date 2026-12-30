# Contributing to Mini Chrome

Thanks for wanting to help. Mini Chrome is a small, dependency-free Android app, so contributing is simple.

## Before you start

- Open an **issue** to report a bug or suggest a feature. Screenshots, the Android version, the phone model and the steps to reproduce help a lot.
- For code changes, keep them focused: one fix or feature per pull request.

## Project rules

- **No Gradle, no third-party libraries.** The app is plain Java against the Android SDK and is built by `build.sh` with `aapt2`, `javac`, `d8`, `zipalign` and `apksigner`.
- **Java 11 language level** (`javac --release 11`), `minSdk 26`, `targetSdk 35`.
- **Keep the APK small.** Icons are drawn in code (`IconView`, `ChromeLogo`); avoid adding binary assets unless they are essential.
- **All user-visible text goes through `L.java`** and must exist in the three languages: Português (Brasil), English and Español.
- **Comments and docs** may be in Portuguese or English.
- **Never commit** `debug.keystore`, other keys, build outputs, APKs or local SDK paths. The `.gitignore` already covers them.

## Building and testing

```bash
./build.sh                 # builds ../MiniChrome-v2.1-debug.apk
tools/run-tests.sh         # JVM + Robolectric tests (needs a local Maven cache)
```

If you change UI behaviour, test it on a real phone when you can: overlays, the file picker and controller events cannot be fully checked in the JVM tests.

## Pull requests

1. Fork the repository and create a branch: `git checkout -b fix/my-fix`.
2. Make your change and make sure `./build.sh` succeeds.
3. Update `CHANGELOG.md` under `## [Unreleased]` using the [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) categories (`Added`, `Changed`, `Fixed`, `Removed`).
4. Describe what changed and how you tested it.

## Versioning

Mini Chrome follows [Semantic Versioning](https://semver.org/): `MAJOR` for rewrites that change what the app is, `MINOR` for new features, `PATCH` for fixes. Releases are tagged `vX.Y` and get a GitHub Release with the APK attached.

By contributing you agree that your work is released under the [MIT License](LICENSE).
