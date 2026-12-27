# DevBlink plan

**Goal:** hide Android's developer options in one tap so a banking app will open, then put everything back automatically.

## How it works
1. Tap the Quick Settings tile (or the button in the app).
2. DevBlink saves which settings are on: developer options, USB debugging, wireless debugging.
3. It turns off only what the chosen mode covers.
4. It waits for the timer, or for you to tap restore.
5. It turns back on exactly what it turned off.

The saved state is written to disk *before* anything is turned off, so a crash or restart can't lose it.

## Version 1
- [x] Quick Settings tile
- [x] Auto-restore timer (30 seconds to 10 minutes)
- [x] Light mode (developer flag only) and Full mode (debugging too)
- [x] Notification with countdown and "Restore now"
- [x] Restore after a phone restart or app update
- [x] Setup screen with the one-time adb command

## Version 2
- [ ] Bank list: a mode per app, launched from DevBlink or a home screen shortcut
- [ ] Restore as soon as you leave the bank (needs usage access)
- [x] Permission setup through Shizuku, without a computer
- [x] One big switch, with mode and timer under Options
- [ ] Rust command-line helper that reconnects wireless debugging

## Git
- `main` always builds and passes its tests.
- Each feature gets a `feature/...` branch, merged when it works.
- Commits are small and say what changed.

## Decisions
- **Kotlin and Jetpack Compose**, because almost everything here is an Android system API.
- **SharedPreferences instead of DataStore.** We need a small, synchronous save that finishes before settings change.
- **No accessibility service** (some banks flag them) and **no internet permission**.
- **Shizuku runs one fixed command** (`pm grant` for DevBlink's own permission) and stops. It isn't needed after setup.
- **Android 11 (API 30) and up**, where wireless debugging was introduced.
