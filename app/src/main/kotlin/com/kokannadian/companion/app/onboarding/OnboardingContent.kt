package com.kokannadian.companion.app.onboarding

import com.kokannadian.companion.chat.PersonaPrompt
import com.kokannadian.companion.core.avatar.AvatarState
import com.kokannadian.companion.core.permissions.CompanionPermission

/** Working *store/app* name only (still to be decided by Ko). The companion herself is [COMPANION_DEFAULT_NAME]. */
const val APP_NAME = "Companion"

/** Default companion name ("Maya"); the user can rename her in Settings. */
const val COMPANION_DEFAULT_NAME = PersonaPrompt.DEFAULT_COMPANION_NAME

data class Capability(val emoji: String, val label: String)

data class PermissionExplainer(val permission: CompanionPermission, val title: String, val why: String)

/**
 * One onboarding screen. [pose] reuses the avatar sprite strips, so the screens add no new image assets.
 * Copy is placeholder English; move it to strings.xml when localization starts.
 */
sealed class OnboardingPage(val pose: AvatarState, val title: String, val body: String) {
    /** Title with the user's chosen companion name (only the Hello page mentions it). */
    fun titleFor(companionName: String): String = if (this is Hello) "Hi, I'm $companionName!" else title

    /** Body with the user's chosen companion name (the Hello page's report hint names her). */
    open fun bodyFor(companionName: String): String = body

    data object Hello : OnboardingPage(
        AvatarState.WAVE,
        "Hi, I'm $COMPANION_DEFAULT_NAME!",
        "I'm here to chat, keep you company, and help with the little things in your day.\n\n" + reportHint(COMPANION_DEFAULT_NAME),
    ) {
        override fun bodyFor(companionName: String) =
            "I'm here to chat, keep you company, and help with the little things in your day.\n\n" + reportHint(companionName)
    }

    data object Abilities : OnboardingPage(
        AvatarState.CELEBRATE,
        "Here's what I can do",
        "Just ask in your own words.",
    ) {
        val capabilities = listOf(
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

    data object Permissions : OnboardingPage(
        AvatarState.IDLE,
        "A few permissions",
        "You can allow these now or later. I'll only ask again when you use something that needs one.",
    ) {
        val explainers = listOf(
            PermissionExplainer(CompanionPermission.NOTIFICATIONS, "Notifications", "So your reminders and timers can actually reach you."),
            PermissionExplainer(CompanionPermission.EXACT_ALARMS, "Alarms & reminders", "So alarms and reminders go off right on time, not a few minutes late."),
            PermissionExplainer(CompanionPermission.CALENDAR, "Calendar", "So I can tell you what's coming up and add events you ask for."),
        )
    }

    companion object {
        /** docs/REPORTING.md §4.4: one line on the chat intro page about reporting. */
        fun reportHint(companionName: String) = "If $companionName ever says something off, long-press the message to report it."

        // A getter, not a stored val: a stored list in the sealed parent's companion can capture a null
        // subobject depending on which page is touched first (class-init order).
        val all: List<OnboardingPage> get() = listOf(Hello, Abilities, Privacy, Permissions)
    }
}
