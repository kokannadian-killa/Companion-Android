package com.kokannadian.companion.app.report

import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.compliance.ComplianceCopy

/** The long-press / ⋮ menu on a chat bubble (docs/REPORTING.md §4). Same list for both entry points. */
enum class BubbleMenuItem { COPY, REPORT }

object BubbleMenu {
    /** Finished AI replies get Copy · Report this reply. User bubbles (and a reply still streaming) get no menu. */
    fun itemsFor(message: UiMessage): List<BubbleMenuItem> =
        if (message.reportable) listOf(BubbleMenuItem.COPY, BubbleMenuItem.REPORT) else emptyList()

    /** R18 (STORE.md §6.3): text placed on the clipboard by Copy; AI replies leave the app marked "AI-generated: ". */
    fun copyText(message: UiMessage): String = if (message.fromUser) message.text else ComplianceCopy.markAiGenerated(message.text)
}
