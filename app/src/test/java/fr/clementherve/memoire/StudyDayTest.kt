package fr.clementherve.memoire

import fr.clementherve.memoire.data.StudyDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StudyDayTest {
    private fun day(time: String) = LocalDate.ofEpochDay(StudyDay.of(LocalDateTime.parse(time))).toString()

    @Test
    fun dayStartsAtFourInTheMorning() {
        assertEquals("2026-12-31", day("2026-12-31T04:00"))
        assertEquals("2026-12-31", day("2026-12-31T23:50"))
        assertEquals("2026-12-31", day("2027-01-01T00:10"))
        assertEquals("2026-12-31", day("2027-01-01T03:59"))
        assertEquals("2027-01-01", day("2027-01-01T04:00"))
    }
}
