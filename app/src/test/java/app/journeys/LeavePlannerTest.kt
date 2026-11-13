package app.journeys

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class LeavePlannerTest {
    @Test fun nineDaysAndOneWeekdayHolidayCostFourLeaves() {
        val start = LocalDate.of(2026, 11, 14)
        val holidays = mapOf(start.plusDays(3) to "Company holiday")
        val block = LeavePlanner.block(start, 9, holidays)
        assertEquals(4, block.leave.size)
        assertEquals(4, block.weekends)
        assertEquals(1, block.holidays.size)
        assertEquals(5, block.free)
    }

    @Test fun corporateHolidaysReplaceDefaultsAndWeekendDoesNotCountTwice() {
        val start = LocalDate.of(2026, 11, 14)
        val holidays = LeavePlanner.holidays("2026-11-14, Company day", 2026..2027)
        assertEquals(setOf(start), holidays.keys)
        val block = LeavePlanner.block(start, 9, holidays)
        assertEquals(5, block.leave.size)
        assertEquals(4, block.free)
    }

    @Test fun ranksAndDeduplicatesWithinFiftyTwoWeeks() {
        val start = LocalDate.of(2026, 11, 14)
        val picks = LeavePlanner.best(start, 9, emptyMap())
        assertEquals(5, picks.size)
        assertEquals(picks.flatMap { it.dates }.size, picks.flatMap { it.dates }.toSet().size)
        assertTrue(picks.all { it.dates.last().isBefore(start.plusWeeks(52)) })
        assertEquals(start, picks.first().dates.first())
    }
    @Test fun bookedTravelIsExcludedIncludingBothEndpoints() {
        val today = LocalDate.of(2026, 11, 12)
        val occupied = LocalDate.of(2026, 11, 21)..LocalDate.of(2026, 11, 29)
        val picks = LeavePlanner.best(today, 9, emptyMap(), listOf(occupied))
        assertEquals(5, picks.size)
        assertTrue(picks.all { block -> block.dates.none { it in occupied } })
    }

    @Test fun legacyHomeLogsStayInDataButDoNotCountAsTrips() {
        val journal = Trip(title = "Kolkata journal · 2023", kind = TripKind.PAST,
            start = "2023-01-01", end = "2023-12-31")
        val trip = journal.copy(id = "trip", title = "Kolkata weekend")
        val data = Data(trips = listOf(journal, trip))
        assertEquals(listOf(trip), Travel.completed(data))
        assertEquals(2, data.trips.size)
    }
}

