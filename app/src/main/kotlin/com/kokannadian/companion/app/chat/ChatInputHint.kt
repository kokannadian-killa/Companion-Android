package com.kokannadian.companion.app.chat

/**
 * The hint under the chat input while a reply is in progress (QA, 2026-10-30). Send stays enabled then, so a crisis
 * message always goes through and stops the reply (ChatController.send); any other typed text is held and sends by itself
 * once the reply is done ([ChatSession.submit] with holdWhileBusy, [HeldSend]). The hint says so ("Sends when Maya is
 * done"), instead of a Send that seems to do nothing.
 */
object ChatInputHint {
    const val TEST_TAG = "chat-held-hint"

    /** Shown while [busy] (a reply is being generated, checked or revealed) and the box has text in it. */
    fun showHeld(
        busy: Boolean,
        input: String,
    ): Boolean = busy && input.isNotBlank()
}
