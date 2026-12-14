# <img src="docs/icon.png" width="48" align="center"> Ariza TV

*A launcher for Xiaomi Android TVs.*

A fast, minimalist, Apple-style home screen for **Xiaomi Android TVs**, plus scripts that strip the
bloat that makes these TVs slow. Everything is configured from a single `config.json`, so the look
can be changed in seconds, without reinstalling, either by hand or by asking an AI agent.

Built for Xiaomi Android TV 10 models with 2 GB of RAM and the MediaTek Live TV app; it should also
work on other Xiaomi Android TV 9/10/11 models. See [Compatibility](#compatibility).

| Home | Monitoring | Screensaver |
|---|---|---|
| ![Home](docs/home.png) | ![Monitoring](docs/monitor.png) | ![Screensaver](docs/screensaver.png) |

## Features

- **Minimal home screen**: clock, date and current weather; favourite apps first, then inputs,
  then every other app, then a monitoring panel. No ads, no content rows.
- **Apple-style look**: soft aurora wallpaper, translucent "glass" tiles, a light that runs around
  the focused tile, thin line icons.
- **Live TV first**: a highlighted TV tile, Live TV opens when the TV wakes up or boots, and the
  **Mi button** on the remote opens Live TV (any button can be remapped).
- **App menu**: hold **OK** on an app to see its size and RAM use, and to move it (◀ ▶, then **OK**),
  add it to or remove it from the favourites row, open its system info, hide it or uninstall it.
- **Hidden apps drawer** at the end of All apps: shows every app you hid; pick one to show it again.
- **"Inicio" row** on the home screen: switch auto-opening Live TV on power-on on/off, switch USB
  debugging on/off, open Google's launcher once, and pick the default launcher (this one or Google TV). With Google TV as default, open **Ariza TV**
  from its apps row and pick it again.
- **Monitoring**: RAM, storage, Wi‑Fi signal and live traffic, internet speed test, uptime, and
  shortcuts to free RAM and open app, network and storage settings.
- **Optimization checklist**: a score ("83%") and one tile per tweak from the setup (fast
  animations, bloatware disabled, burn-in-safe screensaver, Home button, USB debugging off, free
  storage). Press a pending one to fix it, or to open the exact screen where it's done.
- **Screensaver**: the same wallpaper drifting slowly with a large clock.
- **Light**: ~40 MB of RAM, about half the stock Google TV home, and no dropped frames while
  navigating on a 2 GB TV.
- **Debloat script**: disables 22 Xiaomi/Google packages (telemetry, PatchWall, auto-installers,
  recommendation rows...) and halves animations. Fully reversible.

- **7 languages**: English, Spanish, French, Portuguese, German, Italian and Ukrainian, following the
  TV's language (English for any other).

## How it works

Xiaomi firmware ignores the "default Home app" setting, so the launcher ships an accessibility
service (`HomeGuardService`) that:

- catches the Home button and sends you to this launcher (the stock Inputs panel, opened by the
  remote's Input button, is left alone). If the system still shows the stock Home
  for a moment, the service switches away from it straight after;
- opens the `onWake` app (Live TV) when the screen turns on, and the `onBoot` app after a cold
  boot unless Live TV was already opened or a key was pressed (Android delivers the boot
  notice up to a minute late);
- maps remote buttons to apps (`keyMap`).

The stock Google TV launcher is kept installed on purpose: disabling it breaks the channel keys on
terrestrial (DVB-T) TV on these models.

## Install on your Xiaomi TV

You need a computer on the same network as the TV, with
[`adb`](https://developer.android.com/tools/releases/platform-tools) installed
(macOS: `brew install --cask android-platform-tools`).

1. **Enable developer mode on the TV**: *Settings → Device preferences → About → Build*, press OK 7 times.
2. **Enable debugging**: *Settings → Device preferences → Developer options → USB debugging* → on.
3. **Nothing to look up**: the scripts find the TV on your network by themselves (see
   [Finding the TV](#finding-the-tv)).
4. **Allow adb on macOS (macOS only)**: the first `adb connect` must be run from the
   **Terminal** app, so that macOS shows its "Local Network" prompt for adb. Accept it.
5. **Install** (accept the *Allow USB debugging* prompt that appears on the TV, ticking *Always allow*):

   ```sh
   git clone https://github.com/manuuarizaa/xiaomi-tv-launcher.git
   cd xiaomi-tv-launcher
   scripts/debloat.sh                 # optional, recommended: removes bloat, faster UI
   launcher/install.sh                # installs the launcher with this repo's configuration
   ```

   `install.sh` downloads the APK from the latest
   [release](https://github.com/manuuarizaa/xiaomi-tv-launcher/releases). To build it yourself,
   see [Building](#building).
6. Press **Home** on the remote. Reboot the TV once so the debloat takes full effect.
7. **Optional**: turn *USB debugging* off again when you're done. Turn it back on whenever you
   want to change the configuration.

**To undo everything**: `scripts/restore.sh`. It re-enables every package, restores the
animations, the stock Home and the stock screensaver, and uninstalls the launcher.

## Finding the TV

Every script sources [`scripts/tv.sh`](scripts/tv.sh), which finds the TV and connects adb to it,
because a TV's IP address (and, with Android 11+ wireless debugging, its port) can change:

1. `TV`, if you set it (`TV=<ip>` or `TV=<ip>:<port>`), only to force a specific device;
2. the only device adb is already connected to;
3. wireless-debugging services announced on the network (`adb mdns services`);
4. a scan of your local network for an open adb port that answers as an Android TV.

Run `scripts/tv.sh` alone to see which TV it picks.

## Customising

Edit [`launcher/assets/config.json`](launcher/assets/config.json) and run:

```sh
launcher/push-config.sh
```

The TV reloads it within seconds. If you reordered apps with the remote, first run
`launcher/pull-config.sh` so you don't overwrite that order.

| Key | What it does |
|---|---|
| `language` | `auto` (default) follows the TV's language. Or force one: `en`, `es`, `fr`, `pt`, `de`, `it`, `uk` |
| `theme.tile`, `theme.text`, `theme.subtext` | Colours (`#AARRGGBB` allowed, e.g. `#26FFFFFF` for glass) |
| `theme.tileWidth` / `tileHeight` / `cornerRadius` / `tileSpacing` | Tile geometry in dp (each section can override width and height) |
| `theme.labels` | App name under tiles: `focused`, `always` or `never` |
| `theme.focusScale` | Zoom of the focused tile |
| `theme.halo`, `haloColors`, `haloWidth`, `haloSpeedMs` | The light running around the focused tile |
| `theme.heroColors` | Gradient of the highlighted TV tile |
| `wallpaper.base`, `wallpaper.colors` | Background colour and up to 4 glow colours (also used by the screensaver) |
| `header.clock`, `date`, `clockSize`, `weather` | Header contents |
| `header.weatherLat`, `weatherLon` | Fixed weather location (otherwise approximated from your IP) |
| `sections[].title` | Row title. `@section_apps`, `@section_inputs`, `@section_all_apps`, `@section_start`, `@section_monitor` are translated; any other text is shown as is |
| `sections[]` | Rows, top to bottom. `type`: `apps`, `inputs`, `optimize`, `toggles` (`items`: `autoStartTv`, `adb`, `stockLauncher`, `defaultLauncher`) or `monitor` |
| `sections[].items` | Package names in order (`"settings"` adds a settings tile) |
| `sections[].includeRest`, `excludeShown` | Add every other app / skip apps already shown above |
| `sections[].liveTvTile`, `liveTvHero`, `settingsTile`, `hide` | Inputs-row options |
| `hidden` | System packages never shown |
| `userHidden` | Apps hidden from the app menu; listed in the "Hidden" drawer at the end of All apps, where they can be shown again |
| `liveTvPackage` | Live TV app (`com.mediatek.wwtv.tvcenter` on Xiaomi). Opening it always switches the source to the antenna |
| `tunerInputId` | Force a specific tuner (default: the main one, `.../TunerInputService/HW0`) |
| `onWake`, `onBoot` | App opened when the TV wakes / boots (`""` for none) |
| `autoStartTv` | Master switch for `onWake`/`onBoot`; flipped by the home-screen switch |
| `keyMap` | `{"keycode": "package"}`. `192` is the Mi button. Find others with `adb shell getevent -l` |
| `overrideHome` | `false` gives Home back to the stock launcher |

Code changes (Java under `launcher/src`) are built and installed with `launcher/deploy.sh`.

## Let an AI agent do it

Paste [`docs/AGENT_PROMPT.md`](docs/AGENT_PROMPT.md) into any agent that can run shell commands on
your computer (Claude Code, Codex CLI, Gemini CLI, Cursor, Aider...). Agents working inside this
repository read [`AGENTS.md`](AGENTS.md), which lists the prerequisites and rules. It installs everything on your TV, then lets you change the launcher by
describing what you want ("make the background navy", "put Twitch first", "map the Netflix button
to YouTube").

## Building

No Gradle needed: `launcher/build.sh` uses the Android SDK tools directly.

```sh
brew install openjdk@17 --cask android-commandlinetools          # macOS
sdkmanager --sdk_root="$HOME/Library/Android/sdk" "platforms;android-29" "build-tools;34.0.0"
launcher/build.sh                                                  # -> launcher/build/home.apk
```

The first build creates a signing key in `~/.android/tvopt-home.keystore`. An APK signed with a
different key can't update an installed one: uninstall first (`adb uninstall com.tvopt.home`).

## Compatibility

- **Tested**: a Xiaomi Android TV 10 model (MediaTek, 2 GB RAM, 32-bit).
- **Likely**: Mi TV 4A/4S/5X/P1/Q1 and other Xiaomi Android TVs with the MediaTek/MStar Live TV app.
- **Not for**: Google TV-based Xiaomi models (TV A/A Pro 2022+): they use another launcher and Live
  TV package. Fire TV and non-Xiaomi TVs need a different `liveTvPackage` and their own debloat list.
- Wake-to-Live-TV and the Home override rely on the accessibility service. Android turns it off
  after every update, and `install.sh` and `deploy.sh` turn it back on.

## Privacy

The launcher only connects to the internet for weather (Open-Meteo, plus GeoJS for an approximate
location unless you set `weatherLat`/`weatherLon`) and, when you press it, the speed test
(`speed.cloudflare.com`). It collects nothing.

## License

[MIT](LICENSE)
