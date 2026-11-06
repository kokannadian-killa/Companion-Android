# Listen to the four roster voices (debug test APK)

About 10 minutes. You'll need Wi-Fi (about 310 MB of downloads), a 64-bit phone and the **debug** test APK. The
**Play all companion voices** row only exists in debug builds (`BuildConfig.DEBUG`). It isn't in the Play Store build.

**Only Maya can be picked in this build.** The roster gate (`CompanionRoster.selectable`) lets you pick only companions
that have their own art. Juno, Kai and Rowan aren't in **Settings › Companion** yet. The debug row lets you hear all
four anyway. Your saved voice and **Match my companion** setting don't change.

**Test line.** Every companion reads the built-in preview line:
*"Hi, it's me. This is how I'll sound when I read you my replies."* Chat replies change every time, so don't use them
to compare voices.

## Main path: Play all companion voices

| Step | Do | Expect |
|---|---|---|
| 1 | Install the debug test APK as in [TEST_APK Part 1](../TEST_APK.md#part-1-install-and-first-launch), step 1. Open **Companion**, finish onboarding, then tap **Settings** at the top of the chat. | The Settings page. **Voice** is below **Companion name**. |
| 2 | Under **Voice**, leave **Speed** where it is. Under **Speech engine**, tap **Piper voice**. | One card per voice. **LJ (US English)** is tagged **Your companion's voice**. If **Piper voice** says **Not available on this phone.**, stop and write down the phone model. |
| 3 | Tap **Download** on each card, then **Download** again in the confirm box (it shows the size, source and licence). Do one at a time. The cards are **LJ (US English)** (about 114 MB), **Kristin (US English)**, **John (US English)** and **Norman (US English)** (about 64 MB each). The first download also fetches a 3.6 MB dictionary. You can skip **Cori (UK English)**: no companion uses it. | Each card shows progress, then **Installed**. |
| 4 | Below **Preview voice**, find **Play all companion voices** and tap **Play all**. | The four companions read the line in turn, each in its own voice and style. The row shows who is speaking: **Now playing: Maya (LJ)**, **Juno (Kristin)**, **Kai (John)**, **Rowan (Norman)**. The button changes to **Stop**. |
| 5 | Listen for the differences. | Maya: brighter US female. Juno: warmer, lower US female. Kai: friendly US male (see "Kai: what to listen for"). Rowan: deep, calm US male, clearly lower than John and about 10% slower. |
| 6 | Tap **Play all** again, then **Stop** while someone is speaking. | Speech stops at once, and the next companion doesn't start. The row goes back to its description. |
| 7 | **System voice fallback.** Tap **Remove** › **Remove** on one card, e.g. **Kristin (US English)**, then tap **Play all**. | That companion reads with the phone's own voice, shaped by its style, and the row shows e.g. **Now playing: Juno (system voice)**. This is what the app does when a companion's voice isn't downloaded. |
| 8 | Check nothing changed: look at **Speech engine**, the voice cards and **Match my companion**. | Same as before you tapped **Play all**. |
| 9 | **Back to the system voice.** Under **Speech engine**, tap **System voice**. To free the space, tap **Remove** › **Remove** on each card. You can download them again later. | **Preview voice** plays the phone's own voice. |

**No row?** It's a release build: the row is debug-only.

**Row says "Voice isn't available on this phone yet. Replies will show as text."?** The phone has no working speech engine (none installed, it didn't start, or it's missing your language). Tap **Set up voice**, pick **Text-to-speech settings on this phone** or **Speech Services by Google on Google Play**, tap **Open** and sort it out there. When you come back, the line goes away and **Play** works.

## Secondary path: pick each voice by hand

Use this path to replay one voice over and over, or on a build without the row. It plays every voice in **Maya's**
style. Piper ignores pitch, so the voice itself sounds right, but Rowan plays at rate 1.0 here instead of his real 0.9.

| Step | Do | Expect |
|---|---|---|
| A | Do steps 1–3 above. With **Match my companion** selected, tap **Preview voice**. | Maya (LJ). |
| B | Tap the radio button on **Kristin (US English)**, then **Preview voice**. | Juno's voice. **Match my companion** is no longer selected. |
| C | Do the same with **John (US English)**, then **Norman (US English)**. | Kai's voice, then Rowan's. |
| D | Tap **Stop preview** to cut one short. When you're done, tap **Match my companion**. | Your companion's own voice again. |

## Kai: what to listen for

Kai is the "easygoing hype friend" (`male_bright`). John is the lighter of the only two male voices we can use
commercially, but it's an adult voice, not a distinctly young one. Ask yourself:
- Does it sound like a guy in his twenties, or more like 35+?
- Is it clearly different from Rowan (Norman)?
- Is it upbeat enough for "loyal, goofy, always in your corner"?

If it isn't young enough, the options are:
- keep John for now
- keep Kai on the system voice
- commission or record a voice we own the rights to

Every other public male Piper voice is non-commercial or has an unclear licence ([VOICE.md, "Roster voices"](../VOICE.md#roster-voices-rostervoices-one-piper-voice-per-companion)).

## What's still different from real use

- The row plays all four companions from Maya's Settings page. In the app, only the active companion speaks.
- If you picked a system voice by hand, it's used for the system fallback for every companion, just as in the app.
  Otherwise the voice is chosen by each companion's gender.

## Feedback

For each companion, write one line: **name, voice, OK / not OK, and why** (e.g. "Kai, John: not OK, sounds 40").
Add your phone model and Android version, and post it as a comment on the play-all PR or send it to Companion Lead.
