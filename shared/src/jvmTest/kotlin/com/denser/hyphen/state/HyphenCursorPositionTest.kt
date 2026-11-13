package com.denser.hyphen.state

import androidx.compose.ui.text.TextRange
import com.denser.hyphen.model.MarkupStyle
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HyphenCursorPositionTest {

    @Test
    fun testEmptyDocumentCursorAndLineApis() {
        val state = HyphenTextState("")
        assertEquals(0, state.getCursorOffset())
        assertEquals(0, state.getCursorLine())
        assertEquals(0, state.getOffsetForLine(-1))
        assertEquals(0, state.getOffsetForLine(0))
        assertEquals(0, state.getOffsetForLine(5))
    }

    @Test
    fun testMultilineCursorLineAndOffsetLookup() {
        val state = HyphenTextState("alpha\nbeta\ngamma")
        // Lines:
        // 0: "alpha" (0..5), '\n' at 5
        // 1: "beta"  (6..10), '\n' at 10
        // 2: "gamma" (11..16)
        assertEquals(0, state.getOffsetForLine(-3))
        assertEquals(0, state.getOffsetForLine(0))
        assertEquals(6, state.getOffsetForLine(1))
        assertEquals(11, state.getOffsetForLine(2))
        assertEquals(11, state.getOffsetForLine(99))

        state.textFieldState.edit { selection = TextRange(5) }
        assertEquals(5, state.getCursorOffset())
        assertEquals(0, state.getCursorLine())

        state.textFieldState.edit { selection = TextRange(6) }
        assertEquals(6, state.getCursorOffset())
        assertEquals(1, state.getCursorLine())

        state.textFieldState.edit { selection = TextRange(16) }
        assertEquals(16, state.getCursorOffset())
        assertEquals(2, state.getCursorLine())
    }

    @Test
    fun testTrailingNewlineLineLookup() {
        val state = HyphenTextState("first\n")
        assertEquals(0, state.getOffsetForLine(0))
        assertEquals(6, state.getOffsetForLine(1))
        assertEquals(6, state.getOffsetForLine(4))

        state.textFieldState.edit { selection = TextRange(6) }
        assertEquals(1, state.getCursorLine())
    }

    @Test
    fun testScrollToOffsetWithoutKeyboardMovesCursorWithoutFocusing() {
        val state = HyphenTextState("line0\nline1\nline2")
        assertFalse(state.isFocused)

        state.scrollToOffsetWithoutKeyboard(8)

        assertFalse(state.isFocused)
        assertEquals(TextRange(8), state.selection)
        assertEquals(8, state.getCursorOffset())
        assertEquals(1, state.getCursorLine())
        assertTrue(state.showUnfocusedCursor)
        assertTrue(state.isUnfocusedCursorActive())

        val request = state.jumpRequest
        assertNotNull(request)
        assertEquals(8, request.offset)
        assertTrue(request.showUnfocusedCursor)
    }

    @Test
    fun testScrollToLineWithoutKeyboardClampsAndIncrementsNonce() {
        val state = HyphenTextState("one\ntwo\nthree")
        state.scrollToLineWithoutKeyboard(1)
        val firstNonce = state.jumpRequest!!.nonce
        assertEquals(4, state.getCursorOffset())
        assertEquals(1, state.getCursorLine())
        assertTrue(state.isUnfocusedCursorActive())

        state.scrollToLineWithoutKeyboard(50)
        val secondRequest = state.jumpRequest!!
        assertEquals(8, state.getCursorOffset())
        assertEquals(2, state.getCursorLine())
        assertTrue(secondRequest.nonce > firstNonce)
        assertFalse(state.isFocused)
    }

    @Test
    fun testUnfocusedCursorClearsOnFocusTextReplaceOrClearCall() {
        val state = HyphenTextState("line0\nline1\nline2")
        state.scrollToOffsetWithoutKeyboard(10)
        assertTrue(state.isUnfocusedCursorActive())

        state.isFocused = true
        assertFalse(state.showUnfocusedCursor)
        assertFalse(state.isUnfocusedCursorActive())

        state.isFocused = false
        state.scrollToOffsetWithoutKeyboard(12)
        assertTrue(state.isUnfocusedCursorActive())

        state.clearUnfocusedCursor()
        assertFalse(state.showUnfocusedCursor)
        assertFalse(state.isUnfocusedCursorActive())

        state.scrollToOffsetWithoutKeyboard(12)
        assertTrue(state.isUnfocusedCursorActive())
        state.textFieldState.edit { replace(0, length, "modified") }
        assertFalse(state.isUnfocusedCursorActive())
    }

    @Test
    fun testRegularScrollToOffsetDoesNotEnableUnfocusedCursor() {
        val state = HyphenTextState("line0\nline1")
        state.scrollToOffsetWithoutKeyboard(7)
        assertTrue(state.isUnfocusedCursorActive())

        state.scrollToOffset(2)
        assertEquals(2, state.getCursorOffset())
        assertFalse(state.showUnfocusedCursor)
        assertFalse(state.isUnfocusedCursorActive())
        assertFalse(state.jumpRequest!!.showUnfocusedCursor)
        assertTrue(state.hasUserCursorInteraction)
    }

    @Test
    fun testHasUserCursorInteractionTracksFocusAndExplicitMovesAndResetsOnAsyncLoad() = runBlocking {
        val state = HyphenTextState("alpha\nbeta\ngamma")
        assertFalse(state.hasUserCursorInteraction)

        // Programmatic cache restoration must not count as user interaction.
        state.scrollToOffsetWithoutKeyboard(6)
        assertFalse(state.hasUserCursorInteraction)
        state.scrollToLineWithoutKeyboard(2)
        assertFalse(state.hasUserCursorInteraction)

        // Focusing the editor once marks interaction and keeps it even after focus loss.
        state.isFocused = true
        assertTrue(state.hasUserCursorInteraction)
        state.isFocused = false
        assertTrue(state.hasUserCursorInteraction)

        // Async document load clears prior interaction state.
        state.setMarkdownAsync("first\nsecond\nthird")
        assertFalse(state.hasUserCursorInteraction)

        // Explicit jump without focus (e.g. heading outline) marks interaction.
        state.scrollToOffset(6)
        assertTrue(state.hasUserCursorInteraction)

        // Text mutation without focus (e.g. find & replace) also marks interaction.
        state.setMarkdownAsync("hello world")
        assertFalse(state.hasUserCursorInteraction)
        state.replaceRange(0, 5, "hi")
        assertTrue(state.hasUserCursorInteraction)
    }

    @Test
    fun testSelectSearchMatchSelectsRangeAndAllowsUnfocusedStyling() {
        val state = HyphenTextState("first target line\nsecond target line")
        assertFalse(state.isFocused)

        // Move via restored unfocused cursor first, then navigate via search match.
        state.scrollToOffsetWithoutKeyboard(0)
        assertTrue(state.isUnfocusedCursorActive())

        val secondTargetStart = state.text.indexOf("target", startIndex = 10)
        val secondTargetEnd = secondTargetStart + "target".length
        state.selectSearchMatch(secondTargetStart, secondTargetEnd)

        // Search navigation selects the keyword without counting as explicit cursor persistence.
        assertFalse(state.isFocused)
        assertFalse(state.isUnfocusedCursorActive())
        assertFalse(state.hasUserCursorInteraction)
        assertEquals(TextRange(secondTargetStart, secondTargetEnd), state.selection)
        assertEquals(secondTargetStart, state.getCursorOffset())
        assertEquals(1, state.getCursorLine())

        // Apply multiple toolbar styles back-to-back while editor stays unfocused;
        // styling marks interaction so cursor position can persist afterwards.
        assertFalse(state.hasStyle(MarkupStyle.Bold))
        state.toggleStyle(MarkupStyle.Bold)
        assertTrue(state.hasUserCursorInteraction)
        assertTrue(state.hasStyle(MarkupStyle.Bold))
        assertEquals(TextRange(secondTargetStart, secondTargetEnd), state.selection)

        state.toggleStyle(MarkupStyle.Highlight)
        assertTrue(state.hasStyle(MarkupStyle.Bold))
        assertTrue(state.hasStyle(MarkupStyle.Highlight))
        assertEquals(TextRange(secondTargetStart, secondTargetEnd), state.selection)

        // Toggle Bold back off and verify Highlight stays intact.
        state.toggleStyle(MarkupStyle.Bold)
        assertFalse(state.hasStyle(MarkupStyle.Bold))
        assertTrue(state.hasStyle(MarkupStyle.Highlight))

        // Heading and clearAllStyles also operate on the selected match while unfocused.
        state.toggleStyle(MarkupStyle.H2)
        assertTrue(state.hasStyle(MarkupStyle.H2))
        state.clearAllStyles()
        assertFalse(state.hasStyle(MarkupStyle.Highlight))

        // Closing search highlights keeps selection/cursor at the matched line.
        state.clearSearchHighlights()
        assertEquals(secondTargetStart, state.getCursorOffset())
        assertEquals(1, state.getCursorLine())
    }

    @Test
    fun testReplaceRangeAndReplaceAllSkipProtectedBlockSpans() {
        val markdown = "target one\n![target](https://example.com/a.png)\ntarget two\n```kotlin\nval x = 1\n```"
        val state = HyphenTextState(markdown)
        val initialText = state.text
        val imageSpan = state.spans.first { it.style is MarkupStyle.Image }
        val codeSpan = state.spans.first { it.style is MarkupStyle.CodeBlock }

        // Protected block spans must not be altered by single replaceRange calls.
        state.replaceRange(imageSpan.start, imageSpan.end, "REPLACED")
        assertEquals(initialText, state.text)
        assertTrue(state.spans.any { it.style is MarkupStyle.Image })

        state.replaceRange(codeSpan.start, codeSpan.end, "X")
        assertEquals(initialText, state.text)
        assertTrue(state.spans.any { it.style is MarkupStyle.CodeBlock })

        // replaceAll skips protected spans and replaces only regular body text matches.
        val bodyTarget1 = state.text.indexOf("target")
        val bodyTarget2 = state.text.indexOf("target", startIndex = imageSpan.end)
        assertTrue(bodyTarget1 >= 0 && bodyTarget2 > imageSpan.end)

        state.replaceAll(
            ranges = listOf(
                TextRange(bodyTarget1, bodyTarget1 + "target".length),
                TextRange(imageSpan.start, imageSpan.end),
                TextRange(codeSpan.start, codeSpan.end),
                TextRange(bodyTarget2, bodyTarget2 + "target".length)
            ),
            replacement = "updated"
        )

        val serialized = state.toMarkdown()
        assertTrue(serialized.contains("updated one"))
        assertTrue(serialized.contains("updated two"))
        assertTrue(serialized.contains("https://example.com/a.png"))
        assertTrue(serialized.contains("val x = 1"))
        assertTrue(state.spans.any { it.style is MarkupStyle.Image })
        assertTrue(state.spans.any { it.style is MarkupStyle.CodeBlock })
    }
}
