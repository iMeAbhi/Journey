package app.journeys

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class JournalVisit(val key: String, val trip: Trip, val city: String, val title: String,
    val date: String, val photo: String?, val point: JournalPoint?, val note: String)

private fun journalVisits(trips: List<Trip>, homes: Boolean): List<JournalVisit> =
    trips.filter { Travel.homeLog(it) == homes }.flatMap { trip ->
        trip.memories.filter { homes || !isRoutineJournalEntry(it) }.flatMap { memory ->
            val city = memory.city?.takeUnless { it.endsWith(" route", true) } ?: trip.title
            val note = journalNote(memory)
            val places = memory.points.orEmpty().filter { it.label != "Route observation" && !it.venue.isNullOrBlank() }
            if (places.isNotEmpty()) places.mapIndexed { index, point ->
                JournalVisit("${trip.id}:${memory.id}:$index", trip, city, journalPlaceName(point, city),
                    point.time.take(10).takeIf { runCatching { Travel.date(it) }.isSuccess } ?: memory.date,
                    point.venuePhoto, point, note)
            } else if (note.isNotBlank() || memory.photo != null) listOf(
                JournalVisit("${trip.id}:${memory.id}", trip, city, note.lineSequence().firstOrNull().orEmpty().take(110).ifBlank { city },
                    memory.date, memory.photo, null, note)
            ) else emptyList()
        }
    }.sortedWith(compareByDescending<JournalVisit> { it.date }.thenByDescending { it.point?.time.orEmpty() })
        .distinctBy { Triple(it.city.lowercase(), it.title.lowercase(), it.date) }

internal fun LazyListScope.journalScreen(
    trips: List<Trip>, prefs: Prefs, city: String, selectCity: (String) -> Unit,
    homes: Boolean, selectHomes: (Boolean) -> Unit, search: String, changeSearch: (String) -> Unit,
    byVisit: Boolean, selectVisitMode: (Boolean) -> Unit, profile: () -> Unit, add: () -> Unit,
    openTrip: (Trip) -> Unit, openPoint: (JournalPoint) -> Unit
) {
    val visits = journalVisits(trips, homes)
    fun cityPhoto(name: String): String? = when (name.lowercase()) {
        "goa" -> "asset:coast.jpg"
        "jaipur" -> "asset:jaipur.jpg"
        else -> run {
            trips.firstNotNullOfOrNull { trip ->
                trip.cover?.takeIf { trip.stops.filterNot { it.transit }.map { it.place.name }.distinct().singleOrNull()?.equals(name, true) == true }
            }
        }
    }
    val cities = visits.groupBy { it.city }
    val cityRows = if (city == "All cities") visits else cities[city].orEmpty()
    val query = search.trim()
    val filtered = cityRows.filter { query.isEmpty() || listOf(it.title, it.city, it.note).any { value -> value.contains(query, true) } }
    if (city == "All cities") {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(prefs, profile)
                Text(if (homes) "Home journals" else "Journey Journal", Modifier.weight(1f), fontFamily = FontFamily.Serif, fontSize = 27.sp)
                IconButton(onClick = add) { Icon(Icons.Outlined.Add, "Add memory") }
            }
        }
        item {
            OutlinedTextField(search, changeSearch, Modifier.fillMaxWidth(), shape = CircleShape, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f),
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent),
                placeholder = { Text("Search memories or places") }, leadingIcon = { Icon(Icons.Outlined.Search, null) })
        }
        if (cities.isNotEmpty()) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                items(cities.entries.filter { (name, entries) -> query.isBlank() || name.contains(query, true) || entries.any { it.title.contains(query, true) } }, key = { it.key }) { (name, entries) ->
                    Column(Modifier.width(82.dp).quietClick { selectVisitMode(false); selectCity(name); changeSearch("") },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        val photo = entries.firstNotNullOfOrNull { it.photo } ?: cityPhoto(name)
                        Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Place, null)
                            Picture(photo, Modifier.fillMaxSize())
                        }
                        Text(name, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { selectHomes(!homes); changeSearch("") }) {
                    Text(if (homes) "Travel journal" else "Home journals")
                }
            }
        }
    } else {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectCity("All cities"); changeSearch("") }) { Icon(Icons.Outlined.ChevronLeft, "Back to Journal") }
                Box(Modifier.padding(end = 12.dp).size(72.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Place, null)
                    Picture(cityPhoto(city) ?: cityRows.firstNotNullOfOrNull { it.photo }, Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f)) {
                    Text(city, fontFamily = FontFamily.Serif, fontSize = 34.sp)
                    Small("City journal")
                }
                IconButton(onClick = add) { Icon(Icons.Outlined.Add, "Add memory") }
            }
        }
        item { ExplorePills(listOf("Places", "By visit"), if (byVisit) "By visit" else "Places", emptyMap()) { selectVisitMode(it == "By visit") } }
    }
    if (filtered.isEmpty()) item { Small(if (query.isBlank()) "Your recorded places and memories will appear here." else "No matching memories or places.") }
    if (city != "All cities" && !byVisit) {
        val groups = filtered.groupBy { it.title.lowercase() }.values
        items(groups.toList(), key = { it.first().key }) { group ->
            val entry = group.first()
            Panel(Modifier.fillMaxWidth()) {
                Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .38f))
                            .quietClick { entry.point?.let(openPoint) ?: openTrip(entry.trip) }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.width(112.dp).height(75.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Place, null)
                            Picture(group.firstNotNullOfOrNull { it.photo } ?: cityPhoto(entry.city), Modifier.fillMaxSize())
                        }
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, fontFamily = FontFamily.Serif, fontSize = 18.sp, maxLines = 2)
                            Small("Last visited ${pretty(entry.date, "d MMM yyyy")}")
                        }
                        Icon(Icons.Outlined.ChevronRight, null)
                    }
                }
            }
        }
    } else if (city == "All cities") {
        items(filtered.groupBy { it.city }.entries.toList(), key = { "journal-city:${it.key}" }) { (name, entries) ->
            Panel(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).quietClick {
                selectVisitMode(false)
                selectCity(name)
                changeSearch("")
            }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), fontFamily = FontFamily.Serif, fontSize = 23.sp)
                        Icon(Icons.Outlined.ChevronRight, "Open city journal")
                    }
                    entries.firstNotNullOfOrNull { it.photo }?.let {
                        Picture(it, Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(13.dp)))
                    }
                    entries.distinctBy { it.title.lowercase() }.take(3).forEach { entry ->
                        Text(entry.title, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    Small("Last recorded ${pretty(entries.first().date, "d MMM yyyy")}")
                }
            }
        }
    } else {
        items(filtered.groupBy { it.date }.entries.toList(), key = { "visit-day:${it.key}" }) { (date, entries) ->
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pretty(date, "EEEE, d MMM yyyy"), style = MaterialTheme.typography.titleMedium)
                    entries.forEach { entry ->

                        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .38f))
                            .quietClick { entry.point?.let(openPoint) ?: openTrip(entry.trip) }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(78.dp, 54.dp).clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                                Picture(entry.photo ?: cityPhoto(entry.city), Modifier.fillMaxSize())
                            }
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                entry.point?.let { point ->
                                    runCatching { java.time.OffsetDateTime.parse(point.time)
                                        .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a")) }
                                        .getOrNull()?.let { Small(it) }
                                }
                            }
                            Icon(Icons.Outlined.ChevronRight, null)
                        }
                    }
                }
            }
        }
    }
}
