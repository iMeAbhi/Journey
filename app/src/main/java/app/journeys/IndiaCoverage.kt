package app.journeys

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun IndiaCoverage(trips: List<Trip>, modifier: Modifier, back: () -> Unit, open: (String, List<Trip>) -> Unit) {
    var tab by rememberSaveable { mutableStateOf("Visited") }
    val regionTrips = remember(trips) {
        trips.filter { it.kind == TripKind.PAST && !Travel.homeLog(it) }.flatMap { trip ->
            trip.stops.filter { !it.transit && it.place.country.equals("India", true) }
                .mapNotNull { indiaRegion(it.place.region) }.distinct().map { it to trip }
        }.groupBy({ it.first }, { it.second })
    }
    val remaining = indiaRegions.filterNot(regionTrips::containsKey)
    val rows = if (tab == "Visited") regionTrips.keys.sorted() else remaining
    LazyColumn(modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            val cover = regionTrips["Delhi"].orEmpty().firstNotNullOfOrNull { it.cover } ?: "asset:jaipur.jpg"
            Card(Modifier.fillMaxWidth()) {
                Picture(cover, Modifier.fillMaxWidth().height(195.dp))
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("India coverage", style = MaterialTheme.typography.headlineSmall)
                        Small("${regionTrips.size} of ${indiaRegions.size} states and union territories")
                    }
                    CircularProgressIndicator(progress = { regionTrips.size.toFloat() / indiaRegions.size },
                        modifier = Modifier.size(44.dp))
                }
            }
        }
        item { ExplorePills(listOf("Visited", "Remaining"), tab, mapOf("Visited" to regionTrips.size, "Remaining" to remaining.size)) { tab = it } }
        if (rows.isEmpty()) item { Small(if (tab == "Visited") "Your visited regions will appear here." else "You've visited every region.") }
        items(rows, key = { it }) { region ->
            val journeys = regionTrips[region].orEmpty().sortedByDescending { it.start }
            if (journeys.isEmpty()) ListItem(headlineContent = { Text(region) }, leadingContent = { Icon(Icons.Outlined.Place, null) })
            else JourneyListRow(region, "${journeys.size} ${if (journeys.size == 1) "trip" else "trips"}",
                journeys.firstNotNullOfOrNull { it.cover }, Icons.Outlined.Place) { open(region, journeys) }
            HorizontalDivider()
        }
    }
}
