package com.kokannadian.companion.voice

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Guards the module's permission footprint: microphone only, never network. */
class ManifestPermissionsTest {
    @Test fun onlyRecordAudio() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val permissions = Regex("""<uses-permission[^>]*android:name="([^"]+)"""").findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(listOf("android.permission.RECORD_AUDIO"), permissions)
    }
}
