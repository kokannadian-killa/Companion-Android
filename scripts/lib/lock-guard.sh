#!/usr/bin/env bash
# shellcheck disable=SC2016  # the self-test grep patterns and bash -c bodies are literal on purpose
# Shared lock guard for helper scripts that run Gradle (check-native-release-default.sh, check-bundled-notices.sh,
# model-safety-host.sh). Team rule (CONTRIBUTING.md): every Gradle run on the shared box holds
# /workspace/companion/.verify.lock and starts only with disk OK and MemAvailable >= 4096 MiB.
#
#   source "$ROOT/scripts/lib/lock-guard.sh"
#   lock_guard_enter "<script name>"        # returns holding the lock (or under a valid held-lock marker), or exits 3
#   lock_guard_run "$LG_GRADLEW" ...        # runs a command with the lock fd closed (no lock leak into Gradle)
#
# Held-lock marker: verify.sh exports COMPANION_LOCK_HELD=<its PID> once it holds the lock. A helper it runs can't
# flock the same file again (a new open file description blocks on verify.sh's lock: deadlock), so the helper runs
# directly when the marker is VALID: a number, a live process, an ancestor of this script, and that process has the
# lock file open. Anything else (unset, junk, dead PID, an unrelated live PID such as a value left exported in a
# shell) is treated as stale: the helper warns, ignores it and takes the lock itself, so a bad marker can only cost
# a wait, never an unlocked Gradle run. With a valid marker the guards are skipped: the holder already ran them.
# Standalone, the helper runs the disk and memory guards (scripts/verify.sh --disk-check / --mem-check, so
# COMPANION_MEMINFO and COMPANION_MIN_MEM_MIB apply), takes the lock, runs both guards again, writes
# <lock>.holder, exports COMPANION_LOCK_HELD=$$ for its own children, and clears the holder file on exit.
#
#   Lock path           /workspace/companion/.verify.lock when /workspace/companion exists (the shared box, unchanged);
#                       otherwise ${RUNNER_TEMP:-${TMPDIR:-/tmp}}/companion-verify.lock (a CI runner has no shared box)
#   COMPANION_GRADLEW   Gradle launcher (default ./gradlew); the self-test points it at a stub
#   bash scripts/lib/lock-guard.sh --self-test   (no real Gradle, no real lock: a temp lock file and a stub gradlew)

LG_LIB_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LG_ROOT="$(cd "$LG_LIB_DIR/../.." && pwd)"
# The shared box's lock. Teammates on that box serialize on it, so whenever its directory exists it is the lock, as before.
# A machine without /workspace/companion (a GitHub Actions runner) has nobody to share it with: there the lock is a
# runner-local file in $RUNNER_TEMP (or $TMPDIR, or /tmp), so the helpers still lock and run instead of failing to open it.
LG_BOX_LOCK_FILE="/workspace/companion/.verify.lock"
# Test-only override of the box path, honoured only together with COMPANION_LOCK_GUARD_SELFTEST=1.
if [[ "${COMPANION_LOCK_GUARD_SELFTEST:-}" == 1 && -n "${COMPANION_LOCK_GUARD_SELFTEST_BOX:-}" ]]; then
  LG_BOX_LOCK_FILE="$COMPANION_LOCK_GUARD_SELFTEST_BOX"
fi
if [[ -d "$(dirname "$LG_BOX_LOCK_FILE")" ]]; then
  LG_LOCK_FILE="$LG_BOX_LOCK_FILE"; LG_LOCK_LOCAL=""
else
  LG_LOCK_FILE="${RUNNER_TEMP:-${TMPDIR:-/tmp}}/companion-verify.lock"; LG_LOCK_LOCAL=1
fi
# Test-only override, honoured only together with COMPANION_LOCK_GUARD_SELFTEST=1 (set by --self-test below).
if [[ "${COMPANION_LOCK_GUARD_SELFTEST:-}" == 1 && -n "${COMPANION_LOCK_GUARD_SELFTEST_LOCK:-}" ]]; then
  LG_LOCK_FILE="$COMPANION_LOCK_GUARD_SELFTEST_LOCK"
fi
# shellcheck disable=SC2034  # used by the scripts that source this file
LG_GRADLEW="${COMPANION_GRADLEW:-./gradlew}"
LG_FD=""

# 0 if PID $1 is this process or one of its ancestors.
lg_is_ancestor() {
  local want="$1" p="$$" n=0
  while [[ -n "$p" && "$p" -gt 0 && $n -lt 200 ]]; do
    [[ "$p" == "$want" ]] && return 0
    p="$(awk '/^PPid:/{print $2}' "/proc/$p/status" 2>/dev/null)"; n=$((n + 1))
  done
  return 1
}

# 0 if PID $1 has the lock file open (it opens it just before flock; verify.sh exports the marker after flock).
lg_has_lock_open() {
  local want fd
  want="$(readlink -f "$LG_LOCK_FILE" 2>/dev/null)" || return 1
  for fd in /proc/"$1"/fd/*; do
    [[ "$(readlink -f "$fd" 2>/dev/null)" == "$want" ]] && return 0
  done
  return 1
}

# Prints why the marker is not valid (nothing if it is); 0 = valid.
lg_marker_check() {
  local m="${COMPANION_LOCK_HELD:-}"
  [[ -n "$m" ]] || { echo "not set"; return 1; }
  [[ "$m" =~ ^[0-9]+$ ]] || { echo "not a PID"; return 1; }
  [[ -d "/proc/$m" ]] || { echo "PID $m is not running"; return 1; }
  lg_is_ancestor "$m" || { echo "PID $m is not an ancestor of this script"; return 1; }
  lg_has_lock_open "$m" || { echo "PID $m doesn't have $LG_LOCK_FILE open"; return 1; }
  return 0
}

lg_guards() {
  local name="$1" when="$2" disk mem
  disk="$(bash "$LG_ROOT/scripts/verify.sh" --disk-check 2>&1)" || { echo "$name: stop $when (Gradle not started): $disk" >&2; return 1; }
  mem="$(bash "$LG_ROOT/scripts/verify.sh" --mem-check 2>&1)" || { echo "$name: stop $when (Gradle not started): $mem" >&2; return 1; }
  disk="${disk#verify.sh: }"; mem="${mem#verify.sh: }"
  echo "$name: $when: ${disk/ (check only)/}; ${mem/ (check only)/}" >&2
}

lg_release() {
  [[ -n "$LG_FD" ]] || return 0
  [[ "$(cat "$LG_LOCK_FILE.holder" 2>/dev/null)" == "${LG_HOLDER:-}" ]] && : > "$LG_LOCK_FILE.holder"
  flock -u "$LG_FD" 2>/dev/null
}

lock_guard_enter() {
  local name="${1:-$(basename "$0")}" why start
  if [[ -n "${COMPANION_LOCK_HELD:-}" ]]; then
    if why="$(lg_marker_check)"; then
      echo "$name: lock already held by PID $COMPANION_LOCK_HELD (COMPANION_LOCK_HELD); running without a second flock" >&2
      return 0
    fi
    echo "$name: WARNING: ignoring stale COMPANION_LOCK_HELD=$COMPANION_LOCK_HELD ($why); taking the lock" >&2
    unset COMPANION_LOCK_HELD
  fi
  lg_guards "$name" "before the lock" || exit 3
  [[ -n "$LG_LOCK_LOCAL" ]] && echo "$name: no $(dirname "$LG_BOX_LOCK_FILE") here (not the shared box); using the runner-local lock $LG_LOCK_FILE" >&2
  exec {LG_FD}>>"$LG_LOCK_FILE" || { echo "$name: can't open $LG_LOCK_FILE" >&2; exit 2; }
  if ! flock -n "$LG_FD"; then
    echo "$name: waiting for $LG_LOCK_FILE (held by: $(cat "$LG_LOCK_FILE.holder" 2>/dev/null || echo unknown))" >&2
    start=$SECONDS
    flock "$LG_FD" || { echo "$name: flock failed" >&2; exit 2; }
    echo "$name: lock acquired after $((SECONDS - start))s" >&2
  fi
  lg_guards "$name" "after the lock" || exit 3
  LG_HOLDER="$name, worktree $LG_ROOT, PID $$, since $(date '+%Y-%m-%d %H:%M:%S %Z')"
  printf '%s\n' "$LG_HOLDER" > "$LG_LOCK_FILE.holder"
  trap lg_release EXIT
  export COMPANION_LOCK_HELD="$$"
  echo "$name: holding $LG_LOCK_FILE" >&2
}

# Runs "$@" with the lock fd closed in the child (as verify.sh does with 9>&-).
lock_guard_run() {
  if [[ -n "$LG_FD" ]]; then "$@" {LG_FD}>&-; else "$@"; fi
}

[[ "${BASH_SOURCE[0]}" == "$0" ]] || return 0

# ---- self-test: bash scripts/lib/lock-guard.sh --self-test ----
[[ "${1:-}" == "--self-test" ]] || { echo "usage: $0 --self-test   (otherwise source this file)" >&2; exit 2; }
set -uo pipefail
T="$(mktemp -d /tmp/lock-guard-selftest.XXXXXX)"
export COMPANION_LOCK_GUARD_SELFTEST=1 COMPANION_LOCK_GUARD_SELFTEST_LOCK="$T/test.lock"
export VERIFY_BUILD_ROOT="$T/build" COMPANION_GRADLEW="$T/gradlew" STUB_LOG="$T/stub.log"
unset COMPANION_LOCK_HELD
printf 'MemTotal: 16000000 kB\nMemAvailable: 8388608 kB\n' > "$T/meminfo-ok"
printf 'MemTotal: 16000000 kB\nMemAvailable: 1048576 kB\n' > "$T/meminfo-low"
export COMPANION_MEMINFO="$T/meminfo-ok"
# Stub gradlew: logs the marker and whether the test lock is held, and writes the notices report so
# check-bundled-notices.sh passes. Never calls real Gradle.
cat > "$T/gradlew" <<'STUB'
#!/usr/bin/env bash
held=free; flock -n "$COMPANION_LOCK_GUARD_SELFTEST_LOCK" true || held=held
echo "stub pid=$$ marker=${COMPANION_LOCK_HELD:-} lock=$held args=$*" >> "$STUB_LOG"
mkdir -p "$VERIFY_BUILD_ROOT/billing-notices/app/licences"
echo "142 notices, 0 missing" > "$VERIFY_BUILD_ROOT/billing-notices/app/licences/bundled-notices-check.txt"
exit 0
STUB
chmod +x "$T/gradlew"
NOTICES="$LG_ROOT/scripts/check-bundled-notices.sh"
NATIVE="$LG_ROOT/scripts/check-native-release-default.sh"
# A stand-in for verify.sh: holds the test lock on fd 9, exports the marker, runs "$@" with fd 9 closed.
holder() { bash -c 'exec 9>>"$COMPANION_LOCK_GUARD_SELFTEST_LOCK"; flock 9; export COMPANION_LOCK_HELD=$$; "$@" 9>&-' holder "$@"; }
PASS=0; N=0
ok() { N=$((N + 1)); if [[ "$2" == 1 ]]; then PASS=$((PASS + 1)); echo "✅ $1"; else echo "❌ $1"; echo "   ---"; sed 's/^/   /' "$T/out" | tail -15; fi; }
yes_if() { if "$@"; then echo 1; else echo 0; fi; }

# 1. Standalone: guards, takes the lock, Gradle (stub) runs while it is held, holder file cleared after.
: > "$STUB_LOG"; timeout 60 bash "$NOTICES" > "$T/out" 2>&1; rc=$?
ok "standalone check-bundled-notices.sh takes the lock (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 ]] && grep -q 'lock=held' '$STUB_LOG' && grep -q 'before the lock: disk OK.*memory OK' '$T/out' && grep -q 'after the lock: disk OK.*memory OK' '$T/out' && grep -q 'holding ' '$T/out' && [[ ! -s '$T/test.lock.holder' ]]")"
# 2. Standalone check-native-release-default.sh: lock taken once, 5 -m dry runs, all under the lock.
: > "$STUB_LOG"; timeout 60 bash "$NATIVE" > "$T/out" 2>&1
ok "standalone check-native-release-default.sh: 5 stub -m runs, all under the lock" "$(yes_if bash -c "[[ \$(grep -c ' -m ' '$STUB_LOG') -eq 5 && \$(grep -c 'lock=held' '$STUB_LOG') -eq 5 ]] && grep -q 'holding ' '$T/out'")"
# 3. Control: nested WITHOUT the marker deadlocks (child flock waits on the parent's lock) - timeout ends it.
: > "$STUB_LOG"; timeout 5 bash -c 'exec 9>>"$COMPANION_LOCK_GUARD_SELFTEST_LOCK"; flock 9; bash "$1" 9>&-' x "$NOTICES" > "$T/out" 2>&1; rc=$?
ok "control: nested without a marker blocks (timeout exit $rc, stub not run)" "$(yes_if bash -c "[[ $rc -eq 124 && ! -s '$STUB_LOG' ]] && grep -q 'waiting for' '$T/out'")"
# 4. Nested under the marker: no second flock, no deadlock, stub sees the holder's lock.
: > "$STUB_LOG"; timeout 20 bash -c "$(declare -f holder); holder bash '$NOTICES'" > "$T/out" 2>&1; rc=$?
ok "nested under a valid marker: runs directly, no deadlock (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 ]] && grep -q 'running without a second flock' '$T/out' && ! grep -q 'waiting for' '$T/out' && grep -q 'lock=held' '$STUB_LOG'")"
# 5. Nested two levels (holder -> bash -> script): the ancestor walk still finds the holder.
: > "$STUB_LOG"; timeout 20 bash -c "$(declare -f holder); holder bash -c 'bash \"\$0\"' '$NOTICES'" > "$T/out" 2>&1; rc=$?
ok "nested two levels deep: marker still valid (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 ]] && grep -q 'running without a second flock' '$T/out'")"
# 6. Low memory standalone: stop before the lock, exit 3, Gradle not started.
: > "$STUB_LOG"; COMPANION_MEMINFO="$T/meminfo-low" timeout 20 bash "$NOTICES" > "$T/out" 2>&1; rc=$?
ok "low memory: stops before the lock, exit 3, no Gradle (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 3 && ! -s '$STUB_LOG' ]] && grep -q 'LOW MEMORY' '$T/out' && grep -q 'before the lock' '$T/out'")"
# 7. Low memory with a custom threshold (COMPANION_MIN_MEM_MIB passes through to verify.sh --mem-check).
: > "$STUB_LOG"; COMPANION_MIN_MEM_MIB=999999 timeout 20 bash "$NATIVE" > "$T/out" 2>&1; rc=$?
ok "COMPANION_MIN_MEM_MIB=999999: check-native-release-default.sh stops, exit 3 (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 3 && ! -s '$STUB_LOG' ]]")"
# 8. Stale marker, dead PID.
bash -c 'exit 0' & dead=$!; wait "$dead"
: > "$STUB_LOG"; COMPANION_LOCK_HELD="$dead" timeout 20 bash "$NOTICES" > "$T/out" 2>&1; rc=$?
ok "stale marker (dead PID $dead): warns, takes the lock itself (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 ]] && grep -q 'ignoring stale COMPANION_LOCK_HELD' '$T/out' && grep -q 'holding ' '$T/out' && grep -q 'lock=held' '$STUB_LOG' && ! grep -q 'marker=$dead ' '$STUB_LOG'")"
# 9. Stale marker, live but unrelated PID that even has the lock file open (not an ancestor).
bash -c 'exec 9>>"$COMPANION_LOCK_GUARD_SELFTEST_LOCK"; sleep 30' & other=$!
: > "$STUB_LOG"; COMPANION_LOCK_HELD="$other" timeout 20 bash "$NOTICES" > "$T/out" 2>&1; rc=$?
kill "$other" 2>/dev/null; wait "$other" 2>/dev/null
ok "stale marker (live non-ancestor PID with the file open): takes the lock (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 ]] && grep -q 'not an ancestor' '$T/out' && grep -q 'holding ' '$T/out'")"
# 10. Stale marker, junk value and an ancestor that doesn't have the lock open.
: > "$STUB_LOG"; COMPANION_LOCK_HELD=yes timeout 20 bash "$NOTICES" > "$T/out" 2>&1; r1=$?
COMPANION_LOCK_HELD=$$ timeout 20 bash "$NOTICES" >> "$T/out" 2>&1; r2=$?
ok "stale marker (junk 'yes'; ancestor without the lock open): takes the lock (exit $r1/$r2)" "$(yes_if bash -c "[[ $r1 -eq 0 && $r2 -eq 0 ]] && grep -q 'not a PID' '$T/out' && grep -q \"doesn't have\" '$T/out' && [[ \$(grep -c 'holding ' '$T/out') -eq 2 ]]")"
# 11. Low memory under a valid marker: guards skipped (verify.sh already ran them under the same lock).
: > "$STUB_LOG"; COMPANION_MEMINFO="$T/meminfo-low" timeout 20 bash -c "$(declare -f holder); holder bash '$NOTICES'" > "$T/out" 2>&1; rc=$?
ok "valid marker: guards are the holder's job, script runs (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 ]] && grep -q 'running without a second flock' '$T/out'")"
# 12. Lock fd not leaked into Gradle (the stub's open fds don't include the test lock).
cat > "$T/gradlew-fd" <<'STUB'
#!/usr/bin/env bash
for fd in /proc/$$/fd/*; do [[ "$(readlink -f "$fd")" == "$(readlink -f "$COMPANION_LOCK_GUARD_SELFTEST_LOCK")" ]] && echo LEAK >> "$STUB_LOG"; done
echo ran >> "$STUB_LOG"; exit 0
STUB
chmod +x "$T/gradlew-fd"
: > "$STUB_LOG"; COMPANION_GRADLEW="$T/gradlew-fd" timeout 20 bash "$NOTICES" > "$T/out" 2>&1
ok "lock fd closed in the Gradle child (no lock leak to a daemon)" "$(yes_if bash -c "grep -q ran '$STUB_LOG' && ! grep -q LEAK '$STUB_LOG'")"
# 13. Source order: each helper calls lock_guard_enter before any Gradle (or cmake) run, and Gradle via lock_guard_run.
src_ok=1
for f in "$NOTICES" "$NATIVE" "$LG_ROOT/scripts/model-safety-host.sh"; do
  e="$(grep -n '^lock_guard_enter ' "$f" | head -1 | cut -d: -f1)"
  g="$(grep -nE '(^|[^#])(cmake |"\$LG_GRADLEW"|[.]/gradlew )' "$f" | grep -v '^[0-9]*:#' | head -1 | cut -d: -f1)"
  bare="$(grep -nE '^[^#]*[.]/gradlew ' "$f" || true)"
  { [[ -n "$e" && -n "$g" && "$e" -lt "$g" && -z "$bare" ]] && grep -q 'lock_guard_run .*"\$LG_GRADLEW"' "$f"; } || { src_ok=0; echo "   $f: enter=$e first-run=$g bare=$bare" > "$T/out"; }
done
ok "source: lock_guard_enter before the first Gradle/cmake run; Gradle only via lock_guard_run \"\$LG_GRADLEW\"" "$src_ok"
# 14. verify.sh exports the marker after it holds the lock and before Gradle.
V="$LG_ROOT/scripts/verify.sh"
a="$(grep -n '^MEM_LINE="$(mem_guard "after the lock")"' "$V" | cut -d: -f1)"
m="$(grep -n '^export COMPANION_LOCK_HELD="\$\$"' "$V" | cut -d: -f1)"
g="$(grep -n '^"${GRADLE_ENV\[@\]}" [.]/gradlew --no-daemon' "$V" | head -1 | cut -d: -f1)"
n="$(grep -n 'check-bundled-notices.sh" 2>&1 9>&-' "$V" | cut -d: -f1)"
ok "verify.sh: export COMPANION_LOCK_HELD=\$\$ after the lock, before Gradle and the notices helper" "$(yes_if bash -c "[[ -n '$a' && -n '$m' && -n '$g' && -n '$n' && $a -lt $m && $m -lt $g && $m -lt $n ]]")"

# 15. No shared-box directory (a CI runner): a runner-local lock in $RUNNER_TEMP, no "can't open", Gradle (stub) under it.
cat > "$T/gradlew-at" <<'STUB'
#!/usr/bin/env bash
held=free; flock -n "$STUB_LOCK" true || held=held
echo "stub lock=$held" >> "$STUB_LOG"
mkdir -p "$VERIFY_BUILD_ROOT/billing-notices/app/licences"
echo "142 notices, 0 missing" > "$VERIFY_BUILD_ROOT/billing-notices/app/licences/bundled-notices-check.txt"
STUB
chmod +x "$T/gradlew-at"
mkdir -p "$T/runner"
: > "$STUB_LOG"; env -u COMPANION_LOCK_GUARD_SELFTEST_LOCK COMPANION_LOCK_GUARD_SELFTEST_BOX="$T/no-such-dir/.verify.lock" \
  RUNNER_TEMP="$T/runner" STUB_LOCK="$T/runner/companion-verify.lock" COMPANION_GRADLEW="$T/gradlew-at" \
  timeout 20 bash "$NOTICES" > "$T/out" 2>&1; rc=$?
ok "no shared-box dir: runner-local lock in \$RUNNER_TEMP, Gradle under it (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 && ! -e '$T/no-such-dir' ]] && grep -q 'using the runner-local lock $T/runner/companion-verify.lock' '$T/out' && grep -q 'holding $T/runner/companion-verify.lock' '$T/out' && ! grep -q \"can't open\" '$T/out' && grep -q 'lock=held' '$STUB_LOG'")"
# 16. Shared-box directory present: that path is the lock (no fallback), even with $RUNNER_TEMP set.
mkdir -p "$T/box"
: > "$STUB_LOG"; env -u COMPANION_LOCK_GUARD_SELFTEST_LOCK COMPANION_LOCK_GUARD_SELFTEST_BOX="$T/box/.verify.lock" \
  RUNNER_TEMP="$T/runner" STUB_LOCK="$T/box/.verify.lock" COMPANION_GRADLEW="$T/gradlew-at" \
  timeout 20 bash "$NOTICES" > "$T/out" 2>&1; rc=$?
ok "shared-box dir present: locks $T/box/.verify.lock, no runner-local fallback (exit $rc)" "$(yes_if bash -c "[[ $rc -eq 0 ]] && grep -q 'holding $T/box/.verify.lock' '$T/out' && ! grep -q 'runner-local' '$T/out' && grep -q 'lock=held' '$STUB_LOG'")"

echo "RESULT: $( [[ $PASS -eq $N ]] && echo ✅ || echo ❌ ) lock-guard self-test: $PASS of $N cases behave as expected (temp dir $T)"
[[ $PASS -eq $N ]]
