# Milestone 3 (Movements): status and decision log

Last updated: 04.11.2026 · Plan tasks K3.1–K3.6 · Same format as `docs/M2-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K3.1 Issue and acceptance (FT-5.1–5.4) | Done; CI green (android + ios) | #11 (stacked on #10) |
| K3.2 Transfers (FT-6.1) | Done; local tests pass (built on the Clean Architecture refactor #13) | #14 (stacked on #13) |
| K3.3 Fault report (FT-7.1, 7.3) | Done; local tests pass | #15 (stacked on #14) |
| K3.4 "My property" + approval inbox (FT-14.1, 14.2) | Partly: the Vazifalar tab shows pending acceptances | — |
| K3.5 Security gate mode (FT-6.5) | Not started | — |
| K3.6 Push (FT-13.x) | Not started | — |

## 2. Flow

```
Warehouse (Home → "Bo'limga berish")                   Recipient (Vazifalar tab)
scan item (must be Omborda) → scan room →              list of items issued to me
search recipient → service letter no.                  → open → [Tasdiqlash] → code from SMS → done (Foydalanishda)
(or exception + manager note) → Berish                 → open → [Rad etish] + reason → back to Omborda
        │                                                         ▲
        └──────────── item is "Yo'lda", warehouse still responsible ┘
```

## 3. Decisions (not yet confirmed)

| # | Decision | Why | Where |
|---|---|---|---|
| D44 | The app refuses to issue an item whose status isn't `IN_WAREHOUSE` | TZ §6.3: the only path into "Yo'lda" is from "Omborda". The server must enforce this too (NFT-3.1) | `IssueViewModel.loadItem` |
| D45 | Basis is **either** a service letter number **or** an exception note (≥ 5 chars) | FT-5.1: issue on an approved letter; exceptions with a manager's permission are recorded separately | `IssueBasis` |
| D46 | The service letter is typed as a number, not picked from a list | No service-letter endpoint in the backend contract yet; the server validates the number | `IssueScreen.kt` |
| D47 | Recipient search starts after 2 characters and a 300 ms pause | Avoids one request per keystroke on slow networks | `IssueViewModel.onQueryChanged` |
| D48 | After an issue, the next item keeps the basis (letter or exception) | One letter usually covers several items | `IssueViewModel.next` |
| D49 | Acceptance uses a **one-time code** requested on tap; E-IMZO comes in M5 | Plan K3.1; FT-5.3 allows a code or ERI | `AcceptanceViewModel` |
| D50 | A rejection needs a reason of ≥ 5 characters | FT-5.4 requires a reason; this blocks empty ones | `AcceptanceUiState.canReject` |
| D51 | Pending acceptances live in the **Vazifalar** tab (first part of the FT-14.2 inbox) | One place for everything waiting on the user; other approval types join in K3.4 | `MainShell.kt` |
| D52 | Issue / confirm / reject are sent online with a client UUID (same exception as D31) | Outbox in K4.3. A wrong or expired code keeps the screen and reuses the UUID | `IssueViewModel`, `AcceptanceViewModel` |
| D53 | New draft endpoints: `employees`, `issues`, `acceptances/pending`, `…/otp`, `…/confirm`, `…/reject` | Backend contract not delivered yet | `api/openapi.yaml` |

### K3.2 decisions

| # | Decision | Why | Where |
|---|---|---|---|
| D57 | Transfer reuses the issue flow through `MovementKind` (ISSUE / TRANSFER) instead of a copy | Same steps (scan item → room → person → send). The rules differ in one domain place: `MovementKind.allows(status)` and `basisRequired()` | `domain/movement/MovementRepository.kt` |
| D58 | Transfer allowed only from "Foydalanishda"; reason optional; the new MJSh confirms in the same Vazifalar inbox (`PendingAcceptance.kind`) | FT-6.1; TZ §6.3 (a room or MJSh change keeps the status). Cross-department approval by both heads (FT-6.2) is server-side | `IssueViewModel`, `api/openapi.yaml` |
| D59 | Home shows "Ko'chirish" for responsible persons and department heads | FT-6.1 actors (TZ §4.3) | `HomeScreen.kt` |

### K3.3 decisions

| # | Decision | Why | Where |
|---|---|---|---|
| D60 | Fault report opens from the **item card** ("Nosozlik haqida xabar berish") | Scan → card → report = 3 taps (NFT-4.3); the item is already identified | `ItemCardScreen.kt` |
| D61 | Photo via the system camera **thumbnail** (`TakePicturePreview`), JPEG 85 | No extra permission or FileProvider. The resolution is low: a full-size photo needs `TakePicture` + FileProvider later if technicians ask | `FaultReportScreen.kt` |
| D62 | Sent as multipart (`clientId`, `itemId`, `description` ≥ 5 chars, `urgency`, optional `photo`); the response carries warranty info, shown to the user (FT-7.3) | One request with the photo; idempotent on clientId | `FaultApi.kt`, `api/openapi.yaml` |
| D63 | Written-off items can't get a ticket | FT-11.6: archived, final state | `FaultReportViewModel` |

## 4. What failed and how it was fixed

| # | What failed | Fix |
|---|---|---|
| F17 | Spectral **error** on the draft spec: `204` response "must not have unevaluated properties" | An unquoted YAML flow-map value contained a comma, so it was split into extra keys. Quoted the description. The lint caught it before it reached the backend developer |

## 5. Not verified

- No device run. No real SMS code, push notification or backend.
- E-IMZO signing (M5) and the PDF hand-over act (FT-5.5, server side) are out of scope here.
