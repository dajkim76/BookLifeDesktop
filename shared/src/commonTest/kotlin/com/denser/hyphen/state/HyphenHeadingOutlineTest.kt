package com.denser.hyphen.state

import androidx.compose.ui.text.TextRange
import com.denser.hyphen.model.HyphenHeadingItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HyphenHeadingOutlineTest {

    @Test
    fun emptyDocumentReturnsEmptyOutline() {
        val state = HyphenTextState("")
        assertEquals(emptyList<HyphenHeadingItem>(), state.getHeadingOutline())
        assertEquals(emptyList<HyphenHeadingItem>(), HyphenTextState.extractMarkdownHeadingOutline(""))
    }

    @Test
    fun richModeExtractsOrderedHeadingsAndIgnoresCodeBlockHashes() {
        val markdown = buildString {
            appendLine("# Title")
            appendLine("Intro paragraph")
            appendLine("## Section One")
            appendLine("```python")
            appendLine("# python comment is not a heading")
            appendLine("## also comment")
            appendLine("```")
            appendLine("### Subsection")
            appendLine("###### Tiny Heading")
        }
        val state = HyphenTextState(markdown)

        val outline = state.getHeadingOutline()
        assertEquals(4, outline.size)
        assertEquals(listOf(1, 2, 3, 6), outline.map { it.level })
        assertEquals(listOf("Title", "Section One", "Subsection", "Tiny Heading"), outline.map { it.title })
        assertEquals(outline.sortedBy { it.offset }, outline)
        outline.forEach { item ->
            assertEquals(item.title, state.text.substring(item.offset, item.offset + item.title.length))
        }
    }

    @Test
    fun rawModeUsesCurrentRawMarkdownAndIgnoresFencedCodeBlocks() {
        val raw = buildString {
            appendLine("# First Heading ##")
            appendLine("Body line")
            appendLine("~~~bash")
            appendLine("# inside tilde fence")
            appendLine("~~~")
            appendLine("## Second Heading")
        }
        val state = HyphenTextState("rich placeholder")
        state.currentRawMarkdown = raw

        val outline = state.getHeadingOutline()
        assertEquals(
            listOf(
                HyphenHeadingItem(level = 1, title = "First Heading", offset = 0),
                HyphenHeadingItem(level = 2, title = "Second Heading", offset = raw.indexOf("## Second Heading"))
            ),
            outline
        )
    }

    @Test
    fun scrollToOffsetInRawModeClampsToRawLengthWithoutClobberingRichSelection() {
        val state = HyphenTextState("short")
        state.textFieldState.edit { selection = TextRange(2) }

        val longRaw = "# H1\n" + "a".repeat(80) + "\n## Target"
        val targetOffset = longRaw.indexOf("## Target")
        state.currentRawMarkdown = longRaw

        state.scrollToOffset(targetOffset)

        val jump = state.jumpRequest
        assertNotNull(jump)
        assertEquals(targetOffset, jump.offset)
        assertEquals(TextRange(2), state.textFieldState.selection)
    }
}
