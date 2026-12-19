package com.mdiwebma.writer.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.state.HyphenTextState
import com.mdiwebma.writer.getPlatform
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.*

private fun Modifier.mouseWheelHorizontalScroll(scrollState: ScrollState): Modifier = this.pointerInput(scrollState) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.type == PointerEventType.Scroll) {
                val change = event.changes.firstOrNull()
                if (change != null) {
                    val delta = change.scrollDelta
                    val horizontal = if (delta.x != 0f) delta.x else delta.y
                    if (horizontal != 0f) {
                        scrollState.dispatchRawDelta(horizontal * 36f)
                        change.consume()
                    }
                }
            }
        }
    }
}

class HyphenEditorOverlayState {
    val findReplaceVisible = mutableStateOf(false)
    val outlineDialogVisible = mutableStateOf(false)
    val textCountDialogVisible = mutableStateOf(false)
    val findQuery = mutableStateOf("")
    val replaceQuery = mutableStateOf("")
    val caseSensitive = mutableStateOf(false)
    val activeMatchIndex = mutableIntStateOf(0)
    val searchNavigationNonce = mutableIntStateOf(0)
    val hasAccessoryBar = mutableStateOf(false)
    val findFocusRequester = FocusRequester()
    var onMarkdownChange: () -> Unit = {}

    var isFindReplaceVisible: Boolean
        get() = findReplaceVisible.value
        set(value) {
            findReplaceVisible.value = value
        }
    var isOutlineDialogVisible: Boolean
        get() = outlineDialogVisible.value
        set(value) {
            outlineDialogVisible.value = value
        }
    var isTextCountDialogVisible: Boolean
        get() = textCountDialogVisible.value
        set(value) {
            textCountDialogVisible.value = value
        }
}

object HyphenToolbarDefaults {
    val scrollState = ScrollState(0)
    val accessoryScrollState = ScrollState(0)

    fun getOverlayState(state: HyphenTextState): HyphenEditorOverlayState {
        return (state.editorOverlay as? HyphenEditorOverlayState)
            ?: HyphenEditorOverlayState().also { state.editorOverlay = it }
    }
}

internal fun extractFirstSelectedLine(
    text: String,
    selectionStart: Int,
    selectionEnd: Int,
): String {
    val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val end = maxOf(selectionStart, selectionEnd).coerceIn(start, text.length)
    if (start == end) return ""
    val selected = text.substring(start, end)
    val lineEndIndex = selected.indexOfFirst { it == '\n' || it == '\r' || it == '\u2028' || it == '\u2029' }
    return if (lineEndIndex >= 0) selected.substring(0, lineEndIndex) else selected
}

internal fun openFindReplaceWithSelection(
    state: HyphenTextState,
    overlayState: HyphenEditorOverlayState,
    isRawMode: Boolean,
    rawTextFieldState: TextFieldState?,
) {
    val selectedKeyword = if (isRawMode && rawTextFieldState != null) {
        val sel = rawTextFieldState.selection
        extractFirstSelectedLine(rawTextFieldState.text.toString(), sel.start, sel.end)
    } else {
        val sel = state.selection
        extractFirstSelectedLine(state.text, sel.start, sel.end)
    }
    if (selectedKeyword.isNotEmpty()) {
        overlayState.findQuery.value = selectedKeyword
        overlayState.activeMatchIndex.intValue = 0
        overlayState.searchNavigationNonce.intValue++
    }
    if (overlayState.isFindReplaceVisible) {
        try {
            overlayState.findFocusRequester.requestFocus()
        } catch (_: Exception) {
        }
    } else {
        overlayState.isFindReplaceVisible = true
    }
}

@Composable
fun HyphenAccessoryBar(
    state: HyphenTextState,
    modifier: Modifier = Modifier,
    isRawMode: Boolean = false,
    rawTextFieldState: TextFieldState? = null,
    onToggleRawMode: () -> Unit = {},
    scrollState: ScrollState = HyphenToolbarDefaults.accessoryScrollState
) {
    val overlayState = remember(state) { HyphenToolbarDefaults.getOverlayState(state) }
    DisposableEffect(overlayState) {
        overlayState.hasAccessoryBar.value = true
        onDispose {
            overlayState.hasAccessoryBar.value = false
        }
    }

    AnimatedVisibility(
        visible = state.isFocused || overlayState.isFindReplaceVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(visible = overlayState.isFindReplaceVisible) {
                    EditorFindReplaceBar(
                        state = state,
                        overlayState = overlayState,
                        isRawMode = isRawMode,
                        rawTextFieldState = rawTextFieldState
                    )
                }
                HyphenToolbar(
                    state = state,
                    isRawMode = isRawMode,
                    rawTextFieldState = rawTextFieldState,
                    onToggleRawMode = onToggleRawMode,
                    showFindReplaceButton = true,
                    isFindReplaceVisible = overlayState.isFindReplaceVisible,
                    onToggleFindReplace = {
                        if (overlayState.isFindReplaceVisible) {
                            overlayState.isFindReplaceVisible = false
                            state.clearSearchHighlights()
                        } else {
                            openFindReplaceWithSelection(state, overlayState, isRawMode, rawTextFieldState)
                        }
                    },
                    showOutlineButton = true,
                    onOpenOutline = {
                        overlayState.isOutlineDialogVisible = true
                    },
                    showTextCountButton = true,
                    onOpenTextCount = {
                        overlayState.isTextCountDialogVisible = true
                    },
                    scrollState = scrollState
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HyphenToolbar(
    state: HyphenTextState,
    modifier: Modifier = Modifier,
    isRawMode: Boolean = false,
    rawTextFieldState: TextFieldState? = null,
    onToggleRawMode: () -> Unit = {},
    showFindReplaceButton: Boolean = false,
    isFindReplaceVisible: Boolean = false,
    onToggleFindReplace: () -> Unit = {},
    showOutlineButton: Boolean = false,
    onOpenOutline: () -> Unit = {},
    showTextCountButton: Boolean = false,
    onOpenTextCount: () -> Unit = {},
    scrollState: ScrollState = HyphenToolbarDefaults.scrollState
) {
    val isDark = isSystemInDarkTheme()
    val colorScheme = writerEditorColorScheme(isDark)

    MaterialTheme(colorScheme = colorScheme) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (state.isLoading) {
                        Modifier
                            .alpha(0.38f)
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                    } else {
                        Modifier
                    }
                ),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val draggableState = rememberDraggableState { delta ->
                    scrollState.dispatchRawDelta(-delta)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mouseWheelHorizontalScroll(scrollState)
                        .draggable(
                            state = draggableState,
                            orientation = Orientation.Horizontal
                        )
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Text Styles
                    HyphenTextStyleButtons(
                        state = state,
                        isRawMode = isRawMode,
                        rawTextFieldState = rawTextFieldState
                    )

                    VerticalDivider(
                        modifier = Modifier
                            .height(20.dp)
                            .padding(horizontal = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    // Headings
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_h1,
                        contentDescription = stringResource(Res.string.fmt_heading_1),
                        shortcut = formatPrimaryShortcut("1"),
                        isActive = !isRawMode && state.hasStyle(MarkupStyle.H1),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "# ", isLineStart = true) }
                            } else {
                                state.toggleStyle(MarkupStyle.H1)
                            }
                        }
                    )
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_h2,
                        contentDescription = stringResource(Res.string.fmt_heading_2),
                        shortcut = formatPrimaryShortcut("2"),
                        isActive = !isRawMode && state.hasStyle(MarkupStyle.H2),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "## ", isLineStart = true) }
                            } else {
                                state.toggleStyle(MarkupStyle.H2)
                            }
                        }
                    )
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_h3,
                        contentDescription = stringResource(Res.string.fmt_heading_3),
                        shortcut = formatPrimaryShortcut("3"),
                        isActive = !isRawMode && state.hasStyle(MarkupStyle.H3),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "### ", isLineStart = true) }
                            } else {
                                state.toggleStyle(MarkupStyle.H3)
                            }
                        }
                    )

                    VerticalDivider(
                        modifier = Modifier
                            .height(20.dp)
                            .padding(horizontal = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    // Lists & Tasks
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_list_unordered,
                        contentDescription = stringResource(Res.string.fmt_bullet_list),
                        shortcut = formatPrimaryShortcut("L", shift = true),
                        isActive = !isRawMode && state.hasStyle(MarkupStyle.BulletList),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "- ", isLineStart = true) }
                            } else {
                                state.toggleStyle(MarkupStyle.BulletList)
                            }
                        }
                    )
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_list_ordered,
                        contentDescription = stringResource(Res.string.fmt_ordered_list),
                        shortcut = formatPrimaryShortcut("N", shift = true),
                        isActive = !isRawMode && state.hasStyle(MarkupStyle.OrderedList),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "1. ", isLineStart = true) }
                            } else {
                                state.toggleStyle(MarkupStyle.OrderedList)
                            }
                        }
                    )
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_checkbox,
                        contentDescription = stringResource(Res.string.fmt_checkbox),
                        shortcut = formatPrimaryShortcut("C", shift = true),
                        isActive = !isRawMode && (state.hasStyle(MarkupStyle.CheckboxUnchecked) || state.hasStyle(MarkupStyle.CheckboxChecked)),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "- [ ] ", isLineStart = true) }
                            } else {
                                state.toggleStyle(MarkupStyle.CheckboxUnchecked)
                            }
                        }
                    )

                    // Indent & Line Delete
                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_indent_decre,
                        contentDescription = stringResource(Res.string.fmt_outdent),
                        shortcut = if (getPlatform().isMac) "⇧Tab" else "Shift+Tab",
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { outdentRaw(this) }
                            } else {
                                state.outdent()
                            }
                        }
                    )

                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_indent_incre,
                        contentDescription = stringResource(Res.string.fmt_indent),
                        shortcut = "Tab",
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "    ", isLineStart = true) }
                            } else {
                                state.indent()
                            }
                        }
                    )

                    // Insert Image
                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_image,
                        contentDescription = stringResource(Res.string.fmt_insert_image),
                        shortcut = formatPrimaryShortcut("I", shift = true),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit {
                                    insertRawMarkdown(this, "![", "](url)")
                                }
                            } else {
                                state.showImageInsertDialog = true
                            }
                        }
                    )

                    // Insert Link
                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_link,
                        contentDescription = stringResource(Res.string.fmt_insert_link),
                        shortcut = formatPrimaryShortcut("L"),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit {
                                    insertRawMarkdown(this, "[", "](url)")
                                }
                            } else {
                                state.toggleLink()
                            }
                        }
                    )

                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_delete_line,
                        contentDescription = stringResource(Res.string.fmt_delete_line),
                        shortcut = formatPrimaryShortcut("D"),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { deleteLineRaw(this) }
                            } else {
                                state.deleteLine()
                            }
                        }
                    )

                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_table,
                        contentDescription = stringResource(Res.string.fmt_insert_table),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit {
                                    insertRawMarkdown(this, "\n|  |  |\n| --- | --- |\n|  |  |\n|  |  |\n")
                                }
                            } else {
                                state.insertTable()
                            }
                        }
                    )

                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_code_block,
                        contentDescription = stringResource(Res.string.fmt_code_block),
                        shortcut = formatPrimaryShortcut("J", shift = true),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit {
                                    insertRawMarkdown(this, "\n```\n", "\n```\n")
                                }
                            } else {
                                state.insertCodeBlock()
                            }
                        }
                    )

                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_hr,
                        contentDescription = stringResource(Res.string.fmt_insert_divider),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit {
                                    insertRawMarkdown(this, "\n---\n")
                                }
                            } else {
                                state.insertHorizontalRule()
                            }
                        }
                    )

                    // Superscript & Subscript
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_superscript,
                        contentDescription = stringResource(Res.string.fmt_superscript),
                        isActive = !isRawMode && state.hasStyle(MarkupStyle.Superscript),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "^", "^") }
                            } else {
                                state.toggleStyle(MarkupStyle.Superscript)
                            }
                        }
                    )
                    ToolbarToggleButton(
                        iconRes = Res.drawable.fmt_subscript,
                        contentDescription = stringResource(Res.string.fmt_subscript),
                        isActive = !isRawMode && state.hasStyle(MarkupStyle.Subscript),
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                rawTextFieldState.edit { insertRawMarkdown(this, "~", "~") }
                            } else {
                                state.toggleStyle(MarkupStyle.Subscript)
                            }
                        }
                    )

                    VerticalDivider(
                        modifier = Modifier
                            .height(20.dp)
                            .padding(horizontal = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    // Undo / Redo
                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_undo,
                        contentDescription = stringResource(Res.string.fmt_undo),
                        shortcut = formatPrimaryShortcut("Z"),
                        enabled = if (isRawMode && rawTextFieldState != null) rawTextFieldState.undoState.canUndo else state.canUndo,
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                if (rawTextFieldState.undoState.canUndo) rawTextFieldState.undoState.undo()
                            } else {
                                state.undo()
                            }
                        }
                    )

                    ToolbarIconButton(
                        iconRes = Res.drawable.fmt_redo,
                        contentDescription = stringResource(Res.string.fmt_redo),
                        shortcut = if (getPlatform().isMac) "⌘⇧Z" else "Ctrl+Y",
                        enabled = if (isRawMode && rawTextFieldState != null) rawTextFieldState.undoState.canRedo else state.canRedo,
                        onClick = {
                            if (isRawMode && rawTextFieldState != null) {
                                if (rawTextFieldState.undoState.canRedo) rawTextFieldState.undoState.redo()
                            } else {
                                state.redo()
                            }
                        }
                    )

                    VerticalDivider(
                        modifier = Modifier
                            .height(20.dp)
                            .padding(horizontal = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    if (showFindReplaceButton) {
                        ToolbarTooltip(
                            tooltipText = stringResource(Res.string.find_and_replace),
                            shortcut = formatPrimaryShortcut("F"),
                        ) {
                            IconToggleButton(
                                checked = isFindReplaceVisible,
                                onCheckedChange = { onToggleFindReplace() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .focusProperties { canFocus = false },
                                shape = RoundedCornerShape(8.dp),
                                colors = IconButtonDefaults.iconToggleButtonColors(
                                    checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    containerColor = Color.Transparent,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            ) {
                                Icon(
                                    painter = painterResource(Res.drawable.fmt_search),
                                    contentDescription = stringResource(Res.string.find_and_replace),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (showOutlineButton) {
                        ToolbarIconButton(
                            iconRes = Res.drawable.fmt_outline,
                            contentDescription = stringResource(Res.string.heading_outline),
                            shortcut = formatPrimaryShortcut("O", shift = true),
                            onClick = onOpenOutline
                        )
                    }

                    if (showTextCountButton) {
                        ToolbarIconButton(
                            iconRes = Res.drawable.fmt_text_count,
                            contentDescription = stringResource(Res.string.text_count_info),
                            onClick = onOpenTextCount
                        )
                    }

                    // Markdown Raw Text Edit Toggle Button
                    ToolbarTooltip(tooltipText = if (isRawMode) stringResource(Res.string.fmt_return_rich_editor) else stringResource(Res.string.fmt_edit_raw_markdown)) {
                        IconToggleButton(
                            checked = isRawMode,
                            onCheckedChange = { onToggleRawMode() },
                            modifier = Modifier
                                .size(36.dp)
                                .focusProperties { canFocus = false },
                            shape = RoundedCornerShape(8.dp),
                            colors = IconButtonDefaults.iconToggleButtonColors(
                                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_markdown),
                                contentDescription = if (isRawMode) stringResource(Res.string.fmt_return_rich_editor) else stringResource(Res.string.fmt_edit_raw_markdown),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                PlatformHorizontalScrollbar(
                    scrollState = scrollState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
internal fun HyphenTextStyleButtons(
    state: HyphenTextState,
    isRawMode: Boolean,
    rawTextFieldState: TextFieldState?
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    ToolbarToggleButton(
        iconRes = Res.drawable.fmt_bold,
        contentDescription = stringResource(Res.string.fmt_bold),
        shortcut = formatPrimaryShortcut("B"),
        isActive = !isRawMode && state.hasStyle(MarkupStyle.Bold),
        onClick = {
            if (isRawMode && rawTextFieldState != null) {
                rawTextFieldState.edit { insertRawMarkdown(this, "**", "**") }
            } else {
                state.toggleStyle(MarkupStyle.Bold)
            }
        }
    )
    ToolbarToggleButton(
        iconRes = Res.drawable.fmt_italic,
        contentDescription = stringResource(Res.string.fmt_italic),
        shortcut = formatPrimaryShortcut("I"),
        isActive = !isRawMode && state.hasStyle(MarkupStyle.Italic),
        onClick = {
            if (isRawMode && rawTextFieldState != null) {
                rawTextFieldState.edit { insertRawMarkdown(this, "*", "*") }
            } else {
                state.toggleStyle(MarkupStyle.Italic)
            }
        }
    )
    ToolbarToggleButton(
        iconRes = Res.drawable.fmt_under,
        contentDescription = stringResource(Res.string.fmt_underline),
        shortcut = formatPrimaryShortcut("U"),
        isActive = !isRawMode && state.hasStyle(MarkupStyle.Underline),
        onClick = {
            if (isRawMode && rawTextFieldState != null) {
                rawTextFieldState.edit { insertRawMarkdown(this, "__", "__") }
            } else {
                state.toggleStyle(MarkupStyle.Underline)
            }
        }
    )
    ToolbarToggleButton(
        iconRes = Res.drawable.fmt_strike,
        contentDescription = stringResource(Res.string.fmt_strikethrough),
        shortcut = formatPrimaryShortcut("X", shift = true),
        isActive = !isRawMode && state.hasStyle(MarkupStyle.Strikethrough),
        onClick = {
            if (isRawMode && rawTextFieldState != null) {
                rawTextFieldState.edit { insertRawMarkdown(this, "~~", "~~") }
            } else {
                state.toggleStyle(MarkupStyle.Strikethrough)
            }
        }
    )
    ToolbarToggleButton(
        iconRes = Res.drawable.fmt_highlight,
        contentDescription = stringResource(Res.string.fmt_highlight),
        shortcut = formatPrimaryShortcut("H", shift = true),
        isActive = !isRawMode && state.hasStyle(MarkupStyle.Highlight),
        onClick = {
            if (isRawMode && rawTextFieldState != null) {
                rawTextFieldState.edit { insertRawMarkdown(this, "==", "==") }
            } else {
                state.toggleStyle(MarkupStyle.Highlight)
            }
        }
    )
    ToolbarToggleButton(
        iconRes = Res.drawable.fmt_code,
        contentDescription = stringResource(Res.string.fmt_inline_code),
        shortcut = formatPrimaryShortcut("J"),
        isActive = !isRawMode && state.hasStyle(MarkupStyle.InlineCode),
        onClick = {
            if (isRawMode && rawTextFieldState != null) {
                rawTextFieldState.edit { insertRawMarkdown(this, "`", "`") }
            } else {
                state.toggleStyle(MarkupStyle.InlineCode)
            }
        }
    )

    // Custom Text Style Dropdown
    var showStyleMenu by remember { mutableStateOf(false) }

    Box {
        ToolbarTooltip(tooltipText = stringResource(Res.string.fmt_text_style)) {
            IconButton(
                onClick = { showStyleMenu = true },
                modifier = Modifier
                    .size(36.dp)
                    .focusProperties { canFocus = false },
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(
                    painter = painterResource(Res.drawable.fmt_style),
                    contentDescription = stringResource(Res.string.fmt_text_style),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        DropdownMenu(
            expanded = showStyleMenu,
            onDismissRequest = {
                showStyleMenu = false
                keyboardController?.show()
            },
            properties = PopupProperties(focusable = false)
        ) {
            // Reset Style Item
            DropdownMenuItem(
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = stringResource(Res.string.fmt_reset_style),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                onClick = {
                    showStyleMenu = false
                    keyboardController?.show()
                    if (isRawMode && rawTextFieldState != null) {
                        rawTextFieldState.edit { clearRawStyles(this) }
                    } else {
                        state.clearAllStyles()
                    }
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            val styles = remember { TextColorStyleHelper.getMenuStyles() }
            styles.forEach { styleItem ->
                val spanStyle = remember(styleItem.colorCode) {
                    TextColorStyleHelper.getSpanStyle(styleItem.colorCode)
                }
                val sampleText = remember(styleItem, spanStyle) {
                    buildAnnotatedString {
                        if (spanStyle != null) {
                            withStyle(spanStyle) {
                                append(styleItem.menuText)
                            }
                        } else {
                            append(styleItem.menuText)
                        }
                        append(" (${styleItem.colorCode})")
                    }
                }
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .background(
                                        color = Color(styleItem.textColor),
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = sampleText,
                                fontSize = 14.sp
                            )
                        }
                    },
                    onClick = {
                        showStyleMenu = false
                        keyboardController?.show()
                        if (isRawMode && rawTextFieldState != null) {
                            rawTextFieldState.edit {
                                insertRawMarkdown(this, "--${styleItem.colorCode}", "--")
                            }
                        } else {
                            state.toggleStyle(MarkupStyle.CustomColor(styleItem.colorCode))
                        }
                    }
                )
            }
        }
    }
}

private class HyphenTextContextMenuProvider : TextContextMenuProvider {
    private val mutatorMutex = MutatorMutex()
    var session: SessionImpl? by mutableStateOf(null)
        private set

    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
        val localSession = SessionImpl(dataProvider)
        mutatorMutex.mutate {
            try {
                session = localSession
                localSession.awaitClose()
            } finally {
                session = null
            }
        }
    }

    fun cancel() {
        session?.close()
    }

    class SessionImpl(val dataProvider: TextContextMenuDataProvider) : TextContextMenuSession {
        private val channel = Channel<Unit>(Channel.CONFLATED)

        override fun close() {
            channel.trySend(Unit)
        }

        suspend fun awaitClose() {
            channel.receive()
        }
    }
}

@Composable
fun ProvideHyphenSelectionToolbar(
    state: HyphenTextState,
    isRawMode: Boolean = false,
    rawTextFieldState: TextFieldState? = null,
    content: @Composable () -> Unit
) {
    var layoutCoordinates: LayoutCoordinates? by remember {
        mutableStateOf(null, neverEqualPolicy())
    }
    val provider = remember { HyphenTextContextMenuProvider() }
    DisposableEffect(provider) {
        onDispose { provider.cancel() }
    }

    CompositionLocalProvider(LocalTextContextMenuToolbarProvider provides provider) {
        Box(
            propagateMinConstraints = true,
            modifier = Modifier.onGloballyPositioned { layoutCoordinates = it }
        ) {
            content()

            val activeSession = provider.session
            val coords = layoutCoordinates
            if (activeSession != null && coords != null && coords.isAttached) {
                HyphenFloatingSelectionMenu(
                    session = activeSession,
                    dataProvider = activeSession.dataProvider,
                    anchorLayoutCoordinates = { coords },
                    state = state,
                    isRawMode = isRawMode,
                    rawTextFieldState = rawTextFieldState
                )
            }
        }
    }
}

@Composable
private fun HyphenFloatingSelectionMenu(
    session: TextContextMenuSession,
    dataProvider: TextContextMenuDataProvider,
    anchorLayoutCoordinates: () -> LayoutCoordinates,
    state: HyphenTextState,
    isRawMode: Boolean,
    rawTextFieldState: TextFieldState?
) {
    val density = LocalDensity.current
    val data by remember(dataProvider) { derivedStateOf { dataProvider.data() } }
    val bounds by remember(dataProvider, anchorLayoutCoordinates) {
        derivedStateOf {
            val c = anchorLayoutCoordinates()
            if (c.isAttached) dataProvider.contentBounds(c) else Rect.Zero
        }
    }

    val currentSelection = if (isRawMode && rawTextFieldState != null) {
        rawTextFieldState.selection
    } else {
        state.selection
    }
    val hasSelection = !currentSelection.collapsed

    val allMenuItems = remember(data) {
        extractPlatformContextMenuItems(data)
    }
    val moreMenuItems = remember(allMenuItems) {
        allMenuItems.filter {
            it.key == TextContextMenuKeys.CutKey ||
                it.key == TextContextMenuKeys.CopyKey ||
                it.key == TextContextMenuKeys.SelectAllKey
        }
    }

    if (!hasSelection && allMenuItems.isEmpty()) return

    var showMoreMenu by remember(session) { mutableStateOf(false) }

    val marginPx = with(density) { 8.dp.roundToPx() }
    val verticalGapPx = with(density) { 8.dp.roundToPx() }
    val handleClearancePx = with(density) { 28.dp.roundToPx() }

    val positionProvider = remember(bounds, marginPx, verticalGapPx, handleClearancePx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val selLeft = anchorBounds.left + bounds.left.roundToInt()
                val selRight = anchorBounds.left + bounds.right.roundToInt()
                val selTop = anchorBounds.top + bounds.top.roundToInt()
                val selBottom = anchorBounds.top + bounds.bottom.roundToInt()

                val centerX = (selLeft + selRight) / 2
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val x = (centerX - popupContentSize.width / 2).coerceIn(marginPx, maxX)

                val aboveY = selTop - popupContentSize.height - verticalGapPx
                val belowY = selBottom + handleClearancePx
                val maxY = (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)

                // 에디터 상단(HyphenToolbar 영역)을 침범하지 않으면 선택 영역 위에, 침범하면 선택 영역 아래에 표시
                val y = if (aboveY >= anchorBounds.top) {
                    aboveY
                } else {
                    belowY.coerceIn(marginPx, maxY)
                }

                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        properties = PopupProperties(focusable = false)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            modifier = Modifier.border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(10.dp)
            )
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasSelection) {
                    HyphenTextStyleButtons(
                        state = state,
                        isRawMode = isRawMode,
                        rawTextFieldState = rawTextFieldState
                    )

                    if (moreMenuItems.isNotEmpty()) {
                        VerticalDivider(
                            modifier = Modifier
                                .height(20.dp)
                                .padding(horizontal = 2.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        Box {
                            ToolbarTooltip(tooltipText = stringResource(Res.string.fmt_more)) {
                                IconButton(
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .focusProperties { canFocus = false },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    Icon(
                                        painter = painterResource(Res.drawable.fmt_more_vert),
                                        contentDescription = stringResource(Res.string.fmt_more),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                properties = PopupProperties(focusable = false)
                            ) {
                                moreMenuItems.forEach { item ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = item.label,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            item.onClick(session)
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    allMenuItems.forEach { item ->
                        TextButton(
                            onClick = { item.onClick(session) },
                            modifier = Modifier
                                .height(36.dp)
                                .focusProperties { canFocus = false }
                        ) {
                            Text(
                                text = item.label,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatPrimaryShortcut(key: String, shift: Boolean = false): String {
    return if (getPlatform().isMac) {
        if (shift) "⌘⇧$key" else "⌘$key"
    } else {
        if (shift) "Ctrl+Shift+$key" else "Ctrl+$key"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolbarTooltip(
    tooltipText: String,
    shortcut: String? = null,
    content: @Composable () -> Unit
) {
    val label = if (shortcut.isNullOrBlank()) tooltipText else "$tooltipText ($shortcut)"
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip {
                Text(label)
            }
        },
        state = rememberTooltipState()
    ) {
        content()
    }
}

@Composable
private fun ToolbarIconButton(
    iconRes: DrawableResource,
    contentDescription: String,
    onClick: () -> Unit,
    shortcut: String? = null,
    enabled: Boolean = true
) {
    ToolbarTooltip(tooltipText = contentDescription, shortcut = shortcut) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(36.dp)
                .focusProperties { canFocus = false },
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ToolbarToggleButton(
    iconRes: DrawableResource,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    shortcut: String? = null,
    enabled: Boolean = true
) {
    ToolbarTooltip(tooltipText = contentDescription, shortcut = shortcut) {
        IconToggleButton(
            checked = isActive,
            onCheckedChange = { onClick() },
            modifier = Modifier
                .size(36.dp)
                .focusProperties { canFocus = false },
            enabled = enabled,
            shape = RoundedCornerShape(8.dp),
            colors = IconButtonDefaults.iconToggleButtonColors(
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

internal fun insertRawMarkdown(
    buffer: TextFieldBuffer,
    prefix: String,
    suffix: String = "",
    isLineStart: Boolean = false
) {
    val bufLen = buffer.length
    val selStart = minOf(buffer.selection.start, buffer.selection.end).coerceIn(0, bufLen)
    val selEnd = maxOf(buffer.selection.start, buffer.selection.end).coerceIn(0, bufLen)
    val text = buffer.asCharSequence()

    if (isLineStart) {
        val lastNl = if (selStart <= 0) -1 else text.lastIndexOf('\n', selStart - 1)
        val lineStart = (if (lastNl == -1) 0 else lastNl + 1).coerceIn(0, bufLen)
        buffer.insert(lineStart, prefix)
        val offset = prefix.length
        buffer.selection = TextRange(
            (selStart + offset).coerceIn(0, buffer.length),
            (selEnd + offset).coerceIn(0, buffer.length)
        )
    } else {
        if (selStart != selEnd) {
            val selectedText = text.substring(selStart, selEnd)
            val wrapped = "$prefix$selectedText$suffix"
            buffer.replace(selStart, selEnd, wrapped)
            val newStart = (selStart + prefix.length).coerceIn(0, buffer.length)
            val newEnd = (newStart + selectedText.length).coerceIn(0, buffer.length)
            buffer.selection = TextRange(newStart, newEnd)
        } else {
            val insertion = "$prefix$suffix"
            buffer.replace(selStart, selEnd, insertion)
            buffer.selection = TextRange((selStart + prefix.length).coerceIn(0, buffer.length))
        }
    }
}

internal fun outdentRaw(buffer: TextFieldBuffer) {
    val bufLen = buffer.length
    val selStart = minOf(buffer.selection.start, buffer.selection.end).coerceIn(0, bufLen)
    val text = buffer.asCharSequence()
    val lastNl = if (selStart <= 0) -1 else text.lastIndexOf('\n', selStart - 1)
    val lineStart = (if (lastNl == -1) 0 else lastNl + 1).coerceIn(0, bufLen)
    val indentLen = text.substring(lineStart).takeWhile { it == ' ' }.length
    val removeCount = minOf(4, indentLen)
    if (removeCount > 0) {
        val removeEnd = (lineStart + removeCount).coerceIn(0, buffer.length)
        buffer.replace(lineStart, removeEnd, "")
        buffer.selection = TextRange((selStart - removeCount).coerceIn(0, buffer.length).coerceAtLeast(lineStart))
    }
}

internal fun deleteLineRaw(buffer: TextFieldBuffer) {
    val bufLen = buffer.length
    if (bufLen == 0) return
    val text = buffer.asCharSequence()
    val selStart = minOf(buffer.selection.start, buffer.selection.end).coerceIn(0, bufLen)
    val selEnd = maxOf(buffer.selection.start, buffer.selection.end).coerceIn(0, bufLen)
    val lastNl = if (selStart <= 0) -1 else text.lastIndexOf('\n', selStart - 1)
    val lineStart = (if (lastNl == -1) 0 else lastNl + 1).coerceIn(0, bufLen)
    val nextNl = text.indexOf('\n', selEnd)
    val lineEnd = (if (nextNl == -1) bufLen else nextNl).coerceIn(0, bufLen)
    val isFirstLine = lineStart == 0
    val isLastLine = lineEnd == bufLen
    val deleteStart = (if (isLastLine && !isFirstLine) lineStart - 1 else lineStart).coerceIn(0, bufLen)
    val deleteEnd = (if (!isLastLine) lineEnd + 1 else lineEnd).coerceIn(0, bufLen)
    if (deleteStart < deleteEnd) {
        buffer.replace(deleteStart, deleteEnd, "")
    }
    buffer.selection = TextRange(deleteStart.coerceIn(0, buffer.length))
}

internal fun clearRawStyles(buffer: TextFieldBuffer) {
    val bufLen = buffer.length
    val selStart = minOf(buffer.selection.start, buffer.selection.end).coerceIn(0, bufLen)
    val selEnd = maxOf(buffer.selection.start, buffer.selection.end).coerceIn(0, bufLen)
    if (selStart >= selEnd) return
    val text = buffer.asCharSequence().substring(selStart, selEnd)
    var cleaned = text.replace(Regex("""--[a-zA-Z0-9](.*?)--"""), "$1")
    cleaned = cleaned.replace(Regex("""(\*\*|__|\*|_|~~|==|`)(.*?)\1"""), "$2")
    buffer.replace(selStart, selEnd, cleaned)
    val newStart = selStart.coerceIn(0, buffer.length)
    val newEnd = (selStart + cleaned.length).coerceIn(0, buffer.length)
    buffer.selection = TextRange(newStart, newEnd)
}
