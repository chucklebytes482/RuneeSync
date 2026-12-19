package runee.`fun`.runeesync.ui.components

/** Blok markdown hasil parse. Teks inline (bold, italic, kode, tautan) diurus [MarkdownView]. */
internal sealed interface MdBlock {
    /** Front matter YAML di awal berkas, ditampilkan sebagai tabel kunci-nilai. */
    data class FrontMatter(val entries: List<Pair<String, String>>) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    /** [checked] null untuk butir biasa, true/false untuk daftar tugas `[x]` / `[ ]`. */
    data class ListItem(
        val ordered: Boolean,
        val number: Int,
        val depth: Int,
        val text: String,
        val checked: Boolean? = null
    ) : MdBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : MdBlock
    data class Code(val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Rule : MdBlock
}

private val HEADING = Regex("^(#{1,6})\\s+(.*)$")
private val RULE = Regex("^([-*_])(\\s*\\1){2,}$")
private val BULLET = Regex("^(\\s*)[-*+]\\s+(.*)$")
private val ORDERED = Regex("^(\\s*)(\\d+)[.)]\\s+(.*)$")
private val QUOTE = Regex("^>\\s?(.*)$")
private val TASK = Regex("^\\[([ xX])\\]\\s+(.*)$")
private val TABLE_SEPARATOR = Regex("^\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)*\\|?$")

/**
 * Parser markdown sederhana untuk tampilan baca: front matter, judul, paragraf, daftar (bertingkat
 * dan tugas), tabel, blok kode pagar, kutipan, dan garis pemisah. Baris kosong memisahkan paragraf.
 */
internal fun parseMarkdownBlocks(source: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val lines = source.replace("\r\n", "\n").replace("\t", "    ").split("\n")
    val para = StringBuilder()

    fun flush() {
        if (para.isNotEmpty()) {
            blocks += MdBlock.Paragraph(para.toString())
            para.clear()
        }
    }

    var i = 0
    if (lines.isNotEmpty() && lines[0].trim() == "---") {
        val close = (1 until lines.size).firstOrNull { lines[it].trim() == "---" }
        if (close != null) {
            val entries = lines.subList(1, close).mapNotNull { line ->
                val colon = line.indexOf(':')
                if (colon <= 0) null else line.substring(0, colon).trim() to line.substring(colon + 1).trim()
            }
            if (entries.isNotEmpty()) {
                blocks += MdBlock.FrontMatter(entries)
                i = close + 1
            }
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            flush()
            val fence = trimmed.take(3)
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith(fence)) {
                codeLines += lines[i]
                i++
            }
            i++ // lewati pagar penutup (atau akhir berkas)
            blocks += MdBlock.Code(codeLines.joinToString("\n"))
            continue
        }

        when {
            trimmed.isEmpty() -> flush()

            trimmed.startsWith("|") && i + 1 < lines.size && TABLE_SEPARATOR.matches(lines[i + 1].trim()) -> {
                flush()
                val header = splitCells(trimmed)
                val rows = mutableListOf<List<String>>()
                var j = i + 2
                while (j < lines.size && lines[j].trim().startsWith("|")) {
                    rows += splitCells(lines[j].trim())
                    j++
                }
                blocks += MdBlock.Table(header, rows)
                i = j
                continue
            }

            RULE.matches(trimmed) -> {
                flush()
                blocks += MdBlock.Rule
            }

            HEADING.matches(trimmed) -> {
                flush()
                val m = HEADING.find(trimmed)!!
                blocks += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2].trim())
            }

            BULLET.matches(line) -> {
                flush()
                val m = BULLET.find(line)!!
                val (checked, text) = taskOf(m.groupValues[2])
                blocks += MdBlock.ListItem(false, 0, m.groupValues[1].length / 2, text, checked)
            }

            ORDERED.matches(line) -> {
                flush()
                val m = ORDERED.find(line)!!
                val (checked, text) = taskOf(m.groupValues[3])
                blocks += MdBlock.ListItem(
                    ordered = true,
                    number = m.groupValues[2].toIntOrNull() ?: 1,
                    depth = m.groupValues[1].length / 2,
                    text = text,
                    checked = checked
                )
            }

            QUOTE.matches(trimmed) -> {
                flush()
                val text = QUOTE.find(trimmed)!!.groupValues[1]
                val last = blocks.lastOrNull()
                if (last is MdBlock.Quote) {
                    blocks[blocks.lastIndex] = MdBlock.Quote(last.text + "\n" + text)
                } else {
                    blocks += MdBlock.Quote(text)
                }
            }

            else -> {
                if (para.isNotEmpty()) para.append(' ')
                para.append(trimmed)
            }
        }
        i++
    }
    flush()
    return blocks
}

/** Memisahkan teks butir daftar tugas: "[x] kerjakan" menjadi (true, "kerjakan"). */
private fun taskOf(text: String): Pair<Boolean?, String> {
    val m = TASK.find(text) ?: return null to text
    return (m.groupValues[1] != " ") to m.groupValues[2]
}

/** Membagi baris tabel `| a | b |` menjadi sel. */
private fun splitCells(row: String): List<String> {
    val inner = row.removePrefix("|").removeSuffix("|")
    return inner.split("|").map { it.trim() }
}
