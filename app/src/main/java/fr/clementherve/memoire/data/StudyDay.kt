package fr.clementherve.memoire.data

import java.time.LocalDateTime

/**
 * The day an answer counts for. It starts at 4 a.m., not midnight, so that an evening session that
 * runs late stays on one day: a card seen at 23:50 and again at 0:10 was not recalled a day later.
 */
object StudyDay {
    const val START_HOUR = 4L

    /** Epoch day of [now], in local time. */
    fun of(now: LocalDateTime): Long = now.minusHours(START_HOUR).toLocalDate().toEpochDay()
}
