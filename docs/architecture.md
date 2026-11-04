# Architecture: Clean Architecture + MVVM (KMP)

Introduced 05.11.2026. The rules are enforced by `shared/src/androidHostTest/.../ArchitectureTest.kt`, which runs with every `:shared:testAndroidHostTest` and in CI.

```
                ┌──────────────────────── shared (Kotlin Multiplatform) ────────────────────────┐
 androidApp     │  presentation            domain                         data                   │
 (Compose UI)   │  ViewModels  ─────────▶  models, rules,      ◀───────   repositories impl      │
 iosApp         │  StateFlow<UiState>      repository          implements  remote (Ktor, DTOs)    │
 (SwiftUI)      │                          interfaces                      local (Keystore/Keychain)│
   │            │                                                                                 │
   └──────────▶ │  di (Koin) wires data implementations to domain interfaces                     │
                │  platform: expect/interfaces (SecureStore, ScanFeedback, Platform, engine)      │
                │  core: AppError, i18n, formatters (used by every layer)                         │
                └─────────────────────────────────────────────────────────────────────────────────┘
```

## Layers and rules

| Layer | Package | Contains | May import | Must not import |
|---|---|---|---|---|
| **domain** | `uz.ttpu.inventar.domain` | Models (`ItemCard`, `User`, `Role`, `AccountStatus`…), pure business rules (`QrParser`, `ScanSession`, `LabelVerifier`, `InitialLabelingSession`, `InactivityTimer`), **repository interfaces** | `core`, `platform` interfaces, kotlinx (coroutines, serialization annotations) | `data`, `presentation`, `di`, Ktor |
| **data** | `uz.ttpu.inventar.data` | `remote/` (Ktor client, `*Api`, DTOs, error mapping), `local/` (encrypted stores), `repository/` (`*RepositoryImpl`, DTO ↔ domain mapping) | `domain`, `core`, `platform`, Ktor | `presentation`, `di` |
| **presentation** | `uz.ttpu.inventar.presentation` | One ViewModel per screen exposing one `StateFlow<UiState>` plus action functions (MVVM) | `domain`, `core`, `platform` | `data`, `di`, Ktor |
| **UI** | `androidApp/.../ui`, `iosApp/` | Compose / SwiftUI screens. Route = wiring, Screen = pure UI | presentation, domain models | data |

`di/` is the only place that knows about every layer: `networkModule` binds `*RepositoryImpl` to the domain interfaces, and `sharedModule` creates ViewModels with those interfaces.

## Repositories

| Domain interface | Data implementation | Used by |
|---|---|---|
| `SessionRepository` | `SessionRepositoryImpl` (AuthApi, SecureStore, device registration, inactivity) | Root, Login |
| `ItemRepository` | `ItemRepositoryImpl` (ItemApi + 20-card cache) | ItemCard, Issue, InitialLabeling |
| `LabelRepository` | `LabelRepositoryImpl` (LabelApi) | LabelVerification |
| `InitialLabelingRepository` | `InitialLabelingRepositoryImpl` (InitialLabelingApi) | InitialLabeling |
| `MovementRepository` | `MovementRepositoryImpl` (MovementApi) | Issue, Acceptance |
| `InitialLabelingDraftStore` | `SecureInitialLabelingDraftStore` (data/local) | InitialLabeling |

## Decisions

- **D54: no separate use-case classes yet.** Business rules live in pure domain services (`QrParser`, `ScanSession`, `LabelVerifier`, `InitialLabelingSession`, `IssueBasis`). ViewModels call them plus repository interfaces. A use case is added when one operation spans several repositories (likely candidates: counting sync K4.3, transfers K3.2). This avoids pass-through classes that only forward a call.
- **D55:** DTOs never leave `data`. Where the wire shape equals the domain model (`ItemCard`, `ItemSummary`), the domain model is deserialized directly. When the backend's contract diverges, add a DTO and a mapper in `data/repository`; domain and presentation stay unchanged.
- **D56:** `Throwable.asAppError()` moved to `core`. Every data call returns `Result` whose failure is an `AppException(AppError)`, so the layers above never see HTTP or Ktor types.

## How to add a feature (checklist)

1. **domain:** models + repository interface (+ pure rule class with tests).
2. **data:** `*Api` + DTOs in `remote/`, `*RepositoryImpl` in `repository/` (MockEngine test).
3. **presentation:** `*ViewModel` with `StateFlow<*UiState>`, depending only on domain (test with a fake or the real impl over MockEngine).
4. **di:** bind the impl in `networkModule`, the ViewModel in `sharedModule`, and expose it in `IosScreenScope`.
5. **UI:** Route + Screen in `androidApp/ui/<feature>`; Compose UI test for the main path.
6. `ArchitectureTest` must stay green.
