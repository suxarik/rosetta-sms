# Architecture

## Goal
Work with **any** SMS app, translate **automatically or on demand**, according to **user rules** — without being the default SMS app and without sending text off-device.

## Key decision: notifications, not SMS APIs

| Option | Verdict |
|---|---|
| Become the default SMS app | Replaces the user's app; not "seamless with any app". Rejected. |
| `SMS_RECEIVED` broadcast (`RECEIVE_SMS`) | SMS only (no RCS/chat), restricted permission on Google Play. Rejected for now. |
| Accessibility service / screen overlay | Powerful but invasive and heavily policed. Rejected. |
| **`NotificationListenerService`** | Works with every app that notifies, incl. RCS. One user-granted permission. **Chosen** for auto. |
| **`ACTION_PROCESS_TEXT` + share target** | Works in any app's text selection menu and in editable fields. **Chosen** for manual. |

## Components

```mermaid
flowchart LR
    SMS[Any SMS app] -- notification --> L[MessageListenerService]
    L --> X[extract newest message]
    X --> D[TranslationEngine.detect]
    D --> R[RuleEngine.decide]
    R -- OFF --> N0[nothing]
    R -- AUTO --> T[TranslationEngine.translate]
    T --> N1[Notifier.postTranslated<br/>+ dismiss original]
    R -- MANUAL --> N2[Notifier.postPrompt<br/>'Translate' button]
    N2 -- tap --> A[TranslateActionReceiver] --> T2[translate] --> N3[Notifier.updateWithTranslation]
    U[Any app: select text] -- PROCESS_TEXT / SEND --> TA[TranslateTextActivity] --> T3[translate] -- Replace/Copy --> U
```

| Component | File | Responsibility |
|---|---|---|
| `MessageListenerService` | `core/` | Filters to watched apps, extracts newest message (MessagingStyle first), dedupes re-posts, drives the pipeline, cleans up our notification when the original is read. |
| `RuleEngine` | `core/` | **Pure Kotlin**: `(rules, settings, message, detectedLang) → Decision`. Unit-tested. |
| `TranslationEngine` | `core/` | ML Kit language-id + translation, language pack download/delete, translator cache. |
| `Notifier` | `core/` | Channels; builds translated / prompt notifications, copying the original's content intent and actions (reply, mark-read). |
| `TranslateActionReceiver` | `core/` | Handles the *Translate* button. |
| `Store` | `core/` | Settings + rules as JSON in SharedPreferences, exposed as `StateFlow`. |
| `Apps` | `core/` | Finds the current default SMS app (fallback: `SMS_DELIVER` receivers guarded by `BROADCAST_SMS`) and launcher apps for the "watch another app" picker. |
| UI | `ui/` | Jetpack Compose: Home, Rules, Languages, Translate; `TranslateTextActivity` dialog. |

## Auto-mode details
- **Watched apps** = the current default SMS app (re-evaluated, so switching SMS apps just works) ∪ user-added apps. Package visibility uses `<queries>`, not `QUERY_ALL_PACKAGES`.
- **Which message?** The newest entry of the `MessagingStyle` (own outgoing messages skipped); fallback to `EXTRA_BIG_TEXT`/`EXTRA_TEXT`.
- **Replace original**: we post ours with a stable id derived from the original's key, then `cancelNotification(key)`. We remember keys we cancelled so `onNotificationRemoved` doesn't also remove our translation. If the user reads the thread in the SMS app (original removed by the app), ours is removed too.
- **Tap behaviour**: the translated notification's content intent opens `MessageActivity` (full translation + original text + *Original in <app>*), which fires the original notification's `PendingIntent` (fallback: the app's launcher intent). The texts are extras of that PendingIntent, kept by the system only while the notification exists.
- **Silent heads-up**: the translated channel is high-importance but muted — the original app already made the sound.
- **Failure mode**: if translation isn't possible (pack missing, offline, language undetermined, already in target) the original notification is left untouched.

## Transliteration
ML Kit's translator only understands native scripts, and its language ID can't recognise Georgian typed in Latin letters. `core/Translit.kt` therefore (1) recognises romanised Georgian by a small vocabulary score, and romanised Russian via ML Kit's `ru-Latn` tag, (2) converts the text to Cyrillic/Mkhedruli with ordered digraph rules, and (3) translates that. The detected code carries a `-Latn` suffix (`ka-Latn`) so the UI says *Georgian (Latin letters)*; rules compare base languages, so a "Georgian" rule matches both forms. Other `-Latn` tags (ar, hi, el, …) are treated as undetermined instead of being mistranslated as the base language.

## Why ML Kit
On-device, free, offline after download, ~60 languages, automatic pivot through English for non-English pairs. Trade-off: quality below large cloud models. A pluggable engine interface is on the roadmap.

## Persistence
`SharedPreferences("rosetta")`: `settings` (JSON object) and `rules` (JSON array). **Message text is never persisted.** The *Translate* button's `PendingIntent` carries the message text in memory only, until the notification is dismissed.
