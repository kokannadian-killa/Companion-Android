#!/usr/bin/env bash
# content-check.sh — PG-13 tripwire for Companion-Android.
#
# Fails (exit 1) if any denylisted term appears (case-insensitive, word-boundary)
# in text files under the scanned roots (default: app/src), or if an asset/resource
# filename contains a denylisted term. Prints "path:line: term" for every hit.
#
# Usage: scripts/content-check.sh [ROOT ...]
# Env:
#   CONTENT_DENYLIST   path to denylist  (default: scripts/content-denylist.txt)
#   CONTENT_ALLOWLIST  path to allowlist (default: scripts/content-allowlist.txt)
#   CONTENT_IMAGE_HOOK optional executable; called once per image file as
#                      "$CONTENT_IMAGE_HOOK <path>". Non-zero exit = flagged.
#                      Use it to plug in an NSFW image classifier later (see docs/TEST-PLAN.md).
# Exit codes: 0 clean, 1 violations found, 2 usage/config error.
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
denylist="${CONTENT_DENYLIST:-$script_dir/content-denylist.txt}"
allowlist="${CONTENT_ALLOWLIST:-$script_dir/content-allowlist.txt}"
image_hook="${CONTENT_IMAGE_HOOK:-}"

if [ "$#" -eq 0 ]; then set -- app/src; fi

[ -r "$denylist" ] || { echo "content-check: denylist not found: $denylist" >&2; exit 2; }

# Build one ERE alternation from the denylist (strip comments/blank lines/CR).
terms=()
while IFS= read -r line || [ -n "$line" ]; do
  line="${line%%#*}"; line="${line//$'\r'/}"
  line="$(printf '%s' "$line" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')"
  [ -n "$line" ] && terms+=("$line")
done < "$denylist"
[ "${#terms[@]}" -gt 0 ] || { echo "content-check: denylist is empty" >&2; exit 2; }
alt="$(IFS='|'; printf '%s' "${terms[*]}")"
word_re="\\b(${alt})\\b"
# Filenames: treat _ - . and digits as separators (nude_01.png, porn-bg.webp).
name_re="(^|[^a-z])(${alt})([^a-z]|$)"

# Load allowlist entries as "glob<TAB>term".
allow=()
if [ -r "$allowlist" ]; then
  while IFS= read -r line || [ -n "$line" ]; do
    line="${line%%#*}"; line="${line//$'\r'/}"
    read -r glob term _ <<< "$line" || true
    [ -n "${glob:-}" ] && allow+=("$glob"$'\t'"${term:-*}")
  done < "$allowlist"
fi

is_allowed() { # $1 path, $2 term
  local entry g t term_lc
  term_lc="$(printf '%s' "$2" | tr '[:upper:]' '[:lower:]')"
  for entry in "${allow[@]+"${allow[@]}"}"; do
    g="${entry%%$'\t'*}"; t="${entry#*$'\t'}"
    t="$(printf '%s' "$t" | tr '[:upper:]' '[:lower:]')"
    # shellcheck disable=SC2053  # $g is intentionally a glob
    if [[ "$1" == $g ]] && { [ "$t" = "*" ] || [ "$t" = "$term_lc" ]; }; then
      return 0
    fi
  done
  return 1
}

deny_real="$(realpath -m "$denylist")"
allow_real="$(realpath -m "$allowlist")"
violations=0
allowed=0
scanned=0

for root in "$@"; do
  if [ ! -e "$root" ]; then
    echo "content-check: WARNING: $root does not exist, skipping" >&2
    continue
  fi
  scanned=$((scanned + 1))

  # 1) Text content: GNU grep, binary files skipped (-I), one line per match (-o).
  while IFS= read -r hit; do
    [ -n "$hit" ] || continue
    path="${hit%%:*}"; rest="${hit#*:}"; lineno="${rest%%:*}"; term="${rest#*:}"
    rp="$(realpath -m "$path")"
    if [ "$rp" = "$deny_real" ] || [ "$rp" = "$allow_real" ]; then continue; fi
    if is_allowed "$path" "$term"; then allowed=$((allowed + 1)); continue; fi
    echo "$path:$lineno: denylisted term '$term'"
    violations=$((violations + 1))
  done < <(grep -rnoIiE --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.idea \
             --exclude-dir=.git -e "$word_re" -- "$root" 2>/dev/null || true)

  # 2) Suspicious filenames (assets, res, raw, anything under the root).
  while IFS= read -r -d '' f; do
    base="$(basename "$f" | tr '[:upper:]' '[:lower:]')"
    if [[ "$base" =~ $name_re ]]; then
      term="${BASH_REMATCH[2]}"
      if is_allowed "$f" "$term"; then allowed=$((allowed + 1)); continue; fi
      echo "$f:0: suspicious filename (term '$term')"
      violations=$((violations + 1))
    fi
  done < <(find "$root" \( -name build -o -name .gradle -o -name .git \) -prune -o -type f -print0)

  # 3) Optional image hook (e.g. a lightweight NSFW classifier). Off by default.
  if [ -n "$image_hook" ]; then
    [ -x "$image_hook" ] || { echo "content-check: CONTENT_IMAGE_HOOK not executable: $image_hook" >&2; exit 2; }
    while IFS= read -r -d '' img; do
      if ! "$image_hook" "$img"; then
        echo "$img:0: flagged by image hook"
        violations=$((violations + 1))
      fi
    done < <(find "$root" \( -name build -o -name .gradle -o -name .git \) -prune -o -type f \
               \( -iname '*.png' -o -iname '*.jpg' -o -iname '*.jpeg' -o -iname '*.webp' -o -iname '*.gif' \) -print0)
  fi
done

if [ "$scanned" -eq 0 ]; then
  echo "content-check: none of the roots exist ($*) — refusing to report clean" >&2
  exit 2
fi
if [ "$violations" -gt 0 ]; then
  echo "content-check: FAILED — $violations violation(s) ($allowed allowlisted). Fix the content or add a reviewed entry to $(basename "$allowlist")." >&2
  exit 1
fi
echo "content-check: OK — no denylisted content ($allowed allowlisted hit(s))."
