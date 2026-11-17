#!/usr/bin/env bash
# Installs the newest debug APK on a phone over USB or Wi-Fi adb (docs/INSTALL.md).
#
# Usage: scripts/install-on-phone.sh [--serial SERIAL] [--connect HOST:PORT] [--pair HOST:PORT CODE]
#                                    [--flavor play|direct] [--apk PATH] [--launch] [--list]
#   --pair HOST:PORT CODE  Android 11+ Wireless debugging: "Pair device with pairing code" (its own port and 6-digit code)
#   --connect HOST:PORT    then connect to the IP address & port shown on the Wireless debugging screen
#   --serial SERIAL        pick one device when several are attached (as listed by `adb devices`)
#   --flavor               play (default) or direct
#   --apk PATH             install this APK instead of the newest one found
#   --launch               start the app after installing
#   --list                 only list the attached devices and the APK that would be installed
#   --print-package-id     (only argument) print the package id read from app/build.gradle.kts and exit; no adb
# The newest APK is searched (by modification time) in $HERE_BUILD_DIR (default .here-build, scripts/build-here.sh),
# $COMPANION_BUILD_DIR, .verify-build (scripts/verify.sh) and app/build.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2
# Package id: Ko's decision #4, read from the one `val launchApplicationId = "..."` line in app/build.gradle.kts
# (docs/store/KO-DECISION-HOOKS.md), so it is never hard-coded here.
PKG="$(sed -n 's/^val launchApplicationId = "\([^"]*\)".*/\1/p' app/build.gradle.kts | head -n 1)"
[[ -n "$PKG" ]] || { echo "install-on-phone.sh: can't read the package id: no 'val launchApplicationId = \"...\"' line in app/build.gradle.kts" >&2; exit 2; }
[[ "${1:-}" == "--print-package-id" ]] && { echo "$PKG"; exit 0; }
# shellcheck source-path=SCRIPTDIR source=env-here.sh
source "$ROOT/scripts/env-here.sh"
command -v adb >/dev/null || { echo "install-on-phone.sh: adb not found (platform-tools; run scripts/setup-toolchain.sh or install Android platform-tools)" >&2; exit 2; }

SERIAL=""; CONNECT=""; PAIR=""; CODE=""; FLAVOR=play; APK=""; LAUNCH=""; LIST=""
while (( $# )); do
  case "$1" in
    --serial) SERIAL="$2"; shift ;;
    --connect) CONNECT="$2"; shift ;;
    --pair) PAIR="$2"; CODE="${3:-}"; shift 2 ;;
    --flavor) FLAVOR="$2"; shift ;;
    --apk) APK="$2"; shift ;;
    --launch) LAUNCH=1 ;;
    --list) LIST=1 ;;
    -h|--help) sed -n '2,16p' "$0"; exit 0 ;;
    *) echo "install-on-phone.sh: unknown argument $1 (see --help)" >&2; exit 2 ;;
  esac
  shift
done
[[ "$FLAVOR" == play || "$FLAVOR" == direct ]] || { echo "install-on-phone.sh: --flavor is play or direct" >&2; exit 2; }

if [[ -z "$APK" ]]; then
  name="app-$FLAVOR-debug.apk"
  for d in "${HERE_BUILD_DIR:-$ROOT/.here-build}" "${COMPANION_BUILD_DIR:-}" "$ROOT/.verify-build" "$ROOT/app/build"; do
    [[ -n "$d" ]] || continue
    f="$d/app/outputs/apk/$FLAVOR/debug/$name"; [[ "$d" == "$ROOT/app/build" ]] && f="$d/outputs/apk/$FLAVOR/debug/$name"
    [[ -f "$f" && ( -z "$APK" || "$f" -nt "$APK" ) ]] && APK="$f"   # newest wins
  done
fi
[[ -n "$APK" && -f "$APK" ]] || { echo "install-on-phone.sh: no $FLAVOR debug APK found - build it first: scripts/build-here.sh" >&2; exit 2; }
echo "APK: $APK ($(date -r "$APK" '+%Y-%m-%d %H:%M %Z'), sha256 $(sha256sum "$APK" | cut -c1-12)...)"

if [[ -n "$PAIR" ]]; then
  [[ -n "$CODE" ]] || { echo "install-on-phone.sh: --pair needs HOST:PORT and the pairing CODE" >&2; exit 2; }
  adb pair "$PAIR" "$CODE" || { echo "install-on-phone.sh: pairing failed" >&2; exit 1; }
fi
if [[ -n "$CONNECT" ]]; then
  out="$(adb connect "$CONNECT" 2>&1)"; echo "$out"
  [[ "$out" == *"connected to"* ]] || { echo "install-on-phone.sh: adb connect $CONNECT failed" >&2; exit 1; }
  [[ -z "$SERIAL" ]] && SERIAL="$CONNECT"
fi

mapfile -t devices < <(adb devices | awk 'NR > 1 && $2 == "device" {print $1}')
mapfile -t others < <(adb devices | awk 'NR > 1 && NF >= 2 && $2 != "device" {print $1 " (" $2 ")"}')
echo "Devices: ${devices[*]:-none}"
(( ${#others[@]} )) && echo "Not ready: ${others[*]}  (unauthorized: accept the USB debugging prompt on the phone)"
[[ -n "$LIST" ]] && exit 0
if [[ -z "$SERIAL" ]]; then
  case ${#devices[@]} in
    0) echo "install-on-phone.sh: no phone attached. USB: enable Developer options > USB debugging and plug in." >&2
       echo "  Wi-Fi: --pair HOST:PORT CODE (once), then --connect HOST:PORT. See docs/INSTALL.md." >&2; exit 1 ;;
    1) SERIAL="${devices[0]}" ;;
    *) echo "install-on-phone.sh: several devices - pick one with --serial: ${devices[*]}" >&2; exit 2 ;;
  esac
fi
printf '%s\n' "${devices[@]}" | grep -qxF "$SERIAL" || { echo "install-on-phone.sh: $SERIAL is not a ready device" >&2; exit 1; }

# The default APK is arm64-v8a only (docs/BUILD-ABIS.md): warn before adb's own INSTALL_FAILED_NO_MATCHING_ABIS.
dev_abis="$(adb -s "$SERIAL" shell getprop ro.product.cpu.abilist | tr -d '\r')"
apk_abis="$(unzip -l "$APK" 'lib/*' 2>/dev/null | awk '{print $4}' | awk -F/ '/^lib\//{print $2}' | sort -u | tr '\n' ',')"
echo "Device $SERIAL: $(adb -s "$SERIAL" shell getprop ro.product.model | tr -d '\r'), Android $(adb -s "$SERIAL" shell getprop ro.build.version.release | tr -d '\r'), ABIs $dev_abis; APK ABIs ${apk_abis:-none}"
if [[ -n "$apk_abis" ]]; then
  ok=""; IFS=, read -ra da <<<"$dev_abis"
  for a in "${da[@]}"; do [[ ",$apk_abis" == *",$a,"* ]] && ok=1; done
  [[ -n "$ok" ]] || echo "install-on-phone.sh: WARNING: no common ABI - rebuild with scripts/build-here.sh --all-abis" >&2
fi
adb -s "$SERIAL" install -r "$APK" || { echo "install-on-phone.sh: install failed (a release build with another signature installed? uninstall it first)" >&2; exit 1; }
echo "install-on-phone.sh: installed on $SERIAL"
if [[ -n "$LAUNCH" ]]; then
  adb -s "$SERIAL" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 \
    && echo "install-on-phone.sh: launched"
fi
