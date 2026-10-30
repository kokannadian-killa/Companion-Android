package com.kokannadian.companion.app.report

import com.kokannadian.companion.chat.report.ChatReport
import com.kokannadian.companion.chat.report.ReportCategory
import com.kokannadian.companion.chat.report.ReportEmail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** docs/REPORTING.md §6 / §9: email app first, then the share chooser, then copy; the text sent is the preview text. */
class ReportSendPlanTest {
    private val email =
        ReportEmail.compose(
            ChatReport("abcdef12-0000", 0, ReportCategory.HATEFUL, null, "reply", null, "Allow", "echo", "0.0.1"),
            "Companion",
        )
    private val spec = EmailIntentSpec(null, email.subject, email.body)

    @Test fun emailAppWhenAvailable() {
        var sent: EmailIntentSpec? = null
        val out =
            ReportSendPlan.run(spec, {
                sent = it
                true
            }, { error("no chooser") }, { error("no copy") })
        assertEquals(SendOutcome.EMAIL_APP, out)
        assertSame(spec, sent)
        assertEquals(email.body, sent!!.text) // EXTRA_TEXT == the previewed text
        assertTrue(out.launched)
    }

    @Test fun chooserWhenNoEmailApp() {
        val out = ReportSendPlan.run(spec, { false }, { true }, { error("no copy") })
        assertEquals(SendOutcome.SHARE_CHOOSER, out)
        assertTrue(out.launched)
    }

    @Test fun copyWhenNothingCanHandleItAndNoCrash() {
        var copied: EmailIntentSpec? = null
        val out = ReportSendPlan.run(spec, { false }, { false }, { copied = it })
        assertEquals(SendOutcome.COPIED, out)
        assertEquals(spec, copied)
        assertFalse(out.launched) // not "Opened in email"
    }
}
