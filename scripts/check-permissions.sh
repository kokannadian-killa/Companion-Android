#!/usr/bin/env bash
# Release gate: every sensitive permission in the FINAL (merged) app manifest must be named in docs/DATA_SAFETY.md.
#
# "Sensitive" = runtime-dangerous, special-access/appop, or a disclosure item (INTERNET). The list below is maintained
# by hand (Android has no offline API for protection levels). Add new permissions here when a module needs one.
#
# Usage: scripts/check-permissions.sh [--manifest FILE | --apk FILE] [--doc FILE]
#   Default manifest: $VERIFY_BUILD_ROOT/app/intermediates/{merged,packaged}_manifests/debug/**/AndroidManifest.xml,
#   falling back to `aapt2 dump permissions` on the debug APK.
# Output: details, then a final line "RESULT: <markdown cell>" (verify.sh puts that in its Permissions row).
# Exit: 0 = every sensitive permission is mentioned, 1 = something is undeclared, 2 = no manifest/APK to read.
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_ROOT="${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}"
DOC="$ROOT/docs/DATA_SAFETY.md"
MANIFEST=""; APK=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --manifest) MANIFEST="${2:?}"; shift 2 ;;
    --apk) APK="${2:?}"; shift 2 ;;
    --doc) DOC="${2:?}"; shift 2 ;;
    *) echo "unknown arg: $1" >&2; exit 2 ;;
  esac
done

# class: dangerous (runtime prompt), special (Settings special access / appop / Play-restricted), disclosure.
# Entries ending in * are prefixes.
SENSITIVE="
dangerous POST_NOTIFICATIONS
dangerous READ_CALENDAR
dangerous WRITE_CALENDAR
dangerous RECORD_AUDIO
dangerous CAMERA
dangerous READ_CONTACTS
dangerous WRITE_CONTACTS
dangerous GET_ACCOUNTS
dangerous ACCESS_FINE_LOCATION
dangerous ACCESS_COARSE_LOCATION
dangerous ACCESS_BACKGROUND_LOCATION
dangerous ACCESS_MEDIA_LOCATION
dangerous READ_PHONE_STATE
dangerous READ_PHONE_NUMBERS
dangerous CALL_PHONE
dangerous ANSWER_PHONE_CALLS
dangerous READ_CALL_LOG
dangerous WRITE_CALL_LOG
dangerous PROCESS_OUTGOING_CALLS
dangerous ADD_VOICEMAIL
dangerous USE_SIP
dangerous ACCEPT_HANDOVER
dangerous SEND_SMS
dangerous RECEIVE_SMS
dangerous READ_SMS
dangerous RECEIVE_MMS
dangerous RECEIVE_WAP_PUSH
dangerous READ_EXTERNAL_STORAGE
dangerous WRITE_EXTERNAL_STORAGE
dangerous READ_MEDIA_*
dangerous BODY_SENSORS
dangerous BODY_SENSORS_BACKGROUND
dangerous ACTIVITY_RECOGNITION
dangerous NEARBY_WIFI_DEVICES
dangerous UWB_RANGING
dangerous BLUETOOTH_*
special SCHEDULE_EXACT_ALARM
special USE_EXACT_ALARM
special USE_FULL_SCREEN_INTENT
special SYSTEM_ALERT_WINDOW
special QUERY_ALL_PACKAGES
special MANAGE_EXTERNAL_STORAGE
special MANAGE_MEDIA
special REQUEST_INSTALL_PACKAGES
special REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
special PACKAGE_USAGE_STATS
special WRITE_SETTINGS
special BIND_ACCESSIBILITY_SERVICE
special BIND_NOTIFICATION_LISTENER_SERVICE
special FOREGROUND_SERVICE*
disclosure INTERNET
"

# Must NEVER be in the manifest, whatever the docs say. The overlay never opens the mic: push-to-talk records only on
# the app's own foreground screen, so there's no microphone foreground service (docs/qa/overlay-test-plan.md O67).
FORBIDDEN="FOREGROUND_SERVICE_MICROPHONE"

find_manifest() {
  local d
  for d in merged_manifests packaged_manifests; do
    # play flavor first (merged_manifests/playDebug/...), then a flavorless debug/ layout.
    { find "$BUILD_ROOT/app/intermediates/$d" -path '*playDebug*' -name AndroidManifest.xml 2>/dev/null | sort
      find "$BUILD_ROOT/app/intermediates/$d" -path '*debug*' -name AndroidManifest.xml 2>/dev/null | sort; } | head -1
  done | head -1
}

PERMS=""; SOURCE=""
if [[ -z "$MANIFEST" && -z "$APK" ]]; then
  MANIFEST="$(find_manifest)"
  [[ -z "$MANIFEST" ]] && APK="$(find "$BUILD_ROOT/app/outputs/apk/play/debug" "$BUILD_ROOT/app/outputs/apk/debug" -name '*.apk' 2>/dev/null | head -1)"
fi
if [[ -n "$MANIFEST" ]]; then
  [[ -f "$MANIFEST" ]] || { echo "no such manifest: $MANIFEST"; echo "RESULT: ❌ merged manifest not found"; exit 2; }
  # uses-permission and uses-permission-sdk-23; tolerate attributes on any line.
  PERMS="$(tr '\n' ' ' <"$MANIFEST" | grep -oE '<uses-permission(-sdk-23)?[^>]*>' |
    grep -oE 'android:name="[^"]+"' | sed -E 's/android:name="([^"]+)"/\1/' | sort -u)"
  SOURCE="${MANIFEST#"$ROOT"/}"
elif [[ -n "$APK" && -f "$APK" ]]; then
  AAPT2="$(ls -d "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/nonexistent}}"/build-tools/*/aapt2 2>/dev/null | sort -V | tail -1)"
  [[ -x "$AAPT2" ]] || { echo "aapt2 not found"; echo "RESULT: ❌ no merged manifest and no aapt2"; exit 2; }
  PERMS="$("$AAPT2" dump permissions "$APK" | grep -oE "uses-permission[^:]*: name='[^']+'" | sed -E "s/.*name='([^']+)'/\1/" | sort -u)"
  SOURCE="aapt2 dump permissions ${APK#"$ROOT"/}"
else
  echo "RESULT: ❌ no merged manifest or debug APK (did assembleDebug run?)"; exit 2
fi
[[ -f "$DOC" ]] || { echo "RESULT: ❌ ${DOC#"$ROOT"/} is missing"; exit 1; }

classify() { # $1 = short name -> prints class or nothing
  local cls pat
  while read -r cls pat; do
    [[ -z "$cls" ]] && continue
    if [[ "$pat" == *\* ]]; then [[ "$1" == "${pat%\*}"* ]] && { echo "$cls"; return; }
    elif [[ "$1" == "$pat" ]]; then echo "$cls"; return; fi
  done <<<"$SENSITIVE"
}

echo "Permissions in ${SOURCE}:"
MISSING=(); FOUND=(); OTHER=()
while read -r full; do
  [[ -z "$full" ]] && continue
  short="${full##*.}"
  cls="$(classify "$short")"
  if [[ -z "$cls" ]]; then OTHER+=("$short"); echo "  -        $full"; continue; fi
  if grep -qwF -- "$short" "$DOC"; then
    FOUND+=("$short"); echo "  ok  [$cls] $full"
  else
    MISSING+=("$short"); echo "  MISSING [$cls] $full: not mentioned in ${DOC#"$ROOT"/}"
  fi
done <<<"$PERMS"
TODOS="$(grep -cE 'TODO\(Store\)' "$DOC" || true)"
echo "Not classified as sensitive (normal/signature, not gated): ${OTHER[*]:-none}"

BANNED=()
for f in $FORBIDDEN; do
  if grep -qxE "(android\.permission\.)?$f" <<<"$PERMS"; then BANNED+=("$f"); echo "  FORBIDDEN $f: must not be declared"; fi
done
# Same rule for the service attribute (only visible when reading a manifest, not aapt2 permissions).
if [[ -n "$MANIFEST" ]] && tr '\n' ' ' <"$MANIFEST" | grep -oE 'foregroundServiceType="[^"]*"' | grep -q microphone; then
  BANNED+=("foregroundServiceType=microphone"); echo "  FORBIDDEN foregroundServiceType=microphone on a service"
fi
if [[ ${#BANNED[@]} -gt 0 ]]; then
  echo "RESULT: ❌ forbidden: \`$(IFS=,; echo "${BANNED[*]}")\` (the overlay must not use a microphone FGS)"
  exit 1
fi

if [[ ${#MISSING[@]} -gt 0 ]]; then
  echo "RESULT: ❌ undeclared in DATA_SAFETY.md: \`$(IFS=,; echo "${MISSING[*]}")\` (${#FOUND[@]} ok)"
  exit 1
fi
CELL="✅ ${#FOUND[@]} sensitive, all in DATA_SAFETY.md: \`$(IFS=,; echo "${FOUND[*]:-none}")\`"
[[ "${TODOS:-0}" -gt 0 ]] && CELL+=" (⚠️ ${TODOS} TODO(Store) in doc)"
echo "RESULT: $CELL"
