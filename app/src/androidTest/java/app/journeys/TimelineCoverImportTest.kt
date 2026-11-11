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
import java.util.zip.ZipInputStream

@RunWith(AndroidJUnit4::class)
class TimelineCoverImportTest {
 @get:Rule val ui=createAndroidComposeRule<MainActivity>()
 @Test fun importApprovedTimelineAndLicensedCovers(){
  Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("approvedTimeline")=="true")
  val c=ApplicationProvider.getApplicationContext<Context>();val store=Store(c)
  val expected=store.decode(File(c.filesDir,"expected-timeline-before.json").readText());assertEquals(expected,store.read())
  val next=store.decode(File(c.filesDir,"approved-timeline.json").readText());assertEquals(expected.prefs,next.prefs)
  assertEquals(expected.trips.size+3,next.trips.size)
  val existing=Photos.refs(expected).toSet()
  ZipInputStream(File(c.filesDir,"approved-covers.zip").inputStream()).use{zip->var e=zip.nextEntry;while(e!=null){val n=e.name;require(!e.isDirectory&&!n.contains('/'));val bytes=zip.readBytes();require(bytes.size<=2_000_000)
   if(n=="cover-library.json")File(c.filesDir,n).writeBytes(bytes)
   else{require(Photos.safe(n)&&n.endsWith(".jpg")&&!n.startsWith("asset:"));require(n !in existing);require(Photos.validImage(bytes));Photos.file(c,n).writeBytes(bytes)}
   e=zip.nextEntry
  }}
  assertTrue(next.trips.all{!it.cover.isNullOrBlank()})
  expected.trips.filter{it.cover!=null}.forEach{old->assertEquals(old.cover,next.trips.find{it.id==old.id}?.cover)}
  next.trips.forEach{assertNotNull("Cover decodes: ${it.title}",Photos.read(c,it.cover))}
  File(c.filesDir,"before-timeline-${uid()}.json").writeText(store.encode(expected));store.save(next);assertEquals(next,store.read())
  ui.activityRule.scenario.recreate();ui.waitForIdle();ui.onNodeWithText("Past").performClick();ui.onNodeWithTag("trip-search").performTextReplacement("Hampi")
  ui.onNode(hasText("Hampi road trip") and !hasSetTextAction()).performClick();ui.waitForIdle()
  ui.onNodeWithTag("main-list").performScrollToNode(hasText("Photo source & license"));ui.onNodeWithText("Photo source & license").assertExists()
  val t=next.trips.single{it.title=="Hampi road trip"};val place=t.stops.first{it.place.name=="Hampi"}.place
  // The offline cache must resolve without needing another network download.
  val cached=AutoCovers.fetch(c,place);assertNotNull(cached)
  assertTrue(next.trips.sumOf{it.memories.count{m->m.sourceId?.startsWith("timeline:")==true}}>40)
  assertEquals("2026-01-26",t.end)
  val image=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!;File(c.filesDir,"timeline-covered-trip.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)}
  assertEquals(next,store.read());listOf("approved-timeline.json","expected-timeline-before.json","approved-covers.zip").forEach{File(c.filesDir,it).delete()}
 }
}
