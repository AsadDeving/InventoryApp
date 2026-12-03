# Raqamli Inventar — Mobile (KMP + Android + iOS Shared)

Kotlin Multiplatform mobile repository for **Raqamli Inventar** (TTPU digital asset accounting and annual inventory via QR).

- **`shared/`** — KMP shared module (Android + iOS `iosArm64` / `iosSimulatorArm64` / `iosX64`, static `Shared.xcframework` with SKIE)
- **`androidApp/`** — Jetpack Compose Android client (Android 10+, `minSdk 29`)
- **`iosSmoke/`** — SwiftPM iOS Simulator smoke test verifying `Shared.xcframework` + SKIE `AsyncSequence`
- **`Package.swift`** — Swift Package Manager manifest for consuming `Shared.xcframework`

## iOS Developer Handoff

Start here if you are building the SwiftUI iOS client:

- **[iOS Handoff (1-page quickstart)](docs/ios/HANDOFF.md)** — SPM URL + version, canonical `KoinIosKt.doInitKoinIos(...)`, Prism mock setup, release rules
- **[iOS Remaining Work](docs/ios/IOS_REMAINING_WORK.md)** — full screen table, Swift protocols, app-level tasks, build order, and real-iPhone testing checklist
- **[Screen Contracts](docs/ios/screen-contracts.md)** — ViewModel `UiState`, actions, `AppError`, TZ §6.3 `AccountStatus` transitions, and API endpoints
- **[Platform Interfaces](docs/ios/platform-interfaces.md)** — `Scanner`, `Haptics`, `Connectivity`, `SecureStore`, `Signer`, `LabelPrinter`
- **[Build & CI](docs/ios/BUILD.md)** — toolchain versions, local macOS build, and GitHub Actions release flow
- **[Open Questions](docs/ios/open-questions.md)** — ViewModel lifecycle (`IosScreenScope`), `iosX64` target matrix, post-MVP items
- **[iOS Changelog](CHANGELOG-ios.md)** — Friday XCFramework releases

## Requirements & Project Docs

- [Technical requirements (TZ)](docs/Inventarizatsiya_TZ.txt)
- [KMP Developer Plan](2_KMP_Developer_Plan%20(2).md)
- [Containerization Plan](5_Containerization_Plan%20(2).md)
- [Engineering rules](CLAUDE.md)
- [Architecture](docs/architecture.md)

## Local Commands

```bash
./gradlew :shared:testAndroidHostTest    # shared unit tests (JVM)
./gradlew :shared:koverVerify            # >= 70% commonMain coverage gate
./gradlew :androidApp:testDebugUnitTest  # Android JVM unit tests
./gradlew :androidApp:lintDebug          # Android lint (must stay 0 issues)
./gradlew :androidApp:assembleDebug      # Debug APK
docker compose -f tools/mock-api/docker-compose.yml up -d   # Prism mock on :4010
```
