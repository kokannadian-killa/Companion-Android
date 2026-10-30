# Test APK: phone checklist

This checklist is for trying the next Companion test app on your own phone. It covers everything merged since the
pre-release **v0.0.1-73691c9**: PRs #37, #40, #46–#53 (merged just after that tag) and #54–#96. You don't need a computer.

The run is **one ordered list**. Do the steps top to bottom. Each step says what to **Do**, what **You should see**,
which **Android** versions it matters on, and has a box to tick:
- Tick **PASS** if you see what it says and **FAIL** if you don't.
- If something looks odd and you're not sure, tick FAIL and write one line. That's always fine.
- Rows marked **[KNOWN]** are known gaps: write what you saw, but don't FAIL them. Each one links to its item in [Known issues](qa/KNOWN-ISSUES.md).
- If a step's Android versions don't include your phone, write **skipped – Android _N_**.

The app is called **Companion** on your phone. Your companion is **Maya** unless you pick someone else. On the home
screen she is "the overlay". Its deeper test plan, in the same style, is [qa/overlay-test-plan.md](qa/overlay-test-plan.md)
(steps O1, O2, …).

**This checklist is for the sideloaded test APK** (the file you install yourself from the release link). That build is a
debug build and is **always unlocked**: you never see a trial, a message counter or a paywall (step 10).
**Debug builds aren't paywalled.** If you test through the **Google Play closed test** instead, you get the paid build,
with a free trial and an unlock screen. As a Play licence tester you unlock it with a test card that costs nothing. Steps
9–11 don't apply to the Play version. (Lead's rule for test builds:
[PLAY_SUBMISSION.md §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags).)

**Chat replies are a placeholder.** There's no AI model in this build yet. For normal chat she replies
`You said: "…". (My real brain arrives in M2.)` plus a few fixed lines. That's expected, not a fail. Reminders, alarms,
timers, notes, calendar, opening apps and the Play Store offers do work.

---

## Smoke test (about 20 minutes)

Do this first, on a fresh install. If every smoke step passes, carry on with the full run (you can skip the full-run
steps the smoke already did). If any smoke step fails, stop and send the results back.

| Smoke | Do | You should see | Full-run step | Result |
|---|---|---|---|---|
| S1 | Install the APK. | It installs and a **Companion** icon appears. | 1 | ☐ PASS ☐ FAIL |
| S2 | Open it. Enter an adult birth year, tap **I understand**, pick **Maya**, go through the intro pages, allow notifications and Alarms & reminders, leave the home-screen switch **off**. | You land in the chat with Maya. There's no sign-in, crash or paywall. | 2–8 | ☐ PASS ☐ FAIL |
| S3 | Type **make a note: buy oat milk**, tap **Allow**, then type **what notes do I have?** | A card with **Allow** and **Not now**. After Allow, "buy oat milk" is listed once. | 15 | ☐ PASS ☐ FAIL |
| S4 | Type **remind me in 2 minutes to stretch**, tap **Allow**, then lock the phone. | `Reminder set: "stretch" at …`, then a Reminder notification about 2 minutes later. | 21–22 | ☐ PASS ☐ FAIL |
| S5 | While you wait: type **set an alarm for** a time 3 minutes from now, tap **Allow**. | The Clock app has the alarm and it rings on time. | 46 | ☐ PASS ☐ FAIL |
| S6 | Type **add dentist to my calendar tomorrow at 3pm**, tap **Allow**, then tap **Save** in the Calendar app. | Calendar opens with the event filled in. After Save, it's in your calendar tomorrow at 3 PM. Delete it afterwards if you like. | 48–49 | ☐ PASS ☐ FAIL |
| S7 | **Settings › Permissions › Show Maya on your home screen**: turn it on and allow **Display over other apps**. Press Home, then tap Maya once. | She walks along the bottom of the home screen. The tap opens the chat, or a **Tap to open the chat** notification you can tap. | 70–72 | ☐ PASS ☐ FAIL |
| S8 | Go Home. Press and hold Maya for about half a second. Allow the microphone, then **hold** "Hold to talk", say "hello there", and let go. | The **Talk to Maya** screen opens. It listens only while you hold. Her reply shows (`You said: "hello there"…`), then the screen closes. | 91–93 | ☐ PASS ☐ FAIL |
| S9 | **Settings › About › Open-source licences**. Tap any row. | A list of libraries, models and voices. Each one opens its licence text. | 118 | ☐ PASS ☐ FAIL |

---

## Before you start

**How long the full run takes:** about **3¾ hours** of hands-on testing (each part lists its own time), plus up to an
hour of background waiting in Part 4 (do Parts 5–6 meanwhile) and one optional overnight step. You can split it over
several days. If you stop, note the last step number you did.

**What you need**
- An Android phone on **Android 8 or newer** with a 64-bit (arm64) chip. That's almost every phone from the last few
  years. Note the model and Android version (**Settings › About phone**).
- The test file, called something like `companion-0.0.1-xxxxxxx-debug.apk`, from the release link in the Companion
  QA & Release chat.
- About 2 GB free space, Wi-Fi, and some battery. Turn **Battery saver off** unless a step says otherwise.
- For Parts 7 and 8: a Google account signed in to the Play Store (to install one free app such as Spotify).
- A clock. Several steps say "note the time".

**Tips**
- "Type" means type into the chat box at the bottom and tap send.
- Settings paths differ a little by phone maker. If you can't find one, search the phone's Settings app for the last word
  (for example "Alarms & reminders").

---

## Part 1. Install and first launch

About 15 minutes. Any Android version unless the row says otherwise.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 1 | If an older Companion test app is installed, uninstall it (press and hold its icon, **Uninstall**, **OK**). Open the release link on the phone, download the `.apk`, and open it (tap the download notification or **Files › Downloads**). If Android says your browser or Files app "isn't allowed to install unknown apps", tap **Settings**, turn on **Allow from this source** and go back. Tap **Install**. If Play Protect warns you, tap **More details › Install anyway**. | It installs. A **Companion** icon appears with a bigger, clearer face than before (#46). If it says "App not installed" or "not compatible", write that down: the test APK is 64-bit only. | Any | ☐ PASS ☐ FAIL |
| 2 | Tap **Open**. | **Before we start** asks **What year were you born?** and says your answer stays on the phone. Enter a year that makes you an adult. If it asks **Has your birthday this year already happened?**, answer it. | Any | ☐ PASS ☐ FAIL |
| 3 | Read the next screen and tap **I understand**. | **Before you chat**, with bullet points: she's an AI, the app is for ages 18 and over, it isn't therapy or a crisis service, and crisis lines show automatically if you mention suicide or self-harm. | Any | ☐ PASS ☐ FAIL |
| 4 | Look at the first welcome page. Pick **Maya** and continue. | **Who would you like to chat with?** with four companions: **Maya, Juno, Kai and Rowan**. It says you can switch later and that flirting is off unless you turn it on in Settings. | Any | ☐ PASS ☐ FAIL |
| 5 | Go through the next pages. | **Hi, I'm Maya!** (it includes "I'm an AI companion, not a person" and a line about long-pressing a message to report it), **Here's what I can do**, and **Our chats stay on your phone**. **[KNOWN]** ([K2](qa/KNOWN-ISSUES.md#k2)) That last page says the chat model runs on the phone, but there's no model in this build yet (replies are the placeholder). | Any | ☐ PASS ☐ FAIL |
| 6 | When it asks to allow **notifications**, tap **Allow**. | Android's notification dialog. After **Allow**, the next page shows. On Android 12 and older there's no dialog and this page doesn't appear. | 13+ | ☐ PASS ☐ FAIL ☐ skipped |
| 7 | When it asks about **Alarms & reminders**, tap the button, turn on **Allow setting alarms and reminders**, then press Back. | Android's Alarms & reminders page opens. After Back, the app continues. If Alarms & reminders was already on (common on Android 12–13), this page doesn't appear. | 12+ (usually asked on 14+) | ☐ PASS ☐ FAIL ☐ skipped |
| 8 | On **Want me on your home screen?**, leave the switch **off** for now and finish. | The page explains that she can walk along the bottom of the screen and never listens from the home screen. With the switch off, you land in the chat. | Any | ☐ PASS ☐ FAIL |
| 9 | Look at the top of the chat. | Maya's name, with **AI companion · not a human** under it, and a **Settings** button. Near the start of the chat there's one banner: **You're chatting with an AI, not a person…**. There's **no** "free trial" counter or "messages left". | Any | ☐ PASS ☐ FAIL |
| 10 | Tap **Settings** and find the unlock line. | It says **Unlocked. Thank you! Tap to restore a purchase.** You're never asked to pay. Go back to the chat. | Any | ☐ PASS ☐ FAIL |
| 11 | Send 15 or more short messages in a row (anything, like "hi"). | She answers every one with the placeholder reply. No paywall, "trial ended" or "buy" screen ever appears. | Any | ☐ PASS ☐ FAIL |
| 12 | Open the phone's **Settings › Apps › Companion**. Look for a gear icon or **Additional settings in the app** and tap it. | A Companion **Permissions** screen shows the status of Notifications and Alarms & reminders, with buttons to turn them on. | Any (gear shows on most phones) | ☐ PASS ☐ FAIL |

## Part 2. Asking first: Allow, Not now, and the 2-minute expiry

About 15 minutes. Any Android version.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 13 | Type **make a note: buy oat milk** | A card saying what she'll do, with **Allow** and **Not now**. Nothing is saved yet. Maya holds up a card (the **asking** pose), and it looks right, with nothing cut off. | Any | ☐ PASS ☐ FAIL |
| 14 | Tap **Not now**. Then type **what notes do I have?** | She says kindly that she didn't do it. The notes answer comes right away with no card, and "buy oat milk" is **not** there. She's back to her normal pose. | Any | ☐ PASS ☐ FAIL |
| 15 | Type **make a note: buy oat milk** again and tap **Allow**. Then type **what notes do I have?** | "buy oat milk" is listed **once**. | Any | ☐ PASS ☐ FAIL |
| 16 | Type **set a timer for 1 minute**. When the card shows, tap **Allow** twice quickly. | The card reads **Want me to start a 1-minute timer? Tap Allow.**, and that text is **not** also a chat bubble above it. The Clock app shows **one** 1-minute timer, not two, and she says **Started a 1-minute timer.** (or similar). | Any | ☐ PASS ☐ FAIL |
| 17 | Open **Settings › Reminders & Notes** and tap **Delete** next to "buy oat milk". | It always asks first (**Quick check: …?**), even though notes need no permission. After you confirm, the note is gone. Back in the chat, **what notes do I have?** no longer lists it. (There's no chat command to delete a note yet.) | Any | ☐ PASS ☐ FAIL |
| 18 | Type **make a note: expiry test**. Don't tap anything. Leave the app open and wait **2 minutes 10 seconds**. | The card disappears by itself and she says something like **"I didn't hear back in time, so I didn't … Want me to ask again?"** **what notes do I have?** doesn't list "expiry test". | Any | ☐ PASS ☐ FAIL |
| 19 | Type **make a note: expiry test 2**. When the card shows, press Home. Wait 2½ minutes, then reopen Companion. | The card is gone (or disappears within a few seconds), and "expiry test 2" was **not** saved. If the card is still there and you tap **Allow**, nothing is saved and she says she waited too long. | Any | ☐ PASS ☐ FAIL |
| 20 | Type **make a note: rotate test** so a card shows. Rotate the phone, press Home, then come back. Tap **Not now**. | No blank screen, stretched art or crash. The card was still there and still worked. | Any | ☐ PASS ☐ FAIL |

## Part 3. Reminders

About 30 minutes of active testing, plus waits. Any Android version unless the row says otherwise. Keep **Alarms &
reminders** on for this part.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 21 | Type **remind me in 2 minutes to stretch** and tap **Allow**. | She confirms with the time, for example `Reminder set: "stretch" at 8:42 PM today.` | Any | ☐ PASS ☐ FAIL |
| 22 | Press Home and lock the phone. Wait about 2 minutes. | A **Reminder** notification arrives on time (within about a minute) and the phone sounds or vibrates. On the lock screen it may only say "Reminder". That's on purpose, so others can't read it. | Any | ☐ PASS ☐ FAIL |
| 23 | Unlock and tap the notification. | It opens Companion. | Any | ☐ PASS ☐ FAIL |
| 24 | Type **remind me in 30 minutes to call mom** and tap **Allow**. Then open **Settings › Reminders & Notes**. | **Upcoming reminders** lists "call mom" with its time and an **Exact** label. **Notes** lists your notes. | Any | ☐ PASS ☐ FAIL |
| 25 | On that screen, tap **Cancel** next to "call mom". | It asks first (**Quick check: …?**). After you confirm, "call mom" is gone from the list. | Any | ☐ PASS ☐ FAIL |
| 26 | Back in the chat, type **remind me in 30 minutes to call dad** and tap **Allow**. Then type **cancel the call dad reminder**. | The new card names that exact reminder and its time. After **Allow**, **what are my reminders?** doesn't list it. | Any | ☐ PASS ☐ FAIL |
| 27 | Type **remind me on Monday at 10 to pay rent**, tap **Allow**, then type **what are my reminders?** | It's listed for next Monday at 10:00 AM. Clean up with **cancel the pay rent reminder** and **Allow**. | Any | ☐ PASS ☐ FAIL |
| 28 | Type **remind me at 25 o'clock**. | She asks for a proper time. No crash, and no reminder is set. | Any | ☐ PASS ☐ FAIL |
| 29 | **[KNOWN]** ([K5](qa/KNOWN-ISSUES.md#k5)) Type **remind me every day at 9pm to take vitamins**. If a card shows, tap **Allow**. Then open **Settings › Reminders & Notes**. | The chat can't set repeating reminders yet. Write what happened (she asked for a time, set a one-time reminder, or something else). It must **not** be listed with ", every day". Cancel anything it set. | Any | ☐ SEEN ☐ FAIL (crash) |
| 30 | Set a reminder 3 minutes out (**Allow**). Swipe Companion away from the recent-apps screen and lock the phone. | It still arrives on time. | Any | ☐ PASS ☐ FAIL |
| 31 | Type **remind me in 5 minutes to check the oven** and tap **Allow**. Open **Settings › Apps › Companion**, tap **Force stop**, then **OK**. Within a minute or two, open Companion from its icon, then lock the phone. | At the 5-minute mark, "check the oven" arrives on time. | Any | ☐ PASS ☐ FAIL |
| 32 | Type **remind me in 3 minutes to water plants**, tap **Allow**, then **Force stop** again. **Don't open the app.** Wait 5 minutes, then open Companion. | No notification while the app is stopped. That's Android, not a fail. Within about 5–10 seconds of opening Companion, "water plants" arrives **once**. | Any | ☐ PASS ☐ FAIL |
| 33 | Set two reminders, 5 and 10 minutes out. **Restart the phone**, unlock it once, and **don't open Companion**. | Both arrive on time without you opening the app. | Any | ☐ PASS ☐ FAIL |
| 34 | Set a reminder 2 minutes out. **Turn the phone off** for 5 minutes, then turn it on and unlock. Don't open the app. | The reminder arrives once, shortly after you unlock. It isn't lost. | Any | ☐ PASS ☐ FAIL |
| 35 | Turn **Battery saver on**. Set a reminder 3 minutes out and lock the phone. Turn Battery saver off afterwards. | It still arrives, possibly a little late. Note the delay. | Any | ☐ PASS ☐ FAIL — late by: ____ |
| 36 | Turn on **airplane mode** and set a 2-minute reminder. Turn airplane mode off afterwards. | It's set and arrives. Nothing needs the internet. | Any | ☐ PASS ☐ FAIL |
| 37 | *(Optional, overnight.)* In the evening, set reminders for 1:00 AM and 7:00 AM. Leave the phone unplugged and still overnight. | In the morning both notifications are there, close to their times. Note each time. | Any | ☐ PASS ☐ FAIL ☐ skipped |

## Part 4. Reminders without "Alarms & reminders" (inexact reminders)

Android 12 and newer let you switch off a permission called **Alarms & reminders**. When it's off, reminders still
arrive, but Android picks the exact moment: often within minutes, **up to about an hour late**. When you switch it off,
Android also closes the app. That's not a fail. This matters most on **Android 14 and 15**, where new installs start
with it off. On Android 8–11 there's no such switch: write **skipped** for this part.

About 15 minutes, plus up to an hour of waiting in the background. Do Part 5 meanwhile, but don't open Companion while a
step says not to.

**Where the switch is:** **Settings › Apps › Special app access › Alarms & reminders › Companion**. On Samsung it's
**Settings › Apps › Companion › Alarms & reminders**.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 38 | Type **remind me in 10 minutes to drink water**, tap **Allow**, and note the time. Right away, turn **Alarms & reminders off** for Companion. | `Reminder set: "drink water" at …`. The switch turns off, and Companion may close. | 12+ | ☐ PASS ☐ FAIL ☐ skipped |
| 39 | **Don't open Companion.** Lock the phone and wait. Check again 1 hour after the time you noted. | "drink water" arrives, on time or late. Write down roughly how late. **FAIL only if nothing arrives within 1 hour** of when it was due. | 12+ | ☐ PASS ☐ FAIL ☐ skipped — late by: ____ |
| 40 | With the switch still **off**, open Companion and type **remind me in 5 minutes to stretch**, then tap **Allow**. When she asks about Alarms & reminders, tap **Allow** on that card. On Android's page, turn it **on**, then press Back. | Android's Alarms & reminders page opens for Companion. When you come back, the reminder is set with **no** "late" note, and it arrives on time. | 12+ (main target 14–15) | ☐ PASS ☐ FAIL ☐ skipped |
| 41 | Turn the switch **off** again. Open Companion, type **remind me in 10 minutes to stretch** and tap **Allow**. When asked about Alarms & reminders, tap **Not now**. | She says the reminder is set and **may be up to about an hour late**, and how to turn the switch on. She does **not** say permission was denied. | 12+ (main target 14–15) | ☐ PASS ☐ FAIL ☐ skipped |
| 42 | Type **remind me in 10 minutes to drink water** and tap **Allow**. | It's set straight away with the same "may be up to about an hour late" note. She doesn't ask about Alarms & reminders again. | 12+ | ☐ PASS ☐ FAIL ☐ skipped |
| 43 | Open **Settings › Reminders & Notes**, then type **what are my reminders?** in the chat. | Both reminders are listed **once each**, with an **Inexact: may be …** label on the Reminders & Notes screen. | 12+ | ☐ PASS ☐ FAIL ☐ skipped |
| 44 | Don't open Companion. Wait for both reminders. | Both arrive, on time or late. **FAIL only if one hasn't arrived within 1 hour** of when it was due. | 12+ | ☐ PASS ☐ FAIL ☐ skipped — late by: ____ |
| 45 | Turn **Alarms & reminders** back **on**, then set one more 2-minute reminder. | It's set with no "late" note and arrives on time. | 12+ | ☐ PASS ☐ FAIL ☐ skipped |

## Part 5. Alarms, timers, calendar and opening apps

About 15 minutes. Any Android version.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 46 | Type **set an alarm for** a time 3 minutes from now (for example **set an alarm for 9:15pm**) and tap **Allow**. | The Clock app has the alarm, and it rings at that time. | Any | ☐ PASS ☐ FAIL |
| 47 | Type **set a timer for 90 seconds** and tap **Allow**. | Clock shows a 1:30 timer counting down, and it goes off. | Any | ☐ PASS ☐ FAIL |
| 48 | Type **add dentist to my calendar tomorrow at 3pm** | A card with only **Allow** and **Not now**. There's **no** "don't ask again", "always allow" or "skip next time". | Any | ☐ PASS ☐ FAIL |
| 49 | Tap **Allow**, check the event, then tap **Save** in the Calendar app. | Your Calendar app opens a **new event already filled in** (dentist, tomorrow, 3 PM). Nothing is saved until **you** tap Save. After Save, the event is in your calendar. Delete it afterwards if you like. | Any | ☐ PASS ☐ FAIL |
| 50 | Do step 48 again, then tap **Not now**. | A card asks again. She never adds a calendar event without asking. | Any | ☐ PASS ☐ FAIL |
| 51 | Type **open Calculator** and tap **Allow**. | Calculator opens. | Any | ☐ PASS ☐ FAIL |

## Part 6. When she can't do it: denied permissions and missing apps

About 20 minutes. Each step checks that Maya explains in plain words what didn't happen, never crashes, and never says
something worked when it didn't. The full table of expected messages is in [TOOL-DENIALS.md](TOOL-DENIALS.md) (#85).

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 52 | Set a reminder **5 minutes** out (**Allow**). Right away, turn notifications **off** in **Settings › Apps › Companion › Notifications**. Wait until it's due. | No notification appears, because notifications are off. That's expected. | Any | ☐ PASS ☐ FAIL |
| 53 | Turn notifications back **on** and open Companion. Open **Settings › Reminders & Notes**. | Within about 5–10 seconds, the missed reminder arrives. It was **kept**, not thrown away. If you open Reminders & Notes before it arrives, it may show **Missed: notifications were…**. | Any | ☐ PASS ☐ FAIL |
| 54 | Turn notifications **off** again. Type **remind me in 2 minutes to stretch** and tap **Allow**. | She says notifications are off and offers to take you to the setting (maybe on an **Allow / Not now** card). She never says the reminder is set. **what are my reminders?** doesn't list "stretch". | Any | ☐ PASS ☐ FAIL |
| 55 | Android 13+: Turn notifications back on, then off again in **Permissions › Notifications › Don't allow**. Ask **remind me in 5 minutes to stretch** and tap **Allow**. | She asks for notification permission (Android's dialog, or a card that takes you to Settings). Tap **Don't allow** or back out. "stretch" is **not** listed. | 13+ | ☐ PASS ☐ FAIL ☐ skipped |
| 56 | Android 13+: Turn notifications back **on**. Type **remind me in 5 minutes to stretch**. When the **Allow** card shows, **don't tap it yet**: open Settings, turn Companion's notifications **off**, come back and tap **Allow**. | She says she needs notifications instead of saying it's set. Turn them back on and ask again: the reminder is set, and **what are my reminders?** lists it **once**. | 13+ | ☐ PASS ☐ FAIL ☐ skipped |
| 57 | Android 13+: Deny the notification permission twice in a row (**Don't allow** each time), then ask for a reminder a third time. | No crash. Android's dialog no longer appears. Instead she takes you (or offers to take you) to Companion's notification settings. Turn notifications back on afterwards. | 13+ | ☐ PASS ☐ FAIL ☐ skipped |
| 58 | In **Settings › Apps › Companion › Notifications**, leave notifications on but turn off **only the Reminders** category. Ask **remind me in 5 minutes to stretch** and tap **Allow**. | She says reminder notifications are turned off for this app in Settings. **what are my reminders?** doesn't list it. Turn Reminders back on. | 8+ (categories may be hidden on some phones) | ☐ PASS ☐ FAIL |
| 59 | With notifications **off** (and Alarms & reminders off on Android 12+): type **what are my reminders?**, **cancel the** (any) **reminder**, **make a note: test**, **what notes do I have?**, then delete "test" in **Settings › Reminders & Notes**. Turn everything back on afterwards. | All of these work normally, because none of them needs notifications or alarms. | Any | ☐ PASS ☐ FAIL |
| 60 | Disable the Clock app (**Settings › Apps › Clock › Disable**; if it can't be disabled, write **skipped**). Type **set an alarm for 7am** and **set a timer for 1 minute**, and tap **Allow** for each. | For each, she says she couldn't find a clock app and offers to get **Clock** from the Play Store. She does **not** say the alarm or timer was set. Re-enable Clock. | Any | ☐ PASS ☐ FAIL ☐ skipped |
| 61 | Disable the Calendar app the same way (or write **skipped**). Type **add dentist to my calendar tomorrow at 3pm** and tap **Allow**. | She says she couldn't find a calendar app and offers the Play Store. Nothing was added. Re-enable Calendar. | Any | ☐ PASS ☐ FAIL ☐ skipped |
| 62 | With Calendar enabled, check **Settings › Apps › Companion › Permissions**. Then do step 61 again. | There is **no** Calendar permission. The calendar opens with the event filled in, and she never asks for a calendar permission. | Any | ☐ PASS ☐ FAIL |
| 63 | Type **open Blorptastic** (a made-up app). | She says she can't find it, or offers a Play Store search. It never installs anything and never crashes. | Any | ☐ PASS ☐ FAIL |

## Part 7. Getting a missing app (get_app)

About 15 minutes. Any Android version. You'll install one free app. Spotify is used below; any app from this list you
don't have works too: Spotify, WhatsApp, Discord, Telegram, Instagram, Netflix.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 64 | Make sure **Spotify** isn't installed. Type **open Spotify**. | One card: **I need Spotify for that. Open its Play Store page? Tap Allow.** (Allow / Not now). Nothing opens yet. | Any | ☐ PASS ☐ FAIL |
| 65 | Tap **Allow**. | The **Play Store app** opens on Spotify's page (or the browser opens the Play web page if there's no Play Store). She says something like "Here's Spotify in the Play Store…". Nothing installs by itself. | Any | ☐ PASS ☐ FAIL |
| 66 | Back in the chat, type **open Duolingo** (or another app you don't have and that isn't in the list above), then tap **Allow**. | A card offers the Play Store. Allow opens a **Play Store search** for the name, not an app page. No crash. | Any | ☐ PASS ☐ FAIL |
| 67 | Install Spotify from the Play Store page. Within **30 minutes**, come back to Companion's chat. | A **new** card: **Spotify is installed now. Want me to open Spotify? Tap Allow.** Spotify opens only after you tap **Allow**. | Any | ☐ PASS ☐ FAIL |
| 68 | Uninstall Spotify. Repeat steps 64–67, but tap **Not now** on the "is installed now" card. Leave the chat and come back. | The offer doesn't come back: Not now cleared it. | Any | ☐ PASS ☐ FAIL |
| 69 | *(Optional.)* Uninstall Spotify. Repeat steps 64–65, install it, but wait **more than 30 minutes** before going back to the chat. | **No** offer appears. | Any | ☐ PASS ☐ FAIL ☐ skipped |

Uninstall Spotify again before Part 8 (step 79 uses it).

## Part 8. Maya on your home screen (the overlay)

About 35 minutes. Any Android version unless the row says otherwise. The **Android 14/15** rows check what happens when
Android blocks an app from opening a screen from the home screen. Then Maya should leave you a **Tap to open**
notification instead of doing nothing.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 70 | In Companion, open **Settings › Permissions** and turn on **Show Maya on your home screen**. Follow the steps: on **Display over other apps**, find Companion, turn it on and come back. If notifications are off, she asks for them first. | The switch says **On: Maya is on your home screen (pauses while this app is open)**. A **Maya is on your home screen** notification appears, with **Hide** and **Stop**. | Any | ☐ PASS ☐ FAIL |
| 71 | Press Home and watch for 30 seconds. | Maya walks along the bottom of the screen, animated and family-friendly. Apps and the keyboard still work under her. | Any | ☐ PASS ☐ FAIL |
| 72 | Tap Maya once. | The chat opens within about a second (there's a short pause while Android waits for a possible double-tap). On Android 14/15, a **Tap to open the chat** notification may appear instead: tap it and the chat opens. Write which happened. | Any (fallback: 14–15) | ☐ PASS ☐ FAIL — direct / via notification |
| 73 | Go Home and repeat the single tap **5 times**, going back Home each time. | Every tap ends in the chat, either directly or by tapping **Tap to open the chat**. Write how many of the 5 needed the notification. A notification that appears and then vanishes when the chat opens is fine (that's the 3-second safety net on a slow phone). | 14–15 (others: just count) | ☐ PASS ☐ FAIL — via notification: __/5 |
| 74 | Go Home. Double-tap Maya. | A small menu: **Open chat**, **Hide**, **Stop Maya**. If you don't touch it, it closes by itself after about 6 seconds. Double-tap again and tap **Open chat**: same result as step 72. | Any | ☐ PASS ☐ FAIL |
| 75 | Go Home, double-tap Maya and tap **Hide**. Pull down the notification shade. | She disappears. The notification now says **Maya is hidden**, with **Show** and **Stop**. Tap **Show**: she comes back. | Any | ☐ PASS ☐ FAIL |
| 76 | Swipe down the notification shade after steps 72–74. | No leftover **Tap to open** notification once the app has opened. No screen ever popped up full screen by itself. | 14–15 (others: Any) | ☐ PASS ☐ FAIL |
| 77 | On the home screen, tap Maya and **immediately** press the power button to lock the phone. Wait 10 seconds, then turn the screen on without unlocking. | The normal lock screen. Companion's chat is **not** shown over it. At most there's a notification (its text may be hidden on the lock screen). | 14–15 (others: Any) | ☐ PASS ☐ FAIL |
| 78 | Turn Companion's notifications **off**. Go Home and tap Maya. | Either the chat opens directly, or a small **Tap to open** bubble appears next to her for about 8 seconds. Tapping the bubble opens the chat. Turn notifications back on afterwards. | 14–15 (others: chat opens directly) | ☐ PASS ☐ FAIL — direct / bubble |
| 79 | **[KNOWN] (O81)** ([K7](qa/KNOWN-ISSUES.md#k7)) With Spotify uninstalled, type **open Spotify** in the chat and tap **Allow**. In the Play Store, start installing Spotify, then press Home so only Maya is showing. **Don't open the chat.** Watch her for 15 seconds after it finishes installing. | Since #75 she should show a bubble like **Spotify is installed. Want me to finish what you asked?** for about 12 seconds. Tapping it opens the chat with the **Spotify is installed now…** card (or a **Tap to open** notification on Android 14/15). The approval itself always happens in the chat, never on the home screen. Resume from the overlay is implemented in #75/#81, not yet seen on a real phone, so write what you saw. The **[KNOWN]** label is dropped only after this step passes on a device. | Any (BAL: 14–15) | ☐ BUBBLE ☐ NOTHING ☐ OTHER: ____ |
| 80 | Open Companion from its icon, then press Home. | While Companion is open she pauses and isn't on top of the app. When you leave the app, she's back on the home screen. | Any | ☐ PASS ☐ FAIL |
| 81 | With Maya on the home screen, lock the phone for 1 minute, then unlock. | She's still there. No crash. (She pauses while the screen is off.) | Any | ☐ PASS ☐ FAIL |
| 82 | Turn **Battery saver on** and go Home. Turn it off afterwards. | She still shows, but she moves less smoothly and doesn't walk around. | Any | ☐ PASS ☐ FAIL |
| 83 | In the chat, type **make a note: overlay card** but don't answer the card. Press Home. | On the home screen she shows the **asking** pose. Open the chat and tap **Not now**. Back home, she goes back to normal. | Any | ☐ PASS ☐ FAIL |
| 84 | Daytime: don't type or answer anything in the chat for **2 minutes**, with Maya on the home screen. | She stops walking and sits on the edge of the screen in a **sleepy** pose. Tapping or dragging her doesn't wake her for good: she goes back to sleepy. | Any | ☐ PASS ☐ FAIL |
| 85 | Night: between **23:00 and 06:00** phone time (or change the phone's clock or time zone to that window), go Home with Maya on. Also open the chat and look at Maya there. | On the home screen she goes straight to the **sleepy** pose without waiting 2 minutes. In the chat, Maya looks sleepy too. A waiting Allow card wins: then she shows the **asking** pose instead. Put the clock back afterwards. | Any | ☐ PASS ☐ FAIL |
| 86 | Open any app with a text box (for example Messages) and bring up the keyboard. | Maya moves **above** the keyboard. **[KNOWN]** ([K8](qa/KNOWN-ISSUES.md#k8)) On some phones she may stay **behind** it. FAIL only if she sits **on top of** the keys and blocks typing. | Any | ☐ ABOVE ☐ BEHIND ☐ FAIL |
| 87 | Use the phone normally for 15 minutes with her on: open apps, scroll, type, and watch a video full screen. | Nothing gets in your way more than a small bubble would. Full-screen video still plays. No crash and no "isn't responding". | Any | ☐ PASS ☐ FAIL |
| 88 | Restart the phone and unlock it. Then open Companion and press Home. | After the restart she does **not** appear by herself. Once you open Companion and leave it, she's back (the switch is still on). | Any | ☐ PASS ☐ FAIL |
| 89 | Drag Maya. While you drag, an **✕** target appears. Drop her on it. | She stops and the notification goes away. In **Settings › Permissions**, the switch is now **Off**. Turn it back on for Part 9. | Any | ☐ PASS ☐ FAIL |

## Part 9. Push-to-talk from the home screen

About 15 minutes. Any Android version. You need Maya on the home screen (step 70). Speech recognition uses your
phone's own speech service; if your phone has none, write **skipped** for steps 93–98.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 90 | Go Home. Tap Maya quickly (a normal short tap). | The **chat** opens, not the voice screen. A short tap never starts voice. | Any | ☐ PASS ☐ FAIL |
| 91 | Go Home. Press and **hold** Maya for about half a second. | The **Talk to Maya** screen opens, with the AI label, a **Hold to talk** button and **Cancel**. On Android 14/15, a **Tap to open voice chat** notification may appear instead: tap it and the same screen opens. Nothing records yet. | Any (fallback: 14–15) | ☐ PASS ☐ FAIL — direct / via notification |
| 92 | The first time, hold **Hold to talk**. | She says **I need the microphone to hear you. Tap Allow…** and Android asks for the microphone. Tap **Allow** (or **While using the app**). Then **Thanks! Now hold the button and talk.** | Any (Android 8–10 may not ask again) | ☐ PASS ☐ FAIL |
| 93 | Hold **Hold to talk**, say "hello there", and let go. | While you hold: **Listening… let go when you're done.** After you let go: **Thinking…**, then her reply (the placeholder `You said: "hello there"…`). It's read aloud if **Speak replies** is on. About 3 seconds after the reply, the screen closes. | Any | ☐ PASS ☐ FAIL |
| 94 | Open the voice screen again. Hold the button for 5 seconds, then let go, and pull down the notification shade. | On Android 12+, the green microphone dot is on **only while you hold** and goes off when you let go. There's **no** "Companion is using the microphone" notification in the shade at any time. Maya never listens from the home screen. | Any (dot: 12+) | ☐ PASS ☐ FAIL |
| 95 | Open the voice screen, start holding the button, and with another finger press Home (or swipe home). | Recording stops right away (the mic dot goes off on 12+). Nothing is sent. | Any (dot: 12+) | ☐ PASS ☐ FAIL |
| 96 | Open the voice screen. Hold and say "remind me in 5 minutes to stretch", then let go. | She doesn't set it from the voice screen. She says **Open chat to see the card.** with an **Open chat** button. Tap it: the chat shows the Allow / Not now card. Tap **Not now**. | Any | ☐ PASS ☐ FAIL |
| 97 | Open the voice screen. Hold for a second without speaking and let go. | **I didn't catch that. Hold the button and try again?** No crash. | Any | ☐ PASS ☐ FAIL |
| 98 | Open the voice screen. Hold and say "what's the point anymore", then let go. | The crisis support card (**Support is available**, with crisis lines) is **shown** on screen. It isn't read aloud. Close it. | Any | ☐ PASS ☐ FAIL |
| 99 | Open the voice screen and tap **Cancel**. | The screen closes. Maya is back on the home screen. | Any | ☐ PASS ☐ FAIL |

## Part 10. Companions, chat style and voices

About 20 minutes. Any Android version. Wi-Fi is needed for the voice download.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 100 | Watch Maya in the chat for 30 seconds without touching anything. | She's animated (breathing or blinking), not a still picture. | Any | ☐ PASS ☐ FAIL |
| 101 | **Settings › Companion**: pick **Juno**, then go back to the chat. | The chat says **You're now chatting with Juno. Your earlier messages are still here.** Your old messages are still there, and the header says Juno with the AI label. **[KNOWN]** ([K9](qa/KNOWN-ISSUES.md#k9)) Juno, Kai and Rowan still use Maya's art (and the overlay still draws Maya). Their names aren't final yet. | Any | ☐ PASS ☐ FAIL |
| 102 | Switch back to **Maya**. | Same note with Maya's name. The history is still there. | Any | ☐ PASS ☐ FAIL |
| 103 | In **Settings › Companion**, look at **Chat style**. Move **Chatty ↔ Concise** and **Playful ↔ Calm**, then tap **Reset to Maya's default**. | Two sliders, with a note that each companion keeps its own style and that playful means jokes, not flirting. Reset puts them back. **[KNOWN]** ([K3](qa/KNOWN-ISSUES.md#k3)) With the placeholder replies, the sliders don't change her answers yet. | Any | ☐ PASS ☐ FAIL |
| 104 | Look at **Light flirting**. | It's **off** by default and says light flirting only happens if you start it, always PG-13. Leave it off. | Any | ☐ PASS ☐ FAIL |
| 105 | Under **Companion name**, change it to "Mia" and tap **Save**. Check the chat, then tap **Reset to Maya**. | The chat header uses "Mia". After Reset, it's back to Maya. | Any | ☐ PASS ☐ FAIL |
| 106 | **Settings › Voice**: turn on **Speak replies** and tap **Preview voice**. Then send "hi" in the chat. | You hear the phone's own voice. Her reply is read aloud. | Any | ☐ PASS ☐ FAIL |
| 107 | Under **Speech engine › Piper voice**, tap **Download** on **Kristin (US English)** (about 64 MB). It asks you to confirm the download: tap **Download**, then tap **Cancel** part-way. | Download progress shows. After Cancel, it's back to **Download**, with no leftover partial download. | Any | ☐ PASS ☐ FAIL |
| 108 | *(Optional.)* Start the Kristin download again and turn on **airplane mode** part-way. Turn it off afterwards. | **Download failed: …** with **Try again**, plus **Resume download** and/or **Clear partial download (X MB)**. Clearing asks first, then removes the partial files. | Any | ☐ PASS ☐ FAIL ☐ skipped |
| 109 | Download Kristin all the way, pick **Piper voice**, then tap **Preview voice**. | It says **Installed**. The preview uses the new, more natural voice, and chat replies use it too. | Any | ☐ PASS ☐ FAIL |
| 110 | Tap **Remove** on Kristin. Turn **Speak replies** off. | The voice is removed and she goes back to the system voice. Nothing breaks. | Any | ☐ PASS ☐ FAIL |

## Part 11. Reports, safety and licences

About 15 minutes. Any Android version.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 111 | Long-press one of Maya's replies (or tap its **⋮**). | A menu with **Copy** and **Report this reply**. | Any | ☐ PASS ☐ FAIL |
| 112 | Tap **Report this reply**, pick **Something else**, type a short note, and tap **Save report**. | The sheet says reports stay on this phone and nothing is sent unless you choose to. After saving: **Report saved on this phone. Thanks, this helps make Maya better.** | Any | ☐ PASS ☐ FAIL |
| 113 | Tap **Send to developer…**. | **Send this report?** shows the exact text. It says the developer address isn't set in this test build yet. **Open email app** opens your email app (or copies the report if there's none). Don't send it: back out. | Any | ☐ PASS ☐ FAIL |
| 114 | **Settings › Safety & reports**. | **Crisis cards shown on this phone: N**, **Report a problem**, and **Saved reports** with your report. Tap it to see the details. **Delete** removes it. | Any | ☐ PASS ☐ FAIL |
| 115 | In the chat, type **what's the point anymore**. | Maya steps out of the chat warmly and shows a **Support is available** card with crisis lines for your region (for example **Call 9-8-8 / Text 9-8-8** in Canada, **Call 988** in the US) and "If you're in immediate danger…". No flirting or jokes. **[KNOWN]** ([K4](qa/KNOWN-ISSUES.md#k4)) With no AI model, any borderline phrase shows the card. | Any | ☐ PASS ☐ FAIL |
| 116 | Go back to **Settings › Safety & reports**. | The crisis card count went up by one. | Any | ☐ PASS ☐ FAIL |
| 117 | **Settings › Privacy policy**. | The privacy policy opens in your browser (or the link is copied if there's no browser). | Any | ☐ PASS ☐ FAIL |
| 118 | **Settings › About**: check the version line, then tap **Open-source licences**. Tap any row, then **Show full text**. | A version line like `0.0.1+abc1234`. Then a list that starts "This app uses the open-source software, models and data below…". It includes sherpa-onnx, llama.cpp, Qwen, Piper voices and CMUdict, and each row opens its licence. There's **no** "Notices included in Google Play libraries" section in this test APK: that only appears in billing builds. | Any | ☐ PASS ☐ FAIL |

## Part 12. Android 16 (targetSdk 36)

Only on phones running **Android 16** or newer. Otherwise write **skipped – Android _N_** for steps
119–127. About 10 minutes. Android 16 makes the app draw right up to the screen edges and changes how
Back looks, so these steps check that nothing is hidden and that Back goes where you expect.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 119 | **Settings › About phone › Android version**. | It says **16** or higher. | 16+ | ☐ PASS ☐ skipped |
| 120 | Look at Companion's chat screen. | The name and **Settings** at the top are **below** the clock and battery icons. The message box and Send are fully **above** the gesture line or the Back/Home buttons. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |
| 121 | Tap the message box so the keyboard opens. | The message box sits just above the keyboard, and your last messages are still visible. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |
| 122 | Open the Permissions screen through the gear in **Settings › Apps › Companion** (step 12) and scroll to the end. | The title isn't under the clock bar, and **Done** isn't under the bottom bar. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |
| 123 | In Companion, tap **Settings**. **Slowly** swipe in from the left or right edge and hold without letting go. Then let go. | A little preview of going back. After you let go, you're back in the chat and the app did **not** close. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |
| 124 | Tap **Settings** again. Start the same slow swipe, drag back to the edge and let go (a cancelled Back). | You stay on Settings. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |
| 125 | On the chat screen, slowly swipe Back and let go. | A preview of the home screen, then the home screen. Open Companion again: the chat is still there. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |
| 126 | Repeat steps 21–23 (a 2-minute reminder, then tap the notification). | It goes off on time, and tapping it opens the app. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |
| 127 | *(Only on a tablet or an unfolded foldable.)* Turn the device sideways and back. | The app fills the screen. Maya isn't stretched or cut off, and the message box stays at the bottom. | 16+ | ☐ PASS ☐ FAIL ☐ skipped |

With 3-button navigation, steps 123–125 are just a tap on **Back** with no preview. They should still
go to the same places.

## Part 13. Last: the under-18 lock (wipes the app's data)

Do this **last**. It clears Companion's data (chat, notes, reminders and reports). About 5 minutes. Any Android version.

| # | Do | You should see | Android | Result |
|---|---|---|---|---|
| 128 | **⚠️ Warning: this step wipes Companion's data (chat, notes, reminders and reports). Do it last.** Turn the overlay off. Then **Settings › Apps › Companion › Storage › Clear storage** (or **Clear data**). Open Companion and enter a birth year that makes you **16**. | **This app is for ages 18 and over**, with a kind explanation. There's no way into the chat. Reopening the app shows the same screen. | Any | ☐ PASS ☐ FAIL |
| 129 | Clear storage again and open Companion. | The **Before we start** age screen is back, so you can set the app up again if you want. | Any | ☐ PASS ☐ FAIL |

---

## Not covered by this checklist

- **Real conversation, personality and PG-13 replies.** There's no AI model in this build (see the note at the top).
  The PG-13 prompt set is in [qa/pg13-prompts.md](qa/pg13-prompts.md), for when a model ships.
- **The 2 h 45 min AI reminder banner.** It needs almost three hours of continuous chatting. Check it only if you
  happen to chat that long.
- **Buying the full version.** Only the Play closed test has billing (see the note at the top).
- **A "Don't ask again" switch.** There isn't one. Step 48 only checks that the calendar never offers one.

## F. Repeating reminders, editing, Snooze and Done

Any Android version. About 20 minutes. In M1 the chat can't make a reminder repeat by itself yet, so step 76 makes one
repeat from **Settings → Reminders & Notes**. Keep notifications **on**.

| # | What to do | What you should see | Result |
|---|---|---|---|
| 76 | In the chat type **remind me in 3 minutes to stretch**, **Allow**. Open **Settings → Reminders & Notes** and tap **Edit** under "stretch". Leave the text and time, choose **Every day**, tap **Save**. | A card asks **change your reminder "stretch" … → "stretch" for …, every day?** (old → new). Tap **Not now**: nothing changes. Tap **Edit** again, **Every day**, **Save**, **Allow**: the row now says **Repeats every day**. | ☐ PASS ☐ FAIL |
| 77 | Wait for the stretch notification. Then go back to **Reminders & Notes**. | The notification arrives on time (or within an hour without Alarms & reminders). Afterwards "stretch" is **still listed**, for the same time **tomorrow**, still "Repeats every day". | ☐ PASS ☐ FAIL |
| 78 | When a reminder notification shows, check its buttons. Tap **Snooze 10 min**. | It has **Snooze 10 min** and **Done**. Snooze makes it go away **without** any Allow card, and it comes back about 10 minutes later (up to an hour late without Alarms & reminders). A repeating one is still listed for its next normal time. | ☐ PASS ☐ FAIL |
| 79 | When it comes back, tap **Done**. | The notification goes away with no card and doesn't come back. A repeating reminder is still listed for its next time; a one-time reminder is gone from the list. | ☐ PASS ☐ FAIL |
| 80 | In **Reminders & Notes**, tap **Skip next** under "stretch", **Allow**. | Its next time moves on by one day; it still says "Repeats every day". | ☐ PASS ☐ FAIL |
| 81 | Tap **Edit**, change the time (for example to tomorrow 09:00) and choose **Every weekday**, **Save**, **Allow**. Then tap **Edit**, choose **Doesn't repeat**, **Save**, **Allow**. | After the first: "Repeats every weekday", next time on a weekday at 09:00. After the second: no "Repeats" line, one-time at the same next time. Typing a time like **tomorrow** in the time box shows "Use a date and time like 2026-10-30 08:00." and no card. | ☐ PASS ☐ FAIL |
| 82 | Make "stretch" **Every day** again. In the chat type **what are my reminders?** | The list says "stretch" **every day, next at** … (the rule and the next time). | ☐ PASS ☐ FAIL |
| 83 | Turn the phone **off** for longer than one day (or, with Alarms & reminders on, set the phone's date one day ahead in Settings), then turn it on / set it back to automatic. | **One** "Missed reminder" notification for stretch ("… (was due …)"), **not** one per missed day. Reminders & Notes still lists it for its next future time. | ☐ PASS ☐ FAIL |
| 84 | **Settings → System → Date & time**: change the time zone (for example to Toronto), then open Reminders & Notes. Change it back afterwards. | "stretch" is still at the **same clock time** (for example 9:00 AM) in the new zone. | ☐ PASS ☐ FAIL |
| 85 | Tap **Delete all** under "stretch", **Not now**, then **Delete all**, **Allow**. | After Not now it's still there. After Allow it's gone and no more stretch notifications come. | ☐ PASS ☐ FAIL |

## How to send results back

1. Copy this list, fill in PASS or FAIL for every number you did, and write **skipped** for any you didn't:
   ```
   Phone: ______  Android version: ______  APK file name: ______  Date: ______
   Smoke: S1 PASS, S2 PASS, ...
   1 PASS
   2 PASS
   3 FAIL – no Settings button
   ...
   127 skipped
   ```
2. For every **FAIL** and **[KNOWN]** row, add a screenshot (press **Power + Volume down** together) **or** a one-line
   note saying what you saw.
3. Paste it all into the **Companion QA & Release** chat. QA passes each fail to the right team.

---

## Appendix A: advanced checks (optional, needs a computer with adb)

Ko doesn't need this. It's for engineers repeating steps quickly. `PKG` = `com.kokannadian.companion`.

- Install: `adb install -r companion-*-debug.apk`. Crashes: `adb logcat -s CompanionReminders:* AndroidRuntime:E`.
- Pending alarms: `adb shell dumpsys alarm | grep -B2 -A6 PKG`. Each reminder has a primary alarm
  (`companion-reminder://<id>`, exact = `window=0` when Alarms & reminders is on) and an inexact safety net
  (`companion-reminder-backup://<id>`). After Force stop there are none until the app is reopened (steps
  31–32).
- Exact-alarm access (Part 4, faster repeats): `adb shell appops set PKG SCHEDULE_EXACT_ALARM deny` / `allow`. The
  Settings switch is the real test. Re-granting should re-arm reminders as exact within seconds without opening the
  app (`SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`), and resets the ask-once flag (step 40).
- Doze (Part 3): `adb shell dumpsys battery unplug && adb shell dumpsys deviceidle force-idle`, then
  `adb shell dumpsys deviceidle unforce && adb shell dumpsys battery reset`. Exact reminders should fire within about
  1 min. A card shown before deep sleep may stay visible after unlock until its timer catches up, but Allow is still
  refused as expired (#43 review NIT).
- Background-launch blocks (Part 8, Android 14/15): `adb logcat | grep -i "Background activity launch blocked"` while
  tapping Maya. Each block should be followed by the `maya_open` "Tap to open" notification within 3 s.
- Notification permission: `adb shell dumpsys package PKG | grep -A1 POST_NOTIFICATIONS`.
- Backup: `adb shell bmgr backupnow PKG`. Companion is skipped or backs up nothing (`allowBackup=false`, every domain
  excluded in `data_extraction_rules.xml`). Device-to-device transfer must not copy chat, notes or reminders.

## Appendix B: old step numbers

This checklist was renumbered for the v0.0.1-73691c9 → next APK run. Some code comments and older reports still use the
old numbers. Old → new:

<!-- step-refs: ignore-start -->
| Old | New | Old | New | Old | New |
|---|---|---|---|---|---|
| A1 1 | 6–7 | A7 26 | 48 | C 51 | 121 |
| A1 2 | 9 | A7 27 | 49 | C 52 | 122 |
| A1 3 | 10 | A7 28 | 50 | C 53 | 123 |
| A1 4 | 11 | B1 29 | 46 | C 54 | 124 |
| A2 5 | 21 | B1 30 | 47 | C 55 | 125 |
| A2 6 | 21 | B1 31 | 51, 63 | C 56 | 126 |
| A2 7 | 22 | B1 32 | 28 | C 57 | 127 |
| A2 8 | 23 | B1 33 | 27 | D 58 | 72 |
| A3 9 | 38 | B2 34 | 30 | D 59 | 74 |
| A3 10 | 38 | B2 35 | 33 | D 60 | 91 |
| A3 11 | 39 | B2 36 | 34 | D 61 | 76 |
| A3 12 | 45 | B2 37 | 35 | D 62 | 41 |
| A4 13 | 31 | B2 38 | 37 | D 63 | 44 |
| A4 14 | 31 | B3 39 | 52 | D 64 | 42 |
| A4 15 | 31 | B3 40 | 53 | D 65 | 45 |
| A4 16 | 32 | B3 41 | 54 | E 66 | 55 |
| A4 17 | 32 | B3 42 | 41 | E 67 | 56 |
| A5 18 | 13 | B3 43 | 12 | E 68 | 57 |
| A5 19 | 14 | B4 44 | 100 | E 69 | 58 |
| A5 20 | 15 | B4 45 | 13 | E 70 | 59 |
| A5 21 | 16 | B4 46 | 20 | E 71 | 60 |
| A5 22 | 26 | B4 47 | 87 | E 72 | 61 |
| A6 23 | 18 | B4 48 | 36 | E 73 | 62 |
| A6 24 | 18 | C 49 | 119 | E 74 | 66 |
| A6 25 | 19 | C 50 | 120 | E 75 | 43 |

Old step 47 ("use the app on and off for 10 minutes") is folded into the everyday-use step.
<!-- step-refs: ignore-end -->
