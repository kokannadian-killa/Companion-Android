#!/usr/bin/env bash
# Checks chat/build.gradle.kts's release rule (Companion Lead, 2026-10-30) with Gradle dry runs (-m): nothing is
# compiled, no CMake runs; only the build is configured and the task graph printed.
#   1. A release task turns the native llama.cpp build ON by default (the graph has :chat's CMake tasks).
#   2. A debug task keeps it OFF (no CMake tasks).
#   3. -Pcompanion.chat.native=false on a release task fails with the GradleException message.
#   4. -Pcompanion.chat.native=true on a release task is accepted.
#   5. The bare umbrella task `assemble` (builds release variants too) counts as release: native ON.
# Writes only Gradle's configuration caches under VERIFY_BUILD_ROOT (default <repo>/.verify-build, as verify.sh).
# Usage: scripts/check-native-release-default.sh   (source /workspace/companion/env.sh first on the shared box)
# Lock: takes /workspace/companion/.verify.lock itself (with the disk and MemAvailable guards) unless it runs under
# verify.sh's held-lock marker COMPANION_LOCK_HELD; see scripts/lib/lock-guard.sh. COMPANION_GRADLEW overrides ./gradlew.
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2
if [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
  # shellcheck disable=SC1091
  source /workspace/companion/env.sh
fi
BUILD_ROOT="${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}"
mkdir -p "$BUILD_ROOT"
INIT="$BUILD_ROOT/verify-init.gradle"
[[ -f "$INIT" ]] || cat > "$INIT" <<GRADLE
allprojects { p ->
    p.layout.buildDirectory.set(new File("$BUILD_ROOT", p.path == ":" ? "root" : p.path.substring(1).replace(':', '/')))
}
GRADLE

# shellcheck source-path=SCRIPTDIR source=lib/lock-guard.sh
source "$ROOT/scripts/lib/lock-guard.sh"
lock_guard_enter "check-native-release-default.sh"
gw() { lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 --init-script "$INIT" --project-cache-dir "$BUILD_ROOT/.gradle-project" -m "$@" 2>&1; }
# AGP's native tasks for :chat (names differ a little between AGP versions: buildCMake*, externalNativeBuild*).
NATIVE_RE=':chat:(buildCMake|externalNativeBuild|configureCMake)'
FAIL=0
check() { if [[ "$2" == ok ]]; then echo "✅ $1"; else echo "❌ $1"; FAIL=1; fi; }

out="$(gw :app:bundlePlayRelease)"; rc=$?
[[ $rc -eq 0 ]] && grep -Eq "$NATIVE_RE" <<<"$out" && r=ok || r=bad
check "release task: native ON by default (:chat CMake tasks in the graph)" "$r"

out="$(gw :app:assemblePlayDebug)"; rc=$?
[[ $rc -eq 0 ]] && ! grep -Eq "$NATIVE_RE" <<<"$out" && r=ok || r=bad
check "debug task: native OFF by default" "$r"

out="$(gw :app:bundlePlayRelease -Pcompanion.chat.native=false)"; rc=$?
[[ $rc -ne 0 ]] && grep -q "is not allowed for a release build" <<<"$out" && r=ok || r=bad
check "release + -Pcompanion.chat.native=false: fails with the GradleException" "$r"

out="$(gw :app:assemblePlayRelease -Pcompanion.chat.native=true)"; rc=$?
[[ $rc -eq 0 ]] && grep -Eq "$NATIVE_RE" <<<"$out" && r=ok || r=bad
check "release + -Pcompanion.chat.native=true: accepted" "$r"

out="$(gw assemble)"; rc=$?
[[ $rc -eq 0 ]] && grep -Eq "$NATIVE_RE" <<<"$out" && r=ok || r=bad
check "bare assemble: counts as release, native ON (fail safe)" "$r"

exit $FAIL
