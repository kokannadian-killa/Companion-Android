package com.kokannadian.companion.app.safety

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.telephony.TelephonyManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.SystemCard
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.safety.CrisisContact
import com.kokannadian.companion.chat.safety.CrisisResourceSet
import com.kokannadian.companion.chat.safety.CrisisResources
import java.util.Locale

/** A system item in the chat list ([UiMessage.system]): app UI, never a companion bubble. */
@Composable
fun SystemCardItem(message: UiMessage) {
    when (message.system) {
        SystemCard.AI_NOTICE -> AiNoticeBanner(message.text)
        SystemCard.CRISIS -> CrisisCard(message.text, message.language)
        null -> Unit
    }
}

/** R2/R3: "You're chatting with an AI, not a person..." in system styling. */
@Composable
fun AiNoticeBanner(text: String) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("ai-notice-banner"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Text(
            text,
            Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

/**
 * R10/R11: the crisis card. System styling (not the companion's bubble, avatar or voice), the fixed supportive line,
 * then tap-to-call / tap-to-text / link buttons for the device region's bundled lines. Works offline. The words and
 * line labels follow [language] (the triggering message's language, else the device's; values/ or values-fr/); the
 * numbers and links are always the region's.
 */
@Composable
fun CrisisCard(
    line: String,
    language: String? = null,
) {
    val context = LocalContext.current
    val set = remember { crisisResourcesFor(context) }
    val text = remember(language, set) { CrisisCardText.of(localizedResources(context, language), set) }
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("crisis-card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text.title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(line, style = MaterialTheme.typography.bodyMedium)
            Text(text.headline, style = MaterialTheme.typography.bodyMedium)
            set.contacts.zip(text.labels).forEach { (c, label) ->
                OutlinedButton(onClick = { openContact(context, c) }, Modifier.fillMaxWidth()) { Text(label) }
            }
            Text(text.emergencyNote, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** The crisis card's words in one language; [labels] line up with [CrisisResourceSet.contacts]. */
data class CrisisCardText(
    val title: String,
    val headline: String,
    val labels: List<String>,
    val emergencyNote: String,
) {
    companion object {
        fun of(
            res: Resources,
            set: CrisisResourceSet,
        ): CrisisCardText =
            CrisisCardText(
                title = res.getString(R.string.crisis_card_title),
                headline = res.getString(headlineRes(set.region)),
                labels = set.contacts.map { c -> labelRes(c.key)?.let(res::getString) ?: c.label },
                emergencyNote =
                    res.getString(
                        if (set.region == "US" ||
                            set.region == "CA"
                        ) {
                            R.string.crisis_note_911
                        } else {
                            R.string.crisis_note_local
                        },
                    ),
            )

        @StringRes
        fun headlineRes(region: String): Int =
            when (region) {
                "US" -> R.string.crisis_headline_us
                "CA" -> R.string.crisis_headline_ca
                "UK_IE" -> R.string.crisis_headline_uk_ie
                else -> R.string.crisis_headline_other
            }

        /** [CrisisContact.key] -> its label string; null for an unknown key (the English label is shown). */
        @StringRes
        fun labelRes(key: String): Int? =
            when (key) {
                "us_call" -> R.string.crisis_label_us_call
                "us_text" -> R.string.crisis_label_us_text
                "us_text_home" -> R.string.crisis_label_us_text_home
                "us_chat" -> R.string.crisis_label_us_chat
                "ca_call" -> R.string.crisis_label_ca_call
                "ca_text" -> R.string.crisis_label_ca_text
                "ca_web" -> R.string.crisis_label_ca_web
                "uk_call" -> R.string.crisis_label_uk_call
                "uk_web" -> R.string.crisis_label_uk_web
                "other_web" -> R.string.crisis_label_other_web
                else -> null
            }
    }
}

/** [context]'s resources in [language] ("fr", "en"); null = as the device is set. */
fun localizedResources(
    context: Context,
    language: String?,
): Resources {
    if (language.isNullOrBlank()) return context.resources
    val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
    return context.createConfigurationContext(config).resources
}

/** R11: bundled lines by device region (Locale country, then SIM country; no permission, no network). */
fun crisisResourcesFor(context: Context): CrisisResourceSet {
    val sim = (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.simCountryIso
    return CrisisResources.select(Locale.getDefault().country, sim)
}

/** Internal for tests: a start that throws (no app, or SecurityException from policy) leaves the card as is. */
internal fun openContact(
    context: Context,
    c: CrisisContact,
) {
    // ACTION_DIAL / SENDTO only open the dialer or messages app with the number filled in: no CALL_PHONE / SEND_SMS.
    val intent =
        when (c) {
            is CrisisContact.Call -> Intent(Intent.ACTION_DIAL, "tel:${c.number}".toUri())
            is CrisisContact.Text ->
                Intent(Intent.ACTION_SENDTO, "smsto:${c.number}".toUri()).apply { c.body?.let { putExtra("sms_body", it) } }
            is CrisisContact.Link -> Intent(Intent.ACTION_VIEW, c.url.toUri())
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: RuntimeException) {
        // No dialer / SMS app / browser (e.g. a tablet; ActivityNotFoundException), or one we may not start
        // (SecurityException: work profile or device policy): the number stays visible on the card.
    }
}
