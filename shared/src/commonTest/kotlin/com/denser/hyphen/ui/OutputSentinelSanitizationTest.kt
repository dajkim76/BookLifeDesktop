package com.denser.hyphen.ui

import androidx.compose.ui.text.TextRange
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.internal.processMarkdownInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class OutputSentinelSanitizationTest {

    @Test
    fun singleSentinelEchoOverHeadingNewlineIsRestoredAndPreservesCursorAndHeadingRange() {
        val state = HyphenTextState()
        state.textFieldState.edit {
            replace(0, 0, "# Block quotes\nBlockquotes are handy")
            processMarkdownInput(state, this)
        }
        assertEquals("Block quotes\nBlockquotes are handy", state.text)
        val nlIdx = state.text.indexOf('\n')
        assertEquals(12, nlIdx)

        // Simulate Samsung HoneyBoard tapping "are" on line 2 and echoing '\u200B' back for '\n'
        state.textFieldState.edit {
            replace(nlIdx, nlIdx + 1, "\u200B")
            selection = TextRange(26)
            processMarkdownInput(state, this)
        }

        assertEquals("Block quotes\nBlockquotes are handy", state.text)
        assertEquals(TextRange(26), state.textFieldState.selection)
        val h1 = state.spans.first { it.style is MarkupStyle.H1 }
        assertEquals(0, h1.start)
        assertEquals(nlIdx, h1.end)
    }

    @Test
    fun compoundHangulEditAcrossHiddenNewlineRestoresNewline() {
        val state = HyphenTextState()
        state.textFieldState.edit {
            replace(0, 0, "# Heading\n가")
            processMarkdownInput(state, this)
        }
        assertEquals("Heading\n가", state.text)

        state.textFieldState.edit {
            replace(7, 9, "\u200B간")
            selection = TextRange(9)
            processMarkdownInput(state, this)
        }

        assertEquals("Heading\n간", state.text)
        assertEquals(TextRange(9), state.textFieldState.selection)
        val h1 = state.spans.first { it.style is MarkupStyle.H1 }
        assertEquals(7, h1.end)
    }

    @Test
    fun editBeforeHiddenNewlinePreservesCursorBeforeNewline() {
        val state = HyphenTextState()
        state.textFieldState.edit {
            replace(0, 0, "# Heading\nBody")
            processMarkdownInput(state, this)
        }
        assertEquals("Heading\nBody", state.text)

        // User types 's' at end of "Heading" while IME rewrites "g\u200B" -> "gs\u200B"
        state.textFieldState.edit {
            replace(6, 8, "gs\u200B")
            selection = TextRange(8) // right after 's', before '\u200B'
            processMarkdownInput(state, this)
        }

        assertEquals("Headings\nBody", state.text)
        assertEquals(TextRange(8), state.textFieldState.selection)
    }

    @Test
    fun trailingHeadingDoubleZeroWidthEchoRestoresNewlineAndAdjustsCursor() {
        val state = HyphenTextState()
        state.textFieldState.edit {
            replace(0, 0, "# Heading\n")
            processMarkdownInput(state, this)
        }
        assertEquals("Heading\n", state.text)

        state.textFieldState.edit {
            replace(7, 8, "\u200B\u200B")
            selection = TextRange(9)
            processMarkdownInput(state, this)
        }

        assertEquals("Heading\n", state.text)
        assertEquals(TextRange(8), state.textFieldState.selection)
    }

    @Test
    fun blockquoteBomSentinelsAcrossMultipleLinesAreRestored() {
        val state = HyphenTextState()
        state.textFieldState.edit {
            replace(0, 0, "Intro\n> line1\n> line2")
            processMarkdownInput(state, this)
        }
        assertEquals("Intro\n> line1\n> line2", state.text)

        // First line of blockquote: "\n> l" -> "\u200B\uFEFFxl"
        state.textFieldState.edit {
            replace(5, 9, "\u200B\uFEFFxl")
            selection = TextRange(8) // after "\u200B\uFEFFx"
            processMarkdownInput(state, this)
        }
        assertEquals("Intro\n> xline1\n> line2", state.text)
        assertEquals(TextRange(9), state.textFieldState.selection)

        // Second line of same blockquote: "\n> " -> "\u200B\uFEFF"
        val line2Nl = state.text.indexOf('\n', 7)
        state.textFieldState.edit {
            replace(line2Nl, line2Nl + 3, "\u200B\uFEFF")
            selection = TextRange(line2Nl + 2 + 5) // at end of "line2"
            processMarkdownInput(state, this)
        }
        assertEquals("Intro\n> xline1\n> line2", state.text)
        assertEquals(TextRange(state.text.length), state.textFieldState.selection)
    }

    @Test
    fun replacedImageSentinelEchoRestoresMarkdownImageAndSelection() {
        val state = HyphenTextState("top\n![alt](img.png)\nbottom")
        val initialText = state.text
        val imgSpan = state.spans.first { it.style is MarkupStyle.Image }

        // Entire "\n<imageSpan>\n" replaced visually by 3 zero-width spaces
        state.textFieldState.edit {
            replace(imgSpan.start - 1, imgSpan.end + 1, "\u200B\u200B\u200B")
            selection = TextRange(length) // end of "bottom" in visually echoed buffer
            processMarkdownInput(state, this)
        }

        assertEquals(initialText, state.text)
        assertEquals(TextRange(initialText.length), state.textFieldState.selection)
    }

    @Test
    fun mentionLrmAndSpuriousSentinelsAreStrippedAndSelectionAdjusted() {
        val state = HyphenTextState()
        state.insertMention(display = "@John", scheme = "user", id = "42")
        state.textFieldState.edit {
            replace(length, length, " hello")
            processMarkdownInput(state, this)
        }
        assertEquals("@John hello", state.text)

        // Echo '\u200E' before @John + spurious '\u200B\uFEFF' in body
        state.textFieldState.edit {
            replace(0, 0, "\u200E")
            selection = TextRange(6)
            processMarkdownInput(state, this)
        }
        assertEquals("@John hello", state.text)
        assertEquals(TextRange(5), state.textFieldState.selection)

        state.textFieldState.edit {
            replace(6, 6, "\u200B\uFEFFx")
            selection = TextRange(9)
            processMarkdownInput(state, this)
        }
        assertEquals("@John xhello", state.text)
        assertEquals(TextRange(7), state.textFieldState.selection)
        assertFalse(state.text.contains('\u200B'))
        assertFalse(state.text.contains('\uFEFF'))
        assertFalse(state.text.contains('\u200E'))
    }

    @Test
    fun deliberateBackspaceDeletingNewlineStillMergesLines() {
        val state = HyphenTextState()
        state.textFieldState.edit {
            replace(0, 0, "# Heading\nBody")
            processMarkdownInput(state, this)
        }
        assertEquals("Heading\nBody", state.text)

        state.textFieldState.edit {
            replace(7, 8, "")
            selection = TextRange(7)
            processMarkdownInput(state, this)
        }

        assertEquals("HeadingBody", state.text)
        assertEquals(TextRange(7), state.textFieldState.selection)
    }
}
