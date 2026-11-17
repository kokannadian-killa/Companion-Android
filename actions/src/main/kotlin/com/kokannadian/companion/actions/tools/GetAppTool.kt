package com.kokannadian.companion.actions.tools

import com.kokannadian.companion.actions.apps.AppResume
import com.kokannadian.companion.actions.apps.KnownApps
import com.kokannadian.companion.actions.apps.PendingResume
import com.kokannadian.companion.actions.internal.InvalidArgsException
import com.kokannadian.companion.actions.internal.Results
import com.kokannadian.companion.actions.internal.optText
import com.kokannadian.companion.actions.internal.parseArgs
import com.kokannadian.companion.actions.internal.quoteForCard
import com.kokannadian.companion.actions.internal.summaryOr
import com.kokannadian.companion.actions.platform.IntentLauncher
import com.kokannadian.companion.actions.platform.IntentSpec
import com.kokannadian.companion.actions.platform.LaunchOutcome
import com.kokannadian.companion.actions.reminders.ToolText.Fixed
import com.kokannadian.companion.core.tools.ApprovalBinding
import com.kokannadian.companion.core.tools.CompanionTool
import com.kokannadian.companion.core.tools.DisplayText
import com.kokannadian.companion.core.tools.GetApp
import com.kokannadian.companion.core.tools.ToolNames
import com.kokannadian.companion.core.tools.ToolResult
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Clock

/**
 * Parsed get_app args. [packageName] is the curated package when [appName] is in [KnownApps] (that wins over a
 * package the model passed), else a syntactically valid passed package, else null (= Play Store search for the name).
 */
data class GetAppArgs(
    val appName: String,
    val packageName: String?,
    val forTool: String?,
    val forArgs: String?,
) {
    fun toJson(): String =
        JSONObject()
            .put(GetApp.ARG_APP_NAME, appName)
            .apply {
                packageName?.let { put(GetApp.ARG_PACKAGE, it) }
                if (forTool != null && forArgs != null) {
                    put(GetApp.ARG_FOR_TOOL, forTool)
                    put(GetApp.ARG_FOR_ARGS, forArgs)
                }
            }.toString()

    companion object {
        internal fun parse(argsJson: String): GetAppArgs {
            val o = parseArgs(argsJson)
            val passedPkg = o.optText(150, GetApp.ARG_PACKAGE)?.takeIf(KnownApps::isValidPackage)
            val name =
                o.optText(100, GetApp.ARG_APP_NAME, "name", "app")
                    ?: passedPkg?.let { KnownApps.forPackage(it)?.label }
                    ?: throw InvalidArgsException("Which app do you need?", "app_name is required")
            val known = KnownApps.lookup(name) ?: passedPkg?.let(KnownApps::forPackage)
            val forTool = o.optText(40, GetApp.ARG_FOR_TOOL)?.takeIf { it in GetApp.RESUMABLE }
            val forArgs = forTool?.let { o.optText(4_000, GetApp.ARG_FOR_ARGS) }?.takeIf { isJsonObject(it) }
            return GetAppArgs(
                appName = known?.label ?: name,
                packageName = known?.packageName ?: passedPkg,
                forTool = forTool.takeIf { forArgs != null },
                forArgs = forArgs,
            )
        }

        /** Request with no handler app: offer the curated default ([KnownApps.CLOCK] / [KnownApps.CALENDAR]). */
        internal fun noHandler(
            message: String,
            app: KnownApps.KnownApp,
            forTool: String,
            forArgs: String,
            display: DisplayText? = null,
        ): ToolResult =
            GetAppTool.missingApp(message, app.label, app.packageName, forTool, forArgs, code = "unavailable", display = display)

        private fun isJsonObject(s: String) = runCatching { JSONObject(s) }.isSuccess
    }
}

/**
 * get_app: the request needs an app the phone doesn't have, so Maya offers its Play Store page ("I need Spotify for
 * that. Open its Play Store page?" with Allow / Not now). Always asks (requiresConfirmation, never auto-approvable:
 * [ToolNames.NEVER_AUTO_APPROVE]); while the card is up she holds the ASKING pose like every pending approval.
 *
 * On Allow it only opens a store page, NEW_TASK: `market://details?id=<pkg>`, falling back to
 * `https://play.google.com/store/apps/details?id=<pkg>` when no activity handles it; with no known package,
 * `market://search?q=<name>&c=apps`, then `https://play.google.com/store/search?q=<name>&c=apps`. The user installs it
 * there: no install APIs, no REQUEST_INSTALL_PACKAGES, no QUERY_ALL_PACKAGES.
 *
 * With [GetApp.ARG_FOR_TOOL] / [GetApp.ARG_FOR_ARGS] (set when another tool hit the missing app), the original request
 * is remembered in [AppResume] for 30 minutes once the store page opened, so Maya can offer to finish it, with a new
 * card, when the app is back in front and the app is installed.
 */
class GetAppTool(
    private val launcher: IntentLauncher,
    private val resume: AppResume,
    private val clock: Clock,
) : CompanionTool {
    override val name = ToolNames.GET_APP
    override val description =
        "Offer to open the Play Store page of an app the user needs but doesn't have installed, e.g. \"WhatsApp\". " +
            "Nothing is installed automatically; the user installs it in the Play Store."
    override val requiresConfirmation = true

    // allowsAutoApprove stays false, and get_app is in ToolNames.NEVER_AUTO_APPROVE: it always asks.

    override val parametersJsonSchema =
        """{"type":"object","properties":{"app_name":{"type":"string","minLength":1,"maxLength":100},""" +
            """"package":{"type":"string","maxLength":150,"description":"Android package name, if known"}},"required":["app_name"]}"""

    override fun approvalSummary(argsJson: String): String =
        summaryOr("open an app's Play Store page") {
            "open the Play Store page for ${quoteForCard(GetAppArgs.parse(argsJson).appName, 40)}"
        }

    /** The card shows (and Allow runs) the normalized args: curated package, validated resume target. */
    override fun bindForApproval(argsJson: String): ApprovalBinding =
        try {
            ApprovalBinding.Bind(GetAppArgs.parse(argsJson).toJson())
        } catch (e: InvalidArgsException) {
            ApprovalBinding.Reject(Results.invalidArgs(e))
        }

    override suspend fun invoke(argsJson: String): ToolResult {
        val a =
            try {
                GetAppArgs.parse(argsJson)
            } catch (e: InvalidArgsException) {
                return Results.invalidArgs(e)
            }
        val opened = storeSpecs(a.appName, a.packageName).firstOrNull { launcher.launch(it) == LaunchOutcome.LAUNCHED }
        if (opened == null) {
            return Results.error(
                "unavailable",
                "I couldn't open the Play Store on this phone.",
                display = toolLine(Fixed.STORE_UNAVAILABLE),
            ) {
                put("play_store_opened", false)
            }
        }
        if (a.forTool != null && a.forArgs != null) {
            resume.remember(PendingResume(a.forTool, a.forArgs, a.appName, a.packageName, clock.millis()))
        }
        return Results.success(
            "Opened the Play Store page for ${a.appName}.",
            JSONObject()
                .put("app_name", a.appName)
                .put("package", a.packageName ?: JSONObject.NULL)
                .put("url", opened.data)
                .put("will_offer_resume", a.forTool != null),
        )
    }

    companion object {
        const val ACTION_VIEW = "android.intent.action.VIEW"

        /** Store app first, then the web store. Details page when the package is known, else a search for [appName]. */
        fun storeSpecs(
            appName: String,
            packageName: String?,
        ): List<IntentSpec> =
            if (packageName != null) {
                val id = URLEncoder.encode(packageName, "UTF-8")
                listOf(
                    IntentSpec(action = ACTION_VIEW, data = "market://details?id=$id"),
                    IntentSpec(action = ACTION_VIEW, data = "https://play.google.com/store/apps/details?id=$id"),
                )
            } else {
                val q = URLEncoder.encode(appName, "UTF-8")
                listOf(
                    IntentSpec(action = ACTION_VIEW, data = "market://search?q=$q&c=apps"),
                    IntentSpec(action = ACTION_VIEW, data = "https://play.google.com/store/search?q=$q&c=apps"),
                )
            }

        /**
         * The shared "needs an app you don't have" result for other tools: ok=false, `error` = [code] (not_installed for
         * open_app, unavailable when an intent found no handler), and `get_app` = the args the chat passes to get_app
         * (with the original request so it can be finished later). Nothing is opened here; get_app's card asks first.
         */
        internal fun missingApp(
            message: String,
            appName: String,
            packageName: String?,
            forTool: String,
            forArgs: String,
            code: String = GetApp.ERROR_NOT_INSTALLED,
            display: DisplayText? = null,
        ): ToolResult {
            val offer = GetAppArgs(appName, packageName, forTool.takeIf { it in GetApp.RESUMABLE }, forArgs).toJson()
            return Results.error(code, message, display = display) {
                put(GetApp.OFFER_KEY, JSONObject(offer))
                put("app_name", appName)
            }
        }
    }
}
