# iOS Open Questions & Architecture Decisions

Scope: **TASK 5** (K1.1 iOS handoff).

---

## a) Releasing a JetBrains Lifecycle `ViewModel` on iOS

### Recommendation
Use **`IosScreenScope`** (already implemented in `shared/src/iosMain/kotlin/uz/ttpu/inventar/di/KoinIos.kt`), which implements `androidx.lifecycle.ViewModelStoreOwner` with its own `ViewModelStore`, and call `scope.clear()` when the SwiftUI screen is deallocated.

### Why this approach
- JetBrains `lifecycle-viewmodel` cancels every ViewModel's `viewModelScope` and invokes `onCleared()` when `ViewModelStore.clear()` is called.
- Without calling `clear()`, background coroutines (`StateFlow` collectors, outbox watchers, in-flight Ktor calls) leak for the lifetime of the app.
- Keeping one `IosScreenScope` inside a Swift `@StateObject` holder ties the Kotlin `ViewModelStore` directly to SwiftUI's view identity lifecycle:
  - SwiftUI keeps the `@StateObject` alive across body re-renders.
  - When the screen is popped or dismissed, SwiftUI releases the `@StateObject` → Swift `deinit` runs → `scope.clear()` cancels all `viewModelScope` jobs deterministically.

### Recommended SwiftUI Holder Pattern

```swift
import SwiftUI
import Shared

@MainActor
final class LoginHolder: ObservableObject {
    private let scope = IosScreenScope()
    lazy var vm: LoginViewModel = scope.login()
    @Published var state: LoginUiState?

    func observe() async {
        // SKIE exposes StateFlow<LoginUiState> as AsyncSequence;
        // .task cancels this loop automatically when the view disappears.
        for await value in vm.state {
            self.state = value
        }
    }

    deinit {
        scope.clear()
    }
}

struct LoginView: View {
    @StateObject private var holder = LoginHolder()

    var body: some View {
        // Bind to holder.state and call holder.vm.* actions
        EmptyView()
            .task { await holder.observe() }
    }
}
```

- **Important:** Do **not** call `scope.clear()` inside `.onDisappear` if the screen can be temporarily covered by a sheet or tab switch (that would destroy the ViewModel while the view is still on the navigation stack). Rely on `@StateObject` `deinit`, or call `scope.clear()` explicitly only when tearing down a modal/flow.

---

## b) iOS Target Support Matrix (`iosArm64`, `iosSimulatorArm64`, `iosX64`)

The iOS developer uses an **Intel Mac**, so `iosX64` is enabled in `shared/build.gradle.kts` alongside `iosArm64` and `iosSimulatorArm64`.

| Dependency (version in `libs.versions.toml`) | `iosArm64` (Device) | `iosSimulatorArm64` (Apple Silicon Sim) | `iosX64` (Intel Mac Sim) | Notes |
| --- | :---: | :---: | :---: | --- |
| **Ktor Darwin** (`io.ktor:ktor-client-darwin:3.6.1`) | Yes | Yes | **Yes** *(verified)* | Resolves `ktor-client-darwin-iosx64:3.6.1`. |
| **SQLDelight native driver** (`app.cash.sqldelight:native-driver:2.1.0`) | Yes | Yes | **Yes** *(verified)* | Resolves `native-driver-iosx64:2.1.0` (and `sqliter-driver-iosx64:1.3.3`). |
| **SQLCipher on iOS** *(not yet linked in `shared/iosMain`)* | Yes *(via CocoaPods / SPM / XCFramework)* | Yes *(via CocoaPods / SPM / XCFramework)* | Yes *(x86_64 simulator slice)* | SQLDelight's `native-driver` does **not** bundle SQLCipher. Currently `IosDatabase.kt` uses native SQLite + iOS Data Protection (`NSFileProtectionComplete`). For K6.1 SQLCipher encryption on iOS, link `SQLCipher` (CocoaPods or SPM XCFramework containing `arm64`, `arm64-simulator`, `x86_64-simulator`) and pass an encryption key via `DatabaseConfiguration(encryptionConfig = ...)`. |
| **JetBrains `lifecycle-viewmodel`** (`org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.11.0`) | Yes | Yes | **Yes (via `iosX64` substitution to `androidx.lifecycle:lifecycle-viewmodel:2.9.4`)** | Upstream `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.11.0` (and transitive `2.9.6` from `koin-core-viewmodel:4.2.2`) lacks an `iosx64` variant. `shared/build.gradle.kts` substitutes it with `androidx.lifecycle:lifecycle-viewmodel:2.9.4` on `iosX64` configurations only (`contains("iosX64")`), verified with `:shared:dependencies --configuration iosX64CompileKlibraries` (zero `FAILED` entries) without affecting Android, `iosArm64`, or `iosSimulatorArm64`. |
| **`multiplatform-settings`** (`com.russhwolf:multiplatform-settings:1.3.0`) | Yes | Yes | **Yes** *(verified)* | Resolves `multiplatform-settings-iosx64:1.3.0`; backs `KeychainSecureStore`. |
| **SKIE** (`co.touchlab.skie:0.10.15`) | Yes | Yes | Yes | Runs as a Kotlin/Native compiler plugin during framework linking for all declared Apple targets. |
| **Koin** (`io.insert-koin:koin-core:4.2.2`, `koin-core-viewmodel:4.2.2`) | Yes | Yes | **Yes** *(verified with substitution)* | Both `koin-core-iosx64:4.2.2` and `koin-core-viewmodel-iosx64:4.2.2` resolve cleanly once transitive `lifecycle-viewmodel:2.9.6` is substituted on `iosX64`. |
| **Napier** (`io.github.aakira:napier:2.7.1`) | Yes | Yes | **Yes** *(verified)* | Resolves `napier-iosx64:2.7.1`. |

> **Kotlin/Native Tier note:** JetBrains classifies `iosX64` as Tier 3 in Kotlin 2.4+. All libraries above currently publish `iosX64` artifacts, and the macOS CI job (`./gradlew :shared:assembleSharedXCFramework`) compiles and links all three targets. If any future library upgrade drops `iosX64`, the CI job will fail loudly rather than dropping `iosX64` silently.

---

## c) Push Notifications (FCM over APNs) & Generic Platform Interfaces *(later / post-MVP)*

### Push on iOS: Confirmed (*later — out of scope for MVP without a paid Apple Developer account*)
**Confirmed:** When push is enabled post-MVP, iOS uses **FCM over APNs** (matching `2_KMP_Developer_Plan (2).md` and `docs/ios-integration.md`), and shared Kotlin code only needs:
1. **Token registration:** Already implemented via `PushTokenSync` and exposed to Swift as `KoinIosKt.onPushToken(token: String)`.
   - *Clarification:* Beyond a plain `registerPushToken(token)` use case, `PushTokenSync` also **caches tokens that arrive before login** in `SecureStore`, deduplicates unchanged tokens (`push.sentToken`), and automatically retries on next login. iOS simply forwards every FCM registration token to `onPushToken(token:)`.
2. **Payload parsing & routing:** Already implemented via `PushRouter.parse(data: Map<String, String>)` + `PushInbox` and exposed to Swift as `KoinIosKt.onPushOpened(data: [String: String])`.
   - `ShellViewModel` (`scope.shell()`) exposes `ShellUiState.destination: PushDestination?` (`Tasks`, `MyProperty`, `Item(itemId)`, `CountingSession(sessionId)`), so iOS and Android route every FT-13.x notification identically. Call `shellVm.consumed()` after navigating.
- **iOS-only work (not in KMP):** APNs entitlement, `UNUserNotificationCenter` permission prompt, `FirebaseMessaging` SDK setup, mapping APNs device token to FCM token, and converting `userInfo` to `[String: String]`.

### E-IMZO on iOS & Portable Printer Model
- **Confirmed:** Neither E-IMZO's iOS app integration mechanism (URL scheme / Universal Link / SDK) nor the purchased portable Bluetooth printer model (Zebra ZQ MFi vs. generic BLE ESC/POS/ZPL/CPCL) is a KMP decision.
- Both `Signer` (`isAvailable()`, `open(deepLink)`) and `LabelPrinter` (`printers()`, `suspend fun print(address, data)`) remain strictly generic in `commonMain/platform` with safe defaults (`NoSigner`, `NoPrinter`) until the iOS developer wires the concrete Swift implementations into `initKoinIos(...)`.
