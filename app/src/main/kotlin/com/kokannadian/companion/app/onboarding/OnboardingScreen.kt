package com.kokannadian.companion.app.onboarding

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.actions.permissions.isSatisfied
import com.kokannadian.companion.app.companion.CompanionPicker
import com.kokannadian.companion.app.overlay.OverlayController
import com.kokannadian.companion.app.overlay.OverlayToggleCard
import com.kokannadian.companion.app.permissions.PermissionStepCard
import com.kokannadian.companion.app.permissions.appName
import com.kokannadian.companion.app.permissions.rememberPermissionStatus
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.avatar.AvatarView
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * First-run onboarding: choose a companion, hello (with the one-time "I'm an AI" notice), abilities, privacy, then the permission steps this device needs (notifications on
 * API 33+, exact alarms on API 31+, each only if not already allowed). Every step is skippable ("Not now") and
 * nothing blocks the app. Calls [onDone] when finished or skipped.
 *
 * @param requester the real one is [com.kokannadian.companion.app.permissions.ActivityPermissionRequester].
 * @param sdkInt injectable for previews/tests.
 */
@Composable
fun OnboardingScreen(
    requester: PermissionRequester,
    companionName: String = COMPANION_DEFAULT_NAME,
    sdkInt: Int = Build.VERSION.SDK_INT,
    selectedCompanion: String = CompanionRoster.DEFAULT_ID,
    companionNames: Map<String, String> = emptyMap(),
    onSelectCompanion: (String) -> Unit = {},
    /** Which backend the Privacy page may describe ([ChatSession.backendKind]); previews show the placeholder. */
    chatBackend: ChatBackendKind = ChatBackendKind.PLACEHOLDER,
    onDone: () -> Unit,
) {
    // Decided once when onboarding starts, so a step doesn't vanish mid-swipe the moment it's granted.
    val pages =
        remember {
            OnboardingPage.pagesFor(
                sdkInt,
                requester.status(CompanionPermission.NOTIFICATIONS),
                requester.status(CompanionPermission.EXACT_ALARMS),
                extraSteps = if (OverlayController.OVERLAY_AVAILABLE) listOf(OnboardingPage.Overlay) else emptyList(),
            )
        }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex
    val current = pages[pager.currentPage]
    val (currentStatus, _) =
        if (current is OnboardingPage.PermissionStep) {
            key(current) { rememberPermissionStatus(requester, current.permission) }
        } else {
            PermissionStatus.GRANTED to {}
        }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!last) TextButton(onClick = onDone) { Text(stringResource(R.string.onboarding_skip)) } else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
            PageContent(pages[i], requester, companionName, selectedCompanion, companionNames, onSelectCompanion, chatBackend)
        }
        PageDots(count = pages.size, current = pager.currentPage)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(
                when {
                    last -> stringResource(R.string.onboarding_lets_chat)
                    current is OnboardingPage.PermissionStep && !currentStatus.isSatisfied -> stringResource(R.string.approval_not_now)
                    else -> stringResource(R.string.onboarding_next)
                },
            )
        }
    }
}

@Composable
private fun PageContent(
    page: OnboardingPage,
    requester: PermissionRequester,
    companionName: String,
    selectedCompanion: String,
    companionNames: Map<String, String>,
    onSelectCompanion: (String) -> Unit,
    chatBackend: ChatBackendKind,
) {
    val app = appName()
    // The spots are Maya's own art: only on Maya's pages (a gated id reads as Maya, see CompanionRoster.selectableById).
    val spot = page.spot?.takeIf { CompanionRoster.selectableById(selectedCompanion).id == CompanionRoster.MAYA }
    val title = localizedTitle(page, app, companionName)
    val body = localizedBody(page, app, companionName, chatBackend, Locale.getDefault().language)
    val flirtingLine = stringResource(R.string.onboarding_flirting_opt_in)
    val avatarDescription = stringResource(R.string.onboarding_avatar_description, companionName)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fullArt =
            if (spot != null) {
                SPOT_ART
            } else if (page is OnboardingPage.Hello) {
                HELLO_AVATAR
            } else {
                AVATAR_ART
            }
        // Hello: the art gives way so the AI notice and the flirting line fit without scrolling on short screens.
        val art = if (page is OnboardingPage.Hello) helloArtSize(title, body, flirtingLine, fullArt) else fullArt
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PAGE_GAP),
        ) {
            when {
                page is OnboardingPage.ChooseCompanion -> Unit // the cards carry the faces
                // Decorative: the page title says the same thing, so TalkBack skips the illustration.
                spot != null ->
                    Image(painterResource(spotDrawable(spot)), contentDescription = null, Modifier.size(art).testTag("onboarding-art"))
                else ->
                    Box(Modifier.testTag("onboarding-art").semantics { contentDescription = avatarDescription }) {
                        AvatarView(page.pose, size = art)
                    }
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            when (page) {
                is OnboardingPage.Abilities ->
                    page.capabilities.forEachIndexed { i, c ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.emoji, Modifier.width(36.dp), style = MaterialTheme.typography.titleLarge)
                            Text(localizedCapability(i, c.label), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                is OnboardingPage.PermissionStep -> PermissionStepCard(requester, page.permission)
                is OnboardingPage.ChooseCompanion ->
                    CompanionPicker(selectedCompanion, companionNames, onSelectCompanion, backend = chatBackend)
                OnboardingPage.Overlay -> OverlayToggleCard(companionName)
                // The flirting opt-in (off by default) said once in onboarding now that the picker page is usually skipped.
                OnboardingPage.Hello ->
                    Text(
                        flirtingLine,
                        Modifier.testTag("onboarding-flirting-opt-in"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                else -> Unit
            }
        }
    }
}

private val PAGE_GAP = 12.dp
private val SPOT_ART = 220.dp
private val AVATAR_ART = 180.dp
private val HELLO_AVATAR = 260.dp
private val MIN_HELLO_ART = 96.dp

/**
 * Hello's art size: [full] when the page fits, else smaller (down to [MIN_HELLO_ART]) so the title, the body (with the
 * AI notice) and the flirting line are all on screen without scrolling (a 360x640 dp phone; OnboardingFlirtingLineTest).
 */
@Composable
private fun BoxWithConstraintsScope.helloArtSize(
    title: String,
    body: String,
    flirtingLine: String,
    full: Dp,
): Dp {
    val measurer = rememberTextMeasurer()
    val type = MaterialTheme.typography
    val width = Constraints(maxWidth = constraints.maxWidth)
    val textPx =
        measurer.measure(title, type.headlineSmall, constraints = width).size.height +
            measurer.measure(body, type.bodyLarge, constraints = width).size.height +
            measurer.measure(flirtingLine, type.bodyLarge, constraints = width).size.height
    val text = with(LocalDensity.current) { textPx.toDp() }
    // Three gaps between art, title, body and line, plus a little slack for rounding.
    return (maxHeight - text - PAGE_GAP * 3 - 4.dp).coerceIn(MIN_HELLO_ART, full)
}

private fun spotDrawable(spot: OnboardingSpot): Int =
    when (spot) {
        OnboardingSpot.WELCOME -> R.drawable.onboarding_spot_welcome
        OnboardingSpot.REMINDERS -> R.drawable.onboarding_spot_reminders
        OnboardingSpot.ASK_FIRST -> R.drawable.onboarding_spot_ask_first
    }

@Composable
private fun PageDots(
    count: Int,
    current: Int,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            Box(
                Modifier
                    .padding(4.dp)
                    .size(if (i == current) 10.dp else 8.dp)
                    .background(
                        if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape,
                    ),
            )
        }
    }
}

@Preview(name = "Onboarding light", heightDp = 760)
@Composable
private fun OnboardingLightPreview() =
    CompanionTheme(darkTheme = false) {
        Surface { OnboardingScreen(StubPermissionRequester(), sdkInt = 34) {} }
    }

@Preview(name = "Onboarding dark", heightDp = 760)
@Composable
private fun OnboardingDarkPreview() =
    CompanionTheme(darkTheme = true) {
        Surface { OnboardingScreen(StubPermissionRequester()) {} }
    }
