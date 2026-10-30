package com.kokannadian.companion.licensing.paywall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.ExpiryReason
import com.kokannadian.companion.licensing.R
import java.time.Duration

/**
 * The paywall. Stateless: the caller supplies the [entitlement] and the store [price] and handles the clicks
 * (e.g. via `UnlockCoordinator`).
 *
 * Deliberately plain (no dark patterns): no countdown timer, no fake discount or "offer ends" copy,
 * "Not now" is always shown and as visible as the other actions, and the price is the store's own string.
 *
 * @param price formatted price from `BillingGateway.fullUnlockPrice()`, or null while loading/unavailable.
 * @param busy disables the buttons while a purchase or restore is running.
 * @param message optional one-line status (e.g. "store unavailable", "purchase pending"), shown under the buttons.
 */
@Composable
fun PaywallScreen(
    entitlement: Entitlement,
    price: String?,
    onUnlock: () -> Unit,
    onRestore: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    message: String? = null,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.paywall_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            TrialStatus(entitlement)
            if (entitlement != Entitlement.Unlocked) {
                Text(
                    text = stringResource(R.string.paywall_body),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onUnlock, enabled = !busy && price != null, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.paywall_unlock_button, price ?: stringResource(R.string.paywall_price_placeholder)))
                }
                OutlinedButton(onClick = onRestore, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.paywall_restore_button))
                }
            }
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.paywall_not_now))
            }
        }
    }
}

@Composable
private fun TrialStatus(entitlement: Entitlement) {
    val lines =
        when (entitlement) {
            is Entitlement.Trial -> {
                val days = entitlement.daysRemaining.toInt()
                val messages = entitlement.messagesRemaining
                listOf(
                    pluralStringResource(R.plurals.paywall_trial_days_left, days, days),
                    pluralStringResource(R.plurals.paywall_trial_messages_left, messages, messages),
                )
            }
            is Entitlement.Expired ->
                listOf(
                    when (entitlement.reason) {
                        ExpiryReason.MESSAGES_USED -> stringResource(R.string.paywall_trial_ended_messages)
                        ExpiryReason.TIME_UP -> stringResource(R.string.paywall_trial_ended_time)
                    },
                )
            Entitlement.Unlocked -> listOf(stringResource(R.string.paywall_unlocked))
        }
    lines.forEach {
        Text(text = it, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Preview(showBackground = true)
@Composable
private fun PaywallTrialPreview() {
    MaterialTheme {
        PaywallScreen(
            entitlement = Entitlement.Trial(timeRemaining = Duration.ofHours(30), messagesRemaining = 12),
            price = "{{price}}",
            onUnlock = {},
            onRestore = {},
            onNotNow = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PaywallExpiredPreview() {
    MaterialTheme {
        PaywallScreen(
            entitlement = Entitlement.Expired(ExpiryReason.TIME_UP),
            price = "{{price}}",
            onUnlock = {},
            onRestore = {},
            onNotNow = {},
        )
    }
}
