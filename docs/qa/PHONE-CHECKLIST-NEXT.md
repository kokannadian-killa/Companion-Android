# Phone checklist: next test APK (draft)

QA, 2026-10-30. **Draft:** the candidate isn't built yet. What to run on Ko's own phone for the next test APK, built
from `main` @ `7eed841` or later. Every step ID below is a row in [TEST_APK.md](../TEST_APK.md): do what that row says
and tick its box there. This page only picks the rows and the order. The last published test APK is the pre-release
[v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb)
([PHONE-CHECKLIST-5465eeb](PHONE-CHECKLIST-5465eeb.md)), so the rows below cover what changed since then
([RELEASE-NOTES-NEXT](RELEASE-NOTES-NEXT.md)).

Everything written **`TBD-…`** below is filled in when the candidate is built and published. Until then, don't
install anything from this page.

| | |
|---|---|
| Release | **`TBD-TAG`** (pre-release, `v0.0.1-<sha>`), built from `main` @ **`TBD-SHA`** (`7eed841` or later) |
| File | **`TBD-FILE`** (`companion-0.0.1-<sha>-debug.apk`, or `companion-0.0.1-<sha>-native-debug.apk` for a model build), **`TBD-BYTES`** bytes |
| sha256 | **`TBD-SHA256`** |
| Version | versionName **`TBD-VERSIONNAME`** (`0.0.1+<sha>`), versionCode 1, debug build, signed with the Android Debug certificate |
| Kind of build | **`TBD-BUILD`**: placeholder build (no on-device model) or on-device model build (`tools/release-apk.sh --native`) |
| PRs expected in it | #196, #212, #213 and #210 (merged); #209, #211, #206 and #215 if they merge before the build (all four still open on 2026-10-30 at 18:25 MDT). Check the release's notes: a row marked **PENDING #N** below only applies if they list #N |
| Device | Ko's phone. Model and Android version: Ko to confirm (DEVICE-MATRIX D6 is still unanswered). Tier: TBD |

## 1. Download and check the file

1. On a computer, or on the phone, open the release page and download **`TBD-FILE`**.
2. Check its sha256 against the line above (it's also in the release's `.sha256` file):
   - macOS: `shasum -a 256 TBD-FILE`
   - Linux: `sha256sum TBD-FILE`
   - Windows: `certutil -hashfile TBD-FILE SHA256`
   - On the phone only: skip this check and write **sha256 not checked**.

   A different value: don't install it. Write down the value you got and send it back.
3. Install: TEST_APK step **1** (smoke S1). With adb on your computer instead: `adb install -r TBD-FILE`
   ([TEST_APK Appendix A](../TEST_APK.md#appendix-a-advanced-checks-optional-needs-a-computer-with-adb)).

## 2. Smoke test first

Run the [smoke test](../TEST_APK.md#smoke-test-about-20-minutes) **S1–S9** on a fresh install, in order. If any smoke
step fails, stop and send the results back. S6 is the calendar check: **PENDING #209** changes its reply after Allow
so it matches the card, also on a 24-hour phone ([K24](KNOWN-ISSUES.md#k24)). If the release notes don't list #209,
K24 still applies on a 24-hour phone and isn't a FAIL.

## 3. What's new since v0.0.1-5465eeb

Run these full-run rows (skip the ones the smoke test already did). Rows marked [KNOWN] in TEST_APK aren't FAILs.
"Any build" rows run on the placeholder build too; "model build" rows only on the on-device model build (on the
placeholder build write **skipped – placeholder build**).

| Area | TEST_APK steps | Build | From |
|---|---|---|---|
| No AI-written label on typed items | 24a, 24b, 54a | Any build | #196 |
| AI-written label on items the model wrote (EN, notification, Edit, FR) | 24c, 24d, 24e, 24f | Model build | #196 |
| Delete a note by typing | 17, 17a, 17b, 17c, 17d, 17e, 17f, 26a | Any build | #213 ([K6](KNOWN-ISSUES.md#k6), fixed) |
| Crisis message during a reply: **… (stopped)**, card at once, held-Send hint | 11k | Model build | #198 ([K25](KNOWN-ISSUES.md#k25), fixed) |
| Calendar reply matches the card (K24) | S6, 59, 60 | Any build | **PENDING #209** |
| Notifications-off and Reminders-off cards: "within two minutes of tapping Allow" | 65, 69 (Android 8+) | Any build | **PENDING #209** |
| Report preview: the reply line starts with "AI-generated: " | 123, 124 | Any build | **PENDING #211** |
| French held-Send hint | 11k, on a phone set to **Français** | Model build | **PENDING #206** |
| Bare **delete a note** asks which note | 17f | Any build | **PENDING #215** |
| Version line | 129 | Any build | should read **`TBD-VERSIONNAME`** |

Notes on these rows:
- **17c and 17d** are **PENDING an Actions fix** (no PR yet) that shows the note-match replies plain. Until the
  release notes list it, the reply inside the general "couldn't" line (**Hmm, I couldn't do that (…). Want to try
  again?** or **That didn't work, I wasn't able to do that (…). Sorry! Shall we try once more?**) is the expected one,
  as the rows say: PASS it.
- **17f, PENDING #215.** Without #215, 17f's text is right (**Tell me a bit more and I'll sort it out.**). With #215 in
  the release notes, expect #215's lines instead: **Sure. Which note should I delete?** (model build) or **Sure.
  Which note should I delete? Please send it all in one message, like "delete the groceries note".** (placeholder
  build). Either way: no card and nothing deleted.
- **#209 (S6, 59, 60, 65, 69).** #209 updates these TEST_APK rows itself. If the release notes list #209, use the rows
  as they are on `main` at the build sha; if they don't, the current rows apply.
- **#211 (123, 124).** No TEST_APK row quotes the mark yet. With #211 in the release notes, at step 124 the
  **Send this report?** text has the line under "Companion's reply:" starting with "AI-generated: " (#211's
  description); your own note isn't marked. Without #211, write **skipped – pending #211** for that check only.
- **#206 (11k, French).** No TEST_APK row checks the French hint yet; 11k checks the English one. Optional: with #206
  in the release notes and the phone set to Français, run 11k's first part and write down the hint under the box. The
  French text is a draft pending native-speaker review, so note it, don't FAIL on wording.

## 4. Steps to skip on a placeholder build

If **`TBD-BUILD`** is the placeholder build, write **skipped – placeholder build** for:
- **10b–10g** and **11a–11m** (11k included): the on-device model steps.
- **24c–24f**: the AI-written label only shows on items the model wrote.
- **127a–127h**: the PG-13 checks with the model.

On the model build, run those too: they cover #196's label and #198's crisis stop, which no published APK has had on a
phone yet.

## 5. Then

If there's time, carry on with the rest of the full run in [TEST_APK.md](../TEST_APK.md). Send the results back as
[TEST_APK "How to send results back"](../TEST_APK.md#how-to-send-results-back) says, with the release tag, your
phone's model and Android version, and whether the sha256 matched.
