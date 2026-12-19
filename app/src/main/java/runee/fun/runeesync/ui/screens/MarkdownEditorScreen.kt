package runee.`fun`.runeesync.ui.screens

import runee.`fun`.runeesync.R

import androidx.compose.ui.res.stringResource

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import runee.`fun`.runeesync.remote.RemoteNames
import runee.`fun`.runeesync.ui.MarkdownEditor
import runee.`fun`.runeesync.ui.RemoteViewModel
import runee.`fun`.runeesync.ui.components.MarkdownView

/**
 * Editor .md di GitHub. Perubahan dikumpulkan di draft dan baru dikirim sebagai satu commit saat stringResource(R.string.done).
 * stringResource(R.string.action_cancel) atau kembali dengan perubahan yang belum dikirim meminta konfirmasi lalu membuang draft.
 */
@Composable
internal fun MarkdownEditorScreen(modifier: Modifier, editor: MarkdownEditor, viewModel: RemoteViewModel) {
    // null: tanpa dialog. true: buang lalu keluar dari editor. false: buang lalu tetap di mode baca.
    var confirmLeave by remember(editor.item.ref) { mutableStateOf<Boolean?>(null) }

    fun leaveEditor() {
        if (editor.saving) return
        if (editor.editing && editor.dirty) confirmLeave = true else viewModel.closeMarkdown()
    }

    BackHandler(enabled = !editor.saving) { leaveEditor() }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { leaveEditor() }, enabled = !editor.saving) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
            Text(editor.item.name, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (editor.loaded && !editor.editing && !editor.saving && RemoteNames.markdown(editor.item.name)) {
                IconButton(onClick = viewModel::startMarkdownEdit, modifier = Modifier.testTag("markdown_edit")) {
                    Icon(Icons.Default.Edit, "Ubah ${editor.item.name}")
                }
            }
        }
        if (editor.saving) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("markdown_progress"))
        editor.error?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        when {
            !editor.loaded && editor.error == null -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(R.string.loading), modifier = Modifier.padding(top = 12.dp))
            }
            !editor.loaded -> Unit
            editor.editing -> OutlinedTextField(
                value = editor.draft,
                onValueChange = viewModel::updateMarkdownDraft,
                enabled = !editor.saving,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).testTag("markdown_draft")
            )
            RemoteNames.plainText(editor.item.name) -> SelectionContainer(Modifier.weight(1f).fillMaxWidth()) {
                Text(
                    text = editor.original.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
                )
            }
            else -> SelectionContainer(Modifier.weight(1f).fillMaxWidth()) {
                MarkdownView(
                    text = editor.original.orEmpty(),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
                )
            }
        }

        if (editor.editing) {
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        if (editor.dirty) confirmLeave = false else viewModel.discardMarkdownEdit()
                    },
                    enabled = !editor.saving,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("markdown_cancel")
                ) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = viewModel::finishMarkdownEdit,
                    enabled = !editor.saving,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("markdown_done")
                ) { Text(stringResource(R.string.done)) }
            }
        }
    }

    confirmLeave?.let { leave ->
        AlertDialog(onDismissRequest = { confirmLeave = null }, title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = null
                    viewModel.discardMarkdownEdit()
                    if (leave) viewModel.closeMarkdown()
                }) { Text(stringResource(R.string.discard_action), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = null }) { Text(stringResource(R.string.continue_edit)) } })
    }
}
