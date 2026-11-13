package app.journeys

import com.kizitonwose.calendar.compose.HorizontalCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.core.DayPosition

import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun LeavePlannerContent(settings: LeaveSettings, today: LocalDate, fallbackHome: String, occupied: List<ClosedRange<LocalDate>>, save: (LeaveSettings) -> Unit) {
    var customDestination by rememberSaveable { mutableStateOf(false) }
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
    val yearBookings = settings.booked.filter { it.date in workdays }
    val used = yearBookings.count { it.date <= today.toString() }
    val allocated = settings.categories.sumOf { it.allowance }

    val handler = LocalUriHandler.current
    if (edit) {
        LeaveSettingsForm(settings, home, { edit = false }) { save(it); edit = false }
        return
    }
    Card(onClick = { edit = true }, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Leave balance", style = MaterialTheme.typography.titleMedium)
                Small(if (allocated == 0) "Set your leave allowance" else "$used weekdays used this year")
            }
            Text(if (allocated == 0) "Set up" else "${allocated - yearBookings.size} days left", color = MaterialTheme.colorScheme.primary)
        }
    }
    val weekendDays = yearDays.count(LeavePlanner::weekend)
    val holidayDays = yearDays.size - workdays.size - weekendDays
    val timeOff = (weekendDays + holidayDays + allocated).coerceAtMost(yearDays.size)
    Small("$weekendDays weekend days · $holidayDays weekday holidays · $allocated leave days")
    Small("${timeOff * 100 / yearDays.size}% of the year off with full leave allocation")
    HorizontalDivider()
    var pickDestination by rememberSaveable { mutableStateOf(false) }
    var pickDuration by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { pickDestination = true }, modifier = Modifier.fillMaxWidth()) {
                Text(destination.ifBlank { "Destination ▾" }, maxLines = 1)
            }
            DropdownMenu(pickDestination, { pickDestination = false }) {
                listOf("New Delhi", "Mumbai", "Bengaluru", "Goa", "Kolkata", "Singapore", "Other destination")
                    .filterNot { it.equals(home, true) }.forEach { city ->
                        DropdownMenuItem(text = { Text(city) }, onClick = { destination = if (city == "Other destination") "" else city; pickDestination = false; customDestination = city == "Other destination" })
                    }
            }
        }
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { pickDuration = true }, modifier = Modifier.fillMaxWidth()) { Text("$duration days ▾") }
            DropdownMenu(pickDuration, { pickDuration = false }) {
                (2..30).forEach { days -> DropdownMenuItem(text = { Text("$days days") }, onClick = { duration = days.toString(); pickDuration = false }) }
            }
        }
    }
    if (customDestination) OutlinedTextField(destination, { destination = it }, Modifier.fillMaxWidth(), label = { Text("City or airport") }, singleLine = true)
    val length = duration.toIntOrNull()?.coerceIn(2,30) ?: 9
    val options = remember(today, length, holidays, occupied) { LeavePlanner.best(today, length, holidays, occupied) }
    if (options.isEmpty()) Small("No clear window of this length in the next 52 weeks.")
    Small("Next 52 weeks · ${if (settings.corporateHolidays.isBlank()) "India national holidays" else "Corporate holidays"}")
    val baseline = remember(today, length) {
        (0L..6L).minOf { LeavePlanner.block(today.plusDays(it), length, emptyMap()).leave.size }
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
            if (index == 0) Box(Modifier.fillMaxWidth().height(126.dp)) {
                Picture("asset:hills.jpg", Modifier.fillMaxSize())
                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(12.dp)) {
                    Text("Best window", Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("${pretty(start, "d MMM")} – ${pretty(end, "d MMM yyyy")}${if (index == 0) " · BEST" else ""}", style = MaterialTheme.typography.titleMedium)
                Small("${block.dates.size} days off · ${block.weekends} weekend · ${block.holidays.size} holiday · ${block.leave.size} leave")
                LeaveCalendar(block, holidays, occupied)
                if (index > 0) TextButton(onClick = { expandedAlternative = null }) { Text("Collapse") }
                block.holidays.forEach { (date, name) -> Small("${pretty(date.toString(), "d MMM")} · $name") }
                val free = block.free.toFloat() / block.dates.size
                LinearProgressIndicator(progress = { free }, modifier = Modifier.fillMaxWidth())
                Small("${block.free} of ${block.dates.size} days need no leave")
                Button(modifier = Modifier.fillMaxWidth(), enabled = home.isNotBlank() && destination.isNotBlank(), onClick = {
                    val query = Uri.encode("Flights from ${home.trim()} to ${destination.trim()} departing $start returning $end")
                    handler.openUri("https://www.google.com/travel/flights?q=$query")
                }) { Text("Search on Google Flights") }
                if (destination.isBlank()) Small("Choose a destination to search flights.")
                if (home.isBlank()) Small("Set your departure city in Leave balance.")
                if (availableCategories.isNotEmpty()) TextButton(onClick = { chooseLeave = true }) { Text("Save planned leave") }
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
private fun LeaveCalendar(block: LeaveBlock, holidays: Map<LocalDate, String>, occupied: List<ClosedRange<LocalDate>>) {
    val colors = MaterialTheme.colorScheme
    val first = java.time.YearMonth.from(block.dates.first())
    val last = java.time.YearMonth.from(block.dates.last())
    androidx.compose.runtime.key(first, last) {
        val state = rememberCalendarState(
            startMonth = first,
            endMonth = last,
            firstVisibleMonth = first,
            firstDayOfWeek = java.time.DayOfWeek.MONDAY
        )
        HorizontalCalendar(
            state = state,
            monthHeader = { month ->
                Column {
                    Text(month.yearMonth.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")))
                    Row(Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { label ->
                            Text(label, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            },
            dayContent = { day ->
                val date = day.date
                val inside = day.position == DayPosition.MonthDate
                val color = when {
                    !inside -> colors.surface
                    occupied.any { date in it } -> colors.errorContainer
                    date in holidays -> colors.tertiaryContainer
                    date !in block.dates -> colors.surface

                    LeavePlanner.weekend(date) -> colors.secondaryContainer
                    else -> colors.primaryContainer
                }
                Surface(Modifier.fillMaxWidth().padding(2.dp), shape = MaterialTheme.shapes.small, color = color) {
                    Text(
                        if (inside) date.dayOfMonth.toString() else "",
                        Modifier.padding(vertical = 6.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        )
    }
    if (first != last) Small("Swipe for the next month")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Leave" to colors.primaryContainer, "Weekend" to colors.secondaryContainer, "Holiday" to colors.tertiaryContainer, "Booked" to colors.errorContainer).forEach { (label, color) ->
            Surface(color = color, shape = MaterialTheme.shapes.small) {
                Text(label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
