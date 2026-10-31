package com.kokannadian.companion.chat

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA item 3 (2026-10-30): the persona tests read chat/src/main/assets, so the :chat test task must declare it as an
 * input, or a build-cache hit can replay a pass from before an asset changed.
 */
class TestInputsDeclaredTest {
    @Test fun `chat assets are a declared input of the chat unit tests`() {
        val gradle = File("build.gradle.kts").readText()
        val block = gradle.substringAfter("fileTree(rootDir) {")
        assertTrue(block.substringBefore(".withPropertyName(\"repoFilesReadByTests\")").contains("\"chat/src/main/assets/**\""))
        assertTrue("the persona prompts the tests read are there", File("src/main/assets/persona").isDirectory)
    }
}
