package com.kokannadian.companion.chat.m2

import com.kokannadian.companion.chat.json.MiniJson
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The M2 natural-language tool-accuracy fixture (`m2/tool-accuracy.json`).
 *
 * Forty-five PG-13 utterances covering one-off and repeating reminders, alarms, timers, calendar
 * events, note add/delete and open_app. Each row has the expected [ToolNames] value and args in
 * the real tool schema. Utterances are written the way people talk (no fixed IntentParser trigger
 * phrases); a few include relative times or typos.
 *
 * How args are compared is documented on [ToolAccuracyScorer] and in the fixture's `scoring` field.
 */
object ToolAccuracyCases {
    const val RESOURCE = "/m2/tool-accuracy.json"

    /** Fresh 40-utterance holdout; opt in with companion.m2.fixture=fresh-holdout. */
    const val FRESH_HOLDOUT_RESOURCE = "/m2/fresh-holdout.json"

    /** Second fresh 40-utterance holdout; opt in with companion.m2.fixture=fresh-holdout-2. */
    const val FRESH_HOLDOUT_2_RESOURCE = "/m2/fresh-holdout-2.json"

    const val NO_TOOL = "none"

    /** Eval clock used to explain resolved times and to pin [com.kokannadian.companion.chat.intent.IntentParser]. */
    val ZONE: ZoneId = ZoneId.of("America/Regina")
    val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 16, 12, 0)

    data class Case(
        val id: String,
        val category: String,
        val utterance: String,
        val expectedTool: String,
        val expectedArgs: Map<String, Any?>,
        val secondaryTool: String? = null,
        val secondaryArgs: Map<String, Any?> = emptyMap(),
        val notes: String? = null,
    )

    val all: List<Case> by lazy { load() }

    val freshHoldout: List<Case> by lazy { load(FRESH_HOLDOUT_RESOURCE, allowNoTool = true) }

    val freshHoldout2: List<Case> by lazy { load(FRESH_HOLDOUT_2_RESOURCE, allowNoTool = true) }

    val scoring: String by lazy { scoringText }

    private lateinit var scoringText: String

    fun load(
        resource: String = RESOURCE,
        allowNoTool: Boolean = false,
    ): List<Case> {
        val raw =
            ToolAccuracyCases::class.java
                .getResourceAsStream(resource)
                ?.bufferedReader()
                .use { it?.readText() }
                ?: error("missing classpath resource $resource")
        val root =
            MiniJson.parseObject(raw) ?: error("m2 fixture is not a JSON object")
        if (resource == RESOURCE) {
            scoringText = root["scoring"] as? String ?: ""
        }
        val clock = root["clock"] as? Map<*, *>
        val now = clock?.get("now") as? String
        val zone = clock?.get("zone") as? String
        require(now == "2026-11-16T12:00:00") { "fixture clock.now changed: $now" }
        require(zone == "America/Regina") { "fixture clock.zone changed: $zone" }
        val cases =
            (root["cases"] as? List<*>)?.map { row ->
                val o = row as? Map<*, *> ?: error("case is not an object")
                val expected = o["expected"] as? Map<*, *> ?: error("case ${o["id"]} missing expected")
                val tool = expected["tool"] as? String ?: error("case ${o["id"]} missing expected.tool")
                val rawArgs = expected["args"] as? Map<*, *>
                val args =
                    if (allowNoTool && tool == NO_TOOL) {
                        rawArgs?.entries?.associate { it.key as String to it.value } ?: emptyMap()
                    } else {
                        rawArgs?.entries?.associate { it.key as String to it.value }
                            ?: error("case ${o["id"]} missing expected.args")
                    }
                val secondary = o["secondary"] as? Map<*, *>
                val secondaryArgs = secondary?.get("args") as? Map<*, *>
                Case(
                    id = o["id"] as String,
                    category = o["category"] as String,
                    utterance = o["utterance"] as String,
                    expectedTool = tool,
                    expectedArgs = args,
                    secondaryTool = secondary?.get("tool") as? String,
                    secondaryArgs = secondaryArgs?.entries?.associate { it.key as String to it.value } ?: emptyMap(),
                    notes = o["notes"] as? String,
                )
            } ?: error("m2 fixture missing cases")
        require(cases.size >= 40) { "M2 needs at least 40 utterances, found ${cases.size}" }
        return cases
    }
}
