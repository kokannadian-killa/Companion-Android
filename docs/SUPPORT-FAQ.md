# Frequently asked questions

<!-- Maintainer note (not published: the site generator drops HTML comments).
     Published as the second half of the public Support page: scripts/build-site.py appends this file to
     docs/SUPPORT.md (headings moved down one level) to make site/support.html.
     Rules: plain language; every statement must stay true of `main` (checked at f2a3ded, 2026-10-30). Sources are in a
     comment under each section. Anything that waits on Ko is marked [KO DECISION: …] (listed in docs/KO-DECISIONS.md).
     Play Help pages quoted in "Refunds" were read live on 2026-10-30. -->

> Items marked "KO DECISION" wait on Ko's open decisions in [KO-DECISIONS.md](KO-DECISIONS.md) (price C10, trial terms C12, contact email C4, audience C1, app name C2, hosting C7). Resolve them before publishing.

## Installing

### How do I install {{app_name}}?

Install it from Google Play on an Android phone running Android 8.0 or newer. [KO DECISION: app name and Play listing, C2] When you first open it, it asks for your birth year, introduces your companion and walks you through a few optional permissions. You can skip any of them and turn them on later.

### Does it work on every phone?

It needs a 64-bit phone: the app is built for 64-bit phones only.

<!-- Sources: app/build.gradle.kts minSdk = 26 (Android 8.0), targetSdk = 36; app abiFilters default arm64-v8a only and
     chat/build.gradle.kts llama.cpp 64-bit only (docs/BUILD-ABIS.md). Onboarding pages:
     app/.../onboarding/OnboardingContent.kt, OnboardingScreen.kt; age question: docs/SAFETY.md "Age". -->

### Why does my companion need a download before it can chat?

Your companion's replies come from an AI chat model that runs on your device, so your chats aren't sent to a server to get a reply. The model is a one-time download of about 1.1 GB from Hugging Face. It starts only when you tap **Download** on the card in the chat, and Wi-Fi is recommended (on mobile data, the card warns you first). Until it's done, your companion can't reply to messages. If the download stops, it picks up where it left off. After that, chatting works without an internet connection.

If your copy shows a "Test build" notice, it has no AI model: its replies are a placeholder.

<!-- Sources (re-checked at a760f76): release builds always have the on-device model (chat/build.gradle.kts:10-14,
     :30-38). Card: app/.../chat/ModelSetupCard.kt:97-122, app/src/main/res/values/strings_model.xml:7-14 (size,
     "from Hugging Face", Wi-Fi recommended, mobile-data warning); download only from the tap
     (app/.../chat/ChatViewModel.kt:166-168; chat/.../llm/ModelSetup.kt:24, :90-99); size chat/.../llm/ModelCatalog.kt:29;
     resume ModelDownloader.kt:33-43, ModelSetup.kt:76-77, strings_model.xml:18-20; held until loaded
     chat/.../llm/ChatReadiness.kt:21-22, app/.../chat/ChatSubmitPolicy.kt:16-21 (crisis messages still get the crisis card); replies on
     the phone: ChatSession.kt:175-178, chat/src/main/cpp/llama_bridge.cpp:6 (docs/DATA_SAFETY.md §5). "Test build":
     ComplianceCopy.kt:19 PLACEHOLDER_NOTICE (debug builds without the native model, docs/TEST_APK.md). -->

## The chat model

<!-- Maintainer note: lines starting with [FUTURE – PENDING #NNN] describe behaviour from an open PR (the repo's
     [PENDING #37] convention, inside a [FUTURE …] marker so the site shows it as a draft note). Not true of `main` yet:
     when the PR merges, drop the marker, re-check the numbers and replace its head-SHA citations with `main` lines.
     Done 2026-10-30 for #143 (merged as f7933b7: free-space check, RAM guard, load marker) and #139 (merged as c4b829e:
     tools without the model, generation time limits), re-checked at `main` @ 2506457. No pending lines are left here. -->

### How big is the download, and how much space does it need?

The chat model is about 1.1 GB, and it's saved in the app's own storage on your phone, so you need at least that much free space. If your phone runs out of space during the download, the download stops: free up some space, then tap **Try again**.

Before each download try, the app checks for room for what's still left to download plus some headroom (a tenth of your phone's storage, but at least 500 MB and at most 2 GB), and has Android clear other apps' temporary files to make that room, so your phone isn't left nearly full. If there isn't enough, the card says "Free up about … GB to download the chat model." and nothing downloads until you free up space and tap **Try again**.

### Do I need Wi-Fi?

Wi-Fi is recommended, not required. On mobile data the card tells you first: "You're on mobile data. Wi-Fi is recommended: this download uses about 1.1 GB of your data." You can still tap **Download**. Nothing downloads until you tap it, and **Not now** puts it off.

### Will it work on a phone with little memory?

If the chat model can't be loaded on your phone, the card says "The chat model couldn't be loaded on this phone." and offers **Try again**. If the phone can't run the model at all, the card says so. Your companion can't chat until the model is loaded.

The app checks the phone's memory (RAM) first. On phones that Android marks as low-RAM, or that have less than about 3 GB of memory, the model isn't offered: the card says the phone doesn't have enough memory for it. If less than about 1 GB is free at that moment, the card asks you to close a few apps, then try again. If loading the model closes the app twice, the app doesn't load it again until the app is updated.

### Why are replies slow at first?

Each time the app starts, it loads the chat model from your phone's storage into memory. Until that's done, the card shows "Loading the chat model…" and your message waits in the box. The first reply after that takes longer too, because the model first reads your companion's instructions and the conversation so far. Later replies reuse that work, so they usually come faster. Replies are generated on your phone, so a slower phone means slower replies.

If no reply has started after 60 seconds, or a reply is still going 45 seconds after it started, it's stopped. Any complete sentences so far are kept. If nothing usable has come back yet, your companion says it was taking too long and asks you to send the message again.

### What can my companion do while the model is getting ready?

Until the chat model is downloaded and loaded, your companion can't reply to chat messages. Your message stays in the box (it isn't sent and doesn't count toward the trial) until your companion is ready. If you need support right now, **Send** still works for a message about a crisis: you get the crisis card with crisis lines, which doesn't need the model.

Reminders, alarms, timers and notes you type in the chat still work, with the usual approval card.

### How do I remove the chat model?

There's no **Remove** button for the chat model in the app yet. To remove it, use Android **Settings › Apps › {{app_name}} › Storage › Clear storage**.

**Warning:** Clear storage deletes all of the app's data, not just the model. That includes your **reminders and notes**, settings, saved reports, downloaded voices and your age answer. Uninstalling the app also removes the model, along with all of the app's data. To chat again afterwards, you'll need to download the model again.

### What if the download fails?

- **The connection drops:** the app tries again on its own, up to 3 tries in all, and carries on from where it stopped ("Connection dropped, resuming (try 2 of 3)"). If it still can't finish, the card says "The download stopped. Check your connection and try again; what's downloaded so far is kept." Tap **Try again** when your connection is back.
- **The file doesn't match:** the download is checked (SHA-256) before it's used. If it doesn't match, the card says "The downloaded file didn't match the expected checksum, so it was deleted and won't be used." Tap **Try again** to download it again from the start.
- **Not enough space:** free up some space, then tap **Try again**. The app checks the space before every try and after a failure, says how much to free up, and doesn't try again on its own.

<!-- Sources (all `main` @ aa10c61 unless a PR head is named):
     Size: chat/.../llm/ModelCatalog.kt:29 sizeBytes = 1_117_320_736 (shown with Formatter.formatShortFileSize,
     app/.../chat/ModelSetupCard.kt:49, :87); stored in app-private noBackupFilesDir/models (app/.../chat/ChatSession.kt:163,
     :170); the .part is renamed in the same folder (chat/.../llm/ModelDownloader.kt:33, :64). Out of space today: a
     write error is a normal download failure (ModelSetup.kt:135-141) -> FAILED_DOWNLOAD -> Try again
     (GettingReady.kt:26, ModelSetupCard.kt:71-76, :110).
     #143 (merged as f7933b7; lines at `main` @ 2506457): chat/.../llm/DeviceGuards.kt:14 MARGIN_BYTES = 200_000_000,
     :16-19 what's left + margin, :29 "Free up about X GB"; ModelSetup.kt:240-245 checked before every attempt and after
     every failure (never retried on its own), :177 the user taps Download again; strings_model.xml:34
     model_failed_storage; app/.../chat/GettingReady.kt:42 FAILED_STORAGE -> Retry.DOWNLOAD.
     Wi-Fi: strings_model.xml:16 model_prompt_metered (%1$s = the 1.1 GB size), :17 model_prompt_wifi "Wi-Fi recommended.",
     :18-19 Download / Not now; ModelSetupCard.kt:88-96 (metered line), :108-113 (buttons); download only from the tap:
     ChatViewModel.kt:166-168, ModelSetup.kt:92-101 (start never downloads), ChatSession.kt:253.
     Memory today: strings_model.xml:27 model_failed_load, :35 model_ready_unavailable; GettingReady.kt:27 FAILED_LOAD ->
     Retry.LOAD, ModelSetupCard.kt:66-70 (Try again).
     #143 (merged as f7933b7; `main` @ 2506457): DeviceGuards.kt:80-81 MIN_TOTAL_BYTES 3 GiB, MIN_AVAIL_BYTES 1 GiB,
     :97-105 assess (low-RAM device / total / free now); :153 MAX_CRASHES = 2, :110-119 marker (cleared by a finished load,
     Clear storage or an app update); ModelSetup.kt:155-163 cantRun, checked at start (:133), Try again (:148) and before a
     download (:194); strings_model.xml:36 model_cant_run_ram, :38 model_cant_run_memory_now, :40 model_cant_run_crashed;
     GettingReady.kt:69-73.
     Slow at first: ChatSession.kt:253 (model.start() on every app start; ModelSetup.kt:98 loads an installed model),
     strings_model.xml:24 model_loading; weights read from storage (LlmEngine.kt:41 useMmap); prompt prefix reused across
     turns (chat/src/main/cpp/llama_bridge.cpp:3, :155-164); replies on the phone ChatSession.kt:175-178.
     #139 (merged as c4b829e; `main` @ 2506457): chat/.../llm/LocalLlmBackend.kt:18-21, :104 FIRST_TOKEN_TIMEOUT_MS =
     60_000, :107 GENERATION_TIMEOUT_MS = 45_000 (after the first text); :78-84 + :116-121 usable text cut back to the last
     full sentence (at least 12 characters, :113); nothing usable -> chat/.../ChatController.kt:645-647
     GENERATION_TIMEOUT_REPLY (:1092-1093, "that was taking too long … Could you send it again").
     While getting ready: chat/.../llm/ChatReadiness.kt:10-13, :21-22 admits(crisis); app/.../chat/ChatSubmitPolicy.kt:9-14
     (held, not counted, text kept; crisis -> crisis card), :16-21; strings_model.xml:37 model_ready_held.
     #139 (merged as c4b829e; `main` @ 2506457): ChatReadiness.kt:23-30 admits(crisis, toolIntent); strings_model.xml:50
     model_ready_held "Reminders, alarms, timers and notes you type here still work."; ChatSubmitPolicy.kt:11-14, :23-25
     (toolIntent, K19, approval card).
     Remove: no in-app control, ModelSetup.kt:149-155 unload() keeps the file (docs/KO-DECISIONS.md L9 open;
     docs/DATA_SAFETY.md §8); what Clear storage deletes: "How do I delete my data?" below (PRIVACY Part B §6).
     Download failures: ModelSetup.kt:78-79 attempts = 3, backoff 2 s x n²; :114, :124-143 (retry + resume, checksum stops at
     once); GettingReadyCopy.kt:52-56, :66 MAX_ATTEMPTS = 3; strings_model.xml:23 model_retrying, :25 model_failed_download,
     :26 model_failed_checksum; ModelDownloader.kt:13-16, :33-43 (resume from .part with Range), :57-63 (short read keeps
     the .part; wrong size/hash deletes it), :96-97 timeouts; GettingReady.kt:26 FAILED_DOWNLOAD/FAILED_CHECKSUM ->
     Retry.DOWNLOAD. -->

## Permissions

### Which permissions does the app ask for, and why?

| Permission | Why the app needs it | When you're asked |
|---|---|---|
| Notifications | To show the reminders and timers you asked for. | On Android 13 and newer: during setup (you can skip it) or when you first set a reminder. |
| Alarms & reminders | So reminders go off on time. | During setup (you can skip it), and once more the first time you set a reminder without it. Android opens its **Alarms & reminders** page, where you decide. |
| Display over other apps | Only to show your companion on your home screen, if you turn that on. | When you turn on **Show … on your home screen**. Android's settings page asks you. |
| Run in the foreground (special use) | Keeps your companion on your home screen while you use other apps. A notification shows when notifications are on; if they're off, Android shows none (double-tap Hide/Stop or drag onto × still works). | Nothing to approve: it's only used while the home-screen companion is on. |
| Microphone | Only to hear you when you talk instead of typing. | The first time you tap **Mic** in the chat (or press the talk button after long-pressing your companion on the home screen), or tap **Allow microphone** in **Settings › Voice**. |
| Run at startup | After your phone restarts, the app re-sets the reminders saved on your phone, because Android clears them on restart. | Nothing to approve. |
| Set alarms | Lets the app ask your clock app to set an alarm or timer for you. | Nothing to approve; you still approve each alarm or timer in the app. |
| Network status | Only to check whether you're on mobile data, so the app can recommend Wi-Fi before the chat model download. Nothing is sent. | Nothing to approve. |
| Internet | Only to download the chat model and optional voices when you ask. The app never sends your chats over the internet. Buying the full version goes through Google Play, and links you tap open in the Play Store or your browser. If you turn on online speech recognition (off by default), your phone's speech service may send what you say to its provider. | Nothing to approve. |

You can change any of these later in Android **Settings › Apps › {{app_name}}**, or in the app under **Settings › Permissions**. If you say no, typing and chatting still work.

<!-- Sources (merged manifests): app/src/main/AndroidManifest.xml (SYSTEM_ALERT_WINDOW, FOREGROUND_SERVICE,
     FOREGROUND_SERVICE_SPECIAL_USE; ACCESS_NETWORK_STATE at :13, only the metered check in
     app/.../chat/ChatViewModel.kt:196-199, row added at cc5c809; OverlayService foregroundServiceType="specialUse", subtype
     floating_companion_overlay); OverlayService.kt:307 (FGS starts without checking notifications — K11); :808, :833-834 (double-tap Hide/Stop); actions/src/main/AndroidManifest.xml (POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM,
     RECEIVE_BOOT_COMPLETED, com.android.alarm.permission.SET_ALARM; USE_EXACT_ALARM deliberately not declared);
     voice/src/main/AndroidManifest.xml (RECORD_AUDIO); chat/src/main/AndroidManifest.xml (INTERNET, "needed ONLY by
     ModelDownloader"; the Piper voice downloads also use it, docs/PRIVACY.md Part B §2 and §5).
     Internet: the chat model download (release builds, only after the user taps Download; docs/DATA_SAFETY.md §5,
     re-checked at a760f76) and voices. The INTERNET comment was updated at bca7e89 to say so. Billing, links and online recognition aren't the app's own connections: docs/LISTING.md §2 "Every network use".
     Notification/exact-alarm copy: app/.../permissions/PermissionCopy.kt; ask-once on first reminder:
     actions/.../tools/SetReminderTool.kt:212-218 (after the notifications-off checks at :194-211, #150/#164). Mic: ChatScreen.kt MicButton (NEEDS_PERMISSION -> permission request,
     granting starts listening), VoiceController.kt:186-197, PushToTalkSession/PushToTalkActivity,
     voice/.../settings/VoiceSettingsSection.kt "Allow microphone". Permissions screen: PermissionsActivity
     (also opened from App info's settings gear) with OverlayToggleCard (PermissionUi.kt:157). -->

## Your companion on the home screen

### What is the home-screen companion?

If you turn it on, your companion walks along the bottom of your screen while you use your phone. Tap your companion to chat, double-tap for options, or drag it anywhere. It's off unless you turn it on (**Settings › Permissions** or during setup). Your companion never listens from the home screen: long-press it to open voice chat in the app.

### Why is there a notification while my companion is on the home screen?

Android requires a visible notification while an app keeps something on screen over other apps. It reads "… is on your home screen" with **Hide** and **Stop** buttons. It's a quiet, low-priority notification. If notifications are off for {{app_name}}, Android doesn't show it; you can still double-tap your companion to hide or stop it, or drag it onto the **×**.

### How do I hide or stop the home-screen companion?

- **Hide for now:** tap **Hide** in the notification, or double-tap your companion and choose **Hide**. Tap **Show** in the notification to bring your companion back.
- **Stop:** tap **Stop** in the notification, double-tap your companion and choose **Stop**, or drag it onto the **×** that appears at the bottom of the screen. It stays off until you turn it back on.
- **Turn it off for good:** switch off **Show … on your home screen** in **Settings › Permissions**, or turn off **Display over other apps** for {{app_name}} in Android settings.

Your companion pauses while the app itself is open. After your phone restarts it stays off the home screen until you open {{app_name}} again.

<!-- Sources: app/.../overlay/OverlayCopy.kt (PAGE_BODY, EXPLAIN_LISTENING, STATE_ON "pauses while this app is open",
     NOTE_REBOOT, TOGGLE_LABEL); app/src/main/res/values/strings_overlay.xml (overlay_notification_title,
     overlay_action_hide/show/stop, overlay_menu_hide, overlay_menu_stop, overlay_dismiss_description "Drop here to
     stop"); OverlayService.kt:294 stopMaya() "the switch goes off and stays off", :873-940 IMPORTANCE_LOW channel,
     PRIORITY_LOW; manifest: started only from the app, never at boot. Notifications off: OverlayService.kt:307 starts the
     service whatever the notification setting, so Android shows no notification (qa/KNOWN-ISSUES.md K11). -->

## Approving actions

### Will the app change things on my phone without asking?

No. Before it sets a reminder, alarm or timer, opens your calendar with the event filled in, opens or finds an app, or saves, changes, cancels or deletes a reminder or note, it shows a card that says exactly what it will do, with **Allow** and **Not now**. Nothing happens until you tap **Allow**. (The **Snooze 10 min** and **Done** buttons on a reminder notification work straight away: they're your own tap, and only snooze or dismiss that reminder.)

Showing your reminders or notes doesn't change anything, so it doesn't ask.

### What if I don't answer?

The card expires after 2 minutes and nothing changes. Just ask again.

<!-- Sources: core/.../tools/ToolRegistry.kt:16-35 (gated tools never run without an approval; 2-minute window);
     core/.../tools/Approvals.kt:23 TTL_MILLIS = 2 min; CompanionTool.kt:23 requiresConfirmation default true;
     ReminderListTools.kt:37 and ListNotesTool.kt:26 (read-only, no approval); app/src/main/res/values/strings.xml
     approval_allow "Allow", approval_not_now "Not now"; RemindersNotesScreen.kt:109 expiry text. The registry also
     supports "don't ask again", but no screen on main turns it on, so it isn't mentioned. -->

## Reminders

### Why was my reminder late?

On Android 12 and newer, an app needs your OK to set alarms that go off at an exact time. On **Android 14 and newer this is off by default** for newly installed apps. Without it, reminders still work but may be up to about an hour late, or later while the phone is asleep.

### How do I make reminders on time?

- In the app: **Settings › Permissions › Alarms & reminders › Turn on**.
- Or in Android: **Settings › Apps › Special app access › Alarms & reminders**, then turn it on for {{app_name}}.

**Settings › Reminders & Notes** shows each reminder as **Exact** or **Inexact** (may be up to about an hour late, or later while the phone is asleep). If notifications are off, reminders can't pop up, so turn those on too.

<!-- Sources: actions/.../reminders/AlarmReminderScheduler.kt:19,29-48 (setExactAndAllowWhileIdle when
     canScheduleExactAlarms(), otherwise inexact setAndAllowWhileIdle, "up to about an hour late on Android 12+
     (more in Doze)", i.e. later while the phone is asleep); PermissionCopy.kt:46 INEXACT_DELAY ("may be up to about
     an hour late, or later while the phone is asleep", #286), used by EXACT_SKIP_NOTE (:48) and STATE_EXACT_OFF
     (:58); PermissionCopy.kt (ROW_EXACT, BUTTON_TURN_ON, STATE_NOTIF_OFF); RemindersNotesScreen.kt:213 chip
     ("Inexact: ${PermissionCopy.INEXACT_DELAY}"). SetReminderTool.kt:253 and PersonaLines.kt:125 (chat replies) still say only
     "may be up to about an hour late"; the FAQ follows the Settings wording. Android 14 default-deny for apps targeting
     13+ (we target 36): https://developer.android.com/about/versions/14/changes/schedule-exact-alarms (read
     2026-10-30), which also gives the path Settings > Apps > Special app access > Alarms & reminders. -->

## Voice

### How do I talk instead of typing?

In the chat, tap **Mic**, talk, then tap **Done** to send. The first time, Android asks for the microphone. From the home screen, long-press your companion to open the talk screen, then hold the button while you talk. The microphone is only on while you're talking to your companion.

### Can my companion read replies aloud?

Yes. **Speak replies** in **Settings › Voice** is on by default. It uses your phone's own text-to-speech voice, with nothing to download. If your phone has no text-to-speech engine, your companion replies in text only.

### What are the downloadable voices?

In **Settings › Voice** you can download extra, more natural voices (Piper voices; for example "Kristin (US English)", "LJ (US English)" and "Cori (UK English)"). Each is about 64–115 MB, plus a small pronunciation dictionary (about 3.6 MB) the first time. Nothing downloads until you tap **Download** and confirm. Every file is checked before use and deleted if it doesn't match. You can **Remove** a voice at any time.

### My companion says it can't hear me. Why?

Speech is turned into text on your phone. If your phone has no on-device speech recognizer, the app tells you, and typing works just as well. You can choose to turn on **Allow online speech recognition** in **Settings › Voice**. It's off by default, and when it's on, your audio may be sent to your phone's speech provider (for example Google) to turn it into text. If your phone has no speech recognizer at all, voice input isn't available, but typing is.

<!-- Sources: app/.../chat/ChatScreen.kt:293-313 (MicButton "Mic"/"Done", NEEDS_PERMISSION -> request),
     ChatVoiceBridge.kt (transcript sent as a message; replies read with sayReply); overlay: OverlayCopy
     EXPLAIN_LISTENING, PushToTalkActivity ("Hold to talk", "Listening… let go when you're done.");
     voice/.../VoiceSettings.kt:6 speakReplies = true, :17 allowOnlineRecognition = false;
     voice/.../settings/VoiceSettingsSection.kt ("Speak replies", "Allow online speech recognition", disclosure "Audio may
     be sent to your phone's speech provider (e.g. Google) to turn it into text.", "System voice: Your phone's
     text-to-speech. Nothing to download."; NO_TTS = voice/.../SpeechOutput.kt SpeechOutputCopy.MESSAGE, shown with
     "Set up voice" by SpeechUnavailableNotice: "Voice isn't available on this phone yet. Replies will show as text.");
     voice/.../piper/PiperVoiceCatalog.kt:99,121,143 (names), sizes 63_531_507 / 114_199_139 / 114_219_480, dictionary
     3_618_488; SHA-256 check text in the download dialog; voice/.../SpeechInputPolicy.kt:32-37 (ONLINE_RECOGNITION_OFF,
     NO_RECOGNIZER messages). -->

## Unlock, trial and restoring a purchase

### Is there a free trial?

Yes. The trial includes every feature and lasts **3 days or 50 messages, whichever comes first**, counted from when you first open the app. [KO DECISION: trial terms, C12] Messages about a crisis never count against the trial and are never blocked.

### How much is the full version?

It's a one-time purchase through Google Play, not a subscription. Price: {{price}}. [KO DECISION: price, C10] Tap **Settings › Unlock {{app_name}}**, then **Unlock for {{price}}**. If your payment is pending, the app unlocks as soon as the payment completes.

### I bought it before. How do I get it back on a new phone or after reinstalling?

Sign in to Play with the same Google account you bought it with, open **Settings › Unlock {{app_name}}** and tap **Restore purchase**. The app also checks your purchase each time you open it. If it says "No previous purchase was found for this account", check that you're using the same Google account.

<!-- Sources: licensing/.../TrialConfig.kt (TRIAL_DAYS = 3 "counted from first launch", TRIAL_MESSAGES = 50);
     licensing/src/main/res/values/strings.xml (paywall_body, paywall_unlock_button "Unlock for %1$s",
     paywall_restore_button, paywall_purchase_pending, paywall_nothing_to_restore, paywall_price_placeholder {{price}});
     SettingsScreen.kt:66,218-221 (Unlock row); app/.../licensing/Licensing.kt (restore on every resume, ResumeSync);
     docs/SAFETY.md "Response" (crisis messages never blocked or counted). Only builds made with -PplayBilling=true have
     Play billing (docs/PLAY_SUBMISSION.md §6). On the device the price comes from Play; on the site {{price}} is a
     placeholder (build-site.py PLACEHOLDERS) until Ko sets it. -->

## Refunds

### Can I get a refund?

Refunds for Google Play purchases follow Google Play's refund policies:

- **Within 48 hours** of buying, you can request a refund through Google Play: "Within 48 hours: You may be able to get a refund depending on the details of the purchase." ([Google Play Help: refund policies for apps, games and in-app purchases](https://support.google.com/googleplay/answer/15574908?hl=en)) To ask, go to play.google.com, open **Payments & subscriptions › Budget & order history**, choose **Report a problem** next to the order, and say you'd like a refund ([Request a refund on Google Play](https://support.google.com/googleplay/answer/15574897?hl=en)). Google says "You'll usually get a decision within one day but it can take up to four days."
- **After 48 hours**, contact us: "After 48 hours: Contact the developer to troubleshoot and find out if you can get a refund. The developer can help with purchase issues and can process refunds according to their policies and applicable laws." ([refund policies](https://support.google.com/googleplay/answer/15574908?hl=en)) Email {{contact_email}} with your order (transaction) ID, the purchase date, the amount and the reason, as Google suggests ([Contact an Android app's developer](https://support.google.com/googleplay/answer/113418?hl=en)).
- If a refund is issued, the unlock is removed: "If a refund is issued, you'll lose access to the item." ([refund policies](https://support.google.com/googleplay/answer/15574908?hl=en))

Rules may differ where you live (for example in the EEA and UK); see [Google Play's refund policies](https://support.google.com/googleplay/answer/2479637?hl=en). [KO DECISION: our own refund policy after 48 hours, and the contact email, C4]

<!-- Quotes read live 2026-10-30 from support.google.com/googleplay/answer/15574908, /15574897 and /113418 (hl=en).
     "Lose access" matches the code: UnlockCoordinator.restore() sets the app locked when Play no longer returns the
     purchase (NotOwned, "e.g. refunded"). Not legal advice. -->

## Your data and deleting it

### Where are my chats stored?

On your phone only. Your messages aren't sent to us or to any AI server. In this version, chats are kept only while the app is open and are cleared when it closes. There are no accounts, analytics or ads.

### How do I delete my data?

- **Inside the app:**
  - **Reminders and notes:** **Settings › Reminders & Notes**, then **Cancel** a reminder or **Delete** a note (you confirm each one). The list loads notes in pages of 50, up to 2,000; if you have more, it says "Showing the 2,000 most recent notes. N older notes aren't shown." (or "…1 older note isn't shown." when there is only one). To delete a note that isn't on the list (including ones past 2,000), type "delete my note about …" in the chat.
  - **Saved reports:** **Settings › Safety & reports**, then **Delete** or **Delete all reports**. Saved reports are also deleted automatically after 90 days.
  - **Downloaded voices:** **Settings › Voice › Remove**.
  - **The chat model:** there's no separate remove button yet; use **Clear storage** or uninstall (below).
- **Everything at once:** Android **Settings › Apps › {{app_name}} › Storage › Clear storage**. This deletes all the app's data, including settings, reminders, notes, reports, downloaded voices, the chat model and your age answer.
- **Uninstall** the app. Android deletes all of its data. The app is left out of cloud backups and device-to-device transfers, so nothing comes back if you reinstall.

Alarms and timers you set, and calendar events you filled in and saved, live in your clock and calendar apps; delete them there. Reports you emailed to us: write to {{contact_email}} to have them deleted. Your purchase stays with your Google account.

<!-- Sources: docs/PRIVACY.md Part B §1, §3, §6 (published privacy policy); no chat-history store exists on main
     (no persistence class in chat/ or app/; PRIVACY §1 [FUTURE] "chats in memory only"); there is no in-app
     "delete chat history" control yet (PRIVACY §6 [FUTURE]). RemindersNotesScreen.kt:143-160 (Cancel / Delete, each
     through an approval card, RemindersNotesViewModel; moreNotesMessage at :160); strings.xml report_delete_all;
     90-day auto-delete and the 200-report cap: PRIVACY §3; notes paging (#279) + overflow copy (#300):
     RemindersNotesViewModel.kt:481 (NOTES_PAGE = 50), :484 (MAX_NOTE_PAGES = 40 → 2,000), :487 (NOTES_SHOWN_CAP),
     :493-500 (moreNotesMessage: "Showing the 2,000 most recent notes. N older notes aren't shown." /
     "…1 older note isn't shown."); RemindersNotesScreen.kt:160; typed delete of any note: IntentParser.kt:157-160,
     DeleteNoteTool.kt:73-74 (store.all(), searches beyond the paged list); app/src/main/AndroidManifest.xml allowBackup="false", dataExtractionRules. -->

## Crisis lines

{{app_name}} is not a crisis service. If you're in immediate danger, call your local emergency number.

If you write about suicide, self-harm or an eating disorder, the app shows a crisis card with free crisis lines. From the [Safety protocol](SAFETY.md), "Crisis resources":

"The card picks lines for your region and works offline. US: call or text 988, or text HOME to 741741. Canada: call or text 9-8-8. UK and Ireland: Samaritans, 116 123. Elsewhere: findahelpline.com. If you're in immediate danger, call your local emergency number."

<!-- The quote is the "Crisis resources" section of docs/SAFETY.md word for word, which build-site.py and
     StoreComplianceTest R12 keep identical to chat/.../compliance/SafetyProtocol.kt. "If you're in immediate danger,
     call your local emergency number." = CrisisResources.EMERGENCY_NOTE. Kept as a plain paragraph: a "> " block would
     render as a draft note on the site. -->

## Who the app is for

The app currently asks for your birth year before the first chat and is for ages 18 and over. [KO DECISION: audience 13+ or 18+, C1]

<!-- Sources: docs/SAFETY.md "Age" (= SafetyProtocol.kt); chat/.../compliance/AgeGate.kt; ComplianceCopy.UNDER_AGE_TITLE.
     CONFLICT kept open: Ko said 13+ (2026-10-29), the gate locks under-18s (PRIVACY.md §7 CONFLICT note,
     KO-DECISIONS C1). -->

## Reporting a problem

### How do I report a reply or a bug?

- **A reply:** long-press it (or tap ⋮ next to it) and choose **Report this reply**.
- **Anything else:** **Settings › Safety & reports › Report a problem**.

Reports are saved on your phone only. Nothing is sent unless you choose **Send**; then your own email app opens with the report so you can check it first.

You can also email us at {{contact_email}}. [KO DECISION: contact email, C4] The app has no accounts, so please describe the problem, your phone model and the app version (**Settings › About**).

<!-- Sources: app/src/main/res/values/strings.xml (report_menu_report, report_general_title, report_sheet_subtitle);
     SettingsScreen.kt:58 "Safety & reports", :126 About "Version and open-source licences"; docs/REPORTING.md §4–§6;
     report_email is still empty (strings.xml), so the email app opens with no recipient until Ko sets it. -->
