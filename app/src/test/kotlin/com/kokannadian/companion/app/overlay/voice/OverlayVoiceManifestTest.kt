package com.kokannadian.companion.app.overlay.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The manifest side of overlay push-to-talk: the overlay never opens the mic, so no module declares a microphone
 * foreground service type or FOREGROUND_SERVICE_MICROPHONE, PushToTalkService isn't declared, and the mic is used
 * only from the private PushToTalkActivity, which the overlay opens with ACTION_PUSH_TO_TALK.
 */
class OverlayVoiceManifestTest {
    private val ns = "http://schemas.android.com/apk/res/android"

    private fun root(): File = listOf(File("."), File("..")).map { it.canonicalFile }.first { File(it, "settings.gradle.kts").exists() }

    private fun parse(file: File): Element {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return f.newDocumentBuilder().parse(file).documentElement
    }

    /** Every source manifest of every module and flavor (main, play, direct...). */
    private fun allManifests(): List<File> =
        root()
            .walkTopDown()
            .onEnter { it.name != "build" && !it.name.startsWith(".") && it.name != "node_modules" }
            .filter { it.name == "AndroidManifest.xml" && it.path.contains("${File.separator}src${File.separator}") }
            .toList()

    private fun Element.all(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    @Test fun noModuleDeclaresAMicrophoneForegroundService() {
        val manifests = allManifests()
        assertTrue(
            "found the app and voice manifests",
            manifests.any { it.path.contains("app") } && manifests.any { it.path.contains("voice") },
        )
        for (file in manifests) {
            val m = parse(file)
            val permissions = m.all("uses-permission").map { it.getAttributeNS(ns, "name") }
            assertFalse("$file asks for FOREGROUND_SERVICE_MICROPHONE", "android.permission.FOREGROUND_SERVICE_MICROPHONE" in permissions)
            for (service in m.all("service")) {
                val type = service.getAttributeNS(ns, "foregroundServiceType")
                assertFalse("$file: ${service.getAttributeNS(ns, "name")} has type $type", type.contains("microphone"))
            }
            assertFalse(
                "$file declares PushToTalkService",
                m.all("service").any { it.getAttributeNS(ns, "name").endsWith("PushToTalkService") },
            )
        }
    }

    @Test fun actionMatchesTheOverlay() {
        // TODO: assertEquals(OverlayHooks.ACTION_PUSH_TO_TALK, ...) once Actions' feature/overlay-followups merges.
        assertEquals("com.kokannadian.companion.action.PUSH_TO_TALK", PushToTalkActivity.ACTION_PUSH_TO_TALK)
    }

    @Test fun pushToTalkActivityIsPrivateAndHandlesTheOverlayAction() {
        val app = parse(File(root(), "app/src/main/AndroidManifest.xml"))
        val activity = app.all("activity").single { it.getAttributeNS(ns, "name") == ".app.overlay.voice.PushToTalkActivity" }
        assertEquals("false", activity.getAttributeNS(ns, "exported"))
        assertEquals("true", activity.getAttributeNS(ns, "excludeFromRecents"))
        assertEquals("singleTop", activity.getAttributeNS(ns, "launchMode"))
        val filters = activity.all("intent-filter")
        assertEquals(1, filters.size)
        assertEquals(listOf(PushToTalkActivity.ACTION_PUSH_TO_TALK), filters[0].all("action").map { it.getAttributeNS(ns, "name") })
        assertEquals(listOf("android.intent.category.DEFAULT"), filters[0].all("category").map { it.getAttributeNS(ns, "name") })
        assertFalse(
            "the old permission screen is folded into PushToTalkActivity",
            app.all("activity").any { it.getAttributeNS(ns, "name").endsWith("MicPermissionActivity") },
        )
    }
}
