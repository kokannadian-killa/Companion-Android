# site/: public pages (privacy policy, safety protocol, support)

Generated. **Don't edit the HTML by hand.** Change the source and rebuild:

| Page | Source | Notes |
|---|---|---|
| `privacy.html` | `docs/PRIVACY.md`, **Part B only** (from its `# {{app_name}} Privacy Policy` title to `## Part C`) | The internal audit (Part A) and the Play check (Part C) are never published |
| `safety.html` | `docs/SAFETY.md` | STORE.md §6.3 R12. Must match `chat/.../compliance/SafetyProtocol.kt` word for word: the generator refuses to build otherwise, and `StoreComplianceTest` R12 and `PublicSiteTest` check it in Gradle |
| `support.html` | `docs/SUPPORT.md`, then `docs/SUPPORT-FAQ.md` (headings moved down one level) | Contact, how to report, crisis pointer, data deletion; then the user FAQ. The FAQ's crisis-lines quote must match SAFETY.md, and `PublicSiteTest` checks it |
| `index.html` | `scripts/build-site.py` | Links to the three pages |

## Build and check

```sh
python3 scripts/build-site.py          # rewrite site/ from the docs (Python 3 standard library only)
scripts/check-site.sh                  # fail if site/ differs from a fresh build (also run by scripts/verify.sh and CI)
```

Commit the docs change and the rebuilt `site/` together. `check-site.sh` builds into a temporary folder and diffs it
against the committed files, so a docs edit without a rebuild (or a hand edit of the HTML) fails `verify.sh` and CI.

The pages are plain HTML with inline CSS. There are no external fonts, CDNs, scripts, trackers, analytics or cookies,
and each page sets `Content-Security-Policy: default-src 'none'` (inline styles only). They work in light and dark mode,
have a skip link, one `h1`, `lang="en"`, and table headers with `scope`.

## Placeholders and draft notes

`site/` is always committed **with placeholders**, shown highlighted: `{{app_name}}`, `{{developer_name}}`,
`{{contact_email}}`, `{{effective_date}}`, `{{price}}` (FAQ), and `{{report_email}}` (shown as **[REPORT_EMAIL — TBD]**). Ko decides the
values; none are in the repo. REPORTING.md §11 decision 1: the report address must be the same as the Play contact
email, and the app's `report_email` string resource must be set to the same value.

Internal notes in the sources (`> ` blockquotes such as the age **CONFLICT** note in Privacy §7, and markers like
`[KO: …]`, `[KO DECISION: …]`, `[OPEN for Ko: …]`, `[FUTURE – …]`) are shown in a yellow "Draft note" style and counted in a banner at the
top of the page. They are not removed automatically: each must be resolved in the docs before publishing.

For a publish build, write **outside** `site/` and fail while anything is left:

```sh
python3 scripts/build-site.py --out /tmp/public-site --strict \
  --var app_name="…" --var developer_name="…" --var contact_email="…" \
  --var report_email="…" --var effective_date="…"
```

The generator refuses `--var` values when the output is `site/`, so the committed files stay the checked ones.

## Where it could be hosted (Ko chooses; nothing is set up)

Options from [LISTING.md §3](../docs/LISTING.md). Play needs a public, non-geofenced HTML URL, not a PDF:

- **A. GitHub Pages from a separate public repo** (LISTING's recommendation). Copy the files from a `--strict` publish
  build into that repo and turn on Pages. The code repo stays private.
- **B. A domain Ko owns**, later pointed at A as a custom domain.
- **C. Google Sites** (paste the text) if Ko doesn't want a public GitHub repo.

Not done here on purpose: no GitHub Pages, no CNAME, no domain, nothing published. After hosting, use the privacy
URL in the release build (`-PprivacyPolicyUrl=https://…`) and in Play Console. Publish the safety page on the same
host (R12).
