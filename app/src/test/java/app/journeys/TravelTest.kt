package app.journeys

import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate

class TravelTest {
 private val today=LocalDate.of(2026,11,10)
 private fun trip(a:String="2026-10-10",b:String="2026-10-13",kind:TripKind=TripKind.PAST)=Trip(title="A journey",kind=kind,start=a,end=b)
 @Test fun firstLaunchIsEmpty(){assertTrue(Data().trips.isEmpty());assertNull(Data().prefs.avatar);assertFalse(Data().prefs.syncConnected)}
 @Test fun nightsExcludeDepartureDay(){assertEquals(3L,Travel.nights(trip()));assertEquals(0L,Travel.nights(trip(b="2026-10-10")))}
 @Test fun yearSplitDoesNotDoubleCountNights(){val t=trip("2025-12-29","2026-01-03");assertEquals(3L,Travel.nightsInYear(t,2025));assertEquals(2L,Travel.nightsInYear(t,2026));assertEquals(5L,Travel.nights(t))}
 @Test fun leapDayNights(){assertEquals(2L,Travel.nights(trip("2024-02-28","2024-03-01")))}
 @Test fun completedCannotEndInFuture(){assertNotNull(Travel.issue(trip(b="2027-01-01"),today))}
 @Test fun validDateAndBudgetRequired(){assertNotNull(Travel.issue(trip(a="2026-02-30"),today));assertNotNull(Travel.issue(trip().copy(budget="NaN"),today));assertNotNull(Travel.issue(trip().copy(budget="-1"),today));assertNotNull(Travel.issue(trip().copy(title=" "),today))}
 @Test fun reversedDatesRejected(){assertNotNull(Travel.issue(trip(a="2026-10-15"),today))}
 @Test fun undatedWishlistIsValid(){assertNull(Travel.issue(Trip(title="Japan",kind=TripKind.WISHLIST),today))}
 @Test fun expiredPlanIsNotAssumedCompleted(){val t=trip(kind=TripKind.UPCOMING);assertEquals(TripKind.PAST,Travel.bucket(t,today));assertTrue(Travel.completed(Data(trips=listOf(t))).isEmpty());assertEquals(0L,Travel.nightsInYear(t,2026))}
 @Test fun transitAndPlannedPlacesExcluded(){val p=Place(name="Paris",country="France",lat=48.85,lon=2.35);val visit=Stop(place=p);val transit=Stop(place=p.copy(name="London"),transit=true);val data=Data(trips=listOf(trip().copy(stops=listOf(visit,transit)),trip(kind=TripKind.UPCOMING).copy(stops=listOf(Stop(place=p.copy(name="Rome"))))));assertEquals(listOf(p),Travel.visited(data))}
 @Test fun repeatedPlaceCountsOnce(){val p=Place(name=" Paris ",country="France",lat=48.85,lon=2.35);val q=p.copy(name="paris");assertEquals(1,Travel.visited(Data(trips=listOf(trip().copy(stops=listOf(Stop(place=p))),trip().copy(stops=listOf(Stop(place=q)))))).size)}
 @Test fun distanceKnownAndFinite(){val a=Place(name="A",country="X",lat=0.0,lon=0.0);val b=a.copy(lon=1.0);assertEquals(111.195,Travel.km(a,b),.01);assertEquals(0.0,Travel.km(a,a),.001);assertTrue(Travel.km(a,b.copy(lon=180.0)).isFinite())}
 @Test fun actualDistanceOverridesEstimate(){val a=Stop(place=Place(name="A",country="X",lat=0.0,lon=0.0));val b=Stop(place=a.place.copy(name="B",lon=1.0));val t=trip().copy(stops=listOf(a,b));assertEquals(125.0,Travel.legKm(t,Leg(from=a.id,to=b.id,km=125.0)),0.0)}
 @Test fun percentagesSumTo100(){assertEquals(listOf(34,33,33),Travel.percentages(listOf(1,1,1)));assertEquals(100,Travel.percentages(listOf(42,28,24,6)).sum());assertEquals(listOf(0,0),Travel.percentages(listOf(0,0)))}
 @Test fun modeCountsAreJourneysNotDistance(){val a=Stop(place=Place(name="A",country="X",lat=0.0,lon=0.0));val b=Stop(place=a.place.copy(name="B",lon=1.0));assertEquals(2,Travel.modeCounts(listOf(trip().copy(stops=listOf(a,b),legs=listOf(Leg(from=a.id,to=b.id),Leg(from=b.id,to=a.id)))))[Mode.TRAIN])}
 @Test fun projectionClampsPoles(){assertTrue(Projection.y(90.0).isFinite());assertEquals(0.0,Projection.x(-180.0),0.0);assertEquals(1.0,Projection.x(180.0),0.0)}
 @Test fun unsafePhotoPathsRejected(){listOf("../secret.jpg","images/../../x","file:///private.jpg","https://example.com/a.jpg").forEach{assertFalse(Photos.safe(it))};assertTrue(Photos.safe("asset:kerala.jpg"));assertTrue(Photos.safe(uid()+".jpg"))}
 @Test fun brokenRouteRejected(){val t=trip().copy(legs=listOf(Leg(from="missing",to="also-missing")));assertThrows(IllegalArgumentException::class.java){Travel.validate(Data(trips=listOf(t)))}}
}
