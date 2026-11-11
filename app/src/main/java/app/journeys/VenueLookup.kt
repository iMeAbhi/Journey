package app.journeys

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder

internal data class Landmark(val name:String,val distance:Int,val imageFile:String?)
internal object VenueLookup {
 private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
 internal fun parse(json:String):List<Landmark>{
  val pages=JsonParser.parseString(json).asJsonObject.getAsJsonObject("query")?.getAsJsonArray("pages") ?: return emptyList()
  return pages.mapNotNull { raw ->
   val page=raw.asJsonObject
   val distance=page.getAsJsonArray("coordinates")?.firstOrNull()?.asJsonObject?.get("dist")?.asDouble
    ?: return@mapNotNull null
   if(distance !in 0.0..180.0 || page.has("missing"))return@mapNotNull null
   Landmark(page.get("title").asString,distance.toInt(),page.get("pageimage")?.asString)
  }.sortedBy{it.distance}.take(5)
 }
 fun nearby(p:JournalPoint):List<Landmark> {
  val coord=enc("${p.lat}|${p.lon}")
  val url="https://en.wikipedia.org/w/api.php?action=query&generator=geosearch&ggscoord=$coord&ggsradius=180&ggslimit=12&ggsnamespace=0&prop=coordinates%7Cpageimages&codistancefrompoint=$coord&coprimary=primary&piprop=name&formatversion=2&format=json"
  return parse(AutoCovers.get(url,1_000_000).toString(Charsets.UTF_8))
 }
 fun photo(context:Context,landmark:Landmark):CoverPhoto? {
  val file=landmark.imageFile ?: return null
  val url="https://commons.wikimedia.org/w/api.php?action=query&titles=${enc("File:$file")}&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata&iiurlwidth=800&format=json"
  val candidate=AutoCovers.candidates(AutoCovers.get(url,1_000_000).toString(Charsets.UTF_8),allowPortrait=true).firstOrNull() ?: return null
  val bytes=AutoCovers.get(candidate.image,6_000_000)
  val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
  BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
  if(bounds.outWidth !in 1..1800||bounds.outHeight !in 1..2600)return null
  val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: return null
  return try{CoverPhoto(Photos.save(context,bitmap),candidate.credit,candidate.source)}finally{bitmap.recycle()}
 }
}

@Composable internal fun VenueCard(visit:CityVisit,save:(JournalPoint)->Unit){
 val point=visit.point
 val context=LocalContext.current
 val scope=rememberCoroutineScope()
 val uri=LocalUriHandler.current
 var loading by remember(point){mutableStateOf(false)}
 var options by remember(point){mutableStateOf<List<Landmark>?>(null)}
 var message by remember(point){mutableStateOf("")}
 var editing by remember(point){mutableStateOf(false)}
 var name by remember(point){mutableStateOf(point.venue.orEmpty())}
 Panel(Modifier.fillMaxWidth()){
  if(point.venuePhoto!=null)Picture(point.venuePhoto,Modifier.fillMaxWidth().height(150.dp),point.venue)
  Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
   Text(point.venue ?: visit.area,style=MaterialTheme.typography.titleMedium)
   Small(if(point.venue==null)journalPointDetail(point) else journalPointDetail(point).substringBefore(" · "))
   point.venueCredit?.let{credit->
    TextButton(onClick={point.venueSource?.let{runCatching{uri.openUri(it)}}}){Text("Place photo · $credit",style=MaterialTheme.typography.labelSmall)}
   }
   Row{
    if(point.venue==null)TextButton(enabled=!loading,onClick={
     loading=true;message="";options=null
     scope.launch{
      try{options=withContext(Dispatchers.IO){VenueLookup.nearby(point)};if(options.isNullOrEmpty())message="No landmark found near this stop. You can name it yourself."}
      catch(e:CancellationException){throw e}catch(e:Exception){message="Couldn’t look up this stop. Try again when online."}finally{loading=false}
     }
    }){Text(if(loading)"Looking up…" else "Find place")}
    TextButton(enabled=!loading,onClick={editing=!editing}){Text(if(point.venue==null)"Name it" else "Edit name")}
    TextButton(onClick={runCatching{uri.openUri(journalMapLink(point))}}){Text("Map")}
   }
   if(message.isNotBlank())Small(message)
   options?.takeIf{it.isNotEmpty()}?.let{matches->
    Small("Nearby suggestions · choose only a place you visited")
    matches.forEach{match->
     TextButton(enabled=!loading,onClick={
      loading=true
      scope.launch{
       try{
        val photo=try{withContext(Dispatchers.IO){VenueLookup.photo(context,match)}}catch(e:CancellationException){throw e}catch(e:Exception){null}
        save(point.copy(venue=match.name,venuePhoto=photo?.ref,venueCredit=photo?.credit,venueSource=photo?.source))
       }finally{loading=false}
      }
     }){Text("${match.name} · ${match.distance} m away")}
    }
   }
   if(editing){
    OutlinedTextField(name,{name=it.take(180)},label={Text("Place name")},singleLine=true,modifier=Modifier.fillMaxWidth())
    TextButton(enabled=name.isNotBlank(),onClick={
     save(point.copy(venue=name.trim(),venuePhoto=null,venueCredit=null,venueSource=null));editing=false
    }){Text("Save place")}
   }
  }
 }
}
