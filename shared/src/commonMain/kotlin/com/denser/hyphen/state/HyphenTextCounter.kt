package com.denser.hyphen.state

import com.denser.hyphen.markdown.MarkdownProcessor
import com.denser.hyphen.model.HyphenTextCounts
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.TableData
import com.denser.hyphen.model.TriggerConfig

/**
 * Computes line, word, and character counts from visible document body text,
 * excluding Markdown formatting syntax and block chrome such as list bullets,
 * checkbox prefixes, blockquote prefixes, horizontal rules, image placeholders,
 * code fences, and table delimiters.
 */
object HyphenTextCounter {
    private val CHECKBOX_PREFIX_REGEX = Regex("""^[ \t\u00A0]*[\-*+][ \u00A0]\[[ xX]\][ \u00A0]""")
    private val BULLET_PREFIX_REGEX = Regex("""^[ \t\u00A0]*[\-*+•●○■][ \u00A0]""")
    private val ORDERED_PREFIX_REGEX = Regex("""^[ \t\u00A0]*\d+\.[ \u00A0]""")
    private val BLOCKQUOTE_PREFIX_REGEX = Regex("""^[ \t\u00A0]*(?:>[ \u00A0]?){1,3}[ \u00A0]?""")

    private data class NormalLineResult(
        val skipLine: Boolean,
        val text: String,
    )

    /**
     * Computes counts for [state], supporting both rich editor mode and active raw-Markdown mode.
     */
    fun count(state: HyphenTextState): HyphenTextCounts {
        val raw = state.currentRawMarkdown
        return if (raw != null) {
            countMarkdown(raw, state.triggerConfigs)
        } else {
            count(text = state.text, spans = state.spans.toList())
        }
    }

    /**
     * Parses [markdown] via [MarkdownProcessor] and computes visible body counts.
     */
    fun countMarkdown(
        markdown: String,
        triggerConfigs: List<TriggerConfig> = emptyList(),
    ): HyphenTextCounts {
        if (markdown.isEmpty()) return HyphenTextCounts()
        val result = MarkdownProcessor.process(markdown, 0, triggerConfigs)
        return if (result != null) {
            count(
                text = result.cleanText.replace('\u00A0', ' '),
                spans = SpanManager.consolidateSpans(result.newSpans)
            )
        } else {
            count(text = markdown.replace('\u00A0', ' '), spans = emptyList())
        }
    }

    /**
     * Computes counts directly from already-plain [text] without Markdown stripping.
     */
    fun countPlainText(text: String): HyphenTextCounts {
        if (text.isEmpty()) return HyphenTextCounts()
        return countExtractedLines(text.split('\n'))
    }

    internal fun count(text: String, spans: List<MarkupStyleRange>): HyphenTextCounts {
        if (text.isEmpty()) return HyphenTextCounts()
        return countExtractedLines(extractVisibleLines(text, spans))
    }

    private fun extractVisibleLines(text: String, spans: List<MarkupStyleRange>): List<String> {
        val opaqueSpans = spans
            .asSequence()
            .filter { isOpaqueSpan(it.style) }
            .sortedBy { it.start }
            .fold(mutableListOf<MarkupStyleRange>()) { acc, span ->
                val s = span.start.coerceIn(0, text.length)
                val e = span.end.coerceIn(s, text.length)
                val prev = acc.lastOrNull()
                if (s < e && (prev == null || s >= prev.end)) {
                    acc.add(span.copy(start = s, end = e))
                }
                acc
            }

        val blockSpans = spans.filter { isStrippableBlockStyle(it.style) }
        val lines = mutableListOf<String>()
        var pos = 0
        var opaqueIndex = 0
        var previousLineSkippedOpaque = false

        while (pos <= text.length) {
            if (pos == text.length) {
                if (text.endsWith('\n') && !previousLineSkippedOpaque) {
                    lines.add("")
                }
                break
            }

            val nextNewline = text.indexOf('\n', pos)
            val lineEnd = if (nextNewline == -1) text.length else nextNewline

            while (opaqueIndex < opaqueSpans.size && opaqueSpans[opaqueIndex].end <= pos) {
                opaqueIndex++
            }

            val currentOpaque = opaqueSpans.getOrNull(opaqueIndex)
            if (currentOpaque != null && currentOpaque.start <= lineEnd &&
                (currentOpaque.style is MarkupStyle.CodeBlock || currentOpaque.style is MarkupStyle.Table)
            ) {
                val prefixText = if (currentOpaque.start > pos) {
                    text.substring(pos, currentOpaque.start)
                } else {
                    ""
                }
                if (prefixText.isNotEmpty()) {
                    lines.add(stripLineBlockPrefix(prefixText, pos, currentOpaque.start, blockSpans))
                }

                val blockText = extractOpaqueBlockText(currentOpaque.style)
                if (blockText.isNotEmpty()) {
                    lines.addAll(blockText.split('\n'))
                }

                val afterEnd = currentOpaque.end
                val endLineNl = text.indexOf('\n', afterEnd)
                val endLineEnd = if (endLineNl == -1) text.length else endLineNl
                val suffixText = if (afterEnd < endLineEnd) {
                    text.substring(afterEnd, endLineEnd)
                } else {
                    ""
                }
                if (suffixText.isNotEmpty()) {
                    lines.add(stripLineBlockPrefix(suffixText, afterEnd, endLineEnd, blockSpans))
                    previousLineSkippedOpaque = false
                } else {
                    previousLineSkippedOpaque = blockText.isEmpty() && prefixText.isEmpty()
                }
                opaqueIndex++
                pos = endLineEnd + 1
                continue
            }

            val lineResult = extractNormalLine(pos, lineEnd, text, opaqueSpans, opaqueIndex, blockSpans)
            if (lineResult.skipLine) {
                previousLineSkippedOpaque = true
            } else {
                lines.add(lineResult.text)
                previousLineSkippedOpaque = false
            }
            pos = lineEnd + 1
        }

        return lines
    }

    private fun extractNormalLine(
        lineStart: Int,
        lineEnd: Int,
        text: String,
        opaqueSpans: List<MarkupStyleRange>,
        startOpaqueIndex: Int,
        blockSpans: List<MarkupStyleRange>,
    ): NormalLineResult {
        if (lineStart >= lineEnd) {
            return NormalLineResult(skipLine = false, text = "")
        }

        val sb = StringBuilder()
        var cursor = lineStart
        var removedOpaqueCount = 0
        var idx = startOpaqueIndex

        while (idx < opaqueSpans.size) {
            val op = opaqueSpans[idx]
            if (op.start >= lineEnd) break
            if (op.end > lineStart && op.start < lineEnd) {
                if (op.start > cursor) {
                    sb.append(text, cursor, op.start)
                }
                removedOpaqueCount++
                cursor = maxOf(cursor, minOf(op.end, lineEnd))
            }
            idx++
        }
        if (cursor < lineEnd) {
            sb.append(text, cursor, lineEnd)
        }

        val rawWithoutOpaque = sb.toString()
        if (removedOpaqueCount > 0 && rawWithoutOpaque.isBlank()) {
            return NormalLineResult(skipLine = true, text = "")
        }

        val cleaned = stripLineBlockPrefix(rawWithoutOpaque, lineStart, lineEnd, blockSpans)
        return NormalLineResult(skipLine = false, text = cleaned)
    }

    private fun stripLineBlockPrefix(
        lineText: String,
        lineStart: Int,
        lineEnd: Int,
        blockSpans: List<MarkupStyleRange>,
    ): String {
        if (lineText.isEmpty()) return lineText
        val lineBlocks = blockSpans.filter { it.start < lineEnd && it.end > lineStart }
        if (lineBlocks.isEmpty()) return lineText

        var result = lineText
        if (lineBlocks.any { it.style is MarkupStyle.Blockquote }) {
            result = result.replaceFirst(BLOCKQUOTE_PREFIX_REGEX, "")
        }
        if (lineBlocks.any { it.style is MarkupStyle.CheckboxUnchecked || it.style is MarkupStyle.CheckboxChecked }) {
            result = result.replaceFirst(CHECKBOX_PREFIX_REGEX, "")
        } else if (lineBlocks.any { it.style is MarkupStyle.BulletList }) {
            result = result.replaceFirst(BULLET_PREFIX_REGEX, "")
        } else if (lineBlocks.any { it.style is MarkupStyle.OrderedList }) {
            result = result.replaceFirst(ORDERED_PREFIX_REGEX, "")
        }
        return result
    }

    private fun extractOpaqueBlockText(style: MarkupStyle): String {
        return when (style) {
            is MarkupStyle.CodeBlock -> style.content.trimEnd('\n', '\r')
            is MarkupStyle.Table -> extractTableText(style.data)
            else -> ""
        }
    }

    private fun extractTableText(data: TableData): String {
        val rowLines = buildList {
            val headerLine = data.headers
                .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
                .joinToString(" ")
            if (headerLine.isNotEmpty()) add(headerLine)

            for (row in data.rows) {
                val rowLine = row
                    .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
                    .joinToString(" ")
                if (rowLine.isNotEmpty()) add(rowLine)
            }
        }
        return rowLines.joinToString("\n")
    }

    private fun isOpaqueSpan(style: MarkupStyle): Boolean {
        return style is MarkupStyle.CodeBlock ||
            style is MarkupStyle.Table ||
            style is MarkupStyle.HorizontalRule ||
            style is MarkupStyle.Image
    }

    private fun isStrippableBlockStyle(style: MarkupStyle): Boolean {
        return style is MarkupStyle.Blockquote ||
            style is MarkupStyle.CheckboxUnchecked ||
            style is MarkupStyle.CheckboxChecked ||
            style is MarkupStyle.BulletList ||
            style is MarkupStyle.OrderedList
    }

    private fun countExtractedLines(lines: List<String>): HyphenTextCounts {
        if (lines.isEmpty()) return HyphenTextCounts()
        var wordCount = 0
        var charCount = 0
        var charCountWithoutSpaces = 0

        for (line in lines) {
            var inWord = false
            for (c in line) {
                if (c == '\r') continue
                charCount++
                if (c.isWhitespace()) {
                    inWord = false
                } else {
                    charCountWithoutSpaces++
                    if (!inWord) {
                        wordCount++
                        inWord = true
                    }
                }
            }
        }

        return HyphenTextCounts(
            lineCount = lines.size,
            wordCount = wordCount,
            charCount = charCount,
            charCountWithoutSpaces = charCountWithoutSpaces,
        )
    }
}
