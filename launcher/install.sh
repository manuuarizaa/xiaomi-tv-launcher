#!/bin/sh
# One-shot install of the launcher on a Xiaomi Android TV, with the bundled configuration.
# Uses launcher/build/home.apk if you built it, otherwise downloads the latest release APK.
#
# Usage: launcher/install.sh
set -e
cd "$(dirname "$0")"
. ../scripts/tv.sh   # finds the TV and sets TV
REPO="manuuarizaa/xiaomi-tv-launcher"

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
# App menu (hold OK on an app): app size needs usage access, current RAM needs DUMP.
adb -s "$TV" shell appops set com.tvopt.home GET_USAGE_STATS allow
adb -s "$TV" shell pm grant com.tvopt.home android.permission.DUMP 2>/dev/null || true
adb -s "$TV" shell pm grant com.tvopt.home android.permission.PACKAGE_USAGE_STATS 2>/dev/null || true
# "Depuración USB" switch.
adb -s "$TV" shell pm grant com.tvopt.home android.permission.WRITE_SECURE_SETTINGS 2>/dev/null || true
adb -s "$TV" shell cmd package set-home-activity com.tvopt.home/.MainActivity >/dev/null
adb -s "$TV" shell settings put secure screensaver_components com.tvopt.home/com.tvopt.home.ClockDream
TV="$TV" ./push-config.sh
echo "Installed. Press Home on the remote."
