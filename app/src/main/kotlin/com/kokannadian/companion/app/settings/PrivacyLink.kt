package com.kokannadian.companion.app.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import com.kokannadian.companion.R
import java.net.URI

/**
 * The Settings "Privacy policy" link (docs/PRIVACY.md Part B). The URL comes from `BuildConfig.PRIVACY_POLICY_URL`
 * (empty by default; `-PprivacyPolicyUrl=https://…`). The rules are pure so they are JVM-tested.
 */
object PrivacyLink {
    /** The URL to open, or null to hide the row: blank, unparsable, not `https`, or without a host. */
    fun validUrl(raw: String?): String? {
        val url = raw?.trim().orEmpty()
        if (url.isEmpty() || url.any { it.isWhitespace() }) return null
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        if (uri.host.isNullOrBlank()) return null
        return url
    }

    /** Exactly what the ACTION_VIEW intent carries. */
    data class ViewIntentSpec(
        val action: String,
        val uri: String,
    )

    fun viewSpec(url: String) = ViewIntentSpec(Intent.ACTION_VIEW, url)

    /** How the link left the screen: opened in a browser, or copied because nothing could open it. */
    enum class Outcome { OPENED, COPIED }

    /** Open [url] if it's valid (null = ignored): try the browser, else copy the link. */
    fun open(
        url: String?,
        tryView: (ViewIntentSpec) -> Boolean,
        copy: (String) -> Unit,
    ): Outcome? {
        val valid = validUrl(url) ?: return null
        if (tryView(viewSpec(valid))) return Outcome.OPENED
        copy(valid)
        return Outcome.COPIED
    }

    /** Android side of [open]: ACTION_VIEW, falling back to the clipboard plus a toast. */
    fun open(
        context: Context,
        url: String?,
    ): Outcome? =
        open(
            url,
            tryView = { spec -> launch(context, Intent(spec.action, spec.uri.toUri())) },
            copy = { link ->
                context
                    .getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.settings_privacy_policy), link))
                Toast.makeText(context, context.getString(R.string.settings_privacy_policy_copied, link), Toast.LENGTH_LONG).show()
            },
        )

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
}
