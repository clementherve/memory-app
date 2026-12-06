package fr.clementherve.memoire

import fr.clementherve.memoire.content.AnswerMode
import fr.clementherve.memoire.content.Card
import fr.clementherve.memoire.content.Keyboard
import fr.clementherve.memoire.data.CardState
import fr.clementherve.memoire.session.PlanRequest
import fr.clementherve.memoire.session.SessionPlanner
import fr.clementherve.memoire.session.Step
import fr.clementherve.memoire.stats.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlannerTest {
    private fun card(pack: String, i: Int) = Card(
        "$pack/$i/t", pack, "$i", "t", "q$i", listOf("a$i"), null, AnswerMode.AUTO, Keyboard.TEXT, i,
    )

    private val cards = (0 until 50).map { card("a", it) } + (0 until 50).map { card("b", it) }

    private fun state(card: Card, due: Long, stability: Double) =
        CardState(card.id, card.packId, stability, 5.0, due, due - 3, 1, 0)

    private fun request(minutes: Int, states: Map<String, CardState> = emptyMap(), allowance: Int = 10) =
        PlanRequest(minutes, 100, cards, states, allowance, true, true, (1..50).map { "w$it" }, random = Random(1))

    @Test
    fun shortSessionHasNoWarmupAndWordsAroundReviews() {
        val plan = SessionPlanner.plan(request(5))
        assertTrue(plan.steps.first() is Step.EncodeWords)
        assertTrue(plan.steps.last() is Step.RecallWords)
        assertTrue(plan.steps.none { it is Step.WarmupStep })
        assertEquals(10, plan.reviews!!.newCount)
    }

    @Test
    fun newCardsAlternateBetweenPacksAndRespectAllowance() {
        val plan = SessionPlanner.plan(request(10, allowance = 4))
        val queue = plan.reviews!!.cards
        assertEquals(listOf("a", "b", "a", "b"), queue.map { it.packId })
    }

    @Test
    fun dueCardsComeMostForgottenFirstAndBudgetCapsThem() {
        val states = cards.associate { it.id to state(it, 90, if (it.packId == "a") 1.0 else 50.0) }
        val plan = SessionPlanner.plan(request(5, states))
        val queue = plan.reviews!!.cards
        assertTrue(queue.size < cards.size)
        assertEquals("a", queue.first().packId)
        assertEquals(0, plan.reviews!!.newCount)
    }

    @Test
    fun secondSessionOfTheDayPractisesSeenCardsWeakOnesFirst() {
        // Ten cards learned today (due later), the rest seen long ago; no new card allowed.
        val learnedToday = cards.take(10).associate { it.id to CardState(it.id, it.packId, 1.0, 5.0, 101, 100, 1, 0) }
        val old = cards.drop(10).associate { it.id to state(it, 130, 60.0) }
        val weak = cards[7].id
        val plan = SessionPlanner.plan(request(5, learnedToday + old, allowance = 0).copy(weakToday = setOf(weak)))
        val reviews = plan.reviews!!
        assertTrue(reviews.practice)
        assertEquals(weak, reviews.cards.first().id)
        assertEquals(cards.take(10).map { it.id }.toSet(), reviews.cards.take(10).map { it.id }.toSet())
    }

    @Test
    fun firstSessionIsNotPractice() {
        assertTrue(!SessionPlanner.plan(request(10)).reviews!!.practice)
    }

    @Test
    fun interleaveKeepsEverything() {
        val out = SessionPlanner.interleave(cards.take(9), cards.drop(60).take(3))
        assertEquals(12, out.size)
        assertEquals(12, out.toSet().size)
    }

    @Test
    fun streaks() {
        assertEquals(3 to 4, StatsCalculator.streaks(setOf(1, 2, 3, 4, 8, 9, 10), 10))
        assertEquals(3 to 4, StatsCalculator.streaks(setOf(1, 2, 3, 4, 8, 9, 10), 11))
        assertEquals(0 to 4, StatsCalculator.streaks(setOf(1, 2, 3, 4, 8, 9, 10), 12))
    }
}

class StaircaseTest {
    @Test
    fun spanIsLongestCorrectLength() {
        val s = fr.clementherve.memoire.session.Staircase(4)
        s.record(true)   // 4 ok
        s.record(true)   // 5 ok
        s.record(false)  // 6 ko
        s.record(true)   // 6 ok
        s.record(false)  // 7 ko
        s.record(false)  // 7 ko
        assertTrue(s.finished)
        assertEquals(6, s.span)
    }

    @Test
    fun failingFromTheStartGivesOneBelow() {
        val s = fr.clementherve.memoire.session.Staircase(5)
        s.record(false); s.record(false)
        assertEquals(4, s.span)
    }
}
