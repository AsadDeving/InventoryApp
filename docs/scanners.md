# Scanner setup (K2.1)

The app reads codes from four inputs (FT-14.3). All of them go through the same check: only
`https://inventar.ttpu.uz/a/{id}` (item) and `https://inventar.ttpu.uz/r/{id}` (room) are accepted (FT-4.2).

| Input | Where in the app | Setup needed |
|---|---|---|
| Phone camera | Skaner → **Kamera** | Allow camera access on first use. Use the torch button in dark rooms. |
| Bluetooth HID scanner | Skaner → **Qo'l skaneri** | Pair the scanner as a keyboard. Configure the suffix as **Enter** (most scanners' default). |
| Zebra / Honeywell terminal | Any Skaner mode | Send scans as a broadcast intent; see below. |
| Typed number | Skaner → **Raqam bo'yicha** | None. For labels that are missing or damaged (FT-9.6). |

## Zebra (DataWedge)

1. DataWedge → new profile "Raqamli inventar" → associate app `uz.ttpu.inventar`, activity `*`.
2. Barcode input: enabled; decoders: **QR Code** (others can stay off).
3. Keystroke output: **disabled** (otherwise the code is typed as well).
4. Intent output: **enabled**
   - Intent action: `uz.ttpu.inventar.SCAN`
   - Intent delivery: **Broadcast intent**

The app reads the `com.symbol.datawedge.data_string` extra.

## Honeywell

Settings → Scanner settings → Data processing → **Data Intent**: on, action `uz.ttpu.inventar.SCAN`.
Turn off keyboard wedge. The app reads the `data` extra.

## Feedback (FT-14.4)

| Result | Sound | Vibration |
|---|---|---|
| Accepted | one short beep | short |
| Already scanned in this session | two beeps | double |
| Not a TTPU code | long low tone | long |

The camera sees the same QR on many frames. Repeats within 1.5 s are ignored silently, so one label gives one beep.

## Not verified yet

- Real Bluetooth scanner, Zebra and Honeywell devices (field test K6.2). The intent extras follow the vendors' documentation, but haven't been tried on hardware.
- Room QR format `/r/{id}` is an assumption; the TZ only fixes the item format.
