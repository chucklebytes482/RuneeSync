package runee.`fun`.runeesync.ui.screens

import runee.`fun`.runeesync.R

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import runee.`fun`.runeesync.remote.PickedFolder
import runee.`fun`.runeesync.ui.FolderUploadQueue

@Composable
internal fun FolderUploadDialog(
    queue: FolderUploadQueue,
    allowMirror: Boolean,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onRemove: (PickedFolder) -> Unit,
    onMirrorChange: (Boolean) -> Unit,
    onUpload: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.upload_title)) },
        text = {
            Column {
                if (queue.folders.isEmpty()) Text(stringResource(R.string.no_folder_selected))
                else Text(stringResource(R.string.folders_selected, queue.folders.size))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 144.dp)) {
                    items(queue.folders, key = { it.tree.toString() }) { folder ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(folder.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { onRemove(folder) }, enabled = !queue.picking) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.remove_picked_named, folder.name))
                            }
                        }
                    }
                }
                queue.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onAdd, enabled = !queue.picking, modifier = Modifier.testTag("add_upload_folder")) {
                    Text(stringResource(R.string.add_folder))
                }
                if (allowMirror) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = queue.mirror,
                            onCheckedChange = onMirrorChange,
                            enabled = !queue.picking,
                            modifier = Modifier.testTag("upload_mirror_toggle")
                        )
                        Text(stringResource(R.string.mirror_label))
                    }
                    if (queue.mirror) {
                        Text(
                            stringResource(R.string.mirror_desc_1) +
                                stringResource(R.string.mirror_desc_2) +
                                stringResource(R.string.mirror_desc_3),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onUpload, enabled = queue.folders.isNotEmpty() && !queue.picking,
                modifier = Modifier.testTag("confirm_upload_folders")) {
                Text(if (queue.mirror) stringResource(R.string.mirror_action) else stringResource(R.string.upload_action))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !queue.picking) { Text(stringResource(R.string.action_cancel)) } }
    )
}
