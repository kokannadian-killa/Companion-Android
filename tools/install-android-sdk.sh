#!/usr/bin/env bash
# install-android-sdk.sh — lean, idempotent, disk-aware Android SDK setup for the
# shared box. No sudo. Everything goes under a user-owned dir.
#
# Default SDK root: $ANDROID_HOME, else /workspace/companion/toolchain/android-sdk
# (matches /workspace/companion/env.sh).
#
# Installs (skipping anything already present):
#   cmdline-tools;latest, platform-tools, platforms;android-$API, build-tools;$BUILD_TOOLS
# With --with-emulator additionally:
#   emulator, system-images;android-$API;google_apis;x86_64, and AVD "companion-api$API"
#   (2 GB RAM, small data partition — mimics a low-end phone).
#
# Usage: tools/install-android-sdk.sh [--with-emulator] [--with-jdk] [--dry-run] [--sdk DIR]
#   --with-jdk   download Temurin 17 into <toolchain>/jdk-17 if no JDK 17 is found
#   --dry-run    print what would be installed and the disk check; change nothing
# Env: API (35), BUILD_TOOLS (35.0.0), MIN_FREE_GB (10), CMDLINE_TOOLS_URL
#
# Estimated footprint (on disk, unpacked; downloads are temporary):
#   cmdline-tools ~150 MB, platform-tools ~25 MB, platform ~145 MB, build-tools ~150 MB
#   => base ~0.5 GB (+ ~0.3 GB JDK if --with-jdk)
#   emulator ~0.3–1 GB, google_apis x86_64 image ~2.5–4 GB, AVD data grows 1–3 GB
#   => with emulator ~4–6 GB more. Peak during download adds ~1.5 GB temp.
set -euo pipefail

API="${API:-35}"
BUILD_TOOLS="${BUILD_TOOLS:-35.0.0}"
MIN_FREE_GB="${MIN_FREE_GB:-10}"
CMDLINE_TOOLS_URL="${CMDLINE_TOOLS_URL:-https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip}"
JDK_URL="${JDK_URL:-https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse}"

with_emulator=0; with_jdk=0; dry_run=0
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/workspace/companion/toolchain/android-sdk}}"
while [ "$#" -gt 0 ]; do
  case "$1" in
    --with-emulator) with_emulator=1 ;;
    --with-jdk) with_jdk=1 ;;
    --dry-run) dry_run=1 ;;
    --sdk) sdk="$2"; shift ;;
    -h|--help) sed -n '2,25p' "$0"; exit 0 ;;
    *) echo "unknown arg: $1" >&2; exit 2 ;;
  esac
  shift
done
toolchain="$(dirname "$sdk")"

log() { printf '[install-android-sdk] %s\n' "$*"; }
run() { if [ "$dry_run" -eq 1 ]; then log "DRY-RUN: $*"; else "$@"; fi; }

if [ "$(id -u)" -eq 0 ]; then log "refusing to run as root; run as the box user"; exit 2; fi

# --- Disk check (on the filesystem that will hold the SDK) ---
probe="$sdk"; while [ ! -d "$probe" ]; do probe="$(dirname "$probe")"; done
free_gb="$(df --output=avail -B1G "$probe" | tail -1 | tr -d ' ')"
need_gb=1; [ "$with_emulator" -eq 1 ] && need_gb=6
log "SDK root: $sdk  | free: ${free_gb} GB | this run needs ~${need_gb} GB | floor: ${MIN_FREE_GB} GB"
if [ "$free_gb" -lt "$MIN_FREE_GB" ] || [ $((free_gb - need_gb)) -lt 4 ]; then
  log "REFUSING: not enough free disk (shared box). Free space or lower scope."; exit 3
fi

# --- JDK 17 ---
java_ok() { [ -x "$1/bin/java" ] && "$1/bin/java" -version 2>&1 | grep -qE 'version "17\.'; }
jdk=""
for cand in "${JAVA_HOME:-}" /workspace/lillith/android-toolchain/jdk/jdk-17.* "$toolchain/jdk-17"; do
  if [ -n "$cand" ] && java_ok "$cand"; then jdk="$cand"; break; fi
done
if [ -z "$jdk" ]; then
  if [ "$with_jdk" -eq 1 ]; then
    log "No JDK 17 found; installing Temurin 17 to $toolchain/jdk-17"
    run mkdir -p "$toolchain/jdk-17"
    run bash -c "curl -fsSL '$JDK_URL' | tar xz -C '$toolchain/jdk-17' --strip-components=1"
    jdk="$toolchain/jdk-17"
  else
    log "No JDK 17 found (sdkmanager needs one). Re-run with --with-jdk or set JAVA_HOME."; exit 4
  fi
fi
log "JDK 17: $jdk (used read-only)"
export JAVA_HOME="$jdk"

# --- cmdline-tools ---
sdkmanager="$sdk/cmdline-tools/latest/bin/sdkmanager"
if [ -x "$sdkmanager" ]; then
  log "cmdline-tools: present"
else
  log "cmdline-tools: installing"
  tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
  run mkdir -p "$sdk/cmdline-tools"
  run curl -fsSL -o "$tmp/clt.zip" "$CMDLINE_TOOLS_URL"
  run unzip -q "$tmp/clt.zip" -d "$tmp"
  run mv "$tmp/cmdline-tools" "$sdk/cmdline-tools/latest"
fi

# --- packages (sdkmanager is itself idempotent; we skip present ones to save time) ---
pkgs=("platform-tools" "platforms;android-$API" "build-tools;$BUILD_TOOLS")
if [ "$with_emulator" -eq 1 ]; then
  pkgs+=("emulator" "system-images;android-$API;google_apis;x86_64")
fi
todo=()
for p in "${pkgs[@]}"; do
  dir="$sdk/${p//;//}"
  if [ -f "$dir/package.xml" ] || [ -f "$dir/source.properties" ]; then log "$p: present"; else todo+=("$p"); fi
done
if [ "${#todo[@]}" -gt 0 ]; then
  log "installing: ${todo[*]}"
  if [ "$dry_run" -eq 0 ]; then
    yes | "$sdkmanager" --sdk_root="$sdk" --licenses >/dev/null || true
    "$sdkmanager" --sdk_root="$sdk" --install "${todo[@]}"
  else
    log "DRY-RUN: sdkmanager --sdk_root=$sdk --install ${todo[*]}"
  fi
fi

# --- AVD (emulator only) ---
if [ "$with_emulator" -eq 1 ]; then
  export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$toolchain/avd}"
  avd="companion-api$API"
  if [ -f "$ANDROID_AVD_HOME/$avd.ini" ]; then
    log "AVD $avd: present"
  else
    run mkdir -p "$ANDROID_AVD_HOME"
    if [ "$dry_run" -eq 0 ]; then
      echo no | "$sdk/cmdline-tools/latest/bin/avdmanager" create avd -n "$avd" \
        -k "system-images;android-$API;google_apis;x86_64" -d pixel_4a
      cfg="$ANDROID_AVD_HOME/$avd.avd/config.ini"
      # Low-end profile: 2 GB RAM, 4 GB data partition, no snapshots bloat.
      sed -i -e 's/^hw.ramSize=.*/hw.ramSize=2048/' -e 's/^disk.dataPartition.size=.*/disk.dataPartition.size=4G/' "$cfg"
      grep -q '^hw.ramSize=' "$cfg" || echo 'hw.ramSize=2048' >> "$cfg"
    else
      log "DRY-RUN: avdmanager create avd -n $avd (2 GB RAM, 4 GB data) in $ANDROID_AVD_HOME"
    fi
  fi
  if ! { [ -r /dev/kvm ] && [ -w /dev/kvm ]; }; then
    log "WARNING: /dev/kvm not read/writable by $(id -un) — x86_64 emulator will not get acceleration (needs kvm group; ask before changing)"
  fi
  log "start headless: \$ANDROID_HOME/emulator/emulator -avd $avd -no-window -no-audio -no-snapshot -gpu swiftshader_indirect -memory 2048 &"
fi

log "done. free now: $(df --output=avail -B1G "$probe" | tail -1 | tr -d ' ') GB. Source /workspace/companion/env.sh to use it."
