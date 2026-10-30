package com.kokannadian.companion.app.overlay.voice

import android.content.Context
import com.kokannadian.companion.app.onboarding.OnboardingPrefs
import com.kokannadian.companion.app.safety.SafetyGate
import com.kokannadian.companion.app.safety.SafetyPrefs
import com.kokannadian.companion.app.safety.SafetyStep

/**
 * The main chat's gate, reused for [PushToTalkActivity] (STORE.md §6.3 R5/R6): the same [SafetyGate] over the same
 * [SafetyPrefs] that `CompanionRoot` uses, then first-run onboarding. Until all of it is done, push-to-talk opens no mic,
 * records nothing and sends nothing; the activity sends the user to onboarding (MainActivity) instead.
 */
object PushToTalkGate {
    fun passed(
        step: SafetyStep,
        onboarded: Boolean,
    ): Boolean = step == SafetyStep.READY && onboarded

    fun passed(context: Context): Boolean {
        val safety = SafetyPrefs.get(context)
        return passed(SafetyGate.next(safety, safety.noticeAcknowledged), OnboardingPrefs(context).done)
    }
}
