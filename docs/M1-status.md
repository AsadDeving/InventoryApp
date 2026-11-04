# Milestone 1 (Foundation): status and decision log

Last updated: 04.11.2026 · Scope: mobile repo (`shared/` + `androidApp/`) · Plan tasks K1.1–K1.4

## 1. Where we are

| Task | Status | Pushed to GitHub? |
|---|---|---|
| K1.1 Project setup (KMP skeleton, CI) | Done; PR #1 CI green (android + ios) | Yes, but with the wrong author email (see §5) |
| K1.2 Network layer | Done locally, tests pass | No |
| K1.3 Login and session | Done locally, tests pass | No |
| K1.4 Android app shell | Done locally, tests pass | No |

Local branches are stacked, each one built on the previous:

```
main ── feature/K1.1-project-setup ── feature/K1.2-network ── feature/K1.3-login ── feature/K1.4-android-shell
```

**K1.1's "done when" is not met yet.** It requires the iOS developer to open a SwiftUI screen that calls Kotlin, which needs the pushed XCFramework and an `iosApp/` (owned by the iOS developer).

## 2. What was confirmed (by the project owner)

| Date | Question | Answer |
|---|---|---|
| 04.11.2026 | What does this repo contain? | Mobile part only. It will be merged into the team monorepo later. |
| 04.11.2026 | Dependency injection | Koin |
| 04.11.2026 | Code hosting and CI | GitHub (private repo `AsadDeving/InventoryApp`), GitHub Actions |
| 04.11.2026 | Working style | Every task: ask → do → validate with evidence → record lessons |
| 04.11.2026 | Commit and push | Allowed to this repo |
| 04.11.2026 | Remove AkengKuchaydi from repos | Requested; see §5 |

Fixed by the TZ and plans (not decisions): minSdk 29 (TZ §9.2: Android 10+), Kotlin Multiplatform + Compose, uz/ru/en (NFT-4.1).

## 3. Decisions made during implementation (not yet confirmed)

Each one can be changed. The "Where" column shows the file to edit.

| # | Decision | Why | Where |
|---|---|---|---|
| D1 | Package / app ID `uz.ttpu.inventar` | Customer is TTPU; Uzbek domain convention | `androidApp/build.gradle.kts` |
| D2 | `shared/` and `androidApp/` at the repo root, not under `mobile/` | Later `git subtree add --prefix=mobile` puts them under `mobile/` with history kept | repo layout |
| D3 | AGP 9.1.1, Kotlin 2.4.20, Gradle 9.5.1 | Same versions as a working local KMP project (`../PortfolioAndroid`) | `gradle/libs.versions.toml` |
| D4 | **Draft `api/openapi.yaml` written by the mobile team** | Backend contract is due in week 3; the app needs something to run against now (Prism mock) | `api/openapi.yaml` |
| D5 | Hand-written Ktor client instead of OpenAPI Generator | Our draft spec will change; generation gets added when the backend's real spec arrives, behind the same `AuthApi` | `shared/.../network/AuthApi.kt` |
| D6 | Errors: problem+json with an extra `code` field → sealed `AppError`; messages in shared code | Android and iOS show identical wording; the stable code survives text changes | `core/AppError.kt`, `core/i18n/ErrorMessages.kt` |
| D7 | Keystore AES-GCM ourselves instead of `EncryptedSharedPreferences` | androidx.security-crypto is deprecated | `KeystoreSecureStore.kt` |
| D8 | Offline start trusts the cached profile | Counting happens in rooms without Wi-Fi (FT-9.7) | `SessionRepository.restore()` |
| D9 | Device registered once per install; revoked device wipes all local data | NFT-3.8 | `SessionRepository` |
| D10 | Inactivity timeout uses a monotonic clock; the value comes from the server (default 30 min) | NFT-3.6; changing the phone's clock can't extend a session | `InactivityTimer.kt` |
| D11 | **Tabs by role:** everyone gets Asosiy · Skaner · Mulkim · Vazifalar · Profil; commission member gets Sanoq instead of Mulkim; security-only gets Darvoza instead of Skaner | Figma shows only the default set; the TZ needs counting (FT-9.5) and the gate check (FT-6.5) within 3 taps | `feature/shell/MainTabs.kt` |
| D12 | Geist and Geist Mono bundled as font files | Same look on cheap phones without Google Play fonts; OFL licence allows bundling | `res/font/` |
| D13 | **Dark error colour `#F97066` instead of Figma's `#D92D20`** | Figma's value is 3.7:1 on the dark background, which fails WCAG AA (NFT-4.4). The designer should update the token. | `ui/theme/Tokens.kt` |
| D14 | Backups disabled (cloud and device transfer) | Tokens and the offline database must not leave the phone | `res/xml/*backup*`, manifest |
| D15 | Plain HTTP allowed only in debug builds, only for `10.0.2.2` and `localhost` | Local Prism mock; release stays TLS-only (NFT-3.3) | `src/debug/` |
| D16 | Release API URL `https://inventar.ttpu.uz/` | **Placeholder.** Confirm with the backend developer. | `androidApp/build.gradle.kts` |
| D17 | Tab icons are simple hand-made vectors | Material icon artifacts are deprecated; replace with the designer's icons | `res/drawable/ic_tab_*` |

## 4. What failed and how it was fixed

| # | What failed | Cause | Fix | Status |
|---|---|---|---|---|
| F1 | Figma: "no edit access" on the original file | Account has a View seat; the MCP needs edit access | Duplicated the file to drafts (`aTxyqccHeit5KUx563mPn4`) | Fixed |
| F2 | Figma `create_session`: "upstream … overflow" | Figma server error | Read-only calls work without a session | Worked around |
| F3 | Gradle: "Malformed \uxxxx encoding" | Backslashes in the `local.properties` SDK path | Forward slashes (`C:/Users/...`) | Fixed |
| F4 | CI would fail with "Permission denied" | `gradlew` committed from Windows without the executable bit | `chmod +x` in git + `.gitattributes` (LF for `gradlew`) | Fixed before CI ran |
| F5 | Compile error on the URL check | Ktor `URLBuilder` has no `encodedPath` | Used `encodedPathSegments` | Fixed |
| F6 | Test: session didn't end after a token-refresh failure | Event sent before anyone was listening was lost (SharedFlow without buffer) | `Channel(CONFLATED)`: the event waits until it's collected. **This was a real bug, not a test problem.** | Fixed |
| F7 | Resource merge: "Invalid unicode escape" | Unescaped `'` in Uzbek strings (o'zbek, bo'lim) | Escaped as `\'` | Fixed |
| F8 | Compile error "Unclosed comment" | The text `spacing/*` inside a KDoc opened a nested comment | Reworded the comment | Fixed |
| F9 | `ThemeContrastTest` failed for dark error text | Figma token fails WCAG AA (see D13) | Lighter red; the test now guards it | Fixed in code, **designer to confirm** |
| F10 | Force-push to GitHub denied | Safety rule: rewriting published history needs explicit approval | Waiting for approval (§5) | **Blocked** |
| F11 | No UI tests run, app not launched | No emulator or phone on the dev PC | Create an emulator in Android Studio Device Manager | **Open** |
| F12 | New iOS code not compiled | iOS builds need macOS; runs on the CI `ios` job after push | Push (depends on F10) | **Open** |

## 5. GitHub author problem and why a force-push is needed

**What is going on.** GitHub decides who authored a commit by its **email**, not by who pushed it. The email `ismoilovasadullo33@gmail.com` is registered on a second account, **AkengKuchaydi**, so commits made with it appear as AkengKuchaydi's even though AsadDeving pushed them.

Checked on 04.11.2026:

- AkengKuchaydi is **not** a collaborator on any of the 38 AsadDeving repos and not a member of the `ttpu`, `ttpu-spm` or `bepro-aiml` orgs.
- It is not saved in this PC's credentials; the only stored login is AsadDeving.
- Commits attributed to it: InventoryApp 1, portfolio-ai-agent 6, vinetka 3.

**What was done.** This repo now commits as `Asadullo Ismoilov <203961948+AsadDeving@users.noreply.github.com>`. The local history was rewritten so every commit has that email.

**Why a force-push.** A commit's email is part of its ID (hash). Changing the email creates new commits with new IDs:

```
GitHub now:   aa1d4b1 (gmail) ── d471bae ── … ── 1306df1      ← shows AkengKuchaydi
Local now:    e0f1f9a (noreply) ── d4bf41e ── … ── 85f1dc6    ← shows AsadDeving
```

GitHub only accepts a normal push that **adds** commits on top of what it has. Replacing commits needs `git push --force-with-lease`. `--with-lease` refuses to overwrite if someone else pushed in the meantime. It is safe here because:

- the repo is private, created on 04.11.2026, and only we have pushed to it;
- the only things that reference the old commits are PR #1 and its CI run (CI reruns on the new commits).

**What it does not fix.** Old commits in portfolio-ai-agent and vinetka. A force-push there would rewrite older, possibly shared history, so it was not done. The clean fix for **all** repos without rewriting anything is done in GitHub settings, by the owner:

1. AkengKuchaydi → Settings → Emails → remove the gmail (or delete the account).
2. AsadDeving → Settings → Emails → add and verify the gmail.

Afterwards every past commit with that email shows as AsadDeving. The force-push of InventoryApp then only matters if the gmail stays on AkengKuchaydi.

## 6. Test evidence (local, Windows, 04.11.2026)

| Command | Result |
|---|---|
| `./gradlew :shared:testAndroidHostTest` | 34 tests, 0 failures |
| `./gradlew :androidApp:testDebugUnitTest` | 2 tests (WCAG contrast), 0 failures |
| `./gradlew :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:assembleDebugAndroidTest` | Build successful |
| `./gradlew :androidApp:lintDebug` | 0 issues |
| `npx @stoplight/spectral-cli lint api/openapi.yaml` | 0 errors, 13 documentation warnings |
| `actionlint .github/workflows/mobile.yml` | OK |
| Not run | Device UI tests (F11), iOS compile (F12), coverage % (no coverage tool yet; DoD asks ≥70 %) |

## 7. Next steps

1. Owner approves the force-push, then: push `main` and K1.1, push the K1.2–K1.4 branches, open their PRs, and check CI (including iOS).
2. Owner moves the gmail from AkengKuchaydi to AsadDeving.
3. Confirm D11 (tabs by role), D13 (dark error colour) and D16 (production URL).
4. Create an Android emulator; run `connectedDebugAndroidTest` and the app against the Prism mock.
5. Add a coverage tool (Kover) to measure the 70 % target.
6. Start M2: scanner abstraction (K2.1).
