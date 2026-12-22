package fr.clementherve.memoire.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.clementherve.memoire.content.AnswerChecker
import fr.clementherve.memoire.content.AnswerMode
import fr.clementherve.memoire.content.Card
import fr.clementherve.memoire.content.Distractors
import fr.clementherve.memoire.content.Verdict
import fr.clementherve.memoire.data.CardState
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.session.PlanRequest
import fr.clementherve.memoire.session.SessionPlan
import fr.clementherve.memoire.session.SessionPlanner
import fr.clementherve.memoire.session.Step
import fr.clementherve.memoire.session.StudyQueue
import fr.clementherve.memoire.session.Warmup
import fr.clementherve.memoire.srs.Rating
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The question on screen and, once answered, its feedback. */
data class Question(
    val card: Card,
    val isNew: Boolean,
    /** Extra practice on a card already seen, when nothing was due. */
    val practice: Boolean = false,
    /** Options when asked as multiple choice, null when the answer is typed. */
    val options: List<String>?,
    val shownAt: Long,
    /** Active recall: the options stay hidden until the user has tried to recall the answer. */
    val recall: Boolean = false,
    /** Active recall: the options have been shown. */
    val revealed: Boolean = false,
    val verdict: Verdict? = null,
    val given: String? = null,
    /** Set while the answer is being saved, to ignore double taps. */
    val locked: Boolean = false,
)

data class ReviewProgress(val done: Int, val total: Int)

/** Result of one exercise of the session: a span, or words recalled out of [total]. */
data class ExerciseOutcome(val warmup: Warmup?, val score: Int, val total: Int = 0)

data class SessionSummary(
    val minutes: Long,
    val reviewed: Int,
    val correct: Int,
    val newCards: Int,
    val exercises: List<ExerciseOutcome>,
)

sealed interface SessionUi {
    data object Loading : SessionUi
    data object Empty : SessionUi
    data class Encode(val words: List<String>) : SessionUi
    data class DoWarmup(val warmup: Warmup, val startLevel: Int) : SessionUi
    /** A new card, shown with its answer before it is first asked. */
    data class Study(val card: Card, val progress: ReviewProgress) : SessionUi
    data class Review(val question: Question, val progress: ReviewProgress) : SessionUi
    data class Recall(val words: List<String>) : SessionUi
    data class Done(val summary: SessionSummary) : SessionUi
}

class SessionViewModel(
    private val repository: Repository,
    private val minutes: Int,
    private val wordPool: List<String>,
) : ViewModel() {

    private val state = MutableStateFlow<SessionUi>(SessionUi.Loading)
    val ui: StateFlow<SessionUi> = state

    private val startedAt = System.currentTimeMillis()
    private lateinit var plan: SessionPlan
    private var stepIndex = -1

    // Review step state.
    private var states: MutableMap<String, CardState> = mutableMapOf()
    private var siblings: Map<String, List<Card>> = emptyMap()
    private var ignorePrefixes: Map<String, List<String>> = emptyMap()
    private val queue = ArrayDeque<Card>()
    private val requeued = mutableMapOf<String, Int>()
    private val seenToday = mutableSetOf<String>()
    /** Items whose new cards have been shown with their answer during this session. */
    private val studied = mutableSetOf<String>()
    private var practice = false
    private var totalQuestions = 0
    private var answered = 0

    // Summary counters.
    private var firstAnswers = 0
    private var firstCorrect = 0
    private var newCards = 0
    private val exerciseResults = mutableListOf<ExerciseOutcome>()
    private var finished = false

    init {
        viewModelScope.launch {
            plan = withContext(Dispatchers.IO) {
                val packs = repository.enabledPacks()
                siblings = packs.flatMap { it.cards }.groupBy { it.packId + "/" + it.templateId }
                ignorePrefixes = packs.associate { it.pack.id to it.pack.ignorePrefixes }
                states = repository.cardStates().toMutableMap()
                val s = repository.settings
                val today = repository.today()
                val weakToday = repository.reviews(today)
                    .filter { it.day == today }
                    .sortedBy { it.timestamp }
                    .associate { it.cardId to it.rating }
                    .filterValues { it < Rating.GOOD.value }
                    .keys
                SessionPlanner.plan(
                    PlanRequest(
                        minutes = minutes,
                        today = today,
                        cards = packs.flatMap { it.cards },
                        states = states,
                        newAllowance = repository.newAllowance(),
                        warmupEnabled = s.warmupEnabled,
                        wordRecallEnabled = s.wordRecallEnabled,
                        wordPool = wordPool,
                        weakToday = weakToday,
                    ),
                )
            }
            if (plan.reviews == null) {
                // Nothing to learn today: still worth doing the memory exercises if enabled.
                if (plan.isEmpty) {
                    state.value = SessionUi.Empty
                    return@launch
                }
            }
            nextStep()
        }
    }

    private fun nextStep() {
        stepIndex++
        val step = plan.steps.getOrNull(stepIndex)
        state.value = when (step) {
            null -> {
                finish()
                return
            }
            is Step.EncodeWords -> SessionUi.Encode(step.words)
            is Step.WarmupStep -> SessionUi.DoWarmup(step.warmup, startLevel(step.warmup))
            is Step.Reviews -> {
                queue.clear()
                queue.addAll(step.cards)
                practice = step.practice
                totalQuestions = step.cards.size
                answered = 0
                ask() ?: run {
                    nextStep()
                    return
                }
            }
            is Step.RecallWords -> SessionUi.Recall(step.words)
        }
    }

    private fun startLevel(warmup: Warmup): Int {
        val last = repository.lastScore(warmup.id)?.toInt()
        val default = if (warmup == Warmup.DIGITS_BACKWARD) 3 else 4
        // Start one below the last span reached, as a warm-up, never below 3.
        return ((last ?: (default + 1)) - 1).coerceIn(3, 12)
    }

    private fun ask(): SessionUi? {
        val card = queue.removeFirstOrNull() ?: return null
        val previous = states[card.id]
        if (previous == null && card.itemKey !in studied) {
            return SessionUi.Study(card, ReviewProgress(answered, totalQuestions))
        }
        val young = previous == null || previous.stability < 4.0
        val choice = when (card.mode) {
            AnswerMode.CHOICE -> true
            AnswerMode.INPUT -> false
            AnswerMode.AUTO -> young && card.id !in requeued
        }
        val options = if (choice) {
            val pool = siblings[card.packId + "/" + card.templateId].orEmpty()
            (Distractors.pick(card, pool) + card.displayAnswer).shuffled()
        } else {
            null
        }
        return SessionUi.Review(
            Question(
                card,
                isNew = previous == null && card.id !in seenToday,
                practice = practice,
                options,
                System.currentTimeMillis(),
                recall = options != null && repository.settings.activeRecall,
            ),
            ReviewProgress(answered, totalQuestions),
        )
    }

    /** The new card on screen has been read: it is asked a few cards later. */
    fun studyDone() {
        val card = (state.value as? SessionUi.Study)?.card ?: return
        studied += card.itemKey
        val rest = StudyQueue.afterStudy(card, queue.toList()) { states[it.id] == null }
        queue.clear()
        queue.addAll(rest)
        ask()?.let { state.value = it } ?: nextStep()
    }

    fun submit(text: String) = answer(text) { q ->
        AnswerChecker.check(text, q.card.answers, ignorePrefixes[q.card.packId].orEmpty())
    }

    fun choose(option: String) = answer(option) { q ->
        if (AnswerChecker.normalize(option) == AnswerChecker.normalize(q.card.displayAnswer)) Verdict.CORRECT else Verdict.WRONG
    }

    fun giveUp() = answer("") { Verdict.WRONG }

    /** Active recall: shows the hidden options. */
    fun reveal() {
        val current = state.value as? SessionUi.Review ?: return
        if (!current.question.recall || current.question.revealed) return
        state.value = current.copy(question = current.question.copy(revealed = true))
    }

    private inline fun answer(given: String, check: (Question) -> Verdict) {
        val current = state.value as? SessionUi.Review ?: return
        if (current.question.verdict != null) return
        val verdict = check(current.question)
        state.value = current.copy(question = current.question.copy(verdict = verdict, given = given))
    }

    /** "J'avais bon": the typed answer was right but the checker did not recognise it. */
    fun overrideCorrect() {
        val current = state.value as? SessionUi.Review ?: return
        if (current.question.verdict != Verdict.WRONG || current.question.given.isNullOrBlank()) return
        state.value = current.copy(question = current.question.copy(verdict = Verdict.CORRECT))
    }

    /** Records the answered question and moves on. */
    fun next() {
        val current = state.value as? SessionUi.Review ?: return
        val q = current.question
        val verdict = q.verdict ?: return
        if (q.locked) return
        val card = q.card
        val rating = when (verdict) {
            Verdict.CORRECT -> Rating.GOOD
            Verdict.ALMOST -> Rating.HARD
            Verdict.WRONG -> Rating.AGAIN
        }
        val firstTimeToday = card.id !in seenToday
        if (firstTimeToday) {
            firstAnswers++
            if (verdict != Verdict.WRONG) firstCorrect++
            if (q.isNew) newCards++
        }
        seenToday += card.id
        answered++

        // A failed card comes back a few questions later, at most twice.
        if (verdict == Verdict.WRONG) {
            val times = requeued[card.id] ?: 0
            if (times < 2) {
                requeued[card.id] = times + 1
                queue.add(minOf(3, queue.size), card)
                totalQuestions++
            }
        }

        val previous = states[card.id]
        val responseMs = System.currentTimeMillis() - q.shownAt
        // Lock the question while it is saved so a double tap cannot record it twice.
        state.value = current.copy(question = q.copy(locked = true))
        viewModelScope.launch {
            states[card.id] = withContext(Dispatchers.IO) {
                repository.recordReview(card, previous, rating, typed = q.options == null, responseMs = responseMs,
                    practice = practice,
                )
            }
            val nextQuestion = ask()
            if (nextQuestion != null) state.value = nextQuestion else nextStep()
        }
    }

    fun wordsMemorized() {
        if (state.value is SessionUi.Encode) nextStep()
    }

    fun warmupDone(warmup: Warmup, span: Int, trials: Int) {
        if ((state.value as? SessionUi.DoWarmup)?.warmup != warmup) return
        exerciseResults += ExerciseOutcome(warmup, span)
        viewModelScope.launch(Dispatchers.IO) {
            repository.recordExercise(warmup.id, span.toDouble(), "essais=$trials")
        }
        nextStep()
    }

    fun recallDone(words: List<String>, found: Int) {
        if (state.value !is SessionUi.Recall) return
        exerciseResults += ExerciseOutcome(null, found, words.size)
        viewModelScope.launch(Dispatchers.IO) {
            repository.recordExercise(WORD_RECALL, found.toDouble() / words.size, "$found/${words.size}")
        }
        nextStep()
    }

    private fun finish() {
        if (finished) return
        finished = true
        val summary = SessionSummary(
            minutes = (System.currentTimeMillis() - startedAt + 30_000) / 60_000,
            reviewed = firstAnswers,
            correct = firstCorrect,
            newCards = newCards,
            exercises = exerciseResults.toList(),
        )
        state.value = SessionUi.Done(summary)
        viewModelScope.launch(Dispatchers.IO) {
            repository.recordSession(startedAt, minutes, firstAnswers)
        }
    }

    /** Leaving early: answers already given are saved; the session counts if anything was done. */
    fun abandon() {
        if (finished) return
        finished = true
        if (firstAnswers > 0 || exerciseResults.isNotEmpty()) {
            val repo = repository
            val start = startedAt
            val count = firstAnswers
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { repo.recordSession(start, minutes, count) }
        }
    }

    companion object {
        const val WORD_RECALL = "word_recall"
    }
}
