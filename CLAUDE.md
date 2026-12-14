# Xiaomi TV Launcher

Owner's TV: Xiaomi Android TV 10 (32-bit, 2 GB RAM) at `TV=<tv-ip>:5555`.
All scripts need `TV` set.

- Look and layout: edit `launcher/assets/config.json` → `launcher/push-config.sh` (no reinstall).
  Run `launcher/pull-config.sh` first: the owner may have reordered apps on the TV (hold OK).
- Code: `launcher/deploy.sh` (build, install, re-arm the accessibility service that Android drops on every update).
  If a new permission is added, `adb uninstall com.tvopt.home` first (Android 10 doesn't apply INTERNET on update), then `launcher/install.sh`-style setup.
- Screenshots: `adb -s $TV shell screencap -p /sdcard/s.png && adb -s $TV pull /sdcard/s.png`. Live TV is DRM-protected (black capture, no UI dump).
- Injected keys (`adb shell input`) bypass the accessibility key filter: Home/Mi-button handling can only be verified with the real remote.
- Never disable `com.google.android.tvlauncher` (breaks CH+/- on TDT), `floatingframe`, `updateservice`, `tvlock`.
- UI strings are Spanish (owner's language); code, comments and docs are English.
