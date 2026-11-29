package com.example.remote

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MindmapJsonTest {
    private val doc = """
        {"v":1,"name":"mindmap-panduan","about":"Ringkasan","rules":["Baca Kerja dulu"," ","Sumber menang"],
         "map":{"t":"Panduan","c":[
           {"t":"Kerja","src":"00","c":["Sederhana",{"t":"Push","c":["Tanpa kata push: tidak push"]}]},
           {"t":"Penamaan","src":"01","c":["a","b"]},
           "Daun akar"
         ]}}
    """.trimIndent()

    @Test fun `document with map key is parsed with notes and sources`() {
        val map = MindmapJson.parse(doc)!!
        assertEquals("Panduan", map.root.title)
        assertEquals("Ringkasan", map.about)
        assertEquals(listOf("Baca Kerja dulu", "Sumber menang"), map.rules)
        assertEquals(listOf("Kerja", "Penamaan", "Daun akar"), map.root.children.map { it.title })
        assertEquals("00", map.root.children[0].src)
        assertNull(map.root.children[2].src)
        assertTrue(map.root.children[2].children.isEmpty())
        assertEquals("Push", map.root.children[0].children[1].title)
    }

    @Test fun `bare node and alternative keys are accepted`() {
        val map = MindmapJson.parse("""{"title":"Akar","children":[{"name":"Anak","nodes":["x"]}]}""")!!
        assertEquals("Akar", map.root.title)
        assertEquals("Anak", map.root.children[0].title)
        assertEquals("x", map.root.children[0].children[0].title)
    }

    @Test fun `ordinary or broken json is not a mindmap`() {
        listOf(
            "", "not json", "[]", "{}", """{"name":"paket","version":"1.0"}""",
            """{"t":"Sendiri"}""", """{"c":["a","b"]}""", """{"map":{"c":["a"]}}"""
        ).forEach { assertNull(it, MindmapJson.parse(it)) }
    }

    @Test fun `rows show root and first level until branches are opened`() {
        val root = MindmapJson.parse(doc)!!.root
        val closed = MindmapJson.rows(root, emptySet())
        assertEquals(listOf("Panduan", "Kerja", "Penamaan", "Daun akar"), closed.map { it.node.title })
        assertEquals(listOf("0", "0.0", "0.1", "0.2"), closed.map { it.path })
        assertFalse(closed[1].open)
        assertTrue(closed[1].branch)
        assertFalse(closed[3].branch)

        val opened = MindmapJson.rows(root, setOf("0.0"))
        assertEquals(
            listOf("Panduan", "Kerja", "Sederhana", "Push", "Penamaan", "Daun akar"),
            opened.map { it.node.title }
        )
        assertEquals(listOf(0, 1, 2, 2, 1, 1), opened.map { it.depth })
    }

    @Test fun `open all lists every branch and reveals every node`() {
        val root = MindmapJson.parse(doc)!!.root
        val all = MindmapJson.branchPaths(root)
        assertEquals(setOf("0", "0.0", "0.0.1", "0.1"), all)
        assertEquals(9, MindmapJson.rows(root, all).size)
    }

    @Test fun `very deep nesting is cut off instead of crashing`() {
        val deep = "{\"t\":\"x\",\"c\":[".repeat(200) + "\"y\"" + "]}".repeat(200)
        val map = MindmapJson.parse(deep)!!
        assertTrue(MindmapJson.rows(map.root, MindmapJson.branchPaths(map.root)).maxOf { it.depth } <= 64)
    }

    @Test fun `node count is capped`() {
        val leaves = (1..20_001).joinToString(",") { "\"n$it\"" }
        val map = MindmapJson.parse("""{"t":"akar","c":[$leaves]}""")
        assertTrue(map == null || map.root.children.size < 20_001)
    }

    @Test fun `serialize keeps document keys and unchanged nodes`() {
        val map = MindmapJson.parse(doc)!!
        val again = MindmapJson.parse(MindmapJson.serialize(map))!!
        assertEquals("mindmap-panduan", again.document.optString("name"))
        assertEquals(1, again.document.optInt("v"))
        assertEquals(listOf("Baca Kerja dulu", "Sumber menang"), again.rules)
        assertEquals("Ringkasan", again.about)
        assertEquals(MindmapJson.rows(map.root, emptySet()).map { it.node.title },
            MindmapJson.rows(again.root, emptySet()).map { it.node.title })
        assertEquals("00", again.root.children[0].src)
    }

    @Test fun `rename changes only the chosen node`() {
        val map = MindmapJson.parse(doc)!!
        val out = MindmapJson.parse(MindmapJson.serialize(MindmapJson.rename(map, "0.1", "Penamaan file")))!!
        assertEquals("Penamaan file", out.root.children[1].title)
        assertEquals("Kerja", out.root.children[0].title)
        assertEquals("01", out.root.children[1].src)
        assertEquals(listOf("a", "b"), out.root.children[1].children.map { it.title })
    }

    @Test fun `add child and remove branch work on nested paths`() {
        val map = MindmapJson.parse(doc)!!
        val added = MindmapJson.addChild(map, "0.0", "Anak baru")
        assertEquals(listOf("Sederhana", "Push", "Anak baru"), added.root.children[0].children.map { it.title })
        // Anak lama tetap utuh: "Sederhana" tetap string, "Push" tetap objek dengan anaknya.
        val reparsed = MindmapJson.parse(MindmapJson.serialize(added))!!
        assertEquals("Anak baru", MindmapJson.nodeAt(reparsed.root, "0.0.2")!!.title)
        assertEquals("Sederhana", MindmapJson.nodeAt(reparsed.root, "0.0.0")!!.title)
        assertEquals("Tanpa kata push: tidak push", MindmapJson.nodeAt(reparsed.root, "0.0.1.0")!!.title)

        val removed = MindmapJson.remove(map, "0.1")
        assertEquals(listOf("Kerja", "Daun akar"), removed.root.children.map { it.title })
        assertEquals(map, MindmapJson.remove(map, "0"))
    }

    @Test fun `leaf string becomes branch after adding a child`() {
        val map = MindmapJson.parse(doc)!!
        val out = MindmapJson.serialize(MindmapJson.addChild(map, "0.2", "Baru"))
        val reparsed = MindmapJson.parse(out)!!
        assertEquals(listOf("Baru"), reparsed.root.children[2].children.map { it.title })
        assertEquals("Daun akar", reparsed.root.children[2].title)
    }

    @Test fun `display text strips markdown markers per line and keeps the stored title`() {
        assertEquals("Biasa", MindmapJson.displayText("Biasa"))
        assertEquals("Butir", MindmapJson.displayText("- Butir"))
        assertEquals("Nomor", MindmapJson.displayText("2. Nomor"))
        assertEquals("☐ Belum", MindmapJson.displayText("[ ] Belum"))
        assertEquals("☑ Sudah", MindmapJson.displayText("[x] Sudah"))
        assertEquals("tebal dan kode", MindmapJson.displayText("**tebal** dan `kode`"))
        assertEquals("satu\ndua", MindmapJson.displayText("- satu\n- dua"))
    }

    @Test fun `multi line title survives serialize and parse`() {
        val map = MindmapJson.parse(doc)!!
        val edited = MindmapJson.rename(map, "0.0.0", "baris satu\nbaris dua")
        val reparsed = MindmapJson.parse(MindmapJson.serialize(edited))!!
        assertEquals("baris satu\nbaris dua", MindmapJson.nodeAt(reparsed.root, "0.0.0")!!.title)
    }
}

