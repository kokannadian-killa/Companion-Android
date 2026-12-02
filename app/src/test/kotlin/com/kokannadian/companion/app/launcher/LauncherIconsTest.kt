package com.kokannadian.companion.app.launcher

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.MainActivity
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Launcher icon per companion: the manifest aliases, switching (new first, then old; exactly one enabled), the roster
 * gate (gated companions keep Maya's alias) and failures (the current icon stays).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 35])
class LauncherIconsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val pm = app.packageManager
    private val ungated: (CompanionProfile) -> Boolean = { true }

    private fun enabled(): List<String> = LauncherAliases.all.filter { PackageManagerLauncherComponents(app).isEnabled(it) }

    // ---- manifest ----

    private val ns = "http://schemas.android.com/apk/res/android"

    private fun manifest(): Element {
        val f = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml")).first { it.exists() }
        return DocumentBuilderFactory
            .newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(f)
            .documentElement
    }

    private fun Element.children(tag: String): List<Element> =
        (0 until getElementsByTagName(tag).length).map { getElementsByTagName(tag).item(it) as Element }

    private fun Element.isLauncher(): Boolean =
        children("intent-filter").any { f ->
            f.children("action").any { it.getAttributeNS(ns, "name") == Intent.ACTION_MAIN } &&
                f.children("category").any { it.getAttributeNS(ns, "name") == Intent.CATEGORY_LAUNCHER }
        }

    @Test fun manifestHasOneLauncherAliasPerCompanionAndOnlyMayasIsOn() {
        val root = manifest()
        val aliases = root.children("activity-alias").associateBy { "com.kokannadian.companion" + it.getAttributeNS(ns, "name") }
        assertEquals(LauncherAliases.all.toSet(), aliases.keys)
        assertEquals(CompanionRoster.all.map { it.id }.toSet(), LauncherAliases.byCompanion.keys)
        aliases.forEach { (name, a) ->
            assertEquals(name, ".app.MainActivity", a.getAttributeNS(ns, "targetActivity"))
            assertEquals(name, "true", a.getAttributeNS(ns, "exported"))
            assertEquals(name, (name == LauncherAliases.DEFAULT).toString(), a.getAttributeNS(ns, "enabled"))
            assertTrue(name, a.isLauncher())
            assertTrue(name, a.getAttributeNS(ns, "icon").startsWith("@mipmap/ic_launcher"))
        }
        // The launcher entry moved to the aliases; MainActivity stays exported for explicit intents.
        val main = root.children("activity").first { it.getAttributeNS(ns, "name") == ".app.MainActivity" }
        assertFalse(main.isLauncher())
        assertEquals("true", main.getAttributeNS(ns, "exported"))
        assertEquals(
            "only the aliases are launcher entries",
            4,
            (root.children("activity") + root.children("activity-alias")).count {
                it.isLauncher()
            },
        )
        // <queries>, if any, stays MAIN/LAUNCHER only.
        root.children("queries").flatMap { it.children("intent") }.forEach { assertTrue(it.isLauncher()) }
    }

    @Test fun placeholderIconsReuseMayasDrawables() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }
        val maya = File(res, "mipmap-anydpi-v26/ic_launcher.xml").readText().substringAfter("<adaptive-icon")
        listOf("adult_woman", "young_man", "adult_man").forEach { id ->
            val icon = File(res, "mipmap-anydpi-v26/ic_launcher_$id.xml").readText().substringAfter("<adaptive-icon")
            assertEquals(id, maya, icon)
        }
    }

    @Test fun explicitIntentsToMainActivityStillResolve() {
        val info = pm.resolveActivity(Intent(app, MainActivity::class.java), 0)
        assertNotNull(info)
        assertEquals(MainActivity::class.java.name, info!!.activityInfo.name)
    }

    // ---- switching on the real PackageManager ----

    @Test fun mayaIsTheDefaultAndGatedCompanionsNeverSwitch() {
        val icons = LauncherIcons(app)
        assertEquals(LauncherAliases.MAYA, icons.current())
        assertEquals(listOf(LauncherAliases.MAYA), enabled())
        CompanionRoster.all.forEach { profile ->
            assertEquals(profile.id, LauncherAliases.MAYA, icons.target(profile)) // shipped gate: Maya only
            assertFalse(profile.id, icons.needsSwitch(profile))
            assertTrue(icons.switchTo(profile))
            assertEquals(listOf(LauncherAliases.MAYA), enabled())
        }
    }

    @Test fun eachCompanionsAliasIsEnabledAloneAndBack() {
        val icons = LauncherIcons(PackageManagerLauncherComponents(app), ungated)
        val order = CompanionRoster.all + CompanionRoster.all.reversed() + CompanionRoster.default
        order.forEach { profile ->
            val alias = LauncherAliases.byCompanion.getValue(profile.id)
            assertEquals(alias, icons.target(profile))
            assertTrue(profile.id, icons.switchTo(profile))
            assertEquals(profile.id, listOf(alias), enabled())
            assertEquals(alias, icons.current())
            assertFalse(icons.needsSwitch(profile))
            // Maya's alias is on from the manifest (state DEFAULT) until a switch away and back sets it explicitly.
            val state = pm.getComponentEnabledSetting(ComponentName(app, alias))
            assertTrue(
                "$alias state $state",
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (alias == LauncherAliases.DEFAULT && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT),
            )
        }
    }

    // ---- order and failures (fake PackageManager) ----

    private class FakeComponents(
        val on: MutableSet<String> = mutableSetOf(LauncherAliases.MAYA),
        var failReads: Boolean = false,
        var failOn: Pair<String, Boolean>? = null,
    ) : LauncherComponents {
        val calls = mutableListOf<Pair<String, Boolean>>()

        override fun isEnabled(alias: String): Boolean {
            if (failReads) throw SecurityException("policy")
            return alias in on
        }

        override fun setEnabled(
            alias: String,
            enabled: Boolean,
        ) {
            calls += alias to enabled
            if (failOn == (alias to enabled)) throw IllegalStateException("binder")
            if (enabled) on += alias else on -= alias
        }
    }

    private val juno = CompanionRoster.byId(CompanionRoster.ADULT_WOMAN)

    @Test fun enablesTheNewAliasBeforeDisablingTheOld() {
        val fake = FakeComponents()
        assertTrue(LauncherIcons(fake, ungated).switchTo(juno))
        assertEquals(listOf(LauncherAliases.ADULT_WOMAN to true, LauncherAliases.MAYA to false), fake.calls)
        assertEquals(setOf(LauncherAliases.ADULT_WOMAN), fake.on)
    }

    @Test fun aFailedEnableKeepsTheCurrentIcon() {
        val fake = FakeComponents(failOn = LauncherAliases.ADULT_WOMAN to true)
        assertFalse(LauncherIcons(fake, ungated).switchTo(juno))
        assertEquals(setOf(LauncherAliases.MAYA), fake.on)
    }

    @Test fun aFailedDisableRollsBackToTheCurrentIcon() {
        val fake = FakeComponents(failOn = LauncherAliases.MAYA to false)
        val icons = LauncherIcons(fake, ungated)
        assertFalse(icons.switchTo(juno))
        assertEquals(setOf(LauncherAliases.MAYA), fake.on)
        assertEquals(LauncherAliases.MAYA, icons.current())
    }

    @Test fun unreadableStateMeansMayaAndNoSwitch() {
        val fake = FakeComponents(failReads = true)
        val icons = LauncherIcons(fake, ungated)
        assertEquals(LauncherAliases.MAYA, icons.current())
        assertFalse(icons.switchTo(juno))
        assertTrue(fake.calls.isEmpty())
    }

    @Test fun aSwitchCutShortIsRepairedToExactlyOne() {
        val fake = FakeComponents(on = mutableSetOf(LauncherAliases.MAYA, LauncherAliases.YOUNG_MAN))
        assertTrue(LauncherIcons(fake, ungated).switchTo(juno))
        assertEquals(setOf(LauncherAliases.ADULT_WOMAN), fake.on)
        val none = FakeComponents(on = mutableSetOf())
        val icons = LauncherIcons(none, ungated)
        assertEquals(LauncherAliases.MAYA, icons.current())
        assertTrue(icons.switchTo(CompanionRoster.default))
        assertEquals(setOf(LauncherAliases.MAYA), none.on)
    }
}
