package runee.`fun`.runeesync.remote

import runee.`fun`.runeesync.data.db.GithubRepoEntity
import java.net.URLEncoder

/** Membuat URL halaman GitHub untuk repo, folder, dan berkas di cabang default. */
internal object GithubLinks {
    fun url(repo: GithubRepoEntity, path: String, isFolder: Boolean): String {
        val base = "https://github.com/${repo.owner}/${repo.name}"
        val clean = path.trim('/')
        if (clean.isEmpty()) return base
        val kind = if (isFolder) "tree" else "blob"
        val encoded = clean.split('/').joinToString("/") { segment ->
            URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
        }
        return "$base/$kind/${repo.defaultBranch}/$encoded"
    }
}
