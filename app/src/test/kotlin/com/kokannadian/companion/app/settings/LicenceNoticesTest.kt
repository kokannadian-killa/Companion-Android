package com.kokannadian.companion.app.settings

import com.kokannadian.companion.BuildConfig
import com.kokannadian.companion.chat.llm.ModelCatalog
import com.kokannadian.companion.voice.piper.PiperVoiceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** The Licences screen must list every third-party component the app ships or downloads. */
class LicenceNoticesTest {
    private val assets = File("src/main/assets")
    private val notices = File(assets, LicenceNotices.INDEX_ASSET).reader().use(LicenceNotices::parse)

    private fun missing(coordinates: Collection<String>) = coordinates.filter { c -> notices.none { it.covers(c) } }

    @Test fun everyReleaseRuntimeDependencyHasANotice() {
        val path = System.getProperty("companion.runtimeArtifacts") ?: error("run via Gradle (writeRuntimeArtifacts)")
        val modules = File(path).readLines().filter(String::isNotBlank)
        assertTrue("runtime classpath looks empty: $path", modules.size > 20)
        assertEquals("Add rows to assets/licences/index.tsv for:", emptyList<String>(), missing(modules))
    }

    /** Release unit tests only: the notices generated from Google's third_party_licenses files (see build.gradle.kts). */
    @Test fun googleLibraryNoticesAreGeneratedForBillingBuildsOnly() {
        val path = System.getProperty("companion.bundledNotices")
        assumeTrue("generated for play release builds only", path != null)
        val root = File(path!!)
        val index = File(root, LicenceNotices.BUNDLED_INDEX_ASSET)
        val bundled = if (index.isFile) index.reader().use(LicenceNotices::parse) else emptyList()
        if (!BuildConfig.PLAY_BILLING) {
            assertEquals("no Google library carries notices without -PplayBilling=true", emptyList<LicenceNotice>(), bundled)
            return
        }
        val shipped = File(System.getProperty("companion.runtimeArtifacts")!!).readLines().toSet()
        listOf("com.android.billingclient:billing", "com.google.android.gms:play-services-basement").forEach { lib ->
            assertTrue("$lib notices", bundled.any { it.covers(lib) })
        }
        bundled.forEach { n ->
            assertTrue("${n.id}: not a shipped library", n.covers.single() in shipped)
            assertTrue(n.id, n.sourceUrl.startsWith("https://maven.google.com/") && n.texts.isNotEmpty())
            n.texts.forEach { assertTrue("${n.id}: $it", File(root, "${LicenceNotices.BUNDLED_TEXTS_DIR}/$it").length() > 20) }
        }
        val billing = bundled.single { it.covers("com.android.billingclient:billing") }
        assertTrue("Billing carries 65 notices in 9.1.0; fewer means extraction broke", billing.texts.size >= 60)
    }

    @Test fun everyNonTestCatalogLibraryHasANotice() {
        val toml = File("../gradle/libs.versions.toml").readText()
        val libraries = toml.substringAfter("[libraries]").substringBefore("[plugins]")
        val modules =
            Regex("""module\s*=\s*"([^"]+)"""")
                .findAll(libraries)
                .map { it.groupValues[1] }
                .filterNot { it.startsWith("junit:") || it.startsWith("androidx.test") || it.startsWith("org.json:") }
                .filterNot { it.startsWith("org.robolectric:") } // testImplementation only (app, actions), never shipped
                .filterNot { it.endsWith("-test") || it.endsWith(":ui-tooling") } // test-only / debug-only
                .toList()
        assertTrue(modules.contains("com.k2fsa.sherpa.onnx:sherpa-onnx-static-link-onnxruntime"))
        assertEquals(emptyList<String>(), missing(modules))
    }

    @Test fun downloadedModelsVoicesAndDataHaveNotices() {
        val ids =
            ModelCatalog.all.map { "model:${it.id}" } +
                PiperVoiceCatalog.offered().map { "voice:${it.id}" } +
                "data:cmudict"
        assertEquals(emptyList<String>(), missing(ids))
    }

    @Test fun nativeLibrariesLinkedIntoSherpaOnnxAreListed() {
        val native =
            listOf("onnxruntime", "eigen", "eigen-onnxruntime", "kaldi-native-fbank", "kaldi-decoder", "openfst", "simple-sentencepiece")
                .plus(listOf("nlohmann-json", "utf8proc", "hclust-cpp", "libsherpa-onnx-jni.so", "llama.cpp"))
                .plus(listOf("libc++_shared.so", "libomp.so")) // NDK runtimes that libcompanion_llama.so needs (readelf NEEDED)
                .map { "native:$it" }
        assertEquals(emptyList<String>(), missing(native))
        val eigen = notices.single { it.id == "eigen" }
        assertEquals("MPL-2.0", eigen.licence)
        assertTrue("MPL-2.0.txt" in eigen.texts)
    }

    @Test fun weakCopyleftRowsSayWhereTheSourceIsWhichVersionAndWhetherModified() {
        val weak = notices.filter { WEAK_COPYLEFT.containsMatchIn(it.licence) }
        assertTrue(weak.map { it.id }.containsAll(listOf("eigen", "eigen-onnxruntime")))
        weak.forEach { n ->
            assertTrue("${n.id}: version needs an exact tag or 40-hex commit", EXACT_VERSION.containsMatchIn(n.version))
            assertTrue(
                "${n.id}: source must be the upstream https URL",
                n.sourceUrl.startsWith("https://") && n.sourceUrl.count { it == '/' } >= 4,
            )
            assertTrue("${n.id}: must say whether it is modified", Regex("(?i)unmodified|not modified").containsMatchIn(n.usedFor))
            val texts = n.texts.map { File(assets, "${LicenceNotices.TEXTS_DIR}/$it").readText() }
            assertTrue("${n.id}: full licence text must be bundled", texts.any { it.length > 10_000 && it.contains(n.licence.take(3)) })
            val commit = Regex("[0-9a-f]{40}").find(n.version)?.value
            if (commit !=
                null
            ) {
                assertTrue("${n.id}: a bundled text must give the source for $commit", texts.any { commit in it && n.sourceUrl in it })
            }
        }
    }

    @Test fun cmudictHasItsOwnBsdRowWithBundledText() {
        val n = notices.single { it.covers("data:cmudict") }
        assertEquals("cmudict", n.id)
        assertTrue(n.licence.startsWith("BSD"))
        assertTrue(File(assets, "${LicenceNotices.TEXTS_DIR}/${n.texts.single()}").readText().contains("Carnegie Mellon University"))
    }

    @Test fun everyTextIsBundledAndEveryBundledTextIsUsed() {
        val dir = File(assets, LicenceNotices.TEXTS_DIR)
        val referenced = notices.flatMap { it.texts }.toSet()
        referenced.forEach { name ->
            val f = File(dir, name)
            assertTrue("missing licence text $name", f.isFile && f.length() > 100)
        }
        assertEquals(dir.list()!!.toSet(), referenced)
        assertTrue(File(dir, "Apache-2.0.txt").readText().contains("Apache License"))
        assertTrue(File(dir, "MPL-2.0.txt").readText().contains("Mozilla Public License Version 2.0"))
    }

    @Test fun rowsAreWellFormedAndUnique() {
        assertEquals(notices.size, notices.map { it.id }.toSet().size)
        notices.forEach {
            assertTrue(it.id, it.name.isNotBlank() && it.licence.isNotBlank() && it.texts.isNotEmpty() && it.covers.isNotEmpty())
            assertTrue(it.id, it.sourceUrl.startsWith("https://"))
        }
        assertTrue(notices.any { it.licence == "Public domain" && it.covers("voice:en_GB-cori-high") })
    }

    @Test fun wildcardMatching() {
        val n = notices.single { it.id == "compose" }
        assertTrue(n.covers("androidx.compose.ui:ui-text"))
        assertTrue(!n.covers("androidx.core:core"))
    }

    private companion object {
        val WEAK_COPYLEFT = Regex("MPL|LGPL|EPL|CDDL|EUPL|CPL-")
        val EXACT_VERSION = Regex("""\b[0-9a-f]{40}\b|\b\d+\.\d+(\.\d+)?\b""")
    }
}
