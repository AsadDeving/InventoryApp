# Milestone 3 (Movements): status and decision log

Last updated: 05.11.2026 · Plan tasks K3.1–K3.6 · Same format as `docs/M2-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K3.1 Issue and acceptance (FT-5.1–5.4) | Done; CI green (android + ios) | #11 (stacked on #10) |
| K3.2 Transfers (FT-6.1) | Done; local tests pass (built on the Clean Architecture refactor #13) | #14 (stacked on #13) |
| K3.3 Fault report (FT-7.1, 7.3) | Done; local tests pass | #15 (stacked on #14) |
| K3.4 "My property" + approval inbox (FT-14.1, 14.2) | Done; local tests pass | #16 (stacked on #15) |
| K3.5 Security gate mode (FT-6.5) | Done; local tests pass | #17 (stacked on #16) |
| K3.6 Push (FT-13.x) | Done; local tests pass. Real delivery needs a Firebase project (see below) | #18 (stacked on #17) |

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

### K3.4 decisions

| # | Decision | Why | Where |
|---|---|---|---|
| D64 | "Mening mulkim" loads `GET /me/items` once and filters/searches **locally** (status chips + text over name, inventory/serial number, room) | One person's list is small; filtering offline-fast and the same on iOS through the pure `PropertyFilter` | `domain/property/MyProperty.kt` |
| D65 | The pending-acceptance count is shown on My property as a banner that jumps to Vazifalar; if that call fails the list still shows | FT-14.1 lists "kutilayotgan tasdiqlar"; a badge must never block the main list | `MyPropertyViewModel` |
| D66 | One generic approvals endpoint (`/approvals`, `type` enum) instead of one per workflow; unknown types show as "Boshqa so'rov" | FT-14.2 "all approval requests in one list"; new backend workflows appear without an app update | `ApprovalType.parse`, `api/openapi.yaml` |
| D67 | Approve = one tap; reject needs a reason ≥ 5 chars; each request keeps its client UUID until the server answers | FT-14.2 one tap; FT-5.4 analogue for reasons; idempotent retry (D52) | `ApprovalsViewModel` |
| D68 | Acceptances keep their one-time code (two steps) even inside the one-tap inbox | Accepting moves material responsibility (FT-5.3) — a code is the legal confirmation until E-IMZO (M5) | `TasksRoute` |
| D69 | Commission members (Counting tab instead of My property, D11) open My property from Home | FT-14.1 says *every* user has it | `HomeRoute` |

### K3.5 decisions

| # | Decision | Why | Where |
|---|---|---|---|
| D70 | Gate answer is binary: full-screen green "valid until DD.MM.YYYY" or red with a reason (no permit / expired / written off / unknown item / foreign QR) | Plan K3.5; a guard reads it at arm's length; sound + vibration match (FT-14.4) | `GateScreen.kt` |
| D71 | The app re-checks the permit date against today with a pure rule (`GateRules`); an unparseable date is red | Never show green for a stale or broken permit; same logic on iOS. The server stays the authority (NFT-3.1) | `domain/gate/Gate.kt` |
| D72 | Gate needs the network; offline shows "check the paper permit" instead of a colour | Permits change during the day; a cached "yes" is unsafe. Offline permit lists can come with K4.1 if security asks | `GateViewModel` |
| D73 | Only item QR labels are accepted at the gate (typed numbers are not) | The check is about the physical label leaving; typing would bypass it | `GateViewModel.onScan` |
| D74 | The answer stays 10 s, or until a tap or the next scan | Hands-free for a queue of people; no extra tap needed (NFT-4.3) | `GateRoute` |
| D75 | `kotlinx-datetime` 0.7.1 added; `core/Today` gives the date, faked in tests | First date rule in the domain; the plan already lists it | `core/Dates.kt` |

### K3.6 decisions

| # | Decision | Why | Where |
|---|---|---|---|
| D76 | The payload is data-only: `type` (= `PushEvent`, FT-13.1…13.11), optional `itemId`, `sessionId`, `title`, `body`. `PushRouter` in shared code maps it to a destination | Android and iOS route a tap identically; unknown types go to Vazifalar instead of crashing old apps | `domain/push/Push.kt` |
| D77 | Token is stored in the secure store and sent with `PUT /devices/{deviceId}/push-token` whenever the user is logged in and the server lacks this exact token | FCM gives the token before login and may rotate it; no duplicate calls | `PushTokenSync` |
| D78 | FT-13.8 "Qidiruvda" and FT-13.4 overdue return use a separate high-importance channel | TZ §5.13: these can't be switched off; a separate channel keeps them loud even if the user mutes routine ones | `PushSetup` |
| D79 | No `google-services.json` in git; the Firebase app is created in code from Gradle properties `firebaseAppId`, `firebaseApiKey`, `firebaseProjectId`, `firebaseSenderId` (CI secrets). Without them the app runs with push off | Repo goes into a shared monorepo; keys stay out of history; local/CI builds never break | `androidApp/build.gradle.kts`, `push/Push.kt` |
| D80 | Notification permission (Android 13+) is asked once after login; denial is fine | Everything also appears in Vazifalar (FT-14.2), so push is a shortcut, not the only channel | `MainShell.kt` |

**To enable push:** create a Firebase project with the Android app `uz.ttpu.inventar`, then put the four values in `~/.gradle/gradle.properties` (or CI secrets → `-P`). The backend sends FCM data messages with the payload above. iOS: Swift forwards the APNs/FCM token to `onPushToken(token)` and a tap's `userInfo` to `onPushOpened(map)`; the shell ViewModel (`IosScreenScope.shell()`) then names the destination.

## 4. What failed and how it was fixed

| # | What failed | Fix |
|---|---|---|
| F17 | Spectral **error** on the draft spec: `204` response "must not have unevaluated properties" | An unquoted YAML flow-map value contained a comma, so it was split into extra keys. Quoted the description. The lint caught it before it reached the backend developer |

## 5. Not verified

- No device run. No real SMS code, push notification or backend.
- E-IMZO signing (M5) and the PDF hand-over act (FT-5.5, server side) are out of scope here.
