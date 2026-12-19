package com.mdiwebma.writer.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.denser.hyphen.ui.bringTextRectIntoView
import com.denser.hyphen.ui.buildJumpBringRect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import com.denser.hyphen.ui.internal.commitActiveImeComposition
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.denser.hyphen.state.HyphenTextCounter
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.HyphenBasicTextEditor
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.denser.hyphen.ui.style.BlockquoteStyle
import com.denser.hyphen.ui.style.HyphenStyleConfig
import com.denser.hyphen.ui.style.ListItemStyle
import com.mdiwebma.writer.settings.EditorTextSizePreset
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.editor_hint
import writer.shared.generated.resources.loading

internal fun writerEditorColorScheme(isDark: Boolean): ColorScheme = if (isDark) {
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

/**
 * Convenience extension to serialize Hyphen editor text to Markdown.
 */
fun HyphenTextState.toMarkdownClean(): String = currentRawMarkdown ?: toMarkdown()

/**
 * Switches [state] between Rich Markdown editing and Raw Markdown editing via [rawTextFieldState].
 * Returns the new `isRawMode` value (`!currentIsRawMode`).
 */
fun toggleHyphenRawMode(
    state: HyphenTextState,
    currentIsRawMode: Boolean,
    rawTextFieldState: TextFieldState,
    onMarkdownChange: () -> Unit = {},
): Boolean {
    val enteringRaw = !currentIsRawMode
    if (enteringRaw) {
        val currentCursor = state.textFieldState.selection.start
        val currentMd = state.toMarkdownClean()
        rawTextFieldState.edit {
            replace(0, length, currentMd)
            selection = TextRange(currentCursor.coerceIn(0, currentMd.length))
        }
        state.rawInitialMarkdown = currentMd
        state.currentRawMarkdown = currentMd
    } else {
        val currentCursor = rawTextFieldState.selection.start
        val md = rawTextFieldState.text.toString()
        if (md != state.rawInitialMarkdown) {
            state.setMarkdown(md)
            onMarkdownChange()
        }
        state.textFieldState.edit {
            selection = TextRange(currentCursor.coerceIn(0, length))
        }
        state.currentRawMarkdown = null
        state.rawInitialMarkdown = null
    }
    return enteringRaw
}

@Composable
fun BookLineMarkdownEditor(
    state: HyphenTextState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showToolbar: Boolean = false,
    isRawMode: Boolean? = null,
    rawTextFieldState: TextFieldState? = null,
    onToggleRawMode: (() -> Unit)? = null,
    imageTargetProvider: (() -> HyphenImageTarget)? = null,
    imageConfig: HyphenImageConfig? = null,
    linkConfig: HyphenLinkConfig? = null,
    hintText: String = stringResource(Res.string.editor_hint),
    minHeight: Dp = 120.dp,
    showBorder: Boolean = false,
    fontSize: TextUnit = 20.sp,
    lineHeight: TextUnit = 1.5.em,
    codeBlockFontSize: TextUnit = 11.sp,
    tableFontSize: TextUnit = 12.sp,
    blockquoteFontSize: TextUnit = 16.sp,
    textSizePreset: EditorTextSizePreset? = null,
    textColor: Color = Color.Unspecified,
    cursorBrush: androidx.compose.ui.graphics.Brush? = null,
    editorScrollState: ScrollState? = null,
    requestFocusOnMount: Boolean = false,
    onFocusRequestConsumed: () -> Unit = {},
    fontFamily: FontFamily = FontFamily.Default,
    onMarkdownChange: () -> Unit = {}
) {
    val isDark = isSystemInDarkTheme()
    val colorScheme = writerEditorColorScheme(isDark)

    val uriHandler = LocalUriHandler.current

    val effectiveImageConfig = remember(imageConfig, imageTargetProvider) {
        imageConfig ?: HyphenImageConfig(
            targetProvider = imageTargetProvider
        )
    }

    val effectiveLinkConfig = remember(linkConfig) {
        linkConfig ?: HyphenLinkConfig(
            onFollowLink = { url ->
                val targetUrl = if (url.matches(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:.*"))) {
                    url
                } else {
                    "https://$url"
                }
                try {
                    uriHandler.openUri(targetUrl)
                } catch (_: Exception) {
                }
            }
        )
    }

    var internalIsRawMode by remember { mutableStateOf(false) }
    val internalRawState = rememberTextFieldState()

    val actualIsRawMode = isRawMode ?: internalIsRawMode
    val actualRawState = rawTextFieldState ?: internalRawState

    val rawFocusRequester = remember { FocusRequester() }
    val richFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var shouldRestoreFocus by remember { mutableStateOf(false) }
    var isInitialMode by remember { mutableStateOf(true) }

    suspend fun focusActiveEditor() {
        val savedScroll = editorScrollState?.value ?: 0
        state.isFocused = true
        kotlinx.coroutines.yield()
        try {
            if (actualIsRawMode) {
                rawFocusRequester.requestFocus()
            } else {
                richFocusRequester.requestFocus()
            }
            keyboardController?.show()
        } catch (_: Exception) {
        }
        if (savedScroll > 0 && editorScrollState != null) {
            androidx.compose.runtime.withFrameNanos {}
            if (editorScrollState.value != savedScroll) {
                editorScrollState.scrollTo(savedScroll)
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(actualIsRawMode) {
        if (isInitialMode) {
            isInitialMode = false
            if (shouldRestoreFocus) {
                focusActiveEditor()
                shouldRestoreFocus = false
            }
        } else {
            // Mode changed by user toggle, always request focus and show keyboard
            focusActiveEditor()
        }
    }

    androidx.compose.runtime.LaunchedEffect(requestFocusOnMount) {
        if (requestFocusOnMount) {
            focusActiveEditor()
            onFocusRequestConsumed()
        }
    }

    val actualToggleRawMode: () -> Unit = {
        if (state.isFocused) {
            shouldRestoreFocus = true
        }
        if (onToggleRawMode != null) {
            onToggleRawMode.invoke()
        } else {
            internalIsRawMode = toggleHyphenRawMode(
                state = state,
                currentIsRawMode = internalIsRawMode,
                rawTextFieldState = internalRawState,
                onMarkdownChange = onMarkdownChange,
            )
        }
    }

    if (actualIsRawMode) {
        androidx.compose.runtime.LaunchedEffect(state) {
            var lastObservedText = actualRawState.text.toString()
            androidx.compose.runtime.snapshotFlow { actualRawState.text.toString() }
                .collectLatest { newText ->
                    if (newText == lastObservedText) {
                        return@collectLatest
                    }
                    lastObservedText = newText
                    state.currentRawMarkdown = newText
                    if (newText != state.rawInitialMarkdown) {
                        onMarkdownChange()
                    }
                }
        }
    }

    val effectiveFontSize = textSizePreset?.bodyFontSize ?: fontSize
    val effectiveCodeBlockFontSize = textSizePreset?.codeBlockFontSize ?: codeBlockFontSize
    val effectiveTableFontSize = textSizePreset?.tableFontSize ?: tableFontSize
    val effectiveBlockquoteFontSize = textSizePreset?.blockquoteFontSize ?: blockquoteFontSize
    val h1Size = textSizePreset?.h1FontSize ?: 26.sp
    val h2Size = textSizePreset?.h2FontSize ?: 22.sp
    val h3Size = textSizePreset?.h3FontSize ?: 18.sp
    val h4Size = textSizePreset?.h4FontSize ?: 18.sp
    val h5Size = textSizePreset?.h5FontSize ?: 17.sp
    val h6Size = textSizePreset?.h6FontSize ?: 16.sp

    val effectiveTextColor = if (textColor != Color.Unspecified) textColor else MaterialTheme.colorScheme.onSurface

    val overlayState = remember(state) { HyphenToolbarDefaults.getOverlayState(state) }
    overlayState.onMarkdownChange = onMarkdownChange
    var isFindReplaceVisible by overlayState.findReplaceVisible
    var isOutlineDialogVisible by overlayState.outlineDialogVisible
    var isTextCountDialogVisible by overlayState.textCountDialogVisible
    var pendingRawJumpOffset by remember { mutableStateOf<Int?>(null) }
    val findQuery by overlayState.findQuery
    val caseSensitive by overlayState.caseSensitive
    val activeMatchIndex by overlayState.activeMatchIndex
    val searchNavigationNonce by overlayState.searchNavigationNonce

    val currentSourceText = if (actualIsRawMode) actualRawState.text.toString() else state.text
    val findMatches = remember(isFindReplaceVisible, currentSourceText, findQuery, caseSensitive) {
        if (!isFindReplaceVisible || findQuery.isEmpty()) {
            emptyList()
        } else {
            findTextMatches(currentSourceText, findQuery, caseSensitive)
        }
    }
    val coercedActiveMatchIndex = if (findMatches.isEmpty()) -1 else activeMatchIndex.coerceIn(0, findMatches.lastIndex)

    LaunchedEffect(isFindReplaceVisible, actualIsRawMode, findMatches, coercedActiveMatchIndex) {
        if (!isFindReplaceVisible || actualIsRawMode) {
            state.clearSearchHighlights()
        } else {
            state.setSearchHighlights(findMatches, coercedActiveMatchIndex)
        }
    }

    LaunchedEffect(
        isFindReplaceVisible,
        actualIsRawMode,
        findQuery,
        caseSensitive,
        coercedActiveMatchIndex,
        searchNavigationNonce
    ) {
        if (isFindReplaceVisible && coercedActiveMatchIndex in findMatches.indices) {
            val range = findMatches[coercedActiveMatchIndex]
            if (actualIsRawMode) {
                val len = actualRawState.text.length
                val safeStart = range.start.coerceIn(0, len)
                val safeEnd = range.end.coerceIn(safeStart, len)
                actualRawState.edit {
                    selection = TextRange(safeStart, safeEnd)
                }
            } else {
                state.selectSearchMatch(range.start, range.end)
            }
        }
    }

    val rawBringIntoViewRequester = remember { BringIntoViewRequester() }
    var rawTextLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val effectiveScrollState = editorScrollState ?: rememberScrollState()

    LaunchedEffect(
        isFindReplaceVisible,
        actualIsRawMode,
        coercedActiveMatchIndex,
        findMatches,
        searchNavigationNonce
    ) {
        if (isFindReplaceVisible && actualIsRawMode && coercedActiveMatchIndex in findMatches.indices) {
            val layout = rawTextLayoutResult ?: return@LaunchedEffect
            val targetOffset = findMatches[coercedActiveMatchIndex].start
                .coerceIn(0, layout.layoutInput.text.length)
            val rect = try {
                layout.getBoundingBox(targetOffset)
            } catch (_: Exception) {
                null
            }
            if (rect != null) {
                bringTextRectIntoView(effectiveScrollState, layout, rect, rawBringIntoViewRequester)
            }
        }
    }

    LaunchedEffect(pendingRawJumpOffset, rawTextLayoutResult) {
        val offset = pendingRawJumpOffset ?: return@LaunchedEffect
        val layout = rawTextLayoutResult ?: return@LaunchedEffect
        withFrameNanos {}
        val safeOffset = offset.coerceIn(0, layout.layoutInput.text.length)
        val bringRect = try {
            buildJumpBringRect(layout, safeOffset)
        } catch (_: Exception) {
            null
        }
        if (bringRect != null) {
            bringTextRectIntoView(effectiveScrollState, layout, bringRect, rawBringIntoViewRequester)
        }
        pendingRawJumpOffset = null
    }

    var lastHandledRawJumpNonce by remember { mutableStateOf(state.jumpRequest?.nonce ?: 0L) }
    LaunchedEffect(state.jumpRequest, actualIsRawMode) {
        val request = state.jumpRequest ?: return@LaunchedEffect
        if (!actualIsRawMode) {
            lastHandledRawJumpNonce = request.nonce
            return@LaunchedEffect
        }
        if (request.nonce == lastHandledRawJumpNonce) return@LaunchedEffect
        lastHandledRawJumpNonce = request.nonce
        // 드로어 등 외부에서 scrollToOffset() 호출 시 Raw 모드에서도 커서 이동 및 스크롤 수행
        actualRawState.edit {
            selection = TextRange(request.offset.coerceIn(0, length))
        }
        pendingRawJumpOffset = request.offset
    }

    val findFocusRequester = overlayState.findFocusRequester

    MaterialTheme(colorScheme = colorScheme) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event ->
                    if (showToolbar && enabled && event.type == KeyEventType.KeyDown) {
                        if ((event.isCtrlPressed || event.isMetaPressed) && event.key == Key.F) {
                            openFindReplaceWithSelection(state, overlayState, actualIsRawMode, actualRawState)
                            return@onPreviewKeyEvent true
                        }
                        if ((event.isCtrlPressed || event.isMetaPressed) &&
                            event.isShiftPressed &&
                            !event.isAltPressed &&
                            event.key == Key.O
                        ) {
                            isOutlineDialogVisible = true
                            return@onPreviewKeyEvent true
                        }
                        if (event.key == Key.Escape && isFindReplaceVisible) {
                            isFindReplaceVisible = false
                            state.clearSearchHighlights()
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                }
        ) {
            if (showToolbar && enabled) {
                HyphenToolbar(
                    state = state,
                    isRawMode = actualIsRawMode,
                    rawTextFieldState = actualRawState,
                    onToggleRawMode = actualToggleRawMode,
                    showFindReplaceButton = true,
                    isFindReplaceVisible = isFindReplaceVisible,
                    onToggleFindReplace = {
                        if (isFindReplaceVisible) {
                            isFindReplaceVisible = false
                            state.clearSearchHighlights()
                        } else {
                            openFindReplaceWithSelection(state, overlayState, actualIsRawMode, actualRawState)
                        }
                    },
                    showOutlineButton = true,
                    onOpenOutline = {
                        isOutlineDialogVisible = true
                    },
                    showTextCountButton = true,
                    onOpenTextCount = {
                        isTextCountDialogVisible = true
                    }
                )

                if (isFindReplaceVisible && !overlayState.hasAccessoryBar.value) {
                    val density = LocalDensity.current
                    var floatingBarHeightDp by remember { mutableStateOf(0.dp) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(floatingBarHeightDp))
                        Popup(
                            alignment = Alignment.TopCenter,
                            onDismissRequest = {
                                isFindReplaceVisible = false
                                state.clearSearchHighlights()
                            },
                            properties = PopupProperties(
                                focusable = true,
                                dismissOnBackPress = true,
                                dismissOnClickOutside = false
                            )
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .onSizeChanged { size ->
                                        floatingBarHeightDp = with(density) { size.height.toDp() }
                                    },
                                shape = RoundedCornerShape(10.dp),
                                shadowElevation = 8.dp
                            ) {
                                EditorFindReplaceBar(
                                    state = state,
                                    overlayState = overlayState,
                                    isRawMode = actualIsRawMode,
                                    rawTextFieldState = actualRawState
                                )
                            }
                        }
                    }
                }

                if (isOutlineDialogVisible) {
                    val headings = remember(actualIsRawMode, state.text, state.spans.toList(), actualRawState.text) {
                        if (actualIsRawMode) {
                            extractRawHeadings(actualRawState.text.toString())
                        } else {
                            extractRichHeadings(state)
                        }
                    }
                    val cursorOffset = when {
                        !state.isFocused -> 0
                        actualIsRawMode -> actualRawState.selection.start
                        else -> state.selection.start
                    }
                    HeadingOutlineDialog(
                        headings = headings,
                        currentCursorOffset = cursorOffset,
                        onSelectHeading = { item ->
                            isOutlineDialogVisible = false
                            if (actualIsRawMode) {
                                actualRawState.edit {
                                    selection = TextRange(item.offset.coerceIn(0, length))
                                }
                                pendingRawJumpOffset = item.offset
                            } else {
                                state.scrollToOffset(item.offset)
                            }
                        },
                        onDismiss = { isOutlineDialogVisible = false }
                    )
                }

                if (isTextCountDialogVisible) {
                    val counts = remember(
                        actualIsRawMode,
                        state.text,
                        state.spans.toList(),
                        actualRawState.text,
                    ) {
                        if (actualIsRawMode) {
                            HyphenTextCounter.countMarkdown(actualRawState.text.toString(), state.triggerConfigs)
                        } else {
                            state.getTextCounts()
                        }
                    }
                    TextCountDialog(
                        counts = counts,
                        onDismiss = { isTextCountDialogVisible = false }
                    )
                }
            }

            val effectiveCursorBrush = cursorBrush ?: SolidColor(if (isDark) Color.White else Color.Black)

            val borderModifier = if (showBorder) {
                val borderColor = if (state.isFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
                Modifier
                    .padding(horizontal = 4.dp, vertical = 3.dp)
                    .border(
                        width = if (state.isFocused) 1.5.dp else 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .background(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp)
                    )
            } else {
                Modifier
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(borderModifier)
            ) {
                ProvideHyphenSelectionToolbar(
                    state = state,
                    isRawMode = actualIsRawMode,
                    rawTextFieldState = actualRawState
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (actualIsRawMode) {
                            var rawHomeEndHandledOnKeyDown by remember { mutableStateOf(false) }
                            val moveRawToBoundary: (Boolean, Boolean) -> Unit = { toEnd, extendSelection ->
                                commitActiveImeComposition {
                                    val textStr = actualRawState.text.toString()
                                    val cursor = actualRawState.selection.end.coerceIn(0, textStr.length)
                                    val layout = rawTextLayoutResult
                                    val target = if (layout != null && layout.lineCount > 0) {
                                        val line = layout.getLineForOffset(cursor.coerceIn(0, layout.layoutInput.text.length))
                                        if (line in 0 until layout.lineCount) {
                                            val lineStart = layout.getLineStart(line)
                                            val lineEnd = layout.getLineEnd(line)
                                            if (toEnd) {
                                                if (lineEnd > lineStart && lineEnd <= textStr.length && textStr[lineEnd - 1] == '\n') {
                                                    lineEnd - 1
                                                } else {
                                                    lineEnd
                                                }
                                            } else {
                                                lineStart
                                            }
                                        } else {
                                            resolveRawLineBoundary(textStr, cursor, toEnd)
                                        }
                                    } else {
                                        resolveRawLineBoundary(textStr, cursor, toEnd)
                                    }
                                    actualRawState.edit {
                                        val clamped = target.coerceIn(0, length)
                                        val anchor = if (extendSelection) selection.start.coerceIn(0, length) else clamped
                                        selection = TextRange(anchor, clamped)
                                    }
                                }
                            }
                            BasicTextField(
                                state = actualRawState,
                                scrollState = effectiveScrollState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = minHeight)
                                    .padding(vertical = 4.dp)
                                    .bringIntoViewRequester(rawBringIntoViewRequester)
                                    .focusRequester(rawFocusRequester)
                                    .onFocusChanged { focusState ->
                                        if (!shouldRestoreFocus) {
                                            state.isFocused = focusState.isFocused
                                        }
                                    }
                                    .onPreviewKeyEvent { event ->
                                        val isHomeOrEnd = !event.isCtrlPressed &&
                                            !event.isMetaPressed &&
                                            !event.isAltPressed &&
                                            (event.key == Key.MoveHome || event.key == Key.MoveEnd)
                                        if (isHomeOrEnd && event.type == KeyEventType.KeyDown) {
                                            rawHomeEndHandledOnKeyDown = true
                                            moveRawToBoundary(event.key == Key.MoveEnd, event.isShiftPressed)
                                            true
                                        } else if (isHomeOrEnd && event.type == KeyEventType.KeyUp) {
                                            if (rawHomeEndHandledOnKeyDown) {
                                                rawHomeEndHandledOnKeyDown = false
                                                false
                                            } else {
                                                moveRawToBoundary(event.key == Key.MoveEnd, event.isShiftPressed)
                                                true
                                            }
                                        } else {
                                            false
                                        }
                                    },
                                enabled = enabled,
                                readOnly = !enabled,
                                textStyle = TextStyle(
                                    fontFamily = fontFamily,
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                    color = effectiveTextColor
                                ),
                                cursorBrush = effectiveCursorBrush,
                                onTextLayout = { getResult ->
                                    rawTextLayoutResult = getResult()
                                },
                                outputTransformation = if (isFindReplaceVisible && findMatches.isNotEmpty()) {
                                    OutputTransformation {
                                        findMatches.forEachIndexed { index, range ->
                                            val safeStart = range.start.coerceIn(0, length)
                                            val safeEnd = range.end.coerceIn(safeStart, length)
                                            if (safeStart < safeEnd) {
                                                val style = if (index == coercedActiveMatchIndex) {
                                                    SpanStyle(
                                                        background = Color(0xCCFFA726),
                                                        color = Color.Black
                                                    )
                                                } else {
                                                    SpanStyle(
                                                        background = Color(0x55FFE082)
                                                    )
                                                }
                                                addStyle(style, safeStart, safeEnd)
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                                decorator = { innerTextField ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = minHeight)
                                            .padding(horizontal = 9.dp)
                                    ) {
                                        if (actualRawState.text.isEmpty() && enabled) {
                                            Text(
                                                text = state.hint ?: hintText,
                                                color = Color.Gray,
                                                fontSize = effectiveFontSize,
                                                lineHeight = lineHeight,
                                                fontFamily = fontFamily
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                        } else {
                            HyphenBasicTextEditor(
                                state = state,
                                scrollState = effectiveScrollState,
                                horizontalPadding = 9.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = minHeight)
                                    .padding(vertical = 4.dp)
                                    .focusRequester(richFocusRequester)
                                    .onFocusChanged { focusState ->
                                        if (!shouldRestoreFocus) {
                                            state.isFocused = focusState.isFocused
                                        }
                                    },
                                enabled = enabled,
                                readOnly = !enabled,
                                imageConfig = effectiveImageConfig,
                                linkConfig = effectiveLinkConfig,
                                showDefaultSuggestionsPopup = state.activeTrigger?.config?.scheme == "slash",
                                triggerPopup = { trigger ->
                                    if (trigger.config.scheme == "slash") {
                                        SlashMenuPopup(state, trigger)
                                    }
                                },
                                textStyle = TextStyle(
                                    fontFamily = fontFamily,
                                    fontSize = effectiveFontSize,
                                    lineHeight = lineHeight,
                                    color = effectiveTextColor
                                ),
                                styleConfig = HyphenStyleConfig(
                                    h1Style = SpanStyle(fontSize = h1Size, fontWeight = FontWeight.Bold),
                                    h2Style = SpanStyle(fontSize = h2Size, fontWeight = FontWeight.Bold),
                                    h3Style = SpanStyle(fontSize = h3Size, fontWeight = FontWeight.Bold),
                                    h4Style = SpanStyle(fontSize = h4Size, fontWeight = FontWeight.Bold),
                                    h5Style = SpanStyle(fontSize = h5Size, fontWeight = FontWeight.Bold),
                                    h6Style = SpanStyle(fontSize = h6Size, fontWeight = FontWeight.Bold),
                                    codeBlockFontSize = effectiveCodeBlockFontSize,
                                    tableFontSize = effectiveTableFontSize,
                                    bulletListStyle = ListItemStyle(
                                        prefixStyle = SpanStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    ),
                                    orderedListStyle = ListItemStyle(
                                        prefixStyle = SpanStyle(fontWeight = FontWeight.Bold)
                                    ),
                                    checkboxCheckedStyle = SpanStyle(
                                        textDecoration = TextDecoration.LineThrough,
                                        color = Color.Gray
                                    ),
                                    linkStyle = SpanStyle(
                                        color = if (isDark) Color(0xFF90CAF9) else Color(0xFF1976D2),
                                        textDecoration = TextDecoration.Underline
                                    ),
                                    mentionStyle = SpanStyle(
                                        color = if (isDark) Color(0xFF90CAF9) else Color(0xFF1976D2),
                                        background = if (isDark) Color(0xFF1E88E5).copy(alpha = 0.2f) else Color(0xFFBBDEFB).copy(alpha = 0.5f),
                                        fontWeight = FontWeight.Bold
                                    ),
                                    highlightStyle = SpanStyle(
                                        background = if (isDark) Color(0xFFFBC02D).copy(alpha = 0.5f) else Color(0xFFFFEB3B).copy(alpha = 0.4f)
                                    ),
                                    customColorStyleResolver = { colorCode ->
                                        TextColorStyleHelper.getSpanStyle(colorCode)
                                    },
                                    blockquoteSpanStyle = SpanStyle(
                                        color = Color.Gray,
                                        fontSize = effectiveBlockquoteFontSize
                                    ),
                                    blockquoteStyle = BlockquoteStyle(startMargin = 9.dp, startPadding = 5.dp)
                                ),
                                cursorBrush = effectiveCursorBrush,
                                onStateChange = onMarkdownChange,
                                decorator = { innerTextField ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = minHeight)
                                    ) {
                                        if (state.text.isEmpty() && enabled) {
                                            Text(
                                                text = state.hint ?: hintText,
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                                color = Color.Gray,
                                                fontSize = effectiveFontSize,
                                                lineHeight = lineHeight,
                                                fontFamily = fontFamily
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                        }

                        if (state.isLoading) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Text(
                                    text = stringResource(Res.string.loading),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = fontSize,
                                    fontFamily = fontFamily,
                                    modifier = Modifier.padding(top = 48.dp)
                                )
                            }
                        }

                        PlatformVerticalScrollbar(
                            scrollState = effectiveScrollState,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun resolveRawLineBoundary(text: String, cursor: Int, toEnd: Boolean): Int {
    val safeCursor = cursor.coerceIn(0, text.length)
    return if (toEnd) {
        val nextNl = text.indexOf('\n', safeCursor)
        if (nextNl == -1) text.length else nextNl
    } else {
        if (safeCursor == 0) 0 else text.lastIndexOf('\n', safeCursor - 1) + 1
    }
}

@Composable
fun bookLineViewerStyleConfig(
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
): HyphenStyleConfig = remember(isDark) {
    HyphenStyleConfig(
        linkStyle = SpanStyle(
            color = if (isDark) Color(0xFF90CAF9) else Color(0xFF1967D2),
            textDecoration = TextDecoration.Underline,
        ),
        highlightStyle = SpanStyle(
            background = if (isDark) Color(0xFFFBC02D).copy(alpha = 0.5f) else Color(0xFFFFEB3B).copy(alpha = 0.4f),
        ),
        checkboxCheckedStyle = SpanStyle(
            textDecoration = TextDecoration.LineThrough,
            color = Color.Gray,
        ),
        customColorStyleResolver = { colorCode ->
            TextColorStyleHelper.getSpanStyle(colorCode)
        },
        blockquoteSpanStyle = SpanStyle(color = Color.Gray),
        blockquoteStyle = BlockquoteStyle(startMargin = 9.dp, startPadding = 5.dp),
    )
}
