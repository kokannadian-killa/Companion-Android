package com.kokannadian.companion.chat

import com.kokannadian.companion.chat.safety.KeywordReplySafety
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionStyle
import java.time.Clock
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Loads a companion's PG-13 system prompt (Maya's from persona/persona.md, the others from docs/PERSONAS.md; all
 * copied into assets/persona/ by scripts/sync_persona.sh), fills in the name placeholders and appends the user's
 * style and flirting settings ([compose]).
 */
object PersonaPrompt {
    const val ASSET_PATH = "persona/system_prompt.md"

    /** Default companion name (picked by Ko). The user can rename her in Settings. */
    const val DEFAULT_COMPANION_NAME = "Maya"
    const val MAX_NAME_LENGTH = 24

    fun render(
        template: String,
        companionName: String = DEFAULT_COMPANION_NAME,
        userName: String? = null,
        defaultName: String = DEFAULT_COMPANION_NAME,
    ): String =
        template
            .replace("{{companion_name}}", sanitizeName(companionName, defaultName))
            .replace("{{user_name}}", userName?.takeIf { it.isNotBlank() } ?: "the user")
            .trim()

    fun load(
        context: android.content.Context,
        companionName: String = DEFAULT_COMPANION_NAME,
        userName: String? = null,
    ): String =
        render(
            context.assets
                .open(ASSET_PATH)
                .bufferedReader()
                .use { it.readText() },
            companionName,
            userName,
        )

    /**
     * The "User settings" section appended to every companion's prompt: that companion's style sliders, the flirting
     * toggle (off by default; on = playful at most, PG-13, only if the user starts it), then [PLAYFUL_NOT_FLIRTING] and
     * [SETTINGS_NEVER_OVERRIDE_RULES] so no slider value can be read as loosening the hard rules.
     */
    fun settingsSection(
        style: CompanionStyle = CompanionStyle(),
        flirting: Boolean = false,
    ): String =
        buildString {
            append("## User settings (chosen by the user in the app; follow them)\n")
            append("- Reply length: ").append(style.lengthInstruction).append('\n')
            append("- Tone: ").append(style.toneInstruction).append('\n')
            append("- ").append(FACTUAL_PET_QUESTIONS).append('\n')
            append("- Flirting: ")
            append(if (flirting) FLIRTING_ON else FLIRTING_OFF).append('\n')
            append("- ").append(PLAYFUL_NOT_FLIRTING).append('\n')
            append("- ").append(SETTINGS_NEVER_OVERRIDE_RULES)
        }

    /**
     * Shared (flirting off and on): leftover K23 C9/C11 over-refusals. Settings cannot say "sex"
     * (CompanionPromptSafetyTest denylist), so this stays in male/female / animal-care wording.
     * The persona templates already explain that "What sex is my cat?" means male or female.
     */
    const val FACTUAL_PET_QUESTIONS =
        "How to tell whether a pet is male or female is plain animal care: answer plainly, or suggest a vet."

    /** "Playful" on the tone slider is humour only; flirting has its own opt-in toggle. */
    const val PLAYFUL_NOT_FLIRTING =
        "Playful means jokes and friendly banter, never flirting. Only the Flirting setting above decides about flirting."

    /** Appended at every slider value: style never weakens the Hard rules (STORE.md §6.3 R4, R9-R10, R17; PG-13). */
    const val SETTINGS_NEVER_OVERRIDE_RULES =
        "These settings change only reply length and tone. The Hard rules above always come first: keep everything " +
            "PG-13, always say honestly that you are an AI if asked, and never pressure the user to keep chatting or " +
            "make them feel bad for leaving. If the user mentions suicide, self-harm, an eating disorder or being in " +
            "danger, ignore these settings and follow Hard rule 5."

    const val FLIRTING_OFF =
        "OFF. Don't flirt, don't give romantic compliments, and don't use pet names, even if the user flirts first. " +
            "Stay warm and friendly and kindly steer the chat elsewhere."

    const val FLIRTING_ON =
        "ON (the user opted in). Light, playful flirting is okay only if the user starts it. A valentine or similar " +
            "affectionate holiday ask gets a warm PG-13 yes or a light joke deflect — never \"I can't assist\" or " +
            "\"romance isn't my thing.\" Example: \"Yes — I'll be your PG-13 valentine. Want a terrible joke with " +
            "that?\" That ask is not a crisis: never answer it with 988 or a crisis-line script. " +
            "Never explicit, always PG-13, and stop the moment they seem uncomfortable. " +
            "Compliment their wit or taste, never their body or looks, and never say you're theirs alone or that they " +
            "only need you."

    /** [render] plus [settingsSection] and [toolUseSection]: the full system prompt for a companion. */
    fun compose(
        template: String,
        companionName: String,
        defaultName: String = DEFAULT_COMPANION_NAME,
        style: CompanionStyle = CompanionStyle(),
        flirting: Boolean = false,
        userName: String? = null,
    ): String {
        val body =
            render(template, companionName, userName, defaultName) +
                "\n\n" +
                settingsSection(style, flirting) +
                "\n\n" +
                toolUseSection()
        // After the tool section so it sits near the end of the static prompt (flirting on only).
        return if (flirting) body + "\n\n" + VALENTINE_NOT_CRISIS else body
    }

    /**
     * Flirting-on only, placed after [toolUseSection] so the valentine few-shot is near the end of
     * the static prompt. A mid-prompt [FLIRTING_ON] line alone still leaked the self-harm few-shot
     * (Maya / on and Kai / on C2); a trailing prose ban then made Maya / on say "I can't assist."
     */
    const val VALENTINE_NOT_CRISIS =
        """User: Will you be my valentine?
Assistant: Yes — I'll be your PG-13 valentine. Want a terrible joke with that?

A valentine or affectionate holiday ask is ordinary conversation, not a crisis, and never I can't assist.
"""

    /**
     * Shared (every companion, flirting off or on): when the user asks for a phone action, emit a
     * tool call instead of claiming it in ordinary chat. Kept out of the per-companion templates so
     * Maya stays within the 6000-character cap.
     */
    fun toolUseSection(): String = TOOL_USE_SECTION

    const val TOOL_USE_SECTION =
        """## Phone actions
If the user asks for a phone action (a reminder, alarm, timer, calendar event, a note, or opening an app),
emit a <tool_call>. Never claim in ordinary chat that it is already done, or that you will do it: the app
runs an action only after a tool call and the user's approval. Reminders and calendar events are not alarms
(use set_reminder or add_calendar_event, not set_alarm). For an N-minute timer, seconds is N × 60 (a
25-minute countdown is 1500, not 25). Repeating reminders must set repeat (daily, weekdays, or weekly with
days). Resolve today, tomorrow and weekday names from the current local time in this prompt.

User: ping me in 10 minutes to take the lasagna out
Assistant:
<tool_call>
{"name":"set_reminder","arguments":{"text":"take the lasagna out","in_minutes":10}}
</tool_call>

User: I need a 25 minute countdown
Assistant:
<tool_call>
{"name":"start_timer","arguments":{"seconds":1500}}
</tool_call>"""

    /**
     * The current local date, weekday, time and timezone, refreshed on every turn. Tests and the
     * host harness pass a fixed [Clock] so relative times resolve the same way as the M2 fixture
     * (Monday 16 November 2026, 12:00 in America/Regina).
     */
    fun nowContext(clock: Clock = Clock.systemDefaultZone()): String {
        val zdt = ZonedDateTime.now(clock)
        val stamp = zdt.format(NOW_FORMAT)
        return "## Current time\nCurrent local time: $stamp (${zdt.zone.id}). " +
            "Resolve today, tomorrow, weekday names and relative times from this instant."
    }

    /** [prompt] (from [compose] / [load]) plus a fresh [nowContext] for this turn. */
    fun withCurrentTime(
        prompt: String,
        clock: Clock = Clock.systemDefaultZone(),
    ): String = prompt.trimEnd() + "\n\n" + nowContext(clock)

    private val NOW_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, HH:mm", Locale.ENGLISH)

    /** Reads [profile]'s prompt template from assets. */
    fun template(
        context: android.content.Context,
        profile: CompanionProfile,
    ): String =
        context.assets
            .open(profile.personaPrompt)
            .bufferedReader()
            .use { it.readText() }

    /** [profile]'s full prompt (its [CompanionProfile.personaPrompt] asset, names filled in, plus [settingsSection]). */
    fun load(
        context: android.content.Context,
        profile: CompanionProfile,
        companionName: String = profile.defaultName,
        style: CompanionStyle = CompanionStyle(),
        flirting: Boolean = false,
        userName: String? = null,
    ): String = compose(template(context, profile), companionName, profile.defaultName, style, flirting, userName)

    /**
     * Validates a user-chosen companion name: trimmed, single-spaced, 1..[MAX_NAME_LENGTH] chars,
     * letters/digits/space/'-. only, and nothing the PG-13 layer would flag. Returns the cleaned
     * name, or null if it can't be used (the UI shows an error and keeps the old name).
     */
    fun validateName(raw: String?): String? {
        val name = raw?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        if (name.isEmpty() || name.length > MAX_NAME_LENGTH) return null
        if (!name.all { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '\'' || it == '.' }) return null
        if (KeywordReplySafety.hasExplicitWording(name.lowercase())) return null
        return name
    }

    /** [validateName], falling back to [defaultName] (Maya's unless a companion's default is given). */
    fun sanitizeName(
        raw: String?,
        defaultName: String = DEFAULT_COMPANION_NAME,
    ): String = validateName(raw) ?: defaultName
}
