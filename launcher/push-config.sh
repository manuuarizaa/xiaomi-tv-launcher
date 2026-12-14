#!/bin/sh
# Sends config.json to the TV; the launcher reloads it within seconds, no reinstall needed.
set -e
cd "$(dirname "$0")"
TV="${TV:?Set TV to your TV address, e.g. TV=192.168.1.50:5555}"
adb connect "$TV" >/dev/null
python3 -c 'import json,sys; json.load(open("assets/config.json"))' # refuse to push broken JSON
adb -s "$TV" shell mkdir -p /sdcard/Android/data/com.tvopt.home/files
adb -s "$TV" push assets/config.json /sdcard/Android/data/com.tvopt.home/files/config.json >/dev/null
adb -s "$TV" shell input keyevent KEYCODE_HOME
echo "Config sent to the TV"
