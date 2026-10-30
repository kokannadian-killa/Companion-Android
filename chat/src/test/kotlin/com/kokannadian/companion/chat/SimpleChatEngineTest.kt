package com.kokannadian.companion.chat

import com.kokannadian.companion.core.tools.ToolRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleChatEngineTest {
    @Test fun echoesUserText() =
        runTest {
            val engine = SimpleChatEngine(EchoLlmBackend(), ToolRegistry())
            assertTrue(engine.send("hi").contains("hi"))
            assertTrue(engine.history.size == 3)
        }
}
