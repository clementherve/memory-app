package fr.clementherve.memoire

import fr.clementherve.memoire.data.CardState
import fr.clementherve.memoire.data.ReviewLog
import fr.clementherve.memoire.session.NewCardPace
import fr.clementherve.memoire.session.SessionPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewCardPaceTest {
    private val today = 100L
    private val seconds = SessionPlanner.reviewSeconds(10, warmup = true, wordRecall = true)

    /** 100 answers over the last days, [percent] of them right. */
    private fun answers(percent: Int) = (0 until 100).map {
        ReviewLog("p/$it/t", "p", today - 1 - it % 10, it.toLong(), 3, it < percent, false, true, 1000)
    }.sortedBy { it.day }

    private fun states(count: Int, due: Long = today, last: Long = today - 5) =
        (0 until count).map { CardState("p/$it/t", "p", 5.0, 5.0, due, last, 1, 0) }

    private fun pace(states: List<CardState>, reviews: List<ReviewLog>) =
        NewCardPace.compute(today, seconds, states, reviews)

    @Test
    fun startsAtAModeratePace() {
        val p = pace(emptyList(), emptyList())
        assertEquals(330, seconds)
        assertEquals(7, p.newCards)
        assertEquals(null, p.successPercent)
    }

    @Test
    fun followsRecentSuccess() {
        val counts = listOf(50, 70, 80, 90, 100).map { pace(emptyList(), answers(it)).newCards }
        assertEquals(listOf(2, 3, 6, 8, 10), counts)
        assertEquals(80, pace(emptyList(), answers(80)).successPercent)
    }

    @Test
    fun slowsDownAsReviewsFillTheSessions() {
        // The week holds 7 * 33 = 231 reviews.
        val counts = listOf(0, 100, 170, 231, 400).map { pace(states(it), answers(90)).newCards }
        assertEquals(counts.sortedDescending(), counts)
        assertEquals(counts[0], counts[1])
        assertTrue(counts[2] in 1 until counts[0])
        assertEquals(0, counts[3])
        assertEquals(0, counts[4])
    }

    @Test
    fun doesNotMoveDuringTheDay() {
        val before = pace(states(170), answers(80))
        // Everything reviewed and rescheduled, badly, plus five cards introduced today.
        val fresh = (0 until 5).map { CardState("n/$it/t", "n", 1.0, 5.0, today + 1, today, 1, 0) }
        val log = answers(80) +
            (0 until 170).map { ReviewLog("p/$it/t", "p", today, 1000L + it, 1, false, false, true, 1000) } +
            fresh.map { ReviewLog(it.cardId, "n", today, 2000, 3, true, true, false, 1000) }
        assertEquals(before, pace(states(170, due = today + 30, last = today) + fresh, log))
    }
}
