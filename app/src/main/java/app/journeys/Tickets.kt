package app.journeys

import androidx.compose.foundation.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Train
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import java.time.LocalDate

internal fun ticketMode(note: String): String? = when {
    note.contains("boarding pass", true) || note.contains("flight ticket", true) -> "Flight"
    note.startsWith("Train ", true) || note.contains("train booking", true) -> "Train"
    note.contains("bus ticket", true) || note.startsWith("Bus booked", true) -> "Bus"
    else -> null
}

@Composable
internal fun TicketCard(mode: String, title: String, date: String, detail: String, source: String, emailId: String? = null, open: (() -> Unit)? = null) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(mode, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Small(pretty(date, "d MMM yyyy"))
            }
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            Small(source)
            val uri = LocalUriHandler.current
            if (emailId != null && emailId.matches(Regex("[a-fA-F0-9]{12,32}"))) {
                TextButton(onClick = { runCatching { uri.openUri("https://mail.google.com/mail/u/0/#all/$emailId") } }) {
                    Text("Open source email")
                }
            }
            if (open != null) TextButton(onClick = open) { Text("Booking details") }
        }
    }
}

@Composable
internal fun TicketForm(trip: Trip, close: () -> Unit, save: (Booking) -> Unit) {
    var mode by rememberSaveable { mutableStateOf("Flight") }
    var origin by rememberSaveable { mutableStateOf("") }
    var destination by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(trip.start) }
    var provider by rememberSaveable { mutableStateOf("") }
    var reference by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    Form("Add ticket", error, close, "Save ticket", {
        if (origin.isBlank() || destination.isBlank() || runCatching { LocalDate.parse(date) }.isFailure) {
            error = "Enter both places and a valid date."
        } else {
            val type = when (mode) {
                "Flight" -> BookingType.FLIGHT
                "Train" -> BookingType.TRAIN
                "Bus" -> BookingType.BUS
                else -> BookingType.TRAVEL
            }
            save(Booking(sourceIds = listOf("manual:${uid()}"), type = type, provider = provider.trim(),
                reference = reference.trim(), title = "${origin.trim()} → ${destination.trim()}",
                start = date, end = date, origin = origin.trim(), destination = destination.trim(),
                note = details.trim(), tripId = trip.id, review = false))
        }
    }) {
        Choices(listOf("Flight", "Train", "Bus", "Car"), mode) { mode = it }
        Field("From", origin, { origin = it.take(120) })
        Field("To", destination, { destination = it.take(120) })
        DateField("Travel date", date) { date = it }
        Field("Carrier or operator", provider, { provider = it.take(120) })
        Field("Booking reference", reference, { reference = it.take(80) })
        Field("Seat, departure time or other details", details, { details = it.take(600) }, single = false)
    }
}

internal data class SouvenirTicket(val mode: String, val origin: String, val destination: String, val template: String, val date: String?)

internal fun souvenirTickets(trip: Trip, bookings: List<Booking>): List<SouvenirTicket> {
    val stops = trip.stops.associateBy { it.id }
    val routeTickets = trip.legs.mapNotNull { leg ->
        val from = stops[leg.from]?.place?.name ?: return@mapNotNull null
        val to = stops[leg.to]?.place?.name ?: return@mapNotNull null
        val mode = when (leg.mode) {
            Mode.FLIGHT -> "Flight"
            Mode.TRAIN -> "Train"
            Mode.BUS -> "Bus"
            Mode.ROAD, Mode.BIKE -> "Car / road"
            else -> return@mapNotNull null
        }
        val type = when (leg.mode) {
            Mode.FLIGHT -> BookingType.FLIGHT
            Mode.TRAIN -> BookingType.TRAIN
            Mode.BUS -> BookingType.BUS
            else -> BookingType.TRAVEL
        }
        val booking = bookings.filter {
            !it.ignored && it.state != BookingState.CANCELLED && it.type == type &&
                it.origin.equals(from, true) && it.destination.equals(to, true)
        }.singleOrNull()
        val note = trip.memories.singleOrNull {
            ticketMode(it.note) == mode && it.note.contains(from, true) && it.note.contains(to, true) &&
                !it.note.contains("cancel", true)
        }
        val carrier = booking?.provider.orEmpty().ifBlank { note?.note.orEmpty() }
        val template = when (mode) {
            "Flight" -> listOf("Air India Express", "IndiGo", "Air India", "Akasa Air", "SriLankan Airlines",
                "Singapore Airlines", "Cathay Pacific", "Emirates", "Qatar Airways", "British Airways")
                .firstOrNull { carrier.contains(it, true) } ?: "Boarding pass"
            "Train" -> "Rail ticket"
            "Bus" -> "Coach ticket"
            else -> "Road trip"
        }
        SouvenirTicket(mode, from, to, template, booking?.start?.takeIf { it.isNotBlank() } ?: leg.departureDate ?: note?.date
            )
    }

    val documentedTickets = bookings.filter {
        !it.ignored && it.state != BookingState.CANCELLED &&
            it.origin.isNotBlank() && it.destination.isNotBlank()
    }.mapNotNull { booking ->
        val (mode, template) = when (booking.type) {
            BookingType.FLIGHT -> "Flight" to booking.provider.ifBlank { "Boarding pass" }
            BookingType.TRAIN -> "Train" to "Rail ticket"
            BookingType.BUS -> "Bus" to "Coach ticket"
            BookingType.TRAVEL -> if (booking.sourceIds.any { it.startsWith("manual:") }) "Car / road" to "Road trip" else return@mapNotNull null
            BookingType.HOTEL -> return@mapNotNull null
        }
        if (routeTickets.any { it.mode == mode && it.origin.equals(booking.origin, true) && it.destination.equals(booking.destination, true) }) {
            return@mapNotNull null
        }
        SouvenirTicket(mode, booking.origin, booking.destination, template, booking.start.takeIf { it.isNotBlank() })
    }
    return routeTickets + documentedTickets.distinct()
}

@Composable
internal fun SouvenirCard(ticket: SouvenirTicket, trip: Trip) {
    val accent = when (ticket.template) {
        "IndiGo" -> androidx.compose.ui.graphics.Color(0xFF252269)
        "Air India", "Air India Express" -> androidx.compose.ui.graphics.Color(0xFF9D252D)
        "Akasa Air" -> androidx.compose.ui.graphics.Color(0xFF9C4319)
        "Cathay Pacific" -> androidx.compose.ui.graphics.Color(0xFF155A55)
        "Singapore Airlines" -> androidx.compose.ui.graphics.Color(0xFF35466C)
        "Emirates", "Qatar Airways" -> androidx.compose.ui.graphics.Color(0xFF78284B)
        "Rail ticket" -> androidx.compose.ui.graphics.Color(0xFF66442E)
        "Coach ticket" -> androidx.compose.ui.graphics.Color(0xFF155B52)
        "Road trip" -> androidx.compose.ui.graphics.Color(0xFF4F5472)
        else -> androidx.compose.ui.graphics.Color(0xFF25466C)
    }
    val icon = when (ticket.mode) {
        "Flight" -> Icons.Outlined.FlightTakeoff
        "Train" -> Icons.Outlined.Train
        "Bus" -> Icons.Outlined.DirectionsBus
        else -> Icons.Outlined.DirectionsCar
    }
    val date = ticket.date?.let { pretty(it, "d MMM yyyy") } ?: "Date not recorded"
    val paper = when (ticket.mode) {
        "Train" -> MaterialTheme.colorScheme.secondaryContainer
        "Bus" -> MaterialTheme.colorScheme.tertiaryContainer
        "Car / road" -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val cutout = MaterialTheme.colorScheme.background
    val typography = MaterialTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = paper
    ) {
        Box {
            Picture(if (ticket.mode == "Train") "asset:hills.jpg" else if (ticket.mode == "Flight") "asset:coast.jpg" else "asset:jaipur.jpg", Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(paper, paper.copy(alpha = .88f), paper.copy(alpha = .55f)))))
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
                Text(ticket.template, style = typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (ticket.mode == "Flight") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Small("DEPARTURE")
                        Text(ticket.origin, style = typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Outlined.FlightTakeoff, null, tint = accent)
                    Column(Modifier.weight(1f)) {
                        Small("ARRIVAL")
                        Text(ticket.destination, style = typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                }
            } else if (ticket.mode == "Bus") {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(2f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Small("BOARDING")
                        Text(ticket.origin, style = typography.titleLarge)
                        Small("DROP-OFF")
                        Text(ticket.destination, style = typography.titleLarge)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Small("DEPARTS")
                        Text(date, style = typography.titleSmall)
                    }
                }
            } else if (ticket.mode == "Car / road") {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ticket.origin + "  →  " + ticket.destination, style = typography.headlineSmall)
                    Text(date, style = typography.bodyMedium)
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("FROM" to ticket.origin, "TO" to ticket.destination).forEach { (label, place) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, Modifier.width(58.dp), style = typography.labelSmall)
                            Text(place, Modifier.weight(1f), style = typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (ticket.mode != "Car / road") Canvas(Modifier.fillMaxWidth().height(22.dp)) {
                val radius = 8.dp.toPx()
                val y = size.height / 2
                drawLine(
                    accent.copy(alpha = .5f), Offset(radius + 5.dp.toPx(), y),
                    Offset(size.width - radius - 5.dp.toPx(), y), strokeWidth = 1.dp.toPx(),
                    pathEffect = if (ticket.mode == "Train") null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                )
                drawCircle(cutout, radius, Offset(0f, y))
                drawCircle(cutout, radius, Offset(size.width, y))
            }
            if (ticket.mode != "Bus" && ticket.mode != "Car / road") Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Small(if (ticket.date != null) "TRAVEL DATE" else "TRIP DATES")
                    Text(date, style = typography.titleSmall)
                }
                Column(Modifier.weight(1f)) {
                    Small("JOURNEY")
                    Text(trip.title, style = typography.titleSmall)
                }
            }
        }
    }
    }
}