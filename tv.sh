#!/bin/sh
# Everything that is done on the TV from a computer. Run ./tv.sh for the list.
cd "$(dirname "$0")" || exit 1
ADB=.tools/platform-tools/adb; APP=local.tvsound
GOOGLE_HOME="com.google.android.apps.tv.launcherx com.google.android.tvlauncher com.google.android.tungsten.setupwraith"

usage() { cat <<'T'
./tv.sh connect <address>     remember the TV's network address and connect to it
./tv.sh pair <address:port>   only for TVs that show a pairing code
./tv.sh backup                save the TV's settings and app list in backups/
./tv.sh install               install or update the app and give it its permissions
./tv.sh home simple|google    choose which home screen the Home button opens
./tv.sh popup off|on          the power menu that can show up at shutdown
./tv.sh background <picture>  add a background picture
./tv.sh apps                  list the TV's apps
./tv.sh disable|enable <app>  turn an app off, or on again
./tv.sh history               show what the app did
./tv.sh uninstall             bring Google's home screen back and remove the app
T
exit 1; }

on_tv() { "$ADB" -s "$TV" shell "$@"; }
connect() {
  [ -x "$ADB" ] || { echo "Run ./setup.sh first."; exit 1; }
  [ -f .tv-address ] || { echo "Run ./tv.sh connect <address> first."; exit 1; }
  TV="$(cat .tv-address)"; case "$TV" in *:*) ;; *) TV="$TV:5555";; esac
  "$ADB" connect "$TV" >/dev/null
  if [ "$("$ADB" -s "$TV" get-state 2>/dev/null)" != device ]; then
    echo "The TV does not answer. Is it on, is USB debugging on, and did you accept the question on its screen?"; exit 1
  fi
}
has() { on_tv pm list packages "$1" | tr -d '\r' | grep -qx "package:$1"; }
google_home() { # enable, or disable-user --user 0
  for p in $GOOGLE_HOME; do if has "$p"; then on_tv "pm $* $p"; fi; done
}

google_default() { # the Home button only follows when it is also the default
  for p in com.google.android.apps.tv.launcherx com.google.android.tvlauncher; do
    has "$p" || continue
    C=$(on_tv "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME $p" | tr -d '\r' | tail -1)
    case "$C" in "$p"/*) on_tv "cmd package set-home-activity $C"; return;; esac
  done
  echo "Google's home screen was not found on this TV."
}

case "$1" in
connect)
  [ -n "$2" ] || usage
  echo "$2" > .tv-address; connect; echo "Connected to $(on_tv getprop ro.product.brand | tr -d '\r') TV";;
pair)
  case "$2" in *:*) ;; *) usage;; esac
  [ -x "$ADB" ] || { echo "Run ./setup.sh first."; exit 1; }
  "$ADB" pair "$2" || exit 1
  echo "Next: ./tv.sh connect <address:port>, with the port of the main debugging page, not this one.";;
backup)
  connect; D="backups/tv-$(date +%Y-%m-%d-%H%M)"; mkdir -p "$D"
  for t in global secure system; do on_tv settings list $t > "$D/settings-$t.txt"; done
  on_tv pm list packages > "$D/apps.txt"; on_tv pm list packages -d > "$D/apps-disabled.txt"
  on_tv getprop > "$D/properties.txt"
  echo "Saved in $D. It holds IDs of your TV, so do not share it.";;
install)
  connect; [ -f simple-tv-home.apk ] || { echo "Run ./build.sh first."; exit 1; }
  "$ADB" -s "$TV" install -r simple-tv-home.apk || exit 1
  for x in READ_LOGS DUMP PACKAGE_USAGE_STATS WRITE_SECURE_SETTINGS; do on_tv pm grant $APP android.permission.$x || exit 1; done
  # The app opens screens from the background, and must not be put to sleep.
  on_tv "appops set $APP SYSTEM_ALERT_WINDOW allow; dumpsys deviceidle whitelist +$APP" >/dev/null
  # TCL's own switch. Without it the app cannot start with the TV. Other TVs do not know it.
  on_tv "appops set $APP APP_AUTO_START allow" >/dev/null 2>&1
  on_tv "am force-stop $APP; am start -n $APP/.HomeActivity" >/dev/null
  echo "Installed. To make it the home screen: ./tv.sh home simple";;
home)
  case "$2" in
  simple)
    connect; has $APP || { echo "Run ./tv.sh install first."; exit 1; }
    echo "Google's home screen and setup helper will be turned off. The TV may forget its Wi-Fi,"
    echo "so have the password ready. The TV's Settings stay available from the new home screen."
    printf "Type yes to go on: "; read -r a; [ "$a" = yes ] || exit 1
    # Without a working home screen, Google's must stay on.
    on_tv "cmd package set-home-activity $APP/.HomeActivity" | grep -q Success || { echo "The TV refused the new home screen. Nothing was changed."; exit 1; }
    google_home "disable-user --user 0"
    on_tv "am start -n $APP/.HomeActivity" >/dev/null;;
  google) connect; google_home enable; google_default; on_tv input keyevent 3;;
  *) usage;;
  esac;;
popup)
  connect
  case "$2" in
  off) on_tv "settings put global power_button_long_press 0; settings put secure camera_double_tap_power_gesture_disabled 1";;
  on) on_tv "settings delete global power_button_long_press; settings delete secure camera_double_tap_power_gesture_disabled";;
  *) usage;;
  esac;;
background)
  [ -f "$2" ] || usage
  # The name can lie, so look at the content too.
  case "$(file -b --mime-type "$2"):$(echo "$2" | tr '[:upper:]' '[:lower:]')" in
  image/jpeg:*.jpg|image/jpeg:*.jpeg|image/png:*.png|image/webp:*.webp) ;;
  *) echo "Only JPEG, PNG and WebP pictures work, with the matching file ending."
     echo "On a Mac, convert others with: sips -s format jpeg <picture> --out background.jpg"; exit 1;;
  esac
  connect; D=/sdcard/Android/data/$APP/files/backgrounds
  on_tv mkdir -p $D; "$ADB" -s "$TV" push "$2" $D/ && echo "Choose it in Customize > Background.";;
apps) connect; on_tv pm list packages | sed 's/package://' | sort;;
disable) [ -n "$2" ] || usage; connect; on_tv pm disable-user --user 0 "$2";;
enable) [ -n "$2" ] || usage; connect; on_tv pm enable "$2";;
history) connect; on_tv tail -40 /sdcard/Android/data/$APP/files/history.txt;;
uninstall)
  connect; google_home enable; google_default
  "$ADB" -s "$TV" uninstall $APP; on_tv input keyevent 3;;
*) usage;;
esac
