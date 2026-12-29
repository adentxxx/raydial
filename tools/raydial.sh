#!/bin/bash
# Raydial installer for macOS and Linux. Needs adb (Android platform-tools).
#   bash raydial.sh install 192.168.1.50   install or update
#   bash raydial.sh home    192.168.1.50   make the Home button open Raydial
#   bash raydial.sh undo    192.168.1.50   bring the stock home screen back and remove Raydial
#   bash raydial.sh report  192.168.1.50   collect a device report for GitHub
set -u
cd "$(dirname "$0")" || exit 1
CMD="${1:-}"; IP="${2:-}"; APP=io.github.adentxxx.raydial
# Stock home screens that are safe to switch off and on again. Anything else is never touched.
KNOWN="com.google.android.apps.tv.launcherx com.google.android.tvlauncher com.google.android.tungsten.setupwraith"

case "$CMD" in install|home|undo|report) ;; *) CMD="" ;; esac
if [ -z "$CMD" ] || [ -z "$IP" ]; then sed -n '2,6p' "$0" | sed 's/^# //'; exit 1; fi
if ! command -v adb >/dev/null; then echo "adb not found. Install Android platform-tools: https://developer.android.com/tools/releases/platform-tools"; exit 1; fi

case "$IP" in *:*) DEV="$IP" ;; *) DEV="$IP:5555" ;; esac
adb connect "$DEV" >/dev/null
sh() { adb -s "$DEV" shell "$@" </dev/null | tr -d '\r'; }
if [ "$(adb -s "$DEV" get-state 2>/dev/null)" != device ]; then echo "No connection to $DEV. Turn on USB/network debugging and accept the request on the TV."; exit 1; fi

installed() { sh pm list packages "$APP" | grep -qx "package:$APP"; }
home_app() { sh cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1 | cut -d/ -f1; }
works() { sh input keyevent KEYCODE_HOME; sleep 4; sh dumpsys activity activities | grep ResumedActivity | grep -q "$APP/"; }
set_home() { sh cmd package set-home-activity "$APP/.Main" >/dev/null; }
restore() { local p; for p in $KNOWN; do if sh pm list packages -d "$p" | grep -qx "package:$p"; then sh pm enable --user 0 "$p" >/dev/null; echo "  switched on again: $p"; fi; done; }

case "$CMD" in
install)
  APK=$(ls raydial*.apk ../out/raydial.apk 2>/dev/null | tail -1)
  if [ -z "$APK" ]; then echo "Put the raydial .apk next to this script."; exit 1; fi
  if ! adb -s "$DEV" install -r "$APK"; then
    echo "Not installed. If the error is VERIFICATION_FAILURE, look at the TV: Play Protect may be asking for permission."; exit 1; fi
  sh am start -n "$APP/.Main" >/dev/null
  echo "Installed and opened. If you like it, run: bash raydial.sh home $IP" ;;
home)
  if ! installed; then echo "Install it first: bash raydial.sh install $IP"; exit 1; fi
  set_home; if works; then echo "OK: the Home button opens Raydial."; exit 0; fi
  for _ in 1 2 3; do
    P=$(home_app); case " $KNOWN " in *" $P "*) ;; *) echo "The Home button is held by '$P'. This script does not know it and will not touch it. Please open a device report on GitHub."; restore; exit 1 ;; esac
    printf "The Home button is held by %s. Switch it off? It is not deleted, 'undo' brings it back. [y/N] " "$P"; read -r A
    case "$A" in y|Y|yes) ;; *) restore; echo "Nothing changed."; exit 1 ;; esac
    sh pm disable-user --user 0 "$P" >/dev/null; set_home
    if works; then echo "OK: the Home button opens Raydial."; exit 0; fi
  done
  restore; echo "Did not work, the stock home screen is back."; exit 1 ;;
undo)
  restore; adb -s "$DEV" uninstall "$APP" >/dev/null 2>&1; sh input keyevent KEYCODE_HOME
  echo "Done: the stock home screen is back, Raydial is removed." ;;
report)
  if ! installed; then echo "Install it first: bash raydial.sh install $IP"; exit 1; fi
  OUT=raydial-report.txt; echo "Restarting Raydial..."; sh am force-stop "$APP"; adb -s "$DEV" logcat -c; sh am start -n "$APP/.Main" >/dev/null; sleep 8
  sh dumpsys gfxinfo "$APP" reset >/dev/null; echo "Now press left and right on the remote for 15 seconds..."; sleep 15
  {
    echo "Device:  $(sh getprop ro.product.manufacturer) $(sh getprop ro.product.model)"
    echo "Android: $(sh getprop ro.build.version.release) (SDK $(sh getprop ro.build.version.sdk)), $(sh getprop ro.product.cpu.abi)"
    echo "Memory:  $(sh cat /proc/meminfo | grep MemTotal | awk '{print int($2/1024)" MB"}')"
    echo "Screen:  $(sh wm size | tail -1 | sed 's/.*: //')"
    echo "Raydial: $(sh dumpsys package "$APP" | grep -m1 versionName | sed 's/.*=//')"
    echo "Home:    $(home_app)"
    echo "--- log"; adb -s "$DEV" logcat -d -v brief -s Raydial:V | grep Raydial | tail -20
    echo "--- frames"; sh dumpsys gfxinfo "$APP" | grep -E "Total frames|Janky frames:|percentile" | head -6
  } > "$OUT"
  cat "$OUT"; echo; echo "Saved to $OUT. It has no IP address, serial number, accounts or list of apps." ;;
esac
