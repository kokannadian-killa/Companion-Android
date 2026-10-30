#!/usr/bin/env bash
# Bundled notices gate (Play Billing build): fails if any library in the playRelease runtime classpath with
# -PplayBilling=true carries third_party_licenses (.json/.txt, Google's notice format) that the app's merged assets
# don't ship word for word (Settings > About > Open-source licences). Runs :app:checkBundledLicenceNotices, see
# app/build.gradle.kts "Notices bundled inside Google libraries". Placeholder product ID is fine: no bundle is built.
# Output: details, then a final line "RESULT: <markdown cell>" (verify.sh puts that in its table).
# Exit: 0 = every notice shipped, 1 = notices missing or the check failed to run.
#   VERIFY_BUILD_ROOT  build outputs go to $VERIFY_BUILD_ROOT/billing-notices (default: <repo>/.verify-build/...)
# Lock: takes /workspace/companion/.verify.lock itself (with the disk and MemAvailable guards) unless it runs under
# verify.sh's held-lock marker COMPANION_LOCK_HELD; see scripts/lib/lock-guard.sh. COMPANION_GRADLEW overrides ./gradlew.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2
# shellcheck source-path=SCRIPTDIR source=lib/lock-guard.sh
source "$ROOT/scripts/lib/lock-guard.sh"

BUILD_ROOT="${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}/billing-notices"
INIT="$BUILD_ROOT/init.gradle"
mkdir -p "$BUILD_ROOT"
# Its own build dir: a -PplayBilling=true build must not mix outputs with verify.sh's default build.
cat > "$INIT" <<GRADLE
allprojects { p ->
    p.layout.buildDirectory.set(new File("$BUILD_ROOT", p.path == ":" ? "root" : p.path.substring(1).replace(':', '/')))
}
GRADLE

lock_guard_enter "check-bundled-notices.sh"
OUT="$(lock_guard_run env -u COMPANION_BUILD_DIR "$LG_GRADLEW" --no-daemon --max-workers=2 --init-script "$INIT" \
  --project-cache-dir "$BUILD_ROOT/.gradle-project" -PplayBilling=true \
  -Pkotlin.compiler.execution.strategy=in-process :app:checkBundledLicenceNotices 2>&1)"; RC=$?
REPORT="$BUILD_ROOT/app/licences/bundled-notices-check.txt"
if [[ $RC -eq 0 && -f "$REPORT" ]]; then
  cat "$REPORT"
  echo "RESULT: ✅ Play Billing build: $(head -1 "$REPORT")"
  exit 0
fi
printf '%s\n' "$OUT" | grep -E '^(FAILURE|\* What went wrong|> |  |e: )' | head -60
[[ -f "$REPORT" ]] && cat "$REPORT"
echo "RESULT: ❌ Play Billing build ships without some third_party_licenses notices (or the check failed): see scripts/check-bundled-notices.sh"
exit 1
