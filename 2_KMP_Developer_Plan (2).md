# Raqamli Inventar — KMP Developer Plan (Kotlin Multiplatform + Android)

03.11.2026

## Role and scope

The KMP developer builds the shared Kotlin module that both mobile apps run on, and the Android app's UI on top of it. The iOS developer builds only SwiftUI screens and platform code, calling into this module. So everything the two apps have in common is written once, here: API calls, the offline database, the sync engine and the screen logic.

**Owns**

- `shared` KMP module (Android + iOS targets): domain models, API client, auth and token storage, offline SQLite database, sync queue, conflict handling, screen state holders (view models)
- Android app in Jetpack Compose: every mobile screen for Android 10+
- Android platform code: camera scanning, Bluetooth HID scanners, Zebra/Honeywell terminals, Bluetooth label printer, push notifications, background sync
- Publishing the shared framework for iOS (XCFramework via Swift Package Manager) every sprint
- Google Play release

**Does not own**

- iOS screens and iOS platform code (camera, CoreBluetooth, APNs setup) — iOS developer
- Server endpoints — backend developer

**Mobile scope from the TZ:** QR scanning, item card, issue acceptance, transfers, fault reports, "My property", approvals, inventory counting with offline mode, security gate checks, initial labeling (§4.1, FT-4.5, FT-5.3, FT-6.1, FT-6.5, FT-7.1, FT-9.5–9.7, FT-14.x).

## Tech stack

Kotlin Multiplatform for shared logic and Jetpack Compose for Android UI are fixed; the libraries below are proposals to confirm before M1 ends.

| Need | Proposed library | Where |
| --- | --- | --- |
| Language | Kotlin 2.x, Gradle Kotlin DSL, version catalog | shared + Android |
| Networking | Ktor client (OkHttp engine on Android, Darwin on iOS) | shared |
| JSON | kotlinx.serialization | shared |
| Async | kotlinx.coroutines, Flow | shared |
| Dates | kotlinx.datetime | shared |
| Offline DB | SQLDelight, encrypted with SQLCipher (NFT-1.5, 2.5) | shared |
| Dependency injection | Koin | shared + Android |
| Key-value settings | multiplatform-settings (Keychain on iOS, EncryptedSharedPreferences on Android) | shared |
| Swift interop | SKIE (Touchlab): Flows become `AsyncSequence`, sealed classes become Swift enums | shared → iOS |
| API client generation | OpenAPI Generator, `kotlin` client with `multiplatform` library | shared |
| Logging | Napier | shared |
| Android UI | Jetpack Compose, Material 3, Navigation Compose | Android |
| Camera scanning | CameraX + ML Kit Barcode Scanning | Android |
| Background sync | WorkManager | Android |
| Push | Firebase Cloud Messaging | Android |
| Biometric login (FT-14.6) | AndroidX Biometric | Android |
| Tests | kotlin.test, Turbine, Ktor MockEngine, Compose UI tests | shared + Android |

## Architecture and module structure

The shared module holds everything except pixels and hardware; each platform supplies UI and a few small interfaces (scanner, printer, secure storage) that the shared code calls.

```text
mobile/
├── shared/
│   ├── commonMain/
│   │   ├── core/        Result types, errors, i18n keys, date and money formatters (NFT-4.5)
│   │   ├── network/     Ktor client, auth interceptor, token refresh, generated API
│   │   ├── db/          SQLDelight schema: items, rooms, sessions, expected lists, outbox
│   │   ├── sync/        Outbox queue, uploader, conflict model, connectivity watcher
│   │   ├── domain/      Models and use cases (scan, accept, transfer, count, report fault)
│   │   ├── feature/     One view model per screen, exposing StateFlow<UiState>
│   │   └── platform/    expect interfaces: Scanner, LabelPrinter, SecureStore, Haptics
│   ├── androidMain/     actual implementations for Android
│   └── iosMain/         actual implementations for iOS (Darwin engine, Keychain)
└── androidApp/          Compose screens, navigation, CameraX, WorkManager, FCM
```

The iOS app lives in its own folder (`iosApp/`) and imports `shared` as an XCFramework.

**Rules**

- View models live in `commonMain` and expose one `StateFlow<UiState>` plus plain functions for user actions. Android collects the flow in Compose; iOS observes it through SKIE.
- No Android or iOS types in `commonMain`. Hardware sits behind `expect` interfaces.
- Every write action goes into the outbox table first, then uploads. The UI never waits on the network to confirm a scan.
- Every outbox row carries a client UUID, the same idempotency key the backend sync API expects.

## Milestones and tasks

The shared module must land one step ahead of the iOS developer: each milestone's view models are published by its midpoint so iOS screens can be built in the second half.

| Milestone | Weeks | KMP + Android goal |
| --- | --- | --- |
| M1 Foundation | 1–3 | Project, shared skeleton, login, first XCFramework for iOS |
| M2 Asset Core | 4–7 | Scanner, item card, label verification, initial labeling |
| M3 Movements | 8–11 | Accept issue, transfers, faults, "My property", approvals, push |
| M4 Inventory | 12–15 | Offline DB, counting, sync queue, conflicts |
| M5 Finance & Integrations | 16–18 | E-IMZO mobile signing, Bluetooth printer, write-off steps |
| M6 Hardening | 19–21 | Encryption, device revoke, field tests, guides |
| M7 Pilot & Handover | 22–24 | Pilot inventory, fixes, Play Store release |

### M1 Foundation (weeks 1–3)

**K1.1 Project setup.** Create the KMP project with `shared` and `androidApp`, Gradle version catalog, Koin, Napier, CI that builds the Android APK, runs shared tests and builds the iOS XCFramework. Publish the framework as a Swift package (local path or private Git repo) the iOS developer can add in Xcode.
*Done when:* the iOS developer opens a SwiftUI "Hello" screen that calls a Kotlin function.

**K1.2 Network layer.** Generate the API client from the backend's `openapi.yaml`. Add an auth plugin that attaches the access token, refreshes it on 401 once, and logs out if refresh fails. Map the backend's problem+json errors to a sealed `AppError` with uz/ru/en messages. Point the base URL at the Prism mock until real endpoints exist.

**K1.3 Login and session (NFT-3.6, 3.8, FT-14.6).** Shared `LoginViewModel`: username, password, 2FA code when the role needs it. Store tokens in `SecureStore` (Android Keystore / iOS Keychain). Register the device with the backend on first login. Session timeout is a setting from the server. Optional PIN or biometric unlock after the first login.
*Done when:* login works on Android against the mock, and the same view model drives the iOS login screen.

**K1.4 Android app shell.** Compose theme with WCAG AA contrast (NFT-4.4), bottom navigation by role, language switch uz/ru/en (NFT-4.1).

### M2 Asset Core (weeks 4–7)

**K2.1 Scanner abstraction (FT-14.3, 14.4).** Define `expect interface Scanner { val scans: Flow<ScanEvent> }`. Android actual: CameraX + ML Kit with autofocus and a torch toggle; Bluetooth HID scanners (they type like a keyboard, so capture key events on a hidden field); Zebra DataWedge and Honeywell intents for terminals. Shared logic: parse `https://[domain]/a/{id}`, reject foreign codes, detect duplicates within a session, trigger beep and vibration.
*Done when:* the same scan screen works with camera, a Bluetooth scanner and one terminal model.

**K2.2 Item card from scan (FT-8.1, NFT-1.1).** Shared `ItemCardViewModel` loads the card and history; Android screen shows identification, location, responsible person, status and timeline. Cache the last viewed cards. Target: scan to card under 2 s on 4G.

**K2.3 Label verification (FT-4.5).** After the warehouse sticks a label, scan it; if the ID matches the item being labeled, mark it "Markirovka qilingan".

**K2.4 Initial labeling mode (FT-1.5, §12.2).** Scan a room QR, then for each object stick a new label and link it to an imported record found by inventory or serial number. Collect "in list but not here" and "here but not in list" separately and upload both.

**K2.5 Publish M2 view models for iOS by week 5.**

### M3 Movements (weeks 8–11)

**K3.1 Issue and acceptance (FT-5.2–5.4).** Warehouse flow: scan item, scan room, pick recipient, send. Recipient flow: open from push, review, confirm with a one-time code (E-IMZO comes in M5) or reject with a reason.

**K3.2 Transfers (FT-6.1).** Scan item, choose new room and new responsible person, submit; the new person confirms in their inbox.

**K3.3 Fault report (FT-7.1, NFT-4.3).** Scan, type a description, take a photo, pick urgency, send. Three taps or fewer from app open to scan.

**K3.4 "My property" and approval inbox (FT-14.1, 14.2).** List of my items with status; pending approvals with one-tap approve or reject.

**K3.5 Security gate mode (FT-6.5).** Scan at the exit and show a full-screen green "permit valid until DD.MM.YYYY" or red "no permit".

**K3.6 Push (FT-13.x).** FCM on Android; register the token with the backend; route a tap to the right screen. Shared code parses the payload so iOS routes the same way.

### M4 Inventory (weeks 12–15)

**K4.1 Offline database (NFT-1.5, 2.5).** SQLDelight tables for sessions, rooms, expected items, count results and the outbox. Download the member's session package before going out; at least 5,000 items. Data must survive killing the app and rebooting the phone.

**K4.2 Counting flow (FT-9.5, 9.6).** Scan the room QR to open its expected list, then scan items. Expected items get a green tick; items from another room or unknown codes get a yellow mark. For each item set condition (soz, ta'mirtalab, yaroqsiz), add a comment and photo. Items without a label are found by serial or inventory number.

**K4.3 Sync engine (FT-9.7, FT-14.5).** A connectivity watcher triggers upload of outbox rows in order, in batches, with the client UUID. Show a "N waiting to send" badge. On Android, WorkManager retries in the background. Show conflicts the server returns and let the chair resolve them.
*Test plan:* count a room in airplane mode, kill the app, reboot, reconnect; then 30 devices syncing together with the backend team.

**K4.4 Session notifications (FT-13.8, 13.9).** "Session opened, rooms assigned" and "item not found" pushes open the right session screen.

**K4.5 Publish M4 view models for iOS by week 13.**

### M5 Finance & Integrations (weeks 16–18)

**K5.1 E-IMZO mobile signing.** Shared flow: fetch challenge, hand it to the platform signer, send the signed result. Android actual opens the E-IMZO Mobile app via deep link and receives the result.

**K5.2 Bluetooth label printer (§9.3, FT-9.6).** `expect interface LabelPrinter`; Android actual sends ZPL or CPCL over Bluetooth to the portable printer to reprint a damaged label during counting. The ID stays the same; the reason is sent to the backend.

**K5.3 Write-off and repair mobile steps (FT-11.2, FT-7.7).** Responsible person submits a write-off application with photos; confirm items returned from repair.

### M6 Hardening (weeks 19–21)

**K6.1 Mobile security.** SQLCipher encryption, certificate pinning in Ktor, no tokens or personal data in logs, wipe local data when the server revokes the device (NFT-3.8).

**K6.2 Field tests.** Cheap Android 10 phones, low light, damaged labels (error level Q), Wi-Fi dead zones, three scanner types, the Bluetooth printer.

**K6.3 Performance.** Lists of 5,000 items scroll smoothly; scan feedback under 300 ms.

**K6.4 Guides (§13).** Android user guide and the one-page cheat sheet for responsible persons, shared with the iOS developer.

### M7 Pilot & Handover (weeks 22–24)

**K7.1 Pilot inventory.** Run the test count in the pilot building with the real commission; target a match rate of 98% or more.

**K7.2 Fixes and release.** Fix pilot bugs, release on Google Play (or internal MDM), hand over signing keys.

**K7.3 Training.** Run the commission's practice count (§12.3).

## Contracts with the backend and iOS developers

The KMP developer is both a consumer (of the backend API) and a provider (of the shared framework to iOS).

| What | With | When | Notes |
| --- | --- | --- | --- |
| `openapi.yaml` + mock server | Backend gives | Week 3 | Regenerate the client on every API change |
| Sync package and batch API design | Backend, together | Week 10 | Client UUID per action, per-action result |
| Push payload format | Backend gives | Week 9 | Same shape for FCM and APNs |
| Shared XCFramework release | iOS receives | Every Friday | Tagged version + changelog of view model changes |
| View model API per screen | iOS receives | Midpoint of each milestone | `UiState` data class + action functions, documented in KDoc |
| `expect` platform interfaces (Scanner, LabelPrinter, SecureStore, Haptics, Signer) | iOS implements | Defined week 4, final week 15 | iOS writes the Swift side |

**Rule:** a breaking change to a published view model needs the iOS developer's OK before merge.

## Definition of done and standards

A task is done when it works on Android, its shared code is published for iOS, and it is shown against its FT number.

- [ ] Shared logic covered by `commonTest` (view models with Turbine, network with Ktor MockEngine); at least 70% of `commonMain`
- [ ] No platform imports in `commonMain`
- [ ] Compose screen has a UI test for the main path
- [ ] Strings in uz, ru, en; dates DD.MM.YYYY, amounts in so'm with space separators
- [ ] Main actions reachable in 3 taps or fewer (NFT-4.3)
- [ ] Works offline where the TZ requires it
- [ ] Code reviewed; ktlint and detekt pass

## Risks and open questions

Offline sync is the riskiest part of the mobile work; design it with the backend in week 10, not later.

| Risk | Effect | Fallback |
| --- | --- | --- |
| Sync conflicts handled differently on server and client | Lost or doubled count results | One shared conflict model in `commonMain`, contract tests against the real backend |
| Kotlin/Swift interop friction | iOS developer slowed down | SKIE from day one; keep view model APIs simple (no generics on public types) |
| E-IMZO Mobile deep-link flow undocumented | Mobile signing late | One-time code confirmation until M5 |
| Commission uses many cheap phone models (§14.2) | Camera scanning unreliable | Support Bluetooth scanners as the main input |

**Questions to decide**

- [ ] Koin or Kotlin-Inject for dependency injection?
- [ ] Will the commission use personal phones or bought terminals (Zebra, Honeywell)? This decides which scanner integration comes first.
- [ ] Which portable printer model (Zebra ZQ series uses ZPL/CPCL)?
- [ ] Google Play public listing, or internal distribution through MDM?
