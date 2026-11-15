# shellcheck shell=bash
# Self-contained Companion toolchain env (docs/INSTALL.md). Usage: source scripts/env-here.sh
# Everything resolves under $COMPANION_TOOLCHAIN (default /workspace/companion/toolchain), never /workspace/lillith:
#   jdk/jdk-17*          JDK 17 (a copy; scripts/setup-toolchain.sh makes it)
#   qa-sdk/              the SDK root: its own clean ndk/27.3.13750724 and emulator/ (+ system-images/ when there is
#                        room and KVM), and relative symlinks to ../android-sdk/{platforms,build-tools,cmdline-tools,
#                        platform-tools,cmake}, which are companion-owned. android-sdk/ndk/ (no build/ dir, K29) is
#                        never used or touched.
# Off the shared box (no toolchain dir) this leaves JAVA_HOME / ANDROID_HOME as they are, so CI and laptops still work.
# Toolchain binaries are never committed (.gitignore: /toolchain/).
COMPANION_TOOLCHAIN="${COMPANION_TOOLCHAIN:-/workspace/companion/toolchain}"
export COMPANION_TOOLCHAIN
if [[ -d "$COMPANION_TOOLCHAIN/qa-sdk" ]]; then
  for _j in "$COMPANION_TOOLCHAIN"/jdk/jdk-17*; do [[ -x "$_j/bin/java" ]] && export JAVA_HOME="$_j"; done
  unset _j
  export ANDROID_HOME="$COMPANION_TOOLCHAIN/qa-sdk"
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
  export ANDROID_AVD_HOME="$COMPANION_TOOLCHAIN/avd"     # emulator AVDs stay in the toolchain folder, not ~/.android
  # AGP reads ndkVersion (chat/build.gradle.kts) from $ANDROID_HOME/ndk/<version>: the clean copy in qa-sdk.
  unset ANDROID_NDK_HOME ANDROID_NDK_ROOT
  [[ -d /workspace/companion/.gradle ]] && export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/workspace/companion/.gradle}"
  [[ -n "${JAVA_HOME:-}" ]] && PATH="$JAVA_HOME/bin:$PATH"
  PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
fi
case ":$PATH:" in *":$HOME/.local/bin:"*) ;; *) PATH="$HOME/.local/bin:$PATH" ;; esac   # git-lfs lives there
export PATH
# Shared box: cap parallelism. Scripts also pass --max-workers=2.
export GRADLE_OPTS="${GRADLE_OPTS:--Dorg.gradle.workers.max=2}"
companion_disk_ok() { local f; f=$(df --output=avail -B1M / | tail -1 | tr -d " "); [ "$f" -ge 8192 ] || { echo "LOW DISK ${f}M (<8192M) - stop"; return 1; }; }
# Prints every SDK/JDK path that resolves into /workspace/lillith (nothing = clean); exit 1 if any does.
companion_toolchain_check() {
  local bad=0 p r
  for p in "$JAVA_HOME" "$ANDROID_HOME" "$ANDROID_HOME"/* "$ANDROID_HOME"/ndk/* "$ANDROID_HOME"/build-tools/* "$ANDROID_HOME"/platforms/*; do
    [[ -e "$p" ]] || continue
    r="$(readlink -f "$p")"
    [[ "$r" == /workspace/lillith* ]] && { echo "RESOLVES INTO LILLITH: $p -> $r"; bad=1; }
  done
  return "$bad"
}
