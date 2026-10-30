package com.kokannadian.companion.chat.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** docs/REPORTING.md §5.2 / §9: Save is disabled until a reason is chosen; OTHER (and a general report) need a note. */
class ReportFormTest {
    private val ctx = ReplyContext("my message", "Allow", "echo")
    private val form = ReportForm(replyText = "reply", promptText = "my message")

    @Test fun saveDisabledUntilAReasonIsChosen() {
        assertFalse(form.canSave)
        assertNull(form.toReport("id", 1, ctx, "v"))
        assertTrue(form.copy(category = ReportCategory.HATEFUL).canSave)
    }

    @Test fun somethingElseNeedsANote() {
        val other = form.copy(category = ReportCategory.OTHER)
        assertFalse(other.canSave)
        assertFalse(other.withNote("   ").canSave)
        assertTrue(other.withNote("weird").canSave)
    }

    @Test fun generalReportNeedsANote() {
        val general = ReportForm(replyText = "", promptText = null, category = ReportCategory.HARMFUL)
        assertTrue(general.noteRequired)
        assertFalse(general.canSave)
        assertTrue(general.withNote("the app said X").canSave)
    }

    @Test fun defaultsAndNoteCap() {
        assertTrue(form.includePrompt) // ticked by default
        assertFalse(form.hideReply) // unticked by default
        assertEquals(500, form.withNote("x".repeat(600)).note.length)
    }

    @Test fun promptIncludedByDefaultAndDroppedWhenUnticked() {
        val f = form.copy(category = ReportCategory.INACCURATE).withNote(" hm ")
        val r = f.toReport("id", 5, ctx, "0.0.1")!!
        assertEquals("my message", r.promptText)
        assertEquals("hm", r.note)
        assertEquals("reply", r.replyText)
        assertEquals("Allow", r.verdict)
        assertEquals("echo", r.modelId)
        assertNull(f.copy(includePrompt = false).toReport("id", 5, ctx, "0.0.1")!!.promptText)
    }
}
