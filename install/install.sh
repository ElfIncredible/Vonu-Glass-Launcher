#!/usr/bin/env bash
# Vonu Glass Launcher installer for macOS and Linux. No Android Studio needed.
#
# It downloads Google's adb tool if you don't have it, pairs with your TV over Wi-Fi, downloads the latest
# signed release from GitHub, checks it, installs it and sets it up.
#
#   ./install.sh --tv 192.168.1.20:41235 --pair 192.168.1.20:37099 --code 123456
#
# On the TV first: Settings > System > About > press OK on "Android TV OS build" 7 times, then
# Settings > System > Developer options > turn on Wireless debugging. Open Wireless debugging:
#   --tv    the "IP address & Port" shown there
#   --pair  the IP address & Port shown after "Pair device with pairing code"
#   --code  the 6-digit code shown with it (only needed the first time)
#
# Options:
#   --replace-stock-home   switch off the Google TV home app, so Home always opens Vonu
#                          (undo any time: Vonu > Settings > Restore stock launcher)
#   --apk FILE             install this APK instead of downloading the latest release
#   --reinstall            uninstall an older Vonu Glass Launcher first if the update is refused
#   --uninstall            remove Vonu Glass Launcher and switch the Google TV home app back on
set -euo pipefail

REPO="ElfIncredible/Vonu-Glass-Launcher"
PKG="com.glass.launcher"
SVC="$PKG/$PKG.service.HomeOverrideService"
LISTENER="$PKG/$PKG.service.MediaWatcher"
STOCK_HOME="com.google.android.apps.tv.launcherx"
TOOLS="$HOME/.vonu-glass/tools"

TV=""; PAIR=""; CODE=""; APK=""; REPLACE_STOCK=0; REINSTALL=0; UNINSTALL=0

say()  { printf '\n\033[1m%s\033[0m\n' "$*"; }
fail() { printf '\n\033[31mStopped: %s\033[0m\n' "$*" >&2; exit 1; }

while [ $# -gt 0 ]; do
  case "$1" in
    --tv) TV="${2:-}"; shift 2 ;;
    --pair) PAIR="${2:-}"; shift 2 ;;
    --code) CODE="${2:-}"; shift 2 ;;
    --apk) APK="${2:-}"; shift 2 ;;
    --replace-stock-home) REPLACE_STOCK=1; shift ;;
    --reinstall) REINSTALL=1; shift ;;
    --uninstall) UNINSTALL=1; shift ;;
    -h|--help) sed -n '2,24p' "$0"; exit 0 ;;
    *) fail "Unknown option: $1 (try --help)" ;;
  esac
done

valid_addr() { [[ "$1" =~ ^[0-9]{1,3}(\.[0-9]{1,3}){3}:[0-9]{2,5}$ ]]; }
[ -z "$TV" ] || valid_addr "$TV" || fail "--tv should look like 192.168.1.20:41235"
[ -z "$PAIR" ] || valid_addr "$PAIR" || fail "--pair should look like 192.168.1.20:37099"
[ -z "$CODE" ] || [[ "$CODE" =~ ^[0-9]{6}$ ]] || fail "--code should be the 6 digits shown on the TV"

# 1. adb
say "1/6  Getting adb"
if command -v adb >/dev/null 2>&1; then
  ADB="$(command -v adb)"
elif [ -x "$TOOLS/platform-tools/adb" ]; then
  ADB="$TOOLS/platform-tools/adb"
else
  case "$(uname -s)" in
    Darwin) OS=darwin ;;
    Linux) OS=linux ;;
    *) fail "This script is for macOS and Linux. On Windows, use install.ps1." ;;
  esac
  mkdir -p "$TOOLS"
  echo "Downloading Android platform-tools from Google..."
  curl -fsSL "https://dl.google.com/android/repository/platform-tools-latest-$OS.zip" -o "$TOOLS/platform-tools.zip"
  (cd "$TOOLS" && unzip -qo platform-tools.zip && rm -f platform-tools.zip)
  ADB="$TOOLS/platform-tools/adb"
fi
echo "Using $ADB"

# 2. Pair and connect
say "2/6  Connecting to the TV"
if [ -n "$PAIR" ] && [ -n "$CODE" ]; then
  "$ADB" pair "$PAIR" "$CODE" || fail "Pairing failed. Open 'Pair device with pairing code' on the TV again and use the new code and port."
fi
if [ -n "$TV" ]; then
  "$ADB" connect "$TV" | tee /tmp/vonu-connect.txt
  grep -qiE "connected to|already connected" /tmp/vonu-connect.txt || fail "Could not connect to $TV. Check Wireless debugging is on and the IP and port match the TV."
fi
COUNT=$("$ADB" devices | awk 'NR>1 && $2=="device"' | wc -l | tr -d ' ')
[ "$COUNT" -ge 1 ] || fail "No TV found. Give --tv (and the first time --pair and --code) from the TV's Wireless debugging screen."
if [ -n "$TV" ]; then A=("$ADB" -s "$TV"); elif [ "$COUNT" -eq 1 ]; then A=("$ADB"); else
  fail "More than one device is connected. Say which one with --tv."
fi
tvsh() { "${A[@]}" shell "$@"; }
MODEL=$(tvsh getprop ro.product.model | tr -d '\r')
echo "Connected to: $MODEL"

if [ "$UNINSTALL" -eq 1 ]; then
  say "Removing Vonu Glass Launcher"
  tvsh pm enable "$STOCK_HOME" >/dev/null 2>&1 || true
  "${A[@]}" uninstall "$PKG" || true
  say "Done. The Google TV home screen is back."
  exit 0
fi

# 3. The app
say "3/6  Getting the app"
if [ -z "$APK" ]; then
  WORK="$(mktemp -d)"; APK="$WORK/vonu-glass-launcher.apk"
  BASE="https://github.com/$REPO/releases/latest/download"
  curl -fsSL "$BASE/vonu-glass-launcher.apk" -o "$APK" || fail "Could not download the app from GitHub Releases."
  curl -fsSL "$BASE/vonu-glass-launcher.apk.sha256" -o "$APK.sha256" || fail "Could not download the app's checksum."
  WANT=$(awk '{print $1}' "$APK.sha256")
  if command -v sha256sum >/dev/null 2>&1; then GOT=$(sha256sum "$APK" | awk '{print $1}'); else GOT=$(shasum -a 256 "$APK" | awk '{print $1}'); fi
  [ "$WANT" = "$GOT" ] || fail "The download does not match its checksum. Nothing was installed."
  echo "Downloaded and verified the latest release."
fi
[ -f "$APK" ] || fail "APK not found: $APK"

# 4. Install
say "4/6  Installing"
OUT=$("${A[@]}" install -r "$APK" 2>&1 || true); echo "$OUT"
if grep -q "INSTALL_FAILED_UPDATE_INCOMPATIBLE" <<<"$OUT"; then
  [ "$REINSTALL" -eq 1 ] || fail "An older Vonu Glass Launcher signed by someone else is on the TV. Run again with --reinstall to replace it (its settings are reset)."
  "${A[@]}" uninstall "$PKG"
  OUT=$("${A[@]}" install "$APK" 2>&1 || true); echo "$OUT"
fi
grep -q "Success" <<<"$OUT" || fail "The TV refused the install (see the message above)."

# 5. Access and Home
say "5/6  Setting it up"
tvsh appops set "$PKG" GET_USAGE_STATS allow
tvsh appops set "$PKG" ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null || true
tvsh pm grant "$PKG" android.permission.DUMP 2>/dev/null || true
tvsh pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS 2>/dev/null || true
tvsh cmd notification allow_listener "$LISTENER" 2>/dev/null || true
CUR=$(tvsh settings get secure enabled_accessibility_services | tr -d '\r')
if [ "$CUR" = "null" ] || [ -z "$CUR" ]; then NEW="$SVC"
elif grep -q ":$SVC:" <<<":$CUR:"; then NEW="$CUR"
else NEW="$CUR:$SVC"; fi
tvsh settings put secure enabled_accessibility_services "$NEW"
tvsh settings put secure accessibility_enabled 1
tvsh cmd role add-role-holder android.app.role.HOME "$PKG" 2>/dev/null || true
if [ "$REPLACE_STOCK" -eq 1 ]; then
  if tvsh pm disable-user --user 0 "$STOCK_HOME"; then echo "Google TV home switched off (undo: Vonu > Settings > Restore stock launcher)."; else echo "Could not switch off the Google TV home app; Vonu still opens on Home through its helper."; fi
fi

# 6. Open it
say "6/6  Opening Vonu Glass Launcher"
tvsh am start -n "$PKG/.MainActivity" >/dev/null

cat <<'DONE'

Installed. One last step on the TV, needed once:
  Settings > System > Accessibility > Vonu Glass Launcher Home button > turn it Off, then On.
  If it says the setting is restricted: Settings > Apps > Vonu Glass Launcher > menu > Allow restricted settings,
  then try again.
This lets Home open Vonu and lets each app's preview show what you last watched.

To bring back the Google TV home screen: Vonu > Settings > Restore stock launcher.
DONE
