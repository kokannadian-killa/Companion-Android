package com.kokannadian.companion.voice.android

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kokannadian.companion.voice.VoiceSettings
import com.kokannadian.companion.voice.VoiceSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A damaged `voice_settings` file reads as the defaults instead of throwing at every launch (startup hardening). */
class VoiceSettingsCorruptionTest {
    @get:Rule val tmp = TemporaryFolder()

    private val garbage = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x0F, 0x7F, 0x00, 0x13)

    private fun <T> withRepo(
        file: File,
        handler: Boolean,
        logs: MutableList<CorruptionException>,
        block: suspend (VoiceSettingsRepository) -> T,
    ): T =
        runBlocking {
            val job = SupervisorJob()
            val store =
                PreferenceDataStoreFactory.create(
                    corruptionHandler = if (handler) voiceSettingsCorruptionHandler { logs += it } else null,
                    scope = CoroutineScope(Dispatchers.IO + job),
                ) { file }
            try {
                block(VoiceSettingsRepository(store))
            } finally {
                job.cancelAndJoin()
            }
        }

    @Test fun `garbage bytes are really unreadable without the handler`() {
        val file = tmp.newFile("voice_settings.preferences_pb").apply { writeBytes(garbage) }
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

    @Test fun `a garbage file reads as the defaults with no throw, and writes work after`() {
        val file = tmp.newFile("voice_settings.preferences_pb").apply { writeBytes(garbage) }
        val logs = mutableListOf<CorruptionException>()
        withRepo(file, handler = true, logs = logs) { repo ->
            assertEquals(VoiceSettings(), repo.settings.first())
            repo.setSpeakReplies(false)
            assertEquals(VoiceSettings(speakReplies = false), repo.settings.first())
        }
        assertEquals("the handler ran once for the damaged file", 1, logs.size)
    }
}
