package com.example.remote

import com.example.data.db.GithubRepoEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class GithubLinksTest {
    private val repo = GithubRepoEntity(
        fullName = "chucklebytes482/lotura",
        accountId = 1L,
        owner = "chucklebytes482",
        name = "lotura",
        defaultBranch = "main",
        isPrivate = false,
        archived = false,
        localPath = ""
    )

    @Test fun `repo root links to repo page`() {
        assertEquals("https://github.com/chucklebytes482/lotura", GithubLinks.url(repo, "", isFolder = true))
    }

    @Test fun `folder uses tree and file uses blob`() {
        assertEquals("https://github.com/chucklebytes482/lotura/tree/main/docs/2026",
            GithubLinks.url(repo, "docs/2026", isFolder = true))
        assertEquals("https://github.com/chucklebytes482/lotura/blob/main/docs/index.html",
            GithubLinks.url(repo, "docs/index.html", isFolder = false))
    }

    @Test fun `segments with spaces and symbols are encoded`() {
        assertEquals("https://github.com/chucklebytes482/lotura/blob/main/catatan%20baru/a%2Bb%23.md",
            GithubLinks.url(repo, "catatan baru/a+b#.md", isFolder = false))
    }

    @Test fun `surrounding slashes are ignored`() {
        assertEquals("https://github.com/chucklebytes482/lotura/tree/main/docs",
            GithubLinks.url(repo, "/docs/", isFolder = true))
    }
}
