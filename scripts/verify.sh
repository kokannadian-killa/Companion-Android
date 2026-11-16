#!/usr/bin/env bash
# Local merge gate while GitHub Actions is unavailable.
# First the doc links gate (scripts/check-doc-links.sh --self-test, then the real check: relative links and #anchors in
# docs/ and README.md) and the FR copy gate (scripts/check-fr-copy.sh --self-test, then the real check: French overclaims
# and listing words in docs/fr and values-fr*/strings*.xml) and the EN copy gate (scripts/check-en-copy.sh, same shape:
# ReleaseCopyCheckTest's banned phrases in the public EN docs). All run before the lock and Gradle and fail fast: a failure
# prints the summary and exits 1 without building (skipped with --tests-only, like the other release gates).
# With them, the release notes check (scripts/check-release-notes.sh: PRs merged to origin/main after the Range sha in
# docs/qa/RELEASE-NOTES-NEXT.md that have no [#N]: link ref) is report only: main moves with every merge, so notes that
# lag behind show ⚠️ in the summary but never fail verify. Only its --self-test failing does. It runs with --both, so
# the row also shows the --full check (PRs from the latest tag up to the Range sha), which flags a real gap in the notes.
# Then it runs `./gradlew assembleDebug test lintDebug :app:lintPlayDebug spotlessCheck` with its own build dir and 2 workers
# (--continue, so one failure doesn't hide the others), then the permissions gate (scripts/check-permissions.sh,
# merged manifest vs docs/DATA_SAFETY.md), the public pages gate (scripts/check-site.sh, site/ vs docs), the bundled
# notices gate (scripts/check-bundled-notices.sh, Play Billing build), the step refs gate (scripts/check-test-apk-refs.sh,
# docs/code refs and TEST_APK.md numbering, plus its --self-test), then prints a Markdown summary to paste into PRs.
#
# Usage: scripts/verify.sh [--out FILE] [--fast] [--tests-only] [--no-wait] [extra gradle args...]
#   --fast             skip Android Lint (format check, build and unit tests still run)
#   --tests-only       run only the unit tests (`test`): no APK, lint, format or release gates (flaky audits;
#                      add --rerun-tasks to force every test to run again). Not a merge gate.
#   --no-wait          exit 75 at once if another verify holds the machine-wide lock, instead of waiting
#   --self-test        check the COMPANION_BUILD_DIR, disk and memory guards (below) without Gradle or the lock
#   --mem-check        only run the memory guard (no lock, no Gradle): prints one line, exit 0 if OK, 1 if not
#   --disk-check       the same for the disk guard (>= 8192 MiB free on /)
#   --lock-path        print the lock file this run would take (no lock, no Gradle) and exit: the shared box's
#                      /workspace/companion/.verify.lock, or a runner-local file where /workspace/companion doesn't exist
#   COMPANION_LOCK_HELD  exported as this script's PID once it holds the lock, so helper scripts it runs
#                      (check-bundled-notices.sh, ...) see the lock is already held and don't flock again (deadlock);
#                      see scripts/lib/lock-guard.sh for how they validate it.
#   Memory guard: Gradle starts only when MemAvailable (/proc/meminfo, or the file in COMPANION_MEMINFO for tests) is
#                      at least COMPANION_MIN_MEM_MIB MiB (default 4096). Checked before the lock and again right after
#                      it is acquired (waiting can take minutes); a failure exits 3 with the available and required MiB.
#   Disk guard: the same two points also need >= 8192 MiB free on / (env.sh's companion_disk_ok rule); exit 3 too.
#   VERIFY_BUILD_ROOT  where build outputs go (default: <repo>/.verify-build)
#   COMPANION_BUILD_DIR is ignored: build.gradle.kts would move every build dir there, away from VERIFY_BUILD_ROOT where
#                      this script reads tests, lint, the manifest and the APK. Gradle runs under
#                      `env -u COMPANION_BUILD_DIR` (as in check-bundled-notices.sh) and a set value prints one warning.
#   Toolchain: scripts/lib/toolchain-env.sh picks scripts/env-here.sh's clean toolchain when it exists, else
#   /workspace/companion/env.sh (only without JAVA_HOME), else the caller's; it stops if anything resolves into Lillith.
#
# One verify at a time per machine: every worktree takes an flock on the same absolute path
# (/workspace/companion/.verify.lock), and a second run waits for the first to finish (two full builds at once have
# run the 16 GB box out of memory). The holder (worktree, PID, start time) is written to .verify.lock.holder so a
# waiting run can say who it is waiting for. The lock is a file descriptor, so the kernel releases it however this
# script ends; the EXIT/INT/TERM traps also stop our own Gradle and clear the holder line.
# No daemons are left behind: Gradle runs with --no-daemon and Kotlin compiles in-process (no KotlinCompileDaemon).
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2
# The lock path comes from lock-guard.sh (LG_LOCK_FILE), so verify.sh and the helpers it runs always agree: the shared
# box's /workspace/companion/.verify.lock when /workspace/companion exists, else a runner-local file (a CI runner).
# Sourcing only sets variables and functions; nothing is locked here.
# shellcheck source-path=SCRIPTDIR source=lib/lock-guard.sh
source "$ROOT/scripts/lib/lock-guard.sh"

# Gradle always runs under this prefix, so COMPANION_BUILD_DIR can't override the init script's build dirs.
GRADLE_ENV=(env -u COMPANION_BUILD_DIR)
env_guard_warning() {
  [[ -n "${COMPANION_BUILD_DIR:-}" ]] || return 0
  echo "verify.sh: WARNING: ignoring COMPANION_BUILD_DIR=$COMPANION_BUILD_DIR (Gradle runs without it); results go to VERIFY_BUILD_ROOT=${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}" >&2
}

# Memory guard. Two full builds at once, or one next to other agents' builds, have run the 16 GB box out of memory and
# killed Gradle mid-run ("daemon disappeared"), so don't start one without headroom.
MEMINFO="${COMPANION_MEMINFO:-/proc/meminfo}"
MIN_MEM_MIB="${COMPANION_MIN_MEM_MIB:-4096}"
# mem_avail_mib: MemAvailable in MiB (kB / 1024, rounded down); exit 1 if the file or field is missing.
mem_avail_mib() { awk '/^MemAvailable:/ { print int($2 / 1024); found = 1; exit } END { exit !found }' "$MEMINFO" 2>/dev/null; }
# mem_guard WHEN: prints one line; returns 0 if MemAvailable >= MIN_MEM_MIB, 1 otherwise (also on a bad threshold).
mem_guard() {
  local when="$1" avail
  if ! [[ "$MIN_MEM_MIB" =~ ^[0-9]+$ ]]; then
    echo "verify.sh: LOW MEMORY guard: COMPANION_MIN_MEM_MIB='$MIN_MEM_MIB' is not a whole number of MiB - stop"; return 1
  fi
  if ! avail="$(mem_avail_mib)" || [[ -z "$avail" ]]; then
    echo "verify.sh: LOW MEMORY $when: can't read MemAvailable from $MEMINFO (need >= $MIN_MEM_MIB MiB) - stop"; return 1
  fi
  if (( avail < MIN_MEM_MIB )); then
    echo "verify.sh: LOW MEMORY $when: MemAvailable $avail MiB, need >= $MIN_MEM_MIB MiB - stop (Gradle not started)"
    return 1
  fi
  echo "verify.sh: memory OK $when: MemAvailable $avail MiB (>= $MIN_MEM_MIB MiB)"
}

# disk_guard WHEN: the same rule as env.sh's companion_disk_ok (>= 8192 MiB free on /), so verify.sh enforces it even
# when it's run without the release script. MiB, not -B1G: -B1G rounds up (7.2G read as 8).
disk_guard() {
  local free; free="$(df --output=avail -B1M / 2>/dev/null | tail -1 | tr -d ' ')"
  if ! [[ "$free" =~ ^[0-9]+$ ]] || (( free < 8192 )); then
    echo "verify.sh: LOW DISK $1: ${free:-?} MiB free on /, need >= 8192 MiB - stop (Gradle not started)"; return 1
  fi
  echo "verify.sh: disk OK $1: $free MiB free (>= 8192 MiB)"
}

# kotlin_ic_hint RC LOG ARGS...: prints a one-line hint when Gradle failed (RC != 0) and LOG has a Kotlin
# "Unresolved reference": after an OOM-killed build that is often a stale Kotlin incremental cache, not a code error.
# Prints nothing otherwise. ARGS are the extra Gradle args of this run (to see if incremental is already off).
# Not on by default: -Pkotlin.incremental=false recompiles every module from scratch (slower, more memory).
kotlin_ic_hint() {
  local rc="$1" log="$2"; shift 2
  [[ "$rc" -ne 0 && -f "$log" ]] && grep -q 'Unresolved reference' "$log" || return 0
  if [[ " $* " == *" -Pkotlin.incremental=false "* ]]; then
    echo "Kotlin \"Unresolved reference\" even with -Pkotlin.incremental=false: a real compile error, not a stale incremental cache"
  else
    echo "Kotlin \"Unresolved reference\": often a stale Kotlin incremental cache after an OOM-killed build. Re-run with \`scripts/verify.sh ... -Pkotlin.incremental=false\` (see docs/CONTRIBUTING.md, Troubleshooting)"
  fi
}

if [[ "${1:-}" == "--disk-check" ]]; then
  disk_guard "(check only)"; exit $?
fi
if [[ "${1:-}" == "--mem-check" ]]; then
  mem_guard "(check only)"; exit $?
fi
if [[ "${1:-}" == "--lock-path" ]]; then
  echo "$LG_LOCK_FILE"; exit 0
fi

if [[ "${1:-}" == "--self-test" ]]; then
  F=0
  check() { if eval "$2"; then echo "ok   $1"; else echo "FAIL $1"; F=$((F + 1)); fi; }
  W="$(COMPANION_BUILD_DIR=/tmp/dummy-cbd VERIFY_BUILD_ROOT=/tmp/dummy-vbr env_guard_warning 2>&1)"
  check "set COMPANION_BUILD_DIR prints one warning naming it and VERIFY_BUILD_ROOT" \
    '[[ "$W" == *"WARNING: ignoring COMPANION_BUILD_DIR=/tmp/dummy-cbd"*"VERIFY_BUILD_ROOT=/tmp/dummy-vbr"* && $(printf "%s\n" "$W" | wc -l) -eq 1 ]]'
  W="$(env -u COMPANION_BUILD_DIR bash -c "$(declare -f env_guard_warning); ROOT=/r; env_guard_warning" 2>&1)"
  check "unset COMPANION_BUILD_DIR prints nothing" '[[ -z "$W" ]]'
  W="$(COMPANION_BUILD_DIR="" env_guard_warning 2>&1)"
  check "empty COMPANION_BUILD_DIR (ignored by build.gradle.kts too) prints nothing" '[[ -z "$W" ]]'
  check "COMPANION_BUILD_DIR is absent from the Gradle env" \
    '! COMPANION_BUILD_DIR=/tmp/dummy-cbd "${GRADLE_ENV[@]}" printenv COMPANION_BUILD_DIR >/dev/null'
  BARE="$(grep -nE '^[^#]*\./gradlew ' "${BASH_SOURCE[0]}" | grep -vF '"${GRADLE_ENV[@]}" ./gradlew' | grep -vF 'spotlessApply')"
  check "every Gradle run in verify.sh starts with \"\${GRADLE_ENV[@]}\"" '[[ -z "$BARE" ]]'
  [[ -n "$BARE" ]] && echo "     $BARE"
  # Memory guard on fake meminfo files (temp dir, removed at the end; nothing else is touched).
  MT="$(mktemp -d /tmp/verify-memguard.XXXXXX)"
  fake() { printf 'MemTotal:       16386048 kB\nMemFree:          812000 kB\n%s' "$2" > "$MT/$1"; }
  fake below "MemAvailable:    $((4095 * 1024 + 1023)) kB\n"   # 4095.99 MiB rounds down to 4095
  fake at    "MemAvailable:    $((4096 * 1024)) kB\n"
  fake above "MemAvailable:    $((6000 * 1024)) kB\n"
  fake missing "Buffers:          100000 kB\n"
  mg() { COMPANION_MEMINFO="$MT/$1" COMPANION_MIN_MEM_MIB="${2:-4096}" bash "${BASH_SOURCE[0]}" --mem-check 2>&1; }
  W="$(mg below)"; RC=$?
  check "mem: 4095 MiB < 4096 fails and names both numbers" '[[ $RC -ne 0 && "$W" == *"MemAvailable 4095 MiB, need >= 4096 MiB"* ]]'
  W="$(mg at)"; RC=$?
  check "mem: exactly 4096 MiB passes" '[[ $RC -eq 0 && "$W" == *"memory OK"*"4096 MiB"* ]]'
  W="$(mg above)"; RC=$?
  check "mem: 6000 MiB passes" '[[ $RC -eq 0 && "$W" == *"MemAvailable 6000 MiB"* ]]'
  W="$(mg missing)"; RC=$?
  check "mem: no MemAvailable field fails" '[[ $RC -ne 0 && "$W" == *"can'"'"'t read MemAvailable"* ]]'
  W="$(mg does-not-exist)"; RC=$?
  check "mem: missing meminfo file fails" '[[ $RC -ne 0 && "$W" == *"can'"'"'t read MemAvailable"* ]]'
  W="$(mg below 2048)"; RC=$?
  check "mem: COMPANION_MIN_MEM_MIB=2048 lets 4095 MiB pass" '[[ $RC -eq 0 && "$W" == *">= 2048 MiB"* ]]'
  W="$(mg above 8000)"; RC=$?
  check "mem: COMPANION_MIN_MEM_MIB=8000 makes 6000 MiB fail" '[[ $RC -ne 0 && "$W" == *"need >= 8000 MiB"* ]]'
  W="$(mg above 4G)"; RC=$?
  check "mem: a non-numeric threshold fails" '[[ $RC -ne 0 && "$W" == *"not a whole number"* ]]'
  rm -rf "$MT"
  # The guard must run before the lock and again after it, both before Gradle starts.
  SRC="${BASH_SOURCE[0]}"
  L_PRE="$(grep -n '^MEM_LINE="$(mem_guard "before the lock")"' "$SRC" | head -1 | cut -d: -f1)"
  L_LOCK="$(grep -n '^exec 9>>"\$LOCK_FILE"' "$SRC" | head -1 | cut -d: -f1)"
  # shellcheck disable=SC2034  # read inside check's eval string
  L_POST="$(grep -n '^MEM_LINE="$(mem_guard "after the lock")"' "$SRC" | head -1 | cut -d: -f1)"
  L_GW="$(grep -n '^"${GRADLE_ENV\[@\]}" [.]/gradlew --no-daemon' "$SRC" | head -1 | cut -d: -f1)"
  # shellcheck disable=SC2034  # read inside check's eval string
  W="$(disk_guard "self-test")"
  check "disk: guard reads a MiB number from df and names the 8192 MiB rule" '[[ "$W" =~ (OK|LOW\ DISK)\ self-test:\ [0-9]+\ MiB\ free && "$W" == *"8192 MiB"* ]]'
  D_PRE="$(grep -n '^DISK_LINE="$(disk_guard "before the lock")"' "$SRC" | head -1 | cut -d: -f1)"
  D_POST="$(grep -n '^DISK_LINE="$(disk_guard "after the lock")"' "$SRC" | head -1 | cut -d: -f1)"
  # shellcheck disable=SC2034  # read inside check's eval string
  [[ -n "$D_PRE" && -n "$D_POST" && $D_PRE -lt $L_LOCK && $L_LOCK -lt $D_POST && $D_POST -lt $L_GW ]] || L_PRE=""
  check "mem+disk: guards run before the lock and again after it, before Gradle" \
    '[[ -n "$L_PRE" && -n "$L_LOCK" && -n "$L_POST" && -n "$L_GW" && $L_PRE -lt $L_LOCK && $L_LOCK -lt $L_POST && $L_POST -lt $L_GW ]]'
  # Lock path (lock-guard.sh's rule; its test-only box override needs COMPANION_LOCK_GUARD_SELFTEST=1). No lock is taken.
  LT="$(mktemp -d /tmp/verify-lockpath.XXXXXX)"
  lp() { env -u COMPANION_LOCK_GUARD_SELFTEST_LOCK COMPANION_LOCK_GUARD_SELFTEST=1 COMPANION_LOCK_GUARD_SELFTEST_BOX="$1" \
    RUNNER_TEMP="$LT/runner" bash "${BASH_SOURCE[0]}" --lock-path 2>&1; }
  W="$(lp "$LT/no-such-dir/.verify.lock")"
  check "lock: no shared-box dir (CI) uses the runner-local \$RUNNER_TEMP/companion-verify.lock" '[[ "$W" == "$LT/runner/companion-verify.lock" ]]'
  mkdir -p "$LT/box"; W="$(lp "$LT/box/.verify.lock")"
  check "lock: shared-box dir present uses that path, even with \$RUNNER_TEMP set" '[[ "$W" == "$LT/box/.verify.lock" ]]'
  rm -rf "$LT"
  # shellcheck disable=SC2034  # read inside check's eval string
  L_LF="$(grep -n '^LOCK_FILE="\$LG_LOCK_FILE"$' "$SRC" | head -1 | cut -d: -f1)"
  check "lock: the main run locks lock-guard.sh's LG_LOCK_FILE (no second hard-coded path)" \
    '[[ -n "$L_LF" && $L_LF -lt $L_LOCK ]] && ! grep -qE "^LOCK_FILE=\"/" "$SRC"'
  N=23
  KT="$(mktemp -d /tmp/verify-selftest-kt.XXXXXX)"
  printf '%s\n' "> Task :app:compilePlayDebugKotlin FAILED" "e: file:///x/Foo.kt:3:5 Unresolved reference 'bar'." "BUILD FAILED in 1m" > "$KT/unresolved.log"
  printf '%s\n' "> Task :app:testPlayDebugUnitTest FAILED" "BUILD FAILED in 2m" > "$KT/other.log"
  # shellcheck disable=SC2034  # used in the check strings below
  W="$(kotlin_ic_hint 1 "$KT/unresolved.log")"
  check "kotlin hint: failed run with 'Unresolved reference' suggests -Pkotlin.incremental=false" '[[ "$W" == *"stale Kotlin incremental cache"*"-Pkotlin.incremental=false"* ]]'
  W="$(kotlin_ic_hint 0 "$KT/unresolved.log")"
  check "kotlin hint: nothing when Gradle passed (exit 0)" '[[ -z "$W" ]]'
  W="$(kotlin_ic_hint 1 "$KT/other.log")"
  check "kotlin hint: nothing for a failure without 'Unresolved reference'" '[[ -z "$W" ]]'
  # shellcheck disable=SC2034  # read inside check's eval string
  W="$(kotlin_ic_hint 1 "$KT/unresolved.log" --rerun-tasks -Pkotlin.incremental=false)"
  check "kotlin hint: already -Pkotlin.incremental=false says it's a real compile error" '[[ "$W" == *"real compile error"* && "$W" != *"Re-run"* ]]'
  # Source order: the main run calls the same function on its real log and args after Gradle, then adds the row.
  # shellcheck disable=SC2034  # read inside check's eval string
  L_HINT_ROW="$(grep -n '^\[\[ -n "\$KOTLIN_HINT" \]\] && SUMMARY+=' "$SRC" | head -1 | cut -d: -f1)"
  # shellcheck disable=SC2034  # read inside check's eval string
  L_HINT_SET="$(grep -n '^KOTLIN_HINT="\$(kotlin_ic_hint "\$RC" "\$LOG" "\$@")"' "$SRC" | head -1 | cut -d: -f1)"
  # shellcheck disable=SC2034  # read inside check's eval string
  L_SUMMARY="$(grep -n '^SUMMARY="\$(cat <<MD' "$SRC" | tail -1 | cut -d: -f1)"
  check "kotlin hint: computed after Gradle from its log and args, added to the summary (and --out file)" \
    '[[ -n "$L_HINT_SET" && -n "$L_HINT_ROW" && -n "$L_SUMMARY" && $L_GW -lt $L_HINT_SET && $L_SUMMARY -lt $L_HINT_ROW ]]'
  rm -f "$KT/unresolved.log" "$KT/other.log"; rmdir "$KT" 2>/dev/null
  if [[ $F -eq 0 ]]; then echo "RESULT: ✅ self-test: $N of $N env, disk, memory guard and Kotlin hint cases behave as expected"; exit 0; fi
  echo "RESULT: ❌ self-test: $F of $N env, disk, memory guard and Kotlin hint cases failed"; exit 1
fi

OUT=""; FAST=0; NO_WAIT=0; TESTS_ONLY=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out)  OUT="${2:?--out needs a file}"; shift 2 ;;
    --fast) FAST=1; shift ;;
    --tests-only) TESTS_ONLY=1; FAST=1; shift ;;
    --no-wait) NO_WAIT=1; shift ;;
    *) break ;;
  esac
done
env_guard_warning

SHA="$(git rev-parse --short HEAD 2>/dev/null || echo unknown)"
BRANCH="$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo unknown)"
DIRTY=""; [[ -n "$(git status --porcelain 2>/dev/null)" ]] && DIRTY=" (uncommitted changes)"

# Doc links gate: every relative Markdown link and #anchor in docs/ and README.md must resolve. Runs before the lock
# and Gradle (no build needed, takes seconds) and fails fast, so a broken link never waits for or costs a full build.
if [[ $TESTS_ONLY -eq 1 ]]; then
  DOCLINK_RC=0; DOCLINK_LINE="skipped (--tests-only)"; FRCOPY_RC=0; FRCOPY_LINE="skipped (--tests-only)"
  ENCOPY_RC=0; ENCOPY_LINE="skipped (--tests-only)"
  RELNOTES_RC=0; RELNOTES_REAL_RC=0; RELNOTES_LINE="skipped (--tests-only)"; RELNOTES_OUT=""
else
# The checker's own self-test first (temp fixtures with good and bad links, anchors and skipped code/comments).
DOCLINK_SELF_OUT="$("$ROOT/scripts/check-doc-links.sh" --self-test 2>&1)"; DOCLINK_SELF_RC=$?
DOCLINK_SELF_LINE="$(printf '%s\n' "$DOCLINK_SELF_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$DOCLINK_SELF_LINE" ]] && DOCLINK_SELF_LINE="❌ self-test produced no result (exit $DOCLINK_SELF_RC)"
DOCLINK_OUT="$("$ROOT/scripts/check-doc-links.sh" 2>&1)"; DOCLINK_RC=$?
DOCLINK_LINE="$(printf '%s\n' "$DOCLINK_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$DOCLINK_LINE" ]] && DOCLINK_LINE="❌ check-doc-links.sh produced no result (exit $DOCLINK_RC)"
DOCLINK_LINE+="; $DOCLINK_SELF_LINE"
if [[ $DOCLINK_SELF_RC -ne 0 ]]; then
  DOCLINK_RC=1
  DOCLINK_OUT+=$'\n\n'"$(printf '%s\n' "$DOCLINK_SELF_OUT" | grep -v '^ok  ')"
fi
# FR copy gate, same shape: French overclaims and listing words in docs/fr and values-fr*/strings*.xml (self-test first).
FRCOPY_SELF_OUT="$("$ROOT/scripts/check-fr-copy.sh" --self-test 2>&1)"; FRCOPY_SELF_RC=$?
FRCOPY_SELF_LINE="$(printf '%s\n' "$FRCOPY_SELF_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$FRCOPY_SELF_LINE" ]] && FRCOPY_SELF_LINE="❌ self-test produced no result (exit $FRCOPY_SELF_RC)"
FRCOPY_OUT="$("$ROOT/scripts/check-fr-copy.sh" 2>&1)"; FRCOPY_RC=$?
FRCOPY_LINE="$(printf '%s\n' "$FRCOPY_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$FRCOPY_LINE" ]] && FRCOPY_LINE="❌ check-fr-copy.sh produced no result (exit $FRCOPY_RC)"
FRCOPY_LINE+="; $FRCOPY_SELF_LINE"
if [[ $FRCOPY_SELF_RC -ne 0 ]]; then
  FRCOPY_RC=1
  FRCOPY_OUT+=$'\n\n'"$(printf '%s\n' "$FRCOPY_SELF_OUT" | grep -v '^ok  ')"
fi
# EN copy gate, same shape: ReleaseCopyCheckTest's banned phrases and LISTING §1.6 words in the public EN docs.
ENCOPY_SELF_OUT="$("$ROOT/scripts/check-en-copy.sh" --self-test 2>&1)"; ENCOPY_SELF_RC=$?
ENCOPY_SELF_LINE="$(printf '%s\n' "$ENCOPY_SELF_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$ENCOPY_SELF_LINE" ]] && ENCOPY_SELF_LINE="❌ self-test produced no result (exit $ENCOPY_SELF_RC)"
ENCOPY_OUT="$("$ROOT/scripts/check-en-copy.sh" 2>&1)"; ENCOPY_RC=$?
ENCOPY_LINE="$(printf '%s\n' "$ENCOPY_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$ENCOPY_LINE" ]] && ENCOPY_LINE="❌ check-en-copy.sh produced no result (exit $ENCOPY_RC)"
ENCOPY_LINE+="; $ENCOPY_SELF_LINE"
if [[ $ENCOPY_SELF_RC -ne 0 ]]; then
  ENCOPY_RC=1
  ENCOPY_OUT+=$'\n\n'"$(printf '%s\n' "$ENCOPY_SELF_OUT" | grep -v '^ok  ')"
fi
# Release notes check, report only (see the header): the self-test must pass; missing link refs only warn.
RELNOTES_SELF_OUT="$("$ROOT/scripts/check-release-notes.sh" --self-test 2>&1)"; RELNOTES_SELF_RC=$?
RELNOTES_SELF_LINE="$(printf '%s\n' "$RELNOTES_SELF_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$RELNOTES_SELF_LINE" ]] && RELNOTES_SELF_LINE="❌ self-test produced no result (exit $RELNOTES_SELF_RC)"
RELNOTES_OUT="$("$ROOT/scripts/check-release-notes.sh" --both 2>&1)"; RELNOTES_REAL_RC=$?
RELNOTES_LINE="$(printf '%s\n' "$RELNOTES_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$RELNOTES_LINE" ]] && RELNOTES_LINE="❌ check-release-notes.sh produced no result (exit $RELNOTES_REAL_RC)"
[[ $RELNOTES_REAL_RC -ne 0 ]] && RELNOTES_LINE="⚠️ report only: ${RELNOTES_LINE#❌ }"
RELNOTES_LINE+="; $RELNOTES_SELF_LINE"
RELNOTES_RC=0
if [[ $RELNOTES_SELF_RC -ne 0 ]]; then
  RELNOTES_RC=1
  RELNOTES_OUT+=$'\n\n'"$(printf '%s\n' "$RELNOTES_SELF_OUT" | grep -v '^ok  ')"
fi
if [[ $DOCLINK_RC -ne 0 || $FRCOPY_RC -ne 0 || $ENCOPY_RC -ne 0 || $RELNOTES_RC -ne 0 ]]; then
  SUMMARY="$(cat <<MD
### verify.sh: ❌ FAIL (doc gates; Gradle not run)

| | |
|---|---|
| Commit | \`$SHA\` on \`$BRANCH\`$DIRTY |
| Gradle | not run: a doc gate failed first (fix it, then rerun) |
| Doc links | $DOCLINK_LINE |
| FR copy | $FRCOPY_LINE |
| EN copy | $ENCOPY_LINE |
| Release notes | $RELNOTES_LINE |
MD
)"
  [[ $DOCLINK_RC -ne 0 ]] && SUMMARY+=$'\n\n<details><summary>Doc links (scripts/check-doc-links.sh)</summary>\n\n```\n'"$(printf '%s\n' "$DOCLINK_OUT" | head -60)"$'\n```\n</details>'
  [[ $FRCOPY_RC -ne 0 ]] && SUMMARY+=$'\n\n<details><summary>FR copy (scripts/check-fr-copy.sh)</summary>\n\n```\n'"$(printf '%s\n' "$FRCOPY_OUT" | head -60)"$'\n```\n</details>'
  [[ $ENCOPY_RC -ne 0 ]] && SUMMARY+=$'\n\n<details><summary>EN copy (scripts/check-en-copy.sh)</summary>\n\n```\n'"$(printf '%s\n' "$ENCOPY_OUT" | head -60)"$'\n```\n</details>'
  [[ $RELNOTES_RC -ne 0 ]] && SUMMARY+=$'\n\n<details><summary>Release notes (scripts/check-release-notes.sh)</summary>\n\n```\n'"$(printf '%s\n' "$RELNOTES_OUT" | head -60)"$'\n```\n</details>'
  echo "$SUMMARY"
  [[ -n "$OUT" ]] && echo "$SUMMARY" > "$OUT"
  exit 1
fi
fi

# Memory guard, before waiting for the lock (fail fast) and again once we hold it.
mem_fail() {  # mem_fail LINE: print it, write a FAIL summary to --out (if any), exit 3 (disk or memory guard)
  echo "$1" >&2
  if [[ -n "$OUT" ]]; then
    printf '### verify.sh: ❌ FAIL (low disk or memory; Gradle not run)\n\n| | |\n|---|---|\n| Commit | `%s` on `%s`%s |\n| Guard | %s |\n' \
      "$SHA" "$BRANCH" "$DIRTY" "${1#verify.sh: }" > "$OUT"
  fi
  exit 3
}
DISK_LINE="$(disk_guard "before the lock")" || mem_fail "$DISK_LINE"
echo "$DISK_LINE" >&2
MEM_LINE="$(mem_guard "before the lock")" || mem_fail "$MEM_LINE"
echo "$MEM_LINE" >&2

# ---- Machine-wide lock (shared by every worktree: an absolute path, never relative to the repo) ----
# The shared box's /workspace/companion/.verify.lock, or a runner-local lock off the box (see lock-guard.sh above).
LOCK_FILE="$LG_LOCK_FILE"
LOCK_HOLDER="$LOCK_FILE.holder"
[[ -n "$LG_LOCK_LOCAL" ]] && echo "verify.sh: no /workspace/companion here (not the shared box); using the runner-local lock $LOCK_FILE" >&2
exec 9>>"$LOCK_FILE"
if ! flock -n 9; then
  HOLDER="$(cat "$LOCK_HOLDER" 2>/dev/null)"; HOLDER="${HOLDER:-unknown holder}"
  if [[ $NO_WAIT -eq 1 ]]; then
    echo "verify.sh: another verify is running ($HOLDER); --no-wait, giving up." >&2
    exit 75
  fi
  echo "verify.sh: another verify is running ($HOLDER); waiting…" >&2
  WAIT_START=$(date +%s)
  flock 9
  echo "verify.sh: lock acquired after $(( $(date +%s) - WAIT_START ))s." >&2
fi
# Waiting for the lock can take minutes while another build eats memory: check again before Gradle starts.
# (Exiting here releases the lock with fd 9; the holder line isn't written yet.)
DISK_LINE="$(disk_guard "after the lock")" || mem_fail "$DISK_LINE"
echo "$DISK_LINE" >&2
MEM_LINE="$(mem_guard "after the lock")" || mem_fail "$MEM_LINE"
echo "$MEM_LINE" >&2
MY_HOLDER="worktree $ROOT, PID $$, since $(date '+%Y-%m-%d %H:%M:%S %Z')"
printf '%s\n' "$MY_HOLDER" > "$LOCK_HOLDER"
echo "verify.sh: holding $LOCK_FILE ($MY_HOLDER)" >&2
# Held-lock marker for child scripts (scripts/lib/lock-guard.sh): our PID. A child trusts it only while this PID is
# alive, is its ancestor and has the lock file open, so a stale or copied value can't skip the lock.
export COMPANION_LOCK_HELD="$$"

TASKS=(assembleDebug test spotlessCheck)
# :app has play/direct flavors, so its lint task is lintPlayDebug (lintDebug covers the library modules).
[[ $FAST -eq 1 ]] || TASKS+=(lintDebug :app:lintPlayDebug)
[[ $TESTS_ONLY -eq 1 ]] && TASKS=(test)

BUILD_ROOT="${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}"
LOG="$BUILD_ROOT/verify.log"
INIT="$BUILD_ROOT/verify-init.gradle"
mkdir -p "$BUILD_ROOT"

# Redirect every project's build dir into BUILD_ROOT so we never collide with other builds.
cat > "$INIT" <<GRADLE
allprojects { p ->
    p.layout.buildDirectory.set(new File("$BUILD_ROOT", p.path == ":" ? "root" : p.path.substring(1).replace(':', '/')))
}
GRADLE

# Toolchain (K29): the clean one from scripts/env-here.sh when present, else env.sh / the caller's; never Lillith.
# shellcheck source-path=SCRIPTDIR source=lib/toolchain-env.sh
source "$ROOT/scripts/lib/toolchain-env.sh"
companion_toolchain_env "verify.sh" || exit 2

GRADLE_PID=""
# Stop only the Gradle client this script started, clear our holder line (the file stays), release the lock.
release_lock() {
  [[ "$(cat "$LOCK_HOLDER" 2>/dev/null)" == "$MY_HOLDER" ]] && : > "$LOCK_HOLDER"
  flock -u 9 2>/dev/null
}
cleanup() {
  [[ -n "$GRADLE_PID" ]] && kill "$GRADLE_PID" 2>/dev/null && wait "$GRADLE_PID" 2>/dev/null
  GRADLE_PID=""
  release_lock
}
trap cleanup EXIT
trap 'echo "verify.sh: interrupted" >&2; cleanup; exit 130' INT
trap 'echo "verify.sh: terminated" >&2; cleanup; exit 143' TERM

START=$(date +%s)

# Only clear old test results, so stale XML can't hide a failure.
find "$BUILD_ROOT" -type d -name test-results -prune -exec rm -rf {} + 2>/dev/null
find "$BUILD_ROOT" \( -path '*/reports/lint-results-debug.*' -o -path '*/reports/lint-results-playDebug.*' \) -delete 2>/dev/null

# fd 9 (the lock) is closed for Gradle so nothing it forks can keep holding the lock after we exit.
# kotlin.compiler.execution.strategy=in-process: compile Kotlin inside the single-use Gradle JVM, so no
# KotlinCompileDaemon is started (or reused from another agent) and none outlives the run.
# COMPANION_BUILD_DIR is dropped (GRADLE_ENV) so build.gradle.kts can't move the build dirs out of BUILD_ROOT.
"${GRADLE_ENV[@]}" ./gradlew --no-daemon --max-workers=2 --init-script "$INIT" \
  --project-cache-dir "$BUILD_ROOT/.gradle-project" --continue \
  -Pkotlin.compiler.execution.strategy=in-process \
  "${TASKS[@]}" "$@" >"$LOG" 2>&1 9>&- &
GRADLE_PID=$!
wait "$GRADLE_PID"; RC=$?
GRADLE_PID=""
DUR=$(( $(date +%s) - START ))
KOTLIN_HINT="$(kotlin_ic_hint "$RC" "$LOG" "$@")"
[[ -n "$KOTLIN_HINT" ]] && echo "verify.sh: HINT: $KOTLIN_HINT" >&2

# Test counts from JUnit XML.
read -r TESTS FAILS ERRS SKIPS < <(
  find "$BUILD_ROOT" -path '*test-results*' -name 'TEST-*.xml' -print0 2>/dev/null |
  xargs -0 -r cat |
  awk 'match($0,/<testsuite [^>]*>/){s=substr($0,RSTART,RLENGTH);
        for(k in a) delete a[k];
        n=split(s,f,/ /); for(i=1;i<=n;i++){split(f[i],kv,"=");gsub(/"/,"",kv[2]);a[kv[1]]=kv[2]}
        t+=a["tests"];fl+=a["failures"];e+=a["errors"];sk+=a["skipped"]}
       END{printf "%d %d %d %d\n",t,fl,e,sk}')
TESTS=${TESTS:-0}; FAILS=${FAILS:-0}; ERRS=${ERRS:-0}; SKIPS=${SKIPS:-0}
FAILED=$(( FAILS + ERRS )); PASSED=$(( TESTS - FAILED - SKIPS ))

# The play flavor's debug APK (app/outputs/apk/play/debug/); a flavorless apk/debug/ layout still works.
APK="$(find "$BUILD_ROOT" \( -path '*outputs/apk/play/debug/*.apk' -o -path '*outputs/apk/debug/*.apk' \) 2>/dev/null | sort -r | head -1)"
APK_LINE="none produced"
if [[ -n "$APK" ]]; then
  APK_BYTES="$(stat -c %s "$APK" 2>/dev/null || wc -c < "$APK")"
  APK_LINE="\`${APK#"$ROOT"/}\` ($(du -h "$APK" | cut -f1); ${APK_BYTES} bytes, $(awk -v b="$APK_BYTES" 'BEGIN { printf "%.1f", b / 1048576 }') MiB)"
fi
[[ $TESTS_ONLY -eq 1 ]] && APK_LINE="not built (--tests-only)"

# Android Lint: count issues from each module's XML report (lint XML puts one attribute per line).
LINT_LINE="skipped (--fast)"; LINT_DETAILS=""
if [[ $FAST -eq 0 ]]; then
  mapfile -t LINT_XML < <(find "$BUILD_ROOT" \( -path '*/reports/lint-results-debug.xml' -o -path '*/reports/lint-results-playDebug.xml' \) 2>/dev/null | sort)
  LINT_FAILED_TASKS="$(grep -oE "Execution failed for task ':[^']+:lint(Play)?Debug'" "$LOG" | grep -oE ':[^:]+:lint(Play)?Debug' | sort -u | tr '\n' ' ')"
  if [[ ${#LINT_XML[@]} -eq 0 ]]; then
    LINT_LINE="❌ no lint reports (lint did not run; see log)"
  else
    read -r L_ERR L_WARN L_IDS < <(
      awk '/<issue$/ {inis=1; id=""; sev=""; next}
           inis && /^ *id="/ {id=$0; sub(/^ *id="/,"",id); sub(/".*/,"",id)}
           inis && /^ *severity="/ {sev=$0; sub(/^ *severity="/,"",sev); sub(/".*/,"",sev)}
           inis && id!="" && sev!="" {if (sev=="Error"||sev=="Fatal") {e++; ids[id]++} else if (sev=="Warning") w++; inis=0}
           END {s=""; for (k in ids) s=s (s==""?"":",") k "x" ids[k]; printf "%d %d %s\n", e, w, (s==""?"-":s)}' "${LINT_XML[@]}")
    if [[ -z "$LINT_FAILED_TASKS" && ${L_ERR:-0} -eq 0 ]]; then LINT_STATUS="✅"; else LINT_STATUS="❌"; fi
    L_BASE="$(grep -hoE '[0-9]+ (errors?|warnings?) (was|were) filtered out' "${LINT_XML[@]}" | awk '{n+=$1} END {print n+0}')"
    LINT_LINE="$LINT_STATUS ${L_ERR:-0} errors, ${L_WARN:-0} warnings not in baseline (${L_BASE} baselined), ${#LINT_XML[@]} modules"
    [[ "${L_IDS:--}" != "-" ]] && LINT_LINE+=": \`${L_IDS}\`"
    for x in "${LINT_XML[@]}"; do
      h="${x%.xml}.html"; m="${x#"$BUILD_ROOT"/}"; m="${m%%/reports/*}"
      if grep -qE 'severity="(Error|Fatal)"' "$x"; then LINT_DETAILS+=$'\n'"- :$m lint report: \`${h#"$ROOT"/}\`"; fi
    done
    [[ -z "$LINT_DETAILS" ]] && LINT_DETAILS=$'\n'"- Lint HTML reports: \`${BUILD_ROOT#"$ROOT"/}/<module>/reports/lint-results-debug.html\` (app: \`lint-results-playDebug.html\`)"
  fi
fi

# Permissions release gate: sensitive permissions in the merged manifest must be named in docs/DATA_SAFETY.md.
if [[ $TESTS_ONLY -eq 1 ]]; then
  PERM_RC=0; SITE_RC=0; NOTICE_RC=0; STEPREF_RC=0
  PERM_LINE="skipped (--tests-only)"; SITE_LINE="$PERM_LINE"; NOTICE_LINE="$PERM_LINE"; STEPREF_LINE="$PERM_LINE"
else
PERM_OUT="$(VERIFY_BUILD_ROOT="$BUILD_ROOT" "$ROOT/scripts/check-permissions.sh" 2>&1 9>&-)"; PERM_RC=$?
PERM_LINE="$(printf '%s\n' "$PERM_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$PERM_LINE" ]] && PERM_LINE="❌ check-permissions.sh produced no result (exit $PERM_RC)"

# Public pages gate: the committed site/ must match what scripts/build-site.py makes from the docs.
SITE_OUT="$("$ROOT/scripts/check-site.sh" 2>&1 9>&-)"; SITE_RC=$?
SITE_LINE="$(printf '%s\n' "$SITE_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$SITE_LINE" ]] && SITE_LINE="❌ check-site.sh produced no result (exit $SITE_RC)"

# Bundled notices gate: every third_party_licenses notice in the Play Billing build's libraries must ship in the app.
NOTICE_OUT="$(VERIFY_BUILD_ROOT="$BUILD_ROOT" "$ROOT/scripts/check-bundled-notices.sh" 2>&1 9>&-)"; NOTICE_RC=$?
NOTICE_LINE="$(printf '%s\n' "$NOTICE_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$NOTICE_LINE" ]] && NOTICE_LINE="❌ check-bundled-notices.sh produced no result (exit $NOTICE_RC)"

# Step refs gate: every "TEST_APK step N" (and S1-S9, Part N) in docs and code comments must exist in docs/TEST_APK.md.
STEPREF_OUT="$("$ROOT/scripts/check-test-apk-refs.sh" 2>&1 9>&-)"; STEPREF_RC=$?
STEPREF_LINE="$(printf '%s\n' "$STEPREF_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$STEPREF_LINE" ]] && STEPREF_LINE="❌ check-test-apk-refs.sh produced no result (exit $STEPREF_RC)"
# The checker's own self-test (injected duplicate/missing steps, S-IDs and Parts, split-line and in-list bad refs).
STEPREF_SELF_OUT="$("$ROOT/scripts/check-test-apk-refs.sh" --self-test 2>&1 9>&-)"; STEPREF_SELF_RC=$?
STEPREF_SELF_LINE="$(printf '%s\n' "$STEPREF_SELF_OUT" | sed -n 's/^RESULT: //p' | tail -1)"
[[ -z "$STEPREF_SELF_LINE" ]] && STEPREF_SELF_LINE="❌ self-test produced no result (exit $STEPREF_SELF_RC)"
STEPREF_LINE+="; $STEPREF_SELF_LINE"
if [[ $STEPREF_SELF_RC -ne 0 ]]; then
  STEPREF_RC=1
  STEPREF_OUT+=$'\n\n'"$(printf '%s\n' "$STEPREF_SELF_OUT" | grep -v '^ok  ')"
fi
fi

# Format (Spotless/ktlint).
if [[ $TESTS_ONLY -eq 1 ]]; then
  FMT_LINE="skipped (--tests-only)"
elif grep -qE "Execution failed for task ':spotless[A-Za-z]*Check'" "$LOG"; then
  FMT_FILES="$(awk '/had format violations:/ {f=1; next} f && /^ *[^ ].*\.(kt|kts)$/ {print $NF; next} f && !/^ *[^ ].*\.(kt|kts)$/ && !/^ *$/ {f=0}' "$LOG" | sort -u | wc -l)"
  FMT_LINE="❌ ${FMT_FILES} files need formatting: run \`./gradlew --max-workers=2 spotlessApply\`"
elif grep -qE "Task :spotless[A-Za-z]*Check" "$LOG" || [[ $RC -eq 0 ]]; then
  FMT_LINE="✅ clean (Spotless + ktlint)"
else
  FMT_LINE="⚠️ not run (see log)"
fi

if [[ $RC -eq 0 && $FAILED -eq 0 && $PERM_RC -eq 0 && $SITE_RC -eq 0 && $NOTICE_RC -eq 0 && $STEPREF_RC -eq 0 && $DOCLINK_RC -eq 0 && $FRCOPY_RC -eq 0 && $ENCOPY_RC -eq 0 && $RELNOTES_RC -eq 0 ]]; then RESULT="✅ PASS"; else RESULT="❌ FAIL"; fi

SUMMARY="$(cat <<MD
### verify.sh: $RESULT

| | |
|---|---|
| Commit | \`$SHA\` on \`$BRANCH\`$DIRTY |
| Gradle | \`${TASKS[*]}\`, exit $RC, $((DUR/60))m $((DUR%60))s, --max-workers=2 |
| Unit tests | $PASSED passed, $FAILED failed, $SKIPS skipped ($TESTS total) |
| Android Lint | $LINT_LINE |
| Permissions | $PERM_LINE |
| Public pages | $SITE_LINE |
| Bundled notices | $NOTICE_LINE |
| Step refs | $STEPREF_LINE |
| Doc links | $DOCLINK_LINE |
| FR copy | $FRCOPY_LINE |
| EN copy | $ENCOPY_LINE |
| Release notes | $RELNOTES_LINE |
| Format | $FMT_LINE |
| Debug APK | $APK_LINE |
MD
)"
[[ -n "$KOTLIN_HINT" ]] && SUMMARY+=$'\n\n'"> **Hint:** $KOTLIN_HINT"
[[ -n "$LINT_DETAILS" ]] && SUMMARY+=$'\n'"$LINT_DETAILS"

if [[ $RC -ne 0 ]]; then
  SUMMARY+=$'\n\n<details><summary>Gradle errors</summary>\n\n```\n'
  SUMMARY+="$(grep -E '^(e: |FAILURE|\* What went wrong|> |.*FAILED$|.*: Error: .*\[[A-Za-z]+\]$)' "$LOG" | grep -vE '^> Task ' | sed -E 's#'"$ROOT"'/##' | awk '!seen[$0]++' | head -40)"
  SUMMARY+=$'\n```\n</details>'
fi
if [[ $PERM_RC -ne 0 ]]; then
  SUMMARY+=$'\n\n<details><summary>Permissions gate (scripts/check-permissions.sh)</summary>\n\n```\n'"$PERM_OUT"$'\n```\n</details>'
fi
if [[ $SITE_RC -ne 0 ]]; then
  SUMMARY+=$'\n\n<details><summary>Public pages (scripts/check-site.sh)</summary>\n\n```\n'"$(printf '%s\n' "$SITE_OUT" | head -60)"$'\n```\n</details>'
fi
if [[ $NOTICE_RC -ne 0 ]]; then
  SUMMARY+=$'\n\n<details><summary>Bundled notices (scripts/check-bundled-notices.sh)</summary>\n\n```\n'"$(printf '%s\n' "$NOTICE_OUT" | head -60)"$'\n```\n</details>'
fi
if [[ $STEPREF_RC -ne 0 ]]; then
  SUMMARY+=$'\n\n<details><summary>Step refs (scripts/check-test-apk-refs.sh)</summary>\n\n```\n'"$(printf '%s\n' "$STEPREF_OUT" | head -60)"$'\n```\n</details>'
fi
if [[ $RELNOTES_RC -ne 0 || $RELNOTES_REAL_RC -ne 0 ]]; then
  SUMMARY+=$'\n\n<details><summary>Release notes (scripts/check-release-notes.sh)</summary>\n\n```\n'"$(printf '%s\n' "$RELNOTES_OUT" | head -60)"$'\n```\n</details>'
fi
if [[ $FAILED -gt 0 ]]; then
  SUMMARY+=$'\n\nFailing tests:\n'
  SUMMARY+="$(grep -l -E '<(failure|error)' -r "$BUILD_ROOT" --include='TEST-*.xml' 2>/dev/null |
    xargs -r grep -h -B1 -E '<(failure|error)' | grep -o 'testcase name="[^"]*" classname="[^"]*"' |
    sed -E 's/testcase name="([^"]*)" classname="([^"]*)"/- `\2.\1`/' | head -30)"
fi

echo "$SUMMARY"
[[ -n "$OUT" ]] && echo "$SUMMARY" > "$OUT"
echo
echo "Full log: $LOG" >&2
[[ "$RESULT" == "✅ PASS" ]]
