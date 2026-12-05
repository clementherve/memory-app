package fr.clementherve.memoire

import fr.clementherve.memoire.content.AnswerChecker
import fr.clementherve.memoire.content.CardFactory
import fr.clementherve.memoire.content.Distractors
import fr.clementherve.memoire.content.PackRepository
import fr.clementherve.memoire.content.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentTest {
    private val sample = PackRepository.parse(
        """
        {"id":"test","title":"Test","templates":[
          {"id":"a","prompt":"Capitale de {pays} ?","answer":"{capitale}"},
          {"id":"b","prompt":"{capitale} est la capitale de ?","answer":"{pays}","info":"{note}"}],
         "items":[
          {"id":"fr","pays":"France","capitale":"Paris","note":"Depuis 987"},
          {"id":"es","pays":"Espagne","capitale":"Madrid"},
          {"id":"us","pays":"États-Unis","capitale":"Washington|Washington D.C."}]}
        """,
    )

    @Test
    fun cardsAreGeneratedForEveryItemAndTemplate() {
        val cards = CardFactory.cards(sample)
        assertEquals(6, cards.size)
        val us = cards.first { it.id == "test/us/a" }
        assertEquals(listOf("Washington", "Washington D.C."), us.answers)
        assertEquals("Depuis 987", cards.first { it.id == "test/fr/b" }.info)
        assertEquals(null, cards.first { it.id == "test/es/b" }.info)
        assertTrue(CardFactory.validate(sample).isEmpty())
    }

    @Test
    fun answerCheckingIsTolerant() {
        assertEquals(Verdict.CORRECT, AnswerChecker.check(" paris ", listOf("Paris")))
        assertEquals(Verdict.CORRECT, AnswerChecker.check("saint étienne", listOf("Saint-Étienne")))
        assertEquals(Verdict.ALMOST, AnswerChecker.check("saint etienne", listOf("Saint-Étienne")))
        assertEquals(Verdict.ALMOST, AnswerChecker.check("Etats Unis", listOf("États-Unis")))
        assertEquals(Verdict.ALMOST, AnswerChecker.check("Marseile", listOf("Marseille")))
        assertEquals(Verdict.WRONG, AnswerChecker.check("Lyon", listOf("Marseille")))
        assertEquals(Verdict.WRONG, AnswerChecker.check("1788", listOf("1789")))
        assertEquals(Verdict.CORRECT, AnswerChecker.check("perro", listOf("el perro"), listOf("el ")))
        assertEquals(Verdict.CORRECT, AnswerChecker.check("Washington DC", listOf("Washington", "Washington D.C.")))
    }

    @Test
    fun numericDistractorsAreClose() {
        val pack = PackRepository.parse(
            """{"id":"d","title":"D","templates":[{"id":"y","prompt":"{e}","answer":"{y}"}],
            "items":[{"id":"1","e":"a","y":"1789"},{"id":"2","e":"b","y":"1790"},{"id":"3","e":"c","y":"1791"},
            {"id":"4","e":"d","y":"1792"},{"id":"5","e":"e","y":"1800"},{"id":"6","e":"f","y":"1801"},
            {"id":"7","e":"g","y":"1802"},{"id":"8","e":"h","y":"1803"},{"id":"9","e":"i","y":"1804"},
            {"id":"10","e":"j","y":"1805"},{"id":"11","e":"k","y":"500"}]}""",
        )
        val cards = CardFactory.cards(pack)
        val options = Distractors.pick(cards.first(), cards)
        assertEquals(3, options.size)
        assertFalse(options.contains("1789"))
        assertFalse(options.contains("500"))
    }

    @Test
    fun bundledPacksAreValid() {
        val dir = File("src/main/assets/packs")
        val files = dir.listFiles { f -> f.extension == "json" }.orEmpty()
        assertTrue("no bundled pack found in ${dir.absolutePath}", files.isNotEmpty())
        val ids = mutableSetOf<String>()
        files.forEach { file ->
            val pack = PackRepository.parse(file.readText())
            assertEquals("${file.name}: ${CardFactory.validate(pack)}", emptyList<String>(), CardFactory.validate(pack))
            assertTrue("duplicate pack id ${pack.id}", ids.add(pack.id))
            // Every item must yield a card for every template, or a field is misspelled.
            assertEquals(file.name, pack.items.size * pack.templates.size, CardFactory.cards(pack).size)
        }
    }
}
