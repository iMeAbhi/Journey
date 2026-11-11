@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.journeys

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.*
import kotlin.math.roundToInt

@Composable fun JourneysApp(data:Data,change:(Data)->Unit,today:LocalDate=LocalDate.now(),covers:(String?)->Unit={},photo:(String,Boolean)->Unit={_,_->},sync:()->Unit={},disconnect:()->Unit={},busy:Boolean=false,message:String="",clearMessage:()->Unit={},export:()->Unit={},restore:()->Unit={}){
 var journalCity by rememberSaveable{mutableStateOf("All cities")}
 var insightScope by rememberSaveable{mutableStateOf("All time")}
 var page by rememberSaveable{mutableStateOf("Trips")};var selected by rememberSaveable{mutableStateOf<String?>(null)};var tripTab by rememberSaveable{mutableStateOf("Upcoming")};var mapTab by rememberSaveable{mutableStateOf("Visited")};var search by rememberSaveable{mutableStateOf("")};var year by rememberSaveable{mutableIntStateOf(today.year)}
 var form by rememberSaveable{mutableStateOf("")};var editId by rememberSaveable{mutableStateOf<String?>(null)};var confirm by remember{mutableStateOf("")};var photoSheet by remember{mutableStateOf<String?>(null)};var placeSheet by remember{mutableStateOf<Place?>(null)};var bookingId by rememberSaveable{mutableStateOf<String?>(null)}

 var name by remember(data.prefs.name){mutableStateOf(data.prefs.name)};var task by remember(selected){mutableStateOf("")};var menu by remember{mutableStateOf(false)}
 val trip=data.trips.find{it.id==selected};val focus=LocalFocusManager.current;val keyboard=LocalSoftwareKeyboardController.current;val snack=remember{SnackbarHostState()};val list=remember(page,selected,tripTab,mapTab){LazyListState()}
 LaunchedEffect(message){if(message.isNotBlank()){snack.showSnackbar(message,withDismissAction=true);clearMessage()}}
 LaunchedEffect(search){list.scrollToItem(0)}
 LaunchedEffect(data.trips){if(journalCity!="All cities"&&data.trips.none{t->t.memories.any{it.city==journalCity}})journalCity="All cities"}
 fun navigate(p:String){focus.clearFocus();keyboard?.hide();page=p;selected=null;search=""}
 fun open(t:Trip){focus.clearFocus();keyboard?.hide();selected=t.id}
 fun save(t:Trip){change(data.copy(trips=if(data.trips.any{it.id==t.id})data.trips.map{if(it.id==t.id)t else it}else data.trips+t))}
 fun prefs(p:Prefs){focus.clearFocus();keyboard?.hide();change(data.copy(prefs=p))}
 fun choosePhoto(target:String){focus.clearFocus();keyboard?.hide();photoSheet=target}
 BackHandler(selected!=null||page!="Trips"){if(selected!=null)selected=null else navigate("Trips")}
 Box(Modifier.fillMaxSize()){
  Background()
  Scaffold(containerColor=Color.Transparent,contentColor=MaterialTheme.colorScheme.onBackground,snackbarHost={SnackbarHost(snack)},bottomBar={if(trip==null&&page!="Bookings")Box(Modifier.navigationBarsPadding().padding(horizontal=12.dp,vertical=6.dp)){Panel(Modifier.fillMaxWidth()){
   Row(Modifier.fillMaxWidth().padding(vertical=8.dp)){listOf("Map","Trips","Journal","Insights","Profile").forEach{tab->Column(Modifier.weight(1f).quietClick{navigate(tab)}.testTag("nav-$tab").padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){Icon(when(tab){"Map"->Icons.Outlined.Place;"Trips"->Icons.Outlined.Luggage;"Journal"->Icons.Outlined.MenuBook;"Insights"->Icons.Outlined.BarChart;else->Icons.Outlined.PersonOutline},null,Modifier.size(22.dp),tint=if(page==tab)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant);Text(tab,fontSize=10.sp,color=if(page==tab)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)}}}
  }}}){padding->
   LazyColumn(state=list,modifier=Modifier.fillMaxSize().padding(padding).padding(horizontal=18.dp).testTag("main-list"),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=10.dp,bottom=35.dp)){
    if(trip!=null){
     item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){TextButton(onClick={selected=null}){Icon(Icons.Outlined.ChevronLeft,null);Text("Back")};Spacer(Modifier.weight(1f));TextButton(onClick={form="trip"}){Text("Edit trip")};Box{IconButton(onClick={menu=true}){Icon(Icons.Outlined.MoreHoriz,"Trip options")};DropdownMenu(menu,{menu=false}){DropdownMenuItem(text={Text("Change cover")},onClick={menu=false;choosePhoto("cover:${trip.id}")});if(trip.cover!=null)DropdownMenuItem(text={Text("Remove cover")},onClick={menu=false;save(trip.copy(cover=null))});DropdownMenuItem(text={Text("Delete trip",color=MaterialTheme.colorScheme.error)},onClick={menu=false;confirm="trip"})}}}}
     item{TripHero(trip,today){choosePhoto("cover:${trip.id}")}}
     if(trip.kind==TripKind.UPCOMING&&trip.end<today.toString())item{Small("These dates have passed. Edit the trip and mark it Past when you confirm you travelled.")}
     if(trip.companions.isNotBlank())item{Small("Travelling with ${trip.companions}")}
     if(!trip.coverCredit.isNullOrBlank())item{val uri=LocalUriHandler.current;Small("Photo: ${trip.coverCredit} · cropped to fit");trip.coverSource?.let{source->TextButton(onClick={runCatching{uri.openUri(source)}}){Text("Photo source & license")}}}
     if(trip.cover==null)item{TextButton(onClick={covers(trip.id)}){Text("Find destination photo")}}

     if(trip.budget.isNotBlank())item{Panel(Modifier.fillMaxWidth()){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.AccountBalanceWallet,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(10.dp));Column{Text("${trip.currency} ${trip.budget}",fontSize=18.sp,fontWeight=FontWeight.Medium);Small("Planned budget")}}}}
     item{Section("Tickets","Add ticket"){form="ticket"}}
     val tickets=data.bookings.filter{it.tripId==trip.id&&!it.ignored&&it.type!=BookingType.HOTEL}
     val souvenirs=souvenirTickets(trip,tickets)
     items(souvenirs){ticket->SouvenirCard(ticket,trip)}
     val ticketNotes=trip.memories.filter{m->
      (m.sourceId?.startsWith("gmail-")==true||m.sourceId?.startsWith("goa-route-milestone:")==true) &&
       ticketMode(m.note)!=null && tickets.none{it.start==m.date&&it.type.name.equals(ticketMode(m.note),true)}
     }
     if(souvenirs.isEmpty()&&tickets.isEmpty()&&ticketNotes.isEmpty())item{Small("Add a route leg to generate a souvenir ticket, or add a ticket yourself.")}
     items(tickets.sortedBy{it.start},key={"ticket:${it.id}"}){b->
      val mode=when(b.type){BookingType.FLIGHT->"Flight";BookingType.TRAIN->"Train";BookingType.BUS->"Bus";else->if(b.sourceIds.any{it.startsWith("manual:")})"Car" else "Travel"}
      val source=when{b.state==BookingState.CANCELLED->"Cancelled booking";b.sourceIds.any{it.startsWith("manual:")}->"Added manually";else->"Booking record"}
      TicketCard(mode,b.title,b.start,listOf(b.provider,b.reference).filter{it.isNotBlank()}.joinToString(" · "),source,b.sourceIds.firstOrNull{it.startsWith("gmail:")}?.substringAfterLast(':')){bookingId=b.id}
     }
     items(ticketNotes.sortedBy{it.date},key={"ticket-note:${it.id}"}){m->
      TicketCard(ticketMode(m.note).orEmpty(),m.note,m.date,"","Email summary",m.ticketEmailId)
     }
     item{Section("Trip timeline","Add memory"){editId=null;form="memory"}}
     val datedMemories=trip.memories.filterNot{it.sourceId?.startsWith("trip-summary:")==true&&journalNote(it).isBlank()&&it.photo==null}
     val days=datedMemories.groupBy{it.date}.toSortedMap()
     item{
      val context=androidx.compose.ui.platform.LocalContext.current
      TextButton(onClick={
       val summary=buildString{
        appendLine(trip.title)
        appendLine(journalDates(trip.start,trip.end))
        if(trip.stops.isNotEmpty())appendLine(trip.stops.joinToString(" → "){it.place.name})
        days.forEach{(date,memories)->
         appendLine()
         appendLine(pretty(date,"d MMMM yyyy"))
         memories.sortedBy{m->m.points.orEmpty().minOfOrNull{it.time}.orEmpty()}.forEach{m->
          val names=m.points.orEmpty().filterNot{it.label=="Route observation"}.mapNotNull{it.venue}.distinct()
          val details=(listOf(journalNote(m))+names).filter{it.isNotBlank()}.joinToString(" · ")
          if(details.isNotBlank())appendLine(listOfNotNull(m.city,details).joinToString(" · "))
         }
        }
       }
       val send=android.content.Intent(android.content.Intent.ACTION_SEND).apply{
        type="text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT,summary.trim())
       }
       context.startActivity(android.content.Intent.createChooser(send,"Share journey"))
      }){Text("Share journey")}
     }
     if(days.isEmpty())item{Small("Add a dated memory to start your trip timeline.")}
     days.forEach{(date,memories)->
      item(key="trip-day:$date"){Text(pretty(date,"d MMMM yyyy"),style=MaterialTheme.typography.titleMedium)}
      items(memories.sortedBy{m->m.points.orEmpty().minOfOrNull{it.time}.orEmpty()},key={it.id}){m->
       Panel(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
         m.city?.let{Small(it)}
         journalNote(m).takeIf{it.isNotBlank()}?.let{Text(it,fontSize=15.sp)}
         JournalPlaces(m)
         if(m.photo!=null)Picture(m.photo,Modifier.fillMaxWidth().height(185.dp).quietClick{choosePhoto("memory:${trip.id}:${m.id}")})
         if(m.sourceId?.startsWith("gmail-timeline:")==true)Small("Visit time unavailable")
         Row{
          TextButton(onClick={editId=m.id;form="memory"}){Text("Edit memory")}
          IconButton(onClick={choosePhoto("memory:${trip.id}:${m.id}")}){Icon(Icons.Outlined.AddPhotoAlternate,"Memory photo")}
          IconButton(onClick={editId=m.id;confirm="memory"}){Icon(Icons.Outlined.DeleteOutline,"Delete memory")}
         }
        }
       }
      }
     }
     if(trip.notes.isNotBlank())item{Text(trip.notes,fontSize=14.sp,lineHeight=21.sp)}
     item{Section("Your route","Add stop"){editId=null;form="stop"}}
     if(trip.stops.isEmpty())item{Small("Add cities or custom places. Transit stops won't count as visits.")}
     if(trip.stops.isNotEmpty())item{TravelMap(listOf(trip),Modifier.heightIn(max=260.dp)){placeSheet=it};Small("Route lines connect stops; they are not road or rail navigation.")}
     itemsIndexed(trip.stops,key={_,s->s.id}){i,s->Column{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("${i+1}",fontSize=12.sp,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(end=12.dp));Column(Modifier.weight(1f)){Text(s.place.name,fontSize=14.sp,fontWeight=FontWeight.SemiBold);Small(listOf(s.place.region,s.place.country,if(s.transit)"Transit only"else"").filter{it.isNotBlank()}.joinToString(" · "))};IconButton(onClick={editId=s.id;form="stop"}){Icon(Icons.Outlined.Edit,"Edit stop",Modifier.size(18.dp))};IconButton(onClick={editId=s.id;confirm="stop"}){Icon(Icons.Outlined.Close,"Remove stop",Modifier.size(18.dp))}};if(s.note.isNotBlank())Small(s.note);Divider()}}
     item{Section("Getting there","Add leg"){editId=null;form="leg"}}
     if(trip.stops.size<2)item{Small("Add at least two stops to record flight, train, road or other journeys.")}
     items(trip.legs,key={it.id}){leg->Row(Modifier.fillMaxWidth().quietClick{editId=leg.id;form="leg"}.padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically){Icon(modeIcon(leg.mode),null,tint=modeColor(leg.mode),modifier=Modifier.size(23.dp));Column(Modifier.weight(1f).padding(start=12.dp)){Text("${trip.stops.find{it.id==leg.from}?.place?.name} → ${trip.stops.find{it.id==leg.to}?.place?.name}",fontSize=13.sp);Small("${leg.mode.label} · ${Travel.legKm(trip,leg).roundToInt()} km${if(leg.km==null)" straight-line estimate"else" recorded"}")};IconButton(onClick={editId=leg.id;confirm="leg"}){Icon(Icons.Outlined.Close,"Remove leg",Modifier.size(17.dp))}}}
     item{Section("Packing & to-dos");Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){OutlinedTextField(task,{task=it.take(200)},Modifier.weight(1f).testTag("task-input"),placeholder={Text("Something to remember",fontSize=12.sp)},singleLine=true);IconButton(onClick={if(task.isNotBlank()){save(trip.copy(checklist=trip.checklist+TaskItem(title=task.trim())));task="";focus.clearFocus()}}){Icon(Icons.Outlined.Add,"Add task")}}}
     items(trip.checklist,key={it.id}){item->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Checkbox(item.done,{done->save(trip.copy(checklist=trip.checklist.map{if(it.id==item.id)it.copy(done=done)else it}))});Text(item.title,fontSize=13.sp,modifier=Modifier.weight(1f));IconButton(onClick={save(trip.copy(checklist=trip.checklist.filterNot{it.id==item.id}))}){Icon(Icons.Outlined.Close,"Remove task",Modifier.size(16.dp))}}}
     val linked=data.bookings.filter{it.tripId==trip.id&&!it.ignored&&it.type==BookingType.HOTEL}
     if(linked.isNotEmpty())item{Section("Bookings");linked.forEach{b->BookingRow(b){bookingId=b.id}}}
    }else when(page){
     "Trips"->{
      item{Heading("Trips",data.prefs,add={form="trip"}){navigate("Profile")}}
      val pending=data.bookings.count{it.review&&!it.ignored}
      if(pending>0)item{TextButton(onClick={navigate("Bookings")}){Icon(Icons.Outlined.Inbox,null,Modifier.size(18.dp));Text("Review $pending booking${if(pending==1)""else"s"}",Modifier.padding(start=8.dp))}}
      item{Tabs(listOf("Upcoming","Past","Wishlist"),tripTab){tripTab=it;search=""}}
      if(data.trips.size>5||search.isNotBlank())item{OutlinedTextField(search,{search=it},Modifier.fillMaxWidth().testTag("trip-search"),placeholder={Text("Find a journey")},leadingIcon={Icon(Icons.Outlined.Search,null)},singleLine=true,shape=CircleShape)}
      val kind=when(tripTab){"Past"->TripKind.PAST;"Wishlist"->TripKind.WISHLIST;else->TripKind.UPCOMING}
      val shown=data.trips.filter{Travel.bucket(it,today)==kind&&(it.title.contains(search,true)||it.stops.any{s->s.place.name.contains(search,true)})}.let{if(kind==TripKind.UPCOMING)it.sortedBy{t->t.start}else it.sortedByDescending{t->t.start}}
      if(shown.isEmpty())item{Empty(if(data.trips.isEmpty())"Your next chapter starts here"else"Room for another adventure",if(data.trips.isEmpty())"Add a journey, connect bookings, or explore with clearly marked fictional examples."else"Add a trip to your ${tripTab.lowercase()} journeys.","Add a trip"){form="trip"};if(data.trips.isEmpty())TextButton(onClick={confirm="demo"}){Text("Explore with dummy data")}}
      if(shown.isNotEmpty()){item{TripHero(shown.first(),today){open(shown.first())}};item{Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){shown.first().legs.map{it.mode}.distinct().take(4).forEach{Icon(modeIcon(it),null,Modifier.size(21.dp),tint=MaterialTheme.colorScheme.primary)};Small("${shown.first().stops.size} stops${if(shown.first().companions.isNotBlank())" · ${shown.first().companions}"else""}")}};items(shown.drop(1),key={it.id}){t->TripRow(t){open(t)};Divider()}}
      if(kind==TripKind.UPCOMING){val recent=data.trips.filter{it.kind==TripKind.PAST}.sortedByDescending{it.start}.take(3);if(recent.isNotEmpty()){item{Section("Recent journeys")};items(recent,key={"recent-${it.id}"}){t->TripRow(t){open(t)};Divider()}}}
     }
     "Map"->{
      item{Heading("Your map",data.prefs){navigate("Profile")}};item{Tabs(listOf("Visited","Planned","Wishlist"),mapTab){mapTab=it}}
      val shown=data.trips.filter{it.kind==when(mapTab){"Planned"->TripKind.UPCOMING;"Wishlist"->TripKind.WISHLIST;else->TripKind.PAST}}
      val places=shown.flatMap{it.stops}.filterNot{it.transit}.map{it.place}.distinctBy{Travel.placeKey(it)}
      item{TravelMap(shown){placeSheet=it}}
      item{Stats(listOf("${places.size}" to "cities","${places.map{it.country}.distinct().size}" to "countries","${shown.size}" to "trips"));Small("${places.map{it.country to it.region}.filter{it.second.isNotBlank()}.distinct().size} states / regions · Transit-only stops excluded");Divider()}
      item{Small("Filled pins are visits. Hollow pins are departure points or connections; they stay on the route without increasing visited-place counts.")}
      if(places.isEmpty())item{Empty("Places, not just pins","Add stops to a trip. Completed visits appear here; upcoming plans and wishlists stay separate.")}
      items(places,key={Travel.placeKey(it)}){p->Row(Modifier.fillMaxWidth().quietClick{placeSheet=p}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.Place,null,tint=MaterialTheme.colorScheme.primary);Column(Modifier.weight(1f).padding(start=10.dp)){Text(p.name,fontSize=14.sp,fontWeight=FontWeight.SemiBold);Small(listOf(p.region,p.country).filter{it.isNotBlank()}.joinToString(", "))};Icon(Icons.Outlined.ChevronRight,null)}}
     }
     "Journal"->{
      item{Heading("Journal",data.prefs,"Little things worth keeping"){navigate("Profile")}}
      val allEntries=data.trips.flatMap{t->t.memories.map{t to it}}.sortedByDescending{it.second.date}
      val cityEntries=allEntries.groupBy{(_,m)->m.city?.takeUnless{it.endsWith(" route",true)}}
      val cities=cityEntries.keys.filterNotNull().sorted()
      if(cities.isNotEmpty())item{Choices(listOf("All cities")+cities,journalCity){journalCity=it}}
      val entries=allEntries.filter{journalCity=="All cities"||it.second.city==journalCity}
      if(cities.isNotEmpty())item{
       JournalCityIndex(if(journalCity=="All cities")cities else listOf(journalCity),cityEntries.mapValues{(_,entries)->entries.map{it.second}},journalCity,{visit,next->
        change(data.copy(trips=data.trips.map{trip->trip.copy(memories=trip.memories.map{m->if(m.id==visit.memoryId)m.copy(points=m.points?.map{p->if(p==visit.point)next else p})else m})}))
       }){journalCity=it}
      }
      if(entries.isEmpty())item{Empty("Bring a journey back to life","Open a trip and add a memory, then attach a photo. Your photos stay on this phone.")}
      items(entries,key={it.second.id}){(t,m)->Panel(Modifier.fillMaxWidth()){
       if(m.photo!=null)Picture(m.photo,Modifier.fillMaxWidth().height(220.dp).quietClick{open(t)})
       Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(m.city ?: t.title,style=MaterialTheme.typography.titleMedium)
        Small(if(m.sourceId?.startsWith("trip-summary:")==true)journalDates(t.start,t.end)else pretty(m.date,"d MMM yyyy"))
        journalNote(m).takeIf{it.isNotBlank()}?.let{Text(it,fontSize=14.sp,lineHeight=20.sp)}
        JournalPlaces(m)
        if(!m.photoCredit.isNullOrBlank()){
         val uri=LocalUriHandler.current;Small("Destination photo: ${m.photoCredit}")
         m.photoSource?.let{source->TextButton(onClick={runCatching{uri.openUri(source)}}){Text("Photo source & license")}}
        }
        TextButton(onClick={open(t)}){Text("Open journey")}
       }
      }}
     }
     "Insights"->{
      item{Heading("Insights",data.prefs,"The shape of your journeys"){navigate("Profile")}}
      item{Choices(listOf("All time","By year"),insightScope){insightScope=it}}
      val allTime=insightScope=="All time"
      if(!allTime)item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){IconButton(onClick={year--},enabled=year>1900){Icon(Icons.Outlined.ChevronLeft,"Previous year")};Text("$year",fontSize=17.sp,fontWeight=FontWeight.SemiBold);IconButton(onClick={year++},enabled=year<today.year){Icon(Icons.Outlined.ChevronRight,"Next year")}}}
      val trips=Travel.completed(data,if(allTime)null else year);val previous=Travel.completed(data,year-1);val nights=Travel.insightNights(data,if(allTime)null else year,today);val before=Travel.insightNights(data,year-1,today)
      item{Column(Modifier.testTag("insight-totals")){Stats(listOf("${trips.size}" to "completed trips","$nights" to "recorded nights away"));Small(if(allTime)"Your completed travel history to date"else"${signed(trips.size-previous.size)} trips · ${signed((nights-before).toInt())} nights vs ${year-1}")};Divider()}
      item{Section(if(allTime)"Through the years"else"A year in motion");Small(if(allTime)"Completed trips by departure year"else"Completed trips by departure month");if(allTime)YearChart(trips.groupingBy{Travel.date(it.start).year}.eachCount())else MonthChart((1..12).map{m->trips.count{Travel.date(it.start).monthValue==m}});Divider()}
      item{Section("How you travelled");Small("By recorded journey count");Spacer(Modifier.height(8.dp));ModeChart(Travel.modeCounts(trips));Divider()}
      val total=trips.sumOf{t->t.legs.sumOf{Travel.legKm(t,it)}};val estimates=trips.sumOf{t->t.legs.count{it.km==null}}
      item{Text("${"%,.0f".format(total)} km",fontSize=24.sp,fontWeight=FontWeight.SemiBold);Small(if(estimates>0)"Includes $estimates straight-line estimates. Routes and actual transport distances may differ."else"From the distances you recorded.")}
      val longest=trips.maxByOrNull{Travel.nights(it)}
      if(longest!=null)item{Section("Your longest escape");TripRow(longest){open(longest)}}
      val places=Travel.visited(data.copy(trips=trips));item{Divider();Section(if(allTime)"A lifetime of places"else"Places this year");Stats(listOf("${places.size}" to "cities","${places.map{it.country}.distinct().size}" to "countries","${places.map{it.country to it.region}.filter{it.second.isNotBlank()}.distinct().size}" to "regions"));Small("Only completed trips and non-transit stops count.")}
      if(trips.isEmpty())item{Small("Mark a journey Past after you travel. Planned bookings do not count as completed travel.")}
     }
     "Profile"->{
      item{Section("Home history","Edit"){form="homes"};data.prefs.homeBases.orEmpty().forEach{Small("${it.city} · from ${pretty(it.from,"d MMM yyyy")}")}}
      item{Heading("Profile",data.prefs){choosePhoto("@profile")}}
      item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(15.dp)){Avatar(data.prefs,{choosePhoto("@profile")},68);Column{Text(data.prefs.name.ifBlank{"Your travel story"},fontSize=20.sp,fontWeight=FontWeight.SemiBold);TextButton(onClick={choosePhoto("@profile")}){Text("Change photo")}}}}
      item{OutlinedTextField(name,{name=it.take(60)},Modifier.fillMaxWidth().testTag("profile-name"),label={Text("Your name")},singleLine=true,trailingIcon={TextButton(onClick={prefs(data.prefs.copy(name=name.trim()))}){Text("Save")}})}
      item{Section("Appearance");Choices(listOf("Solid","Material You","Glass"),data.prefs.theme){prefs(data.prefs.copy(theme=it))};Choices(listOf("System","Light","Dark"),data.prefs.mode){prefs(data.prefs.copy(mode=it))};Choices(listOf("Teal","Coral","Blue","Violet"),data.prefs.accent){prefs(data.prefs.copy(accent=it))};if(data.prefs.theme=="Material You")Small("Material You follows your wallpaper palette; accent choices apply to Solid and Glass.")}
      item{Divider();Section("Destination photos");Toggle("Automatic destination covers",data.prefs.autoCovers!=false){prefs(data.prefs.copy(autoCovers=it))};Small("Openly licensed Wikimedia photos, cached on your phone. Only the destination name is sent; your photos always take priority.");TextButton(onClick={covers(null)}){Text("Fill missing trip pictures")}}
      item{Divider();Section("Bookings, brought together","Review"){navigate("Bookings")};Small("Optional, read-only Google access. Recognised bookings wait in your inbox; nothing is added to trips without review.");Toggle("Read Gmail bookings",data.prefs.syncGmail){prefs(data.prefs.copy(syncGmail=it))};Toggle("Read primary Google Calendar",data.prefs.syncCalendar){prefs(data.prefs.copy(syncCalendar=it))};Toggle("Sync on open (every 12 hours)",data.prefs.syncOnOpen){prefs(data.prefs.copy(syncOnOpen=it))};Row{Button(onClick={if(data.prefs.syncConnected)sync()else form="setup"},enabled=!busy&&(data.prefs.syncGmail||data.prefs.syncCalendar)){Text(if(data.prefs.syncConnected)"Sync now"else"Google setup required")};if(data.prefs.syncConnected)TextButton(onClick=disconnect){Text("Disconnect")}};if(data.prefs.lastSync>0)Small("Last synced ${Instant.ofEpochMilli(data.prefs.lastSync).atZone(ZoneId.systemDefault()).toLocalDate()}");TextButton(onClick={form="setup"}){Text("Google connection setup")}}
      item{Divider();Section("Your data");TextButton(onClick=export){Text("Export complete backup")};TextButton(onClick={confirm="restore"}){Text("Restore backup")};TextButton(onClick={confirm="demo"}){Text("Load dummy data")};TextButton(onClick={confirm="clear"}){Text("Clear travel data",color=MaterialTheme.colorScheme.error)};Small("Journeys 1.2.1 · Stored on your phone\nInternet is used only for optional Google sync. No tracking or location permission. No connection to Days or Capital.\nCity search: GeoNames (CC BY 4.0). Map: Natural Earth (public domain). Sample destination photos are fictional.")}
     }
     "Bookings"->{
      item{Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={navigate("Trips")}){Icon(Icons.Outlined.ChevronLeft,null);Text("Back")};Text("Booking inbox",fontSize=22.sp,fontWeight=FontWeight.SemiBold)}}
      item{Small("Gmail + Calendar are checked for repeat source IDs and booking reference, date and route matches. Uncertain matches stay separate for review.");Button(onClick={if(data.prefs.syncConnected)sync()else form="setup"},enabled=!busy){Text(if(data.prefs.syncConnected)"Sync Google"else"Google setup required")}}
      if(data.bookings.isEmpty())item{Empty("Your bookings, ready to review","Connect Google in Profile. Add trips manually whenever a booking is missing or its format isn't recognised.")}
      val bookings=data.bookings.sortedWith(compareBy<Booking>{!it.review}.thenBy{it.ignored}.thenBy{it.start})
      items(bookings,key={it.id}){b->Column{BookingRow(b){bookingId=b.id};Row{if(b.ignored)TextButton(onClick={change(data.copy(bookings=data.bookings.map{if(it.id==b.id)it.copy(ignored=false,review=true)else it}))}){Text("Reopen")}else TextButton(onClick={change(data.copy(bookings=data.bookings.map{if(it.id==b.id)it.copy(ignored=true,review=false)else it}))}){Text("Ignore")}};Divider()}}
     }
    }
    if(busy)item{Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){CircularProgressIndicator(Modifier.size(20.dp));Small("Working… your saved journeys stay safe.")}}
   }
  }
 }
 when(form){
  "homes"->HomeHistoryForm(data.prefs.homeBases.orEmpty(),today,{form=""}){homes->prefs(data.prefs.copy(homeBases=homes));form=""}
  "ticket"->if(trip!=null)TicketForm(trip,{form=""}){b->change(data.copy(bookings=data.bookings+b));form=""}
  "trip"->TripForm(trip,today,{form=""}){save(it);form="";selected=it.id}
  "stop"->if(trip!=null)StopForm(trip.stops.find{it.id==editId},{form=""}){stop->if(trip.stops.any{it.id!=stop.id&&Travel.placeKey(it.place)==Travel.placeKey(stop.place)}){form="duplicate-stop"}else{save(trip.copy(stops=if(trip.stops.any{it.id==stop.id})trip.stops.map{if(it.id==stop.id)stop else it}else trip.stops+stop));form=""}}
  "duplicate-stop"->AlertDialog(onDismissRequest={form=""},title={Text("Stop already in this trip")},text={Text("Edit the existing stop instead of adding a duplicate.")},confirmButton={TextButton(onClick={form=""}){Text("OK")}})
  "leg"->if(trip!=null&&trip.stops.size>=2)LegForm(trip,trip.legs.find{it.id==editId},{form=""}){leg->save(trip.copy(legs=if(trip.legs.any{it.id==leg.id})trip.legs.map{if(it.id==leg.id)leg else it}else trip.legs+leg));form=""}else AlertDialog(onDismissRequest={form=""},title={Text("Add two stops first")},confirmButton={TextButton(onClick={form=""}){Text("OK")}})
  "memory"->if(trip!=null)MemoryForm(trip,trip.memories.find{it.id==editId},today,{form=""}){memory->save(trip.copy(memories=if(trip.memories.any{it.id==memory.id})trip.memories.map{if(it.id==memory.id)memory else it}else trip.memories+memory));form=""}
  "setup"->AlertDialog(onDismissRequest={form=""},title={Text("Connect Google safely")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Small("Google requires an Android OAuth client for package app.journeys and this APK's signing certificate. Enable the Gmail and Calendar APIs and add your account as a test user if the consent screen is in testing.");Small("Google registration is not complete for this preview. Manual journeys work normally. Complete the setup guide before trying the connection; no password or token should be entered into Journeys.")}},confirmButton={TextButton(onClick={form="";sync()}){Text("Try Google connection")}},dismissButton={TextButton(onClick={form=""}){Text("Got it")}})
 }
 if(confirm.isNotBlank())AlertDialog(onDismissRequest={confirm=""},title={Text(when(confirm){"trip"->"Delete this journey?";"stop"->"Remove this stop?";"leg"->"Remove this journey leg?";"memory"->"Delete this memory?";"demo"->"Replace with dummy journeys?";"restore"->"Replace travel history?";else->"Clear travel data?"})},text={Text(when(confirm){"stop"->"Journey legs connected to this stop will also be removed.";"restore","demo","clear"->"This replaces your local travel data. Export a backup first if you want to keep it.";else->"This cannot be undone inside the app."})},confirmButton={TextButton(onClick={when(confirm){"trip"->{change(data.copy(trips=data.trips.filterNot{it.id==selected},bookings=data.bookings.map{if(it.tripId==selected)it.copy(tripId=null,review=true)else it}));selected=null};"stop"->trip?.let{save(it.copy(stops=it.stops.filterNot{s->s.id==editId},legs=it.legs.filterNot{l->l.from==editId||l.to==editId}))};"leg"->trip?.let{save(it.copy(legs=it.legs.filterNot{l->l.id==editId}))};"memory"->trip?.let{save(it.copy(memories=it.memories.filterNot{m->m.id==editId}))};"demo"->{change(demo(today).copy(prefs=data.prefs));selected=null};"clear"->{change(Data(prefs=data.prefs));selected=null};"restore"->restore()};confirm=""}){Text("Continue")}},dismissButton={TextButton(onClick={confirm=""}){Text("Cancel")}})
 photoSheet?.let{target->ModalBottomSheet(onDismissRequest={photoSheet=null}){Column(Modifier.fillMaxWidth().padding(horizontal=22.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text(if(target=="@profile")"Profile photo"else"Journey photo",fontSize=22.sp,fontWeight=FontWeight.SemiBold);TextButton(onClick={photoSheet=null;photo(target,false)}){Icon(Icons.Outlined.PhotoLibrary,null);Text("Choose from Photos",Modifier.padding(start=12.dp))};TextButton(onClick={photoSheet=null;photo(target,true)}){Icon(Icons.Outlined.PhotoCamera,null);Text("Take Photo",Modifier.padding(start=12.dp))};TextButton(onClick={when{target=="@profile"->prefs(data.prefs.copy(avatar=null));target.startsWith("cover:")->data.trips.find{it.id==target.substringAfter(':')}?.let{save(it.copy(cover=null))};target.startsWith("memory:")->{val parts=target.split(':');data.trips.find{it.id==parts[1]}?.let{save(it.copy(memories=it.memories.map{m->if(m.id==parts[2])m.copy(photo=null)else m}))}}};photoSheet=null}){Text("Remove photo")};Spacer(Modifier.height(15.dp))}}}
 placeSheet?.let{place->ModalBottomSheet(onDismissRequest={placeSheet=null}){Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text(place.name,fontSize=25.sp,fontWeight=FontWeight.SemiBold);Small(listOf(place.region,place.country).filter{it.isNotBlank()}.joinToString(", "));data.trips.filter{it.stops.any{s->Travel.placeKey(s.place)==Travel.placeKey(place)}}.forEach{t->TripRow(t){placeSheet=null;open(t)}};Spacer(Modifier.height(20.dp))}}}
 data.bookings.find{it.id==bookingId}?.let{b->BookingReview(b,data,today,{bookingId=null}){reviewed,target,newTrip->change(data.copy(trips=if(newTrip!=null)data.trips+newTrip else data.trips,bookings=data.bookings.map{if(it.id==b.id)reviewed.copy(tripId=target)else it}));bookingId=null}}
}
fun signed(n:Int)=if(n>=0)"+$n"else"$n"
@Composable fun Toggle(label:String,value:Boolean,change:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,fontSize=13.sp,modifier=Modifier.weight(1f));Switch(value,change)}}
@Composable fun BookingRow(b:Booking,click:()->Unit){Column(Modifier.fillMaxWidth().quietClick(onClick=click).padding(vertical=9.dp).testTag("booking-${b.id}"),verticalArrangement=Arrangement.spacedBy(4.dp)){Row(verticalAlignment=Alignment.CenterVertically){Icon(if(b.state==BookingState.CANCELLED)Icons.Outlined.EventBusy else Icons.Outlined.ConfirmationNumber,null,tint=if(b.state==BookingState.CANCELLED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,modifier=Modifier.size(19.dp));Text(b.title,fontSize=14.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f).padding(start=8.dp),maxLines=2);Icon(Icons.Outlined.ChevronRight,null,Modifier.size(17.dp))};Small(listOf(b.start.ifBlank{"Dates need review"},b.reference,b.sourceIds.map{it.substringBefore(':')}.distinct().joinToString(" + ")).filter{it.isNotBlank()}.joinToString(" · "));Text(when{b.ignored->"Ignored";b.state==BookingState.CANCELLED->"Cancelled · ${if(b.review)"review update"else"acknowledged"}";b.review&&b.tripId!=null->"Booking changed · review update";b.review->"Ready for review";b.tripId!=null->"Linked to a trip";else->"Reviewed"},fontSize=10.sp,color=if(b.state==BookingState.CANCELLED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)}}
