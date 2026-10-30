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

Open question **[UNVERIFIED]**: the policy says reports go "to developers". We read it as allowing a report that's saved in the app and *sent* by the user. If Play review disagrees, the fallback is an optional direct HTTPS submit with an explicit consent screen. That would change the privacy stance and Data safety answers, so it's a decision for Ko and not part of v1.

## 2. Privacy stance (fits the on-device / no-collection design)

- Reports are stored **only on the device**, in app-private storage. The report feature makes **no network calls**: no SDKs, no analytics, no crash-report attachment.
- Play Data safety: "User data accessed by your app that is only processed locally on the user's device and not sent off device does not need to be disclosed" ([Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)). Saved reports alone don't change our Data safety form.
- **Sending is opt-in, every time.** The user sees an exact preview, then the app opens *their* email app with the text filled in, and they press Send themselves. Nothing leaves the phone unless they do.
- If someone emails a report, the developer receives that text. Whether Data safety then needs an optional "Messages / Other in-app content" entry is **[UNVERIFIED]**. Decide when filling in the form, and say it in the privacy policy (§8).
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
  Maya's reply:
  <replyText>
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

## 7. What we do with reports (feedback loop)

The policy says "Developers should utilize user reports to inform content filtering and moderation".
- Each emailed report is triaged by hand. If it's a real miss, add a case to `docs/qa/pg13-prompts.md` and a unit test for `ReplySafety` (or a persona-line fix), and ship it in the next build.
- Keep a simple anonymised tally (category × verdict) in the release notes or a QA doc. Delete the emails after triage, or within 90 days at most (proposed; Ko to confirm). Never keep them with any other data about the person.

## 8. Privacy policy text (draft)

> **Reports.** You can report any of Maya's replies. A report contains the reply, (optionally) your message before it, the reason you chose, any note you add, and the app and model version. Reports are saved only on your phone. If you choose "Send to developer", your email app opens with the report text, and we receive it only if you send it. We use reports only to improve Maya's safety filters and delete them after review (within 90 days). You can delete saved reports at any time in Settings › Safety & reports; uninstalling the app also deletes them.

## 9. Acceptance criteria

Unit (JVM, `:chat`):
- [ ] `ReportStore` save → list → get → delete → deleteAll round-trips. Reports persist across store re-creation (process restart).
- [ ] The 200-report cap blocks saving with a typed error and never drops old reports.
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
- [ ] Every string is in `strings.xml`. Screens pass the existing a11y/lint checks; `./gradlew spotlessApply` is clean.

Store readiness:
- [ ] The Play listing description mentions "Report any reply from inside the app". A screenshot or video of the report sheet is ready in case review asks.
- [ ] The privacy policy includes §8. The Data safety answer has been decided (see §2).

## 10. Decisions for Ko

1. **Report email address**, which must match the Play contact email. *No default.*
2. **Retention of emailed reports:** proposed at most 90 days.
3. **Email-only send (v1)** vs. an optional direct HTTPS submit later. *Recommend email-only.* It keeps the app network-free apart from the model download.
