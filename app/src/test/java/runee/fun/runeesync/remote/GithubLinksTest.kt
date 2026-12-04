package runee.`fun`.runeesync.remote

import runee.`fun`.runeesync.data.db.GithubRepoEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class GithubLinksTest {
    private val repo = GithubRepoEntity(
        fullName = "chucklebytes482/runeesync",
        accountId = 1L,
        owner = "chucklebytes482",
        name = "runeesync",
        defaultBranch = "main",
        isPrivate = false,
        archived = false,
        localPath = ""
    )

    @Test fun `repo root links to repo page`() {
        assertEquals("https://github.com/chucklebytes482/runeesync", GithubLinks.url(repo, "", isFolder = true))
    }

    @Test fun `folder uses tree and file uses blob`() {
        assertEquals("https://github.com/chucklebytes482/runeesync/tree/main/docs/2026",
            GithubLinks.url(repo, "docs/2026", isFolder = true))
        assertEquals("https://github.com/chucklebytes482/runeesync/blob/main/docs/index.html",
            GithubLinks.url(repo, "docs/index.html", isFolder = false))
    }

    @Test fun `segments with spaces and symbols are encoded`() {
        assertEquals("https://github.com/chucklebytes482/runeesync/blob/main/catatan%20baru/a%2Bb%23.md",
            GithubLinks.url(repo, "catatan baru/a+b#.md", isFolder = false))
    }

    @Test fun `surrounding slashes are ignored`() {
        assertEquals("https://github.com/chucklebytes482/runeesync/tree/main/docs",
            GithubLinks.url(repo, "/docs/", isFolder = true))
    }
}
