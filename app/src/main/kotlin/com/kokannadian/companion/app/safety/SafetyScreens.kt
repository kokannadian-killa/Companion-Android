package com.kokannadian.companion.app.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.compliance.AgeGate
import com.kokannadian.companion.chat.compliance.AgeStore
import com.kokannadian.companion.chat.compliance.ChatBuild
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import java.time.LocalDate

/** Which STORE.md §6.3 screen must come before the chat (or onboarding) on this launch. */
enum class SafetyStep { UNDER_AGE, AGE_SCREEN, NOTICE, READY }

object SafetyGate {
    /** R6 first (an under-18 lock wins), then the R5 notice; only then onboarding and chat. */
    fun next(
        age: AgeStore,
        noticeAcknowledged: Boolean,
    ): SafetyStep =
        when {
            age.underAgeLocked -> SafetyStep.UNDER_AGE
            !age.ageConfirmedAdult -> SafetyStep.AGE_SCREEN
            !noticeAcknowledged -> SafetyStep.NOTICE
            else -> SafetyStep.READY
        }
}

/** Neutral age-screen copy (R6): no preset, no example year, nothing that hints at the cutoff. */
object AgeScreenCopy {
    const val TITLE = "Before we start"
    const val PROMPT = "What year were you born?"
    const val FIELD_LABEL = "Birth year"
    const val INVALID = "Please enter a four-digit year."
    const val BIRTHDAY_QUESTION = "Has your birthday this year already happened?"
    const val PRIVACY = "Your answer stays on this phone. We don't store the year you enter."
}

/**
 * R6: the neutral age screen. An empty field with no default or placeholder year; the state uses plain [remember], so
 * the typed year isn't saved across process death either. Only the [AgeGate] result is recorded, never the year.
 */
@Composable
fun AgeScreen(
    store: AgeStore,
    onDone: () -> Unit,
) {
    var year by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    var askBirthday by remember { mutableStateOf(false) }

    fun finish(r: AgeGate.Result) {
        AgeGate.record(r, store, LocalDate.now())
        year = ""
        onDone()
    }
    SafetyPage(stringResource(R.string.age_title), Modifier.testTag("age-screen")) {
        if (!askBirthday) {
            Text(stringResource(R.string.age_prompt), style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                year,
                { v ->
                    year = v.filter(Char::isDigit).take(4)
                    invalid = false
                },
                Modifier.fillMaxWidth().testTag("age-year"),
                label = { Text(stringResource(R.string.age_field_label)) },
                singleLine = true,
                isError = invalid,
                supportingText = if (invalid) ({ Text(stringResource(R.string.age_invalid)) }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Text(stringResource(R.string.age_privacy), style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                when (val r = AgeGate.evaluate(year, LocalDate.now())) {
                    AgeGate.Result.Invalid -> invalid = true
                    AgeGate.Result.NeedsBirthday -> askBirthday = true
                    else -> finish(r)
                }
            }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.age_continue)) }
        } else {
            Text(stringResource(R.string.age_birthday_question), style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { finish(AgeGate.withBirthday(true)) }) { Text(stringResource(R.string.age_yes)) }
                OutlinedButton(onClick = { finish(AgeGate.withBirthday(false)) }) { Text(stringResource(R.string.age_no)) }
            }
        }
    }
}

/** R6 under-18 block: kind, no chat, refund note. Changing the answer needs a data reset (the lock stays). */
@Composable
fun UnderAgeScreen() {
    SafetyPage(ComplianceCopy.UNDER_AGE_TITLE, Modifier.testTag("under-age-screen")) {
        Text(ComplianceCopy.UNDER_AGE_BODY, style = MaterialTheme.typography.bodyLarge)
    }
}

/** R5: one screen before the first chat; not skippable. */
@Composable
fun OnboardingNoticeScreen(onContinue: () -> Unit) {
    SafetyPage(stringResource(R.string.notice_title), Modifier.testTag("onboarding-notice")) {
        ComplianceCopy.ONBOARDING_NOTICE_LINES.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge) }
        Button(onClick = onContinue, Modifier.fillMaxWidth()) { Text(stringResource(R.string.notice_understand)) }
    }
}

@Composable
private fun SafetyPage(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        content()
    }
}

/** R12/R13: the in-app copy of the public Safety page, plus the on-device crisis-card count. */
@Composable
fun SafetyProtocolSection(crisisCardsShown: Int) {
    Column(Modifier.fillMaxWidth().testTag("safety-protocol"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The published text; a test build without the model doesn't say the companions "refuse" (only a model can).
        com.kokannadian.companion.chat.compliance.SafetyProtocol.sectionsFor(ChatBuild.backendKind).forEach { s ->
            Text(s.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            Text(s.body, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "Crisis cards shown on this phone: $crisisCardsShown",
            Modifier.testTag("crisis-count"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
