# EU AI Act Art. 50: output marking and AI disclosure spec (Persona, with Voice, Actions and QA)

> **NOT LEGAL ADVICE.** This is an engineering spec built from official EU pages fetched on 2026-10-30 between 13:50 and 13:54 MDT (UTC-6), plus the code on `main` at `7654683`. A lawyer decides what applies. Anything marked **[UNVERIFIED]** was not confirmed from an official source in this pass. All code references are `path:line` on `7654683`. This spec closes nothing on its own: STORE [OPEN-5](STORE.md#66-open-items-for-ko-lawyer-needed-unless-marked) stays open until a lawyer answers [§8](#8-questions-for-the-lawyer).

## 0. Summary

- **Role:** Ko is the **provider** of the app as an AI system (own name, placed on the EU market through Play). App users acting in a personal, non-professional capacity are not "deployers", so the deployer duties of Art. 50(4) and Section 2 of the Code of Practice most likely do not fall on anyone for normal use. See [§1.1](#11-provider-or-deployer).
- **50(1) disclosure** applies from **2 August 2026**, with no grace period. The app already has a persistent label (R1), periodic banners (R2/R3), an honesty filter (R4) and an onboarding notice. These match the techniques the Commission guidelines list for AI companions. Gaps: no French banner, and no spoken disclosure for voice use. See [§3](#3-art-501-disclosure-what-exists-and-the-gaps).
- **50(2) marking** applies from **2 August 2026** to a system placed on the market on or after that date. The 2 December 2026 grace in Art. 111(4) covers only systems already on the market before 2 August 2026, so **a new launch gets no grace**. See [§1.3](#13-dates).
- **Biggest open point:** the Code of Practice expects an imperceptible **watermark on free-form text longer than 200 tokens**, plus a detection means. Chat replies can reach 320 tokens (`chat/src/main/kotlin/com/kokannadian/companion/chat/llm/LlmEngine.kt:50`, used by `LocalLlmBackend.kt:16`). No watermark exists today. Whether an on-device companion must watermark its chat text, or can rely on another argument, is lawyer question Q1.
- **Recommended minimal plan** ([§6](#6-recommended-minimal-plan)): fix the cheap gaps now (mark AI text in report emails and the share fallback, French banner, a guard that TTS audio is never saved, an origin flag on model-written notes and reminders), document the "AI-generated: " prefix as the app's detection rule, and hold the expensive text watermark until the lawyer answers Q1. Do not launch in the EU before that answer.

## 1. The law

### 1.1 Provider or deployer

- **Provider** (Art. 3(3)): a person that "develops an AI system… or that has an AI system… developed and places it on the market or puts the AI system into service under its own name or trademark, whether for payment or free of charge" ([Service Desk, Art. 3](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-3), fetched 13:52 MDT).
- **Deployer** (Art. 3(4)): a person "using an AI system under its authority except where the AI system is used in the course of a personal non-professional activity" (same page).
- **Commission guidelines** (C(2026) 5054 final, Annex, points (10)–(11), [digital-strategy library page](https://digital-strategy.ec.europa.eu/en/library/guidelines-transparency-obligations-providers-and-deployers-ai-systems), PDF document 131215, fetched 13:51 MDT): a company that offers a chatbot app "under its own name or trademark to consumers" is the provider; providers outside the EU are covered when the output is used in the EU.
- **Reading for this app:** Ko builds the app and sells it under Ko's own name, so Ko is the provider for Art. 50(1) and 50(2). The upstream model (Qwen2.5-1.5B-Instruct, [MODELS.md](MODELS.md)) and Piper voices are components inside the app. Guidelines point (74) allows a provider to rely on marking done upstream; no upstream marking is known for the shipped GGUF or Piper voices **[UNVERIFIED]**.

### 1.2 Exemptions, open weights and on-device

- **Assistive editing:** 50(2) does not apply "to the extent the AI systems perform an assistive function for standard editing or do not substantially alter the input data provided by the deployer or the semantics thereof" ([Service Desk, Art. 50](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-50), fetched 13:50 MDT). A companion writes new replies, so chat replies do not fit. Guidelines (90)–(92) give examples that still need marking, including AI summaries and "Synthesis of realistic speech in a specific person's voice"; AAC tools and custom voices that only voice *human* input are exempt. Speaking the model's reply is not voicing human input.
- **Open source:** Art. 2(12) excludes AI systems "released under free and open-source licences", except where placed on the market or put into service as high-risk, Article 5 or Article 50 systems (paraphrase of the exception) ([Service Desk, Art. 2](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-2), fetched 13:52 MDT). Guidelines (23): open-source systems within Art. 50 "still need to ensure compliance". The app is paid and not released under a free licence anyway, so **open weights change nothing**.
- **On-device:** neither Art. 50 nor the guidelines exempt on-device generation. Two passages ease parts of the work: Code Sub-measure 1.1.1 relaxes secure key handling for signed metadata "where the deployment context does not permit the secure handling or provisioning of the key, for example in a local deployment scenario", and guidelines (76) say detection should be "ideally locally executable". **Whether on-device generation changes anything else is [UNVERIFIED]** and is lawyer question Q2.
- **Out of scope by type** (guidelines (68)): short sequences such as single words, captions and UI labels; source code; machine-to-machine output; closed-loop workflows.
- **Ephemeral real-time content** (guidelines (88)): "Real-time content generation that is ephemeral and consumed immediately, without being recorded, stored or disseminated further (e.g. in video games, virtual reality applications), may also be exempted when marking is not technically feasible and the persons exposed to the content are made aware that the content is AI-generated or manipulated (e.g. in-experience disclosure, session-level notifications)." Relevant to TTS audio ([§2](#2-where-marking-could-apply-in-the-app)). "Technically feasible" is an objective test, not tied to the provider's resources (guidelines (81)), though costs may be weighed (guidelines (85)).
- **AI agents** (guidelines (63)): 50(2) "may also apply to AI agents if the AI agent takes an action, the output of which is AI-generated or manipulated content perceptible by natural persons". Relevant to reminders and notes the model writes through tools.
- **SMEs:** the Code's preamble promises simplified compliance for SMEs and small mid-caps; the size of that relief for a solo developer is **[UNVERIFIED]** (Q4). Fines for Art. 50 breaches: up to EUR 15 000 000 or 3 % of worldwide turnover, and for SMEs "whichever thereof is lower" (Art. 99(4)(g) and 99(6), [Service Desk, Art. 99](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-99), fetched 13:54 MDT).

### 1.3 Dates

| Item | Date | Source |
|---|---|---|
| Art. 50 applies | **2 August 2026** | Art. 113: "It shall apply from 2 August 2026" ([Service Desk, Art. 113](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-113), fetched 13:52 MDT) |
| 50(2) grace for systems already on the market | **2 December 2026**, only for systems "placed on the market before 2 August 2026" | Art. 111(4), marked NEW ([Service Desk, Art. 111](https://ai-act-service-desk.ec.europa.eu/en/ai-act/article-111), fetched 13:52 MDT) |
| 50(1) for those same systems | 2 August 2026, no grace | Guidelines (153): partly interactive, partly generative systems get the transition "only with regard to the marking obligation… while compliance with the disclosure obligation… must be ensured as of 2 August 2026" |
| Outputs made before 2 August 2026 | No retroactive marking | Guidelines (154) |
| Code interoperability for detection | **2 February 2027** | Code Measure 3.4 |
| Digital Omnibus on AI | Regulation (EU) **2026/1744** of 8 July 2026, OJ L 24 July 2026 | [Publications Office record](https://op.europa.eu/en/publication-detail/-/publication/b459c07f-86fb-11f1-bf5e-01aa75ed71a1), fetched 13:52 MDT. Entry into force **27 July 2026** is derived (third day after publication per the text, read through a search extract, and the Service Desk's "consolidated version… as at 27 July 2026"); EUR-Lex itself was not readable **[UNVERIFIED wording]** |

**For this app:** it is not yet on the EU market, so a launch now must meet 50(1) **and** 50(2) from day one.

### 1.4 Code of Practice on transparency of AI-generated content

Source: [digital-strategy page](https://digital-strategy.ec.europa.eu/en/policies/code-practice-ai-generated-content) and the Code PDF (document 129555), fetched 13:51 MDT.

- **Status:** final, published 10 June 2026, after drafts of 17 December 2025 and 3 March 2026. Voluntary. The Commission found it adequate for Art. 50(2), (4) and (5) on 8 July 2026, with the AI Board's assessment on 9 July 2026. The page says adherence "does not constitute conclusive evidence of compliance". About 190 signatories by end of July 2026 (page figure). Section 1 is for providers, Section 2 for deployers.
- **Measure 1.1, layers:** at least two layers of machine-readable marking for audio, image, video and containerised text. Exception for this app's main output: "given that free-form text cannot transport metadata, a single-layer of marking as described in Sub-measure 1.1.2 is considered sufficient". The glossary gives "the text that is shown on a website or within a chat" as an example of free-form text.
- **Sub-measure 1.1.1, signed metadata:** for formats that support metadata; signed and time-stamped records, with the local-deployment key relief quoted in [§1.2](#12-exemptions-open-weights-and-on-device).
- **Sub-measure 1.1.2, watermark:** "an imperceptible watermark, with the exception of very short text. For free-form text longer than 200 tokens, watermarking still needs to be applied". Until techniques improve, "very short text" means "text shorter than 200 tokens". Detection for text watermarks may be limited to verified experts (Sub-measure 2.1.2).
- **Sub-measure 1.1.3, fingerprinting or logging:** optional; "direct logging may be appropriate for text content", not enough on its own, and must protect privacy.
- **Detection:** guidelines (69)–(70) require both marking and detectability; (75)–(77) require a means of detection, ideally local, and accept a provider's own detector until standards exist.
- **Standards:** the Code asks for established metadata standards (Measure 3.4) but **does not name C2PA or IPTC**; neither does the guidelines annex (text search of both PDFs, 0 hits). Any C2PA, IPTC, ID3 or RIFF choice below is an engineering suggestion, not a named requirement.
- **Visible labels** are complementary to, not a substitute for, machine-readable marking (guidelines (71)), and a mark the user cannot perceive does not satisfy 50(1) (guidelines (38)).

## 2. Where marking could apply in the app

| # | Surface | Code on `7654683` | AI output? | Marked today? | Likely 50(2) status |
|---|---|---|---|---|---|
| S1 | Chat reply bubbles | `app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt:174-180` renders `ReportableBubble`; `app/src/main/kotlin/com/kokannadian/companion/app/ui/theme/ChatBubble.kt:47`; replies come from `chat/src/main/kotlin/com/kokannadian/companion/chat/ChatController.kt:615` (after `AiHonesty.enforce`) | Yes, free-form text up to 320 tokens (`LlmEngine.kt:50`) | No machine-readable mark; visible R1 label in the header (`app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatHeader.kt:34`) | In scope. Stored as chat history, so the ephemeral exception (88) looks weak. Code expects a watermark above 200 tokens (Q1) |
| S2 | Push-to-talk overlay screen | `app/src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkActivity.kt:248` shows the reply; R1 label at `:242` | Yes | Visible label only | Same as S1 |
| S3 | Floating overlay bubble | `app/src/main/kotlin/com/kokannadian/companion/app/overlay/OverlayService.kt:336`, `:550` (string resources); `core/src/main/kotlin/com/kokannadian/companion/core/overlay/OverlayHooks.kt:107-112` | No model text found: only fixed strings reach `showBubble` (rg on `7654683`) | n/a | Out of scope as UI labels (68), as long as model text never reaches this bubble |
| S4 | TTS audio | `app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatVoiceBridge.kt:103` speaks the reply; `voice/src/main/kotlin/com/kokannadian/companion/voice/VoiceController.kt:215` `sayReply`; Piper streams PCM to an `AudioTrack` (`voice/src/main/kotlin/com/kokannadian/companion/voice/android/PiperTtsEngine.kt:20`, `:186` `MODE_STREAM`); system voice fallback `voice/src/main/kotlin/com/kokannadian/companion/voice/android/AndroidTtsEngine.kt:21` | Yes, synthetic audio | No | Audio is played and not saved: no file writes of audio in `voice/` (only voice-data downloads, `voice/src/main/kotlin/com/kokannadian/companion/voice/piper/VoiceDataDownloader.kt:73`). Candidate for the ephemeral exception (88) if marking is "not technically feasible" and users are made aware (Q3) |
| S5 | Copy to clipboard | `app/src/main/kotlin/com/kokannadian/companion/app/report/BubbleMenu.kt:15`; `app/src/main/kotlin/com/kokannadian/companion/app/report/ReportableBubble.kt:95` | Yes | **Yes:** visible "AI-generated: " prefix (`chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/ComplianceCopy.kt:105-107`; test `StoreComplianceTest.kt:467`) | Text leaves the app here. The prefix is human-readable and easy to strip; whether it counts as machine-readable marking is Q5 |
| S6 | Report email / share | Body built by `ReportEmail.compose` (`chat/src/main/kotlin/com/kokannadian/companion/chat/report/ReportEmail.kt:30`): "<app>'s reply:" heading and the reply at `:49`, model id at `:52`; sent by `app/src/main/kotlin/com/kokannadian/companion/app/report/ReportSender.kt:66` (email), `:73` (share chooser), `:94-96` (clipboard fallback, same body) | Yes, the reported reply | **Yes:** the reply starts with "AI-generated: " in the email, share and clipboard paths (`ReportEmail.kt:40`, `:49`, via `ComplianceCopy.markAiGenerated`, `ComplianceCopy.kt:107`); a general report with no reply gets no mark. Tests: `chat/src/test/kotlin/com/kokannadian/companion/chat/report/ReportEmailTest.kt:84`, `app/src/test/kotlin/com/kokannadian/companion/app/report/ReportSenderMarkingTest.kt:35`, `:43`, `:50` | C1 done: on `main` since #211 (`baa272e`). As with S5, the prefix is human-readable and easy to strip; whether it counts as machine-readable marking is Q5 |
| S7 | Reminder notifications | Text set from `reminder.text` in `actions/src/main/kotlin/com/kokannadian/companion/actions/reminders/AndroidReminderNotifier.kt:93` and shown at `:110`; the model writes the `text` argument of `set_reminder` (`core/src/main/kotlin/com/kokannadian/companion/core/tools/CompanionTool.kt:88`; example `chat/src/main/kotlin/com/kokannadian/companion/chat/llm/ToolCallParser.kt:10`) | Sometimes: often a near copy of the user's words | Yes, E1 label (#196) | Probably short sequences (68) or input not substantially altered (50(2) exception); agent outputs (63) argue the other way. Q6 |
| S8 | Notes | `create_note` (`core/src/main/kotlin/com/kokannadian/companion/core/tools/CompanionTool.kt:92`); list at `app/src/main/kotlin/com/kokannadian/companion/app/lists/RemindersNotesScreen.kt` | Yes, model-written, stored | Yes, E1 label (#196) | As S7, but notes can be longer and are stored. Q6 |
| S9 | Overlay status notification | `app/src/main/kotlin/com/kokannadian/companion/app/overlay/OverlayService.kt:919-930`, `app/src/main/kotlin/com/kokannadian/companion/app/overlay/OverlayLauncher.kt:246-247` | No (string resources) | n/a | Out of scope (68) |

Not checked in this pass: whether any other surface (widgets, Android share targets, backups of chat history) carries model text **[UNVERIFIED]**.

## 3. Art. 50(1) disclosure: what exists and the gaps

What the guidelines expect for this kind of app (points (36)–(40)): a clear notice at first interaction; persistent badges and text notices are examples; for voice, "explicit spoken statements at the beginning of the interaction" with periodic reminders, and sounds alone are not enough; terms of use, documentation, generic "assistant" names and invisible marks are not enough on their own; periodic reminders are likely needed for users "forming emotional attachments or dependencies (e.g. AI companions)"; and the system must say what it is when asked. 50(5) adds "clear and distinguishable manner" and accessibility.

| Need | In the app | Code | Assessment |
|---|---|---|---|
| Notice at first interaction | Onboarding line "Your companion is an AI, not a person…" and onboarding AI notice | `chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/ComplianceCopy.kt:48-55`; `app/src/main/kotlin/com/kokannadian/companion/app/onboarding/OnboardingContent.kt:186` | Meets the example |
| Persistent badge | R1 "AI companion · not a human", cannot be turned off; also on push-to-talk | `ComplianceCopy.kt:9`; `app/src/main/kotlin/com/kokannadian/companion/app/companion/AiDisclosure.kt:30`, `:55`; `PushToTalkActivity.kt:242` | Meets the example |
| Periodic reminder | R2 at session start, R3 every 2 h 45 min | `ComplianceCopy.kt:12-13`, `:29`; `chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AiNoticeSchedule.kt:23-24`; `app/src/main/kotlin/com/kokannadian/companion/app/chat/ChatSession.kt:296`, `:299`; card `app/src/main/kotlin/com/kokannadian/companion/app/safety/SafetyCards.kt:48` | Meets the example. Whether 2 h 45 min is often enough is a judgement call (Q7) |
| Honest answer when asked | R4 filter replaces a denial with `HONEST_ANSWER` (English and French) | `chat/src/main/kotlin/com/kokannadian/companion/chat/compliance/AiHonesty.kt:10-14`; `ChatController.kt:615` | Meets the example |
| Language | **Gap:** no French `AI_NOTICE_BANNER`; the banner is English on every device | `ComplianceCopy.kt:26-29` | Fix before an EU launch with French copy (needs the native-speaker review of STORE OPEN-9). Draft for that review: [fr/AI-BANNER-DRAFT.md](fr/AI-BANNER-DRAFT.md) |
| Voice use | **Gap:** no spoken disclosure; voice users who are not looking at the screen only see the visual label | `ChatVoiceBridge.kt:103` speaks replies only | Add a short spoken line at the first spoken reply of a session (option D2 below), or confirm with the lawyer that the visual label is enough |
| Accessibility (50(5)) | R1 has a content description | `AiDisclosure.kt:60` | Banner and label screen-reader behaviour not tested in this pass **[UNVERIFIED]** |

## 4. Options per surface

Effort: **S** about a day, **M** a few days, **L** a week or more (rough guesses, not measured).

| Option | Surfaces | What | Effort | Trade-offs |
|---|---|---|---|---|
| A1 Keep visible labels | S1, S2 | R1–R3 as today | none | Covers 50(1). Not machine-readable, so not 50(2) by itself (guidelines (38), (71)) |
| A2 Reply cap under 200 tokens | S1, S2 | Lower `maxTokens` from 320 to under 200 so every reply is "very short text" under the Code | S | Cheap, but changes the product, relies on a threshold the Code expects to fall, and does not by itself give a machine-readable mark; a lawyer must confirm the argument (Q1) |
| A3 Text watermark in sampling | S1, S2, S5, S6 | Bias token choice with a keyed pattern in the native sampler (llama.cpp bridge), plus a detector | L | The technique the Code expects for text over 200 tokens. Risks reply quality on a 1.5B model, needs a key on device (Code 1.1.1 local relief applies to signing, not obviously to watermark keys), and needs a published or expert-only detector. No library choice was evaluated **[UNVERIFIED]** |
| A4 Local logging / fingerprint | S1 | Keep hashes of replies on the phone | M | Optional in the Code and "not sufficient" alone; no one outside the phone could use it for detection, and it adds stored data to explain in PRIVACY |
| B1 Keep "AI-generated: " prefix on copy | S5 | As today | none | Visible and simple; easy to delete after pasting |
| B2 Clipboard description extras | S5 | Add a flag in the clip's description extras as well as the prefix | S | Machine-readable inside Android while the clip lives; most apps drop it on paste. API behaviour not checked in this pass **[UNVERIFIED]** |
| C1 Prefix report text | S6 | Wrap the reply in `ComplianceCopy.markAiGenerated` in `ReportEmail.kt:41`, and use the same body for the share and clipboard fallback (`ReportSender.kt:95-96`) | S | Closes the R18 "Partly" row; changes the email body tested by report tests |
| D1 No saved audio, rely on (88) | S4 | Add a guard and a test that `voice/` never writes PCM or audio files | S | Cheapest; depends on the lawyer accepting (88) and that marking live audio is "not technically feasible" (Q3) |
| D2 Spoken disclosure | S4, §3 | Speak one short line (for example "Just so you know, this is an AI voice.") before the first spoken reply of a session | S–M | Meets the guidelines' auditory example; one more utterance per session; needs French copy |
| D3 Audio watermark | S4 | Add an imperceptible watermark to PCM before `AudioTrack.write` (`PiperTtsEngine.kt:160`) | L | Strongest for audio; adds latency and native work on both engines (the system voice in `AndroidTtsEngine` gives no PCM access, so that path could not be marked) **[UNVERIFIED]** |
| D4 File metadata if audio is ever saved | future | If an export is added: signed metadata (C2PA manifest, or ID3/RIFF INFO tags) plus a watermark | M | Not needed today; a rule for any future "save voice" feature |
| E1 Origin flag | S7, S8 | Store `aiWritten = true` on reminders and notes created by a tool call the chat model emitted (only model tool-call items are labelled; items the user types or IntentParser builds get none: `CallOrigin.MODEL` at `chat/src/main/kotlin/com/kokannadian/companion/chat/ChatController.kt:770`, `CallOrigin.USER` at `:733` and `app/src/main/kotlin/com/kokannadian/companion/app/lists/RemindersNotesViewModel.kt:181`, `:225`; stored as `aiWritten = origin == CallOrigin.MODEL` in `actions/src/main/kotlin/com/kokannadian/companion/actions/tools/SetReminderTool.kt:237`, `actions/src/main/kotlin/com/kokannadian/companion/actions/tools/CreateNoteTool.kt:61`, `actions/src/main/kotlin/com/kokannadian/companion/actions/tools/EditReminderTool.kt:202`), and show a small "written by" label in the list. On main since #196 (0c6e261) | S–M | Machine-readable inside the app, visible to the user; data migration in Actions |
| E2 Prefix notes on share | S8 | If notes are ever shared or copied, apply `markAiGenerated` | S | Only matters once note sharing exists |

## 5. Detection means

Guidelines (69)–(70) and (75)–(77) require a way to detect marked output, not only the mark. For the prefix (B1, C1), the detection rule is the literal string `AI-generated: ` at the start of the text (`ComplianceCopy.kt:105`); publish that rule in a public doc page. If A3 or D3 is built, a detector (local tool or expert-only access, Code Sub-measure 2.1.2) is part of the job, and the Code asks for interoperability by 2 February 2027.

## 6. Recommended minimal plan

My suggestion, not legal advice. Order matters: cheap fixes first, the costly watermark only after the lawyer answers.

1. **Now (before any EU launch, all S):** C1 (prefix report text), D1 (no saved audio, with a test), French `AI_NOTICE_BANNER` after native review (draft: [fr/AI-BANNER-DRAFT.md](fr/AI-BANNER-DRAFT.md)), and the public detection note in [§5](#5-detection-means). Update STORE R18 to point here.
2. **Next (S–M):** D2 spoken disclosure for voice use. E1 origin flag for notes and reminders: done (#196).
3. **After the lawyer (Q1, Q3):** choose between A2 (reply cap), A3 (text watermark) or signing the Code and following it fully. If audio is ever saved, apply D4.
4. **Launch rule:** no EU listing until steps 1 and 3 are settled, because a new app gets no 50(2) grace.

## 7. Owner rows

| Owner | Work | Files |
|---|---|---|
| Persona | C1; French banner; keep R1–R4; detection note; STORE R18/OPEN-5 update | `chat/.../report/ReportEmail.kt:41`, `app/.../report/ReportSender.kt:95-96`, `chat/.../compliance/ComplianceCopy.kt:26-29`, [STORE.md](STORE.md) |
| Voice | D1 guard; D2 spoken line; later D3 or D4 if chosen | `voice/.../android/PiperTtsEngine.kt`, `voice/.../VoiceController.kt:215`, `app/.../chat/ChatVoiceBridge.kt:103` |
| Actions | E1 origin flag and label for AI-generated reminders and notes only, not every item made in the chat. **On `main` with #196:** `CallOrigin` (MODEL, USER) is a required argument of `ToolRegistry.dispatch` (no default), passed through to the tools. The chat sets it where the call is produced: MODEL only when the chat model emitted the tool call, USER when the deterministic intent parser or a fixed-phrase rule built it from the user's own words ("remind me in 30 minutes to call mom"). The Reminders & Notes screen passes USER. An approval-gated call keeps its producer's origin: it is stored with the pending card and used on Allow, after a permission step, and on "ask again" after the card expires. `set_reminder` and `create_note` store `aiWritten = (origin == MODEL)` as `ai_written` (missing in older files = false). A user edit in the app clears it, the model's own edit sets it, and snooze and the next repeat keep it. When it is true, the list shows "Written by %1$s (AI)" (the active companion's name) under the item, and screen readers hear "Written by %1$s, your AI companion". The reminder notification gets "%1$s · AI companion" as its subText. The notifier reads the saved name itself (`CompanionNameMirror`, kept in step with the saved selection), because reminders usually fire in a fresh process with no chat session. With nothing saved it uses the nameless fallback, never the roster's default companion. The subText is at most 39 characters (24-character names); we never cut it, so check the system's header ellipsis on a narrow phone in QA. If the name is blank, the fallbacks are "Written by your AI companion" (label and screen reader) and "AI companion" (subText). This is Persona's final English (`AiWrittenCopy`; resources `actions_ai_written_label`, `_a11y`, `_subtext`, each with a `_no_name` version). French: Store's draft from [fr/AI-BANNER-DRAFT §3.3](fr/AI-BANNER-DRAFT.md#33-e1-strings-on-main-196-french-still-pending-native-review-d2-planned) (#195) is in `actions/src/main/res/values-fr/strings.xml` and **NEEDS NATIVE REVIEW**. Tu vs vous and compagnon vs compagne are still open, and the code has no variants for either | `chat/.../ChatController.kt`, `actions/.../reminders/AndroidReminderNotifier.kt`, `app/.../lists/RemindersNotesScreen.kt`, `core/.../tools/CallOrigin.kt`, `SetReminderTool`, `CreateNoteTool`, `EditReminderTool` |
| Persona (engine) | A2 or A3 once decided | `chat/.../llm/LlmEngine.kt:50`, `chat/.../llm/LocalLlmBackend.kt:16`, native sampler |
| QA tests | Report email starts the reply with `AI-generated: `; share fallback marked; no audio file writes under `voice/`; French banner present; spoken disclosure fires once per session; origin flag set by tool calls; keep `StoreComplianceTest.kt:467` | `chat/src/test/...`, `app/src/test/...`, `voice/src/test/...` |

## 8. Questions for the lawyer

These are also listed in [COUNTRY-LAUNCH-BRIEF §5](COUNTRY-LAUNCH-BRIEF.md#5-questions-for-the-lawyer).

1. **Q1, chat text:** must an on-device companion watermark free-form replies over 200 tokens, as the Code expects, or is a visible label plus the copy prefix enough? Would capping replies under 200 tokens be an acceptable answer?
2. **Q2, on-device:** does running fully on the phone change any 50(2) duty, beyond the key-handling and local-detection points?
3. **Q3, TTS audio:** does live, unsaved TTS fit the ephemeral exception in guidelines (88), given the visible label and banners? Is an audio watermark "technically feasible" in the objective sense of (81)?
4. **Q4, SME relief and the Code:** should Ko sign the Code of Practice, and what simplified measures apply to a solo developer?
5. **Q5, the prefix:** does the "AI-generated: " text prefix on copied or shared text count as machine-readable marking, or only as a label?
6. **Q6, tool outputs:** do model-written reminder and note text count as marked-content outputs (guidelines (63)), or as short sequences or unaltered user input?
7. **Q7, disclosure rhythm:** are the session-start banner, the 2 h 45 min reminder and the persistent label enough for an AI companion under guidelines (40), and is a spoken line needed for voice use?

Language questions from the French banner draft ([fr/AI-BANNER-DRAFT §6](fr/AI-BANNER-DRAFT.md#6-open-questions)) are in [COUNTRY-LAUNCH-BRIEF §5](COUNTRY-LAUNCH-BRIEF.md#5-questions-for-the-lawyer), not repeated here: Q12 (does an English-only banner and prefix meet 50(5) for French-speaking users), Q13 (Quebec's Charter of the French language and France's loi n° 94-665) and Q14 (an English spoken disclosure for French users).

## 9. What this pass could not verify

- EUR-Lex returned an empty bot-check page; Art. 50, 3, 2, 99, 111 and 113 were read on the Commission's Service Desk ("based on the EUR-Lex consolidated version… as at 27 July 2026"), and the Omnibus on the Publications Office.
- Omnibus entry-into-force date: derived, not read on EUR-Lex.
- No official text was found that addresses on-device generation directly.
- C2PA and IPTC are not named in the Code or guidelines; any standard choice here is a suggestion.
- No upstream watermark known for the Qwen GGUF or Piper voices.
- Clipboard extras behaviour (B2), audio watermark feasibility on the system voice (D3), screen-reader behaviour of the banner, and other surfaces such as backups were not checked.
- Signatory count and dates on the Code page are the page's own figures.
