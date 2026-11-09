package com.denser.hyphen.ui.internal

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.StyleSets
import com.denser.hyphen.state.HyphenTextState

internal data class OrderedListReplacement(
    val originalMarkerStart: Int,
    val oldMarkerLen: Int,
    val newMarker: String
) {
    val delta: Int get() = newMarker.length - oldMarkerLen
}

internal data class BlockquoteOffsetInfo(
    val start: Int,
    val prefixLen: Int,
    val replacementLen: Int
)

internal object HyphenOffsetMapper {

    /**
     * Pre-classified span data for efficient offset mapping.
     * Cached in [HyphenTextState] and reused across applyMarkdownStyles, InlineContentHost, and drawBlockquotes.
     */
    class ClassifiedSpans(
        state: HyphenTextState,
        indentSpaces: Int = 4,
        val sourceText: String = state.textFieldState.text.toString()
    ) {
        val hasHeadingAnchor: Boolean = false
        val headingAdjustment: Int = 0

        val sortedSpans = state.spans.sortedBy { it.start }

        val replacedSpans = sortedSpans
            .filter { it.style is MarkupStyle.Image || it.style is MarkupStyle.Table || it.style is MarkupStyle.CodeBlock || it.style is MarkupStyle.HorizontalRule }

        private fun isInsideReplaced(span: com.denser.hyphen.model.MarkupStyleRange): Boolean {
            return replacedSpans.any { rep ->
                span.start < rep.end && rep.start < span.end
            }
        }

        val checkboxes = sortedSpans
            .filter { (it.style is MarkupStyle.CheckboxUnchecked || it.style is MarkupStyle.CheckboxChecked) && !isInsideReplaced(it) }

        val blockquotes = sortedSpans
            .filter { it.style is MarkupStyle.Blockquote && !isInsideReplaced(it) }

        val blockquoteInfos: List<BlockquoteOffsetInfo> = blockquotes.map { bq ->
            val safeStart = bq.start.coerceIn(0, sourceText.length)
            var prefixLen = 0
            var gtCount = 0
            val targetLevel = (bq.style as? MarkupStyle.Blockquote)?.level ?: 1
            for (i in safeStart until sourceText.length) {
                val c = sourceText[i]
                if (c == ' ' || c == '\t' || c == '\u00A0') {
                    prefixLen++
                } else if (c == '>') {
                    prefixLen++
                    gtCount++
                    if (gtCount == targetLevel) {
                        if (i + 1 < sourceText.length) {
                            val nextC = sourceText[i + 1]
                            if (nextC == ' ' || nextC == '\u00A0') {
                                prefixLen++
                            }
                        }
                        break
                    }
                } else {
                    break
                }
            }
            val finalPrefixLen = prefixLen.coerceAtLeast(1)
            val replacementLen = 1 // "\uFEFF"; level indentation is done via ParagraphStyle
            BlockquoteOffsetInfo(
                start = bq.start,
                prefixLen = finalPrefixLen,
                replacementLen = replacementLen
            )
        }

        val mentions = sortedSpans
            .filter { it.style is MarkupStyle.Mention && !isInsideReplaced(it) }

        val mentionPrefixStarts: IntArray = mentions
            .filter { m ->
                val charAtStart = sourceText.getOrNull(m.start)
                charAtStart == '@' || charAtStart == '#' || charAtStart == '{'
            }
            .map { it.start }
            .toIntArray()

        val overlaySpans = sortedSpans.filter {
            (it.style is MarkupStyle.Image ||
                    it.style is MarkupStyle.Table ||
                    it.style is MarkupStyle.HorizontalRule ||
                    it.style is MarkupStyle.CodeBlock) ||
                    (!isInsideReplaced(it) && (
                            it.style is MarkupStyle.CheckboxChecked ||
                                    it.style is MarkupStyle.CheckboxUnchecked ||
                                    it.style is MarkupStyle.Link ||
                                    it.style is MarkupStyle.Mention
                            ))
        }

        val orderedListReplacements: List<OrderedListReplacement> =
            computeOrderedListReplacements(sortedSpans.filterNot { isInsideReplaced(it) }, sourceText, indentSpaces)
    }

    private fun computeOrderedListReplacements(
        sortedSpans: List<com.denser.hyphen.model.MarkupStyleRange>,
        sourceText: String,
        indentSpaces: Int
    ): List<OrderedListReplacement> {
        val list = mutableListOf<OrderedListReplacement>()
        val orderedSpans = sortedSpans.filter { it.style is MarkupStyle.OrderedList }
        for (span in orderedSpans) {
            val safeStart = span.start.coerceIn(0, sourceText.length)
            val safeEnd = span.end.coerceIn(safeStart, sourceText.length)
            if (safeStart >= safeEnd) continue

            val lineText = sourceText.substring(safeStart, safeEnd)
            var indentSpacesCount = 0
            for (ch in lineText) {
                when (ch) {
                    ' ', '\u00A0' -> indentSpacesCount += 1
                    '\t' -> indentSpacesCount += indentSpaces
                    else -> break
                }
            }
            val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
            val dotIndexInLine = lineText.indexOf('.', leadingCharsLen)
            if (dotIndexInLine != -1 && dotIndexInLine > leadingCharsLen) {
                val numStr = lineText.substring(leadingCharsLen, dotIndexInLine).trim()
                val number = numStr.toIntOrNull()
                val hasSpaceAfterDot = dotIndexInLine + 1 < lineText.length &&
                        (lineText[dotIndexInLine + 1] == ' ' || lineText[dotIndexInLine + 1] == '\u00A0')

                if (number != null && hasSpaceAfterDot) {
                    val spaceChar = lineText[dotIndexInLine + 1]
                    val level = indentSpacesCount / indentSpaces.coerceAtLeast(1)
                    val newMarkerSymbol = when {
                        level == 0 || level % 3 == 0 -> null
                        level % 3 == 1 -> "${toAlphaMarker(number)}.$spaceChar"
                        else -> "${toRomanMarker(number)}.$spaceChar"
                    }
                    if (newMarkerSymbol != null) {
                        val oldMarkerLen = (dotIndexInLine - leadingCharsLen) + 2
                        val originalMarkerStart = safeStart + leadingCharsLen
                        list.add(
                            OrderedListReplacement(
                                originalMarkerStart = originalMarkerStart,
                                oldMarkerLen = oldMarkerLen,
                                newMarker = newMarkerSymbol
                            )
                        )
                    }
                }
            }
        }
        return list
    }

    fun toVisual(originalOffset: Int, classified: ClassifiedSpans): Int {
        var visualOffset = originalOffset + classified.headingAdjustment

        for (cb in classified.checkboxes) {
            if (cb.start >= originalOffset) break
            val charsBeforePrefix = (originalOffset - cb.start).coerceAtMost(6)
            if (charsBeforePrefix >= 6) {
                visualOffset -= 4
            } else if (charsBeforePrefix >= 3) {
                visualOffset -= (charsBeforePrefix - 1)
            } else {
                visualOffset -= charsBeforePrefix
            }
        }

        for (bq in classified.blockquoteInfos) {
            if (bq.start >= originalOffset) break
            val charsBeforePrefix = (originalOffset - bq.start).coerceAtMost(bq.prefixLen)
            if (charsBeforePrefix >= bq.prefixLen) {
                visualOffset -= (bq.prefixLen - bq.replacementLen)
            } else if (charsBeforePrefix > bq.replacementLen) {
                visualOffset -= (charsBeforePrefix - bq.replacementLen)
            }
        }

        for (mStart in classified.mentionPrefixStarts) {
            if (mStart > originalOffset) break
            visualOffset += 1
        }

        for (item in classified.replacedSpans) {
            if (item.start >= originalOffset) break
            val spanLen = item.end - item.start
            if (spanLen > 1) {
                val charsBefore = (originalOffset - item.start).coerceAtMost(spanLen)
                visualOffset -= (charsBefore - 1).coerceAtLeast(0)
            }
        }

        for (ol in classified.orderedListReplacements) {
            if (ol.originalMarkerStart >= originalOffset) break
            if (originalOffset >= ol.originalMarkerStart + ol.oldMarkerLen) {
                visualOffset += ol.delta
            } else {
                val fraction = (originalOffset - ol.originalMarkerStart).toFloat() / ol.oldMarkerLen
                visualOffset += ((ol.delta) * fraction).toInt()
            }
        }

        return visualOffset
    }

    /** Single-call version using state's cached ClassifiedSpans. */
    fun toVisual(originalOffset: Int, state: HyphenTextState, indentSpaces: Int = 4): Int {
        return toVisual(originalOffset, state.getClassifiedSpans(indentSpaces))
    }

    fun toOriginal(visualOffset: Int, classified: ClassifiedSpans): Int {
        val srcLen = classified.sourceText.length
        if (srcLen == 0) return 0
        var low = 0
        var high = srcLen
        var result = srcLen
        while (low <= high) {
            val mid = (low + high) ushr 1
            val v = toVisual(mid, classified)
            if (v >= visualOffset) {
                result = mid
                high = mid - 1
            } else {
                low = mid + 1
            }
        }
        return result
    }

    fun toOriginal(visualOffset: Int, state: HyphenTextState, indentSpaces: Int = 4): Int {
        return toOriginal(visualOffset, state.getClassifiedSpans(indentSpaces))
    }
}

internal fun toAlphaMarker(num: Int): String {
    if (num <= 0) return "a"
    var n = num
    val sb = StringBuilder()
    while (n > 0) {
        val rem = (n - 1) % 26
        sb.append(('a'.code + rem).toChar())
        n = (n - 1) / 26
    }
    return sb.reverse().toString()
}

internal fun toRomanMarker(num: Int): String {
    if (num <= 0) return "i"
    val values = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
    val symbols = arrayOf("m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i")
    var n = num
    val sb = StringBuilder()
    for (i in values.indices) {
        while (n >= values[i]) {
            n -= values[i]
            sb.append(symbols[i])
        }
    }
    return sb.toString()
}