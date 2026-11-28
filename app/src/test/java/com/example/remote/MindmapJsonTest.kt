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
}
