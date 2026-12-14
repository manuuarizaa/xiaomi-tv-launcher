#!/bin/sh
# Build, install and re-arm the Home service (Android drops it on every update), then push config.
set -e
cd "$(dirname "$0")"
TV="${TV:?Set TV to your TV address, e.g. TV=192.168.1.50:5555}"
./build.sh | tail -1
adb connect "$TV" >/dev/null
adb -s "$TV" install -r build/home.apk | tail -1
adb -s "$TV" shell settings delete secure enabled_accessibility_services >/dev/null
sleep 1
adb -s "$TV" shell settings put secure enabled_accessibility_services com.tvopt.home/com.tvopt.home.HomeGuardService
adb -s "$TV" shell settings put secure accessibility_enabled 1
adb -s "$TV" shell cmd package set-home-activity com.tvopt.home/.MainActivity >/dev/null
TV="$TV" ./push-config.sh 2>/dev/null
