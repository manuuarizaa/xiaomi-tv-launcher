# Agent prompt: set up a Xiaomi TV with this launcher

Copy everything below the line into any AI agent that can run shell commands on your computer
(Claude Code, Codex CLI, Gemini CLI, Cursor, Aider...). You don't need to know the TV's IP address:
the agent finds it. Before you paste it, check the prerequisites in [AGENTS.md](../AGENTS.md):
the TV and the computer on the same network, and developer options with debugging enabled on the TV.

---

You are setting up my Xiaomi Android TV with the open-source launcher at
https://github.com/manuuarizaa/xiaomi-tv-launcher. Do it end to end,
in this order, and check each step's result before moving on. Explain things to me in my language.

1. **Tools**: make sure `adb` and `git` are installed (on macOS: `brew install --cask android-platform-tools`).
   Clone the repo and read its `README.md`.
   Read `AGENTS.md` too: it has the rules for working on the TV.
2. **Connect**: don't assume an IP address or port, they change. Run `. scripts/tv.sh`: it finds
   the TV (connected device, mDNS, then a scan of the local network) and exports `TV`.
   - If it finds nothing, ask me to check the TV is on, on the same network, with debugging
     enabled (see below), or to read me the IP from *Settings → Network & Internet* and retry
     with `TV=<ip> . scripts/tv.sh`.
   - If adb fails with "No route to host" but `nc -z <ip> 5555` succeeds, macOS is blocking adb
     from the local network: ask me to run `adb connect $TV` once in the Terminal app and accept the
     macOS prompt.
   - If the device shows `unauthorized`, ask me to accept "Allow USB debugging" (tick *Always allow*)
     on the TV, then wait for `adb devices` to show `device`.
   - If debugging is off, ask me to enable *Developer options → USB debugging* on the TV
     (developer mode: press OK 7 times on *Settings → Device preferences → About → Build*).
3. **Check the TV**: run `adb -s $TV shell getprop ro.product.model` and
   `getprop ro.build.version.release`. Check that `com.mediatek.wwtv.tvcenter` (Live TV) and
   `com.google.android.tvlauncher` exist. If Live TV has another package name, set it in
   `launcher/assets/config.json` (`liveTvPackage`, `onWake`, `onBoot`, `keyMap`) before installing.
4. **Debloat**: read `scripts/debloat.sh`, show me the list of packages it disables and ask for my OK.
   Then run it. Never disable `com.google.android.tvlauncher` (it breaks terrestrial TV channel keys),
   `com.xiaomi.floatingframe`, `com.xiaomi.mitv.updateservice` or `com.mitv.tvlock`.
5. **Install**: run `launcher/install.sh`. Then press Home with
   `adb -s $TV shell input keyevent KEYCODE_HOME`, wait 5 s, and confirm that
   `adb -s $TV shell dumpsys activity activities | grep mResumedActivity` shows `com.tvopt.home`.
   Take a screenshot (`adb -s $TV shell screencap -p /sdcard/s.png && adb -s $TV pull /sdcard/s.png`)
   and look at it.
6. **Personalise**: list my installed apps
   (`adb -s $TV shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER`)
   and ask which ones I want as favourites, in what order. Put them in the first section's
   `items` in `launcher/assets/config.json`, add system or junk packages to `hidden`, run
   `launcher/push-config.sh` and show me a new screenshot.
7. **Wrap up**: tell me to reboot the TV once, how to use the app menu (hold OK on an app: move, info, hide, uninstall), the
   "TV al encender" switch and how to undo everything (`scripts/restore.sh`). Recommend turning *USB debugging* off
   when we're done.

After that, I'll ask you for changes in plain words. For look and layout changes, edit
`launcher/assets/config.json` (keys are documented in the README), run `launcher/pull-config.sh`
first if I may have reordered apps on the TV, then run `launcher/push-config.sh`. For behaviour
changes, edit the Java in `launcher/src` and run `launcher/deploy.sh`; that needs JDK 17 and the
Android SDK, as described in the README's *Building* section. Always check the result with a
screenshot.
