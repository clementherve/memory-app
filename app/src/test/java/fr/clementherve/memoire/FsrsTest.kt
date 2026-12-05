package fr.clementherve.memoire

import fr.clementherve.memoire.srs.Fsrs
import fr.clementherve.memoire.srs.MemoryState
import fr.clementherve.memoire.srs.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsTest {
    private val fsrs = Fsrs()

    @Test
    fun retrievabilityIsNinetyPercentAfterStabilityDays() {
        assertEquals(0.9, fsrs.retrievability(10.0, 10.0), 1e-9)
        assertEquals(1.0, fsrs.retrievability(0.0, 10.0), 1e-9)
    }

    @Test
    fun intervalEqualsStabilityAtNinetyPercentRetention() {
        assertEquals(10, fsrs.nextInterval(10.0))
        assertEquals(1, fsrs.nextInterval(0.2))
    }

    @Test
    fun initialStateFollowsRating() {
        val again = fsrs.initial(Rating.AGAIN)
        val easy = fsrs.initial(Rating.EASY)
        assertEquals(Fsrs.DEFAULT_WEIGHTS[0], again.stability, 1e-9)
        assertEquals(Fsrs.DEFAULT_WEIGHTS[3], easy.stability, 1e-9)
        assertTrue(again.difficulty > easy.difficulty)
    }

    @Test
    fun successfulReviewsGrowStabilityAndFailureShrinksIt() {
        var state = fsrs.initial(Rating.GOOD)
        var elapsed = fsrs.nextInterval(state.stability).toDouble()
        repeat(4) {
            val next = fsrs.next(state, elapsed, Rating.GOOD)
            assertTrue("stability must grow", next.stability > state.stability)
            state = next
            elapsed = fsrs.nextInterval(state.stability).toDouble()
        }
        val lapsed = fsrs.next(state, elapsed, Rating.AGAIN)
        assertTrue(lapsed.stability < state.stability)
        assertTrue(lapsed.difficulty > state.difficulty)
    }

    @Test
    fun hardGivesShorterIntervalThanGoodThanEasy() {
        val s = MemoryState(10.0, 5.0)
        val hard = fsrs.next(s, 10.0, Rating.HARD).stability
        val good = fsrs.next(s, 10.0, Rating.GOOD).stability
        val easy = fsrs.next(s, 10.0, Rating.EASY).stability
        assertTrue(hard < good && good < easy)
    }
}
