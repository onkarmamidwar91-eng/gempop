# Gem Pop – Native Android Match-3 Puzzle Game

Gem Pop is a complete native Android match-3 puzzle game built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **Jetpack DataStore**, **WorkManager**, **AudioTrack**, **Google AdMob** (optional rewarded ads), and **Google Play Billing** (optional IAP).

## Architecture

- `com.gempop.game.engine`: Pure Kotlin match-3 engine (`BoardEngine`, `MatchDetector`, `LevelRepository`, `GemModels`) with an 8x8 board state machine, 6 distinct gem silhouettes/symbols, 5 special gem types, 7+ special gem combinations, 7 boosters, 7 obstacle/cell mechanics, deadlock detection, auto-shuffle, and 50 distinct levels + Daily Puzzle generator.
- `com.gempop.game.data`: Offline-first persistence using Room (`GemPopDatabase` with migrations, `LevelProgressDao`, `AchievementDao`, `MissionDao`) and Jetpack DataStore (`PreferencesManager`).
- `com.gempop.game.audio`: Procedural PCM `AudioTrack` synthesizer (`SoundEngine`) for zero-latency sound effects and ambient background music with independent sound/music toggles.
- `com.gempop.game.monetization`: Opt-in Google AdMob (`AdManager`) and Google Play Billing v7 (`BillingManager`).
- `com.gempop.game.ui`: Custom Jetpack Compose `Canvas` gem/effect rendering and all 17 screens.

## Push to GitHub & Automated APK Build

This project is pre-configured with remote `origin` pointing to `https://github.com/onkarmamidwar91-eng/gempop.git` and includes `.github/workflows/android.yml` to automatically run unit tests and build `app-debug.apk` on GitHub Actions:

```bash
cd GemPopAndroid
git push -u origin main
```

## Building Locally in Android Studio

Open the `GemPopAndroid` folder in Android Studio (Ladybug or newer) or run:

```bash
./gradlew testDebugUnitTest assembleDebug
```

The compiled debug APK is output to:
`app/build/outputs/apk/debug/app-debug.apk`
