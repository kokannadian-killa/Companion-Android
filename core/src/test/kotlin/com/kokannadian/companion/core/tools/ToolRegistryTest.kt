package com.kokannadian.companion.core.tools

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {
    private class FakeTool(
        override val name: String,
        val boom: Boolean = false,
    ) : CompanionTool {
        override val description = "fake"
        override val parametersJsonSchema = """{"type":"object","properties":{}}"""

        override suspend fun invoke(argsJson: String): ToolResult = if (boom) error("kaboom") else ToolResult.success("did $name", argsJson)
    }

    @Test fun dispatchesByName() =
        runTest {
            val r = ToolRegistry(listOf(FakeTool("open_app")))
            val res = r.dispatch("open_app", "{}")
            assertTrue(res.ok)
            assertEquals("{}", res.data)
        }

    @Test fun unknownToolFailsGracefully() =
        runTest {
            assertFalse(ToolRegistry().dispatch("nope", "{}").ok)
        }

    @Test fun exceptionsBecomeFailures() =
        runTest {
            val res = ToolRegistry(listOf(FakeTool("x", boom = true))).dispatch("x", "{}")
            assertFalse(res.ok)
            assertTrue(res.message.contains("kaboom"))
        }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicates() {
        ToolRegistry(listOf(FakeTool("a"), FakeTool("a")))
    }

    @Test fun defaultsAreSafe() {
        assertFalse(FakeTool("a").requiresConfirmation)
        assertEquals(null, ToolResult.failure("x").needsPermission)
        assertEquals("p", ToolResult.permissionRequired("p", "m").needsPermission)
    }
}
