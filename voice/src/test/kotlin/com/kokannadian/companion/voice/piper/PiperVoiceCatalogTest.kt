package com.kokannadian.companion.voice.piper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PiperVoiceCatalogTest {
    @Test fun offersOnlyTheCommercialPublicDomainVoices() {
        assertEquals(
            listOf("en_US-kristin-medium", "en_US-ljspeech-high", "en_GB-cori-high", "en_US-john-medium", "en_US-norman-medium"),
            PiperVoiceCatalog.offered().map { it.id },
        )
    }

    @Test fun skippedVoicesAreNeverOffered() {
        val offered = PiperVoiceCatalog.offered().map { it.id }.toSet()
        val skipped = PiperVoiceCatalog.reviewed.filter { it.licenseStatus != LicenseStatus.COMMERCIAL_OK }
        assertTrue(skipped.map { it.id }.containsAll(listOf("en_US-hfc_female-medium", "en_US-lessac-medium", "en_US-amy-medium")))
        // Male voices reviewed for the roster: non-commercial, lessac/ryan-derived or unclear base.
        assertTrue(
            skipped.map { it.id }.containsAll(
                listOf("en_US-ryan-medium", "en_US-bryce-medium", "en_US-joe-medium", "en_GB-northern_english_male-medium"),
            ),
        )
        skipped.forEach { assertTrue(it.id !in offered) }
    }

    @Test fun filterDropsNonCommercialUnclearUnpinnedAndIncompleteVoices() {
        val s = FakeServer()
        val ok = fakeVoice(s, "ok")
        val nc = fakeVoice(s, "nc").copy(licenseStatus = LicenseStatus.NON_COMMERCIAL)
        val unclear = fakeVoice(s, "unclear").copy(licenseStatus = LicenseStatus.UNCLEAR)
        val unpinned = fakeVoice(s, "unpinned").let { v -> v.copy(files = v.files.map { it.copy(sha256 = "abc") }) }
        val http = fakeVoice(s, "http").let { v -> v.copy(files = v.files.map { it.copy(url = it.url.replace("https", "http")) }) }
        val noTokens = fakeVoice(s, "notokens").let { v -> v.copy(files = v.files.filter { it.name == PiperVoice.MODEL_FILE }) }
        assertEquals(listOf("ok"), PiperVoiceCatalog.offered(listOf(ok, nc, unclear, unpinned, http, noTokens)).map { it.id })
    }

    @Test fun everyOfferedFileIsPinnedToAnImmutableRevision() {
        val rev = Regex("/(resolve|cmudict)/[0-9a-f]{40}/")
        (PiperVoiceCatalog.offered().flatMap { it.files } + PiperVoiceCatalog.DICTIONARY).forEach {
            assertTrue(it.url, it.isPinned)
            assertTrue(it.url, rev.containsMatchIn(it.url))
        }
        PiperVoiceCatalog.offered().forEach { v ->
            assertTrue(v.license.contains("Public domain"))
            assertTrue(v.licenseSources.isNotEmpty())
            assertTrue(v.files.none { it.url.contains("espeak") })
        }
    }
}
