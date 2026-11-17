#!/usr/bin/env bash
# Headless emulator smoke test on the shared box (docs/INSTALL.md): API 35 x86_64 image under the companion toolchain,
# install the debug APK, launch it, save a screenshot and logcat. Says plainly when it can't run - it never fakes it.
#
# Usage: scripts/run-emulator.sh [--apk PATH] [--out DIR] [--check-only] [--keep]
#   --check-only  only report whether hardware acceleration (KVM) is usable here; exit 0 yes, 4 no
#   --software    boot without KVM (QEMU TCG software emulation, -accel off): slow (~5 min boot, laggy UI) but works
#                 where KVM is broken. On the shared box KVM vCPU creation hits a host kernel BUG (kvm_spurious_fault in
#                 vmx_vcpu_create, dmesg); the script refuses KVM when dmesg shows that and asks for --software.
#   --keep        leave the emulator and its private adb server running after the smoke test (for a manual QA pass);
#                 prints the ANDROID_ADB_SERVER_PORT / serial to reuse and the commands that stop both
#   --apk         default: the newest app-play-debug.apk (scripts/build-here.sh output). Default builds are arm64-v8a
#                 only; the API 35 image runs them through arm64 translation, `scripts/build-here.sh --all-abis` adds x86_64
#   --out         screenshot + logcat dir (default /workspace/qa-artifacts/emulator-<time>)
#   --print-package-id  (only argument) print the package id read from app/build.gradle.kts and exit; no emulator
# Exit: 0 launched without a crash; 1 crashed / didn't launch / install failed; 2 setup error; 3 low disk; 4 no KVM.
# Uses its own adb server port (ANDROID_ADB_SERVER_PORT, default a per-process port) and console port 5584, and stops only the
# emulator and adb server it started.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2
# Package id: Ko's decision #4, read from the one `val launchApplicationId = "..."` line in app/build.gradle.kts
# (docs/store/KO-DECISION-HOOKS.md), so it is never hard-coded here.
PKG="$(sed -n 's/^val launchApplicationId = "\([^"]*\)".*/\1/p' app/build.gradle.kts | head -n 1)"
[[ -n "$PKG" ]] || { echo "run-emulator.sh: can't read the package id: no 'val launchApplicationId = \"...\"' line in app/build.gradle.kts" >&2; exit 2; }
[[ "${1:-}" == "--print-package-id" ]] && { echo "$PKG"; exit 0; }
# shellcheck source-path=SCRIPTDIR source=env-here.sh
source "$ROOT/scripts/env-here.sh"

APK=""; OUT=""; CHECK_ONLY=""; KEEP=""; SOFTWARE=""
while (( $# )); do
  case "$1" in
    --apk) APK="$2"; shift ;;
    --out) OUT="$2"; shift ;;
    --check-only) CHECK_ONLY=1 ;;
    --keep) KEEP=1 ;;
    --software) SOFTWARE=1 ;;
    -h|--help) sed -n '2,19p' "$0"; exit 0 ;;
    *) echo "run-emulator.sh: unknown argument $1" >&2; exit 2 ;;
  esac
  shift
done
API=35; IMAGE="system-images;android-$API;google_apis;x86_64"; AVD=companion-api$API
PORT=5584; SERIAL="emulator-$PORT"
export ANDROID_ADB_SERVER_PORT="${ANDROID_ADB_SERVER_PORT:-$((20000 + $$ % 10000))}"
EMU="$ANDROID_HOME/emulator/emulator"
[[ -x "$EMU" ]] || { echo "run-emulator.sh: no emulator in $ANDROID_HOME (run scripts/setup-toolchain.sh)" >&2; exit 2; }

# 1. KVM. x86_64 system images (API 30+) only boot with hardware acceleration; there is no usable software fallback.
kvm_why=""
if [[ -n "$SOFTWARE" ]]; then
  echo "run-emulator.sh: --software: QEMU TCG without KVM (slow; boot takes minutes)"
elif dmesg 2>/dev/null | grep -q 'kvm_spurious_fault'; then
  echo "run-emulator.sh: NOT USING KVM - this host's kernel log shows a KVM BUG (kvm_spurious_fault, nested VMX broken):" >&2
  echo "  starting a KVM guest here hangs the emulator and adds another kernel BUG. Use --software (slow), or a phone:" >&2
  echo "  scripts/install-on-phone.sh. Report the host issue to whoever runs the box." >&2
  exit 4
elif [[ ! -e /dev/kvm ]]; then kvm_why="/dev/kvm does not exist (no nested virtualization passed to this machine)"
elif [[ ! -r /dev/kvm || ! -w /dev/kvm ]]; then
  kvm_why="/dev/kvm exists but user $(id -un) can't open it: $(stat -c '%A %U:%G' /dev/kvm), groups: $(id -Gn)"
fi
accel_rc=0; accel="accel: off (--software)"
[[ -z "$SOFTWARE" ]] && { accel="$("$EMU" -accel-check 2>&1)"; accel_rc=$?; }
if [[ -n "$kvm_why" || $accel_rc -ne 0 ]]; then
  echo "run-emulator.sh: NO EMULATOR HERE - hardware acceleration (KVM) is not usable."
  [[ -n "$kvm_why" ]] && echo "  $kvm_why"
  echo "  emulator -accel-check (exit $accel_rc): $(head -1 <<<"$accel")"
  echo "  Needed instead, one of:"
  echo "   - a host admin grants this user /dev/kvm (e.g. add $(id -un) to the device's group $(stat -c %G /dev/kvm 2>/dev/null || echo kvm),"
  echo "     or run on a host with /dev/kvm passed through), then: scripts/setup-toolchain.sh --system-image && $0"
  echo "   - or a physical phone: scripts/install-on-phone.sh (docs/INSTALL.md)"
  exit 4
fi
echo "run-emulator.sh: acceleration: $(head -1 <<<"$accel")"
[[ -n "$CHECK_ONLY" ]] && exit 0

# 2. APK and its ABIs.
if [[ -z "$APK" ]]; then
  APK="${HERE_BUILD_DIR:-$ROOT/.here-build}/app/outputs/apk/play/debug/app-play-debug.apk"
fi
[[ -f "$APK" ]] || { echo "run-emulator.sh: no APK (build one: scripts/build-here.sh --all-abis)" >&2; exit 2; }
abis="$(unzip -l "$APK" 'lib/*' 2>/dev/null | awk '{print $4}' | awk -F/ '/^lib\//{print $2}' | sort -u | tr '\n' ' ')"
if [[ -n "$abis" && " $abis " != *" x86_64 "* ]]; then
  # docs/BUILD-ABIS.md: Android 11+ x86_64 images translate arm64, so an arm64-only APK still installs; for native x86_64
  # libraries (faster, closer to ChromeOS) build with scripts/build-here.sh --all-abis.
  echo "run-emulator.sh: note: $APK has native libs only for: $abis(no x86_64); relying on the image's arm64 translation" >&2
fi

# 3. System image (disk: keep >= 12 GiB free after the download) and AVD under the toolchain folder.
if [[ ! -d "$ANDROID_HOME/system-images/android-$API/google_apis/x86_64" ]]; then
  free="$(df --output=avail -B1M / | tail -1 | tr -d ' ')"
  (( free >= 12288 + 6500 )) || { echo "run-emulator.sh: $IMAGE needs ~6.5 GB; only $free MiB free (keeping 12 GiB) - stop" >&2; exit 3; }
  sdkmanager --sdk_root="$ANDROID_HOME" --install "$IMAGE" || { echo "run-emulator.sh: sdkmanager failed (accept SDK licenses first)" >&2; exit 2; }
fi
mkdir -p "$ANDROID_AVD_HOME"
write_avd() {
  # Fallback when avdmanager can't read the image: cmdline-tools 12.0 only understands SDK XML v3, the API 35 image
  # ships v4 ("Package path is not valid ... null"). Same files avdmanager writes for a Pixel 6-sized google_apis AVD.
  local d="$ANDROID_AVD_HOME/$AVD.avd"
  mkdir -p "$d" || return 1
  printf 'avd.ini.encoding=UTF-8\npath=%s\npath.rel=avd/%s.avd\ntarget=android-%s\n' "$d" "$AVD" "$API" \
    > "$ANDROID_AVD_HOME/$AVD.ini"
  cat > "$d/config.ini" <<CFG
AvdId=$AVD
avd.ini.displayname=$AVD
abi.type=x86_64
hw.cpu.arch=x86_64
image.sysdir.1=system-images/android-$API/google_apis/x86_64/
tag.id=google_apis
tag.display=Google APIs
PlayStore.enabled=false
hw.lcd.width=1080
hw.lcd.height=2400
hw.lcd.density=420
hw.ramSize=2048
hw.keyboard=yes
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader_indirect
disk.dataPartition.size=6G
fastboot.forceColdBoot=yes
CFG
}
if [[ ! -f "$ANDROID_AVD_HOME/$AVD.avd/config.ini" ]]; then
  if ! echo no | avdmanager create avd -n "$AVD" -k "$IMAGE" -d pixel_6 >/dev/null 2>"$ANDROID_AVD_HOME/avdmanager.err"; then
    echo "run-emulator.sh: avdmanager failed ($(grep -m1 Error "$ANDROID_AVD_HOME/avdmanager.err")) - writing the AVD config directly" >&2
    write_avd || { echo "run-emulator.sh: could not write the AVD under $ANDROID_AVD_HOME" >&2; exit 2; }
  fi
fi

# 4. Refuse busy ports: never connect to, or stop, another bot's emulator / adb server.
for p in "$PORT" "$((PORT + 1))" "$ANDROID_ADB_SERVER_PORT"; do
  if (exec 3<>"/dev/tcp/127.0.0.1/$p") 2>/dev/null; then
    echo "run-emulator.sh: port $p already in use - stop (will not touch another process)" >&2; exit 2
  fi
done
# Boot headless, install, launch, capture.
OUT="${OUT:-/workspace/qa-artifacts/emulator-$(date +%Y%m%d-%H%M%S)}"
mkdir -p "$OUT"
EMU_PID=""; ACCEL_ARGS=(); BOOT_POLLS=120; DEV_WAIT=300
[[ -n "$SOFTWARE" ]] && { ACCEL_ARGS=(-accel off); BOOT_POLLS=360; DEV_WAIT=900; }
cleanup() {
  [[ -n "$EMU_PID" ]] && kill -0 "$EMU_PID" 2>/dev/null && { adb -s "$SERIAL" emu kill >/dev/null 2>&1; sleep 5; kill "$EMU_PID" 2>/dev/null; }
  adb kill-server >/dev/null 2>&1   # our private server port only
}
trap cleanup EXIT
"$EMU" -avd "$AVD" -port "$PORT" -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect \
  -memory 2048 -cores 2 "${ACCEL_ARGS[@]}" > "$OUT/emulator.log" 2>&1 &
EMU_PID=$!
echo "run-emulator.sh: emulator PID $EMU_PID ($SERIAL), booting..."
timeout "$DEV_WAIT" adb -s "$SERIAL" wait-for-device || { echo "run-emulator.sh: emulator didn't come up (see $OUT/emulator.log)" >&2; exit 1; }
booted=""
for _ in $(seq 1 "$BOOT_POLLS"); do
  if [[ "$(adb -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then booted=1; break; fi
  kill -0 "$EMU_PID" 2>/dev/null || break
  sleep 5
done
[[ -n "$booted" ]] || { echo "run-emulator.sh: emulator did not finish booting (see $OUT/emulator.log)" >&2; exit 1; }
# boot_completed comes before the package service is ready on a slow (--software) boot: wait for it, then retry.
for _ in $(seq 1 60); do adb -s "$SERIAL" shell pm path android >/dev/null 2>&1 && break; sleep 5; done
installed=""
for try in 1 2 3; do
  if adb -s "$SERIAL" install -r "$APK"; then installed=1; break; fi
  echo "run-emulator.sh: install try $try failed - retrying in 20 s" >&2; sleep 20
done
[[ -n "$installed" ]] || { echo "run-emulator.sh: install failed" >&2; exit 1; }
adb -s "$SERIAL" logcat -c
adb -s "$SERIAL" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep "$([[ -n "$SOFTWARE" ]] && echo 60 || echo 15)"
adb -s "$SERIAL" exec-out screencap -p > "$OUT/screenshot.png"
adb -s "$SERIAL" logcat -d > "$OUT/logcat.txt"
pid="$(adb -s "$SERIAL" shell pidof "$PKG" 2>/dev/null | tr -d '\r')"
echo "screenshot: $OUT/screenshot.png"
echo "logcat:     $OUT/logcat.txt"
if grep -q "FATAL EXCEPTION" "$OUT/logcat.txt" || [[ -z "$pid" ]]; then
  echo "run-emulator.sh: FAIL - app not running after launch (pid '${pid}') or FATAL EXCEPTION in logcat"; exit 1
fi
echo "run-emulator.sh: OK - $PKG running (pid $pid), no FATAL EXCEPTION"
if [[ -n "$KEEP" ]]; then
  trap - EXIT
  echo "run-emulator.sh: --keep: emulator PID $EMU_PID left running. Reuse it with:"
  echo "  export ANDROID_ADB_SERVER_PORT=$ANDROID_ADB_SERVER_PORT; adb -s $SERIAL shell ..."
  echo "  stop: ANDROID_ADB_SERVER_PORT=$ANDROID_ADB_SERVER_PORT adb -s $SERIAL emu kill; ANDROID_ADB_SERVER_PORT=$ANDROID_ADB_SERVER_PORT adb kill-server"
fi
