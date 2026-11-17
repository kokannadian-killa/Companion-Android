package com.kokannadian.companion.chat.intent

import com.kokannadian.companion.chat.intent.ToolCallReconciler.Kind
import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.tools.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallReconcilerTest {
    @Test
    fun `no override when the parser has nothing`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-10-27T17:00"}""")
        val result = ToolCallReconciler.reconcile(model, parser = null)
        assertTrue(result.overrides.isEmpty())
        assertEquals(model, result.call)
        assertEquals(model.argsJson, result.call.argsJson)
    }

    @Test
    fun `fills missing repeat from the parser`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","at":"2023-10-25T09:00"}""")
        val parser =
            ToolCall(
                ToolNames.SET_REMINDER,
                """{"text":"water the plants","at":"2026-11-17T09:00","repeat":{"freq":"daily"}}""",
            )
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("""{"freq":"daily"}""", repeatJson(result.call))
        assertTrue(result.overrides.any { it.kind == Kind.FILL_REPEAT && it.field == "repeat" })
        // Date also disagrees, so that is recorded too.
        assertTrue(result.overrides.any { it.kind == Kind.DATE && it.field == "at" })
        assertEquals("2026-11-17", ToolCallReconciler.dateOf(atOf(result.call)))
        // Low-confidence: model text is kept even though the parser also has text.
        assertEquals("water the plants", textOf(result.call))
    }

    @Test
    fun `fills missing at from the parser`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"lock up"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"lock up","at":"2026-11-16T21:00"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("2026-11-16T21:00", atOf(result.call))
        assertEquals(listOf(Kind.FILL_AT), result.overrides.map { it.kind })
        assertEquals("at", result.overrides.single().field)
        assertNull(result.overrides.single().fromModel)
    }

    @Test
    fun `fills missing calendar start from the parser`() {
        val model = ToolCall(ToolNames.ADD_CALENDAR_EVENT, """{"title":"budget review"}""")
        val parser =
            ToolCall(ToolNames.ADD_CALENDAR_EVENT, """{"title":"budget review","start":"2026-11-20T15:00"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("2026-11-20T15:00", startOf(result.call))
        assertEquals(listOf(Kind.FILL_AT), result.overrides.map { it.kind })
        assertEquals("start", result.overrides.single().field)
    }

    @Test
    fun `fills missing alarm time from the parser`() {
        val model = ToolCall(ToolNames.SET_ALARM, """{"hour":6}""")
        val parser = ToolCall(ToolNames.SET_ALARM, """{"hour":6,"minute":30}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("""{"hour":6,"minute":30}""", result.call.argsJson)
        assertEquals(listOf(Kind.FILL_TIME), result.overrides.map { it.kind })
        assertEquals("minute", result.overrides.single().field)
    }

    @Test
    fun `fills missing in_minutes from the parser`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"stand up"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"stand up","in_minutes":5}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertTrue(result.call.argsJson.contains("\"in_minutes\":5"))
        assertEquals(listOf(Kind.FILL_TIME), result.overrides.map { it.kind })
        assertEquals("in_minutes", result.overrides.single().field)
    }

    @Test
    fun `tool disagreement uses the parser call`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"start the day","at":"2023-10-25T05:45"}""")
        val parser = ToolCall(ToolNames.SET_ALARM, """{"hour":5,"minute":45}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals(parser, result.call)
        assertEquals(listOf(Kind.TOOL), result.overrides.map { it.kind })
        assertEquals("name", result.overrides.single().field)
        assertEquals(ToolNames.SET_REMINDER, result.overrides.single().fromModel)
        assertEquals(ToolNames.SET_ALARM, result.overrides.single().fromParser)
    }

    @Test
    fun `calendar issued as a reminder uses the parser calendar call`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"concert at the library","at":"2026-10-31T19:00"}""")
        val parser =
            ToolCall(
                ToolNames.ADD_CALENDAR_EVENT,
                """{"title":"the concert","start":"2026-11-19T19:00","end":"2026-11-19T21:00","location":"the library"}""",
            )
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals(parser.name, result.call.name)
        assertEquals(parser.argsJson, result.call.argsJson)
        assertEquals(listOf(Kind.TOOL), result.overrides.map { it.kind })
    }

    @Test
    fun `date disagreement uses the parser date and drops a mismatched end`() {
        val model =
            ToolCall(
                ToolNames.ADD_CALENDAR_EVENT,
                """{"title":"budget review","start":"2023-11-08T15:00:00Z","end":"2023-11-08T16:00:00Z"}""",
            )
        val parser =
            ToolCall(ToolNames.ADD_CALENDAR_EVENT, """{"title":"budget review","start":"2026-11-20T15:00"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("2026-11-20T15:00", startOf(result.call))
        assertNull("must not keep the 2023 end or invent a new one", endOf(result.call))
        assertEquals(listOf(Kind.DATE), result.overrides.map { it.kind })
        assertEquals("start", result.overrides.single().field)
        assertEquals("budget review", titleOf(result.call))
    }

    @Test
    fun `date disagreement on a reminder uses the parser at`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"the dentist","at":"2026-10-27T17:00"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"the dentist","at":"2026-11-20T14:00"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("2026-11-20T14:00", atOf(result.call))
        assertEquals(listOf(Kind.DATE), result.overrides.map { it.kind })
    }

    @Test
    fun `duration unit disagreement uses the parser seconds`() {
        val model = ToolCall(ToolNames.START_TIMER, """{"seconds":25,"label":"tidy up"}""")
        val parser = ToolCall(ToolNames.START_TIMER, """{"seconds":1500,"label":"tidy up"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals(1500L, secondsOf(result.call))
        assertEquals("tidy up", labelOf(result.call))
        assertEquals(listOf(Kind.DURATION_UNIT), result.overrides.map { it.kind })
        assertEquals("seconds", result.overrides.single().field)
        assertEquals("25", result.overrides.single().fromModel)
        assertEquals("1500", result.overrides.single().fromParser)
    }

    @Test
    fun `no override on low-confidence free-text fields`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-11-20T14:00"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"the dentist","at":"2026-11-20T14:00"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertTrue("text is low-confidence for override", result.overrides.isEmpty())
        assertEquals("call mom", textOf(result.call))
        assertEquals("2026-11-20T14:00", atOf(result.call))
    }

    @Test
    fun `zero in_minutes does not block filling at from the parser`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","in_minutes":0}""")
        val parser =
            ToolCall(
                ToolNames.SET_REMINDER,
                """{"text":"water the plants","at":"2026-11-17T09:00","repeat":{"freq":"daily"}}""",
            )
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("2026-11-17T09:00", atOf(result.call))
        assertEquals("""{"freq":"daily"}""", repeatJson(result.call))
        assertTrue(!result.call.argsJson.contains("in_minutes"))
        assertTrue(result.overrides.any { it.kind == Kind.FILL_AT && it.field == "at" })
        assertTrue(result.overrides.any { it.kind == Kind.FILL_REPEAT })
    }

    @Test
    fun `string zero in_minutes is also treated as missing`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","in_minutes":"0"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","at":"2026-11-17T09:00"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertEquals("2026-11-17T09:00", atOf(result.call))
        assertTrue(!result.call.argsJson.contains("in_minutes"))
        assertEquals(listOf(Kind.FILL_AT), result.overrides.map { it.kind })
    }

    @Test
    fun `nonzero in_minutes is left alone and at is not filled`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","in_minutes":5}""")
        val parser =
            ToolCall(
                ToolNames.SET_REMINDER,
                """{"text":"water the plants","at":"2026-11-17T09:00","repeat":{"freq":"daily"}}""",
            )
        val result = ToolCallReconciler.reconcile(model, parser)
        assertTrue(result.call.argsJson.contains("\"in_minutes\":5"))
        assertTrue(!result.call.argsJson.contains("\"at\""))
        assertEquals("""{"freq":"daily"}""", repeatJson(result.call))
        assertTrue(result.overrides.none { it.kind == Kind.FILL_AT })
        assertTrue(result.overrides.any { it.kind == Kind.FILL_REPEAT })
    }

    @Test
    fun `zero in_minutes does not invent at when the parser has none`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants","in_minutes":0}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"water the plants"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertTrue(result.overrides.isEmpty())
        assertEquals("water the plants", textOf(result.call))
        assertTrue(!result.call.argsJson.contains("\"at\""))
        assertTrue(result.call.argsJson.contains("\"in_minutes\":0"))
    }

    @Test
    fun `no override of a time the model already set`() {
        val model = ToolCall(ToolNames.SET_ALARM, """{"hour":7,"minute":0}""")
        val parser = ToolCall(ToolNames.SET_ALARM, """{"hour":6,"minute":30}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertTrue("existing time is not in the disagreement set", result.overrides.isEmpty())
        assertEquals("""{"hour":7,"minute":0}""", result.call.argsJson)
    }

    @Test
    fun `no override of a date field the parser does not have`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"lock up","at":"2026-10-27T17:00"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"lock up","in_minutes":15}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertTrue(result.overrides.none { it.kind == Kind.DATE })
        assertEquals("2026-10-27T17:00", atOf(result.call))
        // in_minutes is not filled either: the model already has a time (`at`), and we do not invent a second one.
        assertTrue(!result.call.argsJson.contains("in_minutes"))
    }

    @Test
    fun `quoted parser title replaces the model text`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-11-20T14:00"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"the dentist","at":"2026-11-20T14:00"}""")
        val utterance = """this friday at 2, remind me about "the dentist""""
        val result = ToolCallReconciler.reconcile(model, parser, utterance)
        assertEquals("the dentist", textOf(result.call))
        assertEquals(listOf(Kind.TITLE), result.overrides.map { it.kind })
        assertEquals("text", result.overrides.single().field)
        assertEquals("\"call mom\"", result.overrides.single().fromModel)
        assertEquals("\"the dentist\"", result.overrides.single().fromParser)
        assertTrue(ToolCallReconciler.isExplicitTitle(utterance, "the dentist"))
    }

    @Test
    fun `to-verb parser title replaces the model text`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-11-20T14:00"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"see the dentist","at":"2026-11-20T14:00"}""")
        val utterance = "this friday at 2, remind me to see the dentist"
        val result = ToolCallReconciler.reconcile(model, parser, utterance)
        assertEquals("see the dentist", textOf(result.call))
        assertEquals(listOf(Kind.TITLE), result.overrides.map { it.kind })
        assertTrue(ToolCallReconciler.isExplicitTitle(utterance, "see the dentist"))
    }

    @Test
    fun `about-phrase parser title replaces the model text on R07`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-10-27T17:00"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"the dentist","at":"2026-11-20T14:00"}""")
        val utterance = "this friday at 2, just a heads up about the dentist"
        val result = ToolCallReconciler.reconcile(model, parser, utterance)
        assertEquals("the dentist", textOf(result.call))
        assertEquals("2026-11-20", ToolCallReconciler.dateOf(atOf(result.call)))
        assertTrue(result.overrides.any { it.kind == Kind.TITLE && it.field == "text" })
        assertTrue(result.overrides.any { it.kind == Kind.DATE })
        assertTrue(ToolCallReconciler.isExplicitTitle(utterance, "the dentist"))
    }

    @Test
    fun `no explicit title keeps the model text`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom","at":"2026-11-20T14:00"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"the dentist","at":"2026-11-20T14:00"}""")
        val utterance = "this friday at 2, don't let me forget the dentist"
        val result = ToolCallReconciler.reconcile(model, parser, utterance)
        assertEquals("call mom", textOf(result.call))
        assertTrue(result.overrides.none { it.kind == Kind.TITLE })
        assertTrue(result.overrides.isEmpty())
        assertTrue(!ToolCallReconciler.isExplicitTitle(utterance, "the dentist"))
    }

    @Test
    fun `to the dentist is not a to-verb title`() {
        val utterance = "give a heads up to the dentist this friday at 2"
        assertTrue(!ToolCallReconciler.isExplicitTitle(utterance, "the dentist"))
    }

    @Test
    fun `quoted calendar title replaces the model title`() {
        val model = ToolCall(ToolNames.ADD_CALENDAR_EVENT, """{"title":"call mom","start":"2026-11-17T14:30"}""")
        val parser = ToolCall(ToolNames.ADD_CALENDAR_EVENT, """{"title":"dentist visit","start":"2026-11-17T14:30"}""")
        val utterance = """add a calendar event Tuesday at 2:30 called "dentist visit""""
        val result = ToolCallReconciler.reconcile(model, parser, utterance)
        assertEquals("dentist visit", titleOf(result.call))
        assertEquals(listOf(Kind.TITLE), result.overrides.map { it.kind })
        assertEquals("title", result.overrides.single().field)
    }

    @Test
    fun `never invents a field neither source has`() {
        val model = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom"}""")
        val parser = ToolCall(ToolNames.SET_REMINDER, """{"text":"call mom"}""")
        val result = ToolCallReconciler.reconcile(model, parser)
        assertTrue(result.overrides.isEmpty())
        assertTrue(!result.call.argsJson.contains("repeat"))
        assertTrue(!result.call.argsJson.contains("\"at\""))
        assertTrue(!result.call.argsJson.contains("in_minutes"))
    }

    private fun atOf(call: ToolCall) = field(call, "at") as? String

    private fun startOf(call: ToolCall) = field(call, "start") as? String

    private fun endOf(call: ToolCall) = field(call, "end") as? String

    private fun textOf(call: ToolCall) = field(call, "text") as? String

    private fun titleOf(call: ToolCall) = field(call, "title") as? String

    private fun labelOf(call: ToolCall) = field(call, "label") as? String

    private fun secondsOf(call: ToolCall) = field(call, "seconds") as? Long

    private fun repeatJson(call: ToolCall) =
        field(call, "repeat")?.let {
            com.kokannadian.companion.chat.json.MiniJson
                .write(it)
        }

    private fun field(
        call: ToolCall,
        name: String,
    ): Any? =
        com.kokannadian.companion.chat.json.MiniJson
            .parseObject(call.argsJson)
            ?.get(name)
}
