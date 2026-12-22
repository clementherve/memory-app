package fr.clementherve.memoire.data

import fr.clementherve.memoire.content.Card
import fr.clementherve.memoire.content.LoadedPack
import fr.clementherve.memoire.content.PackRepository
import fr.clementherve.memoire.session.NewCardPace
import fr.clementherve.memoire.session.Pace
import fr.clementherve.memoire.session.SessionPlanner
import fr.clementherve.memoire.srs.Fsrs
import fr.clementherve.memoire.srs.MemoryState
import fr.clementherve.memoire.srs.Rating
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime

/** Everything the app stores, in one JSON document: the export / import format. */
@Serializable
data class Backup(
    val format: String = FORMAT,
    val version: Int = 1,
    val exportedAt: Long,
    val settings: Settings,
    val cardStates: List<CardState>,
    val reviews: List<ReviewLog>,
    val exercises: List<ExerciseResult>,
    val sessions: List<SessionLog>,
    /** Source JSON of the packs the user imported. */
    val userPacks: List<String>,
) {
    companion object {
        const val FORMAT = "memoire-backup"
    }
}

class BackupException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { INVALID, WRONG_APP }
}

class Repository(
    private val db: Database,
    val packs: PackRepository,
    val settingsStore: SettingsStore,
) {
    private val fsrs = Fsrs()

    /** Bumped on every write, so screens know to reload. */
    private val revision = MutableStateFlow(0)
    val changes: StateFlow<Int> = revision

    private fun changed() {
        revision.value++
    }

    /** The current study day, which starts at 4 a.m.: see [StudyDay]. */
    fun today(): Long = StudyDay.of(LocalDateTime.now())

    val settings: Settings get() = settingsStore.settings.value

    fun isEnabled(pack: LoadedPack, settings: Settings = this.settings): Boolean =
        settings.enabledPacks?.contains(pack.pack.id) ?: pack.pack.enabledByDefault

    fun enabledPacks(): List<LoadedPack> = packs.all().filter { isEnabled(it) }

    fun setPackEnabled(packId: String, enabled: Boolean) {
        settingsStore.update { s ->
            val current = s.enabledPacks ?: packs.all().filter { isEnabled(it, s) }.map { it.pack.id }.toSet()
            s.copy(enabledPacks = if (enabled) current + packId else current - packId)
        }
        changed()
    }

    fun cardStates(): Map<String, CardState> = db.cardStates().associateBy { it.cardId }

    fun newCardsIntroduced(day: Long): Int = db.reviews(day).count { it.isNew && it.day == day }

    fun newAllowance(day: Long = today()): Int =
        (newCardTarget(day) - newCardsIntroduced(day)).coerceAtLeast(0)

    private fun newCardTarget(day: Long): Int =
        if (settings.autoNewCards) newCardPace(day).newCards else settings.newCardsPerDay

    /** The automatic number of new cards for [day]. */
    fun newCardPace(day: Long = today()): Pace {
        val s = settings
        val enabled = enabledPacks().flatMap { it.cards }.map { it.id }.toSet()
        return NewCardPace.compute(
            today = day,
            reviewSeconds = SessionPlanner.reviewSeconds(s.sessionMinutes, s.warmupEnabled, s.wordRecallEnabled),
            states = db.cardStates().filter { it.cardId in enabled },
            reviews = db.reviews(day - NewCardPace.DAYS),
        )
    }

    /**
     * Records one answer. The first answer to a card on a given day sets its schedule; a card
     * failed and asked again later in the session only updates its stability through FSRS's
     * same-day rule.
     */
    fun recordReview(
        card: Card,
        previous: CardState?,
        rating: Rating,
        typed: Boolean,
        responseMs: Long,
        practice: Boolean = false,
    ): CardState {
        val day = today()
        if (practice && previous != null && previous.lastReviewDay == day) {
            // Extra practice on a card already scheduled today: logged, but the schedule is kept,
            // so that repeating a card many times the same day cannot inflate its stability.
            db.addReview(
                ReviewLog(
                    cardId = card.id, packId = card.packId, day = day, timestamp = System.currentTimeMillis(),
                    rating = rating.value, correct = rating != Rating.AGAIN, isNew = false,
                    typed = typed, responseMs = responseMs,
                ),
            )
            changed()
            return previous
        }
        val memory = if (previous == null) {
            fsrs.initial(rating)
        } else {
            fsrs.next(
                MemoryState(previous.stability, previous.difficulty),
                (day - previous.lastReviewDay).toDouble(),
                rating,
            )
        }
        val interval = if (rating == Rating.AGAIN) 1 else fsrs.nextInterval(memory.stability)
        val state = CardState(
            cardId = card.id,
            packId = card.packId,
            stability = memory.stability,
            difficulty = memory.difficulty,
            dueDay = day + interval,
            lastReviewDay = day,
            reps = (previous?.reps ?: 0) + 1,
            lapses = (previous?.lapses ?: 0) + if (rating == Rating.AGAIN && previous != null) 1 else 0,
        )
        db.saveCardState(state)
        db.addReview(
            ReviewLog(
                cardId = card.id, packId = card.packId, day = day, timestamp = System.currentTimeMillis(),
                rating = rating.value, correct = rating != Rating.AGAIN, isNew = previous == null,
                typed = typed, responseMs = responseMs,
            ),
        )
        changed()
        return state
    }

    fun recordExercise(exercise: String, score: Double, details: String = "") {
        db.addExercise(ExerciseResult(exercise, today(), System.currentTimeMillis(), score, details))
        changed()
    }

    fun recordSession(startedAt: Long, plannedMinutes: Int, reviews: Int) {
        db.addSession(
            SessionLog(today(), startedAt, System.currentTimeMillis() - startedAt, plannedMinutes, reviews),
        )
        changed()
    }

    fun reviews(sinceDay: Long = Long.MIN_VALUE) = db.reviews(sinceDay)
    fun exercises() = db.exercises()
    fun sessions() = db.sessions()

    /** Last score reached at an exercise, used as the starting level of the next attempt. */
    fun lastScore(exercise: String): Double? = db.exercises().lastOrNull { it.exercise == exercise }?.score

    fun resetPack(packId: String) {
        db.resetPack(packId)
        changed()
    }

    fun deleteUserPack(packId: String) {
        db.resetPack(packId)
        packs.deleteUserPack(packId)
        settingsStore.update { s -> s.copy(enabledPacks = s.enabledPacks?.minus(packId)) }
        changed()
    }

    fun importPack(json: String) = packs.importPack(json).also { pack ->
        setPackEnabled(pack.id, true)
    }

    // ---- backup ----

    fun exportJson(): String = backupJson.encodeToString(
        Backup.serializer(),
        Backup(
            exportedAt = System.currentTimeMillis(),
            settings = settings,
            cardStates = db.cardStates(),
            reviews = db.reviews(),
            exercises = db.exercises(),
            sessions = db.sessions(),
            userPacks = packs.userPackSources(),
        ),
    )

    /** Replaces all data with a backup. Throws with a readable message if the file is not one. */
    fun importJson(text: String): Backup {
        val backup = try {
            backupJson.decodeFromString(Backup.serializer(), text)
        } catch (e: Exception) {
            throw BackupException(BackupException.Reason.INVALID)
        }
        if (backup.format != Backup.FORMAT) throw BackupException(BackupException.Reason.WRONG_APP)
        packs.replaceUserPacks(backup.userPacks)
        db.replaceAll(backup.cardStates, backup.reviews, backup.exercises, backup.sessions)
        settingsStore.update { backup.settings }
        changed()
        return backup
    }

    private companion object {
        val backupJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }
    }
}
