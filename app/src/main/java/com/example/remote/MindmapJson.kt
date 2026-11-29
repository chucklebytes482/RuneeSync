package com.example.remote

import org.json.JSONArray
import org.json.JSONObject

/**
 * Satu simpul peta. [children] kosong berarti daun. [src] penanda berkas sumber (opsional).
 * [origin] objek JSON asal simpul, dipakai saat menulis ulang agar kunci lain tetap utuh. Null untuk daun berupa string.
 */
internal data class MindNode(
    val title: String,
    val src: String?,
    val children: List<MindNode>,
    val origin: JSONObject? = null
)

/** [document] adalah dokumen JSON asal (termasuk kunci selain peta), dipakai saat menulis ulang. */
internal data class Mindmap(val root: MindNode, val about: String?, val rules: List<String>, val document: JSONObject)

/** Satu baris peta yang tampil. [path] unik per simpul, misalnya "0.2.1". */
internal data class MindRow(val path: String, val depth: Int, val node: MindNode, val open: Boolean) {
    val branch get() = node.children.isNotEmpty()
}

/**
 * Pembaca dan penulis JSON mindmap. Bentuk yang dikenali:
 * - dokumen: `{"map": <simpul>, "about": "...", "rules": ["..."]}`
 * - simpul langsung: `{"t": "judul", "src": "00", "c": [<string atau simpul>]}`
 * Nama kunci alternatif: judul `title`/`name`/`text`, anak `children`/`nodes`.
 * Selain itu (JSON lain atau rusak) hasilnya null dan berkas tampil sebagai teks biasa.
 *
 * Path simpul berbentuk "0" untuk akar, "0.2.1" untuk anak indeks 2 lalu anak indeks 1.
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
        return Mindmap(root, doc.optString("about").takeIf { it.isNotBlank() }, rules, doc)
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
        return MindNode(title, src, kids, obj)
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

    // ---------- Penyuntingan per simpul ----------

    fun nodeAt(root: MindNode, path: String): MindNode? {
        var n = root
        for (i in indices(path)) n = n.children.getOrNull(i) ?: return null
        return n
    }

    fun rename(map: Mindmap, path: String, title: String): Mindmap =
        map.copy(root = mapAt(map.root, indices(path)) { it.copy(title = title) })

    /** Menambah anak baru di akhir daftar anak simpul [path]. */
    fun addChild(map: Mindmap, path: String, title: String): Mindmap =
        map.copy(root = mapAt(map.root, indices(path)) { it.copy(children = it.children + MindNode(title, null, emptyList())) })

    /** Menghapus simpul [path] beserta anak-anaknya. Akar tidak bisa dihapus. */
    fun remove(map: Mindmap, path: String): Mindmap {
        val idx = indices(path)
        if (idx.isEmpty()) return map
        val last = idx.last()
        return map.copy(root = mapAt(map.root, idx.dropLast(1)) { p ->
            p.copy(children = p.children.filterIndexed { i, _ -> i != last })
        })
    }

    /** Menulis ulang dokumen JSON dari peta. Kunci di luar peta tetap seperti semula. */
    fun serialize(map: Mindmap): String {
        val root = toJson(map.root)
        val out: Any = if (map.document.optJSONObject("map") != null) {
            JSONObject(map.document.toString()).put("map", root)
        } else root
        return out.toString(2)
    }

    /**
     * Teks tampilan untuk judul simpul. Penanda markdown dibuang per baris (`- `, `1. `, `[ ]`, `[x]`, `**`, backtick),
     * kotak centang jadi ☐/☑. Hanya untuk tampilan, judul yang disimpan tidak berubah.
     */
    fun displayText(title: String): String = title.lines().joinToString("\n") { raw ->
        var s = raw.trimStart()
        BULLET.find(s)?.let { s = s.substring(it.value.length) }
        s = when {
            s.startsWith("[ ] ") -> "☐ " + s.substring(4)
            s.startsWith("[x] ") || s.startsWith("[X] ") -> "☑ " + s.substring(4)
            else -> s
        }
        s.replace("**", "").replace("`", "")
    }

    private val BULLET = Regex("^(?:[-*+]|\\d+[.)])\\s+")

    private fun indices(path: String): List<Int> = path.split('.').drop(1).map { it.toInt() }

    private fun mapAt(n: MindNode, idx: List<Int>, f: (MindNode) -> MindNode): MindNode =
        if (idx.isEmpty()) f(n)
        else n.copy(children = n.children.mapIndexed { i, c -> if (i == idx[0]) mapAt(c, idx.drop(1), f) else c })

    /** Daun tanpa objek asal ditulis sebagai string, selain itu sebagai objek. */
    private fun toJson(n: MindNode): Any {
        if (n.origin == null && n.children.isEmpty()) return n.title
        val o = n.origin?.let { JSONObject(it.toString()) } ?: JSONObject()
        o.put(titleKeys.firstOrNull { o.has(it) } ?: "t", n.title)
        val childKey = childKeys.firstOrNull { o.has(it) } ?: "c"
        if (n.children.isNotEmpty() || o.has(childKey)) {
            o.put(childKey, JSONArray(n.children.map { toJson(it) }))
        }
        return o
    }
}
