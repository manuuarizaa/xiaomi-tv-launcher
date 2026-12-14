#!/bin/sh
# Finds the TV and connects adb to it. Sourced by every other script; run it alone to see the result:
#   scripts/tv.sh
#
# The TV's IP (DHCP) and adb port (Android 11+ wireless debugging) can change, so nothing is hard-coded.
# Order tried:
#   1. $TV, if set: "ip", "ip:port" or an adb serial. Without a port, 5555 is assumed.
#   2. An adb device that is already connected (USB or network), if there is exactly one.
#   3. Wireless-debugging services announced on the network (adb mdns).
#   4. A scan of the local /24 network for an open adb port (5555) that answers as an Android TV.
# Prints the chosen address and exports it as TV.

tv_log() { echo "tv: $*" >&2; }

tv_ok() { # $1 = serial; true if adb can talk to it
  [ "$(adb -s "$1" get-state 2>/dev/null)" = "device" ]
}

tv_try() { # $1 = address; connects and checks it
  adb connect "$1" >/dev/null 2>&1
  tv_ok "$1"
}

tv_local_ips() { # this computer's IPv4 addresses on the LAN
  if command -v ipconfig >/dev/null 2>&1 && [ "$(uname)" = "Darwin" ]; then
    for i in en0 en1 en2 en3 en4 en5; do ipconfig getifaddr "$i" 2>/dev/null; done
  elif command -v hostname >/dev/null 2>&1 && hostname -I >/dev/null 2>&1; then
    hostname -I | tr ' ' '\n' | grep -E '^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$'
  else
    ip -4 -o addr show 2>/dev/null | awk '{print $4}' | cut -d/ -f1
  fi | grep -v '^127\.'
}

tv_find() {
  # 1. Explicit address.
  if [ -n "$TV" ]; then
    case "$TV" in *:*) a="$TV" ;; *) a="$TV:5555" ;; esac
    if tv_try "$a"; then echo "$a"; return 0; fi
    if tv_ok "$TV"; then echo "$TV"; return 0; fi   # a USB serial
    tv_log "could not reach TV=$TV, searching the network instead"
  fi

  # 2. Already connected.
  n=$(adb devices | awk 'NR>1 && $2=="device"' | wc -l | tr -d ' ')
  if [ "$n" = "1" ]; then adb devices | awk 'NR>1 && $2=="device" {print $1}'; return 0; fi
  if [ "$n" -gt 1 ]; then
    tv_log "several adb devices are connected; set TV to one of them:"
    adb devices | awk 'NR>1 && $2=="device" {print "  " $1}' >&2
    return 1
  fi

  # 3. Wireless debugging (Android 11+) announces its random port over mDNS.
  for a in $(adb mdns services 2>/dev/null | awk '/_adb-tls-connect/ {print $NF}'); do
    if tv_try "$a"; then echo "$a"; return 0; fi
  done

  # 4. Scan the local network(s) for an open adb port.
  NCOPT="-w 1"; [ "$(uname)" = "Darwin" ] && NCOPT="-G 1 -w 1"
  for ip in $(tv_local_ips); do
    net=${ip%.*}
    tv_log "scanning $net.0/24 for adb (port 5555)..."
    found=$(for h in $(seq 1 254); do
      ( nc -z $NCOPT "$net.$h" 5555 >/dev/null 2>&1 && echo "$net.$h:5555" ) &
    done; wait)
    for a in $found; do
      if tv_try "$a" && adb -s "$a" shell pm list features 2>/dev/null | grep -q 'android.software.leanback'; then
        echo "$a"; return 0
      fi
    done
  done

  if adb devices | grep -q unauthorized; then
    tv_log "a TV is connected but not authorised: accept 'Allow debugging?' on the TV (tick 'Always allow') and run this again"
    return 1
  fi
  tv_log "no TV found. Check that the TV is on, on the same network as this computer, and that"
  tv_log "Developer options -> USB debugging (or Wireless debugging) is enabled. If the TV shows"
  tv_log "an 'Allow debugging?' prompt, accept it (tick 'Always allow') and run this again."
  return 1
}

TV=$(tv_find) || exit 1
export TV
tv_log "using $TV ($(adb -s "$TV" shell getprop ro.product.model 2>/dev/null | tr -d '\r'))"

# When run directly (not sourced), just print the address.
case "$0" in *tv.sh) echo "$TV" ;; esac
