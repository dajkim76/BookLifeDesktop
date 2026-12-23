package com.mdiwebma.writer.editor

import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em

class TextColorStyle(
    val colorCode: Char,
    val textColor: Long,
    val menuText: String,
    val bgColor: Long? = null,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrike: Boolean = false,
    val isBigSize: Boolean = false,
)

object TextColorStyleHelper {
    private val predefinedStyles = listOf(
        // Special / Grayscale
        TextColorStyle('t', 0x00000000, ""),
        TextColorStyle('0', 0xFF000000, ""),
        TextColorStyle('d', 0xFF444444, ""),
        TextColorStyle('n', 0xFF888888, ""),
        TextColorStyle('l', 0xFFCCCCCC, ""),

        // Colors
        TextColorStyle('r', 0xFFFF0000, "Red Text"),
        TextColorStyle('g', 0xFF00FF00, ""),
        TextColorStyle('b', 0xFF2D328D, "blue"),
        TextColorStyle('y', 0xFFFFFF00, ""),
        TextColorStyle('c', 0xFF00FFFF, ""),
        TextColorStyle('a', 0xFFFFC107, "Amber Text"),
        TextColorStyle('p', 0xFF800080, ""),
        TextColorStyle('o', 0xFFFF4D00, "Orange Text"),

        // Combined / Preset styles
        TextColorStyle('u', 0xFF000000, "", isUnderline = true),
        TextColorStyle('1', 0xFF000000, "Highlight", bgColor = 0xFFFFFF00),
        TextColorStyle('2', 0xFFFFFFFF, "text: white, bg: black", bgColor = 0xFF000000),
        TextColorStyle('x', 0xFFFFFFFF, "white text, red bg, bold style", bgColor = 0xFFFF0000, isBold = true),
        TextColorStyle('X', 0xFF888888, "normal gray text, strike style", isStrike = true),

        // Custom Writing Styles (overrides m/w from basic colors, matching BookLine PREDEFINED)
        TextColorStyle('m', 0xFF757575, "Muted"),
        TextColorStyle('e', 0xFFD32F2F, "Error", bgColor = 0xFFFFEBEE, isBold = true),
        TextColorStyle('s', 0xFF2E7D32, "Success", bgColor = 0xFFE8F5E9, isBold = true),
        TextColorStyle('i', 0xFF1565C0, "Info", bgColor = 0xFFE3F2FD, isBold = true),
        TextColorStyle('w', 0xFFE65100, "Warning", bgColor = 0xFFFFF3E0, isBold = true),
        TextColorStyle('h', 0xFFFFFFFF, "Badge", bgColor = 0xFF616161, isBold = true),
    )

    fun getMenuStyles(): List<TextColorStyle> = predefinedStyles.filter { it.menuText.isNotEmpty() }

    fun getStyle(colorCode: Char): TextColorStyle? {
        return predefinedStyles.find { it.colorCode == colorCode }
    }

    fun getSpanStyle(colorCode: Char): SpanStyle? {
        val style = getStyle(colorCode)
        if (colorCode.isUpperCase() && style == null) {
            val lowerStyle = getStyle(colorCode.lowercaseChar())
            if (lowerStyle != null) {
                return SpanStyle(
                    background = ComposeColor(lowerStyle.textColor)
                )
            }
        }

        if (style != null) {
            val textDecoration = when {
                style.isUnderline && style.isStrike -> TextDecoration.combine(
                    listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                )
                style.isUnderline -> TextDecoration.Underline
                style.isStrike -> TextDecoration.LineThrough
                else -> null
            }

            return SpanStyle(
                color = ComposeColor(style.textColor),
                background = style.bgColor?.let { ComposeColor(it) } ?: ComposeColor.Unspecified,
                fontWeight = if (style.isBold) FontWeight.Bold else null,
                fontStyle = if (style.isItalic) FontStyle.Italic else null,
                fontSize = if (style.isBigSize) 1.2.em else androidx.compose.ui.unit.TextUnit.Unspecified,
                textDecoration = textDecoration
            )
        }

        return null
    }

    fun getCssStyle(colorCode: Char): String? {
        val style = getStyle(colorCode)
        if (colorCode.isUpperCase() && style == null) {
            val lowerStyle = getStyle(colorCode.lowercaseChar()) ?: return null
            return "background-color:${lowerStyle.textColor.toCssColor()};"
        }
        style ?: return null
        return buildList {
            val alpha = (style.textColor ushr 24) and 0xFF
            if (alpha > 0) add("color:${style.textColor.toCssColor()}")
            style.bgColor?.let { add("background-color:${it.toCssColor()}") }
            if (style.isBold) add("font-weight:bold")
            if (style.isItalic) add("font-style:italic")
            val decorations = buildList {
                if (style.isUnderline) add("underline")
                if (style.isStrike) add("line-through")
            }
            if (decorations.isNotEmpty()) add("text-decoration:${decorations.joinToString(" ")}")
            if (style.isBigSize) add("font-size:1.2em")
        }.joinToString(";")
    }

    private fun Long.toCssColor(): String {
        val rgb = (this and 0xFFFFFFL).toInt()
        val hex = rgb.toString(16).padStart(6, '0')
        val alpha = ((this ushr 24) and 0xFFL).toInt()
        return if (alpha == 0xFF) {
            "#$hex"
        } else {
            val r = (rgb ushr 16) and 0xFF
            val g = (rgb ushr 8) and 0xFF
            val b = rgb and 0xFF
            val a = ((alpha / 255.0) * 100.0).toInt() / 100.0
            "rgba($r,$g,$b,$a)"
        }
    }
}

fun renderBookLineMarkdownToHtml(
    markdown: String,
    imageSrcResolver: (String) -> String = { it },
): String = com.denser.hyphen.markdown.HyphenMarkdownHtmlRenderer.render(
    markdown = markdown,
    customColorCssResolver = { colorCode -> TextColorStyleHelper.getCssStyle(colorCode) },
    imageSrcResolver = imageSrcResolver,
)
