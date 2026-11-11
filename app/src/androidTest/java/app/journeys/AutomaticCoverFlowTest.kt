package app.journeys
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutomaticCoverFlowTest {
 @get:Rule val ui=createAndroidComposeRule<MainActivity>()
 private val c get()=ApplicationProvider.getApplicationContext<Context>()
 private var original:Data?=null
 @After fun restore(){original?.let{ui.activityRule.scenario.close();Store(c).save(it)}}
 private fun city(label:String,query:String,result:String){ui.onNodeWithTag("field-$label").performScrollTo().performTextReplacement(query);ui.waitUntil(15000){ui.onAllNodes(hasText(result)).fetchSemanticsNodes().isNotEmpty()};ui.onNodeWithText(result).performScrollTo().performClick()}
 @Test fun citySelectionAutomaticallyGetsCoverAfterSave(){
  Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("liveCovers")=="true")
  original=Store(c).read();Store(c).save(Data(prefs=Prefs(autoCovers=true)));ui.activityRule.scenario.recreate()
  ui.onNodeWithContentDescription("Add trip").performClick();ui.onNodeWithTag("field-Trip name").performTextReplacement("QA automatic cover")
  city("From","Hyderabad","Hyderabad, Telangana, India");city("To","Paris","Paris, Île-de-France, France")
  ui.onNodeWithText("Save trip").performClick()
  ui.waitUntil(60000){Store(c).read().trips.singleOrNull()?.cover!=null}
  val trip=Store(c).read().trips.single();assertTrue(!trip.coverCredit.isNullOrBlank());assertNotNull(Photos.read(c,trip.cover))
 }
}
