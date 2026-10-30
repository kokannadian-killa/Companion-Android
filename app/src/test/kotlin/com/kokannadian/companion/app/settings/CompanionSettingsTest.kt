package com.kokannadian.companion.app.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CompanionSettingsTest {
    @get:Rule val tmp = TemporaryFolder()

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
}
