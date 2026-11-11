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

@RunWith(AndroidJUnit4::class)
class VerifiedUpdateTest {
 @get:Rule val ui=createAndroidComposeRule<MainActivity>()
 @Test fun applyStagedCorrectionAndCheckRoute(){
  Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("approvedUpdate")=="true")
  val c=ApplicationProvider.getApplicationContext<Context>();val s=Store(c)
  val next=s.decode(File(c.filesDir,"approved-update.json").readText())
  assertEquals(s.read().prefs,next.prefs)
  if(s.read()!=next){assertEquals(s.decode(File(c.filesDir,"expected-before-update.json").readText()),s.read());val rollback=File(c.filesDir,"before-update-${uid()}.json");rollback.writeText(s.encode(s.read()));s.save(next)}
  assertEquals(next,s.read());ui.activityRule.scenario.recreate();ui.waitForIdle()
  ui.onNodeWithText("Past").performClick();ui.onNodeWithTag("trip-search").performTextReplacement("Hong Kong");ui.waitForIdle()
  ui.onNode(hasText("Hong Kong") and !hasSetTextAction()).performClick();ui.waitForIdle()
  val t=s.read().trips.single{it.title=="Hong Kong"};assertEquals(3,t.legs.size)
  assertEquals(listOf("Singapore","Hong Kong","Hyderabad"),Travel.routePlaces(listOf(t)).map{it.name})
  assertEquals(listOf("Hong Kong"),Travel.visited(Data(trips=listOf(t))).map{it.name})
  assertEquals(1,s.read().trips.single{it.title=="Singapore"}.legs.size)
  assertTrue(Travel.visited(s.read()).any{it.name=="Raipur"})
  ui.onNodeWithTag("main-list").performScrollToNode(hasTestTag("travel-map"));ui.onNodeWithTag("travel-map").assertExists()
  val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!
  val f=File(c.filesDir,"verified-international-route.png");f.outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
  ui.onNodeWithTag("main-list").performScrollToIndex(0);ui.onNodeWithText("Back").performClick()
  ui.onNodeWithTag("nav-Insights").performClick();ui.waitForIdle();ui.onNodeWithText("Your completed travel history to date").assertExists()
  assertEquals(next,s.read());File(c.filesDir,"approved-update.json").delete();File(c.filesDir,"expected-before-update.json").delete()
 }
}
