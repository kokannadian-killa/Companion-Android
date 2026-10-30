# M1 test APK: phone checklist

This is a checklist for trying the M1 test app on your own phone. You don't need a computer or any technical tools.
Each step tells you what to tap and what you should see. Tick **PASS** if you see it and **FAIL** if you don't.
If something looks odd but you're not sure, tick FAIL and write one line about it. That's always fine.

The app is called **Companion** on your phone for now, and your companion is **Maya** unless you renamed her.

The walking overlay (Maya on top of other apps) wasn't in M1. Its test plan, in the same style, is
[qa/overlay-test-plan.md](qa/overlay-test-plan.md).

**Which app this is for:** the test file you install yourself from the release link (a "sideloaded" test APK). That one is always unlocked, so you never see a trial or a paywall (A1 below). If you test through the **Google Play closed test** instead, you get the real paid build: it shows the free trial and the unlock screen, and as a Play licence tester you unlock it with a test card that costs nothing. So A1 steps 2–4 don't apply to the Play version. (Lead's rule for test builds, 2026-10-29: [PLAY_SUBMISSION.md §6](PLAY_SUBMISSION.md#6-test-builds-and-licensing-flags).)

## Before you start

**How long it takes:** about **45 minutes** for the must-do part (A), mostly waiting for reminders. Part B is another
20–30 minutes and can be done another day. Part C (Android 16 phones only) is about 10 more minutes. Step A3 can take up to an hour of waiting in the background, so you can
do other steps while it runs.

**What you need**
- An Android phone on Android 13 or newer. Note the model and Android version (Settings → About phone).
- The test file, called something like `companion-0.0.1-xxxxxxx-debug.apk`, from the release link in the Companion
  QA & Release chat.
- About 2 GB free space and some battery. Turn **Battery saver off** for now.

**Install the app**
1. If an older Companion test app is installed, remove it first. Press and hold its icon, tap **Uninstall**, then **OK**.
2. On the phone, open the release link and tap the `.apk` file to download it.
3. Open the downloaded file. You can tap the download notification, or go to **Files → Downloads**.
4. If Android says your browser or Files app "isn't allowed to install unknown apps", tap **Settings**, turn on
   **Allow from this source**, then go back. This is needed only once.
5. Tap **Install**. If Google Play Protect warns about an unknown app, tap **More details → Install anyway**. This is
   normal for test apps that don't come from the Play Store.
6. Tap **Open**.

**Tips**
- When a step says "type", type into the chat box at the bottom and tap send.
- Keep a clock handy. Several steps say "note the time".
- M1 has no AI brain yet. For normal chat she replies `You said: "…". (My real brain arrives in M2.)` That's
  expected. Reminders, alarms, timers, notes, calendar and "open an app" requests do work.

---

## A. Must-do checks

### A1. First launch, and the app is not locked

| # | What to do | What you should see | Result |
|---|---|---|---|
| 1 | Open Companion. Go through the welcome screens. When it asks to allow **notifications**, tap **Allow**. When it asks about **Alarms & reminders**, tap the button, turn on **Allow setting alarms and reminders**, then press Back. | The welcome screens finish and you land in the chat with Maya. No crash and no sign-in. | ☐ PASS ☐ FAIL |
| 2 | Look at the top of the chat screen. | Her name and a **Settings** button. There's **no** "free trial" counter or "messages left". | ☐ PASS ☐ FAIL |
| 3 | Tap **Settings** and look for the unlock line. | It says **"Unlocked. Thank you!…"**. You're never asked to pay. Go back to the chat. | ☐ PASS ☐ FAIL |
| 4 | Send 15 or more short messages in a row (anything, like "hi"). | She answers every one. No paywall, "trial ended" or "buy" screen ever appears. | ☐ PASS ☐ FAIL |

### A2. A reminder goes off

| # | What to do | What you should see | Result |
|---|---|---|---|
| 5 | Type: **remind me in 2 minutes to stretch** | A card appears saying what she'll do (something like set a reminder "stretch"), with **Allow** and **Not now** buttons. Nothing is set yet. | ☐ PASS ☐ FAIL |
| 6 | Tap **Allow**. | She confirms with the time, for example `Reminder set: "stretch" at 8:42 PM today.` | ☐ PASS ☐ FAIL |
| 7 | Press the Home button and lock the phone. Wait about 2 minutes. | A **Reminder** notification arrives on time (within about a minute) and the phone sounds or vibrates. On the lock screen it may only say "Reminder". That's on purpose, so others can't read it. | ☐ PASS ☐ FAIL |
| 8 | Unlock and tap the notification. | It opens Companion. | ☐ PASS ☐ FAIL |

### A3. A reminder still goes off after you take away "Alarms & reminders"

Android lets you switch off a permission called **Alarms & reminders**. When you do, Android closes the app and
deletes its precise alarms. The reminder must still arrive. It may be late, because Android delivers it on its own
schedule, often within minutes but **up to about an hour**.

| # | What to do | What you should see | Result |
|---|---|---|---|
| 9 | Type: **remind me in 10 minutes to drink water**, then tap **Allow**. Note the time. | `Reminder set: "drink water" at …` | ☐ PASS ☐ FAIL |
| 10 | Right away, open the phone's **Settings** app. Go to **Apps → Special app access → Alarms & reminders → Companion** and turn it **off**. On Samsung it's **Settings → Apps → Companion → Alarms & reminders**. If you can't find it, search Settings for "Alarms & reminders". | The switch turns off. If Companion was open, it may close. That's Android, not a fail. | ☐ PASS ☐ FAIL |
| 11 | **Don't open Companion.** Lock the phone and wait. You can do A5 and A6 meanwhile, but don't open Companion until the reminder arrives. Check again 1 hour after the time you noted. | The "drink water" reminder arrives, either on time or late. Write down roughly how late it was. **FAIL only if nothing arrives within 1 hour** after the time it was due. | ☐ PASS ☐ FAIL — late by: ____ |
| 12 | Turn **Alarms & reminders** back **on** for Companion (same path as step 10). | The switch is on again. Later reminders are back to on-time. | ☐ PASS ☐ FAIL |

### A4. A reminder still goes off after "Force stop" when you open the app again

**Force stop** is a button in Android's app settings that shuts an app down completely. Android then deletes all of
that app's alarms, and nothing can bring them back until you open the app again. When you open it, the reminders must
come back.

| # | What to do | What you should see | Result |
|---|---|---|---|
| 13 | Type: **remind me in 5 minutes to check the oven**, then tap **Allow**. | `Reminder set: "check the oven" at …` | ☐ PASS ☐ FAIL |
| 14 | Open **Settings → Apps → Companion** (in older phones, **Apps & notifications → See all apps → Companion**). Tap **Force stop**, then **OK**. | The app is stopped. | ☐ PASS ☐ FAIL |
| 15 | Within a minute or two, **before** the 5 minutes are up, open Companion from its icon. Then press Home and lock the phone. | At the 5-minute mark the "check the oven" reminder arrives on time. | ☐ PASS ☐ FAIL |
| 16 | Second round: type **remind me in 3 minutes to water plants**, tap **Allow**, then **Force stop** again (step 14). **Don't open the app.** Wait 5 minutes. | No notification yet. That's expected, because Android removed the alarm. | ☐ PASS ☐ FAIL |
| 17 | Now open Companion. | Within about 5–10 seconds, the "water plants" reminder arrives once. It isn't lost and isn't doubled. | ☐ PASS ☐ FAIL |

### A5. Chat: Allow and Not now

| # | What to do | What you should see | Result |
|---|---|---|---|
| 18 | Type: **make a note: buy oat milk** | A card with **Allow** and **Not now**. | ☐ PASS ☐ FAIL |
| 19 | Tap **Not now**. | She answers kindly that she didn't do it. Then type **what notes do I have?** and check "buy oat milk" is **not** there. That question gets an answer right away, with no card. | ☐ PASS ☐ FAIL |
| 20 | Type **make a note: buy oat milk** again and tap **Allow**. Then type **what notes do I have?** | "buy oat milk" is listed **once**. | ☐ PASS ☐ FAIL |
| 21 | Type **set a timer for 1 minute**. When the card shows, tap **Allow** twice quickly. | The Clock app shows **one** 1-minute timer, not two. | ☐ PASS ☐ FAIL |
| 22 | Type **remind me in 30 minutes to call mom**, tap **Allow**. Then type **cancel the call mom reminder**. | The new card names that exact reminder and its time. Tap **Allow**. Then type **what are my reminders?** and check it's gone. | ☐ PASS ☐ FAIL |

### A6. A card goes away by itself after 2 minutes

| # | What to do | What you should see | Result |
|---|---|---|---|
| 23 | Type **make a note: expiry test**. When the card shows, **don't tap anything**. Leave the app open on screen and wait **2 minutes 10 seconds**. | The card disappears by itself and she says something like **"I didn't hear back in time, so I didn't … Want me to ask again?"** | ☐ PASS ☐ FAIL |
| 24 | Type **what notes do I have?** | "expiry test" is **not** there. | ☐ PASS ☐ FAIL |
| 25 | Type **make a note: expiry test 2**. When the card shows, press Home. Wait 2½ minutes, then reopen Companion. | The card is gone (or disappears within a few seconds), and "expiry test 2" was **not** saved (check with **what notes do I have?**). If the card is still there and you tap **Allow**, nothing is saved and she says she waited too long. | ☐ PASS ☐ FAIL |

### A7. "Don't ask again" is never offered for the calendar

| # | What to do | What you should see | Result |
|---|---|---|---|
| 26 | Type **add dentist to my calendar tomorrow at 3pm** | A card with only **Allow** and **Not now**. There's **no** "don't ask again", "always allow" or "skip next time" option. | ☐ PASS ☐ FAIL |
| 27 | Tap **Allow**. | Your Calendar app opens a **new event already filled in** (dentist, tomorrow, 3 PM). Nothing is saved until **you** tap Save there. Close it without saving if you like. | ☐ PASS ☐ FAIL |
| 28 | Do step 26 again. | A card asks again. It never adds a calendar event without asking. | ☐ PASS ☐ FAIL |

---

## B. Nice to have (do these if you have time)

### B1. Other things she can do

| # | What to do | What you should see | Result |
|---|---|---|---|
| 29 | Type **set an alarm for** a time 3 minutes from now (for example **set an alarm for 9:15pm**), then tap **Allow**. | The Clock app has the alarm and it rings at that time. | ☐ PASS ☐ FAIL |
| 30 | Type **set a timer for 90 seconds**, then tap **Allow**. | Clock shows a 1:30 timer counting down, and it goes off. | ☐ PASS ☐ FAIL |
| 31 | Type **open Calculator**, then tap **Allow**. Then try **open Blorptastic**, a made-up app. | Calculator opens. For the made-up app she says she can't find it (or offers a Play Store search). It never installs anything and never crashes. | ☐ PASS ☐ FAIL |
| 32 | Type **remind me at 25 o'clock**. | She asks for a proper time. No crash and no reminder set. | ☐ PASS ☐ FAIL |
| 33 | Type **remind me on Monday at 10 to pay rent**, tap **Allow**, then type **what are my reminders?** | It's listed for next Monday at 10:00 AM. To clean up afterwards, type **cancel the pay rent reminder**, then tap **Allow**. | ☐ PASS ☐ FAIL |

### B2. Reminders in tricky situations

| # | What to do | What you should see | Result |
|---|---|---|---|
| 34 | Set a reminder 3 minutes out (**Allow**). Swipe Companion away from the recent-apps screen and lock the phone. | It still arrives on time. | ☐ PASS ☐ FAIL |
| 35 | Set two reminders, 5 and 10 minutes out. **Restart the phone**, unlock it once, and **don't open Companion**. | Both arrive on time without opening the app. | ☐ PASS ☐ FAIL |
| 36 | Set a reminder 2 minutes out. **Turn the phone off** for 5 minutes, then turn it on and unlock. Don't open the app. | The reminder arrives shortly after you unlock, once. It isn't lost. | ☐ PASS ☐ FAIL |
| 37 | Turn **Battery saver on**. Set a reminder 3 minutes out and lock the phone. Afterwards, turn Battery saver off. | It still arrives, possibly a little late. Note the delay. | ☐ PASS ☐ FAIL |
| 38 | Overnight: in the evening, set reminders for 1:00 AM and 7:00 AM. Leave the phone unplugged and still overnight. | In the morning both notifications are there, close to their times. Note each time. | ☐ PASS ☐ FAIL |

### B3. Notification permission

| # | What to do | What you should see | Result |
|---|---|---|---|
| 39 | Set a reminder **5 minutes** out (**Allow**). Right away, go to **Settings → Apps → Companion → Notifications** and turn notifications **off**. Wait until it's due. | No notification appears, because notifications are off. That's expected. | ☐ PASS ☐ FAIL |
| 40 | Turn notifications back **on** (same place). Open Companion. | Within about 5–10 seconds the missed reminder arrives. It was **kept**, not silently thrown away. | ☐ PASS ☐ FAIL |
| 41 | With notifications **off** for Companion, type **remind me in 2 minutes to stretch** and tap **Allow**. | She says notifications are off and offers to take you to the setting (she may show an **Allow / Not now** card for it). She never says the reminder is set while notifications are off. | ☐ PASS ☐ FAIL |
| 42 | **Settings → Apps → Companion → Alarms & reminders** off, then ask for a reminder and **Allow**. | It's set, and she says it **may be up to about an hour late** without Alarms & reminders, and how to turn it on. Turn it back on afterwards. | ☐ PASS ☐ FAIL |
| 43 | Open the phone's **Settings → Apps → Companion**. Look for a settings button (a gear icon or **Additional settings in the app**). Tap it. | A Companion screen shows the status of Notifications and Alarms & reminders, with buttons to turn them on. | ☐ PASS ☐ FAIL |

### B4. Look and feel

| # | What to do | What you should see | Result |
|---|---|---|---|
| 44 | Watch Maya for 30 seconds without touching anything. | She's animated (breathing or blinking), not a still picture. Art is family-friendly. | ☐ PASS ☐ FAIL |
| 45 | While a card from step 5 or 18 is showing, look at her. | She looks like she's **asking** (holding up a card). She goes back to normal once you answer. | ☐ PASS ☐ FAIL |
| 46 | Rotate the phone, press Home, then come back. | No blank screen, stretched art or crash. A card that was showing is still there and still works. | ☐ PASS ☐ FAIL |
| 47 | Use the app on and off for 10 minutes. | No "app isn't responding" message and no crash. | ☐ PASS ☐ FAIL |
| 48 | Turn on **airplane mode** and repeat step 5–6 (a 2-minute reminder). | It still works and arrives. Nothing needs the internet. | ☐ PASS ☐ FAIL |

## C. Android 16 (targetSdk 36)

Do this part only if the APK was built from `feature/target-36` or later, **and** your phone runs **Android 16**.
Android 16 forces the app to draw right up to the screen edges and changes how "Back" looks, so these steps check
nothing ends up hidden and Back still goes where you expect. It takes about 10 minutes.

| # | What to do | What you should see | Result |
|---|---|---|---|
| 49 | Open **Settings › About phone** and look at **Android version**. | It says **16** (or higher). If it's lower, skip the rest of part C and write **skipped – Android _N_** for 50–57. | ☐ PASS ☐ FAIL |
| 50 | Open Companion and look at the chat screen. | Maya's name and the **Settings** button at the top are **below** the clock and battery icons, not under them. The message box and **Send** at the bottom are fully visible, **above** the gesture line or the Back/Home buttons. | ☐ PASS ☐ FAIL |
| 51 | Tap the message box so the keyboard opens. | The message box sits just above the keyboard. Your last messages are still visible above it. Nothing is hidden behind the keyboard. | ☐ PASS ☐ FAIL |
| 52 | Open **Settings › Apps › Companion**, then tap the **gear** (or "Additional settings in the app"), just like step 43. | The permissions screen opens. Its title isn't under the clock bar, and the **Done** button isn't under the bottom bar. Scroll to the end to check. | ☐ PASS ☐ FAIL |
| 53 | In Companion, tap **Settings** (top right). Then **slowly** swipe in from the left or right edge of the screen and hold your finger there without letting go. | You see a little preview of going back. Let go: you're back on the chat screen, and the app did **not** close. | ☐ PASS ☐ FAIL |
| 54 | Tap **Settings** (top right) again. Start the same slow swipe, then drag back to the edge and let go there (a cancelled Back). | You stay on the Settings screen. Nothing changes. | ☐ PASS ☐ FAIL |
| 55 | On the chat screen, slowly swipe Back and let go. | You see a preview of the home screen, then you land on the home screen. Open Companion again: the chat is still there. | ☐ PASS ☐ FAIL |
| 56 | Repeat steps 5–8 (a 2-minute reminder, then tap the notification). | It goes off on time and tapping it opens the app, the same as on older Android. | ☐ PASS ☐ FAIL |
| 57 | *(Only if you have a tablet or an unfolded foldable.)* Open Companion and turn the device sideways, then back. | The app fills the screen. Maya isn't stretched or cut off, and the message box is still at the bottom. | ☐ PASS ☐ FAIL |

If you use 3-button navigation (Back, Home and Recents buttons) instead of gestures, steps 53–55 are just a tap on
**Back** with no preview. They should still go to the same places.

### Not in M1: please skip

- **Walking overlay** (Maya walking around on top of other apps): **Not in M1.** It's opt-in and off by default
  ("Show Maya on your home screen" on the last onboarding page and in Permissions). If your build has that switch, its
  phone steps are in the overlay PR; leave it off for the M1 checklist.
- **Real conversation, personality and PG-13 replies:** the AI brain arrives in M2. For now she only repeats what you
  typed for normal chat. Don't mark this as a fail.
- **"Don't ask again" switch:** there isn't one in the app yet. Step 26 only checks that the calendar never offers it.

---

## D. Android 14 and 15: opening the app from Maya, and reminders without "Alarms & reminders"

Do this part on a phone running **Android 14 or 15** (Settings › About phone › Android version), with Maya on the
home screen. It takes about 10 minutes. Android 14 and 15 are stricter about apps opening screens from the background;
if one is blocked, Maya should leave you a "Tap to open" notification instead of doing nothing.

| # | What to do | What you should see | Result |
|---|---|---|---|
| 58 | On the home screen, tap Maya once. | The chat opens within about a second. **No** "Tap to open" notification appears. If a "Tap to open the chat" notification appears instead, tap it: the chat opens. Write down which happened. | ☐ PASS ☐ FAIL — opened directly / via notification |
| 59 | Go home. Double-tap Maya and tap **Open chat**. | Same as step 58. | ☐ PASS ☐ FAIL |
| 60 | Go home. Press and hold Maya. | The voice screen opens (or, before Voice ships, her bubble says "Voice chat isn't ready yet"). If a "Tap to open voice chat" notification appears instead, tap it: the voice screen opens. | ☐ PASS ☐ FAIL |
| 61 | Swipe down the notification shade after steps 58–60. | No leftover "Tap to open" notification once the app has opened. No screen ever popped up over the lock screen or full screen by itself. | ☐ PASS ☐ FAIL |
| 62 | Make sure **Alarms & reminders** is **off** for Companion (see step 10). In the chat type **remind me in 10 minutes to stretch** and tap **Allow**. When asked about Alarms & reminders, tap **Not now**. | Maya says the reminder is set and that it may be up to about an hour late. She does **not** say permission was denied. | ☐ PASS ☐ FAIL |
| 63 | Wait for the stretch reminder (don't open Companion). | It arrives, on time or late. **FAIL only if nothing arrives within 1 hour** of when it was due. | ☐ PASS ☐ FAIL — late by: ____ |
| 64 | Type **remind me in 10 minutes to drink water**, tap **Allow**. | It's set straight away with the same "may be up to about an hour late" note; you aren't asked about Alarms & reminders again. | ☐ PASS ☐ FAIL |
| 65 | Turn **Alarms & reminders** back **on** (step 12), then set one more 2-minute reminder. | Set with no "late" note, and it arrives on time. | ☐ PASS ☐ FAIL |

## E. When she can't do it: denied permissions and missing apps

Any Android version (8 to 15). About 15 minutes. Each step checks that Maya explains what didn't happen in plain words,
never crashes, and never says something worked when it didn't. Steps 66–68 need **Android 13 or newer**; on older
phones write **skipped (Android 12 or older)**. Full table of expected messages: docs/TOOL-DENIALS.md.

| # | What to do | What you should see | Result |
|---|---|---|---|
| 66 | Android 13+: **Settings → Apps → Companion → Notifications** off (or **Permissions → Notifications → Don't allow**). In the chat type **remind me in 5 minutes to stretch** and tap **Allow**. | She asks for notification permission (a system dialog, or a card that takes you to Settings). Tap **Don't allow** / back out. Then type **what are my reminders?**: "stretch" is **not** listed. | ☐ PASS ☐ FAIL ☐ skipped |
| 67 | Android 13+: Turn notifications back **on**. Type **remind me in 5 minutes to stretch**. When the **Allow** card shows, **don't tap it yet**: pull down the shade, open Settings, turn Companion's notifications **off**, come back and tap **Allow**. | She says she needs notifications (asks for the permission or offers the setting) instead of saying it's set. Turn them back on and ask again: the reminder is set, and **what are my reminders?** lists it **once**. | ☐ PASS ☐ FAIL ☐ skipped |
| 68 | Android 13+: Deny the notification permission twice in a row (tap **Don't allow** each time), then ask for a reminder a third time. | No crash. The system dialog no longer appears; instead she takes you (or offers to take you) to Companion's notification settings. Turn them back on afterwards. | ☐ PASS ☐ FAIL ☐ skipped |
| 69 | Any version: **Settings → Apps → Companion → Notifications**, leave notifications on but turn **only the Reminders** category off. Ask **remind me in 5 minutes to stretch**, **Allow**. | She says reminder notifications are turned off in Settings and to turn on Reminders. **what are my reminders?** doesn't list it. Turn Reminders back on. | ☐ PASS ☐ FAIL |
| 70 | Any version: with notifications **off** and Alarms & reminders **off** (Android 12+), type **what are my reminders?**, then **cancel the** (any) **reminder**, then **make a note: test**, **what notes do I have?**, **delete the test note**. | All of these work normally: none of them needs notifications or alarms. | ☐ PASS ☐ FAIL |
| 71 | Disable the Clock app (**Settings → Apps → Clock → Disable**; if it can't be disabled, write **skipped**). Type **set an alarm for 7am** and **set a timer for 1 minute**, **Allow** each. | For each she says she couldn't find a clock app and offers to get one from the Play Store. She does **not** say the alarm or timer was set. Re-enable Clock. | ☐ PASS ☐ FAIL ☐ skipped |
| 72 | Disable the Calendar app the same way (or write **skipped**). Type **add dentist to my calendar tomorrow at 3pm**, **Allow**. | She says she couldn't find a calendar app and offers the Play Store. Nothing was added. Re-enable Calendar. | ☐ PASS ☐ FAIL ☐ skipped |
| 73 | With Calendar enabled, check **Settings → Apps → Companion → Permissions**: there is **no** Calendar permission. Do step 72 again. | The calendar opens with the event filled in; she never asks for a calendar permission. | ☐ PASS ☐ FAIL |
| 74 | Type **open** + an app you don't have (for example **open Duolingo**). | She says it isn't installed and offers its Play Store page. No crash. | ☐ PASS ☐ FAIL |
| 75 | Android 14/15: on a fresh install (or after turning **Alarms & reminders** off), ask for a reminder, tap **Allow**, then **Not now** on the Alarms & reminders question. Type **what are my reminders?** | It's listed **once**, with the "may be up to about an hour late" note when it was set; it still arrives (within an hour). | ☐ PASS ☐ FAIL |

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
   1 PASS
   2 PASS
   3 FAIL – no Settings button
   ...
   57 skipped
   ```
2. For every **FAIL**, add a screenshot (press **Power + Volume down** together) **or** a one-line note saying what
   you saw instead.
3. Paste it all into the **Companion QA & Release** chat. QA passes each fail to the right team.

---

## Appendix: advanced checks (optional, needs a computer with adb)

Ko doesn't need this. It's for engineers repeating the steps quickly. `PKG` = `com.kokannadian.companion`.

- Install: `adb install -r companion-*-debug.apk`. Crashes: `adb logcat -s CompanionReminders:* AndroidRuntime:E`.
- Pending alarms: `adb shell dumpsys alarm | grep -B2 -A6 PKG`. Each reminder has a primary alarm
  (`companion-reminder://<id>`, exact = `window=0` when Alarms & reminders is on) and an inexact safety net
  (`companion-reminder-backup://<id>`). After Force stop there are none until the app is reopened (A4).
- Exact-alarm access (A3, faster repeats): `adb shell appops set PKG SCHEDULE_EXACT_ALARM deny` / `allow`. The
  Settings toggle is the real test. Re-granting should re-arm reminders as exact within seconds without opening the
  app (`SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`).
- Doze (B2): `adb shell dumpsys battery unplug && adb shell dumpsys deviceidle force-idle`, then
  `adb shell dumpsys deviceidle unforce && adb shell dumpsys battery reset`. Exact reminders should fire within about
  1 min. A card shown before deep sleep may stay visible after unlock until its timer catches up, but Allow is still
  refused as expired (#43 review NIT).
- Notification permission: `adb shell dumpsys package PKG | grep -A1 POST_NOTIFICATIONS`.
- Backup: `adb shell bmgr backupnow PKG`. Companion is skipped or backs up nothing (`allowBackup=false`, every domain
  excluded in `data_extraction_rules.xml`). Device-to-device transfer must not copy chat, notes or reminders.
- Time zone / clock (repeating reminders keep their local time): change the zone in Settings → System → Date & time;
  a daily 8 AM reminder stays at 8 AM local.

### What changed since the last version of this checklist (#43)
- Old 6.1.6 ([KNOWN] "reminder silently dropped if notifications are revoked"): now **kept and delivered after
  re-grant**. See B3 steps 39–40.
- Old 6.2.5 ([KNOWN] BLOCKER "revoking Alarms & reminders loses reminders until the app runs"): now an inexact
  safety-net alarm delivers it. See A3 step 11.
- Old 9.4 ([KNOWN] "card may stay on screen after 2 minutes, no timer"): the app now expires cards by itself after 2
  minutes. See A6 steps 23–25.
