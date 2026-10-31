package com.denser.hyphen.ui.internal

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.TextRangeWith
import com.denser.hyphen.state.BlockStyleManager
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.style.HyphenStyleConfig

internal fun handleHardwareKeyEvent(
    event: KeyEvent,
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
): Boolean {
    val isKeyDown = event.type == KeyEventType.KeyDown
    if (!isKeyDown) return false

    val isPrimaryModifier = event.isCtrlPressed || event.isMetaPressed
    val isShift = event.isShiftPressed
    val isAlt = event.isAltPressed

    return when {
        isPrimaryModifier && !isShift && !isAlt && event.key == Key.Enter -> {
            state.toggleCheckbox(state.selection.start)
            true
        }

        state.activeTrigger != null && !isPrimaryModifier && !isShift && !isAlt -> {
            when (event.key) {
                Key.DirectionDown -> {
                    if (state.suggestionCount > 0) {
                        state.suggestionSelectedIndex = (state.suggestionSelectedIndex + 1) % state.suggestionCount
                        true
                    } else false
                }

                Key.DirectionUp -> {
                    if (state.suggestionCount > 0) {
                        state.suggestionSelectedIndex = (state.suggestionSelectedIndex - 1 + state.suggestionCount) % state.suggestionCount
                        true
                    } else false
                }

                Key.Enter -> {
                    state.suggestionSelectionRequested = true
                    true
                }

                else -> false
            }
        }

        event.key == Key.Enter && !isPrimaryModifier && !isAlt -> {
            var consumed = false
            val hasSelection = !state.selection.collapsed
            if (!hasSelection && !isShift) {
                state.saveSnapshot(force = true)
                state.textFieldState.edit {
                    consumed = BlockStyleManager.handleSmartEnter(state, this)
                    if (consumed) {
                        state.processInput(this)
                    }
                }
            }
            if (!consumed) {
                state.saveSnapshot(force = true)
                state.textFieldState.edit {
                    val selStart = minOf(selection.start, selection.end)
                    val selEnd = maxOf(selection.start, selection.end)
                    replace(selStart, selEnd, "\n")
                    state.processInput(this)
                }
                consumed = true
            }
            consumed
        }

        event.key == Key.Tab && !isPrimaryModifier && !isAlt -> {
            state.saveSnapshot(force = true)
            state.textFieldState.edit {
                BlockStyleManager.handleIndent(state, this, isShift, styleConfig.indentSpaces)
            }
            true
        }

        isPrimaryModifier && !isShift && !isAlt -> {
            when (event.key) {
                Key.B -> {
                    state.toggleStyle(MarkupStyle.Bold); true
                }

                Key.I -> {
                    state.toggleStyle(MarkupStyle.Italic); true
                }

                Key.U -> {
                    state.toggleStyle(MarkupStyle.Underline); true
                }

                Key.Z -> {
                    state.undo(); true
                }

                Key.Y -> {
                    state.redo(); true
                }

                Key.Spacebar -> {
                    state.clearAllStyles(); true
                }

                Key.One -> {
                    state.toggleStyle(MarkupStyle.H1); true
                }

                Key.Two -> {
                    state.toggleStyle(MarkupStyle.H2); true
                }

                Key.Three -> {
                    state.toggleStyle(MarkupStyle.H3); true
                }

                Key.Four -> {
                    state.toggleStyle(MarkupStyle.H4); true
                }

                Key.Five -> {
                    state.toggleStyle(MarkupStyle.H5); true
                }

                Key.Six -> {
                    state.toggleStyle(MarkupStyle.H6); true
                }

                Key.K -> {
                    state.toggleLink(); true
                }

                else -> false
            }
        }

        isPrimaryModifier && isShift -> {
            when (event.key) {
                Key.S -> {
                    state.toggleStyle(MarkupStyle.Strikethrough); true
                }

                Key.H -> {
                    state.toggleStyle(MarkupStyle.Highlight); true
                }

                Key.X -> {
                    state.toggleStyle(MarkupStyle.Strikethrough); true
                }

                Key.Z -> {
                    state.redo(); true
                }

                else -> false
            }
        }

        isPrimaryModifier && isAlt && event.key == Key.X -> {
            state.toggleStyle(MarkupStyle.Strikethrough)
            true
        }

        else -> false
    }
}

internal fun applyMarkdownStyles(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    baseTextStyle: TextStyle,
    buffer: TextFieldBuffer,
    spPerDpRatio: Float = 0.84f,
    horizontalPadding: Dp = 9.dp,
    fontScale: Float = 1f,
) {
    with(buffer) {
        @Suppress("UNUSED_VARIABLE")
        val observedSpansVersion = state.spansVersion
        @Suppress("UNUSED_VARIABLE")
        val observedHeightsVersion = state.blockHeightsVersion
        val sourceText = asCharSequence().toString()
        val classified = state.getClassifiedSpans(styleConfig.indentSpaces, sourceText)
        val visualOffsetCache = HashMap<Int, Int>(classified.sortedSpans.size * 2 + 4)
        fun cachedToVisual(offset: Int): Int =
            visualOffsetCache.getOrPut(offset) { HyphenOffsetMapper.toVisual(offset, classified) }

        val adjustment = classified.headingAdjustment

        val replacements = mutableListOf<TextRangeWith<String>>()

        // Use pre-classified spans instead of repeated filter calls
        classified.checkboxes.forEach { cb ->
            val safeStart = (cb.start + adjustment).coerceIn(0, length)
            val safeEnd = (cb.start + adjustment + 6).coerceIn(0, length)
            if (safeStart < safeEnd) {
                replacements.add(TextRangeWith(safeStart, safeEnd, "  "))
            }
        }

        classified.orderedListReplacements.forEach { ol ->
            val safeStart = (ol.originalMarkerStart + adjustment).coerceIn(0, length)
            val safeEnd = (ol.originalMarkerStart + ol.oldMarkerLen + adjustment).coerceIn(0, length)
            if (safeStart < safeEnd) {
                replacements.add(TextRangeWith(safeStart, safeEnd, ol.newMarker))
            }
        }

        classified.blockquotes.forEach { bq ->
            // Level indentation is handled by ParagraphStyle (see applyBlockquoteIndent)
            val replacement = "\uFEFF"

            var curLineStart = bq.start
            while (curLineStart < bq.end && curLineStart < sourceText.length) {
                val sourceLineEnd = sourceText.indexOf('\n', curLineStart).let { if (it == -1 || it > bq.end) bq.end.coerceAtMost(sourceText.length) else it }
                val lineText = sourceText.substring(curLineStart, sourceLineEnd)
                val bqMatch = MarkdownConstants.BLOCKQUOTE_REGEX.find(lineText)
                val prefixLen = if (bqMatch != null) {
                    bqMatch.value.length - bqMatch.groupValues[2].length
                } else 2

                val safeStart = (curLineStart + adjustment).coerceIn(0, length)
                val safeEnd = (curLineStart + adjustment + prefixLen).coerceIn(0, length)
                if (safeStart < safeEnd) {
                    replacements.add(TextRangeWith(safeStart, safeEnd, replacement))
                }

                val nextNewline = sourceText.indexOf('\n', curLineStart)
                if (nextNewline == -1 || nextNewline >= bq.end) break
                curLineStart = nextNewline + 1
            }
        }

        classified.mentions.forEach { m ->
            val safeStart = (m.start + adjustment).coerceIn(0, length)
            if (safeStart < length) {
                val charAtStart = sourceText.getOrNull(m.start)
                if (charAtStart == '@' || charAtStart == '#' || charAtStart == '{') {
                    replacements.add(TextRangeWith(safeStart, safeStart, "\u200E"))
                }
            }
        }

        // Classify remaining replacement span types from replacedSpans
        classified.replacedSpans.forEach { item ->
            val safeStart = (item.start + adjustment).coerceIn(0, length)
            val safeEnd = (item.end + adjustment).coerceIn(0, length)
            if (safeStart < safeEnd) {
                replacements.add(TextRangeWith(safeStart, safeEnd, "\u200B"))
            }
        }

        replacements.sortByDescending { it.start }
        replacements.forEach { rep ->
            if (rep.start < length && rep.end <= length) {
                replace(rep.start, rep.end, rep.value)
            }
        }

        val currentTextSeq = asCharSequence()

        fun safeAddStyle(style: SpanStyle, start: Int, end: Int) {
            try {
                addStyle(style, start, end)
            } catch (_: IllegalStateException) {
                // Ignore when invoked outside OutputTransformation (e.g. in unit tests)
            }
        }


        classified.sortedSpans.forEach { span ->
            val visualStart = cachedToVisual(span.start).coerceIn(0, length)
            val visualEnd = cachedToVisual(span.end).coerceIn(0, length)
            if (visualStart >= visualEnd) return@forEach

            when (span.style) {
                is MarkupStyle.Bold -> safeAddStyle(styleConfig.boldStyle, visualStart, visualEnd)
                is MarkupStyle.Italic -> safeAddStyle(styleConfig.italicStyle, visualStart, visualEnd)
                is MarkupStyle.Underline -> safeAddStyle(styleConfig.underlineStyle, visualStart, visualEnd)
                is MarkupStyle.Strikethrough -> safeAddStyle(styleConfig.strikethroughStyle, visualStart, visualEnd)
                is MarkupStyle.Highlight -> safeAddStyle(styleConfig.highlightStyle, visualStart, visualEnd)
                is MarkupStyle.Superscript -> safeAddStyle(styleConfig.superscriptStyle, visualStart, visualEnd)
                is MarkupStyle.Subscript -> safeAddStyle(styleConfig.subscriptStyle, visualStart, visualEnd)
                is MarkupStyle.InlineCode -> safeAddStyle(styleConfig.inlineCodeStyle, visualStart, visualEnd)
                is MarkupStyle.Link -> safeAddStyle(styleConfig.linkStyle, visualStart, visualEnd)
                is MarkupStyle.Mention -> {
                    val customStyle = styleConfig.mentionStyles[span.style.scheme]
                    safeAddStyle(customStyle ?: styleConfig.mentionStyle, visualStart, visualEnd)
                }

                is MarkupStyle.CustomColor -> {
                    styleConfig.customColorStyleResolver?.invoke(span.style.colorCode)?.let { customSpanStyle ->
                        safeAddStyle(customSpanStyle, visualStart, visualEnd)
                    }
                }

                is MarkupStyle.Blockquote -> {
                    safeAddStyle(styleConfig.blockquoteSpanStyle, visualStart, visualEnd)
                }

                is MarkupStyle.BulletList -> {
                    val lineText = asCharSequence().substring(visualStart, visualEnd)
                    var indentSpacesCount = 0
                    for (ch in lineText) {
                        when (ch) {
                            ' ', '\u00A0' -> indentSpacesCount += 1
                            '\t' -> indentSpacesCount += styleConfig.indentSpaces
                            else -> break
                        }
                    }
                    val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
                    val markerStart = visualStart + leadingCharsLen
                    val prefixEnd = (visualStart + leadingCharsLen + 2).coerceAtMost(visualEnd)
                    var isBulletMarker = false
                    if (markerStart + 2 <= length) {
                        val marker = asCharSequence().substring(markerStart, markerStart + 2)
                        isBulletMarker = marker.length >= 2 &&
                                (marker[0] in listOf('-', '*', '+', '•', '●', '○', '■')) &&
                                (marker[1] == ' ' || marker[1] == '\u00A0')
                        if (isBulletMarker) {
                            val level = indentSpacesCount / styleConfig.indentSpaces.coerceAtLeast(1)
                            val bulletSymbol = when (level) {
                                0 -> "● "
                                1 -> "○ "
                                else -> "■ "
                            }
                            replace(markerStart, markerStart + 2, bulletSymbol)
                        }
                    }
                    if (isBulletMarker) {
                        styleConfig.bulletListStyle.prefixStyle?.let { safeAddStyle(it, visualStart, prefixEnd) }
                        styleConfig.bulletListStyle.contentStyle?.let { safeAddStyle(it, prefixEnd, visualEnd) }
                    }
                }

                is MarkupStyle.OrderedList -> {
                    val lineText = asCharSequence().substring(visualStart, visualEnd)
                    val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
                    val dotIndexInLine = lineText.indexOf('.', leadingCharsLen)
                    val hasSpaceAfterDot = dotIndexInLine != -1 && dotIndexInLine + 1 < lineText.length &&
                            (lineText[dotIndexInLine + 1] == ' ' || lineText[dotIndexInLine + 1] == '\u00A0')
                    val isOrderedMarker = hasSpaceAfterDot && lineText.substring(leadingCharsLen, dotIndexInLine).all { it.isDigit() } && dotIndexInLine > leadingCharsLen
                    if (isOrderedMarker) {
                        val prefixEnd = (visualStart + dotIndexInLine + 2).coerceAtMost(visualEnd)
                        styleConfig.orderedListStyle.prefixStyle?.let { safeAddStyle(it, visualStart, prefixEnd) }
                        styleConfig.orderedListStyle.contentStyle?.let { safeAddStyle(it, prefixEnd, visualEnd) }
                    }
                }

                is MarkupStyle.CheckboxUnchecked -> {
                    val slotStart = visualStart
                    val slotEnd = (visualStart + 2).coerceAtMost(visualEnd)
                    safeAddStyle(SpanStyle(letterSpacing = 0.6.em), slotStart, slotEnd)
                    styleConfig.checkboxUncheckedStyle?.let { safeAddStyle(it, slotEnd, visualEnd) }
                }

                is MarkupStyle.CheckboxChecked -> {
                    val slotStart = visualStart
                    val slotEnd = (visualStart + 2).coerceAtMost(visualEnd)
                    safeAddStyle(SpanStyle(letterSpacing = 0.6.em), slotStart, slotEnd)
                    styleConfig.checkboxCheckedStyle?.let { safeAddStyle(it, slotEnd, visualEnd) }
                }

                is MarkupStyle.H1 -> safeAddStyle(styleConfig.h1Style, visualStart, visualEnd)
                is MarkupStyle.H2 -> safeAddStyle(styleConfig.h2Style, visualStart, visualEnd)
                is MarkupStyle.H3 -> safeAddStyle(styleConfig.h3Style, visualStart, visualEnd)
                is MarkupStyle.H4 -> safeAddStyle(styleConfig.h4Style, visualStart, visualEnd)
                is MarkupStyle.H5 -> safeAddStyle(styleConfig.h5Style, visualStart, visualEnd)
                is MarkupStyle.H6 -> safeAddStyle(styleConfig.h6Style, visualStart, visualEnd)
                is MarkupStyle.Image -> {
                    val h = state.getImageHeight(span.style)
                    safeAddStyle(
                        SpanStyle(
                            fontSize = (h * spPerDpRatio).sp,
                            color = Color.Transparent
                        ),
                        visualStart,
                        visualEnd
                    )
                }

                is MarkupStyle.Table -> {
                    val h = state.getTableHeight(span.style)
                    val heightSp = (h * spPerDpRatio).sp
                    safeAddStyle(
                        SpanStyle(
                            fontSize = heightSp,
                            color = Color.Transparent
                        ),
                        visualStart,
                        visualEnd
                    )
                }

                is MarkupStyle.HorizontalRule -> {
                    safeAddStyle(
                        SpanStyle(
                            fontSize = (14f * spPerDpRatio).sp,
                            color = Color.Transparent
                        ),
                        visualStart,
                        visualEnd
                    )
                }

                is MarkupStyle.CodeBlock -> {
                    val totalHeightDp = state.getCodeBlockHeight(span.style)
                    val heightSp = (totalHeightDp * spPerDpRatio).sp
                    safeAddStyle(
                        SpanStyle(
                            fontSize = heightSp,
                            color = Color.Transparent
                        ),
                        visualStart,
                        visualEnd
                    )
                }

                is MarkupStyle.Passthrough -> safeAddStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace),
                    visualStart,
                    visualEnd
                )

                else -> {}
            }
        }

        applyBlockquoteIndent(classified, sourceText, styleConfig, horizontalPadding, fontScale, ::cachedToVisual)
    }
}

/**
 * Indents blockquote text (including wrapped lines) with a [ParagraphStyle] per contiguous same-level run,
 * so the text never touches the vertical bars drawn by [drawBlockquotes].
 *
 * A Compose paragraph whose text ends with '\n' renders an extra empty line, so the '\n' at each
 * paragraph boundary is swapped for a zero-width space (same length → offsets stay 1:1).
 */
private fun TextFieldBuffer.applyBlockquoteIndent(
    classified: HyphenOffsetMapper.ClassifiedSpans,
    sourceText: String,
    styleConfig: HyphenStyleConfig,
    horizontalPadding: Dp,
    fontScale: Float,
    toVisual: (Int) -> Int,
) {
    if (classified.blockquotes.isEmpty()) return

    // (lineStart, newlineIndex or -1, level) in source offsets
    data class BqLine(val start: Int, val newline: Int, val level: Int)

    val lines = sortedMapOf<Int, BqLine>()
    classified.blockquotes.forEach { bq ->
        val level = (bq.style as? MarkupStyle.Blockquote)?.level?.coerceIn(1, 3) ?: 1
        var lineStart = bq.start
        while (lineStart < bq.end && lineStart < sourceText.length) {
            val nl = sourceText.indexOf('\n', lineStart)
            lines[lineStart] = BqLine(lineStart, nl, level)
            if (nl == -1 || nl >= bq.end) break
            lineStart = nl + 1
        }
    }

    // Group into runs of adjacent lines with the same level
    val runs = mutableListOf<MutableList<BqLine>>()
    lines.values.forEach { line ->
        val prev = runs.lastOrNull()?.last()
        if (prev != null && prev.newline != -1 && prev.newline + 1 == line.start && prev.level == line.level) {
            runs.last().add(line)
        } else {
            runs.add(mutableListOf(line))
        }
    }

    val bqStyle = styleConfig.blockquoteStyle
    val newlinesToHide = mutableListOf<Int>() // visual offsets
    data class PendingParagraphStyle(val style: ParagraphStyle, val start: Int, val end: Int)
    val pendingStyles = mutableListOf<PendingParagraphStyle>()
    var lastVisualEnd = 0
    var prevRunNewline = -2

    runs.forEach { run ->
        val first = run.first()
        val last = run.last()
        val visualStart = toVisual(first.start).coerceIn(lastVisualEnd, length)
        val visualEnd = if (last.newline == -1) length else (toVisual(last.newline) + 1).coerceIn(visualStart, length)
        if (visualStart >= visualEnd) return@forEach

        // Text starts `horizontalPadding` to the right of the innermost bar (bar positions match drawBlockquotes).
        // Text origin is already at `horizontalPadding`, so indent == right edge of the innermost bar.
        val indentDp = bqStyle.startMargin.value + bqStyle.startPadding.value +
                last.level * bqStyle.borderWidth.value + (last.level - 1) * bqStyle.barGap.value
        val indentSp = (indentDp / fontScale).sp
        pendingStyles.add(
            PendingParagraphStyle(
                ParagraphStyle(textIndent = TextIndent(firstLine = indentSp, restLine = indentSp)),
                visualStart,
                visualEnd
            )
        )
        lastVisualEnd = visualEnd

        // '\n' just before this run (when it isn't already the end of the previous run)
        if (first.start > 0 && sourceText[first.start - 1] == '\n' && prevRunNewline != first.start - 1) {
            newlinesToHide.add(toVisual(first.start - 1))
        }
        // '\n' that ends this run (only when followed by another paragraph in the buffer)
        if (last.newline != -1 && visualEnd < length) {
            newlinesToHide.add(visualEnd - 1)
        }
        prevRunNewline = last.newline
    }

    if (pendingStyles.isEmpty()) return
    val text = asCharSequence()
    newlinesToHide.forEach { idx ->
        if (idx in 0 until length && text[idx] == '\n') {
            replace(idx, idx + 1, "\u200B")
        }
    }
    pendingStyles.forEach { pending ->
        try {
            addStyle(pending.style, pending.start, pending.end)
        } catch (_: Throwable) {
            return // Not inside OutputTransformation (e.g. unit tests) or invalid range
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun processMarkdownInput(
    state: HyphenTextState,
    buffer: TextFieldBuffer
) {
    val previousText = state.text
    val newLength = buffer.length
    val bufferCharSequence = buffer.asCharSequence()

    val cursorBefore = state.selection.start

    // Check if a deletion occurred (Backspace or batched delete)
    if (newLength < previousText.length && cursorBefore > 0) {
        val lastNewline = previousText.lastIndexOf('\n', cursorBefore - 1)
        val lineStart = if (lastNewline == -1) 0 else lastNewline + 1

        if (lineStart > 0 && previousText[lineStart - 1] == '\n') {
            val isBlockquote = state.isStyleAt(lineStart, MarkupStyle.Blockquote)
            if (isBlockquote) {
                val lineEnd = previousText.indexOf('\n', lineStart).let { if (it == -1) previousText.length else it }
                val lineText = previousText.substring(lineStart, lineEnd)
                val bqMatch = MarkdownConstants.BLOCKQUOTE_REGEX.find(lineText)
                val isPrefixOnly = bqMatch != null && bqMatch.groupValues[2].isEmpty()
                if (isPrefixOnly && cursorBefore >= lineStart && cursorBefore <= lineStart + lineText.length) {
                    buffer.revertAllChanges()
                    val startDelete = if (lineStart > 0) lineStart - 1 else lineStart
                    buffer.replace(startDelete, lineStart + lineText.length, "")
                    state.processInput(buffer)
                    return
                }
            }
        }

        if (state.isStyleAt(lineStart, MarkupStyle.Blockquote)) {
            val lineEnd = previousText.indexOf('\n', lineStart).let { if (it == -1) previousText.length else it }
            val lineText = previousText.substring(lineStart, lineEnd)
            val bqMatch = MarkdownConstants.BLOCKQUOTE_REGEX.find(lineText)
            if (bqMatch != null) {
                val prefixLen = bqMatch.value.length - bqMatch.groupValues[2].length
                if (cursorBefore == lineStart + prefixLen) {
                    val level = bqMatch.groupValues[1].count { it == '>' }.coerceIn(1, 3)
                    if (level == 1) {
                        if (lineStart < buffer.length && bufferCharSequence[lineStart] == '>') {
                            val hasSpace = lineStart + 1 < buffer.length &&
                                    (bufferCharSequence[lineStart + 1] == ' ' || bufferCharSequence[lineStart + 1] == '\u00A0')
                            if (!hasSpace) {
                                buffer.replace(lineStart, lineStart + 1, "")
                            }
                        }
                    } else {
                        val matchedPrefix = bqMatch.groupValues[1]
                        val hasSpaceBetween = matchedPrefix.lastIndexOf('>').let { lastGt ->
                            lastGt > 0 && matchedPrefix.substring(0, lastGt).any { it == ' ' || it == '\u00A0' }
                        }
                        val newPrefix = if (hasSpaceBetween) {
                            "> ".repeat(level - 1)
                        } else {
                            ">".repeat(level - 1) + " "
                        }
                        buffer.replace(lineStart, minOf(lineStart + prefixLen - 1, buffer.length), newPrefix)
                    }
                }
            }
        } else if ((state.isStyleAt(lineStart, MarkupStyle.CheckboxUnchecked) || state.isStyleAt(
                lineStart,
                MarkupStyle.CheckboxChecked
            )) && cursorBefore == lineStart + 6
        ) {
            val prefixEnd = lineStart + 5
            if (prefixEnd <= buffer.length) {
                val prefix = bufferCharSequence.substring(lineStart, prefixEnd)
                if (prefix == "- [ ]" || prefix == "* [ ]" || prefix == "- [x]" || prefix == "* [x]" || prefix == "- [X]" || prefix == "* [X]") {
                    buffer.replace(lineStart, prefixEnd, "")
                }
            }
        }
    }

    val isSoftEnter = run {
        if (!state.selection.collapsed) return@run false
        var newlineInserted = false
        var newlineIndex = -1
        for (i in 0 until buffer.changes.changeCount) {
            val range = buffer.changes.getRange(i)
            val originalRange = buffer.changes.getOriginalRange(i)
            if (originalRange.collapsed) {
                var nlIdx = -1
                for (j in range.min until range.max) {
                    if (bufferCharSequence[j] == '\n') {
                        nlIdx = j - range.min
                        break
                    }
                }
                if (nlIdx != -1) {
                    newlineInserted = true
                    newlineIndex = range.min + nlIdx
                    break
                }
            }
        }
        newlineInserted && newlineIndex == cursorBefore
    }

    if (isSoftEnter) {
        buffer.revertAllChanges()
        val handled = BlockStyleManager.handleSmartEnter(state, buffer)
        if (!handled) {
            buffer.insert(cursorBefore, "\n")
        }
    }

    state.processInput(buffer)
}


internal fun Modifier.drawBlockquotes(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    textLayoutResult: () -> TextLayoutResult?,
    scrollState: ScrollState,
    horizontalPadding: Dp = 18.dp
): Modifier = this.drawBehind {
    val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
    if (classified.blockquotes.isEmpty()) return@drawBehind
    val layout = textLayoutResult() ?: return@drawBehind
    val textLen = layout.layoutInput.text.length
    val scrollY = scrollState.value

    val bqVisualCache = HashMap<Int, Int>(classified.blockquotes.size * 2)
    fun cachedBqToVisual(offset: Int): Int =
        bqVisualCache.getOrPut(offset) { HyphenOffsetMapper.toVisual(offset, classified) }

    data class BqBarInterval(
        val top: Float,
        val bottom: Float,
        val level: Int
    )

    val rawBars = classified.blockquotes
        .mapNotNull { span ->
            val visualStart = cachedBqToVisual(span.start).coerceIn(0, textLen)
            val visualEnd = cachedBqToVisual(span.end).coerceIn(0, textLen)
            if (visualStart > visualEnd) return@mapNotNull null

            val startLine = layout.getLineForOffset(visualStart)
            val endLine = layout.getLineForOffset((visualEnd - 1).coerceAtLeast(visualStart))

            val top = layout.getLineTop(startLine) - scrollY
            val bottom = layout.getLineBottom(endLine) - scrollY
            val level = (span.style as? MarkupStyle.Blockquote)?.level?.coerceIn(1, 3) ?: 1
            BqBarInterval(top, bottom, level)
        }
        .sortedBy { it.top }

    if (rawBars.isNotEmpty()) {
        // Merge intervals for continuous background rendering
        val mergedIntervals = mutableListOf<Pair<Float, Float>>()
        var currentBg = rawBars[0].top to rawBars[0].bottom
        for (i in 1 until rawBars.size) {
            val next = rawBars[i].top to rawBars[i].bottom
            if (next.first <= currentBg.second + 2f) {
                currentBg = currentBg.first to maxOf(currentBg.second, next.second)
            } else {
                mergedIntervals.add(currentBg)
                currentBg = next
            }
        }
        mergedIntervals.add(currentBg)

        // Merge adjacent bar intervals with the same level
        val mergedBars = mutableListOf<BqBarInterval>()
        var currentBar = rawBars[0]
        for (i in 1 until rawBars.size) {
            val next = rawBars[i]
            if (next.level == currentBar.level && next.top <= currentBar.bottom + 2f) {
                currentBar = currentBar.copy(bottom = maxOf(currentBar.bottom, next.bottom))
            } else {
                mergedBars.add(currentBar)
                currentBar = next
            }
        }
        mergedBars.add(currentBar)

        val bqStyle = styleConfig.blockquoteStyle
        val isRtl = layout.layoutInput.layoutDirection == LayoutDirection.Rtl

        val startMargin = bqStyle.startMargin.toPx()
        val endMargin = bqStyle.endMargin.toPx()
        val borderWidth = bqStyle.borderWidth.toPx()
        val barGap = bqStyle.barGap.toPx()
        val startPadding = bqStyle.startPadding.toPx()
        val cornerRadius = CornerRadius(bqStyle.borderCornerRadius.toPx())

        // 1. Draw backgrounds
        mergedIntervals.forEach { (top, bottom) ->
            val bgLeft = if (isRtl) endMargin else startMargin
            val bgRight = if (isRtl) size.width - startMargin else size.width - endMargin
            val bgWidth = (bgRight - bgLeft).coerceAtLeast(0f)
            drawRoundRect(
                color = bqStyle.backgroundColor,
                topLeft = Offset(bgLeft, top),
                size = Size(bgWidth, bottom - top),
                cornerRadius = CornerRadius(bqStyle.cornerRadius.toPx())
            )
        }

        // 2. Draw vertical borders (bars) per bar interval according to its level
        mergedBars.forEach { bar ->
            repeat(bar.level) { i ->
                val barOffset = startMargin + startPadding + i * (borderWidth + barGap)
                val borderX = if (isRtl) {
                    size.width - borderWidth - barOffset
                } else {
                    barOffset
                }
                drawRoundRect(
                    color = bqStyle.borderColor,
                    topLeft = Offset(borderX, bar.top),
                    size = Size(borderWidth, bar.bottom - bar.top),
                    cornerRadius = cornerRadius
                )
            }
        }
    }
}