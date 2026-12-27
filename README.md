# DevBlink

A one-tap switch for Android's developer options, right in Quick Settings next to airplane mode.

Some banking apps refuse to open while developer options are on. Tap once to turn them off, open your bank, and tap again to turn them back on. **Your adb session stays connected**, because turning developer options off leaves USB and wireless debugging alone unless you choose otherwise.

- One tile and one switch. No timers, modes or background services.
- No internet permission, accounts or accessibility service.
- Requires Android 11 or newer.

## Switch debugging too

Under **Turn on together**, tick USB debugging, wireless debugging or both. They turn on straight away if developer options are on, or the next time you turn them on.

After that, DevBlink only turns back on what was on when you switched off.

Turning developer options off leaves them alone, and the tile tells you if debugging is still on. Small tiles only show an icon, so make the tile wide to see this, or open the app. If your bank also checks for debugging, tick **Turn these off too**. That ends your adb session until you switch back on.

DevBlink can't change Xiaomi's **Install via USB** or **USB debugging (Security settings)**. Those belong to Xiaomi's own software.

## Install

**[Download the latest version](https://github.com/NahomT23/devblink/releases/latest)**

Open that page on your phone, download the APK and open it. Android may ask you to allow installs from your browser. Then follow [Set up](#set-up).

If you already have a DevBlink you built yourself, uninstall it first, because it was signed with a different key.

### Build it yourself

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

DevBlink then adds its tile to Quick Settings by itself. On Android 13 and newer, tap **Add tile** when Android asks. If you remove the tile later, **Add to dropdown** in the app brings it back. If your phone doesn't allow that, swipe down, tap the edit icon, and drag **Developer options** into your tiles.

**Xiaomi phones:** first turn on **Install via USB** and **USB debugging (Security settings)** in developer options. You can turn the second one off again after setup.

## Code

| File | Job |
|---|---|
| `DeveloperMode.kt` | Reads and changes the settings |
| `BlinkTileService.kt` | Quick Settings tile |
| `QuickSettingsTile.kt` | Adds the tile to the dropdown |
| `MainActivity.kt`, `MainScreen.kt` | App screen with the switch |
| `SetupScreen.kt`, `ShizukuSetup.kt`, `GrantService.kt` | One-time permission setup |

`main` always builds. New work goes on `feature/...` branches and fixes on `bugfix/...` branches, merged through pull requests. See [PLAN.md](PLAN.md) for decisions.
