package com.denser.hyphen.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.TriggerState
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.code.CodeBlockEditDialog
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.ImageEditDialog
import com.denser.hyphen.ui.image.precomputeImageHeight
import com.denser.hyphen.ui.internal.HyphenOffsetMapper
import com.denser.hyphen.ui.internal.InlineContentHost
import com.denser.hyphen.ui.internal.applyMarkdownStyles
import com.denser.hyphen.ui.internal.drawBlockquotes
import com.denser.hyphen.ui.internal.drawEditorHighlights
import com.denser.hyphen.ui.internal.OrphanNavigationKeyEffect
import com.denser.hyphen.ui.internal.handleHardwareKeyEvent
import com.denser.hyphen.ui.internal.interceptLineEndTap
import com.denser.hyphen.ui.internal.processMarkdownInput
import com.denser.hyphen.ui.internal.rememberMarkdownClipboard
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.denser.hyphen.ui.link.LinkEditDialog
import com.denser.hyphen.ui.mention.HyphenMentionConfig
import com.denser.hyphen.ui.style.HyphenStyleConfig
import com.denser.hyphen.ui.table.TableEditDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.hyphen_clipboard_label

internal val LocalHyphenReadOnly = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Computes a padded target rectangle around [visualOffset] in [layout] for jump scrolling.
 */
internal fun buildJumpBringRect(layout: TextLayoutResult, visualOffset: Int): Rect {
    val safeOffset = visualOffset.coerceIn(0, layout.layoutInput.text.length)
    val cursorRect = layout.getCursorRect(safeOffset)
    val lineHeight = (cursorRect.bottom - cursorRect.top).coerceAtLeast(1f)
    val maxHeight = layout.size.height.toFloat().coerceAtLeast(cursorRect.bottom)
    return Rect(
        left = cursorRect.left,
        top = (cursorRect.top - lineHeight).coerceAtLeast(0f),
        right = cursorRect.right.coerceAtLeast(cursorRect.left + 1f),
        bottom = (cursorRect.bottom + lineHeight * 2f).coerceAtMost(maxHeight),
    )
}

/**
 * Scrolls [scrollState] directly so [rect] (in [layout] coordinates) is visible when
 * `BasicTextField` owns an internal scroll viewport (`scrollState.maxValue > 0`), and also
 * notifies ancestor containers via [bringIntoViewRequester].
 */
internal suspend fun bringTextRectIntoView(
    scrollState: ScrollState,
    layout: TextLayoutResult,
    rect: Rect,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    if (scrollState.maxValue > 0) {
        val viewportHeight = (layout.size.height - scrollState.maxValue).toFloat().coerceAtLeast(1f)
        val currentTop = scrollState.value.toFloat()
        val currentBottom = currentTop + viewportHeight
        val targetScroll = when {
            rect.top < currentTop -> rect.top.roundToInt()
            rect.bottom > currentBottom -> minOf(rect.bottom - viewportHeight, rect.top).roundToInt()
            else -> null
        }
        if (targetScroll != null) {
            scrollState.scrollTo(targetScroll.coerceIn(0, scrollState.maxValue))
        }
    }
    try {
        bringIntoViewRequester.bringIntoView(rect)
    } catch (_: Exception) {
    }
}


/**
 * A markdown-aware text editor that provides rich inline formatting, block-level styles,
 * hardware keyboard shortcuts, and clipboard serialization — all built on top of
 * [BasicTextField].
 *
 * Markdown syntax typed by the user (e.g. `**bold**`, `_italic_`, `- list item`) is
 * automatically detected and stripped from the visible text. The corresponding visual styles
 * are applied via an [androidx.compose.foundation.text.input.OutputTransformation] so the
 * underlying [HyphenTextState] always holds clean, undecorated text.
 *
 * **Link interactions**
 *
 * Pass a [HyphenLinkConfig] to customise how link taps, context menus, and the edit dialog
 * behave. Omit it (or pass `HyphenLinkConfig()`) to use the built-in UI.
 *
 * @param state The [HyphenTextState] that holds text content, spans, selection, and
 *   undo/redo history. Use [com.denser.hyphen.state.rememberHyphenTextState] to create
 *   and remember an instance.
 * @param modifier Optional [Modifier] applied to the underlying [BasicTextField].
 * @param enabled Controls the enabled state of the text field.
 * @param readOnly When `true`, the field cannot be modified but can be focused and copied.
 * @param textStyle Typographic style applied to the visible text. Defaults to 16 sp.
 * @param styleConfig Visual configuration for each [com.denser.hyphen.model.MarkupStyle].
 * @param linkConfig Interaction configuration for link spans — custom dropdown menu, custom
 *   edit dialog, and/or a custom URL-open handler. Defaults to built-in UI.
 * @param mentionConfig Interaction configuration for mention spans — provides click handlers,
 *   personalized dropdown menus, and hover card content.
 * @param triggerPopup Composable content shown in a popup when a trigger (like @ or #)
 *   is active. Provides the current [TriggerState] for rendering autocomplete suggestions.
 * @param keyboardOptions Software keyboard options. Defaults to sentence capitalisation with
 *   autocorrect disabled.
 * @param lineLimits Single-line or multi-line behaviour.
 * @param scrollState Scroll state for the field content.
 * @param interactionSource Optional hoisted [MutableInteractionSource].
 * @param cursorBrush [Brush] used to paint the cursor.
 * @param decorator Optional [TextFieldDecorator] for Material3 decorations.
 * @param onTextLayout Callback invoked on text layout recalculation.
 * @param clipboardLabel Label attached to clipboard entries on copy/cut.
 * @param horizontalPadding Internal horizontal padding required to draw blockquote background and border without text overlap. Defaults to 9.dp.
 * @param layoutDirection Optional [LayoutDirection] override. When `null`, automatically inherits [LocalLayoutDirection.current] from the surrounding Compose locale (RTL / LTR).
 * @param onTextChange Callback invoked whenever the plain text changes.
 * @param onMarkdownChange Callback invoked whenever text or formatting changes, providing
 *   the serialized Markdown string.
 */
@Composable
fun HyphenBasicTextEditor(
    state: HyphenTextState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = TextStyle(fontSize = 16.sp),
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    linkConfig: HyphenLinkConfig = HyphenLinkConfig(),
    mentionConfig: HyphenMentionConfig = HyphenMentionConfig(),
    imageConfig: HyphenImageConfig = HyphenImageConfig(),
    triggerPopup: @Composable (TriggerState) -> Unit = {},
    showDefaultSuggestionsPopup: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        capitalization = KeyboardCapitalization.Sentences,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Text,
        imeAction = ImeAction.Default,
    ),
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    scrollState: ScrollState = rememberScrollState(),
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush = SolidColor(Color.Black),
    decorator: TextFieldDecorator? = null,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
    clipboardLabel: String? = null,
    horizontalPadding: Dp = 9.dp,
    layoutDirection: LayoutDirection? = null,
    onTextChange: ((String) -> Unit)? = null,
    onStateChange: (() -> Unit)? = null,
    hint: String? = null,
) {
    val rawClipboard = LocalClipboard.current
    val resolvedClipboardLabel = clipboardLabel ?: stringResource(Res.string.hyphen_clipboard_label)
    val customClipboard = rememberMarkdownClipboard(state, resolvedClipboardLabel)
    val effectiveLayoutDirection = layoutDirection ?: LocalLayoutDirection.current

    LaunchedEffect(state.selection) {
        state.updateSelection(state.selection)
    }

    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    var isInitialTextLaunch by remember { mutableStateOf(true) }
    LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { state.text }
            .collectLatest { newText ->
                if (isInitialTextLaunch) {
                    isInitialTextLaunch = false
                    return@collectLatest
                }
                if (state.isLoading) return@collectLatest
                onTextChange?.invoke(newText)
            }
    }

    if (onStateChange != null) {
        var isInitialStateLaunch by remember { mutableStateOf(true) }
        LaunchedEffect(state) {
            androidx.compose.runtime.snapshotFlow { state.text to state.spans.toList() }
                .collectLatest {
                    if (isInitialStateLaunch) {
                        isInitialStateLaunch = false
                        return@collectLatest
                    }
                    if (state.isLoading) return@collectLatest
                    kotlinx.coroutines.delay(300)
                    onStateChange.invoke()
                }
        }
    }

    CompositionLocalProvider(
        LocalClipboard provides customClipboard,
        LocalHyphenRawClipboard provides rawClipboard,
        LocalLayoutDirection provides effectiveLayoutDirection,
        LocalHyphenReadOnly provides readOnly,
    ) {
        var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
        var laidOutSourceText by remember { mutableStateOf<String?>(null) }
        var lastHandledJumpNonce by remember { mutableStateOf(-1L) }
        var unfocusedCursorBlinkVisible by remember { mutableStateOf(false) }

        LaunchedEffect(state.activeSearchIndex, state.searchHighlights) {
            val idx = state.activeSearchIndex
            val highlights = state.searchHighlights
            val layout = textLayoutResult
            if (idx in highlights.indices && layout != null) {
                val range = highlights[idx]
                val classified = state.getClassifiedSpans(styleConfig.indentSpaces, state.text)
                val visualStart = HyphenOffsetMapper.toVisual(range.start, classified)
                    .coerceIn(0, layout.layoutInput.text.length)
                val rect = try {
                    layout.getBoundingBox(visualStart)
                } catch (_: Exception) {
                    null
                }
                if (rect != null) {
                    bringTextRectIntoView(scrollState, layout, rect, bringIntoViewRequester)
                }
            }
        }

        LaunchedEffect(state.jumpRequest, textLayoutResult, laidOutSourceText) {
            val request = state.jumpRequest ?: return@LaunchedEffect
            if (request.nonce == lastHandledJumpNonce) return@LaunchedEffect
            val layout = textLayoutResult ?: return@LaunchedEffect
            val currentText = state.text
            if (laidOutSourceText != currentText) return@LaunchedEffect

            // Wait one frame so parent containers finish laying out updated editor height
            // before scrolling the cursor rect into view.
            withFrameNanos {}
            lastHandledJumpNonce = request.nonce

            val classified = state.getClassifiedSpans(styleConfig.indentSpaces, currentText)
            val visualOffset = HyphenOffsetMapper.toVisual(request.offset, classified)
                .coerceIn(0, layout.layoutInput.text.length)
            val bringRect = try {
                buildJumpBringRect(layout, visualOffset)
            } catch (_: Exception) {
                null
            }
            if (bringRect != null) {
                bringTextRectIntoView(scrollState, layout, bringRect, bringIntoViewRequester)
            }
        }

        LaunchedEffect(state.showUnfocusedCursor, state.isFocused, state.selection.start, state.text) {
            if (state.isUnfocusedCursorActive()) {
                unfocusedCursorBlinkVisible = true
                while (true) {
                    delay(530L)
                    unfocusedCursorBlinkVisible = !unfocusedCursorBlinkVisible
                }
            } else {
                unfocusedCursorBlinkVisible = false
            }
        }

        val keyboardController = LocalSoftwareKeyboardController.current
        val hapticFeedback = LocalHapticFeedback.current
        val lineEndTapModifier = Modifier.interceptLineEndTap(
            state = state,
            styleConfig = styleConfig,
            textLayoutResult = { textLayoutResult },
            scrollState = scrollState,
            readOnly = readOnly,
            keyboardController = keyboardController,
            horizontalPadding = horizontalPadding,
            hapticFeedback = hapticFeedback,
        )

        val wrappedDecorator = TextFieldDecorator { innerTextField ->
            val hostContent = @Composable {
                InlineContentHost(
                    state = state,
                    textLayoutResult = { textLayoutResult },
                    scrollState = scrollState,
                    linkConfig = linkConfig,
                    mentionConfig = mentionConfig,
                    imageConfig = imageConfig,
                    triggerPopup = triggerPopup,
                    showDefaultSuggestionsPopup = showDefaultSuggestionsPopup,
                    textStyle = textStyle,
                    styleConfig = styleConfig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .drawBlockquotes(state, styleConfig, { textLayoutResult }, scrollState, horizontalPadding)
                        .then(lineEndTapModifier)
                        .padding(horizontal = horizontalPadding),
                ) {
                    val decoratedInnerTextField = @Composable {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawEditorHighlights(
                                    state = state,
                                    styleConfig = styleConfig,
                                    textLayoutResult = { textLayoutResult },
                                    scrollY = { scrollState.value.toFloat() },
                                )
                                .drawWithContent {
                                    drawContent()
                                    val layout = textLayoutResult
                                    if (unfocusedCursorBlinkVisible &&
                                        state.isUnfocusedCursorActive() &&
                                        layout != null &&
                                        laidOutSourceText == state.text
                                    ) {
                                        val classified = state.getClassifiedSpans(styleConfig.indentSpaces, state.text)
                                        val safeOffset = state.getCursorOffset()
                                        val visualOffset = HyphenOffsetMapper.toVisual(safeOffset, classified)
                                            .coerceIn(0, layout.layoutInput.text.length)
                                        val cursorRect = layout.getCursorRect(visualOffset)
                                        val cursorWidthPx = 2.dp.toPx()
                                        val cursorX = cursorRect.left.coerceIn(
                                            0f,
                                            (size.width - cursorWidthPx).coerceAtLeast(0f)
                                        )
                                        val cursorTop = cursorRect.top - scrollState.value
                                        val cursorHeight = (cursorRect.bottom - cursorRect.top).coerceAtLeast(1f)
                                        drawRect(
                                            brush = cursorBrush,
                                            topLeft = Offset(cursorX, cursorTop),
                                            size = Size(cursorWidthPx, cursorHeight)
                                        )
                                    }
                                }
                        ) {
                            innerTextField()
                        }
                    }

                    val effectiveHint = hint ?: state.hint
                    if (decorator == null && !effectiveHint.isNullOrEmpty() && state.text.isEmpty()) {
                        Box {
                            Text(
                                text = effectiveHint,
                                style = textStyle.copy(
                                    color = textStyle.color.copy(alpha = 0.5f)
                                )
                            )
                            decoratedInnerTextField()
                        }
                    } else {
                        decoratedInnerTextField()
                    }
                }
            }

            if (decorator != null) {
                decorator.Decoration {
                    hostContent()
                }
            } else {
                hostContent()
            }
        }

        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val spPerDpRatio = remember(textStyle, density, textMeasurer) {
            val refSp = 100f
            val sample = buildAnnotatedString {
                append("\n")
                pushStyle(SpanStyle(fontSize = refSp.sp))
                append("\u200B")
                pop()
                append("\n")
            }
            val result = textMeasurer.measure(
                text = sample,
                style = textStyle.copy(lineHeight = TextUnit.Unspecified)
            )
            val lineHeightPx = (result.getLineBottom(1) - result.getLineTop(1)).coerceAtLeast(1f)
            val lineHeightDp = with(density) { lineHeightPx.toDp().value }.coerceAtLeast(1f)
            refSp / lineHeightDp
        }

        OrphanNavigationKeyEffect(enabled = state.isFocused && enabled && !readOnly)

        BasicTextField(
            state = state.textFieldState,
            modifier = modifier
                .bringIntoViewRequester(bringIntoViewRequester)
                .focusRequester(state.focusRequester)
                .onPreviewKeyEvent { event -> handleHardwareKeyEvent(event, state, styleConfig) { textLayoutResult } }
                .onFocusChanged { focusState ->
                    state.isFocused = focusState.isFocused
                },
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            lineLimits = lineLimits,
            scrollState = scrollState,
            interactionSource = interactionSource,
            cursorBrush = cursorBrush,
            decorator = wrappedDecorator,
            onTextLayout = { getResult ->
                val result = getResult()
                textLayoutResult = result
                if (result != null) {
                    // 레이아웃마다 문자열을 새로 생성하지 않도록 캐시된 state.text 재사용
                    laidOutSourceText = state.text
                }
                onTextLayout?.invoke(this, getResult)
            },
            outputTransformation = remember(state, styleConfig, textStyle, spPerDpRatio, horizontalPadding, density) {
                OutputTransformation {
                    applyMarkdownStyles(state, styleConfig, textStyle, this, spPerDpRatio, horizontalPadding, density.fontScale)
                }
            },
            inputTransformation = {
                processMarkdownInput(state, this)
            },
        )
    }

    if (!readOnly) {
        val activeLink = state.activeLinkForEditing
        if (activeLink != null && linkConfig.dialogContent == null) {
            val linkStyle = activeLink.style as? MarkupStyle.Link
            if (linkStyle != null) {
                val currentText = state.textFieldState.text
                    .substring(
                        activeLink.start.coerceAtMost(state.text.length),
                        activeLink.end.coerceAtMost(state.text.length)
                    )
                LinkEditDialog(
                    initialText = currentText,
                    initialUrl = linkStyle.url,
                    linkConfig = linkConfig,
                    onDismiss = { state.activeLinkForEditing = null },
                    onConfirm = { newText, newUrl ->
                        state.updateLink(activeLink, newText, newUrl)
                        state.activeLinkForEditing = null
                    },
                )
            }
        }

        val activeTable = state.activeTableForEditing
        if (activeTable != null) {
            val tableStyle = activeTable.style as? MarkupStyle.Table
            if (tableStyle != null) {
                TableEditDialog(
                    initialTable = tableStyle.data,
                    onDismiss = { state.activeTableForEditing = null },
                    onConfirm = { updatedTable ->
                        state.updateTable(activeTable, updatedTable)
                        state.activeTableForEditing = null
                    },
                    onDelete = {
                        state.deleteTable(activeTable)
                        state.activeTableForEditing = null
                    }
                )
            }
        }

        val activeCodeBlock = state.activeCodeBlockForEditing
        if (activeCodeBlock != null) {
            val codeBlockStyle = activeCodeBlock.style as? MarkupStyle.CodeBlock
            if (codeBlockStyle != null) {
                CodeBlockEditDialog(
                    initialLanguage = codeBlockStyle.language,
                    initialContent = codeBlockStyle.content,
                    onDismiss = { state.activeCodeBlockForEditing = null },
                    onConfirm = { newLanguage, newContent ->
                        state.updateCodeBlock(activeCodeBlock, newLanguage, newContent, codeBlockStyle.fence)
                        state.activeCodeBlockForEditing = null
                    },
                    onDelete = {
                        state.deleteCodeBlock(activeCodeBlock)
                        state.activeCodeBlockForEditing = null
                    }
                )
            }
        }

        val activeImage = state.activeImageForEditing
        if (activeImage != null) {
            val imageStyle = activeImage.style as? MarkupStyle.Image
            if (imageStyle != null) {
                ImageEditDialog(
                    initialAlt = imageStyle.alt,
                    initialUrl = imageStyle.url,
                    initialWidth = imageStyle.width,
                    initialHeight = imageStyle.height,
                    imageConfig = imageConfig,
                    onDismiss = { state.activeImageForEditing = null },
                    onConfirm = { newUrl, newAlt, newWidth, newHeight ->
                        precomputeImageHeight(newUrl, newWidth, newHeight, imageConfig.baseDir, state)
                        state.updateImage(activeImage, newUrl, newAlt, newWidth, newHeight)
                        state.activeImageForEditing = null
                    },
                    onDelete = {
                        state.deleteImage(activeImage)
                        state.activeImageForEditing = null
                    }
                )
            }
        }

        if (state.showImageInsertDialog) {
            ImageEditDialog(
                initialAlt = "",
                initialUrl = "",
                imageConfig = imageConfig,
                onDismiss = { state.showImageInsertDialog = false },
                onConfirm = { url, alt, width, height ->
                    precomputeImageHeight(url, width, height, imageConfig.baseDir, state)
                    state.insertImage(url, alt, width, height)
                    state.showImageInsertDialog = false
                }
            )
        }
    }
}