#!/usr/bin/env bash
# Release notes gate: every PR merged to main after the sha on the Range line of docs/qa/RELEASE-NOTES-NEXT.md
# ("... (main at `<sha>`) ...") must have a "[#N]: <url>" link ref in that file, so a range bump can't skip a PR.
# PRs are found with local git only, along main's first-parent line after the range sha:
#   git log --first-parent <sha>..<ref>   (ref defaults to origin/main; --ref HEAD checks the current checkout)
# A commit counts as a PR when its subject is "Merge pull request #N from ..." (merge button) or ends in "(#N)"
# (squash or rebase merge). That's why the log isn't limited to --merges: a squash merge has one parent. Commits on
# merged branches (second parents) aren't on the first-parent line, so they're never counted.
# No network: no gh, no curl. `git fetch` runs only with --fetch.
# Usage:
#   scripts/check-release-notes.sh [--root DIR] [--notes FILE] [--ref REF] [--fetch [REMOTE]]
#     --root DIR    git repo to read (default: this repo)
#     --notes FILE  notes file (default: DIR/docs/qa/RELEASE-NOTES-NEXT.md)
#     --ref REF     the main line to compare with (default: origin/main, or $RELEASE_NOTES_REF)
#     --fetch       run `git fetch --quiet REMOTE` first (REMOTE defaults to origin). Off by default.
#   scripts/check-release-notes.sh --self-test   build a throwaway repo in a temp dir and assert each case
# Output: one "missing [#N]: ..." line per PR without a link ref, "WARN: ..." lines, then "RESULT: <markdown cell>".
# Exit: 0 = every PR after the range has a link ref; 1 = some don't; 2 = can't check (no notes file, no Range line,
# range sha or ref unknown to git, or bad arguments). A range sha that isn't an ancestor of REF only warns.
set -uo pipefail
SELF="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/$(basename "${BASH_SOURCE[0]}")"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

cant_check() { echo "RESULT: ❌ can't check release notes: $1"; exit 2; }

self_test() {
  local tmp n=0 failed=0
  tmp="$(mktemp -d "${TMPDIR:-/tmp}/check-release-notes.XXXXXX")" || { echo "RESULT: ❌ self-test: mktemp failed"; exit 1; }
  trap 'rm -rf "$tmp"' EXIT
  local repo="$tmp/repo"
  export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1 GIT_AUTHOR_NAME=selftest GIT_AUTHOR_EMAIL=st@example.invalid \
    GIT_COMMITTER_NAME=selftest GIT_COMMITTER_EMAIL=st@example.invalid
  g() { git -C "$repo" "$@" >/dev/null 2>&1; }
  git init -q -b main "$repo" || { echo "RESULT: ❌ self-test: git init failed"; exit 1; }
  g commit -q --allow-empty -m "base"
  local base side tip
  base="$(git -C "$repo" rev-parse HEAD)"
  # PR #201 (merge button), with a squash-looking commit on its branch that must not count (second parent).
  g checkout -q -b feature/a; g commit -q --allow-empty -m "branch work (#998)"
  g checkout -q main; g merge -q --no-ff feature/a -m "Merge pull request #201 from someone/feature/a"
  # PR #202 (merge button).
  g checkout -q -b feature/b; g commit -q --allow-empty -m "b"
  g checkout -q main; g merge -q --no-ff feature/b -m "Merge pull request #202 from someone/feature/b"
  # PR #203 (squash merge: one parent, subject ends in "(#203)"), and a direct commit that isn't a PR.
  g commit -q --allow-empty -m "Voice: squash-merged change (#203)"
  g commit -q --allow-empty -m "direct commit, no PR"
  tip="$(git -C "$repo" rev-parse HEAD)"
  # A commit that isn't on main (for the not-an-ancestor warning).
  g checkout -q -b side "$base"; g commit -q --allow-empty -m "side"
  side="$(git -C "$repo" rev-parse HEAD)"
  g checkout -q main
  g update-ref refs/remotes/origin/main "$tip"

  notes() {  # notes FILE RANGE-LINE REF... : write a fake notes file
    local f="$1" line="$2"; shift 2
    { echo "# Release notes"; echo; [[ -n "$line" ]] && echo "$line"; echo; echo "- item ([#100])"
      for r in "$@"; do echo "[#$r]: https://github.com/example/repo/pull/$r"; done; } > "$f"
  }
  rl() { echo "Range: \`git log v0..origin/main\` (main at \`${1:0:7}\`). Every merged PR."; }
  # case NAME EXPECTED-EXIT OUTPUT-REGEX NOTES-FILE [extra args...]
  case_() {
    local name="$1" want="$2" re="$3" f="$4"; shift 4
    local out rc; n=$((n + 1))
    out="$("$SELF" --root "$repo" --notes "$f" "$@" 2>&1)"; rc=$?
    if [[ $rc -eq $want ]] && grep -Eq -- "$re" <<<"$out"; then
      echo "ok   $name: exit $rc"
    else
      failed=$((failed + 1)); echo "FAIL $name: exit $rc (want $want, output matching /$re/)"; sed 's/^/     | /' <<<"$out"
    fi
  }
  notes "$tmp/all.md" "$(rl "$base")" 100 201 202 203
  case_ "all refs present" 0 'RESULT: ✅ 3 PRs merged after `[0-9a-f]{7}` on origin/main' "$tmp/all.md"
  notes "$tmp/one.md" "$(rl "$base")" 100 201 203
  case_ "one ref missing" 1 '^missing \[#202\]: .*Merge pull request #202' "$tmp/one.md"
  case_ "one ref missing: only that one listed" 1 'RESULT: ❌ 1 of 3 PRs merged after .* #202$' "$tmp/one.md"
  notes "$tmp/squash.md" "$(rl "$base")" 201 202
  case_ "squash-style subject (#203) counted" 1 '^missing \[#203\]: .*squash-merged change \(#203\)' "$tmp/squash.md"
  case_ "second-parent (#998) and direct commits not counted" 1 'RESULT: ❌ 1 of 3 PRs' "$tmp/squash.md"
  notes "$tmp/badsha.md" 'Range: `git log v0..origin/main` (main at `deadbee`).' 201 202 203
  case_ "bad range sha" 2 "range sha \`deadbee\` .*unknown to git" "$tmp/badsha.md"
  notes "$tmp/norange.md" "" 201 202 203
  case_ "missing Range line" 2 'no "Range: .*main at `<sha>`\)" line' "$tmp/norange.md"
  notes "$tmp/tip.md" "$(rl "$tip")" 100
  case_ "no merges after the range" 0 'RESULT: ✅ no PRs merged after `[0-9a-f]{7}` on origin/main' "$tmp/tip.md"
  notes "$tmp/side.md" "$(rl "$side")" 201 202 203
  case_ "range sha not on main: warns, doesn't fail" 0 "WARN: range sha \`[0-9a-f]{7}\` isn't an ancestor of origin/main" "$tmp/side.md"
  case_ "unknown --ref" 2 'ref `nope/main` is unknown to git' "$tmp/all.md" --ref nope/main
  case_ "--ref HEAD" 0 'RESULT: ✅ 3 PRs merged after .* on HEAD' "$tmp/all.md" --ref HEAD
  case_ "missing notes file" 2 'no notes file' "$tmp/does-not-exist.md"
  rm -rf "$tmp"; trap - EXIT
  [[ -d "$tmp" ]] && { echo "RESULT: ❌ self-test: temp dir $tmp was not removed"; exit 1; }
  if [[ $failed -ne 0 ]]; then echo "RESULT: ❌ self-test: $failed of $n cases failed"; exit 1; fi
  echo "RESULT: ✅ self-test: $n of $n cases behave as expected"; exit 0
}

[[ "${1:-}" == "--self-test" ]] && self_test

REPO="$ROOT"; NOTES=""; REF="${RELEASE_NOTES_REF:-origin/main}"; FETCH=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --root) [[ $# -ge 2 ]] || cant_check "--root needs a directory"; REPO="$2"; shift 2 ;;
    --notes) [[ $# -ge 2 ]] || cant_check "--notes needs a file"; NOTES="$2"; shift 2 ;;
    --ref) [[ $# -ge 2 ]] || cant_check "--ref needs a git ref"; REF="$2"; shift 2 ;;
    --fetch) if [[ $# -ge 2 && "$2" != --* ]]; then FETCH="$2"; shift 2; else FETCH="origin"; shift; fi ;;
    -h|--help) sed -n '2,20p' "$SELF" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) cant_check "unknown argument '$1' (see --help)" ;;
  esac
done
NOTES="${NOTES:-$REPO/docs/qa/RELEASE-NOTES-NEXT.md}"
[[ -f "$NOTES" ]] || cant_check "no notes file at $NOTES"
git -C "$REPO" rev-parse --git-dir >/dev/null 2>&1 || cant_check "$REPO is not a git repo"

if [[ -n "$FETCH" ]]; then
  git -C "$REPO" fetch --quiet "$FETCH" || cant_check "git fetch $FETCH failed"
fi

# The first "Range:" line plus the next 3 (the paragraph wraps), joined, then the first "main at `<sha>`" in it.
RANGE_LINE="$(awk '/^Range:/ && !seen {seen = 1; left = 4} left > 0 {printf "%s ", $0; left--}' "$NOTES")"
SHA="$(grep -o 'main at `[0-9a-fA-F]\{7,40\}`' <<<"$RANGE_LINE" | head -1 | sed 's/^main at `//; s/`$//')"
[[ -n "$RANGE_LINE" && -n "$SHA" ]] || cant_check "no \"Range: ... (main at \`<sha>\`)\" line in $NOTES"
FULL="$(git -C "$REPO" rev-parse --verify --quiet "$SHA^{commit}")" ||
  cant_check "range sha \`$SHA\` in $NOTES is unknown to git (try --fetch, or check the Range line)"
git -C "$REPO" rev-parse --verify --quiet "$REF^{commit}" >/dev/null ||
  cant_check "ref \`$REF\` is unknown to git (try --fetch, or --ref HEAD)"
SHORT="${FULL:0:7}"
git -C "$REPO" merge-base --is-ancestor "$FULL" "$REF" 2>/dev/null ||
  echo "WARN: range sha \`$SHORT\` isn't an ancestor of $REF, so the PR list below may be off (was main rewritten, or is the sha from a branch?)"

declare -a PRS=() MISSING=()
while IFS=$'\t' read -r c subj; do
  [[ -z "$c" ]] && continue
  pr=""
  if [[ "$subj" =~ ^Merge\ pull\ request\ \#([0-9]+)\ from\  ]]; then pr="${BASH_REMATCH[1]}"
  elif [[ "$subj" =~ \(\#([0-9]+)\)[[:space:]]*$ ]]; then pr="${BASH_REMATCH[1]}"
  fi
  [[ -z "$pr" ]] && continue
  PRS+=("$pr")
  if ! grep -Eq "^\[#$pr\]:[[:space:]]*[^[:space:]]+" "$NOTES"; then
    MISSING+=("$pr"); echo "missing [#$pr]: link ref for PR #$pr (${c:0:7} \"$subj\")"
  fi
done < <(git -C "$REPO" log --first-parent --reverse --format='%H%x09%s' "$FULL..$REF")

if [[ ${#PRS[@]} -eq 0 ]]; then
  echo "RESULT: ✅ no PRs merged after \`$SHORT\` on $REF"; exit 0
fi
if [[ ${#MISSING[@]} -eq 0 ]]; then
  echo "RESULT: ✅ ${#PRS[@]} PRs merged after \`$SHORT\` on $REF, all have a link ref"; exit 0
fi
list="$(printf '#%s, ' "${MISSING[@]}")"
echo "RESULT: ❌ ${#MISSING[@]} of ${#PRS[@]} PRs merged after \`$SHORT\` on $REF have no [#N]: link ref: ${list%, }"
exit 1
