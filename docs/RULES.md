# Rules

Rules decide **what happens** to an incoming message. They are checked **top to bottom**; the **first enabled rule whose conditions all match** wins. If none match, the default behaviour (Home tab) applies. Reorder with the ▲▼ buttons.

## Conditions (all optional, ANDed)

| Condition | Meaning |
|---|---|
| **App** | Only messages from this app. *Any app* = no restriction. |
| **Sender contains** | Case-insensitive substring of the sender name/number as shown in the notification. Prefix `re:` for a regex (case-insensitive, *find* semantics). Empty = anyone. |
| **Message language is** | Only when the detected language equals this one. If detection fails, a rule with a language condition does not match. |

## Action

| Mode | Behaviour |
|---|---|
| **Auto** | Translate and show the translated notification immediately. |
| **Manual** | Quiet notification with a **Translate** button. |
| **Off** | Leave the message alone. |

Plus **Translate into** (not used for Off). A message already in the target language is never translated.

## Examples

| Goal | Rule (top → bottom) |
|---|---|
| Never touch bank/OTP codes | sender `re:bank\|code\|otp` → **Off** |
| Mum writes Spanish; always translate | sender `mama`, language *Spanish* → **Auto** → English |
| Unknown numbers: ask first | sender `re:^\+` → **Manual** → English |
| Everything else | *(no rule)* — Home default, e.g. **Auto** → English |
| Work chat app in German, ask first | app *Slack*, language *German* → **Manual** → English |

> Put specific rules above general ones. A broad rule at the top shadows everything below it.

## Semantics reference
Implemented in `core/RuleEngine.kt`, covered by `RuleEngineTest` (first-match, disabled rules, AND of conditions, case-insensitivity, regex, invalid-regex-never-matches, blank pattern).
