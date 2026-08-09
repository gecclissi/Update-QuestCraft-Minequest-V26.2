# scripts

Convenience helpers used during MineQuest development. **They are environment-specific** —
review and adjust before running.

- **`deploy_minequest.ps1`** — waits for the Quest to connect, installs the APK, launches the
  app, and tails the log. Interactive/one-shot.
- **`auto_deploy_watch.ps1`** — same idea but watches for up to 90 minutes and logs to a file.

## Before you run them

- Ensure **`adb`** is on your `PATH` (the scripts call `adb` directly), or edit `$adb`.
- Set **`$apk`** to your built APK path (defaults to `.\launcher-debug.apk`).
- Optionally set a specific device with `$serial` / `-s <YOUR_DEVICE_SERIAL>`; otherwise the
  first connected device is used.

## Notes / caveats

- These scripts contain a **fallback that `adb uninstall`s** the app on a signature/version
  conflict. Uninstalling **erases instances and worlds** — remove or comment that branch if
  you want to preserve user data, and instead reinstall with a matching keystore/versionCode.
- `adb push`/`pull` and installs may print red "NativeCommandError" text on Windows PowerShell
  even when they succeed — check for `Success` in the output.
- Sign with **your own** keystore configured via environment variables or a git-ignored
  `keystore.properties`. Never hardcode keystore passwords in a script you commit.
