package runee.`fun`.runeesync.remote

import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * Ekstrak [archive] ke [dest] dengan struktur folder asli. Entri tersembunyi, nama tidak valid, dan
 * entri yang keluar dari [dest] dilewati. Mengembalikan jumlah berkas yang dilewati.
 */
internal fun extractZipSafely(archive: File, dest: File): Int =
    archive.inputStream().use { extractZipSafely(it, dest) }

/** Sama seperti [extractZipSafely], tetapi membaca langsung dari [input] tanpa berkas perantara. */
internal fun extractZipSafely(input: InputStream, dest: File): Int {
    var skipped = 0
    val root = dest.canonicalFile
    check(root.isDirectory || root.mkdirs()) { "Tidak dapat membuat folder sementara." }
    ZipInputStream(input.buffered()).use { zin ->
        while (true) {
            val entry = zin.nextEntry ?: break
            val target = safeTarget(root, entry)
            if (target == null) {
                if (!entry.isDirectory) skipped++
            } else if (entry.isDirectory) {
                check(target.isDirectory || target.mkdirs()) { "Tidak dapat membuat folder ${target.name}." }
            } else {
                val parent = checkNotNull(target.parentFile)
                check(parent.isDirectory || parent.mkdirs()) { "Tidak dapat membuat folder ${parent.name}." }
                target.outputStream().use { zin.copyTo(it) }
            }
            zin.closeEntry()
        }
    }
    return skipped
}

/** Lokasi tujuan aman untuk [entry], atau null bila entri harus dilewati. */
private fun safeTarget(root: File, entry: ZipEntry): File? {
    val name = entry.name
    if (name.startsWith('/') || name.startsWith('\\')) return null
    val parts = name.split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty() || parts.any { !RemoteNames.validArchiveName(it) }) return null
    var file = root
    for (part in parts) file = File(file, part)
    if (!file.canonicalFile.path.startsWith(root.path + File.separator)) return null
    return file
}
