# Building and Consuming the iOS `Shared.xcframework`

Scope: **K1.1** (iOS framework build, packaging, CI release, and Swift Package Manager consumption).

> **Windows / Linux note:** An Apple `XCFramework` can only be linked on **macOS** (Xcode toolchain required). On Windows, `./gradlew build` skips iOS linking; the macOS CI runner builds and publishes `Shared.xcframework.zip` automatically.

---

## Toolchain Versions

Exact versions pinned in `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, and `.github/workflows/mobile.yml`:

| Tool / Plugin | Version | Where configured |
| --- | --- | --- |
| **Kotlin** | `2.4.20` | `gradle/libs.versions.toml` (`kotlin`) |
| **SKIE** (Touchlab) | `0.10.15` *(first release supporting Kotlin `2.4.20`)* | `gradle/libs.versions.toml` (`skie`) |
| **Gradle** | `9.5.1` | `gradle/wrapper/gradle-wrapper.properties` |
| **AGP** | `9.1.1` | `gradle/libs.versions.toml` (`agp`) |
| **JDK** | `21` (Zulu 21 in CI; JVM bytecode target `11`) | `.github/workflows/mobile.yml` |
| **Xcode / macOS** | **Xcode 16.4** on `macos-15` runner (iOS deployment target **iOS 15+**, TZ §9.2) | `.github/workflows/mobile.yml`, `Package.swift` |

### Framework configuration (`shared/build.gradle.kts`)
- **Framework name:** `Shared` (`isStatic = true`)
- **Targets included:** `iosArm64` (physical devices), `iosSimulatorArm64` (Apple Silicon simulator), and `iosX64` (Intel Mac simulator)
  - **`iosX64` `lifecycle-viewmodel` resolution:** `shared/build.gradle.kts` substitutes `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel` → `androidx.lifecycle:lifecycle-viewmodel:2.9.4` on `iosX64` configurations only, leaving Android, `iosArm64`, and `iosSimulatorArm64` untouched.
- **Swift interop:** SKIE `0.10.15` (`StateFlow` → `AsyncSequence`, sealed classes → Swift enums via `onEnum(of:)`, `suspend` → `async`)

---

## Building Locally (macOS only)

Prerequisites: macOS with Xcode Command Line Tools (`xcode-select --install`) and JDK 21 (`JAVA_HOME` set).

```bash
# 1. Run shared unit tests on the iOS simulator
./gradlew :shared:iosSimulatorArm64Test

# 2. Assemble the static release XCFramework (iosArm64 + iosSimulatorArm64 + iosX64)
./gradlew :shared:assembleSharedXCFramework

# 3. Package as a zip and compute the Swift Package Manager checksum
(cd shared/build/XCFrameworks/release && zip -r -y Shared.xcframework.zip Shared.xcframework)
swift package compute-checksum shared/build/XCFrameworks/release/Shared.xcframework.zip
```

Output directory: `shared/build/XCFrameworks/release/Shared.xcframework`.

---

## CI Build & Release Delivery

Workflow: `.github/workflows/mobile.yml` (`ios` job on `macos-15`, Xcode `16.4`):
1. Runs on every **pull request**, push to `main`, tags `v*` / `ios-v*`, and `workflow_dispatch` (with `version` input, e.g. `0.1.0`).
2. Executes `./gradlew :shared:iosSimulatorArm64Test :shared:assembleSharedXCFramework`, verifies every slice with `lipo -info`, and runs the SwiftPM `iosSmoke` test target via `xcodebuild test` on an iOS Simulator.
3. Zips `Shared.xcframework` into `Shared.xcframework.zip` and runs `swift package compute-checksum`.
4. Uploads `Shared.xcframework.zip` and `Shared.xcframework.zip.sha256` as workflow artifacts (checksum + `lipo -info` output are printed in the GitHub Actions Step Summary).
5. On **`workflow_dispatch`** (with `version`), rewrites root `Package.swift` with the release URL and checksum, commits it, tags `ios-v<version>` on that commit, publishes the GitHub Release, and downloads the released zip to re-verify its checksum against `Package.swift`.

---

## Consuming the Package in Xcode (iOS Developer)

### Option A: Remote GitHub Release (recommended)
1. In Xcode: **File → Add Package Dependencies…**
2. Enter repository URL: `https://github.com/AsadDeving/InventoryApp`
3. Select **Exact Version** → `ios-v0.1.0` (or latest Friday tag from `CHANGELOG-ios.md`) and add product `Shared`.

### Option B: Local XCFramework (fastest iteration on macOS)
1. Build locally (`./gradlew :shared:assembleSharedXCFramework`) or unzip the CI artifact into `shared/build/XCFrameworks/release/Shared.xcframework`.
2. In `Package.swift`, switch `binaryTarget` to the commented local `path:` entry:
   ```swift
   .binaryTarget(
       name: "Shared",
       path: "shared/build/XCFrameworks/release/Shared.xcframework"
   )
   ```
3. Add the local package in Xcode (**Add Local…**). Because `Shared` is a **static** framework (`isStatic = true`), Xcode links it directly (if dragging manually instead of SPM, set **Do Not Embed**).

---

## Initializing Koin & Using `LoginViewModel`

Call `KoinIosKt.doInitKoinIos(...)` once in your SwiftUI `@main App.init()` (identical to [HANDOFF.md](HANDOFF.md) and [ios-integration.md](../ios-integration.md)):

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

Then hold one `IosScreenScope` per screen (see `docs/ios/open-questions.md` §a for the `@StateObject` + `deinit { scope.clear() }` pattern) and call `scope.login()` to obtain `LoginViewModel`.
