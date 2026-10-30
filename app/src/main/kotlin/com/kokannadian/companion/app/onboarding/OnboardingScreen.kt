package com.kokannadian.companion.app.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.avatar.AvatarView
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionRequester
import com.kokannadian.companion.core.permissions.PermissionStatus
import kotlinx.coroutines.launch

/** First-run onboarding: hello, abilities, privacy, permissions. Calls [onDone] when finished or skipped. */
@Composable
fun OnboardingScreen(
    requester: PermissionRequester,
    companionName: String = COMPANION_DEFAULT_NAME,
    onDone: () -> Unit,
) {
    val pages = OnboardingPage.all
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!last) TextButton(onClick = onDone) { Text("Skip") } else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i -> PageContent(pages[i], requester, companionName) }
        PageDots(count = pages.size, current = pager.currentPage)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (last) "Let's chat" else "Next") }
    }
}

@Composable
private fun PageContent(
    page: OnboardingPage,
    requester: PermissionRequester,
    companionName: String,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.semantics { contentDescription = "$companionName avatar" }) {
            AvatarView(page.pose, size = if (page is OnboardingPage.Hello) 260.dp else 180.dp)
        }
        Text(page.titleFor(companionName), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            page.bodyFor(companionName),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        when (page) {
            is OnboardingPage.Abilities ->
                page.capabilities.forEach { c ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.emoji, Modifier.width(36.dp), style = MaterialTheme.typography.titleLarge)
                        Text(c.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            is OnboardingPage.Permissions -> PermissionCards(page.explainers, requester)
            else -> Unit
        }
    }
}

@Composable
private fun PermissionCards(
    explainers: List<PermissionExplainer>,
    requester: PermissionRequester,
) {
    val scope = rememberCoroutineScope()
    val status = remember { mutableStateMapOf<CompanionPermission, PermissionStatus>() }
    explainers.forEach { e ->
        val s = status[e.permission] ?: requester.status(e.permission)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(e.why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(12.dp))
                when (s) {
                    PermissionStatus.GRANTED, PermissionStatus.NOT_REQUIRED ->
                        Text(
                            "Allowed ✓",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    else ->
                        OutlinedButton(onClick = { scope.launch { status[e.permission] = requester.request(e.permission) } }) {
                            Text(if (s == PermissionStatus.DENIED) "Try again" else "Allow")
                        }
                }
            }
        }
    }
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
        Surface { OnboardingScreen(StubPermissionRequester()) {} }
    }

@Preview(name = "Onboarding dark", heightDp = 760)
@Composable
private fun OnboardingDarkPreview() =
    CompanionTheme(darkTheme = true) {
        Surface { OnboardingScreen(StubPermissionRequester()) {} }
    }
