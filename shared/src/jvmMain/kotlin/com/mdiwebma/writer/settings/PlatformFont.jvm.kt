package com.mdiwebma.writer.settings

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Typeface
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle

actual fun listSystemFontFamilies(): List<String> {
    return runCatching {
        val fontMgr = FontMgr.default
        val count = fontMgr.familiesCount
        buildSet {
            for (i in 0 until count) {
                val name = fontMgr.getFamilyName(i).trim()
                if (name.isNotEmpty() && !name.startsWith(".")) {
                    add(name)
                }
            }
        }.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }.getOrDefault(emptyList())
}

actual fun createSystemFontFamily(familyName: String): FontFamily? {
    return runCatching {
        val typeface = FontMgr.default.matchFamilyStyle(familyName, FontStyle.NORMAL) ?: return null
        FontFamily(Typeface(typeface, familyName))
    }.getOrNull()
}
