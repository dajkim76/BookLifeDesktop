package com.mdiwebma.writer.settings

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

data class EditorTextSizePreset(
    val level: Int,
    val label: String,
    val bodyFontSize: TextUnit,
    val h1FontSize: TextUnit,
    val h2FontSize: TextUnit,
    val h3FontSize: TextUnit,
    val h4FontSize: TextUnit,
    val h5FontSize: TextUnit,
    val h6FontSize: TextUnit,
    val blockquoteFontSize: TextUnit,
    val codeBlockFontSize: TextUnit,
    val tableFontSize: TextUnit,
) {
    companion object {
        const val DEFAULT_LEVEL = 2

        val PRESETS: List<EditorTextSizePreset> = listOf(
            EditorTextSizePreset(
                level = 0,
                label = "매우 작게",
                bodyFontSize = 14.sp,
                h1FontSize = 20.sp,
                h2FontSize = 18.sp,
                h3FontSize = 16.sp,
                h4FontSize = 15.sp,
                h5FontSize = 14.5.sp,
                h6FontSize = 14.sp,
                blockquoteFontSize = 14.sp,
                codeBlockFontSize = 14.sp,
                tableFontSize = 14.sp,
            ),
            EditorTextSizePreset(
                level = 1,
                label = "작게",
                bodyFontSize = 17.sp,
                h1FontSize = 23.sp,
                h2FontSize = 20.sp,
                h3FontSize = 18.sp,
                h4FontSize = 17.sp,
                h5FontSize = 16.sp,
                h6FontSize = 15.sp,
                blockquoteFontSize = 15.sp,
                codeBlockFontSize = 15.sp,
                tableFontSize = 15.sp,
            ),
            EditorTextSizePreset(
                level = 2,
                label = "보통",
                bodyFontSize = 20.sp,
                h1FontSize = 26.sp,
                h2FontSize = 22.sp,
                h3FontSize = 19.sp,
                h4FontSize = 18.sp,
                h5FontSize = 17.sp,
                h6FontSize = 16.sp,
                blockquoteFontSize = 16.sp,
                codeBlockFontSize = 16.sp,
                tableFontSize = 16.sp,
            ),
            EditorTextSizePreset(
                level = 3,
                label = "크게",
                bodyFontSize = 23.sp,
                h1FontSize = 30.sp,
                h2FontSize = 26.sp,
                h3FontSize = 22.sp,
                h4FontSize = 21.sp,
                h5FontSize = 19.5.sp,
                h6FontSize = 18.sp,
                blockquoteFontSize = 18.sp,
                codeBlockFontSize = 18.sp,
                tableFontSize = 18.sp,
            ),
            EditorTextSizePreset(
                level = 4,
                label = "매우 크게",
                bodyFontSize = 26.sp,
                h1FontSize = 34.sp,
                h2FontSize = 29.sp,
                h3FontSize = 25.sp,
                h4FontSize = 23.sp,
                h5FontSize = 21.5.sp,
                h6FontSize = 20.sp,
                blockquoteFontSize = 20.sp,
                codeBlockFontSize = 20.sp,
                tableFontSize = 20.sp,
            ),
        )

        fun fromLevel(level: Int): EditorTextSizePreset {
            return PRESETS.getOrElse(level.coerceIn(0, PRESETS.lastIndex)) { PRESETS[DEFAULT_LEVEL] }
        }
    }
}
