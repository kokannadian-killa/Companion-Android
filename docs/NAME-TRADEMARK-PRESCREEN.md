# Name trademark pre-screen: Rascalette, Glintkin, Fizzimp

> [KO C2] **Knockout pre-screen, not legal clearance; a trademark agent must confirm ([KO-DECISIONS C2](KO-DECISIONS.md)).**
> This page lists what public databases showed on one afternoon. Search tools miss things, and a hit or a miss here doesn't decide whether a name can be registered or used. Nothing was filed, bought, registered or signed up for, and no one was contacted.

- **Run:** 2026-10-30, 13:28 to 13:37 MDT (America/Edmonton, UTC-6), from the command line and from the web-fetch tool. All times below are MDT.
- **Names:** the [STORE §2.2](STORE.md#22-new-coined-names-knockout-screen-not-legal-clearance) shortlist, in its order: Rascalette, then Glintkin, then Fizzimp.
- **Variants checked:** the name; the name inside a longer mark (`*name*`); the plural; the name split in two words; close spellings (dropped or doubled letters, k/c and ph/f swaps); an edit-distance-2 fuzzy match on USPTO; and the stem (RASCAL, GLINT, FIZZ) in the focus classes.
- **Focus classes:** Nice 9 (downloadable software and apps), 41 (entertainment, games), 42 (software as a service) and 45 (social introduction and dating services). Hits in other classes are listed only when the mark is near-identical.
- **Live** means not dead in the register: registered, pending, published, allowed or suspended. Dead means abandoned, cancelled, expired, refused, withdrawn or expunged.

## 1. Which sources could be reached

| Source | Reached? | How | Exact URL to re-run by hand |
|---|---|---|---|
| **USPTO** Trademark Search | **Yes** | POST of an Elasticsearch `query_string` to the search backend named in the page's own https://tmsearch.uspto.gov/configuration.json. Stem queries such as `wordmark:glint` return many records (16 in the focus classes), so a 0 is a real empty result | Page: https://tmsearch.uspto.gov/. Backend: `POST https://tmsearch.uspto.gov/prod-stage-v1-0-0/tmsearch` with body `{"query":{"query_string":{"query":"<query>","default_operator":"AND"}},"size":100,"track_total_hits":true}`. One record: `https://tsdr.uspto.gov/#caseNumber=<SN>&caseSearchType=US_APPLICATION&caseType=DEFAULT&searchType=statusSearch` |
| **CIPO** Canadian Trademarks Database | **Yes** | POST of JSON to the page's own `/srch` search endpoint (after a GET for the session cookie): `searchfield1: "tm"` (Trademark field), all statuses, up to 500 results. Owners were read from each record's public page. The stem `rascal` returned 33 records, so a 0 is a real empty result | Search: https://ised-isde.canada.ca/cipo/trademark-search/srch. One record: `https://ised-isde.canada.ca/cipo/trademark-search/<application number>` |
| **EUIPO** eSearch plus | **Yes** | Web-fetch of the rendered basic search. It searches trade marks, designs, owners and representatives, and matches the term inside longer marks (for `glint` it also returned GLINTT and ZIGLINT). The control `glint` returned 62 trade marks, so 0 is a real empty result | `https://euipo.europa.eu/eSearch/#basic/1+1+1+1/100+100+100+100/<term>` |
| **TMview** (EUIPO network, many offices) | **No** | The page is a JavaScript-only shell with no results in the HTML. A POST to the API the page uses returned an HTML "Request Rejected" page (support ID 2174310247008807922). The web-fetch tool got HTTP 500. No results are claimed from TMview | `https://www.tmdn.org/tmview/#/tmview/results?page=1&pageSize=30&criteria=C&basicSearch=<term>` |
| **WIPO** Global Brand Database | **No** | Every page, results included, first shows an ALTCHA CAPTCHA challenge (served from `api.branddb.wipo.int/captcha`) that has to be solved in a browser. It wasn't solved or bypassed. No results are claimed from WIPO | `https://branddb.wipo.int/en/similarname/results?sort=score%20desc&strategy=concept&rows=30&asStructure=%7B%22_id%22:%22a%22,%22boolean%22:%22AND%22,%22bricks%22:%5B%7B%22_id%22:%22b%22,%22key%22:%22brandName%22,%22value%22:%22<term>%22%7D%5D%7D` |
| **Google Play** (US) | **Yes** | Public search page, `hl=en_US&gl=US`; titles and package IDs read from the HTML | `https://play.google.com/store/search?q=<term>&c=apps&hl=en_US&gl=US` |
| **Domains** (RDAP) | **Yes** | Registry RDAP. A **404 means the registry has no record right now**. That suggests the domain is unregistered, but not that it's buyable at standard price (premium or reserved names exist). Nothing was bought | `.com`: `https://rdap.verisign.com/com/v1/domain/<name>.com`; `.app`: `https://pubapi.registry.google/rdap/domain/<name>.app` |
| **General web** | **Yes** | Web search for the exact name in quotes, plus one follow-up search | — |

**Not checked at all:** UKIPO, national EU offices (only through TMview, which was blocked), WIPO Madrid designations other than those EUIPO shows, social-media handles, app stores other than Google Play, and meaning in other languages.

## 2. Rascalette

### USPTO (13:30)

| Query | Hits | Result |
|---|---|---|
| `wordmark:rascalette` | 0 | — |
| `wordmark:*rascalette*` | 0 | — |
| `wordmark:rascalettes OR wordmark:"rascal ette" OR wordmark:rascallette OR wordmark:raskalette OR wordmark:rascalet OR wordmark:rascalett OR wordmark:rascalete` | 0 | — |
| `wordmark:rascalet* OR wordmark:raskal*` | 11 | Only RASKAL-type marks. Live ones are in IC 25 (clothing): RASKALZ (SN 98353222), RUDE RASKAL (SN 86638938). The RASKAL marks in IC 9/41 are all dead |
| `wordmark:rascalette~2` (fuzzy, all classes) | 12 | Look-alikes only: BACALETTE (SN 90620700, live, IC 28/41, card games), SCALETTE (IC 10), RACLETTE marks (IC 29/43) |
| `wordmark:rascalette~2` + IC 9/41/42/45 | 1 | BACALETTE, HMD Entertainment, LLC, Reg. 7819329, IC 28/41, live |
| `wordmark:rascale* AND internationalClass:(9 OR 41 OR 42 OR 45)` | 0 | — |
| `wordmark:rascal* AND internationalClass:(9 OR 41 OR 42 OR 45)` | 125 (21 live in the first 100) | See the live marks below |

Live RASCAL marks in IC 9/41/42/45 that matter most (all from the `rascal*` query above):
- **RASCAL**, SN 79346247, Rascal Entertainment Limited (NZ), IC 9/16/41/42, software for e-books and interactive stories. Status "REPORT COMPLETED SUSPENSION CHECK - CASE STILL SUSPENDED" (pending, not registered).
- **RASCAL'S RUSE**, SN 98453992, Reg. 8138308, Playtika Santa Monica, LLC, IC 9/41, game software.
- **RASCAL RICHES**, SN 98014349, Reg. 7718349, Play'n GO Marks Ltd, IC 9/41, online slot games.
- **RED RASCAL**, SN 99539620, Reg. 8364419, and **RED RASCAL TRIPLE TROUBLE**, SN 50114849 (new application), HGIP LTD, IC 41/42, casino games.
- **TAP RASCAL**, SN 50114264, Karl Gunst, IC 9, video game software (new application).
- **RASCAL LAND**, SN 97413443 (IC 9/35/36/42, notice of allowance) and SN 88785833 (IC 41, Reg. 7031393), Rascal Land Inc.
- Others in IC 41 or 9 for unrelated services: RASCAL (sports mascot, Reg. 5193889), DOCTOR RASCAL (music), LITTLE RASCALS (TV), RASCAL FLATTS (music), ROYAL RASCAL, RASCAL RIDES, RASCALS (Reg. 1917707, recordings), JAZZY'S RASCAL CATS (audio books).

### CIPO (13:31)

| Query (Trademark field) | Hits | Result |
|---|---|---|
| `rascalette`, `rascalette*`, `rascalettes`, `rascal ette`, `rascallette`, `raskalette`, `rascalet`, `rascalett`, `rascale*`, `raskal*` | 0 each | — |
| `rascal` | 33 (9 in Nice 9/41/42/45, 5 live) | Below |
| `rascal*` | 58 (15 in Nice 9/41/42/45, 7 live) | Below |

Live in Nice 9/41/42/45:
- **RASCAL**, 2200526, registered, Rascal Entertainment Limited (NZ), Nice 9/41/42, software for e-books and interactive stories ([record](https://ised-isde.canada.ca/cipo/trademark-search/2200526)).
- **Rascal City**, 1871718, registered, owner Asim Zaidan (Ontario), Nice 41/42, film and video production and streaming ([record](https://ised-isde.canada.ca/cipo/trademark-search/1871718)).
- **RASCAL RICHES**, 2280832, advertised, Play'n GO Marks Ltd, Nice 41/42, online slot games ([record](https://ised-isde.canada.ca/cipo/trademark-search/2280832)).
- **Rascal Character Design**, 1551998, registered, Life Leadership, LLLP, Nice 9/16/41, motivational books and recordings ([record](https://ised-isde.canada.ca/cipo/trademark-search/1551998)).
- Rascal Remedies (1942091), LITTLE RASCALS (0392588) and Rascals Learn to Play Hockey Programs (1704779): registered, unrelated goods.

### EUIPO (about 13:32)

| Term | Trade marks | Result |
|---|---|---|
| `rascalette` | 0 (and 0 owners) | [search](https://euipo.europa.eu/eSearch/#basic/1+1+1+1/100+100+100+100/rascalette) |
| `rascal` | 75 | [search](https://euipo.europa.eu/eSearch/#basic/1+1+1+1/100+100+100+100/rascal). Live in Nice 9/41/42/45, below |

- **RASCAL**, IR W01675138, Rascal Entertainment Limited, Nice 9/16/41/42, "IR accepted" (the same owner as the US and CA RASCAL above).
- **RASCAL**, 018817790, registered, Rascal Post Ltd, Nice 9/35/41; also **RASCAL POST** (018817791) and **RASCAL STUDIO** (018817793), Nice 3/9/25/35/41.
- **RASCAL RICHES**, 018849750, Play'n GO Marks Ltd, Nice 9/41. **Red Rascal**, 019286096, HGIP LTD, Nice 41/42; **Red Rascal Triple Trouble**, 019397634, application published.
- **rascal systems** (figurative), 011681129, Rascal Solutions Limited, Nice 9/35/42.
- **Sugar Rush Rascals**, 015794068, Ladbrokes Betting & Gaming Limited, Nice 9/28/38/41. **SNUGGLY RASCALS**, 017713223, Go10 Limited, Nice 9/28. **RASCALTRICK** (figurative), 018858308, Nice 9/25/28. **NEURASCALE**, 019234546, Nice 9/45 (look-alike only by substring).
- The older EU RASCAL in Nice 9/42/45 (013285804, Imagination Technologies Ltd) has "Registration expired".

### Google Play (13:34)

- `rascalette`: 13 apps; no title or package ID contains the name. Nearest: "Rascal: Interactive Stories", "Rascal Clothing", "Rascal House".
- `rascal ette`: 10 apps; adds "Rascal" and "RASCAL: Zero". None is "Rascalette".

### Domains (13:34)

- rascalette.com: **404 (no record)**. rascalette.app: **404 (no record)**.
- rascalettes.com and rascalettes.app: **404 (no record)**.

### Web (about 13:35)

- No app, game or companion product named Rascalette was found.
- Uses found: an English translation of a 1944 Dutch Spirou club text that calls girl members "Rascalettes" ([Spirou Reporter](https://spiroureporter.net/2015/02/08/scanlation-sunday-the-spirou-code-of-honor-3/)); the name of a rescue cat on Reddit; "the rascalettes" in a social-media alias; and "rascalette's" in a LinkedIn job blurb. None is a trade use in software or entertainment.

### Risk tier: **Low** (provisional)

- No identical, plural, split or close-spelling mark in US, CA or EU, and no fuzzy look-alike in the focus classes except BACALETTE (card games).
- The open point is the dictionary word **RASCAL**. One owner, Rascal Entertainment Limited, holds RASCAL for interactive-story software in Nice 9/41/42 in all three registers (US pending and suspended, CA registered, EU IR accepted), and "Rascal: Interactive Stories" is on Play. An examiner or that owner could argue that RASCALETTE is just a diminutive of RASCAL.
- Against that: RASCAL already coexists across many owners in classes 9 and 41 (games, slots, music, video, e-books), which usually narrows each one's scope, and "-ette" makes a single coined word.
- Provisional because TMview and WIPO couldn't be checked.

## 3. Glintkin

### USPTO (13:30)

| Query | Hits | Result |
|---|---|---|
| `wordmark:glintkin` | 0 | — |
| `wordmark:*glintkin*` | 0 | — |
| `wordmark:glintkins OR wordmark:"glint kin" OR wordmark:glintkyn OR wordmark:glinkin OR wordmark:glintken OR wordmark:glyntkin OR wordmark:"glint kins"` | 2 | **GLINKIN**, SN 99526675, Jinhua Gelian Luggage Co., Ltd., IC 18 (bags), notice of allowance issued (live). An earlier GLINKIN (SN 87248559, IC 14) is cancelled |
| `wordmark:glintk* OR wordmark:glinkin*` | 2 | The same two GLINKIN records |
| `wordmark:glintkin~2` (fuzzy, all classes) | 45 (22 live) | Look-alikes in other classes: GLINTSKIN (SN 99144620, IC 10), GLIMMKIN (SN 99849665, IC 21, published for opposition), GLINTVIL (IC 16), GLINTIX (IC 5) |
| `wordmark:glintkin~2` + IC 9/41/42/45 | 13 (6 live) | Only GITKIN (Reg. 8422449, IC 41, live music) and LINKIN PARK marks |
| `wordmark:glint AND internationalClass:(9 OR 41 OR 42 OR 45)` | 16 (6 live) | Below |
| `wordmark:glint* AND internationalClass:(9 OR 41 OR 42 OR 45)` | 23 (12 live) | Below |

Live GLINT marks in IC 9/41/42/45:
- **GLINT**, SN 86253516, Reg. 5008503, GLINT INC., IC 35/42 (its IC 9 is cancelled), HR software.
- **VIVA GLINT**, SN 97906610, Reg. 8243517, Microsoft Corporation, IC 9/35/41/42, HR software.
- **GLINT BY NER CHAT**, SN 99815125, Ner Chat Inc., IC 41/42, software for creating educational materials (non-final action mailed).
- **BUBBLE GLINT**, SN 99588858, Reg. 8366028, PICKNGO, IC 9, mobile game software.
- GLINTLY, GLINTERA and GLINTWELL (IC 42, SaaS); GLINT EVENTS (IC 41, event planning); V-GLINT, GLINTBAY, GLINTORA and GLINTWEAR (IC 9, hardware).

### CIPO (13:31)

| Query (Trademark field) | Hits | Result |
|---|---|---|
| `glintkin`, `glintkin*`, `glint kin`, `glinkin`, `glintken`, `glintkyn`, `glintk*` | 0 each | — |
| `glint` | 18 (8 in Nice 9/41/42/45, 5 live) | Below |
| `glint*` | 26 (8 in Nice 9/41/42/45, 5 live) | The same 5 |

- **GLINT**, 1827016, registered, **Glint Pay Ltd** (UK), Nice 9/36/42, financial-management apps ([record](https://ised-isde.canada.ca/cipo/trademark-search/1827016)); also GLINT & Design 1827024.
- **GLINT**, 1695908, registered, Glint Inc., Nice 9/35/42, HR software ([record](https://ised-isde.canada.ca/cipo/trademark-search/1695908)); also GLINT & Design 1957398 (Nice 9/35/41/42).
- **VIVA GLINT**, 2254102, registered, Microsoft Corporation, Nice 9/35/41/42, HR software ([record](https://ised-isde.canada.ca/cipo/trademark-search/2254102)).

### EUIPO (about 13:32)

| Term | Trade marks | Result |
|---|---|---|
| `glintkin` | 0 (and 0 owners) | [search](https://euipo.europa.eu/eSearch/#basic/1+1+1+1/100+100+100+100/glintkin) |
| `glint` (control and stem) | 62 | [search](https://euipo.europa.eu/eSearch/#basic/1+1+1+1/100+100+100+100/glint). Live in Nice 9/41/42/45, below |

- **GLINT**, 013300637, registered, Microsoft Corporation, Nice 9/35/42; **VIVA GLINT**, 018867391, Microsoft Corporation, Nice 9/35/41/42.
- **GLINT** (word 016310931 and figurative 016310898), registered, Glint Pay Ltd, Nice 9/36/42.
- **DICE GLINT** (018537216) and **DIAMOND GLINT** (018941886), Techno1, Nice 9/28/41. **Beyond the Glintwell**, 019384002, Team Glint, Nice 9/28. **Glintseeker**, 019345165, Nice 9. **GLINT SPOT**, 019153577, Nice 9.
- Several **GLINTT** marks (Nice 9/42). **Glintips**, 019425604, Nice 9/35/38/41/42, under examination.

### Google Play (13:34)

- `glintkin`: **0 results**.
- `glint kin`: 30 apps; none is Glintkin. Nearest: "Glint - Visual Storyteller", "Glint & EMF: Spy Finder", "Ruby Glint: Rock Identifier", "Kin", "Kinlet".
- `glinkin`: 29 apps; none is Glintkin or Glinkin. Nearest: "Glink", "Glinky AI".

### Domains (13:34)

- glintkin.com: **registered 2026-09-12**, expires 2027-09-12, last changed 2026-09-14, status active. RDAP doesn't show the registrant. An HTTP request to the site returned 500.
- glintkin.app: **404 (no record)**. glintkins.com and glintkins.app: **404 (no record)**.

### Web (about 13:35)

- **"Glintkin" is a named creature in a published children's series.** The Znail Valley picture books (created by Aria de Clea, published by Weeping Starlight Press, with Clea Studios as the creative studio, Santa Clara, California) have Glintkin as recurring characters. Book 7 is titled **"Glintkin Glow"** (March 2026, ISBN 9781969588204), and the site has a "Watch the Glintkin animation" video ([Znail Valley: What Are Glintkin?](https://znailvalley.com/characters/glintkin/), [Book 7 page](https://znailvalley.com/books/glintkin-glow/), [bookseller listing](https://stevensbooks.com/products/glintkin-glow-9781969588204)).
- No app or game named Glintkin was found. Who registered glintkin.com is unknown.

### Risk tier: **Medium**

- The registers are clean: no Glintkin, plural, split or close-spelling mark in software or entertainment in US, CA or EU. The nearest exact-sound mark is GLINKIN, for bags (IC 18).
- The risk is **unregistered (common-law) use**: an active children's book series uses "Glintkin" as the name of small, glowing, cute creatures, with a book title and an animation, in 2026. That's close to a cute little companion character. The owner could have rights in Nice 16 and 41 (books, entertainment, video) without any filing, and could file later. glintkin.com was also registered in September 2026, by someone unknown.
- The GLINT stem is crowded in Nice 9/42 (Microsoft, Glint Inc., Glint Pay, Glintt), but mostly for HR and finance software, not companions.
- This is higher than the earlier "Low–medium" in [STORE §2.2](STORE.md#22-new-coined-names-knockout-screen-not-legal-clearance), because of the book series found on the web.

## 4. Fizzimp

### USPTO (13:30)

| Query | Hits | Result |
|---|---|---|
| `wordmark:fizzimp` | 0 | — |
| `wordmark:*fizzimp*` | 0 | — |
| `wordmark:fizzimps OR wordmark:"fizz imp" OR wordmark:fizimp OR wordmark:fizzymp OR wordmark:phizimp OR wordmark:fizzyimp OR wordmark:"fizzy imp" OR wordmark:fizzimpz` | 0 | — |
| `wordmark:*imp AND wordmark:fiz* AND internationalClass:(9 OR 41 OR 42 OR 45)` | 0 | — |
| `wordmark:fizzimp~2` (fuzzy, all classes) | 152 (29 live in the first 100) | Mostly drinks, candy and cleaning products (FIZZIES, FIZZICS, FIZZION). Nearest in sound: FIZZIP (SN 50045951, IC 35, new application) |
| `wordmark:fizzimp~2` + IC 9/41/42/45 | 15 (4 live) | **FIZZIO**, SN 99234015, FIZZIO PTE. LTD. (Singapore), IC 9/41, short-video streaming app, **opposition pending**. Also a FIZZUP fitness mark (Reg. 5730341, IC 41/42) and GLIZZIES AND FIZZIES (IC 41, festivals) |
| `wordmark:fizz AND internationalClass:(9 OR 41 OR 42 OR 45)` | 49 (10 live) | Below |

Live FIZZ marks in IC 9/41/42/45:
- **FIZZ**, **Fizz Social Corp**, four pending applications: SN 97175611 (IC 9/42/45, social-media and social-networking app; suspended), SN 99925542 (IC 9/45, **dating services via mobile apps**; suspension letter), SN 98353568 (IC 9/35/42, private virtual communities; response after non-final action), SN 99174143 (IC 9/35; suspension letter).
- **FIZZ**, Vidéotron Ltée (Canada), Reg. 7410952 (SN 88152563) and Reg. 7410953 (SN 88152605), IC 9/35/38/42, telecom and set-top services.
- **FIZZ**, FIZZ LLC, Reg. 4698879, IC 42, graphic design services.

### CIPO (13:31)

| Query (Trademark field) | Hits | Result |
|---|---|---|
| `fizzimp`, `fizzimp*`, `fizz imp`, `fizimp`, `fizzymp`, `fizzy imp` | 0 each | — |
| `fizzi*` | 25 (3 in Nice 9/41/42/45, **0 live**) | — |
| `fizz` | 148 (13 in Nice 9/41/42/45, 6 live) | Below |
| `fizz*` | 247 (23 in Nice 9/41/42/45, 12 live) | Below |

- **FIZZ**, 2193071, registered, **Fizz Social Corp.** (New York), Nice 9/42/45, social-media and social-networking app (IR 1666676) ([record](https://ised-isde.canada.ca/cipo/trademark-search/2193071)).
- **FIZZ**, 1893390, registered, **Vidéotron Ltée** (Montréal), Nice 9/21/35/37/38/41/42 ([record](https://ised-isde.canada.ca/cipo/trademark-search/1893390)); also Fizz dessin 1893395 and Logo Fizz 1894332, the same classes.
- **FIZZGLEE STUDIO**, 2336805, registered, Tencent Holdings Limited, Nice 9/41/42, computer and mobile game software ([record](https://ised-isde.canada.ca/cipo/trademark-search/2336805)).
- **FIZZO** and Fizzo Logo, 2137581 and 2137579, registered, Lemon Inc., Nice 9/16/35/38/41/42/45 ([record](https://ised-isde.canada.ca/cipo/trademark-search/2137581)).
- **FizzUp**, 2452910, formalized (pending), applicant FIZZUP (France), Nice 9/28/35/41/42 ([record](https://ised-isde.canada.ca/cipo/trademark-search/2452910)).
- Also live with Nice 9: FIZZ CHIP (1473177, registered), Fizzenergi (2240682, registered), FIZZFIX (2463717, formalized, Nice 7/8/9) and FIZZ TRIPLER (0929373, advertised, all 45 classes).

### EUIPO (about 13:33)

| Term | Trade marks | Result |
|---|---|---|
| `fizzimp` | 0 (and 0 owners) | [search](https://euipo.europa.eu/eSearch/#basic/1+1+1+1/100+100+100+100/fizzimp) |
| `fizz` stem | **Not reviewed** | Not fetched in this run. Re-run: `https://euipo.europa.eu/eSearch/#basic/1+1+1+1/100+100+100+100/fizz` |

### Google Play (13:34)

- `fizzimp`: 29 apps; no title or package ID contains the name. Nearest: "Fizzmo", "Fizzly", "Flizz", "Fizz TV", "Fizz Swerve".
- `fizz imp`: 28 apps; none is Fizzimp. Adds "FIZZIO", "FIZZLE", "Fizzles: Puzzle Rescue", "Fizz Filler".
- `fizimp`: 0 results.

### Domains (13:34)

- fizzimp.com: **404 (no record)**. fizzimp.app: **404 (no record)**. fizzimps.com and fizzimps.app: **404 (no record)**.

### Web (about 13:35)

- "Fizzimp" itself shows up only as a small social-media handle (@fizzimp).
- Close look-alikes: **"Fuzz Imp"**, a guitar-effects-pedal brand (fuzzimp.com), and **"Fuzzimp"**, a creature in a fan-made game wiki (Tales of Tanorio, talesoftanorio.fandom.com). Neither is an app or companion.

### Risk tier: **High**

- The coined word is clean in US, CA and EU, and both domains have no record.
- But the first part, **FIZZ**, is a live mark in exactly the focus classes, held by a **social and dating app** company: Fizz Social Corp has a **registered** FIZZ in Canada in Nice 9/42/45 for a social-networking app, and four pending US applications, one for dating services via mobile apps (Nice 45). An AI companion app sits close to social and dating apps, and "FIZZ + imp" keeps FIZZ as the first and loudest part.
- Vidéotron's FIZZ is also registered in Canada and the US, in Nice 9/41/42 among others. Live FIZZ-type marks for games and apps also exist (Tencent's FIZZGLEE STUDIO, Lemon Inc.'s FIZZO, Nice 9/41/42/45).
- This is higher than the earlier "Medium" in [STORE §2.2](STORE.md#22-new-coined-names-knockout-screen-not-legal-clearance), because Nice 45 was in scope this time and the CA FIZZ 2193071 owner was read from the record.

## 5. Summary

| Name | Tier | Main reason | Couldn't check |
|---|---|---|---|
| **Rascalette** | **Low** (provisional) | No identical or close mark anywhere checked; the dictionary word RASCAL is live in 9/41/42 (one owner in US, CA and EU for interactive-story software), but crowded across many owners | TMview, WIPO |
| **Glintkin** | **Medium** | Registers clean, but a 2026 children's book series uses "Glintkin" for small glowing creatures (book title and animation); glintkin.com registered 2026-09-12 by someone unknown | TMview, WIPO |
| **Fizzimp** | **High** | FIZZ is registered in Canada in Nice 9/42/45 by a social-app company, with US applications including dating apps (Nice 45); Vidéotron's FIZZ registered in CA and US | TMview, WIPO, the EUIPO `fizz` stem |

The order Rascalette, then Glintkin, then Fizzimp stays the same as in [KO-DECISIONS C2](KO-DECISIONS.md).

**Later name (2026-11-09):** KOKompanion / Ko Kompanion was floated and screened separately; provisional **high**. See [NAME-TRADEMARK-PRESCREEN-KOKOMPANION](NAME-TRADEMARK-PRESCREEN-KOKOMPANION.md).

**Corrections to the earlier screen** (now made in [STORE §2.2](STORE.md#22-new-coined-names-knockout-screen-not-legal-clearance)):
- CA GLINT **1827016** is owned by **Glint Pay Ltd** (financial-management apps), not an HR-software owner. CA GLINT **1695908** is Glint Inc. (HR software).
- CA FIZZ **2193071** is owned by **Fizz Social Corp.**, not Vidéotron. Vidéotron's CA FIZZ is **1893390**.

## 6. Questions for the trademark agent

1. **Rascalette and RASCAL.** Would RASCALETTE, for a downloadable AI companion app (Nice 9) and the related online services (Nice 42, maybe 41 and 45), likely be refused or opposed over RASCAL (Rascal Entertainment Limited: US SN 79346247, CA 2200526, EU IR W01675138) for interactive-story software? Does the crowd of other RASCAL marks in 9/41 weaken that?
2. **Why is the US RASCAL application (SN 79346247) suspended,** and does that suspension matter for a later RASCALETTE filing?
3. **Glintkin and the book series.** Does the unregistered use of "Glintkin" for characters in the Znail Valley books (Book 7 "Glintkin Glow", March 2026, plus an animation) give that owner rights that would block or risk a GLINTKIN app name in Canada or the US? Can the agent find out who holds glintkin.com (registered 2026-09-12)?
4. **Fizzimp and FIZZ.** Is FIZZIMP likely confusable with FIZZ (Fizz Social Corp: CA 2193071, Nice 9/42/45; US SNs 97175611, 99925542, 98353568, 99174143) and with Vidéotron's FIZZ (CA 1893390; US Reg. 7410952 and 7410953)? Is there any way to file it without a likely opposition?
5. **Full search.** Please run TMview and the WIPO Global Brand Database (both unreachable here; URLs in §1), the EUIPO `fizz` stem, UKIPO, and a common-law and app-store search for the chosen name.
6. **Classes and filing route.** Which Nice classes and goods wording fit an on-device AI companion app with voice (9, 42, and maybe 41 and 45)? Should Canada be filed first and then the US, or one Madrid filing?
7. **Name in use before filing.** Is it safe to use the chosen name as the Play listing title and in the package name (`applicationId`, which can never change; see [KO-DECISIONS C2](KO-DECISIONS.md)) before a filing date exists, or should the application be filed first?
8. **Descriptive suffix.** Does adding a plain suffix like "Rascalette: AI Companion" in the store title change the risk?
