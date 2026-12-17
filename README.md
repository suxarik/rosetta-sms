<p align="center">
  <img src="docs/brand/png/readme-header.png" alt="Rosetta SMS — translate any SMS app, on-device, automatically" width="100%">
</p>

<p align="center">
  <a href="https://github.com/suxarik/rosetta-sms/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/suxarik/rosetta-sms/actions/workflows/ci.yml/badge.svg?branch=develop"></a>
  <img alt="license" src="https://img.shields.io/badge/license-Apache--2.0-blue">
  <img alt="platform" src="https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white">
  <img alt="on-device" src="https://img.shields.io/badge/translation-on--device%20(ML%20Kit)-1B5E7B">
  <img alt="status" src="https://img.shields.io/badge/status-0.1.0%20early-orange">
</p>

**Rosetta SMS** translates the text messages you receive — from *whichever* SMS app you already use — into the language you want, automatically or on demand, using rules you define. Translation runs **on your phone**; message text never leaves it.

> **Status: 0.1.0, early.** Working end to end on one physical phone; not yet broadly tested.
>
> | Verified | Not yet verified |
> |---|---|
> | Auto mode: Spanish → English notification, original dismissed (vivo, Android 16, built-in Messages app) | Real incoming SMS from a real sender (tested with synthetic notifications) |
> | Manual mode prompt, per-sender **Off** rule, "already in target language" skip | The **Translate** button on the prompt; copied reply/mark-read buttons |
> | Fully offline translation once packs are downloaded; language pack manager | Google Messages, Samsung Messages and other SMS apps; Android versions other than 16 |
> | Rule engine unit tests (6) | Release (R8-shrunk) build on a device |
>
> Expect rough edges — see [Known limitations](#known-limitations).

## How it plugs into "any" SMS app

Android does not let one app change another app's screen, so Rosetta does not try to. Instead it uses three mechanisms that work with every messaging app:

| Mechanism | Mode | What it does |
|---|---|---|
| **Notification access** | Auto + Manual | Reads incoming-message notifications of any SMS app, translates, and shows its own notification (opens the same conversation; the original's reply/mark-read buttons are copied across). Optionally dismisses the original. |
| **Selection menu** (`PROCESS_TEXT`) | Manual | Select text in *any* app → **Translate with Rosetta**. In a text field, **Replace** swaps your text for the translation — reply in the other person's language. |
| **Share sheet** | Manual | Share → *Rosetta SMS* from any app. |

No need to make Rosetta your default SMS app, and no SMS permissions are requested.

## Features

- **Auto or manual**, globally or per rule. Manual shows a quiet notification with a *Translate* button.
- **Rules** (first match wins): by app, sender name/number (contains or `re:` regex), and detected language → auto / manual / off + target language. [Details](docs/RULES.md).
- **Language detection** per message; skips messages already in your target language.
- **Transliterated messages** (a language typed in Latin letters, e.g. Georgian *"gamarjoba, rogor xar?"* or Russian *"privet, kak dela"*) are converted back to the native script and then translated. Best-effort — chat spelling varies. Georgian and Russian for now.
- **Offline** once language packs are downloaded (~30 MB each, ~60 languages). The **Languages** tab shows what's on the device and lets you delete any pack or all of them.
- **Small**: ~20 MB release APK per CPU architecture (of which ~16 MB is Google's on-device translation engine).
- **Private by design** — see [docs/PRIVACY.md](docs/PRIVACY.md).
- Follows whichever app is your **default SMS app** (so switching apps just works), and can also watch RCS/chat apps you add. Because it works from notifications it should work with any of them, but only the stock vivo Messages app has been tested so far.

## Install & build

**Quickest:** open the latest green run under [Actions](https://github.com/suxarik/rosetta-sms/actions/workflows/ci.yml), download the `rosetta-sms-debug-*` artifact, and install `app-arm64-v8a-debug.apk` (most phones; use `armeabi-v7a` for old 32-bit ones). CI builds debug APKs on every push and pull request. Debug builds are for testing: they're unshrunk and signed with a debug key.

**From source** — JDK 17, Android SDK (Gradle downloads missing platform components if licenses are accepted), an Android 8.0+ device:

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
- Transliteration is rule-based: it recognises Georgian by common words and Russian via ML Kit, and the conversion can't resolve every spelling ambiguity (e.g. `c`/`ts`, `t`/`T`). Other romanised languages (Arabic, Hindi, Greek…) aren't converted yet and are skipped rather than mistranslated.
- Language detection on very short messages ("ok", "👍") is unreliable; these are skipped.
- If you publish this on Google Play, notification-listener apps get extra policy scrutiny — see [docs/PRIVACY.md](docs/PRIVACY.md).

## Documentation

| | |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Components, data flow, design decisions |
| [docs/RULES.md](docs/RULES.md) | Rule semantics + examples |
| [docs/PRIVACY.md](docs/PRIVACY.md) | What is read, stored, and sent |
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | Build, test, project layout, manual test plan |
| [docs/RELEASING.md](docs/RELEASING.md) | Cutting a release; tag → GitHub release automation; signing |
| [docs/BRAND.md](docs/BRAND.md) | Logos, banners (GitHub / LinkedIn), how to regenerate |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Git-flow branching and commit conventions |
| [CHANGELOG.md](CHANGELOG.md) | Release notes |

## Roadmap

- [ ] Verify on more devices and SMS apps (Google Messages, Samsung Messages, Fossify); test a signed release build
- [ ] In-app message history with per-message *Translate*
- [ ] Per-contact language memory (learn the language a contact usually writes in)
- [ ] Translate-and-send reply composer
- [ ] Optional cloud engine (DeepL / Google) behind an explicit opt-in
- [ ] Instrumented UI tests, release signing, F-Droid metadata

## Contributing

Issues and PRs welcome — see [CONTRIBUTING.md](CONTRIBUTING.md) (git-flow: branch from `develop`).

## License

[Apache License 2.0](LICENSE) © suxarik and contributors. See [NOTICE](NOTICE).

Translation and language detection use Google ML Kit, which is provided under [its own terms](https://developers.google.com/ml-kit/terms) and is not covered by this license.
