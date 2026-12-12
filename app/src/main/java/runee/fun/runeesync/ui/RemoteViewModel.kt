package runee.`fun`.runeesync.ui

import runee.`fun`.runeesync.R

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import runee.`fun`.runeesync.SyncBebasApp
import runee.`fun`.runeesync.data.db.DriveAccountEntity
import runee.`fun`.runeesync.data.db.GithubAccountEntity
import runee.`fun`.runeesync.data.db.GithubRepoEntity
import runee.`fun`.runeesync.data.db.MirrorJobEntity
import runee.`fun`.runeesync.remote.Folder
import runee.`fun`.runeesync.remote.GithubMoves
import runee.`fun`.runeesync.remote.RemoteNames
import runee.`fun`.runeesync.remote.deviceRoot
import runee.`fun`.runeesync.remote.Location
import runee.`fun`.runeesync.remote.MirrorAutoSync
import runee.`fun`.runeesync.remote.PickedFolder
import runee.`fun`.runeesync.remote.RemoteEntry
import runee.`fun`.runeesync.remote.RemoteFiles
import runee.`fun`.runeesync.remote.Source
import runee.`fun`.runeesync.remote.UploadMode
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class FolderUploadQueue(
    val folders: List<PickedFolder> = emptyList(),
    val picking: Boolean = false,
    val error: String? = null,
    val mirror: Boolean = false
)

/** Penjelajah file perangkat. Dimulai dari /storage/emulated/0. */
/** Kartu yang dibuka. [driveEmail] hanya terisi untuk kartu Drive; tujuan auto sync. */
internal data class DeviceTarget(val title: String, val driveEmail: String?)

internal data class DeviceBrowse(
    val dir: File,
    val target: DeviceTarget,
    val entries: List<File> = emptyList(),
    val ready: Boolean = false,
    val error: String? = null
)

internal data class BrowserState(
    val location: Location? = null,
    val entries: List<RemoteEntry> = emptyList(),
    val ready: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val isConnectingDrive: Boolean = false,
    val isAddingGithub: Boolean = false,
    val driveAuthError: String? = null,
    val githubAccountError: String? = null,
    val folderUpload: FolderUploadQueue? = null,
    val snackbarMessage: String? = null,
    val isOnline: Boolean = true,
    val device: DeviceBrowse? = null,
    /** Kunci [RemoteEntry.ref] item yang dipilih. Hanya dipakai di GitHub. */
    val selection: Set<String> = emptySet(),
    val editor: MarkdownEditor? = null,
    val movePicker: MovePicker? = null,
    val preview: ImagePreview? = null
)

/** Pratinjau gambar GitHub. [bitmap] null selama memuat; [error] terisi bila gagal. */
internal data class ImagePreview(
    val location: Location,
    val item: RemoteEntry,
    val bitmap: Bitmap? = null,
    /** Isi SVG base64. Terisi untuk berkas .svg, dirender di WebView. */
    val svgBase64: String? = null,
    val error: String? = null
)

/** Editor .md GitHub. [original] null selama memuat. [item].revision adalah sha blob dasar untuk simpan. */
internal data class MarkdownEditor(
    val location: Location,
    val item: RemoteEntry,
    val original: String? = null,
    val draft: String = "",
    val editing: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null
) {
    val loaded get() = original != null
    val dirty get() = loaded && draft != original
}

/** Pemilih folder tujuan pindah di dalam repo yang sama. [path].ref kosong berarti root repo. */
internal data class MovePicker(
    val path: Location,
    val folders: List<RemoteEntry> = emptyList(),
    val ready: Boolean = false,
    val error: String? = null
)

private const val LIST_CACHE_SIZE = 30

internal class RemoteViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SyncBebasApp
    private val repository = app.repository
    private val driveApi = app.driveApiClient
    private val githubApi = app.githubApiClient
    private val files = RemoteFiles(app)
    private var pickerTarget: Location? = null

    /**
     * Daftar folder yang sudah pernah dimuat, urut paling lama dipakai. Dipakai saat kembali atau membuka
     * folder yang sudah dikunjungi: isi lama tampil dulu, lalu dimuat ulang diam-diam. Dikosongkan setiap ada tulisan ke remote.
     */
    private val listCache = object : LinkedHashMap<Location, List<RemoteEntry>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Location, List<RemoteEntry>>?) = size > LIST_CACHE_SIZE
    }

    val driveAccounts: StateFlow<List<DriveAccountEntity>> = repository.driveAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val githubAccounts: StateFlow<List<GithubAccountEntity>> = repository.githubAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val repos: StateFlow<List<GithubRepoEntity>> = repository.githubRepos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mirrorJobs: StateFlow<List<MirrorJobEntity>> = repository.mirrorJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(BrowserState(isOnline = checkOnline(application)))
    val uiState = _uiState.asStateFlow()

    fun openSource(source: Source) = navigate(Location(source))

    /** Akun yang daftarnya sedang dilipat. Kunci: "drive:<email>" atau "github:<id>". Disimpan di ViewModel agar bertahan saat masuk folder. */
    private val _collapsedAccounts = MutableStateFlow<Set<String>>(emptySet())
    val collapsedAccounts: StateFlow<Set<String>> = _collapsedAccounts.asStateFlow()

    fun toggleAccountCollapsed(key: String) = _collapsedAccounts.update { if (key in it) it - key else it + key }

    fun openDevice(target: DeviceTarget) = loadDevice(deviceRoot(), target)

    fun closeDevice() = _uiState.update { it.copy(device = null) }

    private fun loadDevice(dir: File, target: DeviceTarget) {
        _uiState.update { it.copy(device = DeviceBrowse(dir, target)) }
        viewModelScope.launch {
            val loaded = try {
                DeviceBrowse(dir, target, files.listDevice(dir), ready = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DeviceBrowse(dir, target, error = e.message ?: app.getString(R.string.folder_unreadable))
            }
            _uiState.update { state -> if (state.device?.dir == dir) state.copy(device = loaded) else state }
        }
    }

    /** Mengaktifkan atau menonaktifkan jadwal auto sync satu folder perangkat. Folder baru tidak dijadwalkan otomatis. */
    fun setDeviceSchedule(folder: File, enable: Boolean) {
        val email = _uiState.value.device?.target?.driveEmail ?: return
        val key = MirrorAutoSync.mirrorJobKey(email, "root", Uri.fromFile(folder).toString())
        viewModelScope.launch {
            try {
                if (enable) {
                    files.enableDeviceSchedule(email, folder)
                    showMessage(app.getString(R.string.schedule_enabled, folder.name))
                } else {
                    repository.disableMirrorJob(key)
                    MirrorAutoSync.cancel(app, key)
                    showMessage(app.getString(R.string.schedule_disabled, folder.name))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showMessage(e.message ?: app.getString(R.string.schedule_failed))
            }
        }
    }

    /** Menjalankan satu putaran auto sync folder perangkat sekarang, di luar jadwal 6 jam. */
    fun syncDeviceFolderNow(job: MirrorJobEntity) {
        MirrorAutoSync.runNow(app, job)
        showMessage(app.getString(R.string.sync_started, job.folderName))
    }

    fun openFolder(item: RemoteEntry) {
        val state = _uiState.value
        val current = state.location ?: return
        if (state.ready && item.isFolder && item in state.entries) navigate(current.open(item))
    }

    fun back() {
        val current = _uiState.value.location ?: return
        navigate(if (current.folders.isEmpty()) null else current.copy(folders = current.folders.dropLast(1)))
    }

    /** Kembali ke daftar akun (Drive dan GitHub), langsung dari folder mana pun. */
    fun goHome() = navigate(null)

    /** Muat ulang folder yang sedang dibuka dari server. Dipakai tombol segarkan. */
    fun refreshCurrent() {
        val state = _uiState.value
        val location = state.location ?: return
        if (state.busy || pickerTarget != null || state.editor != null || state.preview != null) return
        listCache.remove(location)
        runBusy(location, refresh = true, navigation = true) { null }
    }

    private fun navigate(location: Location?) {
        if (_uiState.value.busy || pickerTarget != null) return
        val cached = location?.let { listCache[it] }
        _uiState.update {
            it.copy(location = location, entries = cached.orEmpty(), ready = cached != null, error = null,
                selection = emptySet(), editor = null, movePicker = null, preview = null)
        }
        when {
            location == null -> Unit
            cached != null -> reloadQuietly(location)
            else -> runBusy(location, refresh = true, navigation = true) { null }
        }
    }

    /** Muat ulang folder di latar. Tanpa indikator sibuk; bila gagal, isi cache tetap tampil dan user diberi tahu. */
    private fun reloadQuietly(location: Location) {
        viewModelScope.launch {
            try {
                val entries = files.list(location)
                listCache[location] = entries
                _uiState.update { s -> if (s.location == location) s.copy(entries = entries, ready = true, error = null) else s }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showMessage(app.getString(R.string.reload_failed))
            }
        }
    }

    fun preparePicker(): Boolean {
        val state = _uiState.value
        val target = state.location ?: return false
        if (state.busy || !state.ready || !target.writable || pickerTarget != null) return false
        pickerTarget = target
        return true
    }

    fun uploadSelected(uris: List<Uri>) {
        if (_uiState.value.folderUpload != null) return
        val target = pickerTarget ?: return
        pickerTarget = null
        if (uris.isNotEmpty() && target == _uiState.value.location) {
            runBusy(target, refresh = true) { files.uploadFiles(target, uris) }
        }
    }

    fun beginZipUpload(): Boolean {
        val location = _uiState.value.location ?: return false
        if (location.source !is Source.Github || location.folders.isNotEmpty()) return false
        return preparePicker()
    }

    fun uploadZip(uri: Uri?) {
        if (_uiState.value.folderUpload != null) return
        val target = pickerTarget ?: return
        pickerTarget = null
        if (uri != null && target == _uiState.value.location) {
            runBusy(target, refresh = true) { files.uploadZip(target, uri) }
        }
    }

    fun beginFolderUpload(): Boolean {
        if (_uiState.value.location?.source !is Source.Drive) return false
        if (!preparePicker()) return false
        _uiState.update { it.copy(folderUpload = FolderUploadQueue()) }
        return true
    }

    fun beginAddingFolder(): Boolean {
        val queue = _uiState.value.folderUpload ?: return false
        if (queue.picking) return false
        _uiState.update { it.copy(folderUpload = queue.copy(picking = true, error = null)) }
        return true
    }

    fun onFolderPicked(uri: Uri?, error: String? = null) {
        val queue = _uiState.value.folderUpload?.takeIf { it.picking } ?: return
        if (uri == null) {
            _uiState.update { it.copy(folderUpload = queue.copy(picking = false, error = error)) }
            return
        }
        viewModelScope.launch {
            val loaded = try {
                val folder = files.pickFolder(uri)
                when {
                    queue.folders.any { it.tree == uri } -> queue.copy(error = app.getString(R.string.folder_already_picked))
                    queue.folders.any { it.name == folder.name } -> queue.copy(error = app.getString(R.string.folder_name_exists, folder.name))
                    else -> queue.copy(folders = queue.folders + folder, error = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                queue.copy(error = e.message ?: app.getString(R.string.folder_cannot_read))
            }
            _uiState.update { it.copy(folderUpload = loaded.copy(picking = false)) }
        }
    }

    fun removePickedFolder(folder: PickedFolder) {
        val queue = _uiState.value.folderUpload?.takeUnless { it.picking } ?: return
        _uiState.update { it.copy(folderUpload = queue.copy(folders = queue.folders - folder, error = null)) }
    }

    fun setFolderUploadMirror(enabled: Boolean) {
        val queue = _uiState.value.folderUpload?.takeUnless { it.picking } ?: return
        if (enabled && pickerTarget?.source !is Source.Drive) return
        _uiState.update { it.copy(folderUpload = queue.copy(mirror = enabled, error = null)) }
    }

    fun cancelFolderUpload() {
        if (_uiState.value.folderUpload?.picking != false) return
        pickerTarget = null
        _uiState.update { it.copy(folderUpload = null) }
    }

    fun uploadPickedFolders() {
        val queue = _uiState.value.folderUpload?.takeUnless { it.picking || it.folders.isEmpty() } ?: return
        val target = pickerTarget ?: return
        cancelFolderUpload()
        if (target == _uiState.value.location) {
            val mode = if (queue.mirror) UploadMode.MIRROR else UploadMode.ADD
            runBusy(target, refresh = true) {
                files.uploadFolders(target, queue.folders, mode)
            }
        }
    }

    fun createFolder(name: String) = action(refresh = true) { location ->
        files.createFolder(location, name)
        app.getString(R.string.folder_created, name)
    }

    /** Hapus satu item (Drive atau GitHub). */
    fun delete(item: RemoteEntry) = deleteItems(listOf(item))

    fun deleteSelected() = deleteItems(selectedItems())

    private fun deleteItems(items: List<RemoteEntry>) = runOn(items, refresh = true) { location ->
        files.delete(location, items)
        clearSelection()
        if (location.source is Source.Drive) app.getString(R.string.moved_to_trash_drive) else app.getString(R.string.deleted_from_branch)
    }

    fun download(item: RemoteEntry) = action(refresh = false, item = item) { location ->
        summarizeDownload(location, listOf(item))
    }

    /** Unduh seluruh cabang bawaan satu repo GitHub sebagai zip. Dipanggil dari daftar repo, tanpa folder terbuka. */
    fun downloadRepoZip(repo: GithubRepoEntity) {
        if (_uiState.value.busy || _uiState.value.location != null) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val message = try {
                files.downloadRepoZip(repo)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: app.getString(R.string.zip_failed)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
            showMessage(message)
        }
    }

    private suspend fun summarizeDownload(location: Location, items: List<RemoteEntry>): String {
        if (location.source is Source.Github) {
            val item = items.single()
            if (item.isFolder) {
                val result = files.downloadGithubFolder(location, item)
                val parts = StringBuilder(app.getString(R.string.saved_folder, item.name, result.files, result.folder.absolutePath))
                if (result.skipped > 0) parts.append(app.getString(R.string.skipped_items, result.skipped))
                return parts.toString()
            }
            val saved = files.downloadGithubFile(location, item)
            return app.getString(R.string.saved_to, saved.name, saved.parentFile?.absolutePath.orEmpty())
        }
        val batch = files.downloadMany(location, items)
        if (batch.files.isEmpty()) return app.getString(R.string.nothing_to_download)
        val dir = batch.files.first().parentFile?.absolutePath.orEmpty()
        val parts = StringBuilder(app.getString(R.string.saved_items, batch.files.size, dir.toString()))
        if (batch.skipped > 0) parts.append(app.getString(R.string.skipped_items, batch.skipped))
        else parts.append(".")
        return parts.toString()
    }

    fun renameSelected(newName: String) {
        val item = selectedItems().singleOrNull() ?: return
        val name = newName.trim()
        runOn(listOf(item), refresh = true) { location ->
            files.rename(location, item, name)
            clearSelection()
            app.getString(R.string.replaced_with, name)
        }
    }

    // ---------- Pilihan banyak (hanya GitHub) ----------

    fun toggleSelection(item: RemoteEntry) {
        val state = _uiState.value
        if (state.location?.source !is Source.Github || !state.ready || state.busy || item !in state.entries) return
        _uiState.update { s -> s.copy(selection = if (item.ref in s.selection) s.selection - item.ref else s.selection + item.ref) }
    }

    fun clearSelection() = _uiState.update { it.copy(selection = emptySet()) }

    private fun selectedItems(): List<RemoteEntry> = _uiState.value.let { s -> s.entries.filter { it.ref in s.selection } }

    // ---------- Pindah ke folder lain di repo yang sama ----------

    fun openMovePicker() {
        val state = _uiState.value
        val location = state.location ?: return
        if (location.source !is Source.Github || !location.writable || !state.ready || state.busy || state.selection.isEmpty()) return
        val root = Location(location.source)
        _uiState.update { it.copy(movePicker = MovePicker(root)) }
        loadPicker(root)
    }

    fun movePickerEnter(folder: RemoteEntry) {
        val picker = _uiState.value.movePicker?.takeIf { it.ready && folder in it.folders } ?: return
        val next = picker.path.open(folder)
        _uiState.update { it.copy(movePicker = MovePicker(next)) }
        loadPicker(next)
    }

    fun movePickerUp() {
        val picker = _uiState.value.movePicker?.takeIf { it.ready && it.path.folders.isNotEmpty() } ?: return
        val next = picker.path.copy(folders = picker.path.folders.dropLast(1))
        _uiState.update { it.copy(movePicker = MovePicker(next)) }
        loadPicker(next)
    }

    fun movePickerConfirm() {
        val state = _uiState.value
        val location = state.location ?: return
        val picker = state.movePicker?.takeIf { it.ready } ?: return
        val items = selectedItems()
        GithubMoves.invalidTarget(items.map { it.ref }, location.ref, picker.path.ref)?.let { message ->
            _uiState.update { it.copy(movePicker = picker.copy(error = message)) }
            return
        }
        val started = runOn(items, refresh = true) { loc ->
            files.move(loc, items, picker.path.ref)
            clearSelection()
            app.getString(R.string.moved_items, items.size, picker.path.title)
        }
        if (started) _uiState.update { it.copy(movePicker = null) }
    }

    fun closeMovePicker() = _uiState.update { it.copy(movePicker = null) }

    private fun loadPicker(path: Location) {
        viewModelScope.launch {
            try {
                val folders = files.listFolderNames(path)
                _uiState.update { s ->
                    s.movePicker?.takeIf { it.path == path }?.let { s.copy(movePicker = it.copy(folders = folders, ready = true, error = null)) } ?: s
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { s ->
                    s.movePicker?.takeIf { it.path == path }?.let {
                        s.copy(movePicker = it.copy(ready = true, error = e.message ?: app.getString(R.string.folder_cannot_load)))
                    } ?: s
                }
            }
        }
    }

    // ---------- Pratinjau gambar (hanya GitHub) ----------

    fun openImage(item: RemoteEntry) {
        val state = _uiState.value
        val location = state.location ?: return
        if (location.source !is Source.Github || !state.ready || state.busy || pickerTarget != null || state.editor != null || state.preview != null) return
        if (item.kind != RemoteEntry.Kind.FILE || !RemoteNames.previewable(item.name) || item !in state.entries) return
        loadImage(location, item)
    }

    /** Pindah ke gambar sebelum ([delta] -1) atau sesudah ([delta] 1) di folder yang sama. Tanpa putar balik. */
    fun openNeighborImage(delta: Int) {
        val state = _uiState.value
        val location = state.location ?: return
        val current = state.preview?.item ?: return
        if (state.busy || pickerTarget != null || state.editor != null) return
        val images = state.entries.filter { it.kind == RemoteEntry.Kind.FILE && RemoteNames.previewable(it.name) }
        val index = images.indexOfFirst { it.ref == current.ref }
        if (index < 0) return
        val next = images.getOrNull(index + delta) ?: return
        loadImage(location, next)
    }

    private fun loadImage(location: Location, item: RemoteEntry) {
        _uiState.update { it.copy(preview = ImagePreview(location, item)) }
        viewModelScope.launch {
            try {
                if (RemoteNames.svg(item.name)) {
                    val svg = files.readSvgBase64(location, item)
                    _uiState.update { s ->
                        s.preview?.takeIf { it.item.ref == item.ref }?.let { s.copy(preview = it.copy(svgBase64 = svg)) } ?: s
                    }
                } else {
                    val bitmap = files.readImage(location, item)
                    _uiState.update { s ->
                        s.preview?.takeIf { it.item.ref == item.ref }?.let { s.copy(preview = it.copy(bitmap = bitmap)) } ?: s
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { s ->
                    s.preview?.takeIf { it.item.ref == item.ref }?.let {
                        s.copy(preview = it.copy(error = e.message ?: app.getString(R.string.image_cannot_open)))
                    } ?: s
                }
            }
        }
    }

    fun closeImage() = _uiState.update { it.copy(preview = null) }

    // ---------- Editor Markdown (hanya GitHub) ----------

    fun openMarkdown(item: RemoteEntry) {
        val state = _uiState.value
        val location = state.location ?: return
        if (location.source !is Source.Github || !state.ready || state.busy || pickerTarget != null || state.editor != null) return
        if (item.kind != RemoteEntry.Kind.FILE || !RemoteNames.readableText(item.name) || item !in state.entries) return
        _uiState.update { it.copy(editor = MarkdownEditor(location, item)) }
        viewModelScope.launch {
            try {
                val text = files.readMarkdown(location, item)
                _uiState.update { s ->
                    s.editor?.takeIf { it.item.ref == item.ref }?.let { s.copy(editor = it.copy(original = text, draft = text)) } ?: s
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { s ->
                    s.editor?.takeIf { it.item.ref == item.ref }?.let {
                        s.copy(editor = it.copy(error = e.message ?: app.getString(R.string.file_cannot_read)))
                    } ?: s
                }
            }
        }
    }

    fun startMarkdownEdit() = _uiState.update { s ->
        s.editor?.takeIf { it.loaded && !it.saving && RemoteNames.markdown(it.item.name) }?.let { s.copy(editor = it.copy(editing = true, error = null)) } ?: s
    }

    fun updateMarkdownDraft(text: String) = _uiState.update { s ->
        s.editor?.takeIf { it.editing && !it.saving }?.let { s.copy(editor = it.copy(draft = text)) } ?: s
    }

    /** Tombol "Selesai": bila ada perubahan, satu commit dibuat. Tanpa perubahan hanya kembali ke mode baca. */
    fun finishMarkdownEdit() {
        val editor = _uiState.value.editor ?: return
        if (!editor.editing || editor.saving || !editor.loaded || _uiState.value.busy) return
        if (!editor.dirty) {
            _uiState.update { it.copy(editor = editor.copy(editing = false, error = null)) }
            return
        }
        val text = editor.draft
        _uiState.update { it.copy(editor = editor.copy(saving = true, error = null)) }
        viewModelScope.launch {
            try {
                val sha = files.saveMarkdown(editor.location, editor.item, editor.item.revision, text)
                val saved = editor.item.copy(revision = sha)
                listCache.clear()
                _uiState.update { s ->
                    s.copy(
                        entries = s.entries.map { if (it.ref == saved.ref) saved else it },
                        editor = s.editor?.takeIf { it.item.ref == saved.ref }
                            ?.copy(item = saved, original = text, editing = false, saving = false) ?: s.editor,
                        snackbarMessage = app.getString(R.string.saved_github, saved.name)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { s ->
                    s.copy(editor = s.editor?.takeIf { it.item.ref == editor.item.ref }
                        ?.copy(saving = false, error = e.message ?: app.getString(R.string.save_github_failed)) ?: s.editor)
                }
            }
        }
    }

    /** Tombol "Batal" atau kembali saat mode edit: draft dikembalikan ke isi terakhir yang tersimpan. */
    fun discardMarkdownEdit() = _uiState.update { s ->
        s.editor?.takeIf { !it.saving }?.let { s.copy(editor = it.copy(draft = it.original.orEmpty(), editing = false, error = null)) } ?: s
    }

    fun closeMarkdown() {
        if (_uiState.value.editor?.saving == true) return
        _uiState.update { it.copy(editor = null) }
    }

    private fun runOn(items: List<RemoteEntry>, refresh: Boolean, block: suspend (Location) -> String?): Boolean {
        val state = _uiState.value
        val location = state.location ?: return false
        if (!state.ready || state.busy || pickerTarget != null || items.isEmpty() || items.any { it !in state.entries }) return false
        runBusy(location, refresh) { block(location) }
        return true
    }

    private fun action(refresh: Boolean, item: RemoteEntry? = null, block: suspend (Location) -> String) {
        val state = _uiState.value
        val location = state.location ?: return
        if (!state.ready || pickerTarget != null || (item != null && item !in state.entries)) return
        runBusy(location, refresh) { block(location) }
    }

    private fun runBusy(location: Location, refresh: Boolean, navigation: Boolean = false, work: suspend () -> String?) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                try {
                    work()?.let(::showMessage)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showMessage(e.message ?: app.getString(R.string.remote_op_failed))
                }
                if (refresh) {
                    // Tulisan bisa mengubah folder mana pun di repo ini, jadi semua cache dibuang. Navigasi tidak menulis.
                    if (!navigation) listCache.clear()
                    try {
                        val entries = files.list(location)
                        listCache[location] = entries
                        _uiState.update { it.copy(entries = entries, ready = true, error = null) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.update { it.copy(entries = emptyList(), ready = false,
                            error = e.message ?: app.getString(R.string.folder_cannot_load)) }
                    }
                }
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    fun refreshNetworkStatus() {
        _uiState.update { it.copy(isOnline = checkOnline(app)) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    // ---------- Google Drive ----------

    fun onDriveConnectingStarted() {
        _uiState.update { it.copy(isConnectingDrive = true, driveAuthError = null) }
    }

    /** Dipanggil saat user menutup pemilih akun tanpa memilih. Tombol kembali aktif. */
    fun onDriveConnectingCancelled() {
        _uiState.update { it.copy(isConnectingDrive = false) }
    }

    fun onDriveAuthError(message: String) {
        _uiState.update { it.copy(isConnectingDrive = false, driveAuthError = message) }
    }

    fun onDriveAccessTokenReceived(accessToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isConnectingDrive = true, driveAuthError = null) }
            try {
                val info = driveApi.fetchUserInfo(accessToken)
                repository.addOrUpdateDriveAccount(info.email, info.displayName, accessToken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(driveAuthError = e.localizedMessage ?: app.getString(R.string.drive_account_read_failed))
                }
            } finally {
                _uiState.update { it.copy(isConnectingDrive = false) }
            }
        }
    }

    fun removeDriveAccount(email: String) {
        viewModelScope.launch {
            repository.removeDriveAccount(email)
            closeDevice()
            _uiState.update { it.copy(snackbarMessage = app.getString(R.string.account_disconnected, email)) }
        }
    }

    fun addGithubAccount(pat: String, onSuccess: () -> Unit) {
        if (_uiState.value.isAddingGithub) return
        viewModelScope.launch {
            val token = pat.trim()
            if (token.isEmpty()) {
                _uiState.update { it.copy(githubAccountError = app.getString(R.string.pat_required)) }
                return@launch
            }
            _uiState.update { it.copy(isAddingGithub = true, githubAccountError = null) }
            try {
                val user = githubApi.getAuthenticatedUser(token)
                val summaries = githubApi.listRepositories(token)
                val accountId = repository.addGithubAccount(
                    label = user.name.trim().ifBlank { user.login },
                    username = user.login,
                    avatarUrl = user.avatarUrl,
                    pat = token
                )
                repository.replaceGithubRepos(accountId, summaries.map { it.toEntity(accountId) })
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(githubAccountError = e.localizedMessage ?: app.getString(R.string.pat_verify_failed))
                }
            } finally {
                _uiState.update { it.copy(isAddingGithub = false) }
            }
        }
    }

    fun refreshGithubRepos(account: GithubAccountEntity) {
        viewModelScope.launch {
            try {
                val pat = repository.getGithubPat(account.id) ?: error(app.getString(R.string.pat_missing))
                val summaries = githubApi.listRepositories(pat)
                repository.replaceGithubRepos(account.id, summaries.map { it.toEntity(account.id) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = app.getString(R.string.load_repo_failed, e.message ?: app.getString(R.string.unknown))) }
            }
        }
    }

    fun deleteGithubAccount(account: GithubAccountEntity) {
        viewModelScope.launch {
            repository.deleteGithubAccount(account.id)
        }
    }

    private fun runee.`fun`.runeesync.github.GithubRepoSummary.toEntity(accountId: Long) =
        GithubRepoEntity(
            fullName = fullName,
            accountId = accountId,
            owner = owner,
            name = name,
            defaultBranch = defaultBranch,
            isPrivate = isPrivate,
            archived = archived,
            localPath = "",
            pushedAt = pushedAt
        )

    private fun checkOnline(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

}
