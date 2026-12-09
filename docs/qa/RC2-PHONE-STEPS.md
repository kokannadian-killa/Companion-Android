# RC2 phone steps (for Ko)

Plain steps for checking the **RC2** test build on your own phone. You don't need to be a developer.
There are three short runs: a fresh install, an update over **v0.0.1-2e5fd46**, and an update over
**v0.0.1-be0577f** (the build that closed on launch). Write what you see in the
[results template](#results-template) at the end and paste it into chat.

- Final RC build: `main` at **`ddd667d2`**. It supersedes RC2 (`1777a31f`) and RC3 (`2f164d75`), neither published. It
  isn't published yet; Companion Lead publishes it as a GitHub pre-release (link **TBD**) only after Ko says yes. The APK
  will be named `companion-0.0.1-ddd667d-debug.apk`, and the pre-release also has a `.sha256` file. Wherever these steps
  say **RC2**, use the final RC APK: the screens and steps are the same. One difference: on a French phone the start-up error screen
  and the **closed unexpectedly** screen are now in French (#404).
- **Two final RC APKs, and which one tests what** (both `main` at `ddd667d2`, versionName `0.0.1+ddd667d`, versionCode 1,
  signed with the same Android Debug key, so either installs as an update over the older builds):
  - **Placeholder (Echo) APK**: `companion-0.0.1-ddd667d-debug.apk`, 40,522,359 bytes, sha256
    `ff9f2ce10890fe28cfd95d78b0ea871ed2120b881ad9d8b77edc7d253bdeb63d` (QA's copy:
    `/workspace/qa-artifacts/candidate-ddd667d2/companion-0.0.1-ddd667d-debug.apk`). It has no on-device chat model
    and no model download. Use it for the runs below: first run, the updates over 2e5fd46 and be0577f, and Piper voice
    downloads (#413, #417).
  - **On-device model (native) APK**: `companion-0.0.1-ddd667d-native-debug.apk`, 96,965,465 bytes, sha256
    `639b2b1ac54c48db84028c884f34f3d74af6f8e6ef3a9cd4e24e68762e5f78f0` (QA's copy:
    `/workspace/qa-artifacts/candidate-ddd667d2/companion-0.0.1-ddd667d-native-debug.apk`). Only this one covers the
    chat model download and the storage and memory fixes (#414, #415, #416, #418). The model itself is not in the APK;
    it downloads on first use. The steps below are written for the placeholder APK; with the native APK the chat
    also offers the model download.
  - Both include the **closed unexpectedly** screen that records the last crash (it shows in test builds only), which
    be0577f didn't have.
- Older builds (both kept as pre-releases):
  [v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46) and
  [v0.0.1-be0577f](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-be0577f)
  (superseded: it closes on launch).
- The full checklist is still [RC-PHONE-TEST.md](RC-PHONE-TEST.md). Runs B and C below are the phone version of
  its RC36 row and of the upgrade case in [LAUNCH-SMOKE-GATE.md](LAUNCH-SMOKE-GATE.md#2-device-half-before-any-pre-release).

## Before you start

- **Why an update works:** every test build so far is **versionCode 1** (`versionCode = 1` in
  `app/build.gradle.kts`; only the versionName changes, `0.0.1+<sha>`). They're all signed with the same Android
  Debug key. Android lets you install an APK over one with the same versionCode and the same key, and treats it
  as an update that keeps the app's data. It only refuses an update when the new versionCode is *lower* or the key is
  different. So installing RC2 over 2e5fd46 or be0577f should just work.
- **If Android refuses** (for example **App not installed**, **The package conflicts with an existing package**,
  or a Play Protect warning that blocks it): write down the exact message, take a screenshot, and **don't
  uninstall** unless Lead or QA asks you to. Uninstalling wipes the data that the update test needs.
- **Unknown sources:** the first time you open an APK from your browser or Files app, Android asks to allow
  installs from that app. Tap **Settings**, turn on **Allow from this source**, then go back and tap **Install**.
  If Play Protect asks, choose **Install anyway** (this is a test build, so Play Protect doesn't know it).
- **Checking the sha256 (optional):** the pre-release has a `.sha256` file with a long code. If you have a
  computer, run `sha256sum companion-0.0.1-<sha>-debug.apk` (Mac: `shasum -a 256 …`) and check the code matches.
  On the phone, a file-hash app can do the same. If you can't, write **sha not checked**; that's fine.
- **What counts as a FAIL** in every run:
  - the app closes on its own;
  - Android shows **"Companion keeps stopping"**, **"Companion has stopped"** or offers to **clear cache**;
  - the screen **Companion couldn't start** appears (see [If something goes wrong](#if-something-goes-wrong)).
- **Not a FAIL:** tapping **Not now**, **Skip** or Android's **Don't allow** on any permission step, and simple,
  canned chat replies (Maya says so in her first message: *This is a test build, so my chat replies are only a
  placeholder for now*). RC2 has no on-device chat model, so there's no model download card and replies are
  a placeholder. The app is called **Companion** on the home screen and in Settings › Apps.

## A. Fresh install

1. **Uninstall Companion** if it's on the phone (long-press the icon › **Uninstall**, or Settings › Apps ›
   Companion › **Uninstall**). **This deletes everything Companion saved on this phone:** reminders, notes, chat
   and settings. Do run B first if you want to keep them for that run.
2. Download the RC2 APK from the RC2 pre-release page (link: **TBD**) and check the sha256 if you can.
3. Open the downloaded file and install it (allow unknown sources if asked).
4. Open **Companion**.
5. **Expect these screens, in this order** (all in English):
   1. **Before we start**, asking **What year were you born?**, with a **Birth year** box and a **Continue**
      button. Enter your real birth year. If you were born exactly 18 years ago, it also asks **Has your birthday
      this year already happened?** (**Yes** / **No**). A year that isn't four digits shows **Please enter a
      four-digit year.**
      **Don't enter a year under 18 to test it:** that locks the app on **This app is for ages 18 and over**
      until you uninstall. That screen is the age block working, not a crash, but it ends this run.
   2. **Before you chat**, a short list (the companion is an AI, not a person; may not suit some minors; 18 and
      over; not therapy or a crisis service; crisis lines show automatically). Tap **I understand**.
   3. Setup, a few pages with **Skip** at the top right and **Next** at the bottom. There's no companion picker in
      RC2: Maya is the only companion, so setup starts at her hello.
      - **Hi, I'm Maya!** (a test-build line, *Just so you know: I'm an AI companion, not a person.*, and how to
        report a message by long-pressing it).
      - **Here's what I can do** (reminders, alarms, timers, calendar, notes, open apps).
      - **Our chats stay on your phone** (starts with *Test build: you're not chatting with a person, and chat
        replies are a placeholder, not AI.*).
      - **Can I send you notifications?** (Android 13 and later, only if they're not on yet). **Allow
        notifications** opens Android's own question; **Allow** turns it on (the page then says **Notifications are
        on ✓**). If you tap **Don't allow** or the bottom **Not now**, setup just goes on; reminders can't pop up
        until you turn notifications on later in Settings › Permissions.
      - **Let reminders fire on time** (usually only on Android 14 and later, where this is off for new installs).
        **Open settings** goes to Android's **Alarms & reminders** page; turn on **Allow setting alarms and
        reminders** and come back (**Alarms & reminders allowed ✓**). **Not now** skips it; reminders still work
        but can be a little late.
      - **Want me on your home screen?** with a **Show Maya on your home screen** switch. It's off; leave it off
        for this run. Turning it on sends you to Android's **Display over other apps** page.
      - The last page's button is **Let's chat**.
   4. The **chat**: **Maya** with **AI companion · not a human** under it and a **Settings** button at the top,
      her first message (*Hi! I'm Maya. This is a test build, so my chat replies are only a placeholder for now,
      but I can still help with reminders, alarms, timers and notes.*), and a **Say something** box with **Send**.
   Android only asks for the microphone if you tap the mic in the chat; **Don't allow** there just shows a note.
6. Send a message, then **wait 30 seconds** and tap around: Settings, back to the chat, the home button, and open
   the app again. Replies are read aloud (**Speak replies** starts on); that's expected.
7. **PASS** if it never closes, there's no "keeps stopping" or clear-cache prompt, and no **Companion couldn't
   start** screen.

## B. Update over v0.0.1-2e5fd46 (keep your data)

1. Uninstall Companion (as in A.1, which wipes its data), then install
   [v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46)
   (`companion-0.0.1-2e5fd46-debug.apk`) and open it.
2. Finish setup (as in A.5), then:
   - set a reminder: type **remind me to call mom at 6 pm** and tap **Allow** on the card (if it asks about
     notifications first, allow them);
   - save a note: type **take a note: buy milk**, then **Allow**;
   - in **Settings**, in the **Voice** section, change **Speak replies**, **Speed**, **Pitch** and **Voice**
     (it starts on **System default**) from their defaults. **Write down what you set.**
3. Close Companion (just go home; don't uninstall).
4. Install the RC2 APK **over it, without uninstalling**. Android should say it's an **update**.
5. Open **Companion**.
6. **Expect:** it opens straight into the **chat**: no **Before we start**, no **Before you chat** and no setup
   pages again, and no update or "what's new" message (RC2 keeps the same saved answers as 2e5fd46). Your
   reminder and note are in **Settings › Reminders & Notes**, and every voice setting you wrote down is unchanged. This matches
   [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC36 and the voice rows RC33–RC35.
7. Wait 30 seconds and tap around as in A.6. **PASS** if it never closes and nothing you set was lost.

## C. Update over v0.0.1-be0577f (the build that closed)

1. Uninstall Companion (as in A.1), then install
   [v0.0.1-be0577f](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-be0577f)
   (`companion-0.0.1-be0577f-debug.apk`) and open it.
   **It will probably close or offer to clear cache. That's expected, and it's the point of this run.** Don't
   tap **Clear cache** or **Clear storage**; just close the message. If it opens fine instead, finish setup and
   write **be0577f opened** in the template.
2. Install the RC2 APK **over it, without uninstalling**.
3. Open **Companion**.
4. **Expect:** a clean launch. If be0577f closed before you got through setup, RC2 starts from the beginning, as in
   A.5 (**Before we start**, **Before you chat**, setup, chat); finish it. If be0577f opened and you finished
   setup, RC2 goes straight to the chat. be0577f has no crash recorder (that arrived after it, in #393), so RC2
   won't show a **closed unexpectedly** screen for be0577f's crash, and there's no model-loading notice either (RC2
   has no on-device model). Seeing the age screen again here is not a FAIL.
5. Wait 30 seconds and tap around as in A.6. **PASS** if it never closes and there's no clear-cache prompt and no
   **Companion couldn't start** screen.

## If something goes wrong

RC2 is a debug-signed test build (`tools/release-apk.sh` only ships a debuggable APK), so it includes the crash
recorder from #393. You may see one of two screens. Both show the same three buttons and a block of small text
underneath (the details: app version, Android level and what failed):

- **Companion couldn't start**, with "Something went wrong while opening the app. Try again. If it keeps
  happening, copy the details below and send them to us." Buttons: **Try again**, **Copy details**, **App info**.
  This means start-up failed this time, but the app caught it instead of closing.
- **Companion closed unexpectedly last time**, with "This test build saved what went wrong. Copy the details
  below and send them to us, then tap Continue." Buttons: **Continue**, **Copy details**, **App info**. This means
  the app crashed on the previous open; it shows only once, on the next open.

These screens are in English even on a French phone (they have no French text yet). The crash recorder only exists
in test builds like this one; a store (release) build wouldn't show the "closed unexpectedly" screen.

What to do:

1. Tap **Copy details** (it changes to **Details copied**) and paste the text into chat to Lead or QA.
2. Take a screenshot of the screen.
3. Note the phone model, the Android version (Settings › About phone), which run and step you were on (A, B or C),
   and whether it was a fresh install or an update.
4. Then tap **Try again** (or **Continue**) and write down what happens next.
5. Optional, only if you have a computer with `adb` set up and USB debugging on: plug the phone in and run
   `adb logcat -b crash -d > crash.txt`, then send us `crash.txt`. This also catches crashes the app can't record
   itself, such as native crashes.

Don't uninstall, clear storage or reinstall after a failure unless we ask; the saved data may be what we need.

## Results template

Copy this into chat and fill it in:

```
Phone model:                 Android version:
RC2 sha256 checked: yes / no / matched

A. Fresh install             PASS / FAIL   notes:
B. Update over 2e5fd46       PASS / FAIL   install msg:          data kept (reminder / note / voice): yes / no
C. Update over be0577f       PASS / FAIL   be0577f itself: closed / opened   install msg:

Error or "closed unexpectedly" screen seen? no / yes (run + step):
Copy details text pasted? yes / no      Screenshot sent? yes / no
adb logcat -b crash: not run / sent
Anything else odd:
```
