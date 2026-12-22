package fr.clementherve.memoire.session

import fr.clementherve.memoire.content.Card

/** Order of the questions once a new card has been shown with its answer. */
object StudyQueue {
    /** Cards placed between reading a new card and being asked it, when enough are left. */
    const val GAP = 3

    /**
     * Puts [card] back a few places down the queue. The other new cards of the same item, whose
     * answer has just been given away too, are moved further down, [GAP] cards apart.
     */
    fun afterStudy(card: Card, rest: List<Card>, isNew: (Card) -> Boolean): List<Card> {
        val (siblings, others) = rest.partition { it.itemKey == card.itemKey && isNew(it) }
        val out = others.toMutableList()
        var position = GAP
        (listOf(card) + siblings).forEach {
            out.add(minOf(position, out.size), it)
            position += GAP + 1
        }
        return out
    }
}
