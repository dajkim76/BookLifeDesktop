package com.denser.hyphen.state

import com.denser.hyphen.model.HyphenTextCounts
import com.denser.hyphen.model.MarkupStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class HyphenTextCounterTest {

    @Test
    fun testEmptyDocumentCountsAreAllZero() {
        val state = HyphenTextState("")
        assertEquals(HyphenTextCounts(0, 0, 0, 0), state.getTextCounts())
        assertEquals(HyphenTextCounts(0, 0, 0, 0), HyphenTextCounter.countMarkdown(""))
        assertEquals(HyphenTextCounts(0, 0, 0, 0), HyphenTextCounter.countPlainText(""))
    }

    @Test
    fun testPlainMultilineKoreanAndEnglishCounts() {
        val text = "Hello world\n안녕하세요 세상"
        val state = HyphenTextState(text)
        // "Hello world" (11 chars, 10 non-ws, 2 words) + "안녕하세요 세상" (8 chars, 7 non-ws, 2 words)
        val expected = HyphenTextCounts(
            lineCount = 2,
            wordCount = 4,
            charCount = 19,
            charCountWithoutSpaces = 17,
        )
        assertEquals(expected, state.getTextCounts())
        assertEquals(expected, HyphenTextCounter.countPlainText(text))
    }

    @Test
    fun testCrlfLineBreaksDoNotInflateCharCount() {
        val crlf = "alpha beta\r\ngamma"
        val expected = HyphenTextCounts(
            lineCount = 2,
            wordCount = 3,
            charCount = 15,
            charCountWithoutSpaces = 14,
        )
        assertEquals(expected, HyphenTextCounter.countPlainText(crlf))
        assertEquals(expected, HyphenTextCounter.countMarkdown(crlf))
    }

    @Test
    fun testInlineAndHeadingMarkdownExcluded() {
        val md = "# 제목 1\n**굵게** _기울임_ ~~취소~~ `코드` [네이버](https://naver.com)"
        val state = HyphenTextState(md)
        // Visible lines: "제목 1" (2w,4c,3n), "굵게 기울임 취소 코드 네이버" (5w,16c,12n)
        val expected = HyphenTextCounts(
            lineCount = 2,
            wordCount = 7,
            charCount = 20,
            charCountWithoutSpaces = 15,
        )
        assertEquals(expected, state.getTextCounts())
        assertEquals(expected, HyphenTextCounter.countMarkdown(md))
    }

    @Test
    fun testBlockPrefixesAndNestedIndentExcluded() {
        val md = """
            - [ ] 할 일
                - [x] 완료
              - 항목 하나
            1. 첫째
            >> 2단 인용
        """.trimIndent()
        val state = HyphenTextState(md)
        // Visible lines: "할 일" (2w,3c,2n), "완료" (1w,2c,2n), "항목 하나" (2w,5c,4n), "첫째" (1w,2c,2n), "2단 인용" (2w,5c,4n)
        val expected = HyphenTextCounts(
            lineCount = 5,
            wordCount = 8,
            charCount = 17,
            charCountWithoutSpaces = 14,
        )
        assertEquals(expected, state.getTextCounts())
        assertEquals(expected, HyphenTextCounter.countMarkdown(md))
    }

    @Test
    fun testEmptyCheckboxLineCountsAsEmptyContent() {
        val state = HyphenTextState("- [ ] ")
        assertEquals(
            HyphenTextCounts(lineCount = 1, wordCount = 0, charCount = 0, charCountWithoutSpaces = 0),
            state.getTextCounts(),
        )
    }

    @Test
    fun testHorizontalRuleAndImageExcluded() {
        val md = "첫 줄\n---\n![](https://example.com/a.png)\n![대체텍스트|300x200](b.png)\n둘째 줄"
        val state = HyphenTextState(md)
        val expected = HyphenTextCounts(
            lineCount = 2,
            wordCount = 4,
            charCount = 7,
            charCountWithoutSpaces = 5,
        )
        assertEquals(expected, state.getTextCounts())
        assertEquals(expected, HyphenTextCounter.countMarkdown(md))

        val hrOnly = HyphenTextState("---\n")
        assertEquals(HyphenTextCounts(0, 0, 0, 0), hrOnly.getTextCounts())

        val imageInsertState = HyphenTextState("Hello")
        imageInsertState.insertImage(url = "file:///test.png", alt = "pic", width = 200)
        assertEquals(
            HyphenTextCounts(lineCount = 1, wordCount = 1, charCount = 5, charCountWithoutSpaces = 5),
            imageInsertState.getTextCounts(),
        )
    }

    @Test
    fun testCodeBlockPreservesCodeSyntaxCharactersButExcludesFences() {
        val md = "```kotlin\n# not heading\n- item\n---\n```"
        val state = HyphenTextState(md)
        // Inside code block: "# not heading" (3w,13c,11n), "- item" (2w,6c,5n), "---" (1w,3c,3n)
        val expected = HyphenTextCounts(
            lineCount = 3,
            wordCount = 6,
            charCount = 22,
            charCountWithoutSpaces = 19,
        )
        assertEquals(expected, state.getTextCounts())
        assertEquals(expected, HyphenTextCounter.countMarkdown(md))

        val emptyCode = HyphenTextState("```kotlin\n\n```")
        assertEquals(HyphenTextCounts(0, 0, 0, 0), emptyCode.getTextCounts())
    }

    @Test
    fun testTableCountsCellsWithoutDelimitersIncludingMultilineCells() {
        val populated = "| 이름 | 점수 |\n| --- | --- |\n| 민수 | 100 |\n| 영희 | 95<br>보너스 |"
        val state = HyphenTextState(populated)
        // Visible lines: "이름 점수" (2w,5c,4n), "민수 100" (2w,6c,5n), "영희 95" (2w,5c,4n), "보너스" (1w,3c,3n)
        val expected = HyphenTextCounts(
            lineCount = 4,
            wordCount = 7,
            charCount = 19,
            charCountWithoutSpaces = 16,
        )
        assertEquals(expected, state.getTextCounts())
        assertEquals(expected, HyphenTextCounter.countMarkdown(populated))

        val emptyTable = HyphenTextState()
        emptyTable.insertTable(rows = 2, cols = 2)
        val emptyCounts = emptyTable.getTextCounts()
        assertEquals(0, emptyCounts.wordCount)
        assertEquals(0, emptyCounts.charCount)
        assertEquals(0, emptyCounts.charCountWithoutSpaces)
    }

    @Test
    fun testInteractiveStateEditingProducesAccurateCounts() {
        val state = HyphenTextState()
        state.insertText("Title")
        state.toggleStyle(MarkupStyle.H1)
        state.insertText("\n")
        state.toggleStyle(MarkupStyle.CheckboxUnchecked)
        state.insertText("todo one")

        assertEquals(
            HyphenTextCounts(lineCount = 2, wordCount = 3, charCount = 13, charCountWithoutSpaces = 12),
            state.getTextCounts(),
        )
    }

    @Test
    fun testRawMarkdownOverrideInState() {
        val state = HyphenTextState("initial")
        state.currentRawMarkdown = "# 제목\n본문 하나 둘"
        val expected = HyphenTextCounts(
            lineCount = 2,
            wordCount = 4,
            charCount = 9,
            charCountWithoutSpaces = 7,
        )
        assertEquals(expected, state.getTextCounts())
    }
}
