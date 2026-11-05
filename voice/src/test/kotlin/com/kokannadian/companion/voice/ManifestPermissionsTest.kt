package com.kokannadian.companion.voice

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Guards the module's permission footprint: microphone only, never network, and the microphone stays optional. */
class ManifestPermissionsTest {
    @Test fun onlyRecordAudio() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val permissions = Regex("""<uses-permission[^>]*android:name="([^"]+)"""").findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(listOf("android.permission.RECORD_AUDIO"), permissions)
    }

    /**
     * K26: RECORD_AUDIO on its own implies a *required* microphone, and Play then hides the app from devices without one.
     * Voice is optional, so the manifest must declare the microphone feature with required="false".
     */
    @Test fun microphoneFeatureIsDeclaredOptional() {
        val doc =
            DocumentBuilderFactory
                .newInstance()
                .apply { isNamespaceAware = true }
                .newDocumentBuilder()
                .parse(File("src/main/AndroidManifest.xml"))
        val ns = "http://schemas.android.com/apk/res/android"
        val features = doc.getElementsByTagName("uses-feature")
        val mic =
            (0 until features.length)
                .map { features.item(it) as Element }
                .filter { it.getAttributeNS(ns, "name") == "android.hardware.microphone" }
        assertEquals("exactly one microphone uses-feature", 1, mic.size)
        assertEquals("false", mic.single().getAttributeNS(ns, "required"))
    }
}
