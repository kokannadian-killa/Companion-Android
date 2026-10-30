package com.kokannadian.companion.app.onboarding

import com.kokannadian.companion.actions.permissions.PermissionRules
import com.kokannadian.companion.actions.permissions.isSatisfied
import com.kokannadian.companion.app.overlay.OverlayCopy
import com.kokannadian.companion.app.permissions.PermissionCopy
import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.permissions.CompanionPermission
import com.kokannadian.companion.core.permissions.PermissionStatus

/** Default companion name ("Maya"); the user can rename her in Settings. The *app* name is @string/app_name. */
const val COMPANION_DEFAULT_NAME = PersonaPrompt.DEFAULT_COMPANION_NAME

/** Token for the companion's (user-chosen) name in onboarding copy. */
internal const val COMPANION_TOKEN = "{companion}"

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
) {
    fun titleFor(
        appName: String,
        companionName: String = COMPANION_DEFAULT_NAME,
    ) = PermissionCopy.fill(title, appName).replace(COMPANION_TOKEN, companionName)

    fun bodyFor(
        appName: String,
        companionName: String = COMPANION_DEFAULT_NAME,
    ) = PermissionCopy.fill(body, appName).replace(COMPANION_TOKEN, companionName)

    data object Hello : OnboardingPage(
        AvatarState.WAVE,
        "Hi, I'm {companion}!",
        "I'm here to chat, keep you company, and help with the little things in your day.",
    )

    data object Abilities : OnboardingPage(
        AvatarState.CELEBRATE,
        "Here's what I can do",
        "Just ask in your own words.",
    ) {
        val capabilities =
            listOf(
                Capability("⏰", "Set reminders"),
                Capability("🔔", "Set alarms"),
                Capability("⏱️", "Start timers"),
                Capability("📅", "Add events to your calendar"),
                Capability("📝", "Take notes"),
                Capability("📱", "Open your apps"),
            )
    }

    data object Privacy : OnboardingPage(
        AvatarState.THINKING,
        "Our chats stay on your phone",
        "The chat model runs right here on this device, so your conversations aren't sent to a server to get my replies.",
    )

    /** A skippable step that asks for one permission. */
    sealed class PermissionStep(
        val permission: CompanionPermission,
        pose: AvatarState,
        title: String,
        body: String,
    ) : OnboardingPage(pose, title, body)

    /** API 33+: POST_NOTIFICATIONS. */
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
        /** The fixed intro pages. A getter (not a stored val): see class-init order note in git history. */
        val intro: List<OnboardingPage> get() = listOf(Hello, Abilities, Privacy)

        /**
         * The pages for this device. Permission steps are included only where Android has that permission
         * (notifications: API 33+, exact alarms: API 31+) and it isn't already satisfied when onboarding starts.
         *
         * @param extraSteps later steps, appended after the permission steps: the app passes [Overlay] (the opt-in
         *   home-screen toggle, off by default; docs/OVERLAY-ACTIONS.md) when BuildConfig.OVERLAY_ENABLED.
         */
        fun pagesFor(
            sdkInt: Int,
            notifications: PermissionStatus,
            exactAlarms: PermissionStatus,
            extraSteps: List<OnboardingPage> = emptyList(),
        ): List<OnboardingPage> =
            buildList {
                addAll(intro)
                if (PermissionRules.hasNotificationStep(sdkInt) && !notifications.isSatisfied) add(Notifications)
                if (PermissionRules.hasExactAlarmStep(sdkInt) && !exactAlarms.isSatisfied) add(ExactAlarms)
                addAll(extraSteps)
            }
    }
}
