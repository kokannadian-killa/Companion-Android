# Next test APK: readiness

QA note, 2026-10-30, refreshed at `b4d52ef`. **The current test APK is the pre-release
[v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb)** (section 4),
built from `main` @ `5465eeb`; what to run on Ko's phone is in [PHONE-CHECKLIST-5465eeb](PHONE-CHECKLIST-5465eeb.md).
This note covers what changed since the earlier candidate `b7fcf19` (#131), which [TEST_APK](../TEST_APK.md) steps
cover each change, and what is still open. Nothing was built for this note. The full change list is in
[RELEASE-NOTES-NEXT](RELEASE-NOTES-NEXT.md).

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
| **Fewer false PG-13 swaps** (model build only): a health answer listing "age, sex, and overall health" and questions like **What sex is my cat?** are no longer replaced by a fixed PG-13 line; replies agreeing to go further are caught on their own | #141 (`6565e1f`) | 127c, 127d (K23: the model may still refuse) |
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
