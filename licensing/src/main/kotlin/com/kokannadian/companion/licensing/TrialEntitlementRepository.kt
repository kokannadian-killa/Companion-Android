package com.kokannadian.companion.licensing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * [EntitlementRepository] backed by a Preferences DataStore; the rules live in [TrialAccounting].
 * On Android, get one from `Context.trialEntitlementRepository()` (see android/TrialDataStore.kt).
 *
 * Reads never write: [entitlement] evaluates the stored state advanced to "now" in memory. Writes happen in
 * [checkpoint], [recordMessage] and [setUnlocked], each of which first advances and stores the time used.
 *
 * @param refreshEvery how often [entitlement] re-checks the clock so a running app notices the trial ending.
 * @param offlineGrace how long a cached unlock stays valid without a new store confirmation ([OfflineGrace]).
 */
class TrialEntitlementRepository(
    private val store: DataStore<Preferences>,
    private val clock: TrialClock,
    private val limits: TrialLimits = TrialConfig.DEFAULT,
    private val refreshEvery: Duration = 1.minutes,
    private val offlineGrace: java.time.Duration = OfflineGrace.DEFAULT,
) : EntitlementRepository {
    init {
        require(!offlineGrace.isNegative && !offlineGrace.isZero) { "Offline grace must be positive" }
    }

    private val ticks: Flow<Unit> =
        flow {
            while (true) {
                emit(Unit)
                delay(refreshEvery)
            }
        }

    override val entitlement: Flow<Entitlement> =
        store.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .combine(ticks) { prefs, _ -> evaluate(prefs) }
            .distinctUntilChanged()

    override suspend fun recordMessage() =
        update { state ->
            if (TrialAccounting.unlockValid(state, offlineGrace)) state else TrialAccounting.recordMessage(state)
        }

    override suspend fun checkpoint() = update { it }

    private fun evaluate(prefs: Preferences): Entitlement =
        TrialAccounting.evaluate(TrialAccounting.advance(read(prefs), clock.sample()), limits, offlineGrace)

    override suspend fun setUnlocked(unlocked: Boolean) = update { TrialAccounting.setUnlocked(it, unlocked) }

    private suspend fun update(change: (TrialState) -> TrialState) {
        store.edit { prefs ->
            val advanced = TrialAccounting.advance(read(prefs), clock.sample())
            write(prefs, change(advanced))
        }
    }

    private companion object {
        val START_WALL = longPreferencesKey("trial_start_wall_ms")
        val MAX_WALL_SEEN = longPreferencesKey("trial_max_wall_seen_ms")
        val CONSUMED = longPreferencesKey("trial_consumed_ms")
        val LAST_ELAPSED = longPreferencesKey("trial_last_elapsed_ms")
        val LAST_BOOT = intPreferencesKey("trial_last_boot_count")
        val MESSAGES = intPreferencesKey("trial_messages_used")
        val UNLOCKED = booleanPreferencesKey("full_unlock_owned")
        val UNLOCK_VERIFIED_AT = longPreferencesKey("full_unlock_verified_at_consumed_ms")

        fun read(p: Preferences) =
            TrialState(
                startWallMillis = p[START_WALL],
                maxWallSeenMillis = p[MAX_WALL_SEEN] ?: 0,
                consumedMillis = p[CONSUMED] ?: 0,
                lastElapsedMillis = p[LAST_ELAPSED] ?: 0,
                lastBootCount = p[LAST_BOOT],
                messagesUsed = p[MESSAGES] ?: 0,
                unlocked = p[UNLOCKED] ?: false,
                unlockVerifiedAtMillis = p[UNLOCK_VERIFIED_AT],
            )

        fun write(
            p: MutablePreferences,
            s: TrialState,
        ) {
            if (s.startWallMillis == null) p.remove(START_WALL) else p[START_WALL] = s.startWallMillis
            p[MAX_WALL_SEEN] = s.maxWallSeenMillis
            p[CONSUMED] = s.consumedMillis
            p[LAST_ELAPSED] = s.lastElapsedMillis
            if (s.lastBootCount == null) p.remove(LAST_BOOT) else p[LAST_BOOT] = s.lastBootCount
            p[MESSAGES] = s.messagesUsed
            p[UNLOCKED] = s.unlocked
            if (s.unlockVerifiedAtMillis == null) p.remove(UNLOCK_VERIFIED_AT) else p[UNLOCK_VERIFIED_AT] = s.unlockVerifiedAtMillis
        }
    }
}
