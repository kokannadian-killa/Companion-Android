package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.apps.AppMatcher
import com.kokannadian.companion.actions.apps.KnownApps
import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.platform.AppCatalog
import com.kokannadian.companion.actions.platform.IntentLauncher
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.reminders.ToolText
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * open_app: finds a launcher app by (fuzzy) name and starts it. Package visibility comes from the MAIN/LAUNCHER
 * `<queries>` entry only (no QUERY_ALL_PACKAGES). If nothing matches it opens nothing: it returns `not_installed` with a
 * get_app offer ([GetAppTool.missingApp]), so Maya asks "I need Spotify for that. Open its Play Store page?" on a card
 * and the user installs it themselves (no REQUEST_INSTALL_PACKAGES, docs/STORE.md 1.4).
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

    /**
     * Before the "Want me to open Spotify?" card: if no installed app matches, there's nothing to open, so answer with
     * the get_app offer straight away (one card, "I need Spotify for that. Open its Play Store page?") instead of
     * asking to open an app that isn't there. Anything else binds unchanged.
     */
    override fun bindForApproval(argsJson: String): ApprovalBinding {
        val query = runCatching { parseArgs(argsJson).optText(100, "app_name", "name", "app") }.getOrNull()
        if (query == null) return ApprovalBinding.Bind(argsJson)
        if (AppMatcher.match(query, catalog.launchableApps()) != AppMatcher.Match.NotFound) return ApprovalBinding.Bind(argsJson)
        val known = KnownApps.lookup(query)
        if (known != null && catalog.isInstalled(known.packageName)) return ApprovalBinding.Bind(argsJson)
        return ApprovalBinding.Reject(notInstalled(query, known, argsJson))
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
            is AppMatcher.Match.Found -> launch(m.app.label, m.app.packageName)
            is AppMatcher.Match.Ambiguous ->
                Results.error(
                    "ambiguous",
                    "I found a few: ${m.candidates.joinToString { it.label }}. Which one?",
                    display = ToolText.AppsMatch(m.candidates.map { it.label }),
                ) {
                    put("candidates", JSONArray(m.candidates.map { it.label }))
                }
            AppMatcher.Match.NotFound -> {
                val known = KnownApps.lookup(query)
                // A curated alias whose label differs on this phone ("keep" -> com.google.android.keep): open it.
                if (known != null && withContext(io) { catalog.isInstalled(known.packageName) }) {
                    launch(known.label, known.packageName)
                } else {
                    notInstalled(query, known, argsJson)
                }
            }
        }
    }

    private fun notInstalled(
        query: String,
        known: KnownApps.KnownApp?,
        argsJson: String,
    ): ToolResult {
        val label = known?.label ?: query
        return GetAppTool.missingApp(
            "$label isn't installed.",
            label,
            known?.packageName,
            name,
            argsJson,
            display = ToolText.AppFailure(ToolText.AppFailure.Kind.NOT_INSTALLED, label),
        )
    }

    private fun launch(
        label: String,
        packageName: String,
    ): ToolResult =
        when (catalog.launch(packageName)) {
            LaunchOutcome.LAUNCHED ->
                Results.success("Opening $label.", JSONObject().put("app_name", label).put("package", packageName))
            LaunchOutcome.NO_HANDLER ->
                Results.error(
                    "unavailable",
                    "$label can't be opened from here.",
                    display = ToolText.AppFailure(ToolText.AppFailure.Kind.CANT_OPEN, label),
                )
            LaunchOutcome.FAILED ->
                Results.error(
                    "internal",
                    "$label didn't open. Try opening it from your home screen.",
                    display = ToolText.AppFailure(ToolText.AppFailure.Kind.DIDNT_OPEN, label),
                )
        }
}
