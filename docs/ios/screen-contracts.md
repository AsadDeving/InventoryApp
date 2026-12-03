# iOS Screen Contracts (`shared` ViewModels)

This document is the contract between the KMP `shared` module and the iOS SwiftUI app.
Every ViewModel lives in `shared/src/commonMain/kotlin/uz/ttpu/inventar/presentation/`, exposes one `StateFlow<*UiState>` plus plain action functions (no generics on public types), and is obtained on iOS via `IosScreenScope`.

> **Public API note (SKIE):** Sealed types (`ItemCardUiState`, `AppError`, `ScanOutcome`, `CountScanResult`, `GateVerdict`, `LabelingNotice`, `IssueNotice`, `SessionState`, `PushDestination`, `ScannerStatus`) are converted to Swift enums via SKIE `onEnum(of:)`. Where an existing ViewModel uses a `data class` `UiState` with a `step`/`stage`/`loading` field (preserving backwards compatibility with `androidApp` and existing tests), the Loading / Content / Empty / Error mapping is explicitly documented below.

---

## TZ §6.3 Item Account States (`AccountStatus`)

Enum location: `uz.ttpu.inventar.domain.item.AccountStatus` (exact 8 states from TZ §6.3; status is never edited manually, only via documented transitions).

| Enum value | Uzbek label (TZ §6.3) | Allowed next states | Mobile actions permitted in this state |
| --- | --- | --- | --- |
| `IN_WAREHOUSE` | Omborda | `IN_TRANSIT` (issue), `WRITE_OFF_RECOMMENDED` | View ItemCard, Verify Label (`FT-4.5`), Issue to department (`FT-5.2`), Reprint Label (`FT-9.6`), Count in inventory (`FT-9.5`), Apply Write-Off (`FT-11.2`) |
| `IN_TRANSIT` | Yo'lda | `IN_USE` (recipient confirms), `IN_WAREHOUSE` (recipient rejects) | View ItemCard, Recipient Confirm via OTP / E-IMZO (`FT-5.3`), Recipient Reject with reason (`FT-5.4`) |
| `IN_USE` | Foydalanishda | `TEMPORARILY_OUTSIDE`, `IN_REPAIR`, `SEARCHING`, `IN_WAREHOUSE` (return), `WRITE_OFF_RECOMMENDED` *(location/MJSh change keeps `IN_USE`)* | View ItemCard, Transfer (`FT-6.1`), Fault Report (`FT-7.1`), Count in inventory (`FT-9.5`), Reprint Label (`FT-9.6`), Security Gate Check (`FT-6.5` — denied without permit), Apply Write-Off (`FT-11.2`) |
| `TEMPORARILY_OUTSIDE` | Vaqtincha tashqarida | `IN_USE` (returned) | View ItemCard, Security Gate Check (`FT-6.5` — allowed if permit valid), Fault Report (`FT-7.1`) |
| `IN_REPAIR` | Ta'mirda | `IN_USE` (returned from repair, `FT-7.7`), `WRITE_OFF_RECOMMENDED` | View ItemCard, Confirm Repair Return (`FT-7.7`), Apply Write-Off (`FT-11.2`) |
| `SEARCHING` | Qidiruvda | `IN_USE` (found), `WRITE_OFF_RECOMMENDED` | View ItemCard, Security Gate Check (`FT-6.5` — denied / alert), Count in inventory (`FT-9.5`), Apply Write-Off (`FT-11.2`, lost/stolen) |
| `WRITE_OFF_RECOMMENDED` | Hisobdan chiqarishga tavsiya etilgan | `WRITTEN_OFF` (final, after commission + rector) | View ItemCard, Approval Inbox decision (`FT-14.2`, commission/rector) |
| `WRITTEN_OFF` | Hisobdan chiqarilgan | *(none — final, archived, `FT-11.6`)* | Read-only ItemCard (`FT-11.6`); fault report and write-off are explicitly blocked |

---

## Common `AppError` Codes

Location: `uz.ttpu.inventar.core.AppError` (sealed class → Swift enum via `onEnum(of:)`). Localized messages come from `error.message(language:)` (`uz`, `ru`, `en`, NFT-4.1).

- `NoConnection`, `Timeout`
- `InvalidCredentials`, `AccountLocked` (5 failed attempts, NFT-3.4), `TwoFactorInvalid` (NFT-3.2)
- `SessionExpired`, `DeviceRevoked` (NFT-3.8 — triggers local wipe)
- `Forbidden` (NFT-3.1 / FT-8.7), `NotFound`, `Conflict` (FT-9.7)
- `Validation(detail: String?)`, `Server(status: Int)`, `Unknown(message: String?)`

---

## Screen Contracts

### 1. Login
- **ViewModel:** `LoginViewModel` (`scope.login()`) — **M1 / K1.3**
- **Status:** `implemented`
- **`UiState` (`data class LoginUiState`):**
  - **Content / Credentials:** `stage == LoginStage.CREDENTIALS`, `username: String`, `password: String`, `canSubmit: Boolean`
  - **Content / 2FA:** `stage == LoginStage.TWO_FACTOR`, `code: String` (6 digits), `canSubmit: Boolean`
  - **Loading:** `isSubmitting == true`
  - **Empty:** initial state (`username == ""`, `password == ""`, `canSubmit == false`)
  - **Error:** `error: AppError? != null` (secrets cleared on failure; username preserved)
- **User actions:**
  - `onUsernameChanged(value: String)`
  - `onPasswordChanged(value: String)`
  - `onCodeChanged(value: String)` *(filters to 6 digits)*
  - `submit()`
  - `backToCredentials()`
- **Error cases:** `InvalidCredentials`, `AccountLocked`, `TwoFactorInvalid`, `NoConnection`, `Timeout`, `Validation`, `Server`
- **Offline behaviour:** Login requires network. Previously logged-in users resume offline via `RootViewModel` (`SessionState.LoggedIn` restored from cached `User` in `SecureStore`).
- **Roles:** Unauthenticated (all roles)
- **FT/NFT:** NFT-3.2, NFT-3.4, NFT-3.6, NFT-3.8, FT-14.6
- **API endpoints:** `POST /api/v1/auth/login`, `POST /api/v1/auth/2fa`, `POST /api/v1/devices` (first login), `GET /api/v1/me`

---

### 2. Scan *(MVP)*
- **ViewModel:** `ScannerViewModel` (`scope.scanner()`) — **M2 / K2.1**
- **Status:** `implemented`
- **`UiState` (`data class ScannerUiState`):**
  - **Empty (idle):** `last == null`, `acceptedCount == 0`, `mode: ScanMode` (`CAMERA | HARDWARE | MANUAL`), `cameraStatus: ScannerStatus` (`Ready | PermissionDenied | Unavailable`), `torchOn: Boolean`, `manualInput: String`
  - **Content:** `last: ScanOutcome?` (`Accepted(target, source)` | `Duplicate(target)` | `Rejected(raw)` | `Ignored`), `acceptedCount: Int`, `seq: Int`
  - **Loading / Error:** Local synchronous parsing; camera/permission status is reported via `onCameraStatusChanged(status: ScannerStatus)` (and `Scanner.status: StateFlow<ScannerStatus>` when using a unified scanner stream).
- **User actions:**
  - `setMode(mode: ScanMode)`
  - `toggleTorch()` *(only enabled in `CAMERA` mode when `cameraStatus == ScannerStatus.Ready`)*
  - `onCameraStatusChanged(status: ScannerStatus)` *(turns torch off automatically if not `Ready`)*
  - `onManualInputChanged(value: String)`
  - `submitManual()`
  - `onCameraCode(text: String)`
  - `onScan(scan: RawScan)`
  - `resetSession()`
- **Error cases:** `ScanOutcome.Rejected(raw)` (foreign QR, FT-4.2), `ScanOutcome.Duplicate(target)` (FT-14.4), `ScannerStatus.PermissionDenied`, `ScannerStatus.Unavailable`
- **Offline behaviour:** Fully offline (QR parsing, domain validation, and session duplicate detection run locally).
- **Roles:** All authenticated roles (except Security-only users whose tab is replaced by GateCheck)
- **FT/NFT:** FT-4.2, FT-8.1, FT-14.3, FT-14.4, NFT-4.3
- **API endpoints:** None directly (routes `ScanTarget` to `ItemCardViewModel`)

---

### 3. ItemCard
- **ViewModel:** `ItemCardViewModel` (`scope.itemCard()`) — **M2 / K2.2**
- **Status:** `implemented`
- **`UiState` (`sealed class ItemCardUiState` → Swift enum):**
  - **Empty / Idle:** `Idle`
  - **Loading:** `Loading`
  - **Content:** `Loaded(card: ItemCard, history: List<HistoryEntry>, fromCache: Boolean)` or `Choose(matches: List<ItemSummary>)` (disambiguation for manual inventory/serial search)
  - **Empty (not found):** `NotFound(query: String)`
  - **Error:** `Error(error: AppError, target: ScanTarget)`
- **User actions:**
  - `open(target: ScanTarget)`
  - `choose(match: ItemSummary)`
  - `retry()`
  - `close()`
- **Error cases:** `NotFound`, `Forbidden` (FT-8.7), `NoConnection`, `Timeout`, `SessionExpired`, `DeviceRevoked`, `Server`
- **Offline behaviour:** Falls back to cached recently viewed cards (`fromCache == true`) when offline; uncached items return `Error(NoConnection)`.
- **Roles:** All authenticated roles (value fields nulled by server when outside role scope, FT-8.7)
- **FT/NFT:** FT-8.1, FT-8.7, FT-9.6, FT-10.2, FT-11.6, NFT-1.1
- **API endpoints:** `GET /api/v1/items/{id}`, `GET /api/v1/items/{id}/history`, `GET /api/v1/items?q=...`

---

### 4. LabelVerification
- **ViewModel:** `LabelVerificationViewModel` (`scope.labelVerification()`) — **M2 / K2.3**
- **Status:** `implemented`
- **`UiState` (`data class LabelVerificationUiState`):**
  - **Loading:** `loadingQueue == true` or `submitting == true`
  - **Content:** `queue: List<ItemSummary>`, `current: ItemSummary?`, `check: LabelCheck?` (`Match | WrongItem(scannedId) | Foreign`), `verifiedCount: Int`
  - **Empty:** `!loadingQueue && queue.isEmpty()`
  - **Error:** `error: AppError? != null`
- **User actions:**
  - `refreshQueue()`
  - `select(item: ItemSummary)`
  - `clearSelection()`
  - `onCameraCode(text: String)`
  - `onScan(scan: RawScan)`
  - `retry()` *(reuses client UUID)*
- **Error cases:** `LabelCheck.WrongItem`, `LabelCheck.Foreign`, `NoConnection`, `Timeout`, `Conflict`, `Forbidden`, `Server`
- **Offline behaviour:** Warehouse has Wi-Fi (TZ §9.3); failed verification retains `pendingClientId` for idempotent retry.
- **Roles:** `WAREHOUSE_MANAGER`, `ADMIN`
- **FT/NFT:** FT-4.5, FT-4.2, FT-14.4, NFT-4.3
- **API endpoints:** `GET /api/v1/labeling/queue`, `POST /api/v1/items/{id}/label-verification`

---

### 5. InitialLabeling
- **ViewModel:** `InitialLabelingViewModel` (`scope.initialLabeling()`) — **M2 / K2.4**
- **Status:** `implemented`
- **`UiState` (`data class InitialLabelingUiState`):**
  - **Loading:** `step == LabelingStep.LOADING_ROOM || step == LabelingStep.SUBMITTING`, `searchingServer: Boolean`
  - **Content:** `step: LabelingStep` (`SCAN_ROOM | SCAN_LABEL | LINK_LABEL | REVIEW | DONE`), `room: RoomInfo?`, `pendingLabel: String?`, `query: String`, `candidates: List<ItemSummary>`, `linkedCount: Int`, `expectedCount: Int`, `links: List<Pair<String, ItemSummary>>`, `extras: List<ExtraObject>`, `missing: List<ItemSummary>`, `notice: LabelingNotice?`, `accepted: LabelingReceipt?`
  - **Empty:** `step == LabelingStep.SCAN_ROOM` or `candidates.isEmpty()`
  - **Error:** `error: AppError? != null`
- **User actions:**
  - `onCameraCode(text: String)` / `onScan(scan: RawScan)`
  - `onQueryChanged(query: String)` / `searchEverywhere()`
  - `link(item: ItemSummary)` / `markExtra(description: String)` / `cancelPendingLabel()` / `undo(labelId: String)`
  - `review()` / `backToScanning()` / `submit()` / `startNextRoom()` / `discardRoom()`
- **Error cases:** `LabelingNotice.NotARoom`, `NotALabel`, `Foreign`, `LabelAlreadyUsed`, `ItemAlreadyLinked`, `NoConnection`, `Conflict`, `Forbidden`, `Server`
- **Offline behaviour:** Every link/extra change is persisted immediately to `InitialLabelingDraftStore` (survives app kill/reboot; restores with `LabelingNotice.DraftRestored`). Submitting the room batch requires network and retries with the same client UUID.
- **Roles:** `COMMISSION_MEMBER`, `WAREHOUSE_MANAGER`, `ADMIN`
- **FT/NFT:** FT-1.5, FT-1.2, TZ §12.2, NFT-2.5
- **API endpoints:** `GET /api/v1/rooms/{roomId}/expected-items`, `GET /api/v1/items?q=...`, `POST /api/v1/initial-labeling/rooms/{roomId}`

---

### 6. Issue / Accept
#### 6a. Issue (Warehouse side)
- **ViewModel:** `IssueViewModel(MovementKind.ISSUE)` (`scope.issue()`) — **M3 / K3.1**
- **Status:** `implemented`
- **`UiState` (`data class IssueUiState`):**
  - **Loading:** `loading == true` or `step == IssueStep.SENDING`
  - **Content:** `kind == MovementKind.ISSUE`, `step: IssueStep` (`SCAN_ITEM | SCAN_ROOM | PICK_RECIPIENT | CONFIRM | DONE`), `item: ItemCard?`, `roomId: String?`, `query: String`, `employees: List<EmployeeSummary>`, `recipient: EmployeeSummary?`, `serviceLetterNumber: String`, `isException: Boolean`, `exceptionNote: String`, `notice: IssueNotice?`, `issuedCount: Int`, `canSend: Boolean`
  - **Empty:** `step == IssueStep.SCAN_ITEM` or `employees.isEmpty()`
  - **Error:** `error: AppError? != null` or `notice: IssueNotice.NotInWarehouse(status)`
- **User actions:** `preloadItem(itemId: String)`, `onCameraCode(text: String)`, `onScan(scan: RawScan)`, `onQueryChanged(query: String)`, `pickRecipient(employee: EmployeeSummary)`, `onServiceLetterChanged(value: String)`, `onExceptionChanged(isException: Boolean)`, `onExceptionNoteChanged(value: String)`, `back()`, `send()`, `next()`
- **Error cases:** `IssueNotice.NotInWarehouse`, `ExpectedItem`, `ExpectedRoom`, `Foreign`, `NoConnection`, `Validation`, `Conflict`, `Forbidden`, `Server`
- **Offline behaviour:** Online required (checks live `IN_WAREHOUSE` status); failed send retains client UUID for retry.
- **Roles:** `WAREHOUSE_MANAGER`, `ADMIN`
- **FT/NFT:** FT-5.1, FT-5.2, TZ §6.3
- **API endpoints:** `GET /api/v1/items/{id}`, `GET /api/v1/employees?q=...`, `POST /api/v1/issues`

#### 6b. Accept (Recipient side)
- **ViewModel:** `AcceptanceViewModel` (`scope.acceptance()`) — **M3 / K3.1 + M5 / K5.1**
- **Status:** `implemented`
- **`UiState` (`data class AcceptanceUiState`):**
  - **Loading:** `loading == true` or `busy == true`
  - **Content:** `pending: List<PendingAcceptance>`, `selected: PendingAcceptance?`, `mode: AcceptanceMode` (`VIEW | CONFIRM | REJECT | SIGNING`), `otp: OneTimeCode?`, `code: String`, `reason: String`, `lastDone: Pair<PendingAcceptance, Boolean>?`, `eimzoAvailable: Boolean`, `signOutcome: SignOutcome?`, `canConfirm: Boolean`, `canReject: Boolean`
  - **Empty:** `!loading && pending.isEmpty()`
  - **Error:** `error: AppError? != null`
- **User actions:** `refresh()`, `select(item: PendingAcceptance)`, `close()`, `startConfirm()`, `onCodeChanged(value: String)`, `confirm()`, `confirmWithEimzo()`, `startReject()`, `onReasonChanged(value: String)`, `reject()`
- **Error cases:** `TwoFactorInvalid` (wrong/expired OTP), `Validation`, `Conflict`, `NoConnection`, `Timeout`, `Server`, `SignOutcome.AppMissing / Cancelled / Expired`
- **Offline behaviour:** Online required (OTP / E-IMZO verification is server-authoritative); retry reuses client UUID.
- **Roles:** `RESPONSIBLE_PERSON`, `DEPARTMENT_HEAD`, and any user receiving issued/transferred items
- **FT/NFT:** FT-5.3, FT-5.4, FT-14.2, NFT-4.3
- **API endpoints:** `GET /api/v1/acceptances/pending`, `POST /api/v1/acceptances/{issueId}/otp`, `POST /api/v1/acceptances/{issueId}/confirm`, `POST /api/v1/acceptances/{issueId}/reject`, `POST /api/v1/signing/challenges`, `GET /api/v1/signing/challenges/{challengeId}`

---

### 7. Transfer
- **ViewModel:** `IssueViewModel(MovementKind.TRANSFER)` (`scope.transfer()`) — **M3 / K3.2**
- **Status:** `implemented`
- **`UiState` (`data class IssueUiState` with `kind == MovementKind.TRANSFER`):**
  - Same structure as Issue (`IssueStep`: `SCAN_ITEM | SCAN_ROOM | PICK_RECIPIENT | CONFIRM | SENDING | DONE`), using `reason: String` instead of service letter basis (`!kind.basisRequired()`).
- **User actions:** Same as `IssueViewModel` plus `onReasonChanged(value: String)`.
- **Error cases:** `IssueNotice.NotInWarehouse` *(item status not `IN_USE`)*, `ExpectedItem`, `ExpectedRoom`, `Foreign`, `NoConnection`, `Validation`, `Conflict`, `Forbidden`, `Server`
- **Offline behaviour:** Online required; retry reuses client UUID. Recipient confirms via `AcceptanceViewModel`.
- **Roles:** `DEPARTMENT_HEAD`, `RESPONSIBLE_PERSON`, `WAREHOUSE_MANAGER`, `ADMIN`
- **FT/NFT:** FT-6.1, FT-6.2, FT-6.6
- **API endpoints:** `GET /api/v1/items/{id}`, `GET /api/v1/employees?q=...`, `POST /api/v1/transfers`

---

### 8. FaultReport
- **ViewModel:** `FaultReportViewModel` (`scope.faultReport()`) — **M3 / K3.3**
- **Status:** `implemented`
- **`UiState` (`data class FaultUiState`):**
  - **Loading:** `step == FaultStep.LOADING || step == FaultStep.SENDING`
  - **Content:** `step == FaultStep.FORM || step == FaultStep.DONE`, `item: ItemCard?`, `description: String`, `urgency: Urgency` (`LOW | NORMAL | HIGH | CRITICAL`), `photo: ByteArray?`, `receipt: FaultReceipt?`, `writtenOff: Boolean`, `canSend: Boolean`
  - **Empty:** `item == null && step == FaultStep.FORM`
  - **Error:** `error: AppError? != null` or `writtenOff == true` (FT-11.6)
- **User actions:** `start(itemId: String)`, `onDescriptionChanged(value: String)`, `onUrgencyChanged(value: Urgency)`, `onPhoto(jpeg: ByteArray?)`, `send()`
- **Error cases:** `NotFound`, `Validation`, `NoConnection`, `Timeout`, `Server`
- **Offline behaviour:** Online send with idempotent client UUID retry (future enhancement: outbox queuing with photo attachment).
- **Roles:** Any authenticated user (TZ §4.3: "Har qanday foydalanuvchi")
- **FT/NFT:** FT-7.1, FT-7.2, FT-7.3, FT-11.6, NFT-4.3 (≤ 3 taps)
- **API endpoints:** `GET /api/v1/items/{id}`, `POST /api/v1/faults`

---

### 9. MyProperty
- **ViewModel:** `MyPropertyViewModel` (`scope.myProperty()`) — **M3 / K3.4**
- **Status:** `implemented`
- **`UiState` (`data class MyPropertyUiState`):**
  - **Loading:** `loading == true`
  - **Content:** `all: List<ItemSummary>`, `visible: List<ItemSummary>`, `counts: List<StatusCount>`, `filter: AccountStatus?`, `query: String`, `pendingAcceptances: Int`
  - **Empty:** `!loading && visible.isEmpty()`
  - **Error:** `error: AppError? != null`
- **User actions:** `refresh()`, `onFilter(status: AccountStatus?)`, `onQuery(value: String)`
- **Error cases:** `NoConnection`, `Timeout`, `SessionExpired`, `DeviceRevoked`, `Server`
- **Offline behaviour:** Local filtering/search over loaded list; network required to refresh (pending count failure does not block showing items).
- **Roles:** All authenticated roles (primary for `RESPONSIBLE_PERSON`, `DEPARTMENT_HEAD`)
- **FT/NFT:** FT-14.1, FT-8.7
- **API endpoints:** `GET /api/v1/me/items`, `GET /api/v1/acceptances/pending`

---

### 10. ApprovalInbox
- **ViewModel:** `ApprovalsViewModel` (`scope.approvals()`) — **M3 / K3.4**
- **Status:** `implemented`
- **`UiState` (`data class ApprovalsUiState`):**
  - **Loading:** `loading == true` or `busyId != null`
  - **Content:** `items: List<Approval>`, `rejecting: Approval?`, `reason: String`, `busyId: String?`, `lastDone: Pair<Approval, Boolean>?`, `canReject: Boolean`
  - **Empty:** `!loading && items.isEmpty()`
  - **Error:** `error: AppError? != null`
- **User actions:** `refresh()`, `approve(a: Approval)` *(one tap)*, `startReject(a: Approval)`, `cancelReject()`, `onReason(value: String)`, `reject()`
- **Error cases:** `Conflict`, `Forbidden`, `Validation`, `NoConnection`, `Timeout`, `Server`
- **Offline behaviour:** Online required; each approval ID retains its client UUID across retries.
- **Roles:** `DEPARTMENT_HEAD`, `FINANCE`, `MANAGEMENT`, `ACCOUNTANT`, `ADMIN` (roles with approval authority in TZ §4.3)
- **FT/NFT:** FT-14.2, FT-2.4, FT-6.2, NFT-4.3
- **API endpoints:** `GET /api/v1/approvals`, `POST /api/v1/approvals/{id}/approve`, `POST /api/v1/approvals/{id}/reject`

---

### 11. GateCheck
- **ViewModel:** `GateViewModel` (`scope.gate()`) — **M3 / K3.5**
- **Status:** `implemented`
- **`UiState` (`data class GateUiState`):**
  - **Loading:** `checking == true`
  - **Content:** `verdict: GateVerdict?` (`Allowed(itemName, inventoryNumber, validUntil)` | `Denied(itemName, inventoryNumber, reason)`), `seq: Int`
  - **Empty (ready to scan):** `!checking && verdict == null && !foreignCode && error == null`
  - **Error:** `foreignCode == true` (FT-4.2) or `error: AppError? != null`
- **User actions:** `onCameraCode(text: String)`, `onHardwareScan(scan: RawScan)`, `onScan(text: String)`, `dismiss()`
- **Error cases:** `NoConnection` *(never trusts cache — guard falls back to paper permit)*, `Timeout`, `NotFound`, `Forbidden`, `Server`
- **Offline behaviour:** **Intentionally online-only** (permits change during the day and must not be trusted from stale cache).
- **Roles:** `SECURITY`, `ADMIN`
- **FT/NFT:** FT-6.5, FT-4.2, FT-14.4, NFT-4.5 (date `DD.MM.YYYY`)
- **API endpoints:** `GET /api/v1/gate/items/{itemId}`

---

### 12. Sessions / RoomList
- **ViewModel:** `CountingViewModel` (`scope.counting()`, steps `CountingStep.SESSIONS` and `CountingStep.ROOMS`) — **M4 / K4.1–K4.2**
- **Status:** `implemented`
- **`UiState` (`data class CountingUiState`):**
  - **Loading:** `loading == true` or `downloadingId != null`
  - **Content:** `step == SESSIONS` (`sessions: List<CountingSession>`) or `step == ROOMS` (`session: CountingSession?`, `rooms: List<RoomProgress>`), `pendingUploads: Long`, `syncing: Boolean`
  - **Empty:** `!loading && sessions.isEmpty()` or `rooms.isEmpty()`
  - **Error:** `error: AppError? != null`
- **User actions:** `refreshSessions()`, `openSession(session: CountingSession)`, `openSessionById(sessionId: String)`, `downloadAgain()`, `openRoom(roomId: String)`, `onCameraCode(text: String)` / `onHardwareScan(scan: RawScan)` *(scanning a room QR opens that room)*, `back()`
- **Error cases:** `NoConnection` *(only when no local sessions exist or downloading a new package)*, `NotFound`, `Forbidden`, `Server`
- **Offline behaviour:** Downloaded session packages (≥ 5 000 items, NFT-1.5) live in SQLDelight and survive app kill and device reboot (NFT-2.5). Local sessions always display when offline.
- **Roles:** `COMMISSION_MEMBER`, `ADMIN`
- **FT/NFT:** FT-9.1, FT-9.2, FT-9.5, FT-9.7, FT-13.9, NFT-1.5, NFT-2.5
- **API endpoints:** `GET /api/v1/counting/sessions`, `GET /api/v1/counting/sessions/{sessionId}/package`

---

### 13. RoomCount
- **ViewModel:** `CountingViewModel` (`scope.counting()`, step `CountingStep.ROOM`) — **M4 / K4.2**
- **Status:** `implemented`
- **`UiState` (`data class CountingUiState`):**
  - **Content:** `step == CountingStep.ROOM`, `sheet: RoomSheet?` (room + expected/counted lines), `lastScan: CountScanResult?` (`Marked(mark, title, inventoryNumber)` | `Duplicate(title)` | `Foreign` | `ScanRoomFirst`), `seq: Int`, `numberQuery: String`, `numberMatches: List<ExpectedItem>`, `editor: EntryEditor?`, `confirmFinish: Boolean`, `missingInRoom: Int`, `pendingUploads: Long`
  - **Empty:** `sheet?.lines.isNullOrEmpty()`
  - **Error:** `error: AppError? != null` or `CountScanResult.Foreign` / `Duplicate`
- **User actions:** `onCameraCode(text: String)`, `onHardwareScan(scan: RawScan)`, `onNumberQuery(value: String)`, `chooseByNumber(item: ExpectedItem)`, `edit(entry: CountEntry)`, `onCondition(value: TechCondition)`, `onComment(value: String)`, `onPhoto(jpeg: ByteArray?)`, `saveEditor()`, `closeEditor()`, `askFinishRoom()`, `cancelFinishRoom()`, `finishRoom()`, `back()`
- **Error cases:** `CountScanResult.Foreign`, `CountScanResult.Duplicate`, `CountScanResult.ScanRoomFirst`, `NotFound`
- **Offline behaviour:** **100% offline-first.** Every scan and room completion writes to SQLDelight + outbox with a client UUID immediately; UI never blocks on network (FT-14.5, NFT-2.5).
- **Roles:** `COMMISSION_MEMBER`, `ADMIN`
- **FT/NFT:** FT-9.5, FT-9.6, FT-9.7, FT-9.8, FT-9.10, FT-14.3, FT-14.4, FT-14.5, NFT-1.5, NFT-2.5
- **API endpoints:** Outbox batch upload via `POST /api/v1/sync/batch`

---

### 14. SyncStatus / Conflicts
#### 14a. SyncStatus (embedded in `CountingViewModel` + `SyncScheduler`)
- **ViewModel:** `CountingViewModel` (`scope.counting()`) — **M4 / K4.3**
- **Status:** `implemented`
- **`UiState` fields on `CountingUiState`:** `pendingUploads: Long` ("N waiting to send" badge), `syncing: Boolean`, `rejected: List<RejectedWrite>`, `conflictsSent: Int`
- **User actions:** `syncNow()`, `retryRejected(w: RejectedWrite)`, `discardRejected(w: RejectedWrite)` (plus `KoinIosKt.syncOutboxNow(completion:)` for iOS `BGProcessingTask`)
- **Offline behaviour:** Outbox persists in SQLDelight; `SyncScheduler` watches `Connectivity.online` and uploads in ordered batches with idempotency UUIDs on reconnect.
- **API endpoints:** `POST /api/v1/sync/batch`

#### 14b. Conflicts (Commission Chair resolution)
- **ViewModel:** `ConflictsViewModel` (`scope.conflicts()`) — **M4 / K4.3**
- **Status:** `implemented`
- **`UiState` (`data class ConflictsUiState`):**
  - **Loading:** `loading == true` or `busyId != null`
  - **Content:** `conflicts: List<SessionConflict>`, `busyId: String?`
  - **Empty:** `!loading && conflicts.isEmpty()`
  - **Error:** `error: AppError? != null`
- **User actions:** `load(sessionId: String)`, `choose(conflict: SessionConflict, optionId: String)`
- **Error cases:** `Conflict`, `Forbidden`, `NoConnection`, `Timeout`, `Server`
- **Offline behaviour:** Online required (server holds all commission members' conflicting records); resolution retries with the same client UUID.
- **Roles:** `COMMISSION_MEMBER` (commission chair), `ADMIN`
- **FT/NFT:** FT-9.7, FT-14.5
- **API endpoints:** `GET /api/v1/counting/sessions/{sessionId}/conflicts`, `POST /api/v1/counting/conflicts/{conflictId}/resolve`

---

### 15. WriteOff
- **ViewModel:** `WriteOffViewModel` (`scope.writeOff()`) — **M5 / K5.3**
- **Status:** `implemented`
- **`UiState` (`data class WriteOffUiState`):**
  - **Loading:** `step == WriteOffStep.LOADING || step == WriteOffStep.SENDING`
  - **Content:** `step == WriteOffStep.FORM || step == WriteOffStep.DONE`, `item: ItemCard?`, `reason: WriteOffReason?` (`UNUSABLE | OBSOLETE | LOST | STOLEN | INCIDENT`), `description: String`, `photoCount: Int` (0..3), `photoRequired: Boolean`, `canAddPhoto: Boolean`, `notAllowed: Boolean`, `applicationId: String?`, `canSend: Boolean`
  - **Empty:** `item == null && step == WriteOffStep.FORM`
  - **Error:** `error: AppError? != null` or `notAllowed == true`
- **User actions:** `start(itemId: String)`, `onReason(value: WriteOffReason)`, `onDescription(value: String)`, `addPhoto(jpeg: ByteArray)`, `removePhotos()`, `send()`
- **Error cases:** `Validation`, `Forbidden`, `Conflict`, `NoConnection`, `Timeout`, `Server`
- **Offline behaviour:** Online send with idempotent client UUID retry.
- **Roles:** `RESPONSIBLE_PERSON`, `DEPARTMENT_HEAD`, `ACCOUNTANT`, `ADMIN`
- **FT/NFT:** FT-11.1, FT-11.2, FT-11.6, TZ §6.3
- **API endpoints:** `GET /api/v1/items/{id}`, `POST /api/v1/write-offs`

---

### 16. RepairReturn
- **ViewModel:** `RepairReturnViewModel` *(not yet a standalone ViewModel; see note below)* — **M5 / K5.3**
- **Status:** `planned`
- **Planned `UiState` (`sealed class RepairReturnUiState`):**
  - **Loading:** `Loading`
  - **Content:** `Content(items: List<PendingRepairReturn>, selected: PendingRepairReturn?, confirming: Boolean)`
  - **Empty:** `Empty`
  - **Error:** `Error(error: AppError)`
- **Planned user actions:** `refresh()`, `select(repairId: String)`, `confirmReturn(repairId: String, conditionNote: String?)`, `reportStillFaulty(repairId: String, reason: String)`
- **Error cases:** `NotFound`, `Conflict`, `Forbidden`, `NoConnection`, `Timeout`, `Server`
- **Offline behaviour:** Online required (status transition `IN_REPAIR → IN_USE` must be confirmed with server; retry with client UUID).
- **Roles:** `RESPONSIBLE_PERSON` (confirms receipt of repaired item), `TECHNICIAN` (hands back from service), `DEPARTMENT_HEAD`
- **FT/NFT:** FT-7.7, FT-7.4, TZ §6.3
- **API endpoints:** `TBD - openapi.yaml` *(currently not separate from `GET /api/v1/acceptances/pending`; if the backend models repair-return confirmations as a `PendingAcceptance` type, iOS can reuse `AcceptanceViewModel` with zero extra screen work)*

---

## Appendix: Additional Implemented Supporting ViewModels

| Screen | ViewModel (`IosScreenScope`) | `UiState` | Milestone | Status |
| --- | --- | --- | --- | --- |
| App Root / Auth Gate | `RootViewModel` (`scope.root()`) | `SessionState` (`Checking \| LoggedOut(reason) \| LoggedIn(user)`) | M1 / K1.3 | `implemented` |
| Shell / Push Routing | `ShellViewModel` (`scope.shell()`) | `ShellUiState(destination: PushDestination?)` | M3 / K3.6 | `implemented` |
| Home Dashboard | `HomeViewModel` (`scope.home()`) | `HomeUiState` | M1 / K1.4 | `implemented` |
| Label Reprint | `ReprintViewModel` (`scope.reprint()`) | `ReprintUiState` | M5 / K5.2 | `implemented` |
| Profile / Settings | `ProfileViewModel` (`scope.profile()`) | `ProfileUiState` | M1 / K1.4 | `implemented` |
| Public QR Lookup | `PublicQrViewModel` (`scope.publicQr()`) | `PublicQrUiState` | M2 / FT-4.7 | `implemented` |

---

## Assumptions & Open Questions

1. **Sealed vs. `data class` `UiState`:** Most existing ViewModels use a `data class` `UiState` with a `step`/`stage`/`loading`/`error` field (already wired to `androidApp` and unit tests), while `ItemCardUiState` and `SessionState` are `sealed class`. Confirm with the iOS developer whether existing `data class` states are ergonomic enough in SwiftUI or if any specific screen should be refactored to a sealed `UiState` before M2/M3 iOS screens are built.
2. **RepairReturn (`FT-7.7`) API modeling:** `api/openapi.yaml` does not yet define a dedicated `/api/v1/repairs/{id}/confirm-return` endpoint. Confirm with the backend team whether repair returns will appear in `GET /api/v1/acceptances/pending` (reusing `AcceptanceViewModel`) or get dedicated endpoints.
3. **Room QR URL format:** Shared `QrParser` assumes `https://[domain]/r/{id}` for room plates (TZ §5.1 FT-1.2 does not fix the path prefix, only `https://[domain]/a/{id}` for items in FT-4.2). Confirm with backend/web before printing room plaques.
4. **Role-based tab layout (`MainTabsKt.tabsFor(roles:)`):** Current assumption is max 5 tabs (`Home`, `Scan`/`Gate`, `MyProperty`/`Counting`, `Tasks`, `Profile`). Confirm with designer/product for multi-role users (e.g. `SECURITY` + `COMMISSION_MEMBER`).
5. **FaultReport & WriteOff offline queuing:** Currently both submit online with idempotent client UUID retry. Confirm whether photo-bearing fault reports / write-offs also need offline SQLDelight outbox queuing or only counting (`FT-9.7`) and label reprints (`K5.2`).
