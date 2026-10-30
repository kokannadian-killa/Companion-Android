# Next test APK: readiness

QA note, 2026-10-30. The last test-APK candidate was built at `b7fcf19` (#131) and is now stale. This note covers what
changed since then on `main` (`fc982eb`), which [TEST_APK](../TEST_APK.md) steps cover each change, and what has to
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
| **Tools work before the model is ready** (K19): reminders, alarms, timers and notes, and a typed yes/no on the card, while the model is missing or loading; a command missing a detail asks for the whole command in one message. **A crisis message stops a reply being generated**, and the card shows at once. **Time limits on slow replies**: 60 s to the first words, then 45 s; with nothing usable she says **Sorry, that was taking too long on this phone…**. The notifications-off card now ends **If you do it in the next couple of minutes, I'll finish up then; after that, just ask me again.** | #139 (`c4b829e`) | 10b, 10c, 10g, 65 and 11h (from #139 itself); 11a, 11j and 11k come from the #139 TEST_APK delta PR (`feature/test-apk-139`). Until that lands, 11h, 11j and 11k still say PENDING #139 on `main` |
| **Hello page fits on small screens** (360 × 640 dp) | #135 | 4a (fit added, this PR) |
| **Licences**: LLVM libc++ and OpenMP listed | #144 | 129 (added, this PR) |

Outside the app (public pages, checked by `scripts/check-site.sh`, no phone step): #129, #136, #144, #151, #167. Store
listing: #187 (`fc982eb`) labels chat screenshots 02 and 05 "Example conversation." in LISTING (EN and FR) and
CAPTIONS. That's a store change with no phone step; the retake of 02 and 05 is still open (TEST_APK "Not covered").
Docs, CI and tooling only: #132, #133, #137, #138 (native APK build path), #140, #142, #147, #148, #152–#156,
#158–#163, #165, #166, #169, #172, #175, #176, #179, #180, #182–#185, #188, #189.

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
- **#146, reading stops on a new message** (and Piper's shorter pieces): 117a checks only what is read. Suggested
  owner: **QA**, together with the #149 step.

## 3. What has to merge first

States from `gh` on 2026-10-30 at about 14:25 (UTC−6, Edmonton). #139 merged at 14:18 as `c4b829e`. CI fails in about 2 seconds on every branch, `main` included, so "UNSTABLE" isn't a
code signal (owner: **Lead**). Conflicts were checked with `git merge-tree` against `main` @ `fc982eb`.

| PR | State | Head | Mergeable | What it changes for users | PENDING steps it unblocks |
|---|---|---|---|---|---|
| [#139](https://github.com/kokannadian-killa/Companion-Android/pull/139) | **merged** as `c4b829e` | `ed960a7` | n/a | Reminders, alarms, timers and notes work before the model is ready (K19); a crisis message stops a reply being generated; time limits on slow replies (60 s to first words, 45 s after) | 11h, 11j, 11k (drop their PENDING marks once the release notes list #139), and the K19 part of 11a on `feature/test-apk-139` |
| [#141](https://github.com/kokannadian-killa/Companion-Android/pull/141) | open | `a5af82b` | MERGEABLE (UNSTABLE), no conflicts | PG-13 filter fixes: medical uses of "sex" (like "age, sex, and overall health") no longer swapped for a fixed line | 127d |
| [#143](https://github.com/kokannadian-killa/Companion-Android/pull/143) | open | `f35dfbd` | **CONFLICTING** (DIRTY): `docs/TEST_APK.md` (after #139's TEST_APK edits) | Free-space check ("Free up about X GB…"), "not enough memory" on phones with 3 GB or less, "close a few apps", and a crash-safe load. Its can't-run line needed #139, which is now merged | 11e, 11l, 11m |
| [#174](https://github.com/kokannadian-killa/Companion-Android/pull/174) | open, stacked on #143 | `0013d5a` | **CONFLICTING** (DIRTY): `ModelSetupCard.kt` and `docs/TEST_APK.md` (still on #143's old head `57de7f9`) | **Cancel** on the download card: stops it and deletes only the partial file (K21) | None marked PENDING yet. Step 11d and K21 need rewriting for the button when it lands (QA) |

**Blockers left** for a candidate worth building for Ko's phone: #141 (independent), then #143, then #174. #139 is
in, so the #139 TEST_APK delta PR (`feature/test-apk-139` @ `aa572ed`) is being opened. It updates 11a (K19, a command missing a detail and a typed **no** without the model), 11j
(both "too long" cases and the stop reasons) and 11k (send the crisis message during the typing bubble). It merges
cleanly with `main` @ `fc982eb`.

## 4. Before building

A post-merge verify on `main` @ `fc982eb` is running separately, and a candidate is being built from `main` after
it passes. That candidate has #139 but not #141, #143 or #174, so steps 127d, 11e, 11l and 11m stay **skipped –
pending**. Build again for Ko's phone once those three merge.


- Free disk at least **12 GB** (`companion_disk_ok` alone allows 8 GB) and MemAvailable at least **4 GB**
  (`scripts/verify.sh --mem-check`).
- The build holds `/workspace/companion/.verify.lock`: `tools/release-apk.sh --native` goes through
  `scripts/verify-native.sh`, which takes it itself, so don't wrap it in `flock`
  ([CONTRIBUTING](../CONTRIBUTING.md#worktrees-on-the-shared-build-box), [APK-DRY-RUN](APK-DRY-RUN.md)).
- **Nothing is published without Ko's yes**: no `gh release`, tag or upload. Only Companion Lead publishes, after Ko
  agrees.
- Move the release-notes range to the build's sha and list the merged PRs.

## 5. Open questions for Ko

1. **D6 phone model**: which phone and Android version is D6 (DEVICE-MATRIX "D6: adb runbook" still says "Ko to
   confirm")?
2. **Publishing**: once the candidate is built and checked, should it be published as a pre-release for testers, or
   only sideloaded on your phone first?
