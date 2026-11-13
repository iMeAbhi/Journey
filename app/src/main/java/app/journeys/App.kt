@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package app.journeys

import androidx.activity.compose.BackHandler
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.*
import kotlin.math.roundToInt

@Composable fun JourneysApp(data:Data,change:(Data)->Unit,today:LocalDate=LocalDate.now(),covers:(String?)->Unit={},photo:(String,Boolean)->Unit={_,_->},sync:()->Unit={},disconnect:()->Unit={},busy:Boolean=false,message:String="",clearMessage:()->Unit={},export:()->Unit={},restore:()->Unit={}){
 var insightDetail by remember { mutableStateOf<InsightDetail?>(null) }
 val context = LocalContext.current
 val appVersion = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
 var bookingOrigin by rememberSaveable { mutableStateOf("Home") }
 var bookingOriginSearch by rememberSaveable { mutableStateOf("") }
 var previewPlaceKey by rememberSaveable { mutableStateOf<String?>(null) }
 var exploreView by rememberSaveable { mutableStateOf("List") }
 var coverageOpen by rememberSaveable { mutableStateOf(false) }
 var viewingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
 var expandedTripDay by rememberSaveable { mutableStateOf<String?>(null) }
 var detailTab by rememberSaveable { mutableStateOf("Timeline") }
 var journalMap by remember { mutableStateOf<JournalPoint?>(null) }
 var journalPin by remember{mutableStateOf<Triple<Trip,Memory,JournalPoint>?>(null)}
 var homeOnly by rememberSaveable { mutableStateOf(false) }
 var cityMenu by remember { mutableStateOf(false) }
 var selectedHome by rememberSaveable { mutableStateOf<String?>(null) }
 var journalCity by rememberSaveable{mutableStateOf("All cities")}
 var insightScope by rememberSaveable{mutableStateOf("All time")}
 var page by rememberSaveable{mutableStateOf("Home")};var selected by rememberSaveable{mutableStateOf<String?>(null)};var tripTab by rememberSaveable{mutableStateOf("Past")};var search by rememberSaveable{mutableStateOf("")};var year by rememberSaveable{mutableIntStateOf(today.year)}
 var form by rememberSaveable{mutableStateOf("")};var editId by rememberSaveable{mutableStateOf<String?>(null)};var confirm by remember{mutableStateOf("")};var photoSheet by remember{mutableStateOf<String?>(null)};var placeSheet by remember{mutableStateOf<Place?>(null)};var bookingId by rememberSaveable{mutableStateOf<String?>(null)}

 var name by remember(data.prefs.name){mutableStateOf(data.prefs.name)};var task by remember(selected){mutableStateOf("")};var menu by remember{mutableStateOf(false)}
 val trip=data.trips.find{it.id==selected};val focus=LocalFocusManager.current;val keyboard=LocalSoftwareKeyboardController.current;val snack=remember{SnackbarHostState()};val list=remember(page,selected,tripTab,detailTab){LazyListState()}
 val exploreList = page == "Explore" && exploreView == "List" && trip == null
 var routeExpanded by rememberSaveable(selected) { mutableStateOf(false) }
 var legsExpanded by rememberSaveable(selected) { mutableStateOf(false) }
 var touchingTripMap by remember(selected, detailTab) { mutableStateOf(false) }
 val homeStatus = (page == "Home" || page == "Planner" || page == "Home history" || coverageOpen || exploreList) && trip == null
 val lightStatus = MaterialTheme.colorScheme.background.luminance() >= .5f
 SideEffect {
  (context as? MainActivity)?.window?.let { window ->
   androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
    .isAppearanceLightStatusBars = !homeStatus && trip == null && lightStatus
  }
 }
 LaunchedEffect(message){if(message.isNotBlank()){snack.showSnackbar(message,withDismissAction=true);clearMessage()}}
 LaunchedEffect(search){list.scrollToItem(0)}
 LaunchedEffect(data.trips){if(journalCity!="All cities"&&data.trips.none{t->t.memories.any{it.city==journalCity}})journalCity="All cities"}
 val tripCounts = remember(data.trips, today) {
  data.trips.filterNot(Travel::homeLog).groupingBy {
   when(Travel.bucket(it,today)) { TripKind.PAST -> "Past"; TripKind.WISHLIST -> "Wishlist"; else -> "Upcoming" }
  }.eachCount().let { counts -> listOf("Past","Wishlist").associateWith { counts[it] ?: 0 } }
 }
 fun navigate(p:String) {
  if(p == "Bookings" && page != "Bookings") {
   bookingOrigin = page
   bookingOriginSearch = search
  }
  focus.clearFocus()
  keyboard?.hide()
  page = p
  selected = null
  search = ""
  coverageOpen = false
 }
 fun open(t:Trip){focus.clearFocus();keyboard?.hide();detailTab="Timeline";expandedTripDay=null;selected=t.id}
 fun save(t:Trip){change(data.copy(trips=if(data.trips.any{it.id==t.id})data.trips.map{if(it.id==t.id)t else it}else data.trips+t))}
 fun prefs(p:Prefs){focus.clearFocus();keyboard?.hide();change(data.copy(prefs=p))}
 fun choosePhoto(target:String){focus.clearFocus();keyboard?.hide();photoSheet=target}
 BackHandler(selected!=null||page!="Home"||coverageOpen){if(selected!=null)selected=null else if(page=="Home history" && selectedHome!=null)selectedHome=null else if(coverageOpen)coverageOpen=false else if(page=="Bookings"){navigate(bookingOrigin);search=bookingOriginSearch} else navigate("Home")}
 Box(Modifier.fillMaxSize()){

  val highContrast = android.provider.Settings.Secure.getInt(context.contentResolver, "high_text_contrast_enabled", 0) != 0
  val glass = LocalStyle.current == "Glass" && !highContrast
  val haze = if (glass) remember { HazeState() } else null
  Background(haze)
  val contentBlur = if (haze != null) Modifier.hazeSource(haze, zIndex = 1f) else Modifier
  val addAvailable = !coverageOpen && trip == null &&
   (page == "Home" && search.isBlank() || page == "Explore")
  Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground,
   snackbarHost = { SnackbarHost(snack) }, bottomBar = {
    if (trip == null && page != "Bookings" && page != "Home history") {
     val tabs = listOf("Home" to Icons.Outlined.Home, "Explore" to Icons.Outlined.Explore,
      "Journal" to Icons.Outlined.MenuBook, "Insights" to Icons.Outlined.BarChart)
     val navHaze = haze.takeUnless { page == "Explore" && exploreView == "Map" }
     Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      GlassSurface(navHaze, Modifier.weight(1f)) {
       BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
        val width = maxWidth / tabs.size
        val selectedTab = tabs.indexOfFirst { it.first == page }
        val position by animateDpAsState(width * selectedTab.coerceAtLeast(0), spring(), label = "Tab selection")
        if (selectedTab >= 0) Box(Modifier.offset(x = position).width(width).height(52.dp)
         .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primaryContainer))
        Row(Modifier.fillMaxWidth()) {
         tabs.forEach { (label, icon) ->
          val interactions = remember { MutableInteractionSource() }
          val pressed by interactions.collectIsPressedAsState()
          val scale by animateFloatAsState(if (pressed && glass) .94f else 1f, spring(), label = "Tab press")
          val tint = if (label == page) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
          Column(Modifier.weight(1f).height(52.dp).scale(scale).clip(RoundedCornerShape(50))
           .clickable(interactionSource = interactions, indication = null, role = Role.Tab) { navigate(label) }
           .testTag("nav-$label"), horizontalAlignment = Alignment.CenterHorizontally,
           verticalArrangement = Arrangement.Center) {
           Icon(icon, null, Modifier.size(20.dp), tint = tint)
           Text(label, fontSize = 10.sp, color = tint, maxLines = 1)
          }
         }
        }
       }
      }
      if (addAvailable) GlassSurface(navHaze, Modifier.size(52.dp).clip(RoundedCornerShape(50))
       .clickable(role = Role.Button) { form = "trip" }) {
       Icon(Icons.Outlined.Add, "Add trip", Modifier.align(Alignment.Center))
      }
     }
    }
   }){padding->
   if (coverageOpen && trip == null) {
    IndiaCoverage(data.trips, Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()), { coverageOpen = false }) { region, trips ->
     insightDetail = InsightDetail(region, trips = trips)
    }
   } else if (page == "Explore" && exploreView == "Map" && trip == null) {
    val kind = when (tripTab) {
     "Past" -> TripKind.PAST
     "Wishlist" -> TripKind.WISHLIST
     else -> TripKind.PAST
    }
    val shown = data.trips.filter { Travel.bucket(it,today) == kind && !Travel.homeLog(it) }
    Box(Modifier.fillMaxSize()) {
     TravelMap(shown, Modifier.fillMaxSize(), expanded = true,
      onJournal = { t, m, p -> journalPin = Triple(t, m, p) }) { place ->
       previewPlaceKey = Travel.placeKey(place)
      }
     Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp)) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
       Column(Modifier.padding(12.dp)) {
        Heading("Explore",data.prefs) { navigate("Profile") }
        ExploreViewSwitch(exploreView) { exploreView = it }
        ExplorePills(listOf("Past", "Wishlist"), tripTab, tripCounts) { tripTab = it; previewPlaceKey = null }
       }
      }
     }
     val place = shown.asSequence().flatMap { it.stops.asSequence() }.map { it.place }
      .firstOrNull { Travel.placeKey(it) == previewPlaceKey }
      ?: shown.sortedByDescending { it.start }.firstNotNullOfOrNull { journey -> journey.stops.lastOrNull { !it.transit }?.place }
     if (place != null) {
      val journeys = shown.filter { trip -> trip.stops.any { Travel.placeKey(it.place) == Travel.placeKey(place) } }
       .sortedByDescending { it.start }
      Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
       .padding(bottom = padding.calculateBottomPadding() + 6.dp).padding(horizontal = 16.dp),
       shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
       Box(Modifier.padding(horizontal = 10.dp)) {
        JourneyListRow(place.name, listOf(place.region.takeUnless { it.equals(place.name, true) }.orEmpty(), "${journeys.size} ${if (journeys.size == 1) "trip" else "trips"}").filter { it.isNotBlank() }.joinToString(" · "),
         journeys.firstNotNullOfOrNull { it.cover }, Icons.Outlined.Place) {
         insightDetail = InsightDetail(place.name, trips = journeys)
        }
       }
      }
     }
    }
   } else    LazyColumn(state=list,userScrollEnabled=!touchingTripMap,modifier=Modifier.fillMaxSize().then(contentBlur).imePadding().padding(horizontal=if(homeStatus||trip!=null)0.dp else 18.dp).testTag("main-list"),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=if(homeStatus||trip!=null)0.dp else padding.calculateTopPadding()+10.dp,bottom=padding.calculateBottomPadding()+35.dp)){
    if(trip!=null){
     val datedMemories=trip.memories.distinctBy { Triple(it.date, it.city, if (it.points.isNullOrEmpty() && it.photo == null) journalNote(it).lowercase().trim().ifBlank { it.id } else it.id) }.filterNot{it.sourceId?.startsWith("trip-summary:")==true&&journalNote(it).isBlank()&&it.photo==null}
     val stopsById = trip.stops.associateBy { it.id }
     val linkedTickets = data.bookings.filter { it.tripId == trip.id && !it.ignored }
     val souvenirsByRoute = souvenirTickets(trip, linkedTickets).groupBy { Triple(it.mode, it.origin, it.destination) }
     val transport = trip.legs.mapNotNull { leg ->
      val from = stopsById[leg.from]?.place?.name ?: return@mapNotNull null
      val to = stopsById[leg.to]?.place?.name ?: return@mapNotNull null
      val mode = when (leg.mode) {
       Mode.FLIGHT -> "Flight"
       Mode.TRAIN -> "Train"
       Mode.BUS -> "Bus"
       Mode.ROAD, Mode.BIKE -> "Car / road"
       else -> null
      }
      val date = souvenirsByRoute[Triple(mode, from, to)]?.singleOrNull()?.date
       ?: leg.departureDate ?: trip.start.takeIf { it.isNotBlank() && it == trip.end }
      Triple(leg.mode, "$from → $to", date)
     }
     val days = datedMemories.groupBy { it.date }.toMutableMap()
     transport.mapNotNull { it.third }.forEach { date -> days.putIfAbsent(date, emptyList()) }
     val orderedDays = days.toSortedMap()
     val shareTrip = {
       val summary=buildString{
        appendLine(trip.title)
        appendLine(journalDates(trip.start,trip.end))
        if(trip.stops.isNotEmpty())appendLine(trip.stops.joinToString(" → "){it.place.name})
        orderedDays.forEach{(date,memories)->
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
     }
     item {
      Box(Modifier.fillMaxWidth().heightIn(min = 310.dp).background(Color(0xFF483539))) {
       Picture(trip.cover ?: "asset:coast.jpg", Modifier.matchParentSize())
       Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
        Color.Black.copy(alpha=.55f), Color.Transparent, Color.Black.copy(alpha=.72f)))))
       Column(Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
         val buttons = IconButtonDefaults.filledIconButtonColors(containerColor=Color.White.copy(alpha=.25f),contentColor=Color.White)
         FilledIconButton(onClick={selected=null},colors=buttons){Icon(Icons.Outlined.ChevronLeft,"Back")}
         Box {
          FilledIconButton(onClick={menu=true},colors=buttons){Icon(Icons.Outlined.MoreHoriz,"Trip options")}
          DropdownMenu(menu,{menu=false}) {
           DropdownMenuItem(text={Text("Edit trip")},onClick={menu=false;form="trip"})
           DropdownMenuItem(text={Text("Share journey")},onClick={menu=false;shareTrip()})
           DropdownMenuItem(text={Text("Change cover")},onClick={menu=false;choosePhoto("cover:${trip.id}")})
           if(trip.cover==null) DropdownMenuItem(text={Text("Find destination photo")},onClick={menu=false;covers(trip.id)})
           else DropdownMenuItem(text={Text("Remove cover")},onClick={menu=false;save(trip.copy(cover=null))})
           DropdownMenuItem(text={Text("Delete trip")},onClick={menu=false;confirm="trip"})
          }
         }
        }
        Spacer(Modifier.height(105.dp))
        Text(trip.title,color=Color.White,fontSize=40.sp,lineHeight=44.sp,fontWeight=FontWeight.SemiBold)
        Text(journalDates(trip.start,trip.end),color=Color.White,fontSize=16.sp)
        if (trip.legs.zipWithNext().any { (a, b) -> a.to == b.from } && transport.isNotEmpty()) {
         Spacer(Modifier.height(10.dp))
         val route = trip.legs.take(3).let { legs ->
          (listOf(legs.first().from) + legs.map { it.to }).mapNotNull { stopsById[it]?.place?.name }
         }
         Surface(shape = CircleShape, color = Color.White.copy(alpha = .76f),
          modifier = Modifier.fillMaxWidth().quietClick { routeExpanded = true; legsExpanded = true; detailTab = "Map" }) {
          Text(route.joinToString(" → "), Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
           color = Color(0xFF32262B), fontSize = 13.sp, maxLines = 2,
           overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
         }
        }
        Spacer(Modifier.height(16.dp))
        Surface(shape = CircleShape, color = Color.White.copy(alpha = .76f)) {
         Row(Modifier.fillMaxWidth().padding(4.dp)) {
          listOf("Timeline", "Tickets", "Photos", "Map").forEach { tab ->
           val active = tab == detailTab
           Box(Modifier.weight(1f).height(44.dp).clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(role = Role.Tab) { detailTab = tab }, contentAlignment = Alignment.Center) {
            Text(tab, color = if (active) MaterialTheme.colorScheme.onPrimary else Color(0xFF32262B), fontSize = 13.sp)
           }
          }
         }
        }
       }
      }
     }
     if(trip.kind==TripKind.UPCOMING&&trip.end.isNotBlank()&&trip.end<today.toString())item{Small("These dates have passed. Mark the trip Past after confirming you travelled.")}
     if(trip.companions.isNotBlank())item{Small("Travelling with ${trip.companions}")}
     if(trip.budget.isNotBlank())item{Small("Planned budget · ${trip.currency} ${trip.budget}")}
     if (detailTab == "Tickets") {
     item { Box(Modifier.padding(horizontal = 14.dp)) { Section("Tickets", "Add ticket") { form = "ticket" } } }
     val tickets=data.bookings.filter{it.tripId==trip.id&&!it.ignored&&it.type!=BookingType.HOTEL}
     val souvenirs=souvenirTickets(trip,tickets)
     val generatedOnly = souvenirs.distinct().filterNot { card -> tickets.any { booking ->
      booking.state != BookingState.CANCELLED && booking.origin.equals(card.origin, true) &&
       booking.destination.equals(card.destination, true) && booking.start.ifBlank { null } == card.date &&
       when (booking.type) {
        BookingType.FLIGHT -> card.mode == "Flight"
        BookingType.TRAIN -> card.mode == "Train"
        BookingType.BUS -> card.mode == "Bus"
        BookingType.TRAVEL -> card.mode == "Car / road"
        else -> false
       }
     } }
     items(generatedOnly){ticket->Box(Modifier.padding(horizontal = 14.dp)){SouvenirCard(ticket,trip)}}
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
     }
     if (detailTab == "Timeline") {
     item{Box(Modifier.padding(horizontal = 12.dp)){Section("Trip timeline","Add memory"){editId=null;form="memory"}}}
     if(days.isEmpty())item{Small("Add a dated memory to start your trip timeline.")}
     orderedDays.forEach { (date, memories) ->
      item(key = "trip-day:$date") {
       val expanded = expandedTripDay == date
       val legsToday = transport.filter { it.third == date }
       val timelineColor = MaterialTheme.colorScheme.primary
       Panel(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Column(Modifier.fillMaxWidth().quietClick { expandedTripDay = if (expanded) null else date }.padding(12.dp)) {
         Row(verticalAlignment=Alignment.CenterVertically) {
          Box(Modifier.size(9.dp).background(MaterialTheme.colorScheme.primary,CircleShape))
          Spacer(Modifier.width(10.dp))
          Column(Modifier.weight(1f)) {
           Text(pretty(date,"EEEE, d MMM"),style=MaterialTheme.typography.titleMedium)
           val stops = memories.sumOf { memory -> memory.points.orEmpty().count { it.label != "Route observation" } }
           val lead = memories.firstNotNullOfOrNull { memory -> journalNote(memory).takeIf { it.isNotBlank() } }
           Text(legsToday.firstOrNull()?.second ?: lead ?: if (stops > 0) "$stops ${if (stops == 1) "stop" else "stops"}"
            else "${memories.size} ${if (memories.size == 1) "memory" else "memories"}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
          }
          Icon(if(expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,if(expanded) "Collapse day" else "Expand day")
         }
         if(!expanded) {
          val photos=memories.flatMap { listOfNotNull(it.photo)+it.points.orEmpty().mapNotNull { point -> point.venuePhoto } }.distinct().take(2)
          if(photos.isNotEmpty()) Row(Modifier.padding(top=10.dp,start=19.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
           photos.forEach { Picture(it,Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(12.dp))) }
          }
         }
        }
        if (expanded) Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, bottom = 8.dp)
         .drawBehind {
          val x = 4.dp.toPx()
          drawLine(timelineColor.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(x, 0f),
           androidx.compose.ui.geometry.Offset(x, size.height), strokeWidth = 1.dp.toPx())
         }) {
         legsToday.forEach { (mode, route, _) ->
          val ticket = mode in listOf(Mode.FLIGHT, Mode.TRAIN, Mode.BUS)
          TripTransportRow(mode, route, if (ticket) "View tickets" else "View route") {
           if (ticket) detailTab = "Tickets" else { routeExpanded = true; legsExpanded = true; detailTab = "Map" }
          }
         }
         memories.sortedWith(compareBy<Memory> { journalNote(it).isBlank() && it.points.isNullOrEmpty() }
          .thenBy { it.points.orEmpty().minOfOrNull { point -> point.time }.orEmpty() }).forEach { m ->
          key(m.id) {
           val note = journalNote(m)
           val points = m.points.orEmpty().filterNot { it.label == "Route observation" }.sortedBy { it.time }
           val noteMode = when {
            note.startsWith("Train from ", true) -> Mode.TRAIN
            note.contains(" by bus from ", true) -> Mode.BUS
            else -> null
           }
           if (noteMode != null && legsToday.none { it.first == noteMode }) {
            TripTransportRow(noteMode, note, null) {}
           } else Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(timelineColor, CircleShape))
            Spacer(Modifier.width(12.dp))
            Text(note.ifBlank { m.city ?: "Memory" }, Modifier.weight(1f).padding(vertical = 7.dp), fontSize = 14.sp)
            m.photo?.let { photoRef ->
             Picture(photoRef, Modifier.padding(start = 8.dp).size(76.dp, 48.dp).clip(RoundedCornerShape(9.dp))
              .quietClick { viewingPhoto = photoRef })
            }
            var actions by remember { mutableStateOf(false) }
            Box {
             IconButton(onClick = { actions = true }) { Icon(Icons.Outlined.MoreHoriz, "Memory options") }
             DropdownMenu(actions, { actions = false }) {
              DropdownMenuItem(text = { Text("Edit memory") }, onClick = { actions = false; editId = m.id; form = "memory" })
              DropdownMenuItem(text = { Text("Add or change photo") }, onClick = { actions = false; choosePhoto("memory:${trip.id}:${m.id}") })
              DropdownMenuItem(text = { Text("Delete memory") }, onClick = { actions = false; editId = m.id; confirm = "memory" })
             }
            }
           }
           points.forEach { point ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).quietClick { journalMap = point },
             verticalAlignment = Alignment.CenterVertically) {
             Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.surface, CircleShape)
              .border(1.dp, timelineColor, CircleShape))
             Spacer(Modifier.width(12.dp))
             val time = runCatching { java.time.OffsetDateTime.parse(point.time)
              .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a")) }.getOrNull()
             Text(listOfNotNull(time, journalPlaceName(point, m.city)).joinToString(" · "),
              Modifier.weight(1f).padding(vertical = 6.dp), fontSize = 14.sp)
             point.venuePhoto?.let { Picture(it, Modifier.padding(start = 8.dp).size(76.dp, 48.dp).clip(RoundedCornerShape(9.dp))) }
            }
           }
          }
         }
        }
       }
      }
     }
     if(trip.notes.isNotBlank() || !trip.coverCredit.isNullOrBlank()) item {
      var details by rememberSaveable(trip.id) { mutableStateOf(false) }
      Section("Details", if (details) "Hide" else "Show") { details = !details }
      if(details) {
       if(trip.notes.isNotBlank()) Text(trip.notes,fontSize=14.sp,lineHeight=21.sp)
       trip.coverCredit?.let { Small("Cover photo: $it") }
       val uri = LocalUriHandler.current
       trip.coverSource?.let { source -> TextButton(onClick={runCatching{uri.openUri(source)}}){Text("Photo source & license")} }
      }
     }
     val overlapping = data.trips.filter { other ->
      other.id != trip.id && !Travel.homeLog(other) && other.kind != TripKind.WISHLIST &&
       trip.start.isNotBlank() && other.start.isNotBlank() && trip.start <= other.end && other.start <= trip.end
     }
     if(overlapping.isNotEmpty()) item {
      Small("Dates overlap with ${overlapping.joinToString { it.title }}")
     }
     }
     if (detailTab == "Photos") {
      val photos = (listOfNotNull(trip.cover) + trip.memories.flatMap { m ->
       listOfNotNull(m.photo) + m.points.orEmpty().mapNotNull { it.venuePhoto }
      }).distinct()
      fun addPhotos() {
       val memory = trip.memories.firstOrNull { it.photo == null }
       if (memory == null) { editId = null; form = "memory" }
       else choosePhoto("memory:${trip.id}:${memory.id}")
      }
      if (photos.isEmpty()) item { Box(Modifier.padding(16.dp)) { Small("Photos from your trip will appear here.") } }
      photos.firstOrNull()?.let { ref ->
       item { Picture(ref, Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(220.dp)
        .clip(RoundedCornerShape(18.dp)).quietClick { viewingPhoto = ref }) }
      }
      items(photos.drop(1).chunked(2)) { row ->
       Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        row.forEach { ref -> Picture(ref, Modifier.weight(1f).height(135.dp).clip(RoundedCornerShape(14.dp))
         .quietClick { viewingPhoto = ref }) }
        if (row.size == 1) Spacer(Modifier.weight(1f))
       }
      }
      item { FilledTonalButton(onClick = { addPhotos() }, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
       Icon(Icons.Outlined.AddAPhoto, null); Spacer(Modifier.width(8.dp)); Text("Add photos")
      } }
     }
     if (detailTab == "Map") {
     if(trip.stops.isEmpty())item{Small("Add cities or custom places. Transit stops won't count as visits.")}
          if (trip.stops.isNotEmpty()) item {
      var mapStop by rememberSaveable(trip.id) { mutableStateOf<String?>(null) }
      val stop = trip.stops.firstOrNull { it.id == mapStop } ?: trip.stops.firstOrNull { !it.transit } ?: trip.stops.first()
      Column(Modifier.fillMaxWidth()) {
       TravelMap(listOf(trip), Modifier.fillMaxWidth().height(430.dp).pointerInput(trip.id) {
        try {
         awaitPointerEventScope {
          while (true) touchingTripMap = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
         }
        } finally { touchingTripMap = false }
       }, expanded = true, onJournal = { t,m,p -> journalPin=Triple(t,m,p) }) { place ->
        mapStop = trip.stops.firstOrNull { Travel.placeKey(it.place) == Travel.placeKey(place) }?.id
       }
       Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .93f)) {
        Box(Modifier.padding(horizontal = 10.dp)) {
         JourneyListRow(stop.place.name, listOf(stop.place.region, stop.place.country).filter { it.isNotBlank() }.joinToString(" · "),
          trip.memories.firstNotNullOfOrNull { m -> m.photo?.takeIf { m.city.equals(stop.place.name, true) } },
          Icons.Outlined.Place) { placeSheet = stop.place }
        }
       }
      }
     }
     item { RouteSection("Your route", routeExpanded) { routeExpanded = !routeExpanded } }
     if (routeExpanded) item { TextButton(onClick = { editId = null; form = "stop" }) { Text("Add stop") } }
     if (routeExpanded) itemsIndexed(trip.stops,key={_,s->s.id}){i,s->Column{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("${i+1}",fontSize=12.sp,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(end=12.dp));Column(Modifier.weight(1f)){Text(s.place.name,fontSize=14.sp,fontWeight=FontWeight.SemiBold);Small(listOf(s.place.region,s.place.country,if(s.transit)"Transit only"else"").filter{it.isNotBlank()}.joinToString(" · "))};IconButton(onClick={editId=s.id;form="stop"}){Icon(Icons.Outlined.Edit,"Edit stop",Modifier.size(18.dp))};IconButton(onClick={editId=s.id;confirm="stop"}){Icon(Icons.Outlined.Close,"Remove stop",Modifier.size(18.dp))}};if(s.note.isNotBlank())Small(s.note);Divider()}}
     item { RouteSection("Getting there", legsExpanded) { legsExpanded = !legsExpanded } }
     if (legsExpanded) item { TextButton(onClick = { editId = null; form = "leg" }) { Text("Add leg") } }
     if(trip.stops.size<2)item{Small("Add at least two stops to record flight, train, road or other journeys.")}
     if (legsExpanded) items(trip.legs,key={it.id}){leg->Row(Modifier.fillMaxWidth().quietClick{editId=leg.id;form="leg"}.padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically){Icon(modeIcon(leg.mode),null,tint=modeColor(leg.mode),modifier=Modifier.size(23.dp));Column(Modifier.weight(1f).padding(start=12.dp)){Text("${trip.stops.find{it.id==leg.from}?.place?.name} → ${trip.stops.find{it.id==leg.to}?.place?.name}",fontSize=13.sp);Small("${leg.mode.label} · ${Travel.legKm(trip,leg).roundToInt()} km${if(leg.km==null)" straight-line estimate"else" recorded"}")};IconButton(onClick={editId=leg.id;confirm="leg"}){Icon(Icons.Outlined.Close,"Remove leg",Modifier.size(17.dp))}}}
     }
     if (detailTab == "Timeline") {
     item{Section("Packing & to-dos");Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){OutlinedTextField(task,{task=it.take(200)},Modifier.weight(1f).testTag("task-input"),placeholder={Text("Something to remember",fontSize=12.sp)},singleLine=true);IconButton(onClick={if(task.isNotBlank()){save(trip.copy(checklist=trip.checklist+TaskItem(title=task.trim())));task="";focus.clearFocus()}}){Icon(Icons.Outlined.Add,"Add task")}}}
     items(trip.checklist,key={it.id}){item->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Checkbox(item.done,{done->save(trip.copy(checklist=trip.checklist.map{if(it.id==item.id)it.copy(done=done)else it}))});Text(item.title,fontSize=13.sp,modifier=Modifier.weight(1f));IconButton(onClick={save(trip.copy(checklist=trip.checklist.filterNot{it.id==item.id}))}){Icon(Icons.Outlined.Close,"Remove task",Modifier.size(16.dp))}}}
     val linked=data.bookings.filter{it.tripId==trip.id&&!it.ignored&&it.type==BookingType.HOTEL}
     if(linked.isNotEmpty())item{Section("Bookings");linked.forEach{b->BookingRow(b){bookingId=b.id}}}
     }
    }else when(page){
     "Home" -> {
      val query = search.trim()
      val upcoming = data.trips.filter { Travel.bucket(it,today)==TripKind.UPCOMING && it.start.isNotBlank() }.sortedBy { it.start }
      val next = upcoming.firstOrNull()
      item {
       AppleHomeHero(next, today, search, { search = it }, data.prefs,
        profile = { navigate("Profile") }, openTrip = { next?.let { open(it) } },
        notices = buildList<Pair<String, () -> Unit>> {
         next?.let { upcomingTrip ->
          val days = java.time.temporal.ChronoUnit.DAYS.between(today, Travel.date(upcomingTrip.start))
          if (days in 0L..14L) add((if (days == 0L) "${upcomingTrip.title} today" else "${upcomingTrip.title} in $days ${if (days == 1L) "day" else "days"}") to { open(upcomingTrip) })
         }
         val lastEnd = Travel.completed(data).map { Travel.date(it.end) }.filter { it <= today }.maxOrNull()
         lastEnd?.let {
          val days = java.time.temporal.ChronoUnit.DAYS.between(it, today)
          if (days >= 60) add("$days days since your last trip" to { navigate("Planner") })
         }
         val pending = data.bookings.count { it.review && !it.ignored }
         if (pending > 0) add("$pending ${if (pending == 1) "booking" else "bookings"} to review" to { navigate("Bookings") })
        })
      }
      if(query.isNotEmpty()) {
       val matches=data.trips.filter { t -> !Travel.homeLog(t) && (t.title.contains(query,true) ||
        t.stops.any { it.place.name.contains(query,true) }) }.sortedByDescending { it.start }
       val bookings=data.bookings.filter { b -> !b.ignored && b.reference.contains(query,true) }.sortedByDescending { it.start }
       if(matches.isEmpty() && bookings.isEmpty()) item { Small("No trips, cities or bookings match.") }
       items(matches, key={it.id}) { t -> TripRow(t, query=query){open(t)} }
       items(bookings, key={"home-booking:${it.id}"}) { b -> BookingRow(b){bookingId=b.id} }
      } else {
      if(next==null) item { Empty("Your next trip starts here","Add a trip or find dates that use less leave.","Add trip"){form="trip"} }
      item {
       val completed = remember(data.trips) { Travel.completed(data) }
       val places = remember(completed) { Travel.visited(data.copy(trips = completed)) }
       val regions = places.filter { it.country.equals("India", true) }.mapNotNull { indiaRegion(it.region) }.toSet()
       val distance = remember(completed) { completed.sumOf { trip -> trip.legs.sumOf { Travel.legKm(trip, it) } } }
       val distanceTrips = completed.filter { it.legs.isNotEmpty() }.sortedByDescending { trip -> trip.legs.sumOf { Travel.legKm(trip, it) } }
       val nights = remember(data, today) { Travel.insightNights(data, null, today) }
       AppleHomeShortcuts(listOf(
        HomeTile("Plan time off", Icons.Outlined.DateRange, "${(data.prefs.leaveSettings ?: LeaveSettings()).annualTimeOff(today.year).total} days off") { navigate("Planner") },
        HomeTile("Home history", Icons.Outlined.Home) { selectedHome = null; navigate("Home history") },
        HomeTile("India coverage", Icons.Outlined.Map, progress = regions.size.toFloat() / indiaRegions.size) { coverageOpen = true },
        HomeTile("Cities covered", Icons.Outlined.LocationCity, "%,d".format(places.size)) { insightDetail = insightBreakdown("cities", completed) },
        HomeTile("Countries", Icons.Outlined.Public, "%,d".format(places.map { it.country }.distinct().size)) { insightDetail = insightBreakdown("countries", completed) },
        HomeTile("Trips", Icons.Outlined.Luggage, "%,d".format(completed.size)) { insightDetail = insightBreakdown("completed trips", completed) },
        HomeTile("Kilometres travelled", Icons.Outlined.Route, "%,.0f km".format(distance)) {
         insightDetail = InsightDetail("Kilometres travelled", trips = distanceTrips,
          plainRows = listOf("%,.0f km total".format(distance), "Includes estimated distances where actual distances are unavailable."))
        },
        HomeTile("Nights away", Icons.Outlined.Bedtime, "%,d".format(nights)) { insightDetail = nightsBreakdown(data, null, today) }
       ))
      }
      if (upcoming.size > 1) {
       item { Box(Modifier.padding(horizontal = 18.dp)) { Section("Later trips") } }
       items(upcoming.drop(1), key = { it.id }) { future ->
        Box(Modifier.padding(horizontal = 18.dp)) { TripRow(future) { open(future) } }
       }
      }
      }
     }
     "Explore"->{

      val lastEnd = Travel.completed(data).filter { it.stops.isNotEmpty() && it.end <= today.toString() }.maxOfOrNull { it.end }
      if (lastEnd != null) {
       val days = java.time.temporal.ChronoUnit.DAYS.between(Travel.date(lastEnd), today)
       if (days > 90) item { Card(onClick = { navigate("Planner") }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { Text("Ready to get away?", style = MaterialTheme.typography.titleMedium); Small("$days days since your last trip · Find your next break") }
       } }
      }
      val pending=data.bookings.count{it.review&&!it.ignored}
      val kind = if (tripTab == "Wishlist") TripKind.WISHLIST else TripKind.PAST
      val shown = data.trips.filter { !Travel.homeLog(it) && Travel.bucket(it,today) == kind &&
       (it.title.contains(search,true) || it.stops.any { stop -> stop.place.name.contains(search,true) }) }.sortedByDescending { it.start }
      val featured = if (search.isBlank()) shown.firstOrNull { it.cover != null } ?: shown.firstOrNull() else null
      item(key = "explore-hero") {
       Box(Modifier.fillMaxWidth().heightIn(min = if (featured == null) 205.dp else 440.dp)
        .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)).background(Color(0xFF3D3036))) {
        Picture(featured?.cover ?: "asset:hills.jpg", Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
         Color.Black.copy(alpha = .65f), Color.Transparent, Color.Black.copy(alpha = .76f)
        ))))
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(18.dp)) {
         Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Explore", Modifier.weight(1f), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
          Avatar(data.prefs, { navigate("Profile") })
         }
         Spacer(Modifier.height(10.dp))
         ExploreViewSwitch(exploreView) { exploreView = it }
         ExplorePills(listOf("Past", "Wishlist"), tripTab, tripCounts) { tripTab = it; search = ""; previewPlaceKey = null }
        }
        featured?.let { journey ->
         Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().quietClick { open(journey) }.padding(20.dp)) {
          Text(journey.title, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
          if (journey.start.isNotBlank()) Text(
           listOf(journey.start, journey.end).filter { it.isNotBlank() }.distinct().joinToString(" – ") { pretty(it, "d MMM yyyy") },
           color = Color.White, fontSize = 16.sp)
         }
        }
       }
      }
      if (data.trips.size > 5 || search.isNotBlank()) item {
       OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 18.dp).testTag("trip-search"),
        placeholder = { Text("Find a journey") }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true, shape = CircleShape)
      }
      if(shown.isEmpty())item{Empty(if(data.trips.isEmpty())"Your next chapter starts here"else"Room for another adventure",if(data.trips.isEmpty())"Add a journey, connect bookings, or explore with clearly marked fictional examples."else"Add a trip to your ${tripTab.lowercase()} journeys.","Add a trip"){form="trip"};if(data.trips.isEmpty())TextButton(onClick={confirm="demo"}){Text("Explore with dummy data")}}
      if (kind == TripKind.PAST) {
       shown.filterNot { it.id == featured?.id }.groupBy { it.start.take(7) }.forEach { (month, journeys) ->
        item(key = "trip-month:$month") { Box(Modifier.padding(horizontal = 18.dp)) { Section(pretty("$month-01", "MMMM yyyy")) } }
        items(journeys, key = { it.id }) { journey -> Box(Modifier.padding(horizontal = 18.dp)) { TripRow(journey) { open(journey) } } }
       }
      } else items(shown.filterNot { it.id == featured?.id }, key = { it.id }) { journey -> Box(Modifier.padding(horizontal = 18.dp)) { TripRow(journey) { open(journey) } } }
           if(pending>0)item{TextButton(onClick={navigate("Bookings")}){Icon(Icons.Outlined.Inbox,null,Modifier.size(18.dp));Text("Review $pending booking${if(pending==1)""else"s"}",Modifier.padding(start=8.dp))}}
     }
     "Journal"->{
      item{Heading("Journal",data.prefs,"Little things worth keeping"){navigate("Profile")}}
      val allEntries=data.trips.flatMap{t->t.memories.map{t to it}}.sortedByDescending{it.second.date}
      val cities = allEntries.mapNotNull { it.second.city?.takeUnless { city -> city.endsWith(" route", true) } }.distinct().sorted()


      item {
       Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Box {
         OutlinedButton(onClick = { cityMenu = true }) { Text(journalCity); Icon(Icons.Outlined.ArrowDropDown, null) }
         DropdownMenu(cityMenu, { cityMenu = false }) {
          (listOf("All cities") + cities).forEach { city ->
           DropdownMenuItem(text = { Text(city) }, onClick = { journalCity = city; cityMenu = false })
          }
         }
        }
        TextButton(onClick = { form = "journal-trip" }) { Text("Add memory") }
       }
      }
      item { Choices(listOf("All memories", "Home logs"), if (homeOnly) "Home logs" else "All memories") { homeOnly = it == "Home logs" } }
      val entries = allEntries.filter { (journalCity == "All cities" || it.second.city == journalCity) && (homeOnly == Travel.homeLog(it.first)) && (homeOnly || !isRoutineJournalEntry(it.second)) }
       .let { rows -> if (!homeOnly) rows else rows.distinctBy { (_, memory) ->
        val note = journalNote(memory).trim().lowercase()
        Triple(memory.date, memory.city, note.removePrefix("back "))
       } }
      if(entries.isEmpty())item{Empty("Bring a journey back to life","Open a trip and add a memory, then attach a photo. Your photos stay on this phone.")}
      items(entries,key={it.second.id}){(t,m)->Panel(Modifier.fillMaxWidth()){
       if(m.photo!=null)Picture(m.photo,Modifier.fillMaxWidth().height(220.dp).quietClick{open(t)})
       Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(m.city ?: t.title,style=MaterialTheme.typography.titleMedium,modifier=Modifier.fillMaxWidth().quietClick{open(t)})
        Small(if(m.sourceId?.startsWith("trip-summary:")==true)journalDates(t.start,t.end)else pretty(m.date,"d MMM yyyy"))
        journalNote(m).takeIf{it.isNotBlank()}?.let{Text(it,fontSize=14.sp,lineHeight=20.sp)}
        JournalPlaces(m) { journalMap = it }
        if(!m.photoCredit.isNullOrBlank()){
         val uri=LocalUriHandler.current;Small("Destination photo: ${m.photoCredit}")
         m.photoSource?.let{source->TextButton(onClick={runCatching{uri.openUri(source)}}){Text("Photo source & license")}}
        }
        if (!Travel.homeLog(t)) TextButton(onClick={open(t)}){Text("Open journey")}
       }
      }}
     }
     "Insights"->{
      item{Heading("Insights",data.prefs,"The shape of your journeys"){navigate("Profile")}}
      item{Choices(listOf("All time","By year"),insightScope){insightScope=it}}
      val allTime=insightScope=="All time"
      if(!allTime)item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){IconButton(onClick={year--},enabled=year>1900){Icon(Icons.Outlined.ChevronLeft,"Previous year")};Text("$year",fontSize=17.sp,fontWeight=FontWeight.SemiBold);IconButton(onClick={year++},enabled=year<today.year){Icon(Icons.Outlined.ChevronRight,"Next year")}}}
      val trips=Travel.completed(data,if(allTime)null else year);val previous=Travel.completed(data,year-1);val nights=Travel.insightNights(data,if(allTime)null else year,today);val before=Travel.insightNights(data,year-1,today)
      item{Column(Modifier.testTag("insight-totals")){Stats(listOf("${trips.size}" to "completed trips","$nights" to "recorded nights away")){ label -> insightDetail = if(label == "recorded nights away") nightsBreakdown(data, if(allTime)null else year, today) else insightBreakdown(label,trips) };Small(if(allTime)"Your completed travel history to date"else"${signed(trips.size-previous.size)} ${if(kotlin.math.abs(trips.size-previous.size)==1)"trip" else "trips"} · ${signed((nights-before).toInt())} nights vs ${year-1}")};Divider()}
      item{Section(if(allTime)"Through the years"else"A year in motion");Small(if(allTime)"Completed trips by departure year"else"Completed trips by departure month");if(allTime)YearChart(trips.groupingBy{Travel.date(it.start).year}.eachCount()){ y -> insightDetail=insightBreakdown("Trips in $y",trips.filter{Travel.date(it.start).year==y}) } else MonthChart((1..12).map{m->trips.count{Travel.date(it.start).monthValue==m}}){ m -> insightDetail=insightBreakdown("${java.time.Month.of(m).name.lowercase().replaceFirstChar{it.uppercase()}} $year",trips.filter{Travel.date(it.start).monthValue==m}) };Divider()}
      item{Section("Nights away by month");MonthlyNightsChart(data,if(allTime)null else year,today);Divider()}
      item{Section("How you travelled");Small("By recorded journey count");Spacer(Modifier.height(8.dp));ModeChart(Travel.modeCounts(trips));Divider()}
      val travelTrips=trips.filter{it.stops.any{stop->!stop.transit}}
      val longest=travelTrips.maxByOrNull{Travel.nights(it)}
      if(longest!=null)item{Section("Longest continuous trip");Small("${Travel.nights(longest)+1} calendar days");TripRow(longest){open(longest)}}
      val places=Travel.visited(data.copy(trips=trips));item{Divider();Section(if(allTime)"A lifetime of places"else"Places this year");Stats(listOf("${places.size}" to "cities","${places.map{it.country}.distinct().size}" to "countries","${places.map{it.country to it.region}.filter{it.second.isNotBlank()}.distinct().size}" to "regions")){label->insightDetail=insightBreakdown(label,trips)};Small("Only completed trips and non-transit stops count.")}
      item {
       TravelRankings(travelTrips, if(allTime) "All time" else year.toString()) { insightDetail = it }
      }
      if(trips.isEmpty())item{Small("Mark a journey Past after you travel. Planned bookings do not count as completed travel.")}
     }
     "Home history" -> item {
      HomeHistoryScreen(data.prefs.homeBases.orEmpty(), data.trips, today, selectedHome,
       select = { selectedHome = it }, back = { if (selectedHome != null) selectedHome = null else navigate("Home") },
       add = { form = "add-home" }, edit = { form = "edit-home" },
       journal = { city ->
        navigate("Journal")
        journalCity = data.trips.flatMap { it.memories }.firstOrNull { it.city.equals(city,true) }?.city ?: "All cities"
        homeOnly = data.trips.any { t -> Travel.homeLog(t) && t.memories.any { it.city == journalCity } }
       })
     }
     "Planner" -> {

      item {
       val home = data.prefs.homeBases.orEmpty().filter { it.from <= today.toString() }.maxByOrNull { it.from }?.city.orEmpty()
       Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val occupied = data.trips.filter { it.kind == TripKind.UPCOMING }.mapNotNull { trip ->
         runCatching { Travel.date(trip.start)..Travel.date(trip.end) }.getOrNull()
        }
        LeavePlannerContent(data.prefs.leaveSettings ?: LeaveSettings(), today, home, occupied) { updated ->
         prefs(data.prefs.copy(leaveSettings = updated))
        }
       }
      }
     }
     "Profile"->{
      item{Heading("Profile",data.prefs,showAvatar=false){choosePhoto("@profile")}}
      item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(15.dp)){Avatar(data.prefs,{choosePhoto("@profile")},68);Column{Text(data.prefs.name.ifBlank{"Your travel story"},fontSize=20.sp,fontWeight=FontWeight.SemiBold);TextButton(onClick={choosePhoto("@profile")}){Text("Change photo")}}}}
      item{OutlinedTextField(name,{name=it.take(60)},Modifier.fillMaxWidth().testTag("profile-name"),label={Text("Your name")},singleLine=true,trailingIcon={TextButton(onClick={prefs(data.prefs.copy(name=name.trim()))}){Text("Save")}})}
      item{Section("Appearance");Choices(listOf("Solid","Material You","Glass"),data.prefs.theme){prefs(data.prefs.copy(theme=it))};Choices(listOf("System","Light","Dark"),data.prefs.mode){prefs(data.prefs.copy(mode=it))};Choices(listOf("Teal","Coral","Blue","Violet"),data.prefs.accent){prefs(data.prefs.copy(accent=it))};if(data.prefs.theme=="Material You")Small("Material You follows your wallpaper palette; accent choices apply to Solid and Glass.")}
      item{Divider();Section("Destination photos");Toggle("Automatic destination covers",data.prefs.autoCovers!=false){prefs(data.prefs.copy(autoCovers=it))};Small("Openly licensed Wikimedia photos, cached on your phone. Only the destination name is sent; your photos always take priority.");TextButton(onClick={covers(null)}){Text("Fill missing trip pictures")}}
      item{Divider();Section("Bookings, brought together","Review"){navigate("Bookings")};Small("Optional, read-only Google access. Recognised bookings wait in your inbox; nothing is added to trips without review.");Toggle("Read Gmail bookings",data.prefs.syncGmail){prefs(data.prefs.copy(syncGmail=it))};Toggle("Read primary Google Calendar",data.prefs.syncCalendar){prefs(data.prefs.copy(syncCalendar=it))};Toggle("Sync on open (every 12 hours)",data.prefs.syncOnOpen){prefs(data.prefs.copy(syncOnOpen=it))};Row{Button(onClick={if(data.prefs.syncConnected)sync()else form="setup"},enabled=!busy&&(data.prefs.syncGmail||data.prefs.syncCalendar)){Text(if(data.prefs.syncConnected)"Sync now"else"Connect Google")};if(data.prefs.syncConnected)TextButton(onClick=disconnect){Text("Disconnect")}};if(data.prefs.lastSync>0)Small("Last synced ${Instant.ofEpochMilli(data.prefs.lastSync).atZone(ZoneId.systemDefault()).toLocalDate()}");TextButton(onClick={form="setup"}){Text("Google connection setup")}}
      item{Divider();Section("Your data");TextButton(onClick=export){Text("Export complete backup")};TextButton(onClick={confirm="restore"}){Text("Restore backup")};TextButton(onClick={confirm="clear"}){Text("Clear travel data",color=MaterialTheme.colorScheme.error)};Small("Journeys ${appVersion} · Stored on your phone\nInternet is used for detailed maps, destination photos and optional Google sync.\nOnline map: OpenFreeMap and OpenStreetMap. Offline map: Natural Earth. City search: GeoNames. Wikimedia photos include credits where available.")}
     }
     "Bookings"->{
      item{Row(verticalAlignment=Alignment.CenterVertically){Text("Booking inbox",fontSize=22.sp,fontWeight=FontWeight.SemiBold)}}
      item{Small("Review bookings before adding them to a trip. Similar bookings are grouped when they match.");Button(onClick={if(data.prefs.syncConnected)sync()else form="setup"},enabled=!busy){Text(if(data.prefs.syncConnected)"Sync Google"else"Connect Google")}}
      if(data.bookings.isEmpty())item{Empty("Your bookings, ready to review","Connect Google in Profile. Add trips manually whenever a booking is missing or its format isn't recognised.")}
      val bookings=data.bookings.sortedWith(compareBy<Booking>{!it.review}.thenBy{it.ignored}.thenBy{it.start})
      items(bookings,key={it.id}){b->Column{BookingRow(b){bookingId=b.id};Row{if(b.ignored)TextButton(onClick={change(data.copy(bookings=data.bookings.map{if(it.id==b.id)it.copy(ignored=false,review=true)else it}))}){Text("Reopen")}else TextButton(onClick={change(data.copy(bookings=data.bookings.map{if(it.id==b.id)it.copy(ignored=true,review=false)else it}))}){Text("Ignore")}};Divider()}}
     }
    }
    if(busy)item{Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){CircularProgressIndicator(Modifier.size(20.dp));Small("Working… your saved journeys stay safe.")}}
   }
  }
  if (trip != null && (list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)) {
   Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
    .background(Color(0xFF292226)).windowInsetsTopHeight(WindowInsets.statusBars))
  }
 }
 when(form){
  "journal-trip" -> {
   val choices = data.trips.sortedByDescending { it.start }
   ModalBottomSheet(onDismissRequest = { form = "" }) {
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(horizontal = 20.dp)) {
     item { Section("Add a memory"); Small("Choose where to keep it") }
     if (choices.isEmpty()) item { TextButton(onClick = { form = "trip" }) { Text("Add a trip first") } }
     items(choices, key = { it.id }) { target ->
      if (Travel.homeLog(target)) JourneyListRow(target.title, "Home log", null, Icons.Outlined.Home) { open(target); editId = null; form = "memory" }
      else TripRow(target) { open(target); editId = null; form = "memory" }
     }
    }
   }
  }
  "add-home","edit-home" -> {
   val homes = data.prefs.homeBases.orEmpty()
   val existing = homes.firstOrNull { it.from == selectedHome }.takeIf { form == "edit-home" }
   HomeEntryForm(existing, homes, today, { form = "" }) { updated ->
    prefs(data.prefs.copy(homeBases = updated))
    selectedHome = null
    form = ""
   }
  }
  "ticket"->if(trip!=null)TicketForm(trip,{form=""}){b->change(data.copy(bookings=data.bookings+b));form=""}
  "trip"->TripForm(trip,today,{form=""}){save(it);form="";selected=it.id}
  "stop"->if(trip!=null)StopForm(trip.stops.find{it.id==editId},{form=""}){stop->if(trip.stops.any{it.id!=stop.id&&Travel.placeKey(it.place)==Travel.placeKey(stop.place)}){form="duplicate-stop"}else{save(trip.copy(stops=if(trip.stops.any{it.id==stop.id})trip.stops.map{if(it.id==stop.id)stop else it}else trip.stops+stop));form=""}}
  "duplicate-stop"->AlertDialog(onDismissRequest={form=""},title={Text("Stop already in this trip")},text={Text("Edit the existing stop instead of adding a duplicate.")},confirmButton={TextButton(onClick={form=""}){Text("OK")}})
  "leg"->if(trip!=null&&trip.stops.size>=2)LegForm(trip,trip.legs.find{it.id==editId},{form=""}){leg->save(trip.copy(legs=if(trip.legs.any{it.id==leg.id})trip.legs.map{if(it.id==leg.id)leg else it}else trip.legs+leg));form=""}else AlertDialog(onDismissRequest={form=""},title={Text("Add two stops first")},confirmButton={TextButton(onClick={form=""}){Text("OK")}})
  "memory"->if(trip!=null)MemoryForm(trip,trip.memories.find{it.id==editId},today,{form=""}){memory->save(trip.copy(memories=if(trip.memories.any{it.id==memory.id})trip.memories.map{if(it.id==memory.id)memory else it}else trip.memories+memory));form=""}
  "setup"->AlertDialog(onDismissRequest={form=""},title={Text("Connect Google safely")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Small("Google requires an Android OAuth client for package app.journeys and this APK's signing certificate. Enable the Gmail and Calendar APIs and add your account as a test user if the consent screen is in testing.");Small("Google registration is not complete for this preview. Manual journeys work normally. Complete the setup guide before trying the connection; no password or token should be entered into Journeys.")}},confirmButton={TextButton(onClick={form="";sync()}){Text("Try Google connection")}},dismissButton={TextButton(onClick={form=""}){Text("Got it")}})
 }
 if(confirm.isNotBlank())AlertDialog(onDismissRequest={confirm=""},title={Text(when(confirm){"trip"->"Delete this journey?";"stop"->"Remove this stop?";"leg"->"Remove this journey leg?";"memory"->"Delete this memory?";"demo"->"Replace with dummy journeys?";"restore"->"Replace travel history?";else->"Clear travel data?"})},text={Text(when(confirm){"stop"->"Journey legs connected to this stop will also be removed.";"restore","demo","clear"->"This replaces your local travel data. Export a backup first if you want to keep it.";else->"This cannot be undone inside the app."})},confirmButton={TextButton(onClick={when(confirm){"trip"->{change(data.copy(trips=data.trips.filterNot{it.id==selected},bookings=data.bookings.map{if(it.tripId==selected)it.copy(tripId=null,review=true)else it}));selected=null};"stop"->trip?.let{save(it.copy(stops=it.stops.filterNot{s->s.id==editId},legs=it.legs.filterNot{l->l.from==editId||l.to==editId}))};"leg"->trip?.let{save(it.copy(legs=it.legs.filterNot{l->l.id==editId}))};"memory"->trip?.let{save(it.copy(memories=it.memories.filterNot{m->m.id==editId}))};"demo"->{change(demo(today).copy(prefs=data.prefs));selected=null};"clear"->{change(Data(prefs=data.prefs));selected=null};"restore"->restore()};confirm=""}){Text("Continue")}},dismissButton={TextButton(onClick={confirm=""}){Text("Cancel")}})
 viewingPhoto?.let { ref ->
  androidx.compose.ui.window.Dialog(
   onDismissRequest = { viewingPhoto = null },
   properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
  ) {
   Box(Modifier.fillMaxSize().background(Color.Black)) {
    me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage(
     model = photoModel(context, ref),
     contentDescription = "Journey photo",
     modifier = Modifier.fillMaxSize(),
     contentScale = ContentScale.Fit
    )
    Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(10.dp).background(Color.Black.copy(alpha = .65f), CircleShape)) {
     var removePhoto by remember(ref) { mutableStateOf(false) }
     TextButton(onClick = {
      runCatching { shareJourneyPhoto(context, ref) }.onFailure {
       android.widget.Toast.makeText(context, "Could not share photo", android.widget.Toast.LENGTH_SHORT).show()
      }
     }) { Text("Share", color = Color.White) }
     if (trip != null) TextButton(onClick = { removePhoto = true }) { Text("Delete", color = Color.White) }
     TextButton(onClick = { viewingPhoto = null }) { Text("Close", color = Color.White) }
     if (removePhoto && trip != null) AlertDialog(
      onDismissRequest = { removePhoto = false }, title = { Text("Remove this photo from the trip?") },
      confirmButton = { TextButton(onClick = {
       save(trip.copy(
        cover = trip.cover.takeUnless { it == ref },
        coverCredit = trip.coverCredit.takeUnless { trip.cover == ref },
        coverSource = trip.coverSource.takeUnless { trip.cover == ref },
        memories = trip.memories.map { memory -> memory.copy(
         photo = memory.photo.takeUnless { it == ref },
         points = memory.points?.map { point -> if (point.venuePhoto == ref) point.copy(venuePhoto = null, venueCredit = null, venueSource = null) else point }
        ) }
       ))
       viewingPhoto = null
      }) { Text("Remove") } },
      dismissButton = { TextButton(onClick = { removePhoto = false }) { Text("Cancel") } }
     )
    }
   }
  }
 }
 photoSheet?.let{target->ModalBottomSheet(onDismissRequest={photoSheet=null}){Column(Modifier.fillMaxWidth().padding(horizontal=22.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text(if(target=="@profile")"Profile photo"else"Journey photo",fontSize=22.sp,fontWeight=FontWeight.SemiBold);TextButton(onClick={photoSheet=null;photo(target,false)}){Icon(Icons.Outlined.PhotoLibrary,null);Text("Choose from Photos",Modifier.padding(start=12.dp))};TextButton(onClick={photoSheet=null;photo(target,true)}){Icon(Icons.Outlined.PhotoCamera,null);Text("Take Photo",Modifier.padding(start=12.dp))};TextButton(onClick={when{target=="@profile"->prefs(data.prefs.copy(avatar=null));target.startsWith("cover:")->data.trips.find{it.id==target.substringAfter(':')}?.let{save(it.copy(cover=null))};target.startsWith("memory:")->{val parts=target.split(':');data.trips.find{it.id==parts[1]}?.let{save(it.copy(memories=it.memories.map{m->if(m.id==parts[2])m.copy(photo=null)else m}))}}};photoSheet=null}){Text("Remove photo")};Spacer(Modifier.height(15.dp))}}}
 insightDetail?.let { detail -> InsightDetailSheet(detail, { insightDetail = null }, { insightDetail = it }) { insightDetail = null; open(it) } }
 journalMap?.let { point ->
  val name = point.venue ?: point.label
  val pin = Place(name = name, country = "", lat = point.lat, lon = point.lon)
  val mapTrip = remember(point) { Trip(title = name, stops = listOf(Stop(place = pin))) }
  ModalBottomSheet(onDismissRequest = { journalMap = null }) {
   Section(name)
   TravelMap(listOf(mapTrip), streetDetail = true)
   val uri = LocalUriHandler.current
   TextButton(onClick = { runCatching { uri.openUri(journalMapLink(point)) } }) { Text("Open in Google Maps") }
  }
 }
 journalPin?.let{(t,m,p)->ModalBottomSheet(onDismissRequest={journalPin=null}){Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text(p.venue ?: m.city ?: t.title,fontSize=22.sp,fontWeight=FontWeight.SemiBold);Small(listOfNotNull(m.city,pretty(m.date,"d MMM yyyy")).joinToString(" · "));journalNote(m).takeIf{it.isNotBlank()}?.let{Text(it)};TextButton(onClick={journalPin=null;open(t)}){Text("Open trip")}}}}
 placeSheet?.let{place->ModalBottomSheet(onDismissRequest={placeSheet=null}){Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text(place.name,fontSize=25.sp,fontWeight=FontWeight.SemiBold);Small(listOf(place.region,place.country).filter{it.isNotBlank()}.joinToString(", "));data.trips.filter{it.stops.any{s->Travel.placeKey(s.place)==Travel.placeKey(place)}}.forEach{t->TripRow(t){placeSheet=null;open(t)}};Spacer(Modifier.height(20.dp))}}}
 data.bookings.find{it.id==bookingId}?.let{b->BookingReview(b,data,today,{bookingId=null}){reviewed,target,newTrip->change(data.copy(trips=if(newTrip!=null)data.trips+newTrip else data.trips,bookings=data.bookings.map{if(it.id==b.id)reviewed.copy(tripId=target)else it}));bookingId=null}}
}
fun signed(n:Int)=if(n>=0)"+$n"else"$n"
@Composable fun Toggle(label:String,value:Boolean,change:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,fontSize=13.sp,modifier=Modifier.weight(1f));Switch(value,change)}}
@Composable fun BookingRow(b:Booking,click:()->Unit){Column(Modifier.fillMaxWidth().quietClick(onClick=click).padding(vertical=9.dp).testTag("booking-${b.id}"),verticalArrangement=Arrangement.spacedBy(4.dp)){Row(verticalAlignment=Alignment.CenterVertically){Icon(if(b.state==BookingState.CANCELLED)Icons.Outlined.EventBusy else Icons.Outlined.ConfirmationNumber,null,tint=if(b.state==BookingState.CANCELLED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,modifier=Modifier.size(19.dp));Text(b.title.substringBefore(" · final status needed").substringBefore(" · passenger check needed"),fontSize=14.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f).padding(start=8.dp),maxLines=2);Icon(Icons.Outlined.ChevronRight,null,Modifier.size(17.dp))};Small(listOf(b.start.takeIf{it.isNotBlank()}?.let{pretty(it,"d MMM yyyy")} ?: "Dates need review",b.reference).filter{it.isNotBlank()}.joinToString(" · "));Text(when{b.ignored->"Ignored";b.state==BookingState.CANCELLED->"Cancelled · ${if(b.review)"review update"else"acknowledged"}";b.review&&b.tripId!=null->"Booking changed · review update";b.review->"Ready for review";b.tripId!=null->"Linked to a trip";else->"Reviewed"},fontSize=10.sp,color=if(b.state==BookingState.CANCELLED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)}}






