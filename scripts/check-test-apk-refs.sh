#!/usr/bin/env bash
# Step refs gate: every reference to a docs/TEST_APK.md step must name a step that exists there.
# Real IDs come from docs/TEST_APK.md itself: numbered step rows ("| 42 | ..."), smoke rows ("| S3 | ..."), and
# "## Part N." headings. A reference counts only when it clearly points at TEST_APK:
#   - outside TEST_APK.md: "TEST_APK" or "TEST_APK.md", then (on the same line or the next, before the sentence ends or
#     another .md file is named) "step N", "steps N–M", "steps N, M and K", "S3", "S1–S9" or "Part N";
#     an old letter section after it ("TEST_APK A3", "TEST_APK.md part E") is always stale (the run has no letter parts);
#   - inside TEST_APK.md: any "step N" / "steps N–M" / "Part N" / smoke "SN" in prose and table cells.
# Ignored on purpose: text between "<!-- step-refs: ignore-start -->" and "<!-- step-refs: ignore-end -->" (the old -> new
# step map in TEST_APK.md Appendix B lists old numbers on purpose), "step N" with no TEST_APK nearby (other docs' own
# steps, e.g. PLAY_SUBMISSION "steps 1–26" or overlay plan O-numbers), and build/.git/.verify-build output.
# Files: docs/**/*.md and other *.md, plus *.kt, *.kts and *.xml (comments and strings alike).
# Needs only python3. Usage: scripts/check-test-apk-refs.sh [--root DIR]  (DIR defaults to the repo root).
# Output: one "file:line: ..." per broken ref, then "RESULT: <markdown cell>" (verify.sh puts that in its table).
# Exit: 0 = all refs exist, 1 = broken refs, 2 = TEST_APK.md missing or has no steps.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ "${1:-}" == "--root" ]]; then ROOT="$(cd "${2:?--root needs a directory}" && pwd)"; fi

exec python3 - "$ROOT" <<'PY'
import os, re, sys

root = sys.argv[1]
doc_rel = os.path.join("docs", "TEST_APK.md")
doc = os.path.join(root, doc_rel)
if not os.path.isfile(doc):
    print(f"{doc_rel}: missing"); print("RESULT: ❌ docs/TEST_APK.md not found"); sys.exit(2)

IGN_START, IGN_END = "<!-- step-refs: ignore-start -->", "<!-- step-refs: ignore-end -->"

def active_lines(path):
    """(line number, text) pairs outside ignore blocks."""
    out, ignoring = [], False
    with open(path, encoding="utf-8", errors="replace") as f:
        for n, line in enumerate(f, 1):
            if IGN_START in line: ignoring = True; continue
            if IGN_END in line: ignoring = False; continue
            if not ignoring: out.append((n, line.rstrip("\n")))
    return out

steps, smoke, parts = set(), set(), set()
for _, line in active_lines(doc):
    m = re.match(r"^\|\s*(S?)(\d+)\s*\|", line)
    if m: (smoke if m.group(1) else steps).add(int(m.group(2)))
    m = re.match(r"^#{2,3}\s+Part\s+(\d+)\b", line)
    if m: parts.add(int(m.group(1)))
if not steps:
    print(f"{doc_rel}: no numbered step rows found"); print("RESULT: ❌ no steps parsed from docs/TEST_APK.md"); sys.exit(2)

def sspan(s):
    return "none" if not s else (f"S{min(s)}–S{max(s)}" if s == set(range(min(s), max(s) + 1)) else ", ".join(f"S{n}" for n in sorted(s)))

def span(s):
    if not s: return "none"
    return f"{min(s)}–{max(s)}" if s == set(range(min(s), max(s) + 1)) else ", ".join(map(str, sorted(s)))

DASH = r"\s*(?:–|—|-|to)\s*"
NUM = r"\d+(?:" + DASH + r"\d+)?"
LIST = NUM + r"(?:\s*(?:,\s*(?:and\s+)?|and\s+|or\s+|&\s*)" + NUM + r")*"
STEP_RE = re.compile(r"\bsteps?\s+(" + LIST + r")\b", re.I)
PART_RE = re.compile(r"\bparts?\s+(" + LIST + r")\b", re.I)
SMOKE_RE = re.compile(r"\bS(\d+)(?:" + DASH + r"S?(\d+))?\b")
LETTER_RE = re.compile(r"^\s*(?:part\s+|§\s*)?([A-E]\d?)\b(?!-)", re.I)
MENTION_RE = re.compile(r"TEST_APK(?:\.md)?")
STOP_RE = re.compile(r"\.\s|\.$|;|\b(?!TEST_APK)[\w./-]+\.md\b")

def expand(lst):
    nums = []
    for a, b in re.findall(r"(\d+)(?:" + DASH + r"(\d+))?", lst):
        a = int(a); b = int(b) if b else a
        nums += list(range(min(a, b), max(a, b) + 1)) if abs(b - a) < 500 else [a, b]
    return nums

problems, checked = [], 0

def check_window(rel, text, line_of):
    """Check step/part/smoke refs in text; line_of(offset) gives the line number."""
    global checked
    for rx, valid, label in ((STEP_RE, steps, "step"), (PART_RE, parts, "Part")):
        for m in rx.finditer(text):
            for n in expand(m.group(1)):
                checked += 1
                if n not in valid:
                    problems.append(f"{rel}:{line_of(m.start())}: TEST_APK {label} {n} doesn't exist "
                                    f"(TEST_APK.md has steps {span(steps)}, smoke {sspan(smoke)}, Parts {span(parts)}): \"{m.group(0)}\"")
    for m in SMOKE_RE.finditer(text):
        a = int(m.group(1)); b = int(m.group(2)) if m.group(2) else a
        for n in range(min(a, b), max(a, b) + 1):
            checked += 1
            if n not in smoke:
                problems.append(f"{rel}:{line_of(m.start())}: TEST_APK smoke step S{n} doesn't exist "
                                f"(smoke steps are {sspan(smoke)}): \"{m.group(0)}\"")

def scan_file(path, rel, is_doc):
    lines = active_lines(path)
    if is_doc:
        for n, line in lines:
            # Bare numbers in the smoke table's "Full-run step" column are fine; prose "step N" is what we check.
            check_window(rel, line, lambda _o, n=n: n)
        return
    for i, (n, line) in enumerate(lines):
        for m in MENTION_RE.finditer(line):
            rest = line[m.end():]
            nxt = lines[i + 1] if i + 1 < len(lines) and lines[i + 1][0] == n + 1 else None
            text, cut = rest, len(rest)
            if nxt: text = rest + "\n" + nxt[1]
            s = STOP_RE.search(text)
            window = text[: s.start()] if s else text
            # Stop at the next TEST_APK mention: it gets its own window.
            nm = MENTION_RE.search(window)
            if nm: window = window[: nm.start()]
            lm = LETTER_RE.match(window)
            if lm:
                problems.append(f"{rel}:{n}: old TEST_APK section \"{lm.group(1)}\" (TEST_APK.md now has Parts {span(parts)} "
                                f"and plain step numbers; see its Appendix B for old -> new)")
            check_window(rel, window, lambda o, n=n, cut=cut: n if o <= cut else n + 1)

SKIP_DIRS = {".git", "build", ".verify-build", ".gradle", "node_modules", ".idea", "dist", ".kotlin"}
for dirpath, dirnames, filenames in os.walk(root):
    dirnames[:] = sorted(d for d in dirnames if d not in SKIP_DIRS and not d.startswith(".verify-build"))
    for fn in sorted(filenames):
        if not fn.endswith((".md", ".kt", ".kts", ".xml")): continue
        path = os.path.join(dirpath, fn)
        rel = os.path.relpath(path, root)
        scan_file(path, rel, rel == doc_rel)

for p in problems: print(p)
summary = f"{len(steps)} steps, {sspan(smoke)}, Parts {span(parts)}"
if problems:
    print(f"RESULT: ❌ {len(problems)} broken TEST_APK step refs (see scripts/check-test-apk-refs.sh output)")
    sys.exit(1)
print(f"RESULT: ✅ {checked} TEST_APK refs, all exist ({summary})")
PY
