# K6.2 Field test plan (Android)

Status: **ready to run** — needs people, phones, scanners and the printer on site. Results go into a table like `docs/device-test-2026-11-05.md` (TZ §13 "Sinov protokollari").

## Equipment

| Item | Minimum | Why |
|---|---|---|
| Cheap phone | Android 10, 2–3 GB RAM, 13 MP camera without good autofocus | Plan K6.2; TZ §9.2 floor |
| Mid phone | Samsung Galaxy S22 (already tested 04–05.11.2026) | Baseline |
| Scanners | 1 Bluetooth HID ring/pistol, 1 Zebra (DataWedge), 1 Honeywell terminal | FT-14.3, three scanner types |
| Printer | Portable ZPL printer (e.g. Zebra ZQ220/ZQ320) + label roll 50 × 30 mm | K5.2 |
| Labels | 20 fresh, 10 scratched / partly torn, 5 faded, printed at **error level Q** | Plan K6.2 "damaged labels" |
| Places | A lit office, a dark storeroom, a basement with no signal, a Wi-Fi edge zone, the main gate | Low light, dead zones |
| Backend | Staging server (or the Prism mock via `adb reverse` for UI-only runs) | |

## Test cases

| # | Area (TZ) | Steps | Pass when |
|---|---|---|---|
| F1 | Install, login, 2FA (NFT-3.2) | Fresh install on the cheap phone; log in as accountant | Logged in < 10 s; SMS code accepted |
| F2 | Camera scan, low light (FT-14.3) | Dark storeroom, torch on/off, 10 fresh labels | ≥ 9/10 read within 2 s with torch |
| F3 | Damaged labels (level Q) | 10 scratched + 5 faded labels | ≥ 12/15 read; the rest found by number (FT-9.6) |
| F4 | Bluetooth HID scanner | Pair, scan 20 items on the Scan tab and in counting | No keyboard pops up, no tab jumps (bugs B1–B2), 20/20 |
| F5 | Zebra DataWedge / Honeywell intents | Configure profile per `TerminalScanReceiver`, scan 20 | 20/20, beep + vibration each |
| F6 | Scan feedback < 300 ms (K6.3) | Counting, 5 000-item session, stopwatch video at 60 fps | Beep within 300 ms for 18/20 |
| F7 | Offline counting (FT-9.5, NFT-1.5) | Download session in Wi-Fi; airplane mode; count a basement room; kill the app; reboot | After reboot all counts still there; badge shows N waiting |
| F8 | Sync on reconnect (FT-9.7, FT-14.5) | After F7, turn Wi-Fi on; then leave app closed 20 min with data | All rows sent; badge gone; WorkManager sends with the app closed |
| F9 | Wi-Fi dead zone | Walk from good Wi-Fi to the edge while scanning | No scan lost; uploads resume; no duplicate on the server |
| F10 | Conflicts (FT-9.7) | Two members scan the same item in different rooms | Second member sees "chair decides"; chair resolves on phone |
| F11 | Label reprint (K5.2) | From counting, reprint 3 damaged labels | Printed label scans back to the same item; reason on the server |
| F12 | Gate (FT-6.5) | Item with valid / expired / no permit at the gate | Green / red full screen readable at 1 m; correct reason |
| F13 | Acceptance with code and E-IMZO (FT-5.3, K5.1) | Issue an item; accept with SMS code; repeat with E-IMZO Mobile | Item in use after each; E-IMZO returns to the app |
| F14 | Push (FT-13.x) | Send ACCEPTANCE_PENDING, SESSION_OPENED, ITEM_SEARCHING | Each tap opens the right screen; critical channel is loud |
| F15 | Revoke (NFT-3.8) | Admin revokes the phone during a session | App logs out; DB and tokens wiped (no data after restart) |
| F16 | Accessibility (NFT-4.4) | TalkBack on; font size largest | All main actions reachable; gate verdict is announced |
| F17 | Languages (NFT-4.1) | Switch uz → ru → en | No untranslated text; dates DD.MM.YYYY; money "12 000 000 so'm" |

## How to record

For each case: phone, Android version, result (✅/❌), time, notes, screenshot or video. Bugs go in a "Bugs found and fixed" table with cause and fix, as in the 05.11.2026 device test.
