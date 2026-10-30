#!/usr/bin/env bash
# Step refs gate for docs/TEST_APK.md, in two halves.
#
# 1. Numbering (TEST_APK.md itself). Fails, with file:line, on:
#    - a duplicate step row ("| 42 |" twice), anywhere outside the ignore block, including in lettered or extra
#      sections (like #101's old "F." section);
#    - a missing step: every number 1..max needs a row (a part-local insert "38a" needs step 38; "38b" needs "38a");
#    - steps out of order (rows must run 1, 2, ... 38, 38a, 39 ... top to bottom). A FAILURE, not a warning: testers
#      run the checklist top to bottom and report by number, so a misplaced row is a real mistake (usually a step
#      pasted into the wrong part, like #101's section F);
#    - duplicate, missing (S1..Sn) or out-of-order smoke IDs;
#    - duplicate, missing (Part 1..max) or out-of-order "## Part N." headings.
# 2. References: every reference to a TEST_APK step must name a step that exists. A reference counts only when it
#    clearly points at TEST_APK:
#    - outside TEST_APK.md: "TEST_APK" or "TEST_APK.md", then (on the same line or the next, before the sentence ends or
#      another .md file is named) "step N", "steps N–M", "steps N, M and K", "S3", "S1–S9" or "Part N";
#      an old letter section after it ("TEST_APK A3", "TEST_APK.md part E") is always stale (the run has no letter parts);
#    - inside TEST_APK.md: any "step N" / "steps N–M" / "Part N" / smoke "SN" in prose and table cells, read across
#      line breaks ("for steps\n130–138" counts).
#    Lists are read in full, including after a short parenthesis: "steps 21–23 (2-minute reminder) and 30–34" checks
#    21–23 and 30–34. Step IDs may carry one lower-case letter ("step 38a"); Parts and smoke IDs may not.
# Ignored on purpose: text between "<!-- step-refs: ignore-start -->" and "<!-- step-refs: ignore-end -->" (the old -> new
# step map in TEST_APK.md Appendix B lists old numbers on purpose), "step N" with no TEST_APK nearby (other docs' own
# steps, e.g. PLAY_SUBMISSION "steps 1–26" or overlay plan O-numbers), and build/.git/.verify-build output.
# Files: docs/**/*.md and other *.md, plus *.kt, *.kts and *.xml (comments and strings alike).
# Needs only python3. Usage:
#   scripts/check-test-apk-refs.sh [--root DIR]   check DIR (defaults to the repo root)
#   scripts/check-test-apk-refs.sh --self-test    inject defects into temp copies and assert each one fails, then
#                                                  assert the real tree passes
# Output: one "file:line: ..." per problem, then "RESULT: <markdown cell>" (verify.sh puts that in its table).
# Exit: 0 = all good, 1 = problems, 2 = TEST_APK.md missing or has no steps.
set -uo pipefail
SELF="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/$(basename "${BASH_SOURCE[0]}")"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ "${1:-}" == "--self-test" ]]; then
  exec python3 - "$SELF" "$ROOT" <<'PY'
import os, re, shutil, subprocess, sys, tempfile

script, root = sys.argv[1], sys.argv[2]
real = open(os.path.join(root, "docs", "TEST_APK.md"), encoding="utf-8").read()
lines = real.split("\n")

def row_index(id_):
    hits = [i for i, l in enumerate(lines) if re.match(r"^\|\s*" + re.escape(id_) + r"\s*\|", l)]
    assert hits, f"self-test: TEST_APK.md has no row {id_}"
    return hits[0]

def heading_index(n):
    hits = [i for i, l in enumerate(lines) if re.match(r"^#{2,3}\s+Part\s+" + str(n) + r"\b", l)]
    assert hits, f"self-test: TEST_APK.md has no Part {n}"
    return hits[0]

def with_lines(fn):
    ls = list(lines); fn(ls); return "\n".join(ls)

def insert_after(id_, new):
    return lambda ls: ls.insert(row_index(id_) + 1, new)

def tail(text):
    return lambda ls: ls.extend(["", text])

r5 = lines[row_index("5")]
s3 = lines[row_index("S3")]
r38 = lines[row_index("38")]
CASES = [
    # name, TEST_APK.md text, extra docs/probe.md text or None, expect exit 1?, expected message regex
    ("clean copy", real, None, False, r"RESULT: ✅"),
    ("duplicate step in an extra lettered section",
     with_lines(tail("## F. Extra section\n\n| # | Do | You should see | Android | Result |\n|---|---|---|---|---|\n" + r5)),
     None, True, r"docs/TEST_APK\.md:\d+: duplicate step 5 \(first at line \d+\)"),
    ("missing step (gap)", with_lines(lambda ls: ls.pop(row_index("12"))), None, True,
     r"docs/TEST_APK\.md:\d+: missing step 12 \(step 11 is followed by step 13\)"),
    ("steps out of order",
     with_lines(lambda ls: ls.__setitem__(slice(row_index("20"), row_index("20") + 2), [ls[row_index("21")], ls[row_index("20")]])),
     None, True, r"docs/TEST_APK\.md:\d+: step 20 is out of order \(comes after step 21"),
    ("duplicate smoke ID", with_lines(insert_after("S3", s3)), None, True,
     r"docs/TEST_APK\.md:\d+: duplicate smoke ID S3 \(first at line \d+\)"),
    ("missing smoke ID", with_lines(lambda ls: ls.pop(row_index("S4"))), None, True, r"missing smoke ID S4"),
    ("missing Part", with_lines(lambda ls: ls.__setitem__(heading_index(4), "## Reminders without alarms")), None, True,
     r"docs/TEST_APK\.md:\d+: missing Part 4 \(Part 3 is followed by Part 5\)"),
    ("duplicate Part", with_lines(lambda ls: ls.__setitem__(heading_index(5), "## Part 4. Again")), None, True,
     r"docs/TEST_APK\.md:\d+: duplicate Part 4 \(first at line \d+\)"),
    ("bad ref split across a line break (TEST_APK.md)", with_lines(tail("Then see step\n999 for more.")), None, True,
     r"docs/TEST_APK\.md:\d+: TEST_APK step 999 doesn't exist"),
    ("bad ref split across a line break (other doc)", real, "Run TEST_APK step\n999 again.\n", True,
     r"docs/probe\.md:2: TEST_APK step 999 doesn't exist"),
    ("bad ref inside a list", with_lines(tail("Repeat steps 3, 4 and 998.")), None, True,
     r"TEST_APK step 998 doesn't exist.*steps 3, 4 and 998"),
    ("bad ref in a list after a parenthesis", with_lines(tail("Repeat steps 21–23 (2-minute reminder) and 997.")), None, True,
     r"TEST_APK step 997 doesn't exist"),
    ("bad ref in the ignore block is skipped",
     with_lines(tail("<!-- step-refs: ignore-start -->\n| 5 | old row |\nOld step 996 and Part 99.\n<!-- step-refs: ignore-end -->")),
     None, False, r"RESULT: ✅"),
    ("part-local insert 38a is accepted, as a step and as a ref",
     with_lines(insert_after("38", re.sub(r"^\|\s*38\s*\|", "| 38a |", r38))),
     "See TEST_APK step 38a and TEST_APK steps 38, 38a and 39.\n", False, r"RESULT: ✅"),
    ("38b without 38a fails", with_lines(insert_after("38", re.sub(r"^\|\s*38\s*\|", "| 38b |", r38))), None, True,
     r"missing step 38a"),
    ("ref to a non-existent 38c fails", real, "See TEST_APK step 38c.\n", True, r"TEST_APK step 38c doesn't exist"),
]

failed = 0
for name, doc, probe, want_fail, pattern in CASES:
    tmp = tempfile.mkdtemp(prefix="step-refs-selftest-")
    try:
        os.makedirs(os.path.join(tmp, "docs"))
        open(os.path.join(tmp, "docs", "TEST_APK.md"), "w", encoding="utf-8").write(doc)
        if probe: open(os.path.join(tmp, "docs", "probe.md"), "w", encoding="utf-8").write(probe)
        p = subprocess.run(["bash", script, "--root", tmp], capture_output=True, text=True)
        out = p.stdout + p.stderr
        ok = (p.returncode == 1) == want_fail and p.returncode in (0, 1) and re.search(pattern, out) is not None
    finally:
        shutil.rmtree(tmp, ignore_errors=True)  # our own temp dir only
    failed += not ok
    print(f"{'ok  ' if ok else 'FAIL'} {name}: exit {p.returncode}, expected {'1' if want_fail else '0'} and /{pattern}/")
    if not ok: print("     output: " + out.strip().replace("\n", "\n             "))

p = subprocess.run(["bash", script, "--root", root], capture_output=True, text=True)
ok = p.returncode == 0
failed += not ok
print(f"{'ok  ' if ok else 'FAIL'} real tree passes: exit {p.returncode}: {p.stdout.strip().splitlines()[-1] if p.stdout.strip() else ''}")
n = len(CASES) + 1
if failed:
    print(f"RESULT: ❌ self-test: {failed} of {n} cases failed"); sys.exit(1)
print(f"RESULT: ✅ self-test: {n} of {n} cases behave as expected"); sys.exit(0)
PY
fi
if [[ "${1:-}" == "--root" ]]; then ROOT="$(cd "${2:?--root needs a directory}" && pwd)"; fi

exec python3 - "$ROOT" <<'PY'
import bisect, os, re, sys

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

problems = []

# ---- 1. Numbering --------------------------------------------------------------------------------------------------
ROW_RE = re.compile(r"^\|\s*(S?)(\d+)([a-z]?)\s*\|")
step_rows, smoke_rows, part_rows = [], [], []   # (key, label, line)
for n, line in active_lines(doc):
    m = ROW_RE.match(line)
    if m:
        if m.group(1):
            if m.group(3): problems.append(f"{doc_rel}:{n}: smoke ID S{m.group(2)}{m.group(3)} can't have a letter")
            else: smoke_rows.append(((int(m.group(2)), ""), f"S{m.group(2)}", n))
        else:
            step_rows.append(((int(m.group(2)), m.group(3)), m.group(2) + m.group(3), n))
    m = re.match(r"^#{2,3}\s+Part\s+(\d+)\b", line)
    if m: part_rows.append(((int(m.group(1)), ""), f"Part {m.group(1)}", n))
if not step_rows:
    print(f"{doc_rel}: no numbered step rows found"); print("RESULT: ❌ no steps parsed from docs/TEST_APK.md"); sys.exit(2)

def numbering(rows, name):
    """Duplicates, gaps (1..max; letters a, b, ... after their number) and order. name(key) -> "step 38a" etc."""
    seen = {}
    for key, _label, n in rows:
        if key in seen: problems.append(f"{doc_rel}:{n}: duplicate {name(key)} (first at line {seen[key]})")
        else: seen[key] = n
    for i in range(1, len(rows)):
        (key, _l, n), (pkey, _pl, pn) = rows[i], rows[i - 1]
        if key < pkey:
            problems.append(f"{doc_rel}:{n}: {name(key)} is out of order (comes after {name(pkey)} at line {pn})")
    nums = sorted({k[0] for k in seen})
    for want in range(1, max(nums) + 1):
        if want in nums: continue
        before = max((k for k in nums if k < want), default=None)
        after = min(k for k in nums if k > want)
        line = min(v for k, v in seen.items() if k[0] == after)
        where = f"{name((before, ''))} is followed by {name((after, ''))}" if before else f"the first one is {name((after, ''))}"
        problems.append(f"{doc_rel}:{line}: missing {name((want, ''))} ({where})")
    for num in nums:
        letters = sorted(k[1] for k in seen if k[0] == num and k[1])
        if letters and (num, "") not in seen:
            problems.append(f"{doc_rel}:{seen[(num, letters[0])]}: {name((num, letters[0]))} has no {name((num, ''))} before it")
        for i, letter in enumerate(letters):
            want = chr(ord("a") + i)
            if letter != want:
                problems.append(f"{doc_rel}:{seen[(num, letter)]}: missing {name((num, want))} ({name((num, letter))} needs it)")
                break
    return set(seen)

steps = {f"{k[0]}{k[1]}" for k in numbering(step_rows, lambda k: f"step {k[0]}{k[1]}")}
smoke = {k[0] for k in numbering(smoke_rows, lambda k: f"smoke ID S{k[0]}")} if smoke_rows else set()
parts = {k[0] for k in numbering(part_rows, lambda k: f"Part {k[0]}")} if part_rows else set()
plain_steps = {int(s) for s in steps if s.isdigit()}

def sspan(s):
    return "none" if not s else (f"S{min(s)}–S{max(s)}" if s == set(range(min(s), max(s) + 1)) else ", ".join(f"S{n}" for n in sorted(s)))

def span(s):
    if not s: return "none"
    return f"{min(s)}–{max(s)}" if s == set(range(min(s), max(s) + 1)) else ", ".join(map(str, sorted(s)))

def stspan():
    extra = sorted(s for s in steps if not s.isdigit())
    return span(plain_steps) + (f" plus {', '.join(extra)}" if extra else "")

# ---- 2. References ------------------------------------------------------------------------------------------------
DASH = r"\s*(?:–|—|-|to)\s*"
ID = r"\d+(?:[a-z](?![A-Za-z]))?"
NUM = ID + r"(?:" + DASH + ID + r")?"
PAREN = r"(?:\s*\([^()\n]{1,60}\))?"            # "steps 21–23 (2-minute reminder) and 30–34"
SEP = r"(?:\s*(?:,\s*(?:and\s+)?|and\s+|or\s+|&\s*))"
LIST = NUM + r"(?:" + PAREN + SEP + NUM + r")*"
PNUM = r"\d+(?:" + DASH + r"\d+)?"
PLIST = PNUM + r"(?:" + SEP + PNUM + r")*"
STEP_RE = re.compile(r"\bsteps?\s+(" + LIST + r")(?![\w])", re.I)
PART_RE = re.compile(r"\bparts?\s+(" + PLIST + r")\b", re.I)
SMOKE_RE = re.compile(r"\bS(\d+)(?:" + DASH + r"S?(\d+))?\b")
LETTER_RE = re.compile(r"^\s*(?:part\s+|§\s*)?([A-E]\d?)\b(?!-)", re.I)
MENTION_RE = re.compile(r"TEST_APK(?:\.md)?")
STOP_RE = re.compile(r"\.\s|\.$|;|\b(?!TEST_APK)[\w./-]+\.md\b")
TOKEN_RE = re.compile(r"(\d+)([a-z]?)(?:" + DASH + r"(\d+)([a-z]?))?")
PAREN_SKIP = re.compile(r"\([^()\n]*\)")

checked = 0

def ids_in(lst, offset):
    """(id, offset) for each step ID in a list, ranges expanded; parentheses are skipped."""
    blanked = PAREN_SKIP.sub(lambda m: " " * len(m.group(0)), lst)
    out = []
    for m in TOKEN_RE.finditer(blanked):
        a, al, b, bl = int(m.group(1)), m.group(2), m.group(3), m.group(4)
        o = offset + m.start()
        if b is None: out.append((f"{a}{al}", o)); continue
        b = int(b)
        if abs(b - a) >= 500: out += [(f"{a}{al}", o), (f"{b}{bl}", offset + m.start(3))]; continue
        out.append((f"{a}{al}", o))
        out += [(str(k), o) for k in range(min(a, b) + 1, max(a, b))]
        if b != a: out.append((f"{b}{bl}", offset + m.start(3)))
        elif bl: out.append((f"{b}{bl}", offset + m.start(3)))
    return out

def check_window(rel, text, line_of):
    """Check step/part/smoke refs in text; line_of(offset) gives the line number."""
    global checked
    for m in STEP_RE.finditer(text):
        for id_, o in ids_in(m.group(1), m.start(1)):
            checked += 1
            if id_ not in steps:
                problems.append(f"{rel}:{line_of(o)}: TEST_APK step {id_} doesn't exist "
                                f"(TEST_APK.md has steps {stspan()}, smoke {sspan(smoke)}, Parts {span(parts)}): \"{' '.join(m.group(0).split())}\"")
    for m in PART_RE.finditer(text):
        for id_, o in ids_in(m.group(1), m.start(1)):
            checked += 1
            if not id_.isdigit() or int(id_) not in parts:
                problems.append(f"{rel}:{line_of(o)}: TEST_APK Part {id_} doesn't exist "
                                f"(TEST_APK.md has steps {stspan()}, smoke {sspan(smoke)}, Parts {span(parts)}): \"{' '.join(m.group(0).split())}\"")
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
        # The whole document as one text, so refs split across a line break count. Ignored lines become a NUL line,
        # which no pattern can cross. Bare numbers in the smoke table's "Full-run step" column are fine.
        by_no = dict(lines)
        last = max(by_no) if by_no else 0
        text_lines = [by_no.get(i, "\0") for i in range(1, last + 1)]
        starts, pos = [], 0
        for t in text_lines: starts.append(pos); pos += len(t) + 1
        check_window(rel, "\n".join(text_lines), lambda o: bisect.bisect_right(starts, o))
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
summary = f"{len(steps)} steps, {sspan(smoke)}, Parts {span(parts)}; numbering checked"
if problems:
    print(f"RESULT: ❌ {len(problems)} TEST_APK step problems (see scripts/check-test-apk-refs.sh output)")
    sys.exit(1)
print(f"RESULT: ✅ {checked} TEST_APK refs, all exist ({summary})")
PY
