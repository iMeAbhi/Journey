package app.journeys

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

internal fun shareJourneyPhoto(context: Context, ref: String) {
    require(Photos.safe(ref))
    val folder = File(context.cacheDir, "shared-photos").apply { mkdirs() }
    val copy = File(folder, ref.substringAfterLast(':'))
    val source = if (ref.startsWith("asset:")) context.assets.open(ref.substringAfter(':'))
        else Photos.file(context, ref).inputStream()
    source.use { input -> copy.outputStream().use { input.copyTo(it) } }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", copy)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, "Share photo"))
}

@Composable
internal fun RouteSection(title: String, expanded: Boolean, toggle: () -> Unit) {
    Card(onClick = toggle, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
        }
    }
}

@Composable
internal fun TripTransportRow(mode: Mode, route: String, actionLabel: String?, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = colors.primary,
            modifier = Modifier.size(8.dp)) {}
        Surface(shape = MaterialTheme.shapes.medium, color = colors.primaryContainer) {
            Icon(modeIcon(mode), null, Modifier.padding(9.dp).size(20.dp), tint = colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f).padding(vertical = 7.dp)) {
            Text(route, style = MaterialTheme.typography.titleSmall)
            if (actionLabel == null) Small(mode.label)
            else Text("${mode.label} · $actionLabel", Modifier.quietClick(onClick = open).padding(vertical = 5.dp),
                style = MaterialTheme.typography.labelLarge, color = colors.primary)
        }
    }
}
