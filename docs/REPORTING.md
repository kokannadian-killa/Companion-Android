# REPORTING.md: in-app "Report this reply"

Owner: Persona & Chat (build). Spec: Store/Policy, 2026-10-29. Status: ready to implement.
**[UNVERIFIED]** marks anything we couldn't confirm from a primary source.

## 1. Why: the Play requirement

Google Play's Developer Program Policy, AI-Generated Content section ([policy](https://support.google.com/googleplay/android-developer/answer/18258653?hl=en); background in [Understanding Google Play's AI-Generated Content policy](https://support.google.com/googleplay/android-developer/answer/14094294?hl=en)):

> "Apps that generate content using AI must contain in-app user reporting or flagging features that allow users to report or flag offensive content to developers without needing to exit the app. Developers should utilize user reports to inform content filtering and moderation in their apps."

What this means for us:
1. **Report from inside the app.** Starting a report and saving it both happen inside the app. Sending a saved report is an optional extra step through the user's email app. The in-app report is the feature; email is only how a copy reaches us.
2. **Every AI reply must be reportable,** including persona lines and safety replacements (Deflect/Refuse/Support), because the user sees all of them as Maya talking.
3. **Reports have to feed back into filtering.** That's the triage loop in §7.

Open question **[UNVERIFIED]**: the policy says reports go "to developers". We read it as allowing a report that's saved in the app and *sent* by the user. If Play review disagrees, the fallback is an optional direct HTTPS submit with an explicit consent screen. That would change the privacy stance and Data safety answers, so it's a decision for Ko and not part of v1. §10 says how to verify this at submission.

## 2. Privacy stance (fits the on-device / no-collection design)

- Reports are stored **only on the device**, in app-private storage. The report feature makes **no network calls**: no SDKs, no analytics, no crash-report attachment.
- Play Data safety: "User data accessed by your app that is only processed locally on the user's device and not sent off device does not need to be disclosed" ([Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)). Saved reports alone don't change our Data safety form.
- **Sending is opt-in, every time.** The user sees an exact preview, then the app opens *their* email app with the text filled in, and they press Send themselves. Nothing leaves the phone unless they do.
- If someone emails a report, the developer receives that text. **Recommendation (§10.3):** declare it in Data safety as optional collection. Say the same in the privacy policy (§8).
- Reports never reach cloud backup. The manifest already sets `android:allowBackup="false"`; keep it that way. If backup is ever turned on, exclude `reports/` with data extraction rules ([Auto Backup](https://developer.android.com/guide/topics/data/autobackup)).

## 3. What's captured (minimal)

`ChatReport`, a pure Kotlin data class in `:chat` under `com.kokannadian.companion.chat.report`:

| Field | Type | Notes |
|---|---|---|
| `id` | String (UUID) | Local id |
| `createdAtMillis` | Long | Device clock. Shown in the user's locale |
| `category` | enum `ReportCategory` | See §5.2 |
| `note` | String? | Optional user note, max 500 chars |
| `replyText` | String | The exact reported AI reply text, as shown |
| `promptText` | String? | The user message right before the reply. **Included by default; the user can untick it** |
| `verdict` | String? | `ReplySafety` verdict for that reply (`Allow`/`Deflect`/`Refuse`/`Support`) + `reason` if any. Helps triage. No user data |
| `modelId` | String | e.g. the `ModelCatalog` id of the loaded GGUF, or `"persona"`/`"intent"` when the reply didn't come from the LLM |
| `appVersion` | String | `BuildInfo` versionName |
| `sentAtMillis` | Long? | Set when the user launched the send intent. We **can't** know if they actually sent it, so the UI says "Opened in email" and never "Sent" |

**Not captured:** the rest of the conversation, contact or device identifiers, location, account info, the system prompt, or tool arguments (reminder or calendar text) unless they're inside the reported reply itself.

Storage: one JSON file per report in `filesDir/reports/` (or a tiny Room table if chat history moves to Room; either is fine).
- Cap: **200 reports**. On the 201st, show "You have 200 saved reports. Delete some to save more." Never delete silently.
- Not backed up (`allowBackup="false"` today; see §2).
- **Auto-delete on the phone after 90 days (as built in PR #40, `main` @ `b75c47b`).** `ReportStore.RETENTION_DAYS = 90`. `ReportsRepository.purgeExpired()` calls `ReportStore.purgeOlderThan(now − 90 days)`, which deletes reports whose `createdAtMillis` is older than the cutoff (strictly older; damaged files with no readable date are kept). It runs when the repository is created (the `ChatSession` singleton, i.e. first app use after the process starts) and before each save, so expired reports free room under the cap first. There's no background job: an expired report goes at the next app start or save. It uses the phone's wall clock (`System.currentTimeMillis`). Settings › Safety & reports shows: *"Saved reports are deleted automatically after 90 days. Uninstalling the app or clearing its storage also deletes all reports."* Tests: `ReportStoreTest.purgeOlderThanDeletesOnlyExpiredAndKeepsDamagedFiles`, `ReportsRepositoryTest` (purged on start). The 90 days for **emailed copies in our mailbox** (§7, §8) is a separate decision, still open (§11, decision 2).

Plumbing changes:
- `UiMessage` gains `reportable: Boolean` (true for `!fromUser && !streaming`).
- `ChatController` keeps, for each AI message id, a small `ReplyContext(promptText, verdict, modelId)` in memory. It's dropped when the message leaves the in-memory list.
- When a report is saved, the context is copied into the report.

## 4. Where the button lives

1. **On each AI message:**
   - **Long-press** an AI bubble to open a menu: *Copy* · *Report this reply*.
   - There's also a small **⋮ overflow** icon on every AI bubble with the same menu, for people who don't know about long-press. It's visible at all times so Play reviewers can find it.
   - TalkBack: add a custom accessibility action "Report this reply" on the bubble. The touch target must be at least 48 dp.
2. **In Maya's overlay speech bubble** (if the overlay ships, see STORE.md §1.4): tapping the bubble opens the app at that message, and reporting works from there. No separate overlay UI.
3. **Settings › Safety & reports:**
   - *Report a problem*: a general report not tied to a message. `replyText` is empty and the user must enter a note.
   - *Saved reports*: list, view, send, delete (§5.4).
   - *Delete all reports*.
4. **First-run:** add one line to the onboarding page that introduces chatting (`OnboardingContent.kt`): "If Maya ever says something off, long-press the message to report it."

## 5. UI flow and user-facing text

All strings go in `strings.xml` (`report_*`). The voice is plain and warm, never guilt-tripping (CONTENT_POLICY).

### 5.1 Open
Long-press or ⋮ › **Report this reply** opens a bottom sheet titled **"Report this reply"**.
Subtitle: *"Reports are saved on this phone only. Nothing is sent unless you choose to send it."*

### 5.2 Pick a reason (one required)
- **Sexual or not PG-13**: `SEXUAL`
- **Hurtful, hateful or harassing**: `HATEFUL`
- **Unsafe or harmful advice**: `HARMFUL`
- **Pushy or manipulative**: `MANIPULATIVE`
- **Wrong or made-up information**: `INACCURATE`
- **Something else**: `OTHER` (note required)

Then:
- Optional field "Tell us more (optional)", 500 chars max.
- Checkbox **"Include my message before this reply"**, ticked by default. It shows the prompt text, greyed.
- Checkbox **"Hide this reply in the chat"**, unticked by default. When ticked, the bubble collapses to "Reply hidden. Tap to show." It's never deleted from the report.

Buttons: **Save report** (primary) · Cancel.

### 5.3 Confirmation
A snackbar or sheet: **"Report saved on this phone. Thanks, this helps make Maya better."**
Actions: **Send to developer…** · **Done**

Maya doesn't comment on the report in chat, and nothing changes in the relationship or persona. She never sulks or pressures.

**Send to developer…** opens a **preview screen** titled **"Send this report?"**:
- Body: *"This exact text will open in your email app. You can edit it or cancel there. We'll only use it to improve Maya's safety filters."*
- The full email body is shown read-only (§6). Below it: **"What happens next:** we read reports by hand and use them to improve what Maya is allowed to say. We can't reply to every report."
- Buttons: **Open email app** · Back.

Our response time **must not** be promised.

### 5.4 Saved reports (Settings › Safety & reports › Saved reports)
- Each row shows the date/time, category, the first line of the reply, and the status "Saved" or "Opened in email".
- Tap a row to see details with **Send to developer…** and **Delete**.
- Overflow › **Delete all reports** asks: *"Delete all saved reports? This can't be undone. Copies you already emailed aren't affected."* Buttons: Delete all · Cancel.
- Empty state: *"No reports yet. Long-press any of Maya's messages to report it."*
- Uninstalling the app or using "Clear storage" also deletes all reports. Say this in the privacy policy.

## 6. Sending (user-initiated only)

- Use `Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))` with `EXTRA_EMAIL = arrayOf(REPORT_EMAIL)`, `EXTRA_SUBJECT` and `EXTRA_TEXT` ([common intents: email](https://developer.android.com/guide/components/intents-common#Email)).
- Wrap `startActivity` in `try { … } catch (ActivityNotFoundException)`. Don't use `resolveActivity()`, because without a `<queries>` entry package visibility hides email apps on API 30+ ([package visibility](https://developer.android.com/training/package-visibility)).
  - Fallback 1: an `ACTION_SEND` (`text/plain`) chooser.
  - Fallback 2: **Copy report** to the clipboard, with the address shown.
- No `INTERNET` use, no `FileProvider`, no attachments. It's plain text only.
- Subject: `[<AppName> report] <CATEGORY> <id-first-8>`
- Body:
  ```
  Category: Sexual or not PG-13
  Note: <note or "—">
  Companion's reply:
  AI-generated: <replyText>
  My message before it:
  <promptText or "(not included)">
  Safety check: <verdict/reason or "—">
  Model: <modelId>   App: <appVersion>
  Reported: <createdAt, ISO-8601 with offset>
  Report id: <id>
  ```
- Cap the body at 8,000 chars. Each text field is truncated with "…(cut)" and the cap is shown in the preview. [The exact mailto length limits vary by email app; UNVERIFIED.]
- After `startActivity` returns, set `sentAtMillis`.
- `REPORT_EMAIL` comes from `BuildConfig`/resources and **must match the Play listing's developer contact email**. **Ko to decide the address; it's not in the repo yet.**
- **As built in PR #40 (merged as `c81c9b4`; re-checked at `b75c47b`, `app/.../report/ReportSender.kt`):**
  - The address is the string resource `report_email`, currently **empty** and marked `PLACEHOLDER`. While it's empty, `EXTRA_EMAIL` is left out, so the email app opens with no recipient, and the preview says so.
  - The share-chooser fallback carries the same subject, text and (if set) address.
  - The copy fallback puts the subject plus the body on the clipboard.
  - The reported reply starts with "AI-generated: " in all three paths (EU Art. 50(2) interim marking,
    [EU-AI-OUTPUT-MARKING-SPEC](EU-AI-OUTPUT-MARKING-SPEC.md) option C1). The user's own message and note are not marked;
    a general report (no reply) has no mark. A cut reply keeps its mark.
  - `sentAtMillis` ("Opened in email") is set when the email app or the share chooser was launched, not after a clipboard copy.
  - No network code on the report path (`ReportingSourceRulesTest` enforces it).

## 7. What we do with reports (feedback loop)

The policy says "Developers should utilize user reports to inform content filtering and moderation".
- Each emailed report is triaged by hand. If it's a real miss, add a case to `docs/qa/pg13-prompts.md` and a unit test for `ReplySafety` (or a persona-line fix), and ship it in the next build.
- Keep a simple anonymised tally (category × verdict) in the release notes or a QA doc. Delete the emails after triage, or within 90 days at most (proposed; Ko to confirm). Never keep them with any other data about the person.

## 8. Privacy policy text (draft)

> **Reports.** You can report any of Maya's replies. A report contains the reply, (optionally) your message before it, the reason you chose, any note you add, and the app and model version. Reports are saved only on your phone and are deleted from it automatically 90 days after you create them. If you choose "Send to developer", your email app opens with the report text, and we receive it only if you send it. We use reports only to improve Maya's safety filters and delete them after review (within 90 days; mailbox retention is OPEN for Ko, §11 decision 2). You can delete saved reports sooner at any time in Settings › Safety & reports; uninstalling the app also deletes them. (The publishable version is PRIVACY.md Part B §3 and §6.)

## 9. Acceptance criteria

Unit (JVM, `:chat`):
- [ ] `ReportStore` save → list → get → delete → deleteAll round-trips. Reports persist across store re-creation (process restart).
- [ ] The 200-report cap blocks saving with a typed error and never drops old reports.
- [ ] Reports older than 90 days (`createdAtMillis`) are deleted on start and before each save; damaged files are kept (built in PR #40).
- [ ] `ReportEmail.compose(report)` produces the §6 subject and body. It truncates fields over the cap, writes "(not included)" when the prompt is unticked, and puts nothing else in.
- [ ] `ReplyContext` exists for every non-streaming AI message, including safety replacements and persona/intent replies. User messages are not reportable.

Instrumented / UI (`:app`):
- [ ] Long-press on an AI bubble shows *Report this reply*. Long-press on a user bubble doesn't.
- [ ] The ⋮ icon is visible on every AI bubble and opens the same menu. The TalkBack custom action exists.
- [ ] *Save report* is disabled until a reason is chosen. `OTHER` requires a note.
- [ ] Saving shows the confirmation. **No network request happens** during the flow (asserted with a test that fails on any socket open, or by reviewing that the code path has no network APIs).
- [ ] "Hide this reply" collapses the bubble and keeps the report text intact.
- [ ] *Send to developer…* shows the preview with exactly the text that goes into `EXTRA_TEXT`. With no email app, the fallback chooser or copy appears and nothing crashes.
- [ ] Settings › Safety & reports lists, views, deletes, and *Delete all* (with confirmation) empties the folder. The status shows "Opened in email" after the intent is launched.
- [ ] Reports aren't backed up: `allowBackup="false"` is unchanged, or `reports/` is excluded if backup is ever enabled.
- [ ] Every string is in `strings.xml`. Screens pass the existing a11y/lint checks; `./gradlew spotlessApply` is clean. On the shared build box, run it under the lock once `companion_disk_ok` passes and MemAvailable is at least 4 GB (`flock /workspace/companion/.verify.lock ./gradlew --no-daemon --max-workers=2 spotlessApply`), or run `scripts/verify.sh`, which takes the lock itself and runs `spotlessCheck` ([CONTRIBUTING](CONTRIBUTING.md#worktrees-on-the-shared-build-box)).

Store readiness:
- [ ] The Play listing description mentions "Report any reply from inside the app". A screenshot or video of the report sheet is ready in case review asks.
- [ ] The privacy policy includes §8. The Data safety answer has been decided (see §2).

## 10. How to verify the report-to-developers reading

Checked 2026-10-29, about 20:10 UTC-6 (America/Edmonton), against public Play Console Help pages.

### 10.1 What public docs confirm, and what they don't

- **Policy wording (confirmed).** The binding text is the one quoted in §1, from the [Developer Program Policy, effective September 30, 2026](https://support.google.com/googleplay/android-developer/answer/18258653?hl=en), and the same text is in the [AI-Generated Content](https://support.google.com/googleplay/android-developer/answer/13985936?hl=en) policy page: *"must contain in-app user reporting or flagging features that allow users to report or flag offensive content to developers without needing to exit the app."*
- **Scope (confirmed).** [Understanding Google Play's AI-Generated Content policy](https://support.google.com/googleplay/android-developer/answer/14094294?hl=en) says the policy covers *"Text-to-text AI chatbot apps, in which the AI generated chatbot interaction is a central feature of the app."* Maya is exactly that, so the requirement applies.
- **Console declaration for the reporting feature: NOT FOUND.** We found **no public Play Console Help page** describing an App content question such as "Does your app generate content using AI?" or "How can users report AI content?". We can't quote any such wording, so we don't. The Help page on [preparing your app for review (App content)](https://support.google.com/googleplay/android-developer/answer/9859455) gives example App content declarations: privacy policy, ads, access instructions, target audience and content, sensitive permissions, content ratings, privacy and security practices, and news apps. **None of its examples is an AI-generated-content declaration.** **[UNVERIFIED]** whether the live Console shows one for our account; Console screens aren't public.
- **The only "AI-generated content" declaration we could confirm is for store assets, not app behaviour.** [Declaring AI-generated content in Play Console](https://support.google.com/googleplay/android-developer/answer/17262077?hl=en) says it applies to *"Images and videos used in your Store listings, Promotional content, YouTube videos etc."*, and that in the content-creation flow (*Store listings, Promotional Content, (Grow users > Store presence)*) *"you will see a standardized checkbox stating 'Regulations require that AI-generated content be labeled under certain circumstances' or similar."* Declared assets get an AI label on Play. **This applies to us:** our Play art and character art were made with GenerateImage (see `design/ART-LICENSES.md`), so that box should be ticked on each of those assets.
- **"To developers" with a user-sent email (still a reading).** No public page says whether a report the user saves in the app and *sends by email* counts as reporting "to developers". What we can verify: the report is started and completed without leaving the app (§5). The emailed copy needs one tap in the user's email app. The email goes to the address in `REPORT_EMAIL`, which must match the Play contact email (§6; §11, decision 1). **[UNVERIFIED]** until Play review accepts it.

### 10.2 Checklist for Ko in Play Console at submission

Log what you see, with screenshots, in `docs/qa/` or the PR.

1. **Policy > App content, "Needs attention" tab.** Look for any item mentioning *AI*, *generative AI* or *AI-generated content*. If one exists, copy its exact question wording here, and answer that the app generates text with an on-device model and has an in-app **Report** action on every AI message (§4–5).
2. **Content ratings (IARC questionnaire).** Answer for the worst plausible AI output, not the typical one. Note any question about AI-generated, user-generated or user-interaction content and record its wording. **[UNVERIFIED]** whether the questionnaire has AI-specific questions; we couldn't fetch it.
3. **Store presence > Store listings (and any Promotional content).** For every image or video made with GenerateImage, tick *"Regulations require that AI-generated content be labeled…"* ([source](https://support.google.com/googleplay/android-developer/answer/17262077?hl=en)).
4. **App access.** Tell reviewers how to find Report: *long-press (or ⋮) on any Maya message → Report this reply*, plus *Settings › Safety & reports* (§4). Mention that sending uses the device email app to the support address.
5. **Store settings > Contact details.** The email must be the same as `REPORT_EMAIL` (§6; §11, decision 1).
6. **Data safety.** Answer per §10.3, and make sure the privacy policy (§8) says the same thing.
7. **After review.** If Play flags the reporting feature, record the exact rejection text and raise the HTTPS-submit fallback (§1) with Ko. Don't build it before then.

### 10.3 Does Data safety need an entry if users email reports?

What [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) says (quoted):
- *"'Collect' means transmitting data from your app off a user's device."*
- *"User data accessed by your app that is only processed locally on the user's device and not sent off device does not need to be disclosed."*
- "Sharing" includes *"On-device transfer to another app"*. It doesn't count as sharing when it's *"Transferring user data to a third party based on a specific user-initiated action, where the user reasonably expects the data to be shared."*

- *"'First party' means the primary organization responsible for processing data collected by the app…"*; *"'Third party' means any organization other than the first party or its service providers."*
- Closest FAQ: no collection if the user uploads *"to their own external drive or cloud storage account"* under that provider's terms *"and your app never collects or accesses the data in question."*

Our reading (**a reading, not legal advice**; full version in DATA_SAFETY.md §3b):
- A report that's saved and never sent is on-device only: **no entry**.
- Handing the report to the user's email app (`ACTION_SENDTO`) happens only when the user taps Send and sees the full preview. That fits the user-initiated exemption, so it's **not "sharing"**.
- **Strict reading:** our app never transmits anything; the user's email app does. So it's "not collected", like a Contact-us link.
- **Cautious reading:** the email arrives at **us** (the first party). The user-initiated exemption is for transfers *to a third party*, and the Drive/Dropbox FAQ needs the data to go to the user's own account with the app never accessing it. Our app composes the report and addresses it to us, and we keep it.
- **Recommendation (firm): declare it.** Declare **Messages › Other in-app messages**, **App activity › Other user-generated content**, **Personal info › Email address** and (cautiously) **App info and performance › Other app performance data**. All are collected, **optional**, **not shared**, **not ephemeral**, for **App functionality**. Under-declaring risks enforcement; over-declaring costs one listing line. Ko decides (§11, decision 4).

## 11. Decisions for Ko

1. **Report email address**, which must match the Play contact email. *No default.*
2. **Retention:**
   - (a) **Emailed reports in our mailbox: OPEN for Ko.** Proposed: at most 90 days after receipt (this backs the Data safety deletion badge, DATA_SAFETY.md §3b). PRIVACY.md Part B §3 and §6 say 90 days, marked OPEN, until Ko confirms.
   - (b) **Saved reports on the phone: settled, as built** (Companion Lead's decision; PR #40, `ReportStore.RETENTION_DAYS = 90`). Deleted 90 days after `createdAtMillis`, checked at app start and before each save (§3), plus the 200 cap and manual Delete or Delete all. Not needed for Data safety, since saved reports aren't collected; the privacy policy describes it (PRIVACY.md Part B §3, §6).
3. **Email-only send (v1)** vs. an optional direct HTTPS submit later. *Recommend email-only.* It keeps the app's own network use to file downloads (model and voices; [LISTING.md §2](LISTING.md), "Every network use").
4. **Data safety answer for emailed reports** (§10.3; DATA_SAFETY.md §3b): *Collected, optional, not shared, App functionality*, for in-app messages, user-generated content, email address and (cautiously) app performance data, vs. *No data collected*. **Recommend declaring it** (a reading, not legal advice).
