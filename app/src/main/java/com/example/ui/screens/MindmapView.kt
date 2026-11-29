package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.remote.MindNode
import com.example.remote.MindRow
import com.example.remote.Mindmap
import com.example.remote.MindmapJson

/**
 * Tampilan JSON mindmap berbentuk pohon. Dengan [onChange] null hanya baca.
 * Dengan [onChange] setiap simpul bisa diubah judulnya, diberi anak, atau dihapus. Hasilnya dikirim lewat [onChange].
 */
@Composable
internal fun MindmapView(modifier: Modifier, mindmap: Mindmap, onChange: ((Mindmap) -> Unit)? = null) {
    // Cabang di bawah akar tertutup saat awal; akar selalu terbuka.
    var open by remember { mutableStateOf(emptySet<String>()) }
    // Path simpul yang sedang dibuka dialognya.
    var editPath by remember { mutableStateOf<String?>(null) }
    val rows = remember(mindmap, open) { MindmapJson.rows(mindmap.root, open) }
    val allBranches = remember(mindmap) { MindmapJson.branchPaths(mindmap.root) }
    val allOpen = open.containsAll(allBranches)

    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onChange != null) TextButton(
                onClick = {
                    val path = "0.${mindmap.root.children.size}"
                    onChange(MindmapJson.addChild(mindmap, "0", "Simpul baru"))
                    editPath = path
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("mindmap_add_branch")
            ) { Text("Tambah cabang") }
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
                MindmapRow(
                    row = row,
                    onToggle = { open = if (row.path in open) open - row.path else open + row.path },
                    onEdit = if (onChange != null) ({ editPath = row.path }) else null
                )
            }
        }
    }

    val path = editPath
    val node = path?.let { MindmapJson.nodeAt(mindmap.root, it) }
    if (onChange != null && path != null && node != null) {
        NodeEditDialog(
            node = node,
            isRoot = path == "0",
            onSave = { title ->
                onChange(MindmapJson.rename(mindmap, path, title))
                editPath = null
            },
            onAddChild = {
                // Anak baru langsung dibuka untuk diberi judul, dan cabangnya dibuka agar terlihat.
                val child = "$path.${node.children.size}"
                onChange(MindmapJson.addChild(mindmap, path, "Simpul baru"))
                open = open + path
                editPath = child
            },
            onDelete = {
                onChange(MindmapJson.remove(mindmap, path))
                editPath = null
            },
            onDismiss = { editPath = null }
        )
    }
}

@Composable
private fun NodeEditDialog(
    node: MindNode,
    isRoot: Boolean,
    onSave: (String) -> Unit,
    onAddChild: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(node) { mutableStateOf(node.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah simpul") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Judul") },
                    modifier = Modifier.fillMaxWidth().testTag("mindmap_node_title")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onAddChild, modifier = Modifier.heightIn(min = 48.dp).testTag("mindmap_add_child")) {
                        Text("Tambah anak")
                    }
                    if (!isRoot) TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp).testTag("mindmap_delete_node")) {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank(),
                modifier = Modifier.testTag("mindmap_node_save")) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun MindmapRow(row: MindRow, onToggle: () -> Unit, onEdit: (() -> Unit)?) {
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
            MindmapJson.displayText(row.node.title),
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
        onEdit?.let {
            IconButton(onClick = it, modifier = Modifier.testTag("mindmap_edit_node")) {
                Icon(Icons.Default.Edit, "Ubah ${row.node.title}", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
