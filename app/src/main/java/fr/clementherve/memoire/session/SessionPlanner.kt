package fr.clementherve.memoire.session

import androidx.annotation.StringRes
import fr.clementherve.memoire.R
import fr.clementherve.memoire.content.Card
import fr.clementherve.memoire.data.CardState
import fr.clementherve.memoire.srs.Fsrs
import kotlin.random.Random

/** Working-memory exercises. To add one: a value here, a screen in ui/exercises, a branch in SessionScreen. */
enum class Warmup(val id: String, @StringRes val title: Int, @StringRes val description: Int) {
    DIGITS_FORWARD("digits_forward", R.string.warmup_digits_forward_title, R.string.warmup_digits_forward_desc),
    DIGITS_BACKWARD("digits_backward", R.string.warmup_digits_backward_title, R.string.warmup_digits_backward_desc),
    CORSI("corsi", R.string.warmup_corsi_title, R.string.warmup_corsi_desc),
}

sealed interface Step {
    data class EncodeWords(val words: List<String>) : Step
    data class WarmupStep(val warmup: Warmup) : Step
    /** [practice]: nothing was due nor new, so the cards are extra practice on cards already seen. */
    data class Reviews(val cards: List<Card>, val newCount: Int, val practice: Boolean = false) : Step
    data class RecallWords(val words: List<String>) : Step
}

data class SessionPlan(val minutes: Int, val steps: List<Step>) {
    val reviews: Step.Reviews? get() = steps.filterIsInstance<Step.Reviews>().firstOrNull()
    val isEmpty: Boolean get() = steps.isEmpty()
}

data class PlanRequest(
    val minutes: Int,
    val today: Long,
    /** Cards of the enabled packs. */
    val cards: List<Card>,
    val states: Map<String, CardState>,
    /** New cards still allowed today. */
    val newAllowance: Int,
    val warmupEnabled: Boolean,
    val wordRecallEnabled: Boolean,
    val wordPool: List<String>,
    /** Cards whose last answer today was wrong or hard, practised first when nothing else is left. */
    val weakToday: Set<String> = emptySet(),
    val random: Random = Random.Default,
)

/**
 * Builds the daily session within a time budget: words to remember first, a working-memory
 * warm-up, the reviews most at risk of being forgotten, new cards if time remains, and recall of the
 * words last, so that several minutes separate encoding from recall.
 */
object SessionPlanner {
    const val SECONDS_PER_REVIEW = 10
    const val SECONDS_PER_NEW = 20
    const val SECONDS_PER_WARMUP = 150
    const val SECONDS_PER_WORD = 6

    private val fsrs = Fsrs()

    fun wordCount(minutes: Int) = when {
        minutes <= 5 -> 8
        minutes <= 10 -> 10
        else -> 15
    }

    fun warmupCount(minutes: Int) = when {
        minutes < 10 -> 0
        minutes < 20 -> 1
        else -> 2
    }

    /** Time left for cards in a session of [minutes], once the exercises are taken out. */
    fun reviewSeconds(minutes: Int, warmup: Boolean, wordRecall: Boolean): Int =
        minutes * 60 -
            (if (wordRecall) wordCount(minutes) * SECONDS_PER_WORD * 2 else 0) -
            (if (warmup) warmupCount(minutes) * SECONDS_PER_WARMUP else 0)

    fun plan(req: PlanRequest): SessionPlan {
        var budget = req.minutes * 60
        val words = if (req.wordRecallEnabled) {
            req.wordPool.shuffled(req.random).take(wordCount(req.minutes))
        } else {
            emptyList()
        }
        budget -= words.size * SECONDS_PER_WORD * 2

        val warmups = if (req.warmupEnabled) {
            val start = Math.floorMod(req.today, Warmup.entries.size.toLong()).toInt()
            List(warmupCount(req.minutes)) { Warmup.entries[(start + it) % Warmup.entries.size] }
        } else {
            emptyList()
        }
        budget -= warmups.size * SECONDS_PER_WARMUP

        val due = dueCards(req.cards, req.states, req.today)
        val reviews = due.take((budget / SECONDS_PER_REVIEW).coerceAtLeast(if (due.isEmpty()) 0 else 5))
        budget -= reviews.size * SECONDS_PER_REVIEW

        val newCards = newCards(req.cards, req.states)
            .take(minOf(req.newAllowance, (budget / SECONDS_PER_NEW).coerceAtLeast(0)))

        var queue = interleave(reviews, newCards)
        // Nothing due nor new (a second session the same day): practise cards already seen.
        val practice = queue.isEmpty()
        if (practice) {
            queue = practiceCards(req.cards, req.states, req.today, req.weakToday, req.random)
                .take((budget / SECONDS_PER_REVIEW).coerceAtLeast(5))
        }
        val steps = buildList {
            if (words.isNotEmpty()) add(Step.EncodeWords(words))
            warmups.forEach { add(Step.WarmupStep(it)) }
            if (queue.isNotEmpty()) add(Step.Reviews(queue, newCards.size, practice))
            if (words.isNotEmpty()) add(Step.RecallWords(words))
        }
        return SessionPlan(req.minutes, steps)
    }

    /** Cards due today or earlier, those most likely to be forgotten first. */
    fun dueCards(cards: List<Card>, states: Map<String, CardState>, today: Long): List<Card> =
        cards.mapNotNull { card -> states[card.id]?.takeIf { it.dueDay <= today }?.let { card to it } }
            .sortedBy { (_, s) -> fsrs.retrievability((today - s.lastReviewDay).toDouble(), s.stability) }
            .map { it.first }

    /**
     * Cards already seen, for extra practice: those failed or hard today first, then the least
     * likely to be remembered, so today's new cards come before well-known ones.
     */
    fun practiceCards(
        cards: List<Card>,
        states: Map<String, CardState>,
        today: Long,
        weakToday: Set<String>,
        random: Random = Random.Default,
    ): List<Card> =
        cards.mapNotNull { card -> states[card.id]?.let { card to it } }
            .shuffled(random)
            .sortedWith(
                compareBy<Pair<Card, CardState>> { (c, _) -> c.id !in weakToday }
                    .thenBy { (_, s) -> s.lastReviewDay != today }
                    .thenBy { (_, s) -> fsrs.retrievability((today - s.lastReviewDay).toDouble(), s.stability) },
            )
            .map { it.first }

    /** Unseen cards, alternating between packs, each pack in its own order. */
    fun newCards(cards: List<Card>, states: Map<String, CardState>): List<Card> {
        val byPack = cards.filter { it.id !in states }
            .groupBy { it.packId }
            .values
            .map { it.sortedBy { c -> c.order }.iterator() }
        val out = mutableListOf<Card>()
        while (byPack.any { it.hasNext() }) {
            byPack.forEach { if (it.hasNext()) out += it.next() }
        }
        return out
    }

    /** Spreads new cards evenly among reviews so the session does not end with only unknown cards. */
    fun interleave(reviews: List<Card>, newCards: List<Card>): List<Card> {
        if (newCards.isEmpty()) return reviews
        if (reviews.isEmpty()) return newCards
        val out = ArrayList<Card>(reviews.size + newCards.size)
        val step = (reviews.size + newCards.size).toDouble() / newCards.size
        var r = 0
        var n = 0
        for (i in 0 until reviews.size + newCards.size) {
            val newDue = n < newCards.size && i >= (n * step + step / 2).toInt()
            if ((newDue || r >= reviews.size) && n < newCards.size) out += newCards[n++] else out += reviews[r++]
        }
        return out
    }
}
