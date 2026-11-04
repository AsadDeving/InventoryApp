# Milestone 4 (Inventory): status and decision log

Last updated: 05.11.2026 · Plan tasks K4.1–K4.5 · Same format as `docs/M3-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K4.1 Offline database (NFT-1.5, 2.5) | Done; local tests pass | #19 (stacked on #18) |
| K4.2 Counting flow (FT-9.5, 9.6) | — | — |
| K4.3 Sync engine (FT-9.7, FT-14.5) | — | — |
| K4.4 Session notifications (FT-13.8, 13.9) | — | — |
| K4.5 Publish M4 view models for iOS | — | — |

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

## 4. Validation evidence

- `OfflineDatabaseTest` (JVM, real SQLite file): 5 500 items downloaded in ~0.4 s; driver closed and reopened ("app killed / phone rebooted"): rooms, counted result and unsent outbox row all still there. Number lookup 6 ms, a 110-item room sheet 26 ms (K6.3 budget: 300 ms).
- `CountingRepositoryTest`: download, green/yellow marks, data + outbox written together, replacement of unsent writes, room finish.
