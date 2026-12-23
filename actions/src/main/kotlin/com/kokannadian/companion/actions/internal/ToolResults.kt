package com.kokannadian.companion.actions.internal

import com.kokannadian.companion.core.ToolResult
import org.json.JSONException
import org.json.JSONObject

/** Thrown while parsing tool args; turned into an `invalid_args` [ToolResult]. */
internal class InvalidArgsException(val userMessage: String, val detail: String = userMessage) : Exception(detail)

internal object Results {
    fun success(message: String, data: JSONObject) = ToolResult(ok = true, message = message, data = data.toString())

    fun error(code: String, message: String, detail: String? = null, extra: JSONObject.() -> Unit = {}): ToolResult {
        val data = JSONObject().put("error", code)
        if (detail != null) data.put("detail", detail)
        data.extra()
        return ToolResult(ok = false, message = message, data = data.toString())
    }

    fun invalidArgs(e: InvalidArgsException) = error("invalid_args", e.userMessage, e.detail)

    fun needsPermission(permission: String, message: String) = ToolResult(
        ok = false,
        message = message,
        data = JSONObject().put("error", "needs_permission").put("permission", permission).toString(),
        needsPermission = permission,
    )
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

internal fun JSONObject.optStringStrict(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val v = get(key)
    if (v !is String) throw InvalidArgsException("The \"$key\" value should be text.", "$key must be a string")
    return v
}

internal fun JSONObject.optIntStrict(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    val v = get(key)
    val d = when (v) {
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull()
        else -> null
    } ?: throw InvalidArgsException("The \"$key\" value should be a whole number.", "$key must be an integer")
    if (d != Math.floor(d) || d.isInfinite() || d > Int.MAX_VALUE || d < Int.MIN_VALUE) {
        throw InvalidArgsException("The \"$key\" value should be a whole number.", "$key must be an integer, got $v")
    }
    return d.toInt()
}

internal fun JSONObject.optBooleanStrict(key: String): Boolean? {
    if (!has(key) || isNull(key)) return null
    return when (val v = get(key)) {
        is Boolean -> v
        "true" -> true
        "false" -> false
        else -> throw InvalidArgsException("The \"$key\" value should be true or false.", "$key must be a boolean, got $v")
    }
}
