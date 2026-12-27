# DevBlink plan

**Goal:** turn Android's developer options on or off in one tap, without losing the current adb session.

## How it works
The tile and the switch in the app both flip `development_settings_enabled`. USB and wireless debugging are separate settings. DevBlink changes them only if the user ticks them.

## History
- **1.0** hid developer options and restored them on a timer, with Light and Full modes.
- **1.1** added guided setup with Shizuku.
- **1.2** removed the timer, modes, notification and restart recovery. A plain on/off toggle is what was needed.
- **1.3** added the "Add to dropdown" button.
- **1.4** adds the tile automatically the first time, and keeps the button.
- **1.5** can switch USB and wireless debugging together with developer options.
- **1.6** shows when debugging is still on, explains failed changes, and turns back on only what was on before.

## Decisions
- **Kotlin and Jetpack Compose**, because almost everything here is an Android system API.
- **Leave debugging on when turning off**, unless the user asks, because turning it off ends the adb session.
- **Turning developer options on needs an unlocked phone.** Turning them off doesn't.
- **Adding the tile:** Android 13 and up use the system pop-up. Older versions have none, so DevBlink edits the tile list directly and checks that the change stayed.
- **The tile is added automatically only once**, so removing it is respected.
- **Shizuku runs one fixed command** (`pm grant` for DevBlink's own permission) and stops. It isn't needed after setup.
- **No accessibility service, background service or internet permission.**
- **Android 11 (API 30) and up.**
- **Signed APKs are published on GitHub Releases.** The key is in `~/.devblink`, never in the project. Losing it means users must uninstall to update.

## Git
- `main` always builds.
- New work goes on a `feature/<name>` branch.
- Fixes go on a `bugfix/<name>` branch.
- Every branch is merged into `main` through a pull request, with a merge commit, once it works.
- Commits are small and say what changed.
