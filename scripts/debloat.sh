#!/bin/sh
# Disables Xiaomi/Google bloat that slows down Xiaomi Android TVs (tested on Mi TV P1, Android 10).
# Nothing is uninstalled: every package is disabled for user 0 and scripts/restore.sh brings it back.
#
# Deliberately NOT touched:
#   com.google.android.tvlauncher   - disabling it breaks CH+/CH- on terrestrial (DVB-T) TV
#   com.xiaomi.floatingframe         - owns the HDMI/antenna inputs on some builds
#   com.xiaomi.mitv.updateservice    - firmware updates
#   com.mitv.tvlock                  - parental control
#
# Usage: TV=192.168.1.50:5555 scripts/debloat.sh
set -e
TV="${TV:?Set TV to your TV address, e.g. TV=192.168.1.50:5555}"
adb connect "$TV" >/dev/null

PACKAGES="
com.mitv.tvhome.mitvplus
com.mitv.tvhome.michannel
com.mitv.tvhome.atv
com.xm.webcontent
com.xiaomi.statistic
com.miui.tv.analytics
com.xiaomi.amazon.alexa
com.xiaomi.mitv.manualhelp
com.xiaomi.mimusic2
com.xiaomi.mitv.tvmanager
android.autoinstalls.config.xiaomi.amelie
com.mitv.gallery
com.mitv.dream
com.google.android.videos
com.google.android.play.games
com.google.android.youtube.tvmusic
com.google.android.feedback
com.google.android.tv.bugreportsender
com.google.android.syncadapters.contacts
com.google.android.syncadapters.calendar
com.google.android.tvrecommendations
com.google.android.leanbacklauncher.recommendations
"

for p in $PACKAGES; do
  if adb -s "$TV" shell pm list packages | grep -q "package:$p\$"; then
    printf '%s: ' "$p"
    adb -s "$TV" shell pm disable-user --user 0 "$p" | tail -1
  fi
done

# Faster UI: halve all animations.
for k in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb -s "$TV" shell settings put global "$k" 0.5
done
adb -s "$TV" shell am kill-all
echo "Done. Reboot the TV to feel the full difference."
