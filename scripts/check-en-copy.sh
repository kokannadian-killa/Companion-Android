#!/usr/bin/env bash
# EN docs copy gate: the in-app banned overclaim phrases, read from ReleaseCopyCheckTest.BANNED itself, in the public
# EN docs (docs/LISTING.md, SUPPORT.md, SUPPORT-FAQ.md, PRIVACY.md, SAFETY.md), plus the docs/LISTING.md §1.6 words in
# its store-listing copy blocks. Sibling of scripts/check-fr-copy.sh, with the same rules:
#   - Phrases: parsed from chat/src/test/.../compliance/ReleaseCopyCheckTest.kt (phrase("…") = \b…\b, case-insensitive;
#     Banned("id", Regex("""…""", IGNORE_CASE?)) = that regex), so the two can't drift. Every phrase(/Banned( in the BANNED
#     block must parse, or the gate fails. aiClaim = true phrases are skipped when ALLOW_AI_CLAIMS=true (EN:
#     -Pcompanion.allowAiClaims=true sets BuildConfig.ALLOW_AI_CLAIMS).
#   - §1.6 words: read from docs/LISTING.md §1.6 (the "Banned-word check" list plus the "Checked for" youthful-framing list),
#     matched as that section says (case-insensitive substring), only in the untagged ``` blocks of docs/LISTING.md.
#   - "{{": the test bans it outright in app strings; docs may use the placeholders build-site.py knows plus {{privacy_url}}.
# Skipped: HTML comments, inline code spans, and fenced blocks WITH an info string (```python: code). Untagged fences are
# scanned (LISTING.md's copy blocks). Markdown emphasis is stripped before matching, as in check-fr-copy.sh, so
# "runs **on your phone**" matches like the plain text: **x**, __x__, *x* and _x_. Not stripped: list bullets ("* " at line
# start), intra-word underscores (file_names, snake_case) and \* / \_. Reports keep the original line number, and «…» is
# cut from the original line (emphasis marks included). A line that quotes a banned phrase on purpose (claim tables, §1.4a "Coming soon")
# carries <!-- en-copy: quoted -->; each allowed hit is still printed, and a marker on a line with no hit (AI claims
# counted even when allowed) fails. Real copy owned elsewhere goes in KNOWN_PENDING (family, file, owner): shrink only;
# an entry that no longer matches fails.
# Needs only python3. Usage:
#   scripts/check-en-copy.sh [--root DIR]   check DIR (defaults to the repo root)
#   scripts/check-en-copy.sh --self-test    good fixtures pass, each phrase fails, parse drift fails, then the real tree passes
#   scripts/check-en-copy.sh --strip-emphasis TEXT   print TEXT with its Markdown emphasis stripped (for the self-test)
# Output: one "file:line: ..." per problem, then "RESULT: <markdown cell>".
# Exit: 0 = clean, 1 = problems (or ReleaseCopyCheckTest/LISTING §1.6 can't be read), 2 = nothing to check.
set -uo pipefail
SELF="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/$(basename "${BASH_SOURCE[0]}")"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ "${1:-}" == "--self-test" ]]; then
  exec python3 - "$SELF" "$ROOT" <<'PY'
import os, re, shutil, subprocess, sys, tempfile

script, root = sys.argv[1], sys.argv[2]
TEST_REL = "chat/src/test/kotlin/com/kokannadian/companion/chat/compliance/ReleaseCopyCheckTest.kt"
REAL_TEST = open(os.path.join(root, TEST_REL), encoding="utf-8").read()
F = "```"
LISTING = f"""# Listing
### 1.3 Short description
{F}
Meet {{{{app_name}}}}: write to {{{{contact_email}}}}, see {{{{privacy_url}}}}. For ages 18 and over.
{F}
{F}python
print("Booked! best free #1")
{F}
Prose may say best, free and adult. `Talk to Maya` in code, <!-- Booked --> in a comment.
| "Replies from on-device AI" | removed | <!-- en-copy: quoted -->
Banned-word check (case-insensitive substring search of short + full): `girlfriend, nsfw, best, free` plus `cute, young`.
| No youthful framing | ✅ Checked for `cute, young, little companion`: 0 hits. |
"""
SUPPORT = "# Support\nYour chat history stays on your phone. Reminders reach you as notifications; timers live in the clock app.\n"
# name, {relpath or "copy" (added to the copy block) or "test" (text appended to BANNED): text}, env, fail?, regex
CASES = [("good fixtures pass", {}, [], False, r"RESULT: ✅.*1 quoted")]
for phrase, text in [("on-device AI", "Private on-device AI."), ("runs on your phone", "It runs on your phone."),
        ("Booked", "Booked!"), ("Added to your calendar", "Added lunch to your calendar."),
        ("is on your calendar", "Lunch is on your calendar."), ("Your secrets are safe", "Your secrets are safe."),
        ("Talk to Maya", "Talk to Maya."), ("reminders and timers reach you", "So reminders and timers reach you."),
        ("only on while you hold it", "The mic is only on while you hold it."), ("talk to her", "Talk to her."),
        ("Read her chat replies", "Read her chat replies."), ("stop her", "Stop her."), ("bring her back", "Bring her back."),
        ("She never listens", "She never listens."), ("Long-press her", "Long-press her."),
        ("she's on your home screen", "While she's on your home screen."), ("she stays off", "She stays off."),
        ("unresolved {{placeholder}}", "Hi {{user_name}}."),
        ("your chat history stays (no place)", "Your chat history stays private."),
        ("never needs internet", "It never needs internet."), ("never needs internet", "Never needs the internet."),
        ("fully offline", "Fully offline."), ("fully offline", "Works completely offline."),
        ("nothing leaves your phone", "Nothing leaves your phone."), ("nothing leaves your phone", "Nothing ever leaves your device."),
        ("nothing you type is sent", "It then runs on your phone, and nothing you type is sent anywhere."),
        ("nothing you type is sent", "Nothing you type ever leaves your phone."), ("nothing you type is sent", "Nothing you write goes anywhere."),
        ("what you type never leaves", "What you type never leaves the app."), ("what you type never leaves", "What you write is never sent.")]:
    CASES.append((f"{phrase}: {text}", {"docs/SUPPORT-FAQ.md": "# FAQ\n" + text + "\n"}, [], True,
                  rf"docs/SUPPORT-FAQ\.md:2: banned \[{re.escape(phrase)}\]"))
for word, text in [("girlfriend", "Your AI girlfriend."), ("nsfw", "No NSFW."), ("best", "The best app."),
        ("free", "Free to try."), ("cute", "Cute companions."), ("young", "Young characters."),
        ("little companion", "Your little companion.")]:
    CASES.append((f"§1.6 {word} in copy", {"copy": text}, [], True, rf"docs/LISTING\.md:\d+: banned \[§1\.6 {word}\]"))
CASES += [
    ("'runs on your device' and 'works offline' stay allowed (Lead, #126)",
     {"docs/SUPPORT.md": SUPPORT + "Chat runs on your device. The crisis card works offline.\n"}, [], False, r"RESULT: ✅"),
    ("§1.6 word outside the copy passes", {"docs/SUPPORT.md": SUPPORT + "The best way to ask.\n"}, [], False, r"RESULT: ✅"),
    ("ALLOW_AI_CLAIMS=true allows AI claims", {"docs/PRIVACY.md": "On-device AI.\n"}, ["ALLOW_AI_CLAIMS=true"], False, r"RESULT: ✅"),
    ("ALLOW_AI_CLAIMS=true still bans the rest", {"docs/PRIVACY.md": "Booked.\n"}, ["ALLOW_AI_CLAIMS=true"], True, r"\[Booked\]"),
    ("phrase added to the test is enforced (no drift)", {"test": '                phrase("pinky promise"),\n',
     "docs/SAFETY.md": "A pinky promise.\n"}, [], True, r"docs/SAFETY\.md:1: banned \[pinky promise\]"),
    ("unreadable BANNED entry fails", {"test": '                phrase(SOME_CONST),\n'}, [], True, r"can't read .*BANNED"),
    ("missing §1.6 list fails", {"docs/LISTING.md": "# Listing\n"}, [], True, r"can't find the §1\.6"),
    ("KNOWN_PENDING hit is printed and passes", {"docs/SAFETY.md": "Booked.\n", "pending": [("Booked", "docs/SAFETY.md", "Docs")]},
     [], False, r"SAFETY\.md:1: pending \[Booked\].*owner: Docs(?s:.*)RESULT: ✅.*1 pending"),
    ("stale KNOWN_PENDING entry fails", {"pending": [("Booked", "docs/SAFETY.md", "Docs")]}, [], True, r"no longer matches"),
    ("unused quoted marker fails", {"docs/SAFETY.md": "Fine. <!-- en-copy: quoted -->\n"}, [], True, r"SAFETY\.md:1: .*marker.*no banned"),
    # Markdown emphasis is stripped before matching; the report keeps the original line number and text.
    ("emphasis **x** (PRIVACY.md:281 before the fix): original line and text reported",
     {"docs/PRIVACY.md": "# Privacy\n\n- **Optional downloadable voices (\"Piper voice\").** You can choose to download a "
      "natural-sounding voice that runs **on your phone**. Your replies are turned into speech on the device.\n"},
     [], True, r"PRIVACY\.md:3: banned \[runs on your phone\] «runs \*\*on your phone»"),
    ("'runs **on your device**' (PRIVACY.md:281 after the fix) stays allowed",
     {"docs/PRIVACY.md": "# Privacy\nA natural-sounding voice that runs **on your device**.\n"}, [], False, r"RESULT: ✅"),
    ("emphasis __x__", {"docs/SAFETY.md": "Your secrets are __safe__.\n"}, [], True,
     r"SAFETY\.md:1: banned \[Your secrets are safe\] «Your secrets are __safe»"),
    ("emphasis *x*", {"docs/SUPPORT-FAQ.md": "# FAQ\n\nIt *never* needs internet.\n"}, [], True,
     r"SUPPORT-FAQ\.md:3: banned \[never needs internet\] «never\* needs internet»"),
    ("emphasis _x_", {"docs/SUPPORT-FAQ.md": "# FAQ\nNothing _ever_ leaves your device.\n"}, [], True,
     r"SUPPORT-FAQ\.md:2: banned \[nothing leaves your phone\] «Nothing _ever_ leaves your device»"),
    ("emphasis **x**: nothing you type is sent", {"docs/SUPPORT-FAQ.md": "# FAQ\nNothing you type is **sent** anywhere.\n"}, [], True,
     r"SUPPORT-FAQ\.md:2: banned \[nothing you type is sent\] «Nothing you type is \*\*sent»"),
    ("emphasis _x_: what you type never leaves", {"docs/SUPPORT-FAQ.md": "# FAQ\nWhat you type _never_ leaves.\n"}, [], True,
     r"SUPPORT-FAQ\.md:2: banned \[what you type never leaves\] «What you type _never_ leaves»"),
    ("new model_prompt_body wording stays allowed",
     {"docs/SUPPORT.md": SUPPORT + "Your chats are then answered on your phone, not by a server. A chat is shared only if you "
      "choose to send a report, and your voice only if you turn on online speech recognition.\n"}, [], False, r"RESULT: ✅"),
    ("emphasis ***x*** inside a listing copy block, §1.6 word", {"copy": "The ***be***st app."}, [], True,
     r"docs/LISTING\.md:\d+: banned \[§1\.6 best\]"),
    ("bullets, snake_case and a lone * stay as they are (no false hit)",
     {"docs/SUPPORT.md": SUPPORT + "* Fully_offline_mode is a file_name.\n* Item * two, 2 * 3.\n"}, [], False, r"RESULT: ✅"),
]
# --strip-emphasis: exact output. Bullets, intra-word "_" and escaped or spaced "*" stay.
STRIP_CASES = [
    ("runs **on your phone**", "runs on your phone"),
    ("__x__ and *y* and _z_ and ***w***", "x and y and z and w"), ("**a *b* c**", "a b c"), ("*a __b__ c*", "a b c"),
    ("* Bullet, then **bold**", "* Bullet, then bold"), ("  * Bullet *em*", "  * Bullet em"), ("* Item * two", "* Item * two"),
    ("file_names, snake_case and fully_offline_v2", "file_names, snake_case and fully_offline_v2"),
    ("_x_ but not_y_", "x but not_y_"), ("2 * 3 * 4", "2 * 3 * 4"), (r"\*not\* \_this\_", r"\*not\* \_this\_"),
    ("** not closed", "** not closed"),
]

failed = 0
for text, want in STRIP_CASES:
    p = subprocess.run(["bash", script, "--strip-emphasis", text], capture_output=True, text=True)
    got = p.stdout.rstrip("\n")
    ok = p.returncode == 0 and got == want
    failed += not ok
    print(f"{'ok  ' if ok else 'FAIL'} strip-emphasis {text!r} -> {want!r}" + ("" if ok else f", got {got!r} (exit {p.returncode})"))

for name, files, env, want_fail, pattern in CASES:
    tmp = tempfile.mkdtemp(prefix="en-copy-selftest-")
    try:
        def w(rel, t):
            os.makedirs(os.path.dirname(os.path.join(tmp, rel)), exist_ok=True)
            open(os.path.join(tmp, rel), "w", encoding="utf-8").write(t)
        test = REAL_TEST
        if "test" in files:
            anchor = "            listOf(\n                // AI claims"
            assert anchor in test, "self-test: BANNED anchor moved"
            test = test.replace(anchor, "            listOf(\n" + files["test"] + "                // AI claims", 1)
        w(TEST_REL, test)
        w("docs/LISTING.md", LISTING.replace(f"\n{F}\n{F}python", f"\n{files['copy']}\n{F}\n{F}python") if "copy" in files else LISTING)
        w("docs/SUPPORT.md", SUPPORT)
        for rel, t in files.items():
            if rel not in ("copy", "test", "pending"): w(rel, t)
        run = script
        if "pending" in files:  # a temp copy of this script with KNOWN_PENDING filled in
            run = os.path.join(tmp, "check.sh")
            w("check.sh", open(script, encoding="utf-8").read().replace("\nKNOWN_PENDING = []\n", f"\nKNOWN_PENDING = {files['pending']!r}\n", 1))
        e = {k: v for k, v in os.environ.items() if k != "ALLOW_AI_CLAIMS"}
        e.update(x.split("=", 1) for x in env)
        p = subprocess.run(["bash", run, "--root", tmp], capture_output=True, text=True, env=e)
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
n = len(STRIP_CASES) + len(CASES) + 1
if failed:
    print(f"RESULT: ❌ self-test: {failed} of {n} cases failed"); sys.exit(1)
print(f"RESULT: ✅ self-test: {n} of {n} cases behave as expected"); sys.exit(0)
PY
fi
MODE=check; STRIP_TEXT=""
if [[ "${1:-}" == "--root" ]]; then ROOT="$(cd "${2:?--root needs a directory}" && pwd)"; fi
if [[ "${1:-}" == "--strip-emphasis" ]]; then MODE=strip-emphasis; STRIP_TEXT="${2-}"; fi

exec python3 - "$ROOT" "$MODE" "$STRIP_TEXT" <<'PY'
import os, re, sys

root = sys.argv[1]

# Markdown emphasis delimiters, strongest first (same rules as check-fr-copy.sh). A delimiter must touch non-space text on
# its inner side, so "* item" bullets and "2 * 3" never open; "_" also needs no letter/digit outside it (no intra-word "_").
EMPHASIS = [re.compile(r) for r in (
    r"(?<!\\)(\*\*)(?=[^\s*])(?:.+?)(?<=[^\s\\*])(\*\*)",
    r"(?<![\w\\])(__)(?=[^\s_])(?:.+?)(?<=[^\s\\_])(__)(?!\w)",
    r"(?<![\\*])(\*)(?=[^\s*])(?:.+?)(?<=[^\s\\*])(\*)(?!\*)",
    r"(?<![\w\\])(_)(?=[^\s_])(?:.+?)(?<=[^\s\\_])(_)(?!\w)",
)]
def strip_emphasis(s):
    """(text without emphasis delimiters, index of each kept char in s)."""
    idx = list(range(len(s)))
    changed = True
    while changed:
        changed = False
        for rx in EMPHASIS:
            drop = set()
            for m in rx.finditer(s):
                drop.update(range(m.start(1), m.end(1))); drop.update(range(m.start(2), m.end(2)))
            if drop:
                changed = True
                keep = [k for k in range(len(s)) if k not in drop]
                s, idx = "".join(s[k] for k in keep), [idx[k] for k in keep]
    return s, idx

if sys.argv[2] == "strip-emphasis":
    print(strip_emphasis(sys.argv[3])[0]); sys.exit(0)
ALLOW_AI = os.environ.get("ALLOW_AI_CLAIMS", "").lower() == "true"
DOCS = ["docs/LISTING.md", "docs/SUPPORT.md", "docs/SUPPORT-FAQ.md", "docs/PRIVACY.md", "docs/SAFETY.md"]
TEST_REL = "chat/src/test/kotlin/com/kokannadian/companion/chat/compliance/ReleaseCopyCheckTest.kt"
DOC_PLACEHOLDERS = {"app_name", "developer_name", "contact_email", "effective_date", "price", "report_email", "privacy_url"}
MARKER = re.compile(r"<!--\s*en-copy:\s*quoted\s*-->")
# KNOWN_PENDING: (family, file relative to root, owner). Shrink only; an entry that no longer matches fails.
KNOWN_PENDING = []

def fail(msg):
    print(msg); print(f"RESULT: ❌ {msg}"); sys.exit(1)

# ---- phrases from ReleaseCopyCheckTest.BANNED (the single source; nothing is copied here)
try:
    src = open(os.path.join(root, TEST_REL), encoding="utf-8").read()
except OSError:
    fail(f"can't read {TEST_REL} (the BANNED list lives there)")
m = re.search(r"val BANNED: List<Banned> =\s*listOf\((.*?)\n\s{12}\)\n", src, re.S)
if not m: fail(f"can't read the BANNED list in {TEST_REL}")
block = re.sub(r"//[^\n]*", "", m.group(1))
S = r'"((?:[^"\\]|\\.)*)"'
ENTRY = re.compile(r'\bphrase\(\s*' + S + r'\s*(,\s*aiClaim\s*=\s*true\s*)?,?\s*\)'
                   r'|\bBanned\(\s*' + S + r'\s*,\s*Regex\(\s*"""(.*?)"""\s*(,\s*RegexOption\.IGNORE_CASE\s*)?\)\s*(,\s*(?:aiClaim\s*=\s*)?true\s*)?,?\s*\)', re.S)
FAMILIES = {}  # id -> (regex or None for the placeholder rule, ai claim?)
for e in ENTRY.finditer(block):
    if e.group(1) is not None:
        text = re.sub(r"\\(.)", r"\1", e.group(1))
        FAMILIES[text] = (re.compile(r"\b" + re.escape(text) + r"\b", re.I), bool(e.group(2)))
    else:
        rid, rx = re.sub(r"\\(.)", r"\1", e.group(3)), e.group(4)
        FAMILIES[rid] = (None if rx == r"\{\{" else re.compile(rx, re.I if e.group(5) else 0), bool(e.group(6)))
calls = len(re.findall(r"\b(?:phrase|Banned)\(", block))
if calls != len(FAMILIES) or not FAMILIES:
    fail(f"can't read {calls - len(FAMILIES)} of {calls} BANNED entries in {TEST_REL}; teach scripts/check-en-copy.sh the new form")

# ---- §1.6 words from docs/LISTING.md (the list its own check uses)
listing_path = os.path.join(root, "docs/LISTING.md")
listing_text = open(listing_path, encoding="utf-8").read() if os.path.isfile(listing_path) else ""
words = []
for pat in (r"^Banned-word check[^\n]*", r"^\| No youthful framing[^\n]*"):
    line = re.search(pat, listing_text, re.M)
    if line:
        span = line.group(0) if pat.startswith("^Banned") else (re.search(r"Checked for[^\n]*", line.group(0)) or [""])[0]
        for code in re.findall(r"`([^`]+)`", span):
            words += [w.strip() for w in code.split(",") if w.strip() and w.strip() not in words]
if listing_text and not words:
    fail("docs/LISTING.md: can't find the §1.6 banned-word list ('Banned-word check … `…`')")

FENCE_RE = re.compile(r"^ {0,3}(`{3,}|~{3,})\s*(\S*)")
def md_lines(path):
    """(line, text, in a copy block, has marker): tagged fences, HTML comments and inline code removed."""
    out, fence, in_comment = [], None, False
    for n, line in enumerate(open(path, encoding="utf-8").read().split("\n"), 1):
        m = FENCE_RE.match(line)
        if fence:
            if m and m.group(1)[0] == fence[0][0] and len(m.group(1)) >= len(fence[0]) and not m.group(2): fence = None; continue
            if not fence[1]: out.append((n, line, True, False))
            continue
        if m and not in_comment: fence = (m.group(1), m.group(2)); continue
        marker = bool(MARKER.search(line))
        text, buf = line, ""
        while text:
            if in_comment:
                e = text.find("-->")
                if e < 0: text = ""; break
                text, in_comment = text[e + 3:], False
            else:
                s = text.find("<!--")
                if s < 0: buf += text; break
                buf, text, in_comment = buf + text[:s], text[s + 4:], True
        buf = re.sub(r"(`+)(?:(?!\1).)+?\1", lambda m: " " * len(m.group(0)), buf)
        out.append((n, buf, False, marker))
    return out

def hits(text, listing_copy, allow_ai):
    """(family, the matched part of the original text); matched with Markdown emphasis stripped."""
    t, where = strip_emphasis(text)
    out = []
    for fam, (rx, ai) in FAMILIES.items():
        if ai and allow_ai: continue
        if rx is None:
            out += [(fam, p.group(0)) for p in re.finditer(r"\{\{([^}\n]*)\}?\}?", text)
                    if p.group(1) not in DOC_PLACEHOLDERS or not p.group(0).endswith("}}")]
        else:
            f = rx.search(t)
            if f: out.append((fam, text[where[f.start()]:where[f.end() - 1] + 1] if f.end() > f.start() else ""))
    if listing_copy:
        low = t.lower()
        out += [(f"§1.6 {w}", w) for w in words if w.lower() in low]
    return out

files = [d for d in DOCS if os.path.isfile(os.path.join(root, d))]
if not files: print("RESULT: ❌ nothing to check (none of " + ", ".join(DOCS) + ")"); sys.exit(2)

problems, quoted, pending_used, pending_hits = [], [], set(), []
for rel in files:
    is_listing = rel == "docs/LISTING.md"
    for n, text, copy, marker in md_lines(os.path.join(root, rel)):
        found = hits(text, copy and is_listing, ALLOW_AI)
        if marker:
            if not hits(text, False, False):
                problems.append(f"{rel}:{n}: <!-- en-copy: quoted --> marker, but no banned phrase on this line; remove it")
            quoted += [f"{rel}:{n}: quoted on purpose [{f}] «{s}»" for f, s in found]
            continue
        for fam, s in found:
            for i, (pf, pfile, owner) in enumerate(KNOWN_PENDING):
                if pf == fam and pfile == rel:
                    pending_used.add(i); pending_hits.append(f"{rel}:{n}: pending [{fam}] «{s}» (owner: {owner})"); break
            else:
                problems.append(f"{rel}:{n}: banned [{fam}] «{s}»")
for i, (pf, pfile, owner) in enumerate(KNOWN_PENDING):
    if i not in pending_used: problems.append(f"KNOWN_PENDING ({pf}, {pfile}, {owner}) no longer matches; remove it")

for line in quoted + pending_hits + problems: print(line)
ai = "AI claims allowed (ALLOW_AI_CLAIMS=true)" if ALLOW_AI else "AI claims banned"
scope = f"{len(files)} EN docs, {len(FAMILIES)} ReleaseCopyCheckTest phrases + {len(words)} §1.6 words, {ai}"
tail = f"{len(quoted)} quoted, {len(pending_hits)} pending"
if problems:
    print(f"RESULT: ❌ {len(problems)} banned EN phrase(s) ({scope}; {tail})"); sys.exit(1)
print(f"RESULT: ✅ no banned EN phrases ({scope}; {tail})"); sys.exit(0)
PY
