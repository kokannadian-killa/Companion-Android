# Phone checklist: test APK v0.0.1-5465eeb

QA, 2026-10-30. What to run on Ko's own phone for the pre-release
[v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb). Every step ID
below is a row in [TEST_APK.md](../TEST_APK.md): do what that row says and tick its box there. This page only picks
the rows and the order. The last published test APK before this one is the pre-release **v0.0.1-73691c9**, so the
rows below cover what changed since then ([RELEASE-NOTES-NEXT](RELEASE-NOTES-NEXT.md)).

| | |
|---|---|
| Release | [v0.0.1-5465eeb](https://github.com/kokannadian-killa/Companion-Android/releases/tag/v0.0.1-5465eeb) (pre-release), built from `main` @ `5465eeb` |
| File | `companion-0.0.1-5465eeb-debug.apk`, 40058245 bytes |
| sha256 | `58632f7e922f6e3a4256919550c8290fd6d69233e0c5d84506eb70cdd7b88d51` |
| Version | `0.0.1+5465eeb` (versionCode 1), debug build, signed with the Android Debug certificate |
| Kind of build | **Placeholder build** (no on-device model): the banner in step 9 is the placeholder one |
| Device | Ko's phone. Model and Android version: Ko to confirm (DEVICE-MATRIX D6 is still unanswered). Tier: TBD |

## 1. Download and check the file

1. On a computer, or on the phone, open the release page above and download `companion-0.0.1-5465eeb-debug.apk`.
2. Check its sha256 against the line above (it's also in the release's `.sha256` file):
   - macOS: `shasum -a 256 companion-0.0.1-5465eeb-debug.apk`
   - Linux: `sha256sum companion-0.0.1-5465eeb-debug.apk`
   - Windows: `certutil -hashfile companion-0.0.1-5465eeb-debug.apk SHA256`
   - On the phone only: skip this check and write **sha256 not checked**.

   A different value: don't install it. Write down the value you got and send it back.
3. Install: TEST_APK step **1** (smoke S1). With adb on your computer instead: `adb install -r
   companion-0.0.1-5465eeb-debug.apk` ([TEST_APK Appendix A](../TEST_APK.md#appendix-a-advanced-checks-optional-needs-a-computer-with-adb)).

## 2. Smoke test first

Run the [smoke test](../TEST_APK.md#smoke-test-about-20-minutes) **S1–S9** on a fresh install, in order. If any smoke
step fails, stop and send the results back. S6 is the calendar check changed by #126, #157, #168 and #173
([K24](KNOWN-ISSUES.md#k24) applies on a 24-hour phone).

## 3. What's new since v0.0.1-73691c9

Run these full-run rows (skip the ones the smoke test already did). Rows marked [KNOWN] in TEST_APK aren't FAILs.

| Area | TEST_APK steps | From |
|---|---|---|
| Setup pages | 4, 4a, 5 | #110 (Maya only), #135 (fits a small screen), #126 (placeholder page text) |
| Notifications during setup | 6 (Android 13+), 6a (Android 8–12) | #150 |
| Which build, unlocked, flirting line | 9, 10, 10a | #126 (placeholder banner and subtitle) |
| Asking once | 16 | the ask shown once, as in the store screenshots #186 retook |
| Reminders | 21, 22, 65, 69 | #150, #139 (65's last line), #164 and #171 (69, Android 8+) |
| Calendar | 59, 60, 61 | #126, #157, #168, #173 ([K24](KNOWN-ISSUES.md#k24)) |
| Only Maya in Settings | 112 | #110 ([K9](KNOWN-ISSUES.md#k9)) |
| Voice | 110a (optional, TalkBack), 117a, 120a (optional, adb) | #170 and #177, #146, #194 |
| Crisis card | 126 | ([K4](KNOWN-ISSUES.md#k4)) |
| Version and licences | 129 | #144; the version line should read `0.0.1+5465eeb` |

**Step 120a** (spoken replies are never saved, #194) needs adb on your own computer. It's optional: if you skip it,
write **skipped – no adb**.

## 4. Steps to skip on this build

This is a placeholder build, so write **skipped – placeholder build** for:
- **10b–10g** and **11a–11m**: the on-device model steps (download, loading, tools before the model is ready, time
  limits, memory checks).
- **127a–127h**: the PG-13 checks with the model.

**#198 and step 11k.** #198 (a crisis message stops the word-by-word reply at once, ending it with **… (stopped)**,
and other text sent during a reply waits and sends by itself) is in this APK, but step 11k is a model-build row and
can't be run here: placeholder replies are a few words shown in well under a second, too fast to send a second
message during one. Write **skipped – placeholder build** for 11k too. #198's unit tests cover it, and 11k is run on
the model build ([K25](KNOWN-ISSUES.md#k25), fixed).

## 5. Then

If there's time, carry on with the rest of the full run in [TEST_APK.md](../TEST_APK.md) (it covers everything since
v0.0.1-73691c9). Send the results back as [TEST_APK "How to send results back"](../TEST_APK.md#how-to-send-results-back)
says, with the release tag, your phone's model and Android version, and whether the sha256 matched.
