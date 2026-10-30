package com.kokannadian.companion.app.copy

import com.kokannadian.companion.app.chat.avatarDescription
import com.kokannadian.companion.app.overlay.OverlayCopy
import com.kokannadian.companion.app.overlay.voice.PushToTalkSession
import com.kokannadian.companion.app.permissions.PermissionCopy
import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The fixes from docs/IN-APP-COPY-AUDIT.md: names, pronouns, TalkBack and the notification step's timer claim. */
class CompanionCopyTest {
    private val gendered = Regex("\\b(she|her|hers|herself|he|him|his|himself)\\b", RegexOption.IGNORE_CASE)

    // ---- push-to-talk title ----

    @Test fun pushToTalkTitleUsesTheActiveCompanionsName() {
        assertEquals("Talk to Maya", PushToTalkSession.title("Maya"))
        assertEquals("Talk to Kai", PushToTalkSession.title("Kai"))
        assertEquals("Talk to Rowan", PushToTalkSession.title(" Rowan "))
        assertEquals("Talk to your companion", PushToTalkSession.title("  "))
    }

    @Test fun pushToTalkScreenNoLongerHardCodesMaya() {
        val src = File("src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkSession.kt").readText()
        assertFalse(src.contains("\"Talk to Maya\""))
        val screen = File("src/main/kotlin/com/kokannadian/companion/app/overlay/voice/PushToTalkActivity.kt").readText()
        assertTrue(screen.contains("PushToTalkSession.title(companionName)"))
    }

    // ---- pronouns: the roster has none, so the copy names the companion or stays neutral ----

    @Test fun overlayCopyHasNoGenderedPronounsAndNamesTheCompanion() {
        val all =
            listOf(
                OverlayCopy.TOGGLE_LABEL,
                OverlayCopy.PAGE_TITLE,
                OverlayCopy.PAGE_BODY,
                OverlayCopy.EXPLAIN_LISTENING,
                OverlayCopy.EXPLAIN,
                OverlayCopy.STATE_ON,
                OverlayCopy.STATE_OFF,
                OverlayCopy.STATE_WAITING,
                OverlayCopy.NOTE_REBOOT,
            )
        all.forEach { assertFalse(it, gendered.containsMatchIn(it)) }
        for (p in CompanionRoster.all) {
            val n = p.defaultName
            assertEquals(
                "On: $n is on your home screen (pauses while this app is open)",
                OverlayCopy.fill(OverlayCopy.STATE_ON, "Companion", n),
            )
            assertEquals(
                "$n never listens from the home screen. Long-press $n to open voice chat in the app.",
                OverlayCopy.fill(OverlayCopy.EXPLAIN_LISTENING, "Companion", n),
            )
            assertEquals(
                "After a restart $n stays off the home screen until you open Companion again.",
                OverlayCopy.fill(OverlayCopy.NOTE_REBOOT, "Companion", n),
            )
        }
    }

    @Test fun overlayStringsHaveNoGenderedPronouns() {
        val xml = File("src/main/res/values/strings_overlay.xml").readText()
        val values = Regex("<string name=\"([^\"]+)\">(.*?)</string>").findAll(xml).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertTrue(values.size > 10)
        values.forEach { (k, v) -> assertFalse("$k: $v", gendered.containsMatchIn(v)) }
    }

    // ---- TalkBack: the avatar label matches the art the AvatarSets lookup draws ----

    @Test fun avatarDescriptionMatchesTheArtActuallyShown() {
        val maya = CompanionRoster.byId(CompanionRoster.MAYA)
        val kai = CompanionRoster.byId(CompanionRoster.YOUNG_MAN)
        assertEquals("Maya avatar", avatarDescription("Maya", maya))
        assertEquals("Lily avatar", avatarDescription("Lily", maya)) // renamed Maya still has her own art
        // Only Maya's set is bundled today, so Kai is drawn with it and TalkBack says so.
        assertEquals(AvatarSets.MAYA, CompanionRoster.avatarSetFor(kai))
        assertEquals("Kai avatar, shown with Maya's picture for now", avatarDescription("Kai", kai))
        for (p in CompanionRoster.all.filter { it.id != CompanionRoster.MAYA }) {
            assertEquals("${p.defaultName} avatar, shown with Maya's picture for now", avatarDescription(p.defaultName, p))
        }
        // Once Art ships Kai's set, the label drops the stand-in note.
        assertEquals("Kai avatar", avatarDescription("Kai", kai, bundled = AvatarSets.BUNDLED + kai.avatarSetId))
    }

    @Test fun chatScreenUsesTheAvatarLookupForItsLabel() {
        val src = File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatScreen.kt").readText()
        assertTrue(src.contains("avatarDescription(name, profile)"))
        assertFalse(src.contains("contentDescription = \"\$name avatar\""))
    }

    // ---- notifications step: timers ring in the clock app, not through our notifications ----

    @Test fun notificationStepDoesNotPromiseTimerNotifications() {
        val body = PermissionCopy.fill(PermissionCopy.NOTIF_BODY, "Companion")
        assertFalse(body, body.contains("reminders and timers reach you"))
        assertTrue(body, body.contains("That's how your reminders reach you, even when Companion is closed."))
        assertTrue(body, body.contains("Timers and alarms ring in your clock app"))
    }
}
