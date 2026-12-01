package com.holysteps.app.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * The small bit of Markdown AI answers use: **bold**, *italic*, # headings and - / * bullets. Everything else is shown
 * as written. [plain] is the same text with the markers removed, for Copy and Share.
 */
object ChatMarkdown {
    private val heading = Regex("""^\s{0,3}#{1,6}\s+(.*)$""")
    private val bullet = Regex("""^(\s*)[-*•]\s+(.*)$""")
    private val inline = Regex("""\*\*(.+?)\*\*|__(.+?)__|(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?![*\w])""")

    fun render(text: String): AnnotatedString = buildAnnotatedString {
        text.lines().forEachIndexed { i, raw ->
            if (i > 0) append('\n')
            val h = heading.matchEntire(raw)
            val b = if (h == null) bullet.matchEntire(raw) else null
            when {
                h != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { inlineInto(this, h.groupValues[1].trimEnd('#', ' ')) }
                b != null -> { append(b.groupValues[1]); append("• "); inlineInto(this, b.groupValues[2]) }
                else -> inlineInto(this, raw)
            }
        }
    }

    fun plain(text: String): String = render(text).text

    private fun inlineInto(out: AnnotatedString.Builder, line: String) {
        var at = 0
        for (m in inline.findAll(line)) {
            out.append(line.substring(at, m.range.first))
            val bold = m.groups[1]?.value ?: m.groups[2]?.value
            if (bold != null) out.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
            else out.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
            at = m.range.last + 1
        }
        out.append(line.substring(at))
    }
}
