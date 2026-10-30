# Next test APK: readiness

QA note, 2026-10-30, refreshed at `f7933b7`. The last test-APK candidate was built at `b7fcf19` (#131) and is now stale. This note covers what
changed since then on `main` (`f7933b7`), which [TEST_APK](../TEST_APK.md) steps cover each change, and what has to
merge before a new candidate is worth building for Ko's phone (D6). Nothing was built for this note and nothing was
published. The full change list is in [RELEASE-NOTES-NEXT](RELEASE-NOTES-NEXT.md).

## 1. What changed for users since `b7fcf19`

| Change | PRs | TEST_APK steps |
|---|---|---|
| **On-device chat model** (model build only): a one-time 1.1 GB download, then her replies come from the phone. Messages wait in the box until it's ready, a crisis message still shows the card, and replies are safety-checked before you see them | #126 | 10b–10g, 11, 11a–11d, 11f, 11g, 11i, 127a–127h |
| **Mobile-data warning** before the download (new normal permission `ACCESS_NETWORK_STATE`) | #126 | 10d, 11b |
| **More accurate download card**: answered on your phone, shared only if you send a report or turn on online speech recognition | #145 | 10b |
| **Calendar wording**: the line after Allow says she opened your calendar ready to save. One phrasing for the card, her question and the result line; long titles cut cleanly; dates and times in English on every phone, and the 24-hour clock respected on the card (her reply after Allow still says `3:00 PM`, K24) | #126, #157, #168, #173 | S6, 59, 60, 61 |
| **Notifications off** (all Android versions): an **Open settings** / **Not now** card, setup's notifications page on Android 8–12 | #150 | 6a, 65 |
| **Only the Reminders category off**: the Reminders card, and it opens the Reminders page | #164, #171 | 69 |
| **Voice while the model gets ready**: what you say is held like typed text; the push-to-talk screen shows the card's status | #149 | 11g (typed side only; see section 2) |
| **Cleaner read-aloud**: no formatting marks, emoji or *stage directions* read out; web addresses read as "link"; reading stops on a new message | #146 | 117a (new, this PR) |
| **A voice for each companion**: Maya speaks a little higher, and System default tries a female-sounding voice | #134 | none (see section 2) |
| **TalkBack on the push-to-talk button**: one button that reads its own text; "Stop and send" while listening; status lines announced | #170, #177 | 110a |
| **Tools work before the model is ready** (K19): reminders, alarms, timers and notes, and a typed yes/no on the card, while the model is missing or loading; a command missing a detail asks for the whole command in one message. **A crisis message stops a reply being generated**, and the card shows at once. **Time limits on slow replies**: 60 s to the first words, then 45 s; with nothing usable she says **Sorry, that was taking too long on this phone…**. The notifications-off card now ends **If you do it in the next couple of minutes, I'll finish up then; after that, just ask me again.** | #139 (`c4b829e`) | 10b, 10c, 10g, 65 and 11h (from #139 itself); 11a, 11j and 11k come from the #139 TEST_APK delta PR #191 (`feature/test-apk-139`). Until #191 merges, 11h, 11j and 11k still say PENDING #139 on `main` |
| **Phone checks before the model downloads and loads** (model build only): a free-space check ("Free up about X GB…"), "not enough memory" on phones with less than 3 GB, "close a few apps" when free memory is low, a smaller context on tighter phones, and a crash-safe load (two loads that never finish stop further tries until Clear storage, a successful load or an app update). K22 is fixed | #143 (`f7933b7`) | 11e, 11l, 11m (their PENDING #143 marks come off in #191) |
| **The voice preview in Settings sounds like your companion**: **Preview voice** uses the active companion's voice style; your own sliders and voice still win | #181 (`784592d`) | none (see section 2) |
| **Hello page fits on small screens** (360 × 640 dp) | #135 | 4a (fit added, this PR) |
| **Licences**: LLVM libc++ and OpenMP listed | #144 | 129 (added, this PR) |

Outside the app (public pages, checked by `scripts/check-site.sh`, no phone step): #129, #136, #144, #151, #167. Store
listing: #187 (`fc982eb`) labels chat screenshots 02 and 05 "Example conversation." in LISTING (EN and FR) and
CAPTIONS. That's a store change with no phone step; the retake of 02 and 05 is still open (TEST_APK "Not covered").
Docs, CI and tooling only: #132, #133, #137, #138 (native APK build path), #140, #142, #147, #148, #152–#156,
#158–#163, #165, #166, #169, #172, #175, #176, #179, #180, #182–#185, #188–#190, #192. Tests only: #178.

## 2. Changes with no step

- **#134, a voice per companion**: whether her voice sounds higher, and whether System default picks a female-sounding
  voice, is subjective and depends on the phone's installed voices. Suggested owner: **Voice** (a step with what to
  listen for, and which phones have no such voice).
- **#149, the push-to-talk side**: the voice screen's status while the model downloads or loads (progress, **Try
  again**, **Open chat**, status never spoken) has no step; 11g checks only typed text. Loading is short, so the step
  needs a reliable way to catch it (for example during the download in 11c). Suggested owner: **QA**, next pass.
- **#139, a crisis message during the word reveal**: a crisis message only stops a reply while it's being generated
  (the typing bubble). Once her words start to appear, the card waits until the last word, a few seconds. Persona
  confirmed this is **not intended**. The fix comes on Persona's `feature/crisis-reveal-preempt`, after #143 and
  #141, and also adds a "Sends when Maya's done" hint for text typed during a reply. Owner: **Persona & Chat**.
  Until then, step 11k says to send during the typing bubble.
- **#181, the voice preview**: whether **Preview voice** sounds like her spoken replies is by ear, like #134.
  Suggested owner: **Voice**, in the same step as #134.
- **#146, reading stops on a new message** (and Piper's shorter pieces): 117a checks only what is read. Suggested
  owner: **QA**, together with the #149 step.

## 3. What has to merge first

States from `gh` and the shared build box on 2026-10-30 at about 14:55 (UTC−6, Edmonton), against `main` @ `f7933b7`.
Conflicts were checked by test-merging each head into `main` in a scratch worktree (nothing pushed). CI still fails in
about 2 seconds on every branch, `main` included (`f7933b7`), so "UNSTABLE" isn't a code signal (owner: **Lead**).

**Landed since the last note:** #143 merged as `f7933b7` (free-space and memory checks, "close a few apps",
crash-safe load; K22 fixed). With it: #178 (`222537d`, tests only), #181 (`784592d`), #190 (`318720a`, the first
version of this note) and #192 (`061fe55`, docs). The #139 TEST_APK delta, #191 (`feature/test-apk-139` @ `561d3ed`),
drops the PENDING #139 and PENDING #143 marks from 11a, 11e, 11h, 11j, 11k, 11l and 11m and marks K22 fixed. Until
#191 merges, those rows still say PENDING on `main`.

| Work | Owner | State | Head | Conflicts with `main` @ `f7933b7` | What it changes for users | Steps it unblocks |
|---|---|---|---|---|---|---|
| [#141](https://github.com/kokannadian-killa/Companion-Android/pull/141) PG-13 real-model run | Persona & Chat | open; verify **PASS** at `5a66268` (14:50, on `fc982eb`). A local merge of `f7933b7` (`d5c3452`, not pushed yet) is queued for its own verify | `5a66268` | none (clean test merge; no files shared with #143) | PG-13 filter fixes: medical uses of "sex" (like "age, sex, and overall health") no longer swapped for a fixed line | 127d (PENDING #141); K23 needs the arm64 phone run #141 still owes. **Also lifts the native-candidate HOLD** (candidates stay placeholder builds until it lands) |
| [#174](https://github.com/kokannadian-killa/Companion-Android/pull/174) Cancel on the download card | Voice | open, was stacked on #143 (now merged). A local merge of `f7933b7` (`7e1605c`, not pushed yet) is queued for verify | `0013d5a` | **CONFLICTING**: `app/.../chat/ModelSetupCard.kt` (it still sits on #143's old head `57de7f9`) | **Cancel** on the download card: stops it and deletes only the partial file (K21) | None is marked PENDING. Once it lands, QA rewrites step 11d (it now says there's no way to stop the download) and closes K21 |
| [#186](https://github.com/kokannadian-killa/Companion-Android/pull/186) Store screenshots, native retake | Store screenshots (`wt-retake`) | open; merged `fc982eb` and re-rendered 02 and 05 with the #187 "Example conversation." captions (`ba99d82`, 14:23). No re-verify posted yet, as Lead asked | `ba99d82` | none (clean test merge) | Play screenshots 02–05 and 08 retaken on the native build (03 shows #119's "Open your calendar with the event filled in"); 07 gets its own PR | No phone step. Closes TEST_APK "Not covered › Store screenshots" (02, 03 and 05 retakes) |
| `feature/ai-written-label` (EU-AI-OUTPUT-MARKING-SPEC E1) | Actions (worktree `wt-android14`), with Persona's EN copy | **no PR, not pushed**: local branch only, 4 commits ahead of `main`. It merged `f7933b7` at 14:50; last commit `3fab271` at 14:51 ("Persona's final EN copy… tests") | `3fab271` (local) | none (it already contains `f7933b7`) | Reminders and notes written by the model get an AI-written flag, a label and accessibility text in **Settings › Reminders & Notes**, and their own notification subtext. Tool calls now carry a required `CallOrigin` through `ToolRegistry` | None is PENDING. When it lands, QA adds steps for the label in the list and on the notification (next to steps 24 and 54). It also edits DATA_SAFETY.md, so check-site and the FR copy may need a matching change |

**Blockers left** for a candidate worth building for Ko's phone: #141 (lifts the native HOLD and 127d), then #174
(11d and K21). #186 and the AI-written label don't block a test APK, but the label (E1) is part of the EU AI Act
Art. 50 plan, and #186 is needed for the store listing. Both should land before a public release.

## 4. Before building

A post-merge verify on `main` @ `f7933b7` runs under the lock, and a placeholder candidate is built from `f7933b7`
if it passes. That candidate has #139 and #143 but not #141 or #174, so step 127d stays **skipped – pending**, and
11d still checks the old no-Cancel card. Build again for Ko's phone once #141 and #174 merge.

- Free disk at least **12 GB** (`companion_disk_ok` alone allows 8 GB) and MemAvailable at least **4 GB**
  (`scripts/verify.sh --mem-check`).
- The build holds `/workspace/companion/.verify.lock`: `tools/release-apk.sh --native` goes through
  `scripts/verify-native.sh`, which takes it itself, so don't wrap it in `flock`
  ([CONTRIBUTING](../CONTRIBUTING.md#worktrees-on-the-shared-build-box), [APK-DRY-RUN](APK-DRY-RUN.md)).
- **Nothing is published without Ko's yes**: no `gh release`, tag or upload. Only Companion Lead publishes, after Ko
  agrees.
- Move the release-notes range to the build's sha and list the merged PRs.
- Still marked **[FUTURE – PENDING #143]** although #143 merged, in files QA doesn't own: `site/support.html` and
  `docs/fr/MODEL-SETUP-STRINGS.md` (owners: site and FR copy).

## 5. Open questions for Ko

1. **D6 phone model**: which phone and Android version is D6 (DEVICE-MATRIX "D6: adb runbook" still says "Ko to
   confirm")?
2. **Publishing**: once the candidate is built and checked, should it be published as a pre-release for testers, or
   only sideloaded on your phone first?
