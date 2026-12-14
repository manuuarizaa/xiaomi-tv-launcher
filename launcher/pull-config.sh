#!/bin/sh
# Copies the config from the TV back into the repo (picks up app order changed with the remote).
set -e
cd "$(dirname "$0")"
. ../scripts/tv.sh   # finds the TV and sets TV
adb -s "$TV" pull /sdcard/Android/data/com.tvopt.home/files/config.json assets/config.json >/dev/null
echo "Config copied from the TV into assets/config.json"
