package com.kokannadian.companion.app.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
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

            suspend fun reopen() = CompanionSettings(openStore())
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
                return CompanionSettings(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file })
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
            val s = CompanionSettings(store)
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
            val s = CompanionSettings(store)
            assertEquals("New", s.companionName.first())
            s.migrateLegacyName()
            assertEquals("New", s.companionName.first())
            assertNull(store.data.first()[CompanionSettings.LEGACY_NAME])
        }

    @Test fun styleAndFlirtingDefaultAndPersist() =
        withSettings { s, reopen ->
            assertEquals(CompanionStyle(50, 50), s.style.first())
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
                it[CompanionSettings.CONCISE] = 400
                it[CompanionSettings.CALM] = -3
            }
            assertEquals(CompanionStyle(100, 0), CompanionSettings(store).style.first())
        }
}
