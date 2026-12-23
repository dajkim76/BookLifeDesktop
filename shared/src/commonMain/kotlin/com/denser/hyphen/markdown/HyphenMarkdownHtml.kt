package com.denser.hyphen.markdown

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.TableData

/**
 * Renders Hyphen Markdown (including custom `--x...--` styles, tables, code blocks,
 * checkboxes, blockquotes, footnotes, and images) into an HTML fragment using
 * [MarkdownProcessor] so output matches the editor/viewer parsing rules.
 */
object HyphenMarkdownHtmlRenderer {

    private val SAFE_LINK_SCHEME_REGEX = Regex("""^(https?|mailto|book):""", RegexOption.IGNORE_CASE)
    private val CHECKBOX_PREFIX_REGEX = Regex("""^[ \t\u00A0]*[\-*+][ \u00A0]\[[ xX]\][ \u00A0]""")
    private val BULLET_PREFIX_REGEX = Regex("""^[ \t\u00A0]*[\-*+•●○■][ \u00A0]""")
    private val ORDERED_PREFIX_REGEX = Regex("""^[ \t\u00A0]*(\d+)\.[ \u00A0]""")
    private val BLOCKQUOTE_PREFIX_REGEX = Regex("""^[ \t\u00A0]*(?:>[ \u00A0]?)+""")

    fun render(
        markdown: String,
        customColorCssResolver: (Char) -> String? = { null },
        imageSrcResolver: (String) -> String = { it },
    ): String {
        if (markdown.isEmpty()) return ""

        val fnResult = FootnoteParser.parse(markdown)
        val bodyMarkdown = fnResult.bodyMarkdown
        val mdResult = MarkdownProcessor.process(rawText = bodyMarkdown, cursorPosition = -1)
        val cleanText = mdResult?.cleanText ?: bodyMarkdown
        val spans = mdResult?.newSpans ?: emptyList()

        val blockSpans = spans
            .filter {
                it.style is MarkupStyle.Image ||
                    it.style is MarkupStyle.Table ||
                    it.style is MarkupStyle.CodeBlock ||
                    it.style is MarkupStyle.HorizontalRule
            }
            .sortedBy { it.start }

        val sb = StringBuilder()
        var cursor = 0
        for (block in blockSpans) {
            if (block.start < cursor) continue
            if (block.start > cursor) {
                renderTextSegment(
                    sb = sb,
                    text = cleanText,
                    rangeStart = cursor,
                    rangeEnd = block.start.coerceAtMost(cleanText.length),
                    spans = spans,
                    customColorCssResolver = customColorCssResolver,
                    imageSrcResolver = imageSrcResolver,
                )
            }
            when (val style = block.style) {
                is MarkupStyle.Image -> {
                    sb.append(renderImage(style, imageSrcResolver))
                }
                is MarkupStyle.CodeBlock -> {
                    val langAttr = style.language.trim()
                        .takeIf { it.isNotEmpty() }
                        ?.let { " class=\"language-${escapeHtmlAttr(it)}\"" }
                        .orEmpty()
                    sb.append("<pre class=\"md-code-block\"><code")
                        .append(langAttr)
                        .append(">")
                        .append(escapeHtml(style.content))
                        .append("</code></pre>")
                }
                is MarkupStyle.Table -> {
                    sb.append(
                        renderTable(
                            table = style.data,
                            customColorCssResolver = customColorCssResolver,
                            imageSrcResolver = imageSrcResolver,
                        ),
                    )
                }
                is MarkupStyle.HorizontalRule -> {
                    sb.append("<hr class=\"md-hr\"/>")
                }
                else -> Unit
            }
            cursor = block.end.coerceIn(cursor, cleanText.length)
        }

        if (cursor < cleanText.length) {
            renderTextSegment(
                sb = sb,
                text = cleanText,
                rangeStart = cursor,
                rangeEnd = cleanText.length,
                spans = spans,
                customColorCssResolver = customColorCssResolver,
                imageSrcResolver = imageSrcResolver,
            )
        }

        if (fnResult.footnotes.isNotEmpty()) {
            sb.append("<section class=\"md-footnotes\"><hr class=\"md-hr\"/><ol>")
            fnResult.footnotes.forEach { fn ->
                sb.append("<li id=\"fn-")
                    .append(escapeHtmlAttr(fn.id))
                    .append("\">")
                    .append(
                        render(
                            markdown = fn.content,
                            customColorCssResolver = customColorCssResolver,
                            imageSrcResolver = imageSrcResolver,
                        ),
                    )
                    .append("</li>")
            }
            sb.append("</ol></section>")
        }

        return sb.toString()
    }

    private data class LineInfo(
        val start: Int,
        val end: Int,
        val raw: String,
    )

    private fun renderTextSegment(
        sb: StringBuilder,
        text: String,
        rangeStart: Int,
        rangeEnd: Int,
        spans: List<MarkupStyleRange>,
        customColorCssResolver: (Char) -> String?,
        imageSrcResolver: (String) -> String,
    ) {
        if (rangeStart >= rangeEnd) return
        val lines = splitLinesWithOffsets(text, rangeStart, rangeEnd)
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val lineSpans = spans.filter { it.start < line.end && it.end > line.start }

            val headingLevel = headingLevelOf(lineSpans)
            val bqLevel = lineSpans.mapNotNull { (it.style as? MarkupStyle.Blockquote)?.level }.maxOrNull() ?: 0
            val isCheckboxUnchecked = lineSpans.any { it.style is MarkupStyle.CheckboxUnchecked }
            val isCheckboxChecked = lineSpans.any { it.style is MarkupStyle.CheckboxChecked }
            val isBullet = !isCheckboxUnchecked && !isCheckboxChecked && lineSpans.any { it.style is MarkupStyle.BulletList }
            val isOrdered = !isCheckboxUnchecked && !isCheckboxChecked && lineSpans.any { it.style is MarkupStyle.OrderedList }

            when {
                line.raw.isEmpty() -> {
                    if (i > 0 && i < lines.lastIndex) {
                        sb.append("<div class=\"md-spacer\"></div>")
                    }
                    i++
                }
                headingLevel != null -> {
                    sb.append("<h").append(headingLevel).append(" class=\"md-h").append(headingLevel).append("\">")
                    appendInlineHtml(sb, text, line.start, line.end, lineSpans, customColorCssResolver)
                    sb.append("</h").append(headingLevel).append(">")
                    i++
                }
                bqLevel > 0 -> {
                    val groupStart = i
                    while (i < lines.size) {
                        val lSpans = spans.filter { it.start < lines[i].end && it.end > lines[i].start }
                        if (lSpans.none { it.style is MarkupStyle.Blockquote }) break
                        i++
                    }
                    sb.append("<blockquote class=\"md-blockquote md-bq-").append(bqLevel).append("\">")
                    for (j in groupStart until i) {
                        val bqLine = lines[j]
                        val bqSpans = spans.filter { it.start < bqLine.end && it.end > bqLine.start }
                        val prefixLen = BLOCKQUOTE_PREFIX_REGEX.find(bqLine.raw)?.value?.length ?: 0
                        val contentStart = (bqLine.start + prefixLen).coerceAtMost(bqLine.end)
                        if (j > groupStart) sb.append("<br/>")
                        appendInlineHtml(sb, text, contentStart, bqLine.end, bqSpans, customColorCssResolver)
                    }
                    sb.append("</blockquote>")
                }
                isCheckboxUnchecked || isCheckboxChecked -> {
                    sb.append("<div class=\"md-checkbox-list\">")
                    while (i < lines.size) {
                        val cbLine = lines[i]
                        val cbSpans = spans.filter { it.start < cbLine.end && it.end > cbLine.start }
                        val unchecked = cbSpans.any { it.style is MarkupStyle.CheckboxUnchecked }
                        val checked = cbSpans.any { it.style is MarkupStyle.CheckboxChecked }
                        if (!unchecked && !checked) break
                        val prefixLen = CHECKBOX_PREFIX_REGEX.find(cbLine.raw)?.value?.length ?: 0
                        val contentStart = (cbLine.start + prefixLen).coerceAtMost(cbLine.end)
                        val indentPx = leadingIndentPx(cbLine.raw)
                        val styleAttr = if (indentPx > 0) " style=\"padding-left:${indentPx}px\"" else ""
                        val checkedAttr = if (checked) " checked" else ""
                        val labelClass = if (checked) " class=\"md-checkbox-checked\"" else ""
                        sb.append("<div class=\"md-checkbox-item\"").append(styleAttr).append(">")
                        sb.append("<input type=\"checkbox\" disabled").append(checkedAttr).append("/>")
                        sb.append("<span").append(labelClass).append(">")
                        appendInlineHtml(sb, text, contentStart, cbLine.end, cbSpans, customColorCssResolver)
                        sb.append("</span></div>")
                        i++
                    }
                    sb.append("</div>")
                }
                isBullet -> {
                    sb.append("<ul class=\"md-ul\">")
                    while (i < lines.size) {
                        val li = lines[i]
                        val liSpans = spans.filter { it.start < li.end && it.end > li.start }
                        val isCb = liSpans.any { it.style is MarkupStyle.CheckboxUnchecked || it.style is MarkupStyle.CheckboxChecked }
                        if (isCb || liSpans.none { it.style is MarkupStyle.BulletList }) break
                        val prefixLen = BULLET_PREFIX_REGEX.find(li.raw)?.value?.length ?: 0
                        val contentStart = (li.start + prefixLen).coerceAtMost(li.end)
                        val indentPx = leadingIndentPx(li.raw)
                        val styleAttr = if (indentPx > 0) " style=\"margin-left:${indentPx}px\"" else ""
                        sb.append("<li").append(styleAttr).append(">")
                        appendInlineHtml(sb, text, contentStart, li.end, liSpans, customColorCssResolver)
                        sb.append("</li>")
                        i++
                    }
                    sb.append("</ul>")
                }
                isOrdered -> {
                    sb.append("<ol class=\"md-ol\">")
                    while (i < lines.size) {
                        val li = lines[i]
                        val liSpans = spans.filter { it.start < li.end && it.end > li.start }
                        if (liSpans.none { it.style is MarkupStyle.OrderedList }) break
                        val match = ORDERED_PREFIX_REGEX.find(li.raw)
                        val prefixLen = match?.value?.length ?: 0
                        val numAttr = match?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }
                            ?.let { " value=\"${escapeHtmlAttr(it)}\"" }
                            .orEmpty()
                        val contentStart = (li.start + prefixLen).coerceAtMost(li.end)
                        val indentPx = leadingIndentPx(li.raw)
                        val styleAttr = if (indentPx > 0) " style=\"margin-left:${indentPx}px\"" else ""
                        sb.append("<li").append(numAttr).append(styleAttr).append(">")
                        appendInlineHtml(sb, text, contentStart, li.end, liSpans, customColorCssResolver)
                        sb.append("</li>")
                        i++
                    }
                    sb.append("</ol>")
                }
                else -> {
                    sb.append("<p class=\"md-p\">")
                    var first = true
                    while (i < lines.size) {
                        val pLine = lines[i]
                        if (pLine.raw.isEmpty()) break
                        val pSpans = spans.filter { it.start < pLine.end && it.end > pLine.start }
                        if (
                            headingLevelOf(pSpans) != null ||
                            pSpans.any {
                                it.style is MarkupStyle.Blockquote ||
                                    it.style is MarkupStyle.BulletList ||
                                    it.style is MarkupStyle.OrderedList ||
                                    it.style is MarkupStyle.CheckboxUnchecked ||
                                    it.style is MarkupStyle.CheckboxChecked
                            }
                        ) {
                            break
                        }
                        if (!first) sb.append("<br/>")
                        first = false
                        appendInlineHtml(sb, text, pLine.start, pLine.end, pSpans, customColorCssResolver)
                        i++
                    }
                    sb.append("</p>")
                }
            }
        }
    }

    private fun splitLinesWithOffsets(text: String, rangeStart: Int, rangeEnd: Int): List<LineInfo> {
        val result = mutableListOf<LineInfo>()
        var lineStart = rangeStart
        var i = rangeStart
        while (i < rangeEnd) {
            if (text[i] == '\n') {
                val rawEnd = if (i > lineStart && text[i - 1] == '\r') i - 1 else i
                result.add(LineInfo(lineStart, rawEnd, text.substring(lineStart, rawEnd)))
                lineStart = i + 1
            }
            i++
        }
        if (lineStart < rangeEnd) {
            val rawEnd = if (rangeEnd > lineStart && text[rangeEnd - 1] == '\r') rangeEnd - 1 else rangeEnd
            result.add(LineInfo(lineStart, rawEnd, text.substring(lineStart, rawEnd)))
        }
        return result
    }

    private fun leadingIndentPx(raw: String): Int {
        var cols = 0
        for (ch in raw) {
            when (ch) {
                ' ' -> cols += 1
                '\t' -> cols += 4
                else -> break
            }
        }
        return (cols / 2) * 18
    }

    private fun headingLevelOf(spans: List<MarkupStyleRange>): Int? {
        for (span in spans) {
            when (span.style) {
                MarkupStyle.H1 -> return 1
                MarkupStyle.H2 -> return 2
                MarkupStyle.H3 -> return 3
                MarkupStyle.H4 -> return 4
                MarkupStyle.H5 -> return 5
                MarkupStyle.H6 -> return 6
                else -> Unit
            }
        }
        return null
    }

    private fun appendInlineHtml(
        sb: StringBuilder,
        text: String,
        start: Int,
        end: Int,
        spans: List<MarkupStyleRange>,
        customColorCssResolver: (Char) -> String?,
    ) {
        if (start >= end) return
        val inlineSpans = spans.filter { it.start < end && it.end > start && isInlineStyle(it.style) }
        if (inlineSpans.isEmpty()) {
            sb.append(escapeHtml(text.substring(start, end)))
            return
        }

        val boundaries = mutableListOf(start, end)
        for (span in inlineSpans) {
            boundaries.add(span.start.coerceIn(start, end))
            boundaries.add(span.end.coerceIn(start, end))
        }
        val points = boundaries.distinct().sorted()

        for (idx in 0 until points.lastIndex) {
            val segStart = points[idx]
            val segEnd = points[idx + 1]
            if (segStart >= segEnd) continue

            val active = inlineSpans
                .filter { it.start <= segStart && it.end >= segEnd }
                .sortedBy { inlineTagOrder(it.style) }

            val openTags = mutableListOf<String>()
            val closeTags = mutableListOf<String>()
            for (span in active) {
                val pair = htmlTagsForInline(span.style, customColorCssResolver) ?: continue
                openTags.add(pair.first)
                closeTags.add(pair.second)
            }

            openTags.forEach { sb.append(it) }
            sb.append(escapeHtml(text.substring(segStart, segEnd)))
            for (j in closeTags.lastIndex downTo 0) {
                sb.append(closeTags[j])
            }
        }
    }

    private fun isInlineStyle(style: MarkupStyle): Boolean = when (style) {
        MarkupStyle.Bold,
        MarkupStyle.Italic,
        MarkupStyle.Underline,
        MarkupStyle.Strikethrough,
        MarkupStyle.InlineCode,
        MarkupStyle.Highlight,
        MarkupStyle.Superscript,
        MarkupStyle.Subscript,
        is MarkupStyle.Link,
        is MarkupStyle.Mention,
        is MarkupStyle.CustomColor,
        -> true
        else -> false
    }

    private fun inlineTagOrder(style: MarkupStyle): Int = when (style) {
        is MarkupStyle.Link -> 10
        is MarkupStyle.Mention -> 15
        MarkupStyle.Bold -> 20
        MarkupStyle.Italic -> 30
        MarkupStyle.Underline, MarkupStyle.Strikethrough, MarkupStyle.Highlight, is MarkupStyle.CustomColor -> 40
        MarkupStyle.Superscript, MarkupStyle.Subscript -> 45
        MarkupStyle.InlineCode -> 50
        else -> 60
    }

    private fun htmlTagsForInline(
        style: MarkupStyle,
        customColorCssResolver: (Char) -> String?,
    ): Pair<String, String>? = when (style) {
        MarkupStyle.Bold -> "<strong>" to "</strong>"
        MarkupStyle.Italic -> "<em>" to "</em>"
        MarkupStyle.Underline -> "<u>" to "</u>"
        MarkupStyle.Strikethrough -> "<s>" to "</s>"
        MarkupStyle.InlineCode -> "<code class=\"md-inline-code\">" to "</code>"
        MarkupStyle.Highlight -> "<mark class=\"md-highlight\">" to "</mark>"
        MarkupStyle.Superscript -> "<sup>" to "</sup>"
        MarkupStyle.Subscript -> "<sub>" to "</sub>"
        is MarkupStyle.Link -> {
            val trimmed = style.url.trim()
            if (SAFE_LINK_SCHEME_REGEX.containsMatchIn(trimmed)) {
                "<a href=\"${escapeHtmlAttr(trimmed)}\" target=\"_blank\" rel=\"noopener noreferrer\">" to "</a>"
            } else {
                "<span class=\"md-link\">" to "</span>"
            }
        }
        is MarkupStyle.Mention -> "<span class=\"md-mention\">" to "</span>"
        is MarkupStyle.CustomColor -> {
            val css = customColorCssResolver(style.colorCode)?.trim().orEmpty()
            if (css.isNotEmpty()) {
                "<span class=\"md-custom-style\" style=\"${escapeHtmlAttr(css)}\">" to "</span>"
            } else {
                null
            }
        }
        else -> null
    }

    private fun renderImage(
        image: MarkupStyle.Image,
        imageSrcResolver: (String) -> String,
    ): String {
        val resolvedSrc = imageSrcResolver(image.url)
        val styles = mutableListOf("max-width:100%", "height:auto", "border-radius:6px")
        image.width?.takeIf { it > 0 }?.let { styles.add("width:${it}px") }
        image.height?.takeIf { it > 0 }?.let { styles.add("height:${it}px") }
        return buildString {
            append("<div class=\"md-image-wrap\"><img src=\"")
            append(escapeHtmlAttr(resolvedSrc))
            append("\" alt=\"")
            append(escapeHtmlAttr(image.alt))
            append("\" style=\"")
            append(styles.joinToString(";"))
            append("\"/></div>")
        }
    }

    private fun renderTable(
        table: TableData,
        customColorCssResolver: (Char) -> String?,
        imageSrcResolver: (String) -> String,
    ): String {
        val sb = StringBuilder()
        sb.append("<table class=\"md-table\">")
        if (table.headers.isNotEmpty()) {
            sb.append("<thead><tr>")
            table.headers.forEach { cell ->
                sb.append("<th>")
                appendTableCellHtml(sb, cell, customColorCssResolver, imageSrcResolver)
                sb.append("</th>")
            }
            sb.append("</tr></thead>")
        }
        if (table.rows.isNotEmpty()) {
            sb.append("<tbody>")
            table.rows.forEach { row ->
                sb.append("<tr>")
                row.forEach { cell ->
                    sb.append("<td>")
                    appendTableCellHtml(sb, cell, customColorCssResolver, imageSrcResolver)
                    sb.append("</td>")
                }
                sb.append("</tr>")
            }
            sb.append("</tbody>")
        }
        sb.append("</table>")
        return sb.toString()
    }

    private fun appendTableCellHtml(
        sb: StringBuilder,
        cell: String,
        customColorCssResolver: (Char) -> String?,
        imageSrcResolver: (String) -> String,
    ) {
        if (cell.isEmpty()) return
        val lines = cell.split('\n')
        lines.forEachIndexed { idx, line ->
            if (idx > 0) sb.append("<br/>")
            val parsed = MarkdownProcessor.process(rawText = line, cursorPosition = -1, inlineOnly = true)
            val clean = parsed?.cleanText ?: line
            val spans = parsed?.newSpans ?: emptyList()
            appendInlineHtml(sb, clean, 0, clean.length, spans, customColorCssResolver)
        }
    }

    internal fun escapeHtml(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                else -> append(ch)
            }
        }
    }

    internal fun escapeHtmlAttr(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }
}
