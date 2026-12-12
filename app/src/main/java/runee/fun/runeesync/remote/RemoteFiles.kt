package runee.`fun`.runeesync.remote

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import runee.`fun`.runeesync.SyncBebasApp
import runee.`fun`.runeesync.data.db.GithubRepoEntity
import runee.`fun`.runeesync.data.db.MirrorJobEntity
import runee.`fun`.runeesync.drive.DriveMimeTypes
import runee.`fun`.runeesync.github.GithubEmptyRepositoryException
import runee.`fun`.runeesync.github.GithubTreeChange
import runee.`fun`.runeesync.github.GithubTreeEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/** Nama folder induk di root Google Drive untuk hasil auto sync. */
internal const val DRIVE_ROOT_NAME = "documents"

/** Nama folder perangkat default: /storage/emulated/0/documents. Satu-satunya folder yang bisa dijelajahi dari kartu Drive. */
internal const val DEVICE_FOLDER_NAME = "documents"

/** Folder unduhan di penyimpanan perangkat: /storage/emulated/0/Documents. Unduhan GitHub dan Drive disimpan di bawahnya. */
internal const val DOWNLOAD_FOLDER_NAME = "Documents"

internal fun documentsRoot(): File = File(Environment.getExternalStorageDirectory(), DOWNLOAD_FOLDER_NAME)

/** Folder perangkat default untuk dijelajahi dan dijadwalkan untuk auto sync. */
internal fun deviceRoot(): File = File(Environment.getExternalStorageDirectory(), DEVICE_FOLDER_NAME)

internal sealed interface Source {
    val title: String
    data class Drive(val email: String) : Source { override val title = email }
    data class Github(val repo: GithubRepoEntity) : Source { override val title = repo.fullName }
}

internal data class Folder(val name: String, val ref: String)
internal data class Location(val source: Source, val folders: List<Folder> = emptyList()) {
    val ref: String get() = folders.lastOrNull()?.ref ?: if (source is Source.Drive) "root" else ""
    val title: String get() = folders.lastOrNull()?.name ?: source.title
    val writable: Boolean get() = (source as? Source.Github)?.repo?.archived != true
    fun open(item: RemoteEntry) = copy(folders = folders + Folder(item.name, item.ref))
}

internal data class RemoteEntry(
    val name: String,
    val ref: String,
    val revision: String,
    val kind: Kind,
    val mime: String = "",
    /** Waktu terakhir berubah (Drive: modifiedTime; GitHub: commit terakhir yang menyentuh jalur). Null bila tidak diketahui. */
    val modifiedMillis: Long? = null
) {
    enum class Kind { FOLDER, FILE, LINK, UNSUPPORTED }
    val isFolder get() = kind == Kind.FOLDER
    val downloadable get() = kind == Kind.FILE || isFolder
}


internal data class DownloadBatch(val files: List<File>, val skipped: Int)

internal data class GithubFolderDownload(val folder: File, val files: Int, val skipped: Int)

internal enum class UploadMode { ADD, MIRROR }

/** Auto sync berhenti karena folder perangkat tidak bisa dipakai lagi. Job dinonaktifkan. */
internal class MirrorStoppedException(message: String) : Exception(message)

internal class RemoteFiles(private val app: SyncBebasApp) {
    private val github = app.githubApiClient
    private val drive = app.driveApiClient

    /**
     * Cabang yang baru ditulis: kunci repo/cabang -> (head sebelum tulis, head sesudah tulis).
     * GitHub bisa membalas ref lama sesaat setelah PATCH ref, jadi pembacaan berikutnya diulang sampai head berubah.
     */
    private val pendingHeads = ConcurrentHashMap<String, Pair<String, String>>()

    suspend fun list(location: Location): List<RemoteEntry> = when (val source = location.source) {
        is Source.Drive -> driveEntries(app.resolveDriveToken(source.email), location.ref)
        is Source.Github -> {
            val git = git(source)
            val folder = git.folder(location)
            // Semua berkas dan folder ditampilkan. Item tersembunyi (nama berawalan titik) disaring di bawah.
            val visible = folder.entries.map { it.remote(location.ref) }
            val dates = git.lastCommitMillis(visible.map { it.ref })
            visible.map { it.copy(modifiedMillis = dates[it.ref]) }
        }
    }.filter { RemoteNames.visible(it.name) }
        .sortedWith(compareByDescending<RemoteEntry> { it.isFolder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    suspend fun createFolder(location: Location, name: String) {
        require(location.writable && RemoteNames.validNewName(name)) { "Nama folder tidak valid atau tersembunyi." }
        when (val source = location.source) {
            is Source.Drive -> {
                val token = app.resolveDriveToken(source.email)
                requireAvailable(driveEntries(token, location.ref).map { it.name }, listOf(name))
                drive.createFolder(token, location.ref, name)
            }
            is Source.Github -> with(git(source)) {
                val snapshot = folder(location)
                requireAvailable(snapshot.entries.map { it.name }, listOf(name))
                val path = childPath(childPath(location.ref, name), RemoteNames.EMPTY_FOLDER_MARKER)
                val message = "repo: Buat folder $name"
                if (snapshot.head == null) {
                    github.createInitialFile(token, repo.owner, repo.name, path, message, null)
                } else {
                    val sha = github.createEmptyBlob(token, repo.owner, repo.name)
                    commit(snapshot, listOf(GithubTreeChange(path, sha)), message)
                }
            }
        }
    }

    private val picker = UploadPicker(app.contentResolver)

    suspend fun pickFolder(uri: Uri): PickedFolder = withContext(Dispatchers.IO) {
        // Simpan izin baca agar auto sync bisa membaca folder ini setelah aplikasi ditutup.
        runCatching { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        picker.folder(uri)
    }

    /** Menyimpan satu job per folder dan menjadwalkannya. Izin folder perangkat harus sudah tersimpan. */
    suspend fun enableMirrorAuto(location: Location, folders: List<PickedFolder>, hours: Int) = withContext(Dispatchers.IO) {
        val source = location.source as? Source.Drive ?: error("Auto sync hanya untuk Google Drive.")
        val persisted = persistedTrees()
        // Memastikan folder documents di Drive ada (dibuat jika belum) dan token akun masih berlaku.
        ensureDriveRootFolder(app.resolveDriveToken(source.email))
        val base = deviceRoot().canonicalPath + File.separator
        for (folder in folders) {
            check(folder.tree.isDeviceFile() && allFilesGranted() || folder.tree in persisted) { "Izin akses folder ${folder.name} tidak tersimpan. Auto sync tidak diaktifkan." }
            check(!folder.tree.isDeviceFile() || File(folder.tree.path.orEmpty()).canonicalPath.startsWith(base)) {
                "Folder ${folder.name} harus ada di dalam ${deviceRoot().path}."
            }
            val job = MirrorJobEntity(
                jobKey = MirrorAutoSync.mirrorJobKey(source.email, "root", folder.tree.toString()),
                email = source.email,
                parentRef = "root",
                parentTitle = DRIVE_ROOT_NAME,
                folderName = folder.name,
                treeUri = folder.tree.toString(),
                intervalHours = hours,
                enabled = true
            )
            app.repository.saveMirrorJob(job)
            MirrorAutoSync.schedule(app, job)
        }
    }

    /** Mengaktifkan jadwal auto sync untuk satu folder perangkat. Hanya dipanggil dari tombol jadwal di UI, tidak otomatis. */
    suspend fun enableDeviceSchedule(email: String, folder: File) {
        enableMirrorAuto(
            Location(Source.Drive(email)),
            listOf(PickedFolder(Uri.fromFile(folder), folder.name)),
            MirrorAutoSync.DEVICE_INTERVAL_HOURS,
        )
    }

    /** Dipanggil worker. Melempar MirrorStoppedException jika folder perangkat tidak bisa dipakai lagi. */
    suspend fun autoMirror(job: MirrorJobEntity): String = withContext(Dispatchers.IO) {
        val uri = Uri.parse(job.treeUri)
        if (uri.isDeviceFile()) {
            if (!allFilesGranted()) throw MirrorStoppedException("izin Akses semua file sudah dicabut.")
        } else if (uri !in persistedTrees()) throw MirrorStoppedException("izin akses folder perangkat sudah dicabut.")
        val folder = try {
            picker.folder(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw MirrorStoppedException("folder perangkat tidak bisa dibaca (${e.message ?: "tidak diketahui"}).")
        }
        if (folder.name != job.folderName) {
            throw MirrorStoppedException("nama folder perangkat berubah dari ${job.folderName} menjadi ${folder.name}.")
        }
        val driveRootId = ensureDriveRootFolder(app.resolveDriveToken(job.email))
        val location = Location(Source.Drive(job.email), listOf(Folder(DRIVE_ROOT_NAME, driveRootId)))
        val roots = listOf(UploadDocument(folder.name, picker.rootUri(uri), isFolder = true))
        upload(location, scanUploadTrees(roots, picker::children), UploadMode.MIRROR)
    }

    /** Isi satu folder perangkat untuk penjelajahan. Butuh izin Akses semua file. */
    suspend fun listDevice(dir: File): List<File> = withContext(Dispatchers.IO) {
        check(allFilesGranted()) { "Izin Akses semua file belum aktif." }
        if (dir == deviceRoot()) dir.mkdirs()
        check(dir.isDirectory) { "Folder ${dir.path} tidak bisa dibaca." }
        (dir.listFiles() ?: emptyArray())
            .filter { RemoteNames.visible(it.name) }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    /** Id folder "documents" di root Google Drive. Dibuat otomatis jika belum ada. */
    private suspend fun ensureDriveRootFolder(token: String): String {
        val existing = drive.listChildren(token, "root").firstOrNull { it.name == DRIVE_ROOT_NAME && it.mimeType == DriveMimeTypes.FOLDER }
        return existing?.id ?: drive.createFolder(token, "root", DRIVE_ROOT_NAME).id
    }

    private fun persistedTrees(): Set<Uri> =
        app.contentResolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri }.toSet()

    suspend fun uploadFiles(location: Location, uris: List<Uri>): String = withContext(Dispatchers.IO) {
        upload(location, scanUploadTrees(uris.distinct().map(picker::file), picker::children), UploadMode.ADD)
    }

    suspend fun uploadFolders(location: Location, folders: List<PickedFolder>, mode: UploadMode): String = withContext(Dispatchers.IO) {
        val roots = folders.map { picker.folder(it.tree) }.map {
            UploadDocument(it.name, picker.rootUri(it.tree), isFolder = true)
        }
        upload(location, scanUploadTrees(roots, picker::children), mode)
    }

    /** Ekstrak zip langsung dari stream ke cache, lalu unggah isinya ke GitHub dengan struktur folder asli. */
    suspend fun uploadZip(location: Location, uri: Uri): String = withContext(Dispatchers.IO) {
        check(location.source is Source.Github) { "Unggah ZIP hanya untuk GitHub." }
        check(location.folders.isEmpty()) { "Unggah ZIP hanya bisa di root repo." }
        val dir = File(app.cacheDir, "runeesync-zip-${UUID.randomUUID()}")
        try {
            val skipped = checkNotNull(app.contentResolver.openInputStream(uri)) { "ZIP tidak bisa dibaca." }
                .use { extractZipSafely(it, dir) }
            val roots = dir.listFiles().orEmpty().map { UploadDocument(it.name, Uri.fromFile(it), it.isDirectory) }
            require(roots.isNotEmpty()) { "ZIP tidak berisi file yang bisa diunggah." }
            val tree = scanUploadTrees(roots, picker::children, allowHidden = true)
            upload(location, UploadTree(tree.items, tree.skipped + skipped), UploadMode.ADD, ownedFiles = true)
        } finally {
            dir.deleteRecursively()
        }
    }

    /**
     * [ownedFiles]: berkas sudah berada di folder sementara milik aplikasi (hasil ekstrak zip), sehingga
     * tidak perlu disalin lagi. Ukurannya cukup dicek dengan [File.length].
     */
    private suspend fun upload(location: Location, tree: UploadTree<Uri>, mode: UploadMode, ownedFiles: Boolean = false): String {
        check(location.writable && tree.items.isNotEmpty())
        check(mode == UploadMode.ADD || location.source is Source.Drive) { "Mode mirror hanya untuk Google Drive." }
        val scratch = mutableListOf<File>()
        try {
            // Validate all names and stage all selected files before changing the remote.
            val limit = if (location.source is Source.Github) GithubUploadLimit else Long.MAX_VALUE
            val staged = tree.items.mapUploadFiles { item ->
                coroutineContext.ensureActive()
                val (name, uri) = item
                if (ownedFiles) {
                    val file = File(checkNotNull(uri.path) { "$name tidak bisa dibaca." })
                    check(file.length() <= limit) { "$name melebihi batas unggah GitHub (45 MiB)." }
                    return@mapUploadFiles file
                }
                val temp = File.createTempFile("runeesync-upload-", ".tmp", app.cacheDir).also { scratch += it }
                checkNotNull(app.contentResolver.openInputStream(uri)) { "File $name tidak bisa dibaca." }.use { input ->
                    temp.outputStream().use { out ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var count = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            count += n
                            check(count <= limit) { "$name melebihi batas unggah GitHub (45 MiB)." }
                            out.write(buffer, 0, n)
                        }
                    }
                }
                temp
            }
            if (mode == UploadMode.MIRROR) {
                val source = location.source as? Source.Drive ?: error("Mode mirror hanya untuk Google Drive.")
                val summary = mirrorToDrive(location, source, staged)
                return summary + if (tree.skipped > 0) " ${tree.skipped} item tersembunyi dilewati." else ""
            }
            when (val source = location.source) {
                is Source.Drive -> uploadToDrive(location, source, staged)
                is Source.Github -> uploadToGithub(location, source, staged)
            }
            val folderCount = staged.count { it is UploadItem.Folder }
            val fileCount = staged.fileCount()
            val message = if (folderCount == 0) "$fileCount file terunggah."
                else "$folderCount folder terunggah ($fileCount file)."
            return message + if (tree.skipped > 0) " ${tree.skipped} item tersembunyi dilewati." else ""
        } finally {
            scratch.forEach { it.delete() }
        }
    }

    private class MirrorStats {
        var uploaded = 0
        var unchanged = 0
        var trashed = 0
        var foldersCreated = 0
    }

    /**
     * Membuat subfolder Drive dengan nama sama dengan folder perangkat menjadi salinan persis.
     * Berkas sama (MD5 cocok) dibiarkan. Berkas beda diganti. Item Drive yang tidak ada di perangkat
     * dipindah ke Sampah. Hanya isi subfolder itu yang disentuh, folder lain di lokasi aktif tidak.
     */
    private suspend fun mirrorToDrive(location: Location, source: Source.Drive, roots: List<UploadItem<File>>): String {
        val token = app.resolveDriveToken(source.email)
        val stats = MirrorStats()
        for (root in roots) {
            coroutineContext.ensureActive()
            val folder = root as? UploadItem.Folder ?: error("Mirror hanya menerima folder.")
            val same = drive.listChildren(token, location.ref).filter { it.name == folder.name }
            val existing = same.firstOrNull { it.mimeType == DriveMimeTypes.FOLDER }
            val id = existing?.id ?: drive.createFolder(token, location.ref, folder.name).id.also { stats.foldersCreated++ }
            same.filter { it.id != id }.forEach { drive.trashFile(token, it.id); stats.trashed++ }
            mirrorChildren(token, id, folder.children, stats)
        }
        return "Mirror selesai: ${stats.uploaded} file diunggah, ${stats.unchanged} tidak berubah, " +
            "${stats.trashed} item dipindah ke Sampah, ${stats.foldersCreated} folder dibuat."
    }

    private suspend fun mirrorChildren(token: String, parent: String, local: List<UploadItem<File>>, stats: MirrorStats) {
        val remote = drive.listChildren(token, parent).filter { RemoteNames.visible(it.name) }
        for (item in local) {
            coroutineContext.ensureActive()
            val same = remote.filter { it.name == item.name }
            when (item) {
                is UploadItem.File -> {
                    val unchanged = same.singleOrNull()?.takeIf {
                        it.mimeType != DriveMimeTypes.FOLDER && it.md5Checksum != null &&
                            it.md5Checksum.equals(md5Hex(item.content), ignoreCase = true)
                    }
                    if (unchanged != null) {
                        stats.unchanged++
                    } else {
                        same.forEach { drive.trashFile(token, it.id); stats.trashed++ }
                        drive.uploadFile(token, parent, item.name, item.content)
                        stats.uploaded++
                    }
                }
                is UploadItem.Folder -> {
                    val existing = same.firstOrNull { it.mimeType == DriveMimeTypes.FOLDER }
                    val id = existing?.id ?: drive.createFolder(token, parent, item.name).id.also { stats.foldersCreated++ }
                    same.filter { it.id != id }.forEach { drive.trashFile(token, it.id); stats.trashed++ }
                    mirrorChildren(token, id, item.children, stats)
                }
            }
        }
        val localNames = local.map { it.name }.toSet()
        for (extra in remote.filter { it.name !in localNames }) {
            coroutineContext.ensureActive()
            drive.trashFile(token, extra.id)
            stats.trashed++
        }
    }

    private fun md5Hex(file: File): String {
        val digest = java.security.MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun uploadToDrive(location: Location, source: Source.Drive, items: List<UploadItem<File>>) {
        val token = app.resolveDriveToken(source.email)
        requireAvailable(driveEntries(token, location.ref).map { it.name }, items.map { it.name })
        var foldersCreated = 0
        var filesUploaded = 0
        suspend fun uploadItems(parent: String, entries: List<UploadItem<File>>) {
            for (item in entries) {
                coroutineContext.ensureActive()
                when (item) {
                    is UploadItem.File -> {
                        drive.uploadFile(token, parent, item.name, item.content)
                        filesUploaded++
                    }
                    is UploadItem.Folder -> {
                        val id = drive.createFolder(token, parent, item.name)
                        foldersCreated++
                        uploadItems(id.id, item.children)
                    }
                }
            }
        }
        try {
            uploadItems(location.ref, items)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            if (foldersCreated == 0 && filesUploaded == 0) throw e
            error("Unggah belum selesai: $foldersCreated folder dibuat, $filesUploaded file terunggah. ${e.message.orEmpty()}")
        }
    }

    private suspend fun uploadToGithub(location: Location, source: Source.Github, items: List<UploadItem<File>>) {
        with(git(source)) {
            var snapshot = folder(location)
            requireAvailable(snapshot.entries.map { it.name }, items.map { it.name })
            val leaves = items.gitUploadFiles()
            var initialized = false
            try {
                val remaining = if (snapshot.head == null) {
                    val first = leaves.first()
                    val initialHead = github.createInitialFile(token, repo.owner, repo.name, first.path,
                        "repo: Tambahkan item pertama", first.content)
                    initialized = true
                    if (leaves.size == 1) return
                    snapshot = folder(location)
                    check(snapshot.head == initialHead) { changed }
                    leaves.drop(1)
                } else leaves
                val changes = remaining.map { (path, file) ->
                    coroutineContext.ensureActive()
                    val sha = if (file == null) github.createEmptyBlob(token, repo.owner, repo.name)
                        else github.createBlobFromFile(token, repo.owner, repo.name, file)
                    GithubTreeChange(childPath(location.ref, path), sha)
                }
                commit(snapshot, changes, "repo: Unggah ${items.size} item")
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                if (!initialized) throw e
                error("Unggah belum selesai. Item pertama sudah disimpan di repo. ${e.message.orEmpty()}")
            }
        }
    }

    /** Hapus satu atau lebih item. GitHub: satu commit. Drive: tiap item dipindah ke Sampah. */
    suspend fun delete(location: Location, items: List<RemoteEntry>) {
        check(location.writable && items.isNotEmpty() && items.all { RemoteNames.visible(it.name) })
        when (val source = location.source) {
            is Source.Drive -> {
                val token = app.resolveDriveToken(source.email)
                val current = driveEntries(token, location.ref)
                check(items.all { it in current }) { changed }
                items.forEach { drive.trashFile(token, it.ref) }
            }
            is Source.Github -> with(git(source)) {
                val snapshot = folder(location)
                val entries = items.map { item -> item to (snapshot.entries.firstOrNull { it.sameAs(location.ref, item) } ?: error(changed)) }
                val changes = entries.map { (item, entry) -> GithubTreeChange(item.ref, null, entry.mode, entry.type) }.toMutableList()
                val removed = items.map { it.name }.toSet()
                if (GithubMoves.needsKeep(location.ref, snapshot.entries.map { it.name }.filterNot { it in removed })) {
                    changes += keepChange(location.ref)
                }
                val message = if (items.size == 1) "repo: Hapus ${items[0].name}" else "repo: Hapus ${items.size} item"
                commit(snapshot, changes, message)
            }
        }
    }

    /** Ganti nama satu item di GitHub dalam satu commit. Hanya GitHub. */
    suspend fun rename(location: Location, item: RemoteEntry, newName: String) {
        val source = location.source as? Source.Github ?: error("Ganti nama hanya untuk GitHub.")
        check(location.writable && RemoteNames.visible(item.name) && newName != item.name && RemoteNames.validNewName(newName)) {
            "Nama baru tidak valid atau tersembunyi."
        }
        with(git(source)) {
            val snapshot = folder(location)
            val entry = snapshot.entries.firstOrNull { it.sameAs(location.ref, item) } ?: error(changed)
            requireAvailable(snapshot.entries.map { it.name }, listOf(newName))
            val changes = listOf(
                GithubTreeChange(item.ref, null, entry.mode, entry.type),
                GithubTreeChange(childPath(location.ref, newName), entry.sha, entry.mode, entry.type)
            )
            commit(snapshot, changes, "repo: Ganti nama ${item.name} ke $newName")
        }
    }

    /** Pindahkan item dalam repo yang sama ke folder [targetRef] (path dari root repo) dalam satu commit. Hanya GitHub. */
    suspend fun move(location: Location, items: List<RemoteEntry>, targetRef: String) {
        val source = location.source as? Source.Github ?: error("Pindah hanya untuk GitHub.")
        check(location.writable && items.isNotEmpty() && items.all { RemoteNames.visible(it.name) })
        GithubMoves.invalidTarget(items.map { it.ref }, location.ref, targetRef)?.let { error(it) }
        with(git(source)) {
            val snapshot = folder(location)
            val root = checkNotNull(snapshot.root) { changed }
            val entries = items.map { item -> item to (snapshot.entries.firstOrNull { it.sameAs(location.ref, item) } ?: error(changed)) }
            requireAvailable(entriesAt(root, targetRef).map { it.name }, items.map { it.name })
            val changes = mutableListOf<GithubTreeChange>()
            for ((item, entry) in entries) {
                changes += GithubTreeChange(item.ref, null, entry.mode, entry.type)
                changes += GithubTreeChange(childPath(targetRef, item.name), entry.sha, entry.mode, entry.type)
            }
            val moved = items.map { it.name }.toSet()
            if (GithubMoves.needsKeep(location.ref, snapshot.entries.map { it.name }.filterNot { it in moved })) {
                changes += keepChange(location.ref)
            }
            commit(snapshot, changes, "repo: Pindah ${items.size} item")
        }
    }

    /** Folder anak langsung di [location] untuk pemilih tujuan pindah. Semua folder tampil, tanpa filter berkas. Hanya GitHub. */
    suspend fun listFolderNames(location: Location): List<RemoteEntry> {
        val source = location.source as? Source.Github ?: error("Pemilih folder hanya untuk GitHub.")
        return with(git(source)) {
            folder(location).entries
                .filter { it.type == "tree" && RemoteNames.visible(it.name) }
                .map { it.remote(location.ref) }
                .sortedBy { it.name.lowercase() }
        }
    }

    /** Teks berkas .md dari GitHub. Revisi berkas = sha blob yang dibaca. */
    suspend fun readMarkdown(location: Location, item: RemoteEntry): String {
        val source = location.source as? Source.Github ?: error("Editor hanya untuk GitHub.")
        check(item.kind == RemoteEntry.Kind.FILE && RemoteNames.readableText(item.name))
        return with(git(source)) { github.getBlobText(token, repo.owner, repo.name, item.revision) }
    }

    /** Isi gambar GitHub untuk pratinjau. Dibatasi [ImageDecoder.MAX_BYTES]. Revisi berkas = sha blob. */
    suspend fun readImage(location: Location, item: RemoteEntry): android.graphics.Bitmap = withContext(Dispatchers.IO) {
        val source = location.source as? Source.Github ?: error("Pratinjau gambar hanya untuk GitHub.")
        check(item.kind == RemoteEntry.Kind.FILE && RemoteNames.previewable(item.name))
        val bytes = with(git(source)) { github.getBlobBytes(token, repo.owner, repo.name, item.revision, ImageDecoder.MAX_BYTES) }
        ImageDecoder.decode(bytes)
    }

    /** Isi SVG GitHub untuk pratinjau, dikodekan base64 agar bisa dimuat sebagai data URI di WebView. Dibatasi [ImageDecoder.MAX_BYTES]. */
    suspend fun readSvgBase64(location: Location, item: RemoteEntry): String = withContext(Dispatchers.IO) {
        val source = location.source as? Source.Github ?: error("Pratinjau gambar hanya untuk GitHub.")
        check(item.kind == RemoteEntry.Kind.FILE && RemoteNames.svg(item.name))
        val bytes = with(git(source)) { github.getBlobBytes(token, repo.owner, repo.name, item.revision, ImageDecoder.MAX_BYTES) }
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    }

    /**
     * Unduh satu berkas GitHub ke /storage/emulated/0/Documents/github/<owner>_<repo>/. Isi diambil dari blob [RemoteEntry.revision],
     * jadi berkas yang berubah di remote tidak tertukar diam-diam. Nama bentrok diberi akhiran angka.
     */
    suspend fun downloadGithubFile(location: Location, item: RemoteEntry): File = withContext(Dispatchers.IO) {
        val source = location.source as? Source.Github ?: error("Unduh ini hanya untuk GitHub.")
        check(item.kind == RemoteEntry.Kind.FILE && RemoteNames.visible(item.name)) { "Item ini tidak bisa diunduh." }
        val root = File(documentsRoot(), "github")
        check(root.isDirectory || root.mkdirs()) { "Tidak dapat membuat ${root.absolutePath}." }
        val repoDir = RemoteNames.safeChild(root, RemoteNames.localName("${source.repo.owner}_${source.repo.name}"))
        check(repoDir.isDirectory || repoDir.mkdirs()) { "Tidak dapat membuat ${repoDir.absolutePath}." }
        val stage = RemoteNames.safeChild(repoDir, ".runeesync-${UUID.randomUUID()}")
        try {
            with(git(source)) {
                github.openBlobRaw(token, repo.owner, repo.name, item.revision) { input ->
                    stage.outputStream().buffered().use { out -> input.copyTo(out) }
                }
            }
            val target = RemoteNames.unusedChild(repoDir, item.name, folder = false)
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                java.nio.file.Files.move(stage.toPath(), target.toPath())
            } else {
                // Reserve the name first so the rename can never overwrite an existing download.
                check(target.createNewFile()) { "Tidak dapat menyimpan unduhan." }
                if (!stage.renameTo(target)) {
                    target.delete()
                    error("Tidak dapat menyimpan unduhan.")
                }
            }
            target
        } finally {
            stage.delete()
        }
    }

    /**
     * Unduh satu folder GitHub beserta isinya (rekursif) ke /storage/emulated/0/Documents/github/<owner>_<repo>/<folder>/.
     * Item tersembunyi dilewati. Symlink dan submodule tidak bisa diunduh dan dihitung sebagai dilewati.
     * Bila gagal di tengah jalan, folder yang sudah setengah jadi dihapus.
     */
    suspend fun downloadGithubFolder(location: Location, item: RemoteEntry): GithubFolderDownload = withContext(Dispatchers.IO) {
        val source = location.source as? Source.Github ?: error("Unduh ini hanya untuk GitHub.")
        check(item.isFolder && RemoteNames.visible(item.name)) { "Folder ini tidak bisa diunduh." }
        val root = File(documentsRoot(), "github")
        check(root.isDirectory || root.mkdirs()) { "Tidak dapat membuat ${root.absolutePath}." }
        val repoDir = RemoteNames.safeChild(root, RemoteNames.localName("${source.repo.owner}_${source.repo.name}"))
        check(repoDir.isDirectory || repoDir.mkdirs()) { "Tidak dapat membuat ${repoDir.absolutePath}." }
        val target = RemoteNames.unusedChild(repoDir, item.name, folder = true)
        check(target.mkdir()) { "Tidak dapat membuat ${target.absolutePath}." }
        try {
            val (copied, skipped) = with(git(source)) { copyGithubTree(item.revision, target) }
            GithubFolderDownload(target, copied, skipped)
        } catch (e: Throwable) {
            target.deleteRecursively()
            throw e
        }
    }

    /** Salin isi pohon [treeSha] ke [dir]. Mengembalikan (jumlah berkas tersalin, jumlah item dilewati). */
    private suspend fun Git.copyGithubTree(treeSha: String, dir: File): Pair<Int, Int> {
        var copied = 0
        var skipped = 0
        for (entry in tree(treeSha)) {
            coroutineContext.ensureActive()
            if (!RemoteNames.visible(entry.name)) continue
            when {
                entry.type == "tree" -> {
                    val sub = RemoteNames.unusedChild(dir, entry.name, folder = true)
                    check(sub.mkdir()) { "Tidak dapat membuat ${sub.absolutePath}." }
                    val (c, s) = copyGithubTree(entry.sha, sub)
                    copied += c
                    skipped += s
                }
                entry.mode == "100644" || entry.mode == "100755" -> {
                    val file = RemoteNames.unusedChild(dir, entry.name, folder = false)
                    github.openBlobRaw(token, repo.owner, repo.name, entry.sha) { input ->
                        file.outputStream().buffered().use { out -> input.copyTo(out) }
                    }
                    copied++
                }
                else -> skipped++
            }
        }
        return copied to skipped
    }

    /**
     * Simpan teks .md dalam satu commit. Gagal bila berkas sudah berubah sejak [baseSha] dibaca.
     * Mengembalikan sha blob baru, yang menjadi revisi berikutnya.
     */
    suspend fun saveMarkdown(location: Location, item: RemoteEntry, baseSha: String, text: String): String {
        val source = location.source as? Source.Github ?: error("Editor hanya untuk GitHub.")
        check(location.writable && item.kind == RemoteEntry.Kind.FILE && RemoteNames.markdown(item.name))
        return with(git(source)) {
            val snapshot = folder(location)
            val entry = snapshot.entries.firstOrNull { it.name == item.name && it.type == "blob" } ?: error(changed)
            check(entry.sha == baseSha) { changed }
            val sha = github.createTextBlob(token, repo.owner, repo.name, text)
            commit(snapshot, listOf(GithubTreeChange(item.ref, sha, entry.mode, entry.type)), "repo: Ubah ${item.name}")
            sha
        }
    }

    /**
     * Unduh beberapa item Google Drive. Folder tetap berupa folder di Documents/google drive/<email>/.
     * Unduhan GitHub hanya lewat [downloadRepoZip].
     */
    suspend fun downloadMany(location: Location, items: List<RemoteEntry>): DownloadBatch = withContext(Dispatchers.IO) {
        val source = location.source as? Source.Drive ?: error("Unduh item hanya untuk Google Drive.")
        check(items.isNotEmpty() && items.all { it.downloadable && RemoteNames.visible(it.name) })
        val dest = downloadDir(source)
        val files = mutableListOf<File>()
        var skipped = 0
        for (item in items) {
            coroutineContext.ensureActive()
            val stage = RemoteNames.safeChild(dest, ".runeesync-${UUID.randomUUID()}")
            check(stage.mkdir()) { "Tidak dapat membuat lokasi unduhan sementara." }
            try {
                val payload = File(stage, "payload")
                skipped += fetchDrive(source, location, item, payload)
                val target = RemoteNames.unusedChild(dest, downloadName(item), folder = payload.isDirectory)
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    java.nio.file.Files.move(payload.toPath(), target.toPath())
                } else {
                    // Reserve the name first so a regular file can never overwrite an existing download.
                    if (payload.isDirectory) check(target.mkdir()) else check(target.createNewFile())
                    if (!payload.renameTo(target)) {
                        target.delete()
                        error("Tidak dapat menyimpan unduhan.")
                    }
                }
                files += target
            } finally {
                stage.deleteRecursively()
            }
        }
        DownloadBatch(files, skipped)
    }

    /**
     * Unduh seluruh isi cabang bawaan [repo] ke /storage/emulated/0/github/<owner>_<repo>.zip.
     * Isi zip langsung di root, tanpa folder pembungkus dari GitHub. Unduhan berikutnya menimpa zip yang sama.
     */
    suspend fun downloadRepoZip(repo: GithubRepoEntity): String = withContext(Dispatchers.IO) {
        val token = app.repository.getGithubPat(repo.accountId)
            ?: error("PAT tidak tersedia. Sambungkan ulang akun GitHub.")
        val dest = File(documentsRoot(), "github")
        check(dest.isDirectory || dest.mkdirs()) { "Tidak dapat membuat ${dest.absolutePath}." }
        val target = RemoteNames.safeChild(dest, RemoteNames.localName("${repo.owner}_${repo.name}") + ".zip")
        // Satu berkas sementara: zipball dibaca sebagai aliran dan langsung ditulis ulang tanpa lapisan pembungkus.
        val stage = RemoteNames.safeChild(dest, ".runeesync-${UUID.randomUUID()}.zip")
        try {
            github.openRepoZip(token, repo.owner, repo.name, repo.defaultBranch) { input -> writeRepoZip(input, stage) }
            if (target.exists()) check(target.delete()) { "Tidak dapat mengganti ${target.name}." }
            check(stage.renameTo(target)) { "Tidak dapat menyimpan unduhan." }
        } finally {
            stage.delete()
        }
        "Disimpan ${target.name} ke ${dest.absolutePath}."
    }

    /**
     * Zipball GitHub membungkus semua isi dalam satu folder (owner-repo-sha/). Salin aliran [input] ke [out]
     * tanpa lapisan itu. Semua entri, termasuk berkas tersembunyi, ikut disalin.
     */
    private fun writeRepoZip(input: java.io.InputStream, out: File) {
        java.util.zip.ZipInputStream(input.buffered()).use { zin ->
            java.util.zip.ZipOutputStream(out.outputStream().buffered()).use { zout ->
                zout.setLevel(java.util.zip.Deflater.BEST_SPEED)
                while (true) {
                    val entry = zin.nextEntry ?: break
                    val inner = entry.name.substringAfter('/', missingDelimiterValue = "")
                    if (inner.isNotEmpty()) {
                        zout.putNextEntry(java.util.zip.ZipEntry(inner).apply { time = entry.time })
                        if (!entry.isDirectory) zin.copyTo(zout)
                        zout.closeEntry()
                    }
                    zin.closeEntry()
                }
            }
        }
    }

    private fun downloadDir(source: Source.Drive): File {
        val base = documentsRoot()
        return listOf("google drive", source.email).fold(base) { parent, name ->
            // Account label is grouping only, not an untrusted path component.
            val child = RemoteNames.safeChild(parent, RemoteNames.localName(name.trimStart('.').ifBlank { "_" }))
            check(child.isDirectory || child.mkdir()) { "Tidak dapat membuat ${child.absolutePath}." }
            child
        }
    }

    /** Menyalin [item] Drive ke [payload]. Mengembalikan jumlah item yang tidak mendukung unduhan. */
    private suspend fun fetchDrive(source: Source.Drive, location: Location, item: RemoteEntry, payload: File): Int {
        val token = app.resolveDriveToken(source.email)
        check(driveEntries(token, location.ref).any { it == item }) { changed }
        return copyTree(item, payload, { driveEntries(token, it.ref) }) { entry, file ->
            val export = DriveMimeTypes.exportSpecFor(entry.mime)
            if (export == null) drive.downloadFile(token, entry.ref, file)
            else drive.exportGoogleWorkspaceFile(token, entry.ref, export.exportMimeType, file)
        }
    }

    private suspend fun copyTree(
        entry: RemoteEntry,
        dest: File,
        children: suspend (RemoteEntry) -> List<RemoteEntry>,
        save: suspend (RemoteEntry, File) -> Unit
    ): Int {
        coroutineContext.ensureActive()
        if (!entry.isFolder) {
            save(entry, dest)
            return 0
        }
        check(dest.mkdir()) { "Tidak dapat membuat folder unduhan." }
        var skipped = 0
        for (item in children(entry)) {
            if (!RemoteNames.visible(item.name)) continue
            if (!item.downloadable) { skipped++; continue }
            skipped += copyTree(item, RemoteNames.unusedChild(dest, downloadName(item), item.isFolder), children, save)
        }
        return skipped
    }

    private suspend fun driveEntries(token: String, parent: String): List<RemoteEntry> =
        drive.listChildren(token, parent).filterNot { it.trashed }.map { entry ->
            val kind = when {
                entry.mimeType == DriveMimeTypes.FOLDER -> RemoteEntry.Kind.FOLDER
                entry.mimeType == DriveMimeTypes.SHORTCUT -> RemoteEntry.Kind.LINK
                entry.mimeType.startsWith("application/vnd.google-apps.") &&
                    DriveMimeTypes.exportSpecFor(entry.mimeType) == null -> RemoteEntry.Kind.UNSUPPORTED
                else -> RemoteEntry.Kind.FILE
            }
            // Use the actual entry ID, never the shortcut target, for delete.
            RemoteEntry(entry.name, entry.id, entry.id, kind, entry.mimeType,
                modifiedMillis = entry.modifiedTimeMillis.takeIf { it > 0L })
        }

    /** Cocok bila jalur dan sha sama. Tidak memakai == karena tanggal (modifiedMillis) hanya ada di daftar. */
    private fun GithubTreeEntry.sameAs(parent: String, item: RemoteEntry): Boolean =
        childPath(parent, name) == item.ref && sha == item.revision

    private fun GithubTreeEntry.remote(parent: String): RemoteEntry = RemoteEntry(name, childPath(parent, name), sha,
        when {
            type == "tree" -> RemoteEntry.Kind.FOLDER
            mode == "100644" || mode == "100755" -> RemoteEntry.Kind.FILE
            else -> RemoteEntry.Kind.LINK
        })

    private data class GitFolder(val head: String?, val root: String?, val entries: List<GithubTreeEntry>)
    private inner class Git(val token: String, val repo: GithubRepoEntity) {
        suspend fun tree(sha: String) = github.listTree(token, repo.owner, repo.name, sha)
        /** Waktu commit terakhir per jalur. Gagal memuat tanggal tidak menggagalkan daftar; tanggal dikosongkan saja. */
        suspend fun lastCommitMillis(paths: List<String>): Map<String, Long> = try {
            if (paths.isEmpty()) emptyMap() else github.lastCommitMillis(token, repo.owner, repo.name, repo.defaultBranch, paths)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
        /** Head cabang. Bila baru ada tulisan dan head masih sama dengan sebelum tulisan, ulangi beberapa kali. */
        suspend fun readBranchHead(): Pair<String, String> {
            val key = "${repo.owner}/${repo.name}/${repo.defaultBranch}"
            val pending = pendingHeads[key]
            var current = github.getBranchHeadCommit(token, repo.owner, repo.name, repo.defaultBranch)
            var attempt = 1
            while (pending != null && current.first == pending.first && attempt < HEAD_RETRY_LIMIT) {
                delay(HEAD_RETRY_DELAY_MS * attempt)
                current = github.getBranchHeadCommit(token, repo.owner, repo.name, repo.defaultBranch)
                attempt++
            }
            if (pending != null) pendingHeads.remove(key, pending)
            return current
        }
        suspend fun folder(location: Location): GitFolder {
            val (head, root) = try {
                readBranchHead()
            } catch (_: GithubEmptyRepositoryException) {
                check(location.folders.isEmpty()) { changed }
                return GitFolder(null, null, emptyList())
            }
            var tree = tree(root)
            for (f in location.folders) {
                val next = tree.firstOrNull { it.name == f.name && it.type == "tree" } ?: error(changed)
                tree = tree(next.sha)
            }
            return GitFolder(head, root, tree)
        }
        /** Isi folder di [path] (dari root pohon [root]). Galat bila jalur tidak ada. */
        suspend fun entriesAt(root: String, path: String): List<GithubTreeEntry> {
            var current = tree(root)
            if (path.isEmpty()) return current
            for (segment in path.split('/')) {
                val next = current.firstOrNull { it.name == segment && it.type == "tree" } ?: error(changed)
                current = tree(next.sha)
            }
            return current
        }

        /** Perubahan yang menjaga [folder] tetap ada dengan .gitkeep. */
        suspend fun keepChange(folder: String) = GithubTreeChange(
            childPath(folder, RemoteNames.EMPTY_FOLDER_MARKER),
            github.createEmptyBlob(token, repo.owner, repo.name)
        )

        suspend fun commit(snapshot: GitFolder, changes: List<GithubTreeChange>, message: String): String {
            val before = checkNotNull(snapshot.head)
            val after = github.createAtomicCommit(token, repo.owner, repo.name, repo.defaultBranch,
                before, checkNotNull(snapshot.root), changes, message)
            pendingHeads["${repo.owner}/${repo.name}/${repo.defaultBranch}"] = before to after
            return after
        }
    }

    private suspend fun git(source: Source.Github) = Git(app.repository.getGithubPat(source.repo.accountId)
        ?: error("PAT tidak tersedia. Sambungkan ulang akun GitHub."), source.repo)

    private companion object {
        const val changed = "Isi folder berubah di remote. Muat ulang lalu coba lagi."
        const val HEAD_RETRY_LIMIT = 5
        const val HEAD_RETRY_DELAY_MS = 400L
        const val GithubUploadLimit = runee.`fun`.runeesync.github.GithubApiClient.MAX_GITHUB_FILE_BYTES
        fun childPath(parent: String, name: String) = if (parent.isEmpty()) name else "$parent/$name"
        fun downloadName(item: RemoteEntry) = DriveMimeTypes.localFileNameForDriveItem(item.name, item.mime)
        fun requireAvailable(existing: List<String>, names: List<String>) {
            val seen = existing.toMutableSet()
            for (name in names) require(seen.add(name)) { "Sudah ada item bernama $name. Tidak ada file yang ditimpa." }
        }
    }
}

/** Akses semua berkas hanya ada di API 30+. Di bawah itu dianggap tidak ada. */
internal fun allFilesGranted(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
