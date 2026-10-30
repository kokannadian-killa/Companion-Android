package com.kokannadian.companion.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.chat.compliance.ChatBuild

/**
 * Settings > About > Open-source licences: every third-party component, with its full licence text (bundled, offline),
 * then, in Play Billing builds, the notices Google's libraries carry (generated, see [LicenceNotices.BUNDLED_INDEX_ASSET]).
 */
@Composable
fun LicencesScreen() {
    val context = LocalContext.current
    val load = { asset: String ->
        runCatching {
            context.assets
                .open(asset)
                .reader()
                .use(LicenceNotices::parse)
        }.getOrDefault(emptyList())
    }
    // A test build without the native model says the chat model isn't downloaded (docs/IN-APP-COPY-AUDIT.md).
    val notices = remember { LicenceNotices.forBackend(load(LicenceNotices.INDEX_ASSET), ChatBuild.backendKind) }
    // Only in Play builds with Play Billing: the notices Google's libraries carry themselves (missing elsewhere).
    val bundled = remember { load(LicenceNotices.BUNDLED_INDEX_ASSET) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { id: String -> open = if (open == id) null else id }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "This app uses the open-source software, models and data below. Tap one to read its licence.",
            style = MaterialTheme.typography.bodyMedium,
        )
        notices.forEach { n -> NoticeRow(n, LicenceNotices.TEXTS_DIR, open == n.id) { toggle(n.id) } }
        if (bundled.isNotEmpty()) {
            Text("Notices included in Google Play libraries", style = MaterialTheme.typography.titleMedium)
            Text(
                "Google's Play Billing and Play services libraries include these third-party notices, reproduced as supplied.",
                style = MaterialTheme.typography.bodyMedium,
            )
            bundled.forEach { n -> NoticeRow(n, LicenceNotices.BUNDLED_TEXTS_DIR, open == n.id) { toggle(n.id) } }
        }
    }
}

@Composable
private fun NoticeRow(
    n: LicenceNotice,
    textsDir: String,
    isOpen: Boolean,
    onToggle: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
    ) {
        Text(n.name, style = MaterialTheme.typography.titleSmall)
        Text("${n.licence} · ${n.version} · ${n.usedFor}", style = MaterialTheme.typography.bodySmall)
        if (isOpen) LicenceTexts(n, textsDir)
    }
    HorizontalDivider()
}

@Composable
private fun LicenceTexts(
    notice: LicenceNotice,
    textsDir: String,
) {
    val context = LocalContext.current
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Source: ${notice.sourceUrl}", style = MaterialTheme.typography.bodySmall)
        notice.texts.forEach { file ->
            var expanded by remember(file) { mutableStateOf(false) }
            val text =
                remember(file) {
                    runCatching {
                        context.assets
                            .open("$textsDir/$file")
                            .bufferedReader()
                            .use { it.readText() }
                    }.getOrDefault("(licence text missing: $file)")
                }
            // Long notices (ONNX Runtime's third-party list) start collapsed to keep the screen light.
            val preview = if (expanded || text.length <= PREVIEW_CHARS) text else text.take(PREVIEW_CHARS) + "…"
            SelectionContainer {
                Text(preview, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
            if (text.length > PREVIEW_CHARS && !expanded) {
                TextButton(onClick = { expanded = true }) { Text("Show full text") }
            }
        }
    }
}

private const val PREVIEW_CHARS = 4_000
