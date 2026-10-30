package com.kokannadian.companion.app.overlay.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The manifest side of overlay push-to-talk: a mic-only, private service and a private permission screen. */
class OverlayVoiceManifestTest {
    private val ns = "http://schemas.android.com/apk/res/android"

    private fun manifest(path: String): Element {
        val file = listOf(File(path), File("../$path")).first { it.exists() }
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return f.newDocumentBuilder().parse(file).documentElement
    }

    private fun Element.named(
        tag: String,
        name: String,
    ): Element {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }.single { it.getAttributeNS(ns, "name") == name }
    }

    private fun Element.permissions(): Set<String> {
        val nodes = getElementsByTagName("uses-permission")
        return (0 until nodes.length).map { (nodes.item(it) as Element).getAttributeNS(ns, "name") }.toSet()
    }

    @Test fun pushToTalkServiceIsPrivateAndMicrophoneTyped() {
        val voice = manifest("voice/src/main/AndroidManifest.xml")
        val service = voice.named("service", ".android.PushToTalkService")
        assertEquals("false", service.getAttributeNS(ns, "exported"))
        assertEquals("microphone", service.getAttributeNS(ns, "foregroundServiceType"))
        assertTrue(
            voice.permissions().containsAll(
                listOf(
                    "android.permission.FOREGROUND_SERVICE",
                    "android.permission.FOREGROUND_SERVICE_MICROPHONE",
                ),
            ),
        )
    }

    @Test fun micPermissionActivityIsNotExported() {
        val app = manifest("app/src/main/AndroidManifest.xml")
        val activity = app.named("activity", ".app.overlay.voice.MicPermissionActivity")
        assertEquals("false", activity.getAttributeNS(ns, "exported"))
        assertEquals(0, activity.getElementsByTagName("intent-filter").length)
    }
}
