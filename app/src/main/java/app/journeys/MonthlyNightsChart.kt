package app.journeys

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.vicoTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun MonthlyNightsChart(data: Data, year: Int?, today: LocalDate) {
    val counts = remember(data, year, today) {
        val nights = Travel.recordedNights(data, year, today).groupingBy { it.monthValue }.eachCount()
        (1..12).map { nights[it] ?: 0 }
    }
    Small(if (year == null) "Calendar months across all years" else "Recorded nights away · $year")
    if (counts.all { it == 0 }) {
        Small("No nights recorded")
        return
    }
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(counts) { producer.runTransaction { columnSeries { series(counts) } } }
    val months = remember {
        CartesianValueFormatter { _, value, _ ->
            val index = value.toInt()
            if (index in 0..11) Month.of(index + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()) else ""
        }
    }
    val selected = remember(year) { mutableStateOf<Int?>(null) }
    val colors = MaterialTheme.colorScheme
    ProvideVicoTheme(vicoTheme.copy(
        columnCartesianLayerColors = listOf(colors.primary),
        lineColor = colors.outlineVariant,
        textColor = colors.onSurfaceVariant,
    )) {
    val label = rememberAxisLabelComponent(color = colors.onSurfaceVariant, textSize = 10.sp)
    Box(Modifier.fillMaxWidth().height(200.dp)) {
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(),
            startAxis = VerticalAxis.rememberStart(label = label),
            bottomAxis = HorizontalAxis.rememberBottom(label = label, valueFormatter = months, guideline = null),
        ),
        modelProducer = producer,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        modifier = Modifier.matchParentSize(),
    )
    Row(Modifier.matchParentSize().padding(start = 24.dp, end = 5.dp)) {
        counts.forEachIndexed { index, count ->
            val month = Month.of(index + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())
            Box(Modifier.weight(1f).fillMaxHeight()
                .semantics { contentDescription = "${if(year==null) month else "$month $year"}, $count nights" }
                .clickable { selected.value = index })
        }
    }
    }
    }
    selected.value?.takeIf { it in counts.indices }?.let {
        val month = Month.of(it + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())
        "${if(year==null) month else "$month $year"} · ${counts[it]} nights"
    }?.let { Small(it) }
}

