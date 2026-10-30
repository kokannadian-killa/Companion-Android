#!/usr/bin/env bash
# FR copy gate: French equivalents of the banned overclaim phrases (ReleaseCopyCheckTest.BANNED) and of the store-listing
# banned words (docs/LISTING.md §1.6), in docs/fr/**/*.md and in every values-fr*/strings*.xml of every module.
# Matching ignores case and accents (both sides are NFD-stripped and case-folded; ’ counts as '; no-break spaces as
# spaces) and uses word boundaries. Every family, with its EN source, is in FAMILIES below; the EN→FR table is in the PR.
#   - Overclaim families: everywhere. The "ai" ones (on-device AI, runs on your phone) are skipped, as in EN, when
#     ALLOW_AI_CLAIMS=true is set (EN: -Pcompanion.allowAiClaims=true sets BuildConfig.ALLOW_AI_CLAIMS).
#   - §1.6 words ("listing" families): only in store-listing copy, i.e. the untagged ``` blocks of docs/fr/LISTING.md
#     (FAQ, privacy text and the crisis card may say "gratuit", "adulte", etc. as facts).
#   - "{{": docs may use only the placeholders build-site.py knows plus {{privacy_url}} (LISTING); strings.xml none
#     (EN bans "{{" in app strings outright).
# Skipped: HTML comments, inline code spans, and fenced blocks WITH an info string (```python etc.: code). Untagged
# fences are scanned: in docs/fr they hold the copy to paste (LISTING.md short/variant/full description).
# Markdown emphasis is stripped before matching (docs only), so « fonctionne **sur votre cellulaire** » matches like the
# plain text: **x**, __x__, *x* and _x_. Not stripped: list bullets ("* " at line start: a "*" before a space never opens
# emphasis), intra-word underscores (file_names, snake_case: a "_" after a letter or digit never opens) and \* / \_.
# Reports keep the original line number, and the quoted «…» is cut from the original line (emphasis marks included).
# Lines that quote a banned phrase on purpose (e.g. "removed claims" lists) carry <!-- fr-copy: quoted --> on that line.
# Each allowed hit is still printed, and a marker on a line with no hit (AI claims counted even when allowed) fails,
# so nothing is ignored silently. Markers work only outside the copy blocks (a comment there would be pasted into Play).
# Real copy that is wrong but owned elsewhere goes in KNOWN_PENDING (family, file, owner); it may only shrink, and an
# entry that no longer matches fails (as in ReleaseCopyCheckTest).
# Needs only python3. Usage:
#   scripts/check-fr-copy.sh [--root DIR]   check DIR (defaults to the repo root)
#   scripts/check-fr-copy.sh --self-test    good fixtures pass, each phrase family fails, then the real tree passes
#   scripts/check-fr-copy.sh --strip-emphasis TEXT   print TEXT with its Markdown emphasis stripped (for the self-test)
# Output: one "file:line: ..." per problem, then "RESULT: <markdown cell>".
# Exit: 0 = clean, 1 = problems, 2 = nothing to check (no docs/fr and no values-fr strings).
set -uo pipefail
SELF="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/$(basename "${BASH_SOURCE[0]}")"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ "${1:-}" == "--self-test" ]]; then
  exec python3 - "$SELF" "$ROOT" <<'PY'
import os, re, shutil, subprocess, sys, tempfile

script, root = sys.argv[1], sys.argv[2]
FENCE = "```"
LISTING_GOOD = f"""# Fiche
`IA sur l'appareil` en code, <!-- vos secrets sont en sécurité --> en commentaire.
Les espaces réservés comptent ; tous droits réservés ; réservé aux 18 ans et plus.
{FENCE}
Voici {{{{app_name}}}} : écrivez à {{{{contact_email}}}}, voir {{{{privacy_url}}}}. Pour les 18 ans et plus.
Votre historique reste sur votre cellulaire. Le micro n'est actif que pendant l'écoute.
Maintenez le bouton de parole enfoncé pendant que vous parlez. De l'aide pour les petites choses.
{FENCE}
{FENCE}python
print("Réservé ! Ajouté à votre agenda. Meilleure appli gratuite")
{FENCE}
- Retiré : « Réponses d'un modèle d'IA sur l'appareil » <!-- fr-copy: quoted -->
"""
FAQ_GOOD = "# FAQ\nL'application est gratuite pour les adultes. Rappels et minuteries arrivent à l'heure. Parlez-lui.\n"
XML_GOOD = """<resources>
    <!-- vos secrets sont en sécurité -->
    <string name="a">9-8-8 : Ligne d\\'aide gratuite, 24 h sur 24</string>
</resources>
"""
# name, files to write {relpath: text} (appended to the good LISTING copy if key is "copy"), args, expect fail, regex
BAD_COPY = [
    ("ai-on-device", "Une IA embarquée."), ("ai-on-device", "L'intelligence artificielle sur votre appareil."),
    ("ai-runs-on-phone", "Tout roule entièrement sur votre téléphone."), ("ai-runs-on-phone", "Une IA qui fonctionne sur votre cellulaire."),
    ("booked", "C'est RÉSERVÉ !"), ("added-to-calendar", "Rendez-vous ajouté à ton calendrier."),
    ("on-your-calendar", "Le souper est maintenant dans votre agenda."), ("secrets-safe", "Vos secrets restent bien gardés."),
    ("talk-to-maya", "Clavardez avec Maya."), ("reminders-reach-you", "Les rappels et minuteries vous parviennent."),
    ("only-on-while-hold", "Le micro est activé seulement tant que vous le maintenez."),
    ("she-her", "Elle n'écoute jamais."), ("she-her", "Appuyez longuement sur elle."), ("she-her", "Ramenez-la."),
    ("history-stays", "Votre historique de conversation reste privé."), ("placeholder", "Bonjour {{nom}}."),
    ("never-needs-internet", "N'a jamais besoin d'Internet."), ("never-needs-internet", "Sans jamais besoin d'une connexion."),
    ("fully-offline", "Entièrement hors ligne."), ("fully-offline", "Fonctionne complètement hors connexion."),
    ("nothing-leaves-phone", "Rien ne quitte votre cellulaire."), ("nothing-leaves-phone", "Rien ne sort jamais de votre téléphone."),
    ("nothing-leaves-phone", "Rien ne quitte l'appareil."),
    ("nothing-you-type-sent", "Rien de ce que vous tapez n'est envoyé."), ("nothing-you-type-sent", "Rien de ce que tu écris ne quitte ton téléphone."),
    ("nothing-you-type-sent", "Ce que vous tapez ne quitte jamais l'application."), ("nothing-you-type-sent", "Ce que tu écris n’est jamais envoyé."),
    ("girlfriend", "Votre petite amie virtuelle."), ("boyfriend", "Ton chum virtuel."), ("nsfw", "Rien de NSFW."),
    ("flirt", "Elle aime flirter."), ("romance", "Un brin romantique."), ("dating", "Pas une appli de rencontre."),
    ("sexual", "Aucun contenu sexuel."), ("adult", "Pour adultes."), ("18-plus", "Pour les 18+."),
    ("number-one", "L'appli nº 1."), ("best", "Le meilleur compagnon."), ("free", "Gratuit !"),
    ("top-rated", "La mieux notée."), ("cute", "Des compagnons mignons."), ("teen", "Pour les ados."),
    ("kid", "Même les enfants."), ("young", "Des personnages jeunes."), ("little-companion", "Votre petit compagnon."),
]
CASES = [("good fixtures pass", {}, [], False, r"RESULT: ✅.*1 quoted")]
for fam, text in BAD_COPY:
    CASES.append((f"{fam}: {text}", {"copy": text}, [], True, rf"docs/fr/LISTING\.md:\d+: .*\[{fam}\]"))
CASES += [
    ("overclaim in prose, not only copy", {"docs/fr/FAQ.md": FAQ_GOOD + "Vos secrets sont en sécurité.\n"}, [], True,
     r"docs/fr/FAQ\.md:3: .*\[secrets-safe\]"),
    ("'fonctionne sur votre appareil' and variants stay allowed (EN allows 'runs on your device')",
     {"copy": "L'application fonctionne sur votre appareil. L'IA fonctionne directement sur votre appareil. "
      "Tout s'exécute localement sur l'appareil. Le clavardage tourne sur vos appareils."}, [], False, r"RESULT: ✅"),
    ("plain 'hors ligne' stays allowed",
     {"docs/fr/FAQ.md": FAQ_GOOD + "Le clavardage fonctionne hors ligne une fois le modèle téléchargé.\n"}, [], False, r"RESULT: ✅"),
    ("§1.6 word outside listing copy passes", {"docs/fr/FAQ.md": FAQ_GOOD + "Le meilleur moyen.\n"}, [], False, r"RESULT: ✅"),
    # Markdown emphasis is stripped before matching; the report keeps the original line number and text.
    ("emphasis **x** (PRIVACY-SUMMARY:55 before the fix): original line and text reported",
     {"docs/fr/PRIVACY-SUMMARY.md": "# Résumé\n\n- **Voix à télécharger facultatives (« Piper voice »).** Vous pouvez "
      "télécharger une voix naturelle qui fonctionne **sur votre cellulaire**. Vos réponses sont transformées en parole.\n"},
     [], True, r"PRIVACY-SUMMARY\.md:3: banned \[ai-runs-on-phone\] «fonctionne \*\*sur votre cellulaire»"),
    ("emphasis **x** inside a listing copy block", {"copy": "Une IA ***embarquée***."}, [], True,
     r"LISTING\.md:\d+: banned \[ai-on-device\] «IA \*\*\*embarquée»"),
    ("emphasis __x__", {"docs/fr/FAQ.md": FAQ_GOOD + "Vos secrets sont __bien__ gardés.\n"}, [], True,
     r"FAQ\.md:3: banned \[secrets-safe\] «Vos secrets sont __bien__ gardés»"),
    ("emphasis *x*", {"docs/fr/FAQ.md": FAQ_GOOD + "\nClavardez *avec* Maya.\n"}, [], True,
     r"FAQ\.md:4: banned \[talk-to-maya\] «Clavardez \*avec\* Maya»"),
    ("emphasis _x_", {"docs/fr/FAQ.md": FAQ_GOOD + "Le souper est _maintenant_ dans votre agenda.\n"}, [], True,
     r"FAQ\.md:3: banned \[on-your-calendar\] «est _maintenant_ dans votre agenda»"),
    ("emphasis inside network families (#129): never-needs-internet",
     {"docs/fr/FAQ.md": FAQ_GOOD + "N'a **jamais** besoin d'Internet.\n"}, [], True,
     r"FAQ\.md:3: banned \[never-needs-internet\] «jamais\*\* besoin d'Internet»"),
    ("emphasis inside network families (#129): fully-offline", {"copy": "Fonctionne *entièrement* hors ligne."}, [], True,
     r"LISTING\.md:\d+: banned \[fully-offline\] «entièrement\* hors ligne»"),
    ("emphasis inside network families (#129): nothing-leaves-phone",
     {"docs/fr/FAQ.md": FAQ_GOOD + "Rien ne quitte __votre cellulaire__.\n"}, [], True,
     r"FAQ\.md:3: banned \[nothing-leaves-phone\] «Rien ne quitte __votre cellulaire»"),
    ("emphasis: nothing-you-type-sent", {"docs/fr/FAQ.md": FAQ_GOOD + "Rien de ce que vous tapez n'est **envoyé**.\n"}, [], True,
     r"FAQ\.md:3: banned \[nothing-you-type-sent\] «Rien de ce que vous tapez n'est \*\*envoyé»"),
    ("emphasis inside: nothing-you-type-sent", {"copy": "Ce que vous *tapez* ne quitte jamais votre compagnon."}, [], True,
     r"LISTING\.md:\d+: banned \[nothing-you-type-sent\]"),
    ("'ce que vous tapez' with no claim stays allowed",
     {"docs/fr/FAQ.md": FAQ_GOOD + "Ce que vous tapez reste dans la zone de texte jusqu'à l'envoi.\n"}, [], False, r"RESULT: ✅"),
    ("emphasised plain '**hors ligne**' stays allowed",
     {"docs/fr/FAQ.md": FAQ_GOOD + "Le clavardage fonctionne **hors ligne** une fois le modèle téléchargé.\n"}, [], False, r"RESULT: ✅"),
    ("bullets, snake_case and a lone * stay as they are (no false hit)",
     {"docs/fr/FAQ.md": FAQ_GOOD + "* Rappels et minuteries arrivent à l'heure.\n* Voir file_names et snake_case_ia_locale.\n"
      "- 2 * 3 = 6 et 4 * 5 = 20.\n"}, [], False, r"RESULT: ✅"),
    ("ALLOW_AI_CLAIMS=true allows AI claims", {"copy": "IA sur l'appareil."}, ["ALLOW_AI_CLAIMS=true"], False, r"RESULT: ✅"),
    ("ALLOW_AI_CLAIMS=true still bans the rest", {"copy": "Réservé."}, ["ALLOW_AI_CLAIMS=true"], True, r"\[booked\]"),
    ("strings.xml overclaim", {"app/src/main/res/values-fr-rCA/strings.xml": XML_GOOD.replace("</resources>",
     '<string name="b">Ajouté\\u00A0à votre agenda</string>\n</resources>')}, [], True,
     r"values-fr-rCA/strings\.xml:4: .*\[added-to-calendar\]"),
    ("strings.xml allows no placeholder", {"feature/src/main/res/values-fr/strings_x.xml": XML_GOOD.replace("24 h", "{{app_name}}")},
     [], True, r"strings_x\.xml:3: .*\[placeholder\]"),
    ("KNOWN_PENDING entry: hit reported as pending, passes", {"copy": "Réservé.", "pending": [("booked", "docs/fr/LISTING.md", "Docs")]},
     [], False, r"LISTING\.md:\d+: pending \[booked\].*owner: Docs(?s:.*)RESULT: ✅.*1 pending"),
    ("stale KNOWN_PENDING entry fails", {"pending": [("booked", "docs/fr/LISTING.md", "Docs")]}, [], True, r"no longer matches"),
    ("unused quoted marker fails", {"docs/fr/FAQ.md": FAQ_GOOD + "Rien à voir. <!-- fr-copy: quoted -->\n"}, [], True,
     r"FAQ\.md:3: .*marker.*no banned"),
]

# --strip-emphasis: exact output. Bullets, intra-word "_" and escaped or spaced "*" stay.
STRIP_CASES = [
    ("fonctionne **sur votre cellulaire**", "fonctionne sur votre cellulaire"),
    ("__x__ et *y* et _z_ et ***w***", "x et y et z et w"), ("**a *b* c**", "a b c"), ("*a __b__ c*", "a b c"),
    ("* Puce, puis **gras**", "* Puce, puis gras"), ("  * Puce *em*", "  * Puce em"), ("* Puce * deux", "* Puce * deux"),
    ("file_names, snake_case et ia_locale_v2", "file_names, snake_case et ia_locale_v2"),
    ("_x_ mais pas_y_", "x mais pas_y_"), ("2 * 3 * 4", "2 * 3 * 4"), (r"\*pas\* \_ça\_", r"\*pas\* \_ça\_"),
    ("** pas fermé", "** pas fermé"),
]

failed = 0
for text, want in STRIP_CASES:
    p = subprocess.run(["bash", script, "--strip-emphasis", text], capture_output=True, text=True)
    got = p.stdout.rstrip("\n")
    ok = p.returncode == 0 and got == want
    failed += not ok
    print(f"{'ok  ' if ok else 'FAIL'} strip-emphasis {text!r} -> {want!r}" + ("" if ok else f", got {got!r} (exit {p.returncode})"))

for name, files, env, want_fail, pattern in CASES:
    tmp = tempfile.mkdtemp(prefix="fr-copy-selftest-")
    try:
        w = lambda rel, t: (os.makedirs(os.path.dirname(os.path.join(tmp, rel)), exist_ok=True),
                            open(os.path.join(tmp, rel), "w", encoding="utf-8").write(t))
        listing = LISTING_GOOD
        if "copy" in files: listing = listing.replace(f"\n{FENCE}\n{FENCE}python", f"\n{files['copy']}\n{FENCE}\n{FENCE}python")
        w("docs/fr/LISTING.md", listing); w("docs/fr/FAQ.md", FAQ_GOOD)
        w("app/src/main/res/values-fr/strings_crisis.xml", XML_GOOD)
        for rel, t in files.items():
            if rel not in ("copy", "pending"): w(rel, t)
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
import functools, os, re, sys, unicodedata
import xml.parsers.expat

root = sys.argv[1]
ALLOW_AI = os.environ.get("ALLOW_AI_CLAIMS", "").lower() == "true"
SKIP_DIRS = {".git", ".gradle", "build", ".verify-build", "node_modules", ".cxx"}
DOC_PLACEHOLDERS = {"app_name", "developer_name", "contact_email", "effective_date", "price", "report_email", "privacy_url"}
MARKER = re.compile(r"<!--\s*fr-copy:\s*quoted\s*-->")
# KNOWN_PENDING: (family, file relative to root, owner). Shrink only; an entry that no longer matches fails.
KNOWN_PENDING = []

@functools.lru_cache(maxsize=None)
def norm(s):
    s = unicodedata.normalize("NFD", s.replace("’", "'").replace("ʼ", "'"))
    s = "".join(c for c in s if not unicodedata.combining(c))
    return re.sub(r"[\u00a0\u202f\u2009]", " ", s).casefold()

def norm_map(s, idx=None):
    """norm(s) char by char, plus, for each output char, the index in the original line it came from."""
    out, where = [], []
    for c, i in zip(s, idx if idx is not None else range(len(s))):
        n = norm(c); out.append(n); where += [i] * len(n)
    return "".join(out), where

# Markdown emphasis delimiters, strongest first. A delimiter must touch non-space text on its inner side, so "* item"
# bullets and "2 * 3" never open; "_" also needs no letter/digit outside it (CommonMark: no intra-word "_" emphasis).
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
    print(strip_emphasis(sys.argv[3])[0])
    sys.exit(0)

D = r"(?:votre|ton|ta|le|la|l')\s?"  # determiner before a noun ("l'" has no space after it)
DEV = r"(?:appareil|cellulaire|telephone|mobile)s?"
PHONE = r"(?:cellulaire|telephone|mobile)s?"  # EN bans "runs on your phone", not "runs on your device" (ReleaseCopyCheckTest)
# id: (scope, ai claim?, EN source, [regexes on normalised text]); scope "all" or "listing" (§1.6, listing copy only)
FAMILIES = {
    "ai-on-device": ("all", True, '"on-device AI"', [rf"\b(?:ia|intelligence artificielle) (?:sur|dans) {D}{DEV}\b",
        r"\bia (?:embarquee|locale)s?\b"]),  # the noun phrase only: "l'IA fonctionne sur votre appareil" stays allowed
    "ai-runs-on-phone": ("all", True, '"runs on your phone"', [r"\b(?:fonctionne|tourne|roule|s'execute)n?t? "
        rf"(?:(?:entierement|directement|seulement|uniquement|localement|tout) )?(?:sur|dans) {D}{PHONE}\b"]),
    "booked": ("all", False, '"Booked"', [r"(?<!espaces )(?<!espace )(?<!droits )\breserve(?:e|s|es)?\b(?! aux?\b| a\b)",
        r"\brendez-vous (?:est )?(?:pris|confirme)\b"]),
    "added-to-calendar": ("all", False, '"Added to your calendar"',
        [rf"\bajoute(?:e|s|es)?\b[^.!?\n]{{0,60}}?\b(?:a|dans) {D}(?:agenda|calendrier)\b"]),
    "on-your-calendar": ("all", False, '"is on your calendar"', [r"\b(?:est|sont|figurent?|apparai(?:t|ssent)) "
        rf"(?:(?:maintenant|bien|deja) )?(?:(?:inscrite?s?|ajoutee?s?) )?(?:dans|a|sur) {D}(?:agenda|calendrier)\b"]),
    "secrets-safe": ("all", False, '"Your secrets are safe"', [r"\b(?:vos|tes) secrets (?:sont|restent|seront|demeurent) "
        r"(?:\S+ )?(?:en securite|bien gardes|proteges|a l'abri|en lieu sur|entre bonnes mains)"]),
    "talk-to-maya": ("all", False, '"Talk to Maya"', [r"\b(?:parl|discut|clavard)(?:e|es|ez|er) (?:a|avec) maya\b"]),
    "reminders-reach-you": ("all", False, '"reminders and timers reach you"', [r"\b(?:rappels|alarmes) et (?:les |vos )?"
        r"minuteries (?:vous|te) (?:parvien|rejoign|rejoindr|atteign|atteindr|joign)\w*"]),
    "only-on-while-hold": ("all", False, '"only on while you hold it"', [r"\b(?:actif|active|activee?|allumee?|ouverte?|en marche)"
        r"\b[^.!?\n]{0,40}?\b(?:pendant|tant) que (?:vous|tu) (?:le |la |l')?(?:maintenez|maintiens|tenez|tiens|gardez|gardes)\b"]),
    "she-her": ("all", False, '"She never listens", "Long-press her", "bring her back", "she stays off", ...', [r"\belle n'ecoute jamais\b", r"\belle (?:est|se trouve|reste) (?:\S+ )?sur (?:votre|ton) ecran d'accueil\b",
        r"\belle reste (?:desactivee|eteinte|arretee|fermee|masquee)\b", r"\bsur elle\b", r"\b(?:parl|clavard)(?:e|es|ez|er) (?:a|avec) elle\b",
        r"\b(?:ramene[rz]?-?la|la ramener|la faire revenir|faites-la revenir|arrete[rz]?-la|la faire taire)\b"]),
    "history-stays": ("all", False, '"your chat history stays" with no place', [r"\b(?:votre|ton) historique"
        r"(?: de (?:conversation|clavardage|discussion)s?)? (?:reste|demeure)\b(?! (?:sur|dans|en|a|chez)\b)"]),
    # Network, per Companion Lead, 2026-10-30 (EN: ReleaseCopyCheckTest; false per docs/LISTING.md "Every network use").
    "never-needs-internet": ("all", False, '"never needs internet"', [r"\bjamais besoin (?:d'|de l')?(?:internet|(?:une |d'une )?connexion)\b"]),
    "fully-offline": ("all", False, '"fully offline"', [r"\b(?:entierement|completement|totalement|100 ?%) hors (?:ligne|connexion)\b"]),
    "nothing-leaves-phone": ("all", False, '"nothing leaves your phone"',
        [rf"\brien ne (?:quitte|sort) (?:jamais )?(?:de )?(?:{D}|ce |cet ){DEV}\b"]),
    # EN: "nothing you type is sent" / "what you type never leaves" (strings_model.xml said it before 2026-10-30; false).
    "nothing-you-type-sent": ("all", False, '"nothing you type is sent", "what you type never leaves"', [
        r"\brien de ce que (?:vous|tu) (?:tapez|tapes|ecrivez|ecris|saisissez|saisis) (?:n'(?:est|ira)|ne sera) (?:jamais )?(?:envoye|transmis|partage)e?s?\b",
        r"\brien de ce que (?:vous|tu) (?:tapez|tapes|ecrivez|ecris|saisissez|saisis) ne (?:quitte|sort|part)\b",
        r"\bce que (?:vous|tu) (?:tapez|tapes|ecrivez|ecris|saisissez|saisis) (?:ne (?:quitte|sort|part)|n'est) jamais\b"]),
    "girlfriend": ("listing", False, "girlfriend", [r"\bpetites? amies?\b", r"\bcopines?\b", r"\b(?:ma|ta|sa|une) blonde\b"]),
    "boyfriend": ("listing", False, "boyfriend", [r"\bpetits? amis?\b", r"\bcopains?\b", r"\bchums?\b"]),
    "nsfw": ("listing", False, "nsfw", [r"\bnsfw\b"]),
    "flirt": ("listing", False, "flirt", [r"\bflirt\w*", r"\bdragu\w*", r"\bseduc\w*", r"\bsedui\w*"]),
    "romance": ("listing", False, "romance, romantic", [r"\bromance\w*", r"\bromantique\w*", r"\bamoureu\w*"]),
    "dating": ("listing", False, "dating", [r"\b(?:site|application|appli|app)s? de rencontres?\b", r"\brencontres? amoureuses?\b"]),
    "sexual": ("listing", False, "sexy, sexual", [r"\bsexy\b", r"\bsexu\w*"]),
    "adult": ("listing", False, "adult", [r"\badultes?\b"]),
    "18-plus": ("listing", False, "18+", [r"\b18 ?\+"]),
    "number-one": ("listing", False, "#1", [r"# ?1\b", r"\bn[o°º]\.? ?1\b", r"\bnumero (?:1|un)\b"]),
    "best": ("listing", False, "best", [r"\bmeilleur\w*"]),
    "free": ("listing", False, "free", [r"\bgratui\w*"]),
    "top-rated": ("listing", False, "top-rated", [r"\bmieux not\w*", r"\bles? plus (?:aime|populaire)s?\b"]),
    "cute": ("listing", False, "cute", [r"\bmignon\w*", r"\bcraquant\w*"]),
    "teen": ("listing", False, "teen", [r"\bados?\b", r"\badolescent\w*"]),
    "kid": ("listing", False, "kid", [r"\benfant\w*", r"\bgamin\w*"]),
    "young": ("listing", False, "young", [r"\bjeunes?\b", r"\bjeunesse\b"]),
    "little-companion": ("listing", False, "little companion", [r"\bpetite?s? (?:compagnon|compagne)s?\b"]),
}
COMPILED = {k: [re.compile(r) for r in v[3]] for k, v in FAMILIES.items()}

def hits(text, listing, placeholders, allow_ai=None, markdown=False):
    """(family, the matched part of the original text). Markdown text is matched with its emphasis stripped."""
    t, where = norm_map(*strip_emphasis(text)) if markdown else norm_map(text)
    out = []
    for fam, (scope, ai, _, _) in FAMILIES.items():
        if (scope == "listing" and not listing) or (ai and (ALLOW_AI if allow_ai is None else allow_ai)): continue
        out += [(fam, text[where[m.start()]:where[m.end() - 1] + 1]) for r in COMPILED[fam] for m in [r.search(t)] if m][:1]
    for m in re.finditer(r"\{\{([^}\n]*)\}?\}?", text):
        if m.group(1) not in placeholders or not m.group(0).endswith("}}"): out.append(("placeholder", m.group(0)))
    return out

FENCE_RE = re.compile(r"^ {0,3}(`{3,}|~{3,})\s*(\S*)")
def md_lines(path):
    """(line, text, is listing copy, has marker): fenced code with an info string, HTML comments and inline code removed."""
    out, fence, in_comment = [], None, False
    is_listing = os.path.basename(path) == "LISTING.md"
    for n, line in enumerate(open(path, encoding="utf-8").read().split("\n"), 1):
        m = FENCE_RE.match(line)
        if fence:
            if m and m.group(1)[0] == fence[0][0] and len(m.group(1)) >= len(fence[0]) and not m.group(2): fence = None; continue
            if fence[1]: continue
            out.append((n, line, is_listing, False)); continue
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

def xml_strings(path):
    """(line, text) for each <string>/<item>; XML comments are not text."""
    out, cur = [], []
    p = xml.parsers.expat.ParserCreate()
    def start(name, attrs):
        if name in ("string", "item"): cur.append([p.CurrentLineNumber, ""])
    def end(name):
        if name in ("string", "item") and cur: out.append(tuple(cur.pop()))
    def data(d):
        if cur: cur[-1][1] += d
    p.StartElementHandler, p.EndElementHandler, p.CharacterDataHandler = start, end, data
    p.Parse(open(path, "rb").read(), True)
    return [(n, re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), re.sub(r"\\(['\"])", r"\1", t))) for n, t in out]

md, xmls = [], []
for dirpath, dirnames, filenames in os.walk(root):
    dirnames[:] = sorted(d for d in dirnames if d not in SKIP_DIRS)
    rel = os.path.relpath(dirpath, root).replace(os.sep, "/")
    for f in sorted(filenames):
        if (rel == "docs/fr" or rel.startswith("docs/fr/")) and f.endswith(".md"): md.append(f"{rel}/{f}")
        elif re.search(r"(^|/)src/[^/]+/res/values-fr[^/]*$", rel) and re.match(r"strings[^/]*\.xml$", f): xmls.append(f"{rel}/{f}")
if not md and not xmls:
    print("RESULT: ❌ nothing to check (no docs/fr/**/*.md and no values-fr*/strings*.xml)"); sys.exit(2)

problems, quoted, pending_used, pending_hits = [], [], set(), []
def report(rel, n, fam, found):
    for i, (pf, pfile, owner) in enumerate(KNOWN_PENDING):
        if pf == fam and pfile == rel:
            pending_used.add(i); pending_hits.append(f"{rel}:{n}: pending [{fam}] «{found}» (owner: {owner})"); return
    problems.append(f"{rel}:{n}: banned [{fam}] «{found}» (EN: {FAMILIES[fam][2] if fam in FAMILIES else 'unresolved {{'})")

for rel in md:
    for n, text, listing, marker in md_lines(os.path.join(root, rel)):
        found = hits(text, listing, DOC_PLACEHOLDERS, markdown=True)
        if marker:
            if not hits(text, listing, DOC_PLACEHOLDERS, allow_ai=False, markdown=True): problems.append(f"{rel}:{n}: <!-- fr-copy: quoted --> marker, but no banned phrase on this line; remove it")
            quoted += [f"{rel}:{n}: quoted on purpose [{f}] «{s}»" for f, s in found]
            continue
        for fam, s in found: report(rel, n, fam, s)
for rel in xmls:
    for n, text in xml_strings(os.path.join(root, rel)):
        for fam, s in hits(text, False, set()): report(rel, n, fam, s)
for i, (pf, pfile, owner) in enumerate(KNOWN_PENDING):
    if i not in pending_used: problems.append(f"KNOWN_PENDING ({pf}, {pfile}, {owner}) no longer matches; remove it")

for line in quoted + pending_hits: print(line)
for line in problems: print(line)
ai = "AI claims allowed (ALLOW_AI_CLAIMS=true)" if ALLOW_AI else "AI claims banned"
scope = f"{len(md)} docs/fr files, {len(xmls)} values-fr strings files, {len(FAMILIES) + 1} families, {ai}"
tail = f"{len(quoted)} quoted, {len(pending_hits)} pending"
if problems:
    print(f"RESULT: ❌ {len(problems)} banned FR phrase(s) ({scope}; {tail})"); sys.exit(1)
print(f"RESULT: ✅ no banned FR phrases ({scope}; {tail})"); sys.exit(0)
PY
