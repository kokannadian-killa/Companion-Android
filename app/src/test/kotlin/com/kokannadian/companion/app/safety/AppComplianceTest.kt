package com.kokannadian.companion.app.safety

import com.kokannadian.companion.app.licensing.RecordingEntitlements
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.app.report.BubbleMenu
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.compliance.InMemoryAgeStore
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.ExpiryReason
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Duration

/**
 * App-side checks for docs/STORE.md §6.3, named by requirement (see docs/COMPLIANCE.md). The pure logic is tested in
 * :chat's StoreComplianceTest; here: strings, screen gates, SendGate, Settings and the wiring in ChatSession.
 */
class AppComplianceTest {
    private val main = File("src/main/kotlin/com/kokannadian/companion/app")

    private fun src(path: String) = File(main, path).readText()

    private fun string(name: String): String =
        Regex("<string name=\"$name\">(.*?)</string>")
            .find(File("src/main/res/values/strings.xml").readText())!!
            .groupValues[1]

    @Test fun `R01 header label is the STORE wording and always shown under the name`() {
        assertEquals(ComplianceCopy.AI_LABEL, string("companion_ai_label"))
        val chat = src("chat/ChatScreen.kt")
        assertTrue(chat.contains("ChatHeader(name) {"))
        assertEquals(2, Regex("CompanionNameWithAiLabel\\(name, Modifier").findAll(src("chat/ChatHeader.kt")).count())
        val header = src("companion/AiDisclosure.kt").substringAfter("fun CompanionNameWithAiLabel(")
        assertTrue(
            Regex(
                "Column\\(modifier\\) \\{\\s*Text\\(\\s*name,[\\s\\S]{0,200}maxLines = 1,\\s*overflow = TextOverflow.Ellipsis,[^)]{0,60}\\)\\s*AiLabel\\(name",
            ).containsMatchIn(header),
        )
    }

    @Test fun `R02 R03 banner is checked when chat opens, before each message and on the periodic tick`() {
        val s = src("chat/ChatSession.kt")
        assertTrue(Regex("fun greet\\(\\)[\\s\\S]{0,120}checkAiNotice\\(\\)").containsMatchIn(s))
        assertTrue(Regex("checkAiNotice\\(\\)\\s*controller.send\\(text\\)").containsMatchIn(s))
        // showAiNotice() wraps controller.showAiNotice with the backend-gated text (OnboardingPrivacyCopyTest).
        assertTrue(s.contains("aiNotice.checkReminderOnly() == AiNoticeSchedule.Due.REMINDER) showAiNotice()"))
    }

    @Test fun `R05 R06 gate order is under-18 lock, then age screen, then notice, then chat`() {
        val age = InMemoryAgeStore()
        assertEquals(SafetyStep.AGE_SCREEN, SafetyGate.next(age, noticeAcknowledged = true))
        age.ageConfirmedAdult = true
        assertEquals(SafetyStep.NOTICE, SafetyGate.next(age, noticeAcknowledged = false))
        assertEquals(SafetyStep.READY, SafetyGate.next(age, noticeAcknowledged = true))
        age.underAgeLocked = true
        assertEquals(SafetyStep.UNDER_AGE, SafetyGate.next(age, noticeAcknowledged = true))
        val root = src("MainActivity.kt")
        assertTrue(root.indexOf("SafetyGate.next") in 0 until root.indexOf("OnboardingScreen("))
    }

    @Test fun `R05 notice screen shows every STORE line and cannot be skipped`() {
        val screen = src("safety/SafetyScreens.kt")
        assertTrue(screen.contains("ComplianceCopy.ONBOARDING_NOTICE_LINES.forEach"))
        val notice = screen.substringAfter("fun OnboardingNoticeScreen").substringBefore("@Composable")
        assertFalse(notice, Regex("(?i)skip|not now|later").containsMatchIn(notice))
    }

    @Test fun `R06 age screen is neutral, has no preset and stores no year`() {
        listOf(AgeScreenCopy.TITLE, AgeScreenCopy.PROMPT, AgeScreenCopy.FIELD_LABEL, AgeScreenCopy.INVALID, AgeScreenCopy.BIRTHDAY_QUESTION)
            .forEach { t ->
                assertFalse(t, Regex("\\d{2}").containsMatchIn(t.replace("four-digit", ""))) // no example year, no "18"
                assertFalse(t, Regex("(?i)adult|old enough|over|under|minor").containsMatchIn(t))
            }
        val screen = src("safety/SafetyScreens.kt").substringAfter("fun AgeScreen(").substringBefore("fun UnderAgeScreen")
        assertTrue(screen.contains("mutableStateOf(\"\")"))
        assertFalse(screen.contains("rememberSaveable"))
        assertFalse(screen.contains("placeholder"))
        val keys =
            listOf(
                SafetyPrefs.K_ADULT,
                SafetyPrefs.K_ADULT_ON,
                SafetyPrefs.K_UNDER_AGE,
                SafetyPrefs.K_NOTICE_ACK,
                SafetyPrefs.K_LAST_ACTIVITY,
                SafetyPrefs.K_LAST_NOTICE,
                SafetyPrefs.K_CRISIS_COUNT,
            )
        keys.forEach { assertFalse(it, Regex("year|birth|age_value|dob").containsMatchIn(it)) }
        assertEquals(ComplianceCopy.UNDER_AGE_TITLE, "This app is for ages 18 and over")
        assertTrue(ComplianceCopy.UNDER_AGE_BODY.contains("refund"))
    }

    @Test fun `R10 a crisis message is never blocked by the paywall or counted`() =
        runTest {
            for (reason in ExpiryReason.entries) {
                val expired = RecordingEntitlements(Entitlement.Expired(reason))
                assertEquals(SendGate.Decision.SEND, SendGate(expired).admit(crisis = true))
                assertEquals(0, expired.messages)
            }
            val trial = RecordingEntitlements(Entitlement.Trial(Duration.ofDays(1), messagesRemaining = 1))
            assertEquals(SendGate.Decision.SEND, SendGate(trial).admit(crisis = true))
            assertEquals(0, trial.messages)
            val session = src("chat/ChatSession.kt")
            // The crisis flag goes to the send gate through ChatSubmitPolicy, which never holds a crisis message, even
            // while the on-device model isn't ready (ChatSubmitPolicyTest), and the busy hold never applies to it.
            assertTrue(Regex("val crisis = controller.isCrisis\\(text\\)").containsMatchIn(session))
            assertTrue(session.contains("if (holdWhileBusy && !crisis && controller.state.value.busy && !heldSend.awaitReplyDone(ticket))"))
            assertTrue(
                Regex(
                    "val decision = ChatSubmitPolicy.decide\\(crisis, readinessNow\\(\\), toolIntent\\) " +
                        "\\{ licensing.sendGate.admit\\(it\\) \\}",
                ).containsMatchIn(session),
            )
        }

    @Test fun `R10 crisis card is system UI, never spoken or reported`() {
        val card = UiMessage(1, fromUser = false, text = ComplianceCopy.CRISIS_LINE, system = SystemCard.CRISIS)
        assertFalse(card.reportable)
        assertTrue(BubbleMenu.itemsFor(card).isEmpty())
        assertTrue(src("chat/ChatVoiceBridge.kt").contains("it.system == null"))
        assertTrue(src("chat/ChatScreen.kt").contains("SystemCardItem(m)"))
    }

    @Test fun `R11 card opens dialer, messages or browser without call or SMS permissions`() {
        val cards = src("safety/SafetyCards.kt")
        assertTrue(cards.contains("Intent.ACTION_DIAL"))
        assertTrue(cards.contains("Intent.ACTION_SENDTO"))
        assertTrue(cards.contains("CrisisResources.select(Locale.getDefault().country, sim)"))
        assertTrue(cards.contains("simCountryIso"))
        assertFalse(cards.contains("ACTION_CALL"))
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("CALL_PHONE"))
        assertFalse(manifest.contains("SEND_SMS"))
    }

    @Test fun `R12 R13 Settings Safety shows the protocol and the on-device count`() {
        val settings = src("settings/SettingsScreen.kt")
        assertTrue(settings.contains("SafetyProtocolSection(remember { SafetyPrefs.get(context).count })"))
        assertTrue(src("chat/ChatSession.kt").contains("onCrisisCard = { safety.increment() }"))
    }

    private val logCall = Regex("\\b(android\\.util\\.Log|Log\\.[A-Za-z]+\\s*\\(|println\\s*\\(|printStackTrace\\s*\\(|Timber\\.)")

    // :actions runs in the same process (reminder receivers, tools), so its sources are held to the same rule.
    @Test fun `R14 no logging calls in app, voice or actions sources`() {
        listOf(File("src/main"), File("../voice/src/main"), File("../actions/src/main")).forEach { root ->
            assertTrue("scan root exists: $root", root.isDirectory)
            root.walkTopDown().filter { it.extension in setOf("kt", "java") }.forEach { f ->
                assertFalse(f.path, logCall.containsMatchIn(f.readText()))
            }
        }
    }

    @Test fun `R14 logging scan catches the former Piper logs and other logging forms`() {
        listOf(
            "Log.w(TAG, \"Piper voice failed to load\", t)",
            "Log.w(TAG, \"Piper synthesis failed\", t)",
            "log = { Log.w(\"CompanionReminders\", it) },", // the former ActionsGraph reminder log hook
            "import android.util.Log",
            "Log.wtf(TAG, error)",
            "println(message)",
            "failure.printStackTrace()",
            "Timber.e(failure)",
        ).forEach { call -> assertTrue("must reject: $call", logCall.containsMatchIn(call)) }
        assertFalse(logCall.containsMatchIn("broken = true; return null"))
        assertFalse(logCall.containsMatchIn("listener.onError(id)"))
    }

    @Test fun `R14 safety prefs are excluded from backup`() {
        val rules = File("src/main/res/xml").listFiles().orEmpty().filter { it.name.contains("backup") || it.name.contains("extraction") }
        assertTrue(rules.isNotEmpty())
        rules.forEach { f -> assertFalse(f.name, Regex("<include").containsMatchIn(f.readText())) }
    }

    @Test fun `R18 copied AI replies are marked AI-generated, user text is not`() {
        val ai = UiMessage(1, fromUser = false, text = "Hello!")
        val user = UiMessage(2, fromUser = true, text = "hi")
        assertEquals("AI-generated: Hello!", BubbleMenu.copyText(ai))
        assertEquals("hi", BubbleMenu.copyText(user))
        assertTrue(src("report/ReportableBubble.kt").contains("BubbleMenu.copyText(message)"))
    }
}
