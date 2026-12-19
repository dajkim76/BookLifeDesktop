package com.denser.hyphen.state

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.markdown.MarkdownProcessor
import com.denser.hyphen.markdown.MarkdownSerializer
import com.denser.hyphen.model.HyphenHeadingItem
import com.denser.hyphen.model.HyphenTextCounts
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.StyleSets
import com.denser.hyphen.model.TableData
import com.denser.hyphen.model.TriggerConfig
import com.denser.hyphen.model.TriggerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Hoisted state for a Hyphen markdown text editor.
 *
 * [HyphenTextState] is the single source of truth for all editor content. It holds the raw
 * plain text (stripped of Markdown syntax), the list of active [MarkupStyleRange] spans that
 * describe formatting, pending typing overrides, and the full undo/redo history.
 *
 * Markdown syntax entered by the user is processed by [MarkdownProcessor] and immediately
 * converted into spans — the [text] property therefore always contains clean, undecorated
 * content. Call [toMarkdown] or collect [markdownFlow] to serialize the current state back
 * to a Markdown string.
 *
 * **Typical usage**
 * ```kotlin
 * val state = rememberHyphenTextState()
 *
 * HyphenBasicTextEditor(state = state)
 *
 * // Bold the selected range from a toolbar button
 * Button(onClick = { state.toggleStyle(MarkupStyle.Bold) }) {
 * Text("B")
 * }
 *
 * // Read the result
 * val markdown = state.toMarkdown()
 * ```
 *
 * **Initializing with Markdown**
 *
 * Pass a Markdown string to the constructor and it will be parsed on creation. You can also
 * update the content programmatically later using [setMarkdown]:
 * ```kotlin
 * val state = rememberHyphenTextState("**Hello**, _world_!")
 * // state.text == "Hello, world!"
 * // state.spans contains Bold(0..5) and Italic(7..12)
 * ```
 *
 * @param initialText Plain text or Markdown string used to seed the editor on creation.
 *   Markdown syntax is parsed immediately — [text] will contain the clean result.
 * @param initialTriggerConfigs Optional list of [TriggerConfig] triggers (like `@` or `#`) to configure
 *   and parse mentions in the [initialText] on creation. Defaults to an empty list.
 */
class HyphenTextState(
    initialText: String = "",
    initialTriggerConfigs: List<TriggerConfig> = emptyList(),
    initialHint: String? = null,
) {
    /**
     * The underlying [TextFieldState] driving the Compose text field.
     *
     * Exposed for integration with [androidx.compose.foundation.text.BasicTextField] and Material3 decorators. Prefer the
     * higher-level API ([text], [selection], [toggleStyle], etc.) for all formatting
     * operations — mutating [textFieldState] directly bypasses span tracking and undo history.
     */
    val textFieldState = TextFieldState()

    private var _lastRawTextRef: CharSequence? = null
    private var _cachedNormalizedText: String = ""

    /** The current plain text content of the editor, with all Markdown syntax stripped. */
    val text: String
        get() {
            val currentSeq = textFieldState.text
            if (currentSeq === _lastRawTextRef) {
                return _cachedNormalizedText
            }
            val rawStr = currentSeq.toString()
            val normalized = if (rawStr.indexOf('\u00A0') != -1) {
                rawStr.replace('\u00A0', ' ')
            } else {
                rawStr
            }
            _lastRawTextRef = currentSeq
            _cachedNormalizedText = normalized
            return normalized
        }

    /** The current cursor position or selected range within [text]. */
    val selection: TextRange get() = textFieldState.selection

    internal val _spans = mutableStateListOf<MarkupStyleRange>()

    /**
     * The active list of [MarkupStyleRange] entries describing all inline and block
     * formatting applied to [text]. Observed as Compose snapshot state — any composable
     * reading this list will recompose when spans change.
     */
    val spans: List<MarkupStyleRange> get() = _spans

    /**
     * Transient formatting intent for the next typed character(s).
     *
     * When the cursor is collapsed (no selection) and the user toggles a style, that intent
     * is stored here rather than creating a zero-length span. The override is applied to the
     * next inserted characters and then cleared. A `true` value means the style will be
     * applied; `false` means it will be suppressed even if the cursor sits inside an existing
     * span of that style.
     */
    var pendingOverrides by mutableStateOf(mapOf<MarkupStyle, Boolean>())
        private set

    /** `true` if there is at least one state in the undo stack. */
    val canUndo: Boolean get() = historyManager.canUndo

    /** `true` if there is at least one state in the redo stack. */
    val canRedo: Boolean get() = historyManager.canRedo

    private val historyManager = HistoryManager()
    private val selectionManager = SelectionManager()
    private var isUndoingOrRedoing = false
    private var lastCursorPosition = 0
    private var _cachedMarkdown: String? = null
    private var _cachedText: String? = null
    var spansVersion by mutableIntStateOf(0)
        internal set
    var searchHighlights by mutableStateOf<List<TextRange>>(emptyList())
        private set
    var activeSearchIndex by mutableIntStateOf(-1)
        private set
    data class HyphenJumpRequest(
        val offset: Int,
        val nonce: Long,
        val showUnfocusedCursor: Boolean
    )

    var jumpRequest by mutableStateOf<HyphenJumpRequest?>(null)
        private set
    internal var showUnfocusedCursor by mutableStateOf(false)
        private set
    private var unfocusedCursorExpectedText: String? = null
    private var nextJumpNonce = 0L
    internal var editorOverlay: Any? = null

    internal fun isUnfocusedCursorActive(): Boolean {
        // 매 드로우/커서 점멸마다 전체 문자열을 새로 할당하지 않도록 캐시된 text 프로퍼티를 재사용
        return showUnfocusedCursor && !isFocused && unfocusedCursorExpectedText == text
    }
    private var _cachedClassifiedSpans: com.denser.hyphen.ui.internal.HyphenOffsetMapper.ClassifiedSpans? = null
    private var _cachedClassifiedVersion: Int = -1
    private var _cachedClassifiedIndent: Int = -1
    private var _cachedClassifiedSourceText: String? = null

    /**
     * Holds the active raw Markdown string when the editor is in raw mode.
     * When non-null, [toMarkdown] returns this value directly without re-serializing.
     */
    var currentRawMarkdown by mutableStateOf<String?>(null)

    /**
     * Holds the initial raw Markdown string when entering raw mode,
     * used to detect if edits were made before returning to rich mode.
     */
    var rawInitialMarkdown by mutableStateOf<String?>(null)

    /**
     * `true` while [setMarkdownAsync] is parsing and loading markdown in the background.
     */
    var isLoading by mutableStateOf(false)

    /**
     * The link span currently being edited in a dialog.
     */
    var activeLinkForEditing by mutableStateOf<MarkupStyleRange?>(null)

    /**
     * The table span currently being edited in a dialog.
     */
    var activeTableForEditing by mutableStateOf<MarkupStyleRange?>(null)

    /**
     * The code block span currently being edited in a dialog.
     */
    var activeCodeBlockForEditing by mutableStateOf<MarkupStyleRange?>(null)

    /**
     * The image span currently being edited in a dialog.
     */
    var activeImageForEditing by mutableStateOf<MarkupStyleRange?>(null)

    private var _hint by mutableStateOf<String?>(initialHint)

    /**
     * The placeholder hint text to display when the editor is empty.
     */
    val hint: String? get() = _hint

    /**
     * Sets the placeholder hint text displayed when the editor is empty.
     */
    fun setHint(hint: String?) {
        _hint = hint
    }



    /**
     * Controls whether the image insertion dialog is currently visible.
     */
    var showImageInsertDialog by mutableStateOf(false)

    /**
     * Configuration for triggers like @, #, etc.
     */
    var triggerConfigs by mutableStateOf<List<TriggerConfig>>(initialTriggerConfigs)

    /**
     * Current active trigger state (e.g., if user is currently typing after an '@').
     */
    var activeTrigger by mutableStateOf<TriggerState?>(null)
        private set

    /**
     * Stores dynamically calculated image heights (in dp) based on their intrinsic aspect ratios.
     * The key is the image [MarkupStyle.Image.heightKey].
     */
    val imageHeights = mutableStateMapOf<String, Float>()

    /**
     * Incremented whenever a measured block height ([imageHeights], [tableHeights], [codeBlockHeights])
     * changes, so [OutputTransformation] in [com.denser.hyphen.ui.HyphenBasicTextEditor] re-evaluates line heights.
     */
    var blockHeightsVersion by mutableIntStateOf(0)
        internal set

    internal fun updateImageHeight(key: String, heightDp: Float) {
        val prev = imageHeights[key]
        if (prev == null || kotlin.math.abs(prev - heightDp) > 0.5f) {
            imageHeights[key] = heightDp
            blockHeightsVersion++
        }
    }

    /**
     * Resolves the measured or estimated height in dp for an image based on its [MarkupStyle.Image].
     */
    fun getImageHeight(style: MarkupStyle.Image): Float {
        return imageHeights[style.heightKey] ?: when {
            style.height != null -> (style.height + 8).toFloat()
            style.width != null -> ((style.width * 0.75f) + 8f).coerceIn(40f, 600f)
            else -> 240f
        }
    }

    /**
     * Stores dynamically calculated table heights (in dp) based on their measured content.
     * The key is the [TableData].
     */
    val tableHeights = mutableStateMapOf<TableData, Float>()

    internal fun updateTableHeight(tableData: TableData, heightDp: Float) {
        val prev = tableHeights[tableData]
        if (prev == null || kotlin.math.abs(prev - heightDp) > 0.5f) {
            tableHeights[tableData] = heightDp
            blockHeightsVersion++
        }
    }

    /**
     * Resolves the measured or estimated height in dp for a table based on its [MarkupStyle.Table].
     */
    fun getTableHeight(style: MarkupStyle.Table): Float {
        return tableHeights[style.data] ?: estimateTableHeight(style.data)
    }

    /**
     * Stores dynamically calculated code block heights (in dp) based on measured content.
     */
    val codeBlockHeights = mutableStateMapOf<MarkupStyle.CodeBlock, Float>()

    internal fun updateCodeBlockHeight(style: MarkupStyle.CodeBlock, heightDp: Float) {
        val prev = codeBlockHeights[style]
        if (prev == null || kotlin.math.abs(prev - heightDp) > 0.5f) {
            codeBlockHeights[style] = heightDp
            blockHeightsVersion++
        }
    }

    /**
     * Resolves the measured or estimated height in dp for a code block based on its content.
     */
    fun getCodeBlockHeight(style: MarkupStyle.CodeBlock): Float {
        return codeBlockHeights[style] ?: estimateCodeBlockHeight(style)
    }

    private fun estimateCodeBlockHeight(style: MarkupStyle.CodeBlock): Float {
        val lineCount = style.content.lines().size.coerceAtLeast(1)
        return (lineCount * 17 + 44).coerceIn(60, 10000).toFloat()
    }

    private fun estimateTableHeight(tableData: TableData): Float {
        fun estimateCellLines(text: String): Int {
            if (text.isEmpty()) return 1
            return text.split('\n').sumOf { line ->
                maxOf(1, (line.length + 29) / 30)
            }
        }
        val headerMaxLines = tableData.headers.maxOfOrNull { estimateCellLines(it) } ?: 1
        val rowsMaxLines = tableData.rows.map { row -> row.maxOfOrNull { estimateCellLines(it) } ?: 1 }
        val totalRowUnits = headerMaxLines + rowsMaxLines.sum()
        val totalRows = tableData.rows.size + 1
        val totalHeightDp = totalRows * 32 + (totalRowUnits - totalRows) * 16 + 10
        return totalHeightDp.toFloat().coerceAtLeast(56f)
    }


    /**
     * The index of the currently selected suggestion in the autocomplete menu.
     * Custom suggestion menus should read this to highlight the active item.
     */
    var suggestionSelectedIndex by mutableStateOf(0)

    /**
     * The total number of suggestions currently available in the autocomplete menu.
     * Custom suggestion menus MUST set this value so the editor can clamp keyboard
     * navigation (Up/Down arrows) to the available range.
     */
    var suggestionCount by mutableStateOf(0)

    /**
     * Set to `true` by the editor when the user presses Enter while a trigger popup is active.
     * Custom suggestion menus should watch this property and call [completeMention] or
     * perform their own completion logic when it becomes `true`.
     */
    var suggestionSelectionRequested by mutableStateOf(false)

    internal fun updateActiveTrigger(trigger: TriggerState?) {
        activeTrigger = trigger
        suggestionSelectedIndex = 0
    }

    /**
     * Completes an active trigger by replacing the trigger text with a formatted mention span.
     *
     * @param id The unique identifier for the mentioned entity.
     * @param display The text to show in the editor.
     * @param triggerEnd Optional closing marker to append if it's not already present in [display].
     * @param trigger The specific [TriggerState] to complete. If null, falls back to [activeTrigger].
     */
    fun completeMention(id: String, display: String, triggerEnd: String? = null, trigger: TriggerState? = null) {
        val active = trigger ?: activeTrigger ?: return
        val scheme = active.config.scheme
        val start = active.startIndex
        val end = (active.startIndex + active.config.trigger.length + active.query.length).coerceAtMost(text.length)

        val prefix = active.config.trigger
        val endMarker = triggerEnd ?: active.config.endTrigger ?: ""

        var finalDisplay = if (!display.startsWith(prefix)) "$prefix$display" else display

        if (endMarker.isNotEmpty() && !finalDisplay.endsWith(endMarker)) {
            finalDisplay = "$finalDisplay$endMarker"
        }

        val trailingSpace = if (active.config.addSpaceOnCompletion) {
            val isAtLineEnd = end == text.length || (end < text.length && text[end] == '\n')
            if (isAtLineEnd) "\u00A0" else " "
        } else ""
        val actualDisplay = "$finalDisplay$trailingSpace"

        saveSnapshot(force = true)

        textFieldState.edit {
            replace(start, end, actualDisplay)
            selection = TextRange(start + actualDisplay.length)
        }

        val lengthDiff = actualDisplay.length - (end - start)
        val shiftedSpans = SpanManager.shiftSpans(_spans, start, lengthDiff)

        val newMentionStyle = MarkupStyle.Mention(id, finalDisplay, scheme)
        val newSpan = MarkupStyleRange(newMentionStyle, start, start + finalDisplay.length)

        val updated = shiftedSpans.toMutableList()
        updated.removeAll {
            it.style is MarkupStyle.Mention && it.style.id.isEmpty() &&
                    (it.start == start || it.start == start + lengthDiff)
        }
        updated.add(newSpan)

        replaceSpans(SpanManager.consolidateSpans(updated))

        updateActiveTrigger(null)

        textFieldState.edit {
            selection = TextRange(start + actualDisplay.length)
        }
    }

    /**
     * Clears the currently active trigger state, dismissing any suggestions or popups.
     */
    fun dismissActiveTrigger() {
        updateActiveTrigger(null)
    }

    /**
     * Removes the currently active trigger text (e.g. "/query"), shifts spans accordingly,
     * places the cursor at the trigger start index, and clears the active trigger state.
     */
    fun consumeActiveTrigger(trigger: TriggerState? = null) {
        val active = trigger ?: activeTrigger ?: return
        val start = active.startIndex.coerceIn(0, text.length)
        val end = (active.startIndex + active.config.trigger.length + active.query.length)
            .coerceIn(start, text.length)
        val removedLength = end - start

        val baseSpans = _spans.filterNot {
            it.style is MarkupStyle.Mention && it.style.id.isEmpty()
        }

        if (removedLength > 0) {
            saveSnapshot(force = true)
            textFieldState.edit {
                replace(start, end, "")
                selection = TextRange(start)
            }
            val shiftedSpans = SpanManager.shiftSpans(baseSpans, start, -removedLength)
            updateSpansWithRefreshedBlocks(SpanManager.consolidateSpans(shiftedSpans))
        } else {
            replaceSpans(SpanManager.consolidateSpans(baseSpans))
            // 제거할 텍스트가 없을 때만 커서 위치를 별도로 설정하여 중복 edit 트랜잭션 방지
            textFieldState.edit {
                selection = TextRange(start.coerceIn(0, length))
            }
        }

        selectionManager.clear()
        updateActiveTrigger(null)
    }

    /**
     * Programmatically activates a trigger at the current cursor position.
     * 
     * @param config The [TriggerConfig] to activate.
     * @param query The initial query string.
     */
    fun activateTrigger(config: TriggerConfig, query: String = "") {
        val cursor = selection.start
        updateActiveTrigger(TriggerState(config, cursor, query))
    }

    /**
     * Programmatically inserts text at the current cursor position, shifting spans and
     * triggering markdown processing / active triggers as if the text was typed by the user.
     *
     * @param value The text to insert.
     */
    fun insertText(value: String) {
        saveSnapshot(force = true)
        val (selStart, selEnd) = resolvedSelection()

        textFieldState.edit {
            replace(selStart, selEnd, value)
            this.selection = TextRange(selStart + value.length)

            processInput(this)
        }
    }

    /**
     * Programmatically inserts a formatted mention at the current cursor position.
     *
     * @param display The text to display in the editor (e.g. "@John Doe").
     * @param scheme The mention scheme (e.g. "user").
     * @param id The unique identifier for the mention (e.g. "123").
     */
    fun insertMention(display: String, scheme: String, id: String) {
        saveSnapshot(force = true)
        val (selStart, selEnd) = resolvedSelection()

        textFieldState.edit {
            replace(selStart, selEnd, display)
            this.selection = TextRange(selStart + display.length)
        }

        val lengthDiff = display.length - (selEnd - selStart)
        val shiftedSpans = SpanManager.shiftSpans(_spans, selStart, lengthDiff)
        val newMentionSpan = MarkupStyleRange(
            style = MarkupStyle.Mention(id = id, display = display, scheme = scheme),
            start = selStart,
            end = selStart + display.length
        )

        updateSpansWithRefreshedBlocks(shiftedSpans + newMentionSpan)
        selectionManager.clear()
    }

    fun setSearchHighlights(
        ranges: List<TextRange>,
        activeIndex: Int = if (ranges.isNotEmpty()) 0 else -1
    ) {
        searchHighlights = ranges
        activeSearchIndex = if (ranges.isEmpty()) -1 else activeIndex.coerceIn(0, ranges.lastIndex)
    }

    fun clearSearchHighlights() {
        searchHighlights = emptyList()
        activeSearchIndex = -1
    }

    /**
     * Selects [start]..[end] for an active search match without requesting focus or marking
     * [hasUserCursorInteraction], allowing toolbar styles to operate on the matched keyword
     * without overwriting the saved cursor position on search navigation alone.
     */
    fun selectSearchMatch(start: Int, end: Int) {
        val len = textFieldState.text.length
        val safeStart = start.coerceIn(0, len)
        val safeEnd = end.coerceIn(safeStart, len)
        textFieldState.edit {
            selection = TextRange(safeStart, safeEnd)
        }
        selectionManager.clear()
        clearUnfocusedCursor()
    }

    /**
     * Returns the current cursor character offset within [text].
     */
    fun getCursorOffset(): Int {
        return textFieldState.selection.start.coerceIn(0, textFieldState.text.length)
    }

    /**
     * Returns the 0-based line index of the current cursor position within [text].
     */
    fun getCursorLine(): Int {
        val text = textFieldState.text
        val cursor = getCursorOffset()
        var line = 0
        for (i in 0 until cursor) {
            if (text[i] == '\n') line++
        }
        return line
    }

    /**
     * Returns the starting character offset of the specified 0-based [line] within [text].
     */
    fun getOffsetForLine(line: Int): Int {
        if (line <= 0) return 0
        val text = textFieldState.text
        var currentLine = 0
        for (i in 0 until text.length) {
            if (text[i] == '\n') {
                currentLine++
                if (currentLine == line) {
                    return i + 1
                }
            }
        }
        // Clamp out-of-range lines to the start of the last line.
        for (i in text.length - 1 downTo 0) {
            if (text[i] == '\n') {
                return i + 1
            }
        }
        return 0
    }

    /**
     * Moves the cursor to [offset] and requests the editor to scroll that position into view.
     */
    fun scrollToOffset(offset: Int) {
        requestJumpToOffset(offset, showCursorWithoutFocus = false)
    }

    /**
     * Moves the cursor to [offset], scrolls that position into view, and shows the cursor
     * indicator even when unfocused without requesting focus or raising the soft keyboard.
     */
    fun scrollToOffsetWithoutKeyboard(offset: Int) {
        requestJumpToOffset(offset, showCursorWithoutFocus = true)
    }

    /**
     * Moves the cursor to the start of 0-based [line], scrolls it into view, and shows the
     * cursor indicator even when unfocused without requesting focus or raising the soft keyboard.
     */
    fun scrollToLineWithoutKeyboard(line: Int) {
        scrollToOffsetWithoutKeyboard(getOffsetForLine(line))
    }

    /**
     * Clears the unfocused cursor indicator if currently shown.
     */
    fun clearUnfocusedCursor() {
        showUnfocusedCursor = false
        unfocusedCursorExpectedText = null
    }

    private fun requestJumpToOffset(offset: Int, showCursorWithoutFocus: Boolean) {
        val rawMarkdown = currentRawMarkdown
        if (rawMarkdown != null) {
            // Raw 마크다운 모드에서는 raw 문자열 길이를 기준으로 오프셋을 보정하고 Rich textFieldState는 건드리지 않음
            val safeRawOffset = offset.coerceIn(0, rawMarkdown.length)
            if (!showCursorWithoutFocus) {
                hasUserCursorInteraction = true
            }
            showUnfocusedCursor = false
            unfocusedCursorExpectedText = null
            nextJumpNonce += 1L
            jumpRequest = HyphenJumpRequest(
                offset = safeRawOffset,
                nonce = nextJumpNonce,
                showUnfocusedCursor = false
            )
            return
        }

        // 캐시된 text 프로퍼티를 재사용하여 불필요한 toString() 할당 방지
        val currentText = text
        val safeOffset = offset.coerceIn(0, currentText.length)
        textFieldState.edit {
            selection = TextRange(safeOffset)
        }
        if (!showCursorWithoutFocus) {
            hasUserCursorInteraction = true
        }
        val shouldShow = showCursorWithoutFocus && !isFocused
        showUnfocusedCursor = shouldShow
        unfocusedCursorExpectedText = if (shouldShow) currentText else null
        nextJumpNonce += 1L
        jumpRequest = HyphenJumpRequest(
            offset = safeOffset,
            nonce = nextJumpNonce,
            showUnfocusedCursor = shouldShow
        )
    }

    // 치환 블록(이미지/테이블/코드블록/구분선) 및 Passthrough 스팬의 내부 플레이스홀더가 깨지지 않도록 치환 대상에서 제외
    private fun overlapsProtectedSpan(
        start: Int,
        end: Int,
        spans: List<MarkupStyleRange> = _spans
    ): Boolean {
        return spans.any { span ->
            val isProtected = span.style is MarkupStyle.Image ||
                span.style is MarkupStyle.Table ||
                span.style is MarkupStyle.CodeBlock ||
                span.style is MarkupStyle.HorizontalRule ||
                span.style is MarkupStyle.Passthrough
            isProtected && start < span.end && span.start < end
        }
    }

    /**
     * Replaces the given [start]..[end] range in [text] with [replacement], preserving spans and undo history.
     */
    fun replaceRange(start: Int, end: Int, replacement: String) {
        val len = textFieldState.text.length
        val safeStart = start.coerceIn(0, len)
        val safeEnd = end.coerceIn(safeStart, len)
        if (overlapsProtectedSpan(safeStart, safeEnd)) return
        saveSnapshot(force = true)

        textFieldState.edit {
            replace(safeStart, safeEnd, replacement)
            this.selection = TextRange(safeStart + replacement.length)
        }

        val lengthDiff = replacement.length - (safeEnd - safeStart)
        val shiftedSpans = SpanManager.shiftSpans(_spans, safeStart, lengthDiff)
        updateSpansWithRefreshedBlocks(shiftedSpans)
        selectionManager.clear()
    }

    /**
     * Replaces all given [ranges] with [replacement] in a single undoable operation.
     */
    fun replaceAll(ranges: List<TextRange>, replacement: String) {
        if (ranges.isEmpty()) return
        val textLen = textFieldState.text.length
        // 치환 블록 및 Passthrough 구간과 겹치는 범위는 건너뛰어 블록 데이터 정합성 유지
        val validRanges = ranges.filterNot { range ->
            val safeStart = range.start.coerceIn(0, textLen)
            val safeEnd = range.end.coerceIn(safeStart, textLen)
            overlapsProtectedSpan(safeStart, safeEnd)
        }
        if (validRanges.isEmpty()) return
        val sortedDesc = validRanges.sortedByDescending { it.start }
        saveSnapshot(force = true)

        var updatedSpans = _spans.toList()
        textFieldState.edit {
            for (range in sortedDesc) {
                val len = this.length
                val safeStart = range.start.coerceIn(0, len)
                val safeEnd = range.end.coerceIn(safeStart, len)
                replace(safeStart, safeEnd, replacement)
                val lengthDiff = replacement.length - (safeEnd - safeStart)
                updatedSpans = SpanManager.shiftSpans(updatedSpans, safeStart, lengthDiff)
            }
            val lastReplaced = sortedDesc.lastOrNull()
            if (lastReplaced != null) {
                val cursor = (lastReplaced.start + replacement.length).coerceIn(0, this.length)
                this.selection = TextRange(cursor)
            }
        }

        updateSpansWithRefreshedBlocks(updatedSpans)
        selectionManager.clear()
    }

    private fun updateSpansWithRefreshedBlocks(
        spans: List<MarkupStyleRange>,
        textSeq: CharSequence = textFieldState.text
    ) {
        val inlinesOnly = spans.filterNot { BlockStyleManager.isBlockStyle(it.style) }
        val opaqueSpans = inlinesOnly.filter {
            it.style is MarkupStyle.CodeBlock ||
                    it.style is MarkupStyle.Table ||
                    it.style is MarkupStyle.HorizontalRule ||
                    it.style is MarkupStyle.Image
        }
        val blockSpans = BlockStyleManager.parseBlockSpans(textSeq, opaqueSpans)
        val validBlockSpans = blockSpans.filterNot { blockSpan ->
            opaqueSpans.any { opaque -> blockSpan.start < opaque.end && opaque.start < blockSpan.end }
        }
        replaceSpans(SpanManager.consolidateSpans(inlinesOnly + validBlockSpans))
    }

    /**
     * Whether the user has explicitly focused the editor or triggered a user-initiated
     * cursor movement since initialization or the last [setMarkdownAsync] load.
     */
    var hasUserCursorInteraction: Boolean = false
        private set

    /**
     * Whether the text field currently has input focus.
     *
     * Kept in sync by [com.denser.hyphen.ui.HyphenBasicTextEditor] via `onFocusChanged`. Used by [SelectionManager]
     * to decide whether to fall back to the last valid selection when a toolbar button is
     * tapped — tapping a button causes the field to lose focus before the click is processed,
     * which would otherwise collapse the selection to zero.
     */
    var isFocused: Boolean
        get() = selectionManager.isFocused
        set(value) {
            selectionManager.isFocused = value
            if (value) {
                hasUserCursorInteraction = true
                clearUnfocusedCursor()
            }
        }

    val focusRequester = FocusRequester()

    internal var homeEndHandledOnKeyDown: Boolean = false

    /**
     * Requests focus on the editor input area.
     */
    fun requestFocus() {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    init {
        val markdownResult = MarkdownProcessor.process(initialText, 0, triggerConfigs)
        if (markdownResult != null) {
            _spans.addAll(SpanManager.consolidateSpans(markdownResult.newSpans))
            textFieldState.edit {
                replace(0, length, markdownResult.cleanText)
            }
        } else {
            textFieldState.setTextAndPlaceCursorAtEnd(initialText)
        }
    }

    // -------------------------------------------------------------------------
    // Selection
    // -------------------------------------------------------------------------

    /**
     * Notifies the state that the text field's selection has changed.
     *
     * [com.denser.hyphen.ui.HyphenBasicTextEditor] calls this automatically via a `LaunchedEffect`. Non-collapsed
     * selections are remembered so that toolbar operations (which cause the field to lose
     * focus) still act on the correct range. Collapsed cursor movements clear the remembered
     * selection so stale ranges do not persist across unrelated actions.
     *
     * @param newSelection The latest selection reported by the text field.
     */
    fun updateSelection(newSelection: TextRange) {
        selectionManager.onSelectionChanged(newSelection)

        val trigger = activeTrigger
        if (trigger != null && isFocused) {
            val cursor = newSelection.start
            val maxQueryLength = trigger.config.trigger.length + trigger.query.length + 1
            if (cursor < trigger.startIndex || cursor > trigger.startIndex + maxQueryLength) {
                updateActiveTrigger(null)
            }
        }

        if (newSelection.collapsed) {
            val cursor = newSelection.start
            val mention = _spans.find { it.style is MarkupStyle.Mention && it.style.id.isNotEmpty() && cursor > it.start && cursor < it.end }
            if (mention != null) {
                val snapTarget = if (lastCursorPosition >= mention.end) {
                    mention.start
                } else if (lastCursorPosition <= mention.start) {
                    mention.end
                } else {
                    if (cursor - mention.start < mention.end - cursor) mention.start else mention.end
                }

                var clampedTarget = snapTarget
                textFieldState.edit {
                    clampedTarget = snapTarget.coerceIn(0, length)
                    selection = TextRange(clampedTarget)
                }
                lastCursorPosition = clampedTarget
                return
            }
        } else {
            val selMin = minOf(newSelection.start, newSelection.end)
            val selMax = maxOf(newSelection.start, newSelection.end)

            var expandedMin = selMin
            var expandedMax = selMax

            _spans.filter { it.style is MarkupStyle.Mention && it.style.id.isNotEmpty() }.forEach { mention ->
                if (expandedMin > mention.start && expandedMin < mention.end) {
                    expandedMin = mention.start
                }
                if (expandedMax > mention.start && expandedMax < mention.end) {
                    expandedMax = mention.end
                }
            }

            if (expandedMin != selMin || expandedMax != selMax) {
                val finalSel = if (newSelection.start <= newSelection.end) {
                    TextRange(expandedMin, expandedMax)
                } else {
                    TextRange(expandedMax, expandedMin)
                }
                textFieldState.edit {
                    selection = TextRange(finalSel.start.coerceIn(0, length), finalSel.end.coerceIn(0, length))
                }
                return
            }
        }

        lastCursorPosition = newSelection.start
    }

    private fun resolvedSelection(): Pair<Int, Int> =
        selectionManager.resolve(selection, text.length)

    // -------------------------------------------------------------------------
    // Input processing
    // -------------------------------------------------------------------------

    /**
     * Processes a raw text change from the input pipeline and keeps spans, cursor position,
     * and undo history consistent.
     *
     * Called from the `inputTransformation` of [com.denser.hyphen.ui.HyphenBasicTextEditor] on every keystroke,
     * paste, or programmatic edit. Responsibilities:
     * - Detects completed Markdown syntax and converts it to spans via [MarkdownProcessor].
     * - Shifts existing spans to account for insertions and deletions.
     * - Applies or suppresses styles for newly inserted characters based on [pendingOverrides].
     * - Saves undo snapshots at word boundaries, after pastes, and after Markdown conversions.
     *
     * Direct callers outside of the editor input pipeline do not normally need to invoke this.
     *
     * @param buffer The mutable buffer provided by the input transformation, representing
     *   the text state after the user's latest edit.
     */
    @OptIn(ExperimentalFoundationApi::class)
    fun processInput(buffer: TextFieldBuffer) {
        if (isUndoingOrRedoing) return

        val previousText = textFieldState.text.toString()
        var newText = buffer.asCharSequence().toString()

        var rawLengthDifference = newText.length - previousText.length
        var cursorPosition = buffer.selection.start
        var changeOrigin = SpanManager.resolveChangeOrigin(
            cursorPosition,
            rawLengthDifference,
            previousText.length
        )

        var cleanedText = newText


        val mentionSpans = _spans.filter { it.style is MarkupStyle.Mention && it.style.id.isNotEmpty() }
        if (mentionSpans.isNotEmpty() && previousText != newText) {
            val editStart = changeOrigin
            val editEnd = changeOrigin + maxOf(0, -rawLengthDifference)

            val modifiedMention = mentionSpans.find { mention ->
                val display = (mention.style as MarkupStyle.Mention).display

                if (editStart <= mention.start && editEnd >= mention.end) {
                    return@find false
                }

                when {
                    editStart >= mention.end -> {
                        val actual = if (mention.end <= newText.length) newText.substring(mention.start, mention.end) else ""
                        actual != display
                    }

                    editEnd <= mention.start -> {
                        val newStart = mention.start + rawLengthDifference
                        val newEnd = mention.end + rawLengthDifference
                        val actual = if (newStart >= 0 && newEnd <= newText.length) newText.substring(newStart, newEnd) else ""
                        actual != display
                    }

                    else -> true
                }
            }
            if (modifiedMention != null) {
                val effectiveStart = minOf(editStart, modifiedMention.start)
                val effectiveEnd = maxOf(editEnd, modifiedMention.end)
                buffer.revertAllChanges()
                buffer.replace(effectiveStart, effectiveEnd, "")
                buffer.selection = TextRange(effectiveStart)

                newText = buffer.asCharSequence().toString()
                rawLengthDifference = newText.length - previousText.length
                cursorPosition = buffer.selection.start
                changeOrigin = SpanManager.resolveChangeOrigin(
                    cursorPosition,
                    rawLengthDifference,
                    previousText.length
                )
            }
        }

        if (previousText == newText) {
            if (selection != buffer.selection && isFocused) {
                clearPendingOverrides()
            }
            return
        }

        val isNewlineInsertion = if (rawLengthDifference > 0) {
            val start = (buffer.selection.start - rawLengthDifference).coerceAtLeast(0)
            buffer.asCharSequence().substring(start, buffer.selection.start).contains('\n')
        } else false

        val isPasting = (rawLengthDifference > 1 || rawLengthDifference < -1) && !isNewlineInsertion
        val isWordBoundary = if (cursorPosition > 0 && cursorPosition <= newText.length) {
            val charBeforeCursor = newText[cursorPosition - 1]
            charBeforeCursor.isWhitespace() || charBeforeCursor == '\u00A0' || charBeforeCursor == '\n'
        } else false

        saveSnapshot(force = !canUndo || isPasting || isWordBoundary)

        val deletedNewlines = if (rawLengthDifference == -1) {
            // Single char deletion: check if the deleted char was '\n'
            val deletedCharIndex = changeOrigin
            deletedCharIndex < previousText.length && previousText[deletedCharIndex] == '\n'
        } else if (rawLengthDifference < -1) {
            // Multi-char deletion: scan only the deleted range
            val deleteStart = changeOrigin
            val deleteEnd = (changeOrigin - rawLengthDifference).coerceAtMost(previousText.length)
            (deleteStart until deleteEnd).any { previousText[it] == '\n' }
        } else {
            false
        }

        updateActiveTrigger(buffer, changeOrigin, rawLengthDifference)

        var safeSpans = _spans.toList()
        if (rawLengthDifference < 0) {
            val deleteEnd = changeOrigin - rawLengthDifference
            safeSpans = safeSpans.filterNot { span ->
                span.start >= changeOrigin && span.end <= deleteEnd
            }
        }

        val customColors = (pendingOverrides.keys.filterIsInstance<MarkupStyle.CustomColor>() + _spans.map { it.style }
            .filterIsInstance<MarkupStyle.CustomColor>()).distinct()
        val availableInlineStyles = (StyleSets.allInline + customColors).distinct()

        if (isNewlineInsertion) {
            val prevCursor = (buffer.selection.start - rawLengthDifference).coerceAtLeast(0)
            val stylesAtPrevCursor = availableInlineStyles.filter { style ->
                style !in StyleSets.allHeadings &&
                    pendingOverrides[style] != false &&
                    (pendingOverrides[style] == true || _spans.any { it.style == style && prevCursor > it.start && prevCursor <= it.end })
            }
            val newOverrides = pendingOverrides.filterKeys { it !in StyleSets.allHeadings }.toMutableMap()
            stylesAtPrevCursor.forEach { style ->
                newOverrides[style] = true
            }
            pendingOverrides = newOverrides
        }

        val activeInlineStyles = availableInlineStyles.filter { style ->
            val hasStyleAtCursor = when {
                pendingOverrides.containsKey(style) -> pendingOverrides[style] == true

                style is MarkupStyle.CustomColor && pendingOverrides.any { it.key is MarkupStyle.CustomColor && it.value } -> false

                else -> {
                    if (changeOrigin <= 0) false
                    else _spans.any { it.style == style && changeOrigin > it.start && changeOrigin <= it.end }
                }
            }
            hasStyleAtCursor && (style !in StyleSets.allHeadings || pendingOverrides[style] == true)
        }

        val editStartIdx = minOf(changeOrigin, cursorPosition).coerceIn(0, newText.length)
        val editEndIdx = maxOf(changeOrigin, cursorPosition).coerceIn(editStartIdx, newText.length)
        val lastNl = if (editStartIdx <= 0) -1 else newText.lastIndexOf('\n', editStartIdx - 1)
        val lineStart = if (lastNl == -1) 0 else lastNl + 1
        val linePrefixToCursor = newText.subSequence(lineStart, cursorPosition.coerceIn(lineStart, newText.length))

        val isPotentialCodeClosing = linePrefixToCursor.endsWith("```") ||
                linePrefixToCursor.endsWith("~~~") ||
                (isPasting && newText.subSequence(editStartIdx, editEndIdx).let { it.contains("```") || it.contains("~~~") })

        val parseRange: IntRange? = if (isPotentialCodeClosing) {
            null
        } else {
            val isPotentialClosing = isPasting ||
                    linePrefixToCursor.endsWith("**") ||
                    linePrefixToCursor.endsWith("--") ||
                    linePrefixToCursor.endsWith("~~") ||
                    linePrefixToCursor.endsWith("==") ||
                    linePrefixToCursor.endsWith("__") ||
                    linePrefixToCursor.endsWith("*") ||
                    linePrefixToCursor.endsWith("_") ||
                    linePrefixToCursor.endsWith("~") ||
                    linePrefixToCursor.endsWith("^") ||
                    linePrefixToCursor.endsWith("`") ||
                    linePrefixToCursor.endsWith(")") ||
                    linePrefixToCursor.endsWith("|")

            if (isPotentialClosing) {
                var pStart = findParagraphStart(newText, editStartIdx)
                var pEnd = findParagraphEnd(newText, editEndIdx)
                val shiftedOpaqueSpans = SpanManager.shiftSpans(safeSpans, changeOrigin, rawLengthDifference).filter {
                    it.style is MarkupStyle.CodeBlock ||
                            it.style is MarkupStyle.Table ||
                            it.style is MarkupStyle.HorizontalRule
                }
                for (opaque in shiftedOpaqueSpans) {
                    if (opaque.end <= editStartIdx) {
                        val afterOpaque = if (opaque.end < newText.length && newText[opaque.end] == '\n') {
                            opaque.end + 1
                        } else {
                            opaque.end
                        }
                        pStart = maxOf(pStart, afterOpaque)
                    } else if (opaque.start >= editEndIdx) {
                        val beforeOpaque = if (opaque.start > 0 && newText[opaque.start - 1] == '\n') {
                            opaque.start - 1
                        } else {
                            opaque.start
                        }
                        pEnd = minOf(pEnd, beforeOpaque)
                    } else if (pStart < opaque.end && opaque.start < pEnd) {
                        pStart = minOf(pStart, opaque.start)
                        pEnd = maxOf(pEnd, opaque.end)
                    }
                }
                pStart until maxOf(pStart, pEnd)
            } else {
                val lineEnd = newText.indexOf('\n', cursorPosition)
                    .let { if (it == -1) newText.length else it }
                val safeLineEnd = maxOf(lineStart, lineEnd)
                lineStart until safeLineEnd
            }
        }

        val markdownResult = MarkdownProcessor.process(newText, cursorPosition, triggerConfigs, parseRange, existingSpans = safeSpans)
        var updatedSpans: List<MarkupStyleRange>

        if (markdownResult != null && markdownResult.cleanText != newText) {
            val baseSpansForMerge: List<MarkupStyleRange> = safeSpans

            val cleanLengthDifference = markdownResult.cleanText.length - previousText.length

            val firstDiff = newText.indices.firstOrNull { i ->
                i >= markdownResult.cleanText.length || newText[i] != markdownResult.cleanText[i]
            } ?: changeOrigin
            val markdownChangeStart = minOf(changeOrigin, firstDiff)
            var baseSpans = SpanManager.shiftSpans(baseSpansForMerge, markdownChangeStart, cleanLengthDifference)

            if (cleanLengthDifference > 0) {
                val insertEnd = markdownChangeStart + cleanLengthDifference
                baseSpans = SpanManager.applyTypingOverrides(
                    baseSpans,
                    activeInlineStyles,
                    markdownChangeStart,
                    insertEnd
                )
            }

            val inlineBaseSpans = baseSpans.filterNot { BlockStyleManager.isBlockStyle(it.style) }

            val completedMentions = inlineBaseSpans.filter { it.style is MarkupStyle.Mention && it.style.id.isNotEmpty() }

            val filteredNewSpans = markdownResult.newSpans.filterNot { parsedSpan ->
                parsedSpan.style is MarkupStyle.Mention && completedMentions.any { completed ->
                    parsedSpan.start < completed.end && completed.start < parsedSpan.end
                }
            }

            var finalSpans: List<MarkupStyleRange>
            activeTrigger?.takeIf { it.config.isMention }?.let { trigger ->
                val cleanLengthDifference = markdownResult.cleanText.length - newText.length
                val shiftedStart = if (trigger.startIndex >= changeOrigin) {
                    trigger.startIndex + cleanLengthDifference
                } else trigger.startIndex

                val safeStart = shiftedStart.coerceIn(0, markdownResult.cleanText.length)
                val safeEnd = markdownResult.newCursorPosition.coerceIn(safeStart, markdownResult.cleanText.length)

                val cleanedBaseSpans = inlineBaseSpans.filterNot { it.style is MarkupStyle.Mention && it.style.id.isEmpty() }

                val triggerSpan = MarkupStyleRange(
                    style = MarkupStyle.Mention(
                        display = markdownResult.cleanText.substring(safeStart, safeEnd),
                        scheme = trigger.config.scheme,
                        id = ""
                    ),
                    start = safeStart,
                    end = safeEnd
                )

                finalSpans = SpanManager.mergeSpans(cleanedBaseSpans, filteredNewSpans + triggerSpan).distinct()
            } ?: run {
                val cleanedBaseSpans = inlineBaseSpans.filterNot { it.style is MarkupStyle.Mention && it.style.id.isEmpty() }
                finalSpans = SpanManager.mergeSpans(cleanedBaseSpans, filteredNewSpans)
            }

            activeTrigger?.let { trigger ->
                if (markdownResult.newSpans.any { it.style is MarkupStyle.Mention && it.start == trigger.startIndex }) {
                    activeTrigger = null
                }
            }

            updatedSpans = finalSpans

            buffer.replace(0, buffer.length, markdownResult.cleanText)
            buffer.selection =
                TextRange(markdownResult.newCursorPosition.coerceIn(0, buffer.length))

            val stylesJustClosed = markdownResult.explicitlyClosedStyles

            if (stylesJustClosed.isNotEmpty()) {
                pendingOverrides = pendingOverrides.toMutableMap().apply {
                    stylesJustClosed.forEach { put(it, false) }
                }
            }

            saveSnapshot()
        } else {
            var shifted = SpanManager.shiftSpans(safeSpans, changeOrigin, rawLengthDifference)
            shifted = shifted.filterNot { BlockStyleManager.isBlockStyle(it.style) }

            if (rawLengthDifference > 0) {
                val insertEnd = changeOrigin + rawLengthDifference
                val stylesToApply = if (isNewlineInsertion) {
                    emptyList()
                } else {
                    activeInlineStyles
                }
                updatedSpans = SpanManager.applyTypingOverrides(
                    shifted,
                    stylesToApply,
                    changeOrigin,
                    insertEnd
                )
            } else {
                updatedSpans = shifted
            }

            val inlineShifted = updatedSpans.filterNot { BlockStyleManager.isBlockStyle(it.style) }

            activeTrigger?.takeIf { it.config.isMention }?.let { trigger ->
                val safeStart = trigger.startIndex.coerceIn(0, newText.length)
                val safeEnd = cursorPosition.coerceIn(safeStart, newText.length)
                val triggerSpan = MarkupStyleRange(
                    style = MarkupStyle.Mention(
                        display = newText.substring(safeStart, safeEnd),
                        scheme = trigger.config.scheme,
                        id = ""
                    ),
                    start = safeStart,
                    end = safeEnd
                )

                val cleanedShifted = inlineShifted.filterNot {
                    it.style is MarkupStyle.Mention && (it.start == trigger.startIndex || it.style.id.isEmpty())
                }
                updatedSpans = (cleanedShifted + triggerSpan).distinct()
            } ?: run {
                updatedSpans = inlineShifted.filterNot {
                    it.style is MarkupStyle.Mention && it.style.id.isEmpty()
                }
            }

            val completedMentions = updatedSpans.filter { it.style is MarkupStyle.Mention && it.style.id.isNotEmpty() }
            val specialBlockSpans = markdownResult?.newSpans?.filter { parsedSpan ->
                parsedSpan.style is MarkupStyle.CodeBlock ||
                        parsedSpan.style is MarkupStyle.Table ||
                        parsedSpan.style is MarkupStyle.HorizontalRule ||
                        (parsedSpan.style is MarkupStyle.Mention && parsedSpan.style.id.isNotEmpty() && completedMentions.none { completed ->
                            parsedSpan.start < completed.end && completed.start < parsedSpan.end
                        })
            } ?: emptyList()
            if (specialBlockSpans.isNotEmpty()) {
                updatedSpans = SpanManager.mergeSpans(updatedSpans, specialBlockSpans)
            }
        }

        val inlineFinalSpans = updatedSpans.filterNot { BlockStyleManager.isBlockStyle(it.style) }
        val opaqueSpans = inlineFinalSpans.filter {
            it.style is MarkupStyle.CodeBlock ||
                    it.style is MarkupStyle.Table ||
                    it.style is MarkupStyle.HorizontalRule ||
                    it.style is MarkupStyle.Image
        }
        val hasSubsequentOrderedList = isNewlineInsertion &&
                safeSpans.any { it.style is MarkupStyle.OrderedList && it.start >= changeOrigin }
        val useIncremental = rawLengthDifference != 0 &&
                !isPasting &&
                buffer.length - previousText.length == rawLengthDifference &&
                !hasSubsequentOrderedList &&
                (!deletedNewlines || rawLengthDifference == -1)
        val blockSpans = if (useIncremental) {
            val existingBlockSpans = safeSpans.filter { BlockStyleManager.isBlockStyle(it.style) }
            BlockStyleManager.updateBlockSpansIncrementally(
                existingBlockSpans = existingBlockSpans,
                newText = buffer.asCharSequence(),
                changeOrigin = changeOrigin,
                lengthDelta = rawLengthDifference,
                opaqueSpans = opaqueSpans
            )
        } else {
            BlockStyleManager.parseBlockSpans(buffer.asCharSequence(), opaqueSpans)
        }

        val validBlockSpans = blockSpans.filterNot { blockSpan ->
            opaqueSpans.any { opaque ->
                blockSpan.start < opaque.end && opaque.start < blockSpan.end
            }
        }

        val finalSpans = (inlineFinalSpans + validBlockSpans).mapNotNull { span ->
            val isHeading = span.style in StyleSets.allHeadings

            if (isHeading) {
                if (span.start >= span.end) return@mapNotNull null

                val bufferStr = buffer.asCharSequence()
                val safeStart = span.start.coerceIn(0, bufferStr.length)

                val lastNewline = if (safeStart <= 0) -1 else bufferStr.lastIndexOf('\n', safeStart - 1)
                val lineStart = if (lastNewline == -1) 0 else lastNewline + 1

                if (deletedNewlines && safeStart > lineStart) {
                    return@mapNotNull null
                }

                val nextNewline = bufferStr.indexOf('\n', lineStart)
                val lineEnd = if (nextNewline == -1) buffer.length else nextNewline

                if (lineStart >= lineEnd) return@mapNotNull null

                span.copy(start = lineStart, end = lineEnd)
            } else {
                span
            }
        }

        replaceSpans(SpanManager.consolidateSpans(finalSpans, buffer.asCharSequence()))
    }

    // -------------------------------------------------------------------------
    // Style operations
    // -------------------------------------------------------------------------

    /**
     * Toggles a [MarkupStyle] on the current selection, or sets a pending typing override
     * when the cursor is collapsed.
     *
     * - **Inline styles** (Bold, Italic, Underline, etc.): if the entire selection is already
     *   covered by the style, it is removed; otherwise it is added. When there is no selection,
     *   a [pendingOverrides] entry is set so the style applies to the next typed characters.
     * - **Block styles** (BulletList, OrderedList, Blockquote): the appropriate line prefix is
     *   inserted or removed via [BlockStyleManager]. Multiple selected lines are each prefixed
     *   individually.
     *
     * An undo snapshot is saved before every toggle. The remembered selection is cleared
     * after the operation so subsequent actions do not reuse a stale range.
     *
     * @param style The [MarkupStyle] to toggle.
     */
    fun toggleStyle(style: MarkupStyle) {
        saveSnapshot(force = true)

        if (BlockStyleManager.isBlockStyle(style)) {
            applyBlockStyleInternal(style)
        } else {
            applyInlineStyleInternal(style)
        }

        selectionManager.clear()
    }

    /**
     * Toggles the checked/unchecked state of checkboxes.
     * 
     * @param index If provided, toggles the checkbox on the line containing this index. 
     * If null (default), toggles all checkboxes within the current selection.
     */
    fun toggleCheckbox(index: Int? = null) {
        saveSnapshot(force = true)

        val (selStart, selEnd) = if (index != null) index to index else resolvedSelection()
        val lineStarts = mutableListOf<Int>()

        val lastNewline = if (selStart <= 0) -1 else text.lastIndexOf('\n', selStart - 1)
        var currentIdx = if (lastNewline == -1) 0 else lastNewline + 1

        while (currentIdx <= selEnd) {
            lineStarts.add(currentIdx)
            val nextNewline = text.indexOf('\n', currentIdx)
            if (nextNewline == -1 || nextNewline >= selEnd) break
            currentIdx = nextNewline + 1
        }

        var anyToggled = false
        textFieldState.edit {
            lineStarts.reversed().forEach { start ->
                val spansList = _spans.toList()
                val (toggled, _) = BlockStyleManager.toggleCheckbox(this, spansList, start, strictPrefixCheck = false)
                if (toggled) {
                    anyToggled = true
                }
            }
            if (anyToggled) {
                updateSpansWithRefreshedBlocks(_spans, asCharSequence())
            }
        }

        selectionManager.clear()
    }

    /**
     * Increases indentation of the line(s) within the current selection.
     */
    fun indent(spaces: Int = 4) {
        saveSnapshot(force = true)
        textFieldState.edit {
            BlockStyleManager.handleIndent(this@HyphenTextState, this, isShift = false, indentSpaces = spaces)
        }
        selectionManager.clear()
    }

    /**
     * Decreases indentation of the line(s) within the current selection.
     */
    fun outdent(spaces: Int = 4) {
        saveSnapshot(force = true)
        textFieldState.edit {
            BlockStyleManager.handleIndent(this@HyphenTextState, this, isShift = true, indentSpaces = spaces)
        }
        selectionManager.clear()
    }

    /**
     * Deletes the line(s) currently under the cursor or selection.
     */
    fun deleteLine() {
        saveSnapshot(force = true)
        val selStart = minOf(selection.start, selection.end)
        val selEnd = maxOf(selection.start, selection.end)

        textFieldState.edit {
            val bufferStr = asCharSequence()
            if (bufferStr.isEmpty()) return@edit

            val lastNl = if (selStart <= 0) -1 else bufferStr.lastIndexOf('\n', selStart - 1)
            val lineStart = if (lastNl == -1) 0 else lastNl + 1

            val nextNl = bufferStr.indexOf('\n', selEnd)
            val lineEnd = if (nextNl == -1) bufferStr.length else nextNl

            val isFirstLine = lineStart == 0
            val isLastLine = lineEnd == bufferStr.length

            val deleteStart = if (isLastLine && !isFirstLine) lineStart - 1 else lineStart
            val deleteEnd = if (!isLastLine) lineEnd + 1 else lineEnd

            val deleteLen = deleteEnd - deleteStart
            if (deleteLen > 0) {
                replace(deleteStart, deleteEnd, "")
                replaceSpans(SpanManager.shiftSpans(_spans, deleteStart, -deleteLen))
                selection = androidx.compose.ui.text.TextRange(deleteStart.coerceIn(0, length))
            }
        }
        selectionManager.clear()
    }

    /**
     * Removes all inline formatting from the current selection.
     *
     * - **With a selection**: every [MarkupStyleRange] overlapping the selected range is
     *   trimmed or removed. Spans extending beyond the selection boundaries are preserved
     *   outside the cleared region. An undo snapshot is saved before the operation.
     * - **Without a selection (collapsed cursor)**: all active inline styles at the cursor
     *   are suppressed via [pendingOverrides] set to `false`. No spans are mutated and no
     *   snapshot is saved.
     *
     * Block styles (list prefixes, blockquotes) are not affected.
     */
    fun clearAllStyles() {
        val (selStart, selEnd) = resolvedSelection()

        if (selStart == selEnd) {
            val allCustomColors = (_spans.map { it.style }.filterIsInstance<MarkupStyle.CustomColor>() +
                    pendingOverrides.keys.filterIsInstance<MarkupStyle.CustomColor>()).distinct()
            val allStylesToClear = (StyleSets.allInline + allCustomColors).distinct()

            val newOverrides = pendingOverrides.toMutableMap()
            // Suppress all existing pending overrides
            newOverrides.keys.forEach { style ->
                newOverrides[style] = false
            }
            // Suppress all active or known inline styles
            allStylesToClear.forEach { style ->
                if (hasStyle(style) || pendingOverrides[style] == true) {
                    newOverrides[style] = false
                }
            }

            // Also explicitly suppress any CustomColor or Link active at cursor or preceding cursor
            val prevPos = (selStart - 1).coerceAtLeast(0)
            _spans.filter {
                (it.style is MarkupStyle.Link || it.style is MarkupStyle.CustomColor) &&
                ((selStart > it.start && selStart <= it.end) || (prevPos >= it.start && prevPos <= it.end))
            }.forEach {
                newOverrides[it.style] = false
            }

            // Trim preceding span if it ended at selStart (e.g. at line start right after '\n')
            if (selStart > 0 && text.getOrNull(selStart - 1) == '\n') {
                val trimmedSpans = _spans.map { span ->
                    if (span.end == selStart && span.start < selStart - 1 && (span.style in StyleSets.allInline || span.style is MarkupStyle.CustomColor)) {
                        span.copy(end = selStart - 1)
                    } else span
                }
                replaceSpans(SpanManager.consolidateSpans(trimmedSpans))
            }

            pendingOverrides = newOverrides
            return
        }

        saveSnapshot(force = true)

        val updatedSpans = _spans.flatMap { span ->
            when {
                span.end <= selStart || span.start >= selEnd -> listOf(span)
                span.start >= selStart && span.end <= selEnd -> emptyList()
                span.start < selStart && span.end > selEnd -> listOf(
                    span.copy(end = selStart),
                    span.copy(start = selEnd),
                )

                span.start < selStart -> listOf(span.copy(end = selStart))
                else -> listOf(span.copy(start = selEnd))
            }
        }

        replaceSpans(SpanManager.consolidateSpans(updatedSpans))
        clearPendingOverrides()
        selectionManager.clear()
    }

    /**
     * Toggles a link on the current selection.
     * If the cursor is inside an existing link, it opens it for editing.
     * If there is a selection, it wraps it in a link and opens it for editing.
     */
    fun toggleLink() {
        val (selStart, selEnd) = resolvedSelection()

        val existingLink = _spans.find { it.style is MarkupStyle.Link && selStart >= it.start && selStart <= it.end }
        if (existingLink != null) {

            activeLinkForEditing = existingLink
            return
        }

        if (selStart != selEnd) {
            saveSnapshot(force = true)
            val newLinkStyle = MarkupStyle.Link("")
            val newSpan = MarkupStyleRange(newLinkStyle, selStart, selEnd)

            val updated = _spans.toMutableList()
            updated.add(newSpan)

            updateSpansWithRefreshedBlocks(updated)

            activeLinkForEditing = _spans.find { it.style == newLinkStyle && it.start == selStart } ?: newSpan
        } else {
            saveSnapshot(force = true)
            val placeholder = "link"

            textFieldState.edit { insert(selStart, placeholder) }

            val shiftedSpans = SpanManager.shiftSpans(_spans, selStart, placeholder.length)

            val newLinkStyle = MarkupStyle.Link("")
            val newSpan = MarkupStyleRange(newLinkStyle, selStart, selStart + placeholder.length)

            val updated = shiftedSpans.toMutableList()
            updated.add(newSpan)

            updateSpansWithRefreshedBlocks(updated)

            activeLinkForEditing = _spans.find { it.style == newLinkStyle && it.start == selStart } ?: newSpan
        }
    }

    fun insertLink(display: String, url: String) {
        saveSnapshot(force = true)
        val start = selection.start.coerceIn(0, textFieldState.text.length)
        textFieldState.edit {
            insert(start, display)
        }
        val shiftedSpans = SpanManager.shiftSpans(_spans, start, display.length)
        val newLinkStyle = MarkupStyle.Link(url)
        val newSpan = MarkupStyleRange(newLinkStyle, start, start + display.length)
        updateSpansWithRefreshedBlocks(shiftedSpans + newSpan)
    }

    /**
     * Updates an existing link's display text and URL.
     *
     * @param span The current link span to update.
     * @param newText The new display text for the link.
     * @param newUrl The new URL to associate with the link.
     */
    fun updateLink(span: MarkupStyleRange, newText: String, newUrl: String) {
        val index = _spans.indexOf(span)
        if (index == -1) return

        saveSnapshot(force = true)

        val currentLen = textFieldState.text.length
        val safeStart = span.start.coerceIn(0, currentLen)
        val safeEnd = span.end.coerceIn(safeStart, currentLen)
        val lengthDiff = newText.length - (safeEnd - safeStart)

        textFieldState.edit {
            replace(safeStart, safeEnd, newText)
        }

        val remainingSpans = _spans.toMutableList().apply { removeAt(index) }
        val shiftedSpans = SpanManager.shiftSpans(remainingSpans, safeStart, lengthDiff)

        val updatedSpan = MarkupStyleRange(
            style = MarkupStyle.Link(newUrl),
            start = safeStart,
            end = safeStart + newText.length
        )

        updateSpansWithRefreshedBlocks(shiftedSpans + updatedSpan)
        selectionManager.clear()
    }

    /**
     * Inserts an image with the given [url], optional [alt], and optional dimensions at the current cursor position.
     *
     * @param url The image URL or relative path (e.g. `./filename.jpg`).
     * @param alt The alternative placeholder text for accessibility and preview.
     * @param width Optional explicit width in dp.
     * @param height Optional explicit height in dp.
     */
    fun insertImage(
        url: String,
        alt: String = "",
        width: Int? = null,
        height: Int? = null,
    ) {
        saveSnapshot(force = true)

        val formattedAlt = MarkdownConstants.formatImageAltAndDimensions(alt, width, height)
        val displayText = formattedAlt.ifEmpty { " " }
        val fullText = text
        val (selStart, selEnd) = resolvedSelection()
        val insertPos = minOf(selStart, selEnd).coerceIn(0, fullText.length)
        val replaceEnd = maxOf(selStart, selEnd).coerceIn(insertPos, fullText.length)

        val leadingNewlines = if (insertPos > 0 && fullText[insertPos - 1] != '\n') "\n" else ""
        val trailingNewlines = if (replaceEnd >= fullText.length || fullText[replaceEnd] != '\n') "\n" else ""
        val fullInsertedText = "$leadingNewlines$displayText$trailingNewlines"

        val imageStart = insertPos + leadingNewlines.length
        val imageEnd = imageStart + displayText.length
        val lengthDiff = fullInsertedText.length - (replaceEnd - insertPos)

        val newSpan = MarkupStyleRange(
            style = MarkupStyle.Image(url = url, alt = alt, width = width, height = height),
            start = imageStart,
            end = imageEnd
        )
        val shiftedSpans = SpanManager.shiftSpans(_spans, insertPos, lengthDiff)

        Snapshot.withMutableSnapshot {
            textFieldState.edit {
                replace(insertPos, replaceEnd, fullInsertedText)
                selection = TextRange((imageEnd + trailingNewlines.length).coerceIn(0, length))
            }
            updateSpansWithRefreshedBlocks(shiftedSpans + newSpan)
        }
        selectionManager.clear()
    }

    /**
     * Updates an existing image's URL, alt placeholder text, and optional dimensions.
     *
     * @param span The current [MarkupStyleRange] representing the image.
     * @param newUrl The updated image URL or relative path.
     * @param newAlt The updated alternative placeholder text.
     * @param newWidth Optional updated explicit width in dp.
     * @param newHeight Optional updated explicit height in dp.
     */
    fun updateImage(
        span: MarkupStyleRange,
        newUrl: String,
        newAlt: String,
        newWidth: Int? = null,
        newHeight: Int? = null,
    ) {
        val targetSpan = _spans.find { it == span }
            ?: _spans.find { it.style is MarkupStyle.Image && (it.start == span.start || it.end == span.end) }
            ?: span

        saveSnapshot(force = true)

        val formattedAlt = MarkdownConstants.formatImageAltAndDimensions(newAlt, newWidth, newHeight)
        val newDisplayText = formattedAlt.ifEmpty { " " }
        val start = targetSpan.start.coerceIn(0, text.length)
        val end = targetSpan.end.coerceIn(start, text.length)
        val lengthDiff = newDisplayText.length - (end - start)

        val updatedSpan = MarkupStyleRange(
            style = MarkupStyle.Image(url = newUrl, alt = newAlt, width = newWidth, height = newHeight),
            start = start,
            end = start + newDisplayText.length
        )

        val otherSpans = _spans.filterNot { it == targetSpan || (it.style is MarkupStyle.Image && it.start == span.start) }
        val shiftedSpans = SpanManager.shiftSpans(otherSpans, start, lengthDiff)

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans + updatedSpan))
            textFieldState.edit {
                replace(start, end, newDisplayText)
            }
        }
        selectionManager.clear()
    }

    /**
     * Removes an image span and its associated text placeholder from the document.
     *
     * @param span The [MarkupStyleRange] of the image to remove.
     */
    fun deleteImage(span: MarkupStyleRange) {
        val targetSpan = _spans.find { it == span }
            ?: _spans.find { it.style == span.style && (it.start == span.start || it.end == span.end) }
            ?: span

        saveSnapshot(force = true)

        val fullText = text
        var start = targetSpan.start.coerceIn(0, fullText.length)
        var end = targetSpan.end.coerceIn(start, fullText.length)

        if (end < fullText.length && fullText[end] == '\n') {
            end += 1
        } else if (start > 0 && fullText[start - 1] == '\n') {
            start -= 1
        }

        val lengthDiff = -(end - start)

        val remainingSpans = _spans.filterNot { it == targetSpan || (it.style == span.style && it.start == span.start) }
        val shiftedSpans = SpanManager.shiftSpans(remainingSpans, start, lengthDiff)

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans))
            textFieldState.edit {
                replace(start, end, "")
            }
        }
        selectionManager.clear()
    }

    /**
     * Deletes the table associated with the given [span] from the editor.
     *
     * @param span The [MarkupStyleRange] of the table to remove.
     */
    fun deleteTable(span: MarkupStyleRange) {
        val targetSpan = _spans.find { it == span }
            ?: _spans.filter { it.style == span.style }.minByOrNull { kotlin.math.abs(it.start - span.start) }
            ?: _spans.find { it.style is MarkupStyle.Table && (it.start == span.start || it.end == span.end) }
            ?: _spans.filter { it.style is MarkupStyle.Table }.minByOrNull { kotlin.math.abs(it.start - span.start) }
            ?: span

        saveSnapshot(force = true)

        val fullText = text
        var start = targetSpan.start.coerceIn(0, fullText.length)
        var end = targetSpan.end.coerceIn(start, fullText.length)

        if (end < fullText.length && fullText[end] == '\n') {
            end += 1
        }
        if (start > 0 && fullText[start - 1] == '\n') {
            start -= 1
        }

        val lengthDiff = -(end - start)

        val remainingSpans = _spans.filterNot {
            it == targetSpan ||
                (it.style is MarkupStyle.Table && (it.start == targetSpan.start || it.start == span.start)) ||
                (it.start >= start && it.end <= end)
        }
        val shiftedSpans = SpanManager.shiftSpans(remainingSpans, start, lengthDiff)

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans))
            textFieldState.edit {
                replace(start, end, "")
            }
        }
        selectionManager.clear()
    }

    /**
     * Updates the table content and structure for the given [span].
     *
     * @param span The original [MarkupStyleRange] of the table.
     * @param newTable The updated [TableData].
     */
    fun updateTable(span: MarkupStyleRange, newTable: TableData) {
        val targetSpan = _spans.find { it == span }
            ?: _spans.filter { it.style == span.style }.minByOrNull { kotlin.math.abs(it.start - span.start) }
            ?: _spans.find { it.style is MarkupStyle.Table && (it.start == span.start || it.end == span.end) }
            ?: _spans.filter { it.style is MarkupStyle.Table }.minByOrNull { kotlin.math.abs(it.start - span.start) }
            ?: span

        saveSnapshot(force = true)

        val fullText = text
        val start = targetSpan.start.coerceIn(0, fullText.length)
        val end = targetSpan.end.coerceIn(start, fullText.length).let {
            if (it > start && (fullText[it - 1] == '\n' || fullText[it - 1] == '\r')) it - 1 else it
        }

        val newMarkdown = newTable.toMarkdown().trimEnd('\n', '\r')
        val lengthDiff = newMarkdown.length - (end - start)

        val newSpan = MarkupStyleRange(MarkupStyle.Table(newTable), start, start + newMarkdown.length)
        val otherSpans = _spans.filterNot {
            it == targetSpan ||
                (it.style is MarkupStyle.Table && (it.start == targetSpan.start || it.start == span.start)) ||
                (it.start >= start && it.end <= end)
        }
        val shiftedSpans = SpanManager.shiftSpans(otherSpans, start, lengthDiff)

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans + newSpan))
            textFieldState.edit {
                replace(start, end, newMarkdown)
            }
        }
        selectionManager.clear()
    }

    /**
     * Inserts a basic markdown table template at the current cursor position.
     *
     * @param rows The number of data rows. Defaults to 2.
     * @param cols The number of columns. Defaults to 2.
     */
    fun insertTable(rows: Int = 2, cols: Int = 2) {
        saveSnapshot(force = true)

        val fullText = text
        val (selStart, selEnd) = resolvedSelection()
        val insertPos = minOf(selStart, selEnd).coerceIn(0, fullText.length)
        val replaceEnd = maxOf(selStart, selEnd).coerceIn(insertPos, fullText.length)

        val leadingNewlines = when {
            insertPos == 0 -> ""
            insertPos >= 2 && fullText.substring(insertPos - 2, insertPos) == "\n\n" -> ""
            fullText[insertPos - 1] == '\n' -> "\n"
            else -> "\n\n"
        }
        val trailingNewlines = when {
            replaceEnd >= fullText.length -> "\n"
            replaceEnd <= fullText.length - 2 && fullText.substring(replaceEnd, replaceEnd + 2) == "\n\n" -> ""
            fullText[replaceEnd] == '\n' -> "\n"
            else -> "\n\n"
        }

        val headers = (1..cols).map { "" }
        val dataRows = (1..rows).map {
            (1..cols).map { "" }
        }
        val tableData = TableData(headers = headers, rows = dataRows)
        val tableMarkdown = tableData.toMarkdown().trimEnd('\n', '\r')

        val fullInsertedText = buildString {
            append(leadingNewlines)
            append(tableMarkdown)
            append(trailingNewlines)
        }

        val tableStart = insertPos + leadingNewlines.length
        val tableEnd = tableStart + tableMarkdown.length

        val newSpan = MarkupStyleRange(MarkupStyle.Table(tableData), tableStart, tableEnd)
        val shiftedSpans = SpanManager.shiftSpans(_spans, insertPos, fullInsertedText.length - (selEnd - selStart))

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans + newSpan))
            textFieldState.edit {
                replace(selStart, selEnd, fullInsertedText)
                val newCursor = (tableEnd + trailingNewlines.length).coerceIn(0, length)
                selection = androidx.compose.ui.text.TextRange(newCursor)
            }
        }
    }

    /**
     * Deletes the horizontal rule associated with the given [span] from the editor.
     *
     * @param span The [MarkupStyleRange] of the horizontal rule to remove.
     */
    fun deleteHorizontalRule(span: MarkupStyleRange) {
        val targetSpan = _spans.find { it == span }
            ?: _spans.find { it.style is MarkupStyle.HorizontalRule && (it.start == span.start || it.end == span.end) }
            ?: span

        saveSnapshot(force = true)

        val fullText = text
        var start = targetSpan.start.coerceIn(0, fullText.length)
        var end = targetSpan.end.coerceIn(start, fullText.length)

        if (end < fullText.length && fullText[end] == '\n') {
            end += 1
        }
        if (start > 0 && fullText[start - 1] == '\n') {
            start -= 1
        }

        val lengthDiff = -(end - start)

        val remainingSpans = _spans.filterNot { it == targetSpan || (it.style is MarkupStyle.HorizontalRule && it.start == span.start) }
        val shiftedSpans = SpanManager.shiftSpans(remainingSpans, start, lengthDiff)

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans))
            textFieldState.edit {
                replace(start, end, "")
            }
        }
        selectionManager.clear()
    }

    /**
     * Inserts a horizontal rule divider at the current cursor position.
     */
    fun insertHorizontalRule() {
        saveSnapshot(force = true)

        val fullText = text
        val (selStart, selEnd) = resolvedSelection()
        val insertPos = minOf(selStart, selEnd).coerceIn(0, fullText.length)

        val leadingNewlines = when {
            insertPos == 0 -> ""
            insertPos >= 2 && fullText.substring(insertPos - 2, insertPos) == "\n\n" -> ""
            fullText[insertPos - 1] == '\n' -> "\n"
            else -> "\n\n"
        }
        val hrMarkdown = "---"
        val trailingNewlines = when {
            insertPos >= fullText.length -> "\n"
            insertPos <= fullText.length - 2 && fullText.substring(insertPos, insertPos + 2) == "\n\n" -> ""
            fullText[insertPos] == '\n' -> "\n"
            else -> "\n\n"
        }

        val fullInsertedText = buildString {
            append(leadingNewlines)
            append(hrMarkdown)
            append(trailingNewlines)
        }

        val hrStart = insertPos + leadingNewlines.length
        val hrEnd = hrStart + hrMarkdown.length

        val newSpan = MarkupStyleRange(MarkupStyle.HorizontalRule(hrMarkdown), hrStart, hrEnd)
        val shiftedSpans = SpanManager.shiftSpans(_spans, insertPos, fullInsertedText.length - (selEnd - selStart))

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans + newSpan))
            textFieldState.edit {
                replace(selStart, selEnd, fullInsertedText)
                val newCursor = (hrEnd + trailingNewlines.length).coerceIn(0, length)
                selection = androidx.compose.ui.text.TextRange(newCursor)
            }
        }
    }

    /**
     * Deletes the code block associated with the given [span] from the editor.
     *
     * @param span The [MarkupStyleRange] of the code block to remove.
     */
    fun deleteCodeBlock(span: MarkupStyleRange) {
        val targetSpan = _spans.find { it == span }
            ?: _spans.find { it.style is MarkupStyle.CodeBlock && (it.start == span.start || it.end == span.end) }
            ?: span

        saveSnapshot(force = true)

        val fullText = text
        var start = targetSpan.start.coerceIn(0, fullText.length)
        var end = targetSpan.end.coerceIn(start, fullText.length)

        if (end < fullText.length && fullText[end] == '\n') {
            end += 1
        }
        if (start > 0 && fullText[start - 1] == '\n') {
            start -= 1
        }

        val lengthDiff = -(end - start)

        val remainingSpans = _spans.filterNot { it == targetSpan || (it.style is MarkupStyle.CodeBlock && it.start == span.start) }
        val shiftedSpans = SpanManager.shiftSpans(remainingSpans, start, lengthDiff)

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans))
            textFieldState.edit {
                replace(start, end, "")
            }
        }
        selectionManager.clear()
    }

    /**
     * Updates the code block content and language for the given [span].
     *
     * @param span The original [MarkupStyleRange] of the code block.
     * @param language The programming language.
     * @param content The updated code text.
     * @param fence The fence delimiter string (defaults to "```").
     */
    fun updateCodeBlock(span: MarkupStyleRange, language: String, content: String, fence: String = "```") {
        val targetSpan = _spans.find { it == span }
            ?: _spans.find { it.style is MarkupStyle.CodeBlock && (it.start == span.start || it.end == span.end) }
            ?: span

        saveSnapshot(force = true)

        val fullText = text
        val start = targetSpan.start.coerceIn(0, fullText.length)
        val end = targetSpan.end.coerceIn(start, fullText.length)

        val codeStyle = MarkupStyle.CodeBlock(language = language, content = content, fence = fence)
        val newMarkdown = codeStyle.toMarkdown()
        val lengthDiff = newMarkdown.length - (end - start)

        val newSpan = MarkupStyleRange(codeStyle, start, start + newMarkdown.length)
        val otherSpans = _spans.filterNot { it == targetSpan || (it.style is MarkupStyle.CodeBlock && it.start == span.start) }
        val shiftedSpans = SpanManager.shiftSpans(otherSpans, start, lengthDiff)

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans + newSpan))
            textFieldState.edit {
                replace(start, end, newMarkdown)
            }
        }
        selectionManager.clear()
    }

    /**
     * Inserts a code block template at the current cursor position.
     *
     * @param language The programming language identifier (optional).
     * @param content The initial code content (optional).
     */
    fun insertCodeBlock(language: String = "", content: String = "") {
        saveSnapshot(force = true)

        val fullText = text
        val (selStart, selEnd) = resolvedSelection()
        val insertPos = minOf(selStart, selEnd).coerceIn(0, fullText.length)

        val leadingNewlines = when {
            insertPos == 0 -> ""
            insertPos >= 2 && fullText.substring(insertPos - 2, insertPos) == "\n\n" -> ""
            fullText[insertPos - 1] == '\n' -> "\n"
            else -> "\n\n"
        }
        val defaultContent = if (content.isEmpty() && language.isEmpty()) "// Write code here" else content
        val codeMarkdown = buildString {
            append("```")
            if (language.isNotEmpty()) append(language)
            append("\n")
            append(defaultContent)
            if (!defaultContent.endsWith("\n")) append("\n")
            append("```")
        }
        val trailingNewlines = when {
            insertPos >= fullText.length -> "\n"
            insertPos <= fullText.length - 2 && fullText.substring(insertPos, insertPos + 2) == "\n\n" -> ""
            fullText[insertPos] == '\n' -> "\n"
            else -> "\n\n"
        }

        val fullInsertedText = buildString {
            append(leadingNewlines)
            append(codeMarkdown)
            append(trailingNewlines)
        }

        val codeStart = insertPos + leadingNewlines.length
        val codeEnd = codeStart + codeMarkdown.length

        val newSpan = MarkupStyleRange(
            MarkupStyle.CodeBlock(language = language, content = defaultContent, fence = "```"),
            codeStart,
            codeEnd
        )
        val shiftedSpans = SpanManager.shiftSpans(_spans, insertPos, fullInsertedText.length - (selEnd - selStart))

        Snapshot.withMutableSnapshot {
            replaceSpans(SpanManager.consolidateSpans(shiftedSpans + newSpan))
            textFieldState.edit {
                replace(selStart, selEnd, fullInsertedText)
                val newCursor = (codeEnd + trailingNewlines.length).coerceIn(0, length)
                selection = androidx.compose.ui.text.TextRange(newCursor)
            }
        }
    }

    /**
     * Returns `true` if the given [style] is active at the current selection or cursor.
     *
     * - **Block styles**: delegates to [BlockStyleManager.hasBlockStyle], which inspects
     *   the line prefix at the cursor position.
     * - **Inline styles with a pending override**: the override value takes precedence over
     *   any underlying span, allowing the user to toggle a style on or off at a collapsed
     *   cursor before typing.
     * - **Inline styles with a selection**: returns `true` only if a span of the given style
     *   fully covers the entire selected range.
     * - **Inline styles with a collapsed cursor**: returns `true` if the cursor sits inside
     *   (or at the end boundary of) a span of the given style.
     *
     * @param style The [MarkupStyle] to query.
     */
    fun hasStyle(style: MarkupStyle): Boolean {
        if (BlockStyleManager.isBlockStyle(style)) {
            val isInsideOpaque = _spans.any {
                (it.style is MarkupStyle.CodeBlock || it.style is MarkupStyle.Table) &&
                        selection.start >= it.start && selection.end <= it.end
            }
            if (isInsideOpaque) return false
            return BlockStyleManager.hasBlockStyle(text, selection, style)
        }

        if (style is MarkupStyle.Link && style.url.isEmpty()) {
            val (selStart, selEnd) = resolvedSelection()
            return if (selStart == selEnd) {
                _spans.any { it.style is MarkupStyle.Link && selStart >= it.start && selStart <= it.end }
            } else {
                _spans.any { it.style is MarkupStyle.Link && it.start <= selStart && it.end >= selEnd }
            }
        }

        if (pendingOverrides.containsKey(style)) return pendingOverrides[style] == true

        if (style in StyleSets.allHeadings) {
            val (selStart, selEnd) = resolvedSelection()
            val lastNewline = if (selStart <= 0) -1 else text.lastIndexOf('\n', selStart - 1)
            val startLine = if (lastNewline == -1) 0 else lastNewline + 1
            val endLine = text.indexOf('\n', selEnd).let { if (it == -1) text.length else it }
            return _spans.any { span ->
                span.style == style && span.start <= startLine && span.end >= endLine
            }
        }

        val (selStart, selEnd) = resolvedSelection()
        return if (selStart == selEnd) {
            _spans.any { span -> span.style == style && selStart > span.start && selStart <= span.end }
        } else {
            val adjustedEnd = if (selEnd > selStart) selEnd - 1 else selEnd
            _spans.any { span -> span.style == style && span.start <= selStart && span.end > adjustedEnd }
        }
    }

    /**
     * Returns `true` if the given [style] is applied at a specific character [index].
     *
     * Unlike [hasStyle], this does not consider the current selection or pending overrides —
     * it is a direct point-in-time query against the span list. Used by
     * [BlockStyleManager.handleSmartEnter] to determine whether a line start carries a list
     * or blockquote style.
     *
     * @param index The character index to query (span range is start-inclusive, end-exclusive).
     * @param style The [MarkupStyle] to check for.
     */
    fun isStyleAt(index: Int, style: MarkupStyle): Boolean =
        _spans.any {
            val matchesStyle = when {
                it.style == style -> true
                style is MarkupStyle.Blockquote && it.style is MarkupStyle.Blockquote -> true
                else -> false
            }
            matchesStyle && index >= it.start && index < it.end
        }

    /**
     * Clears all entries in [pendingOverrides].
     *
     * Called automatically when the cursor moves or a character is inserted without an active
     * override. Can also be called explicitly to reset typing intent, e.g. when the editor
     * loses focus.
     */
    fun clearPendingOverrides() {
        if (pendingOverrides.isNotEmpty()) pendingOverrides = emptyMap()
    }

    // -------------------------------------------------------------------------
    // Undo / redo
    // -------------------------------------------------------------------------

    /**
     * Reverts the editor to the previous state in the undo history.
     *
     * The current state is pushed onto the redo stack so it can be restored with [redo].
     * Both [text] and [spans] are restored; [pendingOverrides] and the remembered selection
     * are cleared. Has no effect if [canUndo] is `false`.
     */
    fun undo() {
        val previousState = historyManager.undo(getCurrentSnapshot())
        if (previousState != null) {
            restoreSnapshot(previousState)
            selectionManager.clear()
        }
    }

    /**
     * Reapplies the most recently undone state from the redo stack.
     *
     * The current state is pushed back onto the undo stack. Both [text] and [spans] are
     * restored; [pendingOverrides] and the remembered selection are cleared. Has no effect
     * if [canRedo] is `false`.
     */
    fun redo() {
        val nextState = historyManager.redo(getCurrentSnapshot())
        if (nextState != null) {
            restoreSnapshot(nextState)
            selectionManager.clear()
        }
    }

    // -------------------------------------------------------------------------
    // Serialization
    // -------------------------------------------------------------------------

    /**
     * Serializes the current editor content to a Markdown string.
     *
     * Inline styles are wrapped with their corresponding delimiters (e.g. `**bold**`,
     * `*italic*`) and block prefixes (e.g. `- `, `> `) are preserved as-is in the output.
     * The result is suitable for storage, transmission, or pasting into any Markdown-aware
     * surface.
     *
     * An optional character range can be specified to serialize only a substring — used
     * internally by the clipboard integration when the user copies a selection. Out-of-bounds
     * values are clamped silently.
     *
     * @param start Start index of the range to serialize, inclusive. Defaults to `0`.
     * @param end End index of the range to serialize, exclusive. Defaults to [text] length.
     * @return A Markdown-formatted string representing the specified range.
     */
    fun toMarkdown(start: Int = 0, end: Int = text.length): String {
        val safeStart = start.coerceIn(0, text.length)
        val safeEnd = end.coerceIn(safeStart, text.length)

        if (safeStart == 0 && safeEnd == text.length) {
            currentRawMarkdown?.let { return it }
            if (_cachedMarkdown != null && _cachedText == text) {
                return _cachedMarkdown!!
            }
        }

        val exportSpans = spans.filter { span ->
            if (span.start >= span.end) return@filter false
            val style = span.style
            if (style is MarkupStyle.Mention) style.id.isNotEmpty() else true
        }

        val consolidatedExportSpans = SpanManager.consolidateSpans(exportSpans, textFieldState.text)
        val serialized = MarkdownSerializer.serialize(textFieldState.text.toString(), consolidatedExportSpans, safeStart, safeEnd)
        val result = serialized.replace('\u00A0', ' ')

        if (safeStart == 0 && safeEnd == text.length) {
            _cachedMarkdown = result
            _cachedText = text
        }
        return result
    }

    /**
     * Computes line, word, and character counts from the visible body text of this editor state.
     * Works seamlessly in both rich mode and raw-Markdown mode.
     */
    fun getTextCounts(): HyphenTextCounts = HyphenTextCounter.count(this)

    /**
     * Extracts heading outline items (`H1`–`H6`) in document order along with their character offsets.
     * Works in both rich mode (via [spans] and [text]) and active raw-Markdown mode ([currentRawMarkdown]).
     */
    fun getHeadingOutline(): List<HyphenHeadingItem> {
        val raw = currentRawMarkdown
        if (raw != null) {
            return extractMarkdownHeadingOutline(raw)
        }
        val currentText = text
        if (currentText.isEmpty()) return emptyList()
        return _spans
            .mapNotNull { span ->
                val level = headingLevelForStyle(span.style) ?: return@mapNotNull null
                val safeStart = span.start.coerceIn(0, currentText.length)
                val safeEnd = span.end.coerceIn(safeStart, currentText.length)
                val title = currentText.substring(safeStart, safeEnd)
                    .replace("\u200B", "")
                    .trim()
                if (title.isEmpty()) return@mapNotNull null
                HyphenHeadingItem(level = level, title = title, offset = safeStart)
            }
            .sortedBy { it.offset }
    }

    private fun headingLevelForStyle(style: MarkupStyle): Int? = when (style) {
        MarkupStyle.H1 -> 1
        MarkupStyle.H2 -> 2
        MarkupStyle.H3 -> 3
        MarkupStyle.H4 -> 4
        MarkupStyle.H5 -> 5
        MarkupStyle.H6 -> 6
        else -> null
    }

    /**
     * Programmatically replaces the entire contents of the editor with new Markdown.
     * This resets the undo/redo history and clears any pending overrides.
     * * @param markdown The Markdown string to parse and display.
     */
    fun setMarkdown(markdown: String) {
        val markdownResult = MarkdownProcessor.process(markdown, 0, triggerConfigs)
        val consolidatedSpans = if (markdownResult != null) {
            SpanManager.consolidateSpans(markdownResult.newSpans)
        } else {
            emptyList()
        }

        Snapshot.withMutableSnapshot {
            replaceSpans(consolidatedSpans)
            textFieldState.edit {
                if (markdownResult != null) {
                    replace(0, length, markdownResult.cleanText)
                } else {
                    replace(0, length, markdown)
                }
            }
            clearPendingOverrides()
            currentRawMarkdown = null
            rawInitialMarkdown = null
            selectionManager.clear()
            historyManager.clear()
        }
    }

    /**
     * Same as [setMarkdown] but runs the markdown parsing on [Dispatchers.Default],
     * then applies the result on the calling (main) thread. Call this from a coroutine
     * scope when loading large documents to avoid blocking the UI thread.
     *
     * Example (from a ViewModel):
     * ```kotlin
     * viewModelScope.launch {
     *     state.setMarkdownAsync(loadedMarkdownString)
     * }
     * ```
     *
     * @param markdown The Markdown string to parse and display.
     */
    suspend fun setMarkdownAsync(markdown: String) {
        isLoading = true
        try {
            delay(32)
            val (markdownResult, consolidatedSpans) = withContext(Dispatchers.Default) {
                val result = MarkdownProcessor.process(markdown, 0, triggerConfigs)
                val spans = if (result != null) {
                    SpanManager.consolidateSpans(result.newSpans)
                } else {
                    emptyList()
                }
                result to spans
            }

            Snapshot.withMutableSnapshot {
                replaceSpans(consolidatedSpans)
                textFieldState.edit {
                    if (markdownResult != null) {
                        replace(0, length, markdownResult.cleanText)
                    } else {
                        replace(0, length, markdown)
                    }
                }
                clearPendingOverrides()
                currentRawMarkdown = null
                rawInitialMarkdown = null
                selectionManager.clear()
                historyManager.clear()
                hasUserCursorInteraction = false
            }
            delay(50)
        } finally {
            isLoading = false
        }
    }


    private fun updateActiveTrigger(buffer: TextFieldBuffer, changeOrigin: Int, rawLengthDifference: Int) {
        val cursor = buffer.selection.start
        val currentText = buffer.asCharSequence()

        val sortedConfigs = triggerConfigs.sortedByDescending { it.trigger.length }

        activeTrigger?.let { trigger ->
            if (cursor < trigger.startIndex || trigger.startIndex > currentText.length) {
                updateActiveTrigger(null)
                return@let
            }

            val safeStart = trigger.startIndex.coerceIn(0, currentText.length)
            val safeCursor = cursor.coerceIn(safeStart, currentText.length)
            val textFromStart = currentText.substring(safeStart, safeCursor)

            if (!textFromStart.startsWith(trigger.config.trigger)) {
                updateActiveTrigger(null)
                return@let
            }

            val betterConfig = sortedConfigs.find { it.trigger.length > trigger.config.trigger.length && textFromStart.startsWith(it.trigger) }
            if (betterConfig != null) {
                val newQuery = textFromStart.removePrefix(betterConfig.trigger)
                updateActiveTrigger(TriggerState(betterConfig, trigger.startIndex, newQuery))
                return@let
            }

            val query = textFromStart.removePrefix(trigger.config.trigger)

            if (trigger.config.endTrigger == null) {
                if (query.any { it.isWhitespace() || it == '\u00A0' }) {
                    updateActiveTrigger(null)
                    return@let
                }
            } else {
                if (query.contains(trigger.config.endTrigger)) {
                    updateActiveTrigger(null)
                    return@let
                }
            }

            updateActiveTrigger(trigger.copy(query = query))
        }

        if (activeTrigger == null) {
            sortedConfigs.forEach { config ->
                var searchStart = cursor - 1
                while (searchStart >= 0) {
                    val char = currentText[searchStart]
                    if (char.isWhitespace() || char == '\n' || char == '\u00A0') break

                    val isInsideCompletedMention = _spans.any {
                        it.style is MarkupStyle.Mention && it.style.id.isNotEmpty() && searchStart >= it.start && searchStart < it.end
                    }
                    if (isInsideCompletedMention) break

                    // 역방향 탐색 루프에서 매 위치마다 substring을 할당하지 않고 startsWith로 비교
                    if (currentText.startsWith(config.trigger, searchStart)) {
                        val hasValidLeading = !config.requireLeadingWhitespace ||
                            searchStart == 0 ||
                            currentText[searchStart - 1].let { it.isWhitespace() || it == '\n' || it == '\u00A0' }

                        if (hasValidLeading) {
                            val textSinceTrigger = currentText.substring(searchStart + config.trigger.length, cursor)

                            val isAlreadyClosed = config.endTrigger?.let { textSinceTrigger.contains(it) } ?: false

                            if (!isAlreadyClosed) {
                                val query = textSinceTrigger
                                updateActiveTrigger(TriggerState(config, searchStart, query))
                                return@forEach
                            }
                        }
                    }
                    searchStart--
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private fun applyBlockStyleInternal(style: MarkupStyle) {
        val effectiveSel = selectionManager.effectiveSelection(selection, text.length)
        var shiftedSpans = _spans.toList()
        textFieldState.edit {
            shiftedSpans =
                BlockStyleManager.applyBlockStyle(this, shiftedSpans, effectiveSel, style)
            updateSpansWithRefreshedBlocks(shiftedSpans, asCharSequence())
        }
    }

    private fun applyInlineStyleInternal(style: MarkupStyle) {
        val isHeading = style in StyleSets.allHeadings

        val (selStart, selEnd) = if (isHeading) {
            val start = minOf(selection.start, selection.end)
            val end = maxOf(selection.start, selection.end)
            val lastNewline = if (start <= 0) -1 else text.lastIndexOf('\n', start - 1)
            val startLine = if (lastNewline == -1) 0 else lastNewline + 1
            val endLine = text.indexOf('\n', end).let { if (it == -1) text.length else it }
            startLine to maxOf(startLine, endLine)
        } else {
            resolvedSelection()
        }

        if (selStart == selEnd) {
            val willBeActive = !hasStyle(style)
            pendingOverrides = pendingOverrides + (style to willBeActive)

            if (!willBeActive) {
                if (selStart > 0 && text.getOrNull(selStart - 1) == '\n') {
                    val trimmedSpans = _spans.map { span ->
                        if (span.style == style && span.end == selStart && span.start < selStart - 1) {
                            span.copy(end = selStart - 1)
                        } else span
                    }
                    replaceSpans(SpanManager.consolidateSpans(trimmedSpans))
                }
            }

            if (style is MarkupStyle.CustomColor && willBeActive) {
                val allExistingColors = (pendingOverrides.keys.filterIsInstance<MarkupStyle.CustomColor>() +
                        _spans.map { it.style }.filterIsInstance<MarkupStyle.CustomColor>()).distinct()
                allExistingColors.filter { it != style }.forEach { otherColor ->
                    pendingOverrides = pendingOverrides + (otherColor to false)
                }
            }

            if (isHeading && pendingOverrides[style] == true) {
                StyleSets.allHeadings.filter { it != style }.forEach { conflicting ->
                    pendingOverrides = pendingOverrides + (conflicting to false)
                }
            }
            return
        }

        var newSpans = SpanManager.toggleStyle(_spans, style, selStart, selEnd)

        if (style is MarkupStyle.CustomColor) {
            val hasThisColor = _spans.any { it.style == style && it.start <= selStart && it.end >= selEnd }
            if (!hasThisColor) {
                newSpans = newSpans.filterNot { it.style is MarkupStyle.CustomColor && it.style != style && it.start < selEnd && it.end > selStart }
            }
        }

        val hasHeadingSpan = _spans.any { it.style == style && it.start <= selStart && it.end >= selEnd }
        if (isHeading && !hasHeadingSpan) {
            val otherHeadings = StyleSets.allHeadings.filter { it != style }

            newSpans = newSpans.flatMap { span ->
                when (span.style) {
                    in otherHeadings -> {
                        when {
                            span.end <= selStart || span.start >= selEnd -> listOf(span)
                            span.start >= selStart && span.end <= selEnd -> emptyList()
                            span.start < selStart && span.end > selEnd -> listOf(
                                span.copy(end = selStart),
                                span.copy(start = selEnd),
                            )

                            span.start < selStart -> listOf(span.copy(end = selStart))
                            else -> listOf(span.copy(start = selEnd))
                        }
                    }

                    style -> {
                        if (span.start >= selStart && span.end <= selEnd) {
                            val splitSpans = mutableListOf<MarkupStyleRange>()
                            var currentS = span.start
                            while (currentS < span.end) {
                                val nextNewline = text.indexOf('\n', currentS)
                                val eIdx = if (nextNewline == -1 || nextNewline >= span.end) span.end else nextNewline
                                if (currentS < eIdx) {
                                    splitSpans.add(span.copy(start = currentS, end = eIdx))
                                }
                                currentS = eIdx + 1
                            }
                            splitSpans
                        } else {
                            listOf(span)
                        }
                    }

                    else -> {
                        listOf(span)
                    }
                }
            }
        }

        replaceSpans(SpanManager.consolidateSpans(newSpans))

        if (isHeading) {
            pendingOverrides = pendingOverrides.filterKeys { it !in StyleSets.allHeadings }
        }
    }

    private fun getCurrentSnapshot() = EditorSnapshot(text, selection, _spans.toList())

    /**
     * Replaces the full span list atomically and invalidates the serialized Markdown cache.
     * All span mutations must go through this method to keep the cache consistent.
     */
    internal fun replaceSpans(newSpans: List<MarkupStyleRange>) {
        _cachedMarkdown = null
        _cachedText = null
        _cachedClassifiedSpans = null
        Snapshot.withMutableSnapshot {
            spansVersion++
            _spans.clear()
            _spans.addAll(newSpans)
        }
    }

    internal fun getClassifiedSpans(
        indentSpaces: Int = 4,
        sourceText: String = textFieldState.text.toString()
    ): com.denser.hyphen.ui.internal.HyphenOffsetMapper.ClassifiedSpans {
        val currentVersion = spansVersion
        val cached = _cachedClassifiedSpans
        if (cached != null &&
            _cachedClassifiedVersion == currentVersion &&
            _cachedClassifiedIndent == indentSpaces &&
            _cachedClassifiedSourceText == sourceText
        ) {
            return cached
        }
        val created = com.denser.hyphen.ui.internal.HyphenOffsetMapper.ClassifiedSpans(
            state = this,
            indentSpaces = indentSpaces,
            sourceText = sourceText
        )
        _cachedClassifiedSpans = created
        _cachedClassifiedVersion = currentVersion
        _cachedClassifiedIndent = indentSpaces
        _cachedClassifiedSourceText = sourceText
        return created
    }

    internal fun saveSnapshot(force: Boolean = false) {
        hasUserCursorInteraction = true
        historyManager.saveSnapshot({ getCurrentSnapshot() }, force)
    }

    private fun restoreSnapshot(snapshot: EditorSnapshot) {
        isUndoingOrRedoing = true
        Snapshot.withMutableSnapshot {
            replaceSpans(snapshot.spans)
            textFieldState.edit {
                replace(0, length, snapshot.text)
                this.selection = snapshot.selection
            }
            clearPendingOverrides()
            currentRawMarkdown = null
            rawInitialMarkdown = null
        }
        isUndoingOrRedoing = false
    }

    private fun findParagraphStart(text: CharSequence, fromIndex: Int): Int {
        var i = fromIndex.coerceIn(0, text.length) - 1
        while (i >= 0) {
            if (text[i] == '\n') {
                var j = i - 1
                while (j >= 0 && (text[j] == ' ' || text[j] == '\t' || text[j] == '\u00A0')) {
                    j--
                }
                if (j >= 0 && text[j] == '\n') {
                    return i + 1
                }
                i = j - 1
            } else {
                i--
            }
        }
        return 0
    }

    private fun findParagraphEnd(text: CharSequence, fromIndex: Int): Int {
        val len = text.length
        var nl = text.indexOf('\n', fromIndex.coerceIn(0, len))
        while (nl != -1) {
            var j = nl + 1
            while (j < len && (text[j] == ' ' || text[j] == '\t' || text[j] == '\u00A0')) {
                j++
            }
            if (j < len && text[j] == '\n') {
                return nl
            }
            if (j >= len) {
                return len
            }
            nl = text.indexOf('\n', j + 1)
        }
        return len
    }

    companion object {
        private val ATX_HEADING_REGEX = Regex("""^(#{1,6})[ \t]+(.+?)[ \t]*#*$""")
        private val FENCE_OPEN_REGEX = Regex("""^(`{3,}|~{3,})""")

        /**
         * Parses ATX headings (`# H1` through `###### H6`) and their starting character offsets
         * from a raw Markdown string, ignoring headings inside fenced code blocks.
         */
        fun extractMarkdownHeadingOutline(markdown: String): List<HyphenHeadingItem> {
            if (markdown.isEmpty()) return emptyList()
            val result = mutableListOf<HyphenHeadingItem>()
            var offset = 0
            var activeFenceChar: Char? = null
            var activeFenceLen = 0

            for (line in markdown.split('\n')) {
                val trimmedStart = line.trimStart()
                val fenceMatch = FENCE_OPEN_REGEX.find(trimmedStart)
                if (fenceMatch != null) {
                    val fence = fenceMatch.groupValues[1]
                    if (activeFenceChar == null) {
                        activeFenceChar = fence[0]
                        activeFenceLen = fence.length
                    } else if (fence[0] == activeFenceChar && fence.length >= activeFenceLen) {
                        activeFenceChar = null
                        activeFenceLen = 0
                    }
                } else if (activeFenceChar == null) {
                    val match = ATX_HEADING_REGEX.matchEntire(line)
                    if (match != null) {
                        val level = match.groupValues[1].length
                        val title = match.groupValues[2].trim()
                        if (title.isNotEmpty()) {
                            result.add(HyphenHeadingItem(level = level, title = title, offset = offset))
                        }
                    }
                }
                offset += line.length + 1
            }
            return result
        }
    }
}

/**
 * Creates and remembers a [HyphenTextState] across recompositions.
 *
 * @param initialText Plain text or Markdown string used to seed the editor on creation.
 *   See [HyphenTextState] for details on how Markdown is parsed at initialization.
 * @param triggerConfigs Optional list of [TriggerConfig] triggers (like `@` or `#`) to configure
 *   autocompletion and parse mentions in [initialText] on creation. Defaults to an empty list.
 */
@Composable
fun rememberHyphenTextState(
    initialText: String = "",
    triggerConfigs: List<TriggerConfig> = emptyList()
): HyphenTextState = remember {
    HyphenTextState(initialText, triggerConfigs)
}

/**
 * Emits the serialized Markdown string whenever the text or formatting changes.
 * * Useful for observing state changes in a reactive pipeline, such as collecting
 * updates in a ViewModel or applying debouncing before saving to a database.
 */
val HyphenTextState.markdownFlow: Flow<String>
    get() = snapshotFlow { this.toMarkdown() }