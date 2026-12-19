package com.denser.hyphen.ui.internal

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.TextRangeWith
import com.denser.hyphen.state.BlockStyleManager
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.style.HyphenStyleConfig
import com.mdiwebma.writer.getPlatform

internal fun handleHardwareKeyEvent(
    event: KeyEvent,
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    textLayoutResult: () -> TextLayoutResult? = { null },
): Boolean {
    val isPrimaryModifier = event.isCtrlPressed || event.isMetaPressed
    val isShift = event.isShiftPressed
    val isAlt = event.isAltPressed

    if (event.type == KeyEventType.KeyUp &&
        (event.key == Key.MoveHome || event.key == Key.MoveEnd) &&
        !isPrimaryModifier && !isAlt
    ) {
        if (state.homeEndHandledOnKeyDown) {
            state.homeEndHandledOnKeyDown = false
            return false
        }
        // macOS Korean IME consumes KeyDown when committing composition, delivering only KeyUp.
        val toEnd = event.key == Key.MoveEnd
        commitActiveImeComposition {
            moveCursorToLineBoundary(
                state = state,
                styleConfig = styleConfig,
                layout = textLayoutResult(),
                toEnd = toEnd,
                extendSelection = isShift,
            )
        }
        return true
    }

    val isKeyDown = event.type == KeyEventType.KeyDown
    if (!isKeyDown) return false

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

                Key.Enter, Key.NumPadEnter -> {
                    if (state.suggestionCount > 0) {
                        state.suggestionSelectionRequested = true
                        true
                    } else {
                        false
                    }
                }

                else -> false
            }
        }

        (event.key == Key.DirectionUp || event.key == Key.DirectionDown) &&
            !isPrimaryModifier && !isShift && !isAlt -> {
            moveCursorAcrossHiddenNewlineLine(
                state = state,
                styleConfig = styleConfig,
                layout = textLayoutResult(),
                up = event.key == Key.DirectionUp,
            )
        }

        (event.key == Key.MoveHome && !isPrimaryModifier && !isAlt) -> {
            state.homeEndHandledOnKeyDown = true
            commitActiveImeComposition {
                moveCursorToLineBoundary(
                    state = state,
                    styleConfig = styleConfig,
                    layout = textLayoutResult(),
                    toEnd = false,
                    extendSelection = isShift,
                )
            }
            true
        }

        (event.key == Key.MoveEnd && !isPrimaryModifier && !isAlt) -> {
            state.homeEndHandledOnKeyDown = true
            commitActiveImeComposition {
                moveCursorToLineBoundary(
                    state = state,
                    styleConfig = styleConfig,
                    layout = textLayoutResult(),
                    toEnd = true,
                    extendSelection = isShift,
                )
            }
            true
        }

        (event.key == Key.DirectionRight && event.isMetaPressed && !event.isCtrlPressed && !isAlt) -> {
            moveCursorToLineEndBeforeHiddenNewline(
                state = state,
                styleConfig = styleConfig,
                layout = textLayoutResult(),
                extendSelection = isShift,
            )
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

                Key.D -> {
                    state.deleteLine(); true
                }

                Key.I -> {
                    state.toggleStyle(MarkupStyle.Italic); true
                }

                Key.J -> {
                    state.toggleStyle(MarkupStyle.InlineCode); true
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

                Key.N -> {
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
                    state.toggleStyle(MarkupStyle.Highlight); true
                }

                Key.L -> {
                    state.toggleLink(); true
                }

                else -> false
            }
        }

        isPrimaryModifier && isShift && !isAlt -> {
            when (event.key) {
                Key.C -> {
                    state.toggleStyle(MarkupStyle.CheckboxUnchecked); true
                }

                Key.H -> {
                    state.toggleStyle(MarkupStyle.Highlight); true
                }

                Key.I -> {
                    state.showImageInsertDialog = true; true
                }

                Key.J -> {
                    state.insertCodeBlock(); true
                }

                Key.L -> {
                    state.toggleStyle(MarkupStyle.BulletList); true
                }

                Key.N -> {
                    state.toggleStyle(MarkupStyle.OrderedList); true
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

private val isDesktopTarget: Boolean by lazy { getPlatform().name.startsWith("Java") }

internal fun applyMarkdownStyles(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    baseTextStyle: TextStyle,
    buffer: TextFieldBuffer,
    spPerDpRatio: Float = 0.84f,
    horizontalPadding: Dp = 9.dp,
    fontScale: Float = 1f,
    onSpanStyle: ((SpanStyle, Int, Int) -> Unit)? = null,
    onParagraphStyle: ((ParagraphStyle, Int, Int) -> Unit)? = null,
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

        fun safeAddStyle(style: SpanStyle, start: Int, end: Int) {
            onSpanStyle?.invoke(style, start, end)
            // Skia SkParagraph on Desktop collapses trailing ASCII spaces inside a SpanStyle before a
            // line break, leaving getCursorRect at the start of the spaces. Swap those trailing spaces
            // to NBSP (1:1 length) in the visual buffer on Desktop before applying the SpanStyle.
            if (isDesktopTarget) {
                val safeStart = start.coerceIn(0, length)
                val safeEnd = end.coerceIn(safeStart, length)
                if (safeEnd > safeStart &&
                    (safeEnd == length || charAt(safeEnd) == '\n' || charAt(safeEnd) == '\u200B')
                ) {
                    var idx = safeEnd - 1
                    while (idx >= safeStart && charAt(idx) == ' ') {
                        replace(idx, idx + 1, "\u00A0")
                        idx--
                    }
                }
            }
            try {
                addStyle(style, start, end)
            } catch (_: IllegalStateException) {
                // Ignore when invoked outside OutputTransformation (e.g. in unit tests)
            }
        }

        // Prepare block paragraph styles and hide boundary '\n' BEFORE adding SpanStyles
        // so TextFieldBuffer.replace() never expands adjacent SpanStyle ranges (e.g. 200.sp Image).
        val applyPendingBlockStyles = prepareBlockParagraphStyles(
            state = state,
            classified = classified,
            sourceText = sourceText,
            styleConfig = styleConfig,
            baseTextStyle = baseTextStyle,
            horizontalPadding = horizontalPadding,
            fontScale = fontScale,
            toVisual = ::cachedToVisual,
            addSpanStyle = ::safeAddStyle,
            onParagraphStyle = onParagraphStyle
        )

        classified.sortedSpans.forEach { span ->
            val visualStart = cachedToVisual(span.start).coerceIn(0, length)
            val visualEnd = cachedToVisual(span.end).coerceIn(0, length)
            if (visualStart >= visualEnd) return@forEach

            when (span.style) {
                is MarkupStyle.Bold -> safeAddStyle(styleConfig.boldStyle, visualStart, visualEnd)
                is MarkupStyle.Italic -> safeAddStyle(styleConfig.italicStyle, visualStart, visualEnd)
                is MarkupStyle.Underline -> safeAddStyle(styleConfig.underlineStyle, visualStart, visualEnd)
                is MarkupStyle.Strikethrough -> safeAddStyle(styleConfig.strikethroughStyle, visualStart, visualEnd)
                is MarkupStyle.Highlight -> safeAddStyle(
                    styleConfig.highlightStyle.copy(background = Color.Unspecified),
                    visualStart,
                    visualEnd
                )
                is MarkupStyle.Superscript -> safeAddStyle(styleConfig.superscriptStyle, visualStart, visualEnd)
                is MarkupStyle.Subscript -> safeAddStyle(styleConfig.subscriptStyle, visualStart, visualEnd)
                is MarkupStyle.InlineCode -> safeAddStyle(
                    styleConfig.inlineCodeStyle.copy(background = Color.Unspecified),
                    visualStart,
                    visualEnd
                )
                is MarkupStyle.Link -> safeAddStyle(styleConfig.linkStyle, visualStart, visualEnd)
                is MarkupStyle.Mention -> {
                    val customStyle = styleConfig.mentionStyles[span.style.scheme]
                    safeAddStyle(customStyle ?: styleConfig.mentionStyle, visualStart, visualEnd)
                }

                is MarkupStyle.CustomColor -> {
                    styleConfig.customColorStyleResolver?.invoke(span.style.colorCode)?.let { customSpanStyle ->
                        safeAddStyle(
                            customSpanStyle.copy(background = Color.Unspecified),
                            visualStart,
                            visualEnd
                        )
                    }
                }

                is MarkupStyle.Blockquote -> {
                    val bqStyle = if (styleConfig.blockquoteFontFamily != null) {
                        styleConfig.blockquoteSpanStyle.copy(fontFamily = styleConfig.blockquoteFontFamily)
                    } else {
                        styleConfig.blockquoteSpanStyle
                    }
                    safeAddStyle(bqStyle, visualStart, visualEnd)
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
                        val bulletEnd = (markerStart + 1).coerceAtMost(prefixEnd)
                        styleConfig.bulletListStyle.prefixStyle?.let { safeAddStyle(it, markerStart, bulletEnd) }
                        if (bulletEnd < prefixEnd) {
                            safeAddStyle(SpanStyle(letterSpacing = 0.25.em), bulletEnd, prefixEnd)
                        }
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

        val highlights = state.searchHighlights
        val activeIdx = state.activeSearchIndex
        if (highlights.isNotEmpty()) {
            highlights.forEachIndexed { index, range ->
                val visualStart = cachedToVisual(range.start).coerceIn(0, length)
                val visualEnd = cachedToVisual(range.end).coerceIn(0, length)
                if (visualStart < visualEnd && index == activeIdx) {
                    safeAddStyle(SpanStyle(color = Color.Black), visualStart, visualEnd)
                }
            }
        }

        applyPendingBlockStyles()
    }
}

/**
 * Prepares [ParagraphStyle] ranges and swaps boundary '\n' characters for '\u200B' before
 * [SpanStyle]s are added to the buffer, returning a callback that applies the styles after
 * all text replacements are complete.
 */
private fun TextFieldBuffer.prepareBlockParagraphStyles(
    state: HyphenTextState,
    classified: HyphenOffsetMapper.ClassifiedSpans,
    sourceText: String,
    styleConfig: HyphenStyleConfig,
    baseTextStyle: TextStyle,
    horizontalPadding: Dp,
    fontScale: Float,
    toVisual: (Int) -> Int,
    addSpanStyle: (SpanStyle, Int, Int) -> Unit,
    onParagraphStyle: ((ParagraphStyle, Int, Int) -> Unit)? = null,
): () -> Unit {
    val hasCustomLineHeight = !baseTextStyle.lineHeight.isUnspecified
    val headingSpans = if (hasCustomLineHeight) {
        classified.sortedSpans.filter {
            it.style is MarkupStyle.H1 ||
                it.style is MarkupStyle.H2 ||
                it.style is MarkupStyle.H3 ||
                it.style is MarkupStyle.H4 ||
                it.style is MarkupStyle.H5 ||
                it.style is MarkupStyle.H6
        }
    } else emptyList()

    if (classified.blockquotes.isEmpty() && (!hasCustomLineHeight || (classified.replacedSpans.isEmpty() && headingSpans.isEmpty()))) {
        return {}
    }

    val safeFontScale = fontScale.coerceAtLeast(0.01f)
    val baseFontSizeSp = when (baseTextStyle.fontSize.type) {
        TextUnitType.Sp -> baseTextStyle.fontSize.value
        else -> 16f
    }
    val lineHeightMultiplier = when (baseTextStyle.lineHeight.type) {
        TextUnitType.Em -> baseTextStyle.lineHeight.value
        TextUnitType.Sp -> if (baseFontSizeSp > 0f) baseTextStyle.lineHeight.value / baseFontSizeSp else 1.3f
        else -> 1.3f
    }

    data class ParaSpec(
        val start: Int,
        val newline: Int,
        val bqLevel: Int = 0,
        val blockHeightDp: Float? = null,
        val headingFontSizeSp: Float? = null,
    )

    val specsByStart = sortedMapOf<Int, ParaSpec>()

    classified.blockquotes.forEach { bq ->
        val level = (bq.style as? MarkupStyle.Blockquote)?.level?.coerceIn(1, 3) ?: 1
        var lineStart = bq.start
        while (lineStart < bq.end && lineStart < sourceText.length) {
            val nl = sourceText.indexOf('\n', lineStart)
            specsByStart[lineStart] = ParaSpec(start = lineStart, newline = nl, bqLevel = level)
            if (nl == -1 || nl >= bq.end) break
            lineStart = nl + 1
        }
    }

    if (hasCustomLineHeight) {
        headingSpans.forEach { hSpan ->
            val hFontSize = when (hSpan.style) {
                is MarkupStyle.H1 -> styleConfig.h1Style.fontSize
                is MarkupStyle.H2 -> styleConfig.h2Style.fontSize
                is MarkupStyle.H3 -> styleConfig.h3Style.fontSize
                is MarkupStyle.H4 -> styleConfig.h4Style.fontSize
                is MarkupStyle.H5 -> styleConfig.h5Style.fontSize
                is MarkupStyle.H6 -> styleConfig.h6Style.fontSize
                else -> TextUnit.Unspecified
            }
            val hSp = when (hFontSize.type) {
                TextUnitType.Sp -> hFontSize.value
                TextUnitType.Em -> baseFontSizeSp * hFontSize.value
                else -> baseFontSizeSp
            }
            val lineStart = sourceText.lastIndexOf('\n', (hSpan.start - 1).coerceAtLeast(0)).let {
                if (it == -1 || hSpan.start == 0) 0 else it + 1
            }
            val nl = sourceText.indexOf('\n', hSpan.end.coerceAtMost(sourceText.length))
            val existing = specsByStart[lineStart]
            specsByStart[lineStart] = ParaSpec(
                start = lineStart,
                newline = nl,
                bqLevel = existing?.bqLevel ?: 0,
                headingFontSizeSp = hSp
            )
        }

        classified.replacedSpans.forEach { rep ->
            val heightDp = when (val s = rep.style) {
                is MarkupStyle.Image -> state.getImageHeight(s)
                is MarkupStyle.Table -> state.getTableHeight(s)
                is MarkupStyle.HorizontalRule -> 14f
                is MarkupStyle.CodeBlock -> state.getCodeBlockHeight(s)
                else -> null
            } ?: return@forEach

            val nl = if (rep.end < sourceText.length && sourceText[rep.end] == '\n') {
                rep.end
            } else {
                sourceText.indexOf('\n', rep.end.coerceAtMost(sourceText.length))
            }
            specsByStart[rep.start] = ParaSpec(
                start = rep.start,
                newline = nl,
                blockHeightDp = heightDp
            )
        }
    }

    // Group adjacent lines into runs only when they are pure blockquotes of the same level
    val runs = mutableListOf<MutableList<ParaSpec>>()
    specsByStart.values.forEach { spec ->
        val prev = runs.lastOrNull()?.last()
        val canMerge = prev != null &&
            prev.newline != -1 &&
            prev.newline + 1 == spec.start &&
            prev.bqLevel > 0 &&
            prev.bqLevel == spec.bqLevel &&
            prev.blockHeightDp == null &&
            spec.blockHeightDp == null &&
            prev.headingFontSizeSp == null &&
            spec.headingFontSizeSp == null
        if (canMerge) {
            runs.last().add(spec)
        } else {
            runs.add(mutableListOf(spec))
        }
    }

    val bqStyle = styleConfig.blockquoteStyle
    val newlinesToHide = mutableSetOf<Int>() // visual offsets
    val tinyFontOffsets = mutableSetOf<Int>() // visual offsets of hidden newlines on block lines
    data class PendingParagraphStyle(val style: ParagraphStyle, val start: Int, val end: Int)
    val pendingStyles = mutableListOf<PendingParagraphStyle>()
    var lastVisualEnd = 0
    var prevRunNewline = -2
    var trailingHeadingNlVisual = -1

    runs.forEach { run ->
        val first = run.first()
        val last = run.last()
        val visualStart = toVisual(first.start).coerceIn(lastVisualEnd, length)
        val rawVisualEnd = if (last.newline == -1) {
            length
        } else {
            (toVisual(last.newline) + 1).coerceIn(visualStart, length)
        }
        if (visualStart >= rawVisualEnd) return@forEach

        val isBlockElement = first.blockHeightDp != null
        val endsWithFinalBufferNewline = isBlockElement && last.newline != -1 && rawVisualEnd == length
        val visualEnd = if (endsWithFinalBufferNewline) {
            toVisual(last.newline).coerceIn(visualStart, length)
        } else {
            rawVisualEnd
        }
        if (visualStart >= visualEnd) return@forEach

        val textIndent = if (first.bqLevel > 0) {
            val indentDp = bqStyle.startMargin.value + bqStyle.startPadding.value +
                first.bqLevel * bqStyle.borderWidth.value + (first.bqLevel - 1) * bqStyle.barGap.value
            val indentSp = (indentDp / safeFontScale).sp
            TextIndent(firstLine = indentSp, restLine = indentSp)
        } else null

        val paragraphStyle = when {
            first.blockHeightDp != null -> {
                ParagraphStyle(
                    lineHeight = (first.blockHeightDp / safeFontScale).sp,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Proportional,
                        trim = LineHeightStyle.Trim.None,
                        mode = LineHeightStyle.Mode.Minimum
                    )
                )
            }
            first.headingFontSizeSp != null -> {
                val targetLineHeightSp = maxOf(
                    first.headingFontSizeSp * lineHeightMultiplier,
                    first.headingFontSizeSp * 1.2f
                ).sp
                val baseLhStyle = baseTextStyle.lineHeightStyle
                ParagraphStyle(
                    textIndent = textIndent,
                    lineHeight = targetLineHeightSp,
                    lineHeightStyle = LineHeightStyle(
                        alignment = baseLhStyle?.alignment ?: LineHeightStyle.Alignment.Proportional,
                        trim = baseLhStyle?.trim ?: LineHeightStyle.Trim.None,
                        mode = LineHeightStyle.Mode.Minimum
                    )
                )
            }
            else -> {
                ParagraphStyle(textIndent = textIndent)
            }
        }

        pendingStyles.add(PendingParagraphStyle(paragraphStyle, visualStart, visualEnd))
        lastVisualEnd = visualEnd

        // '\n' just before this run (when it isn't already the end of the previous run)
        if (first.start > 0 && sourceText[first.start - 1] == '\n' && prevRunNewline != first.start - 1) {
            newlinesToHide.add(toVisual(first.start - 1))
        }
        // '\n' that ends this run
        if (last.newline != -1) {
            if (endsWithFinalBufferNewline) {
                val nlVisual = toVisual(last.newline)
                newlinesToHide.add(nlVisual)
            } else if (first.headingFontSizeSp != null && rawVisualEnd == length) {
                // Heading ending the buffer with '\n': hide it and append a body-styled
                // trailing line so the heading keeps its own line height (no jump on typing)
                // while the empty last line keeps a body-sized cursor.
                trailingHeadingNlVisual = toVisual(last.newline)
            } else if (visualEnd < length) {
                val nlVisual = visualEnd - 1
                newlinesToHide.add(nlVisual)
                if (first.blockHeightDp != null) {
                    tinyFontOffsets.add(nlVisual)
                }
            }
        }
        prevRunNewline = last.newline
    }

    if (pendingStyles.isEmpty()) return {}
    val text = asCharSequence()
    newlinesToHide.forEach { idx ->
        if (idx in 0 until length && text[idx] == '\n') {
            replace(idx, idx + 1, "\u200B")
        }
    }
    if (trailingHeadingNlVisual == length - 1 && text[trailingHeadingNlVisual] == '\n') {
        replace(trailingHeadingNlVisual, trailingHeadingNlVisual + 1, "\u200B\u200B")
    }

    return {
        tinyFontOffsets.forEach { idx ->
            if (idx in 0 until length) {
                addSpanStyle(SpanStyle(fontSize = 1.sp, color = Color.Transparent), idx, idx + 1)
            }
        }
        pendingStyles.forEach { pending ->
            onParagraphStyle?.invoke(pending.style, pending.start, pending.end)
            try {
                addStyle(pending.style, pending.start, pending.end)
            } catch (_: Throwable) {
                return@forEach // Not inside OutputTransformation (e.g. unit tests) or invalid range
            }
        }
    }
}

/**
 * UP/DOWN into a line whose '\n' was hidden as '\u200B' (see [prepareBlockParagraphStyles]):
 * the default navigation resolves the zero-width glyph to the offset *after* it, which is the
 * start of the line we came from, so the caret never leaves it. Land before the hidden newline
 * instead. Returns false (default navigation) for every other line.
 */
private fun moveCursorAcrossHiddenNewlineLine(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    layout: TextLayoutResult?,
    up: Boolean,
): Boolean {
    if (layout == null || !state.selection.collapsed) return false
    val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
    val visualText = layout.layoutInput.text.text
    val cursorVisual = HyphenOffsetMapper.toVisual(state.selection.start, classified)
        .coerceIn(0, visualText.length)
    val line = layout.getLineForOffset(cursorVisual)
    val target = if (up) line - 1 else line + 1
    if (target !in 0 until layout.lineCount) return false

    val targetStart = layout.getLineStart(target)
    val targetEnd = layout.getLineEnd(target)
    if (targetEnd >= visualText.length || targetEnd <= targetStart || visualText[targetEnd - 1] != '\u200B') {
        return false
    }

    val x = layout.getCursorRect(cursorVisual).left
    val y = (layout.getLineTop(target) + layout.getLineBottom(target)) / 2f
    val visualOffset = layout.getOffsetForPosition(Offset(x, y)).coerceIn(targetStart, targetEnd - 1)
    val original = HyphenOffsetMapper.toOriginal(visualOffset, classified)
    state.textFieldState.edit {
        selection = TextRange(original.coerceIn(0, length))
    }
    return true
}

/**
 * END (or Cmd+Right on macOS) on a line whose '\n' was hidden as '\u200B':
 * `getLineEnd(line, visibleEnd = true)` does not strip '\u200B', so the default handler lands
 * at `lineEnd` (the start of the next paragraph/line). Land at `lineEnd - 1` (before '\u200B')
 * instead.
 */
private fun moveCursorToLineEndBeforeHiddenNewline(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    layout: TextLayoutResult?,
    extendSelection: Boolean,
): Boolean {
    if (layout == null) return false
    val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
    val visualText = layout.layoutInput.text.text
    val cursorVisual = HyphenOffsetMapper.toVisual(state.selection.end, classified)
        .coerceIn(0, visualText.length)
    val line = layout.getLineForOffset(cursorVisual)
    if (line !in 0 until layout.lineCount) return false

    val lineStart = layout.getLineStart(line)
    val lineEnd = layout.getLineEnd(line)
    if (lineEnd >= visualText.length || lineEnd <= lineStart || visualText[lineEnd - 1] != '\u200B') {
        return false
    }

    val targetVisual = lineEnd - 1
    val targetOriginal = HyphenOffsetMapper.toOriginal(targetVisual, classified)
    state.textFieldState.edit {
        val clampedEnd = targetOriginal.coerceIn(0, length)
        val newStart = if (extendSelection) selection.start.coerceIn(0, length) else clampedEnd
        selection = TextRange(newStart, clampedEnd)
    }
    return true
}

private fun moveCursorToLineBoundary(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    layout: TextLayoutResult?,
    toEnd: Boolean,
    extendSelection: Boolean,
): Boolean {
    if (toEnd && moveCursorToLineEndBeforeHiddenNewline(state, styleConfig, layout, extendSelection)) {
        return true
    }
    val targetOriginal = if (layout != null) {
        val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
        val visualText = layout.layoutInput.text.text
        val cursorVisual = HyphenOffsetMapper.toVisual(state.selection.end, classified)
            .coerceIn(0, visualText.length)
        val line = layout.getLineForOffset(cursorVisual)
        if (line in 0 until layout.lineCount) {
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line)
            val targetVisual = if (toEnd) {
                if (lineEnd > lineStart && lineEnd <= visualText.length && visualText[lineEnd - 1] == '\n') {
                    lineEnd - 1
                } else {
                    lineEnd
                }
            } else {
                lineStart
            }
            HyphenOffsetMapper.toOriginal(targetVisual, classified)
        } else {
            resolvePlainLineBoundary(state.text, state.selection.end, toEnd)
        }
    } else {
        resolvePlainLineBoundary(state.text, state.selection.end, toEnd)
    }
    state.textFieldState.edit {
        val clampedTarget = targetOriginal.coerceIn(0, length)
        val newStart = if (extendSelection) selection.start.coerceIn(0, length) else clampedTarget
        selection = TextRange(newStart, clampedTarget)
    }
    return true
}

private fun resolvePlainLineBoundary(text: String, cursor: Int, toEnd: Boolean): Int {
    val safeCursor = cursor.coerceIn(0, text.length)
    return if (toEnd) {
        val nextNl = text.indexOf('\n', safeCursor)
        if (nextNl == -1) text.length else nextNl
    } else {
        if (safeCursor == 0) 0 else text.lastIndexOf('\n', safeCursor - 1) + 1
    }
}

private data class SentinelRepair(
    val start: Int,
    val end: Int,
    val replacement: String
)

private fun isOutputSentinel(c: Char, hasMentions: Boolean): Boolean =
    c == '\u200B' || c == '\uFEFF' || (hasMentions && c == '\u200E')

private fun matchBlockquotePrefixAt(
    origText: String,
    origAbs: Int,
    origAbsLimit: Int,
    state: HyphenTextState
): Int {
    if (origAbs < 0 || origAbs >= origAbsLimit) return 0
    if (origAbs > 0 && origText[origAbs - 1] != '\n') return 0
    if (!state.isStyleAt(origAbs, MarkupStyle.Blockquote)) return 0
    val rawLineEnd = origText.indexOf('\n', origAbs).let { if (it == -1) origText.length else it }
    val match = MarkdownConstants.BLOCKQUOTE_REGEX.find(origText.substring(origAbs, rawLineEnd)) ?: return 0
    val prefixLen = match.value.length - match.groupValues[2].length
    return if (prefixLen > 0 && origAbs + prefixLen <= origAbsLimit) prefixLen else 0
}

private fun findBlockquotePrefixStartEndingAt(
    origText: String,
    origAbsMin: Int,
    origAbsEnd: Int,
    state: HyphenTextState
): Int {
    if (origAbsEnd <= origAbsMin) return -1
    val prevNl = origText.lastIndexOf('\n', origAbsEnd - 1)
    val lineStart = if (prevNl == -1) 0 else prevNl + 1
    if (lineStart < origAbsMin) return -1
    val prefixLen = matchBlockquotePrefixAt(origText, lineStart, origAbsEnd, state)
    return if (prefixLen > 0 && lineStart + prefixLen == origAbsEnd) lineStart else -1
}

private fun findNextBlockquotePrefixInRange(
    origText: String,
    searchStart: Int,
    origAbsLimit: Int,
    state: HyphenTextState
): Pair<Int, Int>? {
    if (searchStart >= origAbsLimit) return null
    var candidate = if (searchStart == 0 || origText[searchStart - 1] == '\n') {
        searchStart
    } else {
        val nextNl = origText.indexOf('\n', searchStart)
        if (nextNl == -1 || nextNl + 1 >= origAbsLimit) return null
        nextNl + 1
    }
    while (candidate < origAbsLimit) {
        val prefixLen = matchBlockquotePrefixAt(origText, candidate, origAbsLimit, state)
        if (prefixLen > 0) return candidate to prefixLen
        val nextNl = origText.indexOf('\n', candidate)
        if (nextNl == -1 || nextNl + 1 >= origAbsLimit) break
        candidate = nextNl + 1
    }
    return null
}

private fun collectSentinelRepairs(
    state: HyphenTextState,
    classified: HyphenOffsetMapper.ClassifiedSpans,
    origText: String,
    newSeq: CharSequence,
    origMin: Int,
    origMax: Int,
    newMin: Int,
    newMax: Int,
    hasMentions: Boolean,
    out: MutableList<SentinelRepair>
) {
    var origLeft = origMin
    var origRight = origMax
    var newLeft = newMin
    var newRight = newMax

    while (newLeft < newRight) {
        val cNew = newSeq[newLeft]
        if (origLeft < origRight && origText[origLeft] == cNew) {
            origLeft++
            newLeft++
        } else if (cNew == '\u200B') {
            if (origLeft < origRight &&
                origText[origLeft] == '\n' &&
                origLeft == origText.length - 1 &&
                newLeft + 1 < newRight &&
                newSeq[newLeft + 1] == '\u200B'
            ) {
                out.add(SentinelRepair(newLeft, newLeft + 2, "\n"))
                origLeft++
                newLeft += 2
            } else if (origLeft < origRight && origText[origLeft] == '\n') {
                out.add(SentinelRepair(newLeft, newLeft + 1, "\n"))
                origLeft++
                newLeft++
            } else {
                val rep = classified.replacedSpans.firstOrNull { it.start == origLeft && it.end <= origRight }
                if (rep != null) {
                    out.add(SentinelRepair(newLeft, newLeft + 1, origText.substring(rep.start, rep.end)))
                    origLeft = rep.end
                    newLeft++
                } else {
                    break
                }
            }
        } else if (cNew == '\uFEFF' && origLeft < origRight) {
            val prefixLen = matchBlockquotePrefixAt(origText, origLeft, origRight, state)
            if (prefixLen > 0) {
                out.add(SentinelRepair(newLeft, newLeft + 1, origText.substring(origLeft, origLeft + prefixLen)))
                origLeft += prefixLen
                newLeft++
            } else {
                break
            }
        } else if (hasMentions && cNew == '\u200E') {
            out.add(SentinelRepair(newLeft, newLeft + 1, ""))
            newLeft++
        } else {
            break
        }
    }

    while (newLeft < newRight) {
        val cNew = newSeq[newRight - 1]
        if (origRight > origLeft && origText[origRight - 1] == cNew) {
            origRight--
            newRight--
        } else if (cNew == '\u200B') {
            if (origRight > origLeft &&
                origText[origRight - 1] == '\n' &&
                origRight - 1 == origText.length - 1 &&
                newRight - 2 >= newLeft &&
                newSeq[newRight - 2] == '\u200B'
            ) {
                out.add(SentinelRepair(newRight - 2, newRight, "\n"))
                origRight--
                newRight -= 2
            } else if (origRight > origLeft && origText[origRight - 1] == '\n') {
                out.add(SentinelRepair(newRight - 1, newRight, "\n"))
                origRight--
                newRight--
            } else {
                val rep = classified.replacedSpans.firstOrNull { it.end == origRight && it.start >= origLeft }
                if (rep != null) {
                    out.add(SentinelRepair(newRight - 1, newRight, origText.substring(rep.start, rep.end)))
                    origRight = rep.start
                    newRight--
                } else {
                    break
                }
            }
        } else if (cNew == '\uFEFF' && origRight > origLeft) {
            val bqStart = findBlockquotePrefixStartEndingAt(origText, origLeft, origRight, state)
            if (bqStart != -1) {
                out.add(SentinelRepair(newRight - 1, newRight, origText.substring(bqStart, origRight)))
                origRight = bqStart
                newRight--
            } else {
                break
            }
        } else if (hasMentions && cNew == '\u200E') {
            out.add(SentinelRepair(newRight - 1, newRight, ""))
            newRight--
        } else {
            break
        }
    }

    var middleOrigCursor = origLeft
    var j = newLeft
    while (j < newRight) {
        when (newSeq[j]) {
            '\u200B' -> {
                val nlIdx = origText.indexOf('\n', middleOrigCursor).let {
                    if (it in middleOrigCursor until origRight) it else -1
                }
                val rep = classified.replacedSpans.firstOrNull { it.start >= middleOrigCursor && it.end <= origRight }
                if (nlIdx != -1 && (rep == null || nlIdx < rep.start)) {
                    if (nlIdx == origText.length - 1 && j + 1 < newRight && newSeq[j + 1] == '\u200B') {
                        out.add(SentinelRepair(j, j + 2, "\n"))
                        middleOrigCursor = nlIdx + 1
                        j += 2
                    } else {
                        out.add(SentinelRepair(j, j + 1, "\n"))
                        middleOrigCursor = nlIdx + 1
                        j++
                    }
                } else if (rep != null) {
                    out.add(SentinelRepair(j, j + 1, origText.substring(rep.start, rep.end)))
                    middleOrigCursor = rep.end
                    j++
                } else {
                    out.add(SentinelRepair(j, j + 1, ""))
                    j++
                }
            }
            '\uFEFF' -> {
                val bqMatch = findNextBlockquotePrefixInRange(origText, middleOrigCursor, origRight, state)
                if (bqMatch != null) {
                    val (bqStart, prefixLen) = bqMatch
                    out.add(SentinelRepair(j, j + 1, origText.substring(bqStart, bqStart + prefixLen)))
                    middleOrigCursor = bqStart + prefixLen
                } else {
                    out.add(SentinelRepair(j, j + 1, ""))
                }
                j++
            }
            '\u200E' -> {
                if (hasMentions) {
                    out.add(SentinelRepair(j, j + 1, ""))
                }
                j++
            }
            else -> j++
        }
    }
}

private fun adjustOffsetForRepair(offset: Int, repair: SentinelRepair): Int {
    val delta = repair.replacement.length - (repair.end - repair.start)
    return when {
        offset <= repair.start -> offset
        offset >= repair.end -> offset + delta
        else -> repair.start + repair.replacement.length
    }
}

/**
 * Prevents IME feedback of visual-only [applyMarkdownStyles] sentinels (`\u200B`, `\uFEFF`, `\u200E`)
 * from overwriting markdown tokens (`\n`, `> `, replaced blocks) or leaking into [HyphenTextState].
 */
@OptIn(ExperimentalFoundationApi::class)
private fun sanitizeOutputSentinels(
    state: HyphenTextState,
    buffer: TextFieldBuffer
) {
    val changes = buffer.changes
    val changeCount = changes.changeCount
    if (changeCount == 0) return

    val newSeq = buffer.asCharSequence()
    var hasZwOrBom = false
    var hasLrm = false
    for (i in 0 until changeCount) {
        val r = changes.getRange(i)
        val min = r.min.coerceIn(0, newSeq.length)
        val max = r.max.coerceIn(min, newSeq.length)
        for (j in min until max) {
            when (newSeq[j]) {
                '\u200B', '\uFEFF' -> hasZwOrBom = true
                '\u200E' -> hasLrm = true
            }
        }
        if (hasZwOrBom) break
    }
    if (!hasZwOrBom && !hasLrm) return

    val origText = buffer.originalText.toString()
    val classified = state.getClassifiedSpans(sourceText = origText)
    val hasMentions = classified.mentionPrefixStarts.isNotEmpty()
    if (!hasZwOrBom && !hasMentions) return

    val repairs = mutableListOf<SentinelRepair>()
    for (i in 0 until changeCount) {
        val newRange = changes.getRange(i)
        val origRange = changes.getOriginalRange(i)
        val newMin = newRange.min.coerceIn(0, newSeq.length)
        val newMax = newRange.max.coerceIn(newMin, newSeq.length)
        val origMin = origRange.min.coerceIn(0, origText.length)
        val origMax = origRange.max.coerceIn(origMin, origText.length)

        var rangeHasSentinel = false
        for (j in newMin until newMax) {
            if (isOutputSentinel(newSeq[j], hasMentions)) {
                rangeHasSentinel = true
                break
            }
        }
        if (!rangeHasSentinel) continue

        collectSentinelRepairs(
            state = state,
            classified = classified,
            origText = origText,
            newSeq = newSeq,
            origMin = origMin,
            origMax = origMax,
            newMin = newMin,
            newMax = newMax,
            hasMentions = hasMentions,
            out = repairs
        )
    }
    if (repairs.isEmpty()) return

    var selStart = buffer.selection.start
    var selEnd = buffer.selection.end
    repairs.sortByDescending { it.start }
    for (repair in repairs) {
        buffer.replace(repair.start, repair.end, repair.replacement)
        selStart = adjustOffsetForRepair(selStart, repair)
        selEnd = adjustOffsetForRepair(selEnd, repair)
    }
    buffer.selection = TextRange(
        selStart.coerceIn(0, buffer.length),
        selEnd.coerceIn(0, buffer.length)
    )
}

@OptIn(ExperimentalFoundationApi::class)
internal fun processMarkdownInput(
    state: HyphenTextState,
    buffer: TextFieldBuffer
) {
    sanitizeOutputSentinels(state, buffer)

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

internal fun Modifier.interceptLineEndTap(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    textLayoutResult: () -> TextLayoutResult?,
    scrollState: ScrollState,
    readOnly: Boolean,
    keyboardController: SoftwareKeyboardController?,
    horizontalPadding: Dp = 0.dp,
    hapticFeedback: HapticFeedback? = null,
): Modifier = this.pointerInput(state, readOnly, styleConfig, horizontalPadding, keyboardController, hapticFeedback) {
    val viewConfig = viewConfiguration
    val horizontalPaddingPx = horizontalPadding.toPx()

    fun resolveTapTargetOriginalOffset(position: Offset): Int {
        val layout = textLayoutResult() ?: return -1
        val contentY = position.y + scrollState.value
        val contentX = position.x - horizontalPaddingPx
        if (contentY !in 0f..layout.size.height.toFloat()) return -1
        val lineIndex = layout.getLineForVerticalPosition(contentY)
        val lineTop = layout.getLineTop(lineIndex)
        val lineBottom = layout.getLineBottom(lineIndex)
        if (contentY !in lineTop..lineBottom) return -1
        val visualLineStart = layout.getLineStart(lineIndex)
        val visualLineEnd = layout.getLineEnd(lineIndex)
        val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
        val targetVisualOffset = resolveLineEndTapVisualOffset(
            visualText = layout.layoutInput.text,
            visualLineStart = visualLineStart,
            visualLineEnd = visualLineEnd,
            classified = classified,
        )
        if (targetVisualOffset == -1) return -1
        val isRtl = layout.getParagraphDirection(
            visualLineStart.coerceIn(0, layout.layoutInput.text.length)
        ) == ResolvedTextDirection.Rtl
        val tapOffset = layout.getOffsetForPosition(
            Offset(contentX.coerceIn(0f, layout.size.width.toFloat()), contentY)
        )
        val isLineEndTap = isHiddenNewlineLineEndTap(
            isRtl = isRtl,
            contentX = contentX,
            lineLeft = layout.getLineLeft(lineIndex),
            lineRight = layout.getLineRight(lineIndex),
            tapOffset = tapOffset,
            targetVisualOffset = targetVisualOffset,
        )
        if (!isLineEndTap) return -1
        return HyphenOffsetMapper.toOriginal(targetVisualOffset, classified)
    }

    fun resolveDragOriginalOffset(position: Offset): Int? {
        val layout = textLayoutResult() ?: return null
        val contentY = position.y + scrollState.value
        val contentX = position.x - horizontalPaddingPx
        val textLength = layout.layoutInput.text.length
        val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
        if (contentY < 0f) return 0
        if (contentY > layout.size.height.toFloat()) {
            return HyphenOffsetMapper.toOriginal(textLength, classified)
        }
        val lineIndex = layout.getLineForVerticalPosition(contentY)
        val visualLineStart = layout.getLineStart(lineIndex)
        val visualLineEnd = layout.getLineEnd(lineIndex)
        val tapOffset = layout.getOffsetForPosition(
            Offset(contentX.coerceIn(0f, layout.size.width.toFloat()), contentY)
        )
        val targetVisualOffset = resolveLineEndTapVisualOffset(
            visualText = layout.layoutInput.text,
            visualLineStart = visualLineStart,
            visualLineEnd = visualLineEnd,
            classified = classified,
        )
        val resolvedVisual = if (targetVisualOffset != -1) {
            val isRtl = layout.getParagraphDirection(
                visualLineStart.coerceIn(0, textLength)
            ) == ResolvedTextDirection.Rtl
            val isLineEnd = isHiddenNewlineLineEndTap(
                isRtl = isRtl,
                contentX = contentX,
                lineLeft = layout.getLineLeft(lineIndex),
                lineRight = layout.getLineRight(lineIndex),
                tapOffset = tapOffset,
                targetVisualOffset = targetVisualOffset,
            )
            if (isLineEnd) targetVisualOffset else tapOffset
        } else {
            tapOffset
        }
        return HyphenOffsetMapper.toOriginal(resolvedVisual, classified)
    }

    fun placeCursorAt(originalOffset: Int) {
        state.textFieldState.edit {
            selection = TextRange(originalOffset.coerceIn(0, length))
        }
        state.clearUnfocusedCursor()
        state.focusRequester.requestFocus()
        if (!readOnly) {
            keyboardController?.show()
        }
    }

    fun updateDragSelection(anchorOffset: Int, position: Offset) {
        val dragOffset = resolveDragOriginalOffset(position) ?: return
        state.textFieldState.edit {
            selection = TextRange(
                anchorOffset.coerceIn(0, length),
                dragOffset.coerceIn(0, length)
            )
        }
    }

    awaitEachGesture {
        // Observe in Initial pass without consuming DOWN for touch so scrolling & child overlays
        // still work normally; for mouse DOWN, intercept immediately before BasicTextField moves caret.
        val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = true)
        if (down.type == PointerType.Mouse) {
            val originalOffset = resolveTapTargetOriginalOffset(down.position)
            if (originalOffset != -1) {
                placeCursorAt(originalOffset)
                down.consume()
                var hasDragged = false
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!hasDragged && (change.position - down.position).getDistance() > viewConfig.touchSlop) {
                        hasDragged = true
                    }
                    if (hasDragged) {
                        updateDragSelection(originalOffset, change.position)
                    }
                    change.consume()
                    if (!change.pressed) break
                }
            }
            return@awaitEachGesture
        }

        val lineEndOriginalOffset = resolveTapTargetOriginalOffset(down.position)
        if (lineEndOriginalOffset == -1) return@awaitEachGesture

        val downTime = down.uptimeMillis
        val downPos = down.position
        var releasedOrMoved = false

        withTimeoutOrNull(viewConfig.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                if (event.changes.size > 1) {
                    releasedOrMoved = true
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || change.isConsumed || (change.position - downPos).getDistance() > viewConfig.touchSlop) {
                    releasedOrMoved = true
                    break
                }
                if (!change.pressed) {
                    releasedOrMoved = true
                    if (change.changedToUp() &&
                        (change.uptimeMillis - downTime) <= viewConfig.longPressTimeoutMillis
                    ) {
                        placeCursorAt(lineEndOriginalOffset)
                        change.consume()
                    }
                    break
                }
            }
        }

        if (releasedOrMoved) return@awaitEachGesture

        // Long-press triggered on hidden-newline trailing whitespace: anchor at line end and track drag.
        hapticFeedback?.performHapticFeedback(HapticFeedbackType.LongPress)
        placeCursorAt(lineEndOriginalOffset)
        while (true) {
            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            updateDragSelection(lineEndOriginalOffset, change.position)
            change.consume()
            if (!change.pressed) break
        }
    }
}

internal fun isHiddenNewlineLineEndTap(
    isRtl: Boolean,
    contentX: Float,
    lineLeft: Float,
    lineRight: Float,
    tapOffset: Int,
    targetVisualOffset: Int,
): Boolean {
    val isInTrailingWhitespace = if (isRtl) contentX <= lineLeft else contentX >= lineRight
    return isInTrailingWhitespace || tapOffset > targetVisualOffset
}

internal fun resolveLineEndTapVisualOffset(
    visualText: CharSequence,
    visualLineStart: Int,
    visualLineEnd: Int,
    classified: HyphenOffsetMapper.ClassifiedSpans,
): Int {
    // Only intervene on non-final lines whose '\n' was hidden as '\u200B' to isolate a
    // ParagraphStyle boundary; regular '\n' lines and EOF empty lines use BasicTextField's
    // native tap handling.
    if (visualLineStart >= visualLineEnd || visualLineEnd >= visualText.length) return -1
    if (visualText[visualLineEnd - 1] != '\u200B') return -1

    val isReplacedBlockLine = classified.replacedSpans.any { rep ->
        val repVisual = HyphenOffsetMapper.toVisual(rep.start, classified)
        repVisual in visualLineStart until visualLineEnd
    }
    if (isReplacedBlockLine) return -1

    return visualLineEnd - 1
}