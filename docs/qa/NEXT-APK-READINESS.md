# Next test APK: readiness

QA note, 2026-10-30, refreshed at `b4d52ef`. **The current test APK is the pre-release
[v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb)** (section 4),
built from `main` @ `5465eeb`; what to run on Ko's phone is in [PHONE-CHECKLIST-5465eeb](PHONE-CHECKLIST-5465eeb.md).
This note covers what changed since the earlier candidate `b7fcf19` (#131), which [TEST_APK](../TEST_APK.md) steps
cover each change, and what is still open. Nothing was built for this note. The full change list is in
[RELEASE-NOTES-NEXT](RELEASE-NOTES-NEXT.md).

**Next candidate:** the plan for the build after #215 and #218 merge (what it must include, the exact steps, the
files QA updates afterwards and the measured disk need) is in [section 6](#6-plan-for-the-next-candidate), added at
`fe28624`. Nothing is built yet.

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
| **A crisis message stops her words at once** (model build; K25 fixed): once her words have started to appear, a crisis message stops them straight away. The words already shown stay, ending with **… (stopped)**, and the **Support is available** card follows at once. Any other message sent during a reply is held and sends by itself when she's done (only the newest one; a crisis message replaces it), with **Sends when Maya is done. A message about suicide or self-harm still sends right away, with crisis lines.** under the box (the active companion's name) | #198 (`bf32c97`) | 11k (rewritten by #198 itself; no [KNOWN] mark) |
| **Cancel the model download** (model build only): stops it, deletes only the partial file, back to **Download**; the next try starts from 0% (K21 fixed) | #174 (`ff98ad1`) | 11d |
| **Phone checks before the model downloads and loads** (model build only): a free-space check ("Free up about X GB…"), "not enough memory" on phones with less than 3 GB, "close a few apps" when free memory is low, a smaller context on tighter phones, and a crash-safe load (two loads that never finish stop further tries until Clear storage, a successful load or an app update). K22 is fixed | #143 (`f7933b7`) | 11e, 11l, 11m (no longer pending since #191) |
| **Fewer false PG-13 swaps** (model build only): a health answer listing "age, sex, and overall health" and questions like **What sex is my cat?** are no longer replaced by a fixed PG-13 line; replies agreeing to go further are caught on their own | #141 (`6565e1f`) | 127c, 127d (K23: the model may refuse a few everyday questions; partly fixed by #259 and still open after the 2026-11-05 host re-run, see the #259 row) |
| **Fewer refusals of ordinary questions** (model build only; partial [K23](KNOWN-ISSUES.md#k23) fix): animal-sex answers no longer swapped just for "their sex"; prompts say cat-sex and health get a plain answer; new catches for offering to sext and a G1 slip; 2026-11-05 host re-run cleared C9 on host and most C7; K23 stays open for Kai/off C7, Maya/on C7 filter over-trigger, phone run, and C2 | #259 (`2fca1617`) | 127b–127c |
| **The voice preview in Settings sounds like your companion**: **Preview voice** uses the active companion's voice style; your own sliders and voice still win | #181 (`784592d`) | none (see section 2) |
| **Hello page fits on small screens** (360 × 640 dp) | #135 | 4a (fit added, this PR) |
| **Licences**: LLVM libc++ and OpenMP listed | #144 | 129 (added, this PR) |

Outside the app (public pages, checked by `scripts/check-site.sh`, no phone step): #129, #136, #144, #151, #167. Store
listing: #187 (`fc982eb`) labels chat screenshots 02 and 05 "Example conversation." in LISTING (EN and FR) and
CAPTIONS. That's a store change with no phone step; #186 (`5ae7e69`) retook 02–05 and 08, and only 07 is still open
(TEST_APK "Not covered"). Docs, CI and tooling only: #132, #133, #137, #138 (native APK build path), #140, #142, #147,
#148, #152–#156, #158–#163, #165, #166, #169, #172, #175, #176, #179, #180, #182–#185, #188–#193, #195, #197,
#199–#202. Tests only: #178, #186 (screenshot capture tests and frames), #194 (TTS-never-stored guard, with VOICE.md).

## 2. Changes with no step

- **#134, a voice per companion**: whether her voice sounds higher, and whether System default picks a female-sounding
  voice, is subjective and depends on the phone's installed voices. Suggested owner: **Voice** (a step with what to
  listen for, and which phones have no such voice).
- **#149, the push-to-talk side**: the voice screen's status while the model downloads or loads (progress, **Try
  again**, **Open chat**, status never spoken) has no step; 11g checks only typed text. Loading is short, so the step
  needs a reliable way to catch it (for example during the download in 11c). Suggested owner: **QA**, next pass.
- **#198 on the placeholder build**: the reveal stop and the **Sends when Maya is done.** hint can only be checked
  by hand on the model build (11k). Placeholder replies are a few words shown in well under a second, too fast to
  send a second message during one. #198's unit tests cover both (`CrisisPreemptionTest`, `HeldSendTest`,
  `ChatInputHintTest`). (#139's crisis-during-the-reveal gap, K25, is fixed by #198, `bf32c97`.)
- **#181, the voice preview**: whether **Preview voice** sounds like her spoken replies is by ear, like #134.
  Suggested owner: **Voice**, in the same step as #134.
- **#146, reading stops on a new message** (and Piper's shorter pieces): 117a checks only what is read. Suggested
  owner: **QA**, together with the #149 step.

## 3. What has to merge first

**Nothing.** States from `gh` on 2026-10-30 at about 16:55 (UTC−6, Edmonton), `main` @ `cfa3128`. CI still fails in
about 2 seconds on every branch, `main` included, so "UNSTABLE" isn't a code signal (owner: **Lead**).

**Landed since the last note:** #198 merged as `bf32c97`: a crisis message now stops her words at once
(**… (stopped)**), and other text sent during a reply waits with **Sends when Maya is done. …** and sends by itself. Step
11k checks both; K25 is fixed. Also #186 (`5ae7e69`, store screenshots retaken except 07), #194 (`2506457`, spoken
replies never saved; optional step 120a), #199, #200, #201 (`cfa3128`) and #202 (`52a0f1f`, pending marks removed in
the Play, FAQ, site and French docs). Before them: #174 merged as `ff98ad1`. **Cancel** on the download card: it stops
the download, deletes only the partial file and goes back to **Download**. Step 11d now checks it, and K21 is fixed.
It didn't change 11l or 11m (#143's memory steps, live since #191). Before it: #141 as `6565e1f` (127d live, native
HOLD lifted), #191 as `d8d8f30`, #193 as `3a3ab4b`, #195 as `c04b0d8`. No TEST_APK step is PENDING.

Still open or newly merged, **not blocking a test APK** (needed before a public release):

| Work | Owner | State | Head | Conflicts with `main` | What it changes for users | Steps it unblocks |
|---|---|---|---|---|---|---|
| [#196](https://github.com/kokannadian-killa/Companion-Android/pull/196) `feature/ai-written-label` (EU-AI-OUTPUT-MARKING-SPEC E1) | Actions, with Persona's EN copy | **merged** as `0c6e261` | `0852041` | none (merged) | Only reminders and notes the **chat model** wrote get **Written by Maya (AI)** in **Settings › Reminders & Notes**, and only such a reminder's notification gets **Maya · AI companion**. Typed commands the app understands itself (**remind me in …**, **make a note: …**) count as yours: no label. No setting. Not in v0.0.1-5465eeb | TEST_APK 24a, 24b and 54a (no label, any build); 24c–24f (label, EN and FR, on-device model build only; the placeholder never makes a tool call itself) |

## 4. Building the candidate

**Built and published: v0.0.1-5465eeb.** The placeholder candidate was built from `main` @ `5465eeb` (re-pinned from
`2506457` and `cfa3128`, which both stopped on the memory guard; `cfa3128..5465eeb` is docs only), with
`tools/release-apk.sh` under the lock on 2026-10-30, 17:28–17:35 (UTC−6). Its post-merge verify passed: 3310 tests
passed, 0 failed, 23 skipped; Android Lint 0 errors. Companion Lead published it as the pre-release
[v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb) at 17:36
(UTC−6); QA checked the release with `gh release view` (pre-release, not a draft, target `5465eeb`).

| | |
|---|---|
| File | `companion-0.0.1-5465eeb-debug.apk`, 40058245 bytes |
| sha256 | `58632f7e922f6e3a4256919550c8290fd6d69233e0c5d84506eb70cdd7b88d51` (the release's `.sha256` file and asset digest match) |
| Version | versionName `0.0.1+5465eeb`, versionCode 1; debuggable, `arm64-v8a` |
| Signing | Android Debug certificate (`C=US, O=Android, CN=Android Debug`, SHA-256 `96cb9dd9…161898`); no keystore |
| Build | Placeholder (Echo) build: no on-device model, so the model-only steps are skipped ([PHONE-CHECKLIST-5465eeb](PHONE-CHECKLIST-5465eeb.md)) |

`main` has moved on since: #205 (`b4d52ef`), #208 (`6f453ca`), #207 (`adb6ae3`) and #212 (`b1b6ae0`) are docs only,
but #196 (`0c6e261`, the AI-written label) and #213 (`7eed841`, delete a note by typing, K6 fixed; TEST_APK 17–17f and
26a) change app code, so the next candidate needs `7eed841` or later. The model candidate
(`tools/release-apk.sh --native`) is still to build; it needs the rules below:

- Free disk at least **12 GB** (`companion_disk_ok` alone allows 8 GB) and MemAvailable at least **4 GB**
  (`scripts/verify.sh --mem-check`).
- The build holds `/workspace/companion/.verify.lock`: `tools/release-apk.sh --native` goes through
  `scripts/verify-native.sh`, which takes it itself, so don't wrap it in `flock`
  ([CONTRIBUTING](../CONTRIBUTING.md#worktrees-on-the-shared-build-box), [APK-DRY-RUN](APK-DRY-RUN.md)).
- **Nothing is published without Ko's yes**: no `gh release`, tag or upload. Only Companion Lead publishes, after Ko
  agrees.
- Move the release-notes range to the build's sha and list the merged PRs.
- The #139, #143 and #194 pending marks in the support FAQ (EN, FR), `site/support.html`, the French model-setup
  drafts and the Play declaration docs were removed by #202 (`52a0f1f`). No QA-owned doc has a PENDING mark left.

## 5. Open questions for Ko

1. **D6 phone model**: which phone and Android version is D6 (DEVICE-MATRIX "D6: adb runbook" still says "Ko to
   confirm")?
2. **Publishing**: the `5465eeb` placeholder candidate was published as the pre-release v0.0.1-5465eeb (section 4).
   For the model candidate: published the same way, or only sideloaded on your phone first?

## 6. Plan for the next candidate

QA, 2026-10-30 at 19:37 (UTC−6), `main` @ `fe28624`. A plan only: **nothing was built, and no Gradle ran** for it.
Merge states and shas are from `gh pr view` at that time.

### 6.1 Target

The placeholder (Echo) candidate is built from `main` **once #215 and #218 have both merged** (the sha is TBD). It must
include:

| PR | What | Merged as |
|---|---|---|
| #196 | AI-written label on items the chat model wrote (E1) | `0c6e261` |
| #213 | Delete a note by typing (K6 fixed) | `7eed841` |
| #209 | Calendar reply matches the card (K24 fixed); "within two minutes of tapping Allow" card endings | `1b8b499` |
| #211 | Reported reply starts with "AI-generated: " in the report text | `baa272e` |
| #206 | French held-Send hint (`values-fr`) | `70bdea9` |
| #214 | K7-PHONE-TEST (docs) | `2b055b0` |
| #219 | French typography rule, §3.5 draft (docs) | `b7a0933` |
| #221 | EU spec: E1 on `main` (docs) | `26c4dac` |
| #222 | BRIEF and KO-DECISIONS P16: French UI strings (docs) | `90366f3` |
| #216 | PHONE-CHECKLIST-NEXT, TEST_APK 17c/17d PENDING #218, K24 fixed (docs) | `e470385` |
| #223 | REPORTING §6 "Companion's reply:" (docs) | `fe28624` |
| #215 | Bare **delete a note** asks which note (`feature/delete-note-askfor`) | **TBD** (open) |
| #218 | Note-match replies plain, no "couldn't" wrap (`feature/k6-match-replies`) | **TBD** (open, draft) |

Before they merge, their authors still need to sort out two conflicts. Each was checked read-only with
`git merge-tree` against `fe28624`:
- #215 conflicts with `main` in `PersonaOverclaimTest.kt`.
- #218 conflicts in `docs/TEST_APK.md` rows 17c and 17d, where #216 added the PENDING #218 text. Take #218's side.

Lead merges both. Build only after that.

### 6.2 Steps (QA)

1. **Pin the sha.** `git fetch origin`, then record `main`'s sha (`<SHA>`). Check with `gh pr view 215 218` that both
   show MERGED and that their merge commits are ancestors of `<SHA>`. Use a detached worktree
   `/tmp/qa-main-<SHA>` (`git worktree add --detach`), as for `5465eeb`.
2. **Wait for the guards.** `source /workspace/companion/env.sh`. Start only when `companion_disk_ok` passes
   (≥ 8192 MiB free on `/`) **and** MemAvailable is ≥ 4096 MiB. If either fails, or a run exits 3 on its own guard,
   wait 300 s and try again, up to 8 tries.
3. **One lock, never nested.** `scripts/verify.sh` and `tools/release-apk.sh` take `/workspace/companion/.verify.lock`
   themselves, so don't wrap them in `flock`. Use `flock` only for a bare Gradle command, which this plan doesn't
   need. Never run `gradlew --stop`, `pkill` or `killall`.
4. **Gradle settings.** `--no-daemon`, at most 2 workers (`--max-workers=2`, `GRADLE_OPTS` from `env.sh`) and the
   worktree's own build dir (`<worktree>/.verify-build`). verify.sh sets all three.
5. **Verify.** `bash scripts/verify.sh --out /tmp/qa-cand-<SHA>/verify.md --no-build-cache`. It must pass: tests
   0 failed, Lint 0 errors.
6. **Candidate.** `bash tools/release-apk.sh --dist /workspace/companion/wt-qa/.verify-build/candidate-<SHA> --out
   …/candidate-<SHA>/verify-summary.md`. This runs verify.sh again under the lock and builds the placeholder (Echo)
   `playDebug` APK: debug-signed with the Android Debug certificate, `arm64-v8a` only, **no keystore**. It writes
   `companion-0.0.1-<SHA>-debug.apk`, its `.sha256`, the release notes and the verify summary. It only **prints**
   the `gh release create` command and never runs it.
7. **Read back** the following (the `5465eeb` run's record is the model):
   - the file and its size in bytes, and `sha256sum`;
   - from `aapt2 dump badging`: versionName `0.0.1+<SHA>`, versionCode 1, `application-debuggable` and
     `native-code: 'arm64-v8a'`;
   - from `apksigner verify --print-certs`: `CN=Android Debug`, SHA-256 `96cb9dd9…161898`;
   - from the verify summary: test counts (passed, failed and skipped) and Lint (errors, and warnings not in the
     baseline).
8. **Report.** Post the details on the PR, and send them to Companion Lead. **Lead publishes. QA never tags, never
   runs `gh release`, and never uploads.**
9. **After Lead publishes:**
   - Fill PHONE-CHECKLIST-NEXT's `TBD-…` fields (tag, sha, file, bytes, sha256, versionName and build kind).
   - Flip the **PENDING #215** and **PENDING #218** rows there and in TEST_APK 17c, 17d and 17f to normal rows, with
     the merge shas. Check the text against the code at `<SHA>`.

### 6.3 Files QA updates afterwards

- [PHONE-CHECKLIST-NEXT](PHONE-CHECKLIST-NEXT.md): TBD fields, and the #215 and #218 rows.
- [TEST_APK](../TEST_APK.md): 17c, 17d and 17f.
- [RELEASE-NOTES-NEXT](RELEASE-NOTES-NEXT.md): the range to `<SHA>`, the #215 and #218 entries and link refs, and the
  published release.
- This readiness note: section 4 for the new pre-release.
- [KNOWN-ISSUES](KNOWN-ISSUES.md): K6, with #218's plain replies and #215's ask.

### 6.4 Disk need

Free space on `/` at 19:37 (UTC−6): **5237 MiB**, below the 8192 MiB guard, so the build can't start now.
MemAvailable: **9129 MiB**.

**Measured** read-only with `du -sm`, `df -B1M` and `find -newermt`. Nothing was deleted.

| What | Size | Source |
|---|---|---|
| One candidate worktree after verify + release-apk (`/tmp/qa-main-5465eeb`) | **621 MiB** | `du -sm` |
| …of which its build dir `.verify-build` | 596 MiB | `du -sm` |
| …of which sources (without `.verify-build`) | 26 MiB | `du -sm` |
| Other build worktrees, for comparison: `c04b0d8`, `f7933b7`, `fc982eb`, `qa-notes-2`, `qa-notes-5ea` | 615–619 MiB each | `du -sm` |
| Candidate output dir (`.verify-build/candidate-5465eeb`: APK, `.sha256`, notes, summary) | 39 MiB | `du -sm` |
| Gradle caches written during the `5465eeb` verify + candidate (17:15–17:36): `build-cache-1` 26 MiB, `9.6.0` 5 MiB, `modules-2` 0 | **31 MiB** | `find -newermt` file sizes |
| Gradle caches written since then (17:36–19:37, other teams' runs) | 175 MiB | `find -newermt` file sizes |
| Gradle user home total (`/workspace/companion/.gradle`; `caches` 7697 MiB) | 7971 MiB | `du -sm` |
| Free disk at the `5465eeb` starts (`run.log`): verify 10940 MiB, candidate 12299 MiB | — | run log |

The two start values in the last row went **up** between runs, because other agents freed space. So they don't show
the build's own peak, and the peak isn't measured.

**Estimate.** One placeholder candidate leaves about **0.7–0.8 GiB** on disk: 621 MiB worktree, plus 39 MiB of
output, plus about 31–175 MiB of cache growth. The transient peak (Kotlin and D8 intermediates, Lint, test reports
and temp files before Gradle cleans up) is **estimated** at 1–2 GiB more, so about **3 GiB** in total. That's
headroom, not a measured number.

**Recommended floor.** Keep the existing guard. `companion_disk_ok`, `verify.sh --disk-check` and lock-guard
(which calls `verify.sh --disk-check`) all need ≥ **8192 MiB** free on `/`; memory needs ≥ **4096 MiB**. 8 GiB is
about 2.7× the estimated 3 GiB peak, and leaves room for other agents writing at the same time. Expect about
7.4 GiB or more free after the run. Don't lower the guard for this build.

The model build (`--native`) is different: section 4's rule of ≥ 12 GB still applies.

Disk can be freed only with Ko's yes. Six finished `/tmp/qa-*` build worktrees measure about **3709 MiB** together:
`qa-main-5465eeb` 621, `c04b0d8` 619, `f7933b7` 618, `fc982eb` 617, `qa-notes-2` 615 and `qa-notes-5ea` 619. That
would bring `/` back above the guard, but **nothing is deleted without Ko's yes**.
