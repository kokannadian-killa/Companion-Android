package com.kokannadian.companion.app.settings

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kokannadian.companion.core.companion.CompanionRoster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A damaged `companion_settings` file reads as the defaults instead of throwing at every launch (startup hardening). */
class CompanionSettingsCorruptionTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun garbageFile(): File = tmp.newFile("companion_settings.preferences_pb").apply { writeBytes(GARBAGE) }

    private fun <T> withStore(
        file: File,
        handler: Boolean,
        logs: MutableList<CorruptionException>,
        block: suspend (CompanionSettings) -> T,
    ): T =
        runBlocking {
            val job = SupervisorJob()
            val store =
                PreferenceDataStoreFactory.create(
                    corruptionHandler = if (handler) CompanionSettings.corruptionHandler { logs += it } else null,
                    scope = CoroutineScope(Dispatchers.IO + job),
                ) { file }
            try {
                block(CompanionSettings(store))
            } finally {
                job.cancelAndJoin()
            }
        }

    // Reads the raw store: CompanionSettings itself now also masks read IOExceptions, which would hide this control.
    @Test fun `garbage bytes are really unreadable without the handler`() {
        val file = garbageFile()
        runBlocking {
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
            try {
                store.data.first()
                fail("expected CorruptionException")
            } catch (e: CorruptionException) {
                // the failure the handler is for
            } finally {
                job.cancelAndJoin()
            }
        }
    }

    @Test fun `a garbage file reads as the defaults with no throw`() {
        val logs = mutableListOf<CorruptionException>()
        withStore(garbageFile(), handler = true, logs = logs) { s ->
            val maya = CompanionRoster.default
            assertEquals(ActiveCompanion(maya, maya.defaultName, maya.defaultStyle, flirting = false), s.active.first())
            assertEquals(maya, s.selectedCompanion.first())
            assertEquals(maya.defaultName, s.companionName.first())
            assertFalse("flirting stays off after a reset", s.flirting.first())
            // The startup migrations run on the replaced (empty) file without throwing.
            s.migrateLegacyName()
            s.migrateLegacyStyle()
        }
        assertEquals("the handler ran once for the damaged file", 1, logs.size)
    }

    @Test fun `the store works normally after the reset`() {
        val file = garbageFile()
        withStore(file, handler = true, logs = mutableListOf<CorruptionException>()) { s ->
            s.setFlirting(true)
            assertEquals("Nova", s.setCompanionName("Nova"))
        }
        val logs = mutableListOf<CorruptionException>()
        withStore(file, handler = true, logs = logs) { s ->
            assertTrue(s.flirting.first())
            assertEquals("Nova", s.companionName.first())
        }
        assertTrue("a healthy file is not reset again", logs.isEmpty())
    }

    @Test fun `a garbage file never turns flirting on or selects a gated companion`() {
        val file =
            tmp.newFile("companion_settings.preferences_pb").apply { writeBytes(GARBAGE + "flirting_enabled juno".toByteArray()) }
        withStore(file, handler = true, logs = mutableListOf<CorruptionException>()) { s ->
            assertFalse(s.flirting.first())
            assertEquals(CompanionRoster.default, s.selectedCompanion.first())
        }
    }

    companion object {
        /** Not a valid protobuf (wire type 7 / truncated varints). */
        val GARBAGE = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x0F, 0x7F, 0x00, 0x13)
    }
}
