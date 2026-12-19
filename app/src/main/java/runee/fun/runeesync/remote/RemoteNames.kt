package runee.`fun`.runeesync.remote

import java.io.File

internal object RemoteNames {
    const val EMPTY_FOLDER_MARKER = ".gitkeep"
    private val invalidLocal = Regex("""[/\\:*?"<>|\p{Cntrl}]""")

    fun visible(name: String): Boolean = name.isNotBlank() && !name.trimStart().startsWith('.')

    fun markdown(name: String): Boolean = name.endsWith(".md", ignoreCase = true)

    /** Teks yang bisa dibuka di pembaca GitHub: markdown (dirender) dan .txt (ditampilkan apa adanya). */
    fun readableText(name: String): Boolean = markdown(name) || plainText(name)

    fun plainText(name: String): Boolean = name.endsWith(".txt", ignoreCase = true)

    /** Format gambar yang bisa dipratinjau: raster lewat BitmapFactory, SVG lewat WebView. HEIC tidak termasuk. */
    fun previewable(name: String): Boolean {
        val dot = name.lastIndexOf('.')
        if (dot <= 0) return false
        return name.substring(dot + 1).lowercase() in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg")
    }

    fun svg(name: String): Boolean = name.endsWith(".svg", ignoreCase = true) && name.length > 4

    fun validNewName(name: String): Boolean =
        visible(name) && name.none { it == '/' || it == '\\' || it.isISOControl() } &&
            name.toByteArray(Charsets.UTF_8).size <= 255

    /** Nama dari zip boleh berawalan titik (misalnya .github), tetapi tidak boleh keluar dari folder tujuan. */
    fun validArchiveName(name: String): Boolean =
        name.isNotBlank() && name != "." && name != ".." && name.none { it == '/' || it == '\\' || it.isISOControl() } &&
            name.toByteArray(Charsets.UTF_8).size <= 255

    fun localName(name: String): String {
        check(visible(name)) { "Berkas tersembunyi tidak dapat diunduh." }
        return name.trim().replace(invalidLocal, "_").trimEnd('.').ifBlank { "_" }
            .let { cleaned ->
                // Leave room for a numeric collision suffix on common Android filesystems.
                var end = cleaned.length
                while (cleaned.substring(0, end).toByteArray(Charsets.UTF_8).size > 230) {
                    end = cleaned.offsetByCodePoints(end, -1)
                }
                cleaned.substring(0, end)
            }
    }

    fun safeChild(parent: File, name: String): File {
        val child = File(parent, name)
        check(child.canonicalFile == File(parent.canonicalFile, name)) { "Lokasi unduhan tidak aman." }
        return child
    }

    fun unusedChild(parent: File, name: String, folder: Boolean): File {
        val safe = localName(name)
        val dot = safe.lastIndexOf('.').takeIf { it > 0 && !folder } ?: safe.length
        val stem = safe.substring(0, dot)
        val ext = safe.substring(dot)
        var suffix = 1
        while (true) {
            val candidate = safeChild(parent, if (suffix == 1) safe else "$stem ($suffix)$ext")
            if (!candidate.exists()) return candidate
            suffix++
        }
    }
}
