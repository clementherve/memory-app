package fr.clementherve.memoire.session

import fr.clementherve.memoire.data.CardState
import fr.clementherve.memoire.data.ReviewLog
import fr.clementherve.memoire.stats.Scores
import kotlin.math.roundToInt

/** New cards suggested for a day, with the two figures it comes from. */
data class Pace(
    val newCards: Int,
    /** Recent share of right answers, in percent, or null when there are none yet. */
    val successPercent: Int?,
    /** Reviews falling due this week, in percent of what the daily sessions can hold. */
    val loadPercent: Int,
)

/**
 * Automatic number of new cards per day. It starts from half of the session's review time, then
 * follows recent success (full pace at 90 % of right answers, a trickle at 60 %) and slows down to
 * nothing as the reviews due this week fill the sessions.
 *
 * It only relies on what was known when the day began, so that it does not move during a session.
 */
object NewCardPace {
    const val DAYS = 14
    private const val WEEK = 7
    private const val MIN_NEW = 2
    private const val MAX_FACTOR = 1.25

    // Until there are enough answers, success is pulled towards an ordinary 85 %.
    private const val PRIOR_SUCCESS = 0.85
    private const val PRIOR_ANSWERS = 10

    /** [states] are those of the enabled packs' cards; [reviews] must be in time order. */
    fun compute(
        today: Long,
        reviewSeconds: Int,
        states: Collection<CardState>,
        reviews: List<ReviewLog>,
    ): Pace {
        val recent = Scores.measured(reviews).filter { it.day in today - DAYS until today }
        val correct = recent.count { it.correct }
        val success = (correct + PRIOR_SUCCESS * PRIOR_ANSWERS) / (recent.size + PRIOR_ANSWERS)
        val factor = ((success - 0.6) / 0.3).coerceIn(0.0, MAX_FACTOR)

        // Cards already reviewed today were due this morning; those introduced today were not.
        val newToday = reviews.filter { it.day == today && it.isNew }.map { it.cardId }.toSet()
        val due = states.count { it.cardId !in newToday && (it.dueDay < today + WEEK || it.lastReviewDay == today) }
        val capacity = WEEK * reviewSeconds / SessionPlanner.SECONDS_PER_REVIEW
        val load = due.toDouble() / capacity.coerceAtLeast(1)
        // Full pace while reviews take less than half of the sessions, none once they fill them.
        val room = ((1 - load) / 0.5).coerceIn(0.0, 1.0)

        val base = reviewSeconds / 2.0 / SessionPlanner.SECONDS_PER_NEW
        val paced = (base * factor).coerceAtLeast(MIN_NEW.toDouble())
        return Pace(
            newCards = (paced * room).roundToInt(),
            successPercent = if (recent.isEmpty()) null else correct * 100 / recent.size,
            loadPercent = (load * 100).roundToInt(),
        )
    }
}
