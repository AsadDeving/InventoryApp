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
| **Xcode / macOS** | Xcode 16.x on `macos-14` runner (iOS deployment target **iOS 15+**, TZ §9.2) | `.github/workflows/mobile.yml`, `Package.swift` |

### Framework configuration (`shared/build.gradle.kts`)
- **Framework name:** `Shared` (`isStatic = true`)
- **Targets included:** `iosArm64` (physical devices), `iosSimulatorArm64` (Apple Silicon simulator), and `iosX64` (Intel Mac simulator)
  - **Known `iosX64` dependency blocker:** `./gradlew :shared:dependencies --configuration iosX64CompileKlibraries` showed that `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.11.0` (and transitive `2.9.6` from `koin-core-viewmodel:4.2.2`) does not resolve for `iosX64`, whereas `androidx.lifecycle:lifecycle-viewmodel:2.9.4` does publish `iosx64`. See `docs/ios/open-questions.md` §b before cutting the first `ios-v*` tag.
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

Workflow: `.github/workflows/mobile.yml` (`ios` job on `macos-14`):
1. Runs on every **pull request**, push to `main`, and tags `v*` / `ios-v*`.
2. Executes `./gradlew :shared:iosSimulatorArm64Test :shared:assembleSharedXCFramework`.
3. Zips `Shared.xcframework` into `Shared.xcframework.zip` and runs `swift package compute-checksum`.
4. Uploads `Shared.xcframework.zip` and `Shared.xcframework.zip.sha256` as workflow artifacts (checksum is also printed in the GitHub Actions Step Summary).
5. On **`ios-v*` tags** (e.g. `git tag ios-v0.1.0 && git push origin ios-v0.1.0`), automatically creates a GitHub Release and attaches `Shared.xcframework.zip` and `Shared.xcframework.zip.sha256`.

---

## Consuming the Package in Xcode (iOS Developer)

### Option A: Remote GitHub Release (recommended)
1. Download or reference the tagged release (`ios-vX.Y.Z`) and copy the checksum from the release notes or `Shared.xcframework.zip.sha256`.
2. Update `Package.swift` at the repository root (or your SwiftPM wrapper repo):
   ```swift
   .binaryTarget(
       name: "Shared",
       url: "https://github.com/OWNER/REPO/releases/download/ios-v0.1.0/Shared.xcframework.zip",
       checksum: "<64-char-sha256-from-release>"
   )
   ```
3. In Xcode: **File → Add Package Dependencies…** → enter the package URL (or local folder) and add the `Shared` product to your app target.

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

Call `InitKoinIosKt.doInitKoinIos(...)` once in your SwiftUI `@main App.init()`:

```swift
import Shared
import SwiftUI

@main
struct InventarApp: App {
    init() {
        InitKoinIosKt.doInitKoinIos(
            baseUrl: "http://127.0.0.1:4010/", // Prism mock: docker compose -f tools/mock-api/docker-compose.yml up -d
            appVersion: Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.1.0",
            qrDomains: ["inventar.ttpu.uz"],
            scanFeedback: IosHaptics(),        // implements Haptics (: ScanFeedback)
            connectivity: IosConnectivity(),   // wraps NWPathMonitor
            secureStore: nil,                  // nil -> uses built-in KeychainSecureStore
            signer: nil,                       // nil -> NoSigner (hides E-IMZO until M5)
            labelPrinter: nil,                 // nil -> NoPrinter (until M5)
            scanner: nil                       // nil -> screens forward scans via onCameraCode / onScan
        )
    }

    var body: some Scene {
        WindowGroup { RootView() }
    }
}
```

Then hold one `IosScreenScope` per screen (see `docs/ios/open-questions.md` §a for the `@StateObject` + `deinit { scope.clear() }` pattern) and call `scope.login()` to obtain `LoginViewModel`.
