package com.kokannadian.companion.app.report

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.BubbleSender
import com.kokannadian.companion.app.ui.theme.ChatBubble
import com.kokannadian.companion.chat.UiMessage

/**
 * A chat bubble with the report entry points from docs/REPORTING.md §4: long-press and an always-visible ⋮ (48 dp)
 * open the same Copy · Report this reply menu, and TalkBack gets a "Report this reply" custom action. User bubbles
 * get none of these. A reply the user chose to hide collapses to "Reply hidden. Tap to show."
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReportableBubble(
    message: UiMessage,
    onReport: () -> Unit,
    onShowHidden: () -> Unit,
) {
    val sender = if (message.fromUser) BubbleSender.USER else BubbleSender.COMPANION
    val items = BubbleMenu.itemsFor(message)
    if (items.isEmpty()) {
        ChatBubble(message.text, sender, modifier = Modifier.testTag(if (message.fromUser) "bubble-user" else "bubble-ai-streaming"))
        return
    }
    if (message.hidden) {
        Text(
            stringResource(R.string.report_hidden_bubble),
            Modifier
                .heightIn(min = 48.dp)
                .clickable(onClick = onShowHidden)
                .padding(vertical = 12.dp)
                .testTag("bubble-hidden"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    var menu by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val reportLabel = stringResource(R.string.report_menu_report)
    val moreLabel = stringResource(R.string.report_menu_more)
    ChatBubble(
        message.text,
        sender,
        bubbleModifier =
            Modifier
                .combinedClickable(onClick = {}, onLongClick = { menu = true })
                .semantics {
                    customActions = listOf(CustomAccessibilityAction(reportLabel) { onReport().let { true } })
                }.testTag("bubble-ai"),
        trailing = {
            Box {
                IconButton(
                    onClick = { menu = true },
                    modifier = Modifier.size(48.dp).testTag("bubble-more").semantics { contentDescription = moreLabel },
                ) {
                    Text("⋮", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    items.forEach { item ->
                        when (item) {
                            BubbleMenuItem.COPY ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.report_menu_copy)) },
                                    onClick = {
                                        clipboard.setText(AnnotatedString(BubbleMenu.copyText(message)))
                                        menu = false
                                    },
                                )
                            BubbleMenuItem.REPORT ->
                                DropdownMenuItem(
                                    text = { Text(reportLabel) },
                                    onClick = {
                                        menu = false
                                        onReport()
                                    },
                                    modifier = Modifier.testTag("menu-report"),
                                )
                        }
                    }
                }
            }
        },
    )
}
