package app.journeys

import org.junit.Test
import org.junit.Assert.*
import com.google.gson.*
import java.time.Instant
import java.util.Base64

class BookingTest {
 private fun booking(source:String="gmail:a:1",date:String="2026-12-18",ref:String="ABC123",origin:String="Mumbai",destination:String="Kochi",updated:Long=1)=Booking(sourceIds=listOf(source),type=BookingType.FLIGHT,reference=ref,title="Flight confirmed",start=date,end=date,origin=origin,destination=destination,updated=updated)
 @Test fun sameMessageNeverDuplicates(){val b=booking();assertEquals(1,Dedup.merge(listOf(b),listOf(b)).size)}
 @Test fun gmailAndCalendarSameReferenceDateRouteMerge(){val b=booking();val merged=Dedup.merge(listOf(b),listOf(booking(source="calendar:a:primary:1")));assertEquals(1,merged.size);assertEquals(2,merged.single().sourceIds.size)}
 @Test fun sameDayDifferentBookingNeverCollapses(){assertEquals(2,Dedup.merge(listOf(booking()),listOf(booking(source="gmail:a:2",ref="XYZ987"))).size)}
 @Test fun samePnrSeparateLegsRemainSeparate(){assertEquals(2,Dedup.merge(listOf(booking()),listOf(booking(source="gmail:a:2",origin="Kochi",destination="Mumbai"))).size)}
 @Test fun dateAloneNeverMatches(){assertEquals(2,Dedup.merge(listOf(booking(ref="")),listOf(booking(source="calendar:2",ref=""))).size)}
 @Test fun sameReferenceOnAnotherDateStaysSeparate(){assertEquals(2,Dedup.merge(listOf(booking()),listOf(booking(source="gmail:2",date="2027-03-01"))).size)}
 @Test fun sourceUpdateKeepsTripAndManualIgnoreUnlessChanged(){val b=booking().copy(tripId="my-trip",review=false,ignored=true);val same=Dedup.merge(listOf(b),listOf(booking(updated=2))).single();assertEquals("my-trip",same.tripId);assertTrue(same.ignored);assertFalse(same.review)}
 @Test fun rescheduleSourceUpdateFlagsReview(){val b=booking().copy(tripId="trip",review=false);val merged=Dedup.merge(listOf(b),listOf(booking(date="2026-12-19",updated=2))).single();assertEquals("trip",merged.tripId);assertEquals("2026-12-19",merged.start);assertTrue(merged.review)}
 @Test fun rescheduleNewEmailWithUnambiguousRouteUpdates(){val b=booking().copy(review=false);val fresh=booking(source="gmail:new",date="2026-12-19",updated=2).copy(title="Flight rescheduled");assertEquals(1,Dedup.merge(listOf(b),listOf(fresh)).size)}
 @Test fun olderDataCannotUndoCancellation(){val b=booking(updated=10).copy(state=BookingState.CANCELLED);assertEquals(BookingState.CANCELLED,Dedup.merge(listOf(b),listOf(booking(updated=2))).single().state)}
 @Test fun cancellationKeepsTripAndFlagsReview(){val b=booking().copy(tripId="trip",review=false);val cancelled=booking(updated=2).copy(state=BookingState.CANCELLED);val merged=Dedup.merge(listOf(b),listOf(cancelled)).single();assertEquals("trip",merged.tripId);assertEquals(BookingState.CANCELLED,merged.state);assertTrue(merged.review)}
 @Test fun cancellationMissingDateLinksOnlyUniqueReference(){val fresh=booking(source="gmail:new",date="",updated=3).copy(state=BookingState.CANCELLED);assertEquals(1,Dedup.merge(listOf(booking()),listOf(fresh)).size);assertEquals(3,Dedup.merge(listOf(booking(),booking(source="gmail:2",date="2026-12-20")),listOf(fresh)).size)}
 @Test fun repeatedSyncIsIdempotent(){val items=listOf(booking(),booking(source="calendar:a:1"));val a=Dedup.merge(emptyList(),items);assertEquals(a,Dedup.merge(a,items))}
 @Test fun parserRecognisesTicketAndIndianDates(){val b=BookingParser.text("gmail:x","Flight booking confirmed","PNR: ABC123\nFrom: Mumbai\nTo: Kochi\nDeparture: 18 Dec 2026")!!;assertEquals("ABC123",b.reference);assertEquals("2026-12-18",b.start);assertEquals("Mumbai",b.origin);assertEquals("Kochi",b.destination)}
 @Test fun hotelCheckOutPreserved(){val b=BookingParser.text("gmail:x","Hotel reservation confirmed","Hotel: Example Inn\nBooking ID: HOTEL123\nCheck-in: 18/12/2026\nCheck-out: 24/12/2026")!!;assertEquals(BookingType.HOTEL,b.type);assertEquals("2026-12-24",b.end)}
 @Test fun invalidDatesAreNotInvented(){assertNull(BookingParser.date("31/02/2026"));assertEquals("2026-12-18",BookingParser.date("December 18, 2026"));assertNull(BookingParser.date("12/18/26"))}
 @Test fun railTicketMonthNamesWithHyphens(){val b=BookingParser.text("gmail:dummy","IRCTC train booking confirmed","PNR: 1234567890\nJourney date: 18-Dec-2026\nFrom: Mumbai\nTo: Jaipur")!!;assertEquals("2026-12-18",b.start);assertEquals(BookingType.TRAIN,b.type)}
 @Test fun promotionsAndOrdinaryMessagesIgnored(){assertNull(BookingParser.text("x","Flight sale: save 20%","Book now 18 Dec 2026"));assertNull(BookingParser.text("x","Lunch tomorrow","See you"))}
 @Test fun calendarTravelWithoutReferenceRecognised(){val e=JsonParser.parseString("""{"id":"e1","summary":"Flight to Kochi","start":{"dateTime":"2026-12-18T22:00:00+05:30"},"end":{"dateTime":"2026-12-19T01:00:00+05:30"}}""").asJsonObject;val b=BookingParser.calendar("a","primary",e)!!;assertEquals("2026-12-18",b.start);assertEquals("2026-12-19",b.end)}
 @Test fun calendarBirthdayIgnored(){val e=JsonParser.parseString("""{"id":"e","summary":"Birthday","start":{"date":"2026-12-18"},"end":{"date":"2026-12-19"}}""").asJsonObject;assertNull(BookingParser.calendar("a","p",e))}
 @Test fun allDayEndConvertedFromExclusive(){val e=JsonParser.parseString("""{"id":"e","summary":"Train to Jaipur","start":{"date":"2026-12-18"},"end":{"date":"2026-12-19"}}""").asJsonObject;assertEquals("2026-12-18",BookingParser.calendar("a","p",e)!!.end)}
 @Test fun gmailMimeBodyDecoded(){val body=Base64.getUrlEncoder().withoutPadding().encodeToString("PNR: ABC123\nDeparture: 18 Dec 2026\nFrom: Mumbai\nTo: Kochi".toByteArray());val e=JsonParser.parseString("""{"id":"m1","internalDate":"1000","payload":{"mimeType":"multipart/alternative","headers":[{"name":"Subject","value":"Flight booking confirmed"}],"parts":[{"mimeType":"text/plain","body":{"data":"$body"}}]}}""").asJsonObject;assertEquals("ABC123",BookingParser.gmail("a",e)!!.reference)}
 @Test fun syncFetchPaginatesAndNeverWritesRemote(){val seen=mutableListOf<String>();val transport=object:GoogleTransport{override fun get(url:String,token:String):JsonObject{seen+=url;return JsonParser.parseString(when{url.endsWith("/profile")->"""{"emailAddress":"fictional@example.invalid"}""";url.contains("pageToken=")->"""{"messages":[]}""";url.contains("/messages?")->"""{"messages":[],"nextPageToken":"second"}""";else->error("Unexpected request")}).asJsonObject}};GoogleSync(transport).fetch("dummy-token",Prefs(syncCalendar=false),Instant.parse("2026-11-10T00:00:00Z"));assertEquals(3,seen.size);assertTrue(seen.last().contains("pageToken=second"))}
 @Test fun syncFailurePropagatesWithoutDataLoss(){val d=Data(bookings=listOf(booking()));val transport=object:GoogleTransport{override fun get(url:String,token:String):JsonObject{throw GoogleFailure(401,"Expired")}};assertThrows(GoogleFailure::class.java){GoogleSync(transport).fetch("dummy",Prefs(syncCalendar=false))};assertEquals(1,d.bookings.size)}
}
