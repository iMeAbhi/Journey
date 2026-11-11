package app.journeys

import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CoverPhoto(val ref:String,val credit:String,val source:String)
data class CoverCandidate(val image:String,val credit:String,val source:String,val width:Int,val height:Int)
object AutoCovers {
 fun destination(t:Trip)=t.stops.firstOrNull{!it.transit}?.place
 fun allowedLicense(s:String)=s.startsWith("CC BY ")||s.startsWith("CC BY-SA ")||s.startsWith("CC0")||s=="Public domain"
 private fun clean(s:String)=s.replace(Regex("<[^>]*>"),"").replace("&amp;","&").replace("&quot;","\"").replace(Regex("\\s+")," ").trim().take(600)
 fun candidates(json:String,allowPortrait:Boolean=false):List<CoverCandidate>{
  val root=JsonParser.parseString(json).asJsonObject
  val pages=root.getAsJsonObject("query")?.getAsJsonObject("pages") ?: return emptyList()
  return pages.entrySet().mapNotNull{(_,raw)->runCatching{
   val p=raw.asJsonObject;val title=p.get("title").asString
   if(Regex("map|logo|flag|diagram|portrait",RegexOption.IGNORE_CASE).containsMatchIn(title))return@mapNotNull null
   val i=p.getAsJsonArray("imageinfo").first().asJsonObject;val m=i.getAsJsonObject("extmetadata")
   fun meta(k:String)=m?.getAsJsonObject(k)?.get("value")?.asString.orEmpty()
   val license=meta("LicenseShortName");if(!allowedLicense(license))return@mapNotNull null
   val w=i.get("width").asInt;val h=i.get("height").asInt
   if((!allowPortrait&&(w<h||w<600))||w<350||h<350)return@mapNotNull null
   val image=i.get("thumburl")?.asString ?: return@mapNotNull null
   val source=i.get("descriptionurl")?.asString ?: return@mapNotNull null
   if(!safeUrl(image)||!safeUrl(source))return@mapNotNull null
   CoverCandidate(image,"${clean(meta("Artist")).ifBlank{"Wikimedia Commons"}} · $license",source,w,h)
  }.getOrNull()}.sortedBy{ kotlin.math.abs(it.width.toDouble()/it.height-1.6) }
 }
 private fun safeUrl(s:String)=runCatching{val u=URL(s);u.protocol=="https"&&(u.host=="en.wikipedia.org"||u.host=="commons.wikimedia.org"||u.host=="upload.wikimedia.org"||u.host=="thumb.wikimedia.org")}.getOrDefault(false)
 internal fun get(url:String,limit:Int):ByteArray {
  require(safeUrl(url));val conn=URL(url).openConnection() as HttpURLConnection
  conn.connectTimeout=10000;conn.readTimeout=15000;conn.setRequestProperty("User-Agent","Journeys/1.2 (Android personal travel journal)")
  return try{require(conn.responseCode==200);conn.inputStream.use{input->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=limit);out.write(buffer,0,n)};out.toByteArray()}}finally{conn.disconnect()}
 }
 @Synchronized fun fetch(c:Context,p:Place):CoverPhoto? {
  val file=AtomicFile(File(c.filesDir,"cover-library.json"));val gson=Gson();val type=object:TypeToken<MutableMap<String,CoverPhoto>>(){}.type
  val library=runCatching{file.openRead().bufferedReader().use{gson.fromJson<MutableMap<String,CoverPhoto>>(it,type)}}.getOrNull() ?: mutableMapOf()
  val key=Travel.placeKey(p)
  library[key]?.takeIf{Photos.safe(it.ref)&&Photos.file(c,it.ref).exists()}?.let{return it}
  fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
  val suffix="&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata&iiurlwidth=1200&format=json"
  // Ask the destination's article for its lead photograph, then verify the file's open licence on Commons.
  val lead=runCatching{val article="https://en.wikipedia.org/w/api.php?action=query&titles=${enc(p.name)}&redirects=1&prop=pageimages%7Ccoordinates&piprop=name&format=json";val pages=JsonParser.parseString(get(article,1_000_000).toString(Charsets.UTF_8)).asJsonObject.getAsJsonObject("query").getAsJsonObject("pages");val page=pages.entrySet().firstOrNull()?.value?.asJsonObject;val point=page?.getAsJsonArray("coordinates")?.firstOrNull()?.asJsonObject;if(point!=null&&Travel.km(p,Place(name=p.name,country=p.country,lat=point.get("lat").asDouble,lon=point.get("lon").asDouble))<60)page.get("pageimage")?.asString else null}.getOrNull()
  val requests=buildList{
   if(lead!=null)add("https://commons.wikimedia.org/w/api.php?action=query&titles=${enc("File:$lead")}$suffix")
   add("https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=${enc("\"${p.name}\" ${p.country} filetype:bitmap")}&gsrnamespace=6&gsrlimit=16$suffix")
   add("https://commons.wikimedia.org/w/api.php?action=query&generator=geosearch&ggscoord=${p.lat}%7C${p.lon}&ggsradius=10000&ggsnamespace=6&ggslimit=20$suffix")
  }
  for(url in requests){val options=runCatching{candidates(get(url,2_000_000).toString(Charsets.UTF_8))}.getOrDefault(emptyList())
  for(candidate in options.take(3)){
   val result=runCatching{val bytes=get(candidate.image,6_000_000);val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds);require(bounds.outWidth in 1..1800&&bounds.outHeight in 1..1800);val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: error("Invalid image");val ref=try{Photos.save(c,bitmap)}finally{bitmap.recycle()};CoverPhoto(ref,candidate.credit,candidate.source)}.getOrNull() ?: continue
   library[key]=result;val stream=file.startWrite();try{stream.write(gson.toJson(library).toByteArray());file.finishWrite(stream)}catch(e:Exception){file.failWrite(stream);throw e};return result
  }
  }
  return null
 }
}
