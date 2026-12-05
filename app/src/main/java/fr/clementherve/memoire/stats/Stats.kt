package fr.clementherve.memoire.stats

import fr.clementherve.memoire.content.LoadedPack
import fr.clementherve.memoire.data.CardState
import fr.clementherve.memoire.data.ExerciseResult
import fr.clementherve.memoire.data.ReviewLog
import fr.clementherve.memoire.data.SessionLog

data class PackProgress(
    val packId: String,
    val title: String,
    val total: Int,
    val unseen: Int,
    val learning: Int,
    /** Cards whose stability is at least [MASTERED_DAYS]: recall still ~90 % after three weeks. */
    val mastered: Int,
)

data class Point(val day: Long, val value: Double)

data class StatsSummary(
    val currentStreak: Int,
    val bestStreak: Int,
    val activeDays: Int,
    val totalMinutes: Long,
    val totalReviews: Int,
    /** Share of reviews (not first encounters) answered correctly over the last 30 days, or null. */
    val retention30: Double?,
    /** Answers per day over the last 30 days, oldest first. */
    val reviewsPerDay: List<Point>,
    /** Cards falling due on each of the next 7 days, today first (including overdue ones). */
    val forecast: List<Point>,
    val packs: List<PackProgress>,
    /** Exercise id to its scores over time. */
    val exercises: Map<String, List<Point>>,
)

const val MASTERED_DAYS = 21.0

object StatsCalculator {

    fun compute(
        today: Long,
        packs: List<LoadedPack>,
        states: Map<String, CardState>,
        reviews: List<ReviewLog>,
        exercises: List<ExerciseResult>,
        sessions: List<SessionLog>,
    ): StatsSummary {
        val activeDays = (sessions.map { it.day } + reviews.map { it.day }).toSortedSet()
        val (current, best) = streaks(activeDays, today)

        // Only the first answer of a card on a day measures memory; later ones are relearning.
        val firstOfDay = reviews.distinctBy { it.cardId to it.day }
        val recent = firstOfDay.filter { it.day > today - 30 && !it.isNew }
        val retention = if (recent.isEmpty()) null else recent.count { it.correct }.toDouble() / recent.size

        val perDay = reviews.filter { it.day > today - 30 }.groupingBy { it.day }.eachCount()
        val reviewsPerDay = (today - 29..today).map { Point(it, (perDay[it] ?: 0).toDouble()) }

        val forecast = (0 until 7).map { offset ->
            val day = today + offset
            val count = states.values.count { if (offset == 0) it.dueDay <= day else it.dueDay == day }
            Point(day, count.toDouble())
        }

        val packProgress = packs.map { loaded ->
            var unseen = 0
            var learning = 0
            var mastered = 0
            loaded.cards.forEach { card ->
                val s = states[card.id]
                when {
                    s == null -> unseen++
                    s.stability >= MASTERED_DAYS -> mastered++
                    else -> learning++
                }
            }
            PackProgress(loaded.pack.id, loaded.pack.title, loaded.cards.size, unseen, learning, mastered)
        }

        val exerciseSeries = exercises.groupBy { it.exercise }
            .mapValues { (_, results) -> results.map { Point(it.day, it.score) } }

        return StatsSummary(
            currentStreak = current,
            bestStreak = best,
            activeDays = activeDays.size,
            totalMinutes = sessions.sumOf { it.durationMs } / 60_000,
            totalReviews = reviews.size,
            retention30 = retention,
            reviewsPerDay = reviewsPerDay,
            forecast = forecast,
            packs = packProgress,
            exercises = exerciseSeries,
        )
    }

    /** Current streak (still alive if the last active day is today or yesterday) and best streak. */
    fun streaks(days: Set<Long>, today: Long): Pair<Int, Int> {
        val sorted = days.sorted()
        var best = 0
        var run = 0
        var previous: Long? = null
        for (day in sorted) {
            run = if (previous != null && day == previous + 1) run + 1 else 1
            best = maxOf(best, run)
            previous = day
        }
        var current = 0
        var day = if (today in days) today else today - 1
        while (day in days) {
            current++
            day--
        }
        return current to best
    }
}
