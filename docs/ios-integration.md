# iOS integration guide (K2.5, updated for M3–M4 in K4.5)

> **Start here for MVP:** See [docs/ios/HANDOFF.md](ios/HANDOFF.md) (one-page quickstart) and [docs/ios/IOS_REMAINING_WORK.md](ios/IOS_REMAINING_WORK.md) (full SwiftUI screen & protocol checklist).

This is for the iOS developer: how to use the shared Kotlin module from SwiftUI. All business
logic lives in Kotlin. The iOS app draws screens, talks to hardware, and forwards events.

## 1. Get the framework

- **Recommended (SPM):** Add `https://github.com/AsadDeving/InventoryApp` in Xcode with Exact Version `ios-v0.1.0` (see [docs/ios/BUILD.md](ios/BUILD.md)).
- CI builds `Shared.xcframework.zip` on every PR and on `main` (`macos-15`, Xcode `16.4`).
- Or build it locally on a Mac: `./gradlew :shared:assembleSharedXCFramework`; the output is in `shared/build/XCFrameworks/release/`.
- **SKIE** (`0.10.15`, Touchlab) is applied, so the framework already contains Swift-friendly APIs:
  - a `StateFlow` becomes an `AsyncSequence`;
  - sealed classes become Swift enums through `onEnum(of:)`;
  - `suspend` functions become `async`.

## 2. Start the shared code once

```swift
import Shared
import SwiftUI

@main
struct InventarApp: App {
    init() {
        KoinIosKt.doInitKoinIos(
            baseUrl: "http://127.0.0.1:4010/",   // Simulator; on real iPhone use http://<mac-lan-ip>:4010/
            appVersion: Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.1.0",
            qrDomains: ["inventar.ttpu.uz"],
            scanFeedback: IosHaptics(),          // implements Haptics (: ScanFeedback) — MVP
            connectivity: IosConnectivity(),     // wraps NWPathMonitor — MVP
            secureStore: nil,                    // nil -> built-in KeychainSecureStore (MVP)
            signer: nil,                         // nil -> NoSigner (E-IMZO is later)
            labelPrinter: nil,                   // nil -> NoPrinter (Bluetooth printer is later)
            scanner: nil                         // nil -> screens forward scans & cameraStatus directly (MVP)
        )
    }

    var body: some Scene {
        WindowGroup { RootView() }
    }
}
```

`Haptics` (extending `ScanFeedback`) is a Kotlin interface, so it arrives in Swift as a protocol (FT-14.4):

```swift
import AudioToolbox
import UIKit
import Shared

final class IosHaptics: Haptics {
    func success() { DispatchQueue.main.async { AudioServicesPlaySystemSound(1057); UIImpactFeedbackGenerator(style: .light).impactOccurred() } }
    func warning() { DispatchQueue.main.async { AudioServicesPlaySystemSound(1053); UINotificationFeedbackGenerator().notificationOccurred(.warning) } }
    func error()   { DispatchQueue.main.async { AudioServicesPlaySystemSound(1073); UINotificationFeedbackGenerator().notificationOccurred(.error) } }
}
```

## 3. One `IosScreenScope` per screen

`IosScreenScope` owns the screen's ViewModels. Call `clear()` when the screen disappears, so running requests are cancelled.

```swift
@MainActor
final class LoginHolder: ObservableObject {
    private let scope = IosScreenScope()
    lazy var vm: LoginViewModel = scope.login()
    @Published var state: LoginUiState? = nil

    func observe() async {
        for await s in vm.state { state = s }      // SKIE: StateFlow → AsyncSequence
    }
    deinit { scope.clear() }
}

struct LoginView: View {
    @StateObject private var holder = LoginHolder()
    var body: some View {
        VStack {
            TextField("Login", text: Binding(get: { holder.state?.username ?? "" }, set: holder.vm.onUsernameChanged))
            SecureField("Parol", text: Binding(get: { holder.state?.password ?? "" }, set: holder.vm.onPasswordChanged))
            Button("Kirish") { holder.vm.submit() }.disabled(!(holder.state?.canSubmit ?? false))
        }
        .task { await holder.observe() }
    }
}
```

The same pattern works for every screen:

| Screen | Scope function | State | Main actions |
|---|---|---|---|
| App root | `scope.root()` | `SessionState` (Checking / LoggedOut / LoggedIn) | `onAppForegrounded()`, `onUserInteraction()`, `logout()` |
| Login | `scope.login()` | `LoginUiState` | `onUsernameChanged`, `onPasswordChanged`, `onCodeChanged`, `submit`, `backToCredentials` |
| Home | `scope.home()` | `HomeUiState` | — |
| Scan | `scope.scanner()` | `ScannerUiState` | `onCameraCode`, `onCameraStatusChanged`, `onScan`, `setMode`, `toggleTorch`, `onManualInputChanged`, `submitManual` |
| Item card | `scope.itemCard()` | `ItemCardUiState` | `open(target)`, `choose`, `retry`, `close` |
| Label verification | `scope.labelVerification()` | `LabelVerificationUiState` | `select`, `onCameraCode`, `onScan`, `retry` |
| Initial labeling | `scope.initialLabeling()` | `InitialLabelingUiState` | `onCameraCode`, `onScan`, `onQueryChanged`, `link`, `markExtra`, `review`, `submit` |

The tabs depend on the user's roles. Call `MainTabsKt.tabsFor(roles:)` with the roles of `SessionState.LoggedIn.user` so iOS shows the same tabs as Android (D11).

## 4. Sealed states in Swift

```swift
switch onEnum(of: sessionState) {
case .checking:            ProgressView()
case .loggedOut(let s):    LoginView(reason: s.reason)
case .loggedIn(let s):     MainView(user: s.user)
}
```

Error text is already translated in shared code. Use it as is, so both apps show the same wording:

```swift
let text = error.message(language: .uz)      // AppError → uz / ru / en string (NFT-4.1)
```

## 5. Scanning

- **Camera:** use AVFoundation `AVCaptureMetadataOutput` with `.qr`, and pass each string to `vm.onCameraCode(text:)`. Repeated frames are already ignored in shared code.
- **Bluetooth HID scanner:** keep a hidden `UITextField` first responder; on Return call `vm.onScan(scan: RawScan(text: buffer, source: .hid))`.
- **Manual entry:** `vm.onManualInputChanged(...)` + `vm.submitManual()`.
- Only the **visible** screen should forward scans (same rule as Android, D32).

## 6. Rules for the iOS side

- Don't reimplement logic that exists in Kotlin (QR validation, duplicate checks, date and money formatting). Use `Formatters.shared.date(...)` and `Formatters.shared.money(...)`.
- Secure storage is already the Keychain (`KeychainSecureStore`). Don't store tokens anywhere else.
- When a shared API change breaks Swift, the KMP developer needs your OK before merging (plan rule). Report problems on the PR.

## 7. M3–M4 screens (K4.5)

All of these are ready in the framework; the Android screen of the same name shows the layout.

| Screen | `IosScreenScope` | State | Main actions | TZ |
|---|---|---|---|---|
| Issue / transfer | `issue()` / `transfer()` | `IssueUiState` | `onScan`, `onQueryChanged`, `send` | FT-5.1–5.2, 6.1 |
| Vazifalar: acceptances | `acceptance()` | `AcceptanceUiState` | `select`, `startConfirm`, `confirm`, `reject` | FT-5.3–5.4 |
| Vazifalar: approvals | `approvals()` | `ApprovalsUiState` | `approve` (one tap), `startReject`, `reject` | FT-14.2 |
| Mening mulkim | `myProperty()` | `MyPropertyUiState` | `onFilter`, `onQuery`, `refresh` | FT-14.1 |
| Fault report | `faultReport()` | `FaultUiState` | `start(itemId)`, `onPhoto(jpeg)`, `send` | FT-7.1, 7.3 |
| Security gate | `gate()` | `GateUiState` (`GateVerdict.Allowed/Denied`) | `onScan(text)`, `onCameraCode`, `dismiss` | FT-6.5 |
| Counting | `counting()` | `CountingUiState` (`step` = SESSIONS / ROOMS / ROOM) | `openSession`, `openRoom`, `onCameraCode`, `onNumberQuery`, `edit`, `saveEditor`, `finishRoom`, `syncNow`, `openSessionById` | FT-9.5–9.7, 14.5 |
| Chair conflicts | `conflicts()` | `ConflictsUiState` | `load(sessionId)`, `choose(conflict, optionId)` | FT-9.7 |
| Shell (push routing) | `shell()` | `ShellUiState.destination` | `tabFor(dest, tabs)`, `consumed()` | FT-13.x |

### Offline database and upload

- The DB file is created by the framework (`inventar.db`, native SQLite). Turn on Data Protection (`NSFileProtectionComplete`) for the app.
- Pass a real network watcher so uploads start when the phone is back online:

```swift
import Network

final class IosConnectivity: Connectivity {
    private let subject = SkieSwiftMutableStateFlow<KotlinBoolean>(true)  // or any Flow bridge you prefer
    private let monitor = NWPathMonitor()
    var online: any Kotlinx_coroutines_coreFlow { subject }
    init() {
        monitor.pathUpdateHandler = { [weak self] p in self?.subject.value = KotlinBoolean(value: p.status == .satisfied) }
        monitor.start(queue: .global())
    }
}
// Passed via KoinIosKt.doInitKoinIos(..., connectivity: IosConnectivity(), ...)
```

- Background upload: register a `BGProcessingTask` (requires network) and call `KoinIosKt.syncOutboxNow { ok in task.setTaskCompleted(success: ok.boolValue) }`.

### Push (K3.6 — *later / post-MVP*)

- After APNs/FCM gives a token: `KoinIosKt.onPushToken(token:)`.
- On a notification tap: `KoinIosKt.onPushOpened(data:)` with `userInfo` converted to `[String: String]`. The shell ViewModel's `destination` then says where to go (`Tasks`, `MyProperty`, `Item(itemId)`, `CountingSession(sessionId)`); call `consumed()` after navigating.
- Payload fields: `type` (FT-13.x event name), optional `itemId`, `sessionId`, `title`, `body`.

## 8. M5, Profile & Public QR screens

| Screen | `IosScreenScope` | State | Main actions | TZ |
|---|---|---|---|---|
| Label reprint | `reprint()` | `ReprintUiState` | `start(item)`, `onReason`, `selectPrinter`, `print` | K5.2, FT-9.6 |
| Write-off application | `writeOff()` | `WriteOffUiState` | `start(itemId)`, `onReason`, `onDescription`, `addPhoto`, `send` | K5.3, FT-11.2 |
| Profile settings | `profile()` | `ProfileUiState` | `onToggleInApp`, `onToggleTelegram`, `onToggleEmail`, `onTogglePin`, `onToggleBiometric`, `onChangePin`, `onRefreshOfflineCache` | NFT-4.1, FT-14.6 |
| Public QR view | `publicQr()` | `PublicQrUiState` | `onCameraCode`, `onQueryChanged`, `submitQuery`, `clear` | FT-4.2, FT-8.7 |

- **E-IMZO signing (K5.1):** Implement `Signer` in Swift (`UIApplication.shared.open(url)`) to enable `AcceptanceViewModel.confirmWithEimzo()`; without an override, `NoSigner` hides the E-IMZO option.
- **Bluetooth label printer (K5.2):** Implement `LabelPrinter` in Swift (CoreBluetooth / ExternalAccessory) to send ZPL from `LabelTemplate`; without an override, `NoPrinter` reports no printers found.

## 9. Not verified yet

- The Swift snippets in §7 (Connectivity bridge, background task) are written from Windows and not compiled; the Kotlin side is verified by the macOS CI job.

- No `iosApp/` exists yet. The snippets above follow SKIE's documented API but haven't been compiled in Xcode.
- The CI `ios` job proves the Kotlin side compiles and links (with SKIE) and that the shared tests pass on the iOS simulator.
