package app.journeys

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun TravelRankings(trips: List<Trip>, period: String, open: (InsightDetail) -> Unit) {
    if (trips.isEmpty()) return
    val cities = remember(trips) {
        trips.flatMap { trip ->
            trip.stops.filterNot { it.transit }.map { it.place }.distinctBy(Travel::placeKey).map { it to trip }
        }.groupBy { Travel.placeKey(it.first) }.values
            .sortedWith(compareByDescending<List<Pair<Place, Trip>>> { it.size }.thenBy { it.first().first.name })
            .take(5)
    }
    val entries = remember(trips) {
        trips.flatMap { trip -> trip.memories.map { trip to it } }
            .filter { (_, memory) -> !memory.city.isNullOrBlank() && memory.sourceId?.startsWith("trip-summary:") != true }
    }
    val hubs = remember(entries) { entries.groupBy { it.second.city.orEmpty() }.entries.sortedByDescending { it.value.size }.take(5) }
    val venues = remember(entries) {
        entries.flatMap { visit -> visit.second.points.orEmpty().mapNotNull { it.venue?.trim()?.takeIf(String::isNotBlank) }
            .distinctBy { it.lowercase() }.map { it to visit } }
            .groupBy { it.first.lowercase() }.values.sortedByDescending { it.size }.take(5)
    }
    val travelDays = remember(trips) { trips.flatMap(::tripDays).toSet().size }
    val modes = Travel.modeCounts(trips).entries.sortedByDescending { it.value }
    var tab by remember { mutableStateOf("Cities") }
    Section("Travel highlights")
    Small(period)
    Choices(listOf("Cities", "Places", "Hubs", "Transport"), tab) { tab = it }
    when (tab) {
        "Cities" -> cities.forEach { visits ->
            val city = visits.first().first
            val journeys = visits.map { it.second }.sortedByDescending { it.start }
            val days = journeys.flatMap(::tripDays).toSet().size
            val share = if (travelDays == 0) 0 else days * 100 / travelDays
            JourneyListRow(city.name, "${journeys.size} trips · $days trip days · $share% of travel time",
                journeys.firstNotNullOfOrNull { it.cover }, Icons.Outlined.Place) {
                open(InsightDetail(city.name, trips = journeys,
                    entries = entries.filter { it.second.city.equals(city.name, true) && it.first in journeys }.sortedByDescending { it.second.date }))
            }
        }
        "Places" -> {
            if (venues.isEmpty()) Small("Named journal places will appear here")
            venues.forEach { visits ->
                val name = visits.first().first
                val matches = visits.map { it.second }.sortedByDescending { it.second.date }
                JourneyListRow(name, "${matches.size} journal visits", matches.firstNotNullOfOrNull { it.second.photo }, Icons.Outlined.Place) {
                    open(InsightDetail(name, entries = matches))
                }
            }
        }
        "Hubs" -> hubs.forEach { (name, visits) ->
            JourneyListRow(name, "${visits.size} journal entries", visits.firstNotNullOfOrNull { it.second.photo }, Icons.Outlined.Place) {
                open(InsightDetail(name, entries = visits.sortedByDescending { it.second.date }))
            }
        }
        "Transport" -> modes.forEach { (mode, count) ->
            JourneyListRow(mode.label, "$count recorded legs", null, modeIcon(mode)) {
                open(InsightDetail(mode.label, trips = trips.filter { trip -> trip.legs.any { it.mode == mode } }.sortedByDescending { it.start }))
            }
        }
    }
}
