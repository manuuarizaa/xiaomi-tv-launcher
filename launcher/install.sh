#!/bin/sh
# One-shot install of the launcher on a Xiaomi Android TV, with the bundled configuration.
# Uses launcher/build/home.apk if you built it, otherwise downloads the latest release APK.
#
# Usage: TV=192.168.1.50:5555 launcher/install.sh
set -e
cd "$(dirname "$0")"
TV="${TV:?Set TV to your TV address, e.g. TV=192.168.1.50:5555}"
REPO="manuuarizaa/xiaomi-tv-launcher"

adb connect "$TV" >/dev/null
adb -s "$TV" get-state >/dev/null || { echo "TV not reachable/authorised: accept the debugging prompt on the TV"; exit 1; }

APK=build/home.apk
if [ ! -f "$APK" ]; then
  mkdir -p build
  echo "Downloading latest release..."
  curl -fsSL -o "$APK" "https://github.com/$REPO/releases/latest/download/home.apk"
fi

adb -s "$TV" install -r "$APK" | tail -1
# Accessibility service: keeps this launcher as Home (Xiaomi ignores the default Home app),
# opens Live TV on wake and handles remote buttons. Re-armed after every install.
adb -s "$TV" shell settings delete secure enabled_accessibility_services >/dev/null
sleep 1
adb -s "$TV" shell settings put secure enabled_accessibility_services com.tvopt.home/com.tvopt.home.HomeGuardService
adb -s "$TV" shell settings put secure accessibility_enabled 1
adb -s "$TV" shell cmd package set-home-activity com.tvopt.home/.MainActivity >/dev/null
adb -s "$TV" shell settings put secure screensaver_components com.tvopt.home/com.tvopt.home.ClockDream
TV="$TV" ./push-config.sh
echo "Installed. Press Home on the remote."
