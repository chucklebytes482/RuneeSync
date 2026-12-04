package runee.`fun`.runeesync.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun headingsParagraphsAndLists() {
        val blocks = parseMarkdownBlocks("# Judul\n\nBaris satu\nlanjutan\n\n- a\n  - b\n1. satu")
        assertEquals(
            listOf(
                MdBlock.Heading(1, "Judul"),
                MdBlock.Paragraph("Baris satu lanjutan"),
                MdBlock.ListItem(false, 0, 0, "a"),
                MdBlock.ListItem(false, 0, 1, "b"),
                MdBlock.ListItem(true, 1, 0, "satu")
            ),
            blocks
        )
    }

    @Test
    fun fencedCodeKeepsContentVerbatim() {
        val blocks = parseMarkdownBlocks("```kt\nval x = 1\n\n# bukan judul\n```\nSesudah")
        assertEquals(
            listOf(MdBlock.Code("val x = 1\n\n# bukan judul"), MdBlock.Paragraph("Sesudah")),
            blocks
        )
    }

    @Test
    fun quotesMergeAndRuleParses() {
        val blocks = parseMarkdownBlocks("> satu\n> dua\n---")
        assertEquals(listOf(MdBlock.Quote("satu\ndua"), MdBlock.Rule), blocks)
    }

    @Test
    fun emptyInputGivesNoBlocks() {
        assertEquals(emptyList<MdBlock>(), parseMarkdownBlocks(""))
    }

    @Test
    fun tableWithHeaderAndRows() {
        val blocks = parseMarkdownBlocks("| Nama | Nilai |\n| --- | :---: |\n| a | 1 |\n| b | 2 |\nSesudah")
        assertEquals(
            listOf(
                MdBlock.Table(listOf("Nama", "Nilai"), listOf(listOf("a", "1"), listOf("b", "2"))),
                MdBlock.Paragraph("Sesudah")
            ),
            blocks
        )
    }

    @Test
    fun taskListItemsCarryChecked() {
        val blocks = parseMarkdownBlocks("- [x] selesai\n- [ ] belum")
        assertEquals(
            listOf(
                MdBlock.ListItem(false, 0, 0, "selesai", true),
                MdBlock.ListItem(false, 0, 0, "belum", false)
            ),
            blocks
        )
    }

    @Test
    fun frontMatterAtTopBecomesEntries() {
        val blocks = parseMarkdownBlocks("---\ntitle: Halo\ntags: a\n---\n# Isi")
        assertEquals(
            listOf(
                MdBlock.FrontMatter(listOf("title" to "Halo", "tags" to "a")),
                MdBlock.Heading(1, "Isi")
            ),
            blocks
        )
    }
}
