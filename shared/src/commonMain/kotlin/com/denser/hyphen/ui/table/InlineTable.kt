package com.denser.hyphen.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.denser.hyphen.markdown.MarkdownProcessor
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.LocalHyphenReadOnly
import com.denser.hyphen.ui.image.InlineEditIconButton
import com.denser.hyphen.ui.image.RawSelectableContainer
import com.denser.hyphen.ui.style.HyphenStyleConfig

internal fun formatTableCellMarkdown(
    rawText: String,
    styleConfig: HyphenStyleConfig,
    triggerConfigs: List<com.denser.hyphen.model.TriggerConfig> = emptyList(),
): AnnotatedString {
    if (rawText.isEmpty()) return AnnotatedString("")
    val result = MarkdownProcessor.process(
        rawText = rawText,
        cursorPosition = -1,
        triggerConfigs = triggerConfigs,
        inlineOnly = true
    ) ?: return AnnotatedString(rawText)

    val cleanText = result.cleanText
    val builder = AnnotatedString.Builder(cleanText)
    val len = cleanText.length

    result.newSpans.forEach { span ->
        val start = span.start.coerceIn(0, len)
        val end = span.end.coerceIn(start, len)
        if (start >= end) return@forEach

        val spanStyle = when (val s = span.style) {
            is MarkupStyle.Bold -> styleConfig.boldStyle
            is MarkupStyle.Italic -> styleConfig.italicStyle
            is MarkupStyle.Underline -> styleConfig.underlineStyle
            is MarkupStyle.Strikethrough -> styleConfig.strikethroughStyle
            is MarkupStyle.Highlight -> styleConfig.highlightStyle
            is MarkupStyle.Superscript -> styleConfig.superscriptStyle
            is MarkupStyle.Subscript -> styleConfig.subscriptStyle
            is MarkupStyle.InlineCode -> styleConfig.inlineCodeStyle
            is MarkupStyle.Link -> styleConfig.linkStyle
            is MarkupStyle.Mention -> styleConfig.mentionStyles[s.scheme] ?: styleConfig.mentionStyle
            is MarkupStyle.CustomColor -> styleConfig.customColorStyleResolver?.invoke(s.colorCode)
            else -> null
        }
        if (spanStyle != null) {
            builder.addStyle(spanStyle, start, end)
        }
    }
    return builder.toAnnotatedString()
}

internal fun formatTableCellMarkdown(
    rawText: String,
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
): AnnotatedString = formatTableCellMarkdown(rawText, styleConfig, state.triggerConfigs)

@Composable
internal fun InlineTable(
    span: MarkupStyleRange,
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    textStyle: TextStyle = TextStyle.Default,
    modifier: Modifier = Modifier,
) {
    val isReadOnly = LocalHyphenReadOnly.current
    val currentSpan = androidx.compose.runtime.rememberUpdatedState(span)
    val style = span.style as? MarkupStyle.Table ?: return
    val tableData = style.data
    val currentHeight = state.getTableHeight(style)

    val isDark = isSystemInDarkTheme()
    val headerBg = if (isDark) Color(0xFF2B2D31) else Color(0xFFF1F3F5)
    val headerTextColor = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(currentHeight.dp)
            .padding(vertical = 4.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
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

            val formattedHeaders = remember(tableData.headers, colCount, styleConfig, state.triggerConfigs) {
                (0 until colCount).map { colIdx ->
                    formatTableCellMarkdown(tableData.headers.getOrElse(colIdx) { "" }, state, styleConfig)
                }
            }

            val formattedRows = remember(tableData.rows, colCount, styleConfig, state.triggerConfigs) {
                tableData.rows.map { row ->
                    (0 until colCount).map { colIdx ->
                        formatTableCellMarkdown(row.getOrElse(colIdx) { "" }, state, styleConfig)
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
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .horizontalScroll(hScrollState)
            ) {
                Box(
                    modifier = Modifier
                        .width(totalTableWidth)
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                ) {
                    RawSelectableContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentHeight(Alignment.Top, unbounded = true)
                                .onSizeChanged { size ->
                                    val actualDp = with(density) { size.height.toDp().value } + 8f
                                    if (actualDp > 0f) {
                                        state.updateTableHeight(tableData, actualDp)
                                    }
                                }
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            // Header row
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
                                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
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

                    if (!isReadOnly) {
                        InlineEditIconButton(
                            onClick = { state.activeTableForEditing = currentSpan.value },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp),
                            size = 24.dp,
                            iconSize = 14.dp,
                        )
                    }
                }
            }
        }
    }
}
