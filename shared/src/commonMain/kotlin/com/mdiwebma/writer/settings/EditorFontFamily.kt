package com.mdiwebma.writer.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.font_default
import writer.shared.generated.resources.font_seoul_hangang
import writer.shared.generated.resources.font_seoul_namsan
import writer.shared.generated.resources.seoul_hangang_l
import writer.shared.generated.resources.seoul_namsan_l

sealed interface EditorFontFamily {
    val id: String

    data object Default : EditorFontFamily {
        override val id: String = "default"
    }

    data object SeoulHangang : EditorFontFamily {
        override val id: String = "seoul_hangang"
    }

    data object SeoulNamsan : EditorFontFamily {
        override val id: String = "seoul_namsan"
    }

    data class System(val familyName: String) : EditorFontFamily {
        override val id: String = "$SYSTEM_PREFIX$familyName"
    }

    companion object {
        private const val SYSTEM_PREFIX = "system:"
        val BUILTIN_OPTIONS: List<EditorFontFamily> = listOf(Default, SeoulHangang, SeoulNamsan)

        fun fromId(id: String?): EditorFontFamily {
            if (id.isNullOrBlank()) return Default
            BUILTIN_OPTIONS.firstOrNull { it.id == id }?.let { return it }
            if (id.startsWith(SYSTEM_PREFIX)) {
                val name = id.removePrefix(SYSTEM_PREFIX)
                if (name.isNotBlank()) return System(name)
            }
            return Default
        }
    }
}

@Composable
fun EditorFontFamily.toComposeFontFamily(): FontFamily {
    return when (this) {
        EditorFontFamily.Default -> FontFamily.Default
        EditorFontFamily.SeoulHangang -> FontFamily(Font(Res.font.seoul_hangang_l))
        EditorFontFamily.SeoulNamsan -> FontFamily(Font(Res.font.seoul_namsan_l))
        is EditorFontFamily.System -> remember(familyName) {
            createSystemFontFamily(familyName) ?: FontFamily.Default
        }
    }
}

@Composable
fun EditorFontFamily.localizedLabel(): String {
    return when (this) {
        EditorFontFamily.Default -> stringResource(Res.string.font_default)
        EditorFontFamily.SeoulHangang -> stringResource(Res.string.font_seoul_hangang)
        EditorFontFamily.SeoulNamsan -> stringResource(Res.string.font_seoul_namsan)
        is EditorFontFamily.System -> familyName
    }
}
