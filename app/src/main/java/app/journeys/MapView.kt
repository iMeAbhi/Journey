package app.journeys

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import org.maplibre.compose.map.MapOptions
import org.maplibre.compose.map.OrnamentOptions
import com.google.gson.Gson
import com.google.gson.JsonParser
import io.github.dellisd.spatialk.geojson.Position
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.rememberCameraState
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.nil
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.ClickResult
import kotlin.math.*

object Projection {
    fun x(lon: Double) = (lon + 180) / 360
    fun y(lat: Double): Double {
        val phi = Math.toRadians(lat.coerceIn(-85.0, 85.0))
        return (1 - ln(tan(phi) + 1 / cos(phi)) / PI) / 2
    }
}

internal fun flightArc(from: Place, to: Place): List<List<List<Double>>> {
    val phi = Math.toRadians(from.lat)
    val lambda = Math.toRadians(from.lon)
    val targetPhi = Math.toRadians(to.lat)
    val delta = Math.toRadians(to.lon - from.lon)
    val angle = Travel.km(from, to) / 6371.0088
    val bearing = atan2(sin(delta) * cos(targetPhi), cos(phi) * sin(targetPhi) - sin(phi) * cos(targetPhi) * cos(delta))
    val segments = mutableListOf(mutableListOf(listOf(from.lon, from.lat)))
    for (index in 1..32) {
        val distance = angle * index / 32
        val latitude = asin((sin(phi) * cos(distance) + cos(phi) * sin(distance) * cos(bearing)).coerceIn(-1.0, 1.0))
        val longitude = lambda + atan2(sin(bearing) * sin(distance) * cos(phi), cos(distance) - sin(phi) * sin(latitude))
        val next = if (index == 32) listOf(to.lon, to.lat) else listOf(
            (Math.toDegrees(longitude) + 540) % 360 - 180, Math.toDegrees(latitude)
        )
        val previous = segments.last().last()
        if (abs(next[0] - previous[0]) > 180) {
            val edge = if (previous[0] >= 0) 180.0 else -180.0
            val unwrapped = next[0] + 2 * edge
            val fraction = if (unwrapped == previous[0]) 0.0 else (edge - previous[0]) / (unwrapped - previous[0])
            val crossing = previous[1] + (next[1] - previous[1]) * fraction
            segments.last().add(listOf(edge, crossing))
            segments.add(mutableListOf(listOf(-edge, crossing)))
        }
        segments.last().add(next)
    }
    return segments
}

private fun geometry(type: String, coordinates: Any) =
    mapOf("type" to type, "coordinates" to coordinates)

private fun feature(geometry: Any, id: Int? = null) =
    mapOf("type" to "Feature", "geometry" to geometry, "id" to id, "properties" to emptyMap<String, String>())

private fun collection(features: List<Any>) = mapOf("type" to "FeatureCollection", "features" to features)

@Composable
fun TravelMap(
    trips: List<Trip>,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    streetDetail: Boolean = expanded,
    onJournal: (Trip, Memory, JournalPoint) -> Unit = { _, _, _ -> },
    select: (Place) -> Unit = {},
) {
    val context = LocalContext.current
    val gson = remember { Gson() }
    val dark = MaterialTheme.colorScheme.surface.luminance() < .35f
    val offlineStyle = remember(context, dark) {
        val rings = context.assets.open("land.json").bufferedReader().use { JsonParser.parseReader(it).asJsonArray }
        val land = collection(rings.map { ring ->
            val closed = ring.asJsonArray.toList().let { if (it.firstOrNull() == it.lastOrNull()) it else it + it.first() }
            feature(geometry("Polygon", listOf(closed)))
        })
        BaseStyle.Json(gson.toJson(mapOf(
            "version" to 8,
            "sources" to mapOf("land" to mapOf("type" to "geojson", "data" to land)),
            "layers" to listOf(
                mapOf("id" to "sea", "type" to "background", "paint" to mapOf("background-color" to if (dark) "#253643" else "#cbe5e7")),
                mapOf("id" to "land", "type" to "fill", "source" to "land", "paint" to mapOf("fill-color" to if (dark) "#40483f" else "#f1efe4")),
            ),
        )))
    }
    var detailed by remember { mutableStateOf(streetDetail) }
    val places = remember(trips) { Travel.routePlaces(trips) }
    val destinationKeys = remember(trips) {
        trips.flatMap { it.stops }.filterNot { it.transit }.map { Travel.placeKey(it.place) }.toSet()
    }
    val visits = remember(trips) {
        trips.flatMap { trip -> trip.memories.flatMap { memory ->
            memory.points.orEmpty().filter { !it.venue.isNullOrBlank() }.map { Triple(trip, memory, it) }
        } }
    }
    val visitsData = remember(visits) {
        GeoJsonData.JsonString(gson.toJson(collection(visits.mapIndexed { i, (_, _, p) ->
            feature(geometry("Point", listOf(p.lon, p.lat)), i)
        })))
    }
    val routes = remember(trips) {
        trips.flatMap { trip ->
            val stops = trip.stops.associateBy { it.id }
            trip.legs.mapNotNull { leg ->
                val a = stops[leg.from]?.place ?: return@mapNotNull null
                val b = stops[leg.to]?.place ?: return@mapNotNull null
                if (abs(a.lon - b.lon) >= 180) return@mapNotNull null
                leg.mode to feature(if (leg.mode == Mode.FLIGHT) geometry("MultiLineString", flightArc(a, b)) else geometry("LineString", listOf(listOf(a.lon, a.lat), listOf(b.lon, b.lat))))
            }
        }.groupBy({ it.first }, { it.second }).mapValues { (_, features) ->
            GeoJsonData.JsonString(gson.toJson(collection(features)))
        }
    }
    val center = remember(places) {
        if (places.isEmpty()) CameraPosition() else {
            val west = places.minOf { it.lon }
            val east = places.maxOf { it.lon }
            val south = places.minOf { it.lat }
            val north = places.maxOf { it.lat }
            val span = max(east - west, north - south).coerceAtLeast(.08)
            CameraPosition(target = Position((west + east) / 2, (south + north) / 2), zoom = log2(140 / span).coerceIn(0.0, 12.0))
        }
    }
    Column(modifier.fillMaxWidth()) {
        key(center) {
            val camera = rememberCameraState(center)
            var loaded by remember { mutableStateOf(false) }
            var metricWidth by remember { mutableStateOf(0f) }
            var metricLabel by remember { mutableStateOf("") }
            val position = camera.position
            val zoomBand = position.zoom.toInt()
            val groups = remember(places, zoomBand) {
                if (zoomBand >= 8) places.indices.map { listOf(it) } else {
                    val cells = 512.0 * 2.0.pow(zoomBand) / 40.0
                    places.indices.groupBy { i ->
                        floor(Projection.x(places[i].lon) * cells) to floor(Projection.y(places[i].lat) * cells)
                    }.values.toList()
                }
            }
            val clusters = remember(groups) { groups.filter { it.size > 1 } }
            val points = remember(groups) { groups.filter { it.size == 1 }.flatten() }
            fun stopData(transit: Boolean) = GeoJsonData.JsonString(gson.toJson(collection(points.mapNotNull { i ->
                val place = places[i]
                if ((Travel.placeKey(place) !in destinationKeys) != transit) null
                else feature(geometry("Point", listOf(place.lon, place.lat)), i)
            })))
            val destinationData = remember(places, points, destinationKeys) { stopData(false) }
            val transitData = remember(places, points, destinationKeys) { stopData(true) }
            val clusterCenters = remember(clusters, places) {
                clusters.map { group -> Position(group.map { places[it].lon }.average(), group.map { places[it].lat }.average()) }
            }
            val clusterData = remember(clusterCenters) {
                GeoJsonData.JsonString(gson.toJson(collection(clusterCenters.mapIndexed { index, center ->
                    feature(geometry("Point", listOf(center.longitude, center.latitude)), index)
                })))
            }
            LaunchedEffect(position, loaded) {
                if (!loaded) return@LaunchedEffect
                val projection = camera.awaitProjection()
                val centerPixel = projection.screenLocationFromPosition(position.target)
                val offset = projection.positionFromScreenLocation(DpOffset(centerPixel.x + 90.dp, centerPixel.y))
                val meters = Travel.km(
                    Place(name = "", country = "", lat = position.target.latitude, lon = position.target.longitude),
                    Place(name = "", country = "", lat = offset.latitude, lon = offset.longitude)
                ) * 1000
                if (meters.isFinite() && meters > 0) {
                    val magnitude = 10.0.pow(floor(log10(meters)))
                    val rounded = listOf(1,2,5).map { it * magnitude }.lastOrNull { it <= meters } ?: magnitude
                    metricWidth = (90 * rounded / meters).toFloat()
                    metricLabel = if (rounded >= 1000) "${(rounded / 1000).toInt()} km" else "${rounded.toInt()} m"
                }
            }
            Box(Modifier.fillMaxWidth().then(if (expanded) Modifier.weight(1f) else Modifier.height(300.dp).clip(RoundedCornerShape(20.dp)))) {
            MaplibreMap(
                modifier = Modifier.fillMaxSize().testTag("travel-map"),
                options = MapOptions(ornamentOptions = OrnamentOptions(isScaleBarEnabled = false)),
                onMapLoadFinished = { loaded = true },
                baseStyle = if (detailed) BaseStyle.Uri("https://tiles.openfreemap.org/styles/${if (dark) "dark" else "liberty"}") else offlineStyle,
                cameraState = camera,
                onMapLoadFailed = { detailed = false },
            ) {
                routes.forEach { (mode, data) ->
                    key(mode) {
                        val source = rememberGeoJsonSource(data)
                        LineLayer(
                            id = "route-${mode.name}", source = source, color = const(modeColor(mode)),
                            width = const(if (mode == Mode.TRAIN) 4.dp else 3.dp),
                            dasharray = when (mode) {
                                Mode.FLIGHT -> const(listOf<Number>(3, 2))
                                Mode.TRAIN -> const(listOf<Number>(1, 1))
                                else -> nil()
                            },
                        )
                    }
                }
                val onStop: org.maplibre.compose.util.FeaturesClickHandler = { features ->
                    val place = features.firstOrNull()?.id?.toString()?.toIntOrNull()?.let(places::getOrNull)
                    if (place == null) ClickResult.Pass else { select(place); ClickResult.Consume }
                }
                CircleLayer("destinations", rememberGeoJsonSource(destinationData), color = const(Teal),
                    strokeColor = const(Color.White), strokeWidth = const(2.dp), onClick = onStop)
                CircleLayer("transit", rememberGeoJsonSource(transitData), color = const(Color.White),
                    strokeColor = const(Teal), strokeWidth = const(2.dp), onClick = onStop)
                CircleLayer("clusters", rememberGeoJsonSource(clusterData), color = const(Teal.copy(alpha = .80f)),
                    radius = const(11.dp), strokeColor = const(Color.White), strokeWidth = const(3.dp),
                    onClick = { features ->
                        val target = features.firstOrNull()?.id?.toString()?.toIntOrNull()?.let(clusterCenters::getOrNull)
                        if (target == null) ClickResult.Pass else {
                            camera.position = camera.position.copy(target = target, zoom = (camera.position.zoom + 2).coerceAtMost(18.0))
                            ClickResult.Consume
                        }
                    })
                CircleLayer("journal-visits", rememberGeoJsonSource(visitsData), minZoom = 8f,
                    color = const(Coral), strokeColor = const(Color.White), strokeWidth = const(2.dp),
                    onClick = { features ->
                        val visit = features.firstOrNull()?.id?.toString()?.toIntOrNull()?.let(visits::getOrNull)
                        if (visit == null) ClickResult.Pass else { onJournal(visit.first, visit.second, visit.third); ClickResult.Consume }
                    })
            }
            if (metricLabel.isNotBlank()) Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .92f),
            ) {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 3.dp)) {
                    Small(metricLabel)
                    Box(Modifier.width(metricWidth.dp).height(2.dp).background(MaterialTheme.colorScheme.onSurface))
                }
            }
            }
        }
        if (expanded) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { detailed = !detailed }) { Text(if (detailed) "Offline outline map" else "Online street map") }
            Small(if (detailed) "Street names and detail" else "Works without internet")
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Destinations" to Teal, "Transit" to Color.White, "Journal" to Coral).forEach { (label, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(8.dp).background(color, CircleShape).border(1.dp, if (label == "Transit") Teal else color, CircleShape))
                    Small(label)
                }
            }
        }
    }
}




