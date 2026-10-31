package com.kokannadian.companion.app.safety

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * docs/fr/MODEL-SETUP-STRINGS.md#typographie (Store's provisional rule, pending native review): no plain space before
 * "?", "!", ";" or ":", or just inside « ». In values-fr XML the spaces are written as \u202F / \u00A0 escapes.
 */
class FrenchTypographyTest {
    private val files =
        listOf(File("src/main/res"), File("../actions/src/main/res"))
            .flatMap { res -> res.listFiles { f -> f.isDirectory && f.name.startsWith("values-fr") }.orEmpty().toList() }
            .flatMap { dir -> dir.listFiles { f -> f.name.startsWith("strings") && f.name.endsWith(".xml") }.orEmpty().toList() }

    private fun values(f: File) =
        Regex("<string name=\"([a-z0-9_]+)\">(.*?)</string>")
            .findAll(f.readText().replace(Regex("(?s)<!--.*?-->"), ""))
            .map { it.groupValues[1] to it.groupValues[2] }
            .toList()

    @Test fun `no plain space before high punctuation or inside guillemets in values-fr`() {
        assertTrue("found no values-fr strings files", files.any { it.path.endsWith("values-fr/strings_crisis.xml") })
        val bad = Regex(" [?!;:]|« | »")
        val hits = files.flatMap { f -> values(f).filter { bad.containsMatchIn(it.second) }.map { "${f.path}: ${it.first}" } }
        assertEquals(emptyList<String>(), hits)
    }

    @Test fun `the crisis headlines use a no-break space before the colon`() {
        val crisis = values(File("src/main/res/values-fr/strings_crisis.xml")).toMap()
        assertTrue(crisis.getValue("crisis_headline_ca").startsWith("9-8-8\\u00A0: Ligne d\\'aide"))
        assertTrue(crisis.getValue("crisis_headline_other").startsWith("Find A Helpline\\u00A0: du soutien"))
    }
}
