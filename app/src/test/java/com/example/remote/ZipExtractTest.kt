package com.example.remote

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

    @Test fun `keeps nested structure and empty folders`() {
        val archive = zip("ok.zip", mapOf(
            "README.md" to "hi",
            "src/app/Main.kt" to "fun main() {}",
            "empty/" to null,
        ))
        val dest = temp.newFolder("out")

        assertEquals(0, extractZipSafely(archive, dest))
        assertEquals("hi", File(dest, "README.md").readText())
        assertEquals("fun main() {}", File(dest, "src/app/Main.kt").readText())
        assertTrue(File(dest, "empty").isDirectory)
    }

    @Test fun `skips hidden, traversal and invalid entries`() {
        val archive = zip("bad.zip", mapOf(
            "keep.txt" to "ok",
            ".env" to "secret",
            ".git/config" to "x",
            "../escape.txt" to "nope",
            "/abs.txt" to "nope",
            "dir/.hidden" to "x",
            "a\\b.txt" to "x",
        ))
        val dest = temp.newFolder("out2")

        assertEquals(6, extractZipSafely(archive, dest))
        assertEquals("ok", File(dest, "keep.txt").readText())
        assertFalse(File(dest, ".env").exists())
        assertFalse(File(dest, ".git").exists())
        assertFalse(File(dest, "dir/.hidden").exists())
        assertFalse(File(temp.root, "escape.txt").exists())
    }
}
