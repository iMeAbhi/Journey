package app.journeys

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import java.time.LocalDate

/** Explicitly run only when the owner requests persistent sample trips. Never a normal QA setup. */
@RunWith(AndroidJUnit4::class)
class SeedExamplesTest {
 @Test fun addLabelledExamplesWithoutReplacingPersonalData(){
  assumeTrue(InstrumentationRegistry.getArguments().getString("seedExamples")=="true")
  val c=ApplicationProvider.getApplicationContext<Context>();val store=Store(c);val before=store.read()
  val existing=before.trips.map{it.id}.toSet()
  val samples=demo(LocalDate.now()).trips.filter{it.id !in existing}.map{it.copy(title="Sample · ${it.title}")}
  val future=LocalDate.now().plusDays(39).toString()
  val sampleFlight=Booking(id="sample-flight",sourceIds=listOf("gmail:sample:flight","calendar:sample:flight"),type=BookingType.FLIGHT,provider="Fictional Air",reference="SAMPLE123",title="Sample · Flight to Kochi",start=future,end=future,origin="Mumbai",destination="Kochi",note="Fictional example, not fetched from your Google account. Link this to Sample Kerala to try duplicate-safe import.")
  val sampleCancellation=Booking(id="sample-cancellation",sourceIds=listOf("gmail:sample:cancellation"),type=BookingType.HOTEL,reference="SAMPLE456",title="Sample · Hotel cancellation",start=future,end=future,state=BookingState.CANCELLED,tripId="demo-kerala",note="Fictional cancellation to review. Acknowledging it does not delete the trip.")
  val newBookings=listOf(sampleFlight,sampleCancellation).filter{sample->before.bookings.none{it.id==sample.id}}
  val next=before.copy(trips=before.trips+samples,bookings=before.bookings+newBookings)
  store.save(next)
  val after=store.read()
  assertEquals(before.prefs,after.prefs)
  before.bookings.forEach{booking->assertEquals(booking,after.bookings.find{it.id==booking.id})}
  before.trips.forEach{original->assertEquals(original,after.trips.find{it.id==original.id})}
  assertTrue(after.trips.any{it.id=="demo-kerala"})
 }
}
