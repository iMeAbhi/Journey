package app.journeys

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

/** Explicit, locally staged import; no personal data is embedded in this APK. */
@RunWith(AndroidJUnit4::class)
class ApprovedImportTest {
 @get:Rule val ui=createAndroidComposeRule<MainActivity>()
 @Test fun importAndVerifyApprovedPersonalHistory(){
  Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("approvedImport")=="true")
  val c=ApplicationProvider.getApplicationContext<Context>();val store=Store(c)
  val before=store.read();val staged=File(c.filesDir,"approved-import.json")
  val next=store.decode(staged.readText())
  assertEquals(before.prefs,next.prefs)
  val knownSamples=setOf("demo-kerala","demo-jaipur","demo-goa","demo-hills","demo-wish")
  before.trips.filterNot{it.id in knownSamples&&it.title.startsWith("Sample · ")}.forEach{old->assertEquals(old,next.trips.find{it.id==old.id})}
  assertTrue(next.trips.size>=30);assertTrue(next.trips.none{it.id in knownSamples})
  val snapshot=File(c.filesDir,"before-approved-import.json")
  assertFalse("Do not overwrite rollback snapshot",snapshot.exists());snapshot.writeText(store.encode(before))
  store.save(next);assertEquals(next,store.read())
  ui.activityRule.scenario.recreate();ui.waitForIdle()
  ui.onNodeWithText("Saved history could not be read",substring=true).assertDoesNotExist()
  ui.onNodeWithTag("nav-Trips").assertExists()
  ui.onNodeWithText("Past",useUnmergedTree=false).performClick();ui.waitForIdle()
  ui.onNodeWithTag("trip-search").performTextReplacement("Sandakphu")
  ui.onNodeWithText("Nepal / Sandakphu trek").assertExists().performClick();ui.waitForIdle()
  ui.onNodeWithText("Imported from your Google Calendar",substring=true).assertExists()
  ui.onNodeWithText("Back").performClick();ui.waitForIdle()
  ui.onNodeWithTag("nav-Map").performClick();ui.waitForIdle();ui.onNodeWithTag("travel-map").assertExists()
  ui.onNodeWithTag("nav-Insights").performClick();ui.waitForIdle()
  assertEquals(next,store.read())
  staged.delete()
 }
}
