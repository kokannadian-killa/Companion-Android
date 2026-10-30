package com.kokannadian.companion.app.store

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import com.kokannadian.companion.chat.compliance.SafetyProtocol

/**
 * Test-only hook for the native retake of frame 08 (docs/store-assets/screenshots/RETAKE-NATIVE.md). Opt-in: only
 * StoreScreenCaptureTest.settingsSafetyFromAge (skipped without STORE_CAPTURES_OUT) and SafetyAgeFrameTest use it;
 * the current frames and the app don't. On Settings › Safety & reports it scrolls to the bottom of the page (Lead,
 * 2026-10-30). At the capture size the page ends with the Age heading (SafetyProtocol.kt:40-43) partway down, and
 * Detection's "designed to refuse" or Crisis resources' numbers still on screen above it. So the frame uses the crop:
 * from the Age heading to the bottom of the window, i.e. Age, "Privacy and referral counts" (:47-51) and the reports
 * part (report_safety_intro). That leaves out everything above Age. The retake pastes the crop at the page's top edge
 * (RETAKE-NATIVE.md, "Frame 08 crop step").
 */
object SafetyAgeFrame {
    val AGE: String = SafetyProtocol.sections.first { it.title == "Age" }.title
    val NEXT: String = SafetyProtocol.sections[SafetyProtocol.sections.indexOfFirst { it.title == AGE } + 1].title

    private fun ComposeTestRule.heading(text: String): SemanticsNodeInteraction = onNode(hasText(text) and isHeading())

    /** The Safety page's scrolling column (the Settings screen's verticalScroll). */
    fun ComposeTestRule.safetyScroller(): SemanticsNodeInteraction =
        onNode(
            hasScrollAction() and hasAnyDescendant(hasText(AGE) and isHeading()),
        )

    /** Scrolls the Safety page to its end (scroll value = max). */
    fun scrollToBottom(compose: ComposeTestRule) {
        val scroller = compose.safetyScroller()
        val range = scroller.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val dy = range.maxValue() - range.value()
        if (dy > 0f) scroller.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, dy) }
        compose.waitForIdle()
    }

    /** The crop, in window pixels: left/right = the window, top = Age heading top, bottom = the page's visible bottom. */
    fun crop(compose: ComposeTestRule): Rect {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val top =
            compose
                .heading(AGE)
                .fetchSemanticsNode()
                .boundsInRoot.top
        val bottom =
            minOf(
                root.bottom,
                compose
                    .safetyScroller()
                    .fetchSemanticsNode()
                    .boundsInRoot.bottom,
            )
        return Rect(root.left, top, root.right, bottom)
    }

    /** Every text in the unmerged tree whose bounds overlap [r] vertically. */
    fun textsIn(
        r: Rect,
        root: SemanticsNode,
    ): List<String> {
        val out = mutableListOf<String>()

        fun walk(n: SemanticsNode) {
            val b = n.boundsInRoot
            if (b.bottom > r.top && b.top < r.bottom) {
                n.config.getOrNull(SemanticsProperties.Text)?.forEach { out += it.text }
            }
            n.children.forEach(::walk)
        }
        walk(root)
        return out
    }

    /** Top edge of the page's scrolling area, in window pixels (below the Settings padding): where the crop goes. */
    fun pageTop(compose: ComposeTestRule): Float =
        compose
            .safetyScroller()
            .fetchSemanticsNode()
            .boundsInRoot.top

    /** JSON for the retake's crop step, in capture pixels: crop rows top..bottom, paste them at pageTop. */
    fun cropJson(
        r: Rect,
        pageTop: Float,
    ): String = """{"top":${r.top.toInt()},"bottom":${r.bottom.toInt()},"pageTop":${pageTop.toInt()},"width":${r.width.toInt()}}"""
}
