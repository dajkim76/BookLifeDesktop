package com.mdiwebma.writer.settings

import androidx.compose.ui.text.font.FontFamily

expect fun listSystemFontFamilies(): List<String>

expect fun createSystemFontFamily(familyName: String): FontFamily?
