package com.denser.hyphen.state

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.StyleSets

internal object BlockStyleManager {

    fun isBlockStyle(style: MarkupStyle): Boolean {
        return StyleSets.isBlock(style)
    }

    fun parseBlockSpanForLine(text: CharSequence, lineStart: Int, lineEnd: Int): MarkupStyleRange? {
        if (lineStart >= lineEnd) return null

        var firstNonWs = lineStart
        while (firstNonWs < lineEnd) {
            val c = text[firstNonWs]
            if (c != ' ' && c != '\t' && c != '\u00A0') break
            firstNonWs++
        }
        if (firstNonWs >= lineEnd) return null

        when (text[firstNonWs]) {
            '>' -> {
                val lineText = text.subSequence(lineStart, lineEnd)
                val bqMatch = MarkdownConstants.BLOCKQUOTE_REGEX.find(lineText)
                if (bqMatch != null) {
                    val level = bqMatch.groupValues[1].count { it == '>' }.coerceIn(1, 3)
                    return MarkupStyleRange(MarkupStyle.Blockquote(level), lineStart, lineEnd)
                }
            }

            in '0'..'9' -> {
                val lineText = text.subSequence(lineStart, lineEnd)
                if (MarkdownConstants.ORDERED_LIST_REGEX.find(lineText) != null) {
                    return MarkupStyleRange(MarkupStyle.OrderedList, lineStart, lineEnd)
                }
            }

            '•', '●', '○', '■' -> {
                val lineText = text.subSequence(lineStart, lineEnd)
                if (MarkdownConstants.BULLET_LIST_REGEX.find(lineText) != null) {
                    return MarkupStyleRange(MarkupStyle.BulletList, lineStart, lineEnd)
                }
            }

            '-', '*', '+' -> {
                val lineText = text.subSequence(lineStart, lineEnd)
                val uncheckedMatch = MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.find(lineText)
                if (uncheckedMatch != null) {
                    return MarkupStyleRange(MarkupStyle.CheckboxUnchecked, firstNonWs, lineEnd)
                }
                val checkedMatch = MarkdownConstants.CHECKBOX_CHECKED_REGEX.find(lineText)
                if (checkedMatch != null) {
                    return MarkupStyleRange(MarkupStyle.CheckboxChecked, firstNonWs, lineEnd)
                }
                if (MarkdownConstants.BULLET_LIST_REGEX.find(lineText) != null) {
                    return MarkupStyleRange(MarkupStyle.BulletList, lineStart, lineEnd)
                }
            }
        }
        return null
    }

    fun parseBlockSpans(
        text: CharSequence,
        opaqueSpans: List<MarkupStyleRange> = emptyList()
    ): List<MarkupStyleRange> {
        val result = mutableListOf<MarkupStyleRange>()
        var lineStart = 0
        val length = text.length

        while (lineStart < length) {
            val nextNewline = text.indexOf('\n', lineStart)
            val lineEnd = if (nextNewline == -1) length else nextNewline
            val isInsideOpaque = opaqueSpans.any { opaque ->
                lineStart < opaque.end && opaque.start < lineEnd
            }
            if (!isInsideOpaque) {
                parseBlockSpanForLine(text, lineStart, lineEnd)?.let { result.add(it) }
            }
            lineStart = lineEnd + 1
        }
        return result
    }

    fun updateBlockSpansIncrementally(
        existingBlockSpans: List<MarkupStyleRange>,
        newText: CharSequence,
        changeOrigin: Int,
        lengthDelta: Int,
        opaqueSpans: List<MarkupStyleRange> = emptyList()
    ): List<MarkupStyleRange> {
        val len = newText.length
        val safeOrigin = changeOrigin.coerceIn(0, len)
        val editEndInNew = (changeOrigin + maxOf(0, lengthDelta)).coerceIn(safeOrigin, len)

        val lastNewline = if (safeOrigin <= 0) -1 else newText.lastIndexOf('\n', safeOrigin - 1)
        val affectedStart = if (lastNewline == -1) 0 else lastNewline + 1

        val nextNewline = newText.indexOf('\n', editEndInNew)
        val affectedEnd = if (nextNewline == -1) len else nextNewline
        val oldAffectedEnd = affectedEnd - lengthDelta

        val result = mutableListOf<MarkupStyleRange>()

        for (span in existingBlockSpans) {
            when {
                span.end < affectedStart -> {
                    // Line before affected line(s): untouched
                    result.add(span)
                }

                span.start > oldAffectedEnd -> {
                    // Line after affected line(s): shifted
                    val newStart = span.start + lengthDelta
                    val newEnd = span.end + lengthDelta
                    if (newStart in 0..len && newEnd in 0..len && newStart <= newEnd) {
                        result.add(span.copy(start = newStart, end = newEnd))
                    } else {
                        // Fallback to full reparse if bounds corrupted
                        return parseBlockSpans(newText, opaqueSpans)
                    }
                }

                else -> {
                    // Span in affected line(s): replaced by reparsing affected lines below
                }
            }
        }

        var lineStart = affectedStart
        while (lineStart <= affectedEnd && lineStart < len) {
            val nl = newText.indexOf('\n', lineStart)
            val lineEnd = if (nl == -1 || nl > affectedEnd) affectedEnd else nl
            val isInsideOpaque = opaqueSpans.any { opaque ->
                lineStart < opaque.end && opaque.start < lineEnd
            }
            if (!isInsideOpaque) {
                parseBlockSpanForLine(newText, lineStart, lineEnd)?.let {
                    result.add(it)
                }
            }
            if (nl == -1 || nl >= affectedEnd) break
            lineStart = nl + 1
        }

        val filteredResult = result.filterNot { span ->
            opaqueSpans.any { opaque ->
                span.start < opaque.end && opaque.start < span.end
            }
        }
        return filteredResult.sortedBy { it.start }
    }

    fun hasBlockStyle(text: String, selection: TextRange, style: MarkupStyle): Boolean {
        val selStart = minOf(selection.start, selection.end)
        val selEnd = maxOf(selection.start, selection.end)

        val lineStarts = mutableListOf<Int>()
        val lastNewline = if (selStart <= 0) -1 else text.lastIndexOf('\n', selStart - 1)
        var currentStart = if (lastNewline == -1) 0 else lastNewline + 1

        while (currentStart <= selEnd) {
            lineStarts.add(currentStart)
            val nextNewline = text.indexOf('\n', currentStart)
            if (nextNewline == -1 || nextNewline >= selEnd) break
            currentStart = nextNewline + 1
        }

        return lineStarts.any { start ->
            val end = text.indexOf('\n', start).let { if (it == -1) text.length else it }
            val lineText = text.substring(start, end)

            when (style) {
                is MarkupStyle.CheckboxUnchecked -> MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.containsMatchIn(lineText)
                is MarkupStyle.CheckboxChecked -> MarkdownConstants.CHECKBOX_CHECKED_REGEX.containsMatchIn(lineText)
                is MarkupStyle.BulletList -> MarkdownConstants.BULLET_LIST_REGEX.containsMatchIn(lineText) &&
                        !MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.containsMatchIn(lineText) &&
                        !MarkdownConstants.CHECKBOX_CHECKED_REGEX.containsMatchIn(lineText)

                is MarkupStyle.OrderedList -> MarkdownConstants.ORDERED_LIST_REGEX.containsMatchIn(lineText)
                is MarkupStyle.Blockquote -> MarkdownConstants.BLOCKQUOTE_REGEX.containsMatchIn(lineText)
                is MarkupStyle.H1 -> text.startsWith("# ", start)
                is MarkupStyle.H2 -> text.startsWith("## ", start)
                is MarkupStyle.H3 -> text.startsWith("### ", start)
                is MarkupStyle.H4 -> text.startsWith("#### ", start)
                is MarkupStyle.H5 -> text.startsWith("##### ", start)
                is MarkupStyle.H6 -> text.startsWith("###### ", start)
                else -> false
            }
        }
    }

    fun handleSmartEnter(state: HyphenTextState, buffer: TextFieldBuffer): Boolean {
        val bufferText = buffer.asCharSequence()
        val cursor = buffer.selection.start
        if (cursor <= 0) return false

        val lastNewline = bufferText.lastIndexOf('\n', cursor - 1)
        val lineStart = if (lastNewline == -1) 0 else lastNewline + 1
        val lineEnd = bufferText.indexOf('\n', lineStart).let { if (it == -1) bufferText.length else it }
        val fullLineText = bufferText.substring(lineStart, lineEnd)

        val indent = fullLineText.takeWhile { it == ' ' || it == '\t' }
        val unindentedLine = fullLineText.substring(indent.length)

        val styleCheckIndex = lineStart + indent.length

        val regexMatch = when {
            state.isStyleAt(styleCheckIndex, MarkupStyle.CheckboxUnchecked) -> MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.find(unindentedLine)
            state.isStyleAt(styleCheckIndex, MarkupStyle.CheckboxChecked) -> MarkdownConstants.CHECKBOX_CHECKED_REGEX.find(unindentedLine)
            state.isStyleAt(styleCheckIndex, MarkupStyle.BulletList) -> MarkdownConstants.BULLET_LIST_REGEX.find(unindentedLine)
            state.isStyleAt(styleCheckIndex, MarkupStyle.OrderedList) -> MarkdownConstants.ORDERED_LIST_REGEX.find(unindentedLine)
            state.isStyleAt(styleCheckIndex, MarkupStyle.Blockquote) -> MarkdownConstants.BLOCKQUOTE_REGEX.find(unindentedLine)
            else -> null
        }

        if (regexMatch != null) {
            val contentGroup = regexMatch.groups[1]
            val prefixEndOffset = if (contentGroup != null) {
                val idx = unindentedLine.indexOf(contentGroup.value)
                if (idx != -1) idx else regexMatch.value.length
            } else {
                regexMatch.value.length
            }
            if (cursor < lineStart + indent.length + prefixEndOffset) {
                return false
            }
        }

        return when {
            (state.isStyleAt(styleCheckIndex, MarkupStyle.CheckboxUnchecked) || state.isStyleAt(styleCheckIndex, MarkupStyle.CheckboxChecked)) -> {
                val isPrefixOnly = Regex("""^[\-*+][ \u00A0]\[[\s\S]\][ \u00A0]?$""").matches(unindentedLine)
                if (isPrefixOnly) {
                    buffer.replace(lineStart, lineEnd, "")
                    buffer.selection = androidx.compose.ui.text.TextRange(lineStart)
                } else {
                    val prefix = when {
                        unindentedLine.startsWith("*") -> "* [ ] "
                        unindentedLine.startsWith("+") -> "+ [ ] "
                        else -> "- [ ] "
                    }
                    val insertText = "\n$indent$prefix"
                    buffer.insert(cursor, insertText)
                    buffer.selection = androidx.compose.ui.text.TextRange(cursor + insertText.length)
                }
                true
            }

            state.isStyleAt(styleCheckIndex, MarkupStyle.BulletList) -> {
                val isPrefixOnly = Regex("""^[\-*+•●○■][ \u00A0]?$""").matches(unindentedLine)
                if (isPrefixOnly) {
                    buffer.replace(lineStart, lineEnd, "")
                    buffer.selection = androidx.compose.ui.text.TextRange(lineStart)
                } else {
                    val prefix = if (unindentedLine.isNotEmpty()) {
                        val firstChar = unindentedLine[0]
                        if (firstChar == '-' || firstChar == '*' || firstChar == '+' || firstChar == '•' || firstChar == '●' || firstChar == '○' || firstChar == '■') {
                            if (unindentedLine.length >= 2 && (unindentedLine[1] == ' ' || unindentedLine[1] == '\u00A0')) {
                                unindentedLine.take(2)
                            } else {
                                "$firstChar "
                            }
                        } else "- "
                    } else "- "
                    val insertText = "\n$indent$prefix"
                    buffer.insert(cursor, insertText)
                    buffer.selection = androidx.compose.ui.text.TextRange(cursor + insertText.length)
                }
                true
            }


            state.isStyleAt(styleCheckIndex, MarkupStyle.OrderedList) -> {
                val dotIndex = unindentedLine.indexOf('.')
                val isPrefixOnly = Regex("""^\d+\.[ \u00A0]?$""").matches(unindentedLine)
                if (isPrefixOnly) {
                    buffer.replace(lineStart, lineEnd, "")
                    buffer.selection = androidx.compose.ui.text.TextRange(lineStart)
                } else {
                    val currentNumber = if (dotIndex != -1) unindentedLine.substring(0, dotIndex).toIntOrNull() ?: 1 else 1
                    val insertText = "\n$indent${currentNumber + 1}. "
                    buffer.insert(cursor, insertText)
                    val newCursor = cursor + insertText.length
                    buffer.selection = androidx.compose.ui.text.TextRange(newCursor)

                    // Re-number subsequent ordered list items with same indentation
                    val nextNewlineIdx = buffer.asCharSequence().indexOf('\n', newCursor)
                    if (nextNewlineIdx != -1) {
                        var lineScanStart = nextNewlineIdx + 1
                        var expectedNum = currentNumber + 2
                        while (lineScanStart < buffer.length) {
                            val nextNl = buffer.asCharSequence().indexOf('\n', lineScanStart).let { if (it == -1) buffer.length else it }
                            val subLine = buffer.asCharSequence().substring(lineScanStart, nextNl)
                            if (subLine.isBlank()) break

                            val subIndent = subLine.takeWhile { it == ' ' || it == '\t' }
                            if (subIndent.length < indent.length) {
                                break
                            } else if (subIndent.length == indent.length) {
                                val subUnindented = subLine.substring(subIndent.length)
                                val match = Regex("""^(\d+)\.[ \u00A0]""").find(subUnindented)
                                if (match != null) {
                                    val numStr = match.groupValues[1]
                                    val replaceStart = lineScanStart + subIndent.length
                                    val replaceEnd = replaceStart + numStr.length
                                    val newNumStr = expectedNum.toString()
                                    buffer.replace(replaceStart, replaceEnd, newNumStr)
                                    val lengthShift = newNumStr.length - numStr.length
                                    lineScanStart = nextNl + lengthShift + 1
                                    expectedNum++
                                } else {
                                    break
                                }
                            } else {
                                lineScanStart = nextNl + 1
                            }
                        }
                    }
                }
                true
            }

            state.isStyleAt(styleCheckIndex, MarkupStyle.Blockquote) -> {
                val bqMatch = MarkdownConstants.BLOCKQUOTE_REGEX.find(unindentedLine)
                val currentLevel = bqMatch?.groupValues?.getOrNull(1)?.count { it == '>' }?.coerceIn(1, 3) ?: 1
                val content = bqMatch?.groupValues?.getOrNull(2) ?: ""
                val isPrefixOnly = content.isEmpty()

                val matchedPrefix = bqMatch?.groupValues?.getOrNull(1)
                val hasSpaceBetween = matchedPrefix != null && matchedPrefix.lastIndexOf('>').let { lastGt ->
                    lastGt > 0 && matchedPrefix.substring(0, lastGt).any { it == ' ' || it == '\u00A0' }
                }

                if (isPrefixOnly) {
                    if (currentLevel > 1) {
                        val newPrefix = if (hasSpaceBetween) {
                            "> ".repeat(currentLevel - 1)
                        } else {
                            ">".repeat(currentLevel - 1) + " "
                        }
                        buffer.replace(lineStart, lineEnd, newPrefix)
                        buffer.selection = androidx.compose.ui.text.TextRange(lineStart + newPrefix.length)
                    } else {
                        buffer.replace(lineStart, lineEnd, "")
                        buffer.selection = androidx.compose.ui.text.TextRange(lineStart)
                    }
                } else {
                    val prefix = if (hasSpaceBetween) {
                        "> ".repeat(currentLevel)
                    } else {
                        ">".repeat(currentLevel) + " "
                    }
                    val insertText = "\n$prefix"
                    buffer.insert(cursor, insertText)
                    buffer.selection = androidx.compose.ui.text.TextRange(cursor + insertText.length)
                }
                true
            }

            else -> false
        }
    }

    @Suppress("REDUNDANT_ELSE_IN_WHEN")
    fun applyBlockStyle(
        buffer: TextFieldBuffer,
        spans: List<MarkupStyleRange>,
        selection: TextRange,
        style: MarkupStyle
    ): List<MarkupStyleRange> {
        val prefix = when (style) {
            is MarkupStyle.BulletList -> "- "
            is MarkupStyle.OrderedList -> "1. "
            is MarkupStyle.Blockquote -> "> "
            is MarkupStyle.CheckboxUnchecked -> "- [ ] "
            is MarkupStyle.CheckboxChecked -> "- [x] "
            else -> return spans
        }

        val selStart = minOf(selection.start, selection.end)
        val selEnd = maxOf(selection.start, selection.end)
        val bufferText = buffer.asCharSequence().toString()

        val lineStarts = mutableListOf<Int>()
        val lastNewline = if (selStart <= 0) -1 else bufferText.lastIndexOf('\n', selStart - 1)
        var currentStart = if (lastNewline == -1) 0 else lastNewline + 1
        lineStarts.add(currentStart)

        var searchIndex = currentStart
        while (searchIndex < selEnd) {
            val nextNewline = bufferText.indexOf('\n', searchIndex)
            if (nextNewline != -1 && nextNewline < selEnd) {
                if (nextNewline == selEnd - 1 && selStart != selEnd) break
                lineStarts.add(nextNewline + 1)
                searchIndex = nextNewline + 1
            } else {
                break
            }
        }

        val firstLineEnd = bufferText.indexOf('\n', lineStarts.first()).let { if (it == -1) buffer.length else it }
        val firstLineText = bufferText.substring(lineStarts.first(), firstLineEnd)

        val isRemoving = when (style) {
            is MarkupStyle.CheckboxUnchecked, is MarkupStyle.CheckboxChecked ->
                MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.containsMatchIn(firstLineText) ||
                        MarkdownConstants.CHECKBOX_CHECKED_REGEX.containsMatchIn(firstLineText)

            is MarkupStyle.OrderedList -> MarkdownConstants.ORDERED_LIST_REGEX.containsMatchIn(firstLineText)
            is MarkupStyle.BulletList -> MarkdownConstants.BULLET_LIST_REGEX.containsMatchIn(firstLineText)
            is MarkupStyle.Blockquote -> MarkdownConstants.BLOCKQUOTE_REGEX.containsMatchIn(firstLineText)
            else -> false
        }

        var currentSpans = spans.toList()

        for (i in lineStarts.indices.reversed()) {
            val lineStart = lineStarts[i]
            val lineEnd = bufferText.indexOf('\n', lineStart).let { if (it == -1) buffer.length else it }
            val isInsideOpaque = currentSpans.any { span ->
                (span.style is MarkupStyle.CodeBlock ||
                        span.style is MarkupStyle.Table ||
                        span.style is MarkupStyle.HorizontalRule ||
                        span.style is MarkupStyle.Image) &&
                        lineStart < span.end && span.start < lineEnd
            }
            if (isInsideOpaque) continue
            val lineText = bufferText.substring(lineStart, lineEnd)

            val leadingIndentLen = lineText.takeWhile { it == ' ' || it == '\t' }.length
            val unindentedText = lineText.substring(leadingIndentLen)

            var existingPrefixLen = 0
            if (MarkdownConstants.ORDERED_LIST_REGEX.containsMatchIn(lineText)) {
                existingPrefixLen = unindentedText.indexOf('.') + 2
            } else if (MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.containsMatchIn(lineText) || MarkdownConstants.CHECKBOX_CHECKED_REGEX.containsMatchIn(
                    lineText
                )
            ) {
                existingPrefixLen = 6
            } else if (MarkdownConstants.BULLET_LIST_REGEX.containsMatchIn(lineText)) {
                existingPrefixLen = 2
            } else if (MarkdownConstants.BLOCKQUOTE_REGEX.containsMatchIn(lineText)) {
                val bqMatch = MarkdownConstants.BLOCKQUOTE_REGEX.find(unindentedText)
                existingPrefixLen = if (bqMatch != null) {
                    bqMatch.value.length - bqMatch.groupValues[2].length
                } else 2
            }

            val prefixStart = lineStart + leadingIndentLen

            if (isRemoving) {
                val matchTarget = when (style) {
                    is MarkupStyle.CheckboxUnchecked, is MarkupStyle.CheckboxChecked ->
                        MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.containsMatchIn(lineText) ||
                                MarkdownConstants.CHECKBOX_CHECKED_REGEX.containsMatchIn(lineText)

                    is MarkupStyle.OrderedList -> MarkdownConstants.ORDERED_LIST_REGEX.containsMatchIn(lineText)
                    is MarkupStyle.BulletList -> MarkdownConstants.BULLET_LIST_REGEX.containsMatchIn(lineText)
                    is MarkupStyle.Blockquote -> MarkdownConstants.BLOCKQUOTE_REGEX.containsMatchIn(lineText)
                    else -> false
                }

                if (matchTarget && existingPrefixLen > 0) {
                    buffer.replace(prefixStart, prefixStart + existingPrefixLen, "")
                    currentSpans = SpanManager.shiftSpans(currentSpans, prefixStart, -existingPrefixLen)
                }
            } else {
                val actualPrefix = if (style is MarkupStyle.OrderedList) "1. " else prefix

                if (existingPrefixLen > 0) {
                    val existingPrefix = unindentedText.take(existingPrefixLen)
                    if (existingPrefix != actualPrefix) {
                        buffer.replace(prefixStart, prefixStart + existingPrefixLen, actualPrefix)
                        val diff = actualPrefix.length - existingPrefixLen
                        currentSpans = SpanManager.shiftSpans(currentSpans, prefixStart, diff, push = true)
                    }
                } else {
                    buffer.insert(prefixStart, actualPrefix)
                    currentSpans = SpanManager.shiftSpans(currentSpans, prefixStart, actualPrefix.length, push = true)
                }
            }
        }

        return renumberOrderedLists(buffer, currentSpans)
    }

    fun renumberOrderedLists(
        buffer: TextFieldBuffer,
        spans: List<MarkupStyleRange>,
        indentSpaces: Int = 4
    ): List<MarkupStyleRange> {
        var currentSpans = spans
        val listCounters = mutableMapOf<Int, Int>()
        var currentLineStart = 0
        while (currentLineStart < buffer.length) {
            val bufferStr = buffer.asCharSequence()
            val nextNewline = bufferStr.indexOf('\n', currentLineStart)
            val lineEnd = if (nextNewline == -1) buffer.length else nextNewline
            val isInsideOpaque = currentSpans.any { span ->
                (span.style is MarkupStyle.CodeBlock ||
                        span.style is MarkupStyle.Table ||
                        span.style is MarkupStyle.HorizontalRule ||
                        span.style is MarkupStyle.Image) &&
                        currentLineStart < span.end && span.start < lineEnd
            }
            if (isInsideOpaque) {
                listCounters.clear()
                currentLineStart = lineEnd + 1
                continue
            }
            val lineText = bufferStr.substring(currentLineStart, lineEnd)

            if (MarkdownConstants.ORDERED_LIST_REGEX.containsMatchIn(lineText)) {
                val indent = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }
                var indentWidth = 0
                for (ch in indent) {
                    when (ch) {
                        '\t' -> indentWidth += indentSpaces
                        else -> indentWidth += 1
                    }
                }
                val unindented = lineText.substring(indent.length)
                val dotIndex = unindented.indexOf('.')
                if (dotIndex != -1 && dotIndex + 1 < unindented.length && (unindented[dotIndex + 1] == ' ' || unindented[dotIndex + 1] == '\u00A0')) {
                    val oldPrefixLen = dotIndex + 2
                    val oldPrefix = unindented.take(oldPrefixLen)

                    // Clear any counters for deeper indentation levels
                    val deeperKeys = listCounters.keys.filter { it > indentWidth }.toList()
                    deeperKeys.forEach { listCounters.remove(it) }

                    val listCounter = (listCounters[indentWidth] ?: 0) + 1
                    listCounters[indentWidth] = listCounter

                    val newPrefix = "$listCounter. "
                    val prefixStart = currentLineStart + indent.length
                    if (oldPrefix != newPrefix) {
                        buffer.replace(prefixStart, prefixStart + oldPrefixLen, newPrefix)
                        val diff = newPrefix.length - oldPrefixLen
                        currentSpans = SpanManager.shiftSpans(currentSpans, prefixStart + oldPrefixLen, diff)
                        currentLineStart = lineEnd + diff + 1
                        continue
                    }
                }
                currentLineStart = lineEnd + 1
            } else {
                listCounters.clear()
                currentLineStart = lineEnd + 1
            }
        }
        return currentSpans
    }

    fun toggleCheckbox(
        buffer: TextFieldBuffer,
        spans: List<MarkupStyleRange>,
        offset: Int,
        strictPrefixCheck: Boolean
    ): Pair<Boolean, List<MarkupStyleRange>> {
        val bufferText = buffer.asCharSequence()
        if (offset < 0 || offset > bufferText.length) return false to spans
        val isInsideOpaque = spans.any { span ->
            (span.style is MarkupStyle.CodeBlock ||
                    span.style is MarkupStyle.Table ||
                    span.style is MarkupStyle.HorizontalRule ||
                    span.style is MarkupStyle.Image) &&
                    offset >= span.start && offset <= span.end
        }
        if (isInsideOpaque) return false to spans

        val lastNewline = if (offset <= 0) -1 else bufferText.lastIndexOf('\n', offset - 1)
        val lineStart = if (lastNewline == -1) 0 else lastNewline + 1
        val lineEnd = bufferText.indexOf('\n', lineStart).let { if (it == -1) buffer.length else it }
        val lineText = bufferText.substring(lineStart, lineEnd)

        val indentLen = lineText.takeWhile { it == ' ' || it == '\t' }.length
        val prefixStart = lineStart + indentLen
        val isInPrefix = offset >= lineStart && offset <= prefixStart + 6

        if (!strictPrefixCheck || isInPrefix) {
            if (MarkdownConstants.CHECKBOX_UNCHECKED_REGEX.containsMatchIn(lineText)) {
                buffer.replace(prefixStart, prefixStart + 6, "- [x] ")
                return true to spans
            }
            if (MarkdownConstants.CHECKBOX_CHECKED_REGEX.containsMatchIn(lineText)) {
                buffer.replace(prefixStart, prefixStart + 6, "- [ ] ")
                return true to spans
            }
        }
        return false to spans
    }

    fun handleIndent(state: HyphenTextState, buffer: TextFieldBuffer, isShift: Boolean, indentSpaces: Int = 4): Boolean {
        val bufferText = buffer.asCharSequence()
        val selStart = minOf(buffer.selection.start, buffer.selection.end)
        val selEnd = maxOf(buffer.selection.start, buffer.selection.end)

        val lineStarts = mutableListOf<Int>()
        val lastNewline = if (selStart <= 0) -1 else bufferText.lastIndexOf('\n', selStart - 1)
        var currentStart = if (lastNewline == -1) 0 else lastNewline + 1
        lineStarts.add(currentStart)

        var searchIndex = currentStart
        while (searchIndex < selEnd) {
            val nextNewline = bufferText.indexOf('\n', searchIndex)
            if (nextNewline != -1 && nextNewline < selEnd) {
                if (nextNewline == selEnd - 1 && selStart != selEnd) break
                lineStarts.add(nextNewline + 1)
                searchIndex = nextNewline + 1
            } else break
        }

        val indentString = " ".repeat(indentSpaces.coerceAtLeast(1))

        var modified = false
        var currentSpans = state.spans
        for (start in lineStarts.reversed()) {
            val lineEnd = bufferText.indexOf('\n', start).let { if (it == -1) buffer.length else it }
            val lineText = bufferText.substring(start, lineEnd)
            val indentLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length

            if (!isShift) {
                buffer.insert(start, indentString)
                currentSpans = SpanManager.shiftSpans(currentSpans, start, indentString.length, push = true)
                modified = true
            } else {
                if (indentLen > 0) {
                    val removeCount = minOf(indentSpaces.coerceAtLeast(1), indentLen)
                    buffer.replace(start, start + removeCount, "")
                    currentSpans = SpanManager.shiftSpans(currentSpans, start, -removeCount)
                    modified = true
                }
            }
        }
        if (modified) {
            currentSpans = renumberOrderedLists(buffer, currentSpans, indentSpaces)
            val inlineSpans = currentSpans.filterNot { isBlockStyle(it.style) }
            val opaqueSpans = inlineSpans.filter {
                it.style is MarkupStyle.CodeBlock ||
                        it.style is MarkupStyle.Table ||
                        it.style is MarkupStyle.HorizontalRule ||
                        it.style is MarkupStyle.Image
            }
            val blockSpans = parseBlockSpans(buffer.asCharSequence(), opaqueSpans)
            state.replaceSpans(SpanManager.consolidateSpans(inlineSpans + blockSpans))
        }
        return modified

    }
}