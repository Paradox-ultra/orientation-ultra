# Orientation Ultra

An open-source Android utility for controlling screen orientation, with a single Quick Settings
button, **Rotate 180°**, that flips the screen and locks it, then unlocks it on the next tap.

- Lock any of 9 orientation modes from the app, the tile or the notification
- **Rotate 180°** Quick Settings tile with lock/unlock in the same button
  - Default: tap → flip 180° and lock · tap again → unlock
  - Optional cycle: lock as-is → flip 180° → unlock (Settings → Quick Settings tile tap)
- Per-app rules (e.g. always landscape in a video app) with restore-on-leave or keep-until-next-rule
- Honest status: after every change the app reads the real display rotation and shows
  *Applied and confirmed*, *Ignored by the system or app*, or *Requested (sensor-based)*
- Matte charcoal dark theme (light theme optional), Material 3, Jetpack Compose
- No internet permission, no analytics, no ads

## Download

Every push to `main` builds the APK in GitHub Actions and attaches it to a
[release](../../releases). Install `OrientationUltra-v<version>.apk`.

## How it works (and its limits)

Android has no public API for one app to set another app's orientation. What a normal app *can* do
is show a window and say which orientation *that window* wants. Orientation Ultra adds one invisible,
non-touchable 1×1-pixel overlay window (`TYPE_APPLICATION_OVERLAY`) and sets its
`LayoutParams.screenOrientation`. The window manager takes visible windows' requests into account,
so on most phones the whole screen follows. Because this is a request and not a guarantee, the app
verifies the result and reports when it was ignored. See [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).

Per-app rules detect the foreground app with `UsageStatsManager` (Usage Access). No Accessibility
service, no root, no hidden APIs.

## Build

Requirements: JDK 17, Android SDK (platform 35), Gradle 8.11+.

```bash
gradle testDebugUnitTest          # unit tests
gradle lintDebug                  # lint
gradle assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
gradle assembleRelease            # app/build/outputs/apk/release/app-release.apk (R8-minified)
gradle connectedDebugAndroidTest  # instrumented tests (device/emulator required)
```

No Gradle wrapper jar is committed; run `gradle wrapper --gradle-version 8.11.1` once if you prefer
`./gradlew`.

### Signing

`keystore/dev.keystore` is a **development key**, committed on purpose so every CI build can update
the previous install. For a store release, set `OU_KEYSTORE_PATH`, `OU_KEYSTORE_PASSWORD`,
`OU_KEY_ALIAS` and `OU_KEY_PASSWORD`; the release build then uses your private key instead.

### Rebranding

`gradle.properties`: `ou.applicationId` and `ou.appName`.

## Project layout

```
app/src/main/java/com/paradox/orientationultra/
  domain/          pure Kotlin: models, RuleEngine, RotationMath, TileLogic, ForegroundTracker, ServicePolicy
  data/            DataStore settings + in-memory diagnostics
  platform/
    orientation/   overlay requester, display info, OrientationManager (applies + verifies)
    usageaccess/   PermissionManager, UsageForegroundSource
    apps/          launchable-app list and icons
    notifications/ channel + ongoing notification with actions
    quicksettings/ FlipLockTileService ("Rotate 180°")
  service/         OrientationService (foreground service, type specialUse)
  receiver/        BootReceiver
  ui/              Compose screens: onboarding, home, apps, rule editor, settings, diagnostics
```

## Docs

- [Permission matrix](docs/PERMISSIONS.md)
- [Compatibility, limitations and known issues](docs/COMPATIBILITY.md)
- [Privacy policy](docs/PRIVACY.md)

## Licence

MIT. Inspired by the user-facing features of “Screen Orientation Control”; no code, assets or
branding from it are used.
