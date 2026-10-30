package com.kokannadian.companion.app.onboarding

import com.kokannadian.companion.actions.permissions.PermissionRules
import com.kokannadian.companion.actions.permissions.isSatisfied
import com.kokannadian.companion.app.overlay.OverlayCopy
import com.kokannadian.companion.app.permissions.PermissionCopy
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.chat.compliance.ChatBackendKind
import com.kokannadian.companion.chat.compliance.ComplianceCopy
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.companion.CompanionRoster
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus

/** Default companion name ("Maya"); the user can rename her in Settings. The *app* name is @string/app_name. */
const val COMPANION_DEFAULT_NAME = PersonaPrompt.DEFAULT_COMPANION_NAME

/** Token for the companion's (user-chosen) name in onboarding copy. */
internal const val COMPANION_TOKEN = "{companion}"

/** Token for the Privacy page's model line, filled by [OnboardingPage.bodyFor] from the active [ChatBackendKind]. */
internal const val CHAT_MODEL_TOKEN = "{chat_model}"

/** Token for the Hello page's "what I'm here for" line, filled by [OnboardingPage.bodyFor] (see [OnboardingPage.chatIntroLine]). */
internal const val CHAT_INTRO_TOKEN = "{chat_intro}"

/** Token for the Abilities page's "how to ask" line, filled by [OnboardingPage.bodyFor] (see [OnboardingPage.askLine]). */
internal const val ASK_TOKEN = "{ask}"

/** Every [ChatBackendKind] token [OnboardingPage.bodyFor] fills (none may be left in shown copy). */
internal val BACKEND_TOKENS = listOf(CHAT_MODEL_TOKEN, CHAT_INTRO_TOKEN, ASK_TOKEN)

/** Art's onboarding spot illustrations (#46, `drawable-nodpi/onboarding_spot_*`); they show Maya's set. */
enum class OnboardingSpot { WELCOME, REMINDERS, ASK_FIRST }

data class Capability(
    val emoji: String,
    val label: String,
)

/**
 * One onboarding screen. [pose] reuses the avatar sprite strips, so the screens add no new image assets.
 * [title] / [body] may contain [PermissionCopy.APP_TOKEN] (`{app}`), filled from @string/app_name at render time
 * (the app name is never hardcoded), and [COMPANION_TOKEN] (`{companion}`), the companion's chosen name. Copy is placeholder English; move it to strings.xml when localization starts.
 */
sealed class OnboardingPage(
    val pose: AvatarState,
    val title: String,
    val body: String,
    /** Shown instead of the animated avatar when the companion uses Maya's art (the spots are drawn from it). */
    val spot: OnboardingSpot? = null,
) {
    fun titleFor(
        appName: String,
        companionName: String = COMPANION_DEFAULT_NAME,
    ) = PermissionCopy.fill(title, appName).replace(COMPANION_TOKEN, companionName)

    /**
     * [body] with the tokens filled. [backend] picks the [CHAT_MODEL_TOKEN] line (Privacy page), the [CHAT_INTRO_TOKEN]
     * line (Hello) and the [ASK_TOKEN] line (Abilities): the model wording only for [ChatBackendKind.ON_DEVICE_MODEL].
     * The default is the placeholder, so a caller that forgets to pass it can't claim a model the build doesn't have.
     * [deviceLanguage] picks the French placeholder (Privacy line).
     */
    fun bodyFor(
        appName: String,
        companionName: String = COMPANION_DEFAULT_NAME,
        backend: ChatBackendKind = ChatBackendKind.PLACEHOLDER,
        deviceLanguage: String = "en",
    ) = PermissionCopy
        .fill(body, appName)
        .replace(COMPANION_TOKEN, companionName)
        .replace(CHAT_MODEL_TOKEN, chatModelLine(backend, deviceLanguage))
        .replace(CHAT_INTRO_TOKEN, chatIntroLine(backend))
        .replace(ASK_TOKEN, askLine(backend))

    /** First page: pick one of the four companions (all adults). Switching later keeps the chat history. */
    data object ChooseCompanion : OnboardingPage(
        AvatarState.HAPPY,
        "Who would you like to chat with?",
        "Pick a companion. You can switch or rename them anytime in Settings, and your chat history stays. " +
            "Everyone keeps it friendly; if you'd like a little playful flirting (always PG-13), you can turn it on in Settings.",
    )

    data object Hello : OnboardingPage(
        AvatarState.WAVE,
        "Hi, I'm {companion}!",
        "$CHAT_INTRO_TOKEN\n\n" + AI_NOTICE + "\n\n" + REPORT_HINT,
        OnboardingSpot.WELCOME,
    )

    data object Abilities : OnboardingPage(
        AvatarState.CELEBRATE,
        "Here's what I can do",
        ASK_TOKEN,
        OnboardingSpot.REMINDERS,
    ) {
        val capabilities =
            listOf(
                Capability("⏰", "Set reminders"),
                Capability("🔔", "Set alarms"),
                Capability("⏱️", "Start timers"),
                Capability("📅", "Open your calendar with the event filled in"),
                Capability("📝", "Take notes"),
                Capability("📱", "Open your apps"),
            )
    }

    data object Privacy : OnboardingPage(
        AvatarState.THINKING,
        "Our chats stay on your phone",
        "$CHAT_MODEL_TOKEN And I always ask first before I change anything on your phone.",
        OnboardingSpot.ASK_FIRST,
    )

    /** A skippable step that asks for one permission. */
    sealed class PermissionStep(
        val permission: CompanionPermission,
        pose: AvatarState,
        title: String,
        body: String,
    ) : OnboardingPage(pose, title, body)

    /** API 33+: POST_NOTIFICATIONS. Every level: notifications (or the Reminders channel) switched off in Settings. */
    data object Notifications : PermissionStep(
        CompanionPermission.NOTIFICATIONS,
        AvatarState.HAPPY,
        PermissionCopy.NOTIF_TITLE,
        PermissionCopy.NOTIF_BODY,
    )

    /** API 31+: exact alarms (special app access, granted in Settings). */
    data object ExactAlarms : PermissionStep(
        CompanionPermission.EXACT_ALARMS,
        AvatarState.IDLE,
        PermissionCopy.EXACT_TITLE,
        PermissionCopy.EXACT_BODY,
    )

    /** Opt-in "Show Maya on your home screen" (OverlayToggleCard). Off unless the user turns it on; never blocks. */
    data object Overlay : OnboardingPage(
        AvatarState.WALK_RIGHT,
        OverlayCopy.PAGE_TITLE,
        OverlayCopy.PAGE_BODY,
    )

    companion object {
        /** Privacy page: the on-device model line, shown only when [ChatBackendKind.ON_DEVICE_MODEL] (see [chatModelLine]). */
        const val ON_DEVICE_MODEL_LINE =
            "The chat model runs right here on this device, so your conversations aren't sent to a server to get my replies."

        /**
         * The Privacy page's model line: [ON_DEVICE_MODEL_LINE] when the native model answers or will answer, else the
         * test-build placeholder ([ComplianceCopy.PLACEHOLDER_NOTICE], French on a French device).
         */
        fun chatModelLine(
            backend: ChatBackendKind,
            deviceLanguage: String = "en",
        ): String =
            if (backend == ChatBackendKind.ON_DEVICE_MODEL) ON_DEVICE_MODEL_LINE else ComplianceCopy.placeholderNotice(deviceLanguage)

        /** Hello page, model build: what the companion is for. */
        const val CHAT_INTRO_LINE = "I'm here to chat, keep you company, and help with the little things in your day."

        /** Hello page, test build without the native model: no chat or company the Echo placeholder can't give. */
        const val CHAT_INTRO_PLACEHOLDER =
            "I'm here to help with the little things in your day. This is a test build, so my chat replies are only a placeholder for now."

        /** Abilities page, model build: the model understands free wording. */
        const val ASK_LINE = "Just ask in your own words."

        /** Abilities page, test build: only IntentParser's phrasings work, so show two of them. */
        const val ASK_PLACEHOLDER =
            "In this test build, ask simply, like \"remind me to call mom at 6 pm\" or \"set a timer for 10 minutes\"."

        /** The Hello page's intro line for [backend]: [CHAT_INTRO_LINE] only for [ChatBackendKind.ON_DEVICE_MODEL]. */
        fun chatIntroLine(backend: ChatBackendKind): String =
            if (backend == ChatBackendKind.ON_DEVICE_MODEL) CHAT_INTRO_LINE else CHAT_INTRO_PLACEHOLDER

        /** The Abilities page's line for [backend]: [ASK_LINE] only for [ChatBackendKind.ON_DEVICE_MODEL]. */
        fun askLine(backend: ChatBackendKind): String = if (backend == ChatBackendKind.ON_DEVICE_MODEL) ASK_LINE else ASK_PLACEHOLDER

        /** docs/REPORTING.md §4.4: one line on the chat intro page about reporting. */
        const val REPORT_HINT = "If $COMPANION_TOKEN ever says something off, long-press the message to report it."

        /** The one-time "I'm an AI" notice (research §3, SB 243). Settings and the chat header repeat it unobtrusively. */
        const val AI_NOTICE = "Just so you know: I'm an AI companion, not a person."

        /** The fixed intro pages. A getter (not a stored val): see class-init order note in git history. */
        val intro: List<OnboardingPage> get() = introFor(CompanionRoster.selectable.size)

        /**
         * The intro pages when [selectableCompanions] companions can be picked: the [ChooseCompanion] page only when
         * there is a choice (roster gate: Maya alone today, so onboarding starts at [Hello]).
         */
        fun introFor(selectableCompanions: Int): List<OnboardingPage> =
            buildList {
                if (selectableCompanions > 1) add(ChooseCompanion)
                addAll(listOf(Hello, Abilities, Privacy))
            }

        /**
         * The pages for this device. Permission steps are included only where Android has that permission
         * (notifications: API 33+, exact alarms: API 31+) and it isn't already satisfied when onboarding starts.
         * Below 33 there's no notification permission, but [notifications] is DENIED when they're switched off in Settings:
         * then the step shows too, and its button opens this app's notification settings.
         *
         * @param extraSteps later steps, appended after the permission steps: the app passes [Overlay] (the opt-in
         *   home-screen toggle, off by default; docs/OVERLAY-ACTIONS.md) when BuildConfig.OVERLAY_ENABLED.
         * @param selectableCompanions how many companions can be picked; the picker page is left out when it's one.
         */
        fun pagesFor(
            sdkInt: Int,
            notifications: PermissionStatus,
            exactAlarms: PermissionStatus,
            extraSteps: List<OnboardingPage> = emptyList(),
            selectableCompanions: Int = CompanionRoster.selectable.size,
        ): List<OnboardingPage> =
            buildList {
                addAll(introFor(selectableCompanions))
                if (!notifications.isSatisfied &&
                    (PermissionRules.hasNotificationStep(sdkInt) || notifications == PermissionStatus.DENIED)
                ) {
                    add(Notifications)
                }
                if (PermissionRules.hasExactAlarmStep(sdkInt) && !exactAlarms.isSatisfied) add(ExactAlarms)
                addAll(extraSteps)
            }
    }
}
