# iOS integration guide (K2.5)

This is for the iOS developer: how to use the shared Kotlin module from SwiftUI. All business
logic lives in Kotlin. The iOS app draws screens, talks to hardware, and forwards events.

## 1. Get the framework

- CI builds `Shared.xcframework` on every PR and on `main`. It's in the run's artifacts (`Shared.xcframework`).
- Or build it locally on a Mac: `./gradlew :shared:assembleSharedXCFramework`; the output is in `shared/build/XCFrameworks/release/`.
- Add it to the Xcode project (Embed: *Do Not Embed*, because it is a static framework).
- **SKIE** (Touchlab) is applied, so the framework already contains Swift-friendly APIs:
  - a `StateFlow` becomes an `AsyncSequence`;
  - sealed classes become Swift enums through `onEnum(of:)`;
  - `suspend` functions become `async`.

## 2. Start the shared code once

```swift
import Shared

@main
struct InventarApp: App {
    init() {
        InitKoinIosKt.doInitKoinIos(
            baseUrl: "http://192.168.1.10:4010/",          // Prism mock on the laptop (dev)
            appVersion: Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0",
            qrDomains: ["inventar.ttpu.uz"],
            scanFeedback: IosScanFeedback()
        )
    }
    var body: some Scene { WindowGroup { RootView() } }
}
```

`ScanFeedback` is a Kotlin interface, so it arrives in Swift as a protocol (FT-14.4):

```swift
import AudioToolbox
import UIKit

final class IosScanFeedback: ScanFeedback {
    func success() { AudioServicesPlaySystemSound(1057); UIImpactFeedbackGenerator(style: .light).impactOccurred() }
    func warning() { AudioServicesPlaySystemSound(1053); UINotificationFeedbackGenerator().notificationOccurred(.warning) }
    func error()   { AudioServicesPlaySystemSound(1073); UINotificationFeedbackGenerator().notificationOccurred(.error) }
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
| Scan | `scope.scanner()` | `ScannerUiState` | `onCameraCode`, `onScan`, `setMode`, `toggleTorch`, `onManualInputChanged`, `submitManual` |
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

## 7. Not verified yet

- No `iosApp/` exists yet. The snippets above follow SKIE's documented API but haven't been compiled in Xcode.
- The CI `ios` job proves the Kotlin side compiles and links (with SKIE) and that the shared tests pass on the iOS simulator.
