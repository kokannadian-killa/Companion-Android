# K7 phone test: the "is installed" bubble

QA, prep for [K7](KNOWN-ISSUES.md#k7). This is a deeper version of TEST_APK step **90** (overlay plan O81). Add the rows below
to your device checklist. Like step 90, it's **[KNOWN]**: write what you saw and don't FAIL a row unless it says so.
Run it on every phone you have, and at least one Android 14 or 15 phone plus one older phone (see
[DEVICE-MATRIX](DEVICE-MATRIX.md)).

## How it works (from the code, main @ `7eed841`)

- **get_app:** "open Spotify" when Spotify isn't installed gives the card **I need Spotify for that. Open its Play
  Store page? Tap Allow.** Allow opens the Play Store page. The request is saved in the app's private storage, so it
  survives a restart, and it expires **30 minutes** later by the wall clock. Only one request is saved (the newest one
  wins). It can be an open_app, set_alarm, start_timer or add_calendar_event request.
  Code: `GetAppTool.kt`, `PendingResume.kt`.
- **Install detection:** the app re-checks when:
  - a package is added (overlay's `ACTION_PACKAGE_ADDED` receiver, only while Maya is visible)
  - Maya becomes visible again
  - the app comes to the front (ON_START)
  - the chat screen resumes

  Code: `OverlayService.kt`, `ChatSession.offerPendingResume`. An app counts as installed only if it has a launcher
  icon (the app only queries launcher apps; it never uses query-all).
- **Where the offer shows:**
  - **Chat in front:** a new card right away, **Spotify is installed now.** plus the normal open question (O78).
  - **Only Maya showing:** first a bubble, **Spotify is installed. Want me to finish what you asked?**, for **12
    seconds**. Maya is in her asking pose. Tapping the bubble (or Maya) opens the chat with the fresh card. The bubble
    never runs anything. Each request is offered on the bubble once; after that it waits for the chat.
  - **Maya visibility:** Maya is visible whenever the screen is on and unlocked, the chat isn't in front, and she isn't
    hidden. That includes **over the Play Store**, so the bubble can appear there and not only on the home screen.

  Code: `ResumeCoordinator.kt`, `OverlayRunPolicy.kt`.
- **Android 14/15:** opening the chat from Maya may be blocked by background-start rules. Then you get a **Tap to open**
  notification instead, or a **Tap to open** bubble if notifications are off ([K14](KNOWN-ISSUES.md#k14)).
- **Overlay after a kill:** the overlay is `START_NOT_STICKY`. After the process is killed, Maya stays off until
  Companion is opened again.

## What to capture on every row

- **Phone:** maker and model (OEM), Android version and security patch (Settings › About phone), and the Companion
  build (Settings › About).
- **Proof:** a screenshot of the bubble or card. If you can, also make a **screen recording** of the whole row (the
  bubble lasts 12 s).
- **Time:** when the install finished.
- **Logcat (optional, needs adb):** this flow writes no logs of its own, so capture by process plus the system tags:
  ```
  adb logcat -c
  adb logcat -v threadtime ActivityTaskManager:I ActivityManager:I PackageManager:I AndroidRuntime:E *:S > k7-ROW.txt
  ```
  Afterwards, look for lines mentioning **Background activity** (a blocked chat open on Android 14/15),
  `com.spotify.music` (the install) and `FATAL EXCEPTION` (a crash). To check when the app was installed: `adb shell
  dumpsys package com.spotify.music | grep firstInstallTime`.

Any app from Companion's list works in place of Spotify. Discord or Telegram download faster. Start every row with
that app **uninstalled**, Companion's notifications **on** and Maya **on** (Settings › Permissions › **Show Maya on your home screen**), unless the row
says otherwise.

## Steps

| # | Setup | Action | Expected | Capture |
|---|---|---|---|---|
| K7-1 | Spotify **already installed**. | In the chat, type **open Spotify**. | The normal open card (no "I need Spotify", no Play Store). Allow opens Spotify. Then go Home and wait 30 s: **no** "is installed" bubble. **FAIL** if a get_app card or the bubble appears. | Screenshot of the card |
| K7-2 | Spotify not installed. | Type **open Spotify** → **Allow**. In the Play Store tap **Install**, then press **Home** at once. Don't open the chat. Watch Maya for 15 s after the install finishes. | The bubble **Spotify is installed. Want me to finish what you asked?** for about 12 s, with Maya asking. This is step 90's main case. | Screenshot or recording of the bubble, install-finished time, logcat |
| K7-3 | As K7-2, but **stay on the Play Store page** while it installs. | Wait for the install to finish there. | The same bubble may show **over the Play Store**, because Maya is visible there too. Write whether it showed over the Play Store, on Home, or not at all. | Screenshot, where it showed |
| K7-4 | A bubble from K7-2 is showing. | **Tap the bubble** within 12 s. | **Android 13 or older:** the chat opens with the **Spotify is installed now.** card (Allow / Not now). **Android 14/15:** the same, or a **Tap to open** notification (or bubble with notifications off) that opens it ([K14](KNOWN-ISSUES.md#k14)). Spotify opens **only** after Allow. **FAIL** if Spotify opens with no Allow. | Screenshot of the card or the Tap to open; Android version; logcat lines with "Background activity" |
| K7-5 | As K7-2. | **Don't tap** the bubble. Let it time out, wait 1 minute, then open Companion's chat yourself (within 30 min). | The bubble goes after about 12 s and doesn't come back on Home. The chat then shows the **Spotify is installed now.** card. | Screenshot of the card |
| K7-6 | As K7-2. | On the card, tap **Not now**. Go Home, wait 30 s, then open the chat again. | Nothing opens. No bubble and no card come back: Not now cleared the request (O80). | Screenshot after reopening |
| K7-7 | **Overlay off** (Settings › Permissions › Show Maya on your home screen: off). Spotify not installed. | **open Spotify** → **Allow** → install, then press Home. Wait 1 minute and open Companion. | No bubble (Maya isn't running). The chat shows the **Spotify is installed now.** card as soon as it opens (O78). | Screenshot of the card |
| K7-8 | Maya on, but **hidden** (double-tap Maya › **Hide**). | **open Spotify** → **Allow** → install → Home. Wait for the install to finish, then pull down the shade and tap **Show** on the "Maya is hidden" notification. | No bubble while she's hidden. When she comes back, the bubble shows within a few seconds. | Recording, or a screenshot after Show |
| K7-9 | As K7-2. | Install, press Home and **lock the phone** before the install finishes. Unlock 1 minute later. | No bubble on the lock screen. After unlock, Maya shows the bubble (she re-checks when she's visible again). | Screenshot after unlock |
| K7-10 | **Process death during the install.** As K7-2. | Right after tapping **Install** in the Play Store, force stop Companion: Settings › Apps › Companion › **Force stop**, or `adb shell am force-stop com.kokannadian.companion`. Let the install finish, then open Companion from its icon (within 30 min). | Maya is gone after the force stop and stays off until Companion is opened (no bubble). The saved request survives: opening Companion shows the **Spotify is installed now.** card. **FAIL** if Companion crashes on opening. | Screenshot of the card, logcat (`AndroidRuntime`) |
| K7-11 | **Process death by memory** (best on a 3–4 GB phone, DEVICE-MATRIX D2). As K7-2. | After **Install**, open 5–6 heavy apps (camera, maps, a game) while it installs. Then go Home. | Either the bubble, or (if Android killed Companion) no Maya until you open Companion, which then shows the card. Write which one happened. | Was Maya still on screen? Screenshot of the bubble or card |
| K7-12 | Expiry. As K7-2 but **overlay off**. | Install, then wait **more than 30 minutes** (or move the phone's clock forward) before opening Companion. | **No** card and no bubble (O79). | Screenshot of the chat |
| K7-13 | Two requests. Spotify and Discord both not installed. | **open Spotify** → **Allow**, then go back to the chat: **open Discord** → **Allow**. Install **Spotify only** and go Home. | No bubble for Spotify: only the newest request (Discord) is saved. Then install Discord: the bubble names **Discord**. | Screenshots |

**Android 14/15 vs older:** run K7-2, K7-4 and K7-10 on both. On Android 13 or older the tap in K7-4 should open the
chat directly. On Android 8.1/10 phones the bubble and the card should look the same. Write any difference as
"OEM: …".

## Writing it up

Fill in one line per row: `K7-n | BUBBLE / CARD / NOTHING / OTHER | Android version | OEM + model | notes`. Attach the
screenshots and logcat files. QA marks step 90 PASS (and the K7 **[KNOWN]** label can be dropped) only once K7-2 and
K7-4 have shown the bubble and then the card on a real phone.
