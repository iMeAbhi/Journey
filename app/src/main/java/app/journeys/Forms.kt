@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.journeys

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import kotlinx.coroutines.*
import java.time.*

@Composable fun Form(title:String,error:String,dismiss:()->Unit,saveLabel:String="Save",save:()->Unit,content:@Composable ColumnScope.()->Unit){val focus=LocalFocusManager.current;val keyboard=LocalSoftwareKeyboardController.current;Dialog(onDismissRequest=dismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){Surface(Modifier.fillMaxWidth().padding(14.dp).heightIn(max=740.dp),shape=MaterialTheme.shapes.large){Column(Modifier.padding(20.dp).imePadding(),verticalArrangement=Arrangement.spacedBy(12.dp)){Text(title,style=MaterialTheme.typography.titleLarge);Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(11.dp),content=content);if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={focus.clearFocus();keyboard?.hide();dismiss()}){Text("Cancel")};Button(onClick={focus.clearFocus();keyboard?.hide();save()}){Text(saveLabel)}}}}}}
@Composable fun Field(label:String,value:String,change:(String)->Unit,single:Boolean=true,numeric:Boolean=false){OutlinedTextField(value,change,Modifier.fillMaxWidth().testTag("field-$label"),label={Text(label)},singleLine=single,minLines=if(single)1 else 3,keyboardOptions=KeyboardOptions(keyboardType=if(numeric)KeyboardType.Decimal else KeyboardType.Text))}
@Composable fun Choices(values:List<String>,selected:String,choose:(String)->Unit){Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){values.forEach{FilterChip(selected==it,{choose(it)},label={Text(it)})}}}
private fun dateMillis(value: String) = runCatching { LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
private fun dateValue(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()

@Composable fun DateField(label: String, value: String, change: (String) -> Unit) {
 var open by remember { mutableStateOf(false) }
 OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().testTag("field-$label")) {
  Text("$label · ${if (value.isBlank()) "Choose date" else pretty(value, "d MMM yyyy")}")
 }
 if (open) {
  val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis(value))
  DatePickerDialog(onDismissRequest = { open = false },
   confirmButton = { TextButton(enabled = state.selectedDateMillis != null, onClick = {
    state.selectedDateMillis?.let { change(dateValue(it)) }; open = false
   }) { Text("Use date") } }, dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }) { DatePicker(state) }
 }
}

@Composable private fun TripDates(start: String, end: String, save: (String, String) -> Unit) {
 var open by remember { mutableStateOf(false) }
 OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().testTag("trip-date-range")) {
  Text(if (start.isBlank() || end.isBlank()) "Choose travel dates" else "${pretty(start, "d MMM yyyy")} – ${pretty(end, "d MMM yyyy")}")
 }
 if (open) {
  val state = rememberDateRangePickerState(initialSelectedStartDateMillis = dateMillis(start), initialSelectedEndDateMillis = dateMillis(end))
  DatePickerDialog(onDismissRequest = { open = false }, confirmButton = {
   TextButton(enabled = state.selectedStartDateMillis != null, onClick = {
    state.selectedStartDateMillis?.let { first -> save(dateValue(first), dateValue(state.selectedEndDateMillis ?: first)) }
    open = false
   }) { Text("Use dates") }
  }, dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }) {
   DateRangePicker(state, modifier = Modifier.weight(1f))
  }
 }
}
@Composable fun TripForm(existing:Trip?,today:LocalDate,dismiss:()->Unit,save:(Trip)->Unit){
 var from by remember{mutableStateOf<Place?>(null)};var to by remember{mutableStateOf<Place?>(null)}
 var fromQuery by rememberSaveable{mutableStateOf("")};var toQuery by rememberSaveable{mutableStateOf("")}
 var routeMode by rememberSaveable{mutableStateOf(Mode.FLIGHT)};var roundTrip by rememberSaveable{mutableStateOf(false)}
 var name by rememberSaveable{mutableStateOf(existing?.title ?: "")};var kind by rememberSaveable{mutableStateOf(existing?.kind ?: TripKind.UPCOMING)};var start by rememberSaveable{mutableStateOf(existing?.start ?: today.toString())};var end by rememberSaveable{mutableStateOf(existing?.end ?: today.toString())};var companions by rememberSaveable{mutableStateOf(existing?.companions ?: "")};var note by rememberSaveable{mutableStateOf(existing?.notes ?: "")};var budget by rememberSaveable{mutableStateOf(existing?.budget ?: "")};var currency by rememberSaveable{mutableStateOf(existing?.currency ?: "INR")};var error by remember{mutableStateOf("")}
 Form(if(existing==null)"A new journey"else"Edit trip",error,dismiss,"Save trip",save={var t=(existing ?: Trip(title=name)).copy(title=name.trim(),kind=kind,start=if(kind==TripKind.WISHLIST)""else start,end=if(kind==TripKind.WISHLIST)""else end,companions=companions.trim(),notes=note.trim(),budget=budget.trim(),currency=currency.trim().uppercase().ifBlank{"INR"});if(existing==null&&(fromQuery.isNotBlank()||toQuery.isNotBlank())){val a=from;val b=to;if(a==null||b==null){error="Select both From and To from the city results";return@Form};if(Travel.placeKey(a)==Travel.placeKey(b)){error="Choose different departure and destination places";return@Form};t=Travel.initialRoute(t,a,b,routeMode,roundTrip)};val issue=Travel.issue(t,today);if(issue==null)save(t)else error=issue}){
  Field("Trip name",name,{name=it.take(200)});Choices(listOf("Upcoming","Past","Wishlist"),when(kind){TripKind.UPCOMING->"Upcoming";TripKind.PAST->"Past";else->"Wishlist"}){kind=when(it){"Past"->TripKind.PAST;"Wishlist"->TripKind.WISHLIST;else->TripKind.UPCOMING}}
  if(existing==null){CityPicker("From",fromQuery,from,{fromQuery=it;from=null}){from=it;fromQuery=it.name};CityPicker("To",toQuery,to,{toQuery=it;to=null}){to=it;toQuery=it.name};Choices(Mode.entries.map{it.label},routeMode.label){label->routeMode=Mode.entries.first{it.label==label}};Row(verticalAlignment=Alignment.CenterVertically){Switch(roundTrip,{roundTrip=it},Modifier.testTag("round-trip"));Text("Include return journey",Modifier.padding(start=10.dp))};Small("Your departure point appears on the route, without counting as a new visit. Add any connections or extra stops after saving.")}
  if(kind!=TripKind.WISHLIST){TripDates(start,end){first,last->start=first;end=last}};Field("Travelling with",companions,{companions=it.take(200)});Field("Notes",note,{note=it.take(20000)},false);Field("Budget (optional)",budget,{budget=it},numeric=true);Field("Currency",currency,{currency=it.take(3)})
 }
}
@Composable fun CityPicker(label:String,query:String,selected:Place?,change:(String)->Unit,choose:(Place)->Unit){
 val c=LocalContext.current;var results by remember{mutableStateOf(emptyList<Place>())}
 LaunchedEffect(query,selected){results=emptyList();if(selected==null&&query.trim().length>=2){delay(180);results=withContext(Dispatchers.IO){Atlas.search(c,query).take(4)}}}
 Field(label,query,change)
 if(selected!=null)Small("${selected.name}, ${selected.region}, ${selected.country}")
 else results.forEach{p->TextButton(onClick={choose(p)},modifier=Modifier.fillMaxWidth().testTag("city-$label-${p.key}")){Text(listOf(p.name,p.region,p.country).filter{it.isNotBlank()}.joinToString(", "))}}
}
@Composable fun StopForm(existing:Stop?,dismiss:()->Unit,save:(Stop)->Unit){val ctx=LocalContext.current;var query by rememberSaveable{mutableStateOf(existing?.place?.name ?: "")};var results by remember{mutableStateOf(emptyList<Place>())};var place by remember{mutableStateOf(existing?.place)};var custom by rememberSaveable{mutableStateOf(false)};var country by rememberSaveable{mutableStateOf(existing?.place?.country ?: "")};var region by rememberSaveable{mutableStateOf(existing?.place?.region ?: "")};var lat by rememberSaveable{mutableStateOf(existing?.place?.lat?.toString() ?: "")};var lon by rememberSaveable{mutableStateOf(existing?.place?.lon?.toString() ?: "")};var transit by rememberSaveable{mutableStateOf(existing?.transit ?: false)};var note by rememberSaveable{mutableStateOf(existing?.note ?: "")};var error by remember{mutableStateOf("")}
 LaunchedEffect(query,custom){if(!custom){delay(180);results=withContext(Dispatchers.IO){Atlas.search(ctx,query)}}}
 Form(if(existing==null)"Add a stop"else"Edit stop",error,dismiss,"Save stop",save={val p=if(custom){val a=lat.toDoubleOrNull();val b=lon.toDoubleOrNull();if(query.isBlank()||country.isBlank()||a==null||!a.isFinite()||a !in -85.0..85.0||b==null||!b.isFinite()||b !in -180.0..180.0){error="Enter a place, country and valid latitude/longitude";return@Form};Place(name=query.trim(),country=country.trim(),region=region.trim(),lat=a,lon=b)}else place;if(p==null){error="Choose a search result or enter a custom place"}else save((existing ?: Stop(place=p)).copy(place=p,transit=transit,note=note.trim()))}){
  Field("Find a city",query,{query=it;place=null});if(!custom){results.forEach{p->TextButton(onClick={place=p;query=p.name}){Column(Modifier.fillMaxWidth()){Text(p.name);Small(listOf(p.region,p.country).filter{it.isNotBlank()}.joinToString(", "))}}};place?.let{Small("Selected: ${it.name}, ${it.country}")}}
  TextButton(onClick={custom=!custom;place=null}){Text(if(custom)"Search cities instead"else"Enter a custom place")};if(custom){Field("Country",country,{country=it});Field("State / region",region,{region=it});Field("Latitude",lat,{lat=it},numeric=true);Field("Longitude",lon,{lon=it},numeric=true)}
  Row(verticalAlignment=Alignment.CenterVertically){Switch(transit,{transit=it});Text("Transit only",Modifier.padding(start=10.dp))};Small("Transit stops appear on routes but do not count as visited places.");Field("Stop note",note,{note=it.take(2000)},false)
 }
}
@Composable fun StopChoice(label:String,stops:List<Stop>,selected:String,choose:(String)->Unit){Text(label,style=MaterialTheme.typography.labelLarge);Choices(stops.map{it.place.name},stops.find{it.id==selected}?.place?.name.orEmpty()){name->stops.firstOrNull{it.place.name==name}?.let{choose(it.id)}}}
@Composable fun LegForm(trip:Trip,existing:Leg?,dismiss:()->Unit,save:(Leg)->Unit){var from by rememberSaveable{mutableStateOf(existing?.from ?: trip.stops.firstOrNull()?.id.orEmpty())};var to by rememberSaveable{mutableStateOf(existing?.to ?: trip.stops.getOrNull(1)?.id.orEmpty())};var mode by rememberSaveable{mutableStateOf(existing?.mode ?: Mode.TRAIN)};var km by rememberSaveable{mutableStateOf(existing?.km?.toString().orEmpty())};var error by remember{mutableStateOf("")};Form(if(existing==null)"Add a journey leg"else"Edit journey leg",error,dismiss,"Save leg",save={val actual=km.toDoubleOrNull();if(from.isBlank()||to.isBlank()||from==to)error="Choose two different stops"else if(km.isNotBlank()&&(actual==null||!actual.isFinite()||actual<0))error="Enter a valid distance or leave it empty"else save((existing ?: Leg(from=from,to=to)).copy(from=from,to=to,mode=mode,km=actual))}){StopChoice("From",trip.stops,from){from=it};StopChoice("To",trip.stops,to){to=it};Choices(Mode.entries.map{it.label},mode.label){label->mode=Mode.entries.first{it.label==label}};Field("Actual distance in km (optional)",km,{km=it},numeric=true);Small("Without an actual distance, Insights uses a labelled straight-line estimate, not road or rail distance.")}}
@Composable fun MemoryForm(trip:Trip,existing:Memory?,today:LocalDate,dismiss:()->Unit,save:(Memory)->Unit){var date by rememberSaveable{mutableStateOf(existing?.date ?: trip.start.ifBlank{today.toString()})};var note by rememberSaveable{mutableStateOf(existing?.let(::journalNote).orEmpty())};var error by remember{mutableStateOf("")};Form(if(existing==null)"A travel memory"else"Edit memory",error,dismiss,"Save memory",save={val d=runCatching{LocalDate.parse(date)}.getOrNull();if(d==null)error="Choose a valid date"else if(note.isBlank()&&existing?.photo==null&&existing?.sourceId==null)error="Write a note for this memory"else save((existing ?: Memory(date=date)).copy(date=date,note=note.trim()))}){DateField("Memory date",date,{date=it});Field("What will you remember?",note,{note=it.take(20000)},false);Small("Add a photo from the memory's camera button after saving.")}}
@Composable fun BookingReview(booking:Booking,data:Data,today:LocalDate,dismiss:()->Unit,save:(Booking,String?,Trip?)->Unit) {
 var title by rememberSaveable {mutableStateOf(booking.title.substringBefore(" · final status needed").substringBefore(" · passenger check needed"))}
 var start by rememberSaveable {mutableStateOf(booking.start)}
 var end by rememberSaveable {mutableStateOf(booking.end.ifBlank{booking.start})}
 var destination by rememberSaveable {mutableStateOf(booking.destination)}
 var selected by rememberSaveable {mutableStateOf(booking.tripId ?: "")}
 var kind by rememberSaveable {mutableStateOf(TripKind.UPCOMING)}
 var error by remember {mutableStateOf("")}
 var destinationPlace by remember {mutableStateOf<Place?>(null)}
 var originPlace by remember {mutableStateOf<Place?>(null)}
 var destinationChoices by remember {mutableStateOf(emptyList<Place>())}
 var separateTrip by remember {mutableStateOf(false)}
 val context=LocalContext.current
 val possible=Dedup.possibleTrips(booking,data.trips)
 LaunchedEffect(destination) {
  destinationChoices=withContext(Dispatchers.IO){Atlas.search(context,destination).take(4)}
 }
 LaunchedEffect(booking.origin) {
  originPlace=withContext(Dispatchers.IO){Atlas.search(context,booking.origin).filter{it.name.equals(booking.origin,true)||it.alias.equals(booking.origin,true)}.singleOrNull()}
 }
 Form("Review booking",error,dismiss,if(booking.state==BookingState.CANCELLED)"Acknowledge"else"Apply booking",save={
  val b=booking.copy(title=title.trim(),start=start,end=end,destination=destination.trim(),review=false,ignored=false)
  if(b.state==BookingState.CANCELLED) {
   save(b,booking.tripId,null)
  } else if(selected.isNotBlank()) {
   if(data.trips.none{it.id==selected}) error="Choose an existing trip" else save(b,selected,null)
  } else if(possible.isNotEmpty()&&!separateTrip) {
   error="Link an existing trip or confirm you want a separate journey"
  } else {
   val stops=buildList {
    originPlace?.takeIf{booking.type!=BookingType.HOTEL}?.let{add(Stop(place=it,transit=true))}
    destinationPlace?.let{p->if(none{Travel.placeKey(it.place)==Travel.placeKey(p)})add(Stop(place=p))}
   }
   val legs=if(stops.size==2&&booking.type!=BookingType.HOTEL) listOf(Leg(from=stops[0].id,to=stops[1].id,mode=when(booking.type){BookingType.FLIGHT->Mode.FLIGHT;BookingType.TRAIN->Mode.TRAIN;BookingType.BUS->Mode.BUS;else->Mode.ROAD})) else emptyList()
   val trip=Trip(title=title.trim(),start=start,end=end,kind=kind,stops=stops,legs=legs,notes="Imported booking. Confirm your stops and transport legs.")
   val issue=Travel.issue(trip,today)
   if(issue!=null) error=issue else save(b,trip.id,trip)
  }
 }) {
  Small("${booking.type.name.lowercase().replaceFirstChar{it.uppercase()}}")
  if(booking.reference.isNotBlank()) {
   Small("Booking reference: ${booking.reference}")
  }
  if(booking.state==BookingState.CANCELLED) {
   Text("Cancellation received",color=MaterialTheme.colorScheme.error)
   Small("This flags the booking. Your trip, notes and photos will not be deleted.")
  } else {
   Field("Booking title",title,{title=it.take(200)})
   DateField("Travel start",start,{start=it})
   DateField("Travel end",end,{end=it})
   Field("Destination",destination,{destination=it;destinationPlace=null})
   if(selected.isBlank()) {
    originPlace?.let{Small("Departure stop: ${it.name}, ${it.country} (transit only)")}
    if(destinationChoices.isNotEmpty()) {
     Small("Choose the destination to add it to your route:")
     destinationChoices.forEach {p->
      TextButton(onClick={destinationPlace=p}) {
       Text((if(destinationPlace?.key==p.key)"✓ "else"")+listOf(p.name,p.region,p.country).filter{it.isNotBlank()}.joinToString(", "))
      }
     }
    }
   }
   if(possible.isNotEmpty()) {
    Text("Possible existing trip: ${possible.joinToString{it.title}}. Link it below to avoid a duplicate.",color=MaterialTheme.colorScheme.primary)
   }
   Text("Add to",style=MaterialTheme.typography.labelLarge)
   Row(verticalAlignment=Alignment.CenterVertically) {
    RadioButton(selected.isBlank(),{selected=""})
    Text("Create a new trip")
   }
   data.trips.forEach {t->
    Row(Modifier.fillMaxWidth().quietClick{selected=t.id},verticalAlignment=Alignment.CenterVertically) {
     RadioButton(selected==t.id,{selected=t.id})
     Text(t.title)
    }
   }
   if(selected.isBlank()&&possible.isNotEmpty()) {
    Row(verticalAlignment=Alignment.CenterVertically) {
     Checkbox(separateTrip,{separateTrip=it})
     Text("Create a separate journey anyway",style=MaterialTheme.typography.bodySmall)
    }
   }
   if(selected.isBlank()) {
    Choices(listOf("Upcoming","Past"),if(kind==TripKind.PAST)"Past"else"Upcoming"){kind=if(it=="Past")TripKind.PAST else TripKind.UPCOMING}
   }
   Small("Linking a booking does not replace a trip's manually entered dates, stops or notes.")
  }
  Small(booking.note)
 }
}
