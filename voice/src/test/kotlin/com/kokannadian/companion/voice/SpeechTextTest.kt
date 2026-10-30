package com.kokannadian.companion.voice

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What the TTS engine reads for real model replies. chat-native (#126) has no reply fixtures, so the samples below
 * are written in the companions' style (system_prompt.md: short sentences, at most one emoji) plus the markdown and
 * roleplay the on-device models do produce.
 */
class SpeechTextTest {
    private fun says(
        expected: String,
        reply: String,
    ) = assertEquals(reply, expected, SpeechText.clean(reply))

    // ---- markdown: markers go, words stay ----------------------------------------------------------------------

    @Test fun boldItalicStrikeAndCodeKeepTheirWords() {
        says("That is really important.", "That is **really** important.")
        says("That is really important.", "That is __really__ important.")
        says("I really mean it.", "I *really* mean it.")
        says("I really mean it.", "I _really_ mean it.")
        says("Not that one, this one.", "~~Not that one~~, this one.")
        says("Type settings in the search bar.", "Type `settings` in the search bar.")
        says("Bold and italic.", "***Bold and italic.***")
    }

    @Test fun snakeCaseAndMathAreNotEmphasis() {
        says("Open my_notes_file now.", "Open my_notes_file now.")
        says("2 * 3 is 6.", "2 * 3 is 6.")
    }

    @Test fun headingsListsAndQuotesLoseTheirMarkersAndPause() {
        says(
            "Your morning plan.\nDrink water.\nStretch for five minutes.\nCheck your calendar!",
            "## Your morning plan\n\n- Drink water\n* Stretch for five minutes\n+ Check your calendar!",
        )
        says("First, breathe.\nThen, relax.", "1. First, breathe\n2) Then, relax")
        says("You've got this.", "> You've got this.")
        says("Nested quote", ">> Nested quote")
        says("Before\nAfter", "Before\n\n---\n\nAfter")
    }

    @Test fun linksAndUrls() {
        says("Try the breathing guide for a minute.", "Try the [breathing guide](https://example.com/breathe) for a minute.")
        says("A calm lake.", "![A calm lake](https://example.com/lake.png).")
        says("It's at link.", "It's at https://example.com/page?x=1.")
        says("See link for more.", "See <https://example.com> for more.")
        says("Visit link or link today!", "Visit www.example.org or http://example.net/a_b today!")
        says("(see link)", "(see https://example.com)")
    }

    @Test fun codeFencesKeepTheWordsWithoutTheFences() {
        says("Here you go:\nprint(\"hi\")\nThat's it.", "Here you go:\n```python\nprint(\"hi\")\n```\nThat's it.")
    }

    @Test fun tablesAreReadAsRows() {
        says(
            "Day, Plan.\nMonday, Gym.\nTuesday, Rest.",
            "| Day | Plan |\n|---|:---:|\n| Monday | Gym |\n| Tuesday | Rest |",
        )
    }

    // ---- roleplay actions: skipped -------------------------------------------------------------------------------

    @Test fun standaloneAsteriskActionsAreSkipped() {
        says("Hey you! How was your day?", "*smiles* Hey you! How was your day?")
        says("Okay, tell me everything.", "*leans in* Okay, tell me everything.")
        says("That's adorable!", "That's adorable! *giggles*")
        says("That's adorable.", "That's adorable *giggles softly*.")
        says("Hi! Ready when you are.", "Hi! *waves* Ready when you are.")
        says("Morning, sunshine", "*stretches and yawns*\nMorning, sunshine")
        says("", "*hugs*")
    }

    @Test fun emphasisBetweenWordsIsStillRead() {
        says("You are so brave.", "You are *so* brave.")
        says("It's not your fault, okay?", "It's *not* your fault, okay?")
    }

    // ---- emoji and pictographs: skipped --------------------------------------------------------------------------

    @Test fun emojiAreSkippedNotNamed() {
        says("Great job!", "Great job 🎉!")
        says("Good night, sleep well.", "Good night 🌙, sleep well. 💤")
        says("Love that for you.", "Love that for you ❤️.")
        says("High five!", "High five 🙌🏽!")
        says("Family time.", "Family time 👨‍👩‍👧‍👦.")
        says("Go team.", "Go team 🏳️‍🌈 🇨🇦.")
        says("Press to start.", "Press 1️⃣ to start.")
        says("Coffee first.", "☕ Coffee first.")
        says("Done.", "✅ Done.")
        says("Sparkly!", "Sparkly ✨✨✨!")
        says("", "😊")
    }

    @Test fun emojiOnlyLinesDisappear() {
        says("See you tomorrow!", "See you tomorrow!\n😘💕")
    }

    // ---- left intact --------------------------------------------------------------------------------------------

    @Test fun frenchAndApostrophesAreKept() {
        says("Ça va ? J'espère que ta journée s'est bien passée !", "Ça va ? J'espère que ta journée s'est bien passée !")
        says("« Bonne nuit », dit-elle… À demain.", "« Bonne nuit », dit-elle… À demain.")
        says("Tu es vraiment courageuse.", "Tu es *vraiment* courageuse.")
        says("C'est génial !", "C'est génial 🎉 !")
        says("I’m here. Don’t worry; we’ll figure it out — together.", "I’m here. Don’t worry; we’ll figure it out — together.")
        says("Wait... really? Yes: 3:30, \$5 and 20%.", "Wait... really? Yes: 3:30, \$5 and 20%.")
    }

    @Test fun plainRepliesAreUnchanged() {
        val replies =
            listOf(
                "Hey! I missed you. How did the interview go?",
                "That sounds exhausting. Want to talk about it, or should I distract you?",
                "I'm an AI, so I can't meet up, but I'm always happy to chat.",
                "Okay, reminder set for 7 pm. Anything else?",
            )
        replies.forEach { says(it, it) }
    }

    @Test fun blankIsEmpty() {
        says("", "")
        says("", "   \n  ")
        says("", "**   **")
    }

    // ---- a full model reply -------------------------------------------------------------------------------------

    @Test fun realisticModelReply() {
        val reply =
            """
            *smiles softly* Oh, that's a **great** question! 😊

            Here are a few ideas for tonight:

            1. **Cook something new**, like the [easy pasta](https://example.com/pasta) recipe
            2. Take a short walk 🚶‍♀️
            3. Call a friend you _haven't_ talked to in a while

            > Small steps count too.

            Which one sounds good? *tilts head*
            """.trimIndent()
        says(
            "Oh, that's a great question!\n" +
                "Here are a few ideas for tonight:\n" +
                "Cook something new, like the easy pasta recipe.\n" +
                "Take a short walk.\n" +
                "Call a friend you haven't talked to in a while.\n" +
                "Small steps count too.\n" +
                "Which one sounds good?",
            reply,
        )
    }
}
