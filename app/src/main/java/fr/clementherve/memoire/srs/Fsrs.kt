package fr.clementherve.memoire.srs

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** How well a card was recalled, on the FSRS scale. */
enum class Rating(val value: Int) { AGAIN(1), HARD(2), GOOD(3), EASY(4) }

/**
 * Memory state of one card. [stability] is the number of days after which the probability of
 * recall falls to 90 %; [difficulty] runs from 1 (easy) to 10 (hard).
 */
data class MemoryState(val stability: Double, val difficulty: Double)

/**
 * FSRS-5 scheduler (Free Spaced Repetition Scheduler, J. Ye et al.), the algorithm Anki uses since
 * version 23.10. It models the forgetting curve of each card and schedules the next review for the
 * day its predicted recall probability falls to [desiredRetention].
 *
 * Intervals are in whole days: same-day relearning is handled by the session, not here.
 */
class Fsrs(
    private val w: DoubleArray = DEFAULT_WEIGHTS,
    private val desiredRetention: Double = 0.9,
    private val maximumInterval: Int = 36500,
) {
    init {
        require(w.size >= 19) { "FSRS-5 needs 19 weights" }
    }

    /** Probability of recalling a card of the given [stability], [elapsedDays] after the last review. */
    fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1.0 + FACTOR * elapsedDays / stability).pow(DECAY)

    /** Interval in days after which recall probability falls to the desired retention. */
    fun nextInterval(stability: Double): Int {
        val raw = stability / FACTOR * (desiredRetention.pow(1.0 / DECAY) - 1.0)
        return raw.roundToInt().coerceIn(1, maximumInterval)
    }

    /** State after the very first review of a new card. */
    fun initial(rating: Rating): MemoryState =
        MemoryState(stability = initialStability(rating), difficulty = initialDifficulty(rating))

    /** State after reviewing a card that was last reviewed [elapsedDays] days ago. */
    fun next(state: MemoryState, elapsedDays: Double, rating: Rating): MemoryState {
        val r = retrievability(max(elapsedDays, 0.0), state.stability)
        val difficulty = nextDifficulty(state.difficulty, rating)
        val stability = if (elapsedDays < 1.0) {
            // Reviewed again the same day: FSRS-5 short-term stability update.
            state.stability * exp(w[17] * (rating.value - 3 + w[18]))
        } else if (rating == Rating.AGAIN) {
            forgetStability(state.difficulty, state.stability, r)
        } else {
            recallStability(state.difficulty, state.stability, r, rating)
        }
        return MemoryState(stability.coerceIn(MIN_STABILITY, maximumInterval.toDouble()), difficulty)
    }

    private fun initialStability(rating: Rating) = max(w[rating.value - 1], MIN_STABILITY)

    private fun initialDifficulty(rating: Rating) =
        (w[4] - exp(w[5] * (rating.value - 1)) + 1.0).coerceIn(1.0, 10.0)

    private fun nextDifficulty(d: Double, rating: Rating): Double {
        val delta = -w[6] * (rating.value - 3)
        val damped = d + delta * (10.0 - d) / 9.0
        // Mean reversion towards the difficulty of a card first rated Easy.
        val reverted = w[7] * initialDifficulty(Rating.EASY) + (1.0 - w[7]) * damped
        return reverted.coerceIn(1.0, 10.0)
    }

    private fun recallStability(d: Double, s: Double, r: Double, rating: Rating): Double {
        val hardPenalty = if (rating == Rating.HARD) w[15] else 1.0
        val easyBonus = if (rating == Rating.EASY) w[16] else 1.0
        return s * (1.0 + exp(w[8]) * (11.0 - d) * s.pow(-w[9]) * (exp(w[10] * (1.0 - r)) - 1.0) *
            hardPenalty * easyBonus)
    }

    private fun forgetStability(d: Double, s: Double, r: Double): Double {
        val sf = w[11] * d.pow(-w[12]) * ((s + 1.0).pow(w[13]) - 1.0) * exp(w[14] * (1.0 - r))
        return min(sf, s)
    }

    companion object {
        const val DECAY = -0.5
        const val FACTOR = 19.0 / 81.0
        const val MIN_STABILITY = 0.01

        /** FSRS-5 default weights, fitted on millions of Anki reviews. */
        val DEFAULT_WEIGHTS = doubleArrayOf(
            0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575, 0.1192,
            1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621,
        )
    }
}
