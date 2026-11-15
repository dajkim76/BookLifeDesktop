package com.mdiwebma.writer.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.text_size_large
import writer.shared.generated.resources.text_size_normal
import writer.shared.generated.resources.text_size_small
import writer.shared.generated.resources.text_size_very_large
import writer.shared.generated.resources.text_size_very_small

data class EditorTextSizePreset(
    val level: Int,
    val labelRes: StringResource,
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
                labelRes = Res.string.text_size_very_small,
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
                labelRes = Res.string.text_size_small,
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
                labelRes = Res.string.text_size_normal,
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
                labelRes = Res.string.text_size_large,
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
                labelRes = Res.string.text_size_very_large,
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

@Composable
fun EditorTextSizePreset.localizedLabel(): String = stringResource(labelRes)
