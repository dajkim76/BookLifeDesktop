package com.mdiwebma.writer.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.line_spacing_default

data class EditorLineHeightPreset(
    val level: Int,
    val lineHeight: TextUnit,
    val labelRes: StringResource? = null,
    val fixedLabel: String? = null,
) {
    companion object {
        const val DEFAULT_LEVEL = 1

        val PRESETS: List<EditorLineHeightPreset> = listOf(
            EditorLineHeightPreset(
                level = 0,
                lineHeight = TextUnit.Unspecified,
                labelRes = Res.string.line_spacing_default,
            ),
            EditorLineHeightPreset(
                level = 1,
                lineHeight = 1.5.em,
                fixedLabel = "1.5",
            ),
            EditorLineHeightPreset(
                level = 2,
                lineHeight = 1.6.em,
                fixedLabel = "1.6",
            ),
            EditorLineHeightPreset(
                level = 3,
                lineHeight = 1.7.em,
                fixedLabel = "1.7",
            ),
            EditorLineHeightPreset(
                level = 4,
                lineHeight = 1.8.em,
                fixedLabel = "1.8",
            ),
            EditorLineHeightPreset(
                level = 5,
                lineHeight = 1.9.em,
                fixedLabel = "1.9",
            ),
            EditorLineHeightPreset(
                level = 6,
                lineHeight = 2.0.em,
                fixedLabel = "2.0",
            ),
        )

        fun fromLevel(level: Int): EditorLineHeightPreset {
            return PRESETS.getOrElse(level.coerceIn(0, PRESETS.lastIndex)) { PRESETS[DEFAULT_LEVEL] }
        }
    }
}

@Composable
fun EditorLineHeightPreset.localizedLabel(): String {
    return labelRes?.let { stringResource(it) } ?: fixedLabel.orEmpty()
}
