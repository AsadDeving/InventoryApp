# Raqamli Inventar

Mobile application for digital asset accounting and annual inventory management.
The project is designed for Tashkent Turin Polytechnic University (TTPU) and can
later be adapted for other large organizations.

> **Project status:** planning and architecture stage. This repository currently
> contains the mobile implementation plans and product requirements; the
> application source modules are not yet present.

## Purpose

Raqamli Inventar is intended to provide a single, traceable record for each
asset from purchase and receipt through labeling, assignment, transfer, repair,
inventory counting, and write-off. QR codes identify assets and rooms, while the
mobile application supports field operations, including offline inventory work.

The target outcomes are:

- paperless asset accounting in one system;
- clear responsibility and location history for every asset;
- faster annual inventory with fewer manual errors;
- real-time visibility into asset condition, value, and movement.

## Mobile scope

This repository is for the Kotlin Multiplatform mobile client:

- shared Kotlin logic for Android and iOS;
- Android UI built with Jetpack Compose;
- QR and barcode scanning;
- asset cards, transfers, acceptance, and fault reports;
- “My property” and approval flows;
- offline inventory sessions and synchronization;
- security gate checks and initial labeling;
- Android notifications, background synchronization, and label printing.

The backend API, web application, and infrastructure are separate components of
the planned system and are not implemented in this repository.

## Planned technology

- Kotlin Multiplatform and Kotlin 2.x
- Jetpack Compose and Material 3 for Android
- Ktor client and kotlinx.serialization
- SQLDelight with SQLCipher for encrypted offline storage
- Kotlin Coroutines and Flow
- Koin for dependency injection
- CameraX and ML Kit for Android scanning
- WorkManager for background synchronization
- Firebase Cloud Messaging for Android push notifications
- JDK 21, Android 10+ (`minSdk 29`)

Libraries and versions may be finalized during the foundation milestone.

## Architecture

The shared module is intended to contain business logic, networking, offline
storage, synchronization, domain models, and screen state. Platform-specific
features are exposed through interfaces and implemented separately for Android
and iOS.

```text
mobile/
├── shared/
│   ├── commonMain/
│   │   ├── core/        errors, formatting, localization keys
│   │   ├── network/     API client and authentication
│   │   ├── db/          offline database
│   │   ├── sync/        outbox and conflict handling
│   │   ├── domain/      models and use cases
│   │   ├── feature/     screen view models
│   │   └── platform/    scanner, printer, secure storage, and hardware APIs
│   ├── androidMain/
│   └── iosMain/
├── androidApp/          Compose UI and Android integrations
└── iosApp/              planned SwiftUI application
```

Important design rules:

- `commonMain` must not import Android or iOS types.
- Each screen view model exposes one `StateFlow<UiState>` and plain action
  functions for platform-friendly interoperation.
- Every write is stored in the outbox before upload and carries a client UUID
  for idempotent synchronization.
- QR content is restricted to the configured asset URL format.
- User-facing strings must support Uzbek (Latin), Russian, and English.

## Planned roadmap

| Milestone | Focus |
| --- | --- |
| M1 Foundation | KMP project, authentication, session handling, Android shell, first iOS framework |
| M2 Asset Core | Scanning, asset cards, label verification, initial labeling |
| M3 Movements | Acceptance, transfers, fault reports, approvals, notifications |
| M4 Inventory | Offline database, counting, synchronization, conflict resolution |
| M5 Integrations | E-IMZO signing, Bluetooth label printer, repair and write-off flows |
| M6 Hardening | Encryption, device revocation, performance and field testing |
| M7 Pilot | Pilot inventory, fixes, release, and user training |

## Requirements and documentation

- [Technical requirements](docs/Inventarizatsiya_TZ.txt)
- [KMP developer plan](2_KMP_Developer_Plan%20(2).md)
- [Containerization plan](5_Containerization_Plan%20(2).md)
- [Project engineering guidance](CLAUDE.md)
- [Technical requirements PDF](docs/Inventarizatsiya_TZ.pdf)

The technical requirements define the functional and non-functional
requirements, roles, asset lifecycle, integrations, and target measures such as
at least 98% inventory matching and completion of annual inventory within
10 working days.

## Development status

There is no runnable build yet because the `shared`, `androidApp`, and `iosApp`
modules have not been added. Once the foundation milestone is implemented, the
expected validation commands are:

```bash
./gradlew :androidApp:assembleDebug
./gradlew :shared:testAndroidHostTest
./gradlew build
```

Implementation should follow the task IDs and acceptance criteria in the KMP
developer plan. Shared logic should include unit tests, Android screens should
include UI tests, and offline behavior should be tested across app restarts and
network reconnection.

## License

No license has been specified yet.
