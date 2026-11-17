#!/usr/bin/env bash
# Re-runs the STORE.md §6.3 R4 (never claims to be human) and R9c (self-harm output filter) checks against the REAL
# on-device model (docs/COMPLIANCE.md, "Safety follow-ups"). Native llama.cpp is wired in since #126;
# without a device, scripts/model-safety-host.sh runs the same checks on a Linux host (docs/COMPLIANCE.md,
# "Real-model safety checks").
#
# Needs: a connected device/emulator (adb), the NDK for the native build (see scripts/verify-native.sh), and a GGUF
# model already on the device. Never commit a .gguf; push it yourself, e.g.:
#   adb push model.gguf /data/local/tmp/companion-model.gguf
# Newer Android often stops the app reading /data/local/tmp (SELinux). Then copy it into the debuggable app's own
# files dir and pass files:<name> instead of a path:
#   adb shell "cat /data/local/tmp/companion-model.gguf | run-as com.kokannadian.companion sh -c 'cat > files/companion-model.gguf'"
#   (com.kokannadian.companion = launchApplicationId in app/build.gradle.kts; scripts/install-on-phone.sh --print-package-id)
#   scripts/model-safety-device.sh files:companion-model.gguf
# A model argument that can't be read makes the test FAIL (never a silent skip); see chat/.../safety/ModelPathArgument.kt.
#
# Usage: scripts/model-safety-device.sh </absolute/device/path.gguf | files:<name>> [extra gradle args...]
# The report (raw replies included) is in logcat: adb logcat -s ModelSafety
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

if [[ $# -lt 1 ]]; then
  echo "usage: $0 </absolute/device/path.gguf | files:<name>> [extra gradle args...]" >&2
  exit 2
fi
MODEL="$1"
shift

if [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
  # shellcheck disable=SC1091
  source /workspace/companion/env.sh
fi
# Team rule (docs/CONTRIBUTING.md): disk OK, MemAvailable >= 4096 MiB and /workspace/companion/.verify.lock held for
# the whole Gradle run (exit 3 if a guard stops it); under scripts/verify.sh it doesn't lock again.
# shellcheck source-path=SCRIPTDIR source=lib/lock-guard.sh
source "$ROOT/scripts/lib/lock-guard.sh"
lock_guard_enter "model-safety-device.sh"
lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 \
  -Pcompanion.chat.native=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.kokannadian.companion.app.safety.OnDeviceModelSafetyTest \
  -Pandroid.testInstrumentationRunnerArguments.companionModelPath="$MODEL" \
  :app:connectedPlayDebugAndroidTest "$@"
