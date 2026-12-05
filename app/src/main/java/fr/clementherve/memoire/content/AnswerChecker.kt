package fr.clementherve.memoire.content

import java.text.Normalizer
import kotlin.math.abs
import kotlin.random.Random

enum class Verdict { CORRECT, ALMOST, WRONG }

object AnswerChecker {
    private val diacritics = Regex("\\p{Mn}+")
    private val punctuation = Regex("[\\p{Punct}’‘«»–—]")
    private val spaces = Regex("\\s+")

    /**
     * Compares a typed answer with the accepted ones. Case, punctuation, hyphens and spacing never
     * matter. A missing accent or a single typo gives [Verdict.ALMOST]: counted as recalled, but
     * rated Hard.
     */
    fun check(input: String, accepted: List<String>, ignorePrefixes: List<String> = emptyList()): Verdict {
        val typed = normalize(input, ignorePrefixes)
        if (typed.isEmpty()) return Verdict.WRONG
        var best = Verdict.WRONG
        for (answer in accepted) {
            val expected = normalize(answer, ignorePrefixes)
            if (typed == expected) return Verdict.CORRECT
            val typedPlain = stripAccents(typed)
            val expectedPlain = stripAccents(expected)
            if (typedPlain == expectedPlain) {
                best = Verdict.ALMOST
            } else if (expectedPlain.length >= 5 && !expectedPlain.all { it.isDigit() } &&
                levenshtein(typedPlain, expectedPlain) <= 1
            ) {
                best = Verdict.ALMOST
            }
        }
        return best
    }

    fun normalize(text: String, ignorePrefixes: List<String> = emptyList()): String {
        var s = text.lowercase().trim()
        s = s.replace(".", "").replace('-', ' ').replace('\'', ' ').replace('’', ' ')
        s = punctuation.replace(s, " ")
        s = spaces.replace(s, " ").trim()
        for (prefix in ignorePrefixes) {
            val p = spaces.replace(punctuation.replace(prefix.lowercase().replace('\'', ' '), " "), " ").trim()
            if (p.isNotEmpty() && s.startsWith("$p ")) {
                s = s.removePrefix("$p ").trim()
                break
            }
        }
        return s
    }

    fun stripAccents(text: String): String =
        diacritics.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "")

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
            }
            val t = previous
            previous = current
            current = t
        }
        return previous[b.length]
    }
}

object Distractors {
    /**
     * Wrong options for a multiple-choice question, drawn from the answers of the other cards of the
     * same template. Numeric answers (years, numbers) get the closest values, so that a date is not
     * guessed from its century alone.
     */
    fun pick(card: Card, siblings: List<Card>, count: Int = 3, random: Random = Random.Default): List<String> {
        val correct = card.displayAnswer
        val others = siblings
            .filter { it.templateId == card.templateId && it.packId == card.packId }
            .filter { AnswerChecker.normalize(it.displayAnswer) != AnswerChecker.normalize(correct) }
        if (card.group != null) {
            // Same group first (same continent, region…), then the others to fill up.
            val (same, rest) = others.partition { it.group == card.group }
            return (same.map { it.displayAnswer }.distinct().shuffled(random) + rest.map { it.displayAnswer }.distinct().shuffled(random))
                .distinct()
                .take(count)
        }
        val pool = others.map { it.displayAnswer }.distinct()
        val correctNumber = correct.toIntOrNull()
        if (correctNumber != null && pool.all { it.toIntOrNull() != null }) {
            // Take a few of the closest values, then sample among them for variety.
            val near = pool.sortedBy { abs(it.toInt() - correctNumber) }.take(count * 3)
            return near.shuffled(random).take(count)
        }
        return pool.shuffled(random).take(count)
    }
}
