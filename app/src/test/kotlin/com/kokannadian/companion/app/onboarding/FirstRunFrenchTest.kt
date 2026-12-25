package com.kokannadian.companion.app.onboarding

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.overlay.OverlayCopy
import com.kokannadian.companion.app.permissions.PermissionCopy
import com.kokannadian.companion.app.safety.AgeScreen
import com.kokannadian.companion.app.safety.AgeScreenCopy
import com.kokannadian.companion.app.safety.OnboardingNoticeScreen
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.compliance.InMemoryAgeStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

/**
 * French first-run pass (Ko, 2026-12-24): the first-run screens, from the age screen through "Let's chat", the
 * permission steps, the chat controls and the model setup card, in French on a French phone, with English unchanged.
 * Every new French string is PENDING NATIVE-SPEAKER REVIEW. The AI-disclosure text (the R5 notice lines and the Hello
 * page's "I'm an AI" line) and the under-18 block stay English until the OPEN-9 review; that exception is listed here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class FirstRunFrenchTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Context = ApplicationProvider.getApplicationContext()

    private fun res(locale: Locale) =
        app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(locale) }).resources

    private val en = res(Locale.US)
    private val fr = res(Locale.CANADA_FRENCH)

    private fun names(path: String): List<String> =
        Regex("<string name=\"([a-z0-9_]+)\"").findAll(File(path).readText()).map { it.groupValues[1] }.toList()

    private val placeholder = Regex("%(\\d+)\\$[sd]")

    private fun placeholders(s: String) =
        placeholder
            .findAll(s)
            .map { it.value }
            .toList()
            .sorted()

    /** English text that moved from code into values/strings_first_run.xml, with {app} / {companion} as %1$s / %2$s. */
    private val movedFromCode: Map<Int, String> by lazy {
        fun app(s: String) = s.replace("{app}", "%1\$s")

        fun both(s: String) = s.replace("{companion}", "%1\$s").replace("{app}", "%2\$s")
        mapOf(
            R.string.age_title to AgeScreenCopy.TITLE,
            R.string.age_prompt to AgeScreenCopy.PROMPT,
            R.string.age_field_label to AgeScreenCopy.FIELD_LABEL,
            R.string.age_invalid to AgeScreenCopy.INVALID,
            R.string.age_birthday_question to AgeScreenCopy.BIRTHDAY_QUESTION,
            R.string.age_privacy to AgeScreenCopy.PRIVACY,
            R.string.age_continue to "Continue",
            R.string.age_yes to "Yes",
            R.string.age_no to "No",
            R.string.notice_title to "Before you chat",
            R.string.notice_understand to "I understand",
            R.string.onboarding_skip to "Skip",
            R.string.onboarding_next to "Next",
            R.string.onboarding_lets_chat to "Let's chat",
            R.string.onboarding_avatar_description to "%1\$s avatar",
            R.string.onboarding_choose_title to OnboardingPage.ChooseCompanion.title,
            R.string.onboarding_choose_body to OnboardingPage.ChooseCompanion.body,
            R.string.onboarding_hello_title to OnboardingPage.Hello.title.replace("{companion}", "%1\$s"),
            R.string.onboarding_hello_intro to OnboardingPage.CHAT_INTRO_LINE,
            R.string.onboarding_hello_intro_placeholder to OnboardingPage.CHAT_INTRO_PLACEHOLDER,
            R.string.onboarding_report_hint to OnboardingPage.REPORT_HINT.replace("{companion}", "%1\$s"),
            R.string.onboarding_abilities_title to OnboardingPage.Abilities.title,
            R.string.onboarding_abilities_ask to OnboardingPage.ASK_LINE,
            R.string.onboarding_abilities_ask_placeholder to OnboardingPage.ASK_PLACEHOLDER,
            R.string.onboarding_privacy_title to OnboardingPage.Privacy.title,
            R.string.onboarding_privacy_model_line to OnboardingPage.ON_DEVICE_MODEL_LINE,
            R.string.onboarding_privacy_ask_first to "And I always ask first before I change anything on your phone.",
            R.string.perm_notif_title to app(PermissionCopy.NOTIF_TITLE),
            R.string.perm_notif_body to app(PermissionCopy.NOTIF_BODY),
            R.string.perm_notif_allow to PermissionCopy.NOTIF_ALLOW,
            R.string.perm_notif_blocked_hint to app(PermissionCopy.NOTIF_BLOCKED_HINT),
            R.string.perm_notif_channel_blocked_hint to app(PermissionCopy.NOTIF_CHANNEL_BLOCKED_HINT),
            R.string.perm_notif_granted to PermissionCopy.NOTIF_GRANTED,
            R.string.perm_notif_skip_note to app(PermissionCopy.NOTIF_SKIP_NOTE),
            R.string.perm_exact_title to PermissionCopy.EXACT_TITLE,
            R.string.perm_exact_body to app(PermissionCopy.EXACT_BODY),
            R.string.perm_exact_granted to PermissionCopy.EXACT_GRANTED,
            R.string.perm_exact_skip_note to PermissionCopy.EXACT_SKIP_NOTE,
            R.string.overlay_page_title to OverlayCopy.PAGE_TITLE,
            R.string.overlay_page_body to OverlayCopy.PAGE_BODY,
            R.string.overlay_toggle_label to both(OverlayCopy.TOGGLE_LABEL),
            R.string.overlay_explain to both(OverlayCopy.EXPLAIN),
            R.string.overlay_state_on to both(OverlayCopy.STATE_ON),
            R.string.overlay_state_off to OverlayCopy.STATE_OFF,
            R.string.overlay_state_waiting to OverlayCopy.STATE_WAITING,
            R.string.overlay_note_reboot to both(OverlayCopy.NOTE_REBOOT),
        )
    }

    @Test fun englishResourcesRepeatTheCodeTextExactly() {
        movedFromCode.forEach { (id, text) -> assertEquals(en.getResourceEntryName(id), text, en.getString(id)) }
        val caps = OnboardingPage.Abilities.capabilities.map { it.label }
        val ids =
            listOf(
                R.string.onboarding_capability_reminders,
                R.string.onboarding_capability_alarms,
                R.string.onboarding_capability_timers,
                R.string.onboarding_capability_calendar,
                R.string.onboarding_capability_notes,
                R.string.onboarding_capability_apps,
            )
        assertEquals(caps, ids.map { en.getString(it) })
        // The Privacy page body is the model line, a space, then the "ask first" sentence.
        assertEquals(
            OnboardingPage.Privacy.body,
            "{chat_model} " + en.getString(R.string.onboarding_privacy_ask_first),
        )
    }

    @Test fun everyFirstRunKeyHasAFrenchValueWithTheSamePlaceholders() {
        val enKeys = names("src/main/res/values/strings_first_run.xml")
        val frKeys = names("src/main/res/values-fr/strings_first_run.xml")
        assertEquals(enKeys.toSet(), frKeys.toSet() - chatAndModelKeys)
        assertTrue("no duplicate French keys", frKeys.size == frKeys.toSet().size)
        val ids = R.string::class.java.fields.associate { it.name to it.getInt(null) }
        for (key in frKeys) {
            val id = ids.getValue(key)
            val e = en.getString(id)
            val f = fr.getString(id)
            assertTrue("$key French is blank", f.isNotBlank())
            assertEquals("$key placeholders", placeholders(e), placeholders(f))
            if (key !in SAME_IN_FRENCH) assertNotEquals("$key is still English", e, f)
        }
        assertTrue(File("src/main/res/values-fr/strings_first_run.xml").readText().contains("PENDING NATIVE-SPEAKER REVIEW"))
    }

    @Test fun deferredDisclosureTextIsAnExplicitExceptionAndStaysEnglishInFrench() {
        // Listed exception: not translated until the OPEN-9 native-speaker and legal review.
        assertEquals(
            listOf(
                "ComplianceCopy.ONBOARDING_NOTICE_LINES (R5 notice screen)",
                "OnboardingPage.AI_NOTICE (Hello page)",
                "R.string.companion_ai_label (R1 chat header)",
                "ComplianceCopy.UNDER_AGE_TITLE / UNDER_AGE_BODY (under-18 block, pinned 18+ compliance copy)",
            ),
            DEFERRED_ENGLISH,
        )
        val frKeys = names("src/main/res/values-fr/strings_first_run.xml") + names("src/main/res/values-fr/strings.xml")
        listOf("companion_ai_label", "companion_ai_label_description", "companion_ai_notice").forEach {
            assertTrue("$it must stay English for now", it !in frKeys)
        }
        assertEquals("AI companion · not a human", fr.getString(R.string.companion_ai_label))
        // The notice screen still shows the English compliance lines.
        val screen = File("src/main/kotlin/com/kokannadian/companion/app/safety/SafetyScreens.kt").readText()
        assertTrue(screen.contains("ComplianceCopy.ONBOARDING_NOTICE_LINES.forEach"))
        assertTrue(ComplianceCopy.ONBOARDING_NOTICE_LINES.all { it.isNotBlank() })
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        Robolectric
            .buildActivity(ComponentActivity::class.java)
            .setup()
            .get()
            .setContent { CompanionTheme { content() } }
        compose.waitForIdle()
    }

    private fun shows(text: String) =
        assertTrue(
            "\"$text\" not on screen",
            compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
        )

    @Test
    @Config(qualifiers = "fr-rCA-w411dp-h891dp")
    fun ageScreenIsFrenchUnderFrCa() {
        show { AgeScreen(InMemoryAgeStore()) {} }
        shows("Avant de commencer")
        shows("Quelle est ton année de naissance")
        shows("Continuer")
    }

    @Test
    @Config(qualifiers = "fr-rCA-w411dp-h891dp")
    fun noticeScreenChromeIsFrenchAndTheDisclosureLinesStayEnglish() {
        show { OnboardingNoticeScreen {} }
        shows("Avant de discuter")
        shows("Je comprends")
        shows(ComplianceCopy.ONBOARDING_NOTICE_LINES[0])
    }

    @Test
    @Config(qualifiers = "fr-rCA-w411dp-h891dp")
    fun onboardingHelloPageIsFrenchAndItsAiLineStaysEnglish() {
        show { OnboardingScreen(StubPermissionRequester(), sdkInt = 30) {} }
        shows("Salut, moi c'est Maya")
        shows("Passer")
        shows(OnboardingPage.AI_NOTICE)
        shows("Le flirt est désactivé")
    }

    private companion object {
        /** Same word in French. */
        val SAME_IN_FRENCH = setOf("chat_notice_ok")

        /** French for keys whose English lives in values/strings.xml or values/strings_model.xml. */
        val chatAndModelKeys =
            setOf(
                "chat_settings",
                "chat_input_hint",
                "chat_send",
                "chat_notice_ok",
                "chat_listening",
                "chat_stop_reading",
                "onboarding_flirting_opt_in",
            ) +
                Regex("<string name=\"(model_[a-z0-9_]+)\"")
                    .findAll(File("src/main/res/values/strings_model.xml").readText())
                    .map { it.groupValues[1] }
                    .toSet()

        val DEFERRED_ENGLISH =
            listOf(
                "ComplianceCopy.ONBOARDING_NOTICE_LINES (R5 notice screen)",
                "OnboardingPage.AI_NOTICE (Hello page)",
                "R.string.companion_ai_label (R1 chat header)",
                "ComplianceCopy.UNDER_AGE_TITLE / UNDER_AGE_BODY (under-18 block, pinned 18+ compliance copy)",
            )
    }
}
