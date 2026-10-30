# POSITIONING.md: what we say the app is

**DRAFT for Ko — not approved.** Nothing here is final copy, and nothing has been entered in Play Console or on the site.

Written 2026-10-30 (America/Edmonton) against `main` @ `c85a900`. Every code path below was checked at that commit.

## 0. Rules for this page

- **Listing-accuracy rule** ([LISTING.md §1.0](LISTING.md#10-release-gate-read-first)): public copy (store listing, site, screenshots, ads) may only use claims marked **(a) true today**. A claim marked **(b)** goes public only once it works in the build we upload. Re-check every (a) claim against that build before publishing.
- ~~**Chat isn't AI yet.** `ChatSession.kt:113` wires `backend = EchoLlmBackend()`…~~ **Updated at `bca7e89`:** since #126 (`f599e3f`) every release build has the on-device model (`chat/build.gradle.kts:10-14`, `:30-38`): once it's downloaded and loaded, replies come from `LocalLlmBackend` (`app/…/chat/ChatSession.kt:175-178`). `EchoLlmBackend` is only the fallback in builds without the native bridge (`ChatSession.kt:141-144`). So the AI lines below are true of the release build only ([LISTING.md §1.0](LISTING.md#10-release-gate-read-first)). Neither "AI" nor "talk about anything" appears in any (a) line below; whether to add them is a copy decision, not made here.
- **No competitor names in public text.** That covers the positioning line, value props and taglines. Only §5 names competitors, and §5 is internal.
- **[KO DECISION]** marks anything that also depends on an open item in [KO-DECISIONS.md](KO-DECISIONS.md): app name **C2**, audience **C1**, price **C10**, product ID **C11**, trial **C12**.
- Placeholders: `{{app_name}}` (C2) and `{{price}}`. For `{{price}}`, **US$9.99 is recommended, not decided** ([PRICING.md §2](PRICING.md#2-price-points-for-our-model); C10).

## 1. Positioning statement (one line)

**Public, (a) only:**

> {{app_name}} is a friendly animated companion that sets your reminders, alarms, timers and notes right on your phone, shows you exactly what it will do and waits for you to tap Allow, with no account and no subscription.

[KO DECISION] C2 (name). "No subscription" depends on C10/C11 (a one-time product must exist in Play Console) and C12 (trial terms).

**After chat-native lands, (b), internal until then:**

> {{app_name}} is a private AI companion you can talk to in your own words; it runs on your phone, handles reminders, alarms and notes after you tap Allow, and costs {{price}} once.

## 2. Value props

### 2.1 Real phone actions, with your approval

| Claim | Status | Source |
|---|---|---|
| Sets reminders, alarms and timers, adds calendar events (opens your calendar app prefilled for you to save), keeps notes, and opens your apps by name | **(a)** | `actions/src/main/kotlin/com/kokannadian/companion/actions/tools/`: `SetReminderTool.kt`, `ClockTools.kt` (`SET_ALARM`, `START_TIMER`), `AddCalendarEventTool.kt` (an `ACTION_INSERT` intent, no calendar permission), `CreateNoteTool.kt`, `OpenAppTool.kt` |
| You ask in the chat, e.g. "remind me to call Mom at 6pm" | **(a)**, but only for phrasings the parser knows | `chat/.../chat/ChatController.kt:162` `IntentParser()`; `chat/.../chat/intent/IntentParser.kt:37` |
| Before it changes anything, it shows what it will do and waits for **Allow** (or **Not now**) | **(a)** | `core/.../core/tools/CompanionTool.kt:23` (`requiresConfirmation` defaults to `true`). Only the read-only `list_notes` (`ListNotesTool.kt:26`) and `list_reminders` (`ReminderListTools.kt:37`) opt out. The card is at `app/.../chat/ChatScreen.kt:280-332`, with button labels from `strings.xml:6` (`approval_allow` = "Allow"). An unanswered card expires after 2 minutes (`ChatScreen.kt:82`; `ToolRegistry`) |
| Reminders fire even after a restart | **(a)** | `actions/.../reminders/AlarmReminderScheduler.kt`, `Receivers.kt` (re-armed at boot and on update; [TOOLS.md](TOOLS.md) `set_reminder` row) |
| "Just ask in your own words" (free-form requests) | **(b)** | Needs the model's tool calling. Today only `IntentParser` phrasings work ([LISTING.md §1.4a](LISTING.md#14a-coming-soon-not-in-the-copy)) |

### 2.2 Private and on-device

| Claim | Status | Source |
|---|---|---|
| No account, no sign-in, no ads, no analytics, no tracking | **(a)** | [PRIVACY.md](PRIVACY.md) Part A: no analytics, ads, crash, Firebase or Play Services SDKs in `releaseRuntimeClasspath` |
| Reminders and notes are saved only on your phone | **(a)** | `actions/.../reminders/ReminderStore.kt:19` (`filesDir/companion_reminders.json`); `actions/.../notes/NoteStore.kt:43` ("Notes live only on the device", `filesDir/companion_notes.json`) |
| Speech is recognised on your device where your phone supports it; online recognition is an off-by-default opt-in | **(a)**, with the "where supported" caveat | `voice/.../android/AndroidRecognizerEngine.kt:66-71` (`preferOnDevice`, `isOnDeviceRecognitionAvailable`); `voice/.../VoiceSettingsRepository.kt:79` (`allowOnlineRecognition … ?: false`); `voice/.../android/VoiceFactory.kt:38-44` |
| Works without internet; internet only for ~~optional voice downloads~~ the one-time chat model download (release build) and optional voice downloads | **(a)** | Actions and storage are local (above). ~~`ModelDownloader.kt:17` is defined but never called.~~ **Updated at `bca7e89`:** `ModelDownloader` runs only after the user taps **Download** on the chat card (`app/…/chat/ChatViewModel.kt:178-181` → `ChatSession.kt:204` → `chat/…/llm/ModelSetup.kt:115`; line refs re-checked at `925b3ff`). Optional voices come via `voice/.../piper/VoiceDataDownloader.kt`. The `INTERNET` permission is declared in `chat/src/main/AndroidManifest.xml:9` ([PRIVACY.md](PRIVACY.md) A.2). Buying goes through Google Play, and links and opt-in online speech recognition use other apps or services ([LISTING.md §2](LISTING.md)) |
| Chats stay on your phone and are cleared when you close the app | **(a)**, but there's no AI in them yet | No chat store; the chat lives in memory in `ChatSession` ([LISTING.md §1.4](LISTING.md#14-full-description-limit-4000) claim table) |
| **Private AI chat that runs on your phone** | **(b)** until Lead re-marks it; built in the release build | ~~`ChatSession.kt:113` `EchoLlmBackend()`; `ChatSession` doesn't use `LocalLlmBackend`~~ **Updated at `bca7e89`:** `ChatSession.kt:175-178` uses `LocalLlmBackend` once the model is loaded, in builds with the native bridge (every release build, `chat/build.gradle.kts:10-14`). Debug builds without it still use `EchoLlmBackend` (`ChatSession.kt:144`) |
| Remembers your conversation; delete history any time | **(b)** | No chat persistence ([LISTING.md §1.4a](LISTING.md#14a-coming-soon-not-in-the-copy)) |
| One-time model download (~1.1 GB), then offline AI | **(b)** until Lead re-marks it; built in the release build | ~~`ModelDownloader` has no caller~~ **Updated at `bca7e89`:** called only from the user's **Download** tap (`ChatViewModel.kt:178-181` → `ChatSession.kt:204` → `ModelSetup.kt:115`), release (native) builds only; [LISTING.md §2](LISTING.md) "Every network use" |

### 2.3 One-time price, no subscription

| Claim | Status | Source |
|---|---|---|
| Pay once to unlock: a one-time in-app product, no subscription | **(a) in code**; **[KO DECISION]** C10, C11 | `licensing-play/.../PlayStoreBillingClient.kt:72,109` (`ProductType.INAPP` only; there's no `SUBS` anywhere); `licensing/.../billing/StoreBillingClient.kt:16`. The product ID is still `TODO_KO_full_unlock` (`app/build.gradle.kts:62`), so it can't be sold until Ko creates the product (C11) |
| Costs {{price}} once (US$9.99 recommended, not decided) | **[KO DECISION]** C10 | [PRICING.md §2](PRICING.md#2-price-points-for-our-model) |
| Free trial first (3 days or 50 messages, whichever comes first) | **(a) in code**; **[KO DECISION]** C12 | `licensing/.../TrialConfig.kt:6-19` |

## 3. Taglines (each under 30 characters; (a) only, no competitor names)

Counts are Python `len()` on the exact text, including the full stop.

| # | Tagline | Chars | Backed by | Ko decisions |
|---|---|---|---|---|
| 1 | Help that asks first. | 21 | §2.1 Allow card | — |
| 2 | Reminders that ask first. | 25 | §2.1 | — |
| 3 | Asks before it acts. | 20 | §2.1 (read-only list tools don't ask, but they change nothing) | — |
| 4 | Notes stay on your phone. | 25 | §2.2 `NoteStore.kt:43` | — |
| 5 | Pay once. No subscription. | 26 | §2.3 | **[KO DECISION]** C10, C11, C12 |

**For later (b), not public yet:** "Private AI. On your phone." (27 characters).

## 4. Audience line

The in-app gate is 18+ (`chat/.../compliance/AgeGate.kt`), but Ko said 13+. **[KO DECISION] C1: Ko chose 13+ with a teen setup** [KO: record Ko's words and date], over Lead's 18+-only advice. **[FUTURE – PENDING teen setup]** Until the teen setup ships, public copy keeps "For ages 18 and over" ([LISTING.md §1.4](LISTING.md#14-full-description-limit-4000)). No line on this page targets teens.

## 5. "Why not just Gemini?" (INTERNAL ONLY, never public)

Facts about other apps come from [COMPETITORS.md](COMPETITORS.md) (read 2026-10-30). **[NOT LEGAL ADVICE]**: naming or comparing competitors in public copy needs its own review.

**Be honest first.** Gemini already does what our actions do. Its Device assistance can *"manage your alarms and timers, open apps, read and reply to notifications"*, and it handles reminders, events and notes ([COMPETITORS.md §2.7](COMPETITORS.md#27-google-gemini-google-llc-assistant-style)). The base app is free. It understands free-form requests, which we can't do until the model lands (§2.1, (b)).

**What we can honestly say today** (internal talking points; each one maps to an (a) claim above):

1. **No account.** Gemini needs a Google Account (13+ personal; [COMPETITORS.md §2.7](COMPETITORS.md#27-google-gemini-google-llc-assistant-style)). We have no account or sign-in (§2.2).
2. **Your data stays on the phone.** Gemini runs in the cloud. Our reminders and notes are files on the phone, and speech is on-device by default (§2.2). *Don't* claim "Gemini sends your reminders to Google" or anything similar; we haven't checked that.
3. **Every change waits for Allow.** We didn't check whether Gemini confirms each action, so we don't say it doesn't. We only describe ours (§2.1).
4. **A companion, not a utility.** An animated character that reacts (wave, thinking, celebrate: `chat/.../ChatController.kt`, [LISTING.md §1.1](LISTING.md#11-feature-status-what-the-copy-claims-vs-what-main-does)). That's a different product, not a better assistant.
5. **Price** **[KO DECISION]** C10–C12. Base Gemini is free, so "cheaper than Gemini" is **false**. Against paid companion apps, one {{price}} payment compares with companion subscriptions listed at about US$7.99–15.99 (Apple US; some periods not shown) and Layla's US$19.99 one-time price ([COMPETITORS.md §1](COMPETITORS.md#1-summary)).

**What we can't say until chat-native lands (b):** "private AI you can talk to", "on-device AI vs cloud AI", "ask in your own words". Until then the honest answer to "why not Gemini?" is **privacy, no account, Allow on every change, and a character**, not smarter conversation.

## 6. Before any of this goes public

1. Ko picks C2 (name), C1 (audience), C10/C11 (price and product) and C12 (trial). Replace `{{app_name}}` and `{{price}}`.
2. Re-check each (a) row against the exact build being uploaded ([LISTING.md §1.0](LISTING.md#10-release-gate-read-first)).
3. Move a (b) row to (a) only after Persona's chat-native work replaces `EchoLlmBackend` and it works in that build ([PLAY_SUBMISSION.md](PLAY_SUBMISSION.md) step 7c).
