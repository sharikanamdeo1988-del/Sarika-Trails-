# Contributing to Free AI Hub

Thank you for helping grow Free AI Hub!

## Quickest Way to Contribute: Add a Free AI Tool

1. Fork this repository.
2. Edit `app/src/main/assets/ai_tools.json`.
3. Follow the schema in [docs/ADDING_TOOLS.md](docs/ADDING_TOOLS.md).
4. Make sure the `website` uses `https://` and actually offers a free tier or free web access.
5. Open a pull request describing the tool you added.

## Code Contributions

1. Create a branch from `main` (e.g., `feat/filter-sort-options`).
2. Follow Kotlin official style conventions and Material 3 design tokens.
3. Add or update unit tests for business logic changes.
4. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` locally.
5. Open a pull request using the PR template.

## Reporting Bugs

Use the **Bug Report** issue template and include your Android version, device model, and steps to reproduce.
