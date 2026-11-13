package app.journeys

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ExploreViewSwitch(selected: String, select: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(shape)
            .background(colors.surfaceVariant.copy(alpha = .65f)).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("List" to Icons.Outlined.List, "Map" to Icons.Outlined.Place).forEach { (label, icon) ->
            val active = label == selected
            val ink = if (active) colors.onPrimaryContainer else colors.onSurface
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                    .then(if (active) Modifier.background(colors.primaryContainer) else Modifier)
                    .selectable(selected = active, role = Role.Tab, onClick = { select(label) }),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = ink)
                Text(label, color = ink, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
fun ExplorePills(values: List<String>, selected: String, counts: Map<String, Int>, select: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        values.forEach { label ->
            val active = label == selected
            val ink = if (active) colors.onPrimary else colors.onSurface
            Row(Modifier.weight(1f).heightIn(min = 40.dp).clip(shape)
                .background(if (active) colors.primary else colors.surface.copy(alpha = .8f))
                .border(1.dp, if (active) colors.primary else colors.outlineVariant, shape)
                .selectable(active, role = Role.Tab, onClick = { select(label) }),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                counts[label]?.let {
                    Text(it.toString(), Modifier.background(ink.copy(alpha = .12f), shape).padding(horizontal = 5.dp, vertical = 2.dp),
                        color = ink, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
