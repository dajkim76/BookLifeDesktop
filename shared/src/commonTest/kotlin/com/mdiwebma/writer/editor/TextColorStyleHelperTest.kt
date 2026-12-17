package com.mdiwebma.writer.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TextColorStyleHelperTest {

    @Test
    fun resolvesBookLinePredefinedStyles() {
        val highlight = assertNotNull(TextColorStyleHelper.getSpanStyle('1'))
        assertEquals(Color(0xFF000000), highlight.color)
        assertEquals(Color(0xFFFFFF00), highlight.background)

        val dangerBox = assertNotNull(TextColorStyleHelper.getSpanStyle('x'))
        assertEquals(Color(0xFFFFFFFF), dangerBox.color)
        assertEquals(Color(0xFFFF0000), dangerBox.background)
        assertEquals(FontWeight.Bold, dangerBox.fontWeight)

        val strikeGray = assertNotNull(TextColorStyleHelper.getSpanStyle('X'))
        assertEquals(Color(0xFF888888), strikeGray.color)
        assertEquals(TextDecoration.LineThrough, strikeGray.textDecoration)

        val underline = assertNotNull(TextColorStyleHelper.getSpanStyle('u'))
        assertEquals(TextDecoration.Underline, underline.textDecoration)

        val hidden = assertNotNull(TextColorStyleHelper.getSpanStyle('t'))
        assertEquals(Color(0x00000000), hidden.color)

        val upperFallback = assertNotNull(TextColorStyleHelper.getSpanStyle('A'))
        assertEquals(Color(0xFFFFC107), upperFallback.background)
    }

    @Test
    fun menuStylesExcludeUnlabeledCodes() {
        val menuCodes = TextColorStyleHelper.getMenuStyles().map { it.colorCode }.toSet()
        assertTrue('r' in menuCodes)
        assertTrue('b' in menuCodes)
        assertTrue('1' in menuCodes)
        assertTrue('2' in menuCodes)
        assertTrue('x' in menuCodes)
        assertTrue('X' in menuCodes)
        assertTrue('t' !in menuCodes)
        assertTrue('0' !in menuCodes)
        assertTrue('u' !in menuCodes)
    }
}
