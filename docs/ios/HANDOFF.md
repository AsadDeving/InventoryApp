# iOS Developer Handoff — Raqamli Inventar (`Shared` XCFramework)

**Target environment:** SwiftUI · iOS 15+ (TZ §9.2) · Xcode 16 · Intel Mac (`iosX64`) + Apple Silicon (`iosSimulatorArm64`) + real iPhone (`iosArm64`).
**Current release tag:** `ios-v0.1.0` *(see `CHANGELOG-ios.md`)*

> **MVP Scope:** This handoff is for the **MVP** (no paid Apple Developer account, no App Store / TestFlight / Apple Business Manager). **Out of scope for MVP (marked `later`):** APNs/FCM push notifications, Universal Links, E-IMZO signing, portable Bluetooth label printer, SQLCipher on iOS. Keep the generic interfaces and pass `nil` for those in `doInitKoinIos`.

---

## 1. Add the `Shared` Package in Xcode

### Option A — Remote Release by URL (recommended)
1. In Xcode: **File → Add Package Dependencies…**
2. Paste repository URL: `https://github.com/AsadDeving/InventoryApp`
3. Dependency Rule: **Exact Version** → `ios-v0.1.0`
4. Add product **`Shared`** to your app target.

### Option B — Local macOS Build
```bash
./gradlew :shared:assembleSharedXCFramework
```
In root `Package.swift`, switch `.binaryTarget` to `path: "shared/build/XCFrameworks/release/Shared.xcframework"` and add the repo folder via **Add Local…** in Xcode.

---

## 2. Canonical Koin Startup Snippet (Call Once at App Launch)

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

Hold one `IosScreenScope()` per SwiftUI screen inside a `@StateObject` and call `scope.clear()` in `deinit` (see [open-questions.md](open-questions.md)).

---

## 3. Swift Protocols to Implement

| Protocol | Methods / Properties | When `nil` / omitted | Phase |
| --- | --- | --- | --- |
| `Haptics` (`: ScanFeedback`) | `success()`, `warning()`, `error()` | Required (pass a no-op stub in previews/tests) | **MVP** |
| `Connectivity` | `online: Flow<Boolean>` (`NWPathMonitor`) | Defaults to `AssumeOnline` (manual/background sync only) | **MVP** |
| `SecureStore` | `get`, `put`, `remove`, `clear` | Defaults to built-in `KeychainSecureStore` | **MVP** *(built-in)* |
| `Scanner` | `scans: Flow<RawScan>`, `status: StateFlow<ScannerStatus>`, `start()`, `stop()` | Screens forward `onCameraCode(text:)`, `onScan(scan:)`, and `onCameraStatusChanged(status:)` directly | **MVP** *(direct forwarding recommended)* |
| `Signer` | `isAvailable() -> Bool`, `open(deepLink:) -> Bool` | Defaults to `NoSigner` (hides E-IMZO option) | **later** |
| `LabelPrinter` | `printers() -> [PrinterInfo]`, `print(address:data:)` | Defaults to `NoPrinter` | **later** |

Details and SKIE Swift shapes: [platform-interfaces.md](platform-interfaces.md).

---

## 4. Mock API (Local Prism Server)

```bash
docker compose -f tools/mock-api/docker-compose.yml up -d
# Alternative without Docker:
npx --yes @stoplight/prism-cli@5 mock -h 0.0.0.0 -p 4010 api/openapi.yaml
```

- **iOS Simulator base URL:** `http://127.0.0.1:4010/`
- **Real iPhone on same Wi-Fi:** `http://<your-mac-lan-ip>:4010/` (find IP with `ipconfig getifaddr en0`; add `NSAllowsLocalNetworking = YES` in `Info.plist` for HTTP dev traffic).
- **Test credentials:** Prism validates JSON schema (`LoginRequest`: non-empty `username` + `password`), so **`username: "demo"`, `password: "password123"`** returns `200 OK` (`status: "OK"`, `accessToken: "mock-access"`), and `GET /api/v1/me` returns a mock user with valid roles.
- **Endpoint coverage:** All 36 endpoints in `api/openapi.yaml` are served by Prism; only **RepairReturn (`FT-7.7`)** has no dedicated endpoint yet (`TBD - openapi.yaml`).

---

## 5. Toolchain Versions

| Component | Version |
| --- | --- |
| Kotlin | `2.4.20` |
| SKIE (Touchlab) | `0.10.15` |
| Gradle | `9.5.1` |
| AGP | `9.1.1` |
| JDK | `21` (Zulu 21 on CI; JVM bytecode 11) |
| Xcode on CI (`macos-15`) | Xcode `16.4` (iOS 15+ deployment target) |

---

## 6. Known Gaps & Next Docs

- **Full screen & remaining-work checklist:** [IOS_REMAINING_WORK.md](IOS_REMAINING_WORK.md)
- **Screen ViewModel contracts & TZ §6.3 states:** [screen-contracts.md](screen-contracts.md)
- **Platform protocol contracts:** [platform-interfaces.md](platform-interfaces.md)
- **Build & CI details:** [BUILD.md](BUILD.md)
- **Lifecycle, `iosX64`, push & open questions:** [open-questions.md](open-questions.md)
- **Known gaps:** `RepairReturnViewModel` (FT-7.7) is `planned`; iOS SQLCipher is `later` (MVP uses native SQLite + `NSFileProtectionComplete`); APNs push, E-IMZO, and Bluetooth label printing are `later`.

---

## 7. Release Cadence & Breaking-Change Rule

- **Weekly release:** Cut a new `ios-vX.Y.Z` tag **every Friday** via GitHub Actions (`workflow_dispatch` on `mobile.yml`), and document every ViewModel / `UiState` change in [CHANGELOG-ios.md](../../CHANGELOG-ios.md).
- **Breaking changes:** Any breaking change to a published ViewModel signature, `UiState` type, or platform protocol **requires the iOS developer's explicit OK before merge** (per `2_KMP_Developer_Plan (2).md`).
