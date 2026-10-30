package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.apps.AppMatcher
import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.platform.AppCatalog
import com.kokannadian.companion.actions.platform.IntentLauncher
import com.kokannadian.companion.actions.platform.IntentSpec
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * open_app: finds a launcher app by (fuzzy) name and starts it. Package visibility comes from the MAIN/LAUNCHER
 * `<queries>` entry only (no QUERY_ALL_PACKAGES). If nothing matches, it opens a Play Store search so the user can
 * install it themselves (no REQUEST_INSTALL_PACKAGES, docs/STORE.md 1.4).
 */
class OpenAppTool(
    private val catalog: AppCatalog,
    private val launcher: IntentLauncher,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CompanionTool {
    override val name = ToolNames.OPEN_APP
    override val description = "Open an installed app on the phone by its name, e.g. \"Spotify\" or \"camera\"."
    override val allowsAutoApprove = true

    override fun approvalSummary(argsJson: String): String =
        summaryOr("open an app") {
            val q = parseArgs(argsJson).optText(100, "app_name", "name", "app") ?: return@summaryOr "open an app"
            "open ${quoteForCard(q, 40)}"
        }

    override val parametersJsonSchema =
        """{"type":"object","properties":{"app_name":{"type":"string","minLength":1,"maxLength":100}},"required":["app_name"]}"""

    override suspend fun invoke(argsJson: String): ToolResult {
        val query =
            try {
                parseArgs(argsJson).optText(100, "app_name", "name", "app")
                    ?: throw InvalidArgsException("Which app should I open?", "app_name is required")
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        val apps = withContext(io) { catalog.launchableApps() }
        return when (val m = AppMatcher.match(query, apps)) {
            is AppMatcher.Match.Found ->
                when (catalog.launch(m.app.packageName)) {
                    LaunchOutcome.LAUNCHED ->
                        Results.success(
                            "Opening ${m.app.label}.",
                            JSONObject().put("app_name", m.app.label).put("package", m.app.packageName),
                        )
                    LaunchOutcome.NO_HANDLER -> Results.error("unavailable", "${m.app.label} can't be opened from here.")
                    LaunchOutcome.FAILED -> Results.error("internal", "${m.app.label} didn't open.")
                }
            is AppMatcher.Match.Ambiguous ->
                Results.error("ambiguous", "I found a few: ${m.candidates.joinToString { it.label }}. Which one?") {
                    put("candidates", JSONArray(m.candidates.map { it.label }))
                }
            AppMatcher.Match.NotFound -> notInstalled(query)
        }
    }

    /** ok=false (the app did not open), but we hand the user a Play Store search for it. */
    private fun notInstalled(query: String): ToolResult {
        val opened = playStoreSpecs(query).any { launcher.launch(it) == LaunchOutcome.LAUNCHED }
        return if (opened) {
            Results.error("not_installed", "\"$query\" isn't installed. I opened the Play Store so you can get it.") {
                put("play_store_opened", true)
            }
        } else {
            Results.error("not_found", "I couldn't find an app called \"$query\" on this phone.") { put("play_store_opened", false) }
        }
    }

    internal companion object {
        const val ACTION_VIEW = "android.intent.action.VIEW"

        /** Play Store app first, then the web store (no install permission involved either way). */
        fun playStoreSpecs(query: String): List<IntentSpec> {
            val q = URLEncoder.encode(query, "UTF-8")
            return listOf(
                IntentSpec(action = ACTION_VIEW, data = "market://search?q=$q&c=apps"),
                IntentSpec(action = ACTION_VIEW, data = "https://play.google.com/store/search?q=$q&c=apps"),
            )
        }
    }
}
