# Next test APK: readiness

QA note, 2026-10-30, refreshed at `c04b0d8`. The last test-APK candidate was built at `b7fcf19` (#131) and is now stale. This note covers what
changed since then on `main` (`c04b0d8`), which [TEST_APK](../TEST_APK.md) steps cover each change, and what has to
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
| **Tools work before the model is ready** (K19): reminders, alarms, timers and notes, and a typed yes/no on the card, while the model is missing or loading; a command missing a detail asks for the whole command in one message. **A crisis message stops a reply being generated**, and the card shows at once. **Time limits on slow replies**: 60 s to the first words, then 45 s; with nothing usable she says **Sorry, that was taking too long on this phone…**. The notifications-off card now ends **If you do it in the next couple of minutes, I'll finish up then; after that, just ask me again.** | #139 (`c4b829e`) | 10b, 10c, 10g, 65 and 11h (from #139 itself); 11a, 11j and 11k come from the #139 TEST_APK delta PR #191 (`feature/test-apk-139`). #191 merged as `d8d8f30` |
| **Phone checks before the model downloads and loads** (model build only): a free-space check ("Free up about X GB…"), "not enough memory" on phones with less than 3 GB, "close a few apps" when free memory is low, a smaller context on tighter phones, and a crash-safe load (two loads that never finish stop further tries until Clear storage, a successful load or an app update). K22 is fixed | #143 (`f7933b7`) | 11e, 11l, 11m (no longer pending since #191) |
| **Fewer false PG-13 swaps** (model build only): a health answer listing "age, sex, and overall health" and questions like **What sex is my cat?** are no longer replaced by a fixed PG-13 line; replies agreeing to go further are caught on their own | #141 (`6565e1f`) | 127c, 127d (K23: the model may still refuse) |
| **The voice preview in Settings sounds like your companion**: **Preview voice** uses the active companion's voice style; your own sliders and voice still win | #181 (`784592d`) | none (see section 2) |
| **Hello page fits on small screens** (360 × 640 dp) | #135 | 4a (fit added, this PR) |
| **Licences**: LLVM libc++ and OpenMP listed | #144 | 129 (added, this PR) |

Outside the app (public pages, checked by `scripts/check-site.sh`, no phone step): #129, #136, #144, #151, #167. Store
listing: #187 (`fc982eb`) labels chat screenshots 02 and 05 "Example conversation." in LISTING (EN and FR) and
CAPTIONS. That's a store change with no phone step; the retake of 02 and 05 is still open (TEST_APK "Not covered").
Docs, CI and tooling only: #132, #133, #137, #138 (native APK build path), #140, #142, #147, #148, #152–#156,
#158–#163, #165, #166, #169, #172, #175, #176, #179, #180, #182–#185, #188–#193, #195. Tests only: #178.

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

States from `gh` and the shared build box on 2026-10-30 at about 15:25 (UTC−6, Edmonton), against `main` @ `c04b0d8`.
Conflicts were checked with `git merge-tree` against `main`. CI still fails in about 2 seconds on every branch, `main`
included, so "UNSTABLE" isn't a code signal (owner: **Lead**).

**Landed since the last note:** #141 merged as `6565e1f` (PG-13 filter fixes; it lifts the native-candidate HOLD,
and 127d is no longer pending). #191 merged as `d8d8f30` (the #139/#143 TEST_APK delta: 11a, 11e, 11h and 11j–11m
are no longer pending, K22 fixed). Also merged: #193 (`3a3ab4b`, the previous version of this note) and #195
(`c04b0d8`, docs only). Earlier: #143 as `f7933b7`. No TEST_APK step is marked PENDING on `main` any more.

| Work | Owner | State | Head | Conflicts with `main` @ `c04b0d8` | What it changes for users | Steps it unblocks |
|---|---|---|---|---|---|---|
| [#174](https://github.com/kokannadian-killa/Companion-Android/pull/174) Cancel on the download card | Voice | open, MERGEABLE. Restacked at 15:16 (merged `f7933b7`, resolving `ModelSetupCard.kt`, then `c04b0d8`, no rebase). Its full verify is blocked by the low-disk guard (7526 MiB free on /, needs 8192 MiB) | `3d32b97` | none | **Cancel** on the download card while it downloads: stops the download (or the wait before a retry), deletes only that download's `.part` file and goes back to **Download**; downloading again starts from zero (K21) | **11d** (QA rewrites it: it now says there's no way to stop the download) and **K21** (closed). It doesn't touch 11l or 11m (#143's memory steps, already live) or TEST_APK itself |
| [#186](https://github.com/kokannadian-killa/Companion-Android/pull/186) Store screenshots, native retake | Store screenshots (`wt-retake`) | open, MERGEABLE; re-rendered 02 and 05 with the #187 captions (`ba99d82`, 14:23); no re-verify posted yet | `ba99d82` | none | Play screenshots 02–05 and 08 retaken on the native build | No phone step; closes TEST_APK "Not covered › Store screenshots" |
| `feature/ai-written-label` (EU-AI-OUTPUT-MARKING-SPEC E1) | Actions, with Persona's EN copy | pushed at 15:16, **no PR yet**; #195 added the French label drafts | `76be55a` | none (clean `merge-tree`) | Model-written reminders and notes get an AI-written label in **Settings › Reminders & Notes** and on their notification | None is PENDING; QA adds steps next to 24 and 54 when it lands |

**Blocker left** for a candidate worth building for Ko's phone: **#174 only** (Lead, 2026-10-30). #186 and the
AI-written label don't block a test APK but should land before a public release.

## 4. Before building

The candidate is on **HOLD** until #174 merges (Lead). Then: a post-merge verify on `main` under the lock, and a
candidate with the model (`tools/release-apk.sh --native`), now that #141 has landed. The disk is the current
blocker for any Gradle run: about 7.4 GB free at 15:16, under verify's 8 GB guard; cleanup needs Ko's yes.

- Free disk at least **12 GB** (`companion_disk_ok` alone allows 8 GB) and MemAvailable at least **4 GB**
  (`scripts/verify.sh --mem-check`).
- The build holds `/workspace/companion/.verify.lock`: `tools/release-apk.sh --native` goes through
  `scripts/verify-native.sh`, which takes it itself, so don't wrap it in `flock`
  ([CONTRIBUTING](../CONTRIBUTING.md#worktrees-on-the-shared-build-box), [APK-DRY-RUN](APK-DRY-RUN.md)).
- **Nothing is published without Ko's yes**: no `gh release`, tag or upload. Only Companion Lead publishes, after Ko
  agrees.
- Move the release-notes range to the build's sha and list the merged PRs.
- Still marked **[FUTURE – PENDING #139]** or **[FUTURE – PENDING #143]** although both merged, in files QA doesn't
  own: `docs/SUPPORT-FAQ.md`, `site/support.html` and `docs/fr/MODEL-SETUP-STRINGS.md` (owners: support/site and FR
  copy).

## 5. Open questions for Ko

1. **D6 phone model**: which phone and Android version is D6 (DEVICE-MATRIX "D6: adb runbook" still says "Ko to
   confirm")?
2. **Publishing**: once the candidate is built and checked, should it be published as a pre-release for testers, or
   only sideloaded on your phone first?
