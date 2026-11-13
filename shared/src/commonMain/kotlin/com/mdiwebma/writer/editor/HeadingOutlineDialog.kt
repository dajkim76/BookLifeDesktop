package com.mdiwebma.writer.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.denser.hyphen.model.HyphenHeadingItem
import com.denser.hyphen.state.HyphenTextState
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.close
import writer.shared.generated.resources.fmt_close
import writer.shared.generated.resources.fmt_outline
import writer.shared.generated.resources.heading_outline
import writer.shared.generated.resources.no_headings

typealias HeadingOutlineItem = HyphenHeadingItem

internal fun extractRichHeadings(state: HyphenTextState): List<HeadingOutlineItem> =
    state.getHeadingOutline()

internal fun extractRawHeadings(rawMarkdown: String): List<HeadingOutlineItem> =
    HyphenTextState.extractMarkdownHeadingOutline(rawMarkdown)

@Composable
private fun HeadingOutlineHeader(
    headingCount: Int,
    onClose: () -> Unit,
    showIcon: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showIcon) {
                Icon(
                    painter = painterResource(Res.drawable.fmt_outline),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = stringResource(Res.string.heading_outline),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (headingCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = headingCount.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                painter = painterResource(Res.drawable.fmt_close),
                contentDescription = stringResource(Res.string.close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HeadingOutlineList(
    headings: List<HeadingOutlineItem>,
    currentCursorOffset: Int,
    fontFamily: FontFamily = FontFamily.Default,
    modifier: Modifier = Modifier,
    onSelectHeading: (HeadingOutlineItem) -> Unit
) {
    val activeIndex = if (headings.isEmpty()) {
        -1
    } else {
        headings.indexOfLast { it.offset <= currentCursorOffset }.coerceAtLeast(0)
    }

    if (headings.isEmpty()) {
        Box(
            modifier = modifier.padding(horizontal = 20.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(Res.string.no_headings),
                fontSize = 14.sp,
                fontFamily = fontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.padding(vertical = 6.dp)
        ) {
            itemsIndexed(headings) { index, item ->
                val isActive = index == activeIndex
                val indentDp = ((item.level - 1) * 12).dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isActive) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { onSelectHeading(item) }
                        .padding(
                            start = 10.dp + indentDp,
                            end = 10.dp,
                            top = 9.dp,
                            bottom = 9.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "H${item.level}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        }
                    )
                    Text(
                        text = item.title,
                        fontSize = when (item.level) {
                            1 -> 15.sp
                            2 -> 14.sp
                            else -> 13.sp
                        },
                        fontFamily = fontFamily,
                        fontWeight = when {
                            isActive -> FontWeight.SemiBold
                            item.level <= 2 -> FontWeight.Medium
                            else -> FontWeight.Normal
                        },
                        color = if (isActive) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun HeadingOutlineDialog(
    headings: List<HeadingOutlineItem>,
    currentCursorOffset: Int,
    onSelectHeading: (HeadingOutlineItem) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HeadingOutlineHeader(
                    headingCount = headings.size,
                    onClose = onDismiss
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                HeadingOutlineList(
                    headings = headings,
                    currentCursorOffset = currentCursorOffset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    onSelectHeading = onSelectHeading
                )
            }
        }
    }
}

/**
 * 글쓰기 화면 우측 Drawer 패널에 표시되는 마크다운 헤딩 아웃라인 뷰.
 */
@Composable
fun HeadingOutlineDrawerPanel(
    state: HyphenTextState,
    isRawMode: Boolean,
    rawTextFieldState: TextFieldState,
    fontFamily: FontFamily = FontFamily.Default,
    onSelectHeading: (HeadingOutlineItem) -> Unit,
    onClose: () -> Unit
) {
    val rawTextSnapshot = rawTextFieldState.text
    val headings = remember(isRawMode, state.text, state.spans.toList(), rawTextSnapshot, state.currentRawMarkdown) {
        if (isRawMode) {
            extractRawHeadings(rawTextSnapshot.toString())
        } else {
            state.getHeadingOutline()
        }
    }
    val currentCursorOffset = if (isRawMode) {
        rawTextFieldState.selection.start
    } else {
        state.getCursorOffset()
    }

    MaterialTheme(colorScheme = writerEditorColorScheme(isSystemInDarkTheme())) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                HeadingOutlineHeader(
                    headingCount = headings.size,
                    onClose = onClose,
                    showIcon = true
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                HeadingOutlineList(
                    headings = headings,
                    currentCursorOffset = currentCursorOffset,
                    fontFamily = fontFamily,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    onSelectHeading = onSelectHeading
                )
            }
        }
    }
}
