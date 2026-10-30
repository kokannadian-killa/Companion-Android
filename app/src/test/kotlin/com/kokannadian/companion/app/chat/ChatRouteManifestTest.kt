package com.kokannadian.companion.app.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The overlay's chat route must exist and stay private to the app (exported=false). */
class ChatRouteManifestTest {
    @Test fun chatActivityIsDeclaredAndNotExported() {
        val manifest = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml")).first { it.exists() }
        val doc =
            DocumentBuilderFactory
                .newInstance()
                .apply { isNamespaceAware = true }
                .newDocumentBuilder()
                .parse(manifest)
        val ns = "http://schemas.android.com/apk/res/android"
        val activities = doc.getElementsByTagName("activity")
        val chat =
            (0 until activities.length)
                .map { activities.item(it) as org.w3c.dom.Element }
                .firstOrNull { it.getAttributeNS(ns, "name") == ".app.chat.ChatActivity" }
        assertNotNull("ChatActivity missing from the manifest", chat)
        assertEquals("false", chat!!.getAttributeNS(ns, "exported"))
        assertEquals(ChatActivity::class.java.name, "com.kokannadian.companion" + chat.getAttributeNS(ns, "name"))
    }

    @Test fun launcherConstantsAreStable() {
        assertEquals("com.kokannadian.companion.action.OPEN_CHAT", ChatLauncher.ACTION_OPEN_CHAT)
        assertEquals("overlay", ChatLauncher.SOURCE_OVERLAY)
    }
}
