package dev.hextane.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * Release notes are Markdown. This covers what changelogs actually use: headings, bullets,
 * **bold**, *italic*, `code`, [links](url) and bare URLs. HTML comments and tags are dropped.
 */
fun markdownToAnnotated(md: String, link: Color, code: Color): AnnotatedString {
    val clean = md.replace("\r", "")
        .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("</?(details|summary|br|p|div|img)[^>]*>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
    return buildAnnotatedString {
        clean.lines().forEachIndexed { i, raw ->
            if (i > 0) append('\n')
            val line = raw.trimEnd()
            val heading = Regex("^#{1,6}\\s+(.*)").find(line)
            val bullet = Regex("^(\\s*)[-*+]\\s+(.*)").find(line)
            when {
                heading != null -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp)) {
                    inline(heading.groupValues[1], link, code)
                }
                bullet != null -> {
                    append(if (bullet.groupValues[1].length >= 2) "    ◦ " else "  • ")
                    inline(bullet.groupValues[2], link, code)
                }
                Regex("^-{3,}$|^\\*{3,}$").matches(line) -> Unit
                else -> inline(line, link, code)
            }
        }
    }
}

private val inlineToken = Regex(
    """\*\*(.+?)\*\*|__(.+?)__|`([^`]+)`|\[([^\]]+)]\(([^)\s]+)\)|(https?://[^\s)]+)|(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?!\*)""",
)

private fun AnnotatedString.Builder.inline(text: String, link: Color, code: Color) {
    var last = 0
    for (m in inlineToken.findAll(text)) {
        append(text.substring(last, m.range.first))
        val g = m.groupValues
        when {
            g[1].isNotEmpty() || g[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { inline(g[1].ifEmpty { g[2] }, link, code) }
            g[3].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = code)) { append(g[3]) }
            g[4].isNotEmpty() -> withLink(LinkAnnotation.Url(g[5], TextLinkStyles(SpanStyle(color = link)))) { append(g[4]) }
            g[6].isNotEmpty() -> withLink(LinkAnnotation.Url(g[6], TextLinkStyles(SpanStyle(color = link)))) {
                // Long compare links read better shortened.
                append(g[6].removePrefix("https://").removePrefix("http://").let { if (it.length > 48) it.take(45) + "…" else it })
            }
            g[7].isNotEmpty() -> withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(g[7]) }
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

/** Release notes, formatted, with tappable links. */
@Composable
fun MarkdownText(md: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val c = MaterialTheme.colorScheme
    val text = remember(md, c.primary, c.surfaceContainerHighest) { markdownToAnnotated(md, c.primary, c.surfaceContainerHighest) }
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
