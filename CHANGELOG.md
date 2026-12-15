# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) · Versioning: [SemVer](https://semver.org/).

## [Unreleased]
### Added
- Apache-2.0 `LICENSE` and `NOTICE`.
- CI: unit tests + debug APK artifacts on every push/PR.
- Languages tab: "On this device" section with per-language Delete and Delete all (with confirmation and an English-bridge warning).
- Release build: R8 shrinking + per-ABI APKs (arm64 ≈ 20 MB, down from 82 MB universal debug).

### Fixed
- Only the default SMS app is watched automatically (previously every `smsto:` handler, incl. WhatsApp).
- Sender falls back to the app name when the notification has no title.

## [0.1.0] - unreleased (on develop; not yet tagged)
### Added
- Notification-listener pipeline: auto and manual translation for any SMS app (plus user-added apps).
- Rule engine (app / sender / detected language → auto, manual, off + target language), unit-tested.
- On-device translation and language detection (ML Kit); language pack manager.
- Selection-menu (`PROCESS_TEXT`) and share-sheet translation with *Replace* for editable text.
- Compose UI: Home, Rules, Languages, Translate.
- Documentation, brand assets, git-flow workflow.

### Known issues
- Not yet verified on physical hardware.
