package com.kokannadian.companion.app.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.R
import com.kokannadian.companion.app.BuildInfo
import com.kokannadian.companion.app.lists.RemindersNotesActivity
import com.kokannadian.companion.app.overlay.OverlayImeDiagnostics
import com.kokannadian.companion.app.report.SafetyReportsPage
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.app.safety.SafetyProtocolSection
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.report.ReportsRepository
import com.kokannadian.companion.licensing.Entitlement
import com.kokannadian.companion.licensing.paywall.paywallTitle
import com.kokannadian.companion.voice.android.PiperVoices
import com.kokannadian.companion.voice.android.VoiceFactory
import com.kokannadian.companion.voice.android.voiceSettingsRepository
import com.kokannadian.companion.voice.settings.VoiceSettingsLoaderSection
import com.kokannadian.companion.voice.settings.VoiceSettingsSection
import com.kokannadian.companion.voice.settings.VoiceSettingsStateHolder
import kotlinx.coroutines.flow.map

/** Sub-pages of the app Settings screen. */
enum class SettingsPage(
    val title: String,
    val parent: SettingsPage? = null,
) {
    MAIN("Settings"),
    SAFETY("Safety & reports", MAIN),
    ABOUT("About", MAIN),
    LICENCES("Open-source licences", ABOUT),
}

/**
 * The app Settings screen (hosted by :app): the companion picker, style sliders, flirting opt-in and AI notice
 * ([CompanionSection]), the selected companion's name (each companion keeps its own rename), Voice's [VoiceSettingsSection]
 * (wired as in docs/VOICE.md), an "Unlock <app name>" entry that opens the paywall ([onUnlock]),
 * "Reminders & Notes", "Permissions" (opens [com.kokannadian.companion.app.permissions.PermissionsActivity]),
 * and "Safety & reports" (docs/REPORTING.md §4.3: report a problem, saved reports).
 */
@Composable
fun SettingsScreen(
    companionName: String,
    reports: ReportsRepository,
    onRename: (String, (Boolean) -> Unit) -> Unit,
    onResetName: () -> Unit,
    entitlement: Entitlement? = null,
    onUnlock: () -> Unit = {},
    companion: CompanionSettings? = null,
    defaultName: String = PersonaPrompt.DEFAULT_COMPANION_NAME,
    onClose: () -> Unit,
) {
    var page by remember { mutableStateOf(SettingsPage.MAIN) }
    val scroll = rememberScrollState()
    // One scroller for every sub-page: after scrolling down the main list (now taller with the coming-soon cards) a
    // leftover offset would leave Safety or About starting mid-page. Start each page at the top.
    LaunchedEffect(page) { scroll.scrollTo(0) }
    BackHandler { page.parent?.let { page = it } ?: onClose() }
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .padding(16.dp)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val title = if (page == SettingsPage.SAFETY) stringResource(R.string.report_safety_title) else page.title
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { page.parent?.let { page = it } ?: onClose() }) {
                Text(if (page == SettingsPage.MAIN) "Done" else "Back")
            }
        }
        when (page) {
            SettingsPage.MAIN -> {
                companion?.let {
                    CompanionSection(it)
                    HorizontalDivider()
                }
                NameSection(companionName, defaultName, onRename, onResetName)
                HorizontalDivider()
                VoiceSection(companion)
                HorizontalDivider()
                val context = LocalContext.current
                SettingsEntry("Reminders & Notes", "See, cancel or delete what $companionName saved for you") {
                    context.startActivity(RemindersNotesActivity.intent(context))
                }
                HorizontalDivider()
                SettingsEntry(SettingsLinks.PERMISSIONS_TITLE, SettingsLinks.permissionsSubtitle(companionName)) {
                    context.startActivity(SettingsLinks.permissions(context))
                }
                HorizontalDivider()
                SettingsEntry(paywallTitle(), unlockSubtitle(entitlement), onUnlock)
                HorizontalDivider()
                SettingsEntry(stringResource(R.string.report_safety_title), stringResource(R.string.report_safety_entry_subtitle)) {
                    page = SettingsPage.SAFETY
                }
                PrivacyPolicyEntry(BuildConfig.PRIVACY_POLICY_URL)
                HorizontalDivider()
                SettingsEntry("About", "Version and open-source licences") { page = SettingsPage.ABOUT }
                Text(
                    BuildInfo.aboutLine(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TIME),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SettingsPage.SAFETY -> {
                // R12/R13 (STORE.md §6.3): the published safety protocol and the on-device crisis-card count.
                val context = LocalContext.current
                SafetyProtocolSection(remember { SafetyPrefs.get(context).count })
                HorizontalDivider()
                SafetyReportsPage(companionName, reports)
            }
            SettingsPage.ABOUT -> {
                Text(BuildInfo.aboutLine(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TIME), style = MaterialTheme.typography.bodyMedium)
                // Debug builds only (K8 phone tests, TEST_APK step 97): the keyboard probe's state, from memory.
                OverlayImeDiagnostics.line(BuildConfig.DEBUG)?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SettingsEntry("Open-source licences", "Libraries, models and voices this app uses") { page = SettingsPage.LICENCES }
            }
            SettingsPage.LICENCES -> LicencesScreen()
        }
    }
}

@Composable
private fun NameSection(
    current: String,
    defaultName: String,
    onRename: (String, (Boolean) -> Unit) -> Unit,
    onResetName: () -> Unit,
) {
    var text by remember(current) { mutableStateOf(current) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Companion name", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            text,
            {
                text = it
                error = null
                saved = false
            },
            Modifier.fillMaxWidth(),
            singleLine = true,
            isError = error != null,
            supportingText = {
                Text(error ?: if (saved) "Saved." else "Up to ${PersonaPrompt.MAX_NAME_LENGTH} letters.")
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                onRename(text) { ok ->
                    if (ok) saved = true else error = "Pick a different name (letters, numbers, spaces)."
                }
            }) { Text("Save") }
            TextButton(onClick = {
                onResetName()
                error = null
            }) { Text("Reset to $defaultName") }
        }
    }
}

/**
 * Voice settings, wired per docs/VOICE.md; the controller lives as long as this section is shown. The preview follows
 * the active companion's voice hint (from [companion]), like chat replies do; without [companion] it uses the plain settings.
 */
@Composable
private fun VoiceSection(companion: CompanionSettings?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hints = remember(companion) { companion?.active?.map { it.profile.voiceHint } }
    // Bounded: resolves to the section, or an error with Retry, even if the TTS engine never answers.
    VoiceSettingsLoaderSection(create = { VoiceFactory.create(context, scope) }) { v ->
        val holder =
            remember(v) {
                VoiceSettingsStateHolder(
                    context.voiceSettingsRepository(),
                    v,
                    scope,
                    hasMicPermission = { VoiceFactory.hasMicPermission(context) },
                    piper = PiperVoices.manager(context), // downloadable Piper voices (shown only when the catalog is non-empty)
                    voiceHints = hints,
                )
            }
        VoiceSettingsSection(holder)
    }
}

/** Subtitle for the unlock row: where the trial stands, or that it's already unlocked. */
fun unlockSubtitle(entitlement: Entitlement?): String =
    when (entitlement) {
        Entitlement.Unlocked -> "Unlocked. Thank you! Tap to restore a purchase."
        is Entitlement.Trial -> "Free trial: ${entitlement.daysRemaining} days, ${entitlement.messagesRemaining} messages left"
        is Entitlement.Expired -> "Your free trial has ended"
        null -> "Full version and restore purchase"
    }

@Composable
private fun SettingsEntry(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "Privacy policy" row: hidden unless [rawUrl] is a valid https URL (PrivacyLink.validUrl). */
@Composable
private fun PrivacyPolicyEntry(rawUrl: String) {
    val url = PrivacyLink.validUrl(rawUrl) ?: return
    val context = LocalContext.current
    HorizontalDivider()
    SettingsEntry(
        stringResource(R.string.settings_privacy_policy),
        stringResource(R.string.settings_privacy_policy_subtitle, stringResource(R.string.app_name)),
    ) { PrivacyLink.open(context, url) }
}
