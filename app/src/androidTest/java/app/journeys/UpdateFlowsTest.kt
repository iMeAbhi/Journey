package app.journeys

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class UpdateFlowsTest {
 @get:Rule val ui=createAndroidComposeRule<MainActivity>()
 private val c get()=ApplicationProvider.getApplicationContext<Context>()
 private lateinit var original:Data
 @Before fun setup(){original=Store(c).read();Store(c).save(demo(LocalDate.now()).copy(prefs=Prefs(autoCovers=false,)));ui.activityRule.scenario.recreate();ui.waitForIdle()}
 @After fun restore(){Store(c).save(original)}
 private fun shot(name:String){ui.waitForIdle();val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!;val f=File(c.getExternalFilesDir(null),"qa-update/$name.png");f.parentFile!!.mkdirs();f.outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}}
 private fun city(label:String,query:String,result:String){ui.onNodeWithTag("field-$label").performScrollTo().performTextReplacement(query);ui.waitUntil(15000){ui.onAllNodes(hasText(result)).fetchSemanticsNodes().isNotEmpty()};ui.onNodeWithText(result).performScrollTo().performClick()}
 @Test fun createRouteImmediatelyAndExploreAllTime(){
  ui.onNodeWithContentDescription("Add trip").performClick()
  ui.onNodeWithTag("field-Trip name").performTextReplacement("QA Singapore")
  city("From","Hyderabad","Hyderabad, Telangana, India")
  city("To","Singapore","Singapore, Singapore")
  ui.onNodeWithTag("round-trip").performScrollTo().performClick();shot("create-from-to")
  ui.onNodeWithText("Save trip").performClick();ui.waitForIdle()
  val added=Store(c).read().trips.single{it.title=="QA Singapore"}
  assertEquals(3,added.stops.size);assertEquals(2,added.legs.size);assertTrue(added.stops.first().transit)
  assertEquals(listOf("Hyderabad","Singapore"),Travel.routePlaces(listOf(added)).map{it.name})
  ui.onNodeWithTag("main-list").performScrollToNode(hasTestTag("travel-map"));ui.onNodeWithTag("travel-map").assertExists();shot("singapore-route")
  ui.onNodeWithText("Back").performClick();ui.onNodeWithTag("nav-Insights").performClick();ui.waitForIdle()
  ui.onNodeWithText("Your completed travel history to date").assertExists();ui.onNodeWithText("Through the years").assertExists()
  assertEquals(18L,Travel.insightNights(Store(c).read(),null));shot("insights-all-time")
  ui.onNodeWithText("By year").performClick();ui.onNodeWithContentDescription("Previous year").performClick();ui.waitForIdle();shot("insights-year")
  ui.onNodeWithText("All time").performClick();ui.onNodeWithContentDescription("Previous year").assertDoesNotExist()
 }
 @Test fun incompleteRouteIsNotSilentlySaved(){
  ui.onNodeWithContentDescription("Add trip").performClick();ui.onNodeWithTag("field-Trip name").performTextReplacement("Incomplete route")
  ui.onNodeWithTag("field-From").performScrollTo().performTextReplacement("Hyderabad")
  ui.onNodeWithText("Save trip").performClick();ui.onNodeWithText("Select both From and To from the city results").assertExists()
  assertEquals(5,Store(c).read().trips.size)
 }
 @Test fun journalCityFilterAndRecordedPlaces(){
  val data=Store(c).read();val t=data.trips.first();val date=t.start
  val a=Memory(date=date,note="QA city one",city="Kochi",points=listOf(JournalPoint(9.93,76.27,"${date}T10:00:00+05:30","Fort Kochi")))
  val b=Memory(date=date,note="QA city two",city="Alappuzha")
  Store(c).save(data.copy(trips=data.trips.map{if(it.id==t.id)it.copy(memories=listOf(a,b))else it}))
  ui.activityRule.scenario.recreate();ui.onNodeWithTag("nav-Journal").performClick();ui.waitForIdle()
  ui.onAllNodesWithText("Kochi").onFirst().performClick();ui.onNodeWithText("Places visited in Kochi").assertExists();ui.onAllNodesWithText("Fort Kochi").onFirst().assertExists();ui.onNodeWithText("Name it").performClick();ui.onNodeWithText("Place name").performTextInput("Fort Kochi waterfront");ui.onNodeWithText("Save place").performClick();ui.onAllNodesWithText("Fort Kochi waterfront").onFirst().assertExists();assertEquals("Fort Kochi waterfront",Store(c).read().trips.first().memories.first().points!!.single().venue);ui.onNodeWithTag("main-list").performScrollToNode(hasText("QA city one"));ui.onNodeWithText("QA city one").assertExists();ui.onNodeWithText("QA city two").assertDoesNotExist()
  ui.onNodeWithText("Places along the way").assertExists();ui.onAllNodesWithText("10:00 AM",substring=true).onLast().assertExists();ui.onAllNodes(hasText("Map") and !hasTestTag("nav-Map")).onLast().assertExists();shot("journal-city-places")
  ui.onNodeWithTag("main-list").performScrollToIndex(0);ui.onNodeWithText("All cities").performClick();ui.onNodeWithTag("main-list").performScrollToNode(hasText("QA city two"));ui.onNodeWithText("QA city two").assertExists()
 }
 @Test fun publicLandmarkLookupFindsAnAttributedPhoto(){
  val point=JournalPoint(28.5244,77.1855,"2025-10-28T10:00:00+05:30")
  val candidate=VenueLookup.nearby(point).single{it.name=="Qutb Minar"}
  val photo=VenueLookup.photo(c,candidate) ?: error("Expected open photo of Qutb Minar")
  try{
   assertTrue(photo.credit.contains("CC BY"))
   assertTrue(Photos.file(c,photo.ref).exists())
   assertTrue(photo.source.startsWith("https://commons.wikimedia.org/"))
  }finally{Photos.file(c,photo.ref).delete()}
 }
}
