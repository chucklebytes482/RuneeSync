package runee.`fun`.runeesync.remote

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipExtractTest {
    @get:Rule val temp = TemporaryFolder()

    private fun zip(name: String, entries: Map<String, String?>): File {
        val file = File(temp.root, name)
        ZipOutputStream(file.outputStream()).use { out ->
            entries.forEach { (path, text) ->
                out.putNextEntry(ZipEntry(path))
                if (text != null) out.write(text.toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    @Test fun `keeps nested structure, empty folders and hidden files`() {
        val archive = zip("ok.zip", mapOf(
            "README.md" to "hi",
            "src/app/Main.kt" to "fun main() {}",
            "empty/" to null,
            ".gitignore" to "build/",
            ".github/workflows/ci.yml" to "on: push",
        ))
        val dest = temp.newFolder("out")

        assertEquals(0, extractZipSafely(archive, dest))
        assertEquals("hi", File(dest, "README.md").readText())
        assertEquals("fun main() {}", File(dest, "src/app/Main.kt").readText())
        assertTrue(File(dest, "empty").isDirectory)
        assertEquals("build/", File(dest, ".gitignore").readText())
        assertEquals("on: push", File(dest, ".github/workflows/ci.yml").readText())
    }

    @Test fun `skips traversal and invalid entries`() {
        val archive = zip("bad.zip", mapOf(
            "keep.txt" to "ok",
            "../escape.txt" to "nope",
            "/abs.txt" to "nope",
            "dir/../x.txt" to "nope",
            "a\\b.txt" to "nope",
            "dir/.hidden" to "kept",
        ))
        val dest = temp.newFolder("out2")

        assertEquals(4, extractZipSafely(archive, dest))
        assertEquals("ok", File(dest, "keep.txt").readText())
        assertEquals("kept", File(dest, "dir/.hidden").readText())
        assertFalse(File(temp.root, "escape.txt").exists())
        assertFalse(File(dest, "x.txt").exists())
    }
}
