# Device test — Samsung Galaxy S22 (SM-S901E), Android 16 / API 36

Date: 04–05.11.2026 · Build: debug (mock backend) and release (R8) · Backend: Prism mock of `api/openapi.yaml`

## Setup used

```
phone ──USB── adb reverse tcp:4010 tcp:4010 ──▶ laptop: npx @stoplight/prism-cli mock -p 4010 api/openapi.yaml
./gradlew :androidApp:installDebug -PapiBaseUrl=http://localhost:4010/
```
`-PapiBaseUrl` is new: the debug build defaults to `10.0.2.2` (emulator); real phones over USB use `localhost`.

## Results

| Area | Result |
|---|---|
| Install, cold start (162–739 ms), no crash (debug) | ✅ |
| Login → device registration → profile (3 requests in the mock log) | ✅ |
| Home, role-based tabs (commission member → Count tab, D11) | ✅ |
| Dark theme, Geist font, uz / ru / en strings | ✅ |
| Camera permission → live CameraX preview | ✅ |
| Simulated Bluetooth HID scan → item card (dates `12.09.2024`, money `3 450 000 so'm`) | ✅ after fixes B1–B3 |
| Foreign QR (`evil.example`) rejected with red message | ✅ |
| Tasks tab → pending acceptance → one-time code → "Accepted" | ✅ |
| Offline start: release build, server unreachable → logged in from cached profile | ✅ |
| Compose UI tests on the phone (`connectedDebugAndroidTest`) | ✅ 14 / 14 |
| Real QR through the camera | ⏸ not run (QR image generator was blocked by the tool sandbox; point the camera at any printed TTPU-style QR) |
| Real Bluetooth scanner / Zebra / Honeywell | ⏸ no hardware |

## Bugs found on the device and fixed

| # | Bug | Cause | Fix |
|---|---|---|---|
| B1 | In **Qo'l skaneri** mode the soft keyboard popped up over the screen and scans were sometimes lost | HID input went into a hidden 1 dp `TextField`, which summons the IME | `hidKeyCapture` modifier reads raw key events from a focused non-text element (`HidKeyBuffer`, unit-tested) |
| B2 | **Every scan jumped the user to the Home tab** (seen twice before the cause was clear) | When the card replaced the scan pane, keyboard focus fell to the first bottom-nav item; the scanner's Enter key "clicked" Home | Bottom tabs can't take key focus (`focusProperties { canFocus = false }`); the item card keeps a focused HID sink, so the next scan opens the next card |
| B3 | Scanning the same item twice in a row didn't reopen its card | UI reacted to `state.last`, which is equal for two identical results | `ScannerUiState.seq` increments on every scan (test added) |
| B4 | Stale text "card opens in the next step (K2.2)" under a scan result | Leftover from K2.1 | Shown only for room plates now (room cards come later) |
| B5 | **Release build crashed** when opening the Scan tab: `NullPointerException` in `BarcodeScanning.getClient` (play-services-mlkit-barcode-scanning 18.3.1) | R8 full mode broke ML Kit's reflective component wiring | `proguard-rules.pro` keeps ML Kit packages; the release build was retested on the phone with the camera opening and no crash (APK 27.8 MB) |

B5 is why "R8 is only build-tested" was listed as a risk in M2. The device run proved the risk was real.

## Small things noticed, not fixed

- Without camera permission, the "Camera access is needed" text sits inside the viewfinder corners (cosmetic).
- After a re-scan, the item card sometimes opens slightly scrolled instead of at the top.
- Samsung Pass offers to save the password after login. That's the system autofill; decide whether to allow it (`importantForAutofill`) under K6.1 security.
- Mock data shows placeholder values (e.g. sender "string", date 24.08.2019) because Prism generates them from the schema.
