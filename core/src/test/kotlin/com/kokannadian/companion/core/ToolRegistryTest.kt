package com.kokannadian.companion.core

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {
    private class Echo(override val name: String) : CompanionTool {
        override val description = "echo"
        override val parametersJsonSchema = """{"type":"object"}"""
        override suspend fun invoke(argsJson: String) = ToolResult(true, "echo $argsJson")
    }

    private object Boom : CompanionTool {
        override val name = "boom"
        override val description = "throws"
        override val parametersJsonSchema = "{}"
        override suspend fun invoke(argsJson: String): ToolResult = error("kaboom \"quoted\"")
    }

    @Test fun listsInRegistrationOrder() {
        val r = ToolRegistry().register(Echo("b")).register(Echo("a"))
        assertEquals(listOf("b", "a"), r.list().map { it.name })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicates() { ToolRegistry().register(Echo("a")).register(Echo("a")) }

    @Test fun dispatchesByName() = runTest {
        val res = ToolRegistry().register(Echo("a")).invoke("a", "{}")
        assertTrue(res.ok); assertEquals("echo {}", res.message)
    }

    @Test fun unknownTool() = runTest {
        val res = ToolRegistry().invoke("nope", "{}")
        assertFalse(res.ok); assertTrue(res.data!!.contains("unknown_tool"))
    }

    @Test fun exceptionsBecomeInternalError() = runTest {
        val res = ToolRegistry().register(Boom).invoke("boom", "{}")
        assertFalse(res.ok); assertTrue(res.data!!.contains("\"internal\"")); assertTrue(res.data!!.contains("\\\"quoted\\\""))
    }

    @Test fun defaultRequiresConfirmationIsFalse() { assertFalse(Echo("a").requiresConfirmation) }
}
