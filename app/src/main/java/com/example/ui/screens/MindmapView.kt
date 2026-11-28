package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.remote.MindRow
import com.example.remote.Mindmap
import com.example.remote.MindmapJson

/** Tampilan baca JSON mindmap: pohon yang bisa dibuka dan ditutup per simpul. Hanya baca. */
@Composable
internal fun MindmapView(modifier: Modifier, mindmap: Mindmap) {
    // Cabang di bawah akar tertutup saat awal; akar selalu terbuka.
    var open by remember(mindmap) { mutableStateOf(emptySet<String>()) }
    val rows = remember(mindmap, open) { MindmapJson.rows(mindmap.root, open) }
    val allBranches = remember(mindmap) { MindmapJson.branchPaths(mindmap.root) }
    val allOpen = open.containsAll(allBranches)

    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { open = if (allOpen) emptySet() else allBranches },
                modifier = Modifier.heightIn(min = 48.dp).testTag("mindmap_toggle_all")
            ) { Text(if (allOpen) "Tutup semua" else "Buka semua") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("mindmap_list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
            if (mindmap.about != null || mindmap.rules.isNotEmpty()) item(key = "about") {
                OutlinedCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        mindmap.about?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        mindmap.rules.forEach {
                            Text("• $it", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            items(rows, key = { it.path }) { row ->
                MindmapRow(row) {
                    open = if (row.path in open) open - row.path else open + row.path
                }
            }
        }
    }
}

@Composable
private fun MindmapRow(row: MindRow, onToggle: () -> Unit) {
    val indent = (row.depth.coerceAtMost(10) * 16).dp
    val base = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = indent)
    val clickable = if (row.branch && row.depth > 0) base.clickable(onClick = onToggle) else base
    Row(clickable.testTag("mindmap_row"), verticalAlignment = Alignment.CenterVertically) {
        when {
            row.branch && row.depth > 0 -> Icon(
                if (row.open) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                if (row.open) "Tutup ${row.node.title}" else "Buka ${row.node.title}",
                Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            row.branch -> Spacer(Modifier.size(24.dp))
            else -> Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            row.node.title,
            style = when {
                row.depth == 0 -> MaterialTheme.typography.titleLarge
                row.branch -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.bodyMedium
            },
            modifier = Modifier.weight(1f).padding(vertical = 6.dp)
        )
        row.node.src?.let {
            Text(it, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
}
