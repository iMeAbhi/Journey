package app.journeys

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
internal fun AppleHomeHero(
    trip: Trip?, today: LocalDate, search: String, changeSearch: (String) -> Unit,
    prefs: Prefs, profile: () -> Unit, openTrip: () -> Unit, notices: List<Pair<String, () -> Unit>>
) {
    val searching = search.isNotBlank()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val heroHeight = if (trip != null && !searching) (maxWidth * .98f).coerceAtLeast(365.dp) else 178.dp
        Box(Modifier.fillMaxWidth().height(heroHeight).background(Color(0xFF352B32))) {
            Picture(trip?.cover ?: "asset:hills.jpg", Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = .50f),
                .43f to Color.Black.copy(alpha = .12f),
                1f to Color.Black.copy(alpha = .68f)
            )))
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 22.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Journey", Modifier.weight(1f), color = Color.White, fontSize = 36.sp,
                        lineHeight = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.4).sp)
                    var showing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { showing = true }) {
                            BadgedBox(badge = { if (notices.isNotEmpty()) Badge() }) {
                                Icon(Icons.Outlined.NotificationsNone, "Notifications", tint = Color.White)
                            }
                        }
                        DropdownMenu(showing, { showing = false }) {
                            if (notices.isEmpty()) DropdownMenuItem(text = { Text("You're all caught up") }, onClick = { showing = false })
                            notices.forEach { (label, action) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = { showing = false; action() })
                            }
                        }
                    }
                    Avatar(prefs, profile)
                }
                Spacer(Modifier.height(12.dp))
                val shape = RoundedCornerShape(50)
                BasicTextField(
                    value = search, onValueChange = changeSearch, singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth().testTag("home-search"),
                    decorationBox = { inner ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                            .background(Color(0xFF33333D).copy(alpha = .46f)).padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Search, null, tint = Color.White)
                            Spacer(Modifier.width(10.dp))
                            Box {
                                if (search.isEmpty()) Text("Search trips, cities, or PNR", color = Color.White, fontSize = 15.sp)
                                inner()
                            }
                        }
                    }
                )
            }
            if (trip != null && !searching) {
                val days = ChronoUnit.DAYS.between(today, Travel.date(trip.start)).coerceAtLeast(0)
                val countdown = when (days) { 0L -> "Today"; 1L -> "1 day to go"; else -> "$days days to go" }
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().testTag("trip-${trip.id}")
                    .quietClick(onClick = openTrip).padding(start = 22.dp, end = 22.dp, bottom = 33.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Next trip", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(trip.title, color = Color.White, fontSize = 46.sp, lineHeight = 48.sp,
                        letterSpacing = (-1.8).sp, fontWeight = FontWeight.Bold, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .23f))
                        .padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.DateRange, null, Modifier.size(18.dp), tint = Color.White)
                        Text(countdown, color = Color.White, fontSize = 15.sp)
                    }
                    val start = Travel.date(trip.start)
                    val end = Travel.date(trip.end)
                    val dates = when {
                        start == end -> pretty(trip.start, "d MMM")
                        start.month == end.month && start.year == end.year -> "${start.dayOfMonth}–${pretty(trip.end, "d MMM")}"
                        else -> "${pretty(trip.start, "d MMM")} – ${pretty(trip.end, "d MMM")}"
                    }
                    Text(dates, color = Color.White, fontSize = 16.sp)
                }
            }
        }
    }
}

internal data class HomeTile(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val value: String? = null,
    val progress: Float? = null,
    val action: () -> Unit
)

@Composable
internal fun AppleHomeShortcuts(tiles: List<HomeTile>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { tile ->
                    Panel(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(24.dp)).quietClick(onClick = tile.action)) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 110.dp).padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            if (tile.progress == null) Icon(tile.icon, null, tint = MaterialTheme.colorScheme.primary)
                            Text(tile.label, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            tile.value?.let { Text(it, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                            tile.progress?.let { progress ->
                                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(), strokeWidth = 3.dp)
                                    Text("${(progress * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
