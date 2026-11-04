# Milestone 4 (Inventory): status and decision log

Last updated: 05.11.2026 · Plan tasks K4.1–K4.5 · Same format as `docs/M3-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K4.1 Offline database (NFT-1.5, 2.5) | Done; local tests pass | #19 (stacked on #18) |
| K4.2 Counting flow (FT-9.5, 9.6) | Done; local tests pass | #20 (stacked on #19) |
| K4.3 Sync engine (FT-9.7, FT-14.5) | Done; local tests pass | #21 (stacked on #20) |
| K4.4 Session notifications (FT-13.8, 13.9) | Done; local tests pass | #22 (stacked on #21) |
| K4.5 Publish M4 view models for iOS | Done; iOS compile verified on macOS CI | #23 (stacked on #22) |

## 2. Data model (SQLDelight, `shared/src/commonMain/sqldelight/.../Inventar.sq`)

```
counting_session ─┬─< room ─┬─< expected_item          (downloaded package, FT-9.5)
                  │         └─< count_result           (what this phone counted; itemKey = item ID or "code:<raw>")
                  └─────────────────────────────────── outbox (seq, clientId UNIQUE, dedupeKey UNIQUE, type, JSON payload, state)
```

Every counting write runs **one transaction**: `count_result` row + `outbox` row. A scan is never saved without being queued, or queued without being saved.

## 3. Decisions (not yet confirmed)

### K4.1

| # | Decision | Why | Where |
|---|---|---|---|
| D81 | SQLDelight 2.1.0 with the AGP KMP library plugin; schema history kept in `sqldelight/databases`, `verifyMigrations = true` | Plan stack; NFT-2.5 means data must also survive app *updates* | `shared/build.gradle.kts` |
| D82 | Android DB is **SQLCipher-encrypted** from day one (sqlcipher-android 4.6.1); random 256-bit key in the Keystore-backed SecureStore. If the key is gone (revoked device wiped the store), the old file is deleted and a fresh DB starts | K6.1 asks for it; doing it now avoids a data migration later. NFT-3.8 wipe becomes "forget the key" | `androidMain/.../AndroidDatabase.kt` |
| D83 | iOS uses native SQLite with iOS Data Protection; SQLCipher on iOS is left to the iOS developer (K6.1) | SQLCipher for iOS needs a CocoaPod/SPM link step that can't be verified from Windows | `iosMain/.../IosDatabase.kt` |
| D84 | Re-downloading a package replaces rooms and expected items but **keeps counted results** | A member may refresh the list mid-count; their work must not disappear | `CountingRepositoryImpl.download` |
| D85 | A newer write for the same thing (same `dedupeKey`, e.g. condition changed) replaces the unsent older outbox row with a new client UUID | Uploads only the latest state; the old UUID was never accepted, so idempotency still holds | `Inventar.sq` `enqueue` |
| D86 | Number search (FT-9.6) needs ≥ 3 characters and matches exact inventory/serial number or the end of the inventory number | Labels are often damaged at the start; short input would match half the building | `CountingRepositoryImpl.findByNumber` |
| D87 | The release APK grew from 27.8 MB to ~50 MB (SQLCipher native libraries for 4 ABIs + Firebase). Play delivers an App Bundle split per ABI, so a phone downloads one ABI | Cheap phones (TZ §14.2): ship AAB, not the universal APK | `androidApp` |

### K4.2

| # | Decision | Why | Where |
|---|---|---|---|
| D88 | One `CountingViewModel` drives sessions → rooms → room (one StateFlow) | One screen flow, one back stack; iOS gets one object to bind | `presentation/counting` |
| D89 | A scan records the item at once with condition **"soz"**; tapping the line changes condition, comment, photo | Most items are fine: one scan = one action keeps the count fast (NFT-4.3); FT-9.5 still gets condition per item | `CountingViewModel.countItem` |
| D90 | Scanning a room plate opens that room (also mid-count); scanning an item before any room asks for the plate | FT-9.5: the room QR opens its list; an item without a room context can't be marked green/yellow | `CountingViewModel.handle` |
| D91 | Same item again in the same room → warning, not counted twice; found in another room later → the latest room wins | FT-14.4; an item carried between rooms during the count ends where it was last seen | `countItem` |
| D92 | "Finish room" shows how many expected items are missing; missing items are not uploaded one by one, the server derives them from the expected list | FT-9.10 "Qidiruvda" is decided server-side from the session data | `finishRoom` |
| D93 | Downloaded sessions stay listed offline even if the server list can't load | The member opens the app in a basement | `refreshSessions` |

### K4.3

| # | Decision | Why | Where |
|---|---|---|---|
| D94 | `POST /sync/batch` with operations `{clientId, type, payload}` in outbox order, 50 per batch; per-row answer ACCEPTED / DUPLICATE / CONFLICT / REJECTED | FT-9.7 batch + idempotency; DUPLICATE = already applied before (safe retry) | `SyncRepositoryImpl` |
| D95 | CONFLICT counts as delivered: the server keeps both members' versions and the **chair** resolves them online (`GET /counting/sessions/{id}/conflicts`, `POST /counting/conflicts/{id}/resolve`); the member sees "N records differ: the chair decides" | FT-9.7 says the chair resolves, and the second member's phone usually isn't the chair's | `ConflictsViewModel`, `ConflictsScreen` |
| D96 | REJECTED rows stay on the phone with the server's message; the user retries (same UUID) or discards | Validation problems must not be dropped silently, nor block the queue | `OutboxRepositoryImpl` |
| D97 | A row without an answer stops the pass after that batch | Keeps upload order for later rows | `SyncRepositoryImpl` |
| D98 | Triggers: shared `SyncScheduler` (logged in + online + outbox not empty, 1.5 s debounce, back-off 5 s → 15 s → 1 min → 5 min) and Android **WorkManager** every 15 min with a network constraint (survives reboot). A mutex prevents double upload | FT-14.5 "sent when the connection is back"; works with the app closed | `domain/sync/SyncScheduler.kt`, `android/sync/AndroidSync.kt` |
| D99 | Connectivity is a platform interface; Android uses `NET_CAPABILITY_VALIDATED` (real internet, not just Wi-Fi association). iOS defaults to "assume online" with back-off until the iOS developer plugs NWPathMonitor | Captive Wi-Fi in dormitories would otherwise trigger useless uploads | `platform/Connectivity.kt` |

### K4.4

| # | Decision | Why | Where |
|---|---|---|---|
| D100 | FT-13.9 "session opened, rooms assigned" (`SESSION_OPENED` + `sessionId`) switches to the Counting tab and opens the session, downloading the package first if needed; unknown session → "not found" | One tap from the notification to counting (NFT-4.3) | `CountingViewModel.openSessionById`, `MainShell` |
| D101 | FT-13.8 "item went to Qidiruvda" (`ITEM_SEARCHING` + `itemId`) opens the item card over the current tab, on the critical channel | The MJSh, head and security see which item is being searched for; TZ §5.13 says it can't be muted (D78) | `PushRouter`, `MainShell.PushItemCard` |

### K4.5

| # | Decision | Why | Where |
|---|---|---|---|
| D102 | `initKoinIos` gets an overload with a `Connectivity` (Swift NWPathMonitor); the old 4-argument call still works and assumes online | Existing iOS code keeps compiling; uploads start on reconnect once the iOS dev plugs it in | `KoinIos.kt` |
| D103 | `syncOutboxNow(completion)` for an iOS `BGProcessingTask` | iOS has no WorkManager; the same `SyncRepository` runs | `KoinIos.kt`, `docs/ios-integration.md` |

## 4. Validation evidence

- `OfflineDatabaseTest` (JVM, real SQLite file): 5 500 items downloaded in ~0.4 s; driver closed and reopened ("app killed / phone rebooted"): rooms, counted result and unsent outbox row all still there. Number lookup 6 ms, a 110-item room sheet 26 ms (K6.3 budget: 300 ms).
- `CountingRepositoryTest`: download, green/yellow marks, data + outbox written together, replacement of unsent writes, room finish.
- `CountingViewModelTest`: full room count **with the network off** after download (room plate, green, yellow other-room, yellow unknown, foreign QR, number search, duplicate warning, condition/comment/photo edit, finish room); downloaded session listed offline.
- `CountingViewModelTest.sessionOpenedNotificationDownloadsAndOpensIt`, `PushRouterTest` (K4.4 routing).
- `SyncTest`: order across batches, ACCEPTED/DUPLICATE/CONFLICT/REJECTED handling, retry/discard, nothing lost offline, unanswered row, scheduler uploads 3 queued rows ~1.5 s after the network returns.
