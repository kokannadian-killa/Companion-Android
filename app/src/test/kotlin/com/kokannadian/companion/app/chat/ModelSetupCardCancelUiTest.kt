package com.kokannadian.companion.app.chat

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.chat.llm.ChatReadiness
import com.kokannadian.companion.chat.llm.GenerationParams
import com.kokannadian.companion.chat.llm.LlmEngine
import com.kokannadian.companion.chat.llm.ModelCatalog
import com.kokannadian.companion.chat.llm.ModelConfig
import com.kokannadian.companion.chat.llm.ModelDownloadPrompt
import com.kokannadian.companion.chat.llm.ModelDownloader
import com.kokannadian.companion.chat.llm.ModelSetup
import com.kokannadian.companion.chat.llm.ModelState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.io.File

/**
 * K21: the model download card's Cancel on screen ([ModelSetupCard], Compose under Robolectric). Shown only while
 * downloading, as one TalkBack button with its own label and a touch target of at least 48dp; a tap calls
 * onCancelDownload and, with [ModelSetup.cancelDownload] behind it, the card goes back to Download. The download and
 * file rules themselves are in :chat's ModelDownloadCancelTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h728dp")
class ModelSetupCardCancelUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private var activity: ActivityController<ComponentActivity>? = null
    private var cancels = 0
    private val downloads = mutableListOf<ModelDownloadPrompt>()

    private object NoEngine : LlmEngine {
        override val isLoaded = false

        override suspend fun load(config: ModelConfig) = Unit

        override fun generate(
            prompt: String,
            params: GenerationParams,
        ): Flow<String> = emptyFlow()

        override fun cancel() = Unit

        override suspend fun unload() = Unit
    }

    /** A real ModelSetup (no network: nothing is downloaded here) for its prompt and [ModelSetup.cancelDownload]. */
    private fun modelSetup(dir: File = tmp.newFolder()) =
        ModelSetup(
            dir = dir,
            engine = NoEngine,
            engineAvailable = { true },
            downloader = ModelDownloader { _, _ -> error("no network in this test") },
            onReady = { _, _ -> },
            onUnavailable = {},
            spec = ModelCatalog.DEFAULT,
        )

    private fun show(
        state: StateFlow<ModelState>,
        prompt: () -> ModelDownloadPrompt? = { null },
        onCancel: () -> Unit = { cancels++ },
    ) {
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity = it }
        c.get().setContent {
            val s by state.collectAsState()
            CompanionTheme(darkTheme = false) {
                Surface {
                    ModelSetupCard(
                        readiness = ChatReadiness.NOT_READY,
                        state = s,
                        dismissed = false,
                        companionName = NAME,
                        prompt = prompt,
                        onDownload = { downloads += it },
                        onRetryLoad = {},
                        onNotNow = {},
                        onSetUp = {},
                        onCancelDownload = onCancel,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @After fun tearDown() {
        activity?.pause()?.stop()?.destroy()
    }

    private fun cancel() = compose.onNodeWithTag(CANCEL_DOWNLOAD_TAG, useUnmergedTree = false)

    @Test fun downloadingShowsCancelAsOneLabelledTalkBackButtonOfAtLeast48dp() {
        show(MutableStateFlow(ModelState.Downloading(bytes = 300_000_000, total = 1_000_000_000, attempt = 1)))
        cancel()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction()
            .assertContentDescriptionEquals(app.getString(R.string.model_download_cancel_label))
            .assertWidthIsAtLeast(MIN_TOUCH)
            .assertHeightIsAtLeast(MIN_TOUCH)
        // The visible word is in the same (merged) node, so TalkBack reads one item, not a button plus loose text.
        cancel().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Text, listOf(AnnotatedString(app.getString(R.string.model_download_cancel)))),
        )
        assertEquals("Cancel", app.getString(R.string.model_download_cancel))
        assertEquals("Cancel the chat model download", app.getString(R.string.model_download_cancel_label))
    }

    @Test fun tappingCancelCallsOnCancelDownloadOnce() {
        show(MutableStateFlow(ModelState.Downloading(bytes = 10, total = 100, attempt = 2)))
        cancel().performClick()
        compose.waitForIdle()
        assertEquals(1, cancels)
    }

    @Test fun cancelIsShownOnlyWhileDownloading() {
        val state = MutableStateFlow<ModelState>(ModelState.Loading)
        val setup = modelSetup()
        show(state, prompt = { setup.prompt(metered = false) })
        cancel().assertDoesNotExist()
        state.value = ModelState.NeedsDownload
        compose.waitForIdle()
        cancel().assertDoesNotExist()
        compose.onNodeWithTag("model-download").assertIsDisplayed()
        state.value = ModelState.Failed(ModelState.Reason.DOWNLOAD, "x")
        compose.waitForIdle()
        cancel().assertDoesNotExist()
    }

    @Test fun cancelGoesBackToTheDownloadButtonAndDownloadIsOfferedAgain() {
        val state = MutableStateFlow<ModelState>(ModelState.Downloading(bytes = 500, total = 1_000, attempt = 1))
        val setup = modelSetup()
        show(state, prompt = { setup.prompt(metered = false) }, onCancel = {
            cancels++
            state.value = ModelState.NeedsDownload // what ModelSetup.cancelDownload sets at once
        })
        compose.onNodeWithTag("model-download").assertDoesNotExist()
        cancel().performClick()
        compose.waitForIdle()
        cancel().assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.model_ready_needs_download, NAME)).assertIsDisplayed()
        compose.onNodeWithTag("model-download").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, cancels)
        assertEquals(1, downloads.size)
    }

    @Test fun cancelWithNothingDownloadingLeavesTheRealSetupAlone() {
        val dir = tmp.newFolder()
        val setup = modelSetup(dir)
        show(setup.state, prompt = { setup.prompt(metered = false) }, onCancel = { setup.cancelDownload() })
        cancel().assertDoesNotExist()
        assertFalse(setup.cancelDownload())
        assertEquals(ModelState.NeedsDownload, setup.state.value)
    }

    private companion object {
        const val NAME = "Maya"
        val MIN_TOUCH = 48.dp
    }
}
