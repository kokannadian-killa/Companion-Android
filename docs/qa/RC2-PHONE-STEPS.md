# RC2 phone steps (for Ko)

Plain steps for checking the **RC2** test build on your own phone. You don't need to be a developer.
There are three short runs: a fresh install, an update over **v0.0.1-2e5fd46**, and an update over
**v0.0.1-be0577f** (the build that closed on launch). Write what you see in the
[results template](#results-template) at the end and paste it into chat.

- RC2 build: `main` at **`1777a31f`**. It isn't published yet; Companion Lead publishes it as a GitHub pre-release
  (link **TBD**) only after Ko says yes. The APK will be named `companion-0.0.1-1777a31-debug.apk`, and the
  pre-release also has a `.sha256` file.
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

## A. Fresh install

1. **Uninstall Companion** if it's on the phone (long-press the icon › **Uninstall**, or Settings › Apps ›
   Companion › **Uninstall**). **This deletes everything Companion saved on this phone:** reminders, notes, chat
   and settings. Do run B first if you want to keep them for that run.
2. Download the RC2 APK from the RC2 pre-release page (link: **TBD**) and check the sha256 if you can.
3. Open the downloaded file and install it (allow unknown sources if asked).
4. Open **Companion**.
5. **Expect:** the age screen (**What year were you born?**), then setup, then the chat.
6. Finish setup, send a message, then **wait 30 seconds** and tap around: Settings, back to the chat, the
   home button, and open the app again.
7. **PASS** if it never closes, there's no "keeps stopping" or clear-cache prompt, and no **Companion couldn't
   start** screen.

## B. Update over v0.0.1-2e5fd46 (keep your data)

1. Uninstall Companion (as in A.1, which wipes its data), then install
   [v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46)
   (`companion-0.0.1-2e5fd46-debug.apk`) and open it.
2. Finish setup, then:
   - set a reminder (for example type **remind me tomorrow at 9 to call mom** and tap **Allow**);
   - save a note (for example **make a note: buy milk**, then **Allow**);
   - in **Settings › Voice**, change **Speak replies**, the speech rate, the pitch and the voice from their
     defaults. **Write down what you set.**
3. Close Companion (just go home; don't uninstall).
4. Install the RC2 APK **over it, without uninstalling**. Android should say it's an **update**.
5. Open **Companion**.
6. **Expect:** it opens straight into the **chat** (no age screen or setup again). Your reminder and note are in
   **Settings › Reminders & Notes**, and every voice setting you wrote down is unchanged. This matches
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
4. **Expect:** a clean launch, either the age screen (if be0577f never got past start-up) or the chat (if it did).
   be0577f has no crash recorder (that arrived after it, in #393), so RC2 won't show a **closed unexpectedly**
   screen for be0577f's crash.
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
