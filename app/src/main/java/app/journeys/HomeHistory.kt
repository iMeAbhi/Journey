package app.journeys

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
internal fun HomeHistoryScreen(
    homes: List<HomeBase>, trips: List<Trip>, today: LocalDate, selected: String?,
    select: (String) -> Unit, back: () -> Unit, add: () -> Unit, edit: () -> Unit,
    journal: (String) -> Unit
) {
    val ordered = homes.sortedBy { it.from }
    val current = ordered.lastOrNull { it.from <= today.toString() }
    val detail = ordered.firstOrNull { it.from == selected }
    val hero = detail ?: current
    fun cover(home: HomeBase?) = trips.firstNotNullOfOrNull { trip ->
        trip.cover?.takeIf { trip.stops.any { stop -> stop.place.name.equals(home?.city, true) } }
    } ?: "asset:hills.jpg"
    Box(Modifier.fillMaxWidth().height(340.dp).background(Color(0xFF332B33))) {
        Crossfade(cover(hero), Modifier.matchParentSize(), label = "Home photo") { photo ->
            Picture(photo, Modifier.fillMaxSize())
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = .52f), Color.Transparent, Color.Black.copy(alpha = .72f)))))
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = back) { Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White) }
            if (detail != null) IconButton(onClick = edit) { Icon(Icons.Outlined.Edit, "Edit home", tint = Color.White) }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, end = 22.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(when {
                hero == null -> "Home history"
                hero == current -> "Current home"
                hero.from > today.toString() -> "Future home"
                else -> "Previous home"
            }, color = Color.White, fontSize = 17.sp)
            if (hero != null) {
                Text(hero.city, color = Color.White, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)
                if (detail == null) Surface(color = Color.White.copy(alpha = .25f), shape = RoundedCornerShape(50)) {
                    Text("Home since ${pretty(hero.from, "MMMM yyyy")}",
                        Modifier.quietClick { select(hero.from) }.padding(horizontal = 14.dp, vertical = 9.dp), color = Color.White)
                }
            }
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (detail == null) {
                val previous = ordered.filter { it != current && it.from <= today.toString() }.asReversed()
                val future = ordered.filter { it.from > today.toString() }
                if (previous.isNotEmpty()) Section("Previous homes")
                previous.forEach { home ->
                    val next = ordered.first { it.from > home.from }
                    JourneyListRow(home.city, "Until ${pretty(LocalDate.parse(next.from).minusDays(1).toString(), "MMMM yyyy")}",
                        cover(home), Icons.Outlined.Home) { select(home.from) }
                }
                if (future.isNotEmpty()) Section("Future homes")
                future.forEach { home ->
                    JourneyListRow(home.city, "From ${pretty(home.from, "d MMM yyyy")}", cover(home), Icons.Outlined.Home) { select(home.from) }
                }
                FilledTonalButton(onClick = add) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("Add a home") }
            } else {
                Text("Moved in · ${pretty(detail.from, "d MMM yyyy")}")
                ordered.firstOrNull { it.from > detail.from && it.from <= today.toString() }?.let {
                    HorizontalDivider()
                    Text("Moved out · ${pretty(it.from, "d MMM yyyy")}")
                }
                HorizontalDivider()
                if (trips.any { trip -> trip.memories.any { it.city.equals(detail.city, true) } }) {
                    JourneyListRow("Open ${detail.city} journal", "", null, Icons.Outlined.MenuBook) { journal(detail.city) }
                }
            }
        }
    }
}

@Composable
internal fun HomeEntryForm(existing: HomeBase?, homes: List<HomeBase>, today: LocalDate,
    close: () -> Unit, save: (List<HomeBase>) -> Unit) {
    var city by remember { mutableStateOf(existing?.city.orEmpty()) }
    var from by remember { mutableStateOf(existing?.from ?: today.toString()) }
    var error by remember { mutableStateOf("") }
    var remove by remember { mutableStateOf(false) }
    Form(if (existing == null) "Add a home" else "Edit home", error, close, "Save", {
        if (city.isBlank() || runCatching { LocalDate.parse(from) }.isFailure ||
            homes.any { it != existing && it.from == from }) {
            error = "Enter a city and a unique move-in date."
        } else save((homes.filterNot { it == existing } + HomeBase(city.trim(), from)).sortedBy { it.from })
    }) {
        Field("Home city", city, { city = it.take(120) })
        DateField("Home since", from) { from = it }
        if (existing != null) TextButton(onClick = { remove = true }) { Text("Remove home") }
    }
    if (remove) AlertDialog(onDismissRequest = { remove = false }, title = { Text("Remove this home?") },
        text = { Text("This changes how Journey calculates nights away.") },
        confirmButton = { TextButton(onClick = { save(homes.filterNot { it == existing }) }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { remove = false }) { Text("Cancel") } })
}
