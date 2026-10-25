#!/usr/bin/env bash
# release-apk.sh — build (or take) an APK, run release-safety checks, print sha256
# and the `gh release create` command. It NEVER uploads or publishes anything.
#
# Usage:
#   tools/release-apk.sh [--release] [--module app] [--tag v0.1.0-m1] [--notes FILE]
#   tools/release-apk.sh --apk path/to/app.apk [--tag ...]     # inspect only, no build
#
# Build: ./gradlew :<module>:assembleDebug (or assembleRelease with --release),
#        --max-workers=2, project cache dir inside the worktree, GRADLE_USER_HOME
#        defaulting to /workspace/companion/.gradle (shared box cache, see env.sh).
# Checks (fail = exit 1):
#   - APK contains *.gguf, *.jks, *.keystore, *.p12, *.pfx, keystore.properties,
#     local.properties, .env / *.env
#   - APK bytes contain secret-looking strings: ghp_/gho_/ghs_/ghu_/github_pat_,
#     AKIA..., -----BEGIN ... PRIVATE KEY-----
#   - APK size >= 1 GiB (warns above ~900 MiB; box uploads die around 1.1 GB)
set -euo pipefail

REPO="kokannadian-killa/Companion-Android"
MAX_BYTES="${RELEASE_APK_MAX_BYTES:-$((1024 * 1024 * 1024))}"   # hard fail at 1 GiB (env override for tests)
WARN_BYTES="${RELEASE_APK_WARN_BYTES:-$((900 * 1024 * 1024))}"   # warn at 900 MiB

variant="debug"; module="app"; apk=""; tag=""; notes=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --release) variant="release" ;;
    --module)  module="$2"; shift ;;
    --apk)     apk="$2"; shift ;;
    --tag)     tag="$2"; shift ;;
    --notes)   notes="$2"; shift ;;
    -h|--help) sed -n '2,20p' "$0"; exit 0 ;;
    *) echo "release-apk: unknown arg $1" >&2; exit 2 ;;
  esac
  shift
done

root="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"

if [ -z "$apk" ]; then
  [ -x "$root/gradlew" ] || { echo "release-apk: $root/gradlew not found (scaffold missing?)" >&2; exit 2; }
  avail_gb="$(df --output=avail -B1G "$root" | tail -1 | tr -d ' ')"
  if [ "$avail_gb" -lt 8 ]; then echo "release-apk: only ${avail_gb}G free (<8G) — refusing to build" >&2; exit 2; fi
  task="assemble$(printf '%s' "${variant:0:1}" | tr '[:lower:]' '[:upper:]')${variant:1}"
  export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/workspace/companion/.gradle}"
  export GRADLE_OPTS="${GRADLE_OPTS:-} -Dorg.gradle.workers.max=2"
  echo "release-apk: building :$module:$task (GRADLE_USER_HOME=$GRADLE_USER_HOME)"
  (cd "$root" && ./gradlew ":$module:$task" --max-workers=2 \
      --project-cache-dir "$root/.gradle-project-cache" --stacktrace)
  apk="$(find "$root/$module/build/outputs/apk/$variant" -name '*.apk' -type f -printf '%T@ %p\n' 2>/dev/null \
         | sort -nr | head -1 | cut -d' ' -f2-)"
  [ -n "$apk" ] || { echo "release-apk: no APK found under $module/build/outputs/apk/$variant" >&2; exit 1; }
fi

[ -f "$apk" ] || { echo "release-apk: APK not found: $apk" >&2; exit 2; }
unzip -tqq "$apk" >/dev/null 2>&1 || { echo "release-apk: $apk is not a valid zip/APK" >&2; exit 1; }

fail=0
echo "release-apk: inspecting $apk"

# 1) Forbidden entries (by name).
forbidden_re='(\.gguf|\.jks|\.keystore|\.p12|\.pfx|(^|/)keystore\.properties|(^|/)local\.properties|\.env)$'
bad_entries="$(unzip -Z1 "$apk" | grep -iE "$forbidden_re" || true)"
if [ -n "$bad_entries" ]; then
  echo "FAIL: forbidden files inside APK:"; printf '  %s\n' "$bad_entries"
  fail=1
fi

# 2) Secret-looking strings in any (decompressed) entry. Matches are reported by
#    entry name with the secret redacted.
secret_re='(gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,}|AKIA[0-9A-Z]{16}|-----BEGIN ([A-Z]+ )?PRIVATE KEY-----)'
while IFS= read -r entry; do
  case "$entry" in */) continue ;; esac
  if hits="$(unzip -p "$apk" "$entry" 2>/dev/null | grep -aoE "$secret_re" | cut -c1-8 | sort -u)" && [ -n "$hits" ]; then
    while IFS= read -r h; do echo "FAIL: secret-like string '${h}…' in entry $entry"; done <<< "$hits"
    fail=1
  fi
done < <(unzip -Z1 "$apk")

# 3) Size budget.
bytes="$(stat -c %s "$apk")"
mib=$((bytes / 1024 / 1024))
if [ "$bytes" -ge "$MAX_BYTES" ]; then
  echo "FAIL: APK is ${mib} MiB (>= 1 GiB). Ship the model as a separate download, not inside the APK."
  fail=1
elif [ "$bytes" -ge "$WARN_BYTES" ]; then
  echo "WARN: APK is ${mib} MiB (> ~900 MiB); box uploads fail around 1.1 GB."
else
  echo "OK: size ${mib} MiB (${bytes} bytes)"
fi

if [ "$fail" -ne 0 ]; then
  echo "release-apk: FAILED — do not publish this APK." >&2
  exit 1
fi

sha="$(sha256sum "$apk" | cut -d' ' -f1)"
echo "OK: no forbidden files or secret-like strings"
echo "sha256: $sha  $(basename "$apk")"
tag="${tag:-v0.0.0-$variant-$(date +%Y%m%d%H%M)}"
notes="${notes:-release-notes-$tag.md}"
echo
echo "To publish (NOT run by this script; needs Ko/Lead approval):"
printf '  gh release create %q --prerelease --repo %q %q --notes-file %q\n' "$tag" "$REPO" "$apk" "$notes"
