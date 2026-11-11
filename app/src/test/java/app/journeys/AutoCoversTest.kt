package app.journeys
import org.junit.Test
import org.junit.Assert.*

class AutoCoversTest {
 private fun sample(license:String,url:String="https://upload.wikimedia.org/wikipedia/commons/test.jpg")="""{"query":{"pages":{"1":{"title":"File:City landmark.jpg","imageinfo":[{"width":1600,"height":1000,"thumburl":"$url","descriptionurl":"https://commons.wikimedia.org/wiki/File:City_landmark.jpg","extmetadata":{"Artist":{"value":"<a>Photographer</a>"},"LicenseShortName":{"value":"$license"}}}]}}}}"""
 @Test fun onlyOpenLicensedLandscapeImagesAreAccepted(){assertEquals(1,AutoCovers.candidates(sample("CC BY-SA 4.0")).size);assertTrue(AutoCovers.candidates(sample("All rights reserved")).isEmpty());assertEquals("Photographer · CC BY-SA 4.0",AutoCovers.candidates(sample("CC BY-SA 4.0")).single().credit)}
 @Test fun untrustedImageHostsAreRejected(){assertTrue(AutoCovers.candidates(sample("CC BY 4.0","https://example.com/test.jpg")).isEmpty());assertTrue(AutoCovers.candidates(sample("CC0","http://upload.wikimedia.org/test.jpg")).isEmpty())}
 @Test fun coverUsesVisitRatherThanDeparturePoint(){val a=Stop(place=Place(name="Origin",country="India",lat=10.0,lon=70.0),transit=true);val b=Stop(place=Place(name="Destination",country="India",lat=12.0,lon=75.0));assertEquals(b.place,AutoCovers.destination(Trip(title="Trip",stops=listOf(a,b))));assertNull(AutoCovers.destination(Trip(title="Empty")))}
}
