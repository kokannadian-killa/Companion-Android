#!/usr/bin/env bash
# Same gate as scripts/verify.sh, but with the llama.cpp JNI bridge enabled
# (-Pcompanion.chat.native=true). Native stays OFF in verify.sh.
#
# Needs NDK r27 (ndk;27.3.13750724) + cmake;3.22.1 in $ANDROID_HOME
# (on the shared box: /workspace/companion/toolchain/qa-sdk via scripts/env-here.sh, whose NDK has build/; the shared
# toolchain/android-sdk/ndk has none, K29) and network
# access on first run (CMake FetchContent pulls the pinned llama.cpp tarball).
# Compiles with -j 2 (CMake job pool) and --max-workers=2.
#
# Usage: scripts/verify-native.sh [--out FILE] [--fast] [extra gradle args...]  (same flags as verify.sh)
#   VERIFY_NATIVE_BUILD_ROOT  build outputs (default: <repo>/.verify-native-build)
#   ABIs: arm64-v8a,x86_64 by default; phones only: -Pcompanion.chat.abis=arm64-v8a
#   Memory guard: verify.sh's (MemAvailable >= COMPANION_MIN_MEM_MIB, default 4096 MiB, before and after the lock);
#   on exit 3 (low memory) or 75 (--no-wait) the bridge check is skipped.
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

# Toolchain (K29): the clean one from scripts/env-here.sh when present, else env.sh / the caller's; never Lillith.
# shellcheck source-path=SCRIPTDIR source=lib/toolchain-env.sh
source "$ROOT/scripts/lib/toolchain-env.sh"
companion_toolchain_env "verify-native" || exit 2

NDK_VERSION="27.3.13750724"
if [[ ! -d "${ANDROID_HOME:-/nonexistent}/ndk/$NDK_VERSION" ]]; then
  echo "verify-native: NDK $NDK_VERSION not found in \$ANDROID_HOME (${ANDROID_HOME:-unset})." >&2
  echo "Install it with sdkmanager \"ndk;$NDK_VERSION\" \"cmake;3.22.1\"." >&2
  exit 2
fi
# K29: an NDK dir without build/ (a partial unpack) makes AGP's CMake configure fail late; stop before the lock.
NDK_TC="$ANDROID_HOME/ndk/$NDK_VERSION/build/cmake/android.toolchain.cmake"
if [[ ! -f "$NDK_TC" ]]; then
  echo "verify-native: NDK $NDK_VERSION at $(readlink -f "$ANDROID_HOME/ndk/$NDK_VERSION") has no build/cmake/android.toolchain.cmake (K29: partial NDK)." >&2
  echo "Reinstall it into a clean SDK (scripts/setup-toolchain.sh); never into the shared toolchain/android-sdk/ndk." >&2
  exit 2
fi
echo "verify-native: NDK $NDK_VERSION -> $(readlink -f "$ANDROID_HOME/ndk/$NDK_VERSION") (toolchain file present)"

export VERIFY_BUILD_ROOT="${VERIFY_NATIVE_BUILD_ROOT:-$ROOT/.verify-native-build}"
# verify.sh reads its own flags first, so the native property goes last.
bash "$ROOT/scripts/verify.sh" "$@" -Pcompanion.chat.native=true
RC=$?
# verify.sh's memory guard (exit 3) or --no-wait (exit 75) stopped it before Gradle: there is no new APK to inspect,
# and an older one in the build dir would give a misleading bridge row.
if [[ $RC -eq 3 || $RC -eq 75 ]]; then
  echo
  echo "| Native bridge | not checked: verify.sh stopped before Gradle (exit $RC) |"
  exit $RC
fi

# The bridge must actually be packaged, otherwise the native flag silently did nothing.
APK="$(find "$VERIFY_BUILD_ROOT" \( -path '*outputs/apk/play/debug/*.apk' -o -path '*outputs/apk/debug/*.apk' \) 2>/dev/null | sort -r | head -1)"
SO_LINES=""
if [[ -n "$APK" ]]; then
  SO_LINES="$(unzip -l "$APK" 2>/dev/null | awk '/libcompanion_llama\.so$/{printf "%s (%d KB)\n", $4, $1/1024}')"
fi
echo
if [[ -n "$SO_LINES" ]]; then
  echo "| Native bridge | NDK $NDK_VERSION; in APK: $(echo "$SO_LINES" | paste -sd ';' | sed 's/;/, /g') |"
else
  echo "| Native bridge | ❌ libcompanion_llama.so not found in the debug APK |"
  [[ $RC -eq 0 ]] && RC=1
fi
exit $RC
