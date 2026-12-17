# Changelog

All notable changes are documented here.
Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) · Versioning: [SemVer](https://semver.org/).

## [Unreleased]

### Changed
- **Tapping a translated notification now opens Rosetta's reader** — the full translation (selectable, scrollable), the original text underneath, and an **Original in <app>** button that jumps to the conversation in Messages (or whichever app posted it), plus Copy translation. Previously the tap went straight to the original and the translation was gone. The texts ride inside the notification's own intent; Rosetta still stores nothing.

### Fixed
- **Real SMS ignored on vivo ("Messages · Not watched"):** the phone posts SMS notifications from a helper package (`com.android.mms.service`) rather than the default SMS app. A notification now counts as watched when its tap target, or its package, belongs to a watched app.
- **Automatic translation never started after an app update or force-stop (vivo, Android 16):** the system left the notification listener unbound until notification access was toggled off and on, and `requestRebind()` didn't help. Opening the app (or tapping *Reconnect*) now re-enables the listener component, which makes the system bind it again.
- Home explains how to get past Android's "restricted settings" block for apps installed from a file.

### Added
- **Transliterated messages**: a language typed in Latin letters (Georgian "gamarjoba, rogor xar?", Russian "privet, kak dela") is detected, converted to its native script and translated. Rules for a language also match its Latin-letter form. Other romanised languages are skipped instead of being mistranslated as the base language.
- Home tab **Recent activity**: shows what the listener did with each notification (translated / skipped and why / failed), metadata only. Message-like apps that aren't watched show up with a **Watch** button.
- Home tab shows whether the listener is actually connected, with a **Reconnect** button; the app asks Android to rebind the listener every time it is opened.
- Battery/background guidance for aggressive OEM ROMs (vivo, Xiaomi, …).
- More text sources for notifications that lack a standard body (text lines, ticker); skipped notifications now record why.
- Release automation: pushing a `v*` tag builds the APKs and publishes a GitHub release (notes taken from this changelog). Debug pre-release by default; signed, shrunk release builds once signing secrets are configured. See `docs/RELEASING.md`.

## [0.1.0] - 2026-12-15

First public build. **Debug build, early software** — see *Known issues*.

### Added
- **Auto translation for any SMS app.** A notification listener reads incoming messages from your default SMS app (and any chat apps you add), detects the language, translates on-device, and shows a translated notification that opens the same conversation. The original can be dismissed automatically, and the original's reply / mark-read buttons are copied across.
- **Manual translation.** A quiet notification with a *Translate* button, plus *Translate with Rosetta* in the text-selection menu of any app and in the share sheet. For editable text, *Replace* swaps your text for the translation so you can reply in the other person's language.
- **Rules.** Ordered, first-match-wins rules on app, sender (contains, or `re:` regex) and detected language → Auto / Manual / Off with a target language; global default behaviour when no rule matches. Rule engine is unit-tested.
- **On-device translation and language detection** (Google ML Kit, ~60 languages). Message text never leaves the phone; the network is used only to download language packs (Wi-Fi only for background downloads by default). Works fully offline once packs are installed.
- **Language pack manager.** *Languages* tab lists packs on the device with per-language **Delete** and **Delete all**, plus a downloadable list.
- Jetpack Compose UI with four tabs: Home (setup, defaults, watched apps), Rules, Languages, Translate.
- Release build configuration: R8 shrinking and per-CPU-architecture APKs (arm64 ≈ 20 MB, armeabi-v7a ≈ 15 MB).
- Apache-2.0 `LICENSE` and `NOTICE`; README, architecture / rules / privacy / development docs; brand assets (GitHub and LinkedIn banners, icons); git-flow contributing guide.
- CI: unit tests and debug APK artifacts on every push and pull request.

### Fixed (during device testing, before this release)
- Only the default SMS app is watched automatically. Previously every app that handles `sms:` links was, including WhatsApp and Zoom.
- When a notification has no sender title, the app name is used instead of an empty title.

### Known issues
- **Debug build.** Unshrunk, signed with a debug key, intended for testing. It is not a production release.
- Verified on **one device** only (vivo V2301A, Android 16, stock Messages app) using synthetic notifications. Real incoming SMS, Google Messages, Samsung Messages and other Android versions are untested.
- The *Translate* button on manual-mode prompts and the copied reply / mark-read buttons are implemented but not yet verified on a device.
- The shrunk release build has not been run on a device.
- Auto mode translates the **notification**, not the conversation inside your SMS app (use the selection menu for that).
- Very short messages ("ok") are often not detected and are skipped.
- Language pack sizes shown in the app are estimates (≈ 30 MB each).

[Unreleased]: https://github.com/suxarik/rosetta-sms/compare/v0.1.0...develop
[0.1.0]: https://github.com/suxarik/rosetta-sms/releases/tag/v0.1.0
