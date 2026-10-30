package com.kokannadian.companion.app.report

import com.kokannadian.companion.chat.UiMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** docs/REPORTING.md §9: AI bubbles offer "Report this reply" (long-press and ⋮ share this list); user bubbles don't. */
class BubbleMenuTest {
    @Test fun aiReplyGetsCopyAndReport() =
        assertEquals(listOf(BubbleMenuItem.COPY, BubbleMenuItem.REPORT), BubbleMenu.itemsFor(UiMessage(1, fromUser = false, text = "hi")))

    @Test fun userBubbleGetsNoMenu() = assertTrue(BubbleMenu.itemsFor(UiMessage(2, fromUser = true, text = "hey")).isEmpty())

    @Test fun streamingReplyIsNotReportableYet() =
        assertTrue(BubbleMenu.itemsFor(UiMessage(3, fromUser = false, text = "typ", streaming = true)).isEmpty())

    @Test fun hiddenReplyStaysReportable() =
        assertEquals(
            2,
            BubbleMenu.itemsFor(UiMessage(4, fromUser = false, text = "x", hidden = true)).size,
        )
}
