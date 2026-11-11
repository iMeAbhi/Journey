package app.journeys
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveCoverServiceTest {
 @Test fun realOpenPhotoPortalAndOfflineReuse(){
  Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("liveCovers")=="true")
  val c=ApplicationProvider.getApplicationContext<Context>();val before=Store(c).read()
  val place=Place(name="Paris",country="France",region="Île-de-France",lat=48.8566,lon=2.3522)
  val result=AutoCovers.fetch(c,place)
  assertNotNull("The live destination lookup must find an open image",result)
  assertTrue(result!!.credit.contains("CC")||result.credit.contains("Public domain"))
  assertTrue(result.source.startsWith("https://commons.wikimedia.org/"));assertNotNull(Photos.read(c,result.ref))
  assertEquals(result,AutoCovers.fetch(c,place));assertEquals(before,Store(c).read())
 }
}
