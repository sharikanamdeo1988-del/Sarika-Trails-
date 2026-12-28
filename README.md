# Free AI Hub

Discover, search, bookmark offline, and launch the best free and freemium AI tools from around the internet — all inside one clean, open-source Material 3 Android app.

## Features

- **Curated JSON Catalog (`assets/ai_tools.json`)**: 30+ verified tools across 10 categories, editable via a single JSON file.
- **10 AI Categories**: Chat AI, Image Generator, Video Generator, Coding AI, Writing AI, Productivity AI, Education AI, Marketing AI, Voice AI, and Music AI.
- **Home Discovery Feed**: Search bar, category & Free-only filter chips, pull-to-refresh, glassmorphic Hero banner, Featured AI carousel, Trending Now, and New Releases.
- **Rich Tool Details**: Large icon, rating, pricing badge, description, key features, preview cards, **Open Website**, **Copy Link**, **Share**, **Bookmark**, and **Related AI Tools**.
- **Offline Bookmarks**: Favorites are stored locally on device with **Room Database** and remain available offline.
- **Optional Remote Sync**: Pull down to refresh from the bundled JSON file or configure a custom HTTPS raw `ai_tools.json` URL in **Settings** (fetched with **Retrofit**).
- **Theme Support**: Dark, Light, and System themes persisted with DataStore Preferences.
- **Adaptive & Accessible**: Responsive layout supporting phones, foldables, and tablets (`NavigationBar` ↔ `NavigationRail`).
- **Privacy First**: No account required, no ads, no tracking, and strict HTTPS/HTTP URL validation before opening external links.

## Screenshots

| Discover (Dark) | Categories | Tool Details | Saved Offline | Settings |
| :---: | :---: | :---: | :---: | :---: |
| _Add screenshot_ | _Add screenshot_ | _Add screenshot_ | _Add screenshot_ | _Add screenshot_ |

## Tech Stack

- **Kotlin** & **Jetpack Compose** (Material Design 3)
- **MVVM + Clean Layering** (`model`, `data`, `domain`, `repository`, `network`, `di`, `ui`, `utils`)
- **Hilt** Dependency Injection (KSP)
- **Room Database** (offline tools cache & bookmarks)
- **Retrofit + OkHttp + Moshi** (optional remote JSON sync)
- **Coil** (async image & logo loading)
- **Navigation Compose** & **AndroidX Core SplashScreen**
- **Coroutines & Flow** + **DataStore Preferences**
- **Gradle Kotlin DSL** with **Version Catalog** (`gradle/libs.versions.toml`)
- **GitHub Actions** CI/CD (Unit Tests, Lint, Debug/Release APK, GitHub Releases)

## Installation Guide

1. Download the latest APK from the **Releases** tab on GitHub.
2. Transfer it to your Android device (Android 7.0 / API 24 or higher).
3. Enable **Install from unknown sources** for your browser or file manager if prompted.
4. Install and launch **Free AI Hub**.

## Build Instructions

```bash
# Clone the repository
git clone https://github.com/YOUR_USERNAME/FreeAIHub.git
cd FreeAIHub

# Run unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

See [docs/RELEASE_AND_SIGNING.md](docs/RELEASE_AND_SIGNING.md) for signed release APK instructions and [docs/ADDING_TOOLS.md](docs/ADDING_TOOLS.md) to add new AI tools.

## Documentation

- [Architecture Overview](docs/ARCHITECTURE.md)
- [How to Add New AI Tools](docs/ADDING_TOOLS.md)
- [Release & APK Signing Guide](docs/RELEASE_AND_SIGNING.md)
- [Google Play Store Publishing Guide](docs/PLAY_STORE_GUIDE.md)

## Contributing

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) before opening a pull request.

## License

Licensed under the [MIT License](LICENSE).
