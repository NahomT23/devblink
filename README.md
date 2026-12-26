# DevBlink

Some banking apps refuse to open while Android's developer options are on. DevBlink hides them with one tap in Quick Settings, then puts everything back by itself.

- **One tile**, next to airplane mode. Tap to hide, tap again to restore early.
- **Automatic restore** after 30 seconds to 10 minutes.
- **Restores exactly what it turned off**, even if the app is killed or the phone restarts.
- **No internet permission, no accounts, no accessibility service.**

Requires Android 11 or newer.

## Install

Build the app, or use an APK you already built:

```bash
./gradlew assembleDebug
```

Connect your phone with USB debugging on, then install it:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Set up

DevBlink needs one permission, `WRITE_SECURE_SETTINGS`, to change developer settings. Android has no pop-up for it, so the app walks you through one of two ways. You only do this once, unless you uninstall DevBlink.

**On the phone, with [Shizuku](https://shizuku.rikka.app/):** install Shizuku and start it, then tap **Grant with Shizuku** in DevBlink and allow it. You can remove Shizuku afterwards.

**With a computer:**

```bash
adb shell pm grant app.devblink android.permission.WRITE_SECURE_SETTINGS
```

Some phones, such as Xiaomi's, may block this until you also turn on "USB debugging (Security settings)" in developer options.

Then tap **Add the tile**. On Android 11 and 12, add it from the panel's edit screen instead.

## Which mode?

| Mode | Turns off | Your adb session |
|---|---|---|
| **Light** | Developer options only | Stays connected |
| **Full** | USB and wireless debugging too | Drops, then comes back after the restore |

Start with Light. Under **Options**, switch to Full if your bank still complains.

**Using wireless debugging with Full mode?** Tick **Always allow on this network** when Android asks. Otherwise it asks again on every restore. The port can change, so your computer may need to reconnect.

DevBlink only changes these settings. It won't get past other checks, such as root detection.

## How it works

DevBlink saves which settings are on *before* turning anything off, and deletes that record only after they are all back on. A foreground service runs the timer, with a system alarm as backup, and a boot receiver restores after a restart.

| File | Job |
|---|---|
| `BlinkController.kt` | Hide and restore logic, with no Android code |
| `AndroidStorage.kt` | Reads and writes system settings, saves the session |
| `DevBlinkApp.kt` | Connects the logic to the service and alarm |
| `RestoreService.kt` | Timer and countdown notification |
| `BlinkTileService.kt` | Quick Settings tile |
| `Receivers.kt` | Restart recovery and "Restore now" |
| `MainActivity.kt` | Shows setup or the main screen, and keeps them up to date |
| `SetupScreen.kt` | First-run permission setup |
| `MainScreen.kt` | Big switch and options |
| `ShizukuSetup.kt` | Asks Shizuku for the permission |
| `GrantService.kt` | Small helper Shizuku runs to grant it, and nothing else |

## Develop

```bash
./gradlew testDebugUnitTest lintDebug
```

`main` always builds. Each feature gets its own `feature/...` branch. See [PLAN.md](PLAN.md) for what's next.
