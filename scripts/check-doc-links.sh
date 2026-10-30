#!/usr/bin/env bash
# Doc links gate: every relative Markdown link in docs/ (recursive, including docs/fr) and README.md must resolve.
# Fails, with file:line, on:
#   - a link whose target file or directory doesn't exist ("[x](PLAN.md)", "[x](../app/build.gradle.kts)", "[x](/README.md)"
#     where a leading "/" means the repo root, as on GitHub);
#   - a "#anchor" that matches no heading in the target .md file (or in the same file for "[x](#anchor)").
# Anchors use GitHub's heading slugs: the heading's text (link text kept, code kept without backticks, HTML tags dropped)
# lower-cased; every character that isn't a letter, digit, "_", "-" or space removed; each space turned into "-";
# a repeated slug gets "-1", "-2", ... in order. Explicit <a id="x"> / <a name="x"> anchors also count. Matching ignores
# case (GitHub's page script does too) and percent-escapes are decoded.
# Checked: inline links and images "[t](target)" / "[t](<target> "title")" and reference definitions "[t]: target".
# Skipped on purpose: http:, https:, mailto: and tel: links (and any other "scheme:" link); anything inside fenced code
# (``` or ~~~), inline code spans and HTML comments (none of them is rendered as a link); anchors into non-.md files
# (GitHub's #L10 line anchors etc.).
# Needs only python3. Usage:
#   scripts/check-doc-links.sh [--root DIR]   check DIR (defaults to the repo root)
#   scripts/check-doc-links.sh --self-test    run temp fixtures with good and bad links and anchors and assert each one
#                                              passes or fails as it should, then assert the real tree passes
# Output: one "file:line: ..." per problem, then "RESULT: <markdown cell>".
# Exit: 0 = all links resolve, 1 = broken links, 2 = nothing to check (no docs/ and no README.md).
set -uo pipefail
SELF="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/$(basename "${BASH_SOURCE[0]}")"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ "${1:-}" == "--self-test" ]]; then
  exec python3 - "$SELF" "$ROOT" <<'PY'
import os, re, shutil, subprocess, sys, tempfile

script, root = sys.argv[1], sys.argv[2]

TARGET = """# Target doc

## 1. Setup (read first)
## Café & crème – “quoted” §2
## `code` and [link](http://x.example) heading
## Repeat
## Repeat
### C10/C11: price & ID
<a id="custom-anchor"></a>
<a name="named-anchor"></a>
```
## Not a heading (in a fence)
```
"""
GOOD = """# Probe
[a](target.md) [b](target.md#1-setup-read-first) [c](target.md#café--crème--quoted-2)
[d](target.md#code-and-link-heading) [e](target.md#repeat) [f](target.md#repeat-1) [g](target.md#c10c11-price--id)
[h](target.md#custom-anchor) [i](target.md#named-anchor) [j](#probe) [k](#local-two) [l](sub/) [m](sub/deep.md#deep)
[n](../README.md#readme-title) [o](/README.md) [p](<target.md#Repeat> "title") [q](target.md#1-SETUP-read-first)
![img](sub/pic.png) [r](https://example.com/missing.md#nope) [s](mailto:a@b.example) [t](tel:+15550100)
[ref]: target.md#repeat
## Local two
"""
FR_GOOD = "[up](../target.md#repeat) [readme](../../README.md)\n"
# name, extra probe text (appended to docs/probe.md) or a (relpath, text) pair, expect exit 1?, expected output regex
CASES = [
    ("good links and anchors pass", None, False, r"RESULT: ✅"),
    ("missing file", "[x](nope.md)\n", True, r"docs/probe\.md:\d+: .*nope\.md.*doesn't exist"),
    ("missing directory", "[x](nodir/)\n", True, r"docs/probe\.md:\d+: .*nodir/.*doesn't exist"),
    ("bad anchor in another file", "\n\n[x](target.md#no-such-heading)\n", True,
     r"docs/probe\.md:11: .*target\.md#no-such-heading.*no heading"),
    ("bad same-file anchor", "[x](#nowhere)\n", True, r"docs/probe\.md:\d+: .*#nowhere.*no heading"),
    ("third duplicate suffix doesn't exist", "[x](target.md#repeat-2)\n", True, r"#repeat-2.*no heading"),
    ("heading inside a fence isn't an anchor", "[x](target.md#not-a-heading-in-a-fence)\n", True, r"no heading"),
    ("bad link in docs/fr", ("docs/fr/bad.md", "[x](../TARGET.md)\n"), True, r"docs/fr/bad\.md:1: .*doesn't exist"),
    ("bad link in README.md", ("README.md", "# README title\n\n[x](docs/missing.md)\n"), True,
     r"README\.md:3: .*docs/missing\.md.*doesn't exist"),
    ("bad reference definition", "[ref2]: gone.md\n", True, r"gone\.md.*doesn't exist"),
    ("link in a code fence is skipped", "```\n[x](nope.md)\n```\n", False, r"RESULT: ✅"),
    ("link in inline code is skipped", "Use `[x](nope.md)` like this.\n", False, r"RESULT: ✅"),
    ("link in an HTML comment is skipped", "<!-- [x](nope.md) -->\n", False, r"RESULT: ✅"),
]

failed = 0
for name, probe, want_fail, pattern in CASES:
    tmp = tempfile.mkdtemp(prefix="doc-links-selftest-")
    try:
        os.makedirs(os.path.join(tmp, "docs", "sub")); os.makedirs(os.path.join(tmp, "docs", "fr"))
        w = lambda rel, t: open(os.path.join(tmp, rel), "w", encoding="utf-8").write(t)
        w("README.md", "# README title\n\n[docs](docs/target.md#repeat)\n")
        w("docs/target.md", TARGET)
        w("docs/sub/deep.md", "# Deep\n")
        w("docs/sub/pic.png", "")
        w("docs/fr/good.md", FR_GOOD)
        body = GOOD
        if isinstance(probe, tuple): w(probe[0], probe[1])
        elif probe: body += probe
        w("docs/probe.md", body)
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
import os, re, sys
from urllib.parse import unquote

root = sys.argv[1]
SKIP_DIRS = {".git", "build", ".verify-build", ".gradle", "node_modules"}

files = []
if os.path.isfile(os.path.join(root, "README.md")): files.append("README.md")
for dirpath, dirnames, filenames in os.walk(os.path.join(root, "docs")):
    dirnames[:] = sorted(d for d in dirnames if d not in SKIP_DIRS)
    files += sorted(os.path.relpath(os.path.join(dirpath, f), root) for f in filenames if f.endswith(".md"))
if not files:
    print("RESULT: ❌ nothing to check (no docs/ and no README.md)"); sys.exit(2)

FENCE_RE = re.compile(r"^ {0,3}(`{3,}|~{3,})")

def rendered_lines(path):
    """(line number, text) for lines outside fenced code, with HTML comments and inline code blanked out."""
    out, fence, in_comment = [], None, False
    for n, line in enumerate(open(path, encoding="utf-8").read().split("\n"), 1):
        m = FENCE_RE.match(line)
        if fence:
            if m and m.group(1)[0] == fence[0] and len(m.group(1)) >= len(fence): fence = None
            continue
        if m and not in_comment:
            fence = m.group(1); continue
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
        # Inline code spans (any run of backticks, closed by the same run) render as text, not links.
        buf = re.sub(r"(`+)(?:(?!\1).)+?\1", lambda m: " " * len(m.group(0)), buf)
        out.append((n, buf))
    return out

def slugify(text):
    t = re.sub(r"!?\[([^\]]*)\]\([^)]*\)", r"\1", text)   # links and images: keep the text
    t = re.sub(r"<[^>]+>", "", t)                          # inline HTML
    t = t.replace("`", "").strip().lower()
    t = re.sub(r"[^\w\- ]", "", t)                         # \w is Unicode-aware: letters, digits, _
    return t.replace(" ", "-")

anchor_cache = {}
def anchors(path):
    if path in anchor_cache: return anchor_cache[path]
    found, seen = set(), {}
    fence = None
    for line in open(path, encoding="utf-8").read().split("\n"):
        m = FENCE_RE.match(line)
        if fence:
            if m and m.group(1)[0] == fence[0] and len(m.group(1)) >= len(fence): fence = None
            continue
        if m: fence = m.group(1); continue
        h = re.match(r"^ {0,3}#{1,6}[ \t]+(.*?)(?:[ \t]+#+)?[ \t]*$", line)
        if h:
            s = slugify(h.group(1)); k = seen.get(s, 0); seen[s] = k + 1
            found.add(s if k == 0 else f"{s}-{k}")
        for a in re.finditer(r"<a\s[^>]*\b(?:id|name)\s*=\s*[\"']([^\"']+)[\"']", line, re.I):
            found.add(a.group(1))
    anchor_cache[path] = {a.lower() for a in found}
    return anchor_cache[path]

INLINE_RE = re.compile(r"!?\[(?:[^\[\]]|\[[^\]]*\])*\]\(\s*(<[^>]*>|[^)\s]+)(?:\s+(?:\"[^\"]*\"|'[^']*'))?\s*\)")
REFDEF_RE = re.compile(r"^ {0,3}\[[^\]]+\]:\s*(<[^>]*>|\S+)")
SCHEME_RE = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")

problems, checked = [], 0
for rel in files:
    path = os.path.join(root, rel)
    for n, line in rendered_lines(path):
        targets = [m.group(1) for m in INLINE_RE.finditer(line)]
        r = REFDEF_RE.match(line)
        if r: targets.append(r.group(1))
        for raw in targets:
            t = raw[1:-1] if raw.startswith("<") and raw.endswith(">") else raw
            if not t or SCHEME_RE.match(t) or t.startswith("//"): continue   # http:, https:, mailto:, tel:, ...
            checked += 1
            target, _, frag = t.partition("#")
            target = unquote(target.split("?", 1)[0])
            if target == "":
                dest = path
            elif target.startswith("/"):
                dest = os.path.normpath(os.path.join(root, target.lstrip("/")))
            else:
                dest = os.path.normpath(os.path.join(os.path.dirname(path), target))
            if not os.path.exists(dest):
                problems.append(f"{rel}:{n}: ({raw}) target {os.path.relpath(dest, root)} doesn't exist"); continue
            if frag and dest.endswith(".md") and os.path.isfile(dest):
                if unquote(frag).lower() not in anchors(dest):
                    problems.append(f"{rel}:{n}: ({raw}) no heading or <a id> in {os.path.relpath(dest, root)} "
                                    f"has the slug #{frag}")

for p in problems: print(p)
if problems:
    print(f"RESULT: ❌ {len(problems)} broken doc links (see scripts/check-doc-links.sh output)"); sys.exit(1)
print(f"RESULT: ✅ {checked} relative doc links in {len(files)} files, all resolve (files and #anchors)")
PY
