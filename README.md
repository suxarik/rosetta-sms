<p align="center">
  <img src="docs/brand/png/readme-header.png" alt="Rosetta SMS — translate any SMS app, on-device, automatically" width="100%">
</p>

<p align="center">
  <img alt="platform" src="https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white">
  <img alt="on-device" src="https://img.shields.io/badge/translation-on--device%20(ML%20Kit)-1B5E7B">
  <img alt="status" src="https://img.shields.io/badge/status-0.1.0%20early-orange">
</p>

**Rosetta SMS** translates the text messages you receive — from *whichever* SMS app you already use — into the language you want, automatically or on demand, using rules you define. Translation runs **on your phone**; message text never leaves it.

> **Status: 0.1.0, early.** It compiles, the rule engine is unit-tested, and the debug APK builds. It has **not yet been run on a physical device or emulator** — expect rough edges. See [Known limitations](#known-limitations).

## How it plugs into "any" SMS app

Android does not let one app change another app's screen, so Rosetta does not try to. Instead it uses three mechanisms that work with every messaging app:

| Mechanism | Mode | What it does |
|---|---|---|
| **Notification access** | Auto + Manual | Reads incoming-message notifications of any SMS app, translates, and shows its own notification (same tap target, reply buttons kept). Optionally dismisses the original. |
| **Selection menu** (`PROCESS_TEXT`) | Manual | Select text in *any* app → **Translate with Rosetta**. In a text field, **Replace** swaps your text for the translation — reply in the other person's language. |
| **Share sheet** | Manual | Share → *Rosetta SMS* from any app. |

No need to make Rosetta your default SMS app, and no SMS permissions are requested.

## Features

- **Auto or manual**, globally or per rule. Manual shows a quiet notification with a *Translate* button.
- **Rules** (first match wins): by app, sender name/number (contains or `re:` regex), and detected language → auto / manual / off + target language. [Details](docs/RULES.md).
- **Language detection** per message; skips messages already in your target language.
- **Offline** once language packs are downloaded (~30 MB each, ~60 languages). The **Languages** tab shows what's on the device and lets you delete any pack or all of them.
- **Small**: ~20 MB release APK per CPU architecture (of which ~16 MB is Google's on-device translation engine).
- **Private by design** — see [docs/PRIVACY.md](docs/PRIVACY.md).
- Works with SMS apps (Google Messages, Samsung Messages, …) and optionally RCS/chat apps you add.

## Install & build

Requirements: JDK 17, Android SDK (Gradle downloads missing platform components if licenses are accepted), an Android 8.0+ device.

```bash
./gradlew :app:testDebugUnitTest      # rule-engine tests
./gradlew :app:assembleDebug          # → app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

More in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## First run

1. Open **Rosetta SMS → Home** and grant **Notification access** (and notification permission on Android 13+).
2. Pick your **default target language** and mode.
3. In **Languages**, pre-download the packs you need (otherwise the first translation downloads on demand — on Wi-Fi only for auto mode by default).
4. Optionally add **Rules** and extra **watched apps**.
5. Text yourself something in another language.

## Known limitations

- **Can't edit the SMS app's own thread view.** Auto mode translates the *notification*; to translate inside the conversation use the selection menu.
- Depends on the SMS app posting a notification with the message text. Apps/OS settings that suppress notifications mean nothing to translate.
- Auto mode needs the language pack on the device; if it can't be downloaded (e.g. cellular with Wi-Fi-only on), the original notification is left alone.
- Language detection on very short messages ("ok", "👍") is unreliable; these are skipped.
- If you publish this on Google Play, notification-listener apps get extra policy scrutiny — see [docs/PRIVACY.md](docs/PRIVACY.md).

## Documentation

| | |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Components, data flow, design decisions |
| [docs/RULES.md](docs/RULES.md) | Rule semantics + examples |
| [docs/PRIVACY.md](docs/PRIVACY.md) | What is read, stored, and sent |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | Build, test, project layout, manual test plan |
| [docs/BRAND.md](docs/BRAND.md) | Logos, banners (GitHub / LinkedIn), how to regenerate |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Git-flow branching and commit conventions |
| [CHANGELOG.md](CHANGELOG.md) | Release notes |

## Roadmap

- [ ] Verify on real devices (Google Messages, Samsung Messages, Fossify/other)
- [ ] In-app message history with per-message *Translate*
- [ ] Per-contact language memory (learn the language a contact usually writes in)
- [ ] Translate-and-send reply composer
- [ ] Optional cloud engine (DeepL / Google) behind an explicit opt-in
- [ ] Instrumented UI tests, release signing, F-Droid metadata

## License

Not chosen yet — add a `LICENSE` file before publishing.
