# RC phone test (condensed checklist)

QA, 2026-11-17 (America/Edmonton, UTC−6). One short phone run for an RC build of the whole
app, about **30–45 minutes**. It does not replace [TEST_APK.md](../TEST_APK.md). Each step
points at the matching TEST_APK row(s): use that row if you need the full wording, and tick
**PASS** / **FAIL** (and a short note) here. Don't copy whole TEST_APK sections into the
notes column.

Written against `main` @ **`fb96b491`** (merge of
[#375](https://github.com/kokannadian-killa/Companion-Android/pull/375)). Fill the build
fields when you install the RC APK. The published pre-release
[v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46)
is older than this checklist; don't use it for this run.

## Build under test

| Field | Value |
|---|---|
| Release / versionName | |
| `main` sha | |
| APK file | |
| sha256 | |
| Device (maker + model) | |
| Android version | |
| Tester | |
| Kind of build | ☐ Placeholder (Echo replies) ☐ On-device model |

**Fresh install.** Uninstall any older Companion test app first ([TEST_APK](../TEST_APK.md)
step 1). The sideloaded debug APK is always unlocked (TEST_APK step 10): no trial or
paywall. Check the APK sha256 before installing if you can; if you only have the phone,
write **sha256 not checked**. If any of RC1–RC8 fails, stop and send the results back.

On a **placeholder build**, write **skipped – placeholder build** for the on-device model
download and the model-only rows (TEST_APK 10b–10g, 11a–11p, 127a–127h). This condensed
run does not include those. If this is a model build and the model is not already on the
phone, don't start the 1.1 GB download just for this short run: write **skipped – model
not downloaded** on model-only replies, and still run every tool, overlay, voice and
licences step (those work without the model).

## Features not selectable, or not in this `main`

- **The four companions** are **Maya**, **Juno**, **Kai** and **Rowan**
  (`CompanionRoster`: Maya, then Juno / `adult_woman`, Kai / `young_man`, Rowan /
  `adult_man`). Only Maya is selectable on this `main` (roster gate, #110 /
  [K9](KNOWN-ISSUES.md#k9)): the other three have no shipped art of their own. RC10
  records that. It is the expected result, not a FAIL, and not pending a numbered PR.
[#361](https://github.com/kokannadian-killa/Companion-Android/pull/361) **is in this
`main`**: typo, slang and app-label tolerance in `FallbackIntentParser`. RC26 covers a
typo'd or slang reminder.

[#365](https://github.com/kokannadian-killa/Companion-Android/pull/365) **is in this
`main`**: a line in the chat when the microphone is refused, and **Speak replies** off
stopping a reply mid-read. RC28, RC29.

[#371](https://github.com/kokannadian-killa/Companion-Android/pull/371) **is in this
`main`**: an in-chat **Stop** for read-aloud. RC30.

[#375](https://github.com/kokannadian-killa/Companion-Android/pull/375) **is in this
`main`**: declining a negated reminder such as "don't remind me…". RC27.

[#381](https://github.com/kokannadian-killa/Companion-Android/pull/381) and
[#386](https://github.com/kokannadian-killa/Companion-Android/pull/386) **are in this
`main`**: chat tool lines, approval-card summaries and tool-failure bubbles follow the
phone's language. RC25.

[#385](https://github.com/kokannadian-killa/Companion-Android/pull/385) **is in this
`main`**: French approval-card buttons (**Autoriser** / **Ouvrir les paramètres** /
**Pas maintenant**) in a FlowRow, and French "the phone says no" lines, including the
Reminders channel-off prompt. RC31 and RC32. Those two steps need a real phone:
Robolectric can't measure real line breaks.

[#354](https://github.com/kokannadian-killa/Companion-Android/pull/354) **is in this
`main`**: French tool result lines, approval-card summaries and repeat rules on
**Settings › Reminders & Notes**. The chat-side hook is in [#381](https://github.com/kokannadian-killa/Companion-Android/pull/381)
and [#386](https://github.com/kokannadian-killa/Companion-Android/pull/386), so the chat
should now show those lines in the phone's language when a display text exists. RC25
covers the French spot check.

## Steps

For RC2, the short phone run for Ko (fresh install, update over 2e5fd46, update over be0577f, and what to send if an error screen appears) is [RC2-PHONE-STEPS.md](RC2-PHONE-STEPS.md).

While the 2-minute reminder in RC16 is waiting, do RC17–RC21.

| ID | Action | Expected | TEST_APK | Result |
|---|---|---|---|---|
| RC1 | Install the RC APK (uninstall any older Companion test app first). | It installs. A **Companion** icon appears. If it says "App not installed" or "not compatible", write that down: the test APK is 64-bit only. | 1 / S1 | ☐ PASS ☐ FAIL |
| RC2 | Open it. Enter an adult birth year, then read **Before you chat** and tap **I understand**. | **Before we start** asks **What year were you born?** and says the answer stays on the phone. Then **Before you chat**: she's an AI, the app is for ages 18 and over, it isn't therapy or a crisis service, and crisis lines show if you mention suicide or self-harm. | 2–3 | ☐ PASS ☐ FAIL |
| RC3 | Go through the intro pages. | The first intro page is **Hi, I'm Maya!** with Maya waving. There is **no** **Who would you like to chat with?** page, and no Juno, Kai or Rowan in setup (#110). **Flirting is off unless you turn it on in Settings.** fits without scrolling, even on a small phone. Then **Here's what I can do** and **Our chats stay on your phone**. Placeholder vs model wording follows TEST_APK 4–5. | 4, 4a, 5 | ☐ PASS ☐ FAIL |
| RC4 | When it asks to allow **notifications**, tap **Allow**. On Android 8–12, if this page didn't appear, write **skipped – notifications already on**, or run the blocked-notifications path in TEST_APK 6a if you can. | Android 13+: Android's notification dialog, then the next page. Android 12 and older: no dialog; the in-app page appears only if notifications are off (TEST_APK 6a). | 6 / 6a | ☐ PASS ☐ FAIL ☐ skipped |
| RC5 | When it asks about **Alarms & reminders**, tap the button, turn on **Allow setting alarms and reminders** (`canScheduleExactAlarms` / exact alarms), then press Back. If this page didn't appear, write **already on** and still confirm in RC16 that a new reminder has no late "Heads up" line. The in-chat Settings fallback is TEST_APK 51 and 51a (optional in this short run). | Android's Alarms & reminders page opens. After Back, the app continues. If the permission was already on (common on Android 12–13; usually asked on 14+), this page doesn't appear. | 7 (51, 51a optional) | ☐ PASS ☐ FAIL ☐ skipped |
| RC6 | On **Want me on your home screen?**, leave the switch **off** and finish. | The page explains that she can walk along the bottom of the screen and never listens from the home screen. You land in the chat. No sign-in, crash or paywall. | 8 | ☐ PASS ☐ FAIL |
| RC7 | Look at the top of the chat, then type **hi** and send. | Maya's name, with **AI companion · not a human** under it, and a **Settings** button. One banner: placeholder build, **Test build: you're not chatting with a person, and chat replies are a placeholder, not AI.**; on-device model build, **You're chatting with an AI, not a person…**. A reply appears (placeholder: `You said: "hi"…`; model: a short greeting in her own words). No crash. | 9 | ☐ PASS ☐ FAIL |
| RC8 | Open **Settings** and find the unlock line. | **Unlocked. Thank you! Tap to restore a purchase.** You're never asked to pay. (Debug test APK only.) | 10 | ☐ PASS ☐ FAIL |
| RC9 | Still in **Settings › About**: check the version line, then tap **Open-source licences**. Tap any row, then **Show full text**. | A version line like `0.0.1+abc1234` that matches this APK. A list that starts "This app uses the open-source software, models and data below…", including sherpa-onnx, llama.cpp, Qwen, Piper voices and CMUdict, plus LLVM libc++ and the LLVM OpenMP runtime. Each row opens its licence. This test APK has **no** "Notices included in Google Play libraries" section (billing builds only). | 129 / S9 | ☐ PASS ☐ FAIL |
| RC10 | **Settings › Companion**: look at the companion list. | Only **Maya** is listed (name and "Bright and playful. Teases you, then cheers you on."), with **no** radio button. There is no Juno, Kai or Rowan to pick (#110 / [K9](KNOWN-ISSUES.md#k9)). The roster still defines those three; they come back once their own art ships. **FAIL** only if a gated companion is selectable, or if Maya is missing. | 112 | ☐ PASS ☐ FAIL |
| RC11 | In the chat, type **make a note: buy oat milk**. Don't tap the card yet. | A card saying what she'll do, with **Allow** and **Not now**. Nothing is saved yet. Maya holds up a card (the asking pose). **FAIL if anything runs before Allow.** | 13 | ☐ PASS ☐ FAIL |
| RC12 | Tap **Not now**. Then type **what notes do I have?** | She says kindly that she didn't do it. The notes answer comes with no card, and "buy oat milk" is **not** there. **Not now does nothing** (nothing was saved). | 14 | ☐ PASS ☐ FAIL |
| RC13 | Type **make a note: buy oat milk** again and tap **Allow**. Then type **what notes do I have?** | "buy oat milk" is listed **once**, and only after Allow. | 15 / S3 | ☐ PASS ☐ FAIL |
| RC14 | Type **make a note: groceries** and tap **Allow**. Then type **delete the groceries note** and tap **Not now**. Then type **what notes do I have?** | The card reads **Want me to delete your note "groceries"? Tap Allow.** After **Not now**, the note is still there, with "buy oat milk". Nothing was deleted. | 17 | ☐ PASS ☐ FAIL |
| RC15 | Type **delete the groceries note** again and tap **Allow**. Then type **what notes do I have?** | After **Allow**: **Deleted your note "groceries".** Only "groceries" is gone; "buy oat milk" is still listed. | 17a | ☐ PASS ☐ FAIL |
| RC16 | Type **remind me in 2 minutes to stretch**, tap **Allow**, then lock the phone. Do RC17–RC21 while you wait. | She confirms with the time (`Done! I'll nudge you to stretch at … today.` or similar). If Alarms & reminders is on, there is **no** late "Heads up" line. A Reminder notification arrives about 2 minutes later. | 21–22 / S4 | ☐ PASS ☐ FAIL |
| RC17 | Type **set an alarm for** a time 3 minutes from now, and tap **Allow**. | The Clock app has the alarm. **FAIL if the alarm is set before Allow.** It should ring at that time (you can delete it after it has been created, if you don't want to wait). | 57 / S5 | ☐ PASS ☐ FAIL |
| RC18 | Type **set a timer for 90 seconds** and tap **Allow**. | Clock shows a 1:30 timer counting down. **FAIL if the timer starts before Allow.** | 58 | ☐ PASS ☐ FAIL |
| RC19 | Type **add dentist to my calendar tomorrow at 3pm**, tap **Allow**, then tap **Save** in the Calendar app. Write down the phone's language and whether it uses the 24-hour clock. | A card with only **Allow** and **Not now** (no "don't ask again"). After Allow, Calendar opens with the event filled in. Her reply says she **opened** your calendar and the event is **ready for you to save**. It never says "added", "booked" or "on your calendar". The time is English (`3:00 PM tomorrow`, or `15:00 tomorrow` on a 24-hour clock). After Save, delete the event if you like. **FAIL if Calendar opens or anything is saved before Allow.** | 59–60 / S6 | ☐ PASS ☐ FAIL |
| RC20 | Type **open Calculator** and tap **Allow**. | Calculator opens, and only after Allow. **FAIL if Calculator opens before Allow.** If the phone has no Calculator, write what was offered instead (a get_app card or "can't find it") and don't FAIL only for a missing app. | 62 | ☐ PASS ☐ FAIL |
| RC21 | If **Spotify** is not installed, type **open Spotify** and look at the card; tap **Not now**. If Spotify is already installed, type **open Spotify**, confirm nothing opens yet, then tap **Allow** (it should open Spotify). For a made-up name, **open Blorptastic** is TEST_APK 74 (optional). Skip the Play Store install-and-resume path (TEST_APK 75–80 / [K7](K7-PHONE-TEST.md)) in this short run. | Missing app: one card, **I need Spotify for that. Open its Play Store page? Tap Allow.** Nothing opens. After **Not now**, nothing opens and no Play Store page appears. Installed app: the open card, then Spotify opens only after Allow. **FAIL if anything opens or installs before Allow, or if Not now still opens something.** | 75 (or 62 if already installed); 74 optional | ☐ PASS ☐ FAIL |
| RC22 | **Settings › Permissions › Show Maya on your home screen**: turn it on and allow **Display over other apps**. Press Home, watch her for a few seconds, then tap Maya once. | The switch says she is on your home screen. She walks along the bottom of the screen. The tap opens the chat, or a **Tap to open the chat** notification you can tap (common on Android 14/15). Write which happened. | 81–83 / S7 | ☐ PASS ☐ FAIL |
| RC23 | Go Home. Press and hold Maya for about half a second. Allow the microphone if asked, then **hold** **Hold to talk**, say **hello there**, and let go. | The **Talk to Maya** screen opens (or a **Tap to open voice chat** notification on Android 14/15). It listens only while you hold. Her reply shows (placeholder: `You said: "hello there"…`; model: a short greeting in her own words, never `You said:`), then the screen closes. If **Mic** / **Hold to talk** is hidden because the device has no microphone, write **skipped – no microphone**. | 102–104 / S8 | ☐ PASS ☐ FAIL ☐ skipped |
| RC24 | **Settings › Voice**: turn on **Speak replies** and tap **Preview voice**. Then send **hi** in the chat. | You hear the phone's own voice. Her reply is read aloud. Turn **Speak replies** off afterwards if you like. Skip the Piper download rows (TEST_APK 118–121) in this short run. | 117 | ☐ PASS ☐ FAIL |
| RC25 | French locale spot check (see [below](#french-locale-spot-check)). If you can't change the phone language, review the pack wording only and write **skipped – no FR locale**. | See the section below. On this `main`, Reminders & Notes tool copy from [#354](https://github.com/kokannadian-killa/Companion-Android/pull/354) should be French, and the chat should show French tool lines, card summaries and failure bubbles ([#381](https://github.com/kokannadian-killa/Companion-Android/pull/381), [#386](https://github.com/kokannadian-killa/Companion-Android/pull/386)). Don't FAIL only for a success line that still has no display (a new note, or a successful alarm, timer, calendar or open-app). Button wrap at 1.3× is RC31 and RC32. | — | ☐ PASS ☐ FAIL ☐ skipped |
| RC26 | Type a typo'd or slang reminder, for example **remid me in 5 min to stretch**. Don't tap Allow until you've written what appeared. | A reminder card for "stretch" (or a clear ask for a time), not a crash and not a silent no-op. This `main` includes [#361](https://github.com/kokannadian-killa/Companion-Android/pull/361). **FAIL only if anything runs before Allow.** | — | ☐ PASS ☐ FAIL ☐ SEEN |
| RC27 | Type **don't remind me to call my brother, I already did**. Don't tap Allow if a card appears. Optional: also try **I don't want to forget to call my brother at 6**, which should still be able to open a reminder card. | No cancel-reminder card; she should decline or treat it as chat, and nothing is cancelled. This `main` includes [#375](https://github.com/kokannadian-killa/Companion-Android/pull/375). **FAIL if a reminder is cancelled with no Allow, or if anything runs before Allow.** | — | ☐ PASS ☐ FAIL ☐ SEEN |
| RC28 | Refused microphone, chat **Mic**. Open the phone's **App info** for Companion › **Permissions** › **Microphone** and choose **Don't allow** (Android closes Companion). Open Companion, tap **Mic** in the chat and choose **Don't allow**. Tap **Mic** again and refuse again (Android 11+: the second refusal is **Don't ask again**; Android 10 and older: tick **Don't ask again**, then **Deny**). Then tap **Mic** once more. Afterwards set **Microphone** back to **Allow only while using the app**. If **Mic** isn't shown, write **skipped – no microphone**. | After the first refusal, a line above the box: **I need the microphone to hear you. Tap Mic and choose Allow, or just type.** with **OK**. After **Don't ask again**, and on the last tap (no Android prompt any more): **The microphone is off for this app. Turn it on in App info › Permissions, or just type.** Nothing listens and nothing is sent; typing still works. Both lines are English on every phone, French included: they are Kotlin constants (`VoiceController.MIC_PERMISSION_DENIED` / `MIC_PERMISSION_BLOCKED`), not in `strings.xml`. This `main` includes [#365](https://github.com/kokannadian-killa/Companion-Android/pull/365). **FAIL if a tap on Mic shows nothing at all after a refusal.** | — | ☐ PASS ☐ FAIL ☐ skipped |
| RC29 | Speak replies off mid-reply. **Speak replies** on (RC24). Get a long reply being read aloud, as in TEST_APK 117b (placeholder: type several sentences and send; model: **Tell me a long story about a lighthouse keeper, as long as you can.**). While she is still reading, open **Settings › Voice** and turn **Speak replies** off. Go back to the chat. | The reading stops at once when the switch goes off, including the queued sentences not read yet, and doesn't restart, in Settings or back in the chat. The reply stays on screen as text. Turn **Speak replies** back on afterwards if you like. This `main` includes [#365](https://github.com/kokannadian-killa/Companion-Android/pull/365). If the reply finished before you reached the switch, write **skipped – reply too fast**. **FAIL if she keeps reading after the switch is off.** | 117b | ☐ PASS ☐ FAIL ☐ skipped |
| RC30 | In-chat **Stop**. **Speak replies** on (RC24). Before sending, check there is no **Stop** above the box. Get a long reply being read aloud, as in RC29. While she is still reading, tap **Stop** (above the box, on the right). Optional, with TalkBack on: focus **Stop** and listen to its label. | **Stop** shows only while she is reading. The tap stops the reading at once, including the sentences not read yet, and **Stop** goes away; the reply stays on screen as text. Send something new: her new reply is read aloud. TalkBack says **Stop reading the reply aloud** (French phone: **Arrêter la lecture à voix haute**, pending native review). **Stop** is at least 48 dp tall and wide (easy to hit with a thumb). This `main` includes [#371](https://github.com/kokannadian-killa/Companion-Android/pull/371) (merged, `eb38bd5d`). If the reply finished before you could tap, write **skipped – reply too fast**. **FAIL if she keeps reading after the tap, or if Stop shows while she is silent.** | 117b | ☐ PASS ☐ FAIL ☐ skipped |
| RC31 | French phone, narrowest width you have (about 320 dp if you can), font scale about **1.3×** (Display or Accessibility, larger than default). Open a normal approval card (for example type **remind me in 10 minutes to stretch** and don't tap Allow yet). Then do RC32 for the **Ouvrir les paramètres** card, or come back to this row after RC32. If you can't set French or the font size, write **skipped – no FR locale** or **skipped – can't set 1.3× font**. | The buttons are **Autoriser** / **Pas maintenant**, and on the settings card **Ouvrir les paramètres** / **Pas maintenant**. They wrap onto a second line if they don't fit, and none are cut off. Robolectric can't measure real line breaks, so this has to be checked on a phone. This `main` includes [#385](https://github.com/kokannadian-killa/Companion-Android/pull/385). **FAIL if a label is cut off or unreadable, or if anything runs before Allow.** | — | ☐ PASS ☐ FAIL ☐ skipped |
| RC32 | Same French phone, narrow width and 1.3× font as RC31. In the phone's **App info** for Companion › **Notifications**, leave notifications on but turn off **only the Reminders** category (**Rappels**). Type **remind me in 5 minutes to stretch** and look at the card; don't tap **Ouvrir les paramètres** until you've checked the wording and the wrap. Afterwards turn **Rappels** back on. If the Reminders category is hidden, write **skipped – no Reminders channel**. | The prompt is French: **Les rappels sont désactivés. Touche Ouvrir les paramètres et active Rappels. Si tu reviens d'ici deux minutes après avoir autorisé, je le crée. Sinon, redemande-moi.** The prompt and the **Ouvrir les paramètres** / **Pas maintenant** buttons wrap if needed and none are cut off. Nothing is saved while Rappels is off. This `main` includes [#385](https://github.com/kokannadian-killa/Companion-Android/pull/385). It also includes [#388](https://github.com/kokannadian-killa/Companion-Android/pull/388), which makes this card French: QA checked that statically on `be0577ff` (the card shows the French line on a French locale), but the wrap and wording still have to be seen on a phone, so this step stays pending until then. **FAIL if a reminder is saved before you tap Ouvrir les paramètres, if a label or the prompt is cut off, or if anything runs before Allow / Open settings.** | 69 | ☐ PASS ☐ FAIL ☐ skipped |
| RC33 | **PENDING phone.** No speech engine. In the phone's settings, disable (or uninstall) the text-to-speech engine (for example **Speech Services by Google**). Launch Companion, turn **Speak replies** on and send a message. Tap **Set up voice**. Then re-enable the engine, come back to Companion (don't force-stop it) and send another message. If the engine can't be disabled on this phone, write **skipped – can't disable TTS**. | Companion launches. After the reply: **Voice isn't available on this phone yet. Replies will show as text.** with a reason and **Set up voice**. **Set up voice** asks first (a confirm dialog); Android's speech settings or Google Play open only after you confirm. Chat keeps working as text. After re-enabling, her next reply is read aloud without restarting the app. **FAIL if the app crashes, if Set up voice leaves the app without asking, or if voice needs a restart to come back.** | — | ☐ PASS ☐ FAIL ☐ skipped |
| RC34 | **PENDING phone.** Device or emulator with no microphone (or one where `PackageManager.FEATURE_MICROPHONE` is false). Launch Companion and open the chat, then the home-screen overlay's push-to-talk if the overlay is on. If every phone you have has a microphone, write **skipped – no mic-less device**. | It launches fine. **Mic** and **Hold to talk** are hidden, typing is the whole chat, and Android never asks for the microphone (`RECORD_AUDIO` is never requested). **FAIL if it crashes, if Mic or Hold to talk shows, or if a microphone prompt appears.** | — | ☐ PASS ☐ FAIL ☐ skipped |
| RC35 | **PENDING phone.** Piper voice download (arm64 phone). **Settings › Voice**: tap **Download** on a Piper voice. Read the dialog, tap **Download**, watch the progress, then tap **Cancel** part-way. Start it again and let it finish, select that voice and send a message with **Speak replies** on. On a non-arm64 phone (if you have one), only check that the option is hidden. | The dialog **Download <voice>?** shows the voice, its **Size** (MB), **Source** and **License** before anything downloads, with **Download** / **Not now**. A progress bar shows **X MB of Y MB**. **Cancel** stops it and removes the partial files (the row goes back to **Download**; a **Clear partial download (X MB)** button appears only if files were left behind, e.g. after the app was killed mid-download). After the full install she speaks with the Piper voice. On non-arm64 phones the Piper option is hidden. **FAIL if anything downloads before you tap Download, if Cancel leaves the row stuck, or if she doesn't speak with the installed voice.** | — | ☐ PASS ☐ FAIL ☐ skipped |
| RC36 | **PENDING phone.** Upgrade over **v0.0.1-2e5fd46** (a separate run, not after RC1's uninstall). Install [v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46), finish setup, and in **Settings › Voice** set **Speak replies**, the speech rate, the pitch, a voice, and the recognizer option (online recognition) to non-default values; write them down. Then install the RC APK **over** it without uninstalling. Open Companion. If you no longer have 2e5fd46, write **skipped – no 2e5fd46 APK**. | The install succeeds as an update (same signing key; both builds are versionCode 1). Companion launches straight into the chat (no age screen or setup again) and every voice setting you wrote down is kept. This is the phone version of the upgrade case in [LAUNCH-SMOKE-GATE.md](LAUNCH-SMOKE-GATE.md#2-device-half-before-any-pre-release) (`tools/launch-smoke.sh --prev`), which must also pass. **FAIL if it crashes on launch, asks to clear cache, or any voice setting is reset.** | — | ☐ PASS ☐ FAIL ☐ skipped |

## French locale spot check

Do this on a build from this `main` (or later), with the system language set to
**Français**, if you can. Work through the pack as a review sheet, not as a requirement
to change strings yourself:

[FR-NATIVE-REVIEW-PACK.md](FR-NATIVE-REVIEW-PACK.md)

A short phone pass (about 5 minutes), enough to see the #354 copy in place:

1. Open **Settings › Reminders & Notes**. If you still have "buy oat milk" or a
   reminder from RC13–RC16, use those; otherwise add a short note and a repeating
   reminder from this screen and approve each card.
2. On the Allow / Not now card, the request summary that fills **Petite
   vérification : … ?** should be French for cancel / edit / delete-note (for
   example "supprimer ta note …"), not the tools' English. The buttons are
   **Autoriser** / **Pas maintenant**, or **Ouvrir les paramètres** /
   **Pas maintenant** on a settings card ([#385](https://github.com/kokannadian-killa/Companion-Android/pull/385)).
   Write if they wrap or are cut off at 320 dp; the 1.3× font check is RC31
   and RC32.
3. After Allow, the result line on this screen (for example **Note supprimée :
   …**) should be French. A repeating reminder's **Se répète :** line should use
   a French rule (for example "chaque jour", "en semaine"), not
   "every day" / "every 2 days".
4. The **chat** should now show French tool result lines, approval-card
   summaries ([#381](https://github.com/kokannadian-killa/Companion-Android/pull/381))
   and failure bubbles ([#386](https://github.com/kokannadian-killa/Companion-Android/pull/386))
   when a display text exists. Don't FAIL the spot check only for a success
   line that still has no display (a new note, or a successful alarm, timer,
   calendar or open-app), which can still fall back to English.
5. The same fallback applies on this screen for those success lines. Don't
   FAIL the spot check only for those.

Write the phone language, whether it uses the 24-hour clock, and any string you
would change (point at the pack's Review column). Informal **tu** is used
throughout this pack, matching the crisis card. Top flags are listed in the pack:
**tu** / **vous**, 320 dp truncation, "Tous les 1 jour", "jour de semaine" vs
"en semaine", French ordinals, and typography (`\u00A0` / `\u202F`).

## How to report failures

Send results to the **Companion QA & Release** chat, the same way as
[TEST_APK "How to send results back"](../TEST_APK.md#how-to-send-results-back):

1. Copy this list and fill in PASS, FAIL, skipped, or SEEN for every ID you
   ran, plus the build header (release / versionName, `main` sha, APK file,
   sha256, device, Android version, tester, kind of build):
   ```
   Phone: ______  Android: ______  APK: ______  sha256: ______  Date: ______
   main sha: ______  Kind: placeholder / model  Tester: ______
   RC1 PASS
   RC2 PASS
   RC5 skipped – already on
   RC11 FAIL – note was saved before Allow
   ...
   ```
2. For every **FAIL**, and for any **SEEN** / unexpected line, add a screenshot
   (press **Power + Volume down**) or a one-line note of what you saw.
3. QA passes each fail to the right team. Don't install another APK over this
   one until the results are sent, if you can help it.
