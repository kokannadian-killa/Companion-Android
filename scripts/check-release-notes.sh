#!/usr/bin/env bash
# Release notes gate: every PR merged to main after the sha on the Range line of docs/qa/RELEASE-NOTES-NEXT.md
# ("... (main at `<sha>`) ...") must have a "[#N]: <url>" link ref in that file, so a range bump can't skip a PR.
# PRs are found with local git only, along main's first-parent line after the range sha:
#   git log --first-parent <sha>..<ref>   (ref defaults to origin/main; --ref HEAD checks the current checkout)
# A commit counts as a PR when its subject is "Merge pull request #N from ..." (merge button) or ends in "(#N)"
# (squash or rebase merge). That's why the log isn't limited to --merges: a squash merge has one parent. Commits on
# merged branches (second parents) aren't on the first-parent line, so they're never counted.
# --full checks the other end: every PR merged on main's first-parent line from a start point up to and including the
# range sha must have a link ref too (a catch-up can't drop one). The start point, printed on every --full run, is:
#   1. --since REV, if given;  2. else the latest tag reachable from the range sha (git describe --tags --abbrev=0);
#   3. else REV from the Range line's "`git log REV..`", if it names a commit;  4. else the root commit (everything).
# PRs left out on purpose are exempt via `<!-- notes-skip: #57 #61 -->` anywhere in the notes file (one or more such
# comments) or --skip N (repeatable, "57,61" works too). Exempt PRs are reported on their own line in both modes.
# No network: no gh, no curl. `git fetch` runs only with --fetch.
# Usage:
#   scripts/check-release-notes.sh [--root DIR] [--notes FILE] [--ref REF] [--fetch [REMOTE]]
#                                  [--full [--since REV] | --both [--since REV]] [--skip N]...
#     (default)     lag mode: PRs merged after the range sha, up to REF
#     --full        full mode only: PRs from the start point up to the range sha (REF isn't used)
#     --both        both modes; exit is the worse of the two, one combined RESULT line
#     --since REV   full mode start point (exclusive), instead of the tag / Range line / root
#     --skip N      exempt PR #N (as a notes-skip comment would)
#     --root DIR    git repo to read (default: this repo)
#     --notes FILE  notes file (default: DIR/docs/qa/RELEASE-NOTES-NEXT.md)
#     --ref REF     the main line to compare with (default: origin/main, or $RELEASE_NOTES_REF)
#     --fetch       run `git fetch --quiet REMOTE` first (REMOTE defaults to origin). Off by default.
#   scripts/check-release-notes.sh --self-test   build a throwaway repo in a temp dir and assert each case
# Output: one "missing [#N]: ..." line per PR without a link ref, "WARN: ..."/"start point: ..."/"exempt: ..." lines,
# then "RESULT: <markdown cell>".
# Exit: 0 = every PR checked has a link ref (or is exempt); 1 = some don't; 2 = can't check (no notes file, no Range
# line, range sha, ref or --since unknown to git, or bad arguments). A range sha that isn't an ancestor of REF (or a
# --since that isn't an ancestor of the range sha) only warns.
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
  # --full: PRs from the start point up to the range sha (here the tip, so the lag side is empty).
  local m201; m201="$(git -C "$repo" log --first-parent --format=%H --grep='^Merge pull request #201 ' main)"
  notes "$tmp/f-all.md" "$(rl "$tip")" 201 202 203
  case_ "--full: all refs present (root start)" 0 'RESULT: full: ✅ 3 PRs merged on main from the root commit' "$tmp/f-all.md" --full
  case_ "--full: says which start point" 0 '^start point: root commit \(no tag, and no usable' "$tmp/f-all.md" --full
  notes "$tmp/f-one.md" "$(rl "$tip")" 201 203
  case_ "--full: one missing before the range" 1 '^missing \[#202\]: link ref for PR #202 \(full, ' "$tmp/f-one.md" --full
  case_ "--full: lag mode alone still passes" 0 'RESULT: ✅ no PRs merged after' "$tmp/f-one.md"
  notes "$tmp/f-range.md" "Range: \`git log ${base:0:7}..origin/main\` (main at \`${tip:0:7}\`)." 201 202 203
  case_ "--full: start from the Range line's git log REV.." 0 "start point: \`${base:0:7}\` .*Range line" "$tmp/f-range.md" --full
  notes "$tmp/f-both.md" "$(rl "$m201")" 201
  case_ "--both: full passes, lag fails" 1 'RESULT: ❌ full: 1 PRs .* all have a link ref; lag: 2 of 2 .*#202, #203$' "$tmp/f-both.md" --both
  notes "$tmp/f-since.md" "$(rl "$tip")" 202 203
  case_ "--full --since overrides the start" 0 "start point: \`$m201\` \(.*--since\)" "$tmp/f-since.md" --full --since "$m201"
  case_ "--full: without --since, #201 is missing" 1 'RESULT: full: ❌ 1 of 3 .*#201$' "$tmp/f-since.md" --full
  case_ "--full: unknown --since" 2 '--since `nope` is unknown to git' "$tmp/f-since.md" --full --since nope
  case_ "--since without --full" 2 '--since only applies with --full or --both' "$tmp/f-since.md" --since "$m201"
  g tag v9.9 "$m201"
  case_ "--full: latest tag is the start point" 0 '^start point: `v9.9` \([0-9a-f]{7}, latest tag reachable' "$tmp/f-since.md" --full
  case_ "--full: tag start: PRs after the tag only" 0 'RESULT: full: ✅ 2 PRs merged on main from `v9.9` to' "$tmp/f-since.md" --full
  notes "$tmp/f-skip.md" "$(rl "$tip")" 203
  echo '<!-- notes-skip: #201 #202 -->' >> "$tmp/f-skip.md"
  case_ "--full: notes-skip comment exempts PRs" 0 '^exempt \(full\): #202 ' "$tmp/f-skip.md" --full
  case_ "--full: exempt counted on their own" 0 'RESULT: full: ✅ 1 PRs .* all have a link ref \(1 exempt\)' "$tmp/f-skip.md" --full
  notes "$tmp/f-skipflag.md" "$(rl "$tip")" 203
  case_ "--full --skip 202" 0 'RESULT: full: ✅ 1 PRs .*\(1 exempt\)' "$tmp/f-skipflag.md" --full --skip '#202'
  case_ "--skip with a bad value" 2 "--skip needs PR numbers" "$tmp/f-skipflag.md" --full --skip x1
  rm -rf "$tmp"; trap - EXIT
  [[ -d "$tmp" ]] && { echo "RESULT: ❌ self-test: temp dir $tmp was not removed"; exit 1; }
  if [[ $failed -ne 0 ]]; then echo "RESULT: ❌ self-test: $failed of $n cases failed"; exit 1; fi
  echo "RESULT: ✅ self-test: $n of $n cases behave as expected"; exit 0
}

[[ "${1:-}" == "--self-test" ]] && self_test

REPO="$ROOT"; NOTES=""; REF="${RELEASE_NOTES_REF:-origin/main}"; FETCH=""; MODE="lag"; SINCE=""; declare -a SKIP_ARGS=()
while [[ $# -gt 0 ]]; do
  case "$1" in
    --root) [[ $# -ge 2 ]] || cant_check "--root needs a directory"; REPO="$2"; shift 2 ;;
    --notes) [[ $# -ge 2 ]] || cant_check "--notes needs a file"; NOTES="$2"; shift 2 ;;
    --ref) [[ $# -ge 2 ]] || cant_check "--ref needs a git ref"; REF="$2"; shift 2 ;;
    --full) MODE="full"; shift ;;
    --both) MODE="both"; shift ;;
    --since) [[ $# -ge 2 ]] || cant_check "--since needs a git rev"; SINCE="$2"; shift 2 ;;
    --skip) [[ $# -ge 2 ]] || cant_check "--skip needs a PR number"
      for x in ${2//,/ }; do
        x="${x#\#}"; [[ "$x" =~ ^[0-9]+$ ]] || cant_check "--skip needs PR numbers, got '$2'"; SKIP_ARGS+=("$x")
      done; shift 2 ;;
    --fetch) if [[ $# -ge 2 && "$2" != --* ]]; then FETCH="$2"; shift 2; else FETCH="origin"; shift; fi ;;
    -h|--help) sed -n '2,36p' "$SELF" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) cant_check "unknown argument '$1' (see --help)" ;;
  esac
done
NOTES="${NOTES:-$REPO/docs/qa/RELEASE-NOTES-NEXT.md}"
[[ -n "$SINCE" && "$MODE" == "lag" ]] && cant_check "--since only applies with --full or --both"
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
SHORT="${FULL:0:7}"
# Exempt PRs: every "<!-- notes-skip: #N #M -->" comment in the notes file, plus --skip.
declare -A EXEMPT=()
while read -r x; do [[ -n "$x" ]] && EXEMPT[$x]=1; done < <(
  grep -o '<!--[[:space:]]*notes-skip:[^>]*-->' "$NOTES" | grep -o '#[0-9]\+' | tr -d '#')
for x in "${SKIP_ARGS[@]}"; do EXEMPT[$x]=1; done

# scan LABEL LOG-ARGS... : check the PRs on the first-parent log; sets PRS, MISSING, SKIPPED.
declare -a PRS=() MISSING=() SKIPPED=()
scan() {
  local label="$1" c subj pr; shift
  PRS=(); MISSING=(); SKIPPED=()
  while IFS=$'\t' read -r c subj; do
    [[ -z "$c" ]] && continue
    pr=""
    if [[ "$subj" =~ ^Merge\ pull\ request\ \#([0-9]+)\ from\  ]]; then pr="${BASH_REMATCH[1]}"
    elif [[ "$subj" =~ \(\#([0-9]+)\)[[:space:]]*$ ]]; then pr="${BASH_REMATCH[1]}"
    fi
    [[ -z "$pr" ]] && continue
    if [[ -n "${EXEMPT[$pr]:-}" ]]; then SKIPPED+=("$pr"); continue; fi
    PRS+=("$pr")
    if ! grep -Eq "^\[#$pr\]:[[:space:]]*[^[:space:]]+" "$NOTES"; then
      MISSING+=("$pr"); local where="${c:0:7}"; [[ "$label" == full ]] && where="full, $where"
      echo "missing [#$pr]: link ref for PR #$pr ($where \"$subj\")"
    fi
  done < <(git -C "$REPO" log --first-parent --reverse --format='%H%x09%s' "$@")
  if [[ ${#SKIPPED[@]} -gt 0 ]]; then
    local sl; sl="$(printf '#%s, ' "${SKIPPED[@]}")"
    echo "exempt ($label): ${sl%, } (notes-skip / --skip)"
  fi
}
# tally WHAT : one result cell for the last scan, in CELL; returns 1 if something is missing.
tally() {
  local what="$1" ex="" list
  [[ ${#SKIPPED[@]} -gt 0 ]] && ex=" (${#SKIPPED[@]} exempt)"
  if [[ ${#PRS[@]} -eq 0 ]]; then CELL="✅ no PRs merged $what$ex"; return 0; fi
  if [[ ${#MISSING[@]} -eq 0 ]]; then CELL="✅ ${#PRS[@]} PRs merged $what, all have a link ref$ex"; return 0; fi
  list="$(printf '#%s, ' "${MISSING[@]}")"
  CELL="❌ ${#MISSING[@]} of ${#PRS[@]} PRs merged $what have no [#N]: link ref: ${list%, }$ex"; return 1
}

FULL_RC=0; LAG_RC=0; FULL_CELL=""; LAG_CELL=""
if [[ "$MODE" != "lag" ]]; then
  START=""; START_WHY=""
  if [[ -n "$SINCE" ]]; then
    START="$(git -C "$REPO" rev-parse --verify --quiet "$SINCE^{commit}")" ||
      cant_check "--since \`$SINCE\` is unknown to git (try --fetch)"
    START_NAME="$SINCE"; START_WHY="--since"
  elif TAG="$(git -C "$REPO" describe --tags --abbrev=0 "$FULL" 2>/dev/null)" && [[ -n "$TAG" ]]; then
    START="$(git -C "$REPO" rev-parse "$TAG^{commit}")"; START_NAME="$TAG"; START_WHY="latest tag reachable from the range sha"
  else
    RREV="$(grep -o 'git log [^` ]*\.\.' <<<"$RANGE_LINE" | head -1 | sed 's/^git log //; s/\.\.$//')"
    if [[ -n "$RREV" ]] && START="$(git -C "$REPO" rev-parse --verify --quiet "$RREV^{commit}")"; then
      START_NAME="$RREV"; START_WHY="from the Range line's \`git log $RREV..\`"
    else
      START=""; START_NAME="root commit"; START_WHY="no tag, and no usable \`git log REV..\` on the Range line"
    fi
  fi
  if [[ -n "$START" ]]; then
    echo "start point: \`$START_NAME\` (${START:0:7}, $START_WHY), exclusive"
    git -C "$REPO" merge-base --is-ancestor "$START" "$FULL" 2>/dev/null ||
      echo "WARN: start point \`$START_NAME\` isn't an ancestor of the range sha \`$SHORT\`, so the full list may be off"
    scan full "$START..$FULL"; FROM="from \`$START_NAME\`"
  else
    echo "start point: root commit ($START_WHY)"
    scan full "$FULL"; FROM="from the root commit"
  fi
  tally "on main $FROM to \`$SHORT\`" || FULL_RC=1
  FULL_CELL="$CELL"
fi
if [[ "$MODE" != "full" ]]; then
  git -C "$REPO" rev-parse --verify --quiet "$REF^{commit}" >/dev/null ||
    cant_check "ref \`$REF\` is unknown to git (try --fetch, or --ref HEAD)"
  git -C "$REPO" merge-base --is-ancestor "$FULL" "$REF" 2>/dev/null ||
    echo "WARN: range sha \`$SHORT\` isn't an ancestor of $REF, so the PR list below may be off (was main rewritten, or is the sha from a branch?)"
  scan lag "$FULL..$REF"
  tally "after \`$SHORT\` on $REF" || LAG_RC=1
  LAG_CELL="$CELL"
fi

case "$MODE" in
  lag) echo "RESULT: $LAG_CELL"; exit "$LAG_RC" ;;
  full) echo "RESULT: full: $FULL_CELL"; exit "$FULL_RC" ;;
  both)
    if [[ $FULL_RC -eq 0 && $LAG_RC -eq 0 ]]; then mark="✅"; else mark="❌"; fi
    f="${FULL_CELL#✅ }"; f="${f#❌ }"; l="${LAG_CELL#✅ }"; l="${l#❌ }"
    echo "RESULT: $mark full: $f; lag: $l"
    [[ $FULL_RC -eq 0 && $LAG_RC -eq 0 ]]; exit $? ;;
esac
