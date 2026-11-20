package com.kokannadian.companion.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.companion.CompanionStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * First-run hardening for the settings the picker, Settings and onboarding collect on the main thread: an I/O error on
 * read gives the defaults and an I/O error on write (e.g. a full disk) is skipped, so neither crashes a screen; and
 * saved data from an older build (2e5fd46 schema: legacy keys, removed/gated ids, odd values) reads safely.
 */
class CompanionSettingsFirstRunTest {
    @get:Rule val tmp = TemporaryFolder()

    private val maya = CompanionRoster.default

    /** A store whose reads and/or writes fail like a real device can (unreadable file, no space left). */
    private class FailingStore(
        private val readError: Throwable? = null,
        private val writeError: Throwable? = IOException("No space left on device"),
    ) : DataStore<Preferences> {
        override val data: Flow<Preferences> =
            flow {
                readError?.let { throw it }
                emit(emptyPreferences())
            }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            writeError?.let { throw it }
            return transform(emptyPreferences())
        }
    }

    @Test fun `a read IOException gives the defaults instead of throwing into a screen`() =
        runBlocking {
            val s = CompanionSettings(FailingStore(readError = IOException("EIO")))
            assertEquals(ActiveCompanion(maya, maya.defaultName, maya.defaultStyle, flirting = false), s.active.first())
            assertEquals(maya, s.selectedCompanion.first())
            assertEquals(maya.defaultName, s.companionName.first())
            assertFalse(s.flirting.first())
            assertEquals(CompanionRoster.all.associate { it.id to it.defaultName }, s.names.first())
            assertEquals(maya.defaultStyle, s.style.first())
        }

    @Test fun `a write IOException (full disk) is skipped and reported as not saved`() =
        runBlocking {
            val s = CompanionSettings(FailingStore())
            assertFalse(s.selectCompanion(CompanionRoster.MAYA))
            assertNull("not saved, so no name is reported as saved", s.setCompanionName("Nova"))
            assertNull(s.setCompanionName(CompanionRoster.MAYA, "Nova"))
            assertFalse(s.setStyle(CompanionRoster.MAYA, CompanionStyle(10, 90)))
            // The rest return nothing; they must simply not throw.
            s.setFlirting(true)
            s.updateStyle { it.copy(concise = 80) }
            s.resetStyle()
            s.setStyle(CompanionStyle(20, 20))
            s.resetCompanionName()
            s.resetCompanionName(CompanionRoster.MAYA)
            s.migrateLegacyName()
            s.migrateLegacyStyle()
        }

    @Test fun `errors other than IOException and cancellation are not swallowed`() {
        runBlocking {
            try {
                CompanionSettings(FailingStore(readError = IllegalStateException("bug"))).active.first()
                fail("expected IllegalStateException")
            } catch (e: IllegalStateException) {
                // propagates
            }
            try {
                CompanionSettings(FailingStore(writeError = IllegalStateException("bug"))).setFlirting(true)
                fail("expected IllegalStateException")
            } catch (e: IllegalStateException) {
                // propagates
            }
            val cancel = CancellationException("stop")
            try {
                CompanionSettings(FailingStore(writeError = cancel)).setFlirting(true)
                fail("expected CancellationException")
            } catch (e: CancellationException) {
                assertTrue(e === cancel)
            }
        }
    }

    @Test fun `saved data from an older build reads safely and migrates`() {
        runBlocking {
            val job = SupervisorJob()
            val file = tmp.root.resolve("companion_settings.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
            try {
                store.edit {
                    it[stringPreferencesKey("selected_companion")] = "lillith" // removed / unknown id
                    it[stringPreferencesKey("companion_name")] = "Zed" // pre-roster Maya rename
                    it[intPreferencesKey("style_concise")] = 500 // pre-roster global slider, out of range
                    it[intPreferencesKey("style_calm")] = -7
                    it[stringPreferencesKey("companion_name_adult_woman")] = "!!bad name!!"
                }
                val s = CompanionSettings(store)
                assertEquals("unknown id reads as Maya", maya, s.selectedCompanion.first())
                assertEquals("Zed", s.companionName.first())
                val juno = CompanionRoster.byId(CompanionRoster.ADULT_WOMAN)
                assertEquals("invalid stored name falls back", juno.defaultName, s.nameFor(juno.id).first())
                s.migrateLegacyName()
                s.migrateLegacyStyle()
                assertEquals("Zed", s.companionName.first())
                assertEquals("legacy sliders clamped into range", CompanionStyle(100, 0), s.style.first())
                assertFalse(s.flirting.first())
                // A gated companion id (a tester's old pick) also reads as Maya.
                store.edit { it[stringPreferencesKey("selected_companion")] = juno.id }
                assertEquals(maya, s.selectedCompanion.first())
            } finally {
                job.cancelAndJoin()
            }
        }
    }
}
