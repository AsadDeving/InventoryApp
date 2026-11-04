# Milestone 6 (Hardening): status and decision log

Last updated: 05.11.2026 · Plan tasks K6.1–K6.4 · Same format as `docs/M5-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K6.1 Mobile security (NFT-3.x) | Done; local tests pass. Pins not set yet (no production certificate) | #27 (stacked on #26) |
| K6.2 Field tests | Plan with 17 cases ready (`docs/field-test-plan.md`); **not run** — needs people, a cheap Android 10 phone, 3 scanner types and the printer on site | #29 (stacked on #28) |
| K6.3 Performance | Done on JVM (numbers below); on-phone timing runs with `connectedDebugAndroidTest` | #28 (stacked on #27) |
| K6.4 Guides (§13) | Uzbek (Latin) Markdown sources done: role-based user guide + one-page MJSh cheat sheet. PDF/DOCX export and screenshots pending | #29 |

## 2. Security checklist (K6.1)

| Requirement | How | Evidence |
|---|---|---|
| Data at rest encrypted | Android DB = SQLCipher, random 256-bit key in Keystore-backed SecureStore (D82); tokens and profile in SecureStore (K1.3) | `AndroidDatabase.kt`, `KeystoreSecureStore.kt` |
| Certificate pinning (NFT-3.3) | OkHttp `CertificatePinner` / Darwin `CertificatePinner` for the API host when pins are configured | `PlatformEngine.*.kt`, `ApiConfig.certificatePins` |
| No tokens / personal data in logs | HTTP log = method, URL, status only, `Authorization` sanitized; **off in release**; Napier has no logger in release | `NoSecretsInLogsTest` (password, tokens, full name absent) |
| Wipe on revoke (NFT-3.8) | `DEVICE_REVOKED` → offline DB wiped + SecureStore cleared (incl. DB key, device ID) | `SessionRepositoryTest.revokedDeviceWipesEverything` |
| Shared phones | A different user logging in wipes the previous user's offline data | `SessionRepositoryTest.anotherUserOnTheSamePhone…` |
| Cleartext | Release: Android default (no cleartext, targetSdk 37); debug only allows the laptop mock | `src/debug/res/xml/network_security_config.xml` |
| Backups | `allowBackup=false`; data-extraction rules exclude everything | `AndroidManifest.xml` |

## 3. Decisions (not yet confirmed)

| # | Decision | Why | Where |
|---|---|---|---|
| D119 | Pins come from the Gradle property / CI secret `certPins` (comma-separated `sha256/…`), release only; empty = no pinning. Give **two** pins (current key + backup key) | The production certificate doesn't exist yet; a single pin would brick every phone at renewal | `androidApp/build.gradle.kts` |
| D120 | HTTP logging is a config flag (`ApiConfig.logHttp`), true only for debug builds | K6.1 "no tokens or personal data in logs"; URLs contain item IDs, harmless in debug but not needed in release | `HttpClientFactory.kt` |
| D121 | `SessionRepositoryImpl` gets a `wipeLocalData` hook (DI passes `LocalDatabase.wipe`): on revoke, and when a **different user** logs in | NFT-3.8; phones may be shared within a department; the same user keeps unsent counts across logout | `SessionRepositoryImpl` |
| D122 | Password managers (e.g. Samsung Pass) stay allowed on the password field | A saved strong password is safer than a short typed one; the 2FA code is never saved (one-time) | Device-test note "Samsung Pass" |

## 4. Performance (K6.3)

| Budget | Measured (JVM, laptop) | Test |
|---|---|---|
| Scan → beep/vibration < 300 ms with 5 500 items on disk | p50 12.6 ms · p95 58 ms · max 68.5 ms (lookup + green/yellow + DB write + outbox write) | `ScanLatencyTest` |
| Number lookup (FT-9.6) | 6 ms | `OfflineDatabaseTest` |
| 110-item room sheet | 26 ms | `OfflineDatabaseTest` |
| 5 000-item download into the DB | ~0.4 s | `OfflineDatabaseTest` |
| 5 000-item list renders lazily and scrolls to the end | asserted < 5 s on device; logged with tag `K6.3` | `LargeListTest` (androidTest) |

| # | Decision | Why |
|---|---|---|
| D123 | All long lists are `LazyColumn` with stable keys; filtering for "Mening mulkim" is done once per change in the ViewModel, not in composition | Smooth scrolling with 5 000 rows (plan K6.3) |
| D124 | Scan handling does one indexed lookup by primary key + one transaction; nothing waits on the network | Keeps the 300 ms feedback budget on cheap phones; the JVM p95 leaves ~5× headroom |
| D125 | No Baseline Profile yet | Needs a real device run to generate; add before the Play release (K7.2) if cold start on an Android 10 phone is > 1.5 s |

## 5. Guides (K6.4)

| File | For | TZ |
|---|---|---|
| `docs/guides/mobil-qollanma-android.md` | All mobile roles, one section each (MJSh, commission, chair, warehouse, security) | §13 "har bir rol uchun alohida", §12.3 |
| `docs/guides/mjsh-eslatma.md` | One-page cheat sheet for responsible persons | §12.3 "bir sahifalik eslatma" |

| # | Decision | Why |
|---|---|---|
| D126 | Guides are written in **Uzbek (Latin)** as Markdown in the repo; PDF and DOCX are generated at hand-over (`pandoc file.md -o file.docx`, then export PDF) | TZ §13 requires uz-Latin, PDF + editable DOCX; Markdown keeps them reviewable in PRs and in sync with the app |
| D127 | Screenshots are added after the field test on real data (K6.2), not from the Prism mock | Mock data shows placeholder values ("string", 2019 dates) that would confuse users |
