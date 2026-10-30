package com.kokannadian.companion.app.settings

import com.kokannadian.companion.chat.llm.ModelCatalog
import com.kokannadian.companion.voice.piper.PiperVoiceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test fun everyNonTestCatalogLibraryHasANotice() {
        val toml = File("../gradle/libs.versions.toml").readText()
        val libraries = toml.substringAfter("[libraries]").substringBefore("[plugins]")
        val modules =
            Regex("""module\s*=\s*"([^"]+)"""")
                .findAll(libraries)
                .map { it.groupValues[1] }
                .filterNot { it.startsWith("junit:") || it.startsWith("androidx.test") || it.startsWith("org.json:") }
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
            listOf("onnxruntime", "eigen", "kaldi-native-fbank", "kaldi-decoder", "openfst", "simple-sentencepiece")
                .plus(listOf("nlohmann-json", "utf8proc", "hclust-cpp", "libsherpa-onnx-jni.so", "llama.cpp"))
                .map { "native:$it" }
        assertEquals(emptyList<String>(), missing(native))
        val eigen = notices.single { it.id == "eigen" }
        assertEquals("MPL-2.0", eigen.licence)
        assertTrue("MPL-2.0.txt" in eigen.texts)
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
}
