package com.kokannadian.companion.app.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.CompanionStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CompanionSettingsTest {
    @get:Rule val tmp = TemporaryFolder()

    /**
     * The per-companion storage tests run as if every companion's art had shipped (gate open), so names, styles and
     * switching stay covered for when Juno, Kai and Rowan are approved. The roster-gate tests at the end use the real gate.
     */
    private val allArt: (CompanionProfile) -> Boolean = { true }

    /** Like [withSettings], but [block] also gets the raw store, to seed pre-roster data. */
    private fun <T> withStore(
        block: suspend (
            androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>,
            suspend () -> CompanionSettings,
        ) -> T,
    ): T =
        runBlocking {
            val file = tmp.newFile("roster.preferences_pb").also { it.delete() }
            val jobs = mutableListOf<Job>()

            suspend fun openStore(): androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> {
                jobs.forEach { it.cancelAndJoin() }
                val job = SupervisorJob().also { jobs += it }
                return PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
            }

            suspend fun reopen() = CompanionSettings(openStore(), allArt)
            try {
                block(openStore(), ::reopen)
            } finally {
                jobs.forEach { it.cancelAndJoin() }
            }
        }

    private fun <T> withSettings(block: suspend (CompanionSettings, suspend () -> CompanionSettings) -> T): T =
        runBlocking {
            val file = tmp.newFile("companion_settings.preferences_pb").also { it.delete() }
            val jobs = mutableListOf<Job>()

            suspend fun open(): CompanionSettings {
                jobs.forEach { it.cancelAndJoin() } // DataStore allows one active instance per file
                val job = SupervisorJob().also { jobs += it }
                return CompanionSettings(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }, allArt)
            }
            try {
                block(open(), ::open)
            } finally {
                jobs.forEach { it.cancelAndJoin() }
            }
        }

    @Test fun defaultsToMayaRenamesAndPersists() =
        withSettings { s, reopen ->
            assertEquals("Maya", s.companionName.first())
            assertEquals("Ava Rose", s.setCompanionName("  Ava  Rose "))
            assertEquals("Ava Rose", s.companionName.first())
            // a fresh DataStore over the same file still sees the rename
            val again = reopen()
            assertEquals("Ava Rose", again.companionName.first())
            again.resetCompanionName()
            assertEquals("Maya", again.companionName.first())
        }

    @Test fun rejectsBadNamesAndKeepsTheOldOne() =
        withSettings { s, _ ->
            s.setCompanionName("Ava")
            assertNull(s.setCompanionName(""))
            assertNull(s.setCompanionName("{{user_name}}"))
            assertNull(s.setCompanionName("Sexy"))
            assertEquals("Ava", s.companionName.first())
        }

    // ---- roster: selection, per-companion names, migration, style, flirting ----

    @Test fun selectsACompanionPersistsAndRejectsUnknownIds() =
        withSettings { s, reopen ->
            assertEquals(CompanionRoster.MAYA, s.selectedCompanion.first().id)
            assertTrue(s.selectCompanion(CompanionRoster.ADULT_MAN))
            assertEquals("Rowan", s.companionName.first())
            assertFalse(s.selectCompanion("nobody"))
            assertFalse(s.selectCompanion(""))
            val again = reopen()
            assertEquals(CompanionRoster.ADULT_MAN, again.selectedCompanion.first().id)
            assertEquals(
                CompanionRoster.ADULT_MAN,
                again.active
                    .first()
                    .profile.id,
            )
        }

    @Test fun eachCompanionKeepsItsOwnRename() =
        withSettings { s, reopen ->
            assertEquals("Ava", s.setCompanionName("Ava")) // Maya, the selected one
            s.selectCompanion(CompanionRoster.YOUNG_MAN)
            assertEquals("Kai", s.companionName.first()) // not Ava
            assertEquals("Sam", s.setCompanionName("Sam"))
            assertEquals("Jo", s.setCompanionName(CompanionRoster.ADULT_WOMAN, "Jo"))
            assertNull(s.setCompanionName("nobody", "Jo"))
            assertNull(s.setCompanionName(CompanionRoster.ADULT_MAN, "Sexy"))
            val again = reopen()
            assertEquals(
                mapOf(
                    CompanionRoster.MAYA to "Ava",
                    CompanionRoster.ADULT_WOMAN to "Jo",
                    CompanionRoster.YOUNG_MAN to "Sam",
                    CompanionRoster.ADULT_MAN to "Rowan",
                ),
                again.names.first(),
            )
            again.resetCompanionName() // only the selected one (Kai)
            assertEquals("Kai", again.companionName.first())
            assertEquals("Ava", again.nameFor(CompanionRoster.MAYA).first())
            again.resetCompanionName(CompanionRoster.MAYA)
            assertEquals("Maya", again.nameFor(CompanionRoster.MAYA).first())
        }

    @Test fun legacyMayaRenameIsMigrated() =
        withStore { store, reopen ->
            store.edit { it[CompanionSettings.LEGACY_NAME] = "Ava" } // what a pre-roster install has on disk
            val s = CompanionSettings(store, allArt)
            assertEquals("Ava", s.companionName.first()) // read before migrating
            assertEquals("Juno", s.nameFor(CompanionRoster.ADULT_WOMAN).first()) // the others don't inherit it
            s.migrateLegacyName()
            val p = store.data.first()
            assertNull(p[CompanionSettings.LEGACY_NAME])
            assertEquals("Ava", p[CompanionSettings.nameKey(CompanionRoster.MAYA)])
            s.migrateLegacyName() // idempotent
            assertEquals("Ava", reopen().nameFor(CompanionRoster.MAYA).first())
        }

    @Test fun migrationNeverOverwritesANewerRename() =
        withStore { store, _ ->
            store.edit {
                it[CompanionSettings.LEGACY_NAME] = "Old"
                it[CompanionSettings.nameKey(CompanionRoster.MAYA)] = "New"
            }
            val s = CompanionSettings(store, allArt)
            assertEquals("New", s.companionName.first())
            s.migrateLegacyName()
            assertEquals("New", s.companionName.first())
            assertNull(store.data.first()[CompanionSettings.LEGACY_NAME])
        }

    @Test fun styleAndFlirtingDefaultAndPersist() =
        withSettings { s, reopen ->
            assertEquals(CompanionRoster.default.defaultStyle, s.style.first())
            assertFalse(s.flirting.first()) // off by default
            s.setStyle(CompanionStyle(concise = 90, calm = 10))
            s.setFlirting(true)
            val again = reopen()
            assertEquals(CompanionStyle(90, 10), again.style.first())
            assertTrue(again.flirting.first())
            val a = again.active.first()
            assertEquals(CompanionStyle(90, 10), a.style)
            assertTrue(a.flirting)
            again.setFlirting(false)
            assertFalse(again.active.first().flirting)
        }

    @Test fun outOfRangeStoredStyleIsClamped() =
        withStore { store, _ ->
            store.edit {
                it[CompanionSettings.conciseKey(CompanionRoster.MAYA)] = 400
                it[CompanionSettings.calmKey(CompanionRoster.MAYA)] = -3
            }
            assertEquals(CompanionStyle(100, 0), CompanionSettings(store, allArt).style.first())
        }

    // ---- per-companion style ----

    @Test fun eachCompanionStartsAtItsOwnDefaultStyle() =
        withSettings { s, _ ->
            val styles = s.styles.first()
            CompanionRoster.all.forEach { assertEquals(it.id, it.defaultStyle, styles[it.id]) }
            assertTrue(styles.values.toSet().size > 1) // not one shared default
            s.selectCompanion(CompanionRoster.ADULT_MAN)
            assertEquals(CompanionRoster.byId(CompanionRoster.ADULT_MAN).defaultStyle, s.active.first().style)
        }

    @Test fun styleIsSavedPerCompanionAndSurvivesARestart() =
        withSettings { s, reopen ->
            s.setStyle(CompanionStyle(concise = 90, calm = 10)) // Maya (selected)
            assertTrue(s.setStyle(CompanionRoster.ADULT_WOMAN, CompanionStyle(concise = 5, calm = 95)))
            assertFalse(s.setStyle("nobody", CompanionStyle()))
            val again = reopen()
            assertEquals(CompanionStyle(90, 10), again.styleFor(CompanionRoster.MAYA).first())
            assertEquals(CompanionStyle(5, 95), again.styleFor(CompanionRoster.ADULT_WOMAN).first())
            // Untouched companions keep their defaults.
            val kai = CompanionRoster.byId(CompanionRoster.YOUNG_MAN)
            assertEquals(kai.defaultStyle, again.styleFor(kai.id).first())
        }

    @Test fun switchingCompanionsKeepsEachOnesStyle() =
        withSettings { s, reopen ->
            s.updateStyle { it.copy(concise = 0) } // Maya
            s.selectCompanion(CompanionRoster.ADULT_MAN)
            assertEquals(CompanionRoster.byId(CompanionRoster.ADULT_MAN).defaultStyle, s.style.first()) // not Maya's
            s.updateStyle { it.copy(calm = 100) } // Rowan
            s.selectCompanion(CompanionRoster.MAYA)
            val maya = CompanionRoster.default.defaultStyle
            assertEquals(CompanionStyle(0, maya.calm), s.style.first())
            assertEquals(CompanionStyle(0, maya.calm), s.active.first().style)
            val again = reopen()
            again.selectCompanion(CompanionRoster.ADULT_MAN)
            val rowan = CompanionRoster.byId(CompanionRoster.ADULT_MAN).defaultStyle
            assertEquals(CompanionStyle(rowan.concise, 100), again.active.first().style)
            again.resetStyle() // Rowan only
            assertEquals(rowan, again.style.first())
            assertEquals(CompanionStyle(0, maya.calm), again.styleFor(CompanionRoster.MAYA).first())
        }

    @Test fun styleNeverTurnsFlirtingOn() =
        withSettings { s, _ ->
            for (id in CompanionRoster.all.map { it.id }) {
                s.selectCompanion(id)
                s.setStyle(CompanionStyle(concise = 0, calm = 0)) // most playful
                assertFalse(id, s.flirting.first())
                assertFalse(id, s.active.first().flirting)
            }
        }

    @Test fun legacyGlobalStyleMovesToTheSelectedCompanionOnly() =
        withStore { store, _ ->
            store.edit {
                it[CompanionSettings.SELECTED] = CompanionRoster.YOUNG_MAN
                it[CompanionSettings.LEGACY_CONCISE] = 80
                it[CompanionSettings.LEGACY_CALM] = 20
            }
            val s = CompanionSettings(store, allArt)
            s.migrateLegacyStyle()
            assertEquals(CompanionStyle(80, 20), s.styleFor(CompanionRoster.YOUNG_MAN).first())
            assertEquals(CompanionRoster.default.defaultStyle, s.styleFor(CompanionRoster.MAYA).first())
            val p = store.data.first()
            assertNull(p[CompanionSettings.LEGACY_CONCISE])
            assertNull(p[CompanionSettings.LEGACY_CALM])
            s.migrateLegacyStyle() // safe to repeat
            assertEquals(CompanionStyle(80, 20), s.styleFor(CompanionRoster.YOUNG_MAN).first())
        }

    // ---- roster gate: only companions with their own art are selectable (Maya only today) ----

    private val gated = listOf(CompanionRoster.ADULT_WOMAN, CompanionRoster.YOUNG_MAN, CompanionRoster.ADULT_MAN)

    @Test fun artLessCompanionsCantBeSelected() =
        withStore { store, _ ->
            val s = CompanionSettings(store) // the real gate
            for (id in gated) {
                assertFalse(id, s.selectCompanion(id))
                assertEquals(id, CompanionRoster.MAYA, s.selectedCompanion.first().id)
            }
            assertNull(store.data.first()[CompanionSettings.SELECTED]) // nothing saved
            assertTrue(s.selectCompanion(CompanionRoster.MAYA))
            assertEquals(CompanionRoster.MAYA, s.selectedCompanion.first().id)
        }

    @Test fun aStalePickOfAGatedCompanionFallsBackToMaya() =
        withStore { store, _ ->
            for (id in gated) {
                // A tester who picked Juno, Kai or Rowan before the gate (and renamed and styled them).
                store.edit {
                    it[CompanionSettings.SELECTED] = id
                    it[CompanionSettings.nameKey(id)] = "Sam"
                    it[CompanionSettings.conciseKey(id)] = 3
                }
                val s = CompanionSettings(store)
                assertEquals(id, CompanionRoster.MAYA, s.selectedCompanion.first().id)
                val a = s.active.first()
                assertEquals(id, CompanionRoster.MAYA, a.profile.id)
                assertEquals(id, "Maya", a.name)
                assertEquals(id, CompanionRoster.default.defaultStyle, a.style)
                assertEquals(id, "Maya", s.companionName.first())
                // Edits made now go to Maya, never the gated companion.
                assertEquals("Ava", s.setCompanionName("Ava"))
                assertEquals("Ava", s.nameFor(CompanionRoster.MAYA).first())
                assertEquals("Sam", s.nameFor(id).first())
                s.resetCompanionName()
            }
        }
}
