# shellcheck shell=bash
# Picks the build toolchain for verify.sh, verify-native.sh, gradle-locked.sh and tools/release-apk.sh (K29).
# Usage (sourced): source scripts/lib/toolchain-env.sh && companion_toolchain_env <script-name> || exit 2
#   1. The clean, self-contained toolchain (scripts/env-here.sh, #310) when it's present and usable:
#      $COMPANION_TOOLCHAIN/qa-sdk with platforms/ and a JDK 17 under $COMPANION_TOOLCHAIN/jdk. Its NDK
#      (qa-sdk/ndk/27.3.13750724) has build/; the shared android-sdk/ndk doesn't (K29).
#   2. Otherwise, only when the caller set no JAVA_HOME: /workspace/companion/env.sh (older shared-box setup).
#   3. Otherwise (CI runners, laptops): the caller's JAVA_HOME / ANDROID_HOME as they are.
# On every path, nothing may resolve into /workspace/lillith (JDK, SDK, NDK, cmake, build-tools, platforms): if it
# does, this prints what and returns 1, and the caller stops. It never edits env.sh or any toolchain.
companion_toolchain_lillith_paths() {
  local p r
  for p in "${JAVA_HOME:-}" "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "${ANDROID_NDK_HOME:-}" "${ANDROID_NDK_ROOT:-}" \
           "${ANDROID_HOME:-/nonexistent}"/* "${ANDROID_HOME:-/nonexistent}"/ndk/* "${ANDROID_HOME:-/nonexistent}"/cmake/* \
           "${ANDROID_HOME:-/nonexistent}"/build-tools/* "${ANDROID_HOME:-/nonexistent}"/platforms/*; do
    [[ -n "$p" && -e "$p" ]] || continue
    r="$(readlink -f "$p")"
    [[ "$r" == /workspace/lillith* ]] && echo "  $p -> $r"
  done
  return 0
}

companion_toolchain_env() {
  local who="${1:-build}" root here tc bad
  root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
  here="$root/scripts/env-here.sh"
  tc="${COMPANION_TOOLCHAIN:-/workspace/companion/toolchain}"
  if [[ -f "$here" && -d "$tc/qa-sdk/platforms" ]] && compgen -G "$tc/jdk/jdk-17*/bin/java" >/dev/null; then
    # shellcheck source-path=SCRIPTDIR source=../env-here.sh
    source "$here"
    COMPANION_TOOLCHAIN_SOURCE="env-here.sh ($ANDROID_HOME)"
  elif [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
    # shellcheck disable=SC1091
    source /workspace/companion/env.sh
    COMPANION_TOOLCHAIN_SOURCE="/workspace/companion/env.sh (fallback: no usable $tc/qa-sdk)"
  else
    COMPANION_TOOLCHAIN_SOURCE="caller's environment (JAVA_HOME=${JAVA_HOME:-unset}, ANDROID_HOME=${ANDROID_HOME:-unset})"
  fi
  export COMPANION_TOOLCHAIN_SOURCE
  bad="$(companion_toolchain_lillith_paths)"
  if [[ -n "$bad" ]]; then
    echo "$who: toolchain from $COMPANION_TOOLCHAIN_SOURCE resolves into /workspace/lillith (read-only, never used):" >&2
    echo "$bad" >&2
    echo "$who: run scripts/setup-toolchain.sh to create the clean toolchain under $tc, then retry - stop." >&2
    return 1
  fi
  echo "$who: toolchain: $COMPANION_TOOLCHAIN_SOURCE"
  return 0
}
