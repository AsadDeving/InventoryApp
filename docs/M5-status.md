# Milestone 5 (Finance & Integrations): status and decision log

Last updated: 05.11.2026 · Plan tasks K5.1–K5.3 · Same format as `docs/M4-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K5.1 E-IMZO mobile signing | Done; local tests pass. Real E-IMZO not tried (needs the app + a key + backend integration) | #24 (stacked on #23) |
| K5.2 Bluetooth label printer (§9.3, FT-9.6) | Done; ZPL and flow tested; no printer hardware to print on | #25 (stacked on #24) |
| K5.3 Write-off and repair mobile steps (FT-11.2, FT-7.7) | Done; local tests pass | #26 (stacked on #25) |

## 2. Flows

```
K5.1  app ──POST /signing/challenges──▶ backend ──▶ E-IMZO server
       │ ◀── challengeId + deepLink ──┘
       ├─ open eimzo://sign?qc=… ──▶ E-IMZO Mobile (user signs with their key)
       │                                 └──▶ E-IMZO server ──▶ backend verifies, applies the action
       └─ poll GET /signing/challenges/{id} every 2 s until SIGNED / REJECTED / EXPIRED
```

## 3. Decisions (not yet confirmed)

### K5.1

| # | Decision | Why | Where |
|---|---|---|---|
| D104 | The phone never handles the key or the signature: it starts a challenge, opens E-IMZO Mobile by deep link and polls the status; the backend verifies and applies the action | TZ: ERI integration is the server's (§ integrations); keeps keys out of our app | `domain/signing/Signing.kt` |
| D105 | Signing is offered **next to** the one-time code for acceptances (FT-5.3 "code or ERI"), only when E-IMZO Mobile is installed | Not every employee has a mobile key; the code always works | `AcceptanceViewModel.confirmWithEimzo` |
| D106 | Status polling ignores network errors until the challenge expires | The user comes back from E-IMZO before the network may | `SigningFlow` |
| D107 | `Signer` is a platform interface (Android: `ACTION_VIEW` + `<queries>` for `eimzo`; iOS: `UIApplication.open`); default `NoSigner` hides the button | `commonMain` stays platform-free; tests use a fake | `platform/Signer.kt`, `android/platform/AndroidSigner.kt` |
| D108 | Deep-link format and the E-IMZO app's scheme are **assumptions** (`eimzo://sign?qc=…`); the backend returns the full link, so a different format needs no app change | E-IMZO Mobile integration docs come with the backend contract | `api/openapi.yaml` |

### K5.2

| # | Decision | Why | Where |
|---|---|---|---|
| D109 | Labels are ZPL II (50 × 30 mm, 203 dpi), QR with error correction **Q** and only the `https://[domain]/a/{id}` link; text = inventory number + short name; `^`/`~` stripped from text | ZPL is the common language of portable thermal printers; level Q survives scratches (K6.2); FT-4.2 | `domain/label/LabelPrint.kt` |
| D110 | Reprint keeps the item ID (same QR); the reason (≥ 5 chars) goes to the backend through the **outbox** (`label.reprint`) | FT-9.6; works in a basement without network | `ReprintViewModel` |
| D111 | Classic Bluetooth SPP to a printer paired in Android settings; the app remembers the last printer | Simplest reliable path for Zebra ZQ-class printers; no in-app pairing UI to maintain | `BluetoothLabelPrinter` |
| D112 | Reprint is offered from the counting item sheet for items on the list (not for unknown labels) | An unknown label has no item record to print | `CountingScreen.Editor` |
| D113 | Printer model is an assumption (ZPL). If the purchased printer speaks only CPCL/ESC-POS, only `LabelTemplate` changes | TZ §9.3 doesn't name a model | `LabelTemplate` |

### K5.3

| # | Decision | Why | Where |
|---|---|---|---|
| D114 | The phone does **step 1** of FT-11.2 only: the MJSh's application (reason FT-11.1, description ≥ 10 chars, up to 3 photos) as multipart `POST /write-offs`. Expertise, commission act, rector and 1C are web/back-office steps | The other steps are done by other roles at a desk; the plan lists only the MJSh step for mobile | `WriteOffViewModel` |
| D115 | Application allowed from "Foydalanishda", "Ta'mirda" and "Qidiruvda"; not from the write-off path itself, "Yo'lda" or the warehouse | TZ §6.3 transitions; a lost item is written off from "Qidiruvda" | `WriteOffRules.canApply` |
| D116 | At least one photo for every reason except **lost / stolen** | Evidence for the expertise; a missing item can't be photographed | `WriteOffRules.photoRequired` |
| D117 | FT-7.7 "returned from repair, MJSh confirms" is a new approval type `REPAIR_RETURN` in the existing one-tap inbox, not a separate screen | Same action shape as other approvals (FT-14.2); no new endpoint | `ApprovalType.REPAIR_RETURN` |
| D118 | The write-off button is on the item card and shown by status only; the server checks that the user is the item's MJSh (NFT-3.1) | The card already knows the status; rights belong on the server | `ItemCardScreen` |
