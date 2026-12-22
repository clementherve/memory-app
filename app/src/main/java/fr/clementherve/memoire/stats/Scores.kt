package fr.clementherve.memoire.stats

import androidx.annotation.StringRes
import fr.clementherve.memoire.R
import fr.clementherve.memoire.content.Card
import fr.clementherve.memoire.data.ReviewLog

/** Right answers out of all the answers that measure memory: see [Scores.measured]. */
data class Score(val correct: Int, val total: Int) {
    val percent: Int get() = if (total == 0) 0 else correct * 100 / total
}

/** How easy something is for the user, from their share of right answers. Reviews aim at 90 %. */
enum class Grade(val minPercent: Int, @StringRes val label: Int) {
    A(90, R.string.grade_a),
    B(80, R.string.grade_b),
    C(70, R.string.grade_c),
    D(55, R.string.grade_d),
    E(0, R.string.grade_e);

    companion object {
        fun of(percent: Int): Grade = entries.first { percent >= it.minPercent }
    }
}

object Scores {
    /** Answers needed before a pack gets a grade, so that a few lucky ones do not set it. */
    const val MIN_ANSWERS = 10

    /**
     * The answers that measure memory: the first one of each card on a day, since later ones are
     * relearning, and not the first encounter with a card. [reviews] must be in time order.
     */
    fun measured(reviews: List<ReviewLog>): List<ReviewLog> =
        reviews.distinctBy { it.cardId to it.day }.filter { !it.isNew }

    /** Score of each item, all its cards together, by [Card.itemKey]. Items never scored are absent. */
    fun byItem(cards: List<Card>, reviews: List<ReviewLog>): Map<String, Score> {
        val items = cards.associate { it.id to it.itemKey }
        return measured(reviews).filter { it.cardId in items }.groupBy { items.getValue(it.cardId) }
            .mapValues { (_, answers) -> score(answers) }
    }

    fun byPack(reviews: List<ReviewLog>): Map<String, Score> =
        measured(reviews).groupBy { it.packId }.mapValues { (_, answers) -> score(answers) }

    /** Grade of a pack, null until it has enough answers. */
    fun grade(score: Score?): Grade? = score?.takeIf { it.total >= MIN_ANSWERS }?.let { Grade.of(it.percent) }

    private fun score(answers: List<ReviewLog>) = Score(answers.count { it.correct }, answers.size)
}
