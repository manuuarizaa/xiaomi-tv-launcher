#!/bin/sh
# Build, install and re-arm the Home service (Android drops it on every update), then push config.
set -e
cd "$(dirname "$0")"
. ../scripts/tv.sh   # finds the TV and sets TV
./build.sh | tail -1
adb -s "$TV" install -r build/home.apk | tail -1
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
TV="$TV" ./push-config.sh 2>/dev/null
