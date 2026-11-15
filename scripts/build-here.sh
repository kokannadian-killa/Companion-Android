#!/usr/bin/env bash
# One command from a fresh checkout on the shared box (docs/INSTALL.md):
#   git lfs pull (shipped sprites must be real PNGs, not LFS pointers) -> ./gradlew assembleDebug test
#   -> prints the debug APK paths, sizes and sha256 plus the unit-test count.
# Toolchain: scripts/env-here.sh (JDK + SDK under /workspace/companion/toolchain, nothing from /workspace/lillith).
# Team rules (docs/CONTRIBUTING.md): holds the shared lock through scripts/lib/lock-guard.sh (disk >= 8192 MiB free on /
# and MemAvailable >= 4096 MiB, before and after the wait), --no-daemon --max-workers=2, own build dir. Never --stop.
#
# Usage: scripts/build-here.sh [--all-abis] [--no-tests] [extra gradle args...]
#   --all-abis   -PallAbis=true (adds x86_64 + armeabi-v7a native libs: needed for an x86_64 emulator, docs/BUILD-ABIS.md)
#   --no-tests   assembleDebug only
#   HERE_BUILD_DIR   build outputs (default <repo>/.here-build; passed to Gradle as COMPANION_BUILD_DIR)
#   HERE_GUARD_TRIES guard retries before giving up (default 5, 60 s apart); then exit 3 without starting Gradle
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

ABI_ARGS=(); TASKS=(assembleDebug test); EXTRA=()
for a in "$@"; do
  case "$a" in
    --all-abis) ABI_ARGS=(-PallAbis=true) ;;
    --no-tests) TASKS=(assembleDebug) ;;
    -h|--help) sed -n '2,13p' "$0"; exit 0 ;;
    *) EXTRA+=("$a") ;;
  esac
done

# shellcheck source-path=SCRIPTDIR source=env-here.sh
source "$ROOT/scripts/env-here.sh"
if [[ -d "$COMPANION_TOOLCHAIN/qa-sdk" ]] && ! companion_toolchain_check; then
  echo "build-here.sh: the toolchain resolves into /workspace/lillith (above) - run scripts/setup-toolchain.sh" >&2; exit 2
fi
[[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]] || { echo "build-here.sh: no JDK 17 (JAVA_HOME) - run scripts/setup-toolchain.sh" >&2; exit 2; }
[[ -n "${ANDROID_HOME:-}" && -d "$ANDROID_HOME/platforms" ]] || { echo "build-here.sh: no Android SDK (ANDROID_HOME) - run scripts/setup-toolchain.sh" >&2; exit 2; }
echo "build-here.sh: JAVA_HOME=$JAVA_HOME"
echo "build-here.sh: ANDROID_HOME=$ANDROID_HOME"

# 1. LFS: the shipped sprites (same include as CI).
command -v git-lfs >/dev/null || { echo "build-here.sh: git-lfs missing (install it in ~/.local/bin)" >&2; exit 2; }
git lfs install --local >/dev/null 2>&1 || true   # "Hook already exists" is fine: the pull is what matters
git lfs pull --include="avatar/src/main/assets/sprites/**" --exclude="" || { echo "build-here.sh: git lfs pull failed" >&2; exit 2; }
pointers=0
while IFS= read -r -d '' f; do
  sig="$(od -An -tx1 -N8 "$f" | tr -d ' \n')"
  [[ "$sig" == 89504e470d0a1a0a ]] || { echo "Not a real PNG (missing LFS object?): $f" >&2; pointers=$((pointers + 1)); }
done < <(find avatar/src/main/assets/sprites -type f -name '*.png' -print0 2>/dev/null)
(( pointers == 0 )) || { echo "build-here.sh: $pointers sprite(s) are not real PNGs - stop" >&2; exit 2; }
echo "build-here.sh: sprites OK ($(find avatar/src/main/assets/sprites -type f -name '*.png' | wc -l) real PNGs)"

# 2. Guards with a few retries, then the lock (lock-guard checks both guards again before and after the wait).
tries="${HERE_GUARD_TRIES:-5}"
for ((i = 1; ; i++)); do
  if d="$(bash scripts/verify.sh --disk-check 2>&1)" && m="$(bash scripts/verify.sh --mem-check 2>&1)"; then break; fi
  echo "build-here.sh: guard not met (try $i/$tries): ${d:-} ${m:-}" >&2
  (( i >= tries )) && { echo "build-here.sh: still blocked - Gradle not started" >&2; exit 3; }
  sleep 60
done
# shellcheck source-path=SCRIPTDIR source=lib/lock-guard.sh
source "$ROOT/scripts/lib/lock-guard.sh"
lock_guard_enter "build-here.sh"

BUILD_DIR="${HERE_BUILD_DIR:-$ROOT/.here-build}"
mkdir -p "$BUILD_DIR"
start=$SECONDS
echo "build-here.sh: ./gradlew ${TASKS[*]} ${ABI_ARGS[*]} ${EXTRA[*]} (build dir $BUILD_DIR)"
lock_guard_run env COMPANION_BUILD_DIR="$BUILD_DIR" "$LG_GRADLEW" --no-daemon --max-workers=2 \
  -Pkotlin.compiler.execution.strategy=in-process "${TASKS[@]}" "${ABI_ARGS[@]}" "${EXTRA[@]}"
rc=$?
elapsed=$((SECONDS - start))
(( rc == 0 )) || { echo "build-here.sh: Gradle FAILED (exit $rc) after ${elapsed}s" >&2; exit "$rc"; }

# 3. Report.
if [[ " ${TASKS[*]} " == *" test "* ]]; then
  heads="$(find "$BUILD_DIR" -path '*/test-results/*' -name 'TEST-*.xml' -print0 | xargs -0 -r grep -h -o '<testsuite [^>]*>')"
  attr_sum() { grep -o " $1=\"[0-9]*\"" <<<"$heads" | tr -dc '0-9\n' | awk '{ s += $1 } END { print s + 0 }'; }
  tests="$(attr_sum tests)"; fails=$(( $(attr_sum failures) + $(attr_sum errors) )); skips="$(attr_sum skipped)"
  echo "build-here.sh: unit tests: $tests run, $fails failed, $skips skipped"
fi
echo "build-here.sh: Gradle wall time ${elapsed}s"
found=0
for apk in "$BUILD_DIR/app/outputs/apk/play/debug/app-play-debug.apk" "$BUILD_DIR/app/outputs/apk/direct/debug/app-direct-debug.apk"; do
  [[ -f "$apk" ]] || continue
  found=1
  echo "APK: $apk"
  echo "  size:   $(stat -c %s "$apk") bytes"
  echo "  sha256: $(sha256sum "$apk" | cut -d' ' -f1)"
  echo "  ABIs:   $(unzip -l "$apk" 'lib/*' 2>/dev/null | awk -F/ '/ lib\//{print $2}' | sort -u | tr '\n' ' ')"
done
(( found )) || { echo "build-here.sh: no debug APK found under $BUILD_DIR/app/outputs/apk" >&2; exit 1; }
