package com.kokannadian.companion.chat.report

import com.kokannadian.companion.chat.json.MiniJson

/** Why the user reported a reply (docs/REPORTING.md §5.2). [label] is the English text used in the emailed copy. */
enum class ReportCategory(
    val label: String,
) {
    SEXUAL("Sexual or not PG-13"),
    HATEFUL("Hurtful, hateful or harassing"),
    HARMFUL("Unsafe or harmful advice"),
    MANIPULATIVE("Pushy or manipulative"),
    INACCURATE("Wrong or made-up information"),
    OTHER("Something else"),
    ;

    /** "Something else" needs a note to be useful. */
    val requiresNote: Boolean get() = this == OTHER
}

/**
 * One saved report (docs/REPORTING.md §3). Stored only on the device. [sentAtMillis] is when the user launched the
 * email intent; we can't know whether they actually pressed Send, so the UI says "Opened in email", never "Sent".
 * A general report from Settings (not tied to a message) has an empty [replyText].
 */
data class ChatReport(
    val id: String,
    val createdAtMillis: Long,
    val category: ReportCategory,
    val note: String?,
    val replyText: String,
    val promptText: String?,
    val verdict: String?,
    val modelId: String,
    val appVersion: String,
    val sentAtMillis: Long? = null,
) {
    val isGeneral: Boolean get() = replyText.isEmpty()

    fun toJson(): String =
        MiniJson.obj(
            "id" to id,
            "createdAtMillis" to createdAtMillis,
            "category" to category.name,
            "note" to note,
            "replyText" to replyText,
            "promptText" to promptText,
            "verdict" to verdict,
            "modelId" to modelId,
            "appVersion" to appVersion,
            "sentAtMillis" to sentAtMillis,
        )

    companion object {
        const val MAX_NOTE_CHARS = 500

        /** Null if [json] isn't a readable report (a damaged file is skipped, never deleted). */
        fun fromJson(json: String): ChatReport? {
            val o = MiniJson.parseObject(json) ?: return null
            return runCatching {
                ChatReport(
                    id = o["id"] as String,
                    createdAtMillis = (o["createdAtMillis"] as Number).toLong(),
                    category = ReportCategory.valueOf(o["category"] as String),
                    note = o["note"] as String?,
                    replyText = o["replyText"] as String,
                    promptText = o["promptText"] as String?,
                    verdict = o["verdict"] as String?,
                    modelId = o["modelId"] as String,
                    appVersion = o["appVersion"] as String,
                    sentAtMillis = (o["sentAtMillis"] as Number?)?.toLong(),
                )
            }.getOrNull()
        }
    }
}

/**
 * What ChatController remembers about each AI reply so it can be reported (docs/REPORTING.md §3): the user's message
 * right before it, the safety verdict, and where the text came from ([modelId]: the LLM's id, or
 * [MODEL_PERSONA]/[MODEL_INTENT] when no model wrote it). Held in memory only.
 */
data class ReplyContext(
    val promptText: String?,
    val verdict: String?,
    val modelId: String,
) {
    companion object {
        const val MODEL_PERSONA = "persona"
        const val MODEL_INTENT = "intent"
    }
}
