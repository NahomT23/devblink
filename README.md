# DevBlink

A one-tap switch for Android's developer options, right in Quick Settings next to airplane mode.

Some banking apps refuse to open while developer options are on. Tap once to turn them off, open your bank, and tap again to turn them back on. **USB and wireless debugging aren't touched, so your adb session stays connected.**

- One tile and one switch. No timers, modes or background services.
- No internet permission, accounts or accessibility service.
- Requires Android 11 or newer.

If your bank also checks whether USB debugging is on, DevBlink won't get past that. Turning debugging off would end your session.

## Install

```bash
./gradlew assembleDebug
```

Connect your phone with USB debugging on, then:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Set up

DevBlink needs one permission, `WRITE_SECURE_SETTINGS`. Android has no pop-up for it, so use one of these. You only do this once, unless you uninstall DevBlink.

**With a computer:**

```bash
adb shell pm grant app.devblink android.permission.WRITE_SECURE_SETTINGS
```

**On the phone, with [Shizuku](https://shizuku.rikka.app/):** install Shizuku and start it, then tap **Grant with Shizuku** in DevBlink. You can remove Shizuku afterwards.

Then tap **Add to dropdown** to put the tile in Quick Settings. If your phone doesn't allow that, swipe down, tap the edit icon, and drag **Developer options** into your tiles.

**Xiaomi phones:** first turn on **Install via USB** and **USB debugging (Security settings)** in developer options. You can turn the second one off again after setup.

## Code

| File | Job |
|---|---|
| `DeveloperMode.kt` | Reads and changes the setting |
| `BlinkTileService.kt` | Quick Settings tile |
| `QuickSettingsTile.kt` | Adds the tile to the dropdown |
| `MainActivity.kt`, `MainScreen.kt` | App screen with the switch |
| `SetupScreen.kt`, `ShizukuSetup.kt`, `GrantService.kt` | One-time permission setup |

`main` always builds. Each change gets its own `feature/...` branch. See [PLAN.md](PLAN.md) for decisions.
