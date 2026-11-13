package app.journeys


import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun LeavePlannerContent(settings: LeaveSettings, today: LocalDate, fallbackHome: String, occupied: List<ClosedRange<LocalDate>>, save: (LeaveSettings) -> Unit) {
    var departure by rememberSaveable { mutableStateOf<String?>(null) }
    var destination by rememberSaveable { mutableStateOf("") }
    var duration by rememberSaveable { mutableStateOf("9") }

    var edit by rememberSaveable { mutableStateOf(false) }
    val home = settings.home.ifBlank { fallbackHome }
    val holidays = remember(settings.corporateHolidays, today.year) {
        LeavePlanner.holidays(settings.corporateHolidays, today.year..today.year + 1)
    }
    val handler = LocalUriHandler.current
    if (edit) {
        LeaveSettingsForm(settings, home, { edit = false }) { save(it); edit = false }
        return
    }
    val summary = remember(settings, today.year) { settings.annualTimeOff(today.year) }
    val remaining = remember(settings, today) { settings.remainingLeave(today) }
    Box(Modifier.fillMaxWidth().heightIn(min = 300.dp)) {
        Picture("asset:hills.jpg", Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            Color.Black.copy(alpha = .56f), Color.Black.copy(alpha = .72f)
        ))))
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Plan time off", color = Color.White, style = MaterialTheme.typography.headlineLarge)
            PlannerPill("$remaining leave days left")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlannerPill("${summary.total} days off in ${today.year}")
                    PlannerPill("${summary.weekends} weekends · ${summary.holidays} weekday holidays")
                    PlannerPill("${summary.leave} allocated leave days")
                }
                Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { summary.total.toFloat() / summary.yearDays },
                        modifier = Modifier.fillMaxSize(), color = Color.White,
                        trackColor = Color.White.copy(alpha = .25f))
                    Text("${summary.total * 100 / summary.yearDays}%", color = Color.White)
                }
            }
            TextButton(onClick = { edit = true }, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                Text("Manage leave and holidays")
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {

            OutlinedTextField(departure ?: home, { departure = it }, Modifier.weight(1f), label = { Text("From") }, singleLine = true)
            OutlinedTextField(destination, { destination = it }, Modifier.weight(1f), label = { Text("To") }, singleLine = true)
        OutlinedTextField(duration, { duration = it.filter(Char::isDigit).take(2) }, Modifier.width(82.dp),
            label = { Text("Days") }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
    }
    val origin = departure ?: home
    val length = duration.toIntOrNull()?.takeIf { it in 2..30 }
    if (length == null) {
        Small("Enter 2–30 days.")
    }
    val options = remember(today, length, holidays, occupied) { length?.let { LeavePlanner.best(today, it, holidays, occupied) }.orEmpty() }
    if (length != null && options.isEmpty()) Small("No clear window of this length in the next 52 weeks.")
    Small("Next 52 weeks · ${if (settings.corporateHolidays.isBlank()) "India national holidays" else "Corporate holidays"}")
    var expandedAlternative by rememberSaveable { mutableStateOf<String?>(null) }
    options.take(3).forEachIndexed { index, block ->
        val start = block.dates.first().toString()
        val end = block.dates.last().toString()
        if (index > 0 && expandedAlternative != start) {
            OutlinedCard(onClick = { expandedAlternative = start }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("${pretty(start, "d MMM")} – ${pretty(end, "d MMM yyyy")}", style = MaterialTheme.typography.titleSmall)
                    Small("Alternative $index · ${block.dates.size} days off · ${block.leave.size} leave days")
                }
            }
            return@forEachIndexed
        }
        val newDays = block.leave.filter { date -> settings.booked.none { it.date == date.toString() } }
        var chooseLeave by rememberSaveable(start) { mutableStateOf(false) }
        val availableCategories = settings.categories.filter { category ->
            newDays.isNotEmpty() && newDays.groupingBy { it.year }.eachCount().all { (year, count) ->
                settings.booked.count { it.categoryId == category.id && it.date.startsWith("$year-") } + count <= category.allowance
            }
        }
        if (chooseLeave) AlertDialog(
            onDismissRequest = { chooseLeave = false },
            title = { Text("Save planned leave") },
            text = { Column {
                Small("Choose a category for ${newDays.size} leave days.")
                availableCategories.forEach { category ->
                    TextButton(onClick = {
                        save(settings.copy(booked = settings.booked + newDays.map { LeaveDay(it.toString(), category.id) }))
                        chooseLeave = false
                    }) { Text(category.name) }
                }
            } },
            confirmButton = { TextButton(onClick = { chooseLeave = false }) { Text("Cancel") } },
        )
        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
            if (index == 0) Box(Modifier.fillMaxWidth().height(174.dp)) {
                Picture("asset:hills.jpg", Modifier.fillMaxSize())
                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(12.dp)) {
                    Text("Best window", Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("${pretty(start, "d MMM")} – ${pretty(end, "d MMM yyyy")}${if (index == 0) " · BEST" else ""}", style = MaterialTheme.typography.titleMedium)
                Small("${block.dates.size} days off · ${block.weekends} weekend · ${block.holidays.size} holiday · ${block.leave.size} leave")
                LeaveWindowDays(block)
                if (index > 0) TextButton(onClick = { expandedAlternative = null }) { Text("Collapse") }
                block.holidays.forEach { (date, name) -> Small("${pretty(date.toString(), "d MMM")} · $name") }
                val free = block.free.toFloat() / block.dates.size
                LinearProgressIndicator(progress = { free }, modifier = Modifier.fillMaxWidth())
                Small("${block.free} of ${block.dates.size} days need no leave")
                Button(modifier = Modifier.fillMaxWidth(), enabled = origin.isNotBlank() && destination.isNotBlank(),
                    onClick = {
                    val query = Uri.encode("Flights from ${origin.trim()} to ${destination.trim()} departing $start returning $end")
                    handler.openUri("https://www.google.com/travel/flights?q=$query")
                }) { Text("Search Google Flights") }
                if (destination.isBlank()) Small("Choose a destination to search flights.")
                if (origin.isBlank()) Small("Enter a departure city.")
                if (availableCategories.isNotEmpty()) TextButton(onClick = { chooseLeave = true }) { Text("Save planned leave") }
            }
        }
    }
}

@Composable
private fun PlannerPill(label: String) {
    Surface(color = Color.White.copy(alpha = .20f), shape = androidx.compose.foundation.shape.RoundedCornerShape(50)) {
        Text(label, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White)
    }
}
@Composable
private fun LeaveSettingsForm(settings: LeaveSettings, fallbackHome: String, close: () -> Unit, save: (LeaveSettings) -> Unit) {
    var home by remember { mutableStateOf(settings.home.ifBlank { fallbackHome }) }
    var holidays by remember { mutableStateOf(settings.corporateHolidays) }
    var error by remember { mutableStateOf("") }
    val categories = remember { mutableStateListOf<LeaveCategory>().apply { addAll(settings.categories) } }
    Section("Planner settings", "Cancel", close)
    var booked by remember { mutableStateOf(settings.booked) }
    if (booked.isNotEmpty()) {
        Section("Saved leave")
        booked.sortedBy { it.date }.forEach { day ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Small(pretty(day.date, "d MMM yyyy"))
                TextButton(onClick = { booked = booked - day }) { Text("Remove") }
            }
        }
    }
    OutlinedTextField(home, { home = it }, Modifier.fillMaxWidth(), label = { Text("Home city or airport code") })
    Section("Leave allocation", "Add category") { categories.add(LeaveCategory(uid(), "", 0)) }
    categories.forEachIndexed { index, item ->
        key(item.id) {
            OutlinedTextField(item.name, { categories[index] = item.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Category name") })
            OutlinedTextField(item.allowance.toString(), { value ->
                value.filter(Char::isDigit).take(3).toIntOrNull().let { categories[index] = item.copy(allowance = it ?: 0) }
            }, label = { Text("Days per year") }, singleLine = true)
            TextButton(onClick = { categories.removeAt(index) }) { Text("Delete category") }
        }
    }
    OutlinedTextField(holidays, { holidays = it }, Modifier.fillMaxWidth(), label = { Text("Corporate holidays") },
        placeholder = { Text("YYYY-MM-DD, Name") }, minLines = 3)
    Small("One holiday per line, for example 2027-01-26, Republic Day. A saved list replaces the default holidays.")
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    Button(onClick = {
        val names = categories.map { it.name.trim().lowercase() }
        if (names.any(String::isBlank) || names.distinct().size != names.size) {
            error = "Give each category a unique name."
        } else runCatching { LeavePlanner.holidays(holidays, IntRange.EMPTY) }.onSuccess {
            save(LeaveSettings(home.trim(), categories.map { it.copy(name = it.name.trim()) }, holidays.trim(),
                booked.filter { day -> categories.any { it.id == day.categoryId } }))
        }.onFailure { error = it.message ?: "Check your holiday dates." }
    }) { Text("Save settings") }
}

@Composable
private fun LeaveWindowDays(block: LeaveBlock) {
    val colors = MaterialTheme.colorScheme
    block.dates.chunked(7).forEach { dates ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dates.forEach { date ->
                val color = when {
                    date in block.holidays -> colors.tertiaryContainer
                    LeavePlanner.weekend(date) -> colors.secondaryContainer
                    else -> colors.primaryContainer
                }
                Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.small, color = color) {
                    Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(pretty(date.toString(), "EEE"), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            repeat(7 - dates.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Small("Weekend · Holiday · Leave day")
}
