package app.journeys

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

internal fun journalNote(memory: Memory): String {
 val source=memory.sourceId.orEmpty()
 val note=memory.note
 return if (
  source.startsWith("trip-summary:") && note.startsWith("From your saved trip outline, ") && note.endsWith("not a daily Timeline observation.") ||
  source.startsWith("timeline:") && note.removePrefix("Connection / route-only locations. ").startsWith("Timeline recorded ") && note.endsWith("no activities or experiences have been invented.")
 ) "" else note
}

internal fun journalDates(start:String,end:String):String {
 val a=runCatching{LocalDate.parse(start)}.getOrNull() ?: return pretty(end,"d MMM yyyy")
 val b=runCatching{LocalDate.parse(end)}.getOrNull() ?: return pretty(start,"d MMM yyyy")
 return when {
  a==b -> pretty(end,"d MMM yyyy")
  a.year==b.year && a.month==b.month -> "${a.dayOfMonth}–${pretty(end,"d MMM yyyy")}"
  a.year==b.year -> "${pretty(start,"d MMM")} – ${pretty(end,"d MMM yyyy")}"
  else -> "${pretty(start,"d MMM yyyy")} – ${pretty(end,"d MMM yyyy")}"
 }
}

private data class Area(val name:String,val lat:Double,val lon:Double,val radius:Double)
private val journalAreas=listOf(
 Area("Marina Bay",1.283,103.860,1.2), Area("Bugis",1.300,103.856,.65),
 Area("Kampong Glam",1.303,103.859,.60), Area("Little India",1.307,103.852,.75),
 Area("Jalan Besar",1.310,103.858,.70), Area("Changi Airport area",1.359,103.989,2.0),
 Area("Causeway Bay",22.280,114.185,.72), Area("Wan Chai",22.277,114.173,.85),
 Area("Central",22.281,114.158,.95), Area("Admiralty",22.279,114.165,.65),
 Area("Tsim Sha Tsui",22.298,114.175,.95), Area("Jordan",22.305,114.171,.60),
 Area("Yau Ma Tei",22.313,114.171,.65), Area("Mong Kok",22.320,114.169,.78),
 Area("Sham Shui Po",22.330,114.162,.95), Area("North Point",22.291,114.199,.80),
 Area("Quarry Bay",22.287,114.211,.86), Area("Hong Kong Airport area",22.310,113.918,2.8),
 Area("Ella",6.873,81.047,2.1), Area("Mirissa",5.946,80.465,2.1),
 Area("Koggala",5.988,80.319,2.0), Area("Habaraduwa",5.995,80.307,1.3),
 Area("Talpe",5.998,80.278,1.6), Area("Unawatuna",6.010,80.249,1.7),
 Area("Galle",6.032,80.217,2.1)
)

internal fun journalPlaceName(point:JournalPoint,city:String?):String {
 point.venue?.let{return it}
 if(point.label.isNotBlank() && point.label.lowercase(Locale.ROOT) !in setOf("recorded place","recorded stop","route observation"))return point.label
 return journalAreas.map { a ->
  a to 111.2*hypot(point.lat-a.lat,(point.lon-a.lon)*cos(Math.toRadians(a.lat)))
 }.filter{(a,km)->km<=a.radius}.minByOrNull{it.second}?.first?.name
  ?: city?.takeUnless{it.isBlank() || it.contains("connection",true) || it.contains("route",true)}
  ?: "Along the route"
}

@Composable internal fun JournalPlaces(memory:Memory, onMap:((JournalPoint)->Unit)?=null){
 val points=memory.points.orEmpty()
 if(points.isEmpty())return
 val groups=remember(points,memory.city){points.groupBy{journalPlaceName(it,memory.city)}}
 val uri=LocalUriHandler.current
 var expanded by remember(memory.id){mutableStateOf(false)}
 Small("Places along the way")
 groups.forEach{(name,group)->
  val point=group.first()
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    Text(name,style=MaterialTheme.typography.bodyMedium)
    Small(if(group.size==1) journalPointDetail(point) else "${group.size} location pins")
   }
   if(group.size==1)TextButton(onClick={if(onMap!=null)onMap(point)else runCatching{uri.openUri(journalMapLink(point))}}){Text("Map")}
  }
 }
 if(groups.any{it.value.size>1}){
  TextButton(onClick={expanded=!expanded}){Text(if(expanded) "Hide location pins" else "Show location pins")}
  if(expanded) groups.filterValues{it.size>1}.forEach{(name,group)->
   group.forEach{point->
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     Column(Modifier.weight(1f)){Text(name,style=MaterialTheme.typography.bodyMedium);Small(journalPointDetail(point))}
     TextButton(onClick={if(onMap!=null)onMap(point)else runCatching{uri.openUri(journalMapLink(point))}}){Text("Map")}
    }
   }
  }
 }
}

internal fun journalPointDetail(point:JournalPoint):String {
 val time=runCatching{OffsetDateTime.parse(point.time).format(DateTimeFormatter.ofPattern("h:mm a"))}.getOrNull()
 val coords=String.format(Locale.ROOT,"%.4f, %.4f",point.lat,point.lon)
 return listOfNotNull(time,coords).joinToString(" · ")
}
internal fun journalMapLink(point:JournalPoint):String {
 val query="${point.lat},${point.lon}"
 val place=point.placeId?.let{"&query_place_id=${java.net.URLEncoder.encode(it,"UTF-8")}"}.orEmpty()
 return "https://www.google.com/maps/search/?api=1&query=$query$place"
}

internal data class CityVisit(val point:JournalPoint,val date:String,val area:String,val memoryId:String)

internal fun cityVisits(city:String,memories:List<Memory>):List<CityVisit> =
 memories.asSequence().sortedByDescending{it.date}
  .filterNot{it.note.startsWith("Connection / route-only locations. ") || it.sourceId?.endsWith(":True")==true}
  .flatMap{m->m.points.orEmpty().asSequence().filterNot{it.label.equals("Route observation",true)}.map{p->
   CityVisit(p,m.date,journalPlaceName(p,city),m.id)
  }}
  .distinctBy{v->v.point.placeId?.takeIf{it.isNotBlank()} ?: "${(v.point.lat*10000).roundToInt()},${(v.point.lon*10000).roundToInt()}"}
  .toList()

@Composable internal fun JournalCityIndex(cities:List<String>,entries:Map<String?,List<Memory>>,selected:String,confirm:(CityVisit,JournalPoint)->Unit,choose:(String)->Unit){
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text(if(selected=="All cities")"Places by city" else "Places visited in $selected",style=MaterialTheme.typography.titleMedium)
  if(selected=="All cities")Text("Pick a city to see the places you stopped.",style=MaterialTheme.typography.bodySmall)
  cities.forEach{city->
   val visits=remember(city,entries[city]){cityVisits(city,entries[city].orEmpty())}
   if(selected=="All cities"){
    OutlinedButton(onClick={choose(city)},modifier=Modifier.fillMaxWidth()){
     Text(city,Modifier.weight(1f))
     Text(if(visits.isEmpty())"Journal entries" else if(visits.size==1)"1 saved stop" else "${visits.size} saved stops")
    }
   }else if(visits.isEmpty()){
    Small("There are Journal entries for this city, but no individual stops were saved.")
   }else{
    visits.groupBy{it.date}.forEach{(date,stops)->
     Text(pretty(date,"d MMMM yyyy"),style=MaterialTheme.typography.titleSmall)
     stops.sortedBy{it.point.time}.forEach{visit->VenueCard(visit){confirm(visit,it)}}
    }
   }
  }
  HorizontalDivider()
 }
}
