package com.kokannadian.companion.app.overlay.voice

import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.app.licensing.SendGate
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.ChatUiState
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.core.voice.SpeechSynthesizer
import com.kokannadian.companion.voice.PushToTalkRecognizer
import com.kokannadian.companion.voice.VoiceController
import com.kokannadian.companion.voice.VoiceSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * STORE.md §6.3 on the push-to-talk screen, with the chat's own components: the main chat's gate (R5/R6), the crisis
 * card with tap-to-call / tap-to-text (R10/R11, never spoken) and the R1 AI label.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class PushToTalkComplianceTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private var savedLocale: Locale = Locale.getDefault()

    private class FakeRecognizer : PushToTalkRecognizer {
        var listens = 0
        private var current: CompletableDeferred<String?>? = null
        override val partialTranscript: StateFlow<String> = MutableStateFlow("")

        override suspend fun listenOnce(): String? {
            listens++
            return CompletableDeferred<String?>().also { current = it }.await()
        }

        override fun stopListening() {
            current?.complete("I don't want to be here anymore")
        }

        override fun cancel() {
            current?.complete(null)
        }
    }

    private class FakeSpeaker : SpeechSynthesizer {
        val spoken = mutableListOf<String>()

        override suspend fun speak(text: String) {
            spoken += text
        }

        override fun stop() = Unit
    }

    private val recognizer = FakeRecognizer()
    private val speaker = FakeSpeaker()

    @Before fun setUp() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.CANADA)
        SafetyPrefs.get(app).apply {
            underAgeLocked = false
            ageConfirmedAdult = false
            noticeAcknowledged = false
        }
        OnboardingPrefs(app).done = false
    }

    @After fun tearDown() {
        scope.cancel()
        Locale.setDefault(savedLocale)
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun launchPushToTalk(): ComponentActivity {
        val activity =
            Robolectric
                .buildActivity(PushToTalkActivity::class.java, Intent(PushToTalkActivity.ACTION_PUSH_TO_TALK).setPackage(app.packageName))
                .setup()
                .get()
        idle()
        return activity
    }

    private fun assertWentToOnboarding(activity: ComponentActivity) {
        assertTrue("closes itself", activity.isFinishing)
        val next = assertNotNull(shadowOf(activity).nextStartedActivity)
        assertEquals(MainActivity::class.java.name, next.component?.className) // the root shows age, notice, onboarding
        assertNull("no mic permission prompt", shadowOf(activity).lastRequestedPermission)
        assertEquals(0, recognizer.listens)
    }

    private fun <T> assertNotNull(value: T?): T {
        assertTrue("expected a value", value != null)
        return value!!
    }

    @Test fun ungatedUserGoesToOnboardingAndTheMicNeverOpens() {
        assertWentToOnboarding(launchPushToTalk()) // age not confirmed
    }

    @Test fun ageConfirmedButNoticeNotAcknowledgedStillGoesToOnboarding() {
        SafetyPrefs.get(app).ageConfirmedAdult = true
        assertWentToOnboarding(launchPushToTalk())
    }

    @Test fun underAgeLockGoesToTheRootAndTheMicNeverOpens() {
        SafetyPrefs.get(app).apply {
            ageConfirmedAdult = true
            noticeAcknowledged = true
            underAgeLocked = true
        }
        OnboardingPrefs(app).done = true
        assertWentToOnboarding(launchPushToTalk())
    }

    @Test fun safetyGatePassedButOnboardingNotDoneGoesToOnboarding() {
        SafetyPrefs.get(app).apply {
            ageConfirmedAdult = true
            noticeAcknowledged = true
        }
        assertWentToOnboarding(launchPushToTalk())
    }

    /** A gated-in session whose next turn the crisis check answers with the crisis card (ChatController.crisisTurn). */
    private fun crisisSession(): PushToTalkSession {
        val chat = MutableStateFlow(ChatUiState(messages = listOf(UiMessage(1, false, "Hi!"))))
        val voice = VoiceController(speaker, recognizer, scope, hasMicPermission = { true })
        voice.applySettings(VoiceSettings(speakReplies = true))
        return PushToTalkSession(
            voice = voice,
            chat = chat,
            submit = { text, onDecision ->
                onDecision(SendGate.Decision.SEND) // R10: a crisis message is never blocked by the paywall
                chat.update {
                    it.copy(
                        messages =
                            it.messages +
                                UiMessage(2, true, text, sensitive = true) +
                                UiMessage(3, false, ComplianceCopy.CRISIS_LINE, system = SystemCard.CRISIS),
                    )
                }
            },
            hasMicPermission = { true },
            requestMicPermission = {},
            scope = scope,
            gatePassed = { true },
            onGateRequired = {},
        )
    }

    private fun render(session: PushToTalkSession): ComponentActivity {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompanionTheme { PushToTalkScreen(session, companionName = "Maya", onCancel = {}, onOpenChat = {}, onOpenAppInfo = {}) }
        }
        idle()
        return activity
    }

    @Test fun crisisCardRendersWithCallAndTextButtonsAndIsNotSpoken() {
        val session = crisisSession()
        session.press()
        session.release()
        val activity = render(session)
        val nodes = semanticsNodes(activity)

        assertTrue(nodes.any { it.text().contains(ComplianceCopy.CRISIS_LINE) })
        val call = nodes.single { it.text() == "Call 9-8-8" }
        val text = nodes.single { it.text() == "Text 9-8-8" }
        assertTrue(speaker.spoken.isEmpty()) // never in Maya's voice, no TTS at all
        assertNull(session.reply.value)

        call.click()
        val dial = assertNotNull(shadowOf(activity).nextStartedActivity)
        assertEquals(Intent.ACTION_DIAL, dial.action)
        assertEquals("tel:988", dial.dataString)
        text.click()
        val sms = assertNotNull(shadowOf(activity).nextStartedActivity)
        assertEquals(Intent.ACTION_SENDTO, sms.action)
        assertEquals("smsto:988", sms.dataString)
    }

    @Test fun aiLabelIsVisibleOnThePushToTalkScreen() {
        val activity = render(crisisSession())
        val description = activity.getString(R.string.companion_ai_label_description, "Maya")
        val label = semanticsNodes(activity).single { description in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        assertTrue("laid out with a size", label.boundsInRoot.width > 0f && label.boundsInRoot.height > 0f)
        assertEquals(ComplianceCopy.AI_LABEL, activity.getString(R.string.companion_ai_label))
    }

    private fun SemanticsNode.text(): String = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString("") { it.text }

    private fun SemanticsNode.click() {
        val action = assertNotNull(config.getOrNull(SemanticsActions.OnClick)?.action)
        action()
        idle()
    }

    /** Every node of the merged semantics tree (what TalkBack and compose-test see). */
    private fun semanticsNodes(activity: ComponentActivity): List<SemanticsNode> {
        val root = assertNotNull(findRoot(activity.window.decorView))
        val out = mutableListOf<SemanticsNode>()

        fun walk(n: SemanticsNode) {
            out += n
            n.children.forEach(::walk)
        }
        walk(root.semanticsOwner.rootSemanticsNode)
        return out
    }

    private fun findRoot(v: View): RootForTest? {
        if (v is RootForTest) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findRoot(v.getChildAt(i))?.let { return it }
        return null
    }
}
