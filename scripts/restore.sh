#!/bin/sh
# Undoes everything: re-enables the packages debloat.sh disabled, restores animations,
# gives Home and the screensaver back to the stock apps and removes the launcher.
#
# Usage: TV=192.168.1.50:5555 scripts/restore.sh
TV="${TV:?Set TV to your TV address, e.g. TV=192.168.1.50:5555}"
adb connect "$TV" >/dev/null
A="adb -s $TV shell"

for p in $(sed -n '/^PACKAGES="/,/^"/p' "$(dirname "$0")/debloat.sh" | grep -v '"'); do
  $A pm enable "$p" >/dev/null 2>&1 && echo "enabled $p"
done
for k in window_animation_scale transition_animation_scale animator_duration_scale; do
  $A settings put global "$k" 1.0
done
$A settings delete secure enabled_accessibility_services
$A settings put secure screensaver_components com.mitv.dream/com.mitv.dream.MiDream
$A cmd package set-home-activity com.google.android.tvlauncher/.MainActivity
$A pm uninstall com.tvopt.home >/dev/null 2>&1 && echo "removed launcher"
echo "Restored."
