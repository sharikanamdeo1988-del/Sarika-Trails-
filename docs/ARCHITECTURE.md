# Architecture Overview

Free AI Hub follows **MVVM** with clean separation of concerns:

- `model/` — Domain models (`AiTool`, `AiCategory`, `PricingTier`, `ThemeMode`) and Moshi JSON DTOs (`AiToolDto`).
- `network/` — Retrofit API interface (`AiToolsApiService`) for optional remote `ai_tools.json` syncing.
- `data/local/` — Room database (`FreeAiHubDatabase`, DAOs, Entities), DataStore preferences (`PreferencesStore`), and bundled JSON loader (`AssetToolsLoader`).
- `repository/` — Offline-first `AiToolsRepository` exposing reactive Kotlin `Flow` streams.
- `domain/` — Pure Kotlin business logic (`GetFilteredToolsUseCase`) for search, filtering, and related tool ranking.
- `di/` — Hilt `AppModule` wiring singletons cleanly.
- `ui/` — Jetpack Compose Material 3 screens (`Home`, `Categories`, `Bookmarks`, `ToolDetail`, `Settings`), reusable components, theme tokens, and `MainViewModel`.
- `utils/` — URL safety validation, browser launch, clipboard copy, share sheet, and rating intents.
