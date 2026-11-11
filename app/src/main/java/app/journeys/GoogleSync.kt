package app.journeys

import com.google.gson.*
import java.net.*
import java.security.MessageDigest
import java.time.*

interface GoogleTransport {fun get(url:String,token:String):JsonObject}
class GoogleHttp:GoogleTransport {
 override fun get(url:String,token:String):JsonObject {
  require(url.startsWith("https://gmail.googleapis.com/")||url.startsWith("https://www.googleapis.com/calendar/"))
  val connection=URL(url).openConnection() as HttpURLConnection
  connection.connectTimeout=15000;connection.readTimeout=20000;connection.instanceFollowRedirects=false;connection.setRequestProperty("Authorization","Bearer $token");connection.setRequestProperty("Accept","application/json")
  try{val code=connection.responseCode;if(code!=200)throw GoogleFailure(code,when(code){401->"Google access expired. Reconnect your account.";403->"Google access is not configured or permission was denied. Check Google setup.";429->"Google is limiting requests. Try again later.";else->"Google sync could not complete (HTTP $code). Your saved trips are unchanged."});val text=connection.inputStream.bufferedReader().use{reader->val chars=CharArray(8192);val out=StringBuilder();while(true){val n=reader.read(chars);if(n<0)break;require(out.length+n<=12_000_000){"Google response is too large"};out.append(chars,0,n)};out.toString()};return JsonParser.parseString(text).asJsonObject}finally{connection.disconnect()}
 }
}
class GoogleFailure(val code:Int,message:String):Exception(message)
data class SyncResult(val bookings:List<Booking>,val scanned:Int,val notice:String)
class GoogleSync(private val http:GoogleTransport=GoogleHttp()) {
 private fun encode(s:String)=URLEncoder.encode(s,"UTF-8")
 private fun hash(s:String)=MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).take(8).joinToString(""){"%02x".format(it)}
 fun fetch(token:String,prefs:Prefs,now:Instant=Instant.now()):SyncResult {
  require(token.isNotBlank());require(prefs.syncGmail||prefs.syncCalendar){"Select Gmail or Calendar first"}
  val incoming=mutableListOf<Booking>();var scanned=0;var account="";var limited=false
  if(prefs.syncGmail){
   val profile=http.get("https://gmail.googleapis.com/gmail/v1/users/me/profile",token);account=hash(profile.get("emailAddress").asString)
   val since=if(prefs.lastSync==0L)now.minusSeconds(730*86400L).epochSecond else (prefs.lastSync/1000-7*86400).coerceAtLeast(0)
   val query="after:$since {flight itinerary PNR hotel reservation train IRCTC booking ticket bus}"
   var page="";var pages=0
   do{val list=http.get("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=100&q=${encode(query)}"+if(page.isNotBlank())"&pageToken=${encode(page)}"else"",token);list.getAsJsonArray("messages")?.forEach{msg->val id=msg.asJsonObject.get("id").asString;val full=http.get("https://gmail.googleapis.com/gmail/v1/users/me/messages/${encode(id)}?format=full",token);scanned++;BookingParser.gmail(account,full)?.let{incoming+=it}};page=list.get("nextPageToken")?.asString.orEmpty();pages++;if(pages>=10&&page.isNotBlank())throw IllegalStateException("More than 1,000 matching emails. Narrow your Gmail history before syncing; nothing has been imported.")}while(page.isNotBlank())
  }
  if(prefs.syncCalendar){
   // Only the primary calendar is read. Shared calendars are not scanned by default.
   val list=http.get("https://www.googleapis.com/calendar/v3/users/me/calendarList?minAccessRole=owner&maxResults=250",token)
   val primary=list.getAsJsonArray("items")?.firstOrNull{it.asJsonObject.get("primary")?.asBoolean==true}?.asJsonObject ?: error("Your primary calendar was not found")
   val calendar=primary.get("id").asString;if(account.isBlank())account=hash(calendar)
   val min=now.minusSeconds(730*86400L).toString();val max=now.plusSeconds(730*86400L).toString();var page="";var pages=0
   do{val response=http.get("https://www.googleapis.com/calendar/v3/calendars/${encode(calendar)}/events?singleEvents=true&showDeleted=true&maxResults=250&timeMin=${encode(min)}&timeMax=${encode(max)}"+if(page.isNotBlank())"&pageToken=${encode(page)}"else"",token);response.getAsJsonArray("items")?.forEach{event->scanned++;BookingParser.calendar(account,calendar,event.asJsonObject)?.let{incoming+=it}};page=response.get("nextPageToken")?.asString.orEmpty();pages++;if(pages>=20&&page.isNotBlank())throw IllegalStateException("Calendar history is too large for one sync; nothing has been imported.")}while(page.isNotBlank())
  }
  return SyncResult(Dedup.merge(emptyList(),incoming),scanned,"$scanned source items checked. Review recognised bookings before importing. PDFs and unsupported formats need manual entry.")
 }
}
