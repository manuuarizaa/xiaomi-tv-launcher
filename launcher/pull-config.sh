#!/bin/sh
# Copies the config from the TV back into the repo (picks up app order changed with the remote).
set -e
cd "$(dirname "$0")"
TV="${TV:?Set TV to your TV address, e.g. TV=192.168.1.50:5555}"
adb connect "$TV" >/dev/null
adb -s "$TV" pull /sdcard/Android/data/com.tvopt.home/files/config.json assets/config.json >/dev/null
echo "Config copied from the TV into assets/config.json"
