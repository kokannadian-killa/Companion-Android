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

## Permissions

### Which permissions does the app ask for, and why?

| Permission | Why the app needs it | When you're asked |
|---|---|---|
| Notifications | To show the reminders and timers you asked for. | On Android 13 and newer: during setup (you can skip it) or when you first set a reminder. |
| Alarms & reminders | So reminders go off on time. | During setup (you can skip it), and once more the first time you set a reminder without it. Android opens its **Alarms & reminders** page, where you decide. |
| Display over other apps | Only to show your companion on your home screen, if you turn that on. | When you turn on **Show … on your home screen**. Android's settings page asks you. |
| Run in the foreground (special use) | Keeps your companion on your home screen while you use other apps, always with a notification so you know. | Nothing to approve: it's only used while the home-screen companion is on. |
| Microphone | Only to hear you when you talk instead of typing. | The first time you tap **Mic** in the chat (or press the talk button after long-pressing your companion on the home screen), or tap **Allow microphone** in **Settings › Voice**. |
| Run at startup | After your phone restarts, the app re-sets the reminders saved on your phone, because Android clears them on restart. | Nothing to approve. |
| Set alarms | Lets the app ask your clock app to set an alarm or timer for you. | Nothing to approve; you still approve each alarm or timer in the app. |
| Internet | Only to download the chat model and optional voices when you ask. The app never sends your chats over the internet. Buying the full version goes through Google Play, and links you tap open in the Play Store or your browser. If you turn on online speech recognition (off by default), your phone's speech service may send what you say to its provider. | Nothing to approve. |

You can change any of these later in Android **Settings › Apps › {{app_name}}**, or in the app under **Settings › Permissions**. If you say no, typing and chatting still work.

<!-- Sources (merged manifests): app/src/main/AndroidManifest.xml (SYSTEM_ALERT_WINDOW, FOREGROUND_SERVICE,
     FOREGROUND_SERVICE_SPECIAL_USE; OverlayService foregroundServiceType="specialUse", subtype
     floating_companion_overlay); actions/src/main/AndroidManifest.xml (POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM,
     RECEIVE_BOOT_COMPLETED, com.android.alarm.permission.SET_ALARM; USE_EXACT_ALARM deliberately not declared);
     voice/src/main/AndroidManifest.xml (RECORD_AUDIO); chat/src/main/AndroidManifest.xml (INTERNET, "needed ONLY by
     ModelDownloader"; the Piper voice downloads also use it, docs/PRIVACY.md Part B §2 and §5).
     Internet: the chat model download (release builds, only after the user taps Download; docs/DATA_SAFETY.md §5,
     re-checked at a760f76) and voices. The INTERNET comment was updated at bca7e89 to say so. Billing, links and online recognition aren't the app's own connections: docs/LISTING.md §2 "Every network use".
     Notification/exact-alarm copy: app/.../permissions/PermissionCopy.kt; ask-once on first reminder:
     actions/.../tools/SetReminderTool.kt:182. Mic: ChatScreen.kt MicButton (NEEDS_PERMISSION -> permission request,
     granting starts listening), VoiceController.kt:186-197, PushToTalkSession/PushToTalkActivity,
     voice/.../settings/VoiceSettingsSection.kt "Allow microphone". Permissions screen: PermissionsActivity
     (also opened from App info's settings gear) with OverlayToggleCard (PermissionUi.kt:157). -->

## Your companion on the home screen

### What is the home-screen companion?

If you turn it on, your companion walks along the bottom of your screen while you use your phone. Tap your companion to chat, double-tap for options, or drag it anywhere. It's off unless you turn it on (**Settings › Permissions** or during setup). Your companion never listens from the home screen: long-press it to open voice chat in the app.

### Why is there a notification while my companion is on the home screen?

Android requires a visible notification while an app keeps something on screen over other apps. It reads "… is on your home screen" with **Hide** and **Stop** buttons. It's a quiet, low-priority notification.

### How do I hide or stop the home-screen companion?

- **Hide for now:** tap **Hide** in the notification, or double-tap your companion and choose **Hide**. Tap **Show** in the notification to bring your companion back.
- **Stop:** tap **Stop** in the notification, double-tap your companion and choose **Stop**, or drag it onto the **×** that appears at the bottom of the screen. It stays off until you turn it back on.
- **Turn it off for good:** switch off **Show … on your home screen** in **Settings › Permissions**, or turn off **Display over other apps** for {{app_name}} in Android settings.

Your companion pauses while the app itself is open. After your phone restarts it stays off the home screen until you open {{app_name}} again.

<!-- Sources: app/.../overlay/OverlayCopy.kt (PAGE_BODY, EXPLAIN_LISTENING, STATE_ON "pauses while this app is open",
     NOTE_REBOOT, TOGGLE_LABEL); app/src/main/res/values/strings_overlay.xml (overlay_notification_title,
     overlay_action_hide/show/stop, overlay_menu_hide, overlay_menu_stop, overlay_dismiss_description "Drop here to
     stop"); OverlayService.kt:294 stopMaya() "the switch goes off and stays off", :873-940 IMPORTANCE_LOW channel,
     PRIORITY_LOW; manifest: started only from the app, never at boot. -->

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

On Android 12 and newer, an app needs your OK to set alarms that go off at an exact time. On **Android 14 and newer this is off by default** for newly installed apps. Without it, reminders still work but may be up to about an hour late.

### How do I make reminders on time?

- In the app: **Settings › Permissions › Alarms & reminders › Turn on**.
- Or in Android: **Settings › Apps › Special app access › Alarms & reminders**, then turn it on for {{app_name}}.

**Settings › Reminders & Notes** shows each reminder as **Exact** or **Inexact** (may be up to about an hour late). If notifications are off, reminders can't pop up, so turn those on too.

<!-- Sources: actions/.../reminders/AlarmReminderScheduler.kt:19,29-48 (setExactAndAllowWhileIdle when
     canScheduleExactAlarms(), otherwise inexact setAndAllowWhileIdle, "up to about an hour late on Android 12+");
     SetReminderTool.kt:182, :211 (message); PermissionCopy.kt (EXACT_SKIP_NOTE, STATE_EXACT_OFF, ROW_EXACT,
     BUTTON_TURN_ON, STATE_NOTIF_OFF); RemindersNotesScreen.kt:136 badges. Android 14 default-deny for apps targeting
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
     text-to-speech. Nothing to download."; NO_TTS at :186, shown at :126:
     "This phone has no text-to-speech engine, so replies are shown as text only.");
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
  - **Reminders and notes:** **Settings › Reminders & Notes**, then **Cancel** a reminder or **Delete** a note (you confirm each one).
  - **Saved reports:** **Settings › Safety & reports**, then **Delete** or **Delete all reports**. Saved reports are also deleted automatically after 90 days.
  - **Downloaded voices:** **Settings › Voice › Remove**.
  - **The chat model:** there's no separate remove button yet; use **Clear storage** or uninstall (below).
- **Everything at once:** Android **Settings › Apps › {{app_name}} › Storage › Clear storage**. This deletes all the app's data, including settings, reminders, notes, reports, downloaded voices, the chat model and your age answer.
- **Uninstall** the app. Android deletes all of its data. The app is left out of cloud backups and device-to-device transfers, so nothing comes back if you reinstall.

Alarms and timers you set, and calendar events you filled in and saved, live in your clock and calendar apps; delete them there. Reports you emailed to us: write to {{contact_email}} to have them deleted. Your purchase stays with your Google account.

<!-- Sources: docs/PRIVACY.md Part B §1, §3, §6 (published privacy policy); no chat-history store exists on main
     (no persistence class in chat/ or app/; PRIVACY §1 [FUTURE] "chats in memory only"); there is no in-app
     "delete chat history" control yet (PRIVACY §6 [FUTURE]). RemindersNotesScreen.kt:143-165 (Cancel / Delete, each
     through an approval card, RemindersNotesViewModel); strings.xml report_delete_all; 90-day auto-delete and the
     200-report cap: PRIVACY §3; app/src/main/AndroidManifest.xml allowBackup="false", dataExtractionRules. -->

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
