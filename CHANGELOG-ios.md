# iOS Shared Framework Changelog

Every Friday release of `Shared.xcframework` is tagged `ios-vX.Y.Z` via GitHub Actions (`workflow_dispatch` on `.github/workflows/mobile.yml`) and documented here.
**Rule:** Any breaking change to a published ViewModel or `UiState` requires the iOS developer's OK before merge.

---

## `ios-v0.1.0` — Initial MVP Handoff

### Targets & Packaging
- Static `Shared.xcframework` with **SKIE 0.10.15** (Kotlin `2.4.20`) supporting `iosArm64`, `iosSimulatorArm64`, and `iosX64` (Intel Mac simulator).
- Distributed via root `Package.swift` (`binaryTarget` pointing to GitHub Release `ios-v0.1.0`).

### Exposed ViewModels (`IosScreenScope`)
- **M1:** `root()` (`RootViewModel`), `login()` (`LoginViewModel`), `home()` (`HomeViewModel`), `profile()` (`ProfileViewModel`)
- **M2:** `scanner()` (`ScannerViewModel`, with `cameraStatus: ScannerStatus` and `onCameraStatusChanged(status:)`), `itemCard()` (`ItemCardViewModel`), `labelVerification()` (`LabelVerificationViewModel`), `initialLabeling()` (`InitialLabelingViewModel`), `publicQr()` (`PublicQrViewModel`)
- **M3:** `issue()` / `transfer()` (`IssueViewModel`), `acceptance()` (`AcceptanceViewModel`), `faultReport()` (`FaultReportViewModel`), `myProperty()` (`MyPropertyViewModel`), `approvals()` (`ApprovalsViewModel`), `gate()` (`GateViewModel`), `shell()` (`ShellViewModel`)
- **M4:** `counting()` (`CountingViewModel`), `conflicts()` (`ConflictsViewModel`)
- **M5:** `writeOff()` (`WriteOffViewModel`), `reprint()` (`ReprintViewModel`, *later*)

### Platform Interfaces (`commonMain/platform`)
- `Haptics` (`: ScanFeedback`), `Scanner` (`scans`, `status: StateFlow<ScannerStatus>`, `start()`, `stop()`), `Connectivity`, `SecureStore` (default `KeychainSecureStore`), `Signer` (default `NoSigner`), `LabelPrinter` (default `NoPrinter`).
- Full `KoinIosKt.doInitKoinIos(...)` overload accepting all platform implementations with `nil` fallbacks.
