package com.kokannadian.companion.app.launcher

import android.app.Application
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import com.kokannadian.companion.app.ui.theme.CompanionPalettes
import com.kokannadian.companion.app.ui.theme.CompanionTheme
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/** The launcher icon only changes after "Change icon" on the in-app card; never for a gated companion. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class LauncherIconCardTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val ungated: (CompanionProfile) -> Boolean = { true }
    private lateinit var prefs: LauncherIconPrefs
    private var current by mutableStateOf(CompanionRoster.default)

    @Before fun setUp() {
        prefs = LauncherIconPrefs(app)
        prefs.declined = null
    }

    private fun enabled(): List<String> = LauncherAliases.all.filter { PackageManagerLauncherComponents(app).isEnabled(it) }

    private fun show(icons: LauncherIcons) {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            CompanionTheme(darkTheme = false, companion = current, palette = CompanionPalettes.forProfile(current, ungated)) {
                LauncherIconPrompt(current, current.defaultName, icons = icons, prefs = prefs, io = Dispatchers.Unconfined)
            }
        }
        compose.waitForIdle()
    }

    private fun select(profile: CompanionProfile) {
        current = profile
        compose.waitForIdle()
    }

    @Test fun gatedCompanionsNeverShowTheCardOrSwitch() {
        show(LauncherIcons(app))
        CompanionRoster.all.forEach { profile ->
            select(profile)
            compose.onNodeWithTag(LauncherIconTags.CARD).assertDoesNotExist()
        }
        assertEquals(listOf(LauncherAliases.MAYA), enabled())
    }

    @Test fun eachCompanionAsksFirstAndChangeSwitchesTheIcon() {
        show(LauncherIcons(PackageManagerLauncherComponents(app), ungated))
        compose.onNodeWithTag(LauncherIconTags.CARD).assertDoesNotExist() // Maya: already her icon
        (CompanionRoster.all.drop(1) + CompanionRoster.default).forEach { profile ->
            val before = enabled()
            select(profile)
            compose.onNodeWithTag(LauncherIconTags.CARD).assertExists()
            assertEquals("nothing changes until the user answers", before, enabled())
            compose
                .onNodeWithText(
                    app.getString(R.string.launcher_icon_body, profile.defaultName, app.getString(R.string.app_name)),
                ).assertExists()
            compose.onNodeWithTag(LauncherIconTags.CHANGE).performClick()
            compose.waitForIdle()
            compose.onNodeWithTag(LauncherIconTags.CARD).assertDoesNotExist()
            assertEquals(listOf(LauncherAliases.byCompanion.getValue(profile.id)), enabled())
        }
    }

    @Test fun keepLeavesTheIconAndIsRemembered() {
        show(LauncherIcons(PackageManagerLauncherComponents(app), ungated))
        val kai = CompanionRoster.byId(CompanionRoster.YOUNG_MAN)
        select(kai)
        compose.onNodeWithTag(LauncherIconTags.KEEP).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LauncherIconTags.CARD).assertDoesNotExist()
        assertEquals(listOf(LauncherAliases.MAYA), enabled())
        assertEquals(LauncherAliases.YOUNG_MAN, prefs.declined)
        select(CompanionRoster.default)
        select(kai)
        compose.onNodeWithTag(LauncherIconTags.CARD).assertDoesNotExist() // not asked again for Kai
        select(CompanionRoster.byId(CompanionRoster.ADULT_MAN))
        compose.onNodeWithTag(LauncherIconTags.CARD).assertExists() // another companion still asks
    }

    @Test fun aFailedSwitchSaysSoAndKeepsTheIcon() {
        val failing =
            object : LauncherComponents {
                val real = PackageManagerLauncherComponents(app)

                override fun isEnabled(alias: String) = real.isEnabled(alias)

                override fun setEnabled(
                    alias: String,
                    enabled: Boolean,
                ) {
                    if (enabled && alias != LauncherAliases.MAYA) throw SecurityException("policy")
                    real.setEnabled(alias, enabled)
                }
            }
        show(LauncherIcons(failing, ungated))
        select(CompanionRoster.byId(CompanionRoster.ADULT_WOMAN))
        compose.onNodeWithTag(LauncherIconTags.CHANGE).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(app.getString(R.string.launcher_icon_failed)).assertExists()
        compose.onNodeWithTag(LauncherIconTags.CHANGE).assertDoesNotExist()
        assertEquals(listOf(LauncherAliases.MAYA), enabled())
        assertNull(prefs.declined)
    }

    @Test fun cardCopyIsInEnglishAndFrench() {
        val ids =
            listOf(
                R.string.launcher_icon_title,
                R.string.launcher_icon_body,
                R.string.launcher_icon_change,
                R.string.launcher_icon_keep,
                R.string.launcher_icon_failed,
            )
        val fr = app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.FRENCH) }).resources
        val en = app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.ENGLISH) }).resources
        ids.forEach { id ->
            assertTrue(fr.getString(id) != en.getString(id))
            assertTrue(fr.getString(id).isNotBlank())
        }
        assertTrue(en.getString(R.string.launcher_icon_body, "Kai", "Companion").contains("Kai"))
        assertTrue(fr.getString(R.string.launcher_icon_body, "Kai", "Companion").contains("Kai"))
    }
}
