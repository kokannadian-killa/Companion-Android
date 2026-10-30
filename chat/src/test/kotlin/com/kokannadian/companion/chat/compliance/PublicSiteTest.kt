package com.kokannadian.companion.chat.compliance

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * R12: the public Safety page (site/safety.html, built by scripts/build-site.py from docs/SAFETY.md) carries the same
 * protocol text as Settings › Safety. scripts/check-site.sh checks the whole site/ against the docs; this keeps the
 * app-side text and the committed page together in the Gradle test run as well.
 */
class PublicSiteTest {
    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    @Test fun `R12 public safety page has every protocol section word for word`() {
        val page = File("../site/safety.html").readText()
        SafetyProtocol.sections.forEach { s ->
            assertTrue(s.title, page.contains(">${escape(s.title)}</h2>"))
            assertTrue(s.title, page.contains(escape(s.body)))
        }
    }

    @Test fun `support page has every FAQ section and the crisis lines word for word`() {
        val page = File("../site/support.html").readText()
        val sections = File("../docs/SUPPORT-FAQ.md").readLines().filter { it.startsWith("## ") }.map { it.removePrefix("## ") }
        assertTrue("docs/SUPPORT-FAQ.md has no sections", sections.isNotEmpty())
        sections.forEach { assertTrue(it, page.contains(">${escape(it)}</h3>")) }
        val crisis = SafetyProtocol.sections.single { it.title == "Crisis resources" }
        assertTrue("FAQ crisis lines differ from SafetyProtocol", page.contains("\"${escape(crisis.body)}\""))
    }

    @Test fun `public pages load nothing external`() {
        listOf("index", "privacy", "safety", "support").forEach { name ->
            val page = File("../site/$name.html").readText()
            assertTrue(name, page.contains("default-src 'none'"))
            listOf("<script", "<link", "<iframe", "<img", "@import", "url(", "src=").forEach { bad ->
                assertTrue("$name contains $bad", !page.contains(bad))
            }
        }
    }
}
