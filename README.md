[简体中文](README_cn.md)

# tore

tore is a workout journal for strength training and cardio.

The name comes from the Japanese term `筋トレ`, short for `筋肉トレーニング`, meaning strength training. tore helps you build a steady routine, record each session, and review your training balance over time.

## Features

- Log resistance and cardio sessions
- **Remembered set values**: prefill weight and reps from the latest eligible set, with explicit bodyweight and added-load modes.
- **Calendar history**: browse completed workouts by date and open each session
- Build plans with training days, rest days, and custom day titles
- **Flexible workout editing**: add multiple exercises, including exercises outside the current plan
- Import and export plans as JSON
- Organize and filter exercises by body part, muscle group, and equipment
- **Weekly summary**: see this week's training and today's planned exercises on Home
- Track consistency with heatmaps, trends, balance, and adherence statistics
- Record body weight and review progress over time
- **Color palettes**: choose dynamic colors, seed palettes, or 14 Mihon palettes with light and dark variants
- Time workouts through screen lock, with pause and resume
- Check workout notifications, battery settings, and backup access in Settings
- Delete data through explicit confirmation dialogs
- Manually back up and restore the complete database, or export selected training data
- Use **Settings → Backup & Restore → WebDAV Sync** to upload and restore the workout database. Enter an existing WebDAV folder URL and optional credentials. Use HTTP only on a network you trust, since it sends backups and credentials without encryption.
- English and Simplified Chinese localization

## Tech stack

- Kotlin 2.2.x
- Jetpack Compose and Material 3 Expressive
- Hilt for dependency injection
- Room and KSP for local persistence
- Navigation Compose with serializable routes

## Build

Debug builds use the [shared development certificate](dev-signing/README.md) used by hackqing, MihealthReader, and screentime-tracker.

```bash
# Build a debug APK
./gradlew assembleDebug

# Build and install on a connected device or emulator
./gradlew installDebug

# Run unit tests
./gradlew test

# Run instrumented tests on a connected device or emulator
./gradlew connectedAndroidTest
```

The `scripts/` directory contains non-interactive wrappers for common Windows and Unix build commands.

## Release

GitHub Actions prepares each release by updating the version, changelog, and Fastlane metadata, then opening a `release/<version>` pull request. Merging that pull request into `main` builds and signs the APK and AAB, then creates a GitHub Release draft with both files attached. A maintainer publishes the draft from GitHub Releases. This project does not upload to Google Play.

## License

tore is free software licensed under the GNU General Public License, version 3 or later.

See [LICENSE](LICENSE) for the full license text.

## Changelog

- [Full changelog](CHANGELOG.md)
- [Unreleased changes](CHANGELOG.md#unreleased)
