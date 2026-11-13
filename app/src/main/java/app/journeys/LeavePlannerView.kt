package app.journeys


import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun LeavePlannerContent(settings: LeaveSettings, today: LocalDate, fallbackHome: String, occupied: List<ClosedRange<LocalDate>>, save: (LeaveSettings) -> Unit) {
    var tripMode by rememberSaveable { mutableStateOf(true) }
    var departure by rememberSaveable { mutableStateOf<String?>(null) }
    var destination by rememberSaveable { mutableStateOf("") }
    var duration by rememberSaveable { mutableStateOf("9") }

    var edit by rememberSaveable { mutableStateOf(false) }
    val home = settings.home.ifBlank { fallbackHome }
    val holidays = remember(settings.corporateHolidays, today.year) {
        LeavePlanner.holidays(settings.corporateHolidays, today.year..today.year + 1)
    }
    val yearDays = remember(today.year) {
        val first = LocalDate.of(today.year, 1, 1)
        List(first.lengthOfYear()) { first.plusDays(it.toLong()) }
    }
    val workdays = yearDays.filter { !LeavePlanner.weekend(it) && it !in holidays }.map { it.toString() }.toSet()

    val allocated = settings.categories.sumOf { it.allowance }

    val handler = LocalUriHandler.current
    if (edit) {
        LeaveSettingsForm(settings, home, { edit = false }) { save(it); edit = false }
        return
    }
    val weekendDays = yearDays.count(LeavePlanner::weekend)
    val holidayDays = yearDays.size - workdays.size - weekendDays
    val timeOff = (weekendDays + holidayDays + allocated).coerceAtMost(yearDays.size)
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(true to "Trip", false to "Time off only").forEach { (mode, label) ->
            Button(onClick = { tripMode = mode }, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (mode == tripMode) colors.primaryContainer else colors.surfaceVariant, contentColor = if (mode == tripMode) colors.onPrimaryContainer else colors.onSurfaceVariant)) {
                Text(label, maxLines = 1)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tripMode) {
            OutlinedTextField(departure ?: home, { departure = it }, Modifier.weight(1f), label = { Text("From") }, singleLine = true)
            OutlinedTextField(destination, { destination = it }, Modifier.weight(1f), label = { Text("To") }, singleLine = true)
        }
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
    val baseline = remember(today, length) {
        (0L..6L).minOf { LeavePlanner.block(today.plusDays(it), length ?: 9, emptyMap()).leave.size }
    }
    val savings = options.filter { it.leave.size < baseline }
    if (options.isNotEmpty() && savings.isEmpty()) Small("No holiday savings for this trip length. Here is the earliest available option.")
    var expandedAlternative by rememberSaveable { mutableStateOf<String?>(null) }
    (if (savings.isEmpty()) options.take(1) else savings).forEachIndexed { index, block ->
        val start = block.dates.first().toString()
        val end = block.dates.last().toString()
        if (index > 0 && expandedAlternative != start) {
            OutlinedCard(onClick = { expandedAlternative = start }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("${pretty(start, "d MMM")} – ${pretty(end, "d MMM yyyy")}", style = MaterialTheme.typography.titleSmall)
                    Small("${block.dates.size} days away · ${block.leave.size} leave days")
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
                if (tripMode) Button(modifier = Modifier.fillMaxWidth(), enabled = origin.isNotBlank() && destination.isNotBlank(),
                    onClick = {
                    val query = Uri.encode("Flights from ${origin.trim()} to ${destination.trim()} departing $start returning $end")
                    handler.openUri("https://www.google.com/travel/flights?q=$query")
                }) { Text("Search Google Flights") }
                if (tripMode && destination.isBlank()) Small("Choose a destination to search flights.")
                if (tripMode && origin.isBlank()) Small("Enter a departure city.")
                if (availableCategories.isNotEmpty()) TextButton(onClick = { chooseLeave = true }) { Text("Save planned leave") }
            }
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("${today.year} time off", style = MaterialTheme.typography.titleMedium)
                Text("$timeOff days off", style = MaterialTheme.typography.headlineSmall)
                Small("$weekendDays weekend days")
                Small("$holidayDays weekday holidays")
                Small("$allocated allocated leave days")
                TextButton(onClick = { edit = true }) { Text("Manage leave and holidays") }
            }
            Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { timeOff.toFloat() / yearDays.size },
                    modifier = Modifier.fillMaxSize(), strokeWidth = 5.dp)
                Text("${timeOff * 100 / yearDays.size}%")
            }
        }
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
