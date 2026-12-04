package runee.`fun`.runeesync.ui.screens

import java.io.File
import runee.`fun`.runeesync.R

import androidx.compose.ui.res.stringResource

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import runee.`fun`.runeesync.data.db.DriveAccountEntity
import runee.`fun`.runeesync.data.db.GithubAccountEntity
import runee.`fun`.runeesync.data.db.GithubRepoEntity
import runee.`fun`.runeesync.data.db.MirrorJobEntity
import runee.`fun`.runeesync.remote.GithubMoves
import runee.`fun`.runeesync.remote.Location
import runee.`fun`.runeesync.remote.PickedFolder
import runee.`fun`.runeesync.remote.RemoteEntry
import runee.`fun`.runeesync.remote.RemoteNames
import runee.`fun`.runeesync.remote.Source
import runee.`fun`.runeesync.remote.deviceRoot
import runee.`fun`.runeesync.ui.DeviceBrowse
import runee.`fun`.runeesync.ui.DeviceTarget
import android.os.Build
import android.os.Environment
import runee.`fun`.runeesync.ui.BrowserState
import runee.`fun`.runeesync.ui.MovePicker
import runee.`fun`.runeesync.ui.RemoteViewModel
import runee.`fun`.runeesync.ui.components.CompactSearchBar
import runee.`fun`.runeesync.ui.components.BrandIcons
import androidx.compose.ui.res.painterResource
import runee.`fun`.runeesync.ui.theme.providerBrandColors
import kotlinx.coroutines.launch

@Composable
internal fun HomeScreen(
    modifier: Modifier,
    state: BrowserState,
    driveAccounts: List<DriveAccountEntity>,
    githubAccounts: List<GithubAccountEntity>,
    repos: List<GithubRepoEntity>,
    viewModel: RemoteViewModel,
    onConnectDrive: () -> Unit,
    onUploadFiles: () -> Unit,
    onUploadFolders: () -> Unit,
    onUploadZip: () -> Unit,
    onDownload: (RemoteEntry) -> Unit,
    onDownloadRepo: (GithubRepoEntity) -> Unit
) {
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    val location = state.location
    val editor = state.editor
    val preview = state.preview
    // Izin "Akses semua file" bisa diberikan lewat Pengaturan. Cek ulang tiap kali layar kembali aktif.
    var allFiles by remember { mutableStateOf(hasAllFilesAccess()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allFiles = hasAllFilesAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (location != null && preview != null) {
        ImagePreviewScreen(modifier, preview, state.busy, viewModel, onDownload)
        return
    }
    if (location != null && editor != null) {
        MarkdownEditorScreen(modifier, editor, viewModel)
        return
    }
    if (location != null) {
        BackHandler { viewModel.back() }
        BrowserScreen(modifier, state, location, viewModel, onUploadFiles, onUploadFolders, onUploadZip, onDownload)
        return
    }

    var showPat by rememberSaveable { mutableStateOf(false) }
    var disconnect by remember { mutableStateOf<Disconnect?>(null) }
    val mirrorJobs by viewModel.mirrorJobs.collectAsState()
    val driveAccount = driveAccounts.firstOrNull()
    val jobsByPath = mirrorJobs.filter { it.email == driveAccount?.email }.associateBy { it.treeUri }
    // Muat ulang saat izin baru terdeteksi, supaya daftar folder perangkat langsung terbaca tanpa tombol manual.
    LaunchedEffect(driveAccount?.email, allFiles) {
        if (driveAccount != null && (state.device == null || allFiles)) viewModel.openDevice(DeviceTarget(driveAccount.email, driveAccount.email))
    }
    val collapsed by viewModel.collapsedAccounts.collectAsState()
    Column(modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = pager.currentPage) {
            listOf("Google Drive", "GitHub").forEachIndexed { index, title ->
                val brand = providerBrandColors(isGithub = index == 1)
                Tab(selected = pager.currentPage == index,
                    onClick = { scope.launch { pager.animateScrollToPage(index) } },
                    text = { Text(title) },
                    icon = { if (index == 0) Icon(BrandIcons.GoogleDrive, contentDescription = title, tint = brand.accent)
                        else Icon(painterResource(R.drawable.ic_code_outlined), contentDescription = title, tint = brand.accent) })
            }
        }
        HorizontalPager(pager, modifier = Modifier.weight(1f)) { page ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!state.isOnline) item { Text(stringResource(R.string.offline)) }
                if (page == 0) {
                    if (driveAccount == null) {
                        item {
                            Button(onClick = onConnectDrive, enabled = !state.isConnectingDrive,
                                modifier = Modifier.testTag("connect_drive")) {
                                Text(if (state.isConnectingDrive) stringResource(R.string.connecting) else stringResource(R.string.connect_drive))
                            }
                        }
                    } else {
                        item(key = "drive_account") {
                            SourceRow(driveAccount.email, driveAccount.displayName.takeIf { it.isNotBlank() && it != driveAccount.email }) {
                                IconButton(onClick = { disconnect = Disconnect(driveAccount.email) { viewModel.removeDriveAccount(driveAccount.email) } }) {
                                    Icon(Icons.Default.LinkOff, contentDescription = stringResource(R.string.disconnect_named, driveAccount.email))
                                }
                            }
                        }
                    }
                    state.driveAuthError?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
                    item { GuideWebCard() }
                    state.device?.takeIf { driveAccount != null }?.let { device ->
                        deviceSection(device, allFiles, jobsByPath,
                            onSyncNow = viewModel::syncDeviceFolderNow,
                            onToggleSchedule = viewModel::setDeviceSchedule)
                    }
                } else {
                    item {
                        Button(onClick = { showPat = true }, modifier = Modifier.testTag("connect_github")) {
                            Text(stringResource(R.string.add_github_account))
                        }
                    }
                    for (acct in githubAccounts) {
                        val key = "github:${acct.id}"
                        val open = key !in collapsed
                        item(key = "account_${acct.id}") {
                            AccountRow(acct.username, acct.label.takeIf { it != acct.username }, open,
                                onToggle = { viewModel.toggleAccountCollapsed(key) }) {
                                IconButton(onClick = { viewModel.refreshGithubRepos(acct) }) {
                                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.reload_repos_named, acct.username))
                                }
                                IconButton(onClick = { disconnect = Disconnect(acct.username) { viewModel.deleteGithubAccount(acct) } }) {
                                    Icon(Icons.Default.LinkOff, contentDescription = stringResource(R.string.disconnect_named, acct.username))
                                }
                            }
                        }
                        if (open) {
                            val matches = repos.filter { it.accountId == acct.id }
                            items(matches, key = { "repo_${it.fullName}" }) { repo ->
                                SourceRow(repo.fullName, if (repo.archived) stringResource(R.string.archived_branch, repo.defaultBranch) else repo.defaultBranch,
                                    onOpen = { viewModel.openSource(Source.Github(repo)) }) {
                                    IconButton(onClick = { onDownloadRepo(repo) }, enabled = !state.busy,
                                        modifier = Modifier.testTag("download_repo_zip_${repo.fullName}")) {
                                        Icon(Icons.Default.Download, stringResource(R.string.download_zip_named, repo.fullName))
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.open_named, repo.fullName),
                                        modifier = Modifier.padding(12.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showPat) PatDialog(state, onDismiss = { showPat = false }) { pat ->
        viewModel.addGithubAccount(pat) { showPat = false }
    }
    disconnect?.let { target ->
        AlertDialog(onDismissRequest = { disconnect = null }, title = { Text(stringResource(R.string.disconnect_title)) },
            text = { Text(stringResource(R.string.disconnect_body, target.label)) },
            confirmButton = { TextButton(onClick = { disconnect = null; target.action() }) { Text(stringResource(R.string.disconnect_action)) } },
            dismissButton = { TextButton(onClick = { disconnect = null }) { Text(stringResource(R.string.action_cancel)) } })
    }
}

private data class Disconnect(val label: String, val action: () -> Unit)

/** Kartu akun yang bisa dilipat. Ketuk kartu untuk menampilkan atau menyembunyikan daftar folder/repo di bawahnya. */
@Composable
private fun AccountRow(title: String, subtitle: String?, open: Boolean, onToggle: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    SourceRow(title, subtitle, onOpen = onToggle) {
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (open) stringResource(R.string.fold_named, title) else stringResource(R.string.show_named, title),
            modifier = Modifier.padding(horizontal = 4.dp))
        actions()
    }
}

@Composable
private fun SourceRow(title: String, subtitle: String?, onOpen: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit) {
    OutlinedCard {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).heightIn(min = 48.dp).padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.Center) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            actions()
        }
    }
}

@Composable
private fun PatDialog(state: BrowserState, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var pat by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!state.isAddingGithub) onDismiss() },
        title = { Text(stringResource(R.string.add_github_account)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.pat_help))
                OutlinedTextField(pat, { pat = it }, label = { Text(stringResource(R.string.pat_label)) },
                    enabled = !state.isAddingGithub, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, isError = state.githubAccountError != null, modifier = Modifier.testTag("github_pat_input"))
                state.githubAccountError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(pat) }, enabled = pat.isNotBlank() && !state.isAddingGithub) {
                Text(if (state.isAddingGithub) stringResource(R.string.checking) else stringResource(R.string.connect_action))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.isAddingGithub) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowserScreen(
    modifier: Modifier, state: BrowserState, location: Location, viewModel: RemoteViewModel,
    onUploadFiles: () -> Unit,
    onUploadFolders: () -> Unit,
    onUploadZip: () -> Unit,
    onDownload: (RemoteEntry) -> Unit
) {
    var uploadMenu by remember(location) { mutableStateOf(false) }
    var search by remember(location) { mutableStateOf("") }
    var create by remember(location) { mutableStateOf(false) }
    var folderName by remember(location) { mutableStateOf("") }
    var delete by remember(location) { mutableStateOf<RemoteEntry?>(null) }
    var bulkDelete by remember(location) { mutableStateOf(false) }
    var rename by remember(location) { mutableStateOf(false) }
    var renameText by remember(location) { mutableStateOf("") }
    val context = LocalContext.current
    val isGithub = location.source is Source.Github
    val canEdit = location.writable && state.ready && !state.busy
    val listed = state.entries.filter { it.name.contains(search, ignoreCase = true) }
    val selected = state.entries.filter { it.ref in state.selection }
    val selecting = selected.isNotEmpty()

    BackHandler(enabled = selecting) { viewModel.clearSelection() }

    Column(modifier.fillMaxSize()) {
        if (selecting) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = viewModel::clearSelection) {
                    Icon(Icons.Default.Close, stringResource(R.string.clear_selection))
                }
                Text(stringResource(R.string.selected_count, selected.size), style = MaterialTheme.typography.titleLarge, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("selection_count"))
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = viewModel::back, enabled = !state.busy) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                }
                Text(location.title, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = viewModel::refreshCurrent, enabled = !state.busy, modifier = Modifier.testTag("refresh_button")) {
                    Icon(Icons.Default.Refresh, stringResource(R.string.refresh_folder))
                }
                IconButton(onClick = viewModel::goHome, enabled = !state.busy, modifier = Modifier.testTag("home_button")) {
                    Icon(Icons.Default.Home, stringResource(R.string.home_desc))
                }
                if (location.writable) {
                    IconButton(onClick = { folderName = ""; create = true }, enabled = canEdit, modifier = Modifier.testTag("new_folder")) {
                        Icon(Icons.Default.CreateNewFolder, stringResource(R.string.create_folder_title))
                    }
                    Box {
                        IconButton(onClick = { uploadMenu = true }, enabled = canEdit, modifier = Modifier.testTag("upload_menu")) {
                            Icon(Icons.Default.Upload, stringResource(R.string.upload_action))
                        }
                        DropdownMenu(expanded = uploadMenu, onDismissRequest = { uploadMenu = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.upload_file)) }, onClick = {
                                uploadMenu = false
                                onUploadFiles()
                            }, modifier = Modifier.testTag("upload_files"))
                            if (location.source is Source.Drive) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.upload_folder)) }, onClick = {
                                    uploadMenu = false
                                    onUploadFolders()
                                }, modifier = Modifier.testTag("upload_folders"))
                            } else if (location.folders.isEmpty()) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.upload_zip)) }, onClick = {
                                    uploadMenu = false
                                    onUploadZip()
                                }, modifier = Modifier.testTag("upload_zip"))
                            }
                        }
                    }
                }
            }
        }
        val path = (listOf(location.source.title) + location.folders.map { it.name }).joinToString(" / ")
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(path, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 4.dp))
            if (location.source is Source.Github) {
                IconButton(onClick = {
                    copyGithubUrl(context, location.source.repo, location.ref, isFolder = true)
                }, modifier = Modifier.testTag("copy_path_current")) {
                    Icon(Icons.Default.ContentCopy, stringResource(R.string.copy_folder_path))
                }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("remote_progress"))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.entries.isNotEmpty()) item { CompactSearchBar(search, stringResource(R.string.search_folder), { search = it }) }
            if (state.error != null) item { Text(state.error, color = MaterialTheme.colorScheme.error) }
            if (listed.isEmpty() && state.ready && !state.busy) item {
                Text(if (search.isBlank()) stringResource(R.string.folder_empty) else stringResource(R.string.no_results))
            }
            items(listed, key = { it.ref }) { entry ->
                val chosen = entry.ref in state.selection
                val rowModifier = when {
                    isGithub -> Modifier.combinedClickable(
                        enabled = state.ready && !state.busy,
                        onLongClickLabel = stringResource(R.string.select_item),
                        onLongClick = { viewModel.toggleSelection(entry) },
                        onClick = {
                            when {
                                selecting -> viewModel.toggleSelection(entry)
                                entry.isFolder -> viewModel.openFolder(entry)
                                entry.kind == RemoteEntry.Kind.FILE && RemoteNames.previewable(entry.name) -> viewModel.openImage(entry)
                                else -> viewModel.openMarkdown(entry)
                            }
                        })
                    entry.isFolder -> Modifier.clickable(enabled = !state.busy) { viewModel.openFolder(entry) }
                    else -> Modifier
                }
                OutlinedCard(colors = CardDefaults.outlinedCardColors(
                    containerColor = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).heightIn(min = 48.dp)
                            .then(rowModifier)
                            .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val (icon, label) = when (entry.kind) {
                                RemoteEntry.Kind.FOLDER -> Icons.Default.Folder to stringResource(R.string.kind_folder)
                                RemoteEntry.Kind.FILE -> Icons.Default.Description to stringResource(R.string.kind_file)
                                RemoteEntry.Kind.LINK -> Icons.Default.Link to stringResource(R.string.kind_shortcut)
                                RemoteEntry.Kind.UNSUPPORTED -> Icons.Default.Description to stringResource(R.string.kind_unsupported)
                            }
                            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                entry.modifiedMillis?.takeIf { isGithub }?.let { millis ->
                                    Text(formatEntryTime(millis), style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("entry_time_${entry.ref}"))
                                }
                            }
                        }
                        if (location.source is Source.Github) {
                            IconButton(onClick = {
                                copyGithubUrl(context, location.source.repo, entry.ref, entry.isFolder)
                            }, modifier = Modifier.testTag("copy_path_${entry.ref}")) {
                                Icon(Icons.Default.ContentCopy, stringResource(R.string.copy_path_named, entry.name))
                            }
                        }
                        if (!isGithub) {
                            if (entry.downloadable) IconButton(onClick = { onDownload(entry) }, enabled = !state.busy) {
                                Icon(Icons.Default.Download, stringResource(R.string.download_named, entry.name))
                            }
                            if (location.writable) IconButton(onClick = { delete = entry }, enabled = canEdit) {
                                Icon(Icons.Default.DeleteOutline, stringResource(R.string.delete_named, entry.name), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        if (selecting) {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth().testTag("selection_bar")) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    if (isGithub && selected.size == 1 && selected.first().kind == RemoteEntry.Kind.FILE) IconButton(
                        onClick = { onDownload(selected.first()) }, enabled = !state.busy,
                        modifier = Modifier.testTag("download_selected")
                    ) { Icon(Icons.Default.Download, stringResource(R.string.download_named, selected.first().name)) }
                    if (selected.size == 1) IconButton(
                        onClick = { renameText = selected.first().name; rename = true },
                        enabled = canEdit, modifier = Modifier.testTag("rename_selected")
                    ) { Icon(Icons.Default.Edit, stringResource(R.string.rename_action)) }
                    IconButton(onClick = viewModel::openMovePicker, enabled = canEdit,
                        modifier = Modifier.testTag("move_selected")) {
                        Icon(Icons.Default.DriveFileMove, stringResource(R.string.move_selected))
                    }
                    IconButton(onClick = { bulkDelete = true }, enabled = canEdit,
                        modifier = Modifier.testTag("delete_selected")) {
                        Icon(Icons.Default.DeleteOutline, stringResource(R.string.delete_selected), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (create) {
        val valid = RemoteNames.validNewName(folderName.trim())
        AlertDialog(onDismissRequest = { create = false }, title = { Text(stringResource(R.string.create_folder_title)) },
            text = {
                OutlinedTextField(folderName, { folderName = it }, label = { Text(stringResource(R.string.folder_name_label)) }, singleLine = true,
                    isError = folderName.isNotEmpty() && !valid, modifier = Modifier.testTag("new_folder_name"))
            },
            confirmButton = { TextButton(enabled = valid, onClick = { create = false; viewModel.createFolder(folderName.trim()) }) { Text(stringResource(R.string.create_action)) } },
            dismissButton = { TextButton(onClick = { create = false }) { Text(stringResource(R.string.action_cancel)) } })
    }
    if (rename && selected.size == 1) {
        val valid = RemoteNames.validNewName(renameText.trim())
        val current = selected.first().name
        AlertDialog(onDismissRequest = { rename = false }, title = { Text(stringResource(R.string.rename_action)) },
            text = {
                OutlinedTextField(renameText, { renameText = it }, label = { Text(stringResource(R.string.new_name_label)) }, singleLine = true,
                    isError = renameText.isNotEmpty() && !valid, modifier = Modifier.testTag("rename_name"))
            },
            confirmButton = {
                TextButton(enabled = valid && renameText.trim() != current, onClick = {
                    rename = false
                    viewModel.renameSelected(renameText)
                }) { Text(stringResource(R.string.rename_confirm)) }
            },
            dismissButton = { TextButton(onClick = { rename = false }) { Text(stringResource(R.string.action_cancel)) } })
    }
    if (bulkDelete && selecting) {
        val contents = if (selected.any { it.isFolder }) " " + stringResource(R.string.folder_contents_bulk) else ""
        AlertDialog(onDismissRequest = { bulkDelete = false }, title = { Text(stringResource(R.string.bulk_delete_title, selected.size)) },
            text = { Text(stringResource(R.string.bulk_delete_body, selected.size, contents)) },
            confirmButton = { TextButton(onClick = { bulkDelete = false; viewModel.deleteSelected() }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { bulkDelete = false }) { Text(stringResource(R.string.action_cancel)) } })
    }
    state.movePicker?.let { picker ->
        MovePickerDialog(picker, location, selected.map { it.ref }, viewModel)
    }
    delete?.let { entry ->
        val place = if (location.source is Source.Drive) stringResource(R.string.place_trash_drive) else stringResource(R.string.place_github_branch)
        val contents = if (entry.isFolder) " " + stringResource(R.string.folder_contents_delete) else ""
        AlertDialog(onDismissRequest = { delete = null }, title = { Text(if (entry.isFolder) stringResource(R.string.delete_folder_title) else stringResource(R.string.delete_file_title)) },
            text = { Text(stringResource(R.string.delete_body, entry.name, place, contents)) },
            confirmButton = { TextButton(onClick = { delete = null; viewModel.delete(entry) }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { delete = null }) { Text(stringResource(R.string.action_cancel)) } })
    }
}

/** Pemilih folder tujuan pindah di repo GitHub yang sama. Root repo boleh dipilih. */
@Composable
private fun MovePickerDialog(picker: MovePicker, location: Location, selectedRefs: List<String>, viewModel: RemoteViewModel) {
    val target = picker.path
    val moveError = if (picker.ready) GithubMoves.invalidTarget(selectedRefs, location.ref, target.ref) else null
    val path = (listOf(location.source.title) + target.folders.map { it.name }).joinToString(" / ")
    AlertDialog(onDismissRequest = viewModel::closeMovePicker, title = { Text(stringResource(R.string.move_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(path, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (target.folders.isNotEmpty()) TextButton(onClick = viewModel::movePickerUp, enabled = picker.ready,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("move_up")) { Text(stringResource(R.string.move_up)) }
                if (!picker.ready) LinearProgressIndicator(Modifier.fillMaxWidth())
                picker.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                moveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                picker.folders.forEach { folder ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(enabled = picker.ready) { viewModel.movePickerEnter(folder) }
                        .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (picker.ready && picker.folders.isEmpty()) Text(stringResource(R.string.no_subfolders))
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::movePickerConfirm, enabled = picker.ready && moveError == null,
                modifier = Modifier.testTag("move_confirm")) { Text(stringResource(R.string.move_here)) }
        },
        dismissButton = { TextButton(onClick = viewModel::closeMovePicker) { Text(stringResource(R.string.action_cancel)) } })
}

/** Daftar folder di penyimpanan perangkat.  Hanya folder, tanpa penjelajahan file maupun masuk ke subfolder. */
private fun LazyListScope.deviceSection(
    device: DeviceBrowse,
    hasAccess: Boolean,
    jobs: Map<String, MirrorJobEntity>,
    onSyncNow: (MirrorJobEntity) -> Unit,
    onToggleSchedule: (File, Boolean) -> Unit
) {
    item(key = "device_path") {
        Text(stringResource(R.string.location_fmt, device.dir.path), style = MaterialTheme.typography.labelSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (!hasAccess) item(key = "device_access") {
        val context = LocalContext.current
        Column {
            Text(stringResource(R.string.need_all_files), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    android.net.Uri.parse("package:${context.packageName}")))
            }, modifier = Modifier.heightIn(min = 48.dp).testTag("grant_all_files")) {
                Text(stringResource(R.string.grant_all_files))
            }
        }
    }
    if (!device.ready && device.error == null) item(key = "device_loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
    device.error?.let { message -> item(key = "device_error") { Text(message, color = MaterialTheme.colorScheme.error) } }
    val folders = device.entries.filter { it.isDirectory }
    if (device.ready && folders.isEmpty()) item(key = "device_empty") { Text(stringResource(R.string.device_empty)) }
    items(folders, key = { it.path }) { folder ->
        val job = jobs[android.net.Uri.fromFile(folder).toString()]
        OutlinedCard {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(folder.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                val scheduled = job?.enabled == true
                IconButton(onClick = { onToggleSchedule(folder, !scheduled) },
                    modifier = Modifier.testTag("folder_schedule_toggle")) {
                    Icon(
                        if (scheduled) Icons.Default.AlarmOff else Icons.Default.Alarm,
                        contentDescription = if (scheduled) stringResource(R.string.disable_schedule_named, folder.name) else stringResource(R.string.enable_schedule_named, folder.name),
                        tint = if (scheduled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { job?.let(onSyncNow) }, enabled = job != null,
                    modifier = Modifier.testTag("folder_sync_now")) {
                    Icon(Icons.Default.Sync, contentDescription = stringResource(R.string.sync_now_named, folder.name))
                }
            }
        }
    }
}

/**
 * Salin URL GitHub berkas/folder di cabang default, misalnya `https://github.com/owner/RuneeSync/tree/main/docs/2026`.
 * Root disalin sebagai URL repo.
 */
private fun copyGithubUrl(context: Context, repo: GithubRepoEntity, path: String, isFolder: Boolean) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val encodedPath = path.split('/').filter { it.isNotEmpty() }.joinToString("/") { Uri.encode(it) }
    val url = when {
        encodedPath.isEmpty() -> "https://github.com/${repo.owner}/${repo.name}"
        isFolder -> "https://github.com/${repo.owner}/${repo.name}/tree/${repo.defaultBranch}/$encodedPath"
        else -> "https://github.com/${repo.owner}/${repo.name}/blob/${repo.defaultBranch}/$encodedPath"
    }
    clipboard.setPrimaryClip(ClipData.newPlainText("URL GitHub", url))
    Toast.makeText(context, context.getString(R.string.path_copied), Toast.LENGTH_SHORT).show()
}

/** Akses semua berkas hanya ada di API 30+. Di bawah itu dianggap tidak ada. */
private fun formatEntryTime(millis: Long): String =
    SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault()).format(Date(millis))

private fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
