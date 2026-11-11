package app.journeys

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalPresentationTest {
 @Test fun generatedCopyIsHiddenAndPersonalNotesStay() {
  val timeline=Memory(date="2026-07-12",sourceId="timeline:trip",note="Connection / route-only locations. Timeline recorded 1 locations in this area. Venue names are not supplied in this export; no activities or experiences have been invented.")
  assertEquals("",journalNote(timeline))
  assertEquals("Dinner with friends",journalNote(timeline.copy(note="Dinner with friends")))
  assertEquals(timeline.note,journalNote(timeline.copy(sourceId=null)))
  assertEquals("",journalNote(timeline.copy(sourceId="trip-summary:trip",note="From your saved trip outline, 2024-08-07 to 2024-08-14. This is a trip summary, not a daily Timeline observation.")))
 }
 @Test fun tripDatesReadNaturally() {
  assertEquals("7–14 Aug 2024",journalDates("2024-08-07","2024-08-14"))
  assertEquals("31 Dec 2024 – 2 Jan 2025",journalDates("2024-12-31","2025-01-02"))
  assertEquals("14 Aug 2024",journalDates("2024-08-14","2024-08-14"))
 }
 @Test fun importedPointsUseGeographicNamesWithoutInventingVenues() {
  assertEquals("Causeway Bay",journalPlaceName(JournalPoint(22.280,114.185,"","Recorded stop"),"Hong Kong"))
  assertEquals("Changi Airport area",journalPlaceName(JournalPoint(1.359,103.989,"","Route observation"),"Singapore connection"))
  assertEquals("Mirissa",journalPlaceName(JournalPoint(5.946,80.465,"","Recorded stop"),"Mirissa"))
  assertEquals("Along the route",journalPlaceName(JournalPoint(6.35,81.16,"","Route observation"),"Sri Lanka route"))
  assertEquals("Museum",journalPlaceName(JournalPoint(22.280,114.185,"","Museum"),"Hong Kong"))
 }
 @Test fun cityIndexKeepsDistinctStopsAcrossTripsAndExcludesRoutes() {
  val a=JournalPoint(22.280,114.185,"","Recorded stop","id-a")
  val b=a.copy(lat=22.281,placeId="id-b")
  val route=a.copy(label="Route observation",placeId=null)
  val old=Memory(date="2025-07-11",points=listOf(a,route))
  val latest=Memory(date="2026-07-12",points=listOf(a.copy(lat=22.279),b))
  val transit=latest.copy(sourceId="timeline:trip:Hong Kong:2026-07-12:True",points=listOf(a.copy(placeId="airport")))
  val visits=cityVisits("Hong Kong",listOf(old,latest,transit))
  assertEquals(listOf("id-a","id-b"),visits.map{it.point.placeId})
  assertEquals(listOf("2026-07-12","2026-07-12"),visits.map{it.date})
 }
}
