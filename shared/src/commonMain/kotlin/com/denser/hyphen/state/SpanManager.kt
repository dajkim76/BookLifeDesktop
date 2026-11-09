package com.denser.hyphen.state

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.StyleSets

internal object SpanManager {

    fun shiftSpans(
        currentSpans: List<MarkupStyleRange>,
        changeStart: Int,
        lengthDifference: Int,
        push: Boolean = false
    ): List<MarkupStyleRange> {
        if (lengthDifference == 0) return currentSpans
        val deleteEnd = if (lengthDifference < 0) changeStart - lengthDifference else changeStart

        return currentSpans.mapNotNull { span ->
            val isAtomic = span.style is MarkupStyle.Mention || span.style is MarkupStyle.Link ||
                    span.style is MarkupStyle.Image ||
                    span.style is MarkupStyle.Table ||
                    span.style is MarkupStyle.Passthrough ||
                    span.style is MarkupStyle.Escape ||
                    span.style is MarkupStyle.CodeBlock ||
                    span.style is MarkupStyle.HorizontalRule

            when {
                changeStart > span.end || (changeStart == span.end && (isAtomic || !push)) -> span
                changeStart < span.start || (changeStart == span.start && ((isAtomic && lengthDifference > 0) || push)) -> {
                    if (lengthDifference < 0 && changeStart < span.start && deleteEnd > span.start) {
                        val newEnd = (span.end + lengthDifference).coerceAtLeast(changeStart)
                        if (changeStart == newEnd) null else span.copy(start = changeStart, end = newEnd)
                    } else {
                        val newStart = (span.start + lengthDifference).coerceAtLeast(0)
                        val newEnd = (span.end + lengthDifference).coerceAtLeast(newStart)
                        if (newStart == newEnd) null else span.copy(start = newStart, end = newEnd)
                    }
                }

                else -> {
                    val newEnd = if (lengthDifference < 0 && deleteEnd > span.end) {
                        changeStart
                    } else {
                        span.end + lengthDifference
                    }.coerceAtLeast(span.start)
                    if (span.start == newEnd) null else span.copy(end = newEnd)
                }
            }
        }
    }

    fun mergeSpans(
        existing: List<MarkupStyleRange>,
        markdown: List<MarkupStyleRange>
    ): List<MarkupStyleRange> {
        var currentExisting = existing.filterNot { BlockStyleManager.isBlockStyle(it.style) }
        val inlineMarkdown = markdown.filterNot { BlockStyleManager.isBlockStyle(it.style) }

        inlineMarkdown.forEach { mSpan ->
            val mStart = mSpan.start
            val mEnd = mSpan.end
            if (mSpan.style is MarkupStyle.CustomColor) {
                val overlaps = currentExisting.filter { it.style is MarkupStyle.CustomColor && it.start < mEnd && it.end > mStart }
                if (overlaps.isNotEmpty()) {
                    currentExisting = currentExisting.filterNot { it in overlaps }
                    val carved = mutableListOf<MarkupStyleRange>()
                    overlaps.forEach { span ->
                        if (span.start < mStart) carved.add(span.copy(end = mStart))
                        if (span.end > mEnd) carved.add(span.copy(start = mEnd))
                    }
                    currentExisting = currentExisting + carved
                }
            } else {
                val exactMatches = currentExisting.filter { it.style == mSpan.style && it.start == mStart && it.end == mEnd }
                if (exactMatches.isNotEmpty()) {
                    currentExisting = currentExisting.filterNot { it in exactMatches }
                }
            }
        }

        return consolidateSpans(currentExisting + inlineMarkdown)
    }


    fun consolidateSpans(
        spans: List<MarkupStyleRange>,
        text: CharSequence? = null
    ): List<MarkupStyleRange> {
        val consolidated = mutableListOf<MarkupStyleRange>()
        consolidated.addAll(spans.filter { BlockStyleManager.isBlockStyle(it.style) })

        val inlineSpans = spans.filter { !BlockStyleManager.isBlockStyle(it.style) }

        inlineSpans.groupBy { it.style }.forEach { (style, styleSpans) ->
            val sorted = styleSpans.filter { it.start < it.end }.sortedBy { it.start }
            if (sorted.isEmpty()) return@forEach

            val isAtomic = style is MarkupStyle.Mention || style is MarkupStyle.Link ||
                    style is MarkupStyle.Image ||
                    style is MarkupStyle.Table ||
                    style is MarkupStyle.CheckboxChecked || style is MarkupStyle.CheckboxUnchecked ||
                    style is MarkupStyle.Passthrough ||
                    style is MarkupStyle.Escape ||
                    style is MarkupStyle.CodeBlock ||
                    style is MarkupStyle.HorizontalRule

            if (isAtomic) {
                consolidated.addAll(sorted.distinctBy { Triple(it.start, it.end, it.style) })
                return@forEach
            }

            var currentStart = sorted[0].start
            var currentEnd = sorted[0].end

            for (i in 1 until sorted.size) {
                val span = sorted[i]
                if (span.start <= currentEnd) {
                    currentEnd = maxOf(currentEnd, span.end)
                } else if (text != null && currentEnd <= text.length && span.start <= text.length) {
                    val gap = text.subSequence(currentEnd, span.start)
                    val isSingleNewlineGap = gap.count { it == '\n' } == 1 && gap.all { it.isWhitespace() || it == '\u00A0' }
                    if (isSingleNewlineGap) {
                        currentEnd = span.end
                    } else {
                        consolidated.add(MarkupStyleRange(style, currentStart, currentEnd))
                        currentStart = span.start
                        currentEnd = span.end
                    }
                } else {
                    consolidated.add(MarkupStyleRange(style, currentStart, currentEnd))
                    currentStart = span.start
                    currentEnd = span.end
                }
            }
            consolidated.add(MarkupStyleRange(style, currentStart, currentEnd))
        }
        return consolidated
    }

    fun toggleStyle(
        currentSpans: List<MarkupStyleRange>,
        style: MarkupStyle,
        start: Int,
        end: Int
    ): List<MarkupStyleRange> {
        val actualStart = minOf(start, end)
        val actualEnd = maxOf(start, end)
        if (actualStart >= actualEnd) return currentSpans

        val fullyEncloses = currentSpans.any { it.style == style && it.start <= actualStart && it.end >= actualEnd }
        val newSpans = currentSpans.toMutableList()

        if (fullyEncloses) {
            val overlaps = newSpans.filter { it.style == style && it.start < actualEnd && it.end > actualStart }
            newSpans.removeAll(overlaps)

            overlaps.forEach { span ->
                if (span.start < actualStart) newSpans.add(MarkupStyleRange(style, span.start, actualStart))
                if (span.end > actualEnd) newSpans.add(MarkupStyleRange(style, actualEnd, span.end))
            }
        } else {
            newSpans.add(MarkupStyleRange(style, actualStart, actualEnd))
        }
        return consolidateSpans(newSpans)
    }

    fun applyTypingOverrides(
        currentSpans: List<MarkupStyleRange>,
        activeStyles: List<MarkupStyle>,
        changeOrigin: Int,
        insertEnd: Int
    ): List<MarkupStyleRange> {
        val sanitizedActiveStyles = if (activeStyles.count { it is MarkupStyle.CustomColor } > 1) {
            val lastColor = activeStyles.filterIsInstance<MarkupStyle.CustomColor>().last()
            activeStyles.filterNot { it is MarkupStyle.CustomColor && it != lastColor }
        } else {
            activeStyles
        }

        val newSpans = currentSpans.toMutableList()

        sanitizedActiveStyles.forEach { style ->
            newSpans.add(MarkupStyleRange(style, changeOrigin, insertEnd))
        }

        val customSpans = currentSpans.map { it.style }.filterIsInstance<MarkupStyle.CustomColor>()
        val allKnownStyles = (StyleSets.allInline + customSpans + sanitizedActiveStyles).distinct()
        val inactiveStyles = allKnownStyles.filter { it !in sanitizedActiveStyles }

        inactiveStyles.forEach { style ->
            val overlaps = newSpans.filter { it.style == style && it.start < insertEnd && it.end > changeOrigin }
            newSpans.removeAll(overlaps)
            overlaps.forEach { span ->
                if (span.start < changeOrigin) newSpans.add(MarkupStyleRange(style, span.start, changeOrigin))
                if (span.end > insertEnd) newSpans.add(MarkupStyleRange(style, insertEnd, span.end))
            }
        }
        return consolidateSpans(newSpans)
    }

    fun resolveChangeOrigin(cursorPosition: Int, lengthDifference: Int, textLength: Int): Int {
        val origin = if (lengthDifference > 0) cursorPosition - lengthDifference else cursorPosition
        return origin.coerceIn(0, textLength)
    }
}