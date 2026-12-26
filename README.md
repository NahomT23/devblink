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

Allow it to change developer settings. You only need to do this once, unless you uninstall the app:

```bash
adb shell pm grant app.devblink android.permission.WRITE_SECURE_SETTINGS
```

Open DevBlink and tap **Add the Quick Settings tile**. On Android 11 and 12, add it from the panel's edit screen instead.

Some phones, such as Xiaomi's, may block the last command until you also turn on "USB debugging (Security settings)" in developer options.

## Which mode?

| Mode | Turns off | Your adb session |
|---|---|---|
| **Light** | Developer options only | Stays connected |
| **Full** | USB and wireless debugging too | Drops, then comes back after the restore |

Start with Light. Use Full if your bank still complains.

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
| `MainActivity.kt` | Main screen |

## Develop

```bash
./gradlew testDebugUnitTest lintDebug
```

`main` always builds. Each feature gets its own `feature/...` branch. See [PLAN.md](PLAN.md) for what's next.
