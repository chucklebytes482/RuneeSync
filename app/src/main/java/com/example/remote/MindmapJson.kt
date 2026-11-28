package com.example.remote

import org.json.JSONArray
import org.json.JSONObject

/** Satu simpul peta. [children] kosong berarti daun. [src] penanda berkas sumber (opsional). */
internal data class MindNode(val title: String, val src: String?, val children: List<MindNode>)

internal data class Mindmap(val root: MindNode, val about: String?, val rules: List<String>)

/** Satu baris peta yang tampil. [path] unik per simpul, misalnya "0.2.1". */
internal data class MindRow(val path: String, val depth: Int, val node: MindNode, val open: Boolean) {
    val branch get() = node.children.isNotEmpty()
}

/**
 * Pembaca JSON mindmap. Bentuk yang dikenali:
 * - dokumen: `{"map": <simpul>, "about": "...", "rules": ["..."]}`
 * - simpul langsung: `{"t": "judul", "src": "00", "c": [<string atau simpul>]}`
 * Nama kunci alternatif: judul `title`/`name`/`text`, anak `children`/`nodes`.
 * Selain itu (JSON lain atau rusak) hasilnya null dan berkas tampil sebagai teks biasa.
 */
internal object MindmapJson {
    private const val MAX_DEPTH = 64
    private const val MAX_NODES = 20_000
    private val titleKeys = listOf("t", "title", "name", "text")
    private val childKeys = listOf("c", "children", "nodes")

    fun parse(text: String): Mindmap? {
        val doc = try {
            JSONObject(text)
        } catch (e: Exception) {
            return null
        }
        val rootObj = doc.optJSONObject("map") ?: doc
        val counter = intArrayOf(0)
        val root = node(rootObj, 0, counter) ?: return null
        // JSON biasa tanpa judul simpul atau tanpa anak bukan mindmap.
        if (root.children.isEmpty()) return null
        val rules = doc.optJSONArray("rules")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.orEmpty()
        return Mindmap(root, doc.optString("about").takeIf { it.isNotBlank() }, rules)
    }

    private fun node(obj: JSONObject, depth: Int, counter: IntArray): MindNode? {
        if (depth > MAX_DEPTH || ++counter[0] > MAX_NODES) return null
        val title = titleKeys.firstNotNullOfOrNull { key -> obj.optString(key).takeIf { it.isNotBlank() } } ?: return null
        val src = obj.optString("src").takeIf { it.isNotBlank() }
        val arr: JSONArray? = childKeys.firstNotNullOfOrNull { obj.optJSONArray(it) }
        val kids = ArrayList<MindNode>()
        if (arr != null) for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is String -> if (item.isNotBlank() && ++counter[0] <= MAX_NODES) kids += MindNode(item, null, emptyList())
                is JSONObject -> node(item, depth + 1, counter)?.let { kids += it }
            }
        }
        return MindNode(title, src, kids)
    }

    /** Semua path simpul yang punya anak, untuk "Buka semua". */
    fun branchPaths(root: MindNode): Set<String> {
        val out = LinkedHashSet<String>()
        fun walk(n: MindNode, path: String) {
            if (n.children.isEmpty()) return
            out += path
            n.children.forEachIndexed { i, c -> walk(c, "$path.$i") }
        }
        walk(root, "0")
        return out
    }

    /** Daftar baris yang terlihat, dengan simpul terbuka di [open]. Akar selalu terbuka dan ikut sebagai baris pertama. */
    fun rows(root: MindNode, open: Set<String>): List<MindRow> {
        val out = ArrayList<MindRow>()
        fun walk(n: MindNode, path: String, depth: Int) {
            val isOpen = n.children.isNotEmpty() && (depth == 0 || path in open)
            out += MindRow(path, depth, n, isOpen)
            if (isOpen) n.children.forEachIndexed { i, c -> walk(c, "$path.$i", depth + 1) }
        }
        walk(root, "0", 0)
        return out
    }
}
