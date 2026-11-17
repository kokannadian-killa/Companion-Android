package com.kokannadian.companion.chat.intent

import com.kokannadian.companion.chat.json.MiniJson
import com.kokannadian.companion.core.llm.ToolCall
import com.kokannadian.companion.core.tools.ToolNames

/**
 * Pure comparison of a model-emitted [ToolCall] and a [com.kokannadian.companion.core.intent.FallbackIntentParser]
 * proposal for the same user utterance. It never invents a call when both sources are missing, and it
 * never invents a field neither source has.
 *
 * Confidence rule (conservative, because the parser does not expose a score):
 * - The parser is consulted only when it returned a non-null [ToolCall]. A null proposal means no
 *   override at all: the model's call is kept byte-for-byte.
 * - A field is **confident** only when it is actually present in that proposal (non-null, and for
 *   strings non-blank). The tool name is confident whenever the proposal exists.
 * - Confident values are applied only for the cases Lead scoped: filling missing `repeat` / `at`
 *   (including calendar `start`) / time (`hour`, `minute`, `in_minutes`), and replacing a
 *   disagreement on **tool**, **date**, or **duration unit**. A model `in_minutes` of zero or an
 *   empty duration is treated as missing, so it does not block filling `at` from the parser
 *   (Rowan R13). A nonzero `in_minutes` still counts as a time source and is left alone.
 * - Free-text (`text`, `title`) may be replaced (or filled if the model omitted it) only when the
 *   parser value is an **explicit title** in the same utterance: quoted text, a `to <verb> ...`
 *   phrase, or an `about` / `regarding` phrase (the last is how the parser extracts R07,
 *   "heads up about the dentist"). Other free-text and a time already present on the model call
 *   stay as the model wrote them. With no utterance, free-text is never overridden.
 * - When the tools disagree, the parser's whole call is used (the schemas do not merge cleanly).
 *   Missing fields on that call stay missing; the model's args are not copied across.
 */
object ToolCallReconciler {
    enum class Kind {
        FILL_REPEAT,
        FILL_AT,
        FILL_TIME,
        TOOL,
        DATE,
        DURATION_UNIT,
        TITLE,
    }

    data class Override(
        val kind: Kind,
        val field: String,
        val fromModel: String?,
        val fromParser: String?,
    )

    data class Result(
        val call: ToolCall,
        val overrides: List<Override>,
    )

    fun reconcile(
        model: ToolCall,
        parser: ToolCall?,
        utterance: String? = null,
    ): Result {
        if (parser == null) return Result(model, emptyList())
        if (parser.name != model.name) {
            return Result(
                parser,
                listOf(Override(Kind.TOOL, "name", model.name, parser.name)),
            )
        }
        val modelArgs = MiniJson.parseObject(model.argsJson) ?: emptyMap()
        val parserArgs = MiniJson.parseObject(parser.argsJson) ?: emptyMap()
        val out = LinkedHashMap<String, Any?>(modelArgs)
        val overrides = mutableListOf<Override>()

        fillMissing(out, modelArgs, parserArgs, "repeat", Kind.FILL_REPEAT, overrides)
        when (model.name) {
            ToolNames.SET_REMINDER -> {
                // One time source only. A zero or empty in_minutes is missing, so it must not block `at`.
                if (!present(modelArgs, "at") && !presentDuration(modelArgs, "in_minutes")) {
                    fillMissing(out, modelArgs, parserArgs, "at", Kind.FILL_AT, overrides)
                    if (!present(out, "at")) {
                        fillDuration(out, modelArgs, parserArgs, overrides)
                    }
                    // Don't leave a zero in_minutes beside a filled at.
                    if (present(out, "at") && isZeroDuration(out["in_minutes"])) {
                        out.remove("in_minutes")
                    }
                }
            }
            ToolNames.ADD_CALENDAR_EVENT -> fillMissing(out, modelArgs, parserArgs, "start", Kind.FILL_AT, overrides)
        }
        for (field in listOf("hour", "minute")) {
            fillMissing(out, modelArgs, parserArgs, field, Kind.FILL_TIME, overrides)
        }

        val dateField = dateFieldOf(model.name)
        if (dateField != null && datesDisagree(modelArgs, parserArgs, dateField) && present(parserArgs, dateField)) {
            val fromModel = render(modelArgs[dateField])
            out[dateField] = parserArgs[dateField]
            if (dateField == "start") {
                if (present(parserArgs, "end")) {
                    out["end"] = parserArgs["end"]
                } else if (present(modelArgs, "end") && dateOf(modelArgs["end"]) != dateOf(parserArgs["start"])) {
                    // Don't keep an end on a different day than the corrected start; don't invent a new end.
                    out.remove("end")
                }
            }
            overrides += Override(Kind.DATE, dateField, fromModel, render(parserArgs[dateField]))
        }

        if (durationDisagrees(modelArgs, parserArgs) && present(parserArgs, "seconds")) {
            overrides +=
                Override(
                    Kind.DURATION_UNIT,
                    "seconds",
                    render(modelArgs["seconds"]),
                    render(parserArgs["seconds"]),
                )
            out["seconds"] = parserArgs["seconds"]
        }

        if (!utterance.isNullOrBlank()) {
            applyExplicitTitle(out, modelArgs, parserArgs, model.name, utterance, overrides)
        }

        val json = MiniJson.write(out)
        val call = if (json == model.argsJson && overrides.isEmpty()) model else ToolCall(model.name, json)
        return Result(call, overrides)
    }

    private fun fillMissing(
        out: MutableMap<String, Any?>,
        modelArgs: Map<String, Any?>,
        parserArgs: Map<String, Any?>,
        field: String,
        kind: Kind,
        overrides: MutableList<Override>,
    ) {
        if (present(modelArgs, field) || !present(parserArgs, field)) return
        out[field] = parserArgs[field]
        overrides += Override(kind, field, null, render(parserArgs[field]))
    }

    private fun applyExplicitTitle(
        out: MutableMap<String, Any?>,
        modelArgs: Map<String, Any?>,
        parserArgs: Map<String, Any?>,
        tool: String,
        utterance: String,
        overrides: MutableList<Override>,
    ) {
        val field =
            when (tool) {
                ToolNames.SET_REMINDER -> "text"
                ToolNames.ADD_CALENDAR_EVENT -> "title"
                else -> return
            }
        if (!present(parserArgs, field)) return
        val parserVal = parserArgs[field]?.toString() ?: return
        if (!isExplicitTitle(utterance, parserVal)) return
        if (present(modelArgs, field) && normalizeTitle(modelArgs[field]?.toString()) == normalizeTitle(parserVal)) {
            return
        }
        val fromModel = if (present(modelArgs, field)) render(modelArgs[field]) else null
        out[field] = parserArgs[field]
        overrides += Override(Kind.TITLE, field, fromModel, render(parserArgs[field]))
    }

    /**
     * True when [parserValue] appears in [utterance] as quoted text, as a `to <verb> ...` phrase,
     * or after `about` / `regarding`. Conservative: a bare leftover noun phrase is not enough.
     */
    internal fun isExplicitTitle(
        utterance: String,
        parserValue: String,
    ): Boolean {
        val needle = normalizeTitle(parserValue) ?: return false
        if (quotedTitle(utterance, needle)) return true
        return titledByCue(utterance, needle)
    }

    internal fun normalizeTitle(value: String?): String? {
        if (value == null) return null
        val trimmed =
            value
                .trim()
                .trim('"', '\'', '\u201c', '\u201d', '\u2018', '\u2019')
                .replace(WHITESPACE, " ")
                .trim()
        if (trimmed.isEmpty()) return null
        return trimmed.lowercase()
    }

    private fun quotedTitle(
        utterance: String,
        needle: String,
    ): Boolean = QUOTED_SPAN.findAll(utterance).any { normalizeTitle(it.groupValues[1]) == needle }

    private fun titledByCue(
        utterance: String,
        needle: String,
    ): Boolean {
        for (match in TITLE_CUE.findAll(utterance)) {
            val cue = match.groupValues[1].lowercase()
            val span = titleSpan(utterance.substring(match.range.last + 1), needle) ?: continue
            if (cue == "to" && !startsWithVerb(span)) continue
            return true
        }
        return false
    }

    private fun titleSpan(
        after: String,
        needle: String,
    ): String? {
        val trimmed =
            after
                .trimStart()
                .trimStart('"', '\'', '\u201c', '\u201d', '\u2018', '\u2019')
        if (trimmed.isEmpty()) return null
        val words = trimmed.split(WHITESPACE)
        val acc = StringBuilder()
        for (word in words) {
            val cleaned = word.trimEnd(',', ';', ':', '.', '!', '?', '"', '\'', '\u201c', '\u201d', '\u2018', '\u2019')
            if (cleaned.isEmpty()) continue
            if (acc.isNotEmpty()) acc.append(' ')
            acc.append(cleaned)
            val soFar = normalizeTitle(acc.toString()) ?: continue
            if (soFar == needle) return acc.toString()
            if (soFar.length > needle.length) return null
        }
        return null
    }

    private fun startsWithVerb(span: String): Boolean {
        val first =
            span
                .trim()
                .split(WHITESPACE)
                .firstOrNull()
                ?.trimEnd(',', '.', '!', '?')
                ?.lowercase()
                ?: return false
        return first.any { it.isLetter() } && first !in NOT_VERB
    }

    private fun dateFieldOf(tool: String): String? =
        when (tool) {
            ToolNames.SET_REMINDER -> "at"
            ToolNames.ADD_CALENDAR_EVENT -> "start"
            else -> null
        }

    private fun datesDisagree(
        modelArgs: Map<String, Any?>,
        parserArgs: Map<String, Any?>,
        field: String,
    ): Boolean {
        val modelDate = dateOf(modelArgs[field]) ?: return false
        val parserDate = dateOf(parserArgs[field]) ?: return false
        return modelDate != parserDate
    }

    private fun durationDisagrees(
        modelArgs: Map<String, Any?>,
        parserArgs: Map<String, Any?>,
    ): Boolean {
        val modelSecs = number(modelArgs["seconds"]) ?: return false
        val parserSecs = number(parserArgs["seconds"]) ?: return false
        return modelSecs != parserSecs
    }

    private fun fillDuration(
        out: MutableMap<String, Any?>,
        modelArgs: Map<String, Any?>,
        parserArgs: Map<String, Any?>,
        overrides: MutableList<Override>,
    ) {
        if (!presentDuration(parserArgs, "in_minutes")) return
        if (presentDuration(modelArgs, "in_minutes")) return
        val fromModel = if (present(modelArgs, "in_minutes")) render(modelArgs["in_minutes"]) else null
        out["in_minutes"] = parserArgs["in_minutes"]
        overrides += Override(Kind.FILL_TIME, "in_minutes", fromModel, render(parserArgs["in_minutes"]))
    }

    /**
     * True when [field] holds a usable duration. Zero or a blank value is missing (Rowan R13).
     * [hour]/[minute] 0 stays present: midnight is a real time, not an empty duration.
     */
    internal fun presentDuration(
        args: Map<String, Any?>,
        field: String,
    ): Boolean = present(args, field) && !isZeroDuration(args[field])

    internal fun isZeroDuration(value: Any?): Boolean {
        if (value == null) return false
        if (value is String && value.isBlank()) return true
        val n = number(value) ?: return false
        return n == 0L
    }

    internal fun present(
        args: Map<String, Any?>,
        field: String,
    ): Boolean {
        val v = args[field] ?: return false
        if (v is String && v.isBlank()) return false
        return true
    }

    internal fun dateOf(value: Any?): String? {
        if (value == null) return null
        return DATE.find(value.toString())?.value
    }

    private fun number(value: Any?): Long? =
        when (value) {
            is Long -> value
            is Int -> value.toLong()
            is Short -> value.toLong()
            is Byte -> value.toLong()
            is Double -> if (value.isFinite() && value == kotlin.math.floor(value)) value.toLong() else null
            is Float -> if (value.isFinite() && value == kotlin.math.floor(value)) value.toLong() else null
            is String -> value.toLongOrNull()
            else -> null
        }

    internal fun render(value: Any?): String? = value?.let { MiniJson.write(it) }

    private val DATE = Regex("\\d{4}-\\d{2}-\\d{2}")
    private val WHITESPACE = Regex("\\s+")
    private val QUOTED_SPAN =
        Regex("[\"'\\u201c\\u201d\\u2018\\u2019]([^\"'\\u201c\\u201d\\u2018\\u2019]+)[\"'\\u201c\\u201d\\u2018\\u2019]")
    private val TITLE_CUE = Regex("(?:^|[^A-Za-z0-9_])(to|about|regarding)\\s+", RegexOption.IGNORE_CASE)
    private val NOT_VERB =
        setOf(
            "the",
            "a",
            "an",
            "my",
            "our",
            "his",
            "her",
            "their",
            "this",
            "that",
            "these",
            "those",
            "me",
            "you",
            "us",
            "him",
            "them",
            "it",
            "today",
            "tomorrow",
            "tonight",
            "morning",
            "afternoon",
            "evening",
            "night",
            "monday",
            "tuesday",
            "wednesday",
            "thursday",
            "friday",
            "saturday",
            "sunday",
            "bed",
            "school",
            "work",
            "home",
            "please",
        )
}
