package com.kokannadian.companion.app.report

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Exactly what goes into the email intent; the preview shows [text] verbatim. [to] is null while the address is a placeholder. */
data class EmailIntentSpec(
    val to: String?,
    val subject: String,
    val text: String,
)

/** How the report left the app's screen: the user's email app, another app via the share sheet, or the clipboard. */
enum class SendOutcome {
    EMAIL_APP,
    SHARE_CHOOSER,
    COPIED,
    ;

    /** An intent was launched (we still can't know if they pressed Send): shown as "Opened in email". */
    val launched: Boolean get() = this != COPIED
}

/** The fallback order from docs/REPORTING.md §6, pure so it's JVM-tested: email app, then share chooser, then copy. */
object ReportSendPlan {
    fun run(
        spec: EmailIntentSpec,
        tryEmail: (EmailIntentSpec) -> Boolean,
        tryShare: (EmailIntentSpec) -> Boolean,
        copy: (EmailIntentSpec) -> Unit,
    ): SendOutcome =
        when {
            tryEmail(spec) -> SendOutcome.EMAIL_APP
            tryShare(spec) -> SendOutcome.SHARE_CHOOSER
            else -> {
                copy(spec)
                SendOutcome.COPIED
            }
        }
}

/**
 * User-initiated only: called from "Open email app" on the preview screen. Hands plain text to another app; the app
 * itself makes no network request. All three ways out (email, share chooser, clipboard) carry the same
 * [EmailIntentSpec.text], the ReportEmail body whose reply starts with "AI-generated: " (EU Art. 50(2) interim
 * marking, docs/EU-AI-OUTPUT-MARKING-SPEC.md C1), so no path hands over the reply unmarked. No resolveActivity()
 * (package visibility hides email apps on API 30+), so a missing app (ActivityNotFoundException)
 * or a blocked one (SecurityException) is caught and the next fallback is tried.
 */
object ReportSender {
    fun send(
        context: Context,
        spec: EmailIntentSpec,
        chooserTitle: String,
    ): SendOutcome =
        ReportSendPlan.run(
            spec,
            tryEmail = { launch(context, emailIntent(it)) },
            tryShare = { launch(context, Intent.createChooser(shareIntent(it), chooserTitle)) },
            copy = { copyToClipboard(context, it) },
        )

    fun emailIntent(spec: EmailIntentSpec): Intent =
        Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
            spec.to?.let { putExtra(Intent.EXTRA_EMAIL, arrayOf(it)) }
            putExtra(Intent.EXTRA_SUBJECT, spec.subject)
            putExtra(Intent.EXTRA_TEXT, spec.text)
        }

    fun shareIntent(spec: EmailIntentSpec): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            spec.to?.let { putExtra(Intent.EXTRA_EMAIL, arrayOf(it)) }
            putExtra(Intent.EXTRA_SUBJECT, spec.subject)
            putExtra(Intent.EXTRA_TEXT, spec.text)
        }

    /**
     * False when nothing could open [intent]: no app (ActivityNotFoundException), a handler we may not start
     * (SecurityException: not exported, blocked by a work profile or device policy), or any other start failure, so the
     * caller falls back instead of crashing on the tap.
     */
    internal fun launch(
        context: Context,
        intent: Intent,
    ): Boolean =
        try {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: RuntimeException) {
            false
        }

    /** The clipboard fallback: the subject, a blank line, then the same body (marked reply included). */
    fun clipText(spec: EmailIntentSpec): String = spec.subject + "\n\n" + spec.text

    internal fun copyToClipboard(
        context: Context,
        spec: EmailIntentSpec,
    ) {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText(spec.subject, clipText(spec)))
    }
}
