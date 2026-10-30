package com.kokannadian.companion.actions.apps

import com.kokannadian.companion.actions.platform.AppEntry

/** Fuzzy "open spotify" -> installed app matching. Pure, so it is unit-tested on the JVM. */
object AppMatcher {
    sealed interface Match {
        data class Found(
            val app: AppEntry,
        ) : Match

        data class Ambiguous(
            val candidates: List<AppEntry>,
        ) : Match

        data object NotFound : Match
    }

    /** Common spoken names -> label words that appear on most phones. */
    private val aliases =
        mapOf(
            "browser" to listOf("chrome", "browser", "internet", "firefox"),
            "web" to listOf("chrome", "browser", "internet"),
            "texts" to listOf("messages"),
            "text messages" to listOf("messages"),
            "sms" to listOf("messages"),
            "email" to listOf("gmail", "email", "outlook"),
            "mail" to listOf("gmail", "email", "outlook"),
            "dialer" to listOf("phone"),
            "photos" to listOf("photos", "gallery"),
            "gallery" to listOf("gallery", "photos"),
            "app store" to listOf("play store"),
            "store" to listOf("play store", "galaxy store"),
            "maps" to listOf("maps"),
            "clock" to listOf("clock"),
            "alarm" to listOf("clock"),
        )

    fun normalize(s: String): String =
        s
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .replace(Regex("\\b(?:the|my|app|application)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** 0 = no match. Higher is better. */
    internal fun score(
        query: String,
        app: AppEntry,
    ): Int {
        val q = normalize(query)
        if (q.isEmpty()) return 0
        val label = normalize(app.label)
        val qs = q.replace(" ", "")
        val ls = label.replace(" ", "")
        val pkgParts = app.packageName.lowercase().split('.')
        return when {
            label == q -> 100
            ls == qs -> 95
            label.startsWith("$q ") || ls.startsWith(qs) -> 80
            label.split(' ').any { it == q } -> 75
            pkgParts.any { it == qs } -> 70
            qs.length >= 3 && label.split(' ').any { it.startsWith(qs) } -> 60
            qs.length >= 4 && ls.contains(qs) -> 50
            else -> 0
        }
    }

    fun match(
        query: String,
        apps: List<AppEntry>,
    ): Match {
        val q = normalize(query)
        val queries = listOf(q) + aliases[q].orEmpty()
        val scored =
            apps
                .map { app -> app to queries.maxOf { score(it, app) - if (it == q) 0 else 1 } }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
        if (scored.isEmpty()) return Match.NotFound
        val best = scored.first().second
        val top = scored.filter { it.second == best }.map { it.first }
        return if (top.size == 1) Match.Found(top.first()) else Match.Ambiguous(top.sortedBy { it.label }.take(5))
    }
}
