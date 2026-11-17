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
 *   disagreement on **tool**, **date**, or **duration unit**.
 * - Free-text and other fields (`text`, `title`, `label`, `location`, `description`, and a time
 *   that is already present on the model call) are treated as low-confidence for override, even if
 *   the parser also has a value. Those stay as the model wrote them.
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
                // One time source only: don't add `at` or `in_minutes` if the model already has either.
                if (!present(modelArgs, "at") && !present(modelArgs, "in_minutes")) {
                    fillMissing(out, modelArgs, parserArgs, "at", Kind.FILL_AT, overrides)
                    fillMissing(out, modelArgs, parserArgs, "in_minutes", Kind.FILL_TIME, overrides)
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
}
