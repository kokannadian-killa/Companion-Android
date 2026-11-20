#!/usr/bin/env bash
# release-apk.sh: build a debug test APK through scripts/verify.sh, run release-safety
# checks, copy it to dist/ with a versioned name, write release notes, and PRINT the
# `gh release create --prerelease` command. It NEVER uploads or publishes anything:
# only Companion Lead publishes pre-releases.
#
# Usage:
#   tools/release-apk.sh [--native] [--out FILE]      # full run: verify -> dist/ -> checks -> print gh cmd
#   tools/release-apk.sh [--native] --dry-run         # print the plan and run the checks it can, build nothing
#   tools/release-apk.sh [--native] --check-only APK  # only run the safety checks on an existing APK
#   tools/release-apk.sh --self-test                  # check the native-lib checks on fake APKs (no build)
#
#   --native     the on-device model build: scripts/verify-native.sh -Pcompanion.chat.abis=arm64-v8a, APK read from
#                <repo>/.verify-native-build (or VERIFY_NATIVE_BUILD_ROOT), named companion-<base>-<sha>-native-debug.apk,
#                notes release-notes-v<base>-<sha>-native.md. The chat model is NOT in the APK: it downloads on first
#                use. Without --native: the placeholder (Echo) build through scripts/verify.sh, as before.
#   --dry-run    no Gradle, no lock, nothing written: prints the mode, command, build dir and file names, checks the
#                disk, memory, tools and NDK, and runs the safety checks on the APK already in the build dir, if there is one
#   --out FILE   passed through to scripts/verify.sh (verify summary also lands in dist/)
#   Both modes always pass --no-build-cache to verify (tests really run; no FROM-CACHE replays).
#   --dist DIR   where the APK, .sha256, notes and summary go (default <repo>/dist; or RELEASE_APK_DIST)
#   RELEASE_APK_MAX_BYTES / RELEASE_APK_WARN_BYTES override the size limits (for tests).
#
# Checks (any failure = exit 1, nothing printed to publish):
#   - entries named *.gguf, *.jks, *.keystore, *.p12, keystore.properties,
#     local.properties, .env / .env.*
#   - secret-looking strings in any entry: ghp_, gho_, github_pat_, AKIA..., BEGIN ... PRIVATE KEY
#   - size >= 1 GiB fails; > 900 MB warns (box uploads die around 1.1 GB)
#   - native libs: lib/ may hold arm64-v8a only (docs/BUILD-ABIS.md); never lib/x86_64/
#   - --native only: lib/arm64-v8a/libcompanion_llama.so (the llama.cpp bridge) must be in the APK
#   - debug test APK: must be debuggable and signed only with the Android Debug cert (never a real keystore);
#     needs aapt2/apksigner from $ANDROID_HOME/build-tools (skipped with a WARN if they are missing)
# Release notes = header + docs/qa/RELEASE-NOTES-NEXT.md (relative links pinned to the commit) + verify summary.
set -uo pipefail

REPO="kokannadian-killa/Companion-Android"
MAX_BYTES="${RELEASE_APK_MAX_BYTES:-$((1024 * 1024 * 1024))}"   # 1 GiB hard fail
WARN_BYTES="${RELEASE_APK_WARN_BYTES:-$((900 * 1000 * 1000))}"   # 900 MB warning

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

OUT=""; CHECK_ONLY=""; DIST="${RELEASE_APK_DIST:-$ROOT/dist}"; NATIVE=0; DRY_RUN=0; SELF_TEST=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out)        OUT="${2:?--out needs a file}"; shift 2 ;;
    --dist)       DIST="${2:?--dist needs a directory}"; shift 2 ;;
    --check-only) CHECK_ONLY="${2:?--check-only needs an APK}"; shift 2 ;;
    --native)     NATIVE=1; shift ;;
    --dry-run)    DRY_RUN=1; shift ;;
    --self-test)  SELF_TEST=1; shift ;;
    -h|--help)    sed -n '2,33p' "$0"; exit 0 ;;
    *) echo "release-apk: unknown arg $1" >&2; exit 2 ;;
  esac
done

# Newest build-tools (aapt2, apksigner) for the APK checks: the caller's ANDROID_HOME, else the shared box SDK
# (env-here.sh's qa-sdk/build-tools is a symlink to the same companion-owned build-tools).
BT="$(ls -d "${ANDROID_HOME:-/workspace/companion/toolchain/android-sdk}"/build-tools/*/ 2>/dev/null | sort -V | tail -1)"
BT="${BT%/}"

# Mode: what to build, where the APK lands, and what it's called.
NATIVE_SO="lib/arm64-v8a/libcompanion_llama.so"
if [[ $NATIVE -eq 1 ]]; then
  MODE="native (on-device model; llama.cpp bridge, arm64-v8a)"
  VERIFY_CMD=("$ROOT/scripts/verify-native.sh")
  GRADLE_PROPS=(-Pcompanion.chat.abis=arm64-v8a)
  # verify-native.sh sets VERIFY_BUILD_ROOT from VERIFY_NATIVE_BUILD_ROOT (default <repo>/.verify-native-build).
  BUILD_ROOT="${VERIFY_NATIVE_BUILD_ROOT:-$ROOT/.verify-native-build}"
  SUFFIX="-native"
else
  MODE="placeholder (Echo; no native bridge)"
  VERIFY_CMD=("$ROOT/scripts/verify.sh")
  GRADLE_PROPS=()
  BUILD_ROOT="${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}"
  SUFFIX=""
fi
# Always --no-build-cache (both modes): a release APK's tests must really run, never be replayed FROM-CACHE (a stale
# cached ReleaseCopyCheckTest pass once hid a copy fix, see #129). verify.sh passes args after its own flags to Gradle.
GRADLE_ARGS=(--no-build-cache "${GRADLE_PROPS[@]}")

# check_libs APK NATIVE: the native-library rules (prints findings; returns 0 if they hold, 1 otherwise).
#   always: lib/ holds arm64-v8a only, and never lib/x86_64/
#   NATIVE=1: lib/arm64-v8a/libcompanion_llama.so must be present
check_libs() {
  local apk="$1" native="$2" fail=0 bad
  bad="$(unzip -Z1 "$apk" | sed -nE 's#^lib/([^/]+)/.*#\1#p' | sort -u | grep -vx 'arm64-v8a' || true)"
  if [[ -n "$bad" ]]; then echo "FAIL: native libs for other ABIs: $(echo $bad)"; fail=1
  else echo "OK: native libs are arm64-v8a only"; fi
  # No grep -q in these two pipes: under pipefail, grep -q exits on the first match, unzip then dies of SIGPIPE (141)
  # and the pipe reads as "no match" (a present .so reported missing, or x86_64 libs let through). grep >/dev/null
  # reads the whole listing, so the result is grep's alone.
  if unzip -Z1 "$apk" | grep '^lib/x86_64/' >/dev/null; then echo "FAIL: x86_64 libs in the APK (lib/x86_64/)"; fail=1; fi
  if [[ "$native" -eq 1 ]]; then
    if unzip -Z1 "$apk" | grep -x "$NATIVE_SO" >/dev/null; then echo "OK: $NATIVE_SO present (native build)"
    else echo "FAIL: $NATIVE_SO missing: not an on-device model build"; fail=1; fi
  fi
  return $fail
}

# check_apk APK: prints findings, returns 0 if safe to publish, 1 otherwise.
check_apk() {
  local apk="$1" fail=0 bad entry hits h bytes mb
  [[ -f "$apk" ]] || { echo "FAIL: APK not found: $apk"; return 1; }
  unzip -tqq "$apk" >/dev/null 2>&1 || { echo "FAIL: $apk is not a valid zip/APK"; return 1; }

  # 1) Forbidden files by name (unzip -l listing, last column is the path).
  bad="$(unzip -l "$apk" | awk 'NR>3 && $4!="" {print $4}' |
         grep -iE '(\.gguf|\.jks|\.keystore|\.p12)$|(^|/)(keystore\.properties|local\.properties)$|(^|/)\.env(\..*)?$' || true)"
  if [[ -n "$bad" ]]; then
    echo "FAIL: forbidden files inside APK:"; printf '  %s\n' $bad
    fail=1
  fi

  # 2) Token / key patterns inside any entry (reported redacted).
  local secret_re='(ghp_[A-Za-z0-9]{20,}|gho_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[0-9A-Z]{16}|BEGIN ([A-Z]+ )?PRIVATE KEY)'
  while IFS= read -r entry; do
    [[ -z "$entry" || "$entry" == */ ]] && continue
    hits="$(unzip -p "$apk" "$entry" 2>/dev/null | grep -aoE "$secret_re" | cut -c1-6 | sort -u)"
    if [[ -n "$hits" ]]; then
      while IFS= read -r h; do echo "FAIL: secret-like string '${h}...' in $entry"; done <<< "$hits"
      fail=1
    fi
  done < <(unzip -Z1 "$apk")

  # 3) Size budget.
  bytes="$(stat -c %s "$apk")"; mb=$(( bytes / 1000000 ))
  if (( bytes >= MAX_BYTES )); then
    echo "FAIL: APK is ${mb} MB (>= 1 GiB). Ship the model as a separate download."
    fail=1
  elif (( bytes > WARN_BYTES )); then
    echo "WARN: APK is ${mb} MB (> 900 MB); box uploads die around 1.1 GB."
  else
    echo "OK: size $bytes bytes ($(du -h "$apk" | cut -f1))"
  fi

  # 4) ABIs: arm64-v8a only, no x86_64; --native also needs the llama.cpp bridge.
  check_libs "$apk" "$NATIVE" || fail=1

  # 5) Debug test APK: debuggable, signed only with the Android Debug cert.
  if [[ -x "$BT/aapt2" ]]; then
    if grep -qx 'application-debuggable' <<< "$("$BT/aapt2" dump badging "$apk" 2>/dev/null)"; then echo "OK: debuggable (debug test APK)"
    else echo "FAIL: not debuggable: this is not the debug test APK"; fail=1; fi
  else echo "WARN: aapt2 not found; debuggable flag not checked"; fi
  if [[ -x "$BT/apksigner" ]] && command -v java >/dev/null 2>&1; then
    local certs dns
    if certs="$("$BT/apksigner" verify --print-certs "$apk" 2>&1)"; then
      dns="$(sed -nE 's/^Signer #[0-9]+ certificate DN: //p' <<< "$certs")"
      if [[ -n "$dns" && "$(grep -cvx 'C=US, O=Android, CN=Android Debug' <<< "$dns")" -eq 0 ]]; then
        echo "OK: signed with the Android Debug cert only"
      else echo "FAIL: signer is not (only) the Android Debug cert: $(echo $dns)"; fail=1; fi
    else echo "FAIL: apksigner verify failed (unsigned or broken signature)"; fail=1; fi
  else echo "WARN: apksigner or java not found; signature not checked"; fi

  [[ $fail -eq 0 ]] && echo "OK: no forbidden files or secret-like strings"
  return $fail
}

if [[ $SELF_TEST -eq 1 ]]; then
  # Fake APKs (plain zips, made with python3) for the lib rules only; signing and aapt2 are not involved.
  T="$(mktemp -d /tmp/release-apk-selftest.XXXXXX)" || exit 2
  mk() { python3 - "$T/$1.apk" "${@:2}" <<'PY'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1], "w") as z:
    z.writestr("AndroidManifest.xml", "x")
    for e in sys.argv[2:]:
        z.writestr(e, "x")
PY
  }
  mk none
  mk arm64 lib/arm64-v8a/libsherpa-onnx-jni.so
  mk withso lib/arm64-v8a/libsherpa-onnx-jni.so "$NATIVE_SO"
  mk x86 lib/arm64-v8a/libsherpa-onnx-jni.so "$NATIVE_SO" lib/x86_64/libcompanion_llama.so
  mk v7 lib/armeabi-v7a/libfoo.so
  F=0; N=0
  case_() {  # name apk native expected-rc regex
    local out rc; N=$((N + 1))
    out="$(check_libs "$T/$2.apk" "$3" 2>&1)"; rc=$?
    if [[ $rc -eq $4 ]] && grep -qE "$5" <<< "$out"; then echo "ok   $1"
    else echo "FAIL $1 (rc $rc, expected $4)"; printf '     %s\n' "$out"; F=$((F + 1)); fi
  }
  case_ "placeholder: no libs passes"                  none   0 0 "arm64-v8a only"
  case_ "placeholder: arm64 libs pass"                 arm64  0 0 "arm64-v8a only"
  case_ "placeholder: .so not required w/o --native"  arm64  0 0 "^OK: native libs are arm64-v8a only$"
  case_ "placeholder: x86_64 lib fails"                x86    0 1 "x86_64 libs in the APK"
  case_ "placeholder: armeabi-v7a lib fails"           v7     0 1 "other ABIs: armeabi-v7a"
  case_ "native: arm64 .so present passes"             withso 1 0 "libcompanion_llama.so present"
  case_ "native: missing .so fails"                    arm64  1 1 "libcompanion_llama.so missing"
  case_ "native: no libs at all fails"                 none   1 1 "libcompanion_llama.so missing"
  case_ "native: .so plus an x86_64 copy fails"        x86    1 1 "other ABIs: x86_64"
  rm -rf -- "$T"   # our own mktemp dir only
  if [[ $F -eq 0 ]]; then echo "RESULT: ✅ self-test: $N of $N lib-check cases behave as expected"; exit 0; fi
  echo "RESULT: ❌ self-test: $F of $N lib-check cases failed"; exit 1
fi

if [[ -n "$CHECK_ONLY" ]]; then
  echo "release-apk: checking $CHECK_ONLY${SUFFIX:+ ($MODE)}"
  if check_apk "$CHECK_ONLY"; then echo "release-apk: check PASSED"; exit 0; fi
  echo "release-apk: check FAILED: do not publish this APK." >&2; exit 1
fi

# Toolchain (K29): the clean one from scripts/env-here.sh when present, else env.sh / the caller's; never Lillith.
# shellcheck source-path=SCRIPTDIR source=../scripts/lib/toolchain-env.sh
source "$ROOT/scripts/lib/toolchain-env.sh"
companion_toolchain_env "release-apk" || exit 2
disk_ok() {
  if declare -F companion_disk_ok >/dev/null; then companion_disk_ok
  else  # same rule as env.sh's companion_disk_ok, for runs that set JAVA_HOME without sourcing env.sh
    FREE_M="$(df --output=avail -B1M / | tail -1 | tr -d ' ')"  # MiB, not -B1G: -B1G rounds up (7.2G read as 8)
    [[ "$FREE_M" -ge 8192 ]] || { echo "LOW DISK ${FREE_M}M (<8192M) - stop" >&2; return 1; }
  fi
}

# mem_ok: verify.sh's memory guard (MemAvailable >= COMPANION_MIN_MEM_MIB, default 4096 MiB); prints one line.
# verify.sh checks it again before and after its lock; this only stops a release run early.
mem_ok() { bash "$ROOT/scripts/verify.sh" --mem-check; }

VERIFY_NAME="${VERIFY_CMD[0]#"$ROOT"/}"
find_src_apk() {  # the play flavor's debug APK; apk/debug/ is the pre-flavor layout
  find "$BUILD_ROOT/app/outputs/apk/play/debug" "$BUILD_ROOT/app/outputs/apk/debug" -maxdepth 1 -name '*.apk' -type f 2>/dev/null | head -1
}

if [[ $DRY_RUN -eq 1 ]]; then
  # Nothing is built, locked, copied or written here.
  SUMMARY_FILE="${OUT:-$DIST/verify-summary.md}"
  SHORT="$(git rev-parse --short=7 HEAD)"
  BASE="$(sed -nE 's/^val baseVersionName = "([^"]+)".*/\1/p' app/build.gradle.kts | head -1)"
  echo "release-apk: DRY RUN, mode: $MODE"
  echo "  build:  $VERIFY_NAME --out $SUMMARY_FILE ${GRADLE_ARGS[*]}"
  echo "  APK in: ${BUILD_ROOT}/app/outputs/apk/play/debug/"
  echo "  dist:   $DIST"
  echo "  name:   companion-${BASE:-?}-${SHORT}${SUFFIX}-debug.apk (+ .sha256; SHA from the APK's versionName)"
  echo "  notes:  release-notes-v${BASE:-?}-${SHORT}${SUFFIX}.md"
  if [[ $NATIVE -eq 1 ]]; then
    echo "  notes line: on-device model build; the chat model downloads on first use (not in the APK)"
    NDK_V="$(sed -nE 's/^NDK_VERSION="([^"]+)".*/\1/p' "$ROOT/scripts/verify-native.sh")"
    if [[ -d "${ANDROID_HOME:-/nonexistent}/ndk/$NDK_V" ]]; then echo "  OK: NDK $NDK_V found"; else echo "  WARN: NDK $NDK_V not in \$ANDROID_HOME: verify-native.sh would stop"; fi
  fi
  [[ -x "${VERIFY_CMD[0]}" ]] && echo "  OK: $VERIFY_NAME is executable" || echo "  WARN: $VERIFY_NAME is not executable"
  if disk_ok >/dev/null 2>&1; then echo "  OK: disk $(df --output=avail -B1M / | tail -1 | tr -d ' ') MiB free (>= 8192)"
  else echo "  WARN: disk $(df --output=avail -B1M / | tail -1 | tr -d ' ') MiB free (< 8192): a real run would stop"; fi
  if MEM_LINE="$(mem_ok 2>&1)"; then echo "  OK: memory: ${MEM_LINE#*only): }"
  else MEM_LINE="${MEM_LINE#*only): }"; echo "  WARN: memory: ${MEM_LINE% - stop*}: a real run would stop"; fi
  [[ -x "$BT/aapt2" ]] && echo "  OK: aapt2 at $BT" || echo "  WARN: aapt2 not found"
  [[ -x "$BT/apksigner" ]] && command -v java >/dev/null 2>&1 && echo "  OK: apksigner and java found" || echo "  WARN: apksigner or java not found"
  SRC_APK="$(find_src_apk)"
  if [[ -n "$SRC_APK" ]]; then
    echo "release-apk: checks on the APK already in the build dir (not copied): ${SRC_APK#"$ROOT"/}"
    if check_apk "$SRC_APK"; then echo "release-apk: DRY RUN check PASSED"; exit 0; fi
    echo "release-apk: DRY RUN check FAILED (this APK would not be published)"; exit 1
  fi
  echo "release-apk: no APK in the build dir yet; nothing to check. DRY RUN done."; exit 0
fi

disk_ok || exit 2
mem_ok >&2 || exit 2

# 1) Verify (assembleDebug + unit tests, own build dir, 2 workers). --native: verify-native.sh, phones-only ABI.
mkdir -p "$DIST" && DIST="$(cd "$DIST" && pwd)" || exit 2
SUMMARY_FILE="${OUT:-$DIST/verify-summary.md}"
[[ $NATIVE -eq 1 ]] && echo "release-apk: mode $MODE"
echo "release-apk: running $VERIFY_NAME --out $SUMMARY_FILE ${GRADLE_ARGS[*]}"
# Gradle args go after our flags: verify.sh reads --out first, then passes the rest to Gradle.
if ! "${VERIFY_CMD[@]}" --out "$SUMMARY_FILE" "${GRADLE_ARGS[@]}"; then
  echo "release-apk: $VERIFY_NAME FAILED; not packaging." >&2; exit 1
fi
[[ "$SUMMARY_FILE" == "$DIST/verify-summary.md" ]] || cp "$SUMMARY_FILE" "$DIST/verify-summary.md"

# The play flavor's debug APK (app/build.gradle.kts productFlavors); apk/debug/ is the pre-flavor layout.
SRC_APK="$(find_src_apk)"
[[ -n "$SRC_APK" ]] || { echo "release-apk: no APK in $BUILD_ROOT/app/outputs/apk/play/debug/" >&2; exit 1; }

# 2) Version: aapt2 badging first, app/build.gradle.kts as fallback.
VERSION=""; VSRC="app/build.gradle.kts"
AAPT2="$BT/aapt2"
if [[ -x "$AAPT2" ]]; then
  VERSION="$("$AAPT2" dump badging "$SRC_APK" 2>/dev/null | sed -nE "s/^package: .* versionName='([^']*)'.*/\1/p" | head -1)"
  [[ -n "$VERSION" ]] && VSRC="aapt2 dump badging"
fi
[[ -n "$VERSION" ]] || VERSION="$(sed -nE 's/^val baseVersionName = "([^"]+)".*/\1/p' app/build.gradle.kts | head -1)"
[[ -n "$VERSION" ]] || { echo "release-apk: could not read versionName" >&2; exit 1; }
# versionName is "<base>+<sha>[-dirty]" (see app/build.gradle.kts). Use the base for the file name and the
# SHA baked into the APK, so the name never doubles the SHA and always matches what the app shows.
BASE_VERSION="${VERSION%%+*}"
if [[ "$VERSION" == *+* ]]; then SHA="${VERSION#*+}"; else SHA="$(git rev-parse --short=7 HEAD)"; fi
NAME="companion-${BASE_VERSION}-${SHA}${SUFFIX}-debug.apk"
APK="$DIST/$NAME"
cp -f "$SRC_APK" "$APK"     # copy, never move: verify.sh output stays intact
echo "release-apk: $NAME (versionName $VERSION from $VSRC)"

# 3) Safety checks.
if ! check_apk "$APK"; then
  echo "release-apk: FAILED: do not publish $NAME." >&2; exit 1
fi

# 4) sha256 + release notes.
SHA256="$(sha256sum "$APK" | cut -d' ' -f1)"
echo "$SHA256  $NAME" > "$APK.sha256"
TAG="v${BASE_VERSION}-${SHA}${SUFFIX}"
NOTES="$DIST/release-notes-$TAG.md"
NEXT="$ROOT/docs/qa/RELEASE-NOTES-NEXT.md"
[[ -f "$NEXT" ]] || { echo "release-apk: $NEXT missing; can't write release notes" >&2; exit 1; }
COMMIT="$(git rev-parse HEAD)"; BLOB="https://github.com/$REPO/blob/$COMMIT/docs"
{
  echo "# Companion test APK $TAG (debug, pre-release)"
  echo
  echo "- APK: \`$NAME\` ($(stat -c %s "$APK") bytes)"
  echo "- sha256: \`$SHA256\`"
  echo "- Commit: \`$COMMIT\`"
  echo "- Manual checklist: docs/TEST_APK.md"
  if [[ $NATIVE -eq 1 ]]; then
    echo "- Build: **on-device model build** (llama.cpp bridge \`$NATIVE_SO\`, arm64-v8a only). The chat model isn't in"
    echo "  the APK: it downloads on first use (about 1.1 GB, after you tap Download; Wi-Fi recommended). TEST_APK steps 10b–10g."
  fi
  echo
  # The draft's own H1 is replaced by ours; links relative to docs/qa/ are pinned to this commit on GitHub.
  sed -E -e '1{/^# /d}' -e "s#\]\(\.\./#](${BLOB}/#g" -e "s#\]\(([A-Za-z0-9_.-]+\.md)#](${BLOB}/qa/\1#g" "$NEXT"
  echo
  echo "## Build check"
  echo
  cat "$DIST/verify-summary.md"
} > "$NOTES"
echo "sha256: $SHA256  $NAME"
echo "notes:  ${NOTES#"$ROOT"/} (from docs/qa/RELEASE-NOTES-NEXT.md)"
echo
echo "To publish (NOT run by this script; Companion Lead only):"
echo "  gh release create $TAG ${APK#"$ROOT"/} --repo $REPO --prerelease --title 'Companion $TAG (debug test APK${SUFFIX:+, on-device model})' --notes-file ${NOTES#"$ROOT"/}"
