package runee.`fun`.runeesync.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GithubFileFilterTest {
    @Test
    fun allowsMarkdownJsonImagesAndDocuments() {
        listOf("README.md", "data.JSON", "logo.PNG", "photo.jpeg", "spec.pdf", "notes.docx", "sheet.xlsx", "slides.pptx", "a.csv", "b.txt", "model.vxenc", "data.HC", "secret.vult", "SECRET.VULT")
            .forEach { assertTrue(it, GithubFileFilter.allows(it)) }
    }

    @Test
    fun rejectsOtherFiles() {
        listOf("main.kt", "app.js", "archive.zip", "video.mp4", "Makefile", ".md", "noext", "trailing.")
            .forEach { assertFalse(it, GithubFileFilter.allows(it)) }
    }

    @Test
    fun readableTextIsMarkdownOrTxtOnly() {
        assertTrue(RemoteNames.readableText("a.MD"))
        assertTrue(RemoteNames.readableText("catatan.txt"))
        assertTrue(RemoteNames.plainText("LOG.TXT"))
        assertFalse(RemoteNames.markdown("catatan.txt"))
        assertFalse(RemoteNames.readableText("data.json"))
        assertFalse(RemoteNames.readableText("spec.pdf"))
    }

    @Test
    fun keepsFolderForEmptyFolderMarker() {
        assertTrue(GithubFileFilter.keepsFolder(".gitkeep"))
        assertTrue(GithubFileFilter.keepsFolder("notes.md"))
        assertFalse(GithubFileFilter.keepsFolder("main.kt"))
    }
}
