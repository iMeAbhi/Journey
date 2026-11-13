package app.journeys

import com.google.gson.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.*

object BookingParser {
 fun clean(text:String)=text.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>")," ").replace(Regex("(?is)<[^>]+>")," ").replace("&nbsp;"," ").replace("&amp;","&").replace(Regex("[ \\t]+")," ").trim()
 private fun group(pattern:String,text:String)=Regex(pattern,RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
 fun date(text:String):String? {
  val s=text.trim().replace(Regex("(?i)(\\d)(st|nd|rd|th)\\b"),"$1").replace(',',' ' ).replace(Regex("\\s+")," ")
  for(pattern in listOf("uuuu-MM-dd","d/M/uuuu","d-M-uuuu","d.M.uuuu","d-MMM-uuuu","d-MMMM-uuuu","d/MMM/uuuu","d MMM uuuu","d MMMM uuuu","MMM d uuuu","MMMM d uuuu")){
   val result=runCatching{LocalDate.parse(s,DateTimeFormatter.ofPattern(pattern,Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)).toString()}.getOrNull();if(result!=null)return result
  };return null
 }
 fun dates(text:String):List<String> = Regex("\\b(?:\\d{4}-\\d{2}-\\d{2}|\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{4}|\\d{1,2}[-/][A-Za-z]{3,9}[-/]\\d{4}|\\d{1,2}(?:st|nd|rd|th)?\\s+[A-Za-z]{3,9}\\s+\\d{4}|[A-Za-z]{3,9}\\s+\\d{1,2},?\\s+\\d{4})\\b",RegexOption.IGNORE_CASE).findAll(text).mapNotNull{date(it.value)}.distinct().toList()
 fun text(sourceId:String,subject:String,body:String,updated:Long=0):Booking? {
  val text=clean(subject+"\n"+body).take(40000)
  val type=when{Regex("(?i)\\b(hotel|check.in|check.out|accommodation|stay reservation)\\b").containsMatchIn(text)->BookingType.HOTEL;Regex("(?i)\\b(train|IRCTC|railway)\\b").containsMatchIn(text)->BookingType.TRAIN;Regex("(?i)\\b(flight|airline|boarding|airport)\\b").containsMatchIn(text)->BookingType.FLIGHT;Regex("(?i)\\b(bus|coach)\\b").containsMatchIn(text)->BookingType.BUS;else->BookingType.TRAVEL}
  if(type==BookingType.TRAVEL&&!Regex("(?i)\\b(trip|travel|itinerary)\\b").containsMatchIn(text))return null
  if(!Regex("(?i)\\b(confirmed|confirmation|booking|reservation|ticket|itinerary|PNR|cancelled|canceled|rescheduled)\\b").containsMatchIn(text))return null
  val reference=group("(?:PNR|booking (?:id|reference|number)|reservation (?:id|number)|confirmation (?:number|code))\\s*[:#-]?\\s*([A-Z0-9-]{5,24})\\b",text).uppercase()
  val dates=dates(text)
  if(reference.isBlank()&&dates.isEmpty())return null
  if(Regex("(?i)\\b(sale|discount|offer|save up to|promo)\\b").containsMatchIn(subject)&&reference.isBlank())return null
  val origin=group("(?:from|origin|departure city)\\s*:\\s*([^\\n|;]{2,65})",text).substringBefore(" To:").substringBefore(" to:")
  val destination=group("(?:to|destination|city)\\s*:\\s*([^\\n|;]{2,65})",text).substringBefore(" Date:").substringBefore(" date:")
  fun labelled(label:String):String? {val line=Regex("(?im)(?:$label)\\s*[: -]\\s*([^\\n]{6,80})").find(text)?.groupValues?.get(1);return line?.let{dates(it).firstOrNull()}}
  val start=labelled("departure(?: date)?|check.in|travel date|journey date|date of journey|date") ?: dates.firstOrNull().orEmpty()
  val end=labelled("check.out|return(?: date)?|arrival date") ?: if(type==BookingType.HOTEL)dates.getOrNull(1) ?: start else start
  val cancelled=Regex("(?i)\\b(cancelled|canceled|cancellation confirmed|booking cancellation)\\b").containsMatchIn(subject) || Regex("(?i)(?:booking|reservation|flight|train) (?:has been |is )?(?:cancelled|canceled)").containsMatchIn(text)
  val provider=group("(?:airline|operator|hotel|provider)\\s*:\\s*([^\\n;|]{2,60})",text)
  return Booking(sourceIds=listOf(sourceId),type=type,provider=provider,reference=reference,title=subject.take(200).ifBlank{"Travel booking"},start=start,end=end,origin=origin,destination=destination,note="Check the original booking before confirming. "+if(start.isBlank())"Travel dates need manual review."else"",state=if(cancelled)BookingState.CANCELLED else BookingState.CONFIRMED,updated=updated)
 }
 private fun string(o:JsonObject,key:String)=o.get(key)?.takeUnless{it.isJsonNull}?.asString.orEmpty()
 fun calendar(account:String,calendar:String,event:JsonObject):Booking? {
  val id=string(event,"id");if(id.isBlank())return null;val source="calendar:$account:$calendar:$id"
  val title=string(event,"summary");val description=string(event,"description");val location=string(event,"location")
  val cancelled=string(event,"status")=="cancelled"
  val fallbackType=when{Regex("(?i)\\b(flight|airline)\\b").containsMatchIn(title)->BookingType.FLIGHT;Regex("(?i)\\b(train|rail)\\b").containsMatchIn(title)->BookingType.TRAIN;Regex("(?i)\\b(hotel|check.in|check.out)\\b").containsMatchIn(title)->BookingType.HOTEL;Regex("(?i)\\bbus\\b").containsMatchIn(title)->BookingType.BUS;else->null}
  val candidate=text(source,title,description+"\nDestination: "+location) ?: if(cancelled)Booking(sourceIds=listOf(source),type=BookingType.TRAVEL,title=title.ifBlank{"Cancelled calendar event"},state=BookingState.CANCELLED)else fallbackType?.let{Booking(sourceIds=listOf(source),type=it,title=title,destination=location,note="Calendar travel event. Confirm dates, route and booking details before importing.")}
  candidate ?: return null
  fun dateField(key:String)=event.getAsJsonObject(key)?.let{string(it,"date").ifBlank{string(it,"dateTime").take(10)}}.orEmpty()
  val start=dateField("start");var end=dateField("end").ifBlank{start}
  // Calendar all-day end dates are exclusive. Convert to the final travel day; hotel text dates win.
  if(event.getAsJsonObject("start")?.has("date")==true&&end.isNotBlank()&&end>start&&candidate.type!=BookingType.HOTEL)end=LocalDate.parse(end).minusDays(1).toString()
  val updated=runCatching{Instant.parse(string(event,"updated")).toEpochMilli()}.getOrDefault(0)
  return candidate.copy(start=start.ifBlank{candidate.start},end=if(candidate.type==BookingType.HOTEL&&candidate.end.isNotBlank())candidate.end else end,destination=candidate.destination.ifBlank{location},updated=updated,state=if(cancelled)BookingState.CANCELLED else candidate.state)
 }
 private fun reservation(html: String, source: String, subject: String, updated: Long): Booking? {
  fun JsonObject.obj(key: String) = get(key)?.takeIf { it.isJsonObject }?.asJsonObject
  val nodes = org.jsoup.Jsoup.parse(html).select("script[type=application/ld+json]").asSequence().take(20)
   .mapNotNull { runCatching { JsonParser.parseString(it.data()) }.getOrNull() }
   .flatMap { root ->
    when {
     root.isJsonArray -> root.asJsonArray.asSequence()
     root.isJsonObject -> root.asJsonObject.get("@graph")?.takeIf { it.isJsonArray }?.asJsonArray?.asSequence() ?: sequenceOf(root)
     else -> emptySequence()
    }
   }.filter { it.isJsonObject }.map { it.asJsonObject }
  val supported = mapOf("FlightReservation" to BookingType.FLIGHT, "TrainReservation" to BookingType.TRAIN,
   "BusReservation" to BookingType.BUS, "LodgingReservation" to BookingType.HOTEL)
  val reservations = nodes.mapNotNull { node ->
   val type = node.get("@type")?.takeIf { it.isJsonPrimitive }?.asString?.substringAfterLast('/')
   val mode = supported[type] ?: return@mapNotNull null
   val item = node.obj("reservationFor") ?: return@mapNotNull null
   fun value(obj: JsonObject, key: String) = obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
   fun day(raw: String) = runCatching { LocalDate.parse(raw.take(10)).toString() }.getOrDefault("")
   fun station(vararg keys: String) = keys.firstNotNullOfOrNull { key ->
    item.obj(key)?.let { value(it, "iataCode").ifBlank { value(it, "name") } }?.takeIf { it.isNotBlank() }
   }.orEmpty()
   val start = day(value(item, "departureTime").ifBlank { value(node, "checkinTime") })
   val end = if (mode == BookingType.HOTEL) day(value(node, "checkoutTime")).ifBlank { start } else start
   val reference = value(node, "reservationNumber").take(24)
   if (start.isBlank() && reference.isBlank()) return@mapNotNull null
   Booking(sourceIds = listOf(source), type = mode, reference = reference,
    title = subject.take(200).ifBlank { "Travel booking" }, start = start, end = end,
    origin = station("departureAirport", "departureStation", "departureBusStop"),
    destination = station("arrivalAirport", "arrivalStation", "arrivalBusStop").ifBlank { value(item, "name") },
    updated = updated, state = if (value(node, "reservationStatus").endsWith("ReservationCancelled", true) ||
     Regex("(?i)\\b(cancelled|canceled|cancellation)\\b").containsMatchIn(subject)) BookingState.CANCELLED else BookingState.CONFIRMED)
  }.take(2).toList()
  return reservations.singleOrNull()
 }
 fun gmail(account:String,message:JsonObject):Booking? {
  val payload=message.getAsJsonObject("payload") ?: return null
  val subject=payload.getAsJsonArray("headers")?.firstOrNull{it.asJsonObject.get("name")?.asString.equals("Subject",true)}?.asJsonObject?.get("value")?.asString.orEmpty()
  val source = "gmail:$account:${string(message,"id")}"
  val updated = string(message,"internalDate").toLongOrNull() ?: 0
  val htmlParts = mutableListOf<String>()
  fun body(part:JsonObject):String {val mime=string(part,"mimeType");val raw=part.getAsJsonObject("body")?.get("data")?.asString;val own=if(raw!=null&&mime in listOf("text/plain","text/html"))runCatching{String(Base64.getUrlDecoder().decode(raw),Charsets.UTF_8)}.getOrDefault("")else"";val children=part.getAsJsonArray("parts")?.map{body(it.asJsonObject)}.orEmpty();val text = if (mime == "text/html") { htmlParts += own.take(250_000); org.jsoup.Jsoup.parse(own.take(250_000)).wholeText() } else own;return (listOf(text)+children).joinToString("\n").take(40000)}
  val plain = body(payload)
  return htmlParts.firstNotNullOfOrNull { reservation(it, source, subject, updated) } ?: text(source, subject, plain, updated)
 }
}
object Dedup {
 private fun norm(s:String)=s.uppercase().filter{it.isLetterOrDigit()}
 fun strong(a:Booking,b:Booking):Boolean {
  if(a.sourceIds.any{it in b.sourceIds})return true
  if(a.reference.isBlank()||b.reference.isBlank()||norm(a.reference)!=norm(b.reference))return false
  if(a.type!=b.type)return false
  if(a.start.isBlank()||b.start.isBlank())return false
  if(a.start!=b.start)return false
  // Booking references can cover several legs: require matching route or property context too.
  val routes=a.origin.isNotBlank()&&a.destination.isNotBlank()&&b.origin.isNotBlank()&&b.destination.isNotBlank()&&norm(a.origin)==norm(b.origin)&&norm(a.destination)==norm(b.destination)
  val property=a.type==BookingType.HOTEL&&a.provider.isNotBlank()&&b.provider.isNotBlank()&&norm(a.provider)==norm(b.provider)&&a.end==b.end
  return routes||property
 }
 fun merge(existing:List<Booking>,incoming:List<Booking>):List<Booking> {
  val result=existing.toMutableList()
  incoming.sortedBy{it.updated}.forEach{fresh->
   var i=result.indexOfFirst{strong(it,fresh)}
   if(i<0&&fresh.reference.isNotBlank()){
    val candidates=result.indices.filter{j->val old=result[j];old.type==fresh.type&&norm(old.reference)==norm(fresh.reference)&&(fresh.state==BookingState.CANCELLED&&fresh.start.isBlank()||Regex("(?i)reschedul|date change|schedule change").containsMatchIn(fresh.title)&&norm(old.origin)==norm(fresh.origin)&&norm(old.destination)==norm(fresh.destination)&&fresh.origin.isNotBlank()&&fresh.destination.isNotBlank())}
    if(candidates.size==1)i=candidates.single()
   }
   if(i<0){result+=fresh;return@forEach}
   val old=result[i];val newer=fresh.updated>=old.updated
   val sourceIds=(old.sourceIds+fresh.sourceIds).distinct()
   if(!newer){result[i]=old.copy(sourceIds=sourceIds);return@forEach}
   val next=old.copy(sourceIds=sourceIds,title=fresh.title.ifBlank{old.title},provider=fresh.provider.ifBlank{old.provider},reference=fresh.reference.ifBlank{old.reference},start=fresh.start.ifBlank{old.start},end=fresh.end.ifBlank{old.end},origin=fresh.origin.ifBlank{old.origin},destination=fresh.destination.ifBlank{old.destination},state=fresh.state,updated=maxOf(old.updated,fresh.updated))
   val changed=old.start!=next.start||old.end!=next.end||old.state!=next.state||old.origin!=next.origin||old.destination!=next.destination
   result[i]=next.copy(review=old.review||changed,ignored=if(changed)false else old.ignored)
  };return result
 }
 fun possibleTrips(b:Booking,trips:List<Trip>)=trips.filter{t->b.start.isNotBlank()&&t.start.isNotBlank()&&b.start<=t.end&&b.end.ifBlank{b.start}>=t.start}
}
