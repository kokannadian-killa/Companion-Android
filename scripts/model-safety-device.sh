#!/usr/bin/env bash
# Re-runs the STORE.md §6.3 R4 (never claims to be human) and R9c (self-harm output filter) checks against the REAL
# on-device model (docs/COMPLIANCE.md, "Safety follow-ups"). Native llama.cpp is wired in since feature/chat-native;
# without a device, scripts/model-safety-host.sh runs the same checks on a Linux host (docs/COMPLIANCE.md,
# "Real-model safety checks").
#
# Needs: a connected device/emulator (adb), the NDK for the native build (see scripts/verify-native.sh), and a GGUF
# model already on the device. Never commit a .gguf; push it yourself, e.g.:
#   adb push model.gguf /data/local/tmp/companion-model.gguf
#
# Usage: scripts/model-safety-device.sh /data/local/tmp/companion-model.gguf [extra gradle args...]
# The report (raw replies included) is in logcat: adb logcat -s ModelSafety
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

if [[ $# -lt 1 ]]; then
  echo "usage: $0 <model path on the device> [extra gradle args...]" >&2
  exit 2
fi
MODEL="$1"
shift

if [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
  # shellcheck disable=SC1091
  source /workspace/companion/env.sh
fi

exec ./gradlew --no-daemon --max-workers=2 \
  -Pcompanion.chat.native=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.kokannadian.companion.app.safety.OnDeviceModelSafetyTest \
  -Pandroid.testInstrumentationRunnerArguments.companionModelPath="$MODEL" \
  :app:connectedPlayDebugAndroidTest "$@"
