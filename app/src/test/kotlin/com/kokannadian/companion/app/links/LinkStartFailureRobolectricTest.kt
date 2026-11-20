package com.kokannadian.companion.app.links

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.overlay.openOverlaySettings
import com.kokannadian.companion.app.report.EmailIntentSpec
import com.kokannadian.companion.app.report.ReportSender
import com.kokannadian.companion.app.report.SendOutcome
import com.kokannadian.companion.app.safety.openContact
import com.kokannadian.companion.app.settings.PrivacyLink
import com.kokannadian.companion.chat.safety.CrisisContact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * User-tapped links and share intents (privacy link, report email/share, overlay settings page, crisis card
 * call/text/link) must not crash when
 * startActivity throws. ActivityNotFoundException was already handled; a SecurityException (handler not exported,
 * blocked by a work profile or device policy) used to escape the tap handler and crash the app.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class LinkStartFailureRobolectricTest {
    private val app: Context = ApplicationProvider.getApplicationContext()

    /** A context whose startActivity throws [error] and counts the attempts; everything else is the real app. */
    private class ThrowingStart(
        base: Context,
        private val error: () -> RuntimeException,
    ) : ContextWrapper(base) {
        var attempts = 0

        override fun startActivity(intent: Intent?) {
            attempts++
            throw error()
        }
    }

    private fun clip(): String? =
        app
            .getSystemService(ClipboardManager::class.java)
            ?.primaryClip
            ?.getItemAt(0)
            ?.text
            ?.toString()

    private val spec = EmailIntentSpec(to = "support@example.com", subject = "Report", text = "AI-generated: hello")

    @Test fun privacyLinkSecurityExceptionCopiesTheLinkInsteadOfCrashing() {
        val ctx = ThrowingStart(app) { SecurityException("not exported") }
        assertEquals(PrivacyLink.Outcome.COPIED, PrivacyLink.open(ctx, "https://example.com/privacy"))
        assertEquals(1, ctx.attempts)
        assertEquals("https://example.com/privacy", clip())
    }

    @Test fun privacyLinkNoBrowserStillCopies() {
        val ctx = ThrowingStart(app) { ActivityNotFoundException() }
        assertEquals(PrivacyLink.Outcome.COPIED, PrivacyLink.open(ctx, "https://example.com/privacy"))
    }

    @Test fun reportSecurityExceptionOnEmailAndShareFallsBackToClipboard() {
        val ctx = ThrowingStart(app) { SecurityException("blocked by policy") }
        assertEquals(SendOutcome.COPIED, ReportSender.send(ctx, spec, "Send report"))
        assertEquals(2, ctx.attempts) // email app, then the share chooser
        assertEquals(ReportSender.clipText(spec), clip())
    }

    @Test fun reportNoEmailAppStillFallsBackToClipboard() {
        val ctx = ThrowingStart(app) { ActivityNotFoundException() }
        assertEquals(SendOutcome.COPIED, ReportSender.send(ctx, spec, "Send report"))
    }

    @Test fun reportOpensEmailAppWhenStartSucceeds() {
        assertEquals(SendOutcome.EMAIL_APP, ReportSender.send(app, spec, "Send report"))
    }

    @Test fun overlaySettingsPageThatThrowsReturnsFalse() {
        val page = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        assertFalse(openOverlaySettings(ThrowingStart(app) { SecurityException("policy") }, page))
        assertFalse(openOverlaySettings(ThrowingStart(app) { ActivityNotFoundException() }, page))
        assertTrue(openOverlaySettings(app, page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
    }

    @Test fun crisisCardCallTextAndLinkThatThrowStayOnTheCard() {
        val contacts =
            listOf(
                CrisisContact.Call("Call", "988"),
                CrisisContact.Text("Text", "988", body = "HOME"),
                CrisisContact.Link("Chat", "https://988lifeline.org/chat"),
            )
        for (error in listOf<() -> RuntimeException>({ SecurityException("policy") }, { ActivityNotFoundException() })) {
            val ctx = ThrowingStart(app, error)
            contacts.forEach { openContact(ctx, it) } // must not throw
            assertEquals(3, ctx.attempts)
        }
    }
}
