# Raqamli Inventar — Mobile (KMP + Android)

## Role
Act as a senior Kotlin Multiplatform engineer on the Raqamli Inventar team (TTPU asset
accounting + annual inventory via QR). This repo is the **mobile part only**: `shared/`
(KMP module for Android + iOS) and `androidApp/` (Jetpack Compose). It will later be merged
into the team monorepo under `mobile/` (`git subtree add --prefix=mobile`), so never
reference paths outside this repo. Backend (Spring Boot) and web (Next.js) are other people's.

## Sources of truth (read before planning a task)
- `docs/Inventarizatsiya_TZ.txt` — requirements (FT-x functional, NFT-x non-functional). PDF in `docs/`.
- `2_KMP_Developer_Plan (2).md` — architecture, milestones, task IDs (K1.1 … K7.3).
- `5_Containerization_Plan (2).md` — local backend via Docker, CI jobs.
- Figma: file key `aTxyqccHeit5KUx563mPn4`, page `2:3`. Mobile frames: `15:1050` Skanerlash,
  `15:1114` Xona sanog'i, `16:1184` Mening mulkim, `16:1298` Nosozlik xabari, `16:1364` QR ommaviy.

## Stack
Kotlin 2.4, Gradle Kotlin DSL + `gradle/libs.versions.toml`, AGP 9 (`com.android.kotlin.multiplatform.library`
for `shared`), Koin, Napier, kotlinx.coroutines/Flow, JetBrains lifecycle ViewModel (KMP).
Ktor 3 (OkHttp/Darwin), kotlinx.serialization, multiplatform-settings (iOS Keychain), AppCompat (per-app language).
Coming in later tasks: kotlinx.datetime, SQLDelight + SQLCipher,
multiplatform-settings, SKIE, CameraX + ML Kit, WorkManager, FCM.
minSdk 29 (Android 10+, TZ §9.2), compile/target SDK 37. JDK 21 toolchain, bytecode JVM 11.

## Module rules
- `shared/commonMain` has **no Android or iOS imports**. Hardware sits behind interfaces in
  `platform/` (Scanner, LabelPrinter, SecureStore, Haptics, Signer) with `actual`s per platform.
- **Clean Architecture + MVVM** (see `docs/architecture.md`, enforced by `ArchitectureTest`): `domain/` (models, rules, repository interfaces) ← `data/` (`remote/` Ktor+DTOs, `local/`, `repository/` impls) ; `presentation/` (ViewModels) depends on domain only. Also `core/ platform/ di/`.
- One ViewModel per screen in `presentation/<screen>/`, exposing **one `StateFlow<UiState>`** plus plain
  action functions. No generics on public types (Swift interop).
- Every write goes to the **outbox** first, with a client UUID (idempotency key). UI never waits on network for a scan.
- Item account status changes only through documented transitions (TZ §6.3):
  `Omborda → Yo'lda → Foydalanishda ↔ Vaqtincha tashqarida`, `Foydalanishda ↔ Ta'mirda`,
  `Foydalanishda ↔ Qidiruvda`, `→ Hisobdan chiqarishga tavsiya etilgan → Hisobdan chiqarilgan` (final),
  `Yo'lda → Omborda` (rad etildi), `Foydalanishda → Omborda` (qaytarildi).
- QR content is only `https://[domain]/a/{id}`; reject anything else (FT-4.2).

## UI
- Theme tokens live in `androidApp/.../ui/theme/Tokens.kt` (names = Figma variables). Never hard-code colours in screens.
- Font: Geist (bundled, OFL). Inventory numbers use `InventoryNumberStyle` (Geist Mono).
- `ThemeContrastTest` must pass; Figma dark `Text/Error` failed AA and is overridden.

## UX rules
- Strings in uz (Latin), ru, en (NFT-4.1). Dates `DD.MM.YYYY`, money `12 000 000 so'm` (NFT-4.5).
- Main actions (scan, confirm, fault report) in ≤ 3 taps (NFT-4.3). WCAG 2.1 AA contrast (NFT-4.4).
- Scan → card < 2 s on 4G (NFT-1.1); offline list ≥ 5 000 items, survives reboot (NFT-1.5, 2.5).

## Commands
```
./gradlew :androidApp:assembleDebug      # build APK
./gradlew :shared:testAndroidHostTest    # shared unit tests (JVM)
./gradlew :androidApp:testDebugUnitTest  # Android JVM tests (theme contrast)
./gradlew :androidApp:lintDebug          # must stay at 0 issues
docker compose -f tools/mock-api/docker-compose.yml up -d   # Prism mock on :4010
./gradlew build                          # everything buildable on this OS (iOS targets skipped on Windows)
```

## Workflow (every task)
1. **Ask** only questions whose answer changes the work; state defaults for the rest.
2. **Do** the task scoped to its plan ID (e.g. K1.2). Branch `feature/K1.2-network`.
3. **Validate** — end with a "Validation" block: commands run, output, pass/fail, which FT/NFT/K-task it covers.
4. **Learn** — save corrections and non-obvious facts to memory.

## Definition of done
- [ ] `commonTest` covers shared logic (Turbine for ViewModels, Ktor MockEngine for network); ≥ 70 % of `commonMain`
- [ ] No platform imports in `commonMain`
- [ ] Compose screen has a UI test for the main path
- [ ] Strings in uz/ru/en; date/money formats per NFT-4.5
- [ ] Works offline where the TZ requires it
- [ ] Business logic explained in comments (why, with FT/NFT reference)

## Code style example
```kotlin
// FT-8.1: scanning a QR opens the item card within the user's rights.
class ItemCardViewModel(private val items: ItemRepository) : ViewModel() {
    private val _state = MutableStateFlow<ItemCardUiState>(ItemCardUiState.Loading)
    val state: StateFlow<ItemCardUiState> = _state.asStateFlow()

    fun load(id: String) {
        viewModelScope.launch {
            _state.value = items.card(id).fold(
                onSuccess = { ItemCardUiState.Loaded(it) },
                onFailure = { ItemCardUiState.Error(it.toAppError()) },
            )
        }
    }
}
```
