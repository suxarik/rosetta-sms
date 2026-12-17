# Development

## Prerequisites
JDK 17 · Android SDK (platform 37.2 + build-tools; Gradle auto-installs if licenses are accepted) · optional: `rsvg-convert` (`brew install librsvg`) for brand assets.

`local.properties` (git-ignored) must contain `sdk.dir=/path/to/Android/sdk`, or set `ANDROID_HOME`.

## Commands
```bash
./gradlew :app:testDebugUnitTest     # unit tests
./gradlew :app:assembleDebug         # debug APK
./gradlew :app:assembleRelease       # shrunk (R8) per-ABI APKs, ~15-20 MB (unsigned — sign before installing)
python3 docs/brand/generate.py       # regenerate logos/banners
```

## Stack
Kotlin · Jetpack Compose (Material 3) · ML Kit Translate + Language ID · kotlinx-coroutines · AGP 9 / Gradle 9 · minSdk 26 · targetSdk 36.

## Layout
```
app/src/main/java/com/rosetta/sms/
  RosettaApp.kt                 Application: Store, TranslationEngine, notification channels
  core/                         No Compose here
    Model.kt, RuleEngine.kt     Pure Kotlin — unit-tested
    Store.kt                    SharedPreferences JSON persistence
    TranslationEngine.kt        ML Kit wrapper, Langs
    MessageListenerService.kt   The auto pipeline
    Notifier.kt                 Notification building
    TranslateActionReceiver.kt  "Translate" button
    Apps.kt                     SMS/launcher app discovery
  ui/                           Compose screens + TranslateTextActivity
docs/                           Documentation + brand/
```

## Manual test plan (until instrumented tests exist)
1. Grant notification access + notification permission. Download *Spanish* and *English* packs.
2. Default = Auto → English. From another phone/number, SMS *"¿Nos vemos a las ocho?"* → translated notification appears; original dismissed; tapping opens the SMS app; Reply works.
3. Toggle *Replace original* off → both notifications present.
4. Default = Manual → quiet prompt with *Translate to English* → tap → prompt becomes translation.
5. Add rule *sender contains <your number>* → Off → no processing.
6. Send an English SMS → untouched (already in target).
7. In any app, select text → *Translate with Rosetta*; in a text field use **Replace**.
8. Airplane mode + packs downloaded → still works. Without packs → original left alone.
9. Repeat with a second SMS app (Google Messages *and* Samsung Messages, or Fossify).

## Troubleshooting
- **Start with Home → Recent activity.** It says whether the listener is connected and, for every notification from a watched app, what happened and why (no text shown). An SMS app that isn't listed as watched appears there with a **Watch** button.
- **Nothing happens**: Notification access granted? App is in *Watched apps*? Disable battery optimisation for Rosetta if your OEM kills listeners.
- **"Rosetta" missing from selection menu**: some apps/OEMs hide it under ⋮ / More, or don't support `PROCESS_TEXT`; use Share.
- **Build: "requires compileSdk 37.2"**: let Gradle install it (accept licenses via `sdkmanager --licenses`).

## APK size
Debug builds are unshrunk; release builds use R8 and one APK per ABI (`arm64-v8a`, `armeabi-v7a`; x86 dropped). Roughly: debug universal 82 MB → release arm64 ≈ 20 MB, of which `libtranslate_jni.so` (ML Kit engine) is ≈ 16 MB and is not removable without dropping ML Kit. Language packs are **not** in the APK; they are downloaded to app storage on demand.

## Continuous integration
`.github/workflows/ci.yml` runs on every push to `main`, `develop`, `release/**`, `hotfix/**` and on every pull request: Gradle wrapper validation → unit tests → `assembleDebug`. The debug APKs (one per CPU architecture) are uploaded as the `rosetta-sms-debug-<sha>` artifact for 14 days; test reports are uploaded when tests fail. Tag-triggered releases are a separate workflow — see [RELEASING.md](RELEASING.md).
