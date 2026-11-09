package com.denser.hyphen.markdown

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.StyleSets
import com.denser.hyphen.state.SpanManager

object MarkdownSerializer {
    private data class Insertion(
        val index: Int,
        val symbol: String,
        val isClosing: Boolean,
        val priority: Int
    )

    private fun getStylePriority(style: MarkupStyle): Int = when (style) {
        is MarkupStyle.H1, is MarkupStyle.H2, is MarkupStyle.H3,
        is MarkupStyle.H4, is MarkupStyle.H5, is MarkupStyle.H6 -> 10

        is MarkupStyle.Bold -> 20
        is MarkupStyle.Italic -> 30
        is MarkupStyle.Superscript, is MarkupStyle.Subscript -> 35
        is MarkupStyle.Strikethrough, is MarkupStyle.Underline, is MarkupStyle.Highlight, is MarkupStyle.CustomColor -> 40
        is MarkupStyle.Link, is MarkupStyle.Mention, is MarkupStyle.Image -> 50
        is MarkupStyle.InlineCode -> 100
        else -> 200
    }

    fun serialize(text: String, spans: List<MarkupStyleRange>, start: Int, end: Int): String {
        if (start >= end) return ""

        val safeStart = start.coerceIn(0, text.length)
        val safeEnd = end.coerceIn(safeStart, text.length)
        val selectedText = text.substring(safeStart, safeEnd)

        val selectedSpans = spans.mapNotNull { span ->
            val intersectStart = maxOf(safeStart, span.start)
            val intersectEnd = minOf(safeEnd, span.end)

            if (intersectStart < intersectEnd) {
                MarkupStyleRange(
                    style = span.style,
                    start = intersectStart - safeStart,
                    end = intersectEnd - safeStart
                )
            } else null
        }

        return serialize(selectedText, selectedSpans)
    }

    fun serialize(text: String, spans: List<MarkupStyleRange>): String {
        var currentText = text
        var activeSpans = spans.filter { it.style !is MarkupStyle.Passthrough && it.style !is MarkupStyle.Escape }
        val passthroughSpans = spans
            .filter { it.style is MarkupStyle.Passthrough || it.style is MarkupStyle.Escape }
            .sortedByDescending { it.start }

        for (pSpan in passthroughSpans) {
            val raw = when (val style = pSpan.style) {
                is MarkupStyle.Passthrough -> style.rawMarkdown
                is MarkupStyle.Escape -> style.raw
                else -> ""
            }
            val safeStart = pSpan.start.coerceIn(0, currentText.length)
            val safeEnd = pSpan.end.coerceIn(safeStart, currentText.length)
            val diff = raw.length - (safeEnd - safeStart)
            currentText = currentText.replaceRange(safeStart, safeEnd, raw)
            if (diff != 0) {
                activeSpans = activeSpans.map { span ->
                    val newStart = when {
                        span.start <= safeStart -> span.start
                        span.start >= safeEnd -> span.start + diff
                        else -> safeStart + raw.length
                    }
                    val newEnd = when {
                        span.end <= safeStart -> span.end
                        span.end >= safeEnd -> span.end + diff
                        else -> safeStart + raw.length
                    }
                    if (newStart < newEnd) span.copy(start = newStart, end = newEnd) else span
                }
            }
        }

        val builder = StringBuilder(currentText)

        val insertions = mutableListOf<Insertion>()

        for (span in activeSpans) {
            var safeEnd = span.end
            if (span.style in StyleSets.allInline || span.style is MarkupStyle.CustomColor) {
                while (safeEnd > span.start && (currentText.getOrNull(safeEnd - 1) == '\n' || currentText.getOrNull(safeEnd - 1) == '\r')) {
                    safeEnd--
                }
            }
            if (span.start >= safeEnd) continue

            val isAutolinkUri = span.style is MarkupStyle.Link && run {
                val spanText = currentText.substring(span.start, safeEnd)
                spanText == span.style.url && MarkdownConstants.AUTOLINK_URI_CONTENT_REGEX.matches(spanText)
            }
            val isAutolinkEmail = span.style is MarkupStyle.Link && run {
                val spanText = currentText.substring(span.start, safeEnd)
                span.style.url == "mailto:$spanText" && MarkdownConstants.AUTOLINK_EMAIL_CONTENT_REGEX.matches(spanText)
            }

            val startSymbol = when {
                isAutolinkUri || isAutolinkEmail -> "<"
                span.style is MarkupStyle.Bold -> "**"
                span.style is MarkupStyle.Italic -> "*"
                span.style is MarkupStyle.Underline -> "__"
                span.style is MarkupStyle.Strikethrough -> "~~"
                span.style is MarkupStyle.Highlight -> "=="
                span.style is MarkupStyle.Superscript -> "^"
                span.style is MarkupStyle.Subscript -> "~"
                span.style is MarkupStyle.InlineCode -> "`"
                span.style is MarkupStyle.H1 -> "# "
                span.style is MarkupStyle.H2 -> "## "
                span.style is MarkupStyle.H3 -> "### "
                span.style is MarkupStyle.H4 -> "#### "
                span.style is MarkupStyle.H5 -> "##### "
                span.style is MarkupStyle.H6 -> "###### "
                span.style is MarkupStyle.CustomColor -> "--${span.style.colorCode}"
                span.style is MarkupStyle.Link -> "["
                span.style is MarkupStyle.Mention -> "["
                span.style is MarkupStyle.Image -> "!["
                else -> null
            }

            val endSymbol = when {
                isAutolinkUri || isAutolinkEmail -> ">"
                span.style in StyleSets.allHeadings -> ""
                span.style is MarkupStyle.CustomColor -> "--"
                span.style is MarkupStyle.Link -> "](${span.style.url})"
                span.style is MarkupStyle.Mention -> "](${span.style.scheme}:${span.style.id})"
                span.style is MarkupStyle.Image -> "](${span.style.url})"
                else -> startSymbol
            }

            if (startSymbol != null) {
                val priority = getStylePriority(span.style)
                insertions.add(Insertion(span.start, startSymbol, isClosing = false, priority))
                if (endSymbol != null && endSymbol.isNotEmpty()) {
                    insertions.add(Insertion(safeEnd, endSymbol, isClosing = true, priority))
                }
            }
        }

        insertions.sortWith(Comparator { a, b ->
            if (a.index != b.index) {
                // Primary sort: index DESCENDING (insert from end to start)
                b.index.compareTo(a.index)
            } else if (a.isClosing != b.isClosing) {
                // Secondary sort: Openings before Closings in the list
                // (Closing inserted last -> ends up on the left: "] [")
                a.isClosing.compareTo(b.isClosing)
            } else {
                // Tertiary sort: Priority
                if (a.isClosing) {
                    // For Closings: Outer (lower priority) before Inner (higher priority) in list
                    // (Inner inserted last -> ends up on the left: "Inner Outer")
                    a.priority.compareTo(b.priority)
                } else {
                    // For Openings: Inner (higher priority) before Outer (lower priority) in list
                    // (Outer inserted last -> ends up on the left: "Outer Inner")
                    b.priority.compareTo(a.priority)
                }
            }
        })

        for (insertion in insertions) {
            val safeIndex = insertion.index.coerceIn(0, builder.length)
            builder.insert(safeIndex, insertion.symbol)
        }

        return builder.toString()
    }
}