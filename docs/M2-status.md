# Milestone 2 (Asset Core): status and decision log

Last updated: 04.11.2026 · Plan tasks K2.1–K2.5 · Same format as `docs/M1-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K2.1 Scanner abstraction (camera, HID, terminal, manual) | Done; CI green (android + ios) | #5 (stacked on #4) |
| K2.2 Item card from scan / typed number | Done; CI green (android + ios) | #6 (stacked on #5) |
| K2.3 Label verification (FT-4.5) | Done; local tests pass | #7 (stacked on #6) |
| K2.4 Initial labeling mode (FT-1.5, §12.2) | Done; CI green (android + ios) | #8 (stacked on #7) |
| K2.5 Publish M2 view models for iOS | Done: SKIE, `IosScreenScope`, `docs/ios-integration.md`; R8 enabled for release | #9 (stacked on #8) |

## 2. Decisions made (not yet confirmed)

| # | Decision | Why | Where |
|---|---|---|---|
| D18 | **Room QR format `https://[domain]/r/{id}`** | TZ fixes only the item format (`/a/{id}`, FT-4.2); rooms need their own code (FT-1.2) | `domain/scan/QrParser.kt` |
| D19 | QR domain list from config (`inventar.ttpu.uz`, placeholder like the API URL) | Codes for other domains are rejected, including look-alikes such as `inventar.ttpu.uz.evil.example` | `androidApp/build.gradle.kts` `QR_DOMAINS` |
| D20 | Camera repeats of the same code within 1.5 s are ignored silently | The camera sees one label on many frames; without this, one label would beep many times | `ScanSession.kt` |
| D21 | Hardware scanners (HID, terminals) are never debounced | A deliberate second trigger pull should warn "already scanned" (FT-14.4) | `ScanSession.kt` |
| D22 | ML Kit **bundled** model, not the Google Play services one | Works on phones without Play services; costs ~2–3 MB in the APK | `androidApp/build.gradle.kts` |
| D23 | Terminals deliver scans by broadcast action `uz.ttpu.inventar.SCAN`; the receiver is exported | DataWedge and Honeywell are other apps. An injected broadcast still has to pass the domain check | `TerminalScanReceiver.kt`, `docs/scanners.md` |
| D24 | Item endpoints added to **our draft** OpenAPI (`items/{id}`, `/history`, `items?number=`) | Backend contract not delivered yet | `api/openapi.yaml` |
| D25 | Last 20 viewed cards cached in memory only | Fast re-open and short signal drops (NFT-1.1). The real offline store for counting is SQLDelight in K4.1 | `ItemRepository.kt` |
| D26 | A failed history request still shows the card | The card is the main information; history is secondary | `ItemRepository.kt` |
| D27 | A re-scan of an already-scanned item also opens its card | Users rescan to look at an item again | `ScanScreen.kt` |
| D29 | Label verification is reached from **Home** (button for warehouse manager and admin), not a new tab | It's one role's task; the 5-tab limit is kept (D11) | `ui/home/HomeScreen.kt` |
| D30 | Scanning a label **before** picking an item auto-selects the queued item and verifies it | One scan instead of tap + scan (NFT-4.3) | `LabelVerificationViewModel.kt` |
| D31 | Label verification is sent online with a client UUID, **not through the outbox yet** | The outbox arrives in K4.3; the warehouse has Wi-Fi (TZ §9.3). A retry reuses the same UUID, so the server never double-counts. This is a temporary exception to the CLAUDE.md "outbox first" rule | `LabelVerificationViewModel.kt` |
| D32 | Only the visible screen receives hardware (HID/terminal) scans | Before this change, the Scan tab's ViewModel would also have reacted while the label screen was open (double beep) | `HardwareScansEffect.kt` |
| D33 | New draft endpoints `GET labeling/queue`, `POST items/{id}/label-verification` | Backend contract not delivered yet | `api/openapi.yaml` |
| D34 | **Labels for initial labeling are pre-printed with an ID** (`/a/{labelId}`); the scan gives the label ID and the user links it to an imported record | FT-1.5: "skanerlangan QR bazadagi yozuvga bog'lanadi" — the QR exists before the record is bound | `InitialLabelingSession.kt` |
| D35 | One record ↔ one label inside a room session; label IDs compare case-insensitively | Prevents double linking; scanners differ in letter case | `InitialLabelingSession.kt` |
| D36 | Objects moved from another room can be linked via "search all rooms"; they never count as missing here | Typical in real rooms; avoids false "missing" | `InitialLabelingViewModel.searchEverywhere()` |
| D37 | A room is sent as **one batch** (links, extras, missing) when the user finishes it, with a client UUID | FT-1.5 asks for both lists together; one request is robust on weak Wi-Fi. **Fixed:** the open room is saved (encrypted) after every change and restored after an app kill or reboot, with the same client UUID; it is wiped on success, on "Xonani bekor qilish", and on logout | `InitialLabelingApi.kt`, `InitialLabelingDraftStore.kt` |
| D38 | Initial labeling is opened from Home for commission members, warehouse managers and admins | TZ §12.2: the commission does it with the warehouse | `ui/home/HomeScreen.kt` |
| D39 | Scanning another room plate mid-room is refused ("finish the current room first") | Prevents accidentally mixing two rooms' results | `InitialLabelingViewModel.onScan()` |
| D40 | **SKIE 0.10.15** added now (plan: "SKIE from day one") | First SKIE release supporting Kotlin 2.4.20; turns `StateFlow` into `AsyncSequence` and sealed classes into Swift enums | `shared/build.gradle.kts` |
| D41 | iOS gets `IosScreenScope` (one ViewModelStore per screen) instead of plain getters | Without it, iOS ViewModels are never cleared and their coroutines leak | `iosMain/.../KoinIos.kt` |
| D42 | `initKoinIos` no longer takes a `Scanner`; Swift calls `onScan` directly | Matches D32 (only the visible screen gets scans) and avoids Swift implementing a Kotlin `Flow` | `KoinIos.kt` |
| D43 | Release builds use R8 (minify + shrink resources); no custom keep rules needed so far | Release APK 73 MB → 27 MB. Most of what's left is ML Kit native code for 4 ABIs (arm64 4.8 MB, armv7 3.1 MB, x86/x86_64 ≈ 11.6 MB) | `androidApp/build.gradle.kts` |
| D28 | Status chip colours: green = in use / warehouse, blue = transit / outside, amber = repair / write-off recommended, red = searching / written off | Figma shows only green and amber; the rest follows the same token families | `ItemCardScreen.kt` |

## 3. What failed and how it was fixed

| # | What failed | Fix |
|---|---|---|
| F13 | `barcode-scanning-17.3.0.aar` download failed once ("Could not HEAD") | Transient network error; the retry worked |
| F14 | `CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED` deprecated | Use `ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED` |
| F15 | Lint `PluralsCandidate` on "%d scanned" | Converted to `plurals` (Russian needs one/few/many) |
| F16 | Shell heredocs with an apostrophe (`so'm`, `to'g'ri`) broke the shell command | Files with Uzbek text are written directly, not through heredocs |

## 4. Not verified

- **No device test yet.** Camera, torch, beep, vibration and the HID input field have only been compiled, not run (no emulator or phone on the dev PC).
- **No real scanners.** Bluetooth scanner, Zebra and Honeywell are untested; extras follow vendor docs (field test K6.2).
- **NFT-1.1** (scan → card < 2 s on 4G) is not measured.
- **APK size:** debug 73 MB (unminified); release 27 MB with R8 (D43).

## 5. Next

1. ~~Unsent initial-labeling room lost on app kill (D37)~~ — fixed: draft saved after every change.
2. **R8 is only build-tested.** Run the release APK on a device before the pilot (serialization or Koin issues would show only at runtime).
3. Publish as an AAB (Play splits by ABI, ~5 MB native per phone) or drop x86/x86_64 if MDM installs APKs directly.
