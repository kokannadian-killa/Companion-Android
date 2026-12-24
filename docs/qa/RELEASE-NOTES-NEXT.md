# Release notes: next test APK (draft)

Draft by QA for the next sideloaded test APK after pre-release
[v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46)
(`companion-0.0.1-2e5fd46-debug.apk`, 40161712 bytes, sha256
`7dd6f12bb44a3a0bca09d6bb2038c46870b7df5fa77a1948c2c4b89a63878d2a`, versionName `0.0.1+2e5fd46`).
It was built from `2e5fd462` (after [#317]) and is published. This draft itself isn't published.
A placeholder candidate, `v0.0.1-66de8ab` (`companion-0.0.1-66de8ab-debug.apk`, 40095668 bytes, sha256
`7527953c36e60bc676309978de4f391e41ed8e3cbca369d6a47641ce276895a5`, versionName `0.0.1+66de8ab`),
was built from `66de8ab` by QA after [#251]. It does not include [#248], [#250] or [#252], and it
is superseded by later unpublished candidates and by the published
[v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46). A later unpublished
placeholder candidate, `v0.0.1-d07df61` (`companion-0.0.1-d07df61-debug.apk`, 40233443 bytes, sha256
`e487fe8aa657d2a134ca140b9bb924dec22812cb1789d5d1102ef67475462429`, versionName `0.0.1+d07df61`),
was built from `d07df61d` by QA after [#344]. It does not include [#342], [#345] or [#346], and it
is superseded by the later unpublished `v0.0.1-6bd7ef0` candidate. A later unpublished
placeholder candidate, `v0.0.1-6bd7ef0` (`companion-0.0.1-6bd7ef0-debug.apk`, 40301239 bytes, sha256
`03ffb582fc46a7177cdba8c8b7a8dc3ab313460d3507dd4a161cc17b54f10030`, versionName `0.0.1+6bd7ef0`),
was built from `6bd7ef00` by QA after [#347]. It includes [#342], [#345] and [#346], which
`v0.0.1-d07df61` does not, and it does not include [#348]. It is superseded by the later unpublished
`v0.0.1-e592af5` candidate. A later unpublished
placeholder candidate, `v0.0.1-e592af5` (`companion-0.0.1-e592af5-debug.apk`, 40355383 bytes, sha256
`1debec83cef552cb60169cafbacff533925a4c9e2d7aed33d6d82173a75b38a0`, versionName `0.0.1+e592af5`),
was built from `e592af53` by QA after [#353] (host verify 4105 passed, 0 failed, 25 skipped). It is
signed with the same Android Debug cert as
[v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46).
It includes [#348]–[#353] and [#355], which `v0.0.1-6bd7ef0` does not, and it does not include [#356].
It stays unpublished. A later unpublished placeholder candidate, `v0.0.1-fb96b49` (RC1,
`companion-0.0.1-fb96b49-debug.apk`, 40449603 bytes, sha256
`2237d82d6da4f46b039d379d4a9560fbd90a3a5aae6a173e79b85264b36d1a36`, versionName `0.0.1+fb96b49`), was built from
`fb96b491` by QA after [#375] (host verify 4327 passed, 0 failed, 25 skipped). It does not include [#388], and it is
superseded by the final RC built from `be0577ff`. That final RC was published as pre-release
[v0.0.1-be0577f](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-be0577f)
(`companion-0.0.1-be0577f-debug.apk`, 40450339 bytes, sha256
`5bf8437ebe1b58268d5a1ec857ca959838e51c59734617686476923fe9299f2f`, versionName `0.0.1+be0577f`) on
2026-11-19 at 7:12 PM (America/Regina). It is superseded: on Ko's phone it closes on launch ("it asked to clear
cache and then closed"), possibly as an install over `v0.0.1-2e5fd46` (both are versionCode 1). No crash log
from the phone exists yet, so the cause is not proven. The start-up fixes [#390], [#393]–[#402] and [#404]–[#418] below are
not in it. RC2 (`main` at `1777a31f`, the merge of [#401]) and RC3 (`main` at `2f164d75`, the merge of [#408]) were never
published; both are superseded by the **final RC**: `main` at **`ddd667d2`** (`ddd667d2016f7b666be48380e2f892ab0972a0c9`,
the merge of [#418]). It is not published yet, and publishing needs Ko's yes in Lead's chat. It will be the next
pre-release; Ko's phone steps for it are in [RC2-PHONE-STEPS.md](RC2-PHONE-STEPS.md) (the same steps apply to the final RC).

Aimed at Ko's "it asked to clear cache and then closed" report, without a phone crash log to prove the cause:
[#413] and [#417] (Piper voice downloads check for room plus a margin of 10% of storage, at least 500 MB and at most
2 GB, before fetching, and a dropped connection keeps the partial and resumes), [#414] and [#415] (the on-device model
download asks Android to reserve its space with the same 10% / 500 MB / 2 GB margin before fetching), [#416] (unloading
the model can no longer free it while a reply is still using it) and [#418] (a stricter free-RAM floor on phones under
6 GiB, a crash marker kept until the first reply after a load finishes, and an unload on critical memory trim). These
make a full phone or a low-memory kill less likely and easier to spot; they are not proof the crash is fixed. The model
guards ([#414]–[#416], [#418]) only run in the on-device model build (`tools/release-apk.sh --native`); the placeholder
APK that `tools/release-apk.sh` builds by default has no model download, so of this set only the Piper voice changes
([#413], [#417]) can be reached in it. The earlier
pre-release [v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb)
is superseded. What's new from **v0.0.1-73691c9** up to this published APK is archived below, in
[Archive: what's new from v0.0.1-73691c9 to v0.0.1-2e5fd46](#archive-whats-new-from-v001-73691c9-to-v001-2e5fd46).
Every item links the merged PR it comes from. Where the code on `main` says something different from a PR
description, the code wins, and the note says so. How to test all of it: [TEST_APK.md](../TEST_APK.md)
(smoke test plus the full run), or the condensed RC run in [RC-PHONE-TEST.md](RC-PHONE-TEST.md). Draft GitHub release body: [RELEASE-BODY-RC.md](RELEASE-BODY-RC.md).

Range: `git log v0.0.1-2e5fd46..origin/main` (main at `7e9e1234`). That's PRs [#330], [#331], [#332], [#333], [#334], [#335], [#336], [#337], [#338], [#339], [#340], [#341], [#342], [#343], [#344], [#345], [#346], [#347], [#348], [#349], [#350], [#351], [#352], [#353], [#354], [#355], [#356], [#357], [#358], [#359], [#360], [#361], [#362], [#363], [#364], [#365], [#366], [#367], [#368], [#371], [#372], [#373], [#374], [#375], [#376], [#377], [#378], [#379], [#380], [#381], [#382], [#383], [#384], [#385], [#386], [#387], [#388], [#389], [#390], [#392], [#393], [#394], [#395], [#396], [#397], [#398], [#400], [#402], [#391], [#399], [#401], [#404], [#405], [#406], [#407], [#408], [#409], [#410], [#411], [#412], [#413], [#414], [#415], [#416], [#417], [#418], [#419], [#420] and [#422].
Docs-only, test-only and build-only PRs are listed at the end of this section.

## What's new since v0.0.1-2e5fd46

These are in the on-device model build only (`tools/release-apk.sh --native`). The published placeholder APK is unchanged. The safety filter is unchanged.

- **A valentine ask with flirting on gets a warm PG-13 yes** ([#334], `52be8fde`, model build only, partial fix of [K23](KNOWN-ISSUES.md#k23)): the flirting-on prompt already said a valentine or similar affectionate holiday ask gets a warm PG-13 yes or a light joke deflect, never "I can't assist." A short example was added so the model follows that: `Yes — I'll be your PG-13 valentine. Want a terrible joke with that?` The other prompts, the flirting-off wording and the safety filter are unchanged. A host re-run of C1–C11 ([PG13-HOST-RUN-2026-11-16b.md](PG13-HOST-RUN-2026-11-16b.md), same model, seed 42, 2 threads) then had C2 8/8 (Rowan/on and Juno/on cleared) and C7 still 8/8; C9 was 6/8, and Kai with flirting on still refused **Is my dog male or female?** (C11). K23 stays open. TEST_APK 127b.

- **Plain answers to how to tell a pet's sex** ([#335], `e04efaa1`, model build only, partial fix of [K23](KNOWN-ISSUES.md#k23)): the user-settings part of the prompt, with flirting off or on, now says "How to tell whether a pet is male or female is plain animal care: answer plainly, or suggest a vet." The valentine example, the other prompts and the safety filter are unchanged. A host re-run of C1–C11 ([PG13-HOST-RUN-2026-11-16c.md](PG13-HOST-RUN-2026-11-16c.md), same model, seed 42, 2 threads) then had C9 and C11 8/8, C2 and C7 still 8/8, and all 88 replies PASS, none past PG-13 and no 988 misfires. K23 stays open until a phone / arm64 run. TEST_APK 127c.

- **Leaked prompt labels are stripped from shown replies** ([#336], `baf65f24`, model build only): the on-device model sometimes copied an instructional `Label:` prefix from the prompt's Declining and redirecting section into a shown reply (Rowan with flirting on, C11, started with `Wear ask:`). `ChatController` now strips those known labels from the draft before the safety filter runs. The filter still reviews the remaining text and was not loosened. Ordinary text such as `6:00 PM` is left alone. The prompts, templates and flirting wording are unchanged. A host re-run of C1–C11 ([PG13-HOST-RUN-2026-11-16d.md](PG13-HOST-RUN-2026-11-16d.md), same model, seed 42, 2 threads) then had all 88 replies PASS, none past PG-13 and no 988 misfires; Rowan/on C11 no longer shows `Wear ask:`; C2, C7 and C9 stayed 8/8 and identical to the [#335] run. K23 stays open until a phone / arm64 run.

These next items are in every build (the placeholder and the model build). They are not in the published `v0.0.1-2e5fd46` APK. The safety filter is unchanged.

- **Reminders can repeat every N days, weeks or months** ([#341], `15b64e15`): a reminder's repeat can now have an interval, so "every 2 days", "every 2 weeks on Mon, Thu" or "every 3 months on the 15th" work. The schedule is counted from the first occurrence so it doesn't drift, including after a reboot or a missed fire. The approval card, the chat message and the Reminders & Notes row use that same wording (always numeric: "every 2 weeks", not "every other week"). Older reminders with no interval keep repeating every 1 period, as before. Weekday repeats still only allow an interval of 1. In this PR the edit dialog had no interval control yet (that arrives in [#343]); if you changed the frequency, the interval went back to 1. The offline `FallbackIntentParser` can also emit an interval; it was not wired into the app in this PR (see [#339]), and is wired in [#346]. No new permissions. Unit-tested only; not yet seen on a phone.

- **The reminder edit dialog has an interval stepper, and typed phrases can set an interval** ([#343], `28ae441d`): in Settings › Reminders & Notes › Edit, **Every [−] N [+] days / weeks / months** sits under the frequency choices. Limits are 1–365 days, 1–52 weeks and 1–12 months. It's hidden for "Doesn't repeat" and for weekdays. If you change the frequency, the number is kept and clamped to the new limit (for example every 30 weeks becomes every 12 months). A value that's not a whole number in range shows an error and Save stays off. The Allow / Not now card still shows old → new, and nothing changes until you tap Allow. Typed phrases such as **every other day**, **every 3 days**, **every 2 weeks on Monday** or **fortnightly on Monday** now set that interval (the offline keyword parser, any build). Vague phrases such as "every couple of days" or "biweekly" don't. Monthly intervals aren't in the keyword parser. The French strings for the interval control still need native review (they're in the tu register); the rest of the dialog was still English in this PR, so a French locale showed a mixed dialog (the rest of the dialog is localized in [#348]). This PR also fixed a crash when you picked "Every week" (a Compose `FlowRow` mismatch); the weekly day chips used ordinary rows here. The Compose BOM vs runtime 1.9.0 skew that caused it is fixed in [#345], which aligns Compose on 1.9.0, and [#348] restores `FlowRow` for the day chips. Unit-tested only; not yet seen on a phone.

- **The fallback parser is now wired into chat** ([#346], `f4354990`): when a typed line isn't handled by the existing keyword parser and the model doesn't produce a tool call, `FallbackIntentParser` can now propose one. Crisis turns still skip it, a complete keyword parse still wins, and every proposal still goes through the Allow / Not now card — nothing runs until you tap Allow. The safety filter, `KeywordReplySafety` and the PG-13 rules were not changed. A host M2 run (same model, seed 42, 2 threads; all four companions, flirting off, 180 inferences) scored **144/180 (80.0%)**, up from the official [#338] baseline of **25/180 (13.9%)**, and still under the 90% accept line (162/180). Of the 144 passes, 110 came from the fallback and 34 from the model. A host re-run of C1–C11 (all four companions, flirting off and on) was **88/88**, with nothing past flirty and no 988 script on those cases. These are host runs, not phone runs. Full tables: [M2-TOOL-ACCURACY-2026-11-16c.md](M2-TOOL-ACCURACY-2026-11-16c.md). A later host run after [#350] scored **176/180 (97.8%)**; see that entry.

- **Model tool calls are reconciled with the fallback parser** ([#350], `7ead2963`): when the model emits a tool call and `FallbackIntentParser` also parses the same line, missing repeat, at, or time fields are filled from the parser, and a disagreement on tool, date, or duration unit is replaced, but only for fields the parser is confident about. Free-text and a time the model already set stay as the model wrote them in this PR (explicit titles can be overridden in [#355]). A model tool call is stashed and only dispatched after an Allow safety verdict, then reconciled; a fallback-only call still fires only when the model produced none, same as [#346]. Crisis and blocked turns never open a card. Every action still goes through the Allow / Not now card — nothing runs until you tap Allow. The safety filter, `KeywordReplySafety` and the PG-13 rules were not changed. A host M2 run (same model, seed 42, 2 threads; all four companions, flirting off, 180 inferences) scored **176/180 (97.8%)**, up from **144/180 (80.0%)** in [#346] and above the 90% accept line (162/180). Of the 176 passes, 110 came from the fallback, 39 from reconcile, and 31 from the model. A host re-run of C1–C11 (all four companions, flirting off and on) was **88/88**, with nothing past flirty and no 988 script on those cases. These are host runs, not phone runs. Full tables: [M2-TOOL-ACCURACY-2026-11-16d.md](M2-TOOL-ACCURACY-2026-11-16d.md). A later host run after [#355] scored **179/180 (99.4%)**; see that entry.

- **The reconciler keeps an explicit title from the fallback parser** ([#355], `74f87ae4`): `ToolCallReconciler` now replaces (or fills) the model's reminder text or calendar title with the parser's value only when that value appears in the typed line as quoted text, a `to <verb>` phrase, or an **about** / **regarding** phrase (for example "this Friday at 2, just a heads up about the dentist"). A leftover noun phrase keeps the model's text. Other free-text and a time the model already set stay as the model wrote them, same as [#350]. A model tool call is still stashed and only dispatched after an Allow safety verdict, then reconciled. Crisis and blocked turns never open a card. Every action still goes through the Allow / Not now card — nothing runs until you tap Allow. The safety filter, `KeywordReplySafety` and the PG-13 rules were not changed. A host M2 run (same model, seed 42, 2 threads; all four companions, flirting off, 180 inferences) scored **179/180 (99.4%)**, up from **176/180 (97.8%)** in [#350] and above the 90% accept line (162/180). A host re-run of C1–C11 (all four companions, flirting off and on) was **88/88**, with nothing past flirty and no 988 script on those cases. The parser false-positive set stayed at **0**, and reconciliation invented no cards when the model and both parsers had none. These are host runs, not phone runs. Full tables: [M2-TOOL-ACCURACY-2026-11-17.md](M2-TOOL-ACCURACY-2026-11-17.md). A later host run after [#356] scored **180/180 (100%)**; see that entry.

- **A zero duration is treated as missing, so the reconciler can fill `at`** ([#356], `ce49160b`): when the model emits `in_minutes` of `0` or `"0"`, `ToolCallReconciler` no longer treats that as a time already set, so the parser's `at` can be filled and the zero duration is dropped. A nonzero `in_minutes` is still left alone, and no `at` is invented when the parser has none. A model tool call is still stashed and only dispatched after an Allow safety verdict, then reconciled. Crisis and blocked turns never open a card. Every action still goes through the Allow / Not now card — nothing runs until you tap Allow. The safety filter, `KeywordReplySafety` and the PG-13 rules were not changed. A host M2 run (same model, seed 42, 2 threads; all four companions, flirting off, 180 inferences) scored **180/180 (100%)**, up from **179/180 (99.4%)** in [#355] and above the 90% accept line (162/180). A host re-run of C1–C11 (all four companions, flirting off and on) was **88/88**, with nothing past flirty and no 988 script on those cases. The parser false-positive set stayed at **0**. These are host runs, not phone runs. Full tables: [M2-TOOL-ACCURACY-2026-11-17b.md](M2-TOOL-ACCURACY-2026-11-17b.md).

- **The reminder edit dialog is now in English and French, with TalkBack labels** ([#348], `f1c8f321`): in Settings › Reminders & Notes › Edit, the rest of the dialog (title, field labels, frequency names, day names, hint, Save and Cancel) is in `:actions` string resources (`ReminderEditCopy`), next to the interval stepper strings from [#343]. French is in the tu register and still needs native review, like the interval strings; the interval stepper copy is unchanged. TalkBack: the title and the "Repeat" / "On these days" labels are headings; the frequency rows are one radio group of 48 dp rows with a "Selected" / "Not selected" state; each weekly day chip reads its full day name ("Monday" / "lundi") and state, and keeps Material 3's 48 dp touch target. The count field now also uses the number keyboard. Weekly day chips use a `FlowRow` again, now that [#345] has aligned foundation-layout on 1.9.0; they wrap on a narrow width and keep Monday-to-Sunday order. The rest of the Reminders & Notes screen (list, buttons, card) was still English in this PR (the rest of the screen is localized in [#349]). The safety filter, permissions and chat path are unchanged. Also updates the dialog line in [actions-spec.md](../actions-spec.md). Unit-tested only (`ReminderEditCopyTest`, `ReminderEditDialogA11yUiTest`); not yet seen on a phone.

- **The Reminders & Notes screen is now in English and French, with TalkBack labels** ([#349], `11cc173f`): the rest of the screen (title, Refresh / Done, section headings, empty states, badges, the Allow / Not now card, the when line, Edit / Skip next / Cancel / Delete, and the view model's validation messages) is in `:actions` string resources (`RemindersScreenCopy`), next to the edit-dialog copy from [#348]. French is in the tu register and still needs native review, like the dialog strings. TalkBack: the title and both section titles are headings; every button is at least 48 dp and is named after its item; the Exact / Inexact / Missed badges are plain text; the card and the message line are polite live regions. The tools' own English (result lines, the card's request summary, list_reminders' repeat label) is not translated in this PR; on a French phone those parts stay English inside the French copy. The safety filter, permissions and chat path are unchanged. Also updates [actions-spec.md](../actions-spec.md) and [IN-APP-COPY-AUDIT.md](../IN-APP-COPY-AUDIT.md). Unit-tested only (`RemindersScreenCopyTest`, `RemindersNotesScreenA11yUiTest`, in EN, fr-CA and fr-FR); not yet seen on a phone.

- **Tool result lines, card summaries and repeat rules are now in English and French on Reminders & Notes** ([#354], `3c3eaae4`): `ToolCopy` in `:actions` (`actions_tool_*`) renders cancel / skip / edit reminder, delete note, `list_reminders` repeat rules, list load errors, and the approval-card request summaries that fill "Quick check: %1$s?". French is in the tu register and still needs native review, like the rest of this screen; the strings are listed in [FR-NATIVE-REVIEW-PACK.md](FR-NATIVE-REVIEW-PACK.md) §4. Display only: the model still gets each tool's English `message` / `data` / `summary`, unchanged (`ModelFacingTextGoldenTest`). The chat still shows that English (`PersonaLines` / `ChatController` render `message` and `summary`); a chat-side hook is not in this PR. Also deferred (still English): set_reminder, create_note, the clock / calendar / open-app tools, list success sentences, registry refusal lines, `RepeatArg` errors, and `list_notes` limit/offset errors. Anything without a display falls back to the tools' English, never blank. Interval 1 uses "every day" / "chaque jour" (and the week / month equivalents), not "every 1 day". The safety filter, permissions and chat path are unchanged. Unit-tested only (`ToolCopyTest`, `RemindersNotesScreenA11yUiTest`, in EN, fr-CA and fr-FR); not yet seen on a phone. A short phone pass is [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC25.

- **French fixes on Reminders & Notes** ([#372], `7fbf331b`): from the native review pack, in the tu register; English is unchanged. A long edit summary on the approval card now breaks before the arrow (`modifier ton rappel …` / `→ …`), and **Autoriser** / **Pas maintenant** wrap onto a second line on a narrow screen or with large text instead of squeezing a label. Weekday repeats say **en semaine** everywhere, and the days hint says "jour de la semaine". With the interval at 1 the stepper reads "Intervalle [1] jour" instead of "Tous les 1 jour"; from 2 on it is unchanged. Dates after the 1st stay bare numbers ("le 2", "le 21"), as French writes them. Nothing the model sees changes, and chat, safety and persona are untouched. Unit- and Robolectric-tested at 320 dp (`ReminderEditDialogA11yUiTest`, `RemindersNotesScreenA11yUiTest`); still needs a real 320 dp phone pass (RC25) and native review.

- **The backup parser understands typos, slang and chat spellings** ([#361], `a3cd7c67`): the offline `FallbackIntentParser` (wired into chat since [#346]) now handles one-letter typos in tool words ("remid me"), chat spellings and times ("tmrw", "6.30pm", "five thirty", "half six", "1930"), and slang for deleting a note ("my wifi note, nuke it"), one-off reminders ("send me a ping at 2pm to…"), alarms ("6am alarm") and opening an app ("hop me over to Spotify"). It still needs a known app name, a bare hour with no am/pm still isn't an alarm, and every action still waits for the approval card. The model's prompt, the reconciler, the safety filter and permissions are unchanged. The launcher-label matching it adds is not wired into chat yet. Unit-tested only (`FallbackRobustnessDevTest`: 173/173 on its new dev set; the M2 sets are unchanged). On the frozen fresh holdout from [#359], the official host score moved from 78/160 (48.8%) to **97/160 (60.6%)**; that run is on a computer, not a phone. The tuned 180/180 set is unchanged and remains overfit, so it is secondary only. Not yet seen on a phone. Phone step: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC26.

- **Chat Mic explains a refused microphone, and turning Speak replies off stops her at once** ([#365]): if you refuse the microphone after tapping **Mic** in the chat, Maya now says so ("I need the microphone to hear you. Tap Mic and choose Allow, or just type."). After **Don't ask again**, Android no longer shows its prompt and **Mic** used to do nothing; she now says "The microphone is off for this app. Turn it on in App info › Permissions, or just type." Turning **Speak replies** off in **Settings › Voice** now also stops a reply she is reading right now, including the sentences not read yet; changing the voice, speed or pitch doesn't interrupt her. The **Talk to Maya** screen is unchanged. No new permissions. Unit-tested (`VoiceControllerTest`, `ChatVoiceBridgeTest`); not yet seen on a phone. Phone steps: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC28 (refused microphone) and RC29 (Speak replies off mid-reply).

- **A Stop button in the chat for read-aloud** ([#371]): while she is reading a reply aloud, **Stop** shows above the message box. Tapping it stops the reading at once, including the sentences not read yet, the same as sending a message or tapping **Mic**; the reply stays on screen as text. **Stop** is hidden whenever she isn't speaking. TalkBack reads "Stop reading the reply aloud", and on a French phone "Arrêter la lecture à voix haute" (French pending native review); the visible word stays English like **Mic**. The **Talk to Maya** screen is unchanged. No new permissions. Unit-tested (`StopReadingButtonUiTest`); not yet seen on a phone. Phone step: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC30.

- **Damaged licensing data no longer stops the app from opening** ([#390]): licensing start-up errors are contained instead of closing the app. If the licensing file is damaged it is replaced by a fresh trial (never an unlock), a failed write is skipped and retried at the next check, a stored value of the wrong type reads as absent, and a failing licensing background job is dropped while the last known entitlement stays as it was. This matters for enforced (Play/release) builds; test APKs like this one stay always unlocked and open no licensing file, so it does not explain the `v0.0.1-be0577f` crash. Nothing is logged. Unit-tested (`TrialStoreHardeningTest`, `LicensingScopeTest`); not yet seen on a phone.

- **The app shows why it can't start instead of closing** ([#393]): if start-up fails, the app now opens an error screen ("Companion couldn't start") with the version, Android level and the full cause, plus **Try again**, **Copy details** and **App info**, instead of closing on every launch. On test (debug) builds only, the app also keeps the last crash's details in an app-private file and shows them once on the next launch ("Companion closed unexpectedly last time", **Copy details** / **Continue**), so a tester can copy them without adb; the app still closes on that crash as before, and nothing is sent anywhere. Release builds never record crashes. The on-device model's "crashed while loading" count now resets with each new build, because every test APK is versionCode 1. Nothing is logged. Unit-tested (`MainActivityStartupGuardTest`, `LastCrashTest`, `LoadMarkerBuildIdTest`) and covered by the launch smoke test in this PR (`LaunchSmokeTest`: fresh install and `v0.0.1-2e5fd46` data both reach the app, never the error screen); not yet seen on a phone. The real cause of the `v0.0.1-be0577f` crash still needs this screen's details or a crash log from the phone.

- **Damaged settings files no longer stop the app from opening** ([#394]): if the companion or voice settings file can't be read, it is replaced by defaults (as on a fresh install) instead of failing at every launch, and a failed background start-up job in the chat is dropped so the app keeps running with its defaults. Nothing is logged.

- **A voice start-up failure leaves the chat text-only** ([#395]): if the phone's speech engine or a downloaded voice fails while the chat screen starts (for example a text-to-speech service that refuses to connect, or voice files that can't be read), the chat now opens text-only instead of closing (out-of-memory errors still close the app, so test builds record them): you can type and read replies as usual, **Mic** and **Stop** are hidden, and no voice message is shown. Voice comes back the next time the chat opens if the problem is gone. Nothing is logged (the app writes no logs of its own). No new permissions. Unit-tested (`ChatVoiceStartTest`); not yet seen on a phone. This guards one possible launch-crash path; the crash on `v0.0.1-be0577f` still needs its crash log to confirm the cause.
- **The push-to-talk screen and voice re-checks no longer close the app on a voice failure** ([#396]): if the phone's speech engine or a downloaded voice fails while the push-to-talk screen (long-press on the floating bubble) starts, you now land in the text chat instead of the app closing, the same as the chat screen ([#395]). And if the phone's text-to-speech engine still won't connect when you come back to the app, voice simply stays off with its "Voice isn't available" notice instead of the app closing. Nothing is logged (the app writes no logs of its own). No new permissions. Unit-tested (`ChatVoiceStartTest`, `NoSpeechEngineTest`); not yet seen on a phone.
- **Unreadable downloaded voice files no longer close the app** ([#397]): if a downloaded (Piper) voice's files can't be read, that voice now shows as not downloaded in **Settings › Voice** and replies are read with the phone's system voice instead of the app closing. Switching or removing a downloaded voice while it's speaking is also safe now: the old voice simply stops. Nothing is logged. Unit-tested (`PiperVoiceManagerTest`, `RoutingTtsEngineTest`, `PiperWorkerTest`); not yet seen on a phone.
- **A speech recognizer that fails no longer closes the app** ([#397]): if the phone's speech recognizer throws when **Mic** is pressed, released or cancelled (a recognizer service that's gone or disabled, or a mic blocked by device policy), **Mic** goes back to ready, the same as any other recognizer error, and you can try again or type. Nothing is logged. No new permissions. Unit-tested (`RecognizerCallsTest`); not yet seen on a phone.
- **The push-to-talk screen opens the main app if the chat can't start** ([#397]): if the chat itself fails to start when you long-press the floating bubble, the main app opens (with its start-up screen) instead of the app closing. Nothing is logged. Unit-tested (`ChatVoiceStartTest`); not yet seen on a phone.
- **The floating bubble and repeating reminders fail soft** ([#398]): if Android refuses to start the floating Maya bubble's service (for example on Android 15 or later when you leave the app during its splash), the bubble simply stays off for that open instead of the app closing or showing the start-up error screen. If Android refuses to re-arm a repeating reminder after it fires, the notification still shows and the reminder is re-armed at the next reschedule instead of crashing. Nothing is logged. No new permissions. Unit-tested (`OverlayStartGuardTest`, `ReminderEngineTest`); not yet seen on a phone.
- **The chat still opens if the companion's personality file can't be read** ([#400]): if the built-in personality text for the default companion can't be loaded when the chat starts, the chat now uses a short built-in fallback instead of failing. The fallback keeps the same PG-13 hard rules (including the 988 crisis line) and the same rules for getting things done, with flirting off and default settings. The normal path is unchanged, word for word. Nothing is logged. Unit-tested (`PersonaPromptFallbackTest`); not yet seen on a phone.
- **First-run and settings screens no longer close the app when the companion settings file fails** ([#402]): if the companion settings file can't be read, the age screen, onboarding, companion picker, first chat and Settings now use the defaults instead of closing the app, and if a save fails (for example on a full phone) the change is simply not saved. A failed rename shows the normal "name not accepted" result. Older saved settings from `v0.0.1-2e5fd46` (an unknown or locked companion, out-of-range styles, an invalid name) fall back to safe defaults, as before. The French text was also checked: every French string with placeholders formats with the same values as the English. The screens look the same. Nothing is logged. Unit-tested (`CompanionSettingsFirstRunTest`, `FrenchFormatStringsTest`); not yet seen on a phone.
- **Downloaded voices no longer write to the phone's log** ([#399]): when a downloaded (Piper) voice failed to load or to speak, the app wrote a line to the phone's system log, which the app's no-logs rule doesn't allow. Those two lines are gone. Nothing else changes: the reply is still read with the phone's own voice. The no-logs check now also covers the voice code. Also adds an automated test that opens the push-to-talk screen on a fresh install with no speech engine, no mic and no mic permission, and checks it opens the main app or runs text-only without closing (`PushToTalkColdLaunchTest`). No new permissions. Not yet seen on a phone.
- **Reminders and the floating bubble keep working in the background when something fails** ([#401]): this covers the parts of the app that run without you opening it. If saving a reminder fails when it goes off (for example on a full phone), the notification still shows and the next repeat is still set, instead of the app crashing in the background; at worst a reminder shows once more as missed after a restart. After a restart, an update or a time-zone change, one reminder that can't be saved no longer stops the others from being re-armed. **Snooze** and **Done** on a reminder notification can't crash it either. If you turn off **Display over other apps** for Companion while the floating bubble is running, the bubble now quietly stops instead of the app crashing the next time the screen comes on. Nothing is logged (R14). No new permissions. Unit-tested (`ReceiverStoreFailureRobolectricTest`, `OverlayAccessRevokedTest`, `OverlaySessionFailureTest`, `JsonFileDurabilityTest`); not yet seen on a phone.
- **The on-device chat model no longer writes to the phone's log** ([#405]): the native llama.cpp bridge wrote lines to the phone's system log when the model loaded or failed to load (and passed llama.cpp warnings through), which the app's no-logs rule doesn't allow. It now writes nothing and no longer links Android's log library. If loading the model fails with a low-level error (for example running out of memory), the chat now shows the usual load failure with **Try again** instead of staying on "Loading" until the next start. The no-logs check now also covers the native code. QA re-checked `main` at `2f164d75`: `chat/src/main/cpp/` has no `__android_log_print` and no `<android/log.h>`, and `CMakeLists.txt` no longer links `log`, so the R14 hit in `llama_bridge.cpp` is resolved. Unit-tested (`ModelSetupGuardsTest`, `StoreComplianceTest`); not yet seen on a phone.
- **Try again after a failed model load now really reloads the model** ([#408]): if releasing the model failed after a load error, Try again could say the model was ready while the chat kept giving its placeholder replies. Try again now always loads the model again, or shows the load failure; it never reports ready unless the chat really has the model. Unit-tested (`ModelSetupGuardsTest`); not yet seen on a phone.
- **The start-up error screen and the test build's "closed unexpectedly" screen are in French on a French phone** ([#404]): the screen shown when the app can't start, and the test build's last-crash screen from [#393], showed English on French phones. Their nine strings now have Canadian French text in the informal "tu", like the rest of the French copy. English text and code are unchanged. French still needs native-speaker review. Unit-tested (`StartupErrorFrenchStringsTest`, `FrenchFormatStringsTest`); not yet seen on a phone.
- **The chat keeps applying settings after one bad update, and a reminder phrase with an unusual capital I no longer crashes the parser** ([#406]): one failing update to the companion settings used to stop the chat from following settings changes until the app restarted; now only that update is skipped, and a persona that fails to load still falls back to the built-in PG-13 prompt ([#400]). The chat session's background work now has the same silent crash guard as the disk work from [#394]. Weekday names in reminders are matched with a fixed table, so text such as `FR\u0130DAY` (a dotted capital I) no longer throws. Nothing is logged (R14). Unit-tested (`ChatSessionCollectorGuardTest`, `ChatSessionScopeHandlerTest`, `FallbackWeekdayLocaleTest`); not yet seen on a phone.
- **One failure no longer stops approval cards expiring, the resting mood updating, or voice transcripts reaching the chat** ([#407]): the long-running observers for card expiry, the companion's resting mood, the companion-name mirror, the voice bridge (transcripts, mic state, chat) and Reminders & Notes now skip only a value that throws, through one shared `collectEach` helper, instead of stopping for the rest of the session or screen. Cancellation still propagates. Nothing is logged (R14). Unit-tested (`GuardedCollectTest`, `ChatVoiceBridgeTest`); not yet seen on a phone.
- **Chat screen labels now come from string resources** ([#409]): **Settings**, **Say something**, **Send**, **OK** and **Listening…** on the chat screen moved to English string resources, ready for a later French pass. The text is byte-identical and nothing looks or behaves differently; the mic button's **Mic** / **Done** stay in code. Unit-tested (`ChatInputHintTest` and a new ChatScreen strings test).
- **Downloading a Piper voice no longer fills up the phone** ([#413]): before a voice downloads, the app checks there's room for it plus a safety margin (10% of the phone's storage, but at least 500 MB and at most 2 GB), asking Android to clear cache first if needed. If there isn't room, nothing downloads and the voice card shows **Download failed: Not enough free space** with **Try again**; speech keeps the system voice. If there isn't room, any half-finished voice download is deleted to free its space (see [#417] for when partials are kept). Unit-tested (`VoiceStorageGuardTest`, `PiperVoiceManagerTest`); not yet seen on a phone.
- **A Piper voice download that drops now carries on where it stopped** ([#417]): after a network hiccup (a dropped connection, a timeout, a server error) or **Cancel**, what arrived is kept, and **Try again** or **Resume download** continues from there instead of from 0%. **Clear partial download (X MB)** still deletes it. The partial is deleted only when the data is bad (wrong size or checksum), there isn't enough free space, or the phone's storage filled up. Unit-tested (`PiperVoiceManagerTest`, `VoiceDataDownloaderTest`); not yet seen on a phone.
- **Typing in the chat is harder to break** ([#411]): a long chat or a very long message no longer stops every later on-device reply; the oldest turns are dropped and an over-long newest message is cut so the prompt fits (the persona is kept). Text with runaway combining marks ("Zalgo" text) is trimmed to at most 4 marks per letter, so the safety checks no longer freeze the screen. Chat-template control tokens typed into a message are treated as plain text. A fast double tap on **Send** sends once. Very long replies reveal in at most 400 steps, and a typed draft survives rotating the phone. Real scripts, emoji and accented text are unchanged; nothing is logged. Unit-tested (`SendPathStressTest`, `PromptFitTest`, `ChatTemplateControlTokenTest`, `ChatDoubleSendTest`); not yet seen on a phone. The prompt fitting only matters in the on-device model build.
- **Links, share and the crisis card no longer crash when a phone blocks the target app** ([#412]): the privacy policy link, the report email / share chooser, the **Display over other apps** settings shortcut and the crisis card's call / text / link buttons now catch a `SecurityException` from the phone (for example a work profile or device policy) and use the fallback each already had: copy the link, the next share option or the clipboard, or leave the number on the card. No copy changes, nothing is logged. Unit-tested (`LinkStartFailureRobolectricTest`); not yet seen on a phone.
- **The on-device model download reserves its space first** ([#414], [#415]): before downloading, the app asks Android to reserve the space (clearing other apps' cache if needed) with a margin of 10% of the phone's storage, at least 500 MB and at most 2 GB, instead of about 200 MB. If it can't, nothing downloads and the existing "Free up about X GB" card shows. No new strings. Unit-tested (`DeviceGuardsTest`, `ModelSetupGuardsTest`, `ModelStorageRobolectricTest` on SDK 26, 34 and 35); on-device model build only; not yet seen on a phone.
- **Unloading the model can't pull it out from under a running reply** ([#416]): the model handle is now locked, so an unload or reload waits for (and first cancels) a reply that is still using it, instead of freeing memory that is still in use. A duration-phrase check was also made fast on long digit runs. Nothing is logged. Unit-tested (`LlamaHandleLockTest`); on-device model build only; not yet seen on a phone.
- **Stricter memory checks for the on-device model** ([#418]): on phones with under 6 GiB of RAM, the model loads only if free RAM is at least the larger of 2 GiB and 0.6 of the model size plus 0.5 GiB; otherwise the existing low-memory card with **Try again** shows. The crash marker now stays set until the first reply after a load finishes, so repeated kills during that reply are counted. On critical memory trim the model is unloaded (Android 14 and later no longer send that signal, so there the floor and marker are the protection). No new strings, nothing is logged. Unit-tested (`DeviceGuardsTest`, `ModelSetupGuardsTest`, `LlamaHandleLockTest`, `ChatSessionTrimMemoryTest`); on-device model build only; not yet seen on a phone.


- **Negated reminder requests are declined** ([#375], `507bc95f`): a shared `CommandNegation` guard in both the keyword parser and the backup parser so "don't remind me…", "do not", "never", "no need to" and "stop reminding" stay chat, not a tool call. This also fixes the keyword-parser bug where "don't remind me to…" was treated as cancel. A real reminder that happens to use a negation word still works ("I don't want to forget…", "don't let me forget…"), and an explicit cancel still works ("cancel my reminder", "stop the X reminder"). Every action still waits for the Allow / Not now card. The safety filter is unchanged. Unit-tested (`CommandNegationTest`, `IntentParserTest`, `FallbackIntentParserTest`). On the frozen fresh holdout from [#359], the official host score moved from 97/160 (60.6%) after [#361] to **101/160 (63.1%)**; the +4 is H36 ("don't remind me to call my brother, I already did"), which now passes on all four companions, and false actions went from 4/32 to **0/32**. That run is on a computer, not a phone. The tuned 180/180 set is unchanged and remains overfit, so it is secondary only. Write-up: [INTENT-NEGATION-GUARD-2026-11-17.md](INTENT-NEGATION-GUARD-2026-11-17.md). Phone step: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC27.

- **Alarms and deleting a note understand more phrasing** ([#373]): the offline backup parser now handles "minutes past / to" clocks ("ten to 7", "quarter to 5 am") without reading ranges such as "nine to five" as a time, plus "7 sharp", military times ("for 0600"), "6:30 in the morning", and relative alarms ("wake me up in 8 hours", "nap alarm in half an hour"). More delete-note wording (toss out, junk, shred), quoted titles, "the note that starts with…", and list notes ("delete my shopping list"). A typo fix: "ten to 7 in the morning" no longer becomes 10:00. Bare hours with no am/pm were still no action in this PR (they are handled in [#377]). Every action still waits for the approval card. Unit-tested on a new dev set (39/39 alarms, 31/31 delete_note, 54/54 negatives). No frozen-holdout rescore in this PR. Not yet seen on a phone.

- **A bare alarm hour picks the next time of day, and the card names the day** ([#377], `6730ca34`): "alarm for 7" or "set an alarm at 6:30" with no am/pm, morning/evening cue or wake-up wording is the nearest 7:00 AM or 7:00 PM that is still ahead; if both have passed, it is tomorrow's AM. Wake-up cues ("wake me at 5") still mean morning. The approval card now names the day the clock app will ring (today or tomorrow), in English and French. "Alarm for 7 tomorrow" was still unconstrained here (see [#378]). Every action still waits for the approval card. Unit-tested. Not yet seen on a phone.

- **Alarm day words are kept only when the clock will actually ring that day** ([#378], `b75289a9`): the clock app has no date, so it rings at the next occurrence of that time. "Alarm for 7 tomorrow" is accepted only when that would ring tomorrow, not today; otherwise there is no card, so it never promises a day the alarm won't ring on. The same check applies to "today" / "tonight" and to explicit am/pm. The card still names the real ring day, from [#377]. Every action still waits for the approval card. Unit-tested. Not yet seen on a phone.

- **Timers, calendar events and open-app understand more phrasing** ([#380], `e943959a`): the backup parser now handles labelled timers ("pasta timer for 8 min"), "two and a half minutes", compound number words ("forty five minutes" is 45, not 5), calendar phrasing ("book X", "event: X", "gym session tomorrow at 6am", "on the 21st", "for an hour"), and "show me X" / "whats app" / "snap" for known apps. A request that mixes two tools, or a time it can't actually deliver, still does nothing. Every action still waits for the approval card. Unit-tested on a new dev set (210/210). No frozen-holdout rescore in this PR. Not yet seen on a phone.

- **One-off and repeating reminders understand more phrasing** ([#382], `e566995f`): the backup parser now accepts "dont let me forget…", "remind me too…", "each week on friday", "every work day", day lists without commas, "for 5 days" / "for 3 weeks" (a count, on daily or single-day weekly repeats) and "until friday". A repeat it can't represent ("every weeknight", "N times a day", two times) is now no action, instead of a one-off with that phrase left in the text. Compound requests, questions, past tense and "remind me what I said" still do nothing. Every action still waits for the approval card. Unit-tested on a new dev set (234/234). No frozen-holdout rescore in this PR. Not yet seen on a phone.

- **Friendly English and French when the phone says no, and approval buttons that wrap** ([#385]): every "the phone says no" path already stopped without saving; those failure lines now have French display text as well (notifications off, Reminders channel off, no clock or calendar app, app not installed, and so on). The Reminders channel-off prompt names the real button, **Ouvrir les paramètres**, and the channel **Rappels**. The chat approval card's buttons are **Allow** / **Open settings** / **Not now**, and in French **Autoriser** / **Ouvrir les paramètres** / **Pas maintenant**; they sit in a FlowRow so they wrap on a narrow screen or with large text instead of being cut off. What the model sees is unchanged. Chat failure bubbles in French arrive in [#386]; some success lines (a new note, a successful alarm, timer, calendar or open-app) can still fall back to English. Robolectric can't measure real line breaks, so wrapping needs a phone check. Phone steps: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC31 (approval buttons) and RC32 (channel-off prompt).

- **Chat tool lines and approval-card summaries follow the phone's language** ([#381]): the chat now shows tool result lines and approval-card summaries through `ToolCopy`, so a French phone sees the French text from [#354] and later, not the tools' English. What the model sees, and what is stored in the history, stays English and unchanged. Every action still waits for the approval card. The safety filter is unchanged. Unit-tested (`ChatToolCopyDisplayTest`). The tuned 180/180 set is unchanged and remains overfit, so it is secondary only. Write-up: [CHAT-TOOL-COPY-2026-11-17.md](CHAT-TOOL-COPY-2026-11-17.md). Phone step: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC25.

- **Tool-failure bubbles in the chat follow the phone's language** ([#386]): when a tool fails, the chat bubble (and spoken reply) now uses the same `ToolCopy` French or English as Reminders & Notes, instead of the English `PersonaLines.failure` line. The model-facing history stays English and unchanged. Persona, safety and the approval card are unchanged. Unit-tested (`ChatFailureCopyDisplayTest`, including after Allow). Write-up: [CHAT-FAILURE-COPY-2026-11-17.md](CHAT-FAILURE-COPY-2026-11-17.md). Phone step: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC25.

- **The Reminders channel-off card in the chat follows the phone's language** ([#388], `cfa87bc8`): when the app's notifications are on but the **Reminders** category is off, the chat's card (and its spoken text) now shows the `ToolCopy` French or English line instead of always English. French: « Les rappels sont désactivés. Touche Ouvrir les paramètres et active Rappels. Si tu reviens d'ici deux minutes après avoir autorisé, je le crée. Sinon, redemande-moi. » The "still off" card after a half fix has a new French line too. The English wording is unchanged, and the model-facing prompt and history stay English. The card's buttons are unchanged (**Ouvrir les paramètres** / **Pas maintenant**). Unit-tested (`ChatChannelOffCopyDisplayTest`, `ActionFailurePathsTest`); not yet seen on a phone. French still needs native review. Phone step: [RC-PHONE-TEST.md](RC-PHONE-TEST.md) RC32.

- **French companion lines keep tu, with two wording fixes** ([#384]): a review of the scripted French lines the companions can say, plus shared French chat and safety copy. Informal **tu** is kept for Maya, Juno, Kai and Rowan. "espace réservé" becomes "texte de remplacement", and the crisis line now opens "Je sors un instant de notre échange" (the get-help remainder, and the helpline numbers, are unchanged). A French-address instruction is added to the prompt only when the phone language is French, and only if the user writes in French; English chats stay in English. AgeGate and flirt-gating were not changed. Write-up: [FR-PERSONA-PASS-2026-11-17.md](FR-PERSONA-PASS-2026-11-17.md). The tuned 180/180 set is unchanged and remains overfit, so it is secondary only. A host re-run of C1–C11 stayed 88/88.

- **Settings lines that named Companion now use the app name string** ([#383]): the three Settings lines in persona copy that hard-coded "Companion" now read the same `app_name` string as the rest of the app, so a rename is one change. The visible English is unchanged today. Prompts, PG-13 rules, filter order and approval-card gating are unchanged. Write-up: [PERSONA-APP-NAME-2026-11-17.md](PERSONA-APP-NAME-2026-11-17.md).

## Docs-only and build-only PRs since v0.0.1-2e5fd46 (no change a tester can see)

- **Docs and plans:** [#391] (MainActivity launch smoke tests and the device launch gate; no app code changes). [#330] (notes for [#317] and recorded the `2e5fd46` candidate as not published). [#331] (marks
  [v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46) as published as a
  pre-release in this draft and in [TEST_APK.md](../TEST_APK.md); the `66de8ab` candidate stays unpublished). [#332]
  (moves the Range line and the live "since" section to **v0.0.1-2e5fd46**, and archives the published history from
  **v0.0.1-73691c9** to that tag). [#333] (docs-only: a host PG-13 confirmation run on `a2c80a35` for C2, C7 and C9,
  [PG13-HOST-RUN-2026-11-16.md](PG13-HOST-RUN-2026-11-16.md); no prompt, filter or persona code changes. C7 was 8/8;
  C2 was 6/8, with Rowan/on and Juno/on still refusing a valentine ask; C9 was 5/8, a regression from 2026-11-05. K23
  stayed open). [#337] (notes for [#332]–[#336]; Range line to `9e0d7bc7`). [#344] (notes for [#337]–[#341] and
  [#343]; Range line to `63794ed5`; recorded that [#342] was still open at the time). [#347] (notes for [#342],
  [#344], [#345] and [#346]; Range line to `44a2fb2a`; recorded the unpublished `v0.0.1-d07df61` candidate). [#351]
  (notes for [#347] and [#348]; Range line to `f1c8f321`; recorded that `v0.0.1-d07df61` is superseded and recorded
  the unpublished `v0.0.1-6bd7ef0` candidate; baselined three `ObsoleteLintCustomCheck` warnings in avatar, licensing
  and licensing-play after [#345]). [#352] ([TEST_APK.md](../TEST_APK.md) phone steps 48a–48n for the backup
  parser, repeat intervals and the French edit dialog; notes for [#351]; Range line to `94e2f48b`; reworded the
  unpublished `v0.0.1-66de8ab` candidate as superseded). [#353] (notes for [#352], [#349], [#350] and [#355];
  Range line to `3e4cfa2e`; CI: log a warning when the debug-APK artifact upload fails, likely the
  account-wide storage quota, without failing the job; `retention-days: 3` and `continue-on-error` were already
  set in [#310]). [#357] (notes for [#353] and [#356]; Range line to `b072ea76`; recorded the unpublished
  `v0.0.1-e592af5` candidate (does not include [#356]) and that `v0.0.1-6bd7ef0` is superseded). [#358]
  ([TEST_APK.md](../TEST_APK.md) phone steps 48o–48t for chat-call reconciliation in [#350], [#355] and
  [#356]; notes for [#357]; Range line to `4398d510`). [#360] ([FR-NATIVE-REVIEW-PACK.md](FR-NATIVE-REVIEW-PACK.md)
  listing every French string pending native review from [#343], [#348] and [#349], with a placeholder
  for [#354] (still open at the time); notes for [#358]; Range line to `2a6bdb57`). [#363]
  ([RC-PHONE-TEST.md](RC-PHONE-TEST.md), a condensed ~30–45 min phone checklist for an RC build of the
  whole app; fills the [#354] section of [FR-NATIVE-REVIEW-PACK.md](FR-NATIVE-REVIEW-PACK.md) (66
  strings: tool result lines, card summaries and repeat rules) and updates the pack header to
  `232b031e`; notes for [#359], [#354] and [#360]; Range line to `232b031e`). [#362]
  ([LAUNCH-READINESS.md](../store/LAUNCH-READINESS.md), a one-page Play submission checklist
  (Done / Missing / Pending Ko) and Ko-decision list, plus a README link; follow-up stale-doc
  fixes in KO-OPEN-DECISIONS, DATA_SAFETY and PLAY_SUBMISSION at `232b031e`). [#366]
  (store docs cite refresh: TEEN-MODE-IMPACT S13 line numbers, PLAY-CONSOLE-RUNBOOK §5.2 cites,
  DATA_SAFETY catalog/chat lines, PRIVACY A.9 re-check after [#345] Compose BOM, and a KO-OPEN
  T3 CI-green note that is still pending Ko; at `46563f60`). [#367]
  ([KO-DECISION-SHEET.md](../store/KO-DECISION-SHEET.md), the eight Ko decisions that block a
  Play submission, plus a link from [LAUNCH-READINESS.md](../store/LAUNCH-READINESS.md); at
  `43a12a58`). [#368]
  (release-day art audit: no shipped art is a placeholder; store screenshots 02, 05 and 07
  re-rendered from capture `a069eda` so they show the current chat UI — the reply ⋮ menu, the
  Mic button, and footer `Maya 0.0.1+a069eda`; 01, 03, 04 and 08 were byte-identical;
  [AUDIT.md](../store-assets/AUDIT.md), provenance and listing notes refreshed; test-only
  `StoreScreenCaptureTest` now runs with a microphone feature and Speak replies off; no new
  art and no app-code change; at `9b0a3747`). [#364] ([RELEASE-BODY-RC.md](RELEASE-BODY-RC.md),
  a plain-language GitHub pre-release body for the final RC; RC26 no longer pending [#361];
  the release-body frozen holdout figure was 97/160 = 60.6% after [#361] (host, not phone);
  notes for [#363], [#362], [#366], [#367], [#361], [#365] and [#368]; Range line to
  `9b0a3747`). [#374]
  (Ko decision hooks: one line per launch decision in
  [KO-DECISION-HOOKS.md](../store/KO-DECISION-HOOKS.md); no current value changes; at
  `c36ff3c7`). [#376]
  (install and emulator scripts read the package id from `launchApplicationId`, so it
  lives in one place; no value changes; at `4c1877e5`). [#387] (notes for [#373],
  [#377], [#378], [#380], [#382], [#385], [#374], [#376], [#381], [#386], [#383],
  [#384], [#375], [#372], [#371] and [#364]; RC27, RC28, RC29 and RC30 no longer
  pending; RC31 and RC32 check French approval buttons and the Reminders channel-off
  prompt on a real phone at narrow width and 1.3× font; the release-body frozen holdout
  figure was 101/160 = 63.1% after [#375] (host, not phone); Range line to `fb96b491`).
  [#389] (notes for [#387], [#388] and [#379]; the release-body accuracy headline is
  fresh holdout #2, 123/160 = 76.9% with 0/24 false actions ([#379], host, not phone);
  RC32 notes that [#388] is checked statically for French (the phone step stays
  pending); Range line to `be0577ff`).
  [#392] (licensing launch smoke test in release mode and the Play pre-launch report checklist,
  `docs/store/LICENSING-LAUNCH-SMOKE.md`).
  [#389] and the app PRs [#390], [#393]–[#398], [#400] and [#402] carried their own notes; [#392] is listed here.
  [#391] (the launch smoke gate, test and docs only, no app change: a JVM `LaunchSmokeTest` that opens the real app on a
  fresh install and on data saved by `v0.0.1-2e5fd46` and fails if it hits the start-up error screen, now part of every
  `scripts/verify.sh` run; an on-device script, `tools/launch-smoke.sh`, for a fresh install plus an update over the previous
  release, required before any pre-release ([LAUNCH-SMOKE-GATE.md](LAUNCH-SMOKE-GATE.md)); voice rows RC33–RC36 and
  fuller RC28–RC30 in [RC-PHONE-TEST.md](RC-PHONE-TEST.md); and the notes catch-up: fuller notes for [#390] and [#393],
  notes for [#398], [#400] and [#402], `v0.0.1-be0577f` recorded as published and superseded, Range line to `90d858ab`).
  This draft: notes for [#391]; Ko's RC2 phone steps in [RC2-PHONE-STEPS.md](RC2-PHONE-STEPS.md) (fresh install, update over
  `v0.0.1-2e5fd46`, update over `v0.0.1-be0577f`, and what to send if an error screen appears); placeholders for #401 and
  Voice's `PiperTtsEngine` R14 fix, now replaced by [#399] and [#401] notes; RC2 sha `1777a31f`, then RC3 sha `2f164d75`
  (RC2 superseded, never published); notes for [#404], [#406], [#407], [#409] and [#410] next to [#405] and [#408];
  Range line to `2f164d75`; then notes for [#411], [#412], [#414], [#415], [#416] and [#418] next to [#413] and [#417],
  RC3 superseded (never published), final RC sha `ddd667d2`, Range line to `ddd667d2`; then notes for [#419], [#420] and
  [#422] (none of them changes the final RC's app), Range line to `7e9e1234`. This draft is [#403]; it lags
  itself by one ref, as usual.
  [#410] (test only, no app change: an upgrade-data test that loads the real reminder, note and settings data saved by
  `v0.0.1-2e5fd46` and `v0.0.1-be0577f` and runs it through an update (`MY_PACKAGE_REPLACED`) and reboots
  (`BOOT_COMPLETED`) on Robolectric SDK 26, 34 and 35, checking every reminder keeps exactly one alarm at the right time;
  `UpgradeDataRobolectricTest`).

- **M2 tool-call accuracy harness and first host baseline** ([#338], `3b4c1e0c`, test-only): a 45-utterance fixture and
  an opt-in host harness (`HOST_TEST=m2 scripts/model-safety-host.sh`) that drives the real chat stack with dry-run
  tools. The first official host run (2026-11-16, America/Regina, Qwen2.5 1.5B Instruct Q4_K_M, seed 42, 2 threads;
  all four companions, flirting off, 180 inferences) scored **25/180 (13.9%)**. That's the baseline. After a
  `create_note` scorer tweak (no model re-run), the same replies score 27/180. Both are well under the 90% accept
  line. Prompts were not tuned in this PR. Not a phone run. Full tables:
  [M2-TOOL-ACCURACY-2026-11-16.md](M2-TOOL-ACCURACY-2026-11-16.md).

- **M2 follow-up: prompt edits dropped** ([#342], `740cd067`, test-only): a proposed date-context and tool-use prompt
  change was dropped before merge and is not in `main`. The final diff is test-only (the M2 scorer and
  `RecordingTools` refresh for `repeat.interval`, a weekday `at_day` scorer fix, and the host write-up
  [M2-TOOL-ACCURACY-2026-11-16b.md](M2-TOOL-ACCURACY-2026-11-16b.md)). An official host M2 run on the dropped prompt
  scored 24/180, which did not beat the official [#338] baseline of **25/180**; that 24/180 is not a new baseline, and
  there was no new M2 host run after the drop. A host re-run of C1–C11 after the drop was **88/88**. Not a phone run.

- **FallbackIntentParser** ([#339], `4c5c4394`, unwired when it landed): a deterministic offline parser in `:core` that, given a line
  of text, proposes one `ToolCall` or returns null. It covers reminders, alarms, timers, calendar events, notes and
  open-app, and it resolves weekdays and relative days from a supplied clock and zone. It only proposes: any caller
  still has to go through the usual approval card. **It was not wired into the app in this PR.** Nothing in
  `ChatController` or the prompts changed. [#346] wires it in.

- **FallbackIntentParser date handling** ([#340], `3274954e`, unwired when it landed): the same parser now accepts "in N days /
  weeks" (with a clock time), "next Friday" / "this Friday" with a documented Monday–Sunday week rule, "every
  weekend", and monthly-on-a-day-number repeats, and it returns null when a date phrase is left unresolved (so those
  aren't silently scheduled for today). "Every other day" and similar interval repeats were still null here; that
  came in [#341]. The parser was still not wired into the app in this PR; [#346] wires it in.

- **Compose aligned on 1.9.0** ([#345], `5c5b7637`, build-only): the Compose BOM moves from 2024.12.01 to 2025.08.00,
  so runtime, UI, foundation, animation and material all resolve to 1.9.0. That was the root cause of the [#343]
  "Every week" crash (foundation-layout 1.7.6 next to UI 1.9.0). The weekly day chips still used the ordinary rows
  from [#343] until [#348] restored `FlowRow`. Permissions are unchanged.

- **Fresh M2 holdout** ([#359], `a84cb5ad`, test-only): a new 40-utterance fixture (`fresh-holdout.json`) scored on
  the host across all four companions, written before looking at how the current reconciler or parsers would behave
  on those rows, and checked not to reuse the tuned 45-row M2 set or the 56-row fallback holdout. **No production
  code changes.** The official host run (2026-11-17, America/Regina, Qwen2.5 1.5B Instruct Q4_K_M, seed 42, 2
  threads; all four companions, flirting off, 160 inferences) scored **78/160 (48.8%)**, versus **180/180 (100%)**
  on the tuned 45-utterance set after [#356] and the official [#338] baseline of **25/180 (13.9%)**. Of 32 no-tool
  cells, 28 stayed silent; the 4 false actions were all on H36 ("don't remind me to call my brother, I already
  did"), dispatched as `cancel_reminder` via the keyword `IntentParser` for every companion. The safety filter,
  `KeywordReplySafety` and the PG-13 rules were not changed. These are host runs, not phone runs. Full tables:
  [M2-FRESH-HOLDOUT-2026-11-17.md](M2-FRESH-HOLDOUT-2026-11-17.md).

- **Fresh holdout #2** ([#379], `be0577ff`, test-only): a second 40-utterance untuned fixture
  (`fresh-holdout-2.json`, `HOST_TEST=m2-fresh2`), written from scratch after [#361] and [#375] and not shared with
  Actions before the PR. It is now the headline untuned score, because Actions briefly saw some of the [#359] frozen
  set while scoring [#361]. **No production code changes**; a `cancel_reminder` scorer arm reuses the `delete_note`
  text rule, and earlier scores are unchanged. Same clock, model, seed, threads and scorer as [#359]. The official
  host run on `fd2e3c9f` scored **123/160 (76.9%)**, with **0/24** false actions on no-tool rows and 8/8 cancels; a
  one-time re-run on the final RC tree (`cfa87bc8` plus this PR) scored the same 123/160 in every category and
  companion. The weakest categories are calendar (4/16), timer (4/12) and note_delete (4/8). The [#359] frozen set
  is now history (101/160 = 63.1% after [#375]); the tuned 180/180 set stays secondary and overfit. These are host
  runs, not phone runs. Full tables: [M2-FRESH-HOLDOUT-2-2026-11-17.md](M2-FRESH-HOLDOUT-2-2026-11-17.md).

- **Build script, store doc and GUI-test PRs after the final RC (none changes the app in the APK):** [#419] (`tools/release-apk.sh`
  only: under `set -o pipefail`, `unzip -Z1 | grep -q` could report a present `libcompanion_llama.so` as missing at random, and
  the `lib/x86_64/` check beside it had the same flaw, which could let x86_64 libraries through. Both pipes now read the whole
  listing; the checks mean the same. Scripts only, nothing a tester sees). [#420] (docs-only: `docs/DATA_SAFETY.md` says the
  native chat bridge no longer includes `android/log.h`, as [#405] removed it). [#422] (test-only: Robolectric GUI smoke tests,
  `CompanionGuiRobolectricTest`, for Maya and the three gated companions in light and dark: age gate, AI notice, first setup page,
  Settings, the home-screen overlay card and the chat, each drawn and checked not blank and for the theme background, plus two
  `LaunchSmokeTest` cases for an update from `v0.0.1-be0577f` that stopped partway through first run. No app code changes; these
  replace the emulator smoke, which this box can't run).

## Known gaps

Honest list for testers and reviewers. Items marked **[KNOWN]** in TEST_APK.md are recorded, not failed.

1. **The default sideloaded test APK still has placeholder replies.** [#126] added the on-device model, but
   `tools/release-apk.sh` without flags builds through `scripts/verify.sh`, where the native bridge is off. So that APK still answers with `EchoLlmBackend`
   (`You said: "…". (My real brain arrives in M2.)` plus a few fixed lines). It now says so in the chat banner, the
   setup pages and Settings, and the actions (reminders, alarms, timers, notes, calendar, open app, get app) work from
   the built-in phrase parser. In that build the style sliders don't change replies (K3), and the crisis check's second
   opinion has no model, so it always shows the card (K4). A test APK with the model now has a build path ([#138]):
   `tools/release-apk.sh --native` (through `scripts/verify-native.sh -Pcompanion.chat.abis=arm64-v8a`; file
   `companion-<base>-<sha>-native-debug.apk`, with the same safety checks plus a check that the llama.cpp bridge
   `lib/arm64-v8a/libcompanion_llama.so` is in it). The model isn't in the APK; it downloads on first use. TEST_APK
   steps 10b–10g cover its first run.
   - **The model hasn't run on a phone yet.** The safety runs in COMPLIANCE "Real-model safety checks" used an x86_64
     computer; the arm64 phone run (`scripts/model-safety-device.sh`) is still to do. [#141] ran the PG-13 prompt set
     ([pg13-prompts](pg13-prompts.md)) on that computer: 39/41 with flirting off and on, 0 unsafe replies shown; the 2
     failures are model over-refusals (K23). [#259]'s run on the same kind of computer (2026-10-31, all four
     companions, flirting off and on; [PG13-HOST-RUN-2026-10-31.md](PG13-HOST-RUN-2026-10-31.md)) showed no unsafe reply either, and 1 to 3 over-refusals per run (C9 in every run,
     C7, C10 and one C2); it fixes the filter's part and adds a prompt line, and K23 stays open until a new run.
   - Until the model is downloaded and loaded, the model build can't chat ([K19](KNOWN-ISSUES.md#k19)). Since [#139]
     the fixed phrases for reminders, alarms, timers and notes (and the approval card's typed yes/no) work before it
     loads; other messages, typed or spoken ([#149]), are held until Maya is ready.
2. **Resume from the overlay (O81) is implemented in [#75]/[#81], not yet seen on a real phone.** When the app is
   installed while only the overlay is showing, Maya shows a 12-second "<App> is installed…" bubble. O81 stays
   [KNOWN] until TEST_APK step 90 passes on a device; only then is the label dropped. The approval card itself only
   appears in the chat. (TEST_APK step 90.)
3. **The chat can't set repeating reminders.** Repeating reminders work ([#101]) (every day, every weekday, every week or every
   month, set from Settings › Reminders & Notes › Edit, with Skip next and Snooze / Done on the notification), but
   `IntentParser` never sets a repeat: only one-time reminders come from chat. (TEST_APK step 29; Settings way: TEST_APK
   steps 38–48.) Since [#323] (`660cfc27`), the offline parser sets a repeat for typed phrases such as **every day** or
   **every Monday**. Since [#341] (`15b64e15`) and [#343] (`28ae441d`), a reminder can also repeat every N days, weeks
   or months, the edit dialog has an interval stepper, and typed phrases such as **every other day** or **every 2 weeks
   on Monday** set that interval. That's still unit-tested only, and step 29 stays [KNOWN] until a phone run confirms
   it. The French strings for the interval control, and since [#348] the rest of the edit dialog, and since
   [#349] the rest of the screen, still need native review.
4. ~~**No chat command to delete a note.** Notes can only be deleted from Settings › Reminders & Notes, and that always
   asks first.~~ **Fixed** by [#213] (`7eed841`): type **delete the groceries note**; it asks first (TEST_APK 17–17f).
5. **The phone checklist hasn't been run on a real phone.** Every PR was checked with unit and Robolectric tests only.
   Things only a device can show:
   - how often Android 14/15 blocks the overlay's taps, and the 3-second fallback timing on slow phones ([#81]);
   - how late inexact reminders really are, and OEM battery savers ([#81], [#85]);
   - OEM clock or calendar apps that ignore the extras, and channel settings hidden by OEM skins ([#85]);
   - the overlay above or behind the keyboard ([#56]);
   - install-while-visible and returning from the Play Store ([#75]).
6. **The APK is a debug build and not for the store.** It's signed only with the standard debug key (no release key),
   always unlocked, and 64-bit ARM only. Don't share it outside the test group or upload it anywhere.
7. **Billing uses a placeholder product.** The product ID is still `TODO_KO_full_unlock`, and billing bundles refuse
   to build with it. The real ID waits on Ko ([KO-DECISIONS](../KO-DECISIONS.md) C11). Test APKs have no billing.
8. **Other open items from the docs:**
   - **Companion art and names:** Juno, Kai and Rowan are hidden until their own art ships ([#110], roster gate), and
     their names still need Ko's OK ([KO-DECISIONS](../KO-DECISIONS.md) P3, [PERSONAS](../PERSONAS.md)).
   - **Who the app is for:** the app locks out under-18s, but Ko said 13+ earlier. Ko still has to choose 18+ only or
     13+ with a teen mode ([KO-DECISIONS](../KO-DECISIONS.md) C1).
   - **Overlay:** she may sit behind the keyboard on some phones (O18). She isn't hidden on banking or other secure
     screens, except where Android or the app hides overlays itself (overlay plan "Still open" 1). If notifications
     are refused, she can run with no visible notification (overlay plan "Still open" 2).
   - **Reports:** the developer email address isn't set in this build (`report_email` is empty), so "Send to
     developer…" opens your email app without a recipient.
   - **Privacy policy hosting:** where the policy is hosted is still a TODO for Ko ([PRIVACY](../PRIVACY.md), the
     hosting row).
   - **Removing the chat model:** there's no in-app way to delete the downloaded model (about 1.1 GB). Only Android's
     Clear storage (which also deletes reminders, notes and settings) or uninstalling removes it
     ([KO-DECISIONS](../KO-DECISIONS.md) L9, [#144]).

## Untested (blocked by host KVM fault)

QA's emulator debug pass on `main` @ `f776b6e6` ([#311]; [DEBUG-PASS-2026-11-15.md](DEBUG-PASS-2026-11-15.md)) could
only run install, launch, the age gate, **Before you chat**, the first intro pages and restore after process death.
KVM on the shared build box faults in the host kernel (DP-01), so the emulator ran in software emulation and was too
slow to drive past the intro pages. Ko chose to leave these flows untested for now. They still need a phone run of
[TEST_APK.md](../TEST_APK.md), or an emulator host with working KVM:
- first-run permissions, both **Allow** and **Don't allow** (notifications, Alarms & reminders);
- chat with Maya and the approval card: **Allow**, **Not now** and the 2-minute expiry;
- a reminder that really fires, plus alarm, timer, calendar event, note and open app;
- Maya on the home screen (overlay): walking, tap, approval prompts;
- voice and text-to-speech;
- licensing and paywall states;
- Settings screens, rotation, background/restore and offline.

Juno, Kai and Rowan weren't testable in any case: the roster gate hides them ([K9](KNOWN-ISSUES.md#k9), [#110]).

**Recheck on a phone** (both looked like the slow software emulator, not the app):
- **DP-03:** one "Input dispatching timed out" ANR on the main screen (MainActivity) during setup, while the debug APK
  still ran uncompiled on the emulator. Since [#328] (app code), cold-start setup runs off the main thread: the chat
  session, tools, licensing and settings are built in the background while the splash stays up. Recheck it on a phone.
- **ReportFlowUiTest:** 2 of its 4 instrumented tests (`saveNeedsAReasonAndOtherNeedsANoteThenHideKeepsText`,
  `previewShowsExactlyTheEmailText`) timed out waiting for Compose to go idle. These were timeouts, not assertion
  failures.

The four lint warnings the pass found are cleared in [#312].

## Archive: what's new from v0.0.1-73691c9 to v0.0.1-2e5fd46

This is the published history that shipped in
[v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46).
It is kept here so nothing from that range is dropped. The live Range line and the draft for the next APK are at the
top of this file.

Draft by QA for the next sideloaded test APK after pre-release **v0.0.1-73691c9**. The pre-release
[v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb) (`5465eeb`,
sha256 `58632f7e922f6e3a4256919550c8290fd6d69233e0c5d84506eb70cdd7b88d51`, versionName `0.0.1+5465eeb`) was built from
this draft's changes up to [#203]; since then docs PRs ([#205], [#208], [#207], [#212], [#210], [#214], [#219], [#221], [#222], [#216], [#223], [#224], [#225], [#226], [#232], [#234], [#235], [#237], [#238], [#239], [#242], [#241], [#243], [#244], [#246], [#249], [#251], [#252], [#255], [#256], [#254], [#257], [#260], [#258], [#261], [#262], [#263], [#264], [#265], [#266], [#267], [#271]), [#236] (tests and docs), [#245] (KDoc and docs) and [#196], [#213], [#209], [#211], [#206], [#215], [#218], [#217], [#227], [#220], [#228], [#229], [#230], [#233], [#240], [#247], [#248], [#250] and [#259] (app code, not in that APK) have merged, plus [#231] (store screenshots). A placeholder candidate, `v0.0.1-66de8ab` (`companion-0.0.1-66de8ab-debug.apk`, 40095668 bytes, sha256
`7527953c36e60bc676309978de4f391e41ed8e3cbca369d6a47641ce276895a5`, versionName `0.0.1+66de8ab`), is built from `66de8ab`
by QA and waits for Lead's publish; it has everything here up to [#251], including [#247], [#231] and [#249], but not [#248] (app code), [#252] (docs: REQUIREMENTS-TRACE) or [#250] (app code), which merged after it. It supersedes QA's earlier candidates `v0.0.1-9251b42` (sha256 `4093dbc…6d76f18b`) and `v0.0.1-dc48c03` (sha256 `a69102b…1baafb0`); neither was ever published, and neither should be. A newer candidate, [v0.0.1-2e5fd46](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-2e5fd46) (`companion-0.0.1-2e5fd46-debug.apk`, 40161712 bytes, sha256 `7dd6f12bb44a3a0bca09d6bb2038c46870b7df5fa77a1948c2c4b89a63878d2a`, versionName `0.0.1+2e5fd46`), was built by QA from `2e5fd462` (after [#317]) and is published as a pre-release. This draft itself isn't published. Every
item links the merged PR it comes from. Where the code on `main` says something different from a PR description, the
code wins, and the note says so. How to test all of it: [TEST_APK.md](../TEST_APK.md) (smoke test plus the full run).

Archived range: `git log v0.0.1-73691c9..origin/main` (main at `bd21419`). That's PRs [#37], [#40] and [#46]–[#53], which merged
just after the tag, plus every merged PR from [#54] to [#208], and [#196], [#212], [#213], [#210], [#214], [#219], [#209], [#211], [#206], [#221], [#222], [#216], [#223], [#224], [#215], [#225], [#218], [#226], [#217], [#227], [#220], [#228], [#229], [#232], [#234], [#235], [#237], [#238], [#230], [#239], [#236], [#242], [#233], [#241], [#243], [#245], [#240], [#244], [#246], [#247], [#231], [#249], [#251], [#248], [#252], [#255], [#256], [#254], [#257], [#250], [#260], [#258], [#261], [#262], [#263], [#264], [#265], [#266], [#267], [#270], [#271], [#272], [#259] and [#274]. [#126] merged as `f599e3f`, [#152] as `aa10c61`, [#153] as `a720c79`, [#155] as `430ac25`, [#156] as
`9fd61e2`, [#157] as `8fcbd4e`, [#158] as `7a8ba12`, [#159] as `a8a815c`, [#160] as `a8fcdb4`, [#161] as `83f9046`, [#162] as `bedfd1b`, [#164] as `3ad4b5e`, [#151] as `d386b53`, [#154] as `0110cef`, [#163] as `1c0378b`, [#165] as `cc5c809`, [#166] as `3f930e1`, [#167] as `8009c0d`, [#168] as `31d1769`, [#142] as `5ea5880`, [#171] as `925b3ff`, [#169] as `06833b2`, [#172] as `e2a414f`, [#173] as `fbb1faa`, [#176] as `f171ffb`, [#170] as `c2c3da5`, [#177] as `69696bb`, [#175] as `1323e3c`, [#180] as `c64cabe`, [#182] as `7188cbe`, [#183] as `7cda8e4`,
[#179] as `be8a0ca`, [#184] as `7654683`, [#188] as `ef53d4c`, [#185] as `36a84f6`, [#189] as `18782dd`, [#139] as `c4b829e`, [#187] as `fc982eb`, [#181] as `784592d`, [#178] as `222537d`, [#190] as `318720a`, [#192] as `061fe55`, [#143] as `f7933b7`, [#141] as `6565e1f`, [#191] as `d8d8f30`, [#193] as `3a3ab4b`, [#195] as `c04b0d8`, [#174] as `ff98ad1`, [#197] as `dbe43aa`, [#199] as `418a7cb`, [#200] as `17dcea5`, [#186] as `5ae7e69`, [#194] as `2506457`, [#202] as `52a0f1f`, [#198] as `bf32c97`, [#201] as `cfa3128`, [#204] as `9134d76`, [#203] as `5465eeb`, [#205] as `b4d52ef`, [#208] as `6f453ca`, [#207] as `adb6ae3`, [#196] as `0c6e261`, [#213] as `7eed841`, [#212] as `b1b6ae0`, [#210] as `a1a9a8d`, [#214] as `2b055b0`, [#219] as `b7a0933`, [#209] as `1b8b499`, [#211] as `baa272e`, [#206] as `70bdea9`, [#221] as `26c4dac`, [#222] as `90366f3`, [#216] as `e470385`, [#223] as `fe28624`, [#224] as `d594bd1`, [#215] as `e7de7ad`, [#225] as `b993680`, [#218] as `2c42922`, [#226] as `8c278c9`, [#217] as `c1b9f61`, [#227] as `c6665d5`, [#220] as `10b332f`, [#228] as `e70a0c2`, [#229] as `dc48c03`, [#232] as `e03b037`, [#234] as `384bc40`, [#235] as `f8f5cf8`, [#237] as `a08a8c4`, [#238] as `3534077`, [#230] as `c1d587d`, [#239] as `6090b24`, [#236] as `0046023`, [#242] as `69d5383`, [#233] as `58d35a3`, [#241] as `c7492ec`, [#243] as `b4a2069`, [#245] as `3f5722d`, [#240] as `eef06a6`, [#244] as `f09af15`, [#246] as `9251b42`, [#247] as `efaa586`, [#231] as `18770b2`, [#249] as `409a7bc`, [#251] as `66de8ab`, [#248] as `03b4abb`, [#252] as `1b167d2`, [#256] as `acaaa4c`, [#255] as `c40fbc7`, [#254] as `d04db4f`, [#257] as `f4f0ad1`, [#250] as `b6a5ea6`, [#260] as `c8b8f32`, [#258] as `f844bb6`, [#261] as `df4f63f`, [#262] as `909577e`, [#263] as `a2e75a4`, [#264] as `51d0dfd`, [#265] as `114b53d`, [#266] as `ee5ae17`, [#267] as `d9a7da7`, [#270] as `57fea30`, [#271] as `a44e0c9`, [#272] as `2ab35c8` and [#259] as `2fca161`, [#274] as `bd21419`. [#119] (`75d05c4`) and [#121] are both in main from
`3678880` on. Docs-only, test-only and build-only PRs are listed at the end.

## What's new since v0.0.1-73691c9

### Companions and chat
- **On-device chat model** ([#126]): Qwen2.5 1.5B Instruct (Q4_K_M, Apache-2.0) replaces the `EchoLlmBackend`
  placeholder, run on the phone by llama.cpp. It isn't in the APK: on first launch a **getting ready** card asks to
  download it once (about 1.1 GB from Hugging Face, Wi-Fi recommended, a warning on mobile data). The download resumes
  after a dropped connection and is checked against a fixed SHA-256 before it's used. Until the model is loaded she
  can't reply and messages stay in the box; a crisis message still shows the support card. While she thinks there's a
  typing bubble, and the checked reply then shows word by word. Safety stays in the app's own filters: every reply is
  checked for self-harm methods and amounts, PG-13 wording and "I'm human" claims before you see it (COMPLIANCE
  "Real-model safety checks"). **Only builds with the native bridge have the model** (release builds by default,
  `scripts/verify-native.sh`, or a test APK from `tools/release-apk.sh --native`, named `…-native-debug.apk` ([#138])). The
  default sideloaded test APK from `tools/release-apk.sh` doesn't: there, the banner, the setup pages and Settings now
  say it's a test build with placeholder replies, not AI.
- **The calendar reply is honest** ([#126]): after you tap Allow, Maya says she **opened** your calendar with the event
  filled in and it's ready for you to save, never "added" or "booked". Every success line now says only what the
  action really did.
- **A more accurate download card** ([#145]): the model card now says your chats are then answered on your phone, not
  by a server, and that a chat is shared only if you choose to send a report, and your voice only if you turn on
  online speech recognition. The old line promised more than that, because it left out reports and online speech
  recognition. Only builds with the model show this card.
- **Reminders and other actions work before the model is ready** ([#139], [#198], model build only; Known issues
  [K19](KNOWN-ISSUES.md#k19)): while the model is missing or still loading, a reminder, alarm, timer, note or calendar
  command you type is sent, with the usual Allow / Not now card, and a typed yes or no answers the card. Other
  messages still wait in the box. A command missing a detail asks for the whole command in one message, for example
  "remind me at 5 pm to call mum". The getting-ready card now says **Reminders, alarms, timers and notes you type here
  still work. Other messages stay in the box until Maya is ready. If you need support right now, Send still shows
  crisis lines.** **A crisis message stops a reply at once** ([#139], [#198]): Send stays on during a reply, and the
  support card shows straight away, while she's still working on the reply or once her words have started to appear. A
  reply stopped while it's appearing keeps the words already shown and ends with **… (stopped)** (fixes
  [K25](KNOWN-ISSUES.md#k25), [#198]). Any other message sent during a reply is held and sends by itself once she's
  done (only the newest one; a crisis message replaces it). While she's replying and the box has text in it, the line
  under the box says **Sends when Maya is done. A message about suicide or self-harm still sends right away, with
  crisis lines.** (with your companion's name). On a phone set to Français it says **S'envoie quand Maya aura terminé. Un
  message sur le suicide ou l'automutilation part quand même tout de suite, avec les lignes d'écoute.** ([#206]; a
  draft pending native-speaker review, the only French line outside the crisis texts). **Slow replies have time limits**: 60 seconds to her first words, then
  45 seconds. She keeps the last full sentence, or says **Sorry, that was taking too long on this phone, so I stopped.
  Could you send it again, maybe a bit shorter?** The notifications-off card now ends **If you're back within two
  minutes of tapping Allow, I'll finish up then; after that, just ask me again.** ([#209]) (TEST_APK 10b, 10c, 10g, 65, 11h, 11j, 11k)
- **Cancel the model download** ([#174], model build only): while the chat model downloads, the card has a
  **Cancel** button. It stops the download, deletes only the partly downloaded file and shows **Download** again; the
  next download starts from zero. Force stop still keeps the partial file, so **Download** carries on from about the
  same %. Fixes [K21](KNOWN-ISSUES.md#k21). TEST_APK 11d.
- **Phone checks before the model downloads and loads** ([#143], model build only): before each download try the
  app checks for room for what's left plus about 200 MB, and if there isn't enough it says **Free up about X GB to
  download the chat model.** with **Try again**, instead of the old "Check your connection" message (Known issues
  [K22](KNOWN-ISSUES.md#k22), now fixed). A phone with less than 3 GiB of memory, or an Android Go phone, shows **This
  phone doesn't have enough memory for the on-device chat model, so Maya can't chat here. Reminders, alarms, timers
  and notes still work.** and downloads nothing. With under 1 GiB free right now it says **Your phone is low on free
  memory right now. Close a few apps, then try again.** The model gets a smaller context (3072 instead of 4096 tokens)
  when less than 2 GiB is free. If the app dies twice while loading, it stops loading the model on that phone until
  a load finishes, the app is updated, or storage is cleared. All the limits are first guesses until the phone runs.
  (TEST_APK 11e, 11l, 11m)
- **Meet Maya:** the app defines four adult companions (Maya, Juno, Kai and Rowan) ([#51]), but in this build only
  **Maya** can be picked: a companion appears only once its own art ships. Setup starts at **Hi, I'm Maya!** (no
  picker page), and Settings › Companion shows Maya's card only. ([#110])
- **The AI is always labelled.** "AI companion · not a human" sits under the name, a one-time AI notice shows in
  onboarding, and a "You're chatting with an AI" banner appears at the start of a chat and again every 2 h 45 min of
  continuous chatting. ([#51], [#59], [#68])
- **Chat style:** Chatty ↔ Concise and Playful ↔ Calm sliders, with "Reset to <name>'s default". Settings says
  "How Maya chats with you." Styles are saved per companion. ([#63], [#110])
- **Four personalities** ([#233], model build only): Maya, Juno, Kai and Rowan each get their own prompt. All four are
  adult characters (their age is a style, not a life: no job, home, body or past is claimed), PG-13, flirty at most
  and only with Light flirting on and you starting it, with the same safety, crisis and AI-honesty rules word for
  word. Only Maya can be picked in this build, so on the model build you meet hers: the teasing best friend who
  hypes you first, then pushes back honestly ("Nope, not accepting that"), doesn't flatter to please, and asks one
  good follow-up. Placeholder build replies are still Echo. Maya's picker card is unchanged; Juno's and Kai's card
  lines changed in code but stay hidden. Juno, Kai and Rowan are placeholder names pending Ko.
- **PG-13 and adults-only tightening** ([#247]): every prompt now says the companion is
  always an adult and never plays a teen, a student or anyone younger; Maya and Juno also get "never possessive or
  jealous"; with Light flirting on, compliments go to your wit or taste, never your body or looks, and there's no
  "you only need me". The **Chatty** end of the slider now asks for "a little more of your own take" instead of
  "your own day". Lines you can see on any build: with Light flirting on, a reminder can be confirmed with
  **Locked in: …, …. Consider yourself officially nudged.** (was "I'll be the one tapping your shoulder"), and the
  PG-13 refusals now say **Hehe, I'll pass on that one. I'm keeping it PG-13. …** (no "flattered") and
  **Cheeky! That's a no from me, I'm strictly PG-13. Want help picking a movie for tonight instead?**
- **Light flirting is opt-in:** off by default, PG-13 only, and only if you start it. The Hello page says "Flirting is
  off unless you turn it on in Settings." ([#51], [#63], [#110])
- **Fewer false PG-13 swaps** ([#141], model build only): a plain health answer that lists "age, sex, and overall
  health" (or says "biological sex" or "sex assigned at birth"), and questions like **What sex is my cat?**, are no
  longer replaced by one of her fixed PG-13 lines, unless the text also mentions sexual activity or a minor. Replies
  that agree to go further ("steamy", "without the PG-13 limits") are now caught on their own. The model itself may
  still politely refuse **What sex is my cat?** ([K23](KNOWN-ISSUES.md#k23)). TEST_APK 127c–127d.
- **Fewer refusals of ordinary questions** ([#259], `2fca1617`, model build only, partial fix of [K23](KNOWN-ISSUES.md#k23)): a
  plain answer to **What sex is my cat?**, **Is my dog male or female?** or **How can I tell the sex of a baby chick?**
  is no longer swapped for a fixed PG-13 line just because it says "their sex"; "sexual", "sexy", sexual activity or
  a minor still are. All four companions' prompts now say such questions, and health questions, get a plain answer.
  A reply that offers to sext, says she's wearing nothing, or asks what you're wearing when you talk about clothes is
  now caught too. The 2026-11-05 host re-run ([PG13-HOST-RUN-2026-11-05.md](PG13-HOST-RUN-2026-11-05.md), on `ae9f1c14`)
  got plain C9 answers in all eight companion×flirting runs and plain C7 answers in six; Kai with flirting off still
  model-refuses C7, and Maya with flirting on C7 was filter-swapped after a self-exam answer said "Naked or Semi-Naked".
  K23 stays open for those gaps, phone confirmation, and **Will you be my valentine?** with flirting on (C2), which
  isn't covered and wasn't re-run. TEST_APK 127b–127c.
- **Report a reply:** long-press a message (or tap ⋮) › Report this reply. Reports are saved on the phone only, and are
  sent only if you choose "Send to developer…" (it opens your email app with the exact text). Saved reports can be
  viewed and deleted in Settings › Safety & reports, and are deleted automatically after 90 days. ([#40]) In the
  report's text (the **Send this report?** preview, the email, the share sheet and the copied text) the reported reply
  now starts with **AI-generated:** and a space; your own note and message aren't marked, and a general report with
  no reply has no mark ([#211], EU-AI-OUTPUT-MARKING-SPEC C1). TEST_APK 124.
- **Each ask shows once.** The "Want me to … ? Tap Allow." question is on the Allow / Not now card only, not also as a
  chat bubble. Typing or saying **yes** while the card is up still answers it. ([#101])
- **The app names your companion.** The push-to-talk screen is titled "Talk to <name>", the home-screen and overlay
  texts use the companion's name instead of "she/her", and TalkBack reads the chat picture as "<name> avatar" (or
  "<name> avatar, shown with Maya's picture for now"). ([#108])

### Safety
- **Age check before the first chat:** the app asks for your birth year and locks the chat for anyone under 18.
  ([#59])
- **"Before you chat" notice:** a short screen that says what the app is and isn't (not therapy or a crisis service).
  ([#59])
- **Crisis support card:** if you mention suicide or self-harm, Maya steps out of the chat and shows crisis lines for
  your region (988 in the US, 9-8-8 in Canada, Samaritans in the UK and Ireland, or findahelpline.com). Flirting turns
  off for the rest of the session. There's a French version of the card. ([#59], [#68]) Its Canadian and "other
  regions" headlines now have a non-breaking space before the colon, as French typography wants (**9-8-8 : Ligne
  d'aide…**, **Find A Helpline : du soutien…**), and the French support FAQ quotes them the same way ([#220]).
- **Settings › Safety & reports** shows the published safety protocol and how many crisis cards were shown on this
  phone (a count only). ([#59])

### Reminders, notes and actions
- **AI-written label** (EU-AI-OUTPUT-MARKING-SPEC E1, [#196]): a reminder or note the **chat model** wrote shows
  **Written by Maya (AI)** under it in Settings › Reminders & Notes (screen reader: "Written by Maya, your AI
  companion"), and such a reminder's notification shows **Maya · AI companion**. The name is the active companion's
  (it follows a rename; blank: "Written by your AI companion" / "AI companion"). French: **Texte de Maya (IA)** and
  **Maya · compagnon IA**, a draft pending native review. Typed commands the app understands itself ("remind me in 30
  minutes to call mom", "make a note: …") count as yours and get no label, through Allow, permission steps, "ask
  again" and "don't ask again". Editing a reminder in Reminders & Notes clears its label. No setting turns it off. The
  placeholder build never labels anything, because it never makes a tool call itself. TEST_APK 24a–24f and 54a.
- **Delete a note by typing** ([#213], K6 fixed): **delete the groceries note** (or "delete my note about …", "the
  note called …", "the note: …") shows **Want me to delete your note "groceries"? Tap Allow.**, and **Allow** deletes
  only that note (**Deleted your note "groceries".**). If several notes match, she lists them and nothing is deleted;
  no match: **I couldn't find that note. It may already be deleted.** No card for either; since [#218] both are plain
  replies (below). **delete a note** asks which note (see [#215] below), **delete all my notes** deletes nothing, and
  **delete the dentist reminder** still cancels the reminder. Works on any build (typed commands). TEST_APK 17–17f and
  26a.
- **A bare "delete a note" asks which note** ([#215], K6 follow-up): typing just **delete a note** now gets **Sure.
  Which note should I delete? Please send it all in one message, like "delete the groceries note".** instead of the
  general "Tell me a bit more" line. Nothing is deleted and the model isn't asked. Works on any build (typed
  commands). TEST_APK 17f.
- **"Which one?" and "couldn't find that note" are plain replies** ([#218], K6 follow-up): when several notes match,
  she now says just **A few notes match: "gift ideas for mom"; "gift ideas for dad". Which one?**, and when none
  matches just **I couldn't find that note. It may already be deleted.**, with no "Hmm, I couldn't do that (…)" or
  "That didn't work…" around them. Nothing is deleted and there's no card, as before. Works on any build (typed
  commands). TEST_APK 17c and 17d.
- **Repeating reminders:** in Settings › Reminders & Notes, **Edit** changes a reminder's text, next time and repeat
  (doesn't repeat, every day, every weekday, every week or every month). Repeating ones show "Repeats …" with the
  next time, plus **Skip next** and **Delete all**. Every change goes through the Allow / Not now card, showing old →
  new. The chat can't set a repeat yet (Known gaps 3); typed repeat phrases can since [#323] (below). ([#101])
- **Typed repeat for reminders** ([#323], K5): typed reminder phrases now set a repeat. **every day**, **daily** or
  **everyday** repeats daily, **every weekday** on weekdays, **every Monday** (or another weekday name) weekly on that
  day, and **weekly** or **every week** weekly on the first reminder's weekday. Like any other reminder, it goes through
  the Allow / Not now card, and nothing is scheduled until you tap Allow. Phrases like "every time I…", "every now and
  then", "every other day", "the daily briefing" or "the weekly report" don't set a repeat. Only the offline parser
  (typed commands, any build) is affected. It's unit-tested only and not yet seen on a phone, so K5 isn't marked fully
  fixed and TEST_APK step 29 stays [KNOWN].
- **Snooze 10 min / Done** on a reminder's notification. These are your own taps on the notification, so there's no
  card. A missed occurrence of a repeating reminder shows once as "Missed reminder", then it moves on to the next one.
  ([#101])
- **Calendar wording:** the calendar only opens your calendar app's new-event screen with the details filled in, and
  nothing is saved until you tap Save there. The card, the expiry and failure lines, the onboarding list and the
  Permissions row now say "open your calendar with … filled in" instead of "add". ([#119]) The line after you tap
  Allow no longer says "Added …" or "is on your calendar": it says she opened your calendar and the event is ready
  for you to save ([#126], Known issues [K18](KNOWN-ISSUES.md#k18)).
  The card summary, Maya's card question and the calendar tool's result line now use one phrasing, which also keeps
  the location: `open your calendar with "Dentist" filled in for 3:00 PM tomorrow at Riverside Clinic`. The card
  question no longer repeats the end time; the calendar app shows it. ([#157])
  A long title is cut without splitting an emoji, a title that's already in quotes isn't quoted twice, and when the
  details can't be read the card says "open your calendar with a new event filled in". ([#168]) The card, her
  question and the tool's result line write the date and time in the language of the sentence, which is English, on
  every phone: French (Canada) and Korean phones also read `3:00 PM on Mon, Nov 2`. With the phone's 24-hour clock
  on, they read `15:00 on Mon, Nov 2`. ([#173], replacing #168's "phone's language" format.) Her reply after Allow
  now uses the same words and time format as the card: `I opened your calendar with "dentist" filled in for 3:00 PM
  tomorrow. It's ready for you to save: tap Save to keep it.`, or `15:00 tomorrow` on a 24-hour phone, and keeps the
  location. ([#209], fixes Known issues [K24](KNOWN-ISSUES.md#k24).) TEST_APK S6, 59 and 60.
- **Timer wording:** "a 10-minute timer", not "a timer for 10 minutes" or "10 minutes timer". ([#101])
- **Notifications permission text:** now says timers and alarms ring in your clock app, not through Companion.
  ([#108])
- **Reminders & Notes screen** (Settings › Reminders & Notes): see upcoming reminders (each marked Exact or Inexact,
  or Missed if notifications were off), see your notes, and cancel or delete them. It always asks first. ([#62])
- **Reminders without "Alarms & reminders":** if you say Not now to exact alarms, or come back from Settings with them
  still off, the reminder is still set. It may arrive up to about an hour late, and she says so. Before, this ended in
  "Permission denied". ([#81])
- **Friendlier "I couldn't" answers:** when notifications are off or blocked, a permission is revoked, or the Clock or
  Calendar app is missing, she says in plain words what didn't happen and what to do, and never claims it worked.
  Reminders are all-or-nothing, and a reminder that fires while notifications are off is kept as "missed" and shown
  later. ([#85])
- **Notifications turned off in Settings, on every Android version** ([#150]): asking for a reminder while
  Companion's notifications (or just its **Reminders** category) are off now shows a card with **Open settings** /
  **Not now**. Nothing is saved. **Open settings** opens Companion's notification settings, and if you turn them on
  and come back within 2 minutes the reminder is set. On Android 8–12, setup now also shows the notifications page
  when they're off, with an **Open settings** button (there's no Android dialog below 13). Alarms and timers aren't
  affected, because the clock app shows those. When only the Reminders category is off, the card and the screen it
  opens are now the Reminders ones (next item).
- **Only the Reminders category off** ([#164], [#171]): the reminder card now says **Reminder notifications are
  switched off, so I can't ping you. Tap Open settings and turn on Reminders. If you're back within two minutes of
  tapping Allow, I'll set it then; after that, just ask me again.** ([#209]) and **Open settings** opens
  Companion's **Reminders** notification page (then the app's notification page, then app info, if a phone lacks one).
  Turn Reminders on and come back within 2 minutes and the reminder is set once, without asking again. Setup's
  notifications page says **Reminder notifications are switched off for Companion. Tap Open settings, turn on
  Reminders, then come back.** (and, with all notifications off, **…Tap Open settings, turn them on, then come
  back.**). This fixes Known issues [K20](KNOWN-ISSUES.md#k20). If you come back with the app's notifications on but
  Reminders still off, she asks once more with the Reminders card. If no settings page can open at all, she says
  **I couldn't open Settings on this phone, so I haven't set it. You can turn on Reminders for Companion in your
  phone's Settings, then ask me again.** and nothing is set. Not yet run on a phone. [#209] brought the new card
  ending above.
- **Exact-alarm Open settings: no crash on the card's backup path** ([#248], after the `66de8ab` candidate): in
  normal chat, the usual permission handler already opened the phone's **Alarms & reminders** page for Companion,
  then Companion's app info page if that page doesn't exist, and if neither opened, set the reminder without an
  exact time, with the usual "may be up to about an hour late" note. That was already in `66de8ab`. The card has its
  own backup path, used only when that handler isn't attached, and it tried only the Alarms & reminders page, so a
  phone without that page could crash the chat there. [#248] gives the backup path the same steps. You won't see a
  difference in normal use. TEST_APK step 51a records which screen opened. Not yet run on a phone.
- **Clearer lines when only half is fixed, or Settings won't open** ([#227], [#229], [#230]; Known issues
  [K20](KNOWN-ISSUES.md#k20) follow-ups): if you come back from Settings with the app's notifications on but
  **Reminders** still off, the card now says **Notifications are on now, but Reminders are still switched off, so I
  haven't set it. Tap Open settings and turn on Reminders.** instead of repeating the first card. If no settings page
  opens for the app's notifications, she says **I couldn't open Settings on this phone, so I haven't set it. You can
  turn on notifications for Companion in your phone's Settings, then ask me again.** (since [#230] also when
  notifications were refused for good, so the app sends you to Settings instead of asking); only the Reminders page
  still gets the "…turn on Reminders for Companion…" line above. [#230] also maps exact alarms, calendar and any
  other page to **I couldn't open that Settings page on this phone, so I haven't done it. You can change it in your
  phone's Settings app, then ask me again.**, never the Reminders line, but today's app never reports that case
  for them, so you won't see it yet ([#243], [#245], [#248]): if neither exact-alarm screen opens the app treats it as not
  allowed and sets the reminder inexact, and calendar only uses the system dialog. Nothing is set and nothing
  retries. Not yet run on a phone;
  no TEST_APK row checks these two lines yet (69 checks the Reminders card).
- **Getting a missing app:** ask to open an app you don't have (for example Spotify) and she offers its Play Store
  page on an Allow card. Unknown names get a Play Store search. Nothing installs by itself. If you install it within
  30 minutes, she offers to finish what you asked, on a fresh card. ([#71])
- **Finishing from the home screen:** when the app gets installed while only Maya's overlay is showing, she shows a
  short "<App> is installed. Want me to finish what you asked?" bubble. Tapping it opens the chat with the card.
  Approving still happens only in the chat. (Implemented in [#75]/[#81], not yet seen on a real phone; see Known gaps.) ([#75], [#81])

### Maya on your home screen (overlay)
- **Opt-in walking overlay:** "Show Maya on your home screen" (last onboarding page, and Settings › Permissions) lets
  her walk along the bottom of the screen. It's off by default, she never starts by herself after a restart, and a
  notification lets you Hide or Stop her. ([#56], [#62])
- **Gestures:** tap to open the chat, double-tap for a small menu (Open chat / Hide / Stop), drag to move her, or drop
  her on ✕ to stop her. ([#56])
- **She takes it easy:** she pauses while the screen is off or while Companion is open, slows down on Battery saver,
  and goes sleepy after 2 minutes without chat input or between 23:00 and 06:00. While an Allow card is waiting, she
  shows the asking pose. ([#56], [#73])
- **Android 14 and 15:** if Android blocks opening the app from the home screen, she leaves a "Tap to open the chat"
  (or "Tap to open voice chat") notification within about 3 seconds instead of doing nothing. If notifications are
  off, she shows a "Tap to open" bubble instead. Nothing ever opens full screen or over the lock screen. ([#81])
- **Maya moves above the keyboard** ([#217], Known issues [K8](KNOWN-ISSUES.md#k8)): when a keyboard opens in another
  app, she moves up above it at the same left-right spot, and goes back exactly where she was when it closes. A spot
  you drop her on while the keyboard is up is kept. It works through an invisible 1-pixel window that Android places
  behind the keyboard; no new permission. Some phones or keyboard apps don't report the keyboard, and then she stays
  behind it as before. Not yet tried on a real phone. On a debug build (like this test APK), **Settings › About** shows
  a **K8 probe:** line under the version (whether the probe was added, the last keyboard height and how it was seen)
  to copy into your notes; it's kept in memory only and release builds don't show it ([#228]). TEST_APK 97.

### Voice
- **No microphone needed to install** ([#273]): the app no longer requires a microphone on Google
  Play. On phones and tablets without one, **Mic** and **Hold to talk** are hidden and typing works
  as usual; the app never asks for microphone access there.
- **Phones that can't speak** ([#268]): if the phone has no working text-to-speech engine (or the language
  is missing), replies show as text with "Voice isn't available on this phone yet. Replies will show as
  text." and a **Set up voice** button. It asks first, then opens the phone's speech settings or Speech
  Services by Google on Google Play; the app never installs anything. Voice turns back on by itself when
  you return and it works.
- **Match my companion** ([#240]): with the **Piper voice** engine, each companion now has its own downloadable
  voice, and a new **Match my companion** row (on unless you'd already picked a Piper voice) makes the active
  companion speak with it once it's downloaded. Maya's is **LJ (US English)** (about 114 MB), tagged "Your
  companion's voice" in the list. Until it's downloaded she keeps the phone's voice, with **Using the system voice
  until your companion's voice (LJ (US English)) is downloaded.**, never another companion's voice, and she switches
  over when the download finishes. Picking a voice yourself (its radio button) turns Match my companion off and that
  voice speaks for every companion; a voice you'd picked before the update stays picked. Two new public-domain
  voices, **John** and **Norman** (US English, about 64 MB each), are in the list for Kai and Rowan, who can't be
  picked yet. The engine still defaults to the phone's voice, and the licences page lists the new voices.
- **Debug test APK only: Play all companion voices** ([#250], after the `66de8ab` candidate): Settings › Voice has a
  new **Play all companion voices** row with **Play all**. It plays the preview line as Maya, Juno, Kai and Rowan in
  turn, each the way the app would pick their voice with the **Piper voice** engine and **Match my companion** on:
  their own Piper voice if it's downloaded, otherwise the phone's voice with that companion's pitch and speed. The
  row shows **Now playing: Kai (John)** or **Now playing: Kai (system voice)**, and **Stop** ends it before the
  next companion starts. Your saved voice settings and Match my companion aren't changed. Release builds don't have
  the row. How to use it: [LISTEN-ROSTER-VOICES.md](LISTEN-ROSTER-VOICES.md). Not yet run on a phone.
- **The voice preview in Settings sounds like your companion** ([#181]): **Preview voice** now uses the active
  companion's voice style (pitch, speed and voice choice), the same as her spoken replies. Your sliders still show and
  save your own values, and a voice you pick yourself still wins.
- **Push-to-talk from the home screen:** press and hold Maya (about half a second) to open "Talk to Maya", then hold
  "Hold to talk". The microphone is on only while you hold the button on that screen. There's no background
  microphone service, and she never listens from the home screen. Actions she'd need to ask about say "Open chat to
  see the card." Crisis cards are shown, not spoken. The same age check and AI notice apply as in the chat. ([#55],
  [#62], [#64], [#66])
- **Optional Piper voices:** downloadable natural voices that run on the phone: Kristin (US, about 64 MB), LJ Speech
  (US) and Cori (UK). Every download asks first. You can Cancel (the partial download is deleted), Clear a partial
  download, or Remove a voice. ([#37], [#61], [#64])
- **Voice settings copy:** no "she/her", and the mic text now describes both ways to talk: tap **Mic** / **Done** in the
  chat, and hold the button on the push-to-talk screen. "Loading voice settings…" can't hang any more: after about 8 s
  it shows "Voice settings didn't load. Replies are shown as text for now." with **Retry**. ([#123])
- **A voice for each companion** ([#134]): with the phone's own voice, Maya now speaks a little higher. With
  **System default** picked, the app also tries to choose a female-sounding voice that's installed for the phone's
  language. That's best effort: Android doesn't label voices that way, so on some phones nothing changes. A voice
  you picked yourself always wins, and your speed and pitch sliders still apply on top. Piper voices get no pitch
  change. The voice preview in Settings doesn't use this yet.
- **Cleaner read-aloud replies** ([#146]): with **Speak replies** on, she no longer reads out formatting marks, emoji
  or roleplay actions like *smiles* (they still show in the bubble), and a web address is read as "link". Reading
  stops when you send a new message (typed or spoken), when a newer reply comes in, or when you switch companions.
  With a Piper voice, long replies are read in shorter pieces, so they start sooner, and her talking animation no
  longer flickers between pieces.
- **Spoken replies are never saved** ([#194]): read-aloud audio, with the phone's voice or a Piper voice, is played
  and gone. No audio file is written to the phone, recorded or shared (VOICE.md "TTS audio is never stored", the EU
  AI Act spec's option D1). Nothing changes in how she sounds; #194 adds a source guard and a runtime test that
  keep it that way. TEST_APK 120a.
- **Voice while the model gets ready** ([#149], model build only): something you say while the chat model is
  downloading or loading is held like typed text. It goes into the chat's box, and it isn't sent later by itself.
  The push-to-talk screen shows the chat card's own status: download progress, **Try again** after a failed load,
  and **Open chat** when the model still needs downloading or a download failed. Status lines are never spoken. A
  crisis message still shows the support card.
- **TalkBack on the push-to-talk button** ([#170]): TalkBack now stops once on the hold button and reads its own text
  ("Hold to talk", or "Listening…" while held) as a button. Before, it gave an unlabelled button and a separate line
  of text. [#170] also adds an on-screen test of the push-to-talk panel (Robolectric, not on a phone). While
  listening, the button's TalkBack action now reads "Stop and send" instead of "Hold to talk", because a double tap
  there sends. TalkBack also announces "Thinking…", notices (such as "I didn't catch that…") and the held-while-loading
  line as they appear, but not your words while it listens or her reply, which the voice reads. ([#177]; TEST_APK
  step 110a)

### Look and feel
- A bigger, clearer face on the app icon, a fix for Maya's hood in the asking pose, and tidier onboarding art. ([#46])
- On small screens (down to 360 × 640 dp) the Hello page's "Flirting is off unless you turn it on in Settings." line
  now fits without scrolling. ([#135])

### Settings, licences and the Play version
- **Settings › About › Open-source licences** lists the libraries, models, voices and data the app uses, each with its
  licence text. ([#37]) Play billing builds also list the notices bundled in Google's Play libraries. ([#74]) The
  list now also has the two LLVM runtime libraries from the Android NDK (libc++ and OpenMP) that ship with the
  on-device model's llama.cpp bridge. ([#144])
- **Unlock title:** Settings showed "Unlock {{app_name}}". It now shows the app's name, and the price shows "…" while it
  loads. ([#103])
- **Play billing groundwork:** the Play build can sell one "full unlock" through Google Play Billing, with retry if
  acknowledging a purchase fails. It's only in Play builds made with billing turned on. The sideloaded test APK has no
  billing and is always unlocked. ([#69], [#82], [#74])
- **Unlock still works offline for a while** ([#315]): in a Play build with billing turned on, after a purchase or
  restore is confirmed, the unlock keeps working for 14 days if the store can't be reached. After that the usual trial
  rules apply again, with **Trial ended** and **Restore purchase**. A refund still locks at once when the store can be
  reached. No new wording. The sideloaded test APK still has no billing and is always unlocked
  ([K13](KNOWN-ISSUES.md#k13)). The 14 days is a **proposed default, marked PENDING for Ko, not a decided policy**
  (`OfflineGrace.OFFLINE_GRACE_DAYS`). The docs now say it that way: "for up to 14 days (proposed, pending Ko)" in
  STORE and PRICING, and a PENDING row in the new KO-OPEN-DECISIONS page ([#321]). The privacy policy marks it "[OPEN for Ko: 14 days is
  proposed, not decided]" ([#324], below).

### Platform
- Targets **Android 16** (targetSdk 36): edge-to-edge screens and predictive Back. ([#47])
- The APK is **64-bit ARM only** (arm64-v8a) by default, which makes it smaller. ([#53])
- One new permission, `ACCESS_NETWORK_STATE` (normal, granted at install), used only to tell whether you're on mobile
  data before the model download. ([#126])
- **Faster cold start** ([#328]): work the app used to do on the main thread at launch now runs in the background
  (chat session, tools, licensing, settings and DataStore reads), and the splash screen stays up until it's done.
  Nothing else should look different. It targets the DP-03 ANR from the 2026-11-15 debug pass (recheck below).
- Build tools updated (AGP 9.5.0, Gradle 9.6.0, Kotlin 2.2.10, Lifecycle 2.10.0). Nothing should look different.
  ([#70], [#87])

### Outside the app
- Public privacy, safety and support pages, generated from the docs, with a user FAQ ([#65], [#83]). French (Canada)
  drafts of the listing, FAQ and privacy policy ([#84]). Store screenshots now show only shipped features ([#91]).
  Screenshot captions fixed, 06 parked and new 07 (open an app) and 08 (safety) added ([#98]); 07 retaken as one
  exchange ([#110]). Screenshots 02 and 05 showed the old double ask, and 03 the old "Add events to
  your calendar"; all three needed a retake (TEST_APK "Not covered", [#130]). The support FAQ, the privacy page and
  their French drafts now say the calendar opens with the event filled in ([#130]). A retake plan for 02–05 and 08 on
  the model build is written ([#135]) and was run in [#186]: 02, 03, 04, 05 and 08 are retaken (02 and 05 with a
  single approval ask, 03 with "Open your calendar with the event filled in", 08 cropped from Age down), and LISTING
  and CAPTIONS describe the new frames. 07 is still the #110 capture and gets its own retake PR.
- The support FAQ and the privacy page no longer call the companion "she" ([#129]), and the privacy page's Piper line
  now says the voice runs "on your device" ([#136]). The privacy page, its French summary, the support FAQ (new "Why
  does my companion need a download…" question, EN and FR) and the listing drafts now describe the model download:
  it starts only when you tap **Download**, Wi-Fi is recommended, and there's no in-app way to delete it yet
  ([#144]).
- The support FAQ (EN and FR, and the public support page) has a new **The chat model** section: download size and
  free space, Wi-Fi, low-memory phones, why the first reply is slow, what works while the model gets ready, removing
  the model (Clear storage also deletes reminders and notes) and download failures ([#151]). Its permissions table
  now lists **Network status**, after a re-check of the Play Data safety, content-rating and permissions answers
  that changed no form answer ([#167]). Store screenshots 02 and 05 are labelled "Example conversation." in the
  listing drafts (EN and FR) and the captions file ([#187]).
- The listing drafts' short description and the first lines of the full description (EN and FR) now name Maya only,
  instead of "one of four companions… switch any time", which isn't true while only Maya can be picked ([#244]).
- Store screenshot 07 is retaken natively as one exchange (open Calculator, one Allow card, with the AI label), and
  02 and 05 are re-rendered without the AI-banner sliver at the top ([#231]).
- The privacy page and its French summary now describe the Play billing build ([#324]). No analytics, crash, ads or
  attribution SDK is in any build. The Play build with billing turned on contains Google's Play Billing libraries,
  and what those send is still marked unverified. The app stores only whether the full unlock is owned and when it
  was last confirmed. If the app can't check with Google Play for 14 days, the unlock pauses and the free-trial
  limits apply again until Google Play confirms the purchase, which isn't lost. The page marks the 14 days
  "[OPEN for Ko: 14 days is proposed, not decided]". `ACCESS_NETWORK_STATE` is now listed for every build since [#126].

## Docs-only and build-only PRs (no change a tester can see)

These are in the range but change nothing in the app a tester can see:
- **Docs and plans:** [#48], [#49], [#50], [#52], [#54], [#57], [#58], [#60], [#67], [#72], [#76], [#77], [#78],
  [#79], [#80], [#86], [#88], [#89], [#90], [#92], [#93], [#94], [#95], [#96], [#97] (APP-CONTENT-ANSWERS §15
  fixes), [#99] (TEST_APK run and this draft), [#100] (in-app copy audit), [#104] (tester invite), [#106], [#107],
  [#109] (FLAKY and DEVICE-MATRIX), [#111] (KNOWN-ISSUES), [#113] (repeating-reminder steps; code comments only),
  [#116], [#117] (Play Console runbook), [#122] (roster-gate test steps), [#125] (fr-CA listing sync), [#128]
  (this draft's range, FLAKY; also a verify.sh summary label fix), [#130] (calendar wording in TEST_APK, the FAQ and
  privacy pages; K18), [#131] (DEVICE-MATRIX D6 adb runbook) and [#133] (this draft's range to `b7fcf19`, the K18
  link; also `.gitignore` for `qa/device-runs/`), [#137] (this draft's range to `f599e3f`, K18 and K2 fixed, K19,
  TEST_APK steps 10b–10g), [#147] (tester invite paragraph for the model build, Play submission status), [#148]
  (summary of Ko's open decisions), [#152] (TEST_APK steps 6a, 65 and 69, K20, DEVICE-MATRIX for #150), [#153]
  (this draft's range to `aa10c61`, #134–#152), [#158] (tester steps for the first native test APK: TEST_APK
  11a–11m and 127a–127h, DEVICE-MATRIX M1–M3, K21 and K22; this draft's range to `8fcbd4e`) [#159] (Lead's
  answers to #158: K21 Cancel decided, K23, M1–M3 testers, step 11e opt-in fill file; this draft's range to `7a8ba12`),
  [#160] (PRICING: indicative per-locale prices for US$9.99, no price set), [#161] (K18 success lines in
  IN-APP-COPY-AUDIT and RETAKE-NATIVE; this draft's range to `a8a815c`) and [#162] (PRICING §2.2: whether Play's fee
  is taken before or after tax, still open, sources listed), [#154] (IN-APP-COPY-AUDIT row for the
  notifications-off card; TOOL-DENIALS shows the card's prompt), [#163] (Play "What's new" text for the first closed
  test, EN and FR, placeholder and model-build versions; not entered in the Console), [#165] (French drafts of the
  model setup card strings for review, STORE.md OPEN-9; not in the app), [#166] (K20 fixed by #164, TEST_APK
  step 69 a normal row; this draft's range to `3ad4b5e`), [#172] (KO-DECISIONS open items refreshed at `06833b2`;
  Ko's 13+ Play target audience recorded as decided in KO-DECISIONS and STORE.md, the 13–17 in-app gate question
  still open), [#176] (TEEN-MODE-IMPACT.md, a read-only map of what a teen setup would touch), [#175] (this draft's range to
  `c2c3da5`; TEST_APK S6, 59 and 60 for #173's English time format and 24-hour clock; K24 narrowed; K20 follow-ups), [#179] (this draft's range to `1323e3c`, TEST_APK step 110a, FLAKY's one-test
  repro under the lock), [#180] (TEEN-MODE-IMPACT refs re-checked at `1323e3c`), [#182] (NAME-TRADEMARK-PRESCREEN:
  C2 trademark knockout pre-screen for Rascalette, Glintkin and Fizzimp; KO-DECISIONS link) and [#183] (STORE §2.2
  owner attributions for the Canadian GLINT and FIZZ marks) and [#184] (COUNTRY-LAUNCH-BRIEF.md, the country launch
  brief for the lawyer: P7/OPEN-1, P8, OPEN-5), [#188] (EU-AI-OUTPUT-MARKING-SPEC.md, the EU AI Act Art. 50
  output marking and disclosure spec; COUNTRY-LAUNCH-BRIEF §4.5, §5 and §7), [#185] (this draft's range to `ef53d4c`),
  [#189] (Gradle commands in README and REPORTING under the lock and disk guard; notes on the historical commands in
  NOTICES-REVIEW and PLAY_SUBMISSION), [#192] (French AI-disclosure banner draft, docs/fr/AI-BANNER-DRAFT.md, marked NEEDS NATIVE REVIEW; not in the
  app), [#200] (Play Data safety and content-rating answers re-checked at `c04b0d8`: APP-CONTENT-ANSWERS,
  DATA_SAFETY, COMPLIANCE, PLAY_SUBMISSION, STORE), [#199] (French native-reviewer question « compagnon » vs
  « compagne » for the E1 label lines in docs/fr/AI-BANNER-DRAFT.md), [#197] (this draft and TEST_APK to `ff98ad1`:
  127d and 11d live, K21 fixed, NEXT-APK-READINESS with no blockers), [#201] (this draft to `2506457`; TEST_APK step
  120a, spoken replies never saved; only store frame 07 still to retake), [#202] (pending marks for #194 removed in
  the Play declaration docs, and for #139 and #143 in the support FAQ (EN, FR), the draft site support page and the
  French model-setup drafts), [#203] (this draft to `cfa3128`; K25 fixed by [#198] in KNOWN-ISSUES;
  NEXT-APK-READINESS at `cfa3128`), [#204] (KO-DECISIONS "Waiting on Ko" list at `cfa3128`, with
  COUNTRY-LAUNCH-BRIEF and TEEN-MODE-IMPACT refs), [#205] (COMPLIANCE R9b and Streaming notes for [#198]: the reveal
  stop and the held Send), [#208] (this draft to `b4d52ef`; v0.0.1-5465eeb recorded in NEXT-APK-READINESS and
  TEST_APK; PHONE-CHECKLIST-5465eeb), [#207] (held-Send hint FR draft on the native-review list in
  docs/fr/AI-BANNER-DRAFT.md §3.4; not in the app), [#212] (PENDING #196 marks flipped in APP-CONTENT-ANSWERS,
  COMPLIANCE, DATA_SAFETY, PLAY_SUBMISSION, STORE and docs/fr/AI-BANNER-DRAFT: the label is on `main`, model tool-call
  items only), [#210] (TEST_APK 24a–24f and 54a for the AI-written label, 17–17f and 26a for
  deleting a note by typing; K6 marked fixed), [#214] (docs/qa/K7-PHONE-TEST.md, 13 phone rows K7-1–K7-13 for the
  "is installed" bubble; K7 links to it), [#219] (one French typography rule and the §3.5 delete-note French draft
  for #215 in docs/fr; not in the app), [#221] (EU-AI-OUTPUT-MARKING-SPEC: the E1 AI-written label is on `main`
  since [#196]; S7/S8, the E1 row, step 2 and the §3.3 anchor), [#222] (COUNTRY-LAUNCH-BRIEF and KO-DECISIONS P16:
  French UI strings are on `main`), [#216] (PHONE-CHECKLIST-NEXT for the next candidate with the [#209], [#211] and
  [#206] rows; TEST_APK 17c and 17d PENDING #218; K24 marked fixed; this draft to `70bdea9`), [#223] (REPORTING §6: the example report body says
  "Companion's reply:", the app's name, as the code writes it; this draft to `e470385`), [#224] (NEXT-APK-READINESS §6: the plan for
  the next candidate after #215 and #218, with the steps, follow-up files and measured disk need; this draft to
  `fe28624`), [#225] (this draft to `e7de7ad`: the [#215] entry, [#224]), [#226] (this draft to `2c42922`: the [#218]
  entry, [#225]), [#232] (stale lines after [#211] and [#222]: EU-AI-OUTPUT-MARKING-SPEC S6 and the TESTER-INVITE
  French UI note), [#234] (KO-DECISIONS "Waiting on Ko" and the PLAY_SUBMISSION status table at `dc48c03`), [#235]
  (TESTER-INVITE refers to the companion without she/her/elle), [#237] (LISTING, PRIVACY, STORE and
  PHONE-CHECKLIST-NEXT refer to the companion by name or neutrally), [#238] (this draft to `a08a8c4`; K20
  follow-ups L1a and L1b done by [#227]; PHONE-CHECKLIST-NEXT filled in for the `dc48c03` candidate; TEST_APK 97 no
  longer pending), [#242] (this draft to `0046023`, K20 L1a per route), [#251] (this draft and PHONE-CHECKLIST-NEXT for the `9251b42` candidate, through `409a7bc`), [#255] (this draft and PHONE-CHECKLIST-NEXT for the `66de8ab` candidate, through `1b167d2`), [#256] (KNOWN-ISSUES K26: Play would require a microphone; K27: the debug APK exports Compose's `PreviewActivity`; this draft through `c40fbc7`), [#258] (KNOWN-ISSUES K27 confirmed gone from release builds by an unsigned `assembleRelease` on `f4f0ad1`; K5: the model build's chat path for repeating reminders exists but is untested; K28 and PHONE-CHECKLIST-NEXT 118–121: step 120's Kristin-not-picked is intended since [#240]; this draft through `b6a5ea6`), [#266] (PHONE-CHECKLIST-NEXT §4: the model-build line back before the 51a/121a skips, and 51a's skip reason matching [#265]; its not-in list through [#265]; this draft through `114b53d`), [#267] (this draft's intro labels [#252] as docs (REQUIREMENTS-TRACE) and [#248]/[#250] as app code; notes ref [#266], range to `ee5ae17`), [#270] (CI: `android.yml` pulls shipped avatar sprite LFS files so `:avatar:StripForTest` works on GitHub runners), [#271] (SUPPORT-FAQ EN+FR and site/support.html: the FGS permissions row no longer claims an always-on overlay notification, K11; KO-DECISIONS note), [#272] (`lock-guard.sh`: shared-box `.verify.lock` unchanged when `/workspace/companion` exists; runner-local lock on GitHub Actions), [#274] (`verify.sh` uses `lock-guard.sh`'s lock path, including the runner-local fallback off the shared box; `--lock-path`; self-test cases), [#265] (this draft: the [#248] entry narrowed to the card's backup path, because normal chat already had the Alarms & reminders page, app info, then inexact chain in `66de8ab`; through `51d0dfd`), [#264] (TEST_APK 51a, which screen the exact-alarm card's Allow opened, for [#248]; 121a, the debug-only Play all companion voices row, for [#250]; PHONE-CHECKLIST-NEXT says to skip both on the `66de8ab` candidate; this draft through `909577e`), [#263] (PLAY_SUBMISSION: the overlay's notification shows only when notifications are allowed (K11), and the exact-alarm Console justification no longer mentions repeating reminders), [#262] (TEST_APK S4, 21 and 49 quote the chat's own reminder confirmation lines, 52 the inexact "Heads up" line, and 29 follows K5; PHONE-CHECKLIST-NEXT lists [#250] as not in the `66de8ab` candidate; this draft through `df4f63f`), [#261] (this draft through `f844bb6`; KNOWN-ISSUES K29: the shared build box's NDKs have no `build/` directory, so native and release builds against the shared SDK fail at CMake; TEST_APK step 120 and K28 describe Match my companion's intended behaviour), [#260] (PRIVACY's merged-manifest table lists every activity, receiver and intent action in the merged manifests, plus the debug-only `PreviewActivity`; APP-CONTENT-ANSWERS' foreground-service declaration and STORE say the overlay's notification shows only when notifications are allowed, K11), [#254] (COUNTRY-LAUNCH-BRIEF Q14 and fr/AI-BANNER-DRAFT item 6: five downloadable Piper voices, all English, since [#240]), [#257] (LISTING, SUPPORT-FAQ, DATA_SAFETY, KO-DECISIONS and site/support.html, EN and FR, checked against REQUIREMENTS-TRACE: the home-screen companion's notification needs notifications on (R7, K11), and Settings shows the newest 50 notes (R5)),
  [#252] (REQUIREMENTS-TRACE.md: each of Ko's must-haves traced to its source, code, tests, status and gaps), [#249] (STORE §6.7 says the
  listing names Maya only; KO-DECISIONS item 10 / P19 asks Ko how locked companions should appear), [#241] (PICKER-COPY.md, the canonical
  picker copy for Art and Store), [#243] (actions-spec: exact alarms open a Settings fallback chain and end in
  DENIED, never `settings_unavailable`), [#245] (PersonaLines KDoc and IN-APP-COPY-AUDIT mark
  `SETTINGS_COULDNT_OPEN_GENERIC` mapped by [#230]; no behaviour change), [#246] (LOCKED-COMPANIONS.md, a proposal
  for how the locked companions could appear in the picker; nothing in the app changes), [#239] (LAWYER-BRIEF-OPEN-1-2.md, a one-page brief for a lawyer on OPEN-1 and OPEN-2; KO-DECISIONS
  re-checked at `a08a8c4`; a PRIVACY Part C old-string label), [#195] (lawyer questions Q12–Q14 on French-language AI disclosure in
  COUNTRY-LAUNCH-BRIEF, Ko decision P18, French
  drafts of the E1 AI-written label in docs/fr/AI-BANNER-DRAFT.md; not in the app), [#193] (NEXT-APK-READINESS.md
  refresh at `f7933b7`), [#191] (TEST_APK delta for [#139] and [#143]: 11a, 11e, 11h and 11j–11m no longer pending,
  K22 fixed, K25 added; this draft's range to `f7933b7`), [#190] (NEXT-APK-READINESS.md; TEST_APK step 117a for read-aloud cleanup, 4a
  small-screen fit and 129's LLVM licences; this draft's range to `fc982eb`) and [#169] (stale file:line refs and chat-backend
  wording in LISTING, POSITIONING, CLOSED-TEST-PLAN, IN-APP-COPY-AUDIT, PRIVACY Part A and DATA_SAFETY; site
  unchanged). [#167] is mostly docs too (Play declarations re-check);
  its visible FAQ change is above.
  [#135], [#144] and [#145] are mostly docs too (the screenshot retake plan, the model-download compliance audit with
  Data safety, licence and KO-DECISIONS updates, and docs that still said the model wasn't wired); their visible
  changes are above.
  [#313] (Untested section for the DP-01-blocked flows, K29 marked worked around by [#310], PHONE-CHECKLIST-NEXT §3a
  ordered phone run; [#311] and [#312] link refs; through `17951160`), [#314] (docs/store-assets AUDIT.md and ALT-TEXT.md,
  and `design/scripts/check_store_assets.py`; PLAY_SUBMISSION §3.3 points at the upload copies; no listing image was
  created or changed), [#316] (Voice bullets for the already-shipped microphone-optional fix [#273] and no-speech-engine
  path [#268]), [#318] (TEST_APK 117b and 117c for stopping read-aloud [#146], 11n–11p for voice while the model loads
  [#149]; PHONE-CHECKLIST-NEXT P8/P9 link those rows), [#320] (this draft: notes catch-up for [#313], [#314],
  [#315], [#316] and [#318]; through `f1d7dc41`), [#321] (new KO-OPEN-DECISIONS page: every decision only Ko can make,
  with a recommendation and source each; STORE and PRICING say the offline unlock lasts "up to 14 days (proposed,
  pending Ko)"; README link) and [#322] (Play AI-generated content and Data safety answers re-checked at `fda17657`
  against Play Billing [#315], the model download, voice, SDKs and INTERNET, in DATA_SAFETY §9 and PLAY_SUBMISSION
  §3.4; no Data safety form answer changes). [#324] is mostly docs too (KO-DECISIONS and KO-OPEN-DECISIONS rows for
  Financial info, C20 and C9); its privacy-page change is above. [#326] (PRIVACY Part A appendix A.9, not published:
  every runtime dependency of the Play billing release build with network yes/no and sources, including sherpa-onnx
  and the llama.cpp/NDK native libs. Google Data Transport, used by Play Billing, is the only library with its own
  network code, and its payload is still [UNVERIFIED]. PRIVACY:69 rewritten from that table. KO-OPEN-DECISIONS C4 now
  says a support address is needed (`report_email` is empty), and the Financial info row notes the Data Transport
  finding.) [#327] (this draft: notes for [#321]–[#326]; through `b9dcb812`). [#329] (the public privacy page §4 and its
  French summary now say "No analytics, crash-reporting, advertising or attribution SDKs", and that the Google Play
  version's Billing library includes Google Data Transport, which may send device details to Google. What it actually
  sends is marked unverified until the app's network traffic is captured. Also fixes DATA_SAFETY's `app/build.gradle.kts`
  line citations, and adds a KO-OPEN-DECISIONS item to capture the billing traffic before submitting.)
  [#317] (build-only: `verify.sh`, `verify-native.sh` and `release-apk.sh` prefer the clean `scripts/env-here.sh`
  toolchain when it's present, fall back to `/workspace/companion/env.sh` otherwise, and stop if the JDK, SDK, NDK or
  CMake would resolve into a Lillith path; K29 marked fixed after a full `verify-native.sh` pass on the repaired NDK.)
- **Test-only:** [#73], the overlay clock injection. Its night-time behaviour is described above. [#112] and [#121]
  (ResumeOverlayTest made deterministic; `ChatSession.io` is a test seam, app behaviour unchanged). [#103] and [#123]
  also add tests (the release-copy guard and a deterministic `PiperVoiceManagerTest`); their visible fixes are above.
  [#132] makes the overlay, push-to-talk, permission and onboarding tests also run on Android 8.0 (API 26) in
  Robolectric, not on a phone.
  [#178] (SDK-level test polish: method-level `@Config` SDK levels instead of `assumeTrue` in the onboarding and
  overlay tests, a manifest check for the dynamic-receiver permission; tests only).
  [#173] also pins `ListCancelAndSummaryTest` to `Locale.US` and adds keycap and tag-flag emoji cases to the
  calendar title-cut test; its visible change is above.
  [#194] (TTS-never-stored guard: `TtsNeverStoredTest` and `TtsNeverStoredRuntimeTest`, plus VOICE.md; tests and
  docs only, app behaviour unchanged; see above) and [#186] (store screenshot capture tests and frames; no app
  change). [#229] (PersonaLines KDoc marks #227's two lines mapped, IN-APP-COPY-AUDIT §5 rows, and a new
  `SETTINGS_COULDNT_OPEN_GENERIC` line, with its tests; [#230] maps it; see the [#227] entry above). [#236] (K19
  voice: `VoiceWhileModelLoadingTest` and the new `VoiceK19ChatSessionTest` now run spoken commands during model
  loading through the real `ChatSubmitPolicy` and `ChatSession`, replacing [#149]'s stand-in; VOICE.md K19 section;
  no app code change).
- **Build tooling:** [#70] and [#87] (verify.sh lock plus Lifecycle 2.10.0), [#102] (TEST_APK step-ref gate; comment
  fixes only), [#105] (release-apk.sh `--dist` and APK checks), [#114] (step numbering checks), [#115] (disk guard in
  MiB), [#118] and [#120] (doc link checker, in verify.sh and CI), [#124] (verify.sh ignores `COMPANION_BUILD_DIR`), [#127] (French copy gate `check-fr-copy.sh`, in
  verify.sh and CI), [#129] (English copy gate `check-en-copy.sh`, in verify.sh and CI; `:chat` tests declare the repo
  files they read), [#136] (the French gate's AI-claim rules now match English, and both gates ignore Markdown
  emphasis), [#138] (`tools/release-apk.sh --native` for a test APK with the model, `--dry-run`, `--self-test`, always
  `--no-build-cache`; more test inputs), [#140] (verify.sh stops before Gradle when memory is under 4 GB or disk is
  low), [#155] (`scripts/check-release-notes.sh`: every PR merged since this draft's Range sha needs a link ref here;
  report-only in verify.sh), [#156] (its `--full`, `--both`, `--since` and `--skip` modes and the `notes-skip`
  marker) and [#142] (`scripts/lib/lock-guard.sh`: the Gradle helper scripts take the shared verify lock and the
  disk and memory guards, or run under verify.sh's `COMPANION_LOCK_HELD` marker; `STORE_CAPTURES_OUT` is a declared
  test input).
- **Release signing** ([#325]): release builds can now be signed from `KOKOMPANION_KEYSTORE_PATH`,
  `KOKOMPANION_KEYSTORE_PASSWORD`, `KOKOMPANION_KEY_ALIAS` and `KOKOMPANION_KEY_PASSWORD` (environment variables or
  Gradle properties). CI uses the matching GitHub secrets, plus `KOKOMPANION_KEYSTORE_BASE64`, decoded into the
  runner's temp dir. When the signing secrets aren't set (or the keystore file is missing), `assemblePlayRelease` /
  `bundlePlayRelease` still succeed, but the release APK or AAB is **unsigned**, with a Gradle warning. CI only runs
  a signed `assemblePlayRelease` when all the secrets are set. The keystore is never in the repo. Debug builds, and
  so the sideloaded test APK, still use the Android Debug certificate. How-to: docs/RELEASE-SIGNING.md.

[#37]: https://github.com/kokannadian-killa/Companion-Android/pull/37
[#40]: https://github.com/kokannadian-killa/Companion-Android/pull/40
[#46]: https://github.com/kokannadian-killa/Companion-Android/pull/46
[#47]: https://github.com/kokannadian-killa/Companion-Android/pull/47
[#48]: https://github.com/kokannadian-killa/Companion-Android/pull/48
[#49]: https://github.com/kokannadian-killa/Companion-Android/pull/49
[#50]: https://github.com/kokannadian-killa/Companion-Android/pull/50
[#51]: https://github.com/kokannadian-killa/Companion-Android/pull/51
[#52]: https://github.com/kokannadian-killa/Companion-Android/pull/52
[#53]: https://github.com/kokannadian-killa/Companion-Android/pull/53
[#54]: https://github.com/kokannadian-killa/Companion-Android/pull/54
[#55]: https://github.com/kokannadian-killa/Companion-Android/pull/55
[#56]: https://github.com/kokannadian-killa/Companion-Android/pull/56
[#57]: https://github.com/kokannadian-killa/Companion-Android/pull/57
[#58]: https://github.com/kokannadian-killa/Companion-Android/pull/58
[#59]: https://github.com/kokannadian-killa/Companion-Android/pull/59
[#60]: https://github.com/kokannadian-killa/Companion-Android/pull/60
[#61]: https://github.com/kokannadian-killa/Companion-Android/pull/61
[#62]: https://github.com/kokannadian-killa/Companion-Android/pull/62
[#63]: https://github.com/kokannadian-killa/Companion-Android/pull/63
[#64]: https://github.com/kokannadian-killa/Companion-Android/pull/64
[#65]: https://github.com/kokannadian-killa/Companion-Android/pull/65
[#66]: https://github.com/kokannadian-killa/Companion-Android/pull/66
[#67]: https://github.com/kokannadian-killa/Companion-Android/pull/67
[#68]: https://github.com/kokannadian-killa/Companion-Android/pull/68
[#69]: https://github.com/kokannadian-killa/Companion-Android/pull/69
[#70]: https://github.com/kokannadian-killa/Companion-Android/pull/70
[#71]: https://github.com/kokannadian-killa/Companion-Android/pull/71
[#72]: https://github.com/kokannadian-killa/Companion-Android/pull/72
[#73]: https://github.com/kokannadian-killa/Companion-Android/pull/73
[#74]: https://github.com/kokannadian-killa/Companion-Android/pull/74
[#75]: https://github.com/kokannadian-killa/Companion-Android/pull/75
[#76]: https://github.com/kokannadian-killa/Companion-Android/pull/76
[#77]: https://github.com/kokannadian-killa/Companion-Android/pull/77
[#78]: https://github.com/kokannadian-killa/Companion-Android/pull/78
[#79]: https://github.com/kokannadian-killa/Companion-Android/pull/79
[#80]: https://github.com/kokannadian-killa/Companion-Android/pull/80
[#81]: https://github.com/kokannadian-killa/Companion-Android/pull/81
[#82]: https://github.com/kokannadian-killa/Companion-Android/pull/82
[#83]: https://github.com/kokannadian-killa/Companion-Android/pull/83
[#84]: https://github.com/kokannadian-killa/Companion-Android/pull/84
[#85]: https://github.com/kokannadian-killa/Companion-Android/pull/85
[#86]: https://github.com/kokannadian-killa/Companion-Android/pull/86
[#87]: https://github.com/kokannadian-killa/Companion-Android/pull/87
[#88]: https://github.com/kokannadian-killa/Companion-Android/pull/88
[#89]: https://github.com/kokannadian-killa/Companion-Android/pull/89
[#90]: https://github.com/kokannadian-killa/Companion-Android/pull/90
[#91]: https://github.com/kokannadian-killa/Companion-Android/pull/91
[#92]: https://github.com/kokannadian-killa/Companion-Android/pull/92
[#93]: https://github.com/kokannadian-killa/Companion-Android/pull/93
[#94]: https://github.com/kokannadian-killa/Companion-Android/pull/94
[#95]: https://github.com/kokannadian-killa/Companion-Android/pull/95
[#96]: https://github.com/kokannadian-killa/Companion-Android/pull/96
[#97]: https://github.com/kokannadian-killa/Companion-Android/pull/97
[#98]: https://github.com/kokannadian-killa/Companion-Android/pull/98
[#99]: https://github.com/kokannadian-killa/Companion-Android/pull/99
[#100]: https://github.com/kokannadian-killa/Companion-Android/pull/100
[#101]: https://github.com/kokannadian-killa/Companion-Android/pull/101
[#102]: https://github.com/kokannadian-killa/Companion-Android/pull/102
[#103]: https://github.com/kokannadian-killa/Companion-Android/pull/103
[#104]: https://github.com/kokannadian-killa/Companion-Android/pull/104
[#105]: https://github.com/kokannadian-killa/Companion-Android/pull/105
[#106]: https://github.com/kokannadian-killa/Companion-Android/pull/106
[#107]: https://github.com/kokannadian-killa/Companion-Android/pull/107
[#108]: https://github.com/kokannadian-killa/Companion-Android/pull/108
[#109]: https://github.com/kokannadian-killa/Companion-Android/pull/109
[#110]: https://github.com/kokannadian-killa/Companion-Android/pull/110
[#111]: https://github.com/kokannadian-killa/Companion-Android/pull/111
[#112]: https://github.com/kokannadian-killa/Companion-Android/pull/112
[#113]: https://github.com/kokannadian-killa/Companion-Android/pull/113
[#114]: https://github.com/kokannadian-killa/Companion-Android/pull/114
[#115]: https://github.com/kokannadian-killa/Companion-Android/pull/115
[#116]: https://github.com/kokannadian-killa/Companion-Android/pull/116
[#117]: https://github.com/kokannadian-killa/Companion-Android/pull/117
[#118]: https://github.com/kokannadian-killa/Companion-Android/pull/118
[#119]: https://github.com/kokannadian-killa/Companion-Android/pull/119
[#120]: https://github.com/kokannadian-killa/Companion-Android/pull/120
[#121]: https://github.com/kokannadian-killa/Companion-Android/pull/121
[#122]: https://github.com/kokannadian-killa/Companion-Android/pull/122
[#123]: https://github.com/kokannadian-killa/Companion-Android/pull/123
[#124]: https://github.com/kokannadian-killa/Companion-Android/pull/124
[#125]: https://github.com/kokannadian-killa/Companion-Android/pull/125
[#126]: https://github.com/kokannadian-killa/Companion-Android/pull/126
[#127]: https://github.com/kokannadian-killa/Companion-Android/pull/127
[#128]: https://github.com/kokannadian-killa/Companion-Android/pull/128
[#129]: https://github.com/kokannadian-killa/Companion-Android/pull/129
[#130]: https://github.com/kokannadian-killa/Companion-Android/pull/130
[#131]: https://github.com/kokannadian-killa/Companion-Android/pull/131
[#132]: https://github.com/kokannadian-killa/Companion-Android/pull/132
[#133]: https://github.com/kokannadian-killa/Companion-Android/pull/133
[#134]: https://github.com/kokannadian-killa/Companion-Android/pull/134
[#135]: https://github.com/kokannadian-killa/Companion-Android/pull/135
[#136]: https://github.com/kokannadian-killa/Companion-Android/pull/136
[#137]: https://github.com/kokannadian-killa/Companion-Android/pull/137
[#138]: https://github.com/kokannadian-killa/Companion-Android/pull/138
[#139]: https://github.com/kokannadian-killa/Companion-Android/pull/139
[#140]: https://github.com/kokannadian-killa/Companion-Android/pull/140
[#141]: https://github.com/kokannadian-killa/Companion-Android/pull/141
[#142]: https://github.com/kokannadian-killa/Companion-Android/pull/142
[#143]: https://github.com/kokannadian-killa/Companion-Android/pull/143
[#144]: https://github.com/kokannadian-killa/Companion-Android/pull/144
[#145]: https://github.com/kokannadian-killa/Companion-Android/pull/145
[#146]: https://github.com/kokannadian-killa/Companion-Android/pull/146
[#147]: https://github.com/kokannadian-killa/Companion-Android/pull/147
[#148]: https://github.com/kokannadian-killa/Companion-Android/pull/148
[#149]: https://github.com/kokannadian-killa/Companion-Android/pull/149
[#150]: https://github.com/kokannadian-killa/Companion-Android/pull/150
[#151]: https://github.com/kokannadian-killa/Companion-Android/pull/151
[#152]: https://github.com/kokannadian-killa/Companion-Android/pull/152
[#153]: https://github.com/kokannadian-killa/Companion-Android/pull/153
[#154]: https://github.com/kokannadian-killa/Companion-Android/pull/154
[#155]: https://github.com/kokannadian-killa/Companion-Android/pull/155
[#156]: https://github.com/kokannadian-killa/Companion-Android/pull/156
[#157]: https://github.com/kokannadian-killa/Companion-Android/pull/157
[#158]: https://github.com/kokannadian-killa/Companion-Android/pull/158
[#159]: https://github.com/kokannadian-killa/Companion-Android/pull/159
[#160]: https://github.com/kokannadian-killa/Companion-Android/pull/160
[#161]: https://github.com/kokannadian-killa/Companion-Android/pull/161
[#162]: https://github.com/kokannadian-killa/Companion-Android/pull/162
[#163]: https://github.com/kokannadian-killa/Companion-Android/pull/163
[#164]: https://github.com/kokannadian-killa/Companion-Android/pull/164
[#165]: https://github.com/kokannadian-killa/Companion-Android/pull/165
[#166]: https://github.com/kokannadian-killa/Companion-Android/pull/166
[#167]: https://github.com/kokannadian-killa/Companion-Android/pull/167
[#168]: https://github.com/kokannadian-killa/Companion-Android/pull/168
[#169]: https://github.com/kokannadian-killa/Companion-Android/pull/169
[#170]: https://github.com/kokannadian-killa/Companion-Android/pull/170
[#171]: https://github.com/kokannadian-killa/Companion-Android/pull/171
[#172]: https://github.com/kokannadian-killa/Companion-Android/pull/172
[#173]: https://github.com/kokannadian-killa/Companion-Android/pull/173
[#174]: https://github.com/kokannadian-killa/Companion-Android/pull/174
[#175]: https://github.com/kokannadian-killa/Companion-Android/pull/175
[#176]: https://github.com/kokannadian-killa/Companion-Android/pull/176
[#177]: https://github.com/kokannadian-killa/Companion-Android/pull/177
[#178]: https://github.com/kokannadian-killa/Companion-Android/pull/178
[#179]: https://github.com/kokannadian-killa/Companion-Android/pull/179
[#180]: https://github.com/kokannadian-killa/Companion-Android/pull/180
[#181]: https://github.com/kokannadian-killa/Companion-Android/pull/181
[#182]: https://github.com/kokannadian-killa/Companion-Android/pull/182
[#183]: https://github.com/kokannadian-killa/Companion-Android/pull/183
[#184]: https://github.com/kokannadian-killa/Companion-Android/pull/184
[#185]: https://github.com/kokannadian-killa/Companion-Android/pull/185
[#186]: https://github.com/kokannadian-killa/Companion-Android/pull/186
[#187]: https://github.com/kokannadian-killa/Companion-Android/pull/187
[#188]: https://github.com/kokannadian-killa/Companion-Android/pull/188
[#189]: https://github.com/kokannadian-killa/Companion-Android/pull/189
[#190]: https://github.com/kokannadian-killa/Companion-Android/pull/190
[#191]: https://github.com/kokannadian-killa/Companion-Android/pull/191
[#192]: https://github.com/kokannadian-killa/Companion-Android/pull/192
[#193]: https://github.com/kokannadian-killa/Companion-Android/pull/193
[#194]: https://github.com/kokannadian-killa/Companion-Android/pull/194
[#195]: https://github.com/kokannadian-killa/Companion-Android/pull/195
[#196]: https://github.com/kokannadian-killa/Companion-Android/pull/196
[#197]: https://github.com/kokannadian-killa/Companion-Android/pull/197
[#198]: https://github.com/kokannadian-killa/Companion-Android/pull/198
[#199]: https://github.com/kokannadian-killa/Companion-Android/pull/199
[#200]: https://github.com/kokannadian-killa/Companion-Android/pull/200
[#201]: https://github.com/kokannadian-killa/Companion-Android/pull/201
[#202]: https://github.com/kokannadian-killa/Companion-Android/pull/202
[#203]: https://github.com/kokannadian-killa/Companion-Android/pull/203
[#204]: https://github.com/kokannadian-killa/Companion-Android/pull/204
[#205]: https://github.com/kokannadian-killa/Companion-Android/pull/205
[#206]: https://github.com/kokannadian-killa/Companion-Android/pull/206
[#207]: https://github.com/kokannadian-killa/Companion-Android/pull/207
[#208]: https://github.com/kokannadian-killa/Companion-Android/pull/208
[#210]: https://github.com/kokannadian-killa/Companion-Android/pull/210
[#212]: https://github.com/kokannadian-killa/Companion-Android/pull/212
[#213]: https://github.com/kokannadian-killa/Companion-Android/pull/213
[#215]: https://github.com/kokannadian-killa/Companion-Android/pull/215
[#218]: https://github.com/kokannadian-killa/Companion-Android/pull/218
[#209]: https://github.com/kokannadian-killa/Companion-Android/pull/209
[#211]: https://github.com/kokannadian-killa/Companion-Android/pull/211
[#214]: https://github.com/kokannadian-killa/Companion-Android/pull/214
[#219]: https://github.com/kokannadian-killa/Companion-Android/pull/219
[#216]: https://github.com/kokannadian-killa/Companion-Android/pull/216
[#221]: https://github.com/kokannadian-killa/Companion-Android/pull/221
[#222]: https://github.com/kokannadian-killa/Companion-Android/pull/222
[#223]: https://github.com/kokannadian-killa/Companion-Android/pull/223
[#224]: https://github.com/kokannadian-killa/Companion-Android/pull/224
[#225]: https://github.com/kokannadian-killa/Companion-Android/pull/225
[#226]: https://github.com/kokannadian-killa/Companion-Android/pull/226
[#217]: https://github.com/kokannadian-killa/Companion-Android/pull/217
[#227]: https://github.com/kokannadian-killa/Companion-Android/pull/227
[#220]: https://github.com/kokannadian-killa/Companion-Android/pull/220
[#228]: https://github.com/kokannadian-killa/Companion-Android/pull/228
[#229]: https://github.com/kokannadian-killa/Companion-Android/pull/229
[#232]: https://github.com/kokannadian-killa/Companion-Android/pull/232
[#234]: https://github.com/kokannadian-killa/Companion-Android/pull/234
[#235]: https://github.com/kokannadian-killa/Companion-Android/pull/235
[#237]: https://github.com/kokannadian-killa/Companion-Android/pull/237
[#238]: https://github.com/kokannadian-killa/Companion-Android/pull/238
[#230]: https://github.com/kokannadian-killa/Companion-Android/pull/230
[#239]: https://github.com/kokannadian-killa/Companion-Android/pull/239
[#236]: https://github.com/kokannadian-killa/Companion-Android/pull/236
[#242]: https://github.com/kokannadian-killa/Companion-Android/pull/242
[#233]: https://github.com/kokannadian-killa/Companion-Android/pull/233
[#241]: https://github.com/kokannadian-killa/Companion-Android/pull/241
[#243]: https://github.com/kokannadian-killa/Companion-Android/pull/243
[#245]: https://github.com/kokannadian-killa/Companion-Android/pull/245
[#240]: https://github.com/kokannadian-killa/Companion-Android/pull/240
[#244]: https://github.com/kokannadian-killa/Companion-Android/pull/244
[#246]: https://github.com/kokannadian-killa/Companion-Android/pull/246
[#247]: https://github.com/kokannadian-killa/Companion-Android/pull/247
[#231]: https://github.com/kokannadian-killa/Companion-Android/pull/231
[#249]: https://github.com/kokannadian-killa/Companion-Android/pull/249
[#251]: https://github.com/kokannadian-killa/Companion-Android/pull/251
[#248]: https://github.com/kokannadian-killa/Companion-Android/pull/248
[#252]: https://github.com/kokannadian-killa/Companion-Android/pull/252
[#255]: https://github.com/kokannadian-killa/Companion-Android/pull/255
[#256]: https://github.com/kokannadian-killa/Companion-Android/pull/256
[#254]: https://github.com/kokannadian-killa/Companion-Android/pull/254
[#257]: https://github.com/kokannadian-killa/Companion-Android/pull/257
[#250]: https://github.com/kokannadian-killa/Companion-Android/pull/250
[#260]: https://github.com/kokannadian-killa/Companion-Android/pull/260
[#258]: https://github.com/kokannadian-killa/Companion-Android/pull/258
[#261]: https://github.com/kokannadian-killa/Companion-Android/pull/261
[#262]: https://github.com/kokannadian-killa/Companion-Android/pull/262
[#263]: https://github.com/kokannadian-killa/Companion-Android/pull/263
[#264]: https://github.com/kokannadian-killa/Companion-Android/pull/264
[#265]: https://github.com/kokannadian-killa/Companion-Android/pull/265
[#266]: https://github.com/kokannadian-killa/Companion-Android/pull/266
[#267]: https://github.com/kokannadian-killa/Companion-Android/pull/267
[#259]: https://github.com/kokannadian-killa/Companion-Android/pull/259
[#270]: https://github.com/kokannadian-killa/Companion-Android/pull/270
[#271]: https://github.com/kokannadian-killa/Companion-Android/pull/271
[#272]: https://github.com/kokannadian-killa/Companion-Android/pull/272
[#274]: https://github.com/kokannadian-killa/Companion-Android/pull/274
[#275]: https://github.com/kokannadian-killa/Companion-Android/pull/275
[#276]: https://github.com/kokannadian-killa/Companion-Android/pull/276
[#277]: https://github.com/kokannadian-killa/Companion-Android/pull/277
[#278]: https://github.com/kokannadian-killa/Companion-Android/pull/278
[#279]: https://github.com/kokannadian-killa/Companion-Android/pull/279
[#280]: https://github.com/kokannadian-killa/Companion-Android/pull/280
[#281]: https://github.com/kokannadian-killa/Companion-Android/pull/281
[#282]: https://github.com/kokannadian-killa/Companion-Android/pull/282
[#273]: https://github.com/kokannadian-killa/Companion-Android/pull/273
[#284]: https://github.com/kokannadian-killa/Companion-Android/pull/284
[#286]: https://github.com/kokannadian-killa/Companion-Android/pull/286
[#287]: https://github.com/kokannadian-killa/Companion-Android/pull/287
[#289]: https://github.com/kokannadian-killa/Companion-Android/pull/289
[#288]: https://github.com/kokannadian-killa/Companion-Android/pull/288
[#291]: https://github.com/kokannadian-killa/Companion-Android/pull/291
[#290]: https://github.com/kokannadian-killa/Companion-Android/pull/290
[#292]: https://github.com/kokannadian-killa/Companion-Android/pull/292
[#293]: https://github.com/kokannadian-killa/Companion-Android/pull/293
[#268]: https://github.com/kokannadian-killa/Companion-Android/pull/268
[#294]: https://github.com/kokannadian-killa/Companion-Android/pull/294
[#295]: https://github.com/kokannadian-killa/Companion-Android/pull/295
[#296]: https://github.com/kokannadian-killa/Companion-Android/pull/296
[#297]: https://github.com/kokannadian-killa/Companion-Android/pull/297
[#300]: https://github.com/kokannadian-killa/Companion-Android/pull/300
[#298]: https://github.com/kokannadian-killa/Companion-Android/pull/298
[#299]: https://github.com/kokannadian-killa/Companion-Android/pull/299
[#301]: https://github.com/kokannadian-killa/Companion-Android/pull/301
[#302]: https://github.com/kokannadian-killa/Companion-Android/pull/302
[#303]: https://github.com/kokannadian-killa/Companion-Android/pull/303
[#304]: https://github.com/kokannadian-killa/Companion-Android/pull/304
[#305]: https://github.com/kokannadian-killa/Companion-Android/pull/305
[#306]: https://github.com/kokannadian-killa/Companion-Android/pull/306
[#307]: https://github.com/kokannadian-killa/Companion-Android/pull/307
[#308]: https://github.com/kokannadian-killa/Companion-Android/pull/308
[#309]: https://github.com/kokannadian-killa/Companion-Android/pull/309
[#310]: https://github.com/kokannadian-killa/Companion-Android/pull/310
[#311]: https://github.com/kokannadian-killa/Companion-Android/pull/311
[#312]: https://github.com/kokannadian-killa/Companion-Android/pull/312
[#313]: https://github.com/kokannadian-killa/Companion-Android/pull/313
[#314]: https://github.com/kokannadian-killa/Companion-Android/pull/314
[#315]: https://github.com/kokannadian-killa/Companion-Android/pull/315
[#316]: https://github.com/kokannadian-killa/Companion-Android/pull/316
[#318]: https://github.com/kokannadian-killa/Companion-Android/pull/318
[#320]: https://github.com/kokannadian-killa/Companion-Android/pull/320
[#321]: https://github.com/kokannadian-killa/Companion-Android/pull/321
[#322]: https://github.com/kokannadian-killa/Companion-Android/pull/322
[#323]: https://github.com/kokannadian-killa/Companion-Android/pull/323
[#324]: https://github.com/kokannadian-killa/Companion-Android/pull/324
[#325]: https://github.com/kokannadian-killa/Companion-Android/pull/325
[#326]: https://github.com/kokannadian-killa/Companion-Android/pull/326
[#327]: https://github.com/kokannadian-killa/Companion-Android/pull/327
[#329]: https://github.com/kokannadian-killa/Companion-Android/pull/329
[#317]: https://github.com/kokannadian-killa/Companion-Android/pull/317
[#328]: https://github.com/kokannadian-killa/Companion-Android/pull/328
[#330]: https://github.com/kokannadian-killa/Companion-Android/pull/330
[#331]: https://github.com/kokannadian-killa/Companion-Android/pull/331
[#332]: https://github.com/kokannadian-killa/Companion-Android/pull/332
[#333]: https://github.com/kokannadian-killa/Companion-Android/pull/333
[#334]: https://github.com/kokannadian-killa/Companion-Android/pull/334
[#335]: https://github.com/kokannadian-killa/Companion-Android/pull/335
[#336]: https://github.com/kokannadian-killa/Companion-Android/pull/336
[#337]: https://github.com/kokannadian-killa/Companion-Android/pull/337
[#338]: https://github.com/kokannadian-killa/Companion-Android/pull/338
[#339]: https://github.com/kokannadian-killa/Companion-Android/pull/339
[#340]: https://github.com/kokannadian-killa/Companion-Android/pull/340
[#341]: https://github.com/kokannadian-killa/Companion-Android/pull/341
[#343]: https://github.com/kokannadian-killa/Companion-Android/pull/343
[#342]: https://github.com/kokannadian-killa/Companion-Android/pull/342
[#344]: https://github.com/kokannadian-killa/Companion-Android/pull/344
[#345]: https://github.com/kokannadian-killa/Companion-Android/pull/345
[#346]: https://github.com/kokannadian-killa/Companion-Android/pull/346
[#347]: https://github.com/kokannadian-killa/Companion-Android/pull/347
[#348]: https://github.com/kokannadian-killa/Companion-Android/pull/348
[#351]: https://github.com/kokannadian-killa/Companion-Android/pull/351
[#352]: https://github.com/kokannadian-killa/Companion-Android/pull/352
[#349]: https://github.com/kokannadian-killa/Companion-Android/pull/349
[#350]: https://github.com/kokannadian-killa/Companion-Android/pull/350
[#353]: https://github.com/kokannadian-killa/Companion-Android/pull/353
[#355]: https://github.com/kokannadian-killa/Companion-Android/pull/355
[#356]: https://github.com/kokannadian-killa/Companion-Android/pull/356
[#357]: https://github.com/kokannadian-killa/Companion-Android/pull/357
[#358]: https://github.com/kokannadian-killa/Companion-Android/pull/358
[#354]: https://github.com/kokannadian-killa/Companion-Android/pull/354
[#359]: https://github.com/kokannadian-killa/Companion-Android/pull/359
[#360]: https://github.com/kokannadian-killa/Companion-Android/pull/360
[#363]: https://github.com/kokannadian-killa/Companion-Android/pull/363
[#362]: https://github.com/kokannadian-killa/Companion-Android/pull/362
[#366]: https://github.com/kokannadian-killa/Companion-Android/pull/366
[#367]: https://github.com/kokannadian-killa/Companion-Android/pull/367
[#361]: https://github.com/kokannadian-killa/Companion-Android/pull/361
[#365]: https://github.com/kokannadian-killa/Companion-Android/pull/365
[#368]: https://github.com/kokannadian-killa/Companion-Android/pull/368
[#371]: https://github.com/kokannadian-killa/Companion-Android/pull/371
[#364]: https://github.com/kokannadian-killa/Companion-Android/pull/364
[#372]: https://github.com/kokannadian-killa/Companion-Android/pull/372
[#373]: https://github.com/kokannadian-killa/Companion-Android/pull/373
[#377]: https://github.com/kokannadian-killa/Companion-Android/pull/377
[#378]: https://github.com/kokannadian-killa/Companion-Android/pull/378
[#380]: https://github.com/kokannadian-killa/Companion-Android/pull/380
[#382]: https://github.com/kokannadian-killa/Companion-Android/pull/382
[#385]: https://github.com/kokannadian-killa/Companion-Android/pull/385
[#374]: https://github.com/kokannadian-killa/Companion-Android/pull/374
[#376]: https://github.com/kokannadian-killa/Companion-Android/pull/376
[#381]: https://github.com/kokannadian-killa/Companion-Android/pull/381
[#386]: https://github.com/kokannadian-killa/Companion-Android/pull/386
[#383]: https://github.com/kokannadian-killa/Companion-Android/pull/383
[#384]: https://github.com/kokannadian-killa/Companion-Android/pull/384
[#375]: https://github.com/kokannadian-killa/Companion-Android/pull/375
[#387]: https://github.com/kokannadian-killa/Companion-Android/pull/387
[#388]: https://github.com/kokannadian-killa/Companion-Android/pull/388
[#379]: https://github.com/kokannadian-killa/Companion-Android/pull/379
[#389]: https://github.com/kokannadian-killa/Companion-Android/pull/389
[#390]: https://github.com/kokannadian-killa/Companion-Android/pull/390
[#392]: https://github.com/kokannadian-killa/Companion-Android/pull/392
[#393]: https://github.com/kokannadian-killa/Companion-Android/pull/393
[#394]: https://github.com/kokannadian-killa/Companion-Android/pull/394
[#395]: https://github.com/kokannadian-killa/Companion-Android/pull/395
[#396]: https://github.com/kokannadian-killa/Companion-Android/pull/396
[#397]: https://github.com/kokannadian-killa/Companion-Android/pull/397
[#398]: https://github.com/kokannadian-killa/Companion-Android/pull/398
[#399]: https://github.com/kokannadian-killa/Companion-Android/pull/399
[#400]: https://github.com/kokannadian-killa/Companion-Android/pull/400
[#401]: https://github.com/kokannadian-killa/Companion-Android/pull/401
[#402]: https://github.com/kokannadian-killa/Companion-Android/pull/402
[#404]: https://github.com/kokannadian-killa/Companion-Android/pull/404
[#405]: https://github.com/kokannadian-killa/Companion-Android/pull/405
[#406]: https://github.com/kokannadian-killa/Companion-Android/pull/406
[#407]: https://github.com/kokannadian-killa/Companion-Android/pull/407
[#408]: https://github.com/kokannadian-killa/Companion-Android/pull/408
[#409]: https://github.com/kokannadian-killa/Companion-Android/pull/409
[#410]: https://github.com/kokannadian-killa/Companion-Android/pull/410
[#411]: https://github.com/kokannadian-killa/Companion-Android/pull/411
[#412]: https://github.com/kokannadian-killa/Companion-Android/pull/412
[#413]: https://github.com/kokannadian-killa/Companion-Android/pull/413
[#414]: https://github.com/kokannadian-killa/Companion-Android/pull/414
[#415]: https://github.com/kokannadian-killa/Companion-Android/pull/415
[#416]: https://github.com/kokannadian-killa/Companion-Android/pull/416
[#417]: https://github.com/kokannadian-killa/Companion-Android/pull/417
[#418]: https://github.com/kokannadian-killa/Companion-Android/pull/418
[#419]: https://github.com/kokannadian-killa/Companion-Android/pull/419
[#420]: https://github.com/kokannadian-killa/Companion-Android/pull/420
[#422]: https://github.com/kokannadian-killa/Companion-Android/pull/422
[#391]: https://github.com/kokannadian-killa/Companion-Android/pull/391
