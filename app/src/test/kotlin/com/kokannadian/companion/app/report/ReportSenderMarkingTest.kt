package com.kokannadian.companion.app.report

import android.app.Application
import android.content.ClipboardManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.chat.report.ChatReport
import com.kokannadian.companion.chat.report.ReportCategory
import com.kokannadian.companion.chat.report.ReportEmail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * EU Art. 50(2) interim marking (docs/EU-AI-OUTPUT-MARKING-SPEC.md C1, STORE R18): the email intent, the share chooser
 * and the clipboard fallback all hand over the reported reply as "AI-generated: …", the same body the preview shows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReportSenderMarkingTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val email =
        ReportEmail.compose(
            ChatReport("abcdef12-0000", 0, ReportCategory.HATEFUL, "note", "the model's reply", "my message", "Allow", "echo", "0.0.1"),
            "Companion",
        )
    private val spec = EmailIntentSpec(null, email.subject, email.body)
    private val marked = "Companion's reply:\n${ComplianceCopy.AI_GENERATED_PREFIX}the model's reply\n"

    @Test fun emailAndShareIntentsCarryTheMarkedReply() {
        for (intent in listOf(ReportSender.emailIntent(spec), ReportSender.shareIntent(spec))) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)!!
            assertEquals(email.body, text)
            assertTrue(text.contains(marked))
        }
    }

    @Test fun sendOpensTheEmailAppWithTheMarkedReply() {
        assertEquals(SendOutcome.EMAIL_APP, ReportSender.send(app, spec, "Send report"))
        val started = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_SENDTO, started.action)
        assertTrue(started.getStringExtra(Intent.EXTRA_TEXT)!!.contains(marked))
    }

    @Test fun theClipboardFallbackCarriesTheMarkedReply() {
        ReportSender.copyToClipboard(app, spec)
        val clip = app.getSystemService(ClipboardManager::class.java).primaryClip!!
        val text = clip.getItemAt(0).text.toString()
        assertEquals(ReportSender.clipText(spec), text)
        assertEquals(email.subject + "\n\n" + email.body, text)
        assertTrue(text.contains(marked))
    }
}
