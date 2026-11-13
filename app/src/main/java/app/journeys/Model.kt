package app.journeys

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.*

fun uid()=UUID.randomUUID().toString()
enum class TripKind { UPCOMING, PAST, WISHLIST }
enum class Mode(val label:String){FLIGHT("Flight"),TRAIN("Train"),ROAD("Road"),BUS("Bus"),BIKE("Bike"),WALK("Walk"),BOAT("Boat"),OTHER("Other")}
data class Place(val key:String=uid(),val name:String,val country:String,val region:String="",val lat:Double,val lon:Double,val alias:String="",val population:Long=0)
data class Stop(val id:String=uid(),val place:Place,val transit:Boolean=false,val note:String="")
data class Leg(val id:String=uid(),val from:String,val to:String,val mode:Mode=Mode.TRAIN,val km:Double?=null,val departureDate:String?=null)
data class JournalPoint(val lat:Double,val lon:Double,val time:String,val label:String="Recorded place",val placeId:String?=null,val venue:String?=null,val venuePhoto:String?=null,val venueCredit:String?=null,val venueSource:String?=null)
data class Memory(val id:String=uid(),val date:String,val note:String="",val photo:String?=null,val city:String?=null,val sourceId:String?=null,val points:List<JournalPoint>?=null,val photoCredit:String?=null,val photoSource:String?=null,val ticketEmailId:String?=null)
data class TaskItem(val id:String=uid(),val title:String,val done:Boolean=false)
data class Trip(val id:String=uid(),val title:String,val kind:TripKind=TripKind.UPCOMING,val start:String="",val end:String="",val companions:String="",val notes:String="",val budget:String="",val currency:String="INR",val cover:String?=null,val coverCredit:String?=null,val coverSource:String?=null,val stops:List<Stop> = emptyList(),val legs:List<Leg> = emptyList(),val memories:List<Memory> = emptyList(),val checklist:List<TaskItem> = emptyList())
data class HomeBase(val city:String,val from:String)
data class Prefs(val name:String="",val avatar:String?=null,val theme:String="Solid",val mode:String="System",val accent:String="Teal",val autoCovers:Boolean?=true,val syncGmail:Boolean=true,val syncCalendar:Boolean=true,val syncOnOpen:Boolean=false,val lastSync:Long=0,val syncConnected:Boolean=false,val homeBases:List<HomeBase>?=null,val leaveSettings:LeaveSettings?=null)
enum class BookingType { FLIGHT, TRAIN, HOTEL, BUS, TRAVEL }
enum class BookingState { CONFIRMED, CANCELLED }
data class Booking(val id:String=uid(),val sourceIds:List<String>,val type:BookingType,val provider:String="",val reference:String="",val title:String,val start:String="",val end:String="",val origin:String="",val destination:String="",val note:String="",val state:BookingState=BookingState.CONFIRMED,val updated:Long=0,val tripId:String?=null,val ignored:Boolean=false,val review:Boolean=true)
data class Data(val version:Int=1,val trips:List<Trip> = emptyList(),val prefs:Prefs=Prefs(),val bookings:List<Booking> = emptyList())
object Travel {
 fun initialRoute(t:Trip,from:Place,to:Place,mode:Mode,roundTrip:Boolean):Trip {
  require(placeKey(from)!=placeKey(to)){"Choose different departure and destination places"}
  val origin=Stop(place=from,transit=true,note="Departure point")
  val destination=Stop(place=to)
  val back=Stop(place=from,transit=true,note="Return point")
  return t.copy(stops=if(roundTrip)listOf(origin,destination,back)else listOf(origin,destination),legs=listOf(Leg(from=origin.id,to=destination.id,mode=mode))+if(roundTrip)listOf(Leg(from=destination.id,to=back.id,mode=mode))else emptyList())
 }
 fun routePlaces(trips:List<Trip>)=trips.flatMap{it.stops}.map{it.place}.distinctBy{placeKey(it)}
 fun insightNights(data:Data,year:Int?,today:LocalDate=LocalDate.now()):Long = recordedNights(data,year,today).size.toLong()
 fun recordedNights(data:Data,year:Int?,today:LocalDate):Set<LocalDate> {
  val homes=data.prefs.homeBases.orEmpty().mapNotNull{home->
   runCatching{date(home.from) to home.city.trim()}.getOrNull()
  }.sortedBy{it.first}
  val recorded=mutableSetOf<LocalDate>()
  for(trip in completed(data)){
   val destinations=trip.stops.filterNot{it.transit}.map{it.place.name}
   if(destinations.isEmpty())continue
   var day=date(trip.start)
   var end=minOf(date(trip.end),today)
   if(year!=null){
    day=maxOf(day,LocalDate.of(year,1,1))
    end=minOf(end,LocalDate.of(year+1,1,1))
   }
   while(day<end){
    val home=homes.lastOrNull{it.first<=day}?.second
    if(destinations.none{it.equals(home,ignoreCase=true)})recorded.add(day)
    day=day.plusDays(1)
   }
  }
  return recorded
 }
 fun date(s:String)=LocalDate.parse(s)
 fun nights(t:Trip):Long=if(t.start.isBlank()||t.end.isBlank())0 else ChronoUnit.DAYS.between(date(t.start),date(t.end)).coerceAtLeast(0)
 fun bucket(t:Trip,today:LocalDate)=if(t.kind==TripKind.UPCOMING && t.end.isNotBlank() && date(t.end)<today)TripKind.PAST else t.kind
 fun daysUntil(t:Trip,today:LocalDate)=if(t.start.isBlank())null else ChronoUnit.DAYS.between(today,date(t.start))
 fun nightsInYear(t:Trip,year:Int):Long {if(t.kind!=TripKind.PAST||t.start.isBlank()||t.end.isBlank())return 0;val a=maxOf(date(t.start),LocalDate.of(year,1,1));val b=minOf(date(t.end),LocalDate.of(year+1,1,1));return ChronoUnit.DAYS.between(a,b).coerceAtLeast(0)}
 fun homeLog(t: Trip) = t.kind == TripKind.PAST && t.stops.isEmpty() && t.legs.isEmpty() && t.title.contains(" journal · ", ignoreCase = true)
 fun completed(data:Data,year:Int?=null)=data.trips.filter{it.kind==TripKind.PAST&&!homeLog(it)&&(year==null||date(it.start).year==year)}
 fun visited(data:Data)=data.trips.filter{it.kind==TripKind.PAST}.flatMap{it.stops}.filterNot{it.transit}.map{it.place}.distinctBy{placeKey(it)}
 fun placeKey(p:Place)=listOf(p.name,p.country,p.region).joinToString("|"){it.trim().lowercase()}
 fun km(a:Place,b:Place):Double {val dLat=Math.toRadians(b.lat-a.lat);val dLon=Math.toRadians(b.lon-a.lon);val h=sin(dLat/2).pow(2)+cos(Math.toRadians(a.lat))*cos(Math.toRadians(b.lat))*sin(dLon/2).pow(2);return 6371.0088*2*asin(sqrt(h.coerceIn(0.0,1.0)))}
 fun legKm(t:Trip,l:Leg):Double {val a=t.stops.find{it.id==l.from}?.place;val b=t.stops.find{it.id==l.to}?.place;return l.km ?: if(a!=null&&b!=null)km(a,b)else 0.0}
 fun modeCounts(trips:List<Trip>)=Mode.entries.associateWith{mode->trips.sumOf{t->t.legs.count{it.mode==mode}}}.filterValues{it>0}
 fun percentages(counts:List<Int>):List<Int>{val sum=counts.sum();if(sum==0)return counts.map{0};val raw=counts.map{it*100.0/sum};val result=raw.map{floor(it).toInt()}.toMutableList();val order=raw.indices.sortedByDescending{raw[it]-result[it]};repeat(100-result.sum()){result[order[it%order.size]]++};return result}
 fun issue(t:Trip,today:LocalDate):String? {
  if(t.title.trim().isEmpty()||t.title.length>200)return "Give your trip a name (up to 200 characters)"
  if(t.kind!=TripKind.WISHLIST||t.start.isNotEmpty()||t.end.isNotEmpty()){
   val a=runCatching{date(t.start)}.getOrNull() ?: return "Choose a valid start date"
   val b=runCatching{date(t.end)}.getOrNull() ?: return "Choose a valid return date"
   if(b<a)return "Return date must be on or after departure"
   if(t.kind==TripKind.PAST&&b>today)return "A completed trip cannot end in the future"
  }
  if(t.budget.isNotBlank()&&(t.budget.toDoubleOrNull()?.let{it.isFinite()&&it>=0}!=true))return "Budget must be a positive number or zero"
  if(t.stops.size>500||t.memories.size>1000||t.checklist.size>500)return "This trip is too large"
  return null
 }
 fun validate(data:Data){
  require(data.version==1&&data.trips.size<=2000&&data.bookings.size<=10000)
  require(data.trips.map{it.id}.distinct().size==data.trips.size)
  require(data.prefs.theme in listOf("Solid","Material You","Glass")&&data.prefs.mode in listOf("System","Light","Dark")&&data.prefs.accent in listOf("Teal","Coral","Blue","Violet"))
  require(data.prefs.name.length<=60&&Photos.safe(data.prefs.avatar))
  data.trips.forEach{t->require(issue(t,LocalDate.of(9999,12,31))==null);require(Photos.safe(t.cover));require(t.id.isNotBlank());require(t.stops.map{it.id}.distinct().size==t.stops.size);t.stops.forEach{s->require(s.place.name.isNotBlank()&&s.place.country.isNotBlank()&&s.place.lat.isFinite()&&s.place.lat in -85.0..85.0&&s.place.lon.isFinite()&&s.place.lon in -180.0..180.0)};t.legs.forEach{l->require(l.from!=l.to&&t.stops.any{it.id==l.from}&&t.stops.any{it.id==l.to}&&(l.km==null||l.km.isFinite()&&l.km>=0))};t.memories.forEach{require(it.points.orEmpty().size<=3000);it.points.orEmpty().forEach{p->require(p.lat.isFinite()&&p.lat in -85.0..85.0&&p.lon.isFinite()&&p.lon in -180.0..180.0);require(Photos.safe(p.venuePhoto));java.time.OffsetDateTime.parse(p.time)};date(it.date);require(it.note.length<=20000&&Photos.safe(it.photo))};require(t.notes.length<=20000)}
  require(data.bookings.map{it.id}.distinct().size==data.bookings.size)
  data.bookings.forEach{b->require(b.sourceIds.isNotEmpty()&&b.title.length<=1000);if(b.start.isNotBlank())date(b.start);if(b.end.isNotBlank())date(b.end)}
 }
}
fun demo(today:LocalDate):Data {
 fun p(key:String,name:String,region:String,lat:Double,lon:Double)=Place(key,name,"India",region,lat,lon)
 val mumbai=Stop(place=p("1275339","Mumbai","Maharashtra",19.076,72.878));val kochi=Stop(place=p("1273874","Kochi","Kerala",9.932,76.267));val alleppey=Stop(place=p("1278985","Alappuzha","Kerala",9.49,76.34));val jaipur=Stop(place=p("1269515","Jaipur","Rajasthan",26.912,75.787));val goa=Stop(place=p("1260607","Panaji","Goa",15.491,73.828));val shimla=Stop(place=p("1256237","Shimla","Himachal Pradesh",31.105,77.173))
 return Data(trips=listOf(
  Trip(id="demo-kerala",title="Kerala, slowly",start=today.plusDays(39).toString(),end=today.plusDays(45).toString(),companions="Me, a friend",cover="asset:kerala.jpg",stops=listOf(mumbai.copy(transit=true),kochi,alleppey),legs=listOf(Leg(from=mumbai.id,to=kochi.id,mode=Mode.FLIGHT),Leg(from=kochi.id,to=alleppey.id,mode=Mode.TRAIN)),notes="Slow mornings, backwaters and a little room to wander.",checklist=listOf(TaskItem(title="Book a houseboat"),TaskItem(title="Pack a rain jacket",done=true))),
  Trip(id="demo-jaipur",title="A weekend in Jaipur",kind=TripKind.PAST,start=today.minusDays(28).toString(),end=today.minusDays(25).toString(),cover="asset:jaipur.jpg",stops=listOf(mumbai.copy(transit=true),jaipur),legs=listOf(Leg(from=mumbai.id,to=jaipur.id,mode=Mode.TRAIN)),memories=listOf(Memory(date=today.minusDays(27).toString(),note="Pink streets and unhurried afternoons.",photo="asset:jaipur.jpg"))),
  Trip(id="demo-goa",title="Goa after the rains",kind=TripKind.PAST,start=today.minusDays(66).toString(),end=today.minusDays(62).toString(),cover="asset:coast.jpg",stops=listOf(mumbai.copy(transit=true),goa),legs=listOf(Leg(from=mumbai.id,to=goa.id,mode=Mode.FLIGHT)),memories=listOf(Memory(date=today.minusDays(65).toString(),note="Sunset, sea air, nowhere to rush.",photo="asset:coast.jpg"))),
  Trip(id="demo-hills",title="Into the Himalayas",kind=TripKind.PAST,start=today.minusDays(135).toString(),end=today.minusDays(124).toString(),cover="asset:hills.jpg",stops=listOf(jaipur.copy(transit=true),shimla),legs=listOf(Leg(from=jaipur.id,to=shimla.id,mode=Mode.ROAD))),
  Trip(id="demo-wish",title="Japan in spring",kind=TripKind.WISHLIST,notes="Cherry blossoms and quiet train journeys.")
 ))
}


