# Milestone 6 (Hardening): status and decision log

Last updated: 05.11.2026 · Plan tasks K6.1–K6.4 · Same format as `docs/M5-status.md`

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K6.1 Mobile security (NFT-3.x) | Done; local tests pass. Pins not set yet (no production certificate) | #27 (stacked on #26) |
| K6.2 Field tests | Plan and checklist ready (`docs/field-test-plan.md`); needs people, phones, printer, scanners on site | — |
| K6.3 Performance | — | — |
| K6.4 Guides (§13) | — | — |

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
