package app.journeys
import org.junit.Test
import org.junit.Assert.*
class JournalValidationTest {
 private fun data(m:Memory)=Data(trips=listOf(Trip(title="Trip",kind=TripKind.PAST,start="2026-01-24",end="2026-01-26",memories=listOf(m))))
 @Test fun oldMemoriesRemainValid(){Travel.validate(data(Memory(date="2026-01-24",note="Manual note")))}
 @Test(expected=IllegalArgumentException::class) fun invalidCoordinatesRejected(){Travel.validate(data(Memory(date="2026-01-24",points=listOf(JournalPoint(Double.NaN,77.0,"2026-01-24T10:00:00+05:30")))))}
 @Test fun journalPointsDoNotInflateVisitedCounts(){val d=data(Memory(date="2026-01-24",city="Connection",points=listOf(JournalPoint(15.0,77.0,"2026-01-24T10:00:00+05:30"))));Travel.validate(d);assertTrue(Travel.visited(d).isEmpty())}
}
