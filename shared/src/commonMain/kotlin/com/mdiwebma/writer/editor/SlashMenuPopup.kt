package com.mdiwebma.writer.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.TriggerState
import com.denser.hyphen.state.HyphenTextState
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.*

private data class SlashMenuItem(
    val labelRes: StringResource,
    val iconRes: DrawableResource,
    val keywords: List<String>,
    val onExecute: (HyphenTextState) -> Unit,
)

private val SLASH_MENU_ITEMS = listOf(
    SlashMenuItem(Res.string.fmt_bold, Res.drawable.fmt_bold, listOf("bold", "b", "굵게")) {
        it.toggleStyle(MarkupStyle.Bold)
    },
    SlashMenuItem(Res.string.fmt_italic, Res.drawable.fmt_italic, listOf("italic", "i", "기울임")) {
        it.toggleStyle(MarkupStyle.Italic)
    },
    SlashMenuItem(Res.string.fmt_underline, Res.drawable.fmt_under, listOf("underline", "u", "밑줄")) {
        it.toggleStyle(MarkupStyle.Underline)
    },
    SlashMenuItem(Res.string.fmt_strikethrough, Res.drawable.fmt_strike, listOf("strike", "strikethrough", "취소선")) {
        it.toggleStyle(MarkupStyle.Strikethrough)
    },
    SlashMenuItem(Res.string.fmt_highlight, Res.drawable.fmt_highlight, listOf("highlight", "mark", "하이라이트", "형광펜")) {
        it.toggleStyle(MarkupStyle.Highlight)
    },
    SlashMenuItem(Res.string.fmt_inline_code, Res.drawable.fmt_code, listOf("code", "inline", "인라인코드", "코드")) {
        it.toggleStyle(MarkupStyle.InlineCode)
    },
    SlashMenuItem(Res.string.fmt_clear_styles, Res.drawable.fmt_style, listOf("clear", "reset", "서식지우기", "초기화")) {
        it.clearAllStyles()
    },
    SlashMenuItem(Res.string.fmt_heading_1, Res.drawable.fmt_h1, listOf("h1", "heading1", "제목1", "제목")) {
        it.toggleStyle(MarkupStyle.H1)
    },
    SlashMenuItem(Res.string.fmt_heading_2, Res.drawable.fmt_h2, listOf("h2", "heading2", "제목2", "제목")) {
        it.toggleStyle(MarkupStyle.H2)
    },
    SlashMenuItem(Res.string.fmt_heading_3, Res.drawable.fmt_h3, listOf("h3", "heading3", "제목3", "제목")) {
        it.toggleStyle(MarkupStyle.H3)
    },
    SlashMenuItem(Res.string.fmt_bullet_list, Res.drawable.fmt_list_unordered, listOf("ul", "bullet", "list", "글머리", "목록")) {
        it.toggleStyle(MarkupStyle.BulletList)
    },
    SlashMenuItem(Res.string.fmt_ordered_list, Res.drawable.fmt_list_ordered, listOf("ol", "ordered", "number", "번호", "목록")) {
        it.toggleStyle(MarkupStyle.OrderedList)
    },
    SlashMenuItem(Res.string.fmt_checkbox, Res.drawable.fmt_checkbox, listOf("check", "checkbox", "todo", "task", "체크박스", "할일")) {
        it.toggleStyle(MarkupStyle.CheckboxUnchecked)
    },
    SlashMenuItem(Res.string.fmt_outdent, Res.drawable.fmt_indent_decre, listOf("outdent", "unindent", "내어쓰기")) {
        it.outdent()
    },
    SlashMenuItem(Res.string.fmt_indent, Res.drawable.fmt_indent_incre, listOf("indent", "tab", "들여쓰기")) {
        it.indent()
    },
    SlashMenuItem(Res.string.fmt_insert_image, Res.drawable.fmt_image, listOf("image", "img", "photo", "이미지", "사진")) {
        it.showImageInsertDialog = true
    },
    SlashMenuItem(Res.string.fmt_insert_link, Res.drawable.fmt_link, listOf("link", "url", "링크")) {
        it.toggleLink()
    },
    SlashMenuItem(Res.string.fmt_delete_line, Res.drawable.fmt_delete_line, listOf("delete", "line", "줄삭제")) {
        it.deleteLine()
    },
    SlashMenuItem(Res.string.fmt_insert_table, Res.drawable.fmt_table, listOf("table", "grid", "테이블", "표")) {
        it.insertTable()
    },
    SlashMenuItem(Res.string.fmt_code_block, Res.drawable.fmt_code_block, listOf("codeblock", "pre", "코드블록", "코드")) {
        it.insertCodeBlock()
    },
    SlashMenuItem(Res.string.fmt_insert_divider, Res.drawable.fmt_hr, listOf("hr", "divider", "line", "구분선")) {
        it.insertHorizontalRule()
    },
    SlashMenuItem(Res.string.fmt_current_date, Res.drawable.fmt_date, listOf("date", "today", "날짜", "오늘")) {
        it.insertText(currentDateText())
    },
    SlashMenuItem(Res.string.fmt_current_time, Res.drawable.fmt_time, listOf("time", "now", "시간", "현재시간")) {
        it.insertText(currentTimeText())
    },
)

@Composable
fun SlashMenuPopup(
    state: HyphenTextState,
    trigger: TriggerState,
    modifier: Modifier = Modifier,
) {
    val query = trigger.query.trim()
    val localizedItems = SLASH_MENU_ITEMS.map { it to stringResource(it.labelRes) }
    val filteredItems = remember(query, localizedItems) {
        if (query.isEmpty()) {
            localizedItems
        } else {
            val lower = query.lowercase()
            localizedItems.filter { (item, label) ->
                label.contains(lower, ignoreCase = true) ||
                    item.keywords.any { it.contains(lower, ignoreCase = true) }
            }
        }
    }

    SideEffect {
        state.suggestionCount = filteredItems.size
        if (filteredItems.isNotEmpty() && state.suggestionSelectedIndex !in filteredItems.indices) {
            state.suggestionSelectedIndex = 0
        }
    }

    DisposableEffect(state) {
        onDispose {
            state.suggestionCount = 0
            state.suggestionSelectionRequested = false
        }
    }

    LaunchedEffect(query) {
        state.suggestionSelectedIndex = 0
    }

    if (filteredItems.isEmpty()) return

    val selectedIndex = state.suggestionSelectedIndex.coerceIn(0, filteredItems.lastIndex)
    val executeItem: (SlashMenuItem) -> Unit = { item ->
        state.consumeActiveTrigger(trigger)
        item.onExecute(state)
    }

    LaunchedEffect(state.suggestionSelectionRequested) {
        if (state.suggestionSelectionRequested) {
            state.suggestionSelectionRequested = false
            val selected = filteredItems.getOrNull(selectedIndex)?.first
            if (selected != null) {
                executeItem(selected)
            }
        }
    }

    val lazyListState = rememberLazyListState()
    LaunchedEffect(selectedIndex, filteredItems.size) {
        val layoutInfo = lazyListState.layoutInfo
        val visibleItem = layoutInfo.visibleItemsInfo.find { it.index == selectedIndex }
        val isFullyVisible = visibleItem != null &&
            visibleItem.offset >= layoutInfo.viewportStartOffset &&
            (visibleItem.offset + visibleItem.size) <= layoutInfo.viewportEndOffset
        if (!isFullyVisible) {
            lazyListState.animateScrollToItem(selectedIndex)
        }
    }

    Card(
        modifier = modifier.width(248.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 370.dp),
        ) {
            itemsIndexed(filteredItems) { index, (item, label) ->
                SlashMenuRow(
                    item = item,
                    label = label,
                    isSelected = index == selectedIndex,
                    onClick = { executeItem(item) },
                )
                if (index < filteredItems.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SlashMenuRow(
    item: SlashMenuItem,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(item.iconRes),
            contentDescription = label,
            modifier = Modifier.size(16.dp),
            tint = contentColor,
        )
        Text(
            text = label,
            fontSize = 13.sp,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val commandHint = item.keywords.firstOrNull()?.let { "/$it" }
        if (commandHint != null) {
            Text(
                text = commandHint,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = if (isSelected) {
                    contentColor.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
