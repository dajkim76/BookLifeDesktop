package com.denser.hyphen.ui.internal

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.style.HyphenStyleConfig

internal const val SEAMLESS_BG_ANNOTATION_TAG = "hyphen_seamless_bg"

internal data class HighlightBgRange(
    val start: Int,
    val end: Int,
    val color: Color,
)

internal fun DrawScope.drawHighlightBgRanges(
    layout: TextLayoutResult,
    ranges: List<HighlightBgRange>,
    scrollY: Float = 0f,
) {
    if (ranges.isEmpty() || layout.lineCount <= 0) return
    val textLen = layout.layoutInput.text.length
    val maxOffset = minOf(textLen, layout.getLineEnd(layout.lineCount - 1))
    if (maxOffset <= 0) return

    for (range in ranges) {
        val s = range.start.coerceIn(0, maxOffset)
        val e = range.end.coerceIn(s, maxOffset)
        if (s >= e) continue

        val startLine = layout.getLineForOffset(s)
        val endLine = layout.getLineForOffset((e - 1).coerceAtLeast(s))
        for (line in startLine..endLine) {
            if (line >= layout.lineCount) break
            val lineStart = maxOf(s, layout.getLineStart(line))
            val lineEnd = minOf(e, layout.getLineEnd(line, visibleEnd = true))
            if (lineStart >= lineEnd) continue

            val firstBox = layout.getBoundingBox(lineStart)
            val lastBox = layout.getBoundingBox(lineEnd - 1)
            val left = minOf(firstBox.left, lastBox.left)
            val right = maxOf(firstBox.right, lastBox.right)
            if (right <= left) continue

            val top = layout.getLineTop(line) - scrollY
            val bottom = layout.getLineBottom(line) - scrollY
            if (bottom <= 0f || top >= size.height) continue

            drawRect(
                color = range.color,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
            )
        }
    }
}

internal fun Modifier.drawSeamlessViewerHighlights(
    annotatedString: AnnotatedString,
    textLayoutResult: () -> TextLayoutResult?,
): Modifier = this.drawBehind {
    val layout = textLayoutResult() ?: return@drawBehind
    val annotations = annotatedString.getStringAnnotations(
        tag = SEAMLESS_BG_ANNOTATION_TAG,
        start = 0,
        end = annotatedString.length,
    )
    if (annotations.isEmpty()) return@drawBehind
    val ranges = annotations.mapNotNull { ann ->
        val argb = ann.item.toIntOrNull() ?: return@mapNotNull null
        HighlightBgRange(start = ann.start, end = ann.end, color = Color(argb))
    }
    drawHighlightBgRanges(layout = layout, ranges = ranges, scrollY = 0f)
}

internal fun Modifier.drawEditorHighlights(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    textLayoutResult: () -> TextLayoutResult?,
    scrollY: () -> Float,
): Modifier = this.drawBehind {
    val layout = textLayoutResult() ?: return@drawBehind
    val textLen = layout.layoutInput.text.length
    if (textLen <= 0) return@drawBehind

    val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
    val visualCache = HashMap<Int, Int>(classified.sortedSpans.size * 2)
    fun toVisual(offset: Int): Int =
        visualCache.getOrPut(offset) { HyphenOffsetMapper.toVisual(offset, classified) }

    val ranges = ArrayList<HighlightBgRange>()

    classified.sortedSpans.forEach { span ->
        val bgColor: Color = when (val style = span.style) {
            is MarkupStyle.Highlight -> styleConfig.highlightStyle.background
            is MarkupStyle.InlineCode -> styleConfig.inlineCodeStyle.background
            is MarkupStyle.CustomColor -> styleConfig.customColorStyleResolver?.invoke(style.colorCode)?.background
                ?: Color.Unspecified
            else -> Color.Unspecified
        }
        if (bgColor != Color.Unspecified && bgColor.alpha > 0f) {
            val vs = toVisual(span.start).coerceIn(0, textLen)
            val ve = toVisual(span.end).coerceIn(0, textLen)
            if (vs < ve) {
                ranges.add(HighlightBgRange(vs, ve, bgColor))
            }
        }
    }

    val searchHighlights = state.searchHighlights
    val activeIdx = state.activeSearchIndex
    if (searchHighlights.isNotEmpty()) {
        searchHighlights.forEachIndexed { index, range ->
            val vs = toVisual(range.start).coerceIn(0, textLen)
            val ve = toVisual(range.end).coerceIn(0, textLen)
            if (vs < ve) {
                val color = if (index == activeIdx) Color(0xCCFFA726) else Color(0x55FFE082)
                ranges.add(HighlightBgRange(vs, ve, color))
            }
        }
    }

    if (ranges.isNotEmpty()) {
        drawHighlightBgRanges(layout = layout, ranges = ranges, scrollY = scrollY())
    }
}

internal fun AnnotatedString.Builder.addStyleWithSeamlessBackground(
    style: androidx.compose.ui.text.SpanStyle,
    start: Int,
    end: Int,
) {
    if (start >= end) return
    val bg = style.background
    if (bg != Color.Unspecified && bg.alpha > 0f) {
        addStringAnnotation(
            tag = SEAMLESS_BG_ANNOTATION_TAG,
            annotation = bg.toArgb().toString(),
            start = start,
            end = end,
        )
        addStyle(style.copy(background = Color.Unspecified), start, end)
    } else {
        addStyle(style, start, end)
    }
}
