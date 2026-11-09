package com.mdiwebma.writer

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.HyphenBasicTextEditor
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Desktop (Skia) regression tests for the editor when a custom `lineHeight` is set. */
@OptIn(ExperimentalTestApi::class)
class EditorLayoutTest {
    private val markdown = "# Title\n\nbody line\n\n### Head\n- item\n\n```kotlin\nfun main() {}\n```\n\n" +
        "> quote\n\n![img](https://example.com/a.png)\n\nafter image\n"

    private val textStyle = TextStyle(fontSize = 15.sp, lineHeight = 1.5.em)

    private fun withEditor(block: androidx.compose.ui.test.ComposeUiTest.(HyphenTextState, () -> TextLayoutResult) -> Unit) {
        val state = HyphenTextState().apply { setMarkdown(markdown) }
        var layout: TextLayoutResult? = null
        runComposeUiTest {
            setContent {
                HyphenBasicTextEditor(
                    state = state,
                    modifier = Modifier.width(600.dp),
                    textStyle = textStyle,
                    onTextLayout = { get -> layout = get() },
                )
            }
            waitForIdle()
            block(state) { layout!! }
        }
    }

    /** Blocks (code/image) are drawn at their line top, so lines must tile without gaps or overlap. */
    @Test
    fun linesTileSoBlocksDoNotOverlapFollowingText() = withEditor { _, layout ->
        val l = layout()
        for (i in 0 until l.lineCount - 1) {
            val gap = l.getLineTop(i + 1) - l.getLineBottom(i)
            assertTrue(abs(gap) <= 2f, "line $i -> ${i + 1} gap=$gap")
        }
    }

    /** UP/DOWN must not stall on lines whose newline is hidden as a zero-width space. */
    @Test
    fun verticalCaretNavigationReachesBothEnds() = withEditor { state, _ ->
        runOnIdle { state.focusRequester.requestFocus() }
        waitForIdle()
        val end = state.text.length

        state.textFieldState.edit { selection = TextRange(end) }
        waitForIdle()
        repeat(40) { onRoot().performKeyInput { pressKey(Key.DirectionUp) }; waitForIdle() }
        assertEquals(0, state.textFieldState.selection.start, "UP must reach the start")

        repeat(40) { onRoot().performKeyInput { pressKey(Key.DirectionDown) }; waitForIdle() }
        assertEquals(end, state.textFieldState.selection.start, "DOWN must reach the end")
    }

    /** END on a line whose newline is hidden must stay on that line, not jump to the next one. */
    @Test
    fun endKeyStaysOnHeadingAndQuoteLines() = withEditor { state, _ ->
        runOnIdle { state.focusRequester.requestFocus() }
        waitForIdle()
        val raw = state.text
        for (word in listOf("Head", "quote")) {
            val lineEnd = raw.indexOf('\n', raw.indexOf(word))
            state.textFieldState.edit { selection = TextRange(raw.indexOf(word) + 1) }
            waitForIdle()
            repeat(2) {
                onRoot().performKeyInput { pressKey(Key.MoveEnd) }
                waitForIdle()
                assertEquals(lineEnd, state.textFieldState.selection.start, "END on '$word' line")
            }
        }
    }

    /** Mouse press on the blank line above a heading must put the caret on that blank line. */
    @Test
    fun mouseClickOnBlankLineAboveHeading() = withEditor { state, layout ->
        val l = layout()
        val raw = state.text
        val blank = raw.indexOf("\n\nHead") + 1
        val text = l.layoutInput.text.text
        val line = (0 until l.lineCount - 1).first { i ->
            text.substring(l.getLineStart(i), l.getLineEnd(i)) == "\u200B" &&
                text.startsWith("Head", l.getLineStart(i + 1))
        }
        val y = (l.getLineTop(line) + l.getLineBottom(line)) / 2f
        onRoot().performMouseInput {
            moveTo(Offset(40f, y))
            press()
        }
        waitForIdle()
        assertEquals(blank, state.textFieldState.selection.start, "caret on mouse press on blank line")
        onRoot().performMouseInput { release() }
        waitForIdle()
        assertEquals(blank, state.textFieldState.selection.start, "caret on mouse release on blank line")
    }
}
