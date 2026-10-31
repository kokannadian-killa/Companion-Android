#!/usr/bin/env bash
# Runs one Gradle command under the team's lock rule (docs/CONTRIBUTING.md): disk OK and MemAvailable >= 4096 MiB,
# /workspace/companion/.verify.lock held, both guards checked again after the wait (exit 3 on a stop), always
# --no-daemon --max-workers=2. Under scripts/verify.sh (COMPANION_LOCK_HELD) it runs without locking again.
# For the one-off commands the docs show (docs/MODELS.md native debug build, docs/qa/pg13-prompts.md unit tests).
#
# Usage: scripts/gradle-locked.sh <gradle tasks and args...>
#   e.g. scripts/gradle-locked.sh :chat:assembleDebug -Pcompanion.chat.native=true
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2
[[ $# -ge 1 ]] || { echo "usage: $0 <gradle tasks and args...>" >&2; exit 2; }

if [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
  # shellcheck disable=SC1091
  source /workspace/companion/env.sh
fi
# shellcheck source-path=SCRIPTDIR source=lib/lock-guard.sh
source "$ROOT/scripts/lib/lock-guard.sh"
lock_guard_enter "gradle-locked.sh"
lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 "$@"
