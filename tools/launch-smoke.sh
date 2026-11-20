#!/usr/bin/env bash
# Launch smoke gate, device half (docs/qa/LAUNCH-SMOKE-GATE.md). adb only: never starts an emulator, never publishes.
#
# Usage: tools/launch-smoke.sh --apk NEW.apk [--prev OLD.apk]... [--serial SERIAL] [--out DIR] [--wait SECS]
#                              [--no-seed] [--keep-installed]
#        tools/launch-smoke.sh --self-test          (no adb: checks the log classifier on canned logcat)
#   --apk NEW.apk     the candidate APK under test (required)
#   --prev OLD.apk    a previously published APK; each one adds an upgrade case OLD -> NEW (repeatable, in order)
#   --serial SERIAL   pick one device/emulator (as listed by `adb devices`); default: the only one attached
#   --out DIR         where logcat, am start output and summary.md go (default: ./launch-smoke-out/<UTC time>)
#   --wait SECS       how long the app must stay alive after `am start -W` (default 15)
#   --no-seed         upgrade cases: don't write the returning-user state (see below) before installing NEW
#   --keep-installed  leave NEW installed at the end (default: leave it installed too; this flag is the explicit form)
#
# Cases:
#   fresh             adb uninstall PKG; adb install NEW; am start -W the launcher; wait; assert alive + clean logcat.
#   upgrade:<old>     adb uninstall PKG; adb install OLD; launch OLD (same checks, reported separately); seed the
#                     returning-user state (age confirmed, AI notice acknowledged, onboarding done, one reminder and
#                     one note, the same shapes as app/src/test/.../launch/LaunchSmokeTest.kt) with `run-as` (debuggable
#                     APKs only) so the next launch goes straight to the chat screen like a real returning user;
#                     relaunch OLD; then adb install -r NEW (data kept) and launch NEW; assert alive + clean logcat.
#                     Same versionCode is a normal -r update. A lower versionCode (INSTALL_FAILED_VERSION_DOWNGRADE) is
#                     retried once with -r -d and reported. A different signing key (INSTALL_FAILED_UPDATE_INCOMPATIBLE)
#                     is a FAIL: the script never uninstalls to get past it, because that is not an upgrade.
#   "Clean logcat" = no "FATAL EXCEPTION" / "Fatal signal" / "ANR in" for PKG and no am_crash / am_anr event for PKG
#   in any buffer, the process is alive (pidof) after --wait, and `am start -W` reported Status: ok.
#
# Exit: 0 every case PASS; 1 any FAIL; 2 usage / adb / APK problem (e.g. the device ABI can't run the APK).
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# ---- log classifier (pure; used by the cases and by --self-test) ----
# crash_lines PKG FILE: prints the lines that make a launch FAIL; empty = clean.
crash_lines() {
  local pkg="$1" file="$2"
  awk -v pkg="$pkg" '
    /FATAL EXCEPTION/ { fatal = NR; next }
    fatal && NR <= fatal + 3 && index($0, "Process: " pkg) { print "FATAL EXCEPTION: " $0; fatal = 0; next }
    index($0, "ANR in " pkg) { print; next }
    /Fatal signal/ && index($0, pkg) { print; next }
    /am_crash|am_anr/ && index($0, pkg) { print; next }
  ' "$file"
}

if [[ "${1:-}" == "--self-test" ]]; then
  T="$(mktemp -d /tmp/launch-smoke-selftest.XXXXXX)"; F=0
  ok() { if eval "$2"; then echo "ok   $1"; else echo "FAIL $1"; F=$((F + 1)); fi; }
  printf '%s\n' "11-19 22:00:00.000  123  123 E AndroidRuntime: FATAL EXCEPTION: main" \
    "11-19 22:00:00.000  123  123 E AndroidRuntime: Process: com.example.app, PID: 123" \
    "11-19 22:00:00.000  123  123 E AndroidRuntime: java.lang.IllegalStateException: boom" > "$T/crash.txt"
  printf '%s\n' "11-19 22:00:00.000  123  123 E AndroidRuntime: FATAL EXCEPTION: main" \
    "11-19 22:00:00.000  123  123 E AndroidRuntime: Process: com.other.app, PID: 123" > "$T/other.txt"
  printf '%s\n' "11-19 22:00:00.000  500  600 E ActivityManager: ANR in com.example.app (com.example.app/.Main)" > "$T/anr.txt"
  printf '%s\n' "11-19 22:00:00.000  500  600 I am_crash: [123,0,com.example.app,1,java.lang.RuntimeException]" > "$T/event.txt"
  printf '%s\n' "11-19 22:00:00.000  123  123 F libc    : Fatal signal 11 (SIGSEGV), code 1 in tid 123 (com.example.app)" > "$T/sig.txt"
  printf '%s\n' "11-19 22:00:00.000  123  123 I ActivityTaskManager: Displayed com.example.app/.Main: +1s" > "$T/clean.txt"
  ok "Java crash of PKG is caught" '[[ -n "$(crash_lines com.example.app "$T/crash.txt")" ]]'
  ok "a crash of another app is ignored" '[[ -z "$(crash_lines com.example.app "$T/other.txt")" ]]'
  ok "ANR in PKG is caught" '[[ -n "$(crash_lines com.example.app "$T/anr.txt")" ]]'
  ok "am_crash event for PKG is caught" '[[ -n "$(crash_lines com.example.app "$T/event.txt")" ]]'
  ok "native Fatal signal for PKG is caught" '[[ -n "$(crash_lines com.example.app "$T/sig.txt")" ]]'
  ok "a clean launch log passes" '[[ -z "$(crash_lines com.example.app "$T/clean.txt")" ]]'
  rm -rf "$T"
  (( F == 0 )) && echo "launch-smoke.sh --self-test: all passed" || echo "launch-smoke.sh --self-test: $F failed"
  exit $(( F > 0 ))
fi

NEW=""; PREVS=(); SERIAL=""; OUT=""; WAIT=15; SEED=1
while (( $# )); do
  case "$1" in
    --apk) NEW="$2"; shift ;;
    --prev) PREVS+=("$2"); shift ;;
    --serial) SERIAL="$2"; shift ;;
    --out) OUT="$2"; shift ;;
    --wait) WAIT="$2"; shift ;;
    --no-seed) SEED=0 ;;
    --keep-installed) ;;
    -h|--help) sed -n '2,33p' "$0"; exit 0 ;;
    *) echo "launch-smoke.sh: unknown argument $1 (see --help)" >&2; exit 2 ;;
  esac
  shift
done
[[ -n "$NEW" && -f "$NEW" ]] || { echo "launch-smoke.sh: --apk NEW.apk is required and must exist" >&2; exit 2; }
for p in "${PREVS[@]}"; do [[ -f "$p" ]] || { echo "launch-smoke.sh: --prev $p does not exist" >&2; exit 2; }; done
[[ "$WAIT" =~ ^[0-9]+$ ]] || { echo "launch-smoke.sh: --wait must be whole seconds" >&2; exit 2; }

[[ -f "$ROOT/scripts/env-here.sh" ]] && source "$ROOT/scripts/env-here.sh"
command -v adb >/dev/null || { echo "launch-smoke.sh: adb not found" >&2; exit 2; }
AAPT2="$(ls -d "${ANDROID_HOME:-/nonexistent}"/build-tools/*/aapt2 2>/dev/null | sort -V | tail -1)"
[[ -x "$AAPT2" ]] || { echo "launch-smoke.sh: aapt2 not found under \$ANDROID_HOME/build-tools" >&2; exit 2; }

OUT="${OUT:-./launch-smoke-out/$(date -u +%Y%m%dT%H%M%SZ)}"
mkdir -p "$OUT" || exit 2
ADB=(adb); [[ -n "$SERIAL" ]] && ADB=(adb -s "$SERIAL")
"${ADB[@]}" get-state >/dev/null 2>&1 || { echo "launch-smoke.sh: no device (or more than one without --serial): $(adb devices | tr '\n' ' ')" >&2; exit 2; }

badging() { "$AAPT2" dump badging "$1" 2>/dev/null; }
apk_pkg() { badging "$1" | sed -n "s/^package: name='\([^']*\)'.*/\1/p"; }
apk_vc() { badging "$1" | sed -n "s/^package: .*versionCode='\([^']*\)'.*/\1/p"; }
apk_vn() { badging "$1" | sed -n "s/^package: .*versionName='\([^']*\)'.*/\1/p"; }
apk_launcher() { badging "$1" | sed -n "s/^launchable-activity: name='\([^']*\)'.*/\1/p" | head -1; }
apk_abis() { badging "$1" | sed -n "s/^native-code: //p" | tr -d "'"; }

PKG="$(apk_pkg "$NEW")"; ACT="$(apk_launcher "$NEW")"
[[ -n "$PKG" && -n "$ACT" ]] || { echo "launch-smoke.sh: can't read package / launcher activity from $NEW" >&2; exit 2; }
DEV_ABIS="$("${ADB[@]}" shell getprop ro.product.cpu.abilist | tr -d '\r')"
DEV_SDK="$("${ADB[@]}" shell getprop ro.build.version.sdk | tr -d '\r')"
DEV_MODEL="$("${ADB[@]}" shell getprop ro.product.model | tr -d '\r')"
for apk in "$NEW" "${PREVS[@]}"; do
  [[ "$(apk_pkg "$apk")" == "$PKG" ]] || { echo "launch-smoke.sh: $apk is $(apk_pkg "$apk"), not $PKG" >&2; exit 2; }
  abis="$(apk_abis "$apk")"; match=""
  [[ -z "$abis" ]] && match=1
  for a in $abis; do [[ ",$DEV_ABIS," == *",$a,"* ]] && match=1; done
  if [[ -z "$match" ]]; then
    echo "launch-smoke.sh: ABI MISMATCH: $apk has native code for [$abis] but the device supports [$DEV_ABIS]." >&2
    echo "  The install would fail with INSTALL_FAILED_NO_MATCHING_ABIS. On an x86_64 emulator build the APK with" >&2
    echo "  -PallAbis=true (adds x86_64), or run this on an arm64 phone." >&2
    exit 2
  fi
done

SUMMARY="$OUT/summary.md"; FAILS=0
{
  echo "# Launch smoke: $(apk_vn "$NEW") (versionCode $(apk_vc "$NEW"))"
  echo
  echo "- Device: $DEV_MODEL, SDK $DEV_SDK, ABIs $DEV_ABIS${SERIAL:+, serial $SERIAL}"
  echo "- Package: $PKG, launcher $ACT, wait ${WAIT}s"
  echo "- Started: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo
  echo "| Case | Step | Result | Detail |"
  echo "|---|---|---|---|"
} > "$SUMMARY"
row() { echo "| $1 | $2 | $3 | $4 |" >> "$SUMMARY"; echo "[$1] $2: $3 $4"; }

# install_apk CASE STEP APK [-r]: prints why when the package manager rejects it. Returns 0 on success.
install_apk() {
  local case="$1" step="$2" apk="$3" mode="${4:-}" out
  out="$("${ADB[@]}" install $mode "$apk" 2>&1)"; echo "$out" > "$OUT/$case-$step-install.txt"
  if [[ "$out" == *Success* ]]; then row "$case" "$step" PASS "installed $(basename "$apk") ${mode:-}"; return 0; fi
  case "$out" in
    *INSTALL_FAILED_VERSION_DOWNGRADE*)
      row "$case" "$step" WARN "REJECTED: versionCode downgrade; retrying with -r -d"
      out="$("${ADB[@]}" install -r -d "$apk" 2>&1)"; echo "$out" >> "$OUT/$case-$step-install.txt"
      [[ "$out" == *Success* ]] && { row "$case" "$step" PASS "installed with -r -d"; return 0; } ;;
    *INSTALL_FAILED_UPDATE_INCOMPATIBLE*)
      row "$case" "$step" FAIL "REJECTED: signing key differs from the installed app (not an upgrade; not uninstalling)"; return 1 ;;
    *INSTALL_FAILED_NO_MATCHING_ABIS*)
      row "$case" "$step" FAIL "REJECTED: no native code for this device ABI ($DEV_ABIS)"; return 1 ;;
  esac
  row "$case" "$step" FAIL "REJECTED: $(echo "$out" | grep -E 'Failure|Error' | head -1 | tr '|' '/')"; return 1
}

# launch_check CASE STEP: cold-start the launcher, wait, then check process, am start status and logcat.
launch_check() {
  local case="$1" step="$2" log="$OUT/$1-$2-logcat.txt" am pid bad
  "${ADB[@]}" shell am force-stop "$PKG" >/dev/null 2>&1
  "${ADB[@]}" logcat -b all -c >/dev/null 2>&1 || "${ADB[@]}" logcat -c >/dev/null 2>&1
  am="$("${ADB[@]}" shell am start -W -n "$PKG/$ACT" 2>&1 | tr -d '\r')"; echo "$am" > "$OUT/$case-$step-amstart.txt"
  sleep "$WAIT"
  pid="$("${ADB[@]}" shell pidof "$PKG" 2>/dev/null | tr -d '\r')"
  "${ADB[@]}" logcat -b all -d -v threadtime > "$log" 2>&1
  "${ADB[@]}" shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' > "$OUT/$case-$step-resumed.txt"
  bad="$(crash_lines "$PKG" "$log")"
  if [[ -n "$bad" ]]; then
    echo "$bad" > "$OUT/$case-$step-crash.txt"
    grep -A40 'FATAL EXCEPTION' "$log" | grep -m1 -B2 -A40 "Process: $PKG" > "$OUT/$case-$step-stack.txt" 2>/dev/null
    row "$case" "$step" FAIL "crash/ANR in logcat: $(echo "$bad" | head -1 | cut -c1-160 | tr '|' '/') (see $case-$step-stack.txt)"; return 1
  fi
  if [[ "$am" != *"Status: ok"* ]]; then row "$case" "$step" FAIL "am start -W did not report Status: ok (see $case-$step-amstart.txt)"; return 1; fi
  if [[ -z "$pid" ]]; then row "$case" "$step" FAIL "process not alive after ${WAIT}s (no crash line; check $case-$step-logcat.txt)"; return 1; fi
  row "$case" "$step" PASS "alive (pid $pid) after ${WAIT}s, $(grep -m1 TotalTime <<<"$am" | tr -d ' ')"
  return 0
}

# seed_returning_user CASE: the state a user past the age screen, AI notice and onboarding has (debuggable APK only).
seed_returning_user() {
  local case="$1" now day safety onboarding reminders notes
  now="$(( $(date +%s) * 1000 ))"; day=86400000
  safety="<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name=\"age_confirmed_adult\" value=\"true\" /><string name=\"age_confirmed_on\">2026-11-16</string><boolean name=\"onboarding_notice_acknowledged\" value=\"true\" /><long name=\"last_activity_at\" value=\"$((now - 60000))\" /><long name=\"ai_notice_last_shown_at\" value=\"$((now - 120000))\" /></map>"
  onboarding="<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name=\"done_v1\" value=\"true\" /></map>"
  reminders="{\"version\":2,\"reminders\":[{\"id\":\"r-weekly\",\"text\":\"gym\",\"at_epoch_ms\":$((now + 2 * day)),\"created_at_epoch_ms\":$((now - day)),\"repeat\":{\"freq\":\"weekly\",\"days\":[\"MON\",\"WED\"]},\"zone\":\"America/Edmonton\",\"anchor\":\"2026-11-16T07:30\",\"occurrence\":3}]}"
  notes="{\"version\":1,\"notes\":[{\"id\":\"n1\",\"title\":null,\"body\":\"buy milk\",\"created_at_epoch_ms\":$((now - day)),\"ai_written\":true}]}"
  "${ADB[@]}" shell am force-stop "$PKG" >/dev/null 2>&1
  put() { "${ADB[@]}" shell "run-as $PKG sh -c 'mkdir -p shared_prefs files && echo $(printf '%s' "$2" | base64 | tr -d '\n') | base64 -d > $1'" 2>&1; }
  local err=""
  err+="$(put shared_prefs/safety.xml "$safety")"
  err+="$(put shared_prefs/onboarding.xml "$onboarding")"
  err+="$(put files/companion_reminders.json "$reminders")"
  err+="$(put files/companion_notes.json "$notes")"
  if [[ -n "$err" ]]; then row "$case" seed WARN "run-as failed (not debuggable?): $(echo "$err" | head -1 | tr '|' '/'); upgrade runs from first-launch state only"; return 0; fi
  row "$case" seed PASS "returning-user state written (safety, onboarding, 1 reminder, 1 note)"
}

# ---- fresh install ----
"${ADB[@]}" uninstall "$PKG" >/dev/null 2>&1
if install_apk fresh install "$NEW"; then launch_check fresh launch || FAILS=$((FAILS + 1)); else FAILS=$((FAILS + 1)); fi

# ---- upgrades ----
for old in "${PREVS[@]}"; do
  c="upgrade-$(apk_vn "$old" | tr -c 'A-Za-z0-9._\n' '-')"
  "${ADB[@]}" uninstall "$PKG" >/dev/null 2>&1
  install_apk "$c" install-old "$old" || { FAILS=$((FAILS + 1)); continue; }
  launch_check "$c" launch-old || row "$c" launch-old INFO "the OLD build failed too (not counted against NEW)"
  if (( SEED )); then seed_returning_user "$c"; launch_check "$c" relaunch-old-seeded || row "$c" relaunch-old-seeded INFO "OLD fails with returning-user state too (not counted against NEW)"; fi
  if install_apk "$c" install-new-r "$NEW" -r; then launch_check "$c" launch-new || FAILS=$((FAILS + 1)); else FAILS=$((FAILS + 1)); fi
done

{ echo; echo "Result: $([[ $FAILS -eq 0 ]] && echo PASS || echo "FAIL ($FAILS case(s))"). Logs: $OUT"; } >> "$SUMMARY"
echo "launch-smoke.sh: $([[ $FAILS -eq 0 ]] && echo PASS || echo "FAIL ($FAILS)"); summary $SUMMARY"
exit $(( FAILS > 0 ))
