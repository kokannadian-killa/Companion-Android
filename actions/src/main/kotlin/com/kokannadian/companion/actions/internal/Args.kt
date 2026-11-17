package com.kokannadian.companion.actions.internal

import com.kokannadian.companion.core.tools.DisplayText
import com.kokannadian.companion.core.tools.ToolResult
import org.json.JSONException
import org.json.JSONObject

/**
 * Thrown while parsing tool args; becomes an `invalid_args` [ToolResult]. [userMessage] is short and user-facing (and
 * what the model gets); [display] is its optional localisable form for screens ([ToolResult.display]).
 */
internal class InvalidArgsException(
    val userMessage: String,
    val detail: String = userMessage,
    val display: DisplayText? = null,
) : Exception(detail)

/** Result builders. Every `data` payload is a JSON object; errors carry `{"error": code, "detail": ...}`. */
internal object Results {
    /** [display]: the screen form of [message] ([ToolResult.display]); never sent to the model. */
    fun success(
        message: String,
        data: JSONObject,
        display: DisplayText? = null,
    ) = ToolResult(ok = true, message = message, data = data.toString(), display = display)

    fun error(
        code: String,
        message: String,
        detail: String? = null,
        display: DisplayText? = null,
        extra: JSONObject.() -> Unit = {},
    ): ToolResult {
        val data = JSONObject().put("error", code)
        if (detail != null) data.put("detail", detail)
        data.extra()
        return ToolResult(ok = false, message = message, data = data.toString(), display = display)
    }

    fun invalidArgs(e: InvalidArgsException) = error("invalid_args", e.userMessage, e.detail, e.display)

    /** ok=false + [ToolResult.needsPermission]; nothing was changed on the device. [error] goes in `data.error`. */
    fun needsPermission(
        permission: String,
        message: String,
        error: String = "needs_permission",
        display: DisplayText? = null,
    ) = ToolResult(
        ok = false,
        message = message,
        data = JSONObject().put("error", error).put("permission", permission).toString(),
        needsPermission = permission,
        display = display,
    )
}

/** Quoted, single-line, shortened user text for approval cards: `"buy oat milk"`. */
internal fun quoteForCard(
    s: String,
    max: Int = 60,
): String = "\"" + cardText(s, max) + "\""

/** [quoteForCard] without the quotes: one line, shortened to [max] with "…" (screens add their own quote marks). */
internal fun cardText(
    s: String,
    max: Int = 60,
): String {
    val one = s.replace(Regex("\\s+"), " ").trim()
    return if (one.length > max) one.take(max - 1).trimEnd() + "…" else one
}

/** approvalSummary helper: [build] with parsed args, or [fallback] if the args don't parse. Never throws. */
internal inline fun summaryOr(
    fallback: String,
    build: () -> String,
): String =
    try {
        build()
    } catch (e: InvalidArgsException) {
        fallback
    } catch (e: RuntimeException) {
        fallback
    }

/** Parses argsJson; blank means `{}`. */
internal fun parseArgs(argsJson: String): JSONObject {
    if (argsJson.isBlank()) return JSONObject()
    return try {
        JSONObject(argsJson)
    } catch (e: JSONException) {
        throw InvalidArgsException("I couldn't understand those details.", "argsJson is not a JSON object: ${e.message}")
    }
}

/** First present, non-null key of [keys] (aliases, e.g. "text" / "message"). */
internal fun JSONObject.firstKey(vararg keys: String): String? = keys.firstOrNull { has(it) && !isNull(it) }

internal fun JSONObject.optStringStrict(vararg keys: String): String? {
    val key = firstKey(*keys) ?: return null
    return when (val v = get(key)) {
        is String -> v
        else -> throw InvalidArgsException("The \"$key\" value should be text.", "$key must be a string, got $v")
    }
}

/** Accepts JSON integers, integral doubles (7.0) and numeric strings ("7"); rejects 7.5. */
internal fun JSONObject.optLongStrict(vararg keys: String): Long? {
    val key = firstKey(*keys) ?: return null
    val v = get(key)
    val d =
        when (v) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull()
            else -> null
        } ?: throw InvalidArgsException("The \"$key\" value should be a whole number.", "$key must be an integer, got $v")
    if (d.isNaN() || d.isInfinite() || d != Math.floor(d) || d > Long.MAX_VALUE || d < Long.MIN_VALUE) {
        throw InvalidArgsException("The \"$key\" value should be a whole number.", "$key must be an integer, got $v")
    }
    return d.toLong()
}

internal fun JSONObject.optIntStrict(vararg keys: String): Int? =
    optLongStrict(*keys)?.let {
        if (it > Int.MAX_VALUE ||
            it < Int.MIN_VALUE
        ) {
            throw InvalidArgsException("That number is too big.", "${keys.first()} out of int range: $it")
        }
        it.toInt()
    }

internal fun JSONObject.optBooleanStrict(vararg keys: String): Boolean? {
    val key = firstKey(*keys) ?: return null
    return when (val v = get(key)) {
        is Boolean -> v
        "true" -> true
        "false" -> false
        else -> throw InvalidArgsException("The \"$key\" value should be true or false.", "$key must be a boolean, got $v")
    }
}

/** Trimmed, non-blank string or null; enforces [maxLength]. */
internal fun JSONObject.optText(
    maxLength: Int,
    vararg keys: String,
): String? {
    val s = optStringStrict(*keys)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (s.length >
        maxLength
    ) {
        throw InvalidArgsException("That's a bit long (max $maxLength characters).", "${keys.first()} longer than $maxLength")
    }
    return s
}
