#!/usr/bin/env bash
# Creates (idempotently) the self-contained toolchain that scripts/env-here.sh points at (docs/INSTALL.md):
#   $COMPANION_TOOLCHAIN/jdk/jdk-17.*     copy of a JDK 17 ($COMPANION_JDK_SRC; the Lillith one is only READ)
#   $COMPANION_TOOLCHAIN/qa-sdk/          SDK root: relative symlinks to ../android-sdk/{platforms,build-tools,
#                                         cmdline-tools,platform-tools,cmake} (companion-owned), a licenses/ copy, and
#                                         sdkmanager installs of a clean "ndk;27.3.13750724" and "emulator"
#   --system-image                        also "system-images;android-35;google_apis;x86_64" (~6 GB unpacked), only if
#                                         free disk stays >= 12 GiB afterwards and KVM is usable (else it can't boot)
# Never writes to /workspace/lillith or to $COMPANION_TOOLCHAIN/android-sdk/ndk (shared NDK without build/, K29).
# Downloads need network (dl.google.com). Checks `df` before each step.
set -euo pipefail
TC="${COMPANION_TOOLCHAIN:-/workspace/companion/toolchain}"
JDK_SRC="${COMPANION_JDK_SRC:-/workspace/lillith/android-toolchain/jdk/jdk-17.0.21+9}"
NDK_VERSION="${COMPANION_NDK_VERSION:-27.3.13750724}"
IMAGE="system-images;android-35;google_apis;x86_64"
WANT_IMAGE=""; [[ "${1:-}" == --system-image ]] && WANT_IMAGE=1
free_mib() { df --output=avail -B1M / | tail -1 | tr -d ' '; }
need_mib() { local f; f="$(free_mib)"; (( f >= $1 )) || { echo "setup-toolchain.sh: $2 needs ~$1 MiB free on /, have $f MiB - skipped" >&2; return 1; }; }

[[ -d "$TC/android-sdk/platforms" ]] || { echo "setup-toolchain.sh: no $TC/android-sdk (platforms, build-tools, cmdline-tools)" >&2; exit 2; }
echo "setup-toolchain.sh: free disk before: $(free_mib) MiB"

# JDK 17 (copy; the source is only read).
if ! compgen -G "$TC/jdk/jdk-17*/bin/java" >/dev/null; then
  [[ -x "$JDK_SRC/bin/java" ]] || { echo "setup-toolchain.sh: no JDK 17 at $JDK_SRC; set COMPANION_JDK_SRC to an unpacked JDK 17" >&2; exit 2; }
  need_mib $((8192 + 400)) "JDK copy" || exit 3
  mkdir -p "$TC/jdk" && cp -a "$JDK_SRC" "$TC/jdk/" || exit 2
fi

# SDK root.
Q="$TC/qa-sdk"
mkdir -p "$Q"
for p in platforms build-tools cmdline-tools platform-tools cmake; do
  [[ -e "$Q/$p" ]] || ln -s "../android-sdk/$p" "$Q/$p"
done
[[ -d "$Q/licenses" ]] || cp -a "$TC/android-sdk/licenses" "$Q/licenses"
JAVA_HOME="$(compgen -G "$TC/jdk/jdk-17*" | head -1)"; export JAVA_HOME
SDKM="$TC/android-sdk/cmdline-tools/latest/bin/sdkmanager"
install_pkg() { "$SDKM" --sdk_root="$Q" --install "$1"; }
if [[ ! -f "$Q/ndk/$NDK_VERSION/build/cmake/android.toolchain.cmake" ]]; then
  need_mib $((8192 + 3500)) "ndk;$NDK_VERSION" || exit 3
  install_pkg "ndk;$NDK_VERSION"
fi
if [[ ! -x "$Q/emulator/emulator" ]]; then
  need_mib $((8192 + 1000)) "emulator" || exit 3
  install_pkg "emulator"
fi
if [[ -n "$WANT_IMAGE" && ! -d "$Q/system-images/android-35/google_apis/x86_64" ]]; then
  if ! "$Q/emulator/emulator" -accel-check >/dev/null 2>&1; then
    echo "setup-toolchain.sh: KVM not usable here (emulator -accel-check fails) - system image skipped (it could not boot)" >&2
  else
    need_mib $((12288 + 6500)) "$IMAGE" || exit 3
    install_pkg "$IMAGE"
  fi
fi

# Nothing may resolve into /workspace/lillith.
bad=0
for p in "$JAVA_HOME" "$Q" "$Q"/* "$Q"/ndk/* "$Q"/build-tools/* "$Q"/platforms/*; do
  [[ -e "$p" ]] || continue
  r="$(readlink -f "$p")"; [[ "$r" == /workspace/lillith* ]] && { echo "RESOLVES INTO LILLITH: $p -> $r" >&2; bad=1; }
done
echo "setup-toolchain.sh: free disk after: $(free_mib) MiB"
(( bad == 0 )) && echo "setup-toolchain.sh: OK - source scripts/env-here.sh"
exit "$bad"
