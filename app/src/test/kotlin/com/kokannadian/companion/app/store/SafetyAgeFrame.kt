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
 * the current frames and the app don't. On Settings › Safety & reports it scrolls the "Age" heading
 * (SafetyProtocol.kt:40-43) to the top of the page and gives the crop: from the Age heading down to the top of the
 * "Privacy and referral counts" heading, i.e. above SafetyProtocol.kt:47 ("Crisis messages are never sent to the
 * companion's memory…"), so the frame has no "designed to refuse" and no crisis-line numbers.
 */
object SafetyAgeFrame {
    val AGE: String = SafetyProtocol.sections.first { it.title == "Age" }.title
    val NEXT: String = SafetyProtocol.sections[SafetyProtocol.sections.indexOfFirst { it.title == AGE } + 1].title

    private fun ComposeTestRule.heading(text: String): SemanticsNodeInteraction = onNode(hasText(text) and isHeading())

    /** The Safety page's scrolling column (the Settings screen's verticalScroll). */
    fun ComposeTestRule.safetyScroller(): SemanticsNodeInteraction = onNode(hasScrollAction() and hasAnyDescendant(hasText(AGE) and isHeading()))

    /** Scrolls so the Age heading sits at the top edge of the page's scrolling area. */
    fun scrollAgeToTop(compose: ComposeTestRule) {
        val scroller = compose.safetyScroller()
        val dy = compose.heading(AGE).fetchSemanticsNode().boundsInRoot.top - scroller.fetchSemanticsNode().boundsInRoot.top
        scroller.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, dy) }
        compose.waitForIdle()
    }

    /** The crop, in window pixels: left/right = the window, top = Age heading top, bottom = next heading's top. */
    fun crop(compose: ComposeTestRule): Rect {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val top = compose.heading(AGE).fetchSemanticsNode().boundsInRoot.top
        val bottom = compose.heading(NEXT).fetchSemanticsNode().boundsInRoot.top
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

    /** JSON for the retake's crop step: {"top":…, "bottom":…} in capture pixels. */
    fun cropJson(r: Rect): String = """{"top":${r.top.toInt()},"bottom":${r.bottom.toInt()},"width":${r.width.toInt()}}"""
}
