# Privacy

## What Rosetta reads
- **Notifications** of apps you watch (auto-detected SMS apps + apps you add): sender/title and message text, via Android's *Notification access*. Other apps' notifications are ignored immediately.
- **Text you select** and send to *Translate with Rosetta* / Share.

## Where it goes
- **Nowhere.** Language detection and translation run on-device (Google ML Kit).
- The only network use is **downloading language packs** (`INTERNET` permission). Packs contain no user data.
- No analytics, no accounts, no ads.

## What is stored
- Settings and rules (names, patterns, language codes, watched app package names) in app-private storage.
- **Message text is not persisted.** In manual mode the text is held in the *Translate* button's pending intent until that notification is dismissed.
- `allowBackup` is off, so settings are not copied to cloud backups.

## Permissions
| Permission | Why |
|---|---|
| Notification access (special) | Read incoming-message notifications. |
| `POST_NOTIFICATIONS` | Show translations (Android 13+). |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Download language packs. |
| *(none for SMS)* | Rosetta never requests `READ_SMS`/`RECEIVE_SMS`. |

## If you publish to Google Play
Apps using notification access are scrutinised. Be ready to: explain the core functionality in the listing, show a prominent in-app disclosure before sending users to the permission screen, and complete the Data Safety form (no data collected/shared). Verify current policy text at release time.
