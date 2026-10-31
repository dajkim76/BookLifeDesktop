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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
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

object HyphenToolbarDefaults {
    val scrollState = ScrollState(0)
    val accessoryScrollState = ScrollState(0)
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
    AnimatedVisibility(
        visible = state.isFocused,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            HyphenToolbar(
                state = state,
                isRawMode = isRawMode,
                rawTextFieldState = rawTextFieldState,
                onToggleRawMode = onToggleRawMode,
                scrollState = scrollState
            )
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
    scrollState: ScrollState = HyphenToolbarDefaults.scrollState
) {
    val isDark = isSystemInDarkTheme()
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = Color(0xFF90CAF9),
            onPrimary = Color(0xFF003258),
            primaryContainer = Color(0xFF004881),
            onPrimaryContainer = Color(0xFFD1E4FF),
            surface = Color(0xFF1E1E1E),
            background = Color(0xFF121212),
            onSurface = Color(0xFFE0E0E0),
            onSurfaceVariant = Color(0xFF9E9E9E),
            outlineVariant = Color(0xFF383838),
            secondaryContainer = Color(0xFF3A3F4B),
            onSecondaryContainer = Color(0xFF90CAF9)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF1976D2),
            onPrimary = Color.White,
            surface = Color(0xFFFFFFFF),
            background = Color(0xFFF5F5F5),
            onSurface = Color(0xFF212121),
            onSurfaceVariant = Color(0xFF757575),
            outlineVariant = Color(0xFFE0E0E0),
            secondaryContainer = Color(0xFFE2E7F0),
            onSecondaryContainer = Color(0xFF3F51B5)
        )
    }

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
                        contentDescription = "Heading 1",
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
                        contentDescription = "Heading 2",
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
                        contentDescription = "Heading 3",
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
                        contentDescription = "Bullet List",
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
                        contentDescription = "Ordered List",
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
                        contentDescription = "Task List",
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
                        contentDescription = "Decrease Indent",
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
                        contentDescription = "Increase Indent",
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
                        contentDescription = "Insert Image",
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
                        contentDescription = "Insert Link",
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
                        contentDescription = "Delete Line",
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
                        contentDescription = "Insert Table",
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
                        contentDescription = "Insert Code Block",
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
                        contentDescription = "Insert Divider",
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
                        contentDescription = "Superscript",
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
                        contentDescription = "Subscript",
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
                        contentDescription = "Undo",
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
                        contentDescription = "Redo",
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

                    // Markdown Raw Text Edit Toggle Button
                    ToolbarTooltip(tooltipText = if (isRawMode) "Return to Rich Editor" else "Edit Raw Markdown") {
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
                                contentDescription = if (isRawMode) "Return to Rich Editor" else "Edit Raw Markdown",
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
        contentDescription = "Bold",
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
        contentDescription = "Italic",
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
        contentDescription = "Underline",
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
        contentDescription = "Strikethrough",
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
        contentDescription = "Highlight",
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
        contentDescription = "Inline Code",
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
        ToolbarTooltip(tooltipText = "Text Style") {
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
                    contentDescription = "Text Style",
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
                            text = "Reset Style",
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
                            ToolbarTooltip(tooltipText = "More") {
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
                                        contentDescription = "More",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolbarTooltip(
    tooltipText: String,
    content: @Composable () -> Unit
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip {
                Text(tooltipText)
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
    enabled: Boolean = true
) {
    ToolbarTooltip(tooltipText = contentDescription) {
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
    enabled: Boolean = true
) {
    ToolbarTooltip(tooltipText = contentDescription) {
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
