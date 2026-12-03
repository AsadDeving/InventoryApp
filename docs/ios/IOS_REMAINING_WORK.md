# iOS Remaining Work — SwiftUI Implementation Guide

Derived directly from the committed `shared` and `androidApp` code (`IosScreenScope`, `shared/presentation/*`, `shared/platform/*`, `androidApp/ui/*`).
All business logic, QR validation, API calls, offline SQLDelight storage, outbox queuing, and error translations live in `Shared.xcframework`. This document lists everything left to build on the **iOS (SwiftUI) side**.

> **MVP Scope:** Target iOS 15+ · SwiftUI · Xcode 16 · Intel Mac (`iosX64`) + real iPhone (`iosArm64`). **Out of scope for MVP (`later`):** APNs/FCM push notifications, Universal Links, E-IMZO signing, portable Bluetooth label printer, SQLCipher on iOS, App Store / TestFlight / ABM.

---

## a. Screen Table (All Mobile Screens)

| Screen | Android Compose file (`androidApp/ui/...`) | Figma Frame (`CLAUDE.md`) | `IosScreenScope` | ViewModel | `UiState` type | Main user actions | Plan ID | FT / NFT | Shared status | Phase | Works vs. Prism mock? |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| **App Root / Auth Gate** | `root/RootScreen.kt` | — | `root()` | `RootViewModel` | `SessionState` *(sealed)* | `onAppForegrounded()`, `onUserInteraction()`, `logout()` | K1.3 | NFT-3.6, 3.8 | `ready` | **MVP** | Yes (`/api/v1/me`) |
| **Login** | `login/LoginScreen.kt` | — | `login()` | `LoginViewModel` | `LoginUiState` *(data class)* | `onUsernameChanged`, `onPasswordChanged`, `onCodeChanged`, `submit`, `backToCredentials` | K1.3 | NFT-3.2, 3.4, FT-14.6 | `ready` | **MVP** | Yes (`/auth/login`, `/auth/2fa`, `/devices`, `/me`) |
| **Public QR Lookup** | `login/LoginScreen.kt` *(sheet)* | `16:1364` QR ommaviy | `publicQr()` | `PublicQrViewModel` | `PublicQrUiState` *(data class)* | `onCameraCode`, `onQueryChanged`, `submitQuery`, `clear` | K2.2 | FT-4.2, FT-4.7, FT-8.7 | `ready` | **MVP** | Yes (`/api/v1/public/items/{id}`) |
| **Main Shell / Nav** | `shell/MainShell.kt` | — | `shell()` | `ShellViewModel` | `ShellUiState` *(data class)* | `tabFor(dest, tabs)`, `consumed()` + `MainTabsKt.tabsFor(roles:)` | K1.4, K3.6 | NFT-4.3, FT-13.x | `ready` | **MVP** *(push routing: `later`)* | N/A (local) |
| **Home Dashboard** | `home/HomeScreen.kt` | — | `home()` | `HomeViewModel` | `HomeUiState` *(data class)* | `refresh()` | K1.4 | NFT-4.3 | `ready` | **MVP** | Yes |
| **Scan** | `scan/ScanScreen.kt` | `15:1050` Skanerlash | `scanner()` | `ScannerViewModel` | `ScannerUiState` *(data class)* | `setMode`, `toggleTorch`, `onCameraCode`, `onCameraStatusChanged`, `onScan`, `onManualInputChanged`, `submitManual`, `resetSession` | K2.1 | FT-4.2, 14.3, 14.4 | `ready` | **MVP** | N/A (local parse) |
| **Item Card** | `item/ItemCardScreen.kt` | — | `itemCard()` | `ItemCardViewModel` | `ItemCardUiState` *(sealed)* | `open(target)`, `choose(match)`, `retry()`, `close()` | K2.2 | FT-8.1, 8.7, 10.2, 11.6, NFT-1.1 | `ready` | **MVP** | Yes (`/items/{id}`, `/history`, `/items?number=`) |
| **Label Verification** | `label/LabelVerificationScreen.kt` | — | `labelVerification()` | `LabelVerificationViewModel` | `LabelVerificationUiState` *(data class)* | `refreshQueue`, `select`, `clearSelection`, `onCameraCode`, `onScan`, `retry` | K2.3 | FT-4.5 | `ready` | **MVP** | Yes (`/labeling/queue`, `/items/{id}/label-verification`) |
| **Initial Labeling** | `labeling/InitialLabelingScreen.kt` | — | `initialLabeling()` | `InitialLabelingViewModel` | `InitialLabelingUiState` *(data class)* | `onCameraCode`, `onScan`, `onQueryChanged`, `searchEverywhere`, `link`, `markExtra`, `undo`, `review`, `submit`, `discardRoom` | K2.4 | FT-1.5, §12.2 | `ready` | **MVP** | Yes (`/rooms/{id}/expected-items`, `/initial-labeling/rooms/{id}`) |
| **Issue (Warehouse)** | `movement/IssueScreen.kt` | — | `issue()` | `IssueViewModel` (`ISSUE`) | `IssueUiState` *(data class)* | `preloadItem`, `onCameraCode`, `onScan`, `onQueryChanged`, `pickRecipient`, `onServiceLetterChanged`, `onExceptionChanged`, `onExceptionNoteChanged`, `back`, `send`, `next` | K3.1 | FT-5.1, 5.2 | `ready` | **MVP** | Yes (`/items/{id}`, `/employees`, `/issues`) |
| **Acceptance (Recipient)** | `movement/AcceptanceScreen.kt` | — | `acceptance()` | `AcceptanceViewModel` | `AcceptanceUiState` *(data class)* | `refresh`, `select`, `close`, `startConfirm`, `onCodeChanged`, `confirm`, `confirmWithEimzo` *(later)*, `startReject`, `onReasonChanged`, `reject` | K3.1, K5.1 | FT-5.3, 5.4, 14.2 | `ready` | **MVP** *(E-IMZO: `later`)* | Yes (`/acceptances/pending`, `/otp`, `/confirm`, `/reject`) |
| **Transfer** | `movement/IssueScreen.kt` | — | `transfer()` | `IssueViewModel` (`TRANSFER`) | `IssueUiState` *(data class)* | Same as Issue + `onReasonChanged` | K3.2 | FT-6.1, 6.2 | `ready` | **MVP** | Yes (`/items/{id}`, `/employees`, `/transfers`) |
| **Fault Report** | `fault/FaultReportScreen.kt` | `16:1298` Nosozlik xabari | `faultReport()` | `FaultReportViewModel` | `FaultUiState` *(data class)* | `start(itemId)`, `onDescriptionChanged`, `onUrgencyChanged`, `onPhoto(jpeg)`, `send` | K3.3 | FT-7.1, 7.3, NFT-4.3 | `ready` | **MVP** | Yes (`/items/{id}`, `/faults`) |
| **My Property** | `property/MyPropertyScreen.kt` | `16:1184` Mening mulkim | `myProperty()` | `MyPropertyViewModel` | `MyPropertyUiState` *(data class)* | `refresh`, `onFilter`, `onQuery` | K3.4 | FT-14.1 | `ready` | **MVP** | Yes (`/me/items`, `/acceptances/pending`) |
| **Approval Inbox** | `approval/ApprovalsSection.kt`, `TasksRoute.kt` | — | `approvals()` | `ApprovalsViewModel` | `ApprovalsUiState` *(data class)* | `refresh`, `approve`, `startReject`, `cancelReject`, `onReason`, `reject` | K3.4 | FT-14.2 | `ready` | **MVP** | Yes (`/approvals`, `/approve`, `/reject`) |
| **Security Gate Check** | `gate/GateScreen.kt` | — | `gate()` | `GateViewModel` | `GateUiState` *(data class)* | `onCameraCode`, `onHardwareScan`, `onScan`, `dismiss` | K3.5 | FT-6.5 | `ready` | **MVP** | Yes (`/gate/items/{itemId}`) |
| **Sessions & Room List** | `counting/CountingScreen.kt` | `15:1114` Xona sanog'i | `counting()` | `CountingViewModel` (`SESSIONS`/`ROOMS`) | `CountingUiState` *(data class)* | `refreshSessions`, `openSession`, `openSessionById`, `downloadAgain`, `openRoom`, `onCameraCode`, `back` | K4.1, K4.2 | FT-9.1, 9.2, 9.5, NFT-1.5 | `ready` | **MVP** | Yes (`/counting/sessions`, `/package`) |
| **Room Count & Sync Status** | `counting/CountingScreen.kt` | `15:1114` Xona sanog'i | `counting()` | `CountingViewModel` (`ROOM`) | `CountingUiState` *(data class)* | `onCameraCode`, `onHardwareScan`, `onNumberQuery`, `chooseByNumber`, `edit`, `onCondition`, `onComment`, `onPhoto`, `saveEditor`, `askFinishRoom`, `finishRoom`, `syncNow`, `retryRejected`, `discardRejected` | K4.2, K4.3 | FT-9.5–9.7, 14.5, NFT-2.5 | `ready` | **MVP** | Yes (`/sync/batch`) |
| **Counting Conflicts (Chair)** | `counting/ConflictsScreen.kt` | — | `conflicts()` | `ConflictsViewModel` | `ConflictsUiState` *(data class)* | `load(sessionId)`, `choose(conflict, optionId)` | K4.3 | FT-9.7 | `ready` | **MVP** | Yes (`/conflicts`, `/resolve`) |
| **Write-Off Application** | `writeoff/WriteOffScreen.kt` | — | `writeOff()` | `WriteOffViewModel` | `WriteOffUiState` *(data class)* | `start(itemId)`, `onReason`, `onDescription`, `addPhoto`, `removePhotos`, `send` | K5.3 | FT-11.1, 11.2 | `ready` | **MVP** | Yes (`/items/{id}`, `/write-offs`) |
| **Profile & Settings** | `profile/ProfileScreen.kt` | — | `profile()` | `ProfileViewModel` | `ProfileUiState` *(data class)* | `onToggleInApp`, `onToggleTelegram`, `onToggleEmail`, `onTogglePin`, `onToggleBiometric`, `onChangePin`, `onRefreshOfflineCache` | K1.4 | NFT-4.1, FT-14.6 | `ready` | **MVP** | N/A (local `SecureStore`) |
| **Label Reprint** | `label/ReprintSheet.kt` | — | `reprint()` | `ReprintViewModel` | `ReprintUiState` *(data class)* | `start(item)`, `refreshPrinters`, `select`, `onReason`, `print` | K5.2 | FT-9.6, §9.3 | `ready` | **later** | Yes (outbox `/sync/batch`) |
| **Repair Return** | *(none yet)* | — | *(planned)* | `RepairReturnViewModel` *(planned)* | *(planned)* | Confirm item returned from repair | K5.3 | FT-7.7 | `planned` | **later** | No (`TBD - openapi.yaml`) |

---

## b. Platform Protocols to Implement on iOS

| Protocol | What it does | When `nil` / omitted | Needed for MVP? |
| --- | --- | --- | --- |
| **`Haptics`** (`: ScanFeedback`) | Plays distinct sound + haptic vibration (`UIImpactFeedbackGenerator` / `UINotificationFeedbackGenerator`) on `success()`, `warning()`, `error()` (FT-14.4). | Required argument to `doInitKoinIos` (pass a no-op stub in tests/previews). | **MVP** |
| **`Connectivity`** | Emits online/offline booleans from `NWPathMonitor` so `SyncScheduler` flushes the SQLDelight outbox immediately on reconnect (FT-14.5). | Falls back to `AssumeOnline` (outbox only uploads on manual `syncNow()` or `BGProcessingTask`). | **MVP** |
| **`SecureStore`** | Encrypted key-value store for tokens, device ID, cached user, PIN hash, settings (NFT-3.3, 3.8). | Uses built-in `KeychainSecureStore` (`multiplatform-settings`). No Swift code needed unless custom Keychain accessibility flags are desired. | **MVP** *(built-in)* |
| **`Scanner`** | Unified `scans: Flow<RawScan>`, `status: StateFlow<ScannerStatus>`, `start()`, `stop()` (FT-14.3). | Not required in Koin: active SwiftUI screen forwards AVFoundation QR strings via `vm.onCameraCode(text:)`, Bluetooth HID via `vm.onScan(scan:)`, and permission state via `scannerVm.onCameraStatusChanged(status:)`. | **MVP** *(direct forwarding recommended)* |
| **`Signer`** | Opens E-IMZO Mobile via URL scheme (`isAvailable()`, `open(deepLink:)`). | Uses `NoSigner`; `AcceptanceViewModel.eimzoAvailable` is `false` and E-IMZO UI is hidden. | **later** |
| **`LabelPrinter`** | Lists paired printers (`printers()`) and sends raw ZPL bytes (`print(address:data:)`). | Uses `NoPrinter`; printer list is empty. | **later** |

---

## c. App-Level Work (Non-Screen)

1. **`Info.plist` keys (MVP):**
   - `NSCameraUsageDescription` — required for AVFoundation QR scanning.
   - `NSFaceIDUsageDescription` — required for optional Face ID / biometric quick unlock (FT-14.6).
   - `NSAllowsLocalNetworking = YES` (under `NSAppTransportSecurity`) — for dev HTTP traffic to local Prism mock on `:4010` (remove for production TLS 1.2+, NFT-3.3).
   - Data Protection entitlement (`NSFileProtectionComplete`) so native `inventar.db` is encrypted while the iPhone is locked (MVP alternative to SQLCipher).
2. **Camera permission & denied-camera path (MVP):**
   - Check `AVCaptureDevice.authorizationStatus(for: .video)`.
   - Report status to `ScannerViewModel.onCameraStatusChanged(status:)` with `.ready`, `.permissionDenied`, or `.unavailable` (turns torch off automatically and drives SwiftUI's "Open Settings" + fallback to Manual/HID UI).
3. **Navigation shell & role-based tabs (MVP):**
   - Call `MainTabsKt.tabsFor(roles: user.roles)` after `RootViewModel` emits `SessionState.LoggedIn(user)` so iOS shows the exact same role-filtered tabs as Android (max 5 tabs, NFT-4.3).
4. **Language switch (`uz` Latin / `ru` / `en`, NFT-4.1 — MVP):**
   - Use `error.message(language:)` from `shared` for all `AppError` strings, and `Formatters.shared.date(...)` (`DD.MM.YYYY`) + `Formatters.shared.money(...)` (`12 000 000 so'm`, NFT-4.5).
   - Maintain SwiftUI `Localizable.xcstrings` in `uz`, `ru`, `en` mirroring `androidApp/src/main/res/values*/strings.xml`; switch app locale from `ProfileScreen`.
5. **Session timeout & PIN / biometric unlock (NFT-3.6, FT-14.6 — MVP):**
   - **Already in `shared`:** `InactivityTimer` (tracks timeout from `user.sessionTimeoutMinutes`), `RootViewModel.onAppForegrounded()` / `onUserInteraction()` / `logout()`, and `ProfileViewModel` PIN/biometric preference flags stored in `SecureStore`.
   - **Must be built in iOS:** Call `rootVm.onUserInteraction()` on window touches and `rootVm.onAppForegrounded()` on `scenePhase == .active`; present the PIN pad / `LAContext` (`LAPolicy.deviceOwnerAuthenticationWithBiometrics`) lock overlay when enabled in `ProfileUiState`.
6. **Forwarding scans & camera codes (MVP):**
   - Camera: `AVCaptureMetadataOutput` (`.qr`) → `vm.onCameraCode(text:)`.
   - Bluetooth HID scanner: hidden focused `UITextField` / `UIKeyCommand` buffer → on Return, call `vm.onScan(scan: RawScan(text: buf, source: .hid))`.
   - **Rule:** Only the **currently visible** screen forwards scans (prevents double-handling).
7. **Connectivity monitoring & background upload (MVP):**
   - Wrap `NWPathMonitor` in `IosConnectivity: Connectivity` and pass to `doInitKoinIos`.
   - Optional MVP+: register `BGProcessingTask` calling `KoinIosKt.syncOutboxNow { ok in task.setTaskCompleted(success: ok.boolValue) }`.
8. **App-switcher privacy blur (MVP):**
   - Overlay a blur/splash view when `scenePhase != .active` so sensitive asset values / inventory lists are hidden in the iOS app switcher.

---

## d. Suggested Build Order

| Step | What to build | Why first | Done when |
| --- | --- | --- | --- |
| **1. Bootstrap + Auth** | `InventarApp` (`doInitKoinIos`), `RootView`, `LoginView`, `MainShell` (`tabsFor`) | Proves SPM, SKIE, Keychain, Prism mock, and role tabs end-to-end | Can log in with `demo` / `password123` against Prism mock and land on role tabs |
| **2. Scan → Item Card** | `ScanView` (AVFoundation + HID + Manual + `onCameraStatusChanged`), `ItemCardView`, `PublicQrView` | Core field loop used by almost every other screen | Scanning a QR on a real iPhone opens `ItemCardView` in < 2 s (NFT-1.1) with haptic feedback |
| **3. My Property + Fault Report** | `MyPropertyView`, `FaultReportView` (with `PhotosPicker` / camera JPEG), `ProfileView` | Highest-frequency MJSh flows (≤ 3 taps, NFT-4.3) | MJSh filters property list and submits a fault report with photo |
| **4. Movements & Tasks** | `AcceptanceView` (OTP), `ApprovalsView`, `IssueView`, `TransferView`, `GateView` | Completes M3 warehouse, recipient, approver, and security flows | Can issue/transfer an item, confirm/reject with OTP, and see green/red gate verdict |
| **5. Labeling** | `LabelVerificationView`, `InitialLabelingView` | Warehouse & initial campus rollout (FT-4.5, FT-1.5) | Can verify a queued label and restore an unsent room draft after force-quit |
| **6. Offline Counting & Sync** | `CountingView` (`SESSIONS` → `ROOMS` → `ROOM`), `ConflictsView`, `NWPathMonitor` | Riskiest field workflow (M4, FT-9.5–9.7, NFT-1.5, 2.5) | Passes the offline airplane-mode + reboot test below |
| **7. Write-Off** | `WriteOffView` (reason + up to 3 photos) | Final MVP screen (M5, FT-11.2) | Responsible person submits write-off application |

---

## e. Testing Checklist

### Simulator (Intel Mac `iosX64` or Apple Silicon `iosSimulatorArm64`)
- [ ] Login (`demo` / `password123`) against `http://127.0.0.1:4010/` and session persistence across app restart.
- [ ] Role-based tabs (`MainTabsKt.tabsFor(roles:)`), uz/ru/en language switching, `DD.MM.YYYY` & `so'm` formatting.
- [ ] Manual inventory number entry in `ScanView` → `ItemCardView` (`Choose` & `Loaded` states).
- [ ] Denied-camera UI path (`onCameraStatusChanged(.permissionDenied)`).
- [ ] All M3–M5 screens against Prism mock (`MyProperty`, `Approvals`, `Acceptance`, `Issue`, `Transfer`, `FaultReport`, `Gate`, `WriteOff`).

### Real iPhone Required (`iosArm64`, Wi-Fi to `http://<mac-lan-ip>:4010/`)
- [ ] AVFoundation live QR scanning (including damaged Q-level QR and low-light torch toggle, FT-14.3).
- [ ] Distinct audio + haptic feedback for accepted / duplicate / foreign QR (FT-14.4).
- [ ] Bluetooth HID scanner pairing & rapid continuous scanning without stealing keyboard focus.
- [ ] Face ID / Touch ID quick unlock (`LAContext`, FT-14.6).
- [ ] **Offline counting & reboot test (Plan K4.3, NFT-1.5, NFT-2.5):**
  1. Download a counting session package while online.
  2. Turn on **Airplane Mode**.
  3. Scan a room QR, scan multiple items (expected + wrong-room + unknown), edit condition/comment/photo, finish room; verify `"N waiting to send"` badge increments.
  4. **Force-quit** the app, then **reboot** the iPhone while still in Airplane Mode.
  5. Reopen app → verify counted items and pending outbox badge are intact.
  6. Turn off Airplane Mode → verify `NWPathMonitor` (`IosConnectivity`) triggers automatic outbox upload and pending badge drops to `0`.

---

## f. Known Gaps & Open Questions

- **MVP:**
  - Room QR URL format is assumed `https://[domain]/r/{id}` in `QrParser` (confirm with backend before printing plaques).
  - `FaultReport` and `WriteOff` currently submit online with idempotent client UUID retry (not queued in SQLDelight outbox).
- **Later (post-MVP):**
  - `RepairReturnViewModel` (FT-7.7) — `TBD - openapi.yaml`.
  - APNs/FCM push setup (requires paid Apple Developer account; shared `onPushToken` / `onPushOpened` / `PushRouter` are already ready).
  - E-IMZO Mobile iOS signing (`Signer`) and portable Bluetooth/MFi thermal printer (`LabelPrinter`).
  - SQLCipher encryption on iOS (`IosDatabase.kt` currently uses native SQLite + iOS Data Protection).
