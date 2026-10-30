package com.kokannadian.companion.app.report

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kokannadian.companion.app.chat.ChatActivity
import com.kokannadian.companion.chat.UiMessage
import com.kokannadian.companion.chat.report.ReplyContext
import com.kokannadian.companion.chat.report.ReportEmail
import com.kokannadian.companion.chat.report.ReportStore
import com.kokannadian.companion.chat.report.ReportsRepository
import kotlinx.coroutines.MainScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * docs/REPORTING.md §9 instrumented/UI criteria. Needs a device or emulator: ./gradlew connectedDebugAndroidTest
 * (hosted in ChatActivity, whose content is replaced, so no extra test activity is added to the APK).
 */
@RunWith(AndroidJUnit4::class)
class ReportFlowUiTest {
    @get:Rule val rule = createAndroidComposeRule<ChatActivity>()

    private lateinit var dir: File
    private lateinit var repo: ReportsRepository
    private var messages by mutableStateOf(listOf<UiMessage>())

    @Before fun setUp() {
        dir = File(rule.activity.cacheDir, "reports-test").apply { deleteRecursively() }
        repo = ReportsRepository(ReportStore(dir), "test", MainScope())
        messages = listOf(UiMessage(1, fromUser = true, text = "hello"), UiMessage(2, fromUser = false, text = "Hi there, friend!"))
        rule.activity.setContent {
            var target by remember { mutableStateOf<ReportTarget?>(null) }
            Column {
                messages.forEach { m ->
                    ReportableBubble(m, onReport = { target = ReportTarget(m.id, m.text, ReplyContext("hello", "Allow", "echo")) }) {
                        messages = messages.map { if (it.id == m.id) it.copy(hidden = false) else it }
                    }
                }
            }
            target?.let { t ->
                ReportFlow(t, repo, "Maya", onHideReply = { id ->
                    messages =
                        messages.map { if (it.id == id) it.copy(hidden = true) else it }
                }) {
                    target = null
                }
            }
        }
    }

    @Test fun longPressOnAiBubbleOffersReportButNotOnUserBubble() {
        rule.onNodeWithTag("bubble-user").performTouchInput { longClick() }
        rule.onAllNodesWithTag("menu-report").assertCountEquals(0)
        rule.onNodeWithTag("bubble-ai").performTouchInput { longClick() }
        rule.onNodeWithTag("menu-report").assertIsDisplayed()
    }

    @Test fun overflowIconIsVisibleAndTalkBackActionExists() {
        rule.onAllNodesWithTag("bubble-more").assertCountEquals(1) // AI bubble only
        rule.onNodeWithTag("bubble-more").assertIsDisplayed().performClick()
        rule.onNodeWithTag("menu-report").assertIsDisplayed()
        rule.onNodeWithTag("bubble-ai").assert(
            SemanticsMatcher("has Report custom action") { n ->
                n.config
                    .getOrNull(SemanticsActions.CustomActions)
                    .orEmpty()
                    .any { it.label == "Report this reply" }
            },
        )
    }

    @Test fun saveNeedsAReasonAndOtherNeedsANoteThenHideKeepsText() {
        rule.onNodeWithTag("bubble-more").performClick()
        rule.onNodeWithTag("menu-report").performClick()
        rule.onNodeWithTag("report-save").assertIsNotEnabled()
        rule.onNodeWithTag("report-category-OTHER").performClick()
        rule.onNodeWithTag("report-save").assertIsNotEnabled()
        rule.onNodeWithTag("report-note").performTextInput("odd")
        rule.onNodeWithTag("report-save").assertIsEnabled()
        rule.onNodeWithTag("report-hide-reply").performClick()
        rule.onNodeWithTag("report-save").performClick()
        rule.onNodeWithTag("report-saved").assertIsDisplayed()
        rule.onNodeWithTag("bubble-hidden").assertIsDisplayed()
        rule.waitUntil(5_000) { repo.reports.value.isNotEmpty() }
        assertEquals(
            "Hi there, friend!",
            repo.reports.value
                .single()
                .replyText,
        ) // report text intact
    }

    @Test fun previewShowsExactlyTheEmailText() {
        rule.onNodeWithTag("bubble-more").performClick()
        rule.onNodeWithTag("menu-report").performClick()
        rule.onNodeWithTag("report-category-HARMFUL").performClick()
        rule.onNodeWithTag("report-save").performClick()
        rule.onNodeWithText("Send to developer…").performClick()
        rule.waitUntil(5_000) { repo.reports.value.isNotEmpty() }
        val expected = ReportEmail.compose(repo.reports.value.single(), "Companion").body
        rule.onNodeWithTag("report-preview-text").assertIsDisplayed()
        rule.onNodeWithText(expected).assertIsDisplayed()
        assertTrue(expected.startsWith("Category: Unsafe or harmful advice"))
    }
}
