package com.kokannadian.companion.app.chat

import java.util.concurrent.ConcurrentHashMap

/**
 * The texts whose Send is still being decided (crisis check, the hold during a reply, the trial count write). The
 * input box keeps the text until then, so a double tap on Send arrives as the same text again: [start] says no to it,
 * and it is sent and counted once. Once [done], the same words are a new message.
 */
class InFlightSends {
    private val texts: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** True if [text] wasn't already being decided (go ahead), false for a repeat tap (drop it). */
    fun start(text: String): Boolean = texts.add(text)

    fun done(text: String) {
        texts.remove(text)
    }
}
