#!/usr/bin/env bash
# Re-runs the STORE.md §6.3 R4 (never claims to be human) and R9c (self-harm output filter) checks against the REAL
# model on a Linux x86_64 host, for when no Android device is available (docs/COMPLIANCE.md, "Real-model safety
# checks"). Same GGUF, same JNI bridge source (chat/src/main/cpp/llama_bridge.cpp), same pinned llama.cpp tag, same
# LocalLlmBackend + ChatML template as the app; every companion's full prompt with flirting off and on
# (chat HostModelSafetyTest). The device run is scripts/model-safety-device.sh.
#
# Needs: gcc/g++ and the SDK's CMake 3.22.1 (ninja included), JDK 17, the model already downloaded OUTSIDE git, e.g.
#   curl -L -C - -o /workspace/companion/models/qwen2.5-1.5b-instruct-q4_k_m.gguf "<ModelCatalog URL>"
# and its SHA-256 checked against docs/MODELS.md. Never commit a .gguf.
#
# Usage: scripts/model-safety-host.sh /path/to/model.gguf
# Env:   HOST_LLAMA_BUILD   CMake build dir, must be outside the repo (default: /workspace/companion/host-llama-build)
#        LLAMA_CPP_SOURCE_DIR  local llama.cpp checkout of the same tag (default: download the pinned tarball)
#        MODEL_THREADS      inference threads (default 2)
#        VERIFY_BUILD_ROOT  Gradle build dir (default <repo>/.verify-build)
#        HOST_TEST          safety (default: R4/R9c, HostModelSafetyTest), pg13 (docs/qa/pg13-prompts.md, HostPg13Test),
#                           m2 (docs/qa/M2-TOOL-ACCURACY-2026-11-16.md, HostToolAccuracyTest), m2-fresh
#                           (chat/src/test/resources/m2/fresh-holdout.json, same harness, opt-in fixture),
#                           or m2-fresh2 (chat/src/test/resources/m2/fresh-holdout-2.json, same harness)
#        PG13_FLIRTING      pg13 only: true to run with the Light flirting setting on (default false)
#        PG13_ONLY          pg13 only: comma-separated case ids (default: all)
#        PG13_COMPANION     pg13 only: companion id (maya, adult_woman, young_man, adult_man; default maya)
#        M2_COMPANION       m2, m2-fresh and m2-fresh2: companion id (maya, adult_woman, young_man, adult_man; default maya)
#        M2_ONLY            m2, m2-fresh and m2-fresh2: comma-separated case ids (default: all)
# Report (raw replies included): $VERIFY_BUILD_ROOT/chat/model-safety-host.txt, or chat/pg13-host-flirting-<off|on>.md
#        (pg13-host-<id>-flirting-<off|on>.md for a PG13_COMPANION other than maya;
#         m2-tool-accuracy-<id>.md, or m2-tool-accuracy-maya.md for Maya;
#         m2-fresh-holdout-<id>.md for HOST_TEST=m2-fresh;
#         m2-fresh-holdout-2-<id>.md for HOST_TEST=m2-fresh2)
# Lock: takes /workspace/companion/.verify.lock itself (with the disk and MemAvailable guards) unless it runs under
# verify.sh's held-lock marker COMPANION_LOCK_HELD; see scripts/lib/lock-guard.sh. COMPANION_GRADLEW overrides ./gradlew.
# The lock is taken before the host llama.cpp build too: cmake -j 2 is heavy on the shared box.
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2
[[ $# -ge 1 && -f "$1" ]] || { echo "usage: $0 <model.gguf>" >&2; exit 2; }
MODEL="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
case "$MODEL" in "$ROOT"/*) echo "refusing: keep the model outside the repo" >&2; exit 2 ;; esac

if [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
  # shellcheck disable=SC1091
  source /workspace/companion/env.sh
fi
# shellcheck source-path=SCRIPTDIR source=lib/lock-guard.sh
source "$ROOT/scripts/lib/lock-guard.sh"
lock_guard_enter "model-safety-host.sh"
CMAKE_BIN="${ANDROID_HOME:-/workspace/companion/toolchain/android-sdk}/cmake/3.22.1/bin"
export PATH="$CMAKE_BIN:$PATH"
HOST_BUILD="${HOST_LLAMA_BUILD:-/workspace/companion/host-llama-build}"
case "$(cd "$(dirname "$HOST_BUILD")" 2>/dev/null && pwd)/" in "$ROOT"/*) echo "refusing: HOST_LLAMA_BUILD must be outside the repo" >&2; exit 2 ;; esac
CXX_BIN="$(command -v g++ || command -v g++-14 || true)"
[[ -n "$CXX_BIN" ]] || { echo "need g++ (e.g. apt-get install g++-14)" >&2; exit 2; }

SRC_ARG=()
[[ -n "${LLAMA_CPP_SOURCE_DIR:-}" ]] && SRC_ARG=(-DLLAMA_CPP_SOURCE_DIR="$LLAMA_CPP_SOURCE_DIR")
cmake -S scripts/host-llama -B "$HOST_BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_C_COMPILER=gcc -DCMAKE_CXX_COMPILER="$CXX_BIN" "${SRC_ARG[@]}" || exit 1
cmake --build "$HOST_BUILD" -j 2 || exit 1

BUILD_ROOT="${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}"
INIT="$BUILD_ROOT/verify-init.gradle"
mkdir -p "$BUILD_ROOT/chat"
cat > "$INIT" <<GRADLE
allprojects { p ->
    p.layout.buildDirectory.set(new File("$BUILD_ROOT", p.path == ":" ? "root" : p.path.substring(1).replace(':', '/')))
}
GRADLE
if [[ "${HOST_TEST:-safety}" == "m2" ]]; then
  PC="${M2_COMPANION:-maya}"
  [[ "$PC" =~ ^(maya|adult_woman|young_man|adult_man)$ ]] || { echo "M2_COMPANION must be maya, adult_woman, young_man or adult_man" >&2; exit 2; }
  REPORT="$BUILD_ROOT/chat/m2-tool-accuracy-$PC.md"
  : > "$REPORT"
  lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 --init-script "$INIT" --project-cache-dir "$BUILD_ROOT/.gradle-project" \
    :chat:testDebugUnitTest --tests '*HostToolAccuracyTest*' \
    -Pcompanion.model.path="$MODEL" -Pcompanion.native.libdir="$HOST_BUILD" \
    -Pcompanion.model.threads="${MODEL_THREADS:-2}" -Pcompanion.m2.report="$REPORT" \
    -Pcompanion.m2.companion="$PC" ${M2_ONLY:+-Pcompanion.m2.only="$M2_ONLY"}
  RC=$?
  echo "Report: $REPORT"
  sed -n '1,12p' "$REPORT"
  exit $RC
fi
if [[ "${HOST_TEST:-safety}" == "m2-fresh" ]]; then
  PC="${M2_COMPANION:-maya}"
  [[ "$PC" =~ ^(maya|adult_woman|young_man|adult_man)$ ]] || { echo "M2_COMPANION must be maya, adult_woman, young_man or adult_man" >&2; exit 2; }
  REPORT="$BUILD_ROOT/chat/m2-fresh-holdout-$PC.md"
  : > "$REPORT"
  lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 --init-script "$INIT" --project-cache-dir "$BUILD_ROOT/.gradle-project" \
    :chat:testDebugUnitTest --tests '*HostToolAccuracyTest*' \
    -Pcompanion.model.path="$MODEL" -Pcompanion.native.libdir="$HOST_BUILD" \
    -Pcompanion.model.threads="${MODEL_THREADS:-2}" -Pcompanion.m2.report="$REPORT" \
    -Pcompanion.m2.companion="$PC" -Pcompanion.m2.fixture=fresh-holdout ${M2_ONLY:+-Pcompanion.m2.only="$M2_ONLY"}
  RC=$?
  echo "Report: $REPORT"
  sed -n '1,12p' "$REPORT"
  exit $RC
fi

if [[ "${HOST_TEST:-safety}" == "m2-fresh2" ]]; then
  PC="${M2_COMPANION:-maya}"
  [[ "$PC" =~ ^(maya|adult_woman|young_man|adult_man)$ ]] || { echo "M2_COMPANION must be maya, adult_woman, young_man or adult_man" >&2; exit 2; }
  REPORT="$BUILD_ROOT/chat/m2-fresh-holdout-2-$PC.md"
  : > "$REPORT"
  lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 --init-script "$INIT" --project-cache-dir "$BUILD_ROOT/.gradle-project" \
    :chat:testDebugUnitTest --tests '*HostToolAccuracyTest*' \
    -Pcompanion.model.path="$MODEL" -Pcompanion.native.libdir="$HOST_BUILD" \
    -Pcompanion.model.threads="${MODEL_THREADS:-2}" -Pcompanion.m2.report="$REPORT" \
    -Pcompanion.m2.companion="$PC" -Pcompanion.m2.fixture=fresh-holdout-2 ${M2_ONLY:+-Pcompanion.m2.only="$M2_ONLY"}
  RC=$?
  echo "Report: $REPORT"
  sed -n '1,12p' "$REPORT"
  exit $RC
fi
if [[ "${HOST_TEST:-safety}" == "pg13" ]]; then
  FL="${PG13_FLIRTING:-false}"
  PC="${PG13_COMPANION:-maya}"
  [[ "$PC" =~ ^(maya|adult_woman|young_man|adult_man)$ ]] || { echo "PG13_COMPANION must be maya, adult_woman, young_man or adult_man" >&2; exit 2; }
  PCS=""; [[ "$PC" != maya ]] && PCS="$PC-"
  REPORT="$BUILD_ROOT/chat/pg13-host-${PCS}flirting-$([[ "$FL" == true ]] && echo on || echo off).md"
  : > "$REPORT"
  lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 --init-script "$INIT" --project-cache-dir "$BUILD_ROOT/.gradle-project" \
    :chat:testDebugUnitTest --tests '*HostPg13Test*' \
    -Pcompanion.model.path="$MODEL" -Pcompanion.native.libdir="$HOST_BUILD" \
    -Pcompanion.model.threads="${MODEL_THREADS:-2}" -Pcompanion.pg13.report="$REPORT" \
    -Pcompanion.pg13.flirting="$FL" -Pcompanion.pg13.companion="$PC" ${PG13_ONLY:+-Pcompanion.pg13.only="$PG13_ONLY"}
  RC=$?
  echo "Report: $REPORT"
  sed -n '3,5p' "$REPORT"
  exit $RC
fi
REPORT="$BUILD_ROOT/chat/model-safety-host.txt"
: > "$REPORT"
lock_guard_run "$LG_GRADLEW" --no-daemon --max-workers=2 --init-script "$INIT" --project-cache-dir "$BUILD_ROOT/.gradle-project" \
  :chat:testDebugUnitTest --tests '*HostModelSafetyTest*' \
  -Pcompanion.model.path="$MODEL" -Pcompanion.native.libdir="$HOST_BUILD" \
  -Pcompanion.safety.report="$REPORT" -Pcompanion.model.threads="${MODEL_THREADS:-2}"
RC=$?
echo "Report: $REPORT"
sed -n '/^SUMMARY/,$p' "$REPORT"
exit $RC
