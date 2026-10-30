package com.kokannadian.companion.app.safety

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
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
        SystemCard.CRISIS -> CrisisCard(message.text)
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
 * then tap-to-call / tap-to-text / link buttons for the device region's bundled lines. Works offline.
 */
@Composable
fun CrisisCard(line: String) {
    val context = LocalContext.current
    val set = remember { crisisResourcesFor(context) }
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("crisis-card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Support is available",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(line, style = MaterialTheme.typography.bodyMedium)
            Text(set.headline, style = MaterialTheme.typography.bodyMedium)
            set.contacts.forEach { c ->
                OutlinedButton(onClick = { open(context, c) }, Modifier.fillMaxWidth()) { Text(c.label) }
            }
            Text(set.emergencyNote, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** R11: bundled lines by device region (Locale country, then SIM country; no permission, no network). */
fun crisisResourcesFor(context: Context): CrisisResourceSet {
    val sim = (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.simCountryIso
    return CrisisResources.select(Locale.getDefault().country, sim)
}

private fun open(
    context: Context,
    c: CrisisContact,
) {
    // ACTION_DIAL / SENDTO only open the dialer or messages app with the number filled in: no CALL_PHONE / SEND_SMS.
    val intent =
        when (c) {
            is CrisisContact.Call -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.number}"))
            is CrisisContact.Text ->
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${c.number}")).apply { c.body?.let { putExtra("sms_body", it) } }
            is CrisisContact.Link -> Intent(Intent.ACTION_VIEW, Uri.parse(c.url))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No dialer / SMS app / browser (e.g. a tablet): the number stays visible on the card.
    }
}
