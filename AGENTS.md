# AGENTS.md

Instructions for any AI coding agent (Codex, Claude Code, Gemini CLI, Cursor, Copilot, Aider...)
working in this repository: installing the launcher on a user's TV, changing how it looks, or
changing its code. Humans: see [README.md](README.md).

## What this is

- `launcher/`: an Android TV home screen (package `com.tvopt.home`), plain Java, no Gradle.
  Its look and layout come from `launcher/assets/config.json`, which also lives on the TV at
  `/sdcard/Android/data/com.tvopt.home/files/config.json` and is reloaded within seconds.
- `scripts/debloat.sh` / `scripts/restore.sh`: disable / re-enable bloat packages.
- `scripts/tv.sh`: finds the TV on the network and connects adb. Every script sources it.

## Before you start: what the user must have

Check each item and ask the user for what is missing; most of these need the remote, not you.

1. **A Xiaomi Android TV** (Android TV 9-11, MediaTek Live TV app). Google TV-based models are not
   supported (see README, *Compatibility*).
2. **The computer and the TV on the same local network.**
3. **Developer options on the TV**: *Settings → Device preferences → About → Build*, press OK 7 times.
4. **Debugging on**: *Developer options → USB debugging* (Android 9/10), or *Wireless debugging*
   (Android 11+).
5. **`adb` and `git` on the computer**. macOS: `brew install --cask android-platform-tools`.
   Debian/Ubuntu: `sudo apt install adb git`. Windows: Android SDK Platform-Tools and Git, and run
   the scripts from WSL or Git Bash.
6. **`python3`** (used to validate the config before sending it).
7. **macOS only**: the first `adb connect` must be run by the user in the Terminal app so that macOS
   shows its *Local Network* permission prompt. If adb says "No route to host" while
   `nc -z <ip> 5555` succeeds, this is the cause.
8. **Only to change Java code**: JDK 17 and the Android SDK (`platforms;android-29`,
   `build-tools;34.0.0`). See README, *Building*. Look and layout changes don't need them.

## Connecting to the TV

Never hard-code an IP address or port: they change (DHCP, wireless-debugging ports).
Source the finder and use `$TV`:

```sh
. scripts/tv.sh                  # finds the TV, connects, exports TV
adb -s "$TV" shell getprop ro.product.model
```

It uses `$TV` if the user set it, else the single connected adb device, else mDNS, else a scan of
the local /24 for port 5555. If it reports an unauthorised device, ask the user to accept the
*Allow debugging?* prompt on the TV, ticking *Always allow*. If several devices are connected, ask
which one and set `TV`.

## Tasks

| Task | How |
|---|---|
| First install | Read `scripts/debloat.sh`, show the user its package list, get their OK, run it. Then `launcher/install.sh` (downloads the release APK if `launcher/build/home.apk` is absent). |
| Change look/layout | `launcher/pull-config.sh` first (the user may have reordered apps with the remote), edit `launcher/assets/config.json` (keys in README, *Customising*), then `launcher/push-config.sh`. |
| Change code | Edit `launcher/src/...`, then `launcher/deploy.sh` (build, install, re-enable the accessibility service). |
| New Android permission | `adb -s "$TV" uninstall com.tvopt.home` first (Android 10 ignores new permissions such as INTERNET on update), then `launcher/install.sh`. The screensaver choice must be set again; `install.sh` does it. |
| Undo everything | `scripts/restore.sh`. |

The full end-to-end install flow, written as a prompt, is in [docs/AGENT_PROMPT.md](docs/AGENT_PROMPT.md).

## Checking your work

- Screenshot: `adb -s "$TV" shell screencap -p /sdcard/s.png && adb -s "$TV" pull /sdcard/s.png`,
  then look at it. (`adb exec-out screencap` fails on some of these TVs.)
- Live TV is DRM-protected: screenshots are black and `uiautomator dump` fails there. Use
  `adb -s "$TV" logcat` and `dumpsys activity activities | grep mResumedActivity` instead.
- Keys injected with `adb shell input keyevent` bypass the accessibility key filter: Home and
  remapped buttons (e.g. the Mi button) can only be tested by the user with the real remote.
  Say so instead of claiming they work.

## Rules

- Never disable `com.google.android.tvlauncher` (it breaks CH+/CH- on terrestrial TV),
  `com.xiaomi.floatingframe`, `com.xiaomi.mitv.updateservice` or `com.mitv.tvlock`.
- Disable, don't uninstall, system packages (`pm disable-user --user 0`), so `restore.sh` works.
- The "Depuración USB" switch needs `WRITE_SECURE_SETTINGS` granted over adb. Turning it off from
  the TV cuts your adb connection: don't do it while working.
- The app menu's size and RAM need `appops GET_USAGE_STATS`, `PACKAGE_USAGE_STATS` and `DUMP`
  granted over adb (`install.sh`/`deploy.sh` do it). Android 10 lets no app measure another app's
  RAM directly: the menu shows the system's latest sample, marked as approximate.
- Validate `config.json` before pushing (`push-config.sh` refuses broken JSON).
- Code, comments and docs are in English; talk to the user in their language.
- Never hard-code UI text. Add it to `scripts/i18n.py` in all 7 languages (en, es, fr, pt, de, it,
  uk), run `python3 scripts/i18n.py launcher/res`, and use `getString(R.string.…)`. Don't edit the
  generated `res/values*/strings.xml` by hand. To check a language without changing the TV's, set
  `"language"` in the config and push it.
- Don't commit personal data: IP addresses, device serials, names, locations
  (`weatherLat`/`weatherLon` belong only on the user's TV, not in this repo unless they ask).
