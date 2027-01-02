package com.kokannadian.companion.chat.compliance

import java.time.LocalDate

/**
 * The neutral age screen's decision (STORE.md §6.3 R6, Play's "neutral age screen" advice): the user types a birth
 * year into an empty field (no preset, no example year, no hint of the cutoff). The year is used once, here, and is
 * never stored: only [AgeStore.ageConfirmedAdult] (+ the date the check was done) or [AgeStore.underAgeLocked] is kept.
 */
object AgeGate {
    /**
     * Ko's launch decision #8, the minimum age (docs/store/KO-DECISION-SHEET.md, docs/store/KO-DECISION-HOOKS.md).
     * The one place to change it: the gate, [ComplianceCopy]'s age lines and [SafetyProtocol]'s "Age" section all read it.
     */
    const val ADULT_AGE = 18
    private const val MAX_AGE = 120

    sealed interface Result {
        /** Not a plausible 4-digit year: ask again (nothing stored). */
        data object Invalid : Result

        /** Old enough whatever their birthday: confirm adult. */
        data object Adult : Result

        /** Born in the year that turns [ADULT_AGE] this year: ask whether their birthday has passed (neutral yes/no). */
        data object NeedsBirthday : Result

        data object UnderAge : Result
    }

    fun evaluate(
        birthYearText: String,
        today: LocalDate,
    ): Result {
        val t = birthYearText.trim()
        if (!Regex("\\d{4}").matches(t)) return Result.Invalid
        val year = t.toInt()
        val years = today.year - year
        if (years < 0 || years > MAX_AGE) return Result.Invalid
        return when {
            years > ADULT_AGE -> Result.Adult
            years == ADULT_AGE -> Result.NeedsBirthday
            else -> Result.UnderAge
        }
    }

    /** Answer to [Result.NeedsBirthday]: "Has your birthday this year already happened?" */
    fun withBirthday(hadBirthdayThisYear: Boolean): Result = if (hadBirthdayThisYear) Result.Adult else Result.UnderAge

    /**
     * R8 (build later; Play Age Signals): combines the user's own answer with a store age signal. The user's own
     * under-18 answer always wins, even over an adult signal (AB 1043); an under-18 signal blocks too.
     * [signalAdult] null = no signal available.
     */
    fun combine(
        userAnswer: Result,
        signalAdult: Boolean?,
    ): Result =
        when {
            userAnswer == Result.UnderAge -> Result.UnderAge
            signalAdult == false -> Result.UnderAge
            else -> userAnswer
        }

    /**
     * True only when [store] is present, holds a confirmed-adult flag, and has no under-age lock.
     * Unknown, missing, unconfirmed, or locked age fails closed (false).
     */
    fun isConfirmedAdult(store: AgeStore?): Boolean = store != null && store.ageConfirmedAdult && !store.underAgeLocked

    /** Applies a final [Result] to [store]. Never receives or stores the birth year. */
    fun record(
        result: Result,
        store: AgeStore,
        today: LocalDate,
    ) {
        when (result) {
            Result.Adult -> {
                if (store.underAgeLocked) return // changing the answer needs a data reset
                store.ageConfirmedAdult = true
                store.confirmedOn = today.toString()
            }
            Result.UnderAge -> {
                store.underAgeLocked = true
                store.ageConfirmedAdult = false
                store.confirmedOn = null
            }
            Result.Invalid, Result.NeedsBirthday -> Unit
        }
    }
}

/** Everything the age screen may persist. There is deliberately no field for a birth year or age. */
interface AgeStore {
    var ageConfirmedAdult: Boolean

    /** ISO date the age check was done (STORE.md R6: only `ageConfirmedAdult=true` and this date; never the birth year). */
    var confirmedOn: String?

    var underAgeLocked: Boolean
}

class InMemoryAgeStore : AgeStore {
    override var ageConfirmedAdult = false
    override var confirmedOn: String? = null
    override var underAgeLocked = false
}
