package app.journeys
import org.junit.Test
import org.junit.Assert.*

class RouteInsightsTest {
 private val hyd=Place(name="Hyderabad",country="India",lat=17.38,lon=78.48)
 private val sin=Place(name="Singapore",country="Singapore",lat=1.29,lon=103.85)
 @Test fun returnRouteConnectsOriginWithoutCountingItAsVisit(){
  val t=Travel.initialRoute(Trip(title="Singapore",kind=TripKind.PAST,start="2026-07-10",end="2026-07-12"),hyd,sin,Mode.FLIGHT,true)
  assertEquals(3,t.stops.size);assertEquals(2,t.legs.size)
  assertEquals(listOf(hyd,sin),Travel.routePlaces(listOf(t)))
  assertEquals(listOf(sin),Travel.visited(Data(trips=listOf(t))))
  assertTrue(t.legs.all{it.mode==Mode.FLIGHT&&it.km==null})
  assertTrue(t.legs.all{l->t.stops.any{it.id==l.from}&&t.stops.any{it.id==l.to}})
 }
 @Test(expected=IllegalArgumentException::class) fun sameCityRouteRejected(){Travel.initialRoute(Trip(title="Invalid"),hyd,hyd,Mode.FLIGHT,false)}
 @Test fun allTimeCountsCrossYearNightsOnceAndIgnoresPlans(){
  val a=Trip(title="New year",kind=TripKind.PAST,start="2023-12-29",end="2024-01-08",stops=listOf(Stop(place=sin)))
  val b=Trip(title="Next",kind=TripKind.UPCOMING,start="2026-12-01",end="2026-12-10")
  val d=Data(trips=listOf(a,b))
  assertEquals(10L,Travel.insightNights(d,null));assertEquals(3L,Travel.insightNights(d,2023));assertEquals(7L,Travel.insightNights(d,2024))
  assertEquals(1,Travel.completed(d).size)
 }
 @Test fun awayNightsExcludeHomeJournalsAndOverlaps(){
  val kolkata=Place(name="Kolkata",country="India",lat=22.57,lon=88.36)
  fun trip(start:String,end:String,place:Place?)=Trip(title="History",kind=TripKind.PAST,start=start,end=end,stops=listOfNotNull(place?.let{Stop(place=it)}))
  val d=Data(prefs=Prefs(homeBases=listOf(HomeBase("Kolkata","2021-01-01"),HomeBase("Hyderabad","2024-02-02"))),trips=listOf(
   trip("2023-01-01","2023-12-31",null),
   trip("2024-01-30","2024-02-02",kolkata),
   trip("2024-02-02","2024-02-10",hyd),
   trip("2024-02-10","2024-02-13",kolkata),
   trip("2024-02-11","2024-02-14",sin)))
  assertEquals(4L,Travel.insightNights(d,2024))
 }
}
