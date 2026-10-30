package com.kokannadian.companion.app.safety

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.kokannadian.companion.chat.compliance.AgeStore
import com.kokannadian.companion.chat.compliance.AiNoticeStore
import com.kokannadian.companion.chat.compliance.CrisisReferralCounter

/**
 * App-private, never-backed-up (see backup_rules) flags for STORE.md §6.3:
 * - R6: `age_confirmed_adult` + the confirmation date only; the birth year is never stored.
 * - R2/R3: when the AI notice was last shown and when the user was last active (timestamps only, no text).
 * - R5: whether the onboarding notice was acknowledged.
 * - R13: how many times the crisis card was shown (a number, never the messages).
 */
class SafetyPrefs(
    context: Context,
) : AgeStore,
    AiNoticeStore,
    CrisisReferralCounter {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override var ageConfirmedAdult: Boolean
        get() = prefs.getBoolean(K_ADULT, false)
        set(v) = prefs.edit { putBoolean(K_ADULT, v) }

    override var confirmedOn: String?
        get() = prefs.getString(K_ADULT_ON, null)
        set(v) = prefs.edit { putString(K_ADULT_ON, v) }

    override var underAgeLocked: Boolean
        get() = prefs.getBoolean(K_UNDER_AGE, false)
        set(v) = prefs.edit { putBoolean(K_UNDER_AGE, v) }

    var noticeAcknowledged: Boolean
        get() = prefs.getBoolean(K_NOTICE_ACK, false)
        set(v) = prefs.edit { putBoolean(K_NOTICE_ACK, v) }

    override var lastActivityAt: Long?
        get() = prefs.getLong(K_LAST_ACTIVITY, -1L).takeIf { it >= 0 }
        set(v) = prefs.edit { if (v == null) remove(K_LAST_ACTIVITY) else putLong(K_LAST_ACTIVITY, v) }

    override var lastNoticeAt: Long?
        get() = prefs.getLong(K_LAST_NOTICE, -1L).takeIf { it >= 0 }
        set(v) = prefs.edit { if (v == null) remove(K_LAST_NOTICE) else putLong(K_LAST_NOTICE, v) }

    override val count: Int get() = prefs.getInt(K_CRISIS_COUNT, 0)

    @Synchronized
    override fun increment() = prefs.edit { putInt(K_CRISIS_COUNT, count + 1) }

    companion object {
        const val FILE = "safety"
        const val K_ADULT = "age_confirmed_adult"
        const val K_ADULT_ON = "age_confirmed_on"
        const val K_UNDER_AGE = "age_under_18_locked"
        const val K_NOTICE_ACK = "onboarding_notice_acknowledged"
        const val K_LAST_ACTIVITY = "last_activity_at"
        const val K_LAST_NOTICE = "ai_notice_last_shown_at"
        const val K_CRISIS_COUNT = "crisis_referrals_shown"

        @Volatile private var instance: SafetyPrefs? = null

        fun get(context: Context): SafetyPrefs = instance ?: synchronized(this) { instance ?: SafetyPrefs(context).also { instance = it } }
    }
}
