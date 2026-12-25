package com.denser.hyphen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size as CoilSize
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.hyphen_code_copy
import writer.shared.generated.resources.hyphen_empty_code_block
import writer.shared.generated.resources.hyphen_more
import writer.shared.generated.resources.hyphen_ok
import com.denser.hyphen.markdown.FootnoteParser
import com.denser.hyphen.markdown.HyphenViewerCache
import com.denser.hyphen.markdown.HyphenViewerParsedData
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.markdown.MarkdownProcessor
import com.denser.hyphen.model.FootnoteDefinition
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.code.SyntaxHighlighter
import com.denser.hyphen.ui.internal.addStyleWithSeamlessBackground
import com.denser.hyphen.ui.internal.drawSeamlessViewerHighlights
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.internal.FootnoteScrollState
import com.denser.hyphen.ui.internal.rememberFootnoteScrollState
import com.denser.hyphen.ui.internal.toAlphaMarker
import com.denser.hyphen.ui.internal.toRomanMarker
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.denser.hyphen.ui.mention.HyphenMentionConfig
import com.denser.hyphen.ui.style.HyphenStyleConfig
import com.denser.hyphen.ui.table.formatTableCellMarkdown

/**
 * A high-performance, lightweight read-only Markdown viewer composable.
 *
 * Unlike [HyphenBasicTextEditor], this viewer avoids SubcomposeLayout, text measurement loops,
 * and text editing states. It renders standard markdown as native [Text] spans, and slices
 * complex block elements (Images, Tables, CodeBlocks, Dividers) into a 1-pass [Column],
 * ensuring 60-120fps smooth scrolling inside RecyclerView and LazyColumn.
 *
 * @param markdown The raw markdown string to render.
 * @param modifier Optional [Modifier] applied to the viewer (e.g. for gestures, sizing, padding).
 * @param maxLines Maximum visible text lines. When text exceeds this limit, it is clamped.
 *   Defaults to [Int.MAX_VALUE] (no limit).
 * @param textStyle Typography applied to the base body text. Defaults to 16 sp.
 * @param styleConfig Visual styling configuration for all markdown elements.
 * @param imageConfig Configuration for image resolution and caching.
 * @param linkConfig Configuration for link styling and URL handling.
 * @param mentionConfig Configuration for mention spans.
 * @param onClick Optional callback invoked when non-interactive parts of the viewer are tapped.
 * @param onLinkClick Callback invoked when a link is clicked. If null, falls back to [linkConfig.onFollowLink] or system browser.
 * @param onImageClick Callback invoked when an image is clicked/tapped (e.g. to open full-screen viewer).
 * @param onOverflowChange Callback invoked with true if the rendered text exceeds [maxLines].
 * @param onTextLayout Callback invoked when text layout calculation completes.
 */
@Composable
fun HyphenViewer(
    markdown: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    expandable: Boolean = true,
    textStyle: TextStyle = TextStyle(fontSize = 16.sp),
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    imageConfig: HyphenImageConfig = HyphenImageConfig(),
    linkConfig: HyphenLinkConfig = HyphenLinkConfig(),
    mentionConfig: HyphenMentionConfig = HyphenMentionConfig(),
    codeBlockFontFamily: FontFamily? = null,
    tableFontFamily: FontFamily? = null,
    blockquoteFontFamily: FontFamily? = null,
    onClick: (() -> Unit)? = null,
    onLinkClick: ((url: String) -> Unit)? = null,
    onImageClick: ((url: String) -> Unit)? = null,
    onOverflowChange: ((Boolean) -> Unit)? = null,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
) {
    val effectiveStyleConfig = remember(styleConfig, codeBlockFontFamily, tableFontFamily, blockquoteFontFamily) {
        styleConfig.copy(
            codeBlockFontFamily = codeBlockFontFamily ?: styleConfig.codeBlockFontFamily,
            tableFontFamily = tableFontFamily ?: styleConfig.tableFontFamily,
            blockquoteFontFamily = blockquoteFontFamily ?: styleConfig.blockquoteFontFamily,
        )
    }
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current

    var isExpanded by remember(markdown, expandable) { mutableStateOf(false) }
    val effectiveMaxLines = if (expandable && isExpanded) Int.MAX_VALUE else maxLines

    val parsedData = remember(markdown) {
        HyphenViewerCache.getOrPut(markdown) { md ->
            val fnResult = FootnoteParser.parse(md)
            val cleanBody = fnResult.bodyMarkdown
            val mdResult = MarkdownProcessor.process(
                rawText = cleanBody,
                cursorPosition = -1
            )
            val cleanText = mdResult?.cleanText ?: cleanBody
            val spans = mdResult?.newSpans ?: emptyList()
            val nonBqBlocks = spans.filter {
                it.style is MarkupStyle.Image ||
                it.style is MarkupStyle.Table ||
                it.style is MarkupStyle.CodeBlock ||
                it.style is MarkupStyle.HorizontalRule
            }
            val bqBlocks = mergeBlockquoteSpans(cleanText, spans)
            val blockSpans = (nonBqBlocks + bqBlocks).sortedBy { it.start }
            HyphenViewerParsedData(
                footnoteResult = fnResult,
                markdownResult = mdResult,
                blockSpans = blockSpans
            )
        }
    }

    val footnoteParseResult = parsedData.footnoteResult
    val cleanBodyMarkdown = footnoteParseResult.bodyMarkdown
    val footnotes = footnoteParseResult.footnotes
    val footnoteLabels = footnoteParseResult.labelMap
    val footnoteScrollState = rememberFootnoteScrollState()
    var selectedFootnoteId by remember(markdown) { mutableStateOf<String?>(null) }
    val selectedFootnote = remember(selectedFootnoteId, footnotes) {
        selectedFootnoteId?.let { id -> footnotes.find { it.id == id } }
    }
    if (selectedFootnote != null) {
        ViewerFootnoteDialog(
            footnote = selectedFootnote,
            textStyle = textStyle,
            styleConfig = effectiveStyleConfig,
            linkConfig = linkConfig,
            onLinkClick = onLinkClick,
            uriHandler = uriHandler,
            onDismiss = { selectedFootnoteId = null },
        )
    }

    val parseResult = parsedData.markdownResult
    val cleanText = parseResult?.cleanText ?: cleanBodyMarkdown
    val spans = parseResult?.newSpans ?: emptyList()
    val blockSpans = parsedData.blockSpans

    val rootModifier = if (onClick != null) {
        modifier.clickable { onClick() }
    } else {
        modifier
    }

    // Fast-path: When there are no heavy block elements (covers >90% of notes/posts),
    // render everything in a single native Text composable for zero-cost performance.
    if (blockSpans.isEmpty()) {
        val fastPathRequester = remember { BringIntoViewRequester() }
        var footnoteOffsets by remember(cleanText, footnoteLabels) { mutableStateOf<Map<String, Int>>(emptyMap()) }

        val annotatedString = remember(cleanText, spans, effectiveStyleConfig, textStyle, onLinkClick, linkConfig, footnoteLabels) {
            buildViewerAnnotatedString(
                text = cleanText,
                spans = spans,
                styleConfig = effectiveStyleConfig,
                linkConfig = linkConfig,
                onLinkClick = onLinkClick,
                uriHandler = uriHandler,
                baseTextStyle = textStyle,
                footnoteLabels = footnoteLabels,
                onFootnoteClick = { id -> selectedFootnoteId = id },
                onFootnoteRefPositions = { offsets -> footnoteOffsets = offsets }
            )
        }

        var textLayoutResult by remember(markdown, effectiveMaxLines) { mutableStateOf<TextLayoutResult?>(null) }
        var isFastPathOverflow by remember(markdown, effectiveMaxLines) { mutableStateOf(false) }

        Column(modifier = rootModifier.fillMaxWidth()) {
            Text(
                text = annotatedString,
                modifier = Modifier
                    .fillMaxWidth()
                    .drawSeamlessViewerHighlights(annotatedString) { textLayoutResult }
                    .bringIntoViewRequester(fastPathRequester),
                style = textStyle,
                maxLines = effectiveMaxLines,
                overflow = if (effectiveMaxLines < Int.MAX_VALUE && !expandable) TextOverflow.Ellipsis else TextOverflow.Clip,
                onTextLayout = { result: TextLayoutResult ->
                    textLayoutResult = result
                    if (footnoteOffsets.isNotEmpty()) {
                        footnoteOffsets.forEach { (id, visualOffset) ->
                            val safeOffset = visualOffset.coerceIn(0, result.layoutInput.text.length)
                            val rect = result.getBoundingBox(safeOffset)
                            footnoteScrollState.registerRefPosition(id, fastPathRequester, rect)
                        }
                    }
                    val isOverflow = result.hasVisualOverflow || (effectiveMaxLines < Int.MAX_VALUE && result.lineCount > effectiveMaxLines)
                    isFastPathOverflow = isOverflow
                    if (onOverflowChange != null) {
                        onOverflowChange(isOverflow)
                    }
                    onTextLayout?.invoke(density) { result }
                }
            )

            if (footnotes.isNotEmpty() && (!isFastPathOverflow || isExpanded)) {
                ViewerFootnotes(
                    footnotes = footnotes,
                    textStyle = textStyle,
                    styleConfig = effectiveStyleConfig,
                    footnoteScrollState = footnoteScrollState,
                    linkConfig = linkConfig,
                    onLinkClick = onLinkClick,
                    uriHandler = uriHandler
                )
            }

            if (expandable && !isExpanded && isFastPathOverflow) {
                MoreTextButton(
                    text = effectiveStyleConfig.moreText.ifEmpty { stringResource(Res.string.hyphen_more) },
                    styleConfig = effectiveStyleConfig,
                    textStyle = textStyle,
                    onClick = { isExpanded = true }
                )
            }
        }
        return
    }

    // Block path: Slice text into chunks around block spans, rendered in a 1-pass Column.
    val segments = remember(cleanText, spans, blockSpans) {
        extractViewerSegments(cleanText, spans, blockSpans)
    }

    // Allocate line budget when maxLines is constrained
    val (displaySegments, hasTruncatedSegments) = remember(segments, effectiveMaxLines) {
        if (effectiveMaxLines == Int.MAX_VALUE) {
            segments.map { it to Int.MAX_VALUE } to false
        } else {
            val list = mutableListOf<Pair<ViewerSegment, Int>>()
            var remaining = effectiveMaxLines
            var truncated = false

            for (seg in segments) {
                if (remaining <= 0) {
                    truncated = true
                    break
                }
                when (seg) {
                    is ViewerSegment.TextSegment -> {
                        val textLines = seg.text.count { it == '\n' } + 1
                        list.add(seg to remaining)
                        if (textLines >= remaining) {
                            if (textLines > remaining || seg != segments.last()) {
                                truncated = true
                            }
                            remaining = 0
                        } else {
                            remaining -= textLines
                        }
                    }
                    is ViewerSegment.BlockquoteSegment -> {
                        val textLines = seg.items.sumOf { it.text.count { c -> c == '\n' } + 1 }
                        list.add(seg to remaining)
                        if (textLines >= remaining) {
                            if (textLines > remaining || seg != segments.last()) {
                                truncated = true
                            }
                            remaining = 0
                        } else {
                            remaining -= textLines
                        }
                    }
                    is ViewerSegment.ImageSegment -> {
                        list.add(seg to remaining)
                        remaining -= 3 // Count image as roughly 3 lines in preview
                    }
                    is ViewerSegment.TableSegment -> {
                        list.add(seg to remaining)
                        remaining -= 4 // Count table as roughly 4 lines in preview
                    }
                    is ViewerSegment.CodeBlockSegment -> {
                        list.add(seg to remaining)
                        remaining -= 3 // Count code block as roughly 3 lines in preview
                    }
                    is ViewerSegment.DividerSegment -> {
                        list.add(seg to remaining)
                        remaining -= 1
                    }
                }
            }
            list to truncated
        }
    }

    var isBlockPathOverflow by remember(markdown, effectiveMaxLines) { mutableStateOf(false) }

    val columnModifier = if (effectiveMaxLines < Int.MAX_VALUE) {
        rootModifier.clipToBounds()
    } else {
        rootModifier
    }

    Column(
        modifier = columnModifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        displaySegments.forEachIndexed { index, (segment, segMaxLines) ->
            when (segment) {
                is ViewerSegment.TextSegment -> {
                    ViewerText(
                        segment = segment,
                        segMaxLines = segMaxLines,
                        textStyle = textStyle,
                        styleConfig = effectiveStyleConfig,
                        linkConfig = linkConfig,
                        onLinkClick = onLinkClick,
                        uriHandler = uriHandler,
                        isLastVisible = index == displaySegments.lastIndex,
                        hasTruncatedSegments = hasTruncatedSegments,
                        onOverflowChange = { overflow ->
                            isBlockPathOverflow = overflow
                            onOverflowChange?.invoke(overflow || hasTruncatedSegments)
                        },
                        onTextLayout = onTextLayout,
                        isFirst = index == 0,
                        density = density,
                        expandable = expandable,
                        footnoteLabels = footnoteLabels,
                        footnoteScrollState = footnoteScrollState,
                        onFootnoteClick = { id -> selectedFootnoteId = id },
                    )
                }

                is ViewerSegment.BlockquoteSegment -> {
                    ViewerBlockquote(
                        segment = segment,
                        segMaxLines = segMaxLines,
                        textStyle = textStyle,
                        styleConfig = effectiveStyleConfig,
                        linkConfig = linkConfig,
                        onLinkClick = onLinkClick,
                        uriHandler = uriHandler,
                        modifier = Modifier.fillMaxWidth(),
                        expandable = expandable,
                        footnoteLabels = footnoteLabels,
                        footnoteScrollState = footnoteScrollState,
                        onFootnoteClick = { id -> selectedFootnoteId = id },
                    )
                }

                is ViewerSegment.ImageSegment -> {
                    ViewerImage(
                        style = segment.style,
                        imageConfig = imageConfig,
                        onImageClick = onImageClick,
                        maxLines = effectiveMaxLines
                    )
                }

                is ViewerSegment.TableSegment -> {
                    ViewerTable(
                        style = segment.style,
                        styleConfig = effectiveStyleConfig,
                        textStyle = textStyle,
                    )
                }

                is ViewerSegment.CodeBlockSegment -> {
                    ViewerCodeBlock(
                        style = segment.style,
                        styleConfig = effectiveStyleConfig,
                        textStyle = textStyle,
                    )
                }

                is ViewerSegment.DividerSegment -> {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        thickness = 2.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }

        if (footnotes.isNotEmpty() && (!hasTruncatedSegments && !isBlockPathOverflow || isExpanded)) {
            ViewerFootnotes(
                footnotes = footnotes,
                textStyle = textStyle,
                styleConfig = effectiveStyleConfig,
                footnoteScrollState = footnoteScrollState,
                linkConfig = linkConfig,
                onLinkClick = onLinkClick,
                uriHandler = uriHandler
            )
        }

        if (expandable && !isExpanded && (hasTruncatedSegments || isBlockPathOverflow)) {
            MoreTextButton(
                text = effectiveStyleConfig.moreText.ifEmpty { stringResource(Res.string.hyphen_more) },
                styleConfig = effectiveStyleConfig,
                textStyle = textStyle,
                onClick = { isExpanded = true }
            )
        }
    }
}

@Composable
private fun ViewerText(
    segment: ViewerSegment.TextSegment,
    segMaxLines: Int,
    textStyle: TextStyle,
    styleConfig: HyphenStyleConfig,
    linkConfig: HyphenLinkConfig,
    onLinkClick: ((url: String) -> Unit)?,
    uriHandler: androidx.compose.ui.platform.UriHandler,
    isLastVisible: Boolean,
    hasTruncatedSegments: Boolean,
    onOverflowChange: ((Boolean) -> Unit)?,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)?,
    isFirst: Boolean,
    density: Density,
    expandable: Boolean = false,
    footnoteLabels: Map<String, String> = emptyMap(),
    footnoteScrollState: FootnoteScrollState? = null,
    onFootnoteClick: ((id: String) -> Unit)? = null,
) {
    val textRequester = remember { BringIntoViewRequester() }
    var footnoteOffsets by remember(segment.text, footnoteLabels) { mutableStateOf<Map<String, Int>>(emptyMap()) }

    val annotatedString = remember(segment.text, segment.spans, styleConfig, textStyle, onLinkClick, linkConfig, footnoteLabels) {
        buildViewerAnnotatedString(
            text = segment.text,
            spans = segment.spans,
            styleConfig = styleConfig,
            linkConfig = linkConfig,
            onLinkClick = onLinkClick,
            uriHandler = uriHandler,
            baseTextStyle = textStyle,
            footnoteLabels = footnoteLabels,
            onFootnoteClick = onFootnoteClick,
            onFootnoteRefPositions = { offsets -> footnoteOffsets = offsets }
        )
    }
    var textLayoutResult by remember(segment.text, segMaxLines) { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = annotatedString,
        modifier = Modifier
            .fillMaxWidth()
            .drawSeamlessViewerHighlights(annotatedString) { textLayoutResult }
            .bringIntoViewRequester(textRequester),
        style = textStyle,
        maxLines = segMaxLines,
        overflow = if (segMaxLines < Int.MAX_VALUE && !expandable) TextOverflow.Ellipsis else TextOverflow.Clip,
        onTextLayout = { result: TextLayoutResult ->
            textLayoutResult = result
            if (footnoteOffsets.isNotEmpty() && footnoteScrollState != null) {
                footnoteOffsets.forEach { (id, visualOffset) ->
                    val safeOffset = visualOffset.coerceIn(0, result.layoutInput.text.length)
                    val rect = result.getBoundingBox(safeOffset)
                    footnoteScrollState.registerRefPosition(id, textRequester, rect)
                }
            }
            if (onOverflowChange != null && isLastVisible) {
                val isOverflow = hasTruncatedSegments || result.hasVisualOverflow || (segMaxLines < Int.MAX_VALUE && result.lineCount > segMaxLines)
                onOverflowChange(isOverflow)
            }
            if (isFirst) {
                onTextLayout?.invoke(density) { result }
            }
        }
    )
}

@Composable
private fun ViewerBlockquote(
    segment: ViewerSegment.BlockquoteSegment,
    segMaxLines: Int,
    textStyle: TextStyle,
    styleConfig: HyphenStyleConfig,
    linkConfig: HyphenLinkConfig,
    onLinkClick: ((url: String) -> Unit)?,
    uriHandler: androidx.compose.ui.platform.UriHandler,
    modifier: Modifier = Modifier,
    expandable: Boolean = false,
    footnoteLabels: Map<String, String> = emptyMap(),
    footnoteScrollState: FootnoteScrollState? = null,
    onFootnoteClick: ((id: String) -> Unit)? = null,
) {
    val bqStyle = styleConfig.blockquoteStyle
    val items = segment.items
    if (items.isEmpty()) return

    val borderWidth = bqStyle.borderWidth
    val barGap = bqStyle.barGap
    val startPadding = maxOf(bqStyle.startPadding, 6.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(
                    color = bqStyle.backgroundColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(bqStyle.cornerRadius.toPx())
                )
            }
            .padding(top = 6.dp, bottom = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items.forEachIndexed { itemIndex, item ->
                val level = item.level.coerceIn(1, 3)
                val itemRequester = remember { BringIntoViewRequester() }
                var itemFootnoteOffsets by remember(item.text, footnoteLabels) { mutableStateOf<Map<String, Int>>(emptyMap()) }

                val annotatedString = remember(item.text, item.spans, styleConfig, textStyle, onLinkClick, linkConfig, footnoteLabels) {
                    buildViewerAnnotatedString(
                        text = item.text,
                        spans = item.spans,
                        styleConfig = styleConfig,
                        linkConfig = linkConfig,
                        onLinkClick = onLinkClick,
                        uriHandler = uriHandler,
                        baseTextStyle = textStyle,
                        footnoteLabels = footnoteLabels,
                        onFootnoteClick = onFootnoteClick,
                        onFootnoteRefPositions = { offsets -> itemFootnoteOffsets = offsets }
                    )
                }

                val totalBarWidth = borderWidth * level + barGap * (level - 1)
                val contentStartPadding = startPadding + totalBarWidth + 8.dp

                val barFlags = remember(items, itemIndex, level) {
                    (0 until level).map { barIdx ->
                        val isPrevHasBar = itemIndex > 0 && items[itemIndex - 1].level.coerceIn(1, 3) > barIdx
                        val isNextHasBar = itemIndex < items.lastIndex && items[itemIndex + 1].level.coerceIn(1, 3) > barIdx
                        val isTop = !isPrevHasBar
                        val isBottom = !isNextHasBar
                        isTop to isBottom
                    }
                }

                val resolvedBqFontFamily = styleConfig.blockquoteFontFamily ?: textStyle.fontFamily
                val bqTextStyle = remember(textStyle, styleConfig.blockquoteSpanStyle, resolvedBqFontFamily) {
                    val merged = textStyle.merge(styleConfig.blockquoteSpanStyle)
                    if (resolvedBqFontFamily != null) merged.copy(fontFamily = resolvedBqFontFamily) else merged
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val isRtl = layoutDirection == LayoutDirection.Rtl
                            val borderWidthPx = borderWidth.toPx()
                            val barGapPx = barGap.toPx()
                            val startPaddingPx = startPadding.toPx()
                            val r = bqStyle.borderCornerRadius.toPx()

                            repeat(level) { barIdx ->
                                val (isTop, isBottom) = barFlags[barIdx]
                                val barOffset = startPaddingPx + barIdx * (borderWidthPx + barGapPx)
                                val borderX = if (isRtl) size.width - borderWidthPx - barOffset else barOffset
                                val topLeft = Offset(borderX, 0f)
                                val barSize = Size(borderWidthPx, size.height)

                                when {
                                    isTop && isBottom -> {
                                        drawRoundRect(
                                            color = bqStyle.borderColor,
                                            topLeft = topLeft,
                                            size = barSize,
                                            cornerRadius = CornerRadius(r, r)
                                        )
                                    }
                                    !isTop && !isBottom -> {
                                        drawRect(
                                            color = bqStyle.borderColor,
                                            topLeft = topLeft,
                                            size = barSize
                                        )
                                    }
                                    else -> {
                                        val path = Path().apply {
                                            addRoundRect(
                                                RoundRect(
                                                    rect = Rect(topLeft, barSize),
                                                    topLeft = if (isTop) CornerRadius(r, r) else CornerRadius.Zero,
                                                    topRight = if (isTop) CornerRadius(r, r) else CornerRadius.Zero,
                                                    bottomLeft = if (isBottom) CornerRadius(r, r) else CornerRadius.Zero,
                                                    bottomRight = if (isBottom) CornerRadius(r, r) else CornerRadius.Zero
                                                )
                                            )
                                        }
                                        drawPath(path, color = bqStyle.borderColor)
                                    }
                                }
                            }
                        }
                        .padding(
                            start = contentStartPadding,
                            end = 8.dp,
                            top = 0.dp,
                            bottom = 0.dp
                        )
                ) {
                    var bqItemTextLayoutResult by remember(item.text, segMaxLines) { mutableStateOf<TextLayoutResult?>(null) }
                    Text(
                        text = annotatedString,
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawSeamlessViewerHighlights(annotatedString) { bqItemTextLayoutResult }
                            .bringIntoViewRequester(itemRequester),
                        style = bqTextStyle,
                        maxLines = segMaxLines,
                        overflow = if (segMaxLines < Int.MAX_VALUE && !expandable) TextOverflow.Ellipsis else TextOverflow.Clip,
                        onTextLayout = { result: TextLayoutResult ->
                            bqItemTextLayoutResult = result
                            if (itemFootnoteOffsets.isNotEmpty() && footnoteScrollState != null) {
                                itemFootnoteOffsets.forEach { (id, visualOffset) ->
                                    val safeOffset = visualOffset.coerceIn(0, result.layoutInput.text.length)
                                    val rect = result.getBoundingBox(safeOffset)
                                    footnoteScrollState.registerRefPosition(id, itemRequester, rect)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreTextButton(
    text: String,
    styleConfig: HyphenStyleConfig,
    textStyle: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val defaultMoreColor = MaterialTheme.colorScheme.primary
    val baseStyle = textStyle.copy(
        color = defaultMoreColor,
        fontWeight = FontWeight.SemiBold
    )
    val finalStyle = styleConfig.moreTextStyle?.let { baseStyle.merge(it) } ?: baseStyle

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(top = 4.dp, bottom = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            style = finalStyle
        )
    }
}

/**
 * An overload of [HyphenViewer] that accepts an existing [HyphenTextState].
 */
@Composable
fun HyphenViewer(
    state: HyphenTextState,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    expandable: Boolean = true,
    textStyle: TextStyle = TextStyle(fontSize = 16.sp),
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    imageConfig: HyphenImageConfig = HyphenImageConfig(),
    linkConfig: HyphenLinkConfig = HyphenLinkConfig(),
    mentionConfig: HyphenMentionConfig = HyphenMentionConfig(),
    codeBlockFontFamily: FontFamily? = null,
    tableFontFamily: FontFamily? = null,
    blockquoteFontFamily: FontFamily? = null,
    onClick: (() -> Unit)? = null,
    onLinkClick: ((url: String) -> Unit)? = null,
    onImageClick: ((url: String) -> Unit)? = null,
    onOverflowChange: ((Boolean) -> Unit)? = null,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
) {
    HyphenViewer(
        markdown = state.textFieldState.text.toString(),
        modifier = modifier,
        maxLines = maxLines,
        expandable = expandable,
        textStyle = textStyle,
        styleConfig = styleConfig,
        imageConfig = imageConfig,
        linkConfig = linkConfig,
        mentionConfig = mentionConfig,
        codeBlockFontFamily = codeBlockFontFamily,
        tableFontFamily = tableFontFamily,
        blockquoteFontFamily = blockquoteFontFamily,
        onClick = onClick,
        onLinkClick = onLinkClick,
        onImageClick = onImageClick,
        onOverflowChange = onOverflowChange,
        onTextLayout = onTextLayout,
    )
}

internal data class BlockquoteItem(
    val text: String,
    val spans: List<MarkupStyleRange>,
    val level: Int
)

internal sealed interface ViewerSegment {
    data class TextSegment(val text: String, val spans: List<MarkupStyleRange>) : ViewerSegment
    data class ImageSegment(val style: MarkupStyle.Image) : ViewerSegment
    data class TableSegment(val style: MarkupStyle.Table) : ViewerSegment
    data class CodeBlockSegment(val style: MarkupStyle.CodeBlock) : ViewerSegment
    data class BlockquoteSegment(val items: List<BlockquoteItem>) : ViewerSegment
    data object DividerSegment : ViewerSegment
}

internal fun mergeBlockquoteSpans(
    cleanText: String,
    spans: List<MarkupStyleRange>
): List<MarkupStyleRange> {
    val bqSpans = spans.filter { it.style is MarkupStyle.Blockquote }.sortedBy { it.start }
    if (bqSpans.isEmpty()) return emptyList()

    val merged = mutableListOf<MarkupStyleRange>()
    var current = bqSpans[0]

    for (i in 1 until bqSpans.size) {
        val next = bqSpans[i]

        val betweenText = if (current.end <= next.start && next.start <= cleanText.length) {
            cleanText.substring(current.end, next.start)
        } else {
            null
        }

        val isConsecutive = betweenText != null &&
                betweenText.count { it == '\n' } <= 1 &&
                betweenText.all { it == ' ' || it == '\t' || it == '\n' || it == '\r' }

        if (isConsecutive) {
            current = MarkupStyleRange(
                style = current.style,
                start = current.start,
                end = next.end
            )
        } else {
            merged.add(current)
            current = next
        }
    }
    merged.add(current)
    return merged
}

internal fun extractViewerSegments(
    cleanText: String,
    spans: List<MarkupStyleRange>,
    blockSpans: List<MarkupStyleRange>
): List<ViewerSegment> {
    val list = mutableListOf<ViewerSegment>()
    var currentIndex = 0
    val textLen = cleanText.length

    fun addTextSegment(start: Int, end: Int) {
        if (start >= end) return
        val rawSlice = cleanText.substring(start, end)
        val hasContent = rawSlice.any { it != '\n' && it != '\r' && it != ' ' && it != '\t' }

        if (!hasContent) {
            val newlineCount = rawSlice.count { it == '\n' }
            val emptyLines = if (start > 0) newlineCount - 1 else newlineCount
            if (emptyLines > 0) {
                val blankText = if (emptyLines == 1) " " else "\n".repeat(emptyLines - 1) + " "
                list.add(ViewerSegment.TextSegment(blankText, emptyList()))
            }
            return
        }

        var actualStart = start
        if (start > 0 && actualStart < end) {
            if (cleanText[actualStart] == '\r' && actualStart + 1 < end && cleanText[actualStart + 1] == '\n') {
                actualStart += 2
            } else if (cleanText[actualStart] == '\n' || cleanText[actualStart] == '\r') {
                actualStart += 1
            }
        }

        var actualEnd = end
        if (end < textLen && actualEnd > actualStart) {
            if (cleanText[actualEnd - 1] == '\n' && actualEnd - 1 > actualStart && cleanText[actualEnd - 2] == '\r') {
                actualEnd -= 2
            } else if (cleanText[actualEnd - 1] == '\n' || cleanText[actualEnd - 1] == '\r') {
                actualEnd -= 1
            }
        }

        if (actualStart >= actualEnd) return

        val segText = cleanText.substring(actualStart, actualEnd)
        val segSpans = spans.filter { span ->
            span.start < actualEnd && span.end > actualStart &&
            span.style !is MarkupStyle.Image && span.style !is MarkupStyle.Table &&
            span.style !is MarkupStyle.CodeBlock && span.style !is MarkupStyle.HorizontalRule &&
            span.style !is MarkupStyle.Blockquote
        }.map { span ->
            span.copy(
                start = (span.start - actualStart).coerceIn(0, segText.length),
                end = (span.end - actualStart).coerceIn(0, segText.length)
            )
        }.filter { it.start < it.end }

        list.add(ViewerSegment.TextSegment(segText, segSpans))
    }

    for (block in blockSpans) {
        val blockStart = block.start.coerceIn(0, textLen)
        val blockEnd = block.end.coerceIn(blockStart, textLen)

        if (blockStart > currentIndex) {
            addTextSegment(currentIndex, blockStart)
        }

        when (val s = block.style) {
            is MarkupStyle.Image -> list.add(ViewerSegment.ImageSegment(s))
            is MarkupStyle.Table -> list.add(ViewerSegment.TableSegment(s))
            is MarkupStyle.CodeBlock -> list.add(ViewerSegment.CodeBlockSegment(s))
            is MarkupStyle.HorizontalRule -> list.add(ViewerSegment.DividerSegment)
            is MarkupStyle.Blockquote -> {
                val rawSlice = cleanText.substring(blockStart, blockEnd)
                val leadingTrim = rawSlice.takeWhile { it == '\n' || it == '\r' }.length
                val trailingTrim = rawSlice.takeLastWhile { it == '\n' || it == '\r' }.length
                val actualStart = blockStart + leadingTrim
                val actualEnd = blockEnd - trailingTrim
                if (actualStart < actualEnd) {
                    val blockBqSpans = spans.filter {
                        it.style is MarkupStyle.Blockquote &&
                        it.start < actualEnd && it.end > actualStart
                    }.sortedBy { it.start }

                    data class BqRange(val start: Int, val end: Int, val level: Int)
                    val groupedRanges = mutableListOf<BqRange>()
                    if (blockBqSpans.isNotEmpty()) {
                        var curRange = BqRange(blockBqSpans[0].start, blockBqSpans[0].end, (blockBqSpans[0].style as MarkupStyle.Blockquote).level)
                        for (i in 1 until blockBqSpans.size) {
                            val nextSpan = blockBqSpans[i]
                            val lvl = (nextSpan.style as MarkupStyle.Blockquote).level
                            if (lvl == curRange.level && nextSpan.start <= curRange.end + 1) {
                                curRange = curRange.copy(end = nextSpan.end)
                            } else {
                                groupedRanges.add(curRange)
                                curRange = BqRange(nextSpan.start, nextSpan.end, lvl)
                            }
                        }
                        groupedRanges.add(curRange)
                    }

                    val items = groupedRanges.mapNotNull { range ->
                        val rStart = range.start.coerceIn(actualStart, actualEnd)
                        val rEnd = range.end.coerceIn(actualStart, actualEnd)
                        if (rStart >= rEnd) return@mapNotNull null

                        val itemText = cleanText.substring(rStart, rEnd)
                        val itemSpans = spans.filter { span ->
                            span.start < rEnd && span.end > rStart &&
                            span.style !is MarkupStyle.Image && span.style !is MarkupStyle.Table &&
                            span.style !is MarkupStyle.CodeBlock && span.style !is MarkupStyle.HorizontalRule
                        }.map { span ->
                            span.copy(
                                start = (span.start - rStart).coerceIn(0, itemText.length),
                                end = (span.end - rStart).coerceIn(0, itemText.length)
                            )
                        }.filter { it.start < it.end }

                        BlockquoteItem(
                            text = itemText,
                            spans = itemSpans,
                            level = range.level.coerceIn(1, 3)
                        )
                    }

                    val finalItems = if (items.isNotEmpty()) items else {
                        val segText = cleanText.substring(actualStart, actualEnd)
                        listOf(BlockquoteItem(segText, emptyList(), 1))
                    }
                    list.add(ViewerSegment.BlockquoteSegment(finalItems))
                }
            }
            else -> {}
        }
        currentIndex = blockEnd
    }

    if (currentIndex < textLen) {
        addTextSegment(currentIndex, textLen)
    }
    return list
}

private data class ViewerMarkerReplacement(
    val origStart: Int,
    val origEnd: Int,
    val newMarker: String,
)

internal fun buildViewerAnnotatedString(
    text: String,
    spans: List<MarkupStyleRange>,
    styleConfig: HyphenStyleConfig,
    linkConfig: HyphenLinkConfig,
    onLinkClick: ((url: String) -> Unit)?,
    uriHandler: androidx.compose.ui.platform.UriHandler,
    baseTextStyle: TextStyle = TextStyle.Default,
    footnoteLabels: Map<String, String> = emptyMap(),
    onFootnoteClick: ((id: String) -> Unit)? = null,
    onFootnoteRefPositions: ((Map<String, Int>) -> Unit)? = null,
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")
    val textLength = text.length

    val hasCustomLineHeight = !baseTextStyle.lineHeight.isUnspecified
    val headingSpans = if (hasCustomLineHeight) {
        spans.filter {
            it.style is MarkupStyle.H1 ||
                it.style is MarkupStyle.H2 ||
                it.style is MarkupStyle.H3 ||
                it.style is MarkupStyle.H4 ||
                it.style is MarkupStyle.H5 ||
                it.style is MarkupStyle.H6
        }
    } else emptyList()

    // 1. Collect line-marker replacements for BulletList, OrderedList, Checkboxes, and Footnote references
    val replacements = mutableListOf<ViewerMarkerReplacement>()

    if (headingSpans.isNotEmpty()) {
        val newlinesToHide = mutableSetOf<Int>()
        headingSpans.forEach { hSpan ->
            val hStart = hSpan.start.coerceIn(0, textLength)
            val hEnd = hSpan.end.coerceIn(hStart, textLength)
            val lineStart = text.lastIndexOf('\n', (hStart - 1).coerceAtLeast(0)).let {
                if (it == -1 || hStart == 0) 0 else it + 1
            }
            if (lineStart > 0 && text[lineStart - 1] == '\n') {
                newlinesToHide.add(lineStart - 1)
            }
            val nl = text.indexOf('\n', hEnd)
            if (nl != -1) {
                newlinesToHide.add(nl)
            }
        }
        newlinesToHide.forEach { nlIdx ->
            replacements.add(ViewerMarkerReplacement(nlIdx, nlIdx + 1, "\u200B"))
        }
    }

    val footnoteRefs = mutableListOf<Triple<String, Int, Int>>() // id, origStart, origEnd
    FootnoteParser.FOOTNOTE_TOKEN_REGEX.findAll(text).forEach { match ->
        val id = match.groupValues[1]
        val label = match.groupValues[2]
        val origStart = match.range.first
        val origEnd = match.range.last + 1
        val newMarker = "[$label]"
        replacements.add(ViewerMarkerReplacement(origStart, origEnd, newMarker))
        footnoteRefs.add(Triple(id, origStart, origEnd))
    }

    spans.forEach { span ->
        val start = span.start.coerceIn(0, textLength)
        val end = span.end.coerceIn(start, textLength)
        if (start >= end) return@forEach

        val lineText = text.substring(start, end)
        var indentSpacesCount = 0
        for (ch in lineText) {
            when (ch) {
                ' ', '\u00A0' -> indentSpacesCount += 1
                '\t' -> indentSpacesCount += styleConfig.indentSpaces
                else -> break
            }
        }
        val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
        val markerStart = start + leadingCharsLen
        val afterIndent = lineText.substring(leadingCharsLen)
        val level = indentSpacesCount / styleConfig.indentSpaces.coerceAtLeast(1)

        when (span.style) {
            is MarkupStyle.BulletList -> {
                if (markerStart + 2 <= end) {
                    val marker = text.substring(markerStart, markerStart + 2)
                    if (marker.length >= 2 && marker[0] in listOf('-', '*', '+', '•', '●', '○', '■') && (marker[1] == ' ' || marker[1] == '\u00A0')) {
                        val bulletSymbol = when (level % 3) {
                            0 -> "● "
                            1 -> "○ "
                            else -> "■ "
                        }
                        replacements.add(
                            ViewerMarkerReplacement(
                                origStart = markerStart,
                                origEnd = markerStart + 2,
                                newMarker = bulletSymbol
                            )
                        )
                    }
                }
            }

            is MarkupStyle.OrderedList -> {
                val dotIndexInLine = lineText.indexOf('.', leadingCharsLen)
                if (dotIndexInLine != -1 && dotIndexInLine > leadingCharsLen) {
                    val numStr = lineText.substring(leadingCharsLen, dotIndexInLine).trim()
                    val number = numStr.toIntOrNull()
                    val hasSpaceAfterDot = dotIndexInLine + 1 < lineText.length &&
                            (lineText[dotIndexInLine + 1] == ' ' || lineText[dotIndexInLine + 1] == '\u00A0')

                    if (number != null && hasSpaceAfterDot) {
                        val spaceChar = lineText[dotIndexInLine + 1]
                        val oldMarkerLen = (dotIndexInLine - leadingCharsLen) + 2
                        val markerEnd = markerStart + oldMarkerLen
                        val newMarkerSymbol = when (level % 3) {
                            0 -> null // Level 0: Keep original numeric marker e.g. "1. "
                            1 -> "${toAlphaMarker(number)}.$spaceChar"
                            else -> "${toRomanMarker(number)}.$spaceChar"
                        }
                        if (newMarkerSymbol != null) {
                            replacements.add(
                                ViewerMarkerReplacement(
                                    origStart = markerStart,
                                    origEnd = markerEnd,
                                    newMarker = newMarkerSymbol
                                )
                            )
                        }
                    }
                }
            }

            is MarkupStyle.CheckboxUnchecked -> {
                val origMarkerLen = when {
                    afterIndent.length >= 6 &&
                            afterIndent[0] in listOf('-', '*', '+') &&
                            (afterIndent[1] == ' ' || afterIndent[1] == '\u00A0') &&
                            afterIndent[2] == '[' && (afterIndent[3] == ' ' || afterIndent[3] == '\u00A0') && afterIndent[4] == ']' &&
                            (afterIndent[5] == ' ' || afterIndent[5] == '\u00A0') -> 6
                    afterIndent.length >= 5 &&
                            afterIndent[0] in listOf('-', '*', '+') &&
                            (afterIndent[1] == ' ' || afterIndent[1] == '\u00A0') &&
                            afterIndent[2] == '[' && afterIndent[3] == ']' &&
                            (afterIndent[4] == ' ' || afterIndent[4] == '\u00A0') -> 5
                    else -> 0
                }
                if (origMarkerLen > 0) {
                    replacements.add(
                        ViewerMarkerReplacement(
                            origStart = markerStart,
                            origEnd = markerStart + origMarkerLen,
                            newMarker = "☐ "
                        )
                    )
                }
            }

            is MarkupStyle.CheckboxChecked -> {
                val isCheckboxChecked = afterIndent.length >= 6 &&
                        afterIndent[0] in listOf('-', '*', '+') &&
                        (afterIndent[1] == ' ' || afterIndent[1] == '\u00A0') &&
                        afterIndent[2] == '[' && (afterIndent[3] == 'x' || afterIndent[3] == 'X') && afterIndent[4] == ']' &&
                        (afterIndent[5] == ' ' || afterIndent[5] == '\u00A0')
                if (isCheckboxChecked) {
                    replacements.add(
                        ViewerMarkerReplacement(
                            origStart = markerStart,
                            origEnd = markerStart + 6,
                            newMarker = "☑ "
                        )
                    )
                }
            }

            is MarkupStyle.Blockquote -> {
                val lineText = text.substring(start, end)
                val bqMatch = MarkdownConstants.BLOCKQUOTE_REGEX.find(lineText)
                if (bqMatch != null) {
                    val prefixLen = bqMatch.value.length - bqMatch.groupValues[2].length
                    if (prefixLen > 0) {
                        replacements.add(
                            ViewerMarkerReplacement(
                                origStart = start,
                                origEnd = start + prefixLen,
                                newMarker = ""
                            )
                        )
                    }
                }
            }

            else -> {}
        }
    }

    // 2. Apply replacements and build visual text
    val sortedReplacements = replacements.sortedBy { it.origStart }
    val visualTextBuilder = java.lang.StringBuilder()
    var lastIdx = 0

    for (rep in sortedReplacements) {
        if (rep.origStart < lastIdx) continue
        visualTextBuilder.append(text.substring(lastIdx, rep.origStart))
        visualTextBuilder.append(rep.newMarker)
        lastIdx = rep.origEnd
    }
    if (lastIdx < text.length) {
        visualTextBuilder.append(text.substring(lastIdx))
    }
    val visualText = visualTextBuilder.toString()

    // 3. Offset mapper from original text indices to visualText indices
    fun mapOffset(origOffset: Int): Int {
        var offset = origOffset
        for (rep in sortedReplacements) {
            val oldLen = rep.origEnd - rep.origStart
            val delta = rep.newMarker.length - oldLen
            if (origOffset >= rep.origEnd) {
                offset += delta
            } else if (origOffset > rep.origStart) {
                offset = rep.origStart + rep.newMarker.length
            }
        }
        return offset.coerceIn(0, visualText.length)
    }

    if (footnoteRefs.isNotEmpty()) {
        val footnoteOffsets = mutableMapOf<String, Int>()
        footnoteRefs.forEach { (id, origStart, _) ->
            val visualStart = mapOffset(origStart)
            if (!footnoteOffsets.containsKey(id)) {
                footnoteOffsets[id] = visualStart
            }
        }
        onFootnoteRefPositions?.invoke(footnoteOffsets)
    }

    // 4. Build AnnotatedString with styled spans
    return buildAnnotatedString {
        append(visualText)

        spans.forEach { span ->
            val origStart = span.start.coerceIn(0, textLength)
            val origEnd = span.end.coerceIn(origStart, textLength)
            if (origStart >= origEnd) return@forEach

            val start = mapOffset(origStart)
            val end = mapOffset(origEnd)
            if (start >= end && span.style !is MarkupStyle.Blockquote) return@forEach

            when (val s = span.style) {
                is MarkupStyle.Bold -> addStyle(styleConfig.boldStyle, start, end)
                is MarkupStyle.Italic -> addStyle(styleConfig.italicStyle, start, end)
                is MarkupStyle.Underline -> addStyle(styleConfig.underlineStyle, start, end)
                is MarkupStyle.Strikethrough -> addStyle(styleConfig.strikethroughStyle, start, end)
                is MarkupStyle.Highlight -> addStyleWithSeamlessBackground(styleConfig.highlightStyle, start, end)
                is MarkupStyle.Superscript -> addStyle(styleConfig.superscriptStyle, start, end)
                is MarkupStyle.Subscript -> addStyle(styleConfig.subscriptStyle, start, end)
                is MarkupStyle.InlineCode -> addStyleWithSeamlessBackground(styleConfig.inlineCodeStyle, start, end)
                is MarkupStyle.CustomColor -> {
                    styleConfig.customColorStyleResolver?.invoke(s.colorCode)?.let {
                        addStyleWithSeamlessBackground(it, start, end)
                    }
                }
                is MarkupStyle.H1 -> addStyle(styleConfig.h1Style, start, end)
                is MarkupStyle.H2 -> addStyle(styleConfig.h2Style, start, end)
                is MarkupStyle.H3 -> addStyle(styleConfig.h3Style, start, end)
                is MarkupStyle.H4 -> addStyle(styleConfig.h4Style, start, end)
                is MarkupStyle.H5 -> addStyle(styleConfig.h5Style, start, end)
                is MarkupStyle.H6 -> addStyle(styleConfig.h6Style, start, end)
                is MarkupStyle.Blockquote -> {
                    val level = s.level.coerceIn(1, 3)
                    addStringAnnotation(tag = "blockquote", annotation = "$level", start = start, end = end)
                    if (start < end) {
                        val bqStyle = if (styleConfig.blockquoteFontFamily != null) {
                            styleConfig.blockquoteSpanStyle.copy(fontFamily = styleConfig.blockquoteFontFamily)
                        } else {
                            styleConfig.blockquoteSpanStyle
                        }
                        addStyle(bqStyle, start, end)
                    }
                }

                is MarkupStyle.BulletList -> {
                    val lineText = text.substring(origStart, origEnd)
                    val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
                    val markerStart = (start + leadingCharsLen).coerceAtMost(end)
                    val bulletEnd = (markerStart + 1).coerceAtMost(end)
                    val prefixEnd = (markerStart + 2).coerceAtMost(end)
                    styleConfig.bulletListStyle.prefixStyle?.let { addStyle(it, markerStart, bulletEnd) }
                    if (bulletEnd < prefixEnd) {
                        addStyle(SpanStyle(letterSpacing = 0.25.em), bulletEnd, prefixEnd)
                    }
                    styleConfig.bulletListStyle.contentStyle?.let { addStyle(it, prefixEnd, end) }
                }

                is MarkupStyle.OrderedList -> {
                    val lineText = text.substring(origStart, origEnd)
                    val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
                    val visualLine = visualText.substring(start, end)
                    val dotIdx = visualLine.indexOf('.', leadingCharsLen)
                    val prefixEnd = if (dotIdx != -1) (start + dotIdx + 2).coerceAtMost(end) else start
                    if (prefixEnd > start) {
                        styleConfig.orderedListStyle.prefixStyle?.let { addStyle(it, start, prefixEnd) }
                        styleConfig.orderedListStyle.contentStyle?.let { addStyle(it, prefixEnd, end) }
                    } else {
                        styleConfig.orderedListStyle.contentStyle?.let { addStyle(it, start, end) }
                    }
                }

                is MarkupStyle.CheckboxUnchecked -> {
                    val lineText = text.substring(origStart, origEnd)
                    val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
                    val prefixEnd = (start + leadingCharsLen + 2).coerceAtMost(end)
                    styleConfig.checkboxUncheckedStyle?.let { addStyle(it, prefixEnd, end) }
                }

                is MarkupStyle.CheckboxChecked -> {
                    val lineText = text.substring(origStart, origEnd)
                    val leadingCharsLen = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
                    val prefixEnd = (start + leadingCharsLen + 2).coerceAtMost(end)
                    styleConfig.checkboxCheckedStyle?.let { addStyle(it, prefixEnd, end) }
                }

                is MarkupStyle.Mention -> {
                    val customStyle = styleConfig.mentionStyles[s.scheme] ?: styleConfig.mentionStyle
                    addStyle(customStyle, start, end)
                }
                is MarkupStyle.Link -> {
                    val rawUrl = MarkdownConstants.cleanDestinationUrl(s.url)
                    val normalizedUrl = if (rawUrl.matches(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:.*"))) {
                        rawUrl
                    } else {
                        "https://$rawUrl"
                    }
                    val linkAnnotation = LinkAnnotation.Url(
                        url = normalizedUrl,
                        styles = TextLinkStyles(style = styleConfig.linkStyle),
                        linkInteractionListener = { annotation ->
                            val target = (annotation as? LinkAnnotation.Url)?.url ?: normalizedUrl
                            if (onLinkClick != null) {
                                onLinkClick(target)
                            } else if (linkConfig.onFollowLink != null) {
                                linkConfig.onFollowLink.invoke(target)
                            } else {
                                try {
                                    uriHandler.openUri(target)
                                } catch (_: Throwable) {}
                            }
                        }
                    )
                    addLink(linkAnnotation, start, end)
                }
                else -> {}
            }
        }

        if (footnoteRefs.isNotEmpty()) {
            val defaultFootnoteRefStyle = styleConfig.footnoteRefStyle ?: SpanStyle(
                color = styleConfig.linkStyle.color,
                baselineShift = BaselineShift.Superscript,
                fontSize = 0.75.em,
                fontWeight = FontWeight.Bold
            )
            footnoteRefs.forEach { (id, origStart, origEnd) ->
                val start = mapOffset(origStart)
                val end = mapOffset(origEnd)
                if (start < end) {
                    val link = LinkAnnotation.Clickable(
                        tag = "footnote_$id",
                        styles = TextLinkStyles(style = defaultFootnoteRefStyle),
                        linkInteractionListener = {
                            onFootnoteClick?.invoke(id)
                        }
                    )
                    addLink(link, start, end)
                    addStyle(defaultFootnoteRefStyle, start, end)
                }
            }
        }

        if (headingSpans.isNotEmpty()) {
            val baseFontSizeSp = when (baseTextStyle.fontSize.type) {
                TextUnitType.Sp -> baseTextStyle.fontSize.value
                else -> 16f
            }
            val lineHeightMultiplier = when (baseTextStyle.lineHeight.type) {
                TextUnitType.Em -> baseTextStyle.lineHeight.value
                TextUnitType.Sp -> if (baseFontSizeSp > 0f) baseTextStyle.lineHeight.value / baseFontSizeSp else 1.3f
                else -> 1.3f
            }
            val baseLhStyle = baseTextStyle.lineHeightStyle
            var lastVisualEnd = 0

            headingSpans.sortedBy { it.start }.forEach { hSpan ->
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
                val hStart = hSpan.start.coerceIn(0, textLength)
                val hEnd = hSpan.end.coerceIn(hStart, textLength)
                val lineStart = text.lastIndexOf('\n', (hStart - 1).coerceAtLeast(0)).let {
                    if (it == -1 || hStart == 0) 0 else it + 1
                }
                val nl = text.indexOf('\n', hEnd)
                val visualStart = mapOffset(lineStart).coerceIn(lastVisualEnd, visualText.length)
                val rawVisualEnd = if (nl == -1) {
                    visualText.length
                } else {
                    (mapOffset(nl) + 1).coerceIn(visualStart, visualText.length)
                }
                val endsWithFinalNewline = nl != -1 && rawVisualEnd == visualText.length
                val visualEnd = if (endsWithFinalNewline) {
                    mapOffset(nl).coerceIn(visualStart, visualText.length)
                } else {
                    rawVisualEnd
                }
                if (visualStart < visualEnd) {
                    val targetLineHeightSp = maxOf(
                        hSp * lineHeightMultiplier,
                        hSp * 1.2f
                    ).sp
                    addStyle(
                        ParagraphStyle(
                            lineHeight = targetLineHeightSp,
                            lineHeightStyle = LineHeightStyle(
                                alignment = baseLhStyle?.alignment ?: LineHeightStyle.Alignment.Proportional,
                                trim = baseLhStyle?.trim ?: LineHeightStyle.Trim.None,
                                mode = LineHeightStyle.Mode.Minimum
                            )
                        ),
                        visualStart,
                        visualEnd
                    )
                    lastVisualEnd = visualEnd
                }
            }
        }
    }
}

@Composable
private fun ViewerFootnotes(
    footnotes: List<FootnoteDefinition>,
    textStyle: TextStyle,
    styleConfig: HyphenStyleConfig,
    footnoteScrollState: FootnoteScrollState,
    linkConfig: HyphenLinkConfig = HyphenLinkConfig(),
    onLinkClick: ((url: String) -> Unit)? = null,
    uriHandler: androidx.compose.ui.platform.UriHandler = LocalUriHandler.current,
    modifier: Modifier = Modifier
) {
    if (footnotes.isEmpty()) return

    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    val defaultContentStyle = styleConfig.footnoteContentStyle ?: SpanStyle()
    val baseTextStyle = textStyle.copy(fontSize = (textStyle.fontSize.value * 0.92f).sp)
    val contentTextStyle = remember(baseTextStyle, defaultContentStyle) {
        baseTextStyle.merge(defaultContentStyle)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 8.dp),
            thickness = 1.dp,
            color = dividerColor
        )

        footnotes.forEach { fn ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Footnote label e.g. [1]
                Text(
                    text = "[${fn.label}]",
                    style = contentTextStyle.copy(
                        fontWeight = FontWeight.Bold,
                        color = styleConfig.linkStyle.color
                    ),
                    modifier = Modifier
                        .alignByBaseline()
                        .clickable {
                            footnoteScrollState.scrollToRef(fn.id)
                        }
                )

                val annotatedContent = remember(fn.content, styleConfig, linkConfig, onLinkClick) {
                    val mdResult = MarkdownProcessor.process(fn.content, -1)
                    val cleanText = mdResult?.cleanText ?: fn.content
                    val spans = mdResult?.newSpans ?: emptyList()
                    val baseAnnotated = buildViewerAnnotatedString(
                        text = cleanText,
                        spans = spans,
                        styleConfig = styleConfig,
                        linkConfig = linkConfig,
                        onLinkClick = onLinkClick,
                        uriHandler = uriHandler
                    )
                    val defaultBacklinkStyle = styleConfig.footnoteBacklinkStyle ?: SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = styleConfig.linkStyle.color
                    )
                    buildAnnotatedString {
                        append(baseAnnotated)
                        append(" ")
                        val backlinkStart = length
                        append("↩")
                        val backlinkEnd = length
                        val backlink = LinkAnnotation.Clickable(
                            tag = "footnote_backlink_${fn.id}",
                            styles = TextLinkStyles(style = defaultBacklinkStyle),
                            linkInteractionListener = {
                                footnoteScrollState.scrollToRef(fn.id)
                            }
                        )
                        addLink(backlink, backlinkStart, backlinkEnd)
                        addStyle(defaultBacklinkStyle, backlinkStart, backlinkEnd)
                    }
                }

                Text(
                    text = annotatedContent,
                    style = contentTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .alignByBaseline()
                )
            }
        }
    }
}

@Composable
private fun ViewerFootnoteDialog(
    footnote: FootnoteDefinition,
    textStyle: TextStyle,
    styleConfig: HyphenStyleConfig,
    linkConfig: HyphenLinkConfig,
    onLinkClick: ((url: String) -> Unit)?,
    uriHandler: androidx.compose.ui.platform.UriHandler,
    onDismiss: () -> Unit,
) {
    val defaultContentStyle = styleConfig.footnoteContentStyle ?: SpanStyle()
    val contentTextStyle = remember(textStyle, defaultContentStyle) {
        textStyle.merge(defaultContentStyle)
    }
    val annotatedContent = remember(footnote.content, styleConfig, linkConfig, onLinkClick, textStyle) {
        val mdResult = MarkdownProcessor.process(footnote.content, -1)
        val cleanText = mdResult?.cleanText ?: footnote.content
        val spans = mdResult?.newSpans ?: emptyList()
        buildViewerAnnotatedString(
            text = cleanText,
            spans = spans,
            styleConfig = styleConfig,
            linkConfig = linkConfig,
            onLinkClick = onLinkClick,
            uriHandler = uriHandler,
            baseTextStyle = textStyle,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        title = {
            Text(
                text = "[${footnote.label}]",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = textStyle.fontFamily,
                    fontWeight = FontWeight.Bold,
                    color = styleConfig.linkStyle.color,
                ),
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = annotatedContent,
                    style = contentTextStyle,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(Res.string.hyphen_ok),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}

@Composable
private fun ViewerImage(
    style: MarkupStyle.Image,
    imageConfig: HyphenImageConfig,
    onImageClick: ((url: String) -> Unit)?,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val platformContext = LocalPlatformContext.current
    val imageModel: Any = remember(style.url, style.width, style.height, imageConfig.baseDir, platformContext) {
        val resolved = com.denser.hyphen.ui.image.resolveImageModel(style.url, imageConfig.baseDir)
        if (style.width == null && style.height == null) {
            ImageRequest.Builder(platformContext)
                .data(resolved)
                .size(CoilSize.ORIGINAL)
                .build()
        } else {
            resolved
        }
    }

    val clickHandler = onImageClick ?: imageConfig.onImageClick

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val containerMaxWidth = maxWidth

        val imageModifier = remember(style.width, style.height, containerMaxWidth, maxLines) {
            val isConstrained = maxLines < Int.MAX_VALUE
            when {
                style.width != null && style.height != null -> {
                    val w = minOf(style.width.dp, containerMaxWidth)
                    val h = if (isConstrained) minOf(style.height.dp, 140.dp) else style.height.dp
                    Modifier
                        .width(w)
                        .height(h)
                }
                style.width != null -> {
                    val w = minOf(style.width.dp, containerMaxWidth)
                    val base = Modifier.width(w)
                    if (isConstrained) base.heightIn(max = 140.dp) else base
                }
                style.height != null -> {
                    val h = if (isConstrained) minOf(style.height.dp, 140.dp) else style.height.dp
                    Modifier
                        .widthIn(max = containerMaxWidth)
                        .height(h)
                }
                else -> {
                    val base = Modifier.widthIn(max = containerMaxWidth)
                    if (isConstrained) base.heightIn(max = 140.dp) else base
                }
            }
        }

        val contentScale = when {
            style.width != null && style.height != null -> ContentScale.Crop
            style.width != null -> ContentScale.FillWidth
            style.height != null -> ContentScale.FillHeight
            else -> ContentScale.Inside
        }

        val imageClickModifier = if (clickHandler != null) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                clickHandler.invoke(style.url)
            }
        } else {
            Modifier
        }

        AsyncImage(
            model = imageModel,
            contentDescription = style.alt,
            modifier = imageModifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                .then(imageClickModifier),
            contentScale = contentScale
        )
    }
}

@Composable
private fun ViewerTable(
    style: MarkupStyle.Table,
    styleConfig: HyphenStyleConfig,
    textStyle: TextStyle = TextStyle.Default,
    modifier: Modifier = Modifier,
) {
    val tableData = style.data
    val isDark = isSystemInDarkTheme()
    val headerBg = if (isDark) Color(0xFF2B2D31) else Color(0xFFF1F3F5)
    val headerTextColor = MaterialTheme.colorScheme.onSurface
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        val colCount = maxOf(tableData.headers.size, tableData.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val resolvedFontSize = if (styleConfig.tableFontSize.isSpecified) styleConfig.tableFontSize else 12.sp
        val resolvedLineHeight = (resolvedFontSize.value * (16f / 12f)).sp
        val resolvedFontFamily = styleConfig.tableFontFamily ?: textStyle.fontFamily
        val baseTableTextStyle = MaterialTheme.typography.bodySmall.copy(
            fontSize = resolvedFontSize,
            lineHeight = resolvedLineHeight,
            fontFamily = resolvedFontFamily
        )
        val headerStyle = baseTableTextStyle.copy(
            fontWeight = FontWeight.Bold,
            color = headerTextColor
        )
        val bodyStyle = baseTableTextStyle.copy(
            color = MaterialTheme.colorScheme.onSurface
        )

        val minCellWidth = 60.dp
        val maxCellWidth = maxOf(280.dp, maxWidth * 0.75f)
        val horizontalPaddingDp = 24.dp

        val formattedHeaders = remember(tableData.headers, colCount, styleConfig) {
            (0 until colCount).map { colIdx ->
                formatTableCellMarkdown(tableData.headers.getOrElse(colIdx) { "" }, styleConfig)
            }
        }

        val formattedRows = remember(tableData.rows, colCount, styleConfig) {
            tableData.rows.map { row ->
                (0 until colCount).map { colIdx ->
                    formatTableCellMarkdown(row.getOrElse(colIdx) { "" }, styleConfig)
                }
            }
        }

        val colWidths = remember(formattedHeaders, formattedRows, maxWidth, density, textMeasurer, headerStyle, bodyStyle) {
            (0 until colCount).map { colIdx ->
                val headerText = formattedHeaders[colIdx]
                val headerWidthPx = if (headerText.isNotEmpty()) {
                    textMeasurer.measure(
                        text = headerText,
                        style = headerStyle
                    ).size.width
                } else 0

                val maxCellWidthPx = formattedRows.maxOfOrNull { row ->
                    val cellText = row[colIdx]
                    if (cellText.isNotEmpty()) {
                        textMeasurer.measure(
                            text = cellText,
                            style = bodyStyle
                        ).size.width
                    } else 0
                } ?: 0

                val maxContentPx = maxOf(headerWidthPx, maxCellWidthPx)
                val maxContentDp = with(density) { maxContentPx.toDp() }
                (maxContentDp + horizontalPaddingDp).coerceIn(minCellWidth, maxCellWidth)
            }
        }

        val totalTableWidth = remember(colWidths) {
            colWidths.fold(0.dp) { acc, w -> acc + w }
        }
        val hScrollState = rememberScrollState()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScrollState)
        ) {
            Column(
                modifier = Modifier
                    .width(totalTableWidth)
                    .border(1.dp, outlineColor)
            ) {
                // Header row
                if (tableData.headers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                            .background(headerBg)
                    ) {
                        (0 until colCount).forEach { colIdx ->
                            val headerText = formattedHeaders[colIdx]
                            Box(
                                modifier = Modifier
                                    .width(colWidths[colIdx])
                                    .fillMaxHeight()
                                    .border(0.5.dp, outlineColor)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = headerText,
                                    style = headerStyle
                                )
                            }
                        }
                    }
                }

                // Data rows
                formattedRows.forEach { rowCells ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        (0 until colCount).forEach { colIdx ->
                            val cellText = rowCells[colIdx]
                            Box(
                                modifier = Modifier
                                    .width(colWidths[colIdx])
                                    .fillMaxHeight()
                                    .border(0.5.dp, outlineColor)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = cellText,
                                    style = bodyStyle
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerCodeBlock(
    style: MarkupStyle.CodeBlock,
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    textStyle: TextStyle = TextStyle.Default,
    modifier: Modifier = Modifier,
) {
    val clipboardManager = LocalClipboardManager.current
    val isDark = isSystemInDarkTheme()
    val emptyCodeBlockLabel = stringResource(Res.string.hyphen_empty_code_block)
    val highlightedContent = remember(style.content, style.language, isDark, emptyCodeBlockLabel) {
        if (style.content.isEmpty()) {
            AnnotatedString(emptyCodeBlockLabel)
        } else {
            SyntaxHighlighter.highlight(style.content, style.language, isDark)
        }
    }

    val resolvedFontSize = if (styleConfig.codeBlockFontSize.isSpecified) styleConfig.codeBlockFontSize else 11.sp
    val resolvedFontFamily = styleConfig.codeBlockFontFamily ?: FontFamily.Monospace
    val codeTextStyle = remember(resolvedFontSize, resolvedFontFamily) {
        TextStyle(
            fontFamily = resolvedFontFamily,
            fontSize = resolvedFontSize,
            lineHeight = (resolvedFontSize.value * (17f / 11f)).sp,
            fontWeight = FontWeight.Normal
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = style.language.ifEmpty { "plaintext" }.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Copy button
                Text(
                    text = stringResource(Res.string.hyphen_code_copy),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable {
                            clipboardManager.setText(AnnotatedString(style.content))
                        }
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        // Code content body
        val hScrollState = rememberScrollState()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScrollState)
                .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Text(
                text = highlightedContent,
                style = codeTextStyle,
                softWrap = false,
                color = if (style.content.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
