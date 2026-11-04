# K7.2 Release (Android)

Status: build pipeline ready; **not released** (needs the Play account, upload key and production values).

## Build
- Tag `vX.Y.Z` → CI job `release-bundle` builds a signed AAB (`versionCode` = run number, `versionName` = tag).
- Secrets: `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`; optional `CERT_PINS` (two SPKI pins, D119) and `FIREBASE_*` (push, D79).
- Local unsigned check: `./gradlew :androidApp:bundleRelease` (AAB ≈ 28 MB; Play splits per ABI, D87).

## Before the first release
| Item | Owner |
|---|---|
| Production API URL and QR domain (`inventar.ttpu.uz` is a placeholder) | backend dev |
| Two certificate pins for the production host | backend / admin |
| Firebase project + 4 values | team lead |
| Upload key created and stored by TTPU (not by a developer); Play App Signing on | TTPU IT |
| Field test K6.2 passed; screenshots for guides | mobile + commission |
| Baseline profile if cold start on Android 10 > 1.5 s (D125) | mobile |

## Hand-over (K7.2 "hand over signing keys")
Upload keystore + passwords go to TTPU IT in a password manager; Play App Signing keeps the app key with Google, so losing the upload key is recoverable. Alternative to Play: internal MDM distributes the same signed AAB/APK.
