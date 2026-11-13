package com.denser.hyphen.ui.internal

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.TriggerState
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.checkbox.InlineCheckbox
import com.denser.hyphen.ui.code.InlineCodeBlock
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.InlineImage
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.denser.hyphen.ui.link.InlineLink
import com.denser.hyphen.ui.mention.HyphenMentionConfig
import com.denser.hyphen.ui.mention.InlineMention
import com.denser.hyphen.ui.rule.InlineHorizontalRule
import com.denser.hyphen.ui.style.HyphenStyleConfig
import com.denser.hyphen.ui.table.InlineTable
import kotlin.math.roundToInt

@Composable
internal fun InlineContentHost(
    state: HyphenTextState,
    textLayoutResult: () -> TextLayoutResult?,
    scrollState: ScrollState,
    linkConfig: HyphenLinkConfig,
    mentionConfig: HyphenMentionConfig,
    imageConfig: HyphenImageConfig = HyphenImageConfig(),
    triggerPopup: @Composable (TriggerState) -> Unit,
    showDefaultSuggestionsPopup: Boolean,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    content: @Composable () -> Unit,
) {
    @OptIn(ExperimentalMaterial3Api::class)
    Box(modifier = modifier.clipToBounds()) {
        SubcomposeLayout { constraints ->
        @Suppress("UNUSED_VARIABLE")
        val version = state.spansVersion
        @Suppress("UNUSED_VARIABLE")
        val heightsVersion = state.blockHeightsVersion
        val standardConstraints = constraints.copy(minWidth = 0, minHeight = 0)

        val contentMeasurables = subcompose("content", content)
        val contentPlaceable = contentMeasurables.first().measure(constraints)

        val classified = state.getClassifiedSpans(styleConfig.indentSpaces)
        val overlaySpans = classified.overlaySpans

        val layoutResult = textLayoutResult()

        val styleCounts = mutableMapOf<MarkupStyle, Int>()
        val inlinePlaceables = overlaySpans.flatMap { span ->
            val occurrence = styleCounts.getOrDefault(span.style, 0)
            styleCounts[span.style] = occurrence + 1
            val key = Pair(span.style, occurrence)
            subcompose(key) {
                when (val style = span.style) {
                    is MarkupStyle.CheckboxUnchecked, is MarkupStyle.CheckboxChecked -> {
                        InlineCheckbox(style, span.start, state, textStyle)
                    }

                    is MarkupStyle.Link -> {
                        InlineLink(
                            span = span,
                            state = state,
                            linkConfig = linkConfig,
                        )
                    }

                    is MarkupStyle.Mention -> {
                        InlineMention(
                            span = span,
                            state = state,
                            mentionConfig = mentionConfig,
                        )
                    }

                    is MarkupStyle.Image -> {
                        InlineImage(
                            span = span,
                            state = state,
                            imageConfig = imageConfig,
                        )
                    }

                    is MarkupStyle.Table -> {
                        InlineTable(
                            span = span,
                            state = state,
                            styleConfig = styleConfig,
                            textStyle = textStyle,
                        )
                    }

                    is MarkupStyle.HorizontalRule -> {
                        InlineHorizontalRule(
                            span = span,
                            state = state,
                        )
                    }

                    is MarkupStyle.CodeBlock -> {
                        InlineCodeBlock(
                            span = span,
                            state = state,
                            styleConfig = styleConfig,
                            textStyle = textStyle,
                        )
                    }

                    else -> {}
                }
            }.map { measurable ->
                val finalConstraints = if ((span.style is MarkupStyle.Link || span.style is MarkupStyle.Mention) && layoutResult != null) {
                    val textLen = layoutResult.layoutInput.text.length
                    if (textLen == 0) {
                        Constraints.fixed(0, 0)
                    } else {
                        val transformedStart = HyphenOffsetMapper.toVisual(span.start, classified)
                            .coerceIn(0, textLen - 1)
                        val transformedEnd = HyphenOffsetMapper.toVisual(span.end, classified)
                            .coerceIn(0, textLen - 1)
                            .let { if (it > transformedStart) it else transformedStart }

                        val startBox = layoutResult.getBoundingBox(transformedStart)
                        val lastCharIndex = (transformedEnd - 1).coerceAtLeast(transformedStart)
                        val endBox = layoutResult.getBoundingBox(lastCharIndex)

                        val width = (endBox.right - startBox.left).coerceAtLeast(0f).roundToInt()
                        val height = (endBox.bottom - startBox.top).coerceAtLeast(0f).roundToInt()
                        Constraints.fixed(width, height)
                    }
                } else if (span.style is MarkupStyle.Image) {
                    val h = state.getImageHeight(span.style)
                    val imgHeight = with(this) { h.dp.roundToPx() }
                    Constraints.fixed(constraints.maxWidth, imgHeight)
                } else if (span.style is MarkupStyle.Table) {
                    val h = state.getTableHeight(span.style)
                    val tblHeight = with(this) { h.dp.roundToPx() }
                    Constraints.fixed(constraints.maxWidth, tblHeight)
                } else if (span.style is MarkupStyle.HorizontalRule) {
                    val hrHeight = with(this) { 14.dp.roundToPx() }
                    Constraints.fixed(constraints.maxWidth, hrHeight)
                } else if (span.style is MarkupStyle.CodeBlock) {
                    val totalHeightDp = state.getCodeBlockHeight(span.style)
                    val cbHeight = with(this) { totalHeightDp.dp.roundToPx() }
                    Constraints.fixed(constraints.maxWidth, cbHeight)
                } else {
                    standardConstraints
                }
                Pair(span, measurable.measure(finalConstraints))
            }
        }

        val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else contentPlaceable.width
        layout(layoutWidth, contentPlaceable.height) {
            contentPlaceable.placeRelative(0, 0)

            if (layoutResult != null) {
                val scrollY = scrollState.value
                val textLen = layoutResult.layoutInput.text.length
                val isRtl = layoutResult.layoutInput.layoutDirection == LayoutDirection.Rtl
                inlinePlaceables.forEach { (span, placeable) ->
                    if (textLen == 0) return@forEach

                    val transformedIndex = HyphenOffsetMapper.toVisual(span.start, classified)
                        .coerceIn(0, textLen - 1)
                    val boundingBox = layoutResult.getBoundingBox(transformedIndex)

                    val lineTop = boundingBox.top.roundToInt()
                    val lineBottom = boundingBox.bottom.roundToInt()
                    val lineHeight = lineBottom - lineTop
                    val x = boundingBox.left.roundToInt()

                    if (span.style is MarkupStyle.Link || span.style is MarkupStyle.Mention) {
                        placeable.place(x, lineTop - scrollY)
                    } else if (span.style is MarkupStyle.Image || span.style is MarkupStyle.Table || span.style is MarkupStyle.HorizontalRule || span.style is MarkupStyle.CodeBlock) {
                        val lineIndex = layoutResult.getLineForOffset(transformedIndex)
                        val blockLineTop = layoutResult.getLineTop(lineIndex).roundToInt()
                        placeable.place(0, blockLineTop - scrollY)
                    } else {
                        val cbX = if (isRtl) {
                            (boundingBox.right - placeable.width).roundToInt().coerceAtLeast(0)
                        } else {
                            x.coerceAtLeast(0)
                        }
                        val y = lineTop + (lineHeight - placeable.height) / 2 - scrollY
                        placeable.place(cbX, y)
                    }
                }
            }
        }
    }

        // Render trigger popup in standard composition outside SubcomposeLayout so closing it
        // disposes its Popup RootNodeOwner before CanvasLayersComposeSceneImpl measure/layout runs.
        val triggerState = state.activeTrigger
        val layoutResult = textLayoutResult()
        if (showDefaultSuggestionsPopup && triggerState != null && layoutResult != null) {
            val textLen = layoutResult.layoutInput.text.length
            if (textLen > 0) {
                @Suppress("UNUSED_VARIABLE")
                val version = state.spansVersion
                val classified = state.getClassifiedSpans(styleConfig.indentSpaces, state.text)
                val transformedIndex = HyphenOffsetMapper.toVisual(triggerState.startIndex, classified)
                    .coerceIn(0, textLen - 1)
                val boundingBox = layoutResult.getBoundingBox(transformedIndex)

                val x = boundingBox.left.roundToInt()
                val y = (boundingBox.top - scrollState.value).roundToInt()
                val lineHeightPx = (boundingBox.bottom - boundingBox.top).roundToInt().coerceAtLeast(1)
                val lineHeightDp = with(LocalDensity.current) { lineHeightPx.toDp() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(x, y) }
                        .width(0.dp)
                        .height(lineHeightDp)
                ) {
                    HyphenInlinePopup(
                        onDismiss = { state.updateActiveTrigger(null) },
                        focusable = false
                    ) {
                        Box(Modifier.heightIn(max = 400.dp)) {
                            triggerPopup(triggerState)
                        }
                    }
                }
            }
        }
    }
}