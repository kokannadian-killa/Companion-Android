#!/usr/bin/env bash
# release-apk.sh: build a debug test APK through scripts/verify.sh, run release-safety
# checks, copy it to dist/ with a versioned name, write release notes, and PRINT the
# `gh release create --prerelease` command. It NEVER uploads or publishes anything:
# only Companion Lead publishes pre-releases.
#
# Usage:
#   tools/release-apk.sh [--out FILE]        # full run: verify.sh -> dist/ -> checks -> print gh cmd
#   tools/release-apk.sh --check-only APK    # only run the safety checks on an existing APK
#
#   --out FILE   passed through to scripts/verify.sh (verify summary also lands in dist/)
#   --dist DIR   where the APK, .sha256, notes and summary go (default <repo>/dist; or RELEASE_APK_DIST)
#   RELEASE_APK_MAX_BYTES / RELEASE_APK_WARN_BYTES override the size limits (for tests).
#
# Checks (any failure = exit 1, nothing printed to publish):
#   - entries named *.gguf, *.jks, *.keystore, *.p12, keystore.properties,
#     local.properties, .env / .env.*
#   - secret-looking strings in any entry: ghp_, gho_, github_pat_, AKIA..., BEGIN ... PRIVATE KEY
#   - size >= 1 GiB fails; > 900 MB warns (box uploads die around 1.1 GB)
#   - native libs: lib/ may hold arm64-v8a only (docs/BUILD-ABIS.md)
#   - debug test APK: must be debuggable and signed only with the Android Debug cert (never a real keystore);
#     needs aapt2/apksigner from $ANDROID_HOME/build-tools (skipped with a WARN if they are missing)
# Release notes = header + docs/qa/RELEASE-NOTES-NEXT.md (relative links pinned to the commit) + verify summary.
set -uo pipefail

REPO="kokannadian-killa/Companion-Android"
MAX_BYTES="${RELEASE_APK_MAX_BYTES:-$((1024 * 1024 * 1024))}"   # 1 GiB hard fail
WARN_BYTES="${RELEASE_APK_WARN_BYTES:-$((900 * 1000 * 1000))}"   # 900 MB warning

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

OUT=""; CHECK_ONLY=""; DIST="${RELEASE_APK_DIST:-$ROOT/dist}"
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out)        OUT="${2:?--out needs a file}"; shift 2 ;;
    --dist)       DIST="${2:?--dist needs a directory}"; shift 2 ;;
    --check-only) CHECK_ONLY="${2:?--check-only needs an APK}"; shift 2 ;;
    -h|--help)    sed -n '2,24p' "$0"; exit 0 ;;
    *) echo "release-apk: unknown arg $1" >&2; exit 2 ;;
  esac
done

# Newest build-tools (aapt2, apksigner); ANDROID_HOME comes from env.sh, with the shared box SDK as fallback.
BT="$(ls -d "${ANDROID_HOME:-/workspace/companion/toolchain/android-sdk}"/build-tools/*/ 2>/dev/null | sort -V | tail -1)"
BT="${BT%/}"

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

  # 4) ABIs: arm64-v8a only.
  bad="$(unzip -Z1 "$apk" | sed -nE 's#^lib/([^/]+)/.*#\1#p' | sort -u | grep -vx 'arm64-v8a' || true)"
  if [[ -n "$bad" ]]; then echo "FAIL: native libs for other ABIs: $(echo $bad)"; fail=1
  else echo "OK: native libs are arm64-v8a only"; fi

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

if [[ -n "$CHECK_ONLY" ]]; then
  echo "release-apk: checking $CHECK_ONLY"
  if check_apk "$CHECK_ONLY"; then echo "release-apk: check PASSED"; exit 0; fi
  echo "release-apk: check FAILED: do not publish this APK." >&2; exit 1
fi

if [[ -f /workspace/companion/env.sh && -z "${JAVA_HOME:-}" ]]; then
  # shellcheck disable=SC1091
  source /workspace/companion/env.sh
fi
if declare -F companion_disk_ok >/dev/null; then companion_disk_ok || exit 2
else  # same rule as env.sh's companion_disk_ok, for runs that set JAVA_HOME without sourcing env.sh
  FREE_M="$(df --output=avail -B1M / | tail -1 | tr -d ' ')"  # MiB, not -B1G: -B1G rounds up (7.2G read as 8)
  [[ "$FREE_M" -ge 8192 ]] || { echo "LOW DISK ${FREE_M}M (<8192M) - stop" >&2; exit 2; }
fi

# 1) Verify (assembleDebug + unit tests, own build dir, 2 workers).
mkdir -p "$DIST" && DIST="$(cd "$DIST" && pwd)" || exit 2
SUMMARY_FILE="${OUT:-$DIST/verify-summary.md}"
echo "release-apk: running scripts/verify.sh --out $SUMMARY_FILE"
if ! "$ROOT/scripts/verify.sh" --out "$SUMMARY_FILE"; then
  echo "release-apk: verify.sh FAILED; not packaging." >&2; exit 1
fi
[[ "$SUMMARY_FILE" == "$DIST/verify-summary.md" ]] || cp "$SUMMARY_FILE" "$DIST/verify-summary.md"

BUILD_ROOT="${VERIFY_BUILD_ROOT:-$ROOT/.verify-build}"
# The play flavor's debug APK (app/build.gradle.kts productFlavors); apk/debug/ is the pre-flavor layout.
SRC_APK="$(find "$BUILD_ROOT/app/outputs/apk/play/debug" "$BUILD_ROOT/app/outputs/apk/debug" -maxdepth 1 -name '*.apk' -type f 2>/dev/null | head -1)"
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
NAME="companion-${BASE_VERSION}-${SHA}-debug.apk"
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
TAG="v${BASE_VERSION}-${SHA}"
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
echo "  gh release create $TAG ${APK#"$ROOT"/} --repo $REPO --prerelease --title 'Companion $TAG (debug test APK)' --notes-file ${NOTES#"$ROOT"/}"
