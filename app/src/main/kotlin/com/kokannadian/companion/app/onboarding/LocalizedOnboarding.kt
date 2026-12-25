package com.kokannadian.companion.app.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kokannadian.companion.R
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ComplianceCopy

/**
 * The onboarding pages' title, body and capability labels from resources (values/strings_first_run.xml, French in
 * values-fr), so a French phone reads them in French. The English resources repeat [OnboardingPage.title] /
 * [OnboardingPage.body] and the [Capability] labels word for word (FirstRunFrenchTest checks it), and the tokens are
 * filled the same way as [OnboardingPage.titleFor] / [OnboardingPage.bodyFor]. The English constants stay the source
 * for the tests and docs that read them.
 *
 * Two lines stay English in every language until the OPEN-9 native-speaker and legal review: the Hello page's
 * "I'm an AI" line ([OnboardingPage.AI_NOTICE]) and, on the Privacy page of a test build, the placeholder notice
 * ([ComplianceCopy.placeholderNotice], which already has its own French draft).
 */
@Composable
internal fun localizedTitle(
    page: OnboardingPage,
    appName: String,
    companionName: String,
): String =
    when (page) {
        OnboardingPage.ChooseCompanion -> stringResource(R.string.onboarding_choose_title)
        OnboardingPage.Hello -> stringResource(R.string.onboarding_hello_title, companionName)
        OnboardingPage.Abilities -> stringResource(R.string.onboarding_abilities_title)
        OnboardingPage.Privacy -> stringResource(R.string.onboarding_privacy_title)
        OnboardingPage.Notifications -> stringResource(R.string.perm_notif_title)
        OnboardingPage.ExactAlarms -> stringResource(R.string.perm_exact_title)
        OnboardingPage.Overlay -> stringResource(R.string.overlay_page_title)
    }.replace(PermissionCopyToken.APP, appName)

private object PermissionCopyToken {
    const val APP = "{app}"
}

@Composable
internal fun localizedBody(
    page: OnboardingPage,
    appName: String,
    companionName: String,
    backend: ChatBackendKind,
    deviceLanguage: String,
): String {
    val model = backend == ChatBackendKind.ON_DEVICE_MODEL
    val text =
        when (page) {
            OnboardingPage.ChooseCompanion -> stringResource(R.string.onboarding_choose_body)
            OnboardingPage.Hello -> {
                val intro =
                    stringResource(
                        if (model) R.string.onboarding_hello_intro else R.string.onboarding_hello_intro_placeholder,
                    )
                intro + "\n\n" + OnboardingPage.AI_NOTICE + "\n\n" +
                    stringResource(R.string.onboarding_report_hint, companionName)
            }
            OnboardingPage.Abilities ->
                stringResource(if (model) R.string.onboarding_abilities_ask else R.string.onboarding_abilities_ask_placeholder)
            OnboardingPage.Privacy -> {
                val line =
                    if (model) {
                        stringResource(R.string.onboarding_privacy_model_line)
                    } else {
                        ComplianceCopy.placeholderNotice(deviceLanguage)
                    }
                line + " " + stringResource(R.string.onboarding_privacy_ask_first)
            }
            OnboardingPage.Notifications -> stringResource(R.string.perm_notif_body, appName)
            OnboardingPage.ExactAlarms -> stringResource(R.string.perm_exact_body, appName)
            OnboardingPage.Overlay -> stringResource(R.string.overlay_page_body)
        }
    return text.replace(PermissionCopyToken.APP, appName).replace(COMPANION_TOKEN, companionName)
}

/** The Abilities page's capability label, in the same order as [OnboardingPage.Abilities.capabilities]. */
@Composable
internal fun localizedCapability(
    index: Int,
    fallback: String,
): String =
    when (index) {
        0 -> stringResource(R.string.onboarding_capability_reminders)
        1 -> stringResource(R.string.onboarding_capability_alarms)
        2 -> stringResource(R.string.onboarding_capability_timers)
        3 -> stringResource(R.string.onboarding_capability_calendar)
        4 -> stringResource(R.string.onboarding_capability_notes)
        5 -> stringResource(R.string.onboarding_capability_apps)
        else -> fallback
    }
