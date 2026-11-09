package com.mdiwebma.writer.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.HyphenBasicTextEditor
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.denser.hyphen.ui.style.BlockquoteStyle
import com.denser.hyphen.ui.style.HyphenStyleConfig
import com.denser.hyphen.ui.style.ListItemStyle
import kotlinx.coroutines.flow.collectLatest

/**
 * Convenience extension to serialize Hyphen editor text to Markdown.
 */
fun HyphenTextState.toMarkdownClean(): String = currentRawMarkdown ?: toMarkdown()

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
    hintText: String = "내용을 입력하세요",
    minHeight: Dp = 120.dp,
    showBorder: Boolean = false,
    fontSize: TextUnit = 20.sp,
    lineHeight: TextUnit = 1.5.em,
    codeBlockFontSize: TextUnit = 11.sp,
    tableFontSize: TextUnit = 12.sp,
    textColor: Color = Color.Unspecified,
    cursorBrush: androidx.compose.ui.graphics.Brush? = null,
    editorScrollState: ScrollState? = null,
    fontFamily: FontFamily = FontFamily.Default,
    onMarkdownChange: () -> Unit = {}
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

    val uriHandler = LocalUriHandler.current

    val effectiveImageConfig = remember(imageConfig, imageTargetProvider) {
        imageConfig ?: HyphenImageConfig(
            targetProvider = imageTargetProvider
        )
    }

    val effectiveLinkConfig = remember(linkConfig) {
        linkConfig ?: HyphenLinkConfig(
            onFollowLink = { url ->
                try {
                    uriHandler.openUri(url)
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

    androidx.compose.runtime.LaunchedEffect(actualIsRawMode) {
        if (isInitialMode) {
            isInitialMode = false
            if (shouldRestoreFocus) {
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
                shouldRestoreFocus = false
            }
        } else {
            // Mode changed by user toggle, always request focus and show keyboard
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
        }
    }

    val actualToggleRawMode: () -> Unit = {
        if (onToggleRawMode != null) {
            onToggleRawMode.invoke()
        } else {
            val enteringRaw = !internalIsRawMode
            if (enteringRaw) {
                val currentCursor = state.textFieldState.selection.start
                val currentMd = state.toMarkdownClean()
                internalRawState.edit {
                    replace(0, length, currentMd)
                    selection = TextRange(currentCursor.coerceIn(0, currentMd.length))
                }
                state.rawInitialMarkdown = currentMd
                state.currentRawMarkdown = currentMd
            } else {
                val currentCursor = internalRawState.selection.start
                val md = internalRawState.text.toString()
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
            if (state.isFocused) {
                shouldRestoreFocus = true
            }
            internalIsRawMode = !internalIsRawMode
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

    val effectiveTextColor = if (textColor != Color.Unspecified) textColor else MaterialTheme.colorScheme.onSurface

    MaterialTheme(colorScheme = colorScheme) {
        Column(modifier = modifier.fillMaxWidth()) {
            if (showToolbar && enabled) {
                HyphenToolbar(
                    state = state,
                    isRawMode = actualIsRawMode,
                    rawTextFieldState = actualRawState,
                    onToggleRawMode = actualToggleRawMode
                )
            }

            val effectiveCursorBrush = cursorBrush ?: SolidColor(MaterialTheme.colorScheme.primary)
            val effectiveScrollState = editorScrollState ?: rememberScrollState()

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
                            BasicTextField(
                                state = actualRawState,
                                scrollState = effectiveScrollState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = minHeight)
                                    .padding(vertical = 4.dp)
                                    .focusRequester(rawFocusRequester)
                                    .onFocusChanged { focusState ->
                                        if (!shouldRestoreFocus) {
                                            state.isFocused = focusState.isFocused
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
                                                fontSize = fontSize,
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
                                textStyle = TextStyle(
                                    fontFamily = fontFamily,
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                    color = effectiveTextColor
                                ),
                                styleConfig = HyphenStyleConfig(
                                    h1Style = SpanStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                                    h2Style = SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                                    h3Style = SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                    codeBlockFontSize = codeBlockFontSize,
                                    tableFontSize = tableFontSize,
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
                                                fontSize = fontSize,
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
                                    text = "Loading..",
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
