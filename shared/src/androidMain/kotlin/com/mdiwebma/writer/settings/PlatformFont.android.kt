package com.mdiwebma.writer.settings

import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily

actual fun listSystemFontFamilies(): List<String> {
    return listOf("sans-serif", "serif", "monospace")
}

actual fun createSystemFontFamily(familyName: String): FontFamily? {
    return runCatching {
        FontFamily(Typeface.create(familyName, Typeface.NORMAL))
    }.getOrNull()
}
