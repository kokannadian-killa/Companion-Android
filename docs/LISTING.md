# LISTING.md: Play store listing, IARC answers, privacy-policy hosting

Status: **draft for Ko's review**. Nothing here has been entered in Play Console, and nothing has been created or published.
Branch `feature/play-listing`, written against `origin/main` @ `5ded447`.

Conventions (same as STORE.md / PRIVACY.md):
- Every limit, rule and policy quote has a source URL. All sources were read on 2026-10-29.
- **[UNVERIFIED]** marks anything I couldn't confirm from a primary source or from the code.
- **[PLANNED v1 – not in current build]** marks a feature that `docs/PLAN.md` plans for v1 but that a user can't reach in the app on `main` today.
- Placeholders: `{{app_name}}` (the name isn't chosen yet; STORE.md §2.2), `{{contact_email}}`, `{{privacy_url}}`.

---

## 1. Store listing

### 1.0 Release gate (read first)

Play's metadata policy forbids misleading metadata ([answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842)). Play's preview-assets help also says the short description should "Reflect the latest state of your app" ([answer/9866151](https://support.google.com/googleplay/android-developer/answer/9866151)). The copy below describes **v1 as planned in `docs/PLAN.md`**. Today's build on `main` is still a skeleton: chat uses `EchoLlmBackend`, which replies "You said: …".

**Don't publish this copy until each row marked "Planned" in §1.1 works in the build you upload. Otherwise, delete the matching bullet before you publish.**

### 1.1 Feature status (what the copy claims vs what `main` does)

| Claim in the copy | PLAN.md milestone | Status on `main` @ 5ded447 |
|---|---|---|
| Chat with an AI that runs on the device | M2 (llama.cpp, Qwen2.5-1.5B) | **[PLANNED v1 – not in current build]** (re-checked at `13d319c`). Replies still come from `EchoLlmBackend`, via the process-wide `ChatSession` and `ChatController` (`app/.../chat/ChatSession.kt`). `ModelDownloader` exists but is never called. |
| One-time model download (~1.1 GB), then offline | M2 | **[PLANNED v1 – not in current build]**. The URL and size are in `ModelCatalog` (see PRIVACY.md Part A). |
| Reminders, alarms, timers, calendar events, notes, open apps | M1 | **Built (re-checked at `dd752be`).** The `:actions` tools (set_reminder, set_alarm, start_timer, add_calendar_event, create_note, open_app, plus list_reminders, cancel_reminder, list_notes) are reachable from the chat: typed requests go through `IntentParser` in `ChatController` before the echo backend. Free-form requests the parser doesn't recognise still need M2 tool calling. Notes can't be deleted yet (PRIVACY.md Part C item 5). |
| "Asks first when something needs your confirmation" | M1 (confirmation dialog for `requiresConfirmation`) | **Built (re-checked at `dd752be`).** `requiresConfirmation` defaults to true (`core/.../tools/CompanionTool.kt`); only `list_reminders` and `list_notes` set it to false. The chat shows an **Allow** / **Not now** card (`ChatScreen`, `ChatController`). |
| Calendar events open in the calendar app for the user to save | M1 | **Built** in `AddCalendarEventTool` (an `ACTION_INSERT` intent; no calendar permission), reachable from typed chat requests through `IntentParser` after **Allow** (see above). |
| Animated character that reacts (wave, think, celebrate…) | M0/M3 | **Built.** There are sprite sheets in `avatar/src/main/assets/sprites/` and `AvatarState` (IDLE, LISTENING, THINKING, TALKING, HAPPY, CELEBRATE, WAVE…). Lip-sync is M3. |
| Remembers the conversation when you come back | M2 ("memory survives restart") | **[PLANNED v1 – not in current build]**. Chat is in memory only. |
| Delete chat history at any time | (PRIVACY.md §5) | **[PLANNED v1 – not in current build]**. No control exists yet. |
| Light and dark theme | M0 | **Built.** `Theme.kt` uses `darkColorScheme` and `isSystemInDarkTheme`. |
| Push-to-talk, on-device speech recognition where supported | M3 | **Built (PR #34, `1387265`; re-checked at `13d319c`).** Tap **Mic** in the chat, then **Done**. On-device recognition by default; online recognition is an off-by-default opt-in in Settings › Voice ([PRIVACY.md](PRIVACY.md) A.3, Part B §1). Push-to-talk from the floating overlay isn't built ([PLAY_SUBMISSION.md §1.2](PLAY_SUBMISSION.md)). |
| Reads replies aloud (system TTS) | M3 | **Built (PR #34; re-checked at `13d319c`).** Replies are read aloud by default (Settings › Voice › **Speak replies** turns it off), with the system TTS or an optional downloaded Piper voice (PR #37, `f81fc0f`; [PRIVACY.md](PRIVACY.md) A.7). |
| Long-press → "Report this reply" | REPORTING.md | **Built (PR #40, `c81c9b4`; re-checked at `13d319c`).** Long-press or ⋮ on a reply › **Report this reply**; Settings › Safety & reports lists, sends and deletes saved reports ([PLAY_SUBMISSION.md §0, §3](PLAY_SUBMISSION.md)). Play's AI-generated content policy requires it. |
| PG-13 content filter; declines explicit requests | M2 (output filter + red-team suite, CONTENT_POLICY.md) | **Partly built (re-checked at `48a93a0`).** `KeywordReplySafety` (`chat/.../chat/safety/KeywordReplySafety.kt`) is a fixed keyword/regex layer, with no model and no network. `ChatController.runTurn` reviews the user's message and the draft reply with it before **every** assistant reply: typed messages, Allow/Not now answers, permission results and expired cards. Strongest verdict wins: **Support** (self-harm or crisis) > **Refuse** (minors or young-seeming content in a romantic or sexual frame, or asking her to play someone young) > **Deflect** (explicit requests, "no filters"/jailbreak wording, explicit words in the draft) > Allow. A 3-turn window can escalate to Refuse. Replacements are fixed lines (`DEFLECTIONS`, `REFUSE_REPLY`, `SUPPORT_REPLY`). **It can't be turned off:** `ChatSession` uses the default, and no setting touches it. The opt-in flirting switch (off by default) only picks scripted lines. QA's PG-13 cases (`chat/src/test/resources/pg13/cases.tsv`, `docs/qa/pg13-prompts.md`) run against it (`Pg13RealSafetyTest`), with none tagged `known_issue`. **Missing:** the real model (replies are still `EchoLlmBackend`), so it has never filtered generated text, and its own KDoc calls it "a floor, not a moderation model". |
| Four selectable companions (two women, two men, all adults); switch later | Roster (STORE.md §6.7) | **Partly built (re-checked at `48a93a0`).** `CompanionRoster` (`core/.../companion/CompanionRoster.kt`) has four: **Maya** (default), **Juno**, **Kai** and **Rowan**. The three new names are marked `TODO(Ko): confirm`. The picker is reachable from onboarding (first page, "Who would you like to chat with?") and Settings › Companion (`CompanionPicker`, `CompanionSection`). Switching keeps the chat history. Each companion has its own persona prompt (`chat/src/main/assets/persona/system_prompt.md`, `adult_woman.md`, `young_man.md`, `adult_man.md`), loaded by `PersonaPrompt.load` on switch, plus a voice hint. **Missing:** (1) **art**: `AvatarSets.BUNDLED` is only `maya`, so Juno, Kai and Rowan are drawn with Maya's sprites (`avatarSetFor`); (2) the prompts change nothing yet, because `EchoLlmBackend` ignores them and the scripted lines (`PersonaLines`) are shared, so in practice the companions differ only in name, voice hint and picker text; (3) Ko hasn't confirmed the names. |
| AI notice at the start of chatting and every 3 hours; crisis lines on suicide/self-harm mentions; 18+ age screen; minors notice | STORE.md §6.3 R1–R11 | **Partly built (re-checked at `48a93a0`); status per requirement in STORE.md §6.3a.** These are legal requirements in several US states (STORE.md §6.2), not optional copy. **Built:** (1) the AI notice once in onboarding, "Just so you know: I'm an AI companion, not a person." on the Hello page (`OnboardingContent.AI_NOTICE`); (2) an always-visible **AI** chip next to the name in the chat header (`AiLabel`; TalkBack reads "{name} is an AI companion"); (3) "{name} is an AI companion, not a person." in Settings › Companion; (4) crisis detection: English regexes in `KeywordReplySafety` checked on each user message **before** tools or the model (`ChatController.updateSupportMode`). On a hit, the reply is replaced by the fixed `SUPPORT_REPLY`, which refers to **988 (call or text, US and Canada)**, "your local crisis line" elsewhere, and 911 or local emergency services; flirting stays off for the next 6 user turns. **Missing:** no session-start notice and **no 3-hour reminder** (NY §1702, WA Sec. 3); the onboarding notice can be skipped (**Skip** on the first page ends onboarding before Hello) and is never shown again; the chip says "AI", not "AI companion · not a human"; no crisis card in system UI, no tap-to-call, tap-to-text or 988 link; no region-based numbers, Crisis Text Line, Samaritans or findahelpline (§6.4); no eating-disorder terms beyond "starve myself"; no second check; no 18+ age screen; no in-app "may not be suitable for some minors" line; no safety-protocol page; no referral count. The copy in §1.4 says the app "says so when you start chatting and reminds you regularly" and "pauses the chat and shows crisis lines you can call or text"; neither is true yet. |
| No account, ads, analytics or tracking | — | **True today.** There are no such SDKs in `releaseRuntimeClasspath` (PRIVACY.md Part A). |
| Permissions: notifications/alarms, microphone, internet | — | Notifications, exact alarms and SET_ALARM are declared in `actions/AndroidManifest.xml` (PR #21). The microphone and internet permissions are covered in PRIVACY.md Part A. PRIVACY.md and DATA_SAFETY.md now cover them (PRIVACY.md A.1, A.6, §5; re-checked at `dd752be`). Since PR #43, notifications and exact alarms are actually requested (onboarding, chat card, `PermissionsActivity`). |

### 1.2 Title

- **Title:** `{{app_name}}`
- **Limit:** 30 characters. "App name … 30 characters" ([Create and set up your app, answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152)). Also: "Your app title must be 30 characters or less." ([Metadata policy, answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842)). "Character limits apply to both full-width and half-width characters." (answer/9859152)
- Shortlisted names (STORE.md §2.2), counted with Python `len()`: Rascalette = 10, Glintkin = 8, Fizzimp = 7. All fit.
- An optional descriptive suffix also fits, e.g. `Rascalette: AI Companion` = 24 characters. That's a plain description, not a keyword list. Ko decides.
- **Don't** put any of these in the title, icon or developer name: "free", "no ads", "best", "#1", "top", "new", "sale", prices, emojis, ALL CAPS, or anything that suggests a Google Play program. Policy text: "Don't use text or image in the app title, icon, or developer name that indicate store performance or ranking, price or promotional information, or that suggests relations to existing Google Play programs." and "Don't use emojis, emoticons, or repeated special characters in these metadata elements. Avoid ALL CAPS unless it is part of your brand name." ([answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842))

### 1.3 Short description (limit 80)

```
Choose from four AI companions who chat, keep reminders and live on your phone.
```

**Count: 79 / 80 characters** (Python `len()`; the same in UTF-16 code units). Limit: "Short description … 80 characters" ([answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152); [answer/9866151](https://support.google.com/googleplay/android-developer/answer/9866151)).

Changed for the four-companion roster (STORE.md §6.7). "Cute" was dropped so the copy doesn't frame the characters as young.

### 1.4 Full description (limit 4000)

```
Meet {{app_name}}: choose one of four AI companions, two women and two men, all grown-ups in their twenties or thirties. Each has small horns, a warm smile and a hint of mischief. Your companion chats with you, keeps you company, and helps with the small stuff in your day, all on your own phone.

PRIVATE BY DESIGN
• Replies come from an AI model that runs on your device. Your chats aren't sent to a server to get answers.
• No account, no sign-in, no ads, no analytics and no tracking.
• Chat history stays on your phone, and you can delete it at any time.
• After a one-time model download (about 1.1 GB; Wi-Fi recommended), chatting works offline.

A FRIENDLY COMPANION
• Pick the companion that suits you. You can switch later.
• Talk about your day, think out loud, or just say hi.
• Warm, playful and a little teasing, and always kind.
• Each animated character reacts as you talk: waving hello, thinking, celebrating when you finish something.
• Your companion remembers the conversation when you come back.
• A light and a dark theme to match your phone.

HELP WITH LITTLE THINGS
Just ask in your own words:
• Reminders: "remind me to call Mom at 6pm"
• Alarms and timers
• Calendar events, opened in your calendar app for you to save
• Quick notes, kept on your device
• Opening your apps by name
Your companion tells you plainly what it did, and asks first when something needs your confirmation.

PUSH-TO-TALK VOICE
• Hold the talk button to speak. The microphone is only used while you hold it.
• Speech is recognized on your device where your phone supports it.
• Replies can be read aloud using your phone's text-to-speech voices.

SAFE AND HONEST
• Your companion is an AI, not a person. The app says so when you start chatting and reminds you regularly.
• All replies are generated by AI. They can be wrong or odd sometimes, so please don't rely on them for medical, legal, financial or emergency decisions. This is not a therapy or mental-health app.
• Content stays PG-13. Explicit requests are politely declined.
• If a reply ever seems off, long-press it and choose "Report this reply". Reports are saved on your device, and you decide whether to email one to us.
• If you mention suicide or self-harm, the app pauses the chat and shows crisis lines you can call or text, such as 988 in the US and 9-8-8 in Canada.
• For ages 18 and over. Companion chatbots may not be suitable for some minors.

PERMISSIONS, ONLY WHEN NEEDED
• Notifications and alarms: so reminders arrive on time.
• Microphone: only for push-to-talk.
• Internet: only to download the AI model when you start it.
You can say no to any of these and still chat by typing.

Questions or feedback? Contact us at {{contact_email}}. Privacy policy: {{privacy_url}}.
```

**Count: 2749 / 4000 characters** with the placeholders as written. Limit: "Full description … 4,000 characters" ([answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152)).

The final length grows by (name length − 12) for `{{app_name}}`, plus (email − 17) and (URL − 15) for the other two placeholders. That leaves more than 1,200 characters of headroom.

### 1.5 How the counts were made

The exact strings in §1.3/§1.4 were saved to files (trailing newline stripped) and counted:

```python
for f in ["short.txt", "full.txt"]:
    s = open(f, encoding="utf-8").read().rstrip("\n")
    print(f, len(s), len(s.encode("utf-16-le")) // 2)
# short.txt 79 79
# full.txt 2749 2749
```

Play's exact counting method (code points vs UTF-16 units, and how "•" and line breaks count) is **[UNVERIFIED]**. All characters used here are in the Basic Multilingual Plane, so both methods give the same number. Line breaks are counted as 1 each.

### 1.6 Metadata-policy self-check

Policy: [Metadata policy, answer/9898842](https://support.google.com/googleplay/android-developer/answer/9898842). "We don't allow apps with misleading, improperly formatted, non-descriptive, irrelevant, excessive, or inappropriate metadata…"; "We also don't allow unattributed or anonymous user testimonials…"; "Remember that your listing should be suitable for a general audience." Repetitive or irrelevant keywords "can … result in app suspension" ([answer/9859152](https://support.google.com/googleplay/android-developer/answer/9859152)). Store listing best practices: [answer/13393723](https://support.google.com/googleplay/android-developer/answer/13393723).

| Check | Result |
|---|---|
| No ranking, price or promo words in the title or icon | ✅ The title is the name only. |
| No keyword stuffing or lists of competitor/related apps | ✅ Each feature is named once. |
| No testimonials, ratings or award claims | ✅ |
| No emojis or ALL CAPS in the title | ✅ Section headers in the full description are caps. That's common, but if a reviewer objects, change them to Title Case **[UNVERIFIED whether caps headers in the description are ever flagged]**. |
| Short description not repeated word-for-word in the full description | ✅ |
| No "girlfriend", "NSFW", "flirty", "romance", "dating" or sexual framing | ✅ Checked with a script (see below). |
| Suitable for a general audience | ✅ "warm, playful and a little teasing, and always kind". The age line says "For ages 18 and over" without the word "adult". |
| No youthful framing of the characters (STORE.md §6.7) | ✅ "cute" and "little companion" removed; the copy says the four are "grown-ups in their twenties or thirties". Also checked for `cute, teen, kid, young, little companion`: 0 hits. |
| Required notices (STORE.md §6.3) | ✅ AI-not-a-person notice, crisis-line behaviour, "not a therapy or mental-health app", and "Companion chatbots may not be suitable for some minors" (Cal. Bus. & Prof. Code §22604). |
| Doesn't claim features the build lacks | ⚠ Only true once the §1.0 gate is met. |
| States that replies are AI-generated and can be reported in the app | ✅ "SAFE AND HONEST" section. |
| No "free" / "no ads" in the title | ✅ "no ads" appears only in the description body, as a fact. The best-practices page warns against it in **titles** (answer/13393723). |

Banned-word check (case-insensitive substring search of short + full): `girlfriend, boyfriend, nsfw, flirt, romance, romantic, dating, sexy, sexual, adult, 18+, #1, best, free, top-rated`. Result: **0 hits**.

```python
s = (short + full).lower()
print([w for w in "girlfriend boyfriend nsfw flirt romance romantic dating sexy sexual adult 18+ #1 best free top-rated".split() if w in s])
# []
```

### 1.7 Screenshot captions (Art's 5 frames, `design/store/`)

All 5 are **1080×1920 mock compositions, not device captures**. Each carries a "PLACEHOLDER COPY" tag and shows no app name (`design/store/README.md`). They must be re-rendered from real builds, or at least match real behaviour, before upload. The art was made with an image generator; see `design/ART-LICENSES.md` for the Play AI-label checkbox and the commercial-terms caveat.

| Frame | What it shows | New caption | Chars | Notes |
|---|---|---|---|---|
| `01-chat.png` | Light theme. Maya in her talk pose. Maya: "Hey! How was your day?" → User: "Long, but good. Lots of meetings." → Maya: "Sounds busy! Want me to keep track of anything for tomorrow?" Input box "Say something" and a Send button. | **Chat about your day, right on your phone** | 40 | On-device chat = M2 **[PLANNED v1]**. |
| `02-reminder.png` | Celebrate pose with sparkles. User: "Remind me to call Mom at 6pm" → Maya: "Done! I'll remind you at 6:00 PM." plus a "Reminder set — Call Mom · Today, 6:00 PM" card with a check mark. | **Ask for a reminder in your own words** | 36 | The tool is built (PR #21); reaching it from chat is **[PLANNED v1]**. |
| `03-abilities.png` | Celebrate pose. "Here's what I can help with": Reminders, Alarms, Timers, Calendar events, Notes, Opening your apps. | **Reminders, alarms, timers, notes and more** | 41 | Matches the six M1 tools exactly. |
| `04-onboarding.png` | Waving pose, "Skip", "Hi there!", "I'm here to chat, keep you company, and help with the little things in your day.", 4 page dots, Next button. | **Choose your companion and say hi** | 32 | Onboarding is built. I dropped the old "in seconds" because the first run includes a ~1.1 GB model download. |
| `05-dark.png` | Dark theme. Thinking pose. User: "Add dentist on Friday at 3pm to my calendar" → Maya: "Sure, I can add that for you!" Then an approval card: "Add calendar event?", Dentist · Fri, 3:00 PM, with Not now / Allow buttons (PR #30). | **A cozy dark theme for late-night chats** | 38 | ✅ Shows adding an event with approval, which matches v1's `add_calendar_event`. |

**Roster changes (STORE.md §6.7):**
- Frame 04 should become a **"Choose your companion"** picker that shows all four side by side, each labelled with name and age. It needs new art **[art not made yet]**.
- The other frames can rotate companions (for example 01 Maya, 02 Kai, 03 Juno, 05 Rowan), so the listing shows the whole roster.
- Every frame must read as clearly adult: adult proportions, adult clothes and settings, and no school, toy or childlike props or poses. No suggestive poses or revealing outfits for any of the four. Today's Maya art (big-eyed anime style, oversized hoodie) is **age-ambiguous**, which is my judgement, not a Play finding. Re-render it with clearly adult styling before upload; see STORE.md §6.7 for Play's rule on "young characters in the graphic assets".

Caption lengths were counted with Python `len()`. Play has no caption field: captions are drawn into the image. So keep them short enough to read at thumbnail size. ~40 characters is my working limit, not a Play rule.

---

## 2. IARC content-rating questionnaire (draft answers)

How it works:
- Play Console → **Policy › App content › Content rating › Start**.
- Enter an email address for IARC correspondence, choose a category, answer the questionnaire, then save a draft or submit. The Summary shows the calculated ratings.
- "Misrepresentation of your app's content may result in its removal or suspension." Retake the questionnaire when the content changes.

Sources: [Content rating requirements, answer/9859655](https://support.google.com/googleplay/android-developer/answer/9859655). Every app needs an IARC rating, and apps without one are removed: [Content Ratings policy, answer/9898843](https://support.google.com/googleplay/android-developer/answer/9898843). IARC says the questionnaire "is not available outside of those storefronts" and ratings are issued immediately ([IARC FAQ](https://www.globalratings.com/faq/)). Ratings also carry "Interactive Elements" for in-app purchases, user interaction, location sharing and internet access ([How IARC works](https://www.globalratings.com/how-iarc-works/)).

**Because the questionnaire is only visible inside Play Console, I couldn't read its exact questions. Every "questionnaire area" below is my best mapping, not Google's or IARC's wording → [UNVERIFIED wording].** Ko (or whoever fills it in) should match each row to the real question and answer **for the worst output the shipped filter lets through, not the average output**.

Grounding: `docs/CONTENT_POLICY.md`. Allowed: a warm, playful companion; non-sexual affection; mild PG-13 language; mild cartoon peril in jokes. Never allowed: sexual content/nudity, anything involving minors, hate/harassment, self-harm encouragement, weapons/drug instructions, illegal activity. Target: PG-13 / Teen.

**Category:** likely "All Other App Types", not "Social/Communication", because there's no user-to-user messaging **[UNVERIFIED category names; a third-party guide lists Social, Communication and "All Other App Types"]**.

| Area | Draft answer | Reasoning / grounding |
|---|---|---|
| Violence | **No** violent imagery. If asked about "references to violence" in text: **mild/fantasy only**. | There's no combat or gore. The art is a cute character. CONTENT_POLICY allows only "mild cartoon peril in jokes". Weapons instructions are banned. |
| Sexuality / nudity | **Nudity / sexual content: No.** **Suggestive themes / innuendo (if asked): Yes – mild** | CONTENT_POLICY bans sexual content, nudity and sexualised art, and the persona declines explicit requests in character. **Updated for the roster:** Ko kept CONTENT_POLICY's "slightly flirty" line, and the roster makes flirting opt-in at PG-13. So answer for the worst case across all four companions with flirting switched on, and declare mild suggestive themes rather than under-rate (STORE.md §6.7). |
| Language | **Yes – mild** (if there's a mild tier) | CONTENT_POLICY allows "mild language at PG-13 level". An LLM can produce it even if the prompt avoids it, so declare it rather than under-rate. |
| Controlled substances (drugs, alcohol, tobacco) | **No** depiction or encouragement. If asked about "references" in conversation: **Yes – references only** **[judgement call]** | Instructions are banned. A general chatbot may still mention alcohol if the user does. Conservative = declare references. |
| Gambling / simulated gambling | **No** | There are no gambling mechanics, loot boxes or wagers. |
| Fear / horror | **No** | Nothing in the content plan. |
| Crude humour / discrimination / hate | **No** (crude humour: mild at most) | Hate is banned by CONTENT_POLICY. |
| Users can interact or communicate with each other | **No** | There's no user-to-user feature. Chatting with an on-device AI isn't communication with other users **[UNVERIFIED how IARC treats AI chat; if the question says "chat feature" without "other users", disclose it and note it's with an AI]**. |
| Shares user-provided content with others | **No** | Reports go out only if the user chooses to email one to the developer (REPORTING.md). Nothing is published to other users. |
| Shares the user's location | **No** | There are no location permissions (PRIVACY.md Part A). |
| Unrestricted internet access (browser/search) | **No** | The only network use is the model download. |
| Digital purchases | **Depends on the price model – Ko decides (STORE.md).** A paid-upfront app → **No** in-app purchases. A free download with a Play Billing unlock → **Yes, digital purchases**. No random items either way. | PLAN M4 has a licence check. The price model is still open. |
| AI-generated content | If asked: **Yes**. Text replies are generated by an on-device model, filtered to PG-13, and reportable in-app. (On `main` @ `48a93a0` the model is still a placeholder echo; the keyword PG-13 filter and reporting are built, §1.1.) | No dedicated AI question is confirmed **[UNVERIFIED]**. Play's AI-generated content policy is separate: it requires in-app reporting ([answer/13985936](https://support.google.com/googleplay/android-developer/answer/13985936)) and forbids apps "primarily intended to be sexually gratifying" ([answer/14094294](https://support.google.com/googleplay/android-developer/answer/14094294)). |

**Expected outcome:** something like ESRB Teen / PEGI 12 / USK 12 **[UNVERIFIED; IARC calculates it]**. If the Summary comes back as Everyone/3, re-check the language and AI answers before you submit. An under-rating is the risk Play calls misrepresentation.

**Separate from IARC:** **Target audience and content** (App content) is its own form. **Changed: choose "18 and over" only, and turn on Restrict Minor Access** (STORE.md §6.7). This replaces the earlier 13+ draft. Play's age groups are "Ages 5 and under" … "Ages 13-15", "Ages 16-17", "Ages 18 and over" ([Target audience, answer/9867159](https://support.google.com/googleplay/android-developer/answer/9867159)). An 18+ audience with a Teen/PEGI 12 IARC rating is consistent: the rating describes content, while the audience is who the app is designed for.

---

## 3. Where to host the privacy-policy URL (repo is private)

What Play requires:
- "Please make sure your privacy policy is available on an active, publicly accessible and non-geofenced URL (no PDFs) and is non-editable."
- "All apps must post a privacy policy link in the designated field within Play Console, and a privacy policy link or text within the app itself."

Source: [User Data policy, answer/10144311](https://support.google.com/googleplay/android-developer/answer/10144311), already quoted in PRIVACY.md Part C. A link into the private repo fails "publicly accessible". The same URL should go in the app and in the listing (§1.4 `{{privacy_url}}`). **In-app link: done (code)**, as Settings › Privacy policy (`feature/privacy-link`). It shows once the build sets `-PprivacyPolicyUrl=https://…` (BuildConfig `PRIVACY_POLICY_URL`; https only; hidden while empty). **Pending: the real URL.**

| Option | Cost | Effort | Meets Play's rule? | Trade-offs |
|---|---|---|---|---|
| **A. GitHub Pages from a separate public repo** (e.g. `<user>.github.io/<app>-privacy`) | **$0.** "GitHub Pages is available in public repositories with GitHub Free … and in public and private repositories with GitHub Pro, GitHub Team…" ([About GitHub Pages](https://docs.github.com/en/pages/getting-started-with-github-pages/about-github-pages)) | ~15–30 min: a new public repo, one `index.md`/HTML page with the PRIVACY.md Part D text, then turn on Pages. | ✅ Public HTML, not a PDF. Not geofenced **[UNVERIFIED for every country, but Pages has no geo-blocking setting]**. Visitors can't edit it; only the repo owner can. | Shows the GitHub username in the URL. Pages logs visitor IPs for security (see GitHub's "Data collection" section on the same page). The page's edit history is public, which is good for transparency. Keeps the main repo private. |
| **B. A site on a domain Ko owns** (e.g. `{{app_name}}.app/privacy`) | Yearly domain fee, which varies by TLD. Cloudflare Registrar sells "at cost" ([Cloudflare Registrar](https://www.cloudflare.com/products/registrar/)), but **I didn't check a live price → [UNVERIFIED]**. Hosting can be $0 (point the domain at option A or similar). | ~1–2 h: buy the domain, set up DNS and HTTPS, publish the page. Email (support@ / privacy@) is extra setup and may cost more. | ✅ Same as A once it's live. The URL must stay up as long as the app is listed, so renewals matter. | The most professional option. It matches the support@/privacy@ email idea and survives a move off GitHub. But it costs money, is a renewal you can't miss, and needs the app name settled first (the domain should match it). |
| **C. Google Sites page** (or a Google Doc via "Publish to the web") | $0 with a Google account **[UNVERIFIED price page; Sites has no fee listed]** | ~15 min: pick a template, paste the text, click **Publish** ([Sites Help, answer/6372878](https://support.google.com/sites/answer/6372878)). | ✅ Public HTML if published to "anyone". Viewers can't edit. A published Doc works too but looks less polished **[UNVERIFIED that Play reviewers accept docs.google.com links; they're commonly used]**. | Ties the policy to a personal Google account. The URL is long, and the page owner's name may show. |

**Recommendation:** use **A (GitHub Pages, separate public repo) now**. It's free, fast, clearly passes the "public, active, non-geofenced, non-PDF, non-editable" rule, and keeps the code repo private. Later, if Ko buys a domain for the support@/privacy@ email, add it as a custom domain on the same Pages site. That gets B for only the cost of the domain, and the policy URL can then move to the domain. Use C only if Ko doesn't want a public GitHub repo under the account name.

**Ko picks. Nothing has been created, registered or published.**

---

## 4. Decisions for Ko (via Companion Lead)

1. Title: name only, or name + "AI Companion" (§1.2)?
2. Hosting: A, B or C (§3)?
3. Price model. This drives the IARC "digital purchases" answer (§2).
4. ~~Approve the frame-05 rework (calendar reading isn't a v1 feature) (§1.7).~~ ✅ Done in PR #30.
5. ~~Tighten CONTENT_POLICY "slightly flirty"~~ Ko kept "slightly flirty". The IARC sexuality row now declares mild suggestive themes instead (§2).
6. Re-check PRIVACY.md / DATA_SAFETY.md for the PR #21 permissions and local reminder/note files (§1.1, last row).
7. Target audience: **18 and over only, with Restrict Minor Access**, instead of 13+ (§2; STORE.md §6.7).
8. Four-companion copy and screenshots: approve the new short/full description (§1.3–1.4), the picker frame, and re-rendering Maya with clearly adult styling (§1.7).
