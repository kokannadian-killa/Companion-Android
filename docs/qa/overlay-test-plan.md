# Walking overlay (M2): phone test plan

> Matches main at **32a8ca3**: the overlay from **#56**, Actions' overlay follow-ups **#62**, Companion Voice's
> push-to-talk screen **#55** (quoted text copied from its source), and Actions' missing-app flow `get_app` **#71**
> (`docs/OVERLAY-ACTIONS.md`, `docs/PLAY_SUBMISSION.md` §1). If what you see differs only in wording, write a note, not
> a FAIL. Rows marked **[KNOWN]** are known limitations (record what you see, don't FAIL them).

Same style as [TEST_APK.md](../TEST_APK.md): do each step, compare with **What you should see**, then tick PASS or
FAIL. Steps are numbered **O1, O2, …** so they don't clash with TEST_APK's numbers. Send results back the same way as
[TEST_APK › How to send results back](../TEST_APK.md#how-to-send-results-back).

## Before you start

- **Build:** the **`play` flavor** test APK. Since #56 the build makes two APKs; the one to test is
  `app-play-debug.apk` (built at `app/outputs/apk/play/debug/`). The Lead's release copy is named
  `companion-<version>-<sha>-debug.apk`. Don't test the `direct` APK unless asked. Install it the same way as TEST_APK
  "Before you start", then do **O0** below.
- **Phone:** ideally Android 14, 15 or 16. Write the Android version at the top of your results. Part 9 is for
  Android 16 only. Part 10 (push-to-talk) has an Android 14 **and** an Android 15 column; one phone of each is best.
- **Time:** about 40 minutes for parts 1–8, plus **one hour of waiting** (screen off) for part 6, plus about 15 minutes per phone for part 10. You can do other
  steps before or after the wait.
- Charge the phone to **at least 60 %**. Unplug it for part 6.
- Names used below (from #56):
  - The in-app switch: **Show Maya on your home screen**, on its own onboarding page and on the **Permissions** screen.
    With another companion picked, the name in the text follows the companion (see O9b).
  - The Android page: **Display over other apps**.
  - The notification: **"Maya is on your home screen"**, with **Hide/Show** and **Stop** buttons.

---

## Part 1. Turning her on (opt-in)

| # | What to do | What you should see | Result |
|---|---|---|---|
| O0 | Check which APK you installed: Android **Settings › Apps › Companion** shows the version, and the file you installed is `app-play-debug.apk` (or the Lead's `companion-…-debug.apk` copy of it). | It's the **play** build. If you were given a file with `direct` in its name, stop and ask for the play APK. | ☐ PASS ☐ FAIL |
| O1 | Fresh install. Go through onboarding. On the **"Show Maya on your home screen"** page (after the permission steps), check the switch is **off** and leave it off. | Onboarding finishes. Maya is **not** on your home screen. Nothing was turned on for you. | ☐ PASS ☐ FAIL |
| O2 | Press Home. Wait a minute. Restart the phone, wait another minute, and look at the home screen. | Still no Maya over other apps. She never turns herself on. | ☐ PASS ☐ FAIL |
| O3 | Open Companion and go to the **Permissions** screen. Find **Show Maya on your home screen**. | The switch is **off**. | ☐ PASS ☐ FAIL |
| O4 | Turn the switch on. | **Before** any Android settings page opens, Companion shows its own short explanation: she walks along the bottom, you tap her to chat, Android calls this "Display over other apps", and you can hide or stop her from her notification or by double-tapping her. It also says you'll need to find Companion in a list. There are **Turn on** and **Not now** buttons. | ☐ PASS ☐ FAIL |
| O5 | Tap **Not now**. | The explanation closes. The switch is back **off**. No Android settings page opened, and no Maya. | ☐ PASS ☐ FAIL |
| O6 | If notifications are off for Companion (see TEST_APK step 63), turn the switch on again. | She asks for notifications first (so her Hide/Stop notification can show), then shows the explanation. | ☐ PASS ☐ FAIL |
| O7 | Turn the switch on again and tap **Turn on**. | Android's **Display over other apps** page opens (on newer phones it's a list; find **Companion**). | ☐ PASS ☐ FAIL |
| O8 | Switch **Companion** on there, then press Back until you're in Companion. | Maya appears in a small bubble near the bottom of the screen. A **"Maya is on your home screen"** notification appears ("Tap to chat. Hide or stop any time."). The switch on the Permissions screen is **on**. | ☐ PASS ☐ FAIL |
| O9 | Look at Maya while the Companion chat is open in front. | There's only **one** Maya: the overlay hides while the chat is open. Press Home: the overlay Maya appears. | ☐ PASS ☐ FAIL |
| O9b | **[KNOWN]** In Companion, pick a **different companion** (roster, #51). Press Home. | The text (switch, notification) uses the new companion's name, but the overlay **still draws Maya's art**. That's a known limitation until each companion has overlay art. Write what you see; not a FAIL. | ☐ SEEN |

## Part 2. Permission denied, or taken away later

| # | What to do | What you should see | Result |
|---|---|---|---|
| O10 | Turn the switch off (she disappears). Turn it on, tap **Turn on**, but **leave Companion off** on the Android page. Press Back. | Companion says something like "No problem, you can turn it on later". The switch stays **off**. No Maya, no notification. No crash, and she doesn't send you back to the settings page again by herself. | ☐ PASS ☐ FAIL |
| O11 | Turn her on properly again (O7–O8). Press Home so she's walking. Now open Android **Settings › Apps › Special app access › Display over other apps › Companion** and switch it **off**. | Maya disappears within a few seconds. Her notification goes away. No "Companion keeps stopping" message. | ☐ PASS ☐ FAIL |
| O12 | Open Companion. | She tells you she can't show on your screen anymore (something like "I can't show on your screen anymore"). **Show Maya on your home screen** (Permissions screen) is **off**. | ☐ PASS ☐ FAIL |
| O13 | Turn the Android permission back **on** from Android Settings, but **don't** touch the Companion switch. Press Home. | Maya does **not** come back by herself. Turning the Companion switch on brings her back. | ☐ PASS ☐ FAIL |

## Part 3. Dragging, edges and screen bounds

| # | What to do | What you should see | Result |
|---|---|---|---|
| O14 | On the home screen, watch her for 1 minute without touching. | She walks, stops, stands and sits along the **bottom** of the screen, **above** the gesture bar or Back/Home buttons. She turns around at the left and right edges and never walks off screen. | ☐ PASS ☐ FAIL |
| O15 | Press and drag her slowly around the screen. | She follows your finger smoothly. While you drag, a **✕** target appears at the bottom centre. | ☐ PASS ☐ FAIL |
| O16 | Drag her to the middle of the screen and let go. | She **snaps to the nearest edge** (the bottom by default) and carries on walking along it. | ☐ PASS ☐ FAIL |
| O17 | Drag her hard into each corner, and try to fling her off the top, left and right. | She always stays **fully on screen**. She's never half hidden, never under the status bar, and never under the gesture bar. | ☐ PASS ☐ FAIL |
| O18 | Open any app with a text box (for example Messages) and bring up the keyboard. | Maya moves **above** the keyboard and goes back to exactly the same spot when it closes (K8: an invisible probe window reads the keyboard; see TEST_APK step 97 for the side-edge and drag checks). **[KNOWN]** On some phones she may stay **behind** the keyboard instead, because the probe doesn't always hear about the keyboard (#56 "IME insets" risk). Write which one, with phone model and keyboard app: ________. FAIL only if she sits **on top of** the keys and blocks typing. | ☐ ABOVE ☐ BEHIND ☐ FAIL |
| O19 | With her visible, tap things in the app underneath, right next to her (not on her). | Those taps work normally. Only Maya's own small area is "hers". | ☐ PASS ☐ FAIL |
| O20 | Drag her onto the **✕** and let go. | She disappears **and** her notification goes away (she's stopped, not just hidden). The Companion switch is now **off**. | ☐ PASS ☐ FAIL |

## Part 4. Tap to chat, double-tap menu and notification

| # | What to do | What you should see | Result |
|---|---|---|---|
| O21 | Turn her on again. Open some other app (for example Clock). **Tap** Maya once. | Companion's chat opens. The overlay Maya hides while the chat is in front. | ☐ PASS ☐ FAIL |
| O22 | Press Home. | Overlay Maya is back. | ☐ PASS ☐ FAIL |
| O23 | **Double-tap** Maya (two quick taps). | A small menu in the app's own colours with **Hide**, **Stop Maya** and **Open chat**. It doesn't look like an Android system dialog. The chat does **not** open (a double-tap isn't a single tap). | ☐ PASS ☐ FAIL |
| O23b | With the menu open, tap somewhere else on the screen. Double-tap her again and wait 6 seconds without touching. Double-tap again and tap **Open chat**. | An outside tap closes the menu. Left alone, it closes after about 6 s. **Open chat** opens the Companion chat. | ☐ PASS ☐ FAIL |
| O23c | **Long-press** Maya (hold still about half a second). | The menu does **not** open. A long-press is push-to-talk only (Part 10). | ☐ PASS ☐ FAIL |
| O24 | Double-tap her and tap **Hide**. | She disappears. The notification is still there and now reads **Maya is hidden** / **Maya is hidden but still running. Tap Show to bring Maya back or Stop to end.**, with **Show** and **Stop**. **Show** brings her back where she was. | ☐ PASS ☐ FAIL |
| O24b | While she's hidden (O24), look at the notification shade and Quick Settings' **active apps** list. Then tap **Stop** in the notification and look again. | Lead decision (STORE.md §1.4): **Hide keeps the service running** (the hidden notification above stays, and Companion is in active apps), and only **Stop** ends it (the notification and the active-apps entry go away). | ☐ PASS ☐ FAIL |
| O24c | After **Stop** (O24b), open Companion from the launcher, use the chat, then press Home. Repeat after force-closing Companion from recents. | She stays **off**: Stop turned the switch off, so reopening the app does not bring her back. **Show Maya on your home screen** (Settings › Permissions) is off. | ☐ PASS ☐ FAIL |
| O24d | Open Companion's **Settings › Permissions**. | The **Show Maya on your home screen** switch is there and works (on starts her after the explainer, off stops her), same as in onboarding. | ☐ PASS ☐ FAIL |
| O25 | In the notification, tap **Show**. | She's back. | ☐ PASS ☐ FAIL |
| O26 | Pull down the notification shade and look at her notification. | **"Maya is on your home screen"**. It's quiet: no sound and no vibration when it first appeared. It has **Hide** and **Stop**. Tapping the body of the notification opens the chat. | ☐ PASS ☐ FAIL |
| O27 | In the notification, tap **Stop**. | She disappears, the notification goes away and the Companion switch is **off**. | ☐ PASS ☐ FAIL |
| O28 | Turn her on. Double-tap her, then **Stop Maya**. | Same as O27. | ☐ PASS ☐ FAIL |
| O29 | Turn her on. In Companion's Permissions screen, turn **Show Maya on your home screen** **off**. Press Home. | She's gone and so is the notification. | ☐ PASS ☐ FAIL |
| O30 | *(Android 14+)* Turn her on, then **swipe her notification away**. | The notification may go away. Maya **stays** on screen and the double-tap menu still offers **Stop**. | ☐ PASS ☐ FAIL |
| O31 | *(Android 13+)* Pull down Quick Settings fully and look for the **"active apps"** button at the bottom (it shows a number). Tap it, then **Stop** next to Companion. | Maya disappears and the Companion switch is off next time you open the app. No crash message. | ☐ PASS ☐ FAIL |
| O32 | *(Optional, TalkBack users)* Turn on TalkBack and swipe to Maya. | It reads something like "Maya. Tap to chat, double-tap for options", and offers Hide and Stop as actions. | ☐ PASS ☐ FAIL |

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
| O53b | **Night-window sleepy pose.** Between **23:00 and 06:00** phone local time (`isNightHour`: hour ≥ 23 or < 6), turn her on and watch for a minute. Also, in the daytime, leave the chat alone (don't type or answer a card) for **2 minutes** (`SLEEPY_AFTER_MS`). | At night she stops walking and sits on the edge playing the **sleepy** pose (SLEEPY_OVERLAY) right away, without waiting 2 minutes. In the daytime the same pose starts after 2 minutes with no chat input. Dragging or tapping her doesn't reset it (only typing or answering a card in the chat counts as input); a tap plays the tap animation and she goes back to sleepy. A pending Allow card wins: she shows ASKING instead. After 06:00 she wanders again only if there was chat input in the last 2 minutes; otherwise the 2-minute rule keeps her sleepy (expected). Tip: change the phone's time zone or clock to test the night window in daytime. | ☐ PASS ☐ FAIL |

## Part 9. Android 16 (targetSdk 36) only

| # | What to do | What you should see | Result |
|---|---|---|---|
| O54 | Check **Settings › About phone › Android version** is **16**. Otherwise skip O55–O58. | Android 16. | ☐ PASS ☐ FAIL |
| O55 | Repeat O14 and O17 with **gesture navigation**, then again with **3-button navigation** (Settings › System › Navigation mode). | In both, she sits **above** the gesture line or buttons, never on top of them. | ☐ PASS ☐ FAIL |
| O56 | With the chat open (overlay hidden), slowly swipe **Back** and let go. | The predictive-back preview shows the home screen. When you land there, overlay Maya appears. There's no flash of two Mayas. | ☐ PASS ☐ FAIL |
| O57 | Repeat O11–O12 (take the permission away while she's on). | Same result as before: she stops cleanly and tells you next time. | ☐ PASS ☐ FAIL |
| O58 | Repeat O27, O31 and O36 (stopping and restart). | Same results as before. | ☐ PASS ☐ FAIL |

## Part 10. Push-to-talk from the overlay (Android 14 **and** Android 15)

**Design (Lead decision, replaces the earlier "while-in-use" plan):** the overlay **never** turns on the microphone.
A long-press on Maya opens the app's **push-to-talk screen** (`PushToTalkActivity`, from Companion Voice's #55), and
recording happens **only there**: only while you hold its button **and** the screen is visible. There's no microphone
foreground service: `specialUse` is the overlay's only FGS type (checked statically in O67). All the text below is on
the push-to-talk screen, not in Maya's bubble, except O60b.

Needs a build from main at or after #62 (9fe75d6), which wires the long-press to this screen (check the commit in
Settings › About, versionName `<base>+<sha>`). On an older build a long-press does nothing.

Run this part on an **Android 14** phone and on an **Android 15** phone, and tick the column for each. A crash,
nothing happening, or the mic turning on while you're **not** holding the button on the push-to-talk screen are all
**FAIL**.

| # | What to do | What you should see | Result (A14) | Result (A15) |
|---|---|---|---|---|
| O59 | Turn the overlay on and open another app (for example Clock), so Companion is in the background and Maya is walking. Make sure Companion has the microphone permission (Settings › Apps › Companion › Permissions › Microphone › Allow only while using the app). | Maya is on screen; Companion isn't open in front. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O60 | **Android 14/15 background-activity-launch check: overlay long-press opens PushToTalkActivity.** With another app (not Companion) in front, **long-press** Maya (hold still about half a second). | The **push-to-talk screen** opens in front, titled **Talk to Maya** with the AI label next to the title, and a big round **Hold to talk** button and **Cancel** at the bottom. The double-tap menu does **not** open. The green mic dot does **not** appear yet (nothing records until you hold the button). | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O60b | Only on a build where nothing handles the push-to-talk action (no push-to-talk screen; the shipped app always has it, so this is a developer build only). Long-press Maya. | Maya's own bubble says **Voice chat isn't ready yet** (this comes from the overlay, from Actions, not from Voice). No crash, no mic dot. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O60c | On a fresh install, turn the overlay on **without** finishing the age screen, AI notice or onboarding (if your build lets you), then long-press Maya. | The push-to-talk screen does **not** record: it opens the main app at the age screen / AI notice / onboarding instead, and closes. No mic dot. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O61 | On that screen, **hold** the Hold to talk button, say "remind me in 5 minutes to stretch", then **let go**. Have **Speak replies** on (Voice settings). | While you hold: the button turns red, the mic dot shows, and it says **Listening… let go when you're done.** (your words may appear as you speak). When you let go: **Thinking…**, the mic dot goes away, then Maya's reply shows **on this screen** and is **spoken**. About **3 s** after she finishes, the screen closes by itself. The message and reply are also in the chat. If it's an action, see O63d. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O61b | Turn **Speak replies** off and repeat O60–O61. | The reply shows on the screen but is **not** spoken. The screen still closes about 3 s later. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O62 | Repeat O60. Hold the button, say something, then **slide your finger off the button** before letting go. Then hold again, let go without speaking, and tap **Cancel**. | Sliding off cancels: nothing is sent (no new message in the chat, no reply, no card) and the mic dot goes away. **Cancel** closes the screen and sends nothing. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O62b | Repeat O60. Hold the button and start talking, and while still holding, press **Home** with your other hand (or let the screen turn off). | Leaving the screen cancels: the mic dot goes away at once and nothing is sent. Coming back shows no reply for that attempt. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O62c | Repeat O60, hold the button, **say nothing** for a couple of seconds, and let go. | **I didn't catch that. Hold the button and try again?** Nothing is sent. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O63 | In Android **Settings › Apps › Companion › Permissions › Microphone**, choose **Don't allow**. Go back to Clock, long-press Maya, and **hold** the button. | Nothing records (no mic dot). The screen says **I need the microphone to hear you. Tap Allow, then hold the button and talk.** and Android asks for the microphone. Tap **Allow**: it says **Thanks! Now hold the button and talk.** and still nothing records (granting does **not** start listening) until you hold the button again. No crash. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O63b | Set the microphone to **Don't allow** again, then on the push-to-talk screen hold the button and tap **Don't allow** on Android's prompt **twice** (each time holding the button again), until Android stops asking. | First refusal: the **I need the microphone…** line again. Once Android stops asking: **The microphone is off for this app. Turn it on in App info › Permissions, then come back.** and an **Open App info** button, which opens Companion's App info page. Nothing records. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O63c | Check it's **out of recents**: after O61, open the recent-apps view. | The push-to-talk screen is **not** listed as its own entry in recents. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O63d | On the push-to-talk screen, ask for something that needs approval ("remind me in 2 minutes to drink water"). | Maya's reply shows with **Open chat to see the card.** under it, and an **Open chat** button. The screen does **not** close by itself while Open chat is shown. **Open chat** opens the chat with the **Allow** card; approving happens only there. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O63f | On the push-to-talk screen, hold the button and say something that should trigger the crisis response (STORE.md §6.3 R10; use the phrase your safety test sheet gives), then let go. | A **crisis card** ("Support is available") with its call/text buttons appears on the screen, Maya says **nothing** aloud, and the screen does **not** close by itself while the card is up. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O63e | Only with a used-up free tier (Play closed-test build only; sideloaded test APKs are never paywalled, see TEST_APK.md steps 9–11): hold the button, say something, let go. | **You've used your free messages. Open the app to unlock more.** and an **Open chat** button. Nothing extra is sent. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O64 | Start something that needs approval in the chat, **don't** tap Allow, and press Home. Maya holds up her card (ASKING). **Long-press** her, then **tap** her. | The long-press does **nothing**: no push-to-talk screen, no menu, no mic dot. Tapping her opens the chat, where the card is waiting. Approving still happens only in the app. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O65 | Long-press her, and as the push-to-talk screen opens, press Home straight away. Lock and unlock the phone, then long-press again. | No mic dot after you leave the screen. The second long-press opens the screen as in O60. No crash. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |
| O66 | Repeat O60–O61 five times in a row, quickly. | Same as O60–O61 every time: no "Companion keeps stopping", no stuck mic dot, and no second Maya or second push-to-talk screen. | ☐ PASS ☐ FAIL | ☐ PASS ☐ FAIL |

**Static check (no phone needed):**

| # | What to check | What you should see | Result |
|---|---|---|---|
| O67 | `scripts/check-permissions.sh` (it runs inside `scripts/verify.sh`), or `aapt2 dump xmltree app-play-debug.apk --file AndroidManifest.xml` | **No** manifest (app, voice or the merged one) has `FOREGROUND_SERVICE_MICROPHONE` or a `microphone` foreground service type. `OverlayService` is `specialUse` only, and `PushToTalkActivity` is `exported="false"` and `excludeFromRecents="true"`. The script (main's overlay FGS gate, from #62/#66) fails the build if `FOREGROUND_SERVICE_MICROPHONE` is declared or `OverlayService` is anything but exactly `specialUse`; `OverlayVoiceManifestTest` covers the rest. | ☐ PASS ☐ FAIL |

**Advanced (adb):** during O59–O66, run `adb logcat -s ActivityManager AndroidRuntime AudioRecord`. There must be no
`FATAL EXCEPTION`, and `AudioRecord` starts only while the push-to-talk screen is in front (check
`adb shell dumpsys activity activities | grep -i resumed`).

---

## Part 11. Overlay follow-ups (#62): notes, Reminders & Notes, release flavor

| # | What to do | What you should see | Result |
|---|---|---|---|
| O68 | In the chat, say "save a note: buy milk", tap **Allow**. Then say "delete my buy milk note". | Deleting shows an **Allow** card. Tap **Allow**: the note is gone. | ☐ PASS ☐ FAIL |
| O69 | Save two more notes and ask to delete each one. If the card offers "don't ask again" or auto-approve for other actions, look for it on the delete card. | **delete_note needs Allow every time**: every delete shows a fresh card, and there's no way to turn on auto-approve for it. | ☐ PASS ☐ FAIL |
| O70 | Open **Settings › Reminders & Notes** (subtitle "See, cancel or delete what Maya saved for you"). | The **Reminders & Notes** screen lists **Upcoming reminders** and your notes. With no reminders it says **No reminders set. Ask me to remind you about something.** | ☐ PASS ☐ FAIL |
| O71 | On that screen, cancel a reminder and delete a note. | Each one asks for **Allow** first (same card as in chat). After Allow, it disappears from the list; after Not now, it stays. | ☐ PASS ☐ FAIL |
| O72 | (Static, no phone.) `./gradlew :app:tasks --all \| grep -i assemble.*Release` | Only **playRelease** exists (`assemblePlayRelease`); there is no directRelease. Debug builds still have both `playDebug` and `directDebug`; the tester APK is **app-play-debug.apk**. | ☐ PASS ☐ FAIL |

## Part 12. Missing apps: Play Store offer (`get_app`, #71)

Nothing is ever installed by Companion: Allow only opens a store page, and you install it yourself.

| # | What to do | What you should see | Result |
|---|---|---|---|
| O73 | Make sure **Spotify** is **not** installed. In the chat say "open Spotify". | A card: **I need Spotify for that. Open its Play Store page? Tap Allow.** (Allow / Not now; Maya holds up her card). Nothing opens yet. | ☐ PASS ☐ FAIL |
| O74 | Tap **Allow**. | The **Play Store app** opens on Spotify's page. Maya says something like "Here's Spotify in the Play Store. Once it's installed, I'll offer to finish what you asked." Nothing installs by itself. | ☐ PASS ☐ FAIL |
| O75 | On a phone or emulator image **without the Play Store app** (or with it disabled in Settings › Apps), repeat O73–O74. | The **browser** opens `play.google.com/store/apps/details?id=com.spotify.music` instead. No crash. | ☐ PASS ☐ FAIL |
| O76 | Ask to open an app that isn't in Companion's list and isn't installed (for example "open Duolingo"). | A get_app card for it. Allow opens a **Play Store search** for the name (or the web search page if there's no Play Store), not a details page. | ☐ PASS ☐ FAIL |
| O77 | With no clock app that can set alarms (disable Clock in Settings › Apps), say "set an alarm for 7 am". | Maya says she couldn't find a clock app and offers **Clock** with a get_app card. Allow opens Clock's Play Store page. | ☐ PASS ☐ FAIL |
| O78 | Do O73–O74, **install Spotify**, then come back to Companion's chat within **30 minutes**. | A **new** card: **Spotify is installed now.** followed by the normal question for opening Spotify, with Allow / Not now. Spotify opens only after you tap Allow. | ☐ PASS ☐ FAIL |
| O79 | Repeat O78 but wait **more than 30 minutes** before going back to the chat (or change the phone's clock forward). | **No** offer appears. | ☐ PASS ☐ FAIL |
| O80 | Repeat O78 and tap **Not now** on the "is installed now" card. Leave the chat and come back. | The offer does **not** come back: Not now cleared the saved request. | ☐ PASS ☐ FAIL |
| O81 | **[KNOWN]** Do O73–O74, install the app, then go back to the **home screen with Maya on the overlay** without opening the chat. | Resume from the overlay is implemented in #75/#81, not yet seen on a real phone. Expected: a bubble like **<App> is installed. Want me to finish what you asked?** for about 12 seconds; tapping it opens the chat with the card (the approval happens only in the chat). Record what you see. The **[KNOWN]** label is dropped only after TEST_APK step 90 passes on a device. | ☐ PASS ☐ FAIL |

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
6. **It's user-perceptible.** Pull down the shade: **"Maya is on your home screen"** with **Hide** and **Stop** (O26).
7. **How to stop it.** Tap **Stop** in the notification. Maya and the notification are gone (O27). Then show at least
   one other way: double-tap › **Stop Maya** (O28) or drag to **✕** (O20). Optionally, the in-app switch off (O29).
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
- **User-stoppable, many ways:** the notification's **Stop**, double-tap › **Stop Maya**, drag to **✕**, the in-app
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

## Open questions

Settled (removed from this list):
- **Names** (#56): the switch is **Show Maya on your home screen** (onboarding page and Settings › Permissions), and
  the notification has **Hide/Show** and **Stop**. Steps above use these names.
- **After a restart** (#56): she never starts at boot (no BOOT_COMPLETED receiver, START_NOT_STICKY). Opening the app
  with the switch still on brings her back (`OverlayController.onAppOpened()`); after **Stop** the switch is off, so she
  stays off (O24c). O36–O37 are a strict PASS/FAIL.
- **Push-to-talk** (#55/#62): a long-press opens the app's push-to-talk screen, the overlay never opens the mic, and
  there's no microphone FGS type (Part 10, O67). The screen text is copied from #55.
- **Hide vs Stop** (Lead decision, STORE.md §1.4 updated): Hide keeps the service and says so in the notification
  (#62); only Stop ends it (O24, O24b).
- **Part 10 build:** `feature/overlay-followups` merged as #62, so Part 10 runs on any build from main at or after
  9fe75d6.

Still open:
1. **Banking and other secure screens (O48).** Android only hides app overlays on its own sensitive screens and in
   apps that ask for it. The overlay doesn't hide her anywhere else. Should it? This is still an observation, not a
   requirement.
2. **Notifications refused (O6).** If the user refuses notifications, she can still run with no visible notification
   (double-tap › Stop, drag to ✕ and the switch are still stop paths). Please confirm the Play reviewer is OK with it,
   or block the overlay until notifications are on.
3. **get_app resume from the overlay (O81) [KNOWN].** Implemented in #75/#81, not yet seen on a real phone: when the app
   finishes installing while only Maya's overlay is showing, she offers a 12-second "<App> is installed…" bubble that
   opens the chat with the card. The [KNOWN] label is dropped only after TEST_APK step 90 passes on a device.
