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

class GitHubPacksTest {
    @Test
    fun parsesAddressForms() {
        val p = fr.clementherve.memoire.content.GitHubPacks.Companion
        assertEquals(fr.clementherve.memoire.content.RepoRef("me", "packs", null, ""), p.parse("me/packs"))
        assertEquals(fr.clementherve.memoire.content.RepoRef("me", "packs", null, ""), p.parse("https://github.com/me/packs.git/"))
        assertEquals(
            fr.clementherve.memoire.content.RepoRef("me", "packs", "main", "fr/histoire"),
            p.parse("https://github.com/me/packs/tree/main/fr/histoire"),
        )
        assertEquals(
            fr.clementherve.memoire.content.RepoRef("me", "packs", "main", "a/b.json"),
            p.parse("github.com/me/packs/blob/main/a/b.json"),
        )
        assertEquals(
            fr.clementherve.memoire.content.RepoRef("me", "packs", "dev", "b.json"),
            p.parse("https://raw.githubusercontent.com/me/packs/dev/b.json"),
        )
        assertEquals(null, p.parse("me"))
        assertEquals(null, p.parse("https://github.com/me/packs/issues/3"))
        assertEquals(null, p.parse("../../etc/passwd"))
    }

    @Test
    fun findsJsonFilesAndFallsBackToPacksFolder() {
        val good = """{"id":"x","title":"X","templates":[{"id":"t","prompt":"{a}","answer":"{b}"}],"items":[{"id":"1","a":"q","b":"r"}]}"""
        val responses = mapOf(
            "https://api.github.com/repos/me/repo/contents/" to
                """[{"type":"file","name":"README.md","download_url":"u0"},{"type":"dir","name":"packs","path":"packs"}]""",
            "https://api.github.com/repos/me/repo/contents/packs" to
                """[{"type":"file","name":"b.json","download_url":"u2"},{"type":"file","name":"a.json","download_url":"u1"}]""",
            "u1" to good,
            "u2" to "{ not json",
        )
        val source = fr.clementherve.memoire.content.GitHubPacks { url -> responses.getValue(url) }
        val found = source.find("me/repo") { text -> PackRepository.parse(text) }
        assertEquals(listOf("a.json", "b.json"), found.map { it.fileName })
        assertTrue(found[0].valid)
        assertFalse(found[1].valid)
    }
}

class GroupedDistractorsTest {
    @Test
    fun distractorsComeFromTheSameGroupFirst() {
        val pack = PackRepository.parse(
            """{"id":"f","title":"F","templates":[{"id":"t","prompt":"{q}","answer":"{a}","distractorsFrom":"c","largePrompt":true}],
            "items":[{"id":"1","q":"x1","a":"A1","c":"eu"},{"id":"2","q":"x2","a":"A2","c":"eu"},{"id":"3","q":"x3","a":"A3","c":"eu"},
            {"id":"4","q":"x4","a":"A4","c":"eu"},{"id":"5","q":"x5","a":"B1","c":"af"},{"id":"6","q":"x6","a":"B2","c":"af"},
            {"id":"7","q":"x7","a":"B3","c":"af"}]}""",
        )
        val cards = CardFactory.cards(pack)
        assertTrue(cards.all { it.largePrompt && !it.largeAnswer })
        repeat(20) {
            assertEquals(setOf("A2", "A3", "A4"), Distractors.pick(cards[0], cards).toSet())
        }
        // Not enough in the group: completed from the others.
        val b1 = Distractors.pick(cards[4], cards)
        assertEquals(3, b1.size)
        assertTrue(b1.containsAll(listOf("B2", "B3")))
    }
}
