# Project Rules & Engineering Standards (MitaSchedule — Native Android Java)

## 1. Tech Stack & Architecture
- **Language:** Java 17 (Android SDK, strict null annotations `@NonNull` / `@Nullable`).
- **UI:** Android XML Layouts + Material Components + ViewBinding (no Jetpack Compose).
- **Architecture:** Clean Architecture + MVVM + SOLID principles.
    - `domain/` — pure Java entities, repository interfaces, use cases (ZERO `android.*` or Room imports).
    - `data/` — Room database (Entities, DAOs, AppDatabase), repository implementations, mappers (`Entity <-> Domain`).
    - `ui/` — Activities, Fragments, RecyclerView Adapters (with `DiffUtil`), ViewModels (`LiveData` / `StateFlow` via Java-compatible `MutableLiveData`).
- **Concurrency:** `ExecutorService` / `CompletableFuture` or RxJava / Guava `ListenableFuture` (never block the main UI thread).
- **Free & Open-Source Libraries Only:** Use strictly free, open-source libraries with permissive or standard open-source licenses (e.g., Apache 2.0, MIT, BSD). Never introduce paid SDKs, commercial-only libraries, paid tiers/API keys, or proprietary libraries requiring paid licensing. Always verify license compatibility before adding a dependency to `app/build.gradle.kts`.
- - **Architecture Blueprint:** Refer to `docs/architecture.md` as the single source of truth for package layout, domain contracts, database schema, and vertical-slice implementation order.
- **Automated Review & Fix Loop:** After implementing or modifying code for a slice, invoke the `reviewer` subagent to inspect the changes against `AGENTS.md` and `docs/architecture.md`. If the `reviewer` reports issues, fix them in the main agent and re-run `reviewer` until no blocking issues remain.

## 2. SOLID & Clean Code Rules
- **S (Single Responsibility):** ViewModels manage UI state only; UseCases hold one business rule each; Mappers convert data models; Adapters only bind views.
- **O (Open/Closed):** Use strategy/interface abstractions for recurrence rules, notification schedulers, and filters so new types require no modification of existing core logic.
- **L (Liskov Substitution):** Implementations of repository or validator interfaces must honor contracts and never throw unexpected runtime exceptions.
- **I (Interface Segregation):** Split read and write repository/DAO interfaces where appropriate; keep listener callbacks focused.
- **D (Dependency Inversion):** High-level `domain` use cases depend ONLY on interfaces, never on `data` classes. Inject dependencies via constructors (Manual DI container / Hilt).
- **Time Handling:** Use `java.time` (`LocalDate`, `LocalTime`, `LocalDateTime`, `Duration`) exclusively. Strictly validate `endTime.isAfter(startTime)`.

## 3. Verification Commands (Mandatory)
Before finishing any task, execute in project root:
- Unit tests: `.\gradlew.bat testDebugUnitTest`
- Debug APK build: `.\gradlew.bat assembleDebug`
  Never report completion if build or unit tests fail.