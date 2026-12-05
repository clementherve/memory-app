package fr.clementherve.memoire.session

/**
 * Adaptive span procedure: the sequence grows by one after each success; two failures in a row at
 * the same length end the exercise. The span is the longest sequence recalled correctly.
 */
class Staircase(private val start: Int, private val maxTrials: Int = 10, private val maxLength: Int = 14) {
    var length = start
        private set
    var trials = 0
        private set
    private var best = 0
    private var failures = 0

    val finished: Boolean get() = failures >= 2 || trials >= maxTrials || length > maxLength

    /** Span reached; when even the first length failed, one below it. */
    val span: Int get() = if (best > 0) best else start - 1

    fun record(correct: Boolean) {
        trials++
        if (correct) {
            best = maxOf(best, length)
            length++
            failures = 0
        } else {
            failures++
        }
    }
}
