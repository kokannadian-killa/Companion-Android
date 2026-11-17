#!/usr/bin/env python3
"""Build the public static pages in site/ from the docs (Python standard library only).

Pages (sources):
  site/privacy.html  <- docs/PRIVACY.md, Part B only (from its "# " title to the "## Part C" heading)
  site/safety.html   <- docs/SAFETY.md (must match chat/.../compliance/SafetyProtocol.kt word for word)
  site/support.html  <- docs/SUPPORT.md, then docs/SUPPORT-FAQ.md (its headings moved down one level)
  site/index.html    <- links to the three pages

Output is plain HTML with inline CSS: no external fonts, CDNs, scripts, trackers, analytics or cookies, and a
Content-Security-Policy that blocks every external load. Output is deterministic (no dates or hashes), so
scripts/check-site.sh can compare the committed site/ with a fresh build.

Placeholders stay visible unless set with --var: {{app_name}}, {{developer_name}}, {{contact_email}},
{{effective_date}}, {{price}}, and {{report_email}} (shown as "[REPORT_EMAIL — TBD]"). Internal draft notes in the sources
("> " blockquotes and [KO: …], [OPEN …], [FUTURE …], [UNVERIFIED …] style markers) are kept and shown in a marked
"Draft note" style, never silently dropped. Links to the docs these pages are built from (`[text](SAFETY.md)`,
PRIVACY.md, SUPPORT.md, SUPPORT-FAQ.md, any #anchor dropped) become links to their page (`safety.html` ...), so the
sources work as repo paths on GitHub too (scripts/check-doc-links.sh). Links to other docs (`[text](SOME-DOC.md)`)
aren't published, so on the site they show as plain text.

Usage:
  scripts/build-site.py                    write site/ (placeholders kept; this is what's committed)
  scripts/build-site.py --check            build to a temp dir and fail (exit 1) if site/ differs
  scripts/build-site.py --out DIR --var app_name=Name --var contact_email=a@b.example ... [--strict]
                                           a publish build outside the repo; --strict fails while any
                                           placeholder or draft note is left
"""

from __future__ import annotations

import argparse
import difflib
import html
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
DOCS = ROOT / "docs"
SAFETY_KT = ROOT / "chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/SafetyProtocol.kt"
CRISIS_KT = ROOT / "chat/src/main/kotlin/com/kokannadian/companion/chat/safety/CrisisResources.kt"
AGE_GATE_KT = ROOT / "chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AgeGate.kt"

PLACEHOLDERS = ["app_name", "developer_name", "contact_email", "effective_date", "price", "report_email"]
DEFAULT_SHOWN = {"report_email": "[REPORT_EMAIL — TBD]"}
EMAIL_VARS = {"contact_email", "report_email"}
GENERATED = ["index.html", "privacy.html", "safety.html", "support.html"]
# Source doc (docs/NAME.md) -> the page it is published as. Links to these docs become links to the page.
PUBLISHED_SOURCES = {"PRIVACY": "privacy.html", "SAFETY": "safety.html", "SUPPORT": "support.html", "SUPPORT-FAQ": "support.html"}

DRAFT_MARK = re.compile(r"\[(?:KO|OPEN|FUTURE|UNVERIFIED|DECISION|CONSOLE\?|TBD)\b[^\]]*\]")
PLACEHOLDER = re.compile(r"\{\{([a-z_]+)\}\}")

CSS = """
:root{color-scheme:light dark;--fg:#1b1b1b;--bg:#fff;--muted:#555;--link:#0b57d0;--note-bg:#fff4ce;--note-fg:#3d2e00;--ph-bg:#e8eaf6;--ph-fg:#1a237e;--line:#ccc}
@media (prefers-color-scheme:dark){:root{--fg:#eee;--bg:#121212;--muted:#bbb;--link:#8ab4f8;--note-bg:#3d3200;--note-fg:#ffe9a8;--ph-bg:#283046;--ph-fg:#dbe2ff;--line:#444}}
*{box-sizing:border-box}
body{margin:0;font:1rem/1.6 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;color:var(--fg);background:var(--bg)}
a{color:var(--link)}
.skip{position:absolute;left:-999px}.skip:focus{left:1rem;top:1rem;background:var(--bg);padding:.5rem}
header,main,footer{max-width:46rem;margin:0 auto;padding:1rem}
nav ul{list-style:none;margin:0;padding:0;display:flex;flex-wrap:wrap;gap:1rem}
nav a[aria-current=page]{font-weight:700;text-decoration:none}
h1{font-size:1.8rem;line-height:1.25}h2{font-size:1.35rem;margin-top:2rem}
table{border-collapse:collapse;width:100%;display:block;overflow-x:auto}
th,td{border:1px solid var(--line);padding:.4rem .6rem;text-align:left;vertical-align:top}
code{font-family:ui-monospace,monospace;font-size:.95em}
.placeholder{background:var(--ph-bg);color:var(--ph-fg);padding:0 .2em;border-radius:3px;font-family:ui-monospace,monospace;font-size:.95em}
.draft{background:var(--note-bg);color:var(--note-fg);border-left:4px solid currentColor;padding:.5rem .8rem;margin:1rem 0}
mark.draft-inline{background:var(--note-bg);color:var(--note-fg);padding:0 .2em}
footer{color:var(--muted);font-size:.9rem;border-top:1px solid var(--line)}
""".strip()


class SiteError(Exception):
    pass


# ---------------------------------------------------------------- sources

def privacy_part_b() -> str:
    text = (DOCS / "PRIVACY.md").read_text(encoding="utf-8")
    lines = text.split("\n")
    try:
        start_b = next(i for i, l in enumerate(lines) if l.startswith("## Part B"))
        title = next(i for i in range(start_b + 1, len(lines)) if lines[i].startswith("# "))
        end = next(i for i in range(title, len(lines)) if lines[i].startswith("## Part C"))
    except StopIteration:
        raise SiteError("docs/PRIVACY.md: can't find '## Part B', its '# ' title, or '## Part C'") from None
    body = lines[title:end]
    while body and body[-1].strip() in ("", "---"):
        body.pop()
    return "\n".join(body) + "\n"


def kotlin_string_expr(expr: str, consts: dict[str, str], where: str) -> str:
    out, pos = [], 0
    token = re.compile(r'\s*(?:"((?:[^"\\]|\\.)*)"|([A-Za-z_][\w.]*))\s*(\+|$)', re.S)
    while pos < len(expr):
        m = token.match(expr, pos)
        if not m:
            raise SiteError(f"{where}: can't read Kotlin string expression near {expr[pos:pos + 40]!r}")
        if m.group(1) is not None:
            if "${" in m.group(1) or re.search(r"(?<!\\)\$[A-Za-z_]", m.group(1)):
                raise SiteError(f"{where}: string templates aren't supported")
            out.append(re.sub(r"\\(.)", lambda e: {"n": "\n", "t": "\t"}.get(e.group(1), e.group(1)), m.group(1)))
        else:
            name = m.group(2).split(".")[-1]
            if name not in consts:
                raise SiteError(f"{where}: unknown constant {m.group(2)}")
            out.append(consts[name])
        pos = m.end()
    return "".join(out)


def safety_protocol_sections() -> list[tuple[str, str]]:
    consts = {
        m.group(1): kotlin_string_expr(f'"{m.group(2)}"', {}, CRISIS_KT.name)
        for m in re.finditer(r'const val (\w+)\s*=\s*"((?:[^"\\]|\\.)*)"', CRISIS_KT.read_text(encoding="utf-8"))
    }
    # Int constants SafetyProtocol concatenates (AgeGate.ADULT_AGE, Ko's decision #8; docs/store/KO-DECISION-HOOKS.md).
    consts.update(re.findall(r"const val (\w+)\s*=\s*(\d+)\b", AGE_GATE_KT.read_text(encoding="utf-8")))
    src = SAFETY_KT.read_text(encoding="utf-8")
    found = re.findall(r'Section\(\s*"((?:[^"\\]|\\.)*)",\s*(.*?),\s*\)', src, re.S)
    if not found:
        raise SiteError(f"{SAFETY_KT.relative_to(ROOT)}: no Section(...) entries found")
    return [(t, kotlin_string_expr(e.strip(), consts, SAFETY_KT.name)) for t, e in found]


def support_md() -> str:
    """docs/SUPPORT.md, then docs/SUPPORT-FAQ.md with every heading one level down (its "# " title becomes "## ")."""
    support = (DOCS / "SUPPORT.md").read_text(encoding="utf-8").rstrip("\n")
    faq = (DOCS / "SUPPORT-FAQ.md").read_text(encoding="utf-8")
    if not re.search(r"^# ", faq, re.M):
        raise SiteError("docs/SUPPORT-FAQ.md: no '# ' title")
    if re.search(r"^#### ", faq, re.M):
        raise SiteError("docs/SUPPORT-FAQ.md: use headings down to ### only (they move down one level on the site)")
    faq = re.sub(r"^(#{1,3}) ", r"#\1 ", faq, flags=re.M)
    return support + "\n\n---\n\n" + faq


def safety_md() -> str:
    text = (DOCS / "SAFETY.md").read_text(encoding="utf-8")
    md_sections = re.findall(r"^## ([^\n]+)\n\n(.+?)\s*(?=^## |\Z)", text, re.S | re.M)
    md = [(t.strip(), b.strip()) for t, b in md_sections]
    kt = safety_protocol_sections()
    if md != kt:
        diff = "\n".join(
            difflib.unified_diff(
                [f"## {t}\n{b}" for t, b in kt], [f"## {t}\n{b}" for t, b in md],
                "SafetyProtocol.kt", "docs/SAFETY.md", lineterm="",
            )
        )
        raise SiteError("docs/SAFETY.md doesn't match SafetyProtocol.kt word for word (R12):\n" + diff)
    return text


# ---------------------------------------------------------------- markdown -> html

class Renderer:
    def __init__(self, values: dict[str, str]):
        self.values = values
        self.placeholders_left: set[str] = set()
        self.draft_notes = 0

    def inline(self, s: str) -> str:
        # Code spans first, so nothing inside them is touched.
        parts = re.split(r"(`[^`]+`)", s)
        out = []
        for p in parts:
            if p.startswith("`") and p.endswith("`") and len(p) > 1:
                out.append("<code>" + self.placeholders(html.escape(p[1:-1], quote=False)) + "</code>")
                continue
            t = html.escape(p, quote=False)
            t = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", t)
            t = re.sub(r"(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])", r"<em>\1</em>", t)
            # Links to a published page's source doc: link to the page (the repo path works on GitHub, this on the site).
            t = re.sub(r"\[([^\]]+)\]\((PRIVACY|SAFETY|SUPPORT|SUPPORT-FAQ)\.md(?:#[\w-]*)?\)",
                       lambda m: f'<a href="{PUBLISHED_SOURCES[m.group(2)]}">{m.group(1)}</a>', t)
            # Links to repo docs (internal, not on the site): keep the text, drop the link.
            t = re.sub(r"\[([^\]]+)\]\((?!https?://)[\w./-]+\.md(?:#[\w-]*)?\)", r"\1", t)
            t = re.sub(
                r"\[([^\]]+)\]\((https?://[^)\s]+|[\w./#-]+)\)",
                lambda m: f'<a href="{html.escape(m.group(2))}">{m.group(1)}</a>', t,
            )
            t = self.drafts(t)
            if "**" in t:
                raise SiteError(f"unbalanced ** (bold) in: {p.strip()[:80]!r}")
            out.append(self.placeholders(t))
        return "".join(out)

    def drafts(self, t: str) -> str:
        def mark(m):
            self.draft_notes += 1
            return f'<mark class="draft-inline" title="Draft note, not for publishing">{m.group(0)}</mark>'
        return DRAFT_MARK.sub(mark, t)

    def placeholders(self, t: str) -> str:
        def sub(m):
            key = m.group(1)
            if key not in PLACEHOLDERS:
                raise SiteError(f"unknown placeholder {{{{{key}}}}}; add it to PLACEHOLDERS in scripts/build-site.py")
            if key in self.values:
                v = html.escape(self.values[key])
                return f'<a href="mailto:{v}">{v}</a>' if key in EMAIL_VARS else v
            self.placeholders_left.add(key)
            shown = html.escape(DEFAULT_SHOWN.get(key, "{{" + key + "}}"))
            return f'<span class="placeholder">{shown}</span>'
        return PLACEHOLDER.sub(sub, t)

    def plain(self, s: str) -> str:
        """For <title>: no markup."""
        s = re.sub(r"[`*]", "", s)
        return html.escape(PLACEHOLDER.sub(lambda m: self.values.get(m.group(1), DEFAULT_SHOWN.get(m.group(1), m.group(0))), s))

    def block(self, md: str) -> tuple[str, str]:
        md = re.sub(r"<!--.*?-->", "", md, flags=re.S)
        lines = md.split("\n")
        out: list[str] = []
        title = ""
        i = 0
        para: list[str] = []

        def flush():
            if para:
                out.append("<p>" + "<br>\n".join(self.inline(x.strip()) for x in self.joined(para)) + "</p>")
                para.clear()

        while i < len(lines):
            line = lines[i]
            if not line.strip():
                flush(); i += 1; continue
            m = re.match(r"^(#{1,4}) (.+)$", line)
            if m:
                flush()
                level = len(m.group(1))
                if level == 1 and not title:
                    title = m.group(2)
                hid = re.sub(r"[^a-z0-9]+", "-", re.sub(r"\{\{|\}\}", "", m.group(2).lower())).strip("-")
                out.append(f'<h{level} id="{hid}">{self.inline(m.group(2))}</h{level}>')
                i += 1; continue
            if line.strip() == "---":
                flush(); out.append("<hr>"); i += 1; continue
            if line.startswith(">"):
                flush()
                quote = []
                while i < len(lines) and lines[i].startswith(">"):
                    quote.append(lines[i][1:].lstrip()); i += 1
                self.draft_notes += 1
                _, inner = Renderer.block(self._child(), "\n".join(quote))
                out.append('<aside class="draft" role="note" aria-label="Draft note">'
                           '<p><strong>Draft note (internal, not part of the published text):</strong></p>'
                           + inner + "</aside>")
                continue
            if line.startswith("|"):
                flush()
                rows = []
                while i < len(lines) and lines[i].startswith("|"):
                    rows.append(lines[i]); i += 1
                out.append(self.table(rows)); continue
            if re.match(r"^\s*([-*]|\d+\.) ", line):
                flush()
                items = []
                while i < len(lines) and (re.match(r"^\s*([-*]|\d+\.) ", lines[i]) or
                                          (lines[i].startswith("  ") and lines[i].strip())):
                    items.append(lines[i]); i += 1
                out.append(self.list_html(items, 0)); continue
            para.append(line); i += 1
        flush()
        return title, "\n".join(out)

    def _child(self) -> "Renderer":
        # Share counters with the parent.
        return self

    @staticmethod
    def joined(para: list[str]) -> list[str]:
        """Lines ending with two spaces or a bold label line break; others join with a space."""
        out, cur = [], ""
        for x in para:
            cur = (cur + " " + x.strip()) if cur else x.strip()
            if x.endswith("  ") or re.match(r"^\*\*[^*]+:\*\*", x.strip()):
                out.append(cur); cur = ""
        if cur:
            out.append(cur)
        return out

    def list_html(self, lines: list[str], indent: int) -> str:
        ordered = bool(re.match(r"^\s*\d+\. ", lines[0]))
        tag = "ol" if ordered else "ul"
        items: list[list[str]] = []
        for l in lines:
            ind = len(l) - len(l.lstrip(" "))
            if ind == indent and re.match(r"^\s*([-*]|\d+\.) ", l):
                items.append([re.sub(r"^\s*([-*]|\d+\.) ", "", l)])
            elif items:
                items[-1].append(l)
            else:
                raise SiteError(f"bad list indentation: {l!r}")
        out = [f"<{tag}>"]
        for it in items:
            text = [it[0]]
            sub = [x for x in it[1:]]
            k = 0
            while k < len(sub) and not re.match(r"^\s*([-*]|\d+\.) ", sub[k]):
                text.append(sub[k].strip()); k += 1
            inner = self.inline(" ".join(text))
            rest = sub[k:]
            if rest:
                child = len(rest[0]) - len(rest[0].lstrip(" "))
                inner += "\n" + self.list_html(rest, child)
            out.append(f"<li>{inner}</li>")
        out.append(f"</{tag}>")
        return "\n".join(out)

    def table(self, rows: list[str]) -> str:
        def cells(r):
            r = r.strip().strip("|")
            return [c.strip() for c in re.split(r"(?<!\\)\|", r)]
        if len(rows) < 2 or not re.match(r"^\|?\s*:?-{3,}", rows[1]):
            raise SiteError(f"table without a header separator: {rows[0]!r}")
        head = cells(rows[0])
        out = ["<table>", "<thead><tr>" + "".join(f'<th scope="col">{self.inline(c)}</th>' for c in head) + "</tr></thead>", "<tbody>"]
        for r in rows[2:]:
            cs = cells(r)
            out.append("<tr>" + "".join(f"<td>{self.inline(c)}</td>" for c in cs) + "</tr>")
        out += ["</tbody>", "</table>"]
        return "\n".join(out)


# ---------------------------------------------------------------- pages

NAV = [("index.html", "Home"), ("privacy.html", "Privacy policy"), ("safety.html", "Safety protocol"), ("support.html", "Support")]


def page(name: str, title: str, body: str, source: str, r: Renderer, notes: int, left: set[str]) -> str:
    nav = "\n".join(
        f'<li><a href="{href}"{" aria-current=\"page\"" if href == name else ""}>{label}</a></li>' for href, label in NAV
    )
    banner = ""
    if notes or left:
        what = []
        if left:
            what.append(f"{len(left)} placeholder{'s' if len(left) != 1 else ''} ({', '.join(sorted(left))})")
        if notes:
            what.append(f"{notes} internal draft note{'s' if notes != 1 else ''}")
        banner = ('<aside class="draft" role="note" aria-label="Draft page"><p><strong>Draft, not published.</strong> '
                  f"This page still has {' and '.join(what)}. Resolve them before publishing (site/README.md).</p></aside>\n")
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src 'self'; base-uri 'none'; form-action 'none'">
<meta name="referrer" content="no-referrer">
<title>{r.plain(title)}</title>
<!-- Generated by scripts/build-site.py from {source}. Don't edit by hand: change the source and rebuild. -->
<style>
{CSS}
</style>
</head>
<body>
<a class="skip" href="#main">Skip to content</a>
<header>
<nav aria-label="Site">
<ul>
{nav}
</ul>
</nav>
</header>
<main id="main">
{banner}{body}
</main>
<footer>
<p>{r.inline("{{app_name}}")} by {r.inline("{{developer_name}}")}. No cookies, analytics or trackers on this site.</p>
</footer>
</body>
</html>
"""


def render(name: str, source: str, md: str, values: dict[str, str]) -> tuple[str, int, set[str]]:
    r = Renderer(values)
    title, body = r.block(md)
    notes, left = r.draft_notes, set(r.placeholders_left)
    footer_r = Renderer(values)
    footer_r.inline("{{app_name}} {{developer_name}}")
    left |= footer_r.placeholders_left
    return page(name, title or "Untitled", body, source, r, notes, left), notes, left


def build(out: Path, values: dict[str, str]) -> dict[str, tuple[int, set[str]]]:
    sources = {
        "privacy.html": ("docs/PRIVACY.md (Part B)", privacy_part_b()),
        "safety.html": ("docs/SAFETY.md", safety_md()),
        "support.html": ("docs/SUPPORT.md + docs/SUPPORT-FAQ.md", support_md()),
        "index.html": ("scripts/build-site.py", "# {{app_name}}\n\n"
                       "- [Privacy policy](privacy.html)\n- [Safety protocol](safety.html)\n- [Support and contact](support.html)\n"),
    }
    out.mkdir(parents=True, exist_ok=True)
    status = {}
    for name in GENERATED:
        src, md = sources[name]
        text, notes, left = render(name, src, md, values)
        (out / name).write_text(text, encoding="utf-8", newline="\n")
        status[name] = (notes, left)
    return status


def check() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        build(Path(tmp), {})
        bad = []
        for name in GENERATED:
            want = (Path(tmp) / name).read_text(encoding="utf-8")
            have_path = SITE / name
            have = have_path.read_text(encoding="utf-8") if have_path.exists() else ""
            if want != have:
                bad.append(name)
                sys.stdout.writelines(difflib.unified_diff(
                    have.splitlines(True), want.splitlines(True), f"site/{name} (committed)", f"site/{name} (from docs)", n=1))
        extra = sorted(p.name for p in SITE.glob("*.html") if p.name not in GENERATED)
        if extra:
            bad += extra
            print(f"site/ has HTML files the generator doesn't make: {', '.join(extra)}")
        if bad:
            print(f"\nsite/ is out of date ({', '.join(bad)}). Run: python3 scripts/build-site.py")
            return 1
    print(f"site/ matches the docs ({len(GENERATED)} pages).")
    return 0


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--out", type=Path, default=SITE)
    ap.add_argument("--var", action="append", default=[], metavar="KEY=VALUE")
    ap.add_argument("--check", action="store_true", help="fail if the committed site/ differs from a fresh build")
    ap.add_argument("--strict", action="store_true", help="fail while any placeholder or draft note is left")
    a = ap.parse_args(argv)
    try:
        if a.check:
            return check()
        values = {}
        for v in a.var:
            k, sep, val = v.partition("=")
            if not sep or k not in PLACEHOLDERS or not val.strip():
                raise SiteError(f"--var {v!r}: use KEY=VALUE with KEY in {', '.join(PLACEHOLDERS)}")
            values[k] = val.strip()
        if values and a.out.resolve() == SITE.resolve():
            raise SiteError("site/ is always built with placeholders (that's what's committed and checked). "
                            "Use --out DIR for a build with --var values.")
        status = build(a.out, values)
        left = sorted(set().union(*(s[1] for s in status.values())))
        notes = sum(s[0] for s in status.values())
        print(f"Wrote {len(status)} pages to {a.out}. Placeholders left: {', '.join(left) or 'none'}. Draft notes: {notes}.")
        if a.strict and (left or notes):
            print("--strict: not ready to publish.", file=sys.stderr)
            return 1
        return 0
    except SiteError as e:
        print(f"build-site: {e}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
