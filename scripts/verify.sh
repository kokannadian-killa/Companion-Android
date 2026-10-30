#!/usr/bin/env bash
# Local merge gate while GitHub Actions is unavailable.
# Runs `./gradlew assembleDebug test` with its own build dir and 2 workers,
# then prints a Markdown summary to paste into PRs.
#
# Usage: scripts/verify.sh [--out FILE] [extra gradle args...]
#   VERIFY_BUILD_ROOT  where build outputs go (default: <repo>/.verify-build)
#   Source /workspace/companion/env.sh first on the shared box (JDK, SDK, Gradle cache).
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

OUT=""
if [[ "${1:-}" == "--out" ]]; then OUT="${2:?--out needs a file}"; shift 2; fi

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

if [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
  # shellcheck disable=SC1091
  source /workspace/companion/env.sh
fi

GRADLE_PID=""
cleanup() { [[ -n "$GRADLE_PID" ]] && kill "$GRADLE_PID" 2>/dev/null; }
trap cleanup INT TERM

SHA="$(git rev-parse --short HEAD 2>/dev/null || echo unknown)"
BRANCH="$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo unknown)"
DIRTY=""; [[ -n "$(git status --porcelain 2>/dev/null)" ]] && DIRTY=" (uncommitted changes)"
START=$(date +%s)

# Only clear old test results, so stale XML can't hide a failure.
find "$BUILD_ROOT" -type d -name test-results -prune -exec rm -rf {} + 2>/dev/null

./gradlew --no-daemon --max-workers=2 --init-script "$INIT" \
  --project-cache-dir "$BUILD_ROOT/.gradle-project" \
  assembleDebug test "$@" >"$LOG" 2>&1 &
GRADLE_PID=$!
wait "$GRADLE_PID"; RC=$?
GRADLE_PID=""
DUR=$(( $(date +%s) - START ))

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

APK="$(find "$BUILD_ROOT" -path '*outputs/apk/debug/*.apk' 2>/dev/null | head -1)"
APK_LINE="none produced"
if [[ -n "$APK" ]]; then
  APK_LINE="\`${APK#"$ROOT"/}\` ($(du -h "$APK" | cut -f1))"
fi

if [[ $RC -eq 0 && $FAILED -eq 0 ]]; then RESULT="✅ PASS"; else RESULT="❌ FAIL"; fi

SUMMARY="$(cat <<MD
### verify.sh: $RESULT

| | |
|---|---|
| Commit | \`$SHA\` on \`$BRANCH\`$DIRTY |
| Gradle | \`assembleDebug test\`, exit $RC, $((DUR/60))m $((DUR%60))s, --max-workers=2 |
| Unit tests | $PASSED passed, $FAILED failed, $SKIPS skipped ($TESTS total) |
| Debug APK | $APK_LINE |
MD
)"

if [[ $RC -ne 0 ]]; then
  SUMMARY+=$'\n\n<details><summary>Gradle errors</summary>\n\n```\n'
  SUMMARY+="$(grep -E '^(e: |FAILURE|\* What went wrong|> |.*FAILED$)' "$LOG" | head -40)"
  SUMMARY+=$'\n```\n</details>'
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
