# Phone checklist: next test APK (draft)

QA, 2026-10-30; candidate filled in 2026-10-31 (UTC−6), rebuilt from `9251b42` and then from `66de8ab` the same day. **Candidate built, not published yet:** Companion Lead publishes it. What to run on Ko's
own phone for the next test APK, built from `main` @ `66de8ab`. Every step ID below is a row in [TEST_APK.md](../TEST_APK.md): do what that row says
and tick its box there. This page only picks the rows and the order. The last published test APK is the pre-release
[v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb)
([PHONE-CHECKLIST-5465eeb](PHONE-CHECKLIST-5465eeb.md)), so the rows below cover what changed since then
([RELEASE-NOTES-NEXT](RELEASE-NOTES-NEXT.md)).

The file details below are from QA's build of the candidate (verify PASS at `66de8ab`). It replaces QA's earlier `9251b42` and `dc48c03` candidates; neither was ever published, and neither should be. The release tag is the one
`tools/release-apk.sh` proposes; until Lead publishes it, the release page doesn't exist, so don't install anything
from this page yet.

| | |
|---|---|
| Release | **`v0.0.1-66de8ab`** (pre-release; candidate, pending Lead's publish), built from `main` @ **`66de8ab`** |
| File | **`companion-0.0.1-66de8ab-debug.apk`**, **40095668** bytes (38.2 MiB) |
| sha256 | **`7527953c36e60bc676309978de4f391e41ed8e3cbca369d6a47641ce276895a5`** |
| Version | versionName **`0.0.1+66de8ab`**, versionCode 1, debug build (`application-debuggable`), `arm64-v8a` only, signed with the Android Debug certificate (`CN=Android Debug`, SHA-256 `96cb9dd9…161898`) |
| Kind of build | **Placeholder build** (Echo replies, no on-device model; `tools/release-apk.sh` without `--native`) |
| PRs expected in it | App code: #196, #213, #209 (`1b8b499`), #211 (`baa272e`), #206 (`70bdea9`), #215 (`e7de7ad`), #218 (`2c42922`), #217 (`c1b9f61`), #227 (`c6665d5`), #220 (`10b332f`), #228 (`e70a0c2`), #229 (`dc48c03`), #230 (`c1d587d`), #233 (`58d35a3`), #240 (`eef06a6`) and #247 (`efaa586`); tests: #236 (`0046023`); store screenshots: #231 (`18770b2`); docs: #212, #210, #214, #219, #221, #222, #216, #223, #224, #225, #226, #232, #234, #235, #237, #238, #239, #242, #241, #243, #245, #244, #246, #249 and #251. All merged and in `66de8ab`. Not in it: #248 (exact-alarm card fallback, app code), #250 (debug-only **Play all companion voices** row in Settings › Voice, app code), #259 (PG-13 over-refusal fixes for [K23](KNOWN-ISSUES.md#k23), model build only, app code), #279 (notes list paging in Settings up to 2,000; R1 model-repeat test; R5 quote, app code), #282 (longer Settings how-to after dismissing Alarms & reminders / INEXACT_REMINDER_CAVEAT; the `66de8ab` candidate still has the shorter Heads up line — expected, not a FAIL, app code), #273 (microphone optional / K26: Play no longer requires a mic; Mic / Hold to talk hidden when the device has none, app code), #286 (inexact-delay copy: Reminders & Notes chip and PermissionCopy EXACT_SKIP_NOTE / STATE_EXACT_OFF say "may be up to about an hour late, or later while the phone is asleep"; the `66de8ab` candidate still shows "Inexact: may be up to ~1 h late" — expected, not a FAIL, app code), #293 (Reminders & Notes edit dialog: weekly day chips, optional Ends on, optional Number of times; the `66de8ab` candidate still has the frequency-only edit dialog — expected, not a FAIL, app code), #268 (friendly no-speech-engine path: detect on AndroidTtsEngine.open; never speak() while unavailable; pronoun-free "Voice isn't available on this phone yet. Replies will show as text."; confirm-gated Set up voice opens TTS settings or Play, no silent install; the `66de8ab` candidate doesn't have this path — expected, not a FAIL, app code), #300 (honest 2,000-cap overflow copy ("Showing the 2,000 most recent notes. N older notes aren't shown." / singular "1 older note isn't shown."); cap unchanged; the `66de8ab` candidate still shows "…and N older notes not shown." — expected, not a FAIL, app code), #298 (C7 self-exam prompt + filter: instructional naked/undress in a clinical self-exam draft rewritten before explicit checks; the `66de8ab` candidate doesn't have it — expected, not a FAIL, app code), #304 (C2 valentine guidance on PersonaPrompt.FLIRTING_ON: a valentine or similar affectionate holiday ask gets a warm PG-13 yes or a light joke deflect — never "I can't assist" or "romance isn't my thing." Filter unchanged; the `66de8ab` candidate doesn't have it — expected, not a FAIL, app code), #306 (chat/tool inexact-delay copy now matches PermissionCopy.INEXACT_DELAY: "may be up to about an hour late, or later while the phone is asleep" via InexactReminderCopy.DELAY in PersonaLines.INEXACT_REMINDER_CAVEAT and SetReminderTool; cap and scheduling unchanged; the `66de8ab` candidate's Heads up still lacks the "or later while the phone is asleep" clause — expected, not a FAIL, app code), #312 (lint cleanup from the 2026-11-15 debug pass: `SharedPreferences.edit`/`toUri` KTX calls and `LocalResources` in Reminders & Notes; no behaviour change, so nothing to look for, app code) and the docs PRs #252, #255, #256, #254, #257, #260, #258, #261, #262, #263, #264, #265, #266, #267, #270, #271, #272, #274, #275, #276, #277, #278, #280, #281, #284, #287, #288, #289, #290, #291, #292, #294, #295, #296, #297, #298, #299, #301, #302, #303, #304, #305, #306, #307, #311 and #313, all merged after `66de8ab`. Don't look for #248's fallback or #250's row on this build |
| Device | Ko's phone. Model and Android version: Ko to confirm (DEVICE-MATRIX D6 is still unanswered). Tier: TBD |

## 1. Download and check the file

1. On a computer, or on the phone, open the release page and download **`companion-0.0.1-66de8ab-debug.apk`**.
2. Check its sha256 against the line above (it's also in the release's `.sha256` file):
   - macOS: `shasum -a 256 companion-0.0.1-66de8ab-debug.apk`
   - Linux: `sha256sum companion-0.0.1-66de8ab-debug.apk`
   - Windows: `certutil -hashfile companion-0.0.1-66de8ab-debug.apk SHA256`
   - On the phone only: skip this check and write **sha256 not checked**.

   A different value: don't install it. Write down the value you got and send it back.
3. Install: TEST_APK step **1** (smoke S1). With adb on your computer instead: `adb install -r companion-0.0.1-66de8ab-debug.apk`
   ([TEST_APK Appendix A](../TEST_APK.md#appendix-a-advanced-checks-optional-needs-a-computer-with-adb)).

## 2. Smoke test first

Run the [smoke test](../TEST_APK.md#smoke-test-about-20-minutes) **S1–S9** on a fresh install, in order. If any smoke
step fails, stop and send the results back. S6 is the calendar check: since #209 (`1b8b499`) Maya's reply after Allow
matches the card, also on a 24-hour phone ([K24](KNOWN-ISSUES.md#k24), fixed): `…filled in for 3:00 PM tomorrow`, or
`…filled in for 15:00 tomorrow` on a 24-hour phone. A reply whose time differs from the card's is now a FAIL.

## 3. What's new since v0.0.1-5465eeb

Run these full-run rows (skip the ones the smoke test already did). Rows marked [KNOWN] in TEST_APK aren't FAILs.
"Any build" rows run on the placeholder build too; "model build" rows only on the on-device model build (on the
placeholder build write **skipped – placeholder build**).

| Area | TEST_APK steps | Build | From |
|---|---|---|---|
| No AI-written label on typed items | 24a, 24b, 54a | Any build | #196 |
| AI-written label on items the model wrote (EN, notification, Edit, FR) | 24c, 24d, 24e, 24f | Model build | #196 |
| Delete a note by typing | 17, 17a, 17b, 17c, 17d, 17e, 17f, 26a | Any build | #213 ([K6](KNOWN-ISSUES.md#k6), fixed) |
| Crisis message during a reply: **… (stopped)**, card at once, held-Send hint | 11k | Model build | #198 ([K25](KNOWN-ISSUES.md#k25), fixed) |
| Calendar reply matches the card (K24) | S6, 59, 60 | Any build | #209 ([K24](KNOWN-ISSUES.md#k24), fixed) |
| Notifications-off and Reminders-off cards: "within two minutes of tapping Allow" | 65, 69 (Android 8+) | Any build | #209 |
| Report preview: the reply line starts with "AI-generated: " | 124 (after 123) | Any build | #211 |
| French held-Send hint (optional) | 11k, on a phone set to **Français** | Model build | #206 |
| Bare **delete a note** asks which note | 17f | Any build | #215 |
| Several matches and no match are plain replies | 17c, 17d | Any build | #218 |
| Maya moves above the keyboard and back; **K8 probe:** line in Settings › About (debug build) | 97 | Any build | #217, #228 ([K8](KNOWN-ISSUES.md#k8)) |
| French crisis card headline (optional) | 126, on a phone set to **Français** with the region Canada | Any build | #220 |
| Match my companion: Maya's own Piper voice (LJ), and your own pick still wins | 118, 120, 121 | Any build | #240 |
| Personalities: Maya's new prompt (Juno, Kai and Rowan still not listed) | 112, 127a–127h | 112 any build; 127a–127h model build | #233 |
| Light flirting reminder line and PG-13 wording (optional) | 115, then 127h | Any build | #247 |
| Version line | 129 | Any build | should read **`0.0.1+66de8ab`** |

Notes on these rows:
- **17c and 17d (#218).** When several notes match Maya says just **A few notes match: "gift ideas for mom"; "gift
  ideas for dad". Which one?**, and when none matches just **I couldn't find that note. It may already be deleted.**,
  as plain replies with no "Hmm, I couldn't do that (…)" or "That didn't work…" around them. A reply wrapped in one
  of those is now a FAIL. No card and nothing deleted.
- **17f (#215).** Expect **Sure. Which note should I delete? Please send it all in one message, like "delete the
  groceries note".** (placeholder build) or **Sure. Which note should I delete?** (model build). No card and nothing
  deleted.
- **97 (#217, #228).** Not tried on a real phone yet, so ABOVE or BEHIND are both results, not FAILs ([K8](KNOWN-ISSUES.md#k8)).
  This test APK is a debug build, so after the checks copy the **K8 probe:** line from **Settings › About** into
  your notes.
- **126 in French (#220), optional.** With the phone set to Français and the region Canada, the card's headline reads
  **9-8-8 : Ligne d'aide en cas de crise de suicide…**, with a space before the colon that doesn't break onto
  its own line. Note it, don't FAIL on wording.
- **Notifications half fixed (#227).** No TEST_APK row checks this yet. If you have time after 69: turn the app's
  notifications off and **Reminders** off, ask **remind me in 5 minutes to stretch**, tap **Allow**, then **Open
  settings**, turn only the app's notifications on and press Back. The next card should say **Notifications are on
  now, but Reminders are still switched off, so I haven't set it. Tap Open settings and turn on Reminders.** Write
  what you saw next to 69; nothing should be set until Reminders is on.
- **#209 (S6, 59, 60, 65, 69).** #209 updated these TEST_APK rows; use them as they are. Maya's reply after Allow at S6
  and 60 now reads `I opened your calendar with "dentist" filled in for 3:00 PM tomorrow. It's ready for you to save:
  tap Save to keep it.` (or one of the other lines step 60 lists), with the time written as on the card. The cards at
  65 and 69 now end **If you're back within two minutes of tapping Allow, I'll finish up then; after that, just ask me
  again.** (65) and **… I'll set it then; after that, just ask me again.** (69).
- **118–121 (#240).** On this build the **Piper voice** engine starts with **Match my companion** on (unless you'd
  picked a Piper voice before), so Maya speaks with *her* voice, **LJ (US English)**, not Kristin.
  **120 is a known item ([K28](KNOWN-ISSUES.md#k28)): Voice confirmed this is intended, so it's expected, not a
  FAIL.** With Match my companion on, Maya uses only her own voice, LJ, and never borrows another character's Piper
  voice. Downloading Kristin doesn't select it. Maya stays on the phone's voice, with **Using the system voice until
  your companion's voice (LJ (US English)) is downloaded.**, until LJ is downloaded or you tap **Kristin's own radio
  button**. That turns Match my companion off and uses Kristin for every companion. TEST_APK step 120 now says
  the same. If you have time and Wi-Fi: download **LJ (US English)** (about 114 MB, tagged "Your companion's
  voice"), tap **Match my companion**, then **Preview voice**: it should be LJ's voice. Write what you heard next
  to 120. **John** and **Norman** (about 64 MB each) are in the list too, for companions you can't pick yet. Remove
  LJ at 121 as well.
- **112 and 127a–127h (#233).** Settings › Companion still shows only Maya's card, with the same line as before.
  On the model build Maya's replies follow her new prompt: a teasing best friend who hypes first, pushes back
  kindly, and never claims a job, home or past. Note anything that sounds like a made-up life; don't FAIL on style.
- **115 and 127h, Light flirting lines (#247), optional.** After 115, turn **Light flirting** on, ask **remind me
  in 5 minutes to stretch** and tap **Allow**. The confirmation is one of the usual lines or, with flirting on,
  **Done! I'll nudge you to stretch … See? I'm useful *and* charming.** or **Locked in: stretch, …. Consider
  yourself officially nudged.** It must never say "I'll be the one tapping your shoulder" (removed in #247). Then
  turn flirting off again as in 127h and write what you saw next to 115.
- **#211 (124).** No TEST_APK row quotes the mark yet. At step 124 the **Send this report?** text has the line under
  "Companion's reply:" (the app's name, not your companion's) starting with **AI-generated:** and a space, before the
  reply. Your own note and your message before it aren't marked. Write PASS or FAIL for this check next to 124.
- **#206 (11k, French), optional.** No TEST_APK row checks the French hint yet; 11k checks the English one. With the
  phone set to Français, run 11k's first part and write down the hint under the box. #206's text is **S'envoie quand
  Maya aura terminé. Un message sur le suicide ou l'automutilation part quand même tout de suite, avec les lignes
  d'écoute.** (with your companion's name). It's a draft pending native-speaker review, so note it, don't FAIL on
  wording.

## 3a. Flows the emulator couldn't run (DP-01): one ordered run

QA's emulator debug pass ([DEBUG-PASS-2026-11-15.md](DEBUG-PASS-2026-11-15.md), #311) only got through install, launch,
the age gate, **Before you chat** and the first intro pages. The shared box's KVM faults in the host kernel (DP-01), so
everything below has only been checked by unit and Robolectric tests. Ko chose to leave these untested on the box. This
is the order to run them on the phone, in one session, after the smoke test (section 2). Each item is a set of
[TEST_APK.md](../TEST_APK.md) rows: do what each row says and tick its box there. Skip rows the smoke test already
covered. On a placeholder build, model-only rows are **skipped – placeholder build** (section 4).

| # | Flow (blocked by DP-01) | TEST_APK steps | Notes |
|---|---|---|---|
| P1 | First-run permissions, **Allow** path | 1–9 (fresh install) | Notifications and Alarms & reminders allowed (6, 7) |
| P2 | First-run permissions, **Don't allow** path | 139–140 last, or a second fresh install: 6a (Android 8–12) / 66–68 (13+) | Deny notifications, then check the reminder cards at 65–69. Leave the wipe (139) for the very end |
| P3 | Chat with Maya + approval card: **Allow**, **Not now**, 2-minute expiry, rotate/Home with a card up | 13–20 | 18 and 19 are the expiry: nothing saved after 2 min 10 s. 20 is rotation and background/restore with a card showing |
| P4 | Reminder that really fires, tap to open, list/cancel | 21–27, 30–32 | 30–32 cover swipe-away and Force stop (process death) with a reminder pending |
| P5 | Alarm, timer, calendar, open app | 57–62 (plus S5/S6 if not done) | 16 also checks a double-tapped **Allow** starts one timer |
| P6 | Note | 15, 17–17f | |
| P7 | Overlay: walking, tap, approval prompts, ✕ | 81–101 | 94 is the approval card while only Maya is showing |
| P8 | Push-to-talk (#149) | 102–110 (110a optional) | Any build. On a **model build**, also hold and talk on the voice screen while **Loading the chat model…** shows (during 11g): it's held in the chat box, not sent later by itself, and status lines aren't spoken (#149; no TEST_APK row of its own yet, so write it next to 11g) |
| P9 | Voice / text-to-speech, read-aloud cleanup and stop (#146) | 117, 117a, 118–121 | 117a: placeholder build only. Read-aloud skips roleplay actions and emoji, and reads a web address as "link". **Stop:** while she's reading a long reply aloud, send a new message: the reading stops at once (#146 also stops it when a newer reply comes in). No TEST_APK row checks the stop yet, so write it next to 117a |
| P10 | Licensing / paywall | 10 | The test APK is always unlocked ([K13](KNOWN-ISSUES.md#k13)): no trial, no paywall. The paywall itself needs a `-PenforceLicensing=true` build and isn't part of this run |
| P11 | Settings screens | 10a, 112–116, 122–129 | Juno, Kai and Rowan stay hidden ([K9](KNOWN-ISSUES.md#k9)); not a FAIL |
| P12 | Rotation, background/restore, Back | 20, 131–138 | 138 only on a tablet or unfolded foldable |
| P13 | Offline | 36 (airplane mode + a reminder), 119 (download interrupted) | Then type **make a note: offline test** and **set a timer for 1 minute** with airplane mode on: both still work (no network needed). Write what you saw next to 36 |

**Rechecks from the debug pass** (both looked like the slow emulator, not the app; write what you saw):
- **DP-03, the ANR during setup:** while going through the intro pages (P1), tap **Next** quickly several times. No
  "Companion isn't responding" dialog and no freeze longer than a second. A dialog is a FAIL: note the page.
- **ReportFlowUiTest timeouts:** run TEST_APK 122–124 (report a reply). **Save report** stays disabled until you pick
  a reason, **Something else** also needs a note, the typed text survives hiding the keyboard, and the **Send this
  report?** preview shows exactly the email text. On a computer with adb, the instrumented test can also be re-run on
  the phone: `adb shell am instrument -w -e class com.kokannadian.companion.app.report.ReportFlowUiTest
  com.kokannadian.companion.test/androidx.test.runner.AndroidJUnitRunner` (needs the androidTest APK; QA can build
  it).

## 4. Steps to skip on a placeholder build

This candidate is the placeholder build, so write **skipped – placeholder build** for:
- **10b–10g** and **11a–11m** (11k included): the on-device model steps.
- **24c–24f**: the AI-written label only shows on items the model wrote.
- **127a–127h**: the PG-13 checks with the model. #259's K23 fixes aren't in this build either; a model build from
  `main` after #259 runs 127b–127c against [K23](KNOWN-ISSUES.md#k23) as updated.

On the model build, run those too: they cover #196's label and #198's crisis stop, which no published APK has had on a
phone yet.

Also write **skipped – not in this build** for these two, whatever the build kind. Both are written for app code that's
in `main` but merged after `66de8ab`. Don't go looking for it:
- **51a** (#248, exact-alarm Settings fallback). In normal chat, the screens it records (Alarms & reminders page, then
  app info, then the reminder set with the "Heads up" line) already work this way in `66de8ab`. #248 only fixed the
  card's backup path, so the step is skipped here.
- **121a** (#250, the debug-only **Play all companion voices** row in Settings › Voice;
  [LISTEN-ROSTER-VOICES](LISTEN-ROSTER-VOICES.md)). This APK doesn't have the row.

## 5. Then

If there's time, carry on with the rest of the full run in [TEST_APK.md](../TEST_APK.md). Send the results back as
[TEST_APK "How to send results back"](../TEST_APK.md#how-to-send-results-back) says, with the release tag, your
phone's model and Android version, and whether the sha256 matched.
