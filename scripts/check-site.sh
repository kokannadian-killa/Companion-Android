#!/usr/bin/env bash
# Public pages gate (site/): fails if the committed site/ differs from what scripts/build-site.py makes from the
# current docs (docs/PRIVACY.md Part B, docs/SAFETY.md, docs/SUPPORT.md + docs/SUPPORT-FAQ.md), if docs/SAFETY.md no longer matches
# SafetyProtocol.kt word for word, or if a page would load anything external (scripts, styles, fonts, images, frames).
# Needs only python3. Output: details, then a final line "RESULT: <markdown cell>" (verify.sh puts that in its table).
# Exit: 0 = up to date, 1 = drift or a forbidden element, 2 = the generator failed.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 2

OUT="$(python3 scripts/build-site.py --check 2>&1)"; RC=$?
echo "$OUT"
if [[ $RC -eq 2 ]]; then
  echo "RESULT: ❌ generator failed (see scripts/check-site.sh output)"; exit 2
fi

# No external loads or tracking: no scripts, external stylesheets, fonts, frames, images, forms or remote URLs in src/href
# other than plain links. (Each page also sets a Content-Security-Policy of default-src 'none'.)
BAD="$(grep -nE '<(script|link|iframe|img|object|embed|form|video|audio|source)\b|@import|url\(|src=|<meta[^>]+http-equiv="(set-cookie|refresh)"' site/*.html || true)"
if [[ -n "$BAD" ]]; then
  echo "Forbidden elements in site/:"; echo "$BAD"; RC=1
fi

if [[ $RC -eq 0 ]]; then
  echo "RESULT: ✅ site/ matches docs (privacy, safety, support + FAQ); SAFETY.md = SafetyProtocol.kt; no external loads"
else
  echo "RESULT: ❌ site/ out of date or not self-contained: run \`python3 scripts/build-site.py\` and commit site/"
fi
exit $RC
