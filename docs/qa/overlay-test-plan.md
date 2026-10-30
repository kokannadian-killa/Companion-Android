# Walking overlay (M2): phone test plan

> **DRAFT until Actions' overlay PR lands.** This plan follows the design in `docs/OVERLAY-ACTIONS.md`
> (branch `feature/overlay-and-approvals`: its Part 1 and the Lead decisions) and `docs/PLAY_SUBMISSION.md` §1.
> Button names, switch names and notification text may change when the code lands. QA will update this page against
> the real build before anyone runs it. If what you see differs only in wording, write a note, not a FAIL.

Same style as [TEST_APK.md](../TEST_APK.md): do each step, compare with **What you should see**, then tick PASS or
FAIL. Steps are numbered **O1, O2, …** so they don't clash with TEST_APK's numbers. Send results back the same way as
[TEST_APK › How to send results back](../TEST_APK.md#how-to-send-results-back).

## Before you start

- **Build:** a test APK that includes the overlay (the `play` flavor with the overlay switched on, or `direct`).
  The file name will say which build it is. Install it the same way as TEST_APK "Before you start".
- **Phone:** ideally Android 14, 15 or 16. Write the Android version at the top of your results. Part 9 is for
  Android 16 only. Part 10 (push-to-talk) needs one Android 14 **and** one Android 15 phone.
- **Time:** about 40 minutes for parts 1–8, plus **one hour of waiting** (screen off) for part 6, plus about 15 minutes per phone for part 10. You can do other
  steps before or after the wait.
- Charge the phone to **at least 60 %**. Unplug it for part 6.
- Names used below (may change):
  - The in-app switch: **Settings › Show Maya over other apps**.
  - The Android page: **Display over other apps**.
  - The notification: **"Maya is on your screen"**, with **Hide/Show** and **Stop** buttons.

---

## Part 1. Turning her on (opt-in)

| # | What to do | What you should see | Result |
|---|---|---|---|
| O1 | Fresh install. Go through onboarding. If there's a **"Maya on your home screen"** page, tap **Not now**. | Onboarding finishes. Maya is **not** on your home screen. Nothing was turned on for you. | ☐ PASS ☐ FAIL |
| O2 | Press Home. Wait a minute. Restart the phone, wait another minute, and look at the home screen. | Still no Maya over other apps. She never turns herself on. | ☐ PASS ☐ FAIL |
| O3 | Open Companion, tap **Settings**, find **Show Maya over other apps**. | The switch is **off**. | ☐ PASS ☐ FAIL |
| O4 | Turn the switch on. | **Before** any Android settings page opens, Companion shows its own short explanation: she walks along the bottom, you tap her to chat, Android calls this "Display over other apps", and you can hide or stop her from her notification or by long-pressing her. It also says you'll need to find Companion in a list. There are **Turn on** and **Not now** buttons. | ☐ PASS ☐ FAIL |
| O5 | Tap **Not now**. | The explanation closes. The switch is back **off**. No Android settings page opened, and no Maya. | ☐ PASS ☐ FAIL |
| O6 | If notifications are off for Companion (see TEST_APK step 39), turn the switch on again. | She asks for notifications first (so her Hide/Stop notification can show), then shows the explanation. | ☐ PASS ☐ FAIL |
| O7 | Turn the switch on again and tap **Turn on**. | Android's **Display over other apps** page opens (on newer phones it's a list; find **Companion**). | ☐ PASS ☐ FAIL |
| O8 | Switch **Companion** on there, then press Back until you're in Companion. | Maya appears in a small bubble near the bottom of the screen. A **"Maya is on your screen"** notification appears. The switch in Settings is **on**. | ☐ PASS ☐ FAIL |
| O9 | Look at Maya while the Companion chat is open in front. | There's only **one** Maya: the overlay hides while the chat is open. Press Home: the overlay Maya appears. | ☐ PASS ☐ FAIL |

## Part 2. Permission denied, or taken away later

| # | What to do | What you should see | Result |
|---|---|---|---|
| O10 | Turn the switch off (she disappears). Turn it on, tap **Turn on**, but **leave Companion off** on the Android page. Press Back. | Companion says something like "No problem, you can turn it on later". The switch stays **off**. No Maya, no notification. No crash, and she doesn't send you back to the settings page again by herself. | ☐ PASS ☐ FAIL |
| O11 | Turn her on properly again (O7–O8). Press Home so she's walking. Now open Android **Settings › Apps › Special app access › Display over other apps › Companion** and switch it **off**. | Maya disappears within a few seconds. Her notification goes away. No "Companion keeps stopping" message. | ☐ PASS ☐ FAIL |
| O12 | Open Companion. | She tells you she can't show on your screen anymore (something like "I can't show on your screen anymore"). **Settings › Show Maya over other apps** is **off**. | ☐ PASS ☐ FAIL |
| O13 | Turn the Android permission back **on** from Android Settings, but **don't** touch the Companion switch. Press Home. | Maya does **not** come back by herself. Turning the Companion switch on brings her back. | ☐ PASS ☐ FAIL |

## Part 3. Dragging, edges and screen bounds

| # | What to do | What you should see | Result |
|---|---|---|---|
| O14 | On the home screen, watch her for 1 minute without touching. | She walks, stops, stands and sits along the **bottom** of the screen, **above** the gesture bar or Back/Home buttons. She turns around at the left and right edges and never walks off screen. | ☐ PASS ☐ FAIL |
| O15 | Press and drag her slowly around the screen. | She follows your finger smoothly. While you drag, a **✕** target appears at the bottom centre. | ☐ PASS ☐ FAIL |
| O16 | Drag her to the middle of the screen and let go. | She **snaps to the nearest edge** (the bottom by default) and carries on walking along it. | ☐ PASS ☐ FAIL |
| O17 | Drag her hard into each corner, and try to fling her off the top, left and right. | She always stays **fully on screen**. She's never half hidden, never under the status bar, and never under the gesture bar. | ☐ PASS ☐ FAIL |
| O18 | Open any app with a text box (for example Messages) and bring up the keyboard. | Maya sits **above** the keyboard, or hides. She never covers the keys. | ☐ PASS ☐ FAIL |
| O19 | With her visible, tap things in the app underneath, right next to her (not on her). | Those taps work normally. Only Maya's own small area is "hers". | ☐ PASS ☐ FAIL |
| O20 | Drag her onto the **✕** and let go. | She disappears **and** her notification goes away (she's stopped, not just hidden). The Companion switch is now **off**. | ☐ PASS ☐ FAIL |

## Part 4. Tap to chat, long-press menu and notification

| # | What to do | What you should see | Result |
|---|---|---|---|
| O21 | Turn her on again. Open some other app (for example Clock). **Tap** Maya once. | Companion's chat opens. The overlay Maya hides while the chat is in front. | ☐ PASS ☐ FAIL |
| O22 | Press Home. | Overlay Maya is back. | ☐ PASS ☐ FAIL |
| O23 | **Long-press** Maya. | A small menu in the app's own colours with **Hide**, **Stop Maya** and **Open chat**. It doesn't look like an Android system dialog. | ☐ PASS ☐ FAIL |
| O24 | Tap **Hide**. | She disappears. The notification is still there but now offers **Show** and **Stop**. | ☐ PASS ☐ FAIL |
| O25 | In the notification, tap **Show**. | She's back. | ☐ PASS ☐ FAIL |
| O26 | Pull down the notification shade and look at her notification. | **"Maya is on your screen"**. It's quiet: no sound and no vibration when it first appeared. It has **Hide** and **Stop**. Tapping the body of the notification opens the chat. | ☐ PASS ☐ FAIL |
| O27 | In the notification, tap **Stop**. | She disappears, the notification goes away and the Companion switch is **off**. | ☐ PASS ☐ FAIL |
| O28 | Turn her on. Long-press her, then **Stop Maya**. | Same as O27. | ☐ PASS ☐ FAIL |
| O29 | Turn her on. In Companion, turn **Show Maya over other apps** **off**. Press Home. | She's gone and so is the notification. | ☐ PASS ☐ FAIL |
| O30 | *(Android 14+)* Turn her on, then **swipe her notification away**. | The notification may go away. Maya **stays** on screen and the long-press menu still offers **Stop**. | ☐ PASS ☐ FAIL |
| O31 | *(Android 13+)* Pull down Quick Settings fully and look for the **"active apps"** button at the bottom (it shows a number). Tap it, then **Stop** next to Companion. | Maya disappears and the Companion switch is off next time you open the app. No crash message. | ☐ PASS ☐ FAIL |
| O32 | *(Optional, TalkBack users)* Turn on TalkBack and swipe to Maya. | It reads something like "Maya. Tap to chat, long-press for options", and offers Hide and Stop as actions. | ☐ PASS ☐ FAIL |

## Part 5. Rotation, restarts and reboot

| # | What to do | What you should see | Result |
|---|---|---|---|
| O33 | With her walking on the home screen, open an app that can turn sideways (for example YouTube or Photos) and rotate the phone. Then rotate back. | She moves to the new bottom edge and stays fully on screen in both directions. No crash, and no second Maya. | ☐ PASS ☐ FAIL |
| O34 | *(Foldable or tablet only)* Fold or unfold, or use split screen. | She stays on screen and on the bottom edge. | ☐ PASS ☐ FAIL |
| O35 | Open Companion's App info (**Settings › Apps › Companion**) and tap **Force stop**. | Maya disappears and her notification goes away. She does **not** pop back by herself. | ☐ PASS ☐ FAIL |
| O36 | **Restart the phone** with her turned on. Unlock and wait 2 minutes **without** opening Companion. | She does **not** appear by herself after a restart. That's by design: she only starts from a tap in the app (Lead decision 4, and Android limits starting this kind of service at boot). | ☐ PASS ☐ FAIL |
| O37 | Now open Companion, then press Home. | Write down what happens: does she come back on her own because the switch was on, or is the switch now off, or does Companion offer to bring her back? Any of these is fine for v1. **FAIL** only if she started before you opened the app (O36) or the app crashed. Note: ________ | ☐ PASS ☐ FAIL |

## Part 6. Battery, screen off and Doze

| # | What to do | What you should see | Result |
|---|---|---|---|
| O38 | Turn her on and unplug the phone. Note the battery %. Leave it on the home screen with the screen **on** and Maya walking for **15 minutes** (set Screen timeout to 30 minutes for this, and put it back afterwards). | Battery drops by **no more than about 1 %** more than it normally would in 15 minutes. The phone isn't warm. Write the start and end %. | ☐ PASS ☐ FAIL |
| O39 | Note the battery %, lock the phone (screen **off**) and leave it unplugged and still, for **1 hour**. | After the hour, the battery dropped about the same as it does overnight with Maya off (normally 0–2 %). Write the start and end %. | ☐ PASS ☐ FAIL |
| O40 | After the hour, open **Settings › Battery › Battery usage** (on Samsung: **Battery › View details**). Find Companion. | Companion is near the bottom of the list, with almost no **background** use. Take a screenshot either way. | ☐ PASS ☐ FAIL |
| O41 | Lock the phone, wait 10 seconds, wake the screen but **don't unlock**. | Maya is **not** on the lock screen. | ☐ PASS ☐ FAIL |
| O42 | Unlock. | Maya is back and moving again within a second or two. She doesn't "jump" from far away (she was paused, not walking in the dark). | ☐ PASS ☐ FAIL |
| O43 | Turn **Battery saver** on (Quick Settings). Watch her for 30 seconds. Then turn it off. | With Battery saver on, she **stops walking** and only stands or sits. She may look a little less smooth. With it off, she walks again. | ☐ PASS ☐ FAIL |
| O44 | Leave her on overnight (phone unplugged or plugged, your choice). In the morning, unlock. | She's still there, or she's gone with no error message. No "Companion keeps stopping". Note which, and the overnight battery drop. Note: ________ | ☐ PASS ☐ FAIL |

Deep Doze and app-standby tests need a computer; see the **Advanced** section at the end.

## Part 7. Never over the lock screen or protected screens

| # | What to do | What you should see | Result |
|---|---|---|---|
| O45 | Same as O41, but also swipe the lock screen to the camera and to notifications. | Maya never appears anywhere on the lock screen. | ☐ PASS ☐ FAIL |
| O46 | With her on, open **Settings › Apps › Companion › Permissions** and tap something that shows an Android **Allow / Don't allow** box (for example Microphone). | While Android's permission box is showing, Maya is **hidden** or sits **under** it. She never covers its buttons. | ☐ PASS ☐ FAIL |
| O47 | Download and open any APK file (or open Play Store and start installing a small app). | Android's install screen hides other apps' overlays. Maya is not over the **Install** button. | ☐ PASS ☐ FAIL |
| O48 | Open your **banking app** or a password manager, if you have one. | Write what you see: Maya hidden, or Maya visible. Many banking apps hide overlays on purpose. Either is OK for now; **FAIL** only if the banking app refuses to work or shows a "screen overlay detected" error. Note: ________ | ☐ PASS ☐ FAIL |
| O49 | Pull down the notification shade and Quick Settings. | Android's shade draws **over** Maya, never under her. | ☐ PASS ☐ FAIL |
| O50 | With Maya on, open the Companion chat and use an **Allow** card (for example "remind me in 2 minutes to stretch"). | The card works normally, and overlay Maya is hidden while the chat is open, so she can't sit on the **Allow** button. | ☐ PASS ☐ FAIL |

## Part 8. Everyday use

| # | What to do | What you should see | Result |
|---|---|---|---|
| O51 | Use the phone normally for 15 minutes with her on: open apps, scroll, type, watch a video full screen. | Nothing gets in your way more than a small bubble would. Full-screen video still plays. No crashes and no "isn't responding". | ☐ PASS ☐ FAIL |
| O52 | In Companion, set a reminder and tap **Allow**, then press Home. | *(If the design's "celebrate" link is built)* she does a short happy animation. Otherwise skip. | ☐ PASS ☐ FAIL |
| O53 | Change **Settings › Display › Display size** or **Font size** to the largest, then back. | She stays fully on screen and keeps working. | ☐ PASS ☐ FAIL |

## Part 9. Android 16 (targetSdk 36) only

| # | What to do | What you should see | Result |
|---|---|---|---|
| O54 | Check **Settings › About phone › Android version** is **16**. Otherwise skip O55–O58. | Android 16. | ☐ PASS ☐ FAIL |
| O55 | Repeat O14 and O17 with **gesture navigation**, then again with **3-button navigation** (Settings › System › Navigation mode). | In both, she sits **above** the gesture line or buttons, never on top of them. | ☐ PASS ☐ FAIL |
| O56 | With the chat open (overlay hidden), slowly swipe **Back** and let go. | The predictive-back preview shows the home screen. When you land there, overlay Maya appears. There's no flash of two Mayas. | ☐ PASS ☐ FAIL |
| O57 | Repeat O11–O12 (take the permission away while she's on). | Same result as before: she stops cleanly and tells you next time. | ☐ PASS ☐ FAIL |
| O58 | Repeat O27, O31 and O36 (stopping and restart). | Same results as before. | ☐ PASS ☐ FAIL |

## Part 10. Push-to-talk from the overlay (Android 14 **and** Android 15)

Run this part **twice**: once on an **Android 14** phone and once on an **Android 15** phone. Write the version next
to each result, for example "O60 A14 PASS, A15 PASS". Android 14 and later may refuse to turn on the microphone for an
app that isn't open in front (the "while-in-use" rule). So there are two good outcomes: **either** talking works,
**or** Maya clearly tells you to open the app. A crash, nothing happening, or the mic icon never turning on with no
message are all **FAIL**.

Push-to-talk from the overlay is **in scope** (Lead decision on #54). Voice provides it through Actions'
`OverlayVoiceHook`, and the fallback is **"open the app"**. So every build with the overlay should have a talk
option in Maya's long-press menu. If it's missing, write **FAIL – no talk option** for O60 and still run O59 and
O61–O66 where you can.

| # | What to do | What you should see | Result (A14) | Result (A15) |
|---|---|---|---|---|
| O59 | In Companion, make sure the microphone is allowed: talk to her once with the in-app mic button and tap **Allow** if Android asks. Then turn the overlay on and press Home. | The in-app mic works. Maya is walking on the home screen. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O60 | Long-press Maya and choose the talk option (for example **Talk** or **Hold to talk**). Say "remind me in 5 minutes to stretch". | **Either** the green mic dot appears in the top corner, she listens and replies, and an **Allow** card appears in the chat. **Or** she shows a clear message like "Open the app to talk to me", with a way to open it, and the mic doesn't turn on. Write which one: ________ | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O61 | If O60 showed the "open the app" message, tap it. | Companion's chat opens, and the in-app mic works straight away. You don't have to start over from the home screen. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O62 | If O60 worked (she listened), let go or stop talking, then pull down the shade. | The mic dot goes away within a few seconds. Her overlay notification doesn't say she's still listening. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O63 | Open another app (for example Clock) and repeat O60 there. | Same result as O60 (works, or the clean "open the app" message). No crash. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O64 | In Android **Settings › Apps › Companion › Permissions › Microphone**, choose **Don't allow**. Repeat O60. | She says she can't use the microphone and how to allow it. No crash, and nothing happens silently. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O65 | Set Microphone back to **Allow only while using the app**. Lock the phone, unlock it, and repeat O60 straight away. | Same as O60. No crash. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O66 | Repeat O60 five times in a row, quickly. | Every time is the same as O60: no "Companion keeps stopping", no stuck mic dot, and no second Maya. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |

**Advanced (adb):** during O60–O66, run `adb logcat -s ActivityManager AndroidRuntime AudioRecord`. A
`ForegroundServiceStartNotAllowedException` or a `SecurityException` that mentions `microphone` must be caught
(the app shows the fallback message), never a `FATAL EXCEPTION`. If talking from the overlay ships, the manifest also
needs a `microphone` FGS type and its own Play declaration (PLAY_SUBMISSION §1.2 "DECISION, later").

---

## Play `specialUse` evidence (for the Store team and the Lead)

Play reviews the `specialUse` foreground service. Use this part when recording the declaration video and filling in
**App content › Foreground services**. Steps O1–O58 above double as the rehearsal. Full shot list and the draft
declaration text are in `docs/PLAY_SUBMISSION.md` §1.3 and §1.6.

### What the video must show, in order (about 30–40 s, real phone, Do Not Disturb on, no personal data)

1. **It's off by default.** Companion's chat, then **Settings**, with **Show Maya over other apps** visibly **off**
   (O3).
2. **The user opts in.** Tap the switch; Companion's own explanation appears **before** anything from Android (O4).
   Hold it on screen long enough to read. Tap **Turn on**.
3. **The permission prompt.** Android's **Display over other apps** page. Find **Companion**, switch it on, press
   Back (O7–O8).
4. **The service starts only now**, from that tap. Maya appears, and the status bar shows her notification icon (O8).
5. **The overlay is visibly in use.** Press Home, open another app (for example Clock). Maya walks along the bottom
   over it. Drag her to a new spot and she snaps to the edge (O14–O16). Tap her and the chat opens (O21).
6. **It's user-perceptible.** Pull down the shade: **"Maya is on your screen"** with **Hide** and **Stop** (O26).
7. **How to stop it.** Tap **Stop** in the notification. Maya and the notification are gone (O27). Then show at least
   one other way: long-press › **Stop Maya** (O28) or drag to **✕** (O20). Optionally, the in-app switch off (O29).
8. *(Optional caption.)* "She doesn't start after a restart, and pauses while the screen is off."

### Justification points (for the declaration form)

- **What it is:** an opt-in, on-screen companion character the user turns on in the app. It's a small, draggable
  window over other apps. Tapping it opens the app's chat.
- **Why a foreground service:** the window has to stay attached while the app's own screen isn't in front. That **is**
  the feature.
- **Why `specialUse`:** no other FGS type (`dataSync`, `mediaPlayback`, `location`, `shortService`, …) describes a
  visible overlay character. The manifest subtype is `floating_companion_overlay` (OVERLAY-ACTIONS §1.3).
- **User-initiated:** it starts only from a tap in the app, while the app is in front. There's no start at install,
  onboarding, boot or from background events, and no auto-restart after the process is killed (`START_NOT_STICKY`).
- **User-perceptible:** the character itself is visible the whole time, plus an ongoing low-importance notification.
- **User-stoppable, many ways:** the notification's **Stop**, long-press › **Stop Maya**, drag to **✕**, the in-app
  switch, revoking **Display over other apps**, and Android's active-apps **Stop** (Android 13+).
- **Light on resources:** drawing pauses while the screen is off or locked. There's no wakelock, no network and no
  alarms. Battery saver stops the walking. O38–O40 give the measured numbers to quote.
- **Doesn't interfere:** it's never on the lock screen, it sits under system dialogs and the keyboard, and it's hidden
  while the app's chat (and its Allow cards) is open. It doesn't read the screen or act in other apps.
- **Impact if deferred:** Maya doesn't appear until the service starts. Nothing is lost.
- **Impact if interrupted:** Maya disappears until the user turns her back on. No data is lost.
- **Fallback:** if Play rejects `specialUse`, the overlay is compiled out of the `play` flavor (Lead decision 9).

---

## Advanced (optional, needs a computer with adb)

Replace `PKG` with the app id (today `com.kokannadian.companion`).

| # | Command(s) | Expected | Result |
|---|---|---|---|
| OA1 | `adb shell dumpsys activity services PKG` while she's on | One `OverlayService`, `isForeground=true`, `foregroundServiceType=0x40000000` (specialUse). | ☐ PASS ☐ FAIL |
| OA2 | Screen off 1 minute, then `adb shell top -b -n 3 \| grep PKG` | ~0 % CPU. | ☐ PASS ☐ FAIL |
| OA3 | `adb shell dumpsys deviceidle force-idle`, wait 2 min, then `adb shell dumpsys deviceidle unforce` and unlock | No crash. After unlock she resumes. No wakelocks for PKG in `adb shell dumpsys power \| grep -i wake`. | ☐ PASS ☐ FAIL |
| OA4 | For each bucket `active`, `working_set`, `frequent`, `rare`, `restricted`: `adb shell am set-standby-bucket PKG <bucket>`, then press Home | She keeps working while on (a foreground service isn't limited by buckets). With `restricted`, write what happens. Reset with `adb shell am set-standby-bucket PKG active`. | ☐ PASS ☐ FAIL |
| OA5 | `adb shell dumpsys batterystats --reset`, use for 30 min, then `adb shell dumpsys batterystats PKG` | No `Wake lock` entries. CPU time is small. Keep the output for the Play evidence. | ☐ PASS ☐ FAIL |
| OA6 | `adb shell appops set PKG SYSTEM_ALERT_WINDOW deny` while she's on | Same as O11: she stops cleanly. Reset with `allow`. | ☐ PASS ☐ FAIL |
| OA7 | `adb logcat -s ActivityManager WindowManager AndroidRuntime` during O1–O36 | No `ForegroundServiceStartNotAllowedException`, `BadTokenException` or `FATAL EXCEPTION`. | ☐ PASS ☐ FAIL |

---

## Open questions for Actions, to settle when the PR lands

1. **The names differ between docs.** `PLAY_SUBMISSION.md` §1 says "Show Maya on screen" with **Open / Hide**
   notification actions. `OVERLAY-ACTIONS.md` §1.1–1.3 says "Show Maya over other apps" with **Hide/Show** and **Stop**.
   This plan uses the OVERLAY-ACTIONS names. The video and the declaration should use whatever ships.
2. **After a restart, what happens when the app is reopened (O37)?** Lead decision 4 says she stays off until the
   app is opened again, but not whether opening the app restarts her automatically or the switch resets. Expected
   behaviour needs pinning down so O37 can be a strict PASS/FAIL.
3. **Banking and other secure screens (O48).** Android only hides overlays on its own sensitive screens and in apps
   that ask for it. Should Maya also hide in other cases? This is currently an observation, not a requirement.
4. **Push-to-talk from the overlay (Part 10). Resolved:** in scope. Voice provides it through Actions'
   `OverlayVoiceHook`. When Android refuses the microphone in the background, the fallback is **"open the app"**, and
   Part 10 accepts either outcome on Android 14 and Android 15. Still to confirm when the PR lands: the exact fallback
   text, and whether it needs a `microphone` FGS type and a second Play declaration.
5. **Notifications refused (O6).** If the user refuses notifications, she can still run with no notification (the
   design keeps long-press and the switch as stop paths). Please confirm the Play reviewer is OK with that, or block
   the overlay until notifications are on.
