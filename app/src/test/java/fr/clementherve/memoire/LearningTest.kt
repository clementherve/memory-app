package fr.clementherve.memoire

import fr.clementherve.memoire.content.AnswerMode
import fr.clementherve.memoire.content.Card
import fr.clementherve.memoire.content.CardFactory
import fr.clementherve.memoire.content.Keyboard
import fr.clementherve.memoire.content.PackEntries
import fr.clementherve.memoire.content.PackRepository
import fr.clementherve.memoire.data.ReviewLog
import fr.clementherve.memoire.session.StudyQueue
import fr.clementherve.memoire.stats.Grade
import fr.clementherve.memoire.stats.Score
import fr.clementherve.memoire.stats.Scores
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LearningTest {
    private fun card(item: String, template: String = "a") = Card(
        "p/$item/$template", "p", item, template, "q", listOf("r"), null, AnswerMode.AUTO, Keyboard.TEXT, 0,
    )

    private fun review(card: Card, day: Long, correct: Boolean, isNew: Boolean = false) =
        ReviewLog(card.id, card.packId, day, day, if (correct) 3 else 1, correct, isNew, false, 1000)

    @Test
    fun studiedCardIsAskedLaterAndItsReverseLaterStill() {
        val studied = card("1")
        val reverse = card("1", "b")
        val others = (2..9).map { card("$it") }
        val queue = StudyQueue.afterStudy(studied, listOf(reverse) + others) { true }
        assertEquals(3, queue.indexOf(studied))
        assertEquals(7, queue.indexOf(reverse))
        assertEquals(others, queue - setOf(studied, reverse))
    }

    @Test
    fun studiedCardIsKeptWhenFewCardsAreLeft() {
        val studied = card("1")
        assertEquals(listOf(studied), StudyQueue.afterStudy(studied, emptyList()) { true })
        // A reverse card already known is due on its own account and does not move.
        val known = card("1", "b")
        assertEquals(listOf(known, studied), StudyQueue.afterStudy(studied, listOf(known)) { false })
    }

    @Test
    fun scoresIgnoreFirstEncountersAndSameDayRepeats() {
        val a = card("1")
        val b = card("1", "b")
        val c = card("2")
        val reviews = listOf(
            review(a, 1, correct = false, isNew = true), review(a, 1, correct = true),
            review(a, 2, correct = false), review(a, 2, correct = true),
            review(a, 3, correct = true), review(b, 3, correct = true),
            review(c, 3, correct = true, isNew = true),
        )
        assertEquals(mapOf("p/1" to Score(2, 3)), Scores.byItem(listOf(a, b, c), reviews))
        assertEquals(mapOf("p" to Score(2, 3)), Scores.byPack(reviews))
        assertEquals(66, Score(2, 3).percent)
    }

    @Test
    fun packIsGradedOnceItHasEnoughAnswers() {
        assertEquals(null, Scores.grade(null))
        assertEquals(null, Scores.grade(Score(9, 9)))
        assertEquals(Grade.A, Scores.grade(Score(9, 10)))
        assertEquals(Grade.B, Scores.grade(Score(8, 10)))
        assertEquals(Grade.C, Scores.grade(Score(7, 10)))
        assertEquals(Grade.D, Scores.grade(Score(6, 10)))
        assertEquals(Grade.E, Scores.grade(Score(0, 10)))
    }

    @Test
    fun bundledTimelinesHaveEveryItemInOrder() {
        val packs = File("src/main/assets/packs").listFiles { f -> f.extension == "json" }.orEmpty()
            .map { PackRepository.parse(it.readText()) }.filter { it.timeline != null }
        assertEquals(setOf("histoire-france", "presidents", "presidents-usa"), packs.map { it.id }.toSet())
        packs.forEach { pack ->
            val entries = PackEntries.timeline(pack, CardFactory.cards(pack))
            assertEquals(pack.id, pack.items.size, entries.size)
            assertEquals(pack.id, entries.map { it.year!! }.sorted(), entries.map { it.year!! })
        }
        val history = packs.first { it.id == "histoire-france" }
        val entries = PackEntries.timeline(history, CardFactory.cards(history))
        assertEquals("52 av. J.-C.", entries.first().yearLabel)
        assertTrue(entries.all { it.hook != null })
        assertTrue(CardFactory.cards(history).all { it.hook != null })
    }
}
