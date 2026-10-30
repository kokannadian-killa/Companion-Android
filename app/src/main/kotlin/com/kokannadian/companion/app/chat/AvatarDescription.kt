package com.kokannadian.companion.app.chat

import com.kokannadian.companion.core.companion.AvatarSets
import com.kokannadian.companion.core.companion.CompanionProfile
import com.kokannadian.companion.core.companion.CompanionRoster

/**
 * TalkBack text for the chat avatar. It must describe the art actually drawn, which comes from the [AvatarSets]
 * lookup: a companion whose own set isn't bundled yet is drawn with Maya's set, so "Kai avatar" over Maya's picture
 * would be wrong (IN-APP-COPY-AUDIT.md, ChatScreen avatar row).
 *
 * - Own set bundled: "{name} avatar".
 * - Stand-in: "{name} avatar, shown with {set owner}'s picture for now" (the set owner's default name, e.g. Maya).
 */
fun avatarDescription(
    name: String,
    profile: CompanionProfile,
    bundled: Set<String> = AvatarSets.BUNDLED,
): String {
    val shown = CompanionRoster.avatarSetFor(profile, bundled)
    if (shown == profile.avatarSetId) return "$name avatar"
    val owner = CompanionRoster.all.firstOrNull { it.avatarSetId == shown }?.defaultName ?: "a stand-in"
    return "$name avatar, shown with $owner's picture for now"
}
