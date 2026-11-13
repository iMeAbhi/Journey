@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.journeys

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

data class InsightGroup(
    val title: String,
    val subtitle: String,
    val trips: List<Trip>,
    val nights: Boolean = false,
    val country: String = "",
    val entries: List<Pair<Trip, Memory>> = emptyList(),
)
data class InsightDetail(
    val title: String,
    val groups: List<InsightGroup> = emptyList(),
    val trips: List<Trip> = emptyList(),
    val parent: InsightDetail? = null,
    val plainRows: List<String> = emptyList(),
    val entries: List<Pair<Trip, Memory>> = emptyList(),
)

fun insightBreakdown(label: String, trips: List<Trip>): InsightDetail {
    val title = label.replaceFirstChar { it.uppercase() }
    val groups = linkedMapOf<Pair<String, String>, MutableSet<Trip>>()
    val countries = mutableMapOf<Pair<String, String>, String>()
    for (trip in trips) {
        for (stop in trip.stops.filterNot { it.transit }) {
            val place = stop.place
            val group = when (label) {
                "cities" -> place.name to listOf(place.region, place.country).filter(String::isNotBlank).joinToString(" · ")
                "countries" -> place.country to ""
                "regions" -> place.region.takeIf(String::isNotBlank)?.let { it to place.country }
                else -> return InsightDetail(title, trips = trips.sortedByDescending { it.start })
            }
            if (group != null) {
                groups.getOrPut(group) { linkedSetOf() }.add(trip)
                if (label == "cities") countries[group] = place.country
            }
        }
    }
    if (label !in listOf("cities", "countries", "regions")) {
        return InsightDetail(title, trips = trips.sortedByDescending { it.start })
    }
    return InsightDetail(title, groups = groups.entries.sortedBy { it.key.first }.map { (place, journeys) ->
        val count = "${journeys.size} ${if (journeys.size == 1) "trip" else "trips"}"
        InsightGroup(place.first, listOf(place.second, count).filter(String::isNotBlank).joinToString(" · "),
            journeys.sortedByDescending { it.start }, country = countries[place].orEmpty())
    })
}

fun nightsBreakdown(data: Data, year: Int?, today: LocalDate): InsightDetail {
    val counts = Travel.recordedNights(data, year, today).groupingBy { it.year }.eachCount()
    val tripsByYear = counts.keys.associateWith { y ->
        data.trips.filter { Travel.recordedNights(data.copy(trips = listOf(it)), y, today).isNotEmpty() }
            .sortedByDescending { it.start }
    }
    return InsightDetail("Recorded nights away", groups = counts.toSortedMap(reverseOrder()).map { (y, count) ->
        InsightGroup(y.toString(), "$count ${if (count == 1) "night" else "nights"}", tripsByYear.getValue(y), nights = true)
    })
}

@Composable
fun InsightDetailSheet(detail: InsightDetail, dismiss: () -> Unit, show: (InsightDetail) -> Unit, open: (Trip) -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        LazyColumn(
            Modifier.fillMaxWidth().heightIn(max = 560.dp),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                detail.parent?.let { parent -> TextButton(onClick = { show(parent) }) { Text("Back to ${parent.title.lowercase()}") } }
                Text(detail.title, style = MaterialTheme.typography.headlineSmall)
            }
            if (detail.groups.isEmpty() && detail.trips.isEmpty() && detail.plainRows.isEmpty() && detail.entries.isEmpty()) item { Small("No records for this selection") }
            items(detail.plainRows) { region -> Text(region, modifier = Modifier.padding(vertical = 7.dp)); HorizontalDivider() }
            detail.groups.groupBy { it.country }.toSortedMap().forEach { (country, groups) ->
                if (country.isNotBlank()) item { Section(country) }
                items(groups) { group ->
                JourneyListRow(
                    title = group.title,
                    subtitle = group.subtitle,
                    cover = group.trips.firstNotNullOfOrNull { it.cover },
                    icon = if (group.nights) Icons.Outlined.DateRange else Icons.Outlined.Place,
                ) { show(InsightDetail(group.title, trips = group.trips, parent = detail, entries = group.entries)) }
                HorizontalDivider()
            }
            }
            items(detail.entries) { (trip, entry) ->
                val note = journalNote(entry).ifBlank { entry.points.orEmpty().mapNotNull { it.venue }.distinct().joinToString(" · ") }
                JourneyListRow(note.ifBlank { entry.city ?: trip.title }, pretty(entry.date, "d MMM yyyy"),
                    entry.photo ?: trip.cover, Icons.Outlined.Place) { open(trip) }
                HorizontalDivider()
            }
            items(detail.trips, key = { it.id }) { trip -> TripRow(trip) { open(trip) }; HorizontalDivider() }
        }
    }
}
