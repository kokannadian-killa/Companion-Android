package com.kokannadian.companion.app.chat

import android.content.Context
import android.content.Intent

/**
 * In-app entry point to Maya's chat, for the walking home-screen overlay (and notifications later).
 *
 * Opens [ChatActivity] (android:exported="false", so only this app can start it) with an explicit
 * Intent. It works from a Service/overlay context (FLAG_ACTIVITY_NEW_TASK) and reuses the shared
 * [ChatSession], so the conversation and any pending Allow / Not now card carry over. If onboarding hasn't
 * been finished yet, ChatActivity shows it first.
 */
object ChatLauncher {
    const val ACTION_OPEN_CHAT = "com.kokannadian.companion.action.OPEN_CHAT"
    const val EXTRA_SOURCE = "com.kokannadian.companion.extra.SOURCE"
    const val SOURCE_OVERLAY = "overlay"

    fun intent(
        context: Context,
        source: String = SOURCE_OVERLAY,
    ): Intent =
        Intent(context, ChatActivity::class.java)
            .setAction(ACTION_OPEN_CHAT)
            .putExtra(EXTRA_SOURCE, source)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun openChat(
        context: Context,
        source: String = SOURCE_OVERLAY,
    ) = context.startActivity(intent(context, source))
}
