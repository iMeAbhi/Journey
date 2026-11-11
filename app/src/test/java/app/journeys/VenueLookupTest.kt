package app.journeys

import org.junit.Assert.assertEquals
import org.junit.Test

class VenueLookupTest {
 @Test fun nearbyLandmarksAreRankedAndBounded() {
  val response="""{"query":{"pages":[
   {"title":"Farther away","coordinates":[{"dist":200.0}]},
   {"title":"Qutb Minar","coordinates":[{"dist":25.1}],"pageimage":"Qutb_Minar_2022.jpg"},
   {"title":"No location"},
   {"title":"Qutb Minar complex","coordinates":[{"dist":7.1}]}
  ]}}"""
  assertEquals(listOf(Landmark("Qutb Minar complex",7,null),Landmark("Qutb Minar",25,"Qutb_Minar_2022.jpg")),VenueLookup.parse(response))
 }
 @Test fun emptyResultDoesNotInventAPlace(){assertEquals(emptyList<Landmark>(),VenueLookup.parse("""{"batchcomplete":true}"""))}
}
