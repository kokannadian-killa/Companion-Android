package com.kokannadian.companion.app.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Static checks for docs/REPORTING.md §9 criteria that need a device to exercise end to end:
 * no network APIs on the report path, every report string in strings.xml, and reports never backed up.
 */
class ReportingSourceRulesTest {
    private val root = listOf(File("."), File("..")).first { File(it, "settings.gradle.kts").exists() }
    private val reportSources =
        listOf("app/src/main/kotlin/com/kokannadian/companion/app/report", "chat/src/main/kotlin/com/kokannadian/companion/chat/report")
            .flatMap { File(root, it).walk().filter { f -> f.extension == "kt" }.toList() }

    @Test fun reportPathHasNoNetworkApis() {
        assertTrue("no report sources found", reportSources.size >= 6)
        val banned =
            listOf(
                "java.net.",
                "javax.net.",
                "okhttp",
                "HttpURLConnection",
                "URLConnection",
                "Socket",
                "android.net.http",
                "Retrofit",
                "ktor",
                "WebView",
                "DownloadManager",
                "FileProvider",
                "Firebase",
            )
        for (f in reportSources) {
            val text = f.readText()
            for (b in banned) assertTrue("${f.name} uses $b", b !in text)
        }
    }

    @Test fun reportUiHasNoHardcodedText() {
        val ui = reportSources.filter { it.parentFile.name == "report" && it.path.contains("/app/") }
        val literal = Regex("""\bText\(\s*"(?!⋮")""")
        for (f in ui) assertTrue("${f.name} has a hardcoded Text(\"…\")", !literal.containsMatchIn(f.readText()))
    }

    private fun strings(): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(root, "app/src/main/res/values/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate {
            val e = nodes.item(it) as org.w3c.dom.Element
            e.getAttribute("name") to e.textContent.replace("\\'", "'")
        }
    }

    @Test fun everyReferencedReportStringExists() {
        val defined = strings().keys
        val used =
            (reportSources + File(root, "app/src/main/kotlin").walk().filter { it.extension == "kt" })
                .flatMap { Regex("""R\.string\.(report_\w+)""").findAll(it.readText()).map { m -> m.groupValues[1] } }
                .toSet()
        assertTrue(used.isNotEmpty())
        assertEquals(emptySet<String>(), used - defined)
    }

    @Test fun specCopyIsVerbatim() {
        val s = strings()
        assertEquals("Report this reply", s["report_sheet_title"])
        assertEquals("Reports are saved on this phone only. Nothing is sent unless you choose to send it.", s["report_sheet_subtitle"])
        assertEquals("Tell us more (optional)", s["report_note_optional"])
        assertEquals("Include my message before this reply", s["report_include_prompt"])
        assertEquals("Hide this reply in the chat", s["report_hide_reply"])
        assertEquals("Reply hidden. Tap to show.", s["report_hidden_bubble"])
        assertEquals("Save report", s["report_save"])
        assertEquals("Report saved on this phone. Thanks, this helps make %1\$s better.", s["report_saved"])
        assertEquals("Send to developer…", s["report_send_to_developer"])
        assertEquals("Send this report?", s["report_preview_title"])
        assertEquals("Open email app", s["report_open_email"])
        assertEquals("Opened in email", s["report_status_opened"])
        assertEquals("You have 200 saved reports. Delete some to save more.", s["report_cap_reached"])
        assertEquals(
            "Delete all saved reports? This can't be undone. Copies you already emailed aren't affected.",
            s["report_delete_all_confirm"],
        )
        assertEquals("No reports yet. Long-press any of %1\$s's messages to report it.", s["report_empty"])
        // Never "Sent": we can't know whether the user pressed Send.
        assertTrue(s.filterKeys { it.startsWith("report_") }.values.none { Regex("\\bSent\\b").containsMatchIn(it) })
    }

    @Test fun reportEmailIsAMarkedPlaceholderUntilKoDecides() {
        // docs/REPORTING.md §11 decision 1. When the address lands, update this test with it.
        assertEquals("", strings()["report_email"])
        assertTrue(File(root, "app/src/main/res/values/strings.xml").readText().contains("PLACEHOLDER: report address"))
    }

    @Test fun reportsAreNeverBackedUp() {
        val ns = "http://schemas.android.com/apk/res/android"
        val manifest =
            DocumentBuilderFactory
                .newInstance()
                .apply { isNamespaceAware = true }
                .newDocumentBuilder()
                .parse(File(root, "app/src/main/AndroidManifest.xml"))
        val app = manifest.getElementsByTagName("application").item(0) as org.w3c.dom.Element
        assertEquals("false", app.getAttributeNS(ns, "allowBackup"))
        val rules = File(root, "app/src/main/res/xml/data_extraction_rules.xml").readText()
        assertTrue(rules.contains("<cloud-backup>") && rules.contains("""<exclude domain="file" path="." />"""))
    }
}
