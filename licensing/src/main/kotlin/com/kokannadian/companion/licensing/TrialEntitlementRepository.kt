package com.kokannadian.companion.licensing

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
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
 * @param onStoreError told about a failed store write (disk full, unreadable file); used by tests, the app passes nothing
 *   (no logging, STORE.md §6.3 R14). The write is skipped and the call returns normally: this runs on every ON_RESUME,
 *   so it must never crash the app. Nothing is granted on an error.
 */
class TrialEntitlementRepository(
    private val store: DataStore<Preferences>,
    private val clock: TrialClock,
    private val limits: TrialLimits = TrialConfig.DEFAULT,
    private val refreshEvery: Duration = 1.minutes,
    private val offlineGrace: java.time.Duration = OfflineGrace.DEFAULT,
    private val onStoreError: (Throwable) -> Unit = {},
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
        try {
            store.edit { prefs ->
                val advanced = TrialAccounting.advance(read(prefs), clock.sample())
                write(prefs, change(advanced))
            }
        } catch (e: IOException) {
            // includes CorruptionException; the stored state is left as it was
            onStoreError(e)
        }
    }

    companion object {
        /**
         * For the licensing DataStore: an unreadable file is replaced by an empty one (a fresh trial, never an unlock;
         * a real purchase comes back from the store on the next restore) instead of failing every read and write.
         */
        fun corruptionHandler(): ReplaceFileCorruptionHandler<Preferences> = ReplaceFileCorruptionHandler { emptyPreferences() }

        // Typed reads that never throw: a value stored with another type (an older build, a damaged file) reads as
        // absent, or is converted when it is a number of the other width. A non-boolean unlock flag is never an unlock.
        private fun Preferences.long(key: Preferences.Key<Long>): Long? = (asMap()[key] as? Number)?.toLong()

        private fun Preferences.int(key: Preferences.Key<Int>): Int? =
            (asMap()[key] as? Number)?.toLong()?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

        private fun Preferences.bool(key: Preferences.Key<Boolean>): Boolean? = asMap()[key] as? Boolean

        private val START_WALL = longPreferencesKey("trial_start_wall_ms")
        private val MAX_WALL_SEEN = longPreferencesKey("trial_max_wall_seen_ms")
        private val CONSUMED = longPreferencesKey("trial_consumed_ms")
        private val LAST_ELAPSED = longPreferencesKey("trial_last_elapsed_ms")
        private val LAST_BOOT = intPreferencesKey("trial_last_boot_count")
        private val MESSAGES = intPreferencesKey("trial_messages_used")
        private val UNLOCKED = booleanPreferencesKey("full_unlock_owned")
        private val UNLOCK_VERIFIED_AT = longPreferencesKey("full_unlock_verified_at_consumed_ms")

        private fun read(p: Preferences) =
            TrialState(
                startWallMillis = p.long(START_WALL),
                maxWallSeenMillis = p.long(MAX_WALL_SEEN) ?: 0,
                consumedMillis = p.long(CONSUMED) ?: 0,
                lastElapsedMillis = p.long(LAST_ELAPSED) ?: 0,
                lastBootCount = p.int(LAST_BOOT),
                messagesUsed = p.int(MESSAGES) ?: 0,
                unlocked = p.bool(UNLOCKED) ?: false,
                unlockVerifiedAtMillis = p.long(UNLOCK_VERIFIED_AT),
            )

        private fun write(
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
