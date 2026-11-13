package app.journeys

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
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
    val progress = regionTrips.size.toFloat() / indiaRegions.size
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(Modifier.fillMaxWidth().heightIn(min = 330.dp).background(Color(0xFF34252A))) {
                Picture("asset:jaipur.jpg", Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                    Color.Black.copy(alpha = .54f), Color.Transparent, Color.Black.copy(alpha = .77f)
                ))))
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp)) {
                    FilledIconButton(onClick = back, colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.White.copy(alpha = .22f), contentColor = Color.White
                    )) { Icon(Icons.Outlined.ChevronLeft, "Back") }
                    Spacer(Modifier.height(58.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("India\ncoverage", Modifier.weight(1f), color = Color.White,
                            fontSize = 43.sp, lineHeight = 45.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(),
                                strokeWidth = 5.dp, color = Color.White, trackColor = Color.White.copy(alpha = .28f))
                            Text("${(progress * 100).roundToInt()}%", color = Color.White, fontSize = 20.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(color = Color.White.copy(alpha = .24f), shape = RoundedCornerShape(28.dp)) {
                        Text("${regionTrips.size} of ${indiaRegions.size} states and union territories",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), color = Color.White)
                    }
                }
            }
        }
        item { Box(Modifier.padding(horizontal = 18.dp)) { ExplorePills(listOf("Visited", "Remaining"), tab, mapOf("Visited" to regionTrips.size, "Remaining" to remaining.size)) { tab = it } } }
        if (rows.isEmpty()) item { Small(if (tab == "Visited") "Your visited regions will appear here." else "You've visited every region.") }
        items(rows, key = { it }) { region ->
            val journeys = regionTrips[region].orEmpty().sortedByDescending { it.start }
            Panel(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    if (journeys.isEmpty()) JourneyListRow(region, "Still to explore", null, Icons.Outlined.Place) { open(region, journeys) }
                    else JourneyListRow(region, "${journeys.size} ${if (journeys.size == 1) "trip" else "trips"}",
                        journeys.firstNotNullOfOrNull { it.cover }, Icons.Outlined.Place) { open(region, journeys) }
                }
            }
        }
    }
}
