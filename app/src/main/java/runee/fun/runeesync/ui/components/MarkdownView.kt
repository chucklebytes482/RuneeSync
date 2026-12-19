package runee.`fun`.runeesync.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.AnnotatedString.Builder
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import runee.`fun`.runeesync.R

private val SAFE_URL = Regex("^(https?://|mailto:)", RegexOption.IGNORE_CASE)

private val INLINE = Regex(
    "`([^`]+)`" +
        "|\\*\\*(.+?)\\*\\*" +
        "|__(.+?)__" +
        "|~~(.+?)~~" +
        "|\\*(?!\\s)(.+?)\\*" +
        "|(?<![\\p{L}\\p{N}])_(?!\\s)(.+?)_(?![\\p{L}\\p{N}])" +
        "|\\[([^\\]]+)\\]\\(([^)\\s]+)\\)"
)

/** Menambahkan teks inline dengan gaya: `kode`, **tebal**, *miring*, ~~coret~~, [tautan](url). Bisa bersarang. */
private fun AnnotatedString.Builder.appendInline(text: String) {
    var pos = 0
    for (m in INLINE.findAll(text)) {
        if (m.range.first > pos) append(text.substring(pos, m.range.first))
        val g = m.groups
        when {
            g[1] != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(g[1]!!.value) }
            g[2] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(g[2]!!.value) }
            g[3] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(g[3]!!.value) }
            g[4] != null -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { appendInline(g[4]!!.value) }
            g[5] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInline(g[5]!!.value) }
            g[6] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInline(g[6]!!.value) }
            g[7] != null -> {
                val url = g[8]!!.value
                val label: Builder.() -> Unit = {
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { appendInline(g[7]!!.value) }
                }
                // Hanya skema web dan surel yang dibuka; tautan lain tampil sebagai teks biasa.
                if (SAFE_URL.containsMatchIn(url)) withLink(LinkAnnotation.Url(url), label) else label()
            }
        }
        pos = m.range.last + 1
    }
    if (pos < text.length) append(text.substring(pos))
}

private fun inlineText(text: String): AnnotatedString = buildAnnotatedString { appendInline(text) }

/** Tampilan baca Markdown. */
@Composable
fun MarkdownView(
    text: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    val body = MaterialTheme.typography.bodyLarge
    val small = MaterialTheme.typography.bodyMedium
    val mono = small.copy(fontFamily = FontFamily.Monospace)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.FrontMatter -> Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    block.entries.forEach { (key, value) ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(key, style = small.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(0.35f))
                            Text(inlineText(value), style = small, modifier = Modifier.weight(0.65f))
                        }
                    }
                }

                is MdBlock.Heading -> Text(
                    inlineText(block.text),
                    style = headingStyle(block.level),
                    modifier = Modifier.padding(top = if (block.level <= 2) 8.dp else 0.dp)
                )

                is MdBlock.Paragraph -> Text(inlineText(block.text), style = body)

                is MdBlock.ListItem -> Row(Modifier.fillMaxWidth().padding(start = (block.depth * 16).dp)) {
                    val checked = block.checked
                    if (checked != null) {
                        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.height(28.dp).width(36.dp))
                    } else {
                        Text(
                            if (block.ordered) "${block.number}." else "•",
                            style = body,
                            modifier = Modifier.width(28.dp)
                        )
                    }
                    Text(inlineText(block.text), style = body, modifier = Modifier.weight(1f))
                }

                is MdBlock.Table -> Column(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    TableRow(block.header, small.copy(fontWeight = FontWeight.Bold))
                    block.rows.forEach { row ->
                        HorizontalDivider()
                        TableRow(row, small)
                    }
                }

                is MdBlock.Code -> CodeBlock(block.text, mono)

                is MdBlock.Quote -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        inlineText(block.text),
                        style = body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }

                is MdBlock.Rule -> HorizontalDivider()
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, style: TextStyle) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        cells.forEach { cell ->
            Text(
                inlineText(cell),
                style = style,
                modifier = Modifier.width(120.dp).padding(horizontal = 6.dp)
            )
        }
    }
}

@Composable
private fun headingStyle(level: Int): TextStyle = when (level) {
    1 -> MaterialTheme.typography.headlineLarge
    2 -> MaterialTheme.typography.headlineMedium
    3 -> MaterialTheme.typography.headlineSmall
    4 -> MaterialTheme.typography.titleLarge
    5 -> MaterialTheme.typography.titleMedium
    else -> MaterialTheme.typography.titleSmall
}

@Composable
private fun CodeBlock(text: String, style: TextStyle) {
    val context = LocalContext.current
    var copied by remember(text) { mutableStateOf(false) }
    val clipLabel = stringResource(R.string.clip_label_code_block)
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
    ) {
        Text(
            text = text,
            style = style,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 44.dp)
        )
        Surface(
            onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(clipLabel, text))
                copied = true
            },
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(28.dp)
                .testTag("markdown_code_copy")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                    contentDescription = stringResource(if (copied) R.string.code_copied else R.string.copy_code_block),
                    tint = if (copied) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
