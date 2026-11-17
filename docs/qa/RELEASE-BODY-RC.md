# Draft GitHub release body (final RC)

QA, 2026-11-17 (America/Edmonton, UTC−6). Plain-language draft to paste into the GitHub
pre-release for the final RC. This file is a draft in the repo. Fill the placeholders
when the RC APK is built. Do not publish from this page; Companion Lead publishes, and
only after Ko says yes in Lead's chat.

Written against `main` @ **`be0577ff`** (merge of
[#379](https://github.com/kokannadian-killa/Companion-Android/pull/379), after
[#388](https://github.com/kokannadian-killa/Companion-Android/pull/388)).

## Fill at RC time

Replace every `{{…}}` below, then paste the body from **What this build is** downward
into the GitHub pre-release (you can leave this checklist out of the pasted text).

- [ ] `{{VERSION}}` — versionName, for example `0.0.1+abcdefg`
- [ ] `{{SHA}}` — full `main` commit the APK was built from
- [ ] `{{APK_SHA256}}` — sha256 of the APK file
- [ ] `{{APK_SIZE}}` — size in bytes (and a short MiB figure if you like)
- [ ] `{{FROZEN_SCORE}}` — latest untuned fresh-holdout #2 host score out of 160 (how often Maya picks the right action on phrases nobody tuned for; see Known limits; last measured 123/160 = 76.9% with 0/24 false actions, #379, host not phone)
- [ ] `{{M2_SCORE}}` — latest tuned-set host score out of 180 (secondary only; see Known limits; this set was overfit)
- [ ] Kind of build: placeholder (stand-in chat replies) or on-device model
- [ ] APK file name (usually `companion-{{VERSION}}-debug.apk`)
- [ ] Repo verify result (passed / failed, and the counts)
- [ ] If pasting into GitHub, turn the doc links into pages on `{{SHA}}`

---

# Companion test APK {{VERSION}} (debug, pre-release)

- File: `companion-{{VERSION}}-debug.apk` ({{APK_SIZE}})
- sha256: `{{APK_SHA256}}`
- Built from `main` at `{{SHA}}`
- Kind of build: _(placeholder / on-device model — fill at RC time)_

## What this build is

This is a **test pre-release**, not a store listing.

It is a debug-signed test file. It is not a Google Play build, and it is not signed
with a release key.

It runs on 64-bit ARM phones (arm64) with **Android 8 or newer**. It will not install
on a 32-bit phone.

It was built from the project's `main` branch at `{{SHA}}` and checked with the
project's own test script in this repo. _(Fill the verify result at RC time.)_

## What works

These are the things you can try on this build, in the short phone run
([RC-PHONE-TEST.md](RC-PHONE-TEST.md), about 30–45 minutes):

- Install and first setup, including an adult birth year, notifications, and Alarms &
  reminders (so reminders can arrive on time).
- Chat with Maya. On a placeholder build, replies are stand-in text, not a real
  conversation. On an on-device model build, her replies come from a model that
  downloads to the phone (about 1.1 GB, Wi-Fi recommended).
- Notes: add one, list them, and delete one. Each change asks first.
- Reminders, alarms, and timers. A line like "don't remind me…" should be
  treated as chat, not as a cancel (#375).
- Calendar: she opens your calendar with the event filled in. Nothing is saved until
  you tap Save there.
- Open an app you already have (for example Calculator), or offer the Play Store for
  an app you don't have.
- Maya on your home screen (the overlay), including a tap to open the chat and
  hold-to-talk.
- Spoken replies from Settings › Voice, if you turn that on.
- The open-source licences list under Settings › About.

Every action that would change something on your phone shows an **Allow** / **Not now**
card first. Nothing should happen until you tap Allow. Not now leaves things as they
are.

Only **Maya** can be picked as a companion in this build. See Known limits.

## How to install

1. On this GitHub release page, download `companion-{{VERSION}}-debug.apk`.
2. Check its sha256 against `{{APK_SHA256}}` (also in the release's `.sha256` file, if
   one is attached):
   - macOS: `shasum -a 256 companion-{{VERSION}}-debug.apk`
   - Linux: `sha256sum companion-{{VERSION}}-debug.apk`
   - Windows: `certutil -hashfile companion-{{VERSION}}-debug.apk SHA256`
   - On the phone only: skip this check and write **sha256 not checked**.
   If the value is different, don't install it. Write down the value you got and tell
   us.
3. If an older Companion test app is on the phone, uninstall it first.
4. Open the APK. If Android says your browser or Files app isn't allowed to install
   unknown apps, tap Settings, allow installs from that source, and go back. Tap
   Install. If Play Protect warns you, you can choose **More details › Install anyway**.
5. Open Companion. Enter an **adult** birth year, read **Before you chat**, and tap
   **I understand**.
6. Go through the intro pages. When asked, allow **notifications**. When asked about
   **Alarms & reminders**, open that page and turn on **Allow setting alarms and
   reminders**, then press Back. Leave **Want me on your home screen?** off until the
   phone checklist asks you to turn it on.

## How to report a problem

Please use the short phone checklist:
[RC-PHONE-TEST.md](RC-PHONE-TEST.md).

It tells you what to try, what you should see, and how to send PASS / FAIL results
(with your phone model, Android version, the APK file, the sha256, and the `main`
sha). For every fail, add a screenshot or one line about what you saw.

Send the results to the Companion QA & Release chat. You can also use the longer
checklist in [TEST_APK.md](../TEST_APK.md) if you have more time.

Don't use **Send to developer…** in the app for this: the developer email address
isn't set yet, so that mail has no recipient.

## Known limits

These are expected in this test build. Please still tell us if something else goes
wrong.

- **Action accuracy (computer, not phone).** This is how often Maya picks the right
  action on phrases nobody tuned for. On a second untuned set written from scratch
  (fresh holdout #2, #379) the score is **{{FROZEN_SCORE}}/160** (123/160 = 76.9%), and
  she took **no** action on any of the 24 lines that should not trigger one (0/24 false
  actions). That run is on a computer, not on a phone. Calendar, timer and
  delete-a-note requests are still the weakest. For history: the first untuned set
  scored 78/160 (#359), 97/160 after #361 and 101/160 after #375; it is no longer the
  headline because some of it was seen while #361 was scored. A separate tuned set scores
  **{{M2_SCORE}}/180** (last measured 180/180 on #356, host not phone). That tuned set
  was overfit, so it overstates real accuracy.
- **Only Maya can be picked.** Juno, Kai and Rowan are in the app but locked until
  their own art is ready. That is a roster decision still pending, not a crash.
  Settings › Companion shows Maya only.
- **French text.** Scripted companion lines were reviewed in #384 (informal **tu**
  is kept). On a French phone, tool result lines, approval-card summaries and
  tool-failure bubbles in the chat now follow the phone's language (#381, #386),
  and so does the chat card when only the Reminders notifications are off (#388),
  as do the failure lines and many Reminders & Notes lines (#354, #385). Approval
  card buttons are **Autoriser** / **Ouvrir les paramètres** / **Pas maintenant**
  (#385). Some wording is still waiting for a native-speaker review (listed in
  [FR-NATIVE-REVIEW-PACK.md](FR-NATIVE-REVIEW-PACK.md)). A few success lines with
  no display text (a new note, or a successful alarm, timer, calendar or open-app)
  can still fall back to English.
- **No Google Play billing in this file.** This test APK has no store purchase or
  trial. It is always unlocked. The real product ID is still a placeholder, so a
  billing store build is not part of this release. Don't try to pay for this file,
  and don't share it outside the test group.
- **Debug-signed, not a store build.** It is signed with the Android debug key, not a
  release key. It is 64-bit ARM only.
- **Adults only, for now.** If you enter a birth year under 18, the app locks and you
  can't get into the chat.
- **Placeholder chat, if this is a placeholder build.** Replies are stand-in text
  (`You said: "…"` and a few fixed lines). The style sliders don't change those
  replies. The support card may also show more often than it would with the model,
  because there is no model to double-check a borderline message.
- **On-device model, if this is a model build.** The model isn't inside the APK. You
  download it once (about 1.1 GB). Until it is ready, ordinary chat stays in the box,
  but reminders, alarms, timers, notes, calendar and open-app still work. A few
  everyday questions may still get a polite no. That over-refusal was seen on a
  computer, not yet on a phone.
- **Reminders can be late** if Alarms & reminders is off for Companion, or if battery
  saving is on.
- **On Android 14 and 15,** tapping Maya may show a **Tap to open** notification
  instead of opening the chat at once. That's expected. Fail only if tapping that
  notification doesn't open the app either.
- **Repeating reminders from chat** have been checked on a computer, not yet on a
  phone. You can still set a repeat in Settings › Reminders & Notes.
- **The "app is installed" bubble** on the home screen hasn't been tried on a real
  phone yet. Write what you saw.
- **Maya may sit behind the keyboard** on some phones, and she can show over other
  apps, including banking or password apps. Tell us if she blocks a button you need.
  If notifications are off, she can still run with no "Maya is on your home screen"
  notification; you can stop her from the app or by dragging her to ✕.
- **Your phone's own Clock or Calendar app** may treat a filled-in alarm, timer or
  event a little differently. Please tell us your phone model and Android version.
- **A line like "don't remind me…" should stay chat**, not cancel a reminder
  (#375). An explicit "cancel my reminder" still asks first. Nothing should run
  until you tap Allow.

More detail, including known issues marked **[KNOWN]** on the long checklist, is in
[KNOWN-ISSUES.md](KNOWN-ISSUES.md). Please don't treat those as fails unless a step
says so.
