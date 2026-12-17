package com.mdiwebma.booklife.ui

import androidx.compose.runtime.Composable
import com.mdiwebma.booklife.data.BookLifeConst
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_language_en
import writer.shared.generated.resources.bl_language_ko
import writer.shared.generated.resources.bl_language_system
import writer.shared.generated.resources.bl_nav_book_notes
import writer.shared.generated.resources.bl_nav_bookshelf
import writer.shared.generated.resources.bl_nav_calendar
import writer.shared.generated.resources.bl_nav_category
import writer.shared.generated.resources.bl_nav_diary
import writer.shared.generated.resources.bl_nav_images
import writer.shared.generated.resources.bl_nav_planning
import writer.shared.generated.resources.bl_nav_report
import writer.shared.generated.resources.bl_nav_writing
import writer.shared.generated.resources.bl_read_state_done
import writer.shared.generated.resources.bl_read_state_none
import writer.shared.generated.resources.bl_read_state_reading
import writer.shared.generated.resources.bl_read_state_ready
import writer.shared.generated.resources.bl_read_state_stop
import writer.shared.generated.resources.bl_theme_dark
import writer.shared.generated.resources.bl_theme_light
import writer.shared.generated.resources.bl_theme_system

@Composable
fun readStateLabelRes(state: String): String = when (state) {
    BookLifeConst.READ_STATE_READING -> stringResource(Res.string.bl_read_state_reading)
    BookLifeConst.READ_STATE_DONE -> stringResource(Res.string.bl_read_state_done)
    BookLifeConst.READ_STATE_READY -> stringResource(Res.string.bl_read_state_ready)
    BookLifeConst.READ_STATE_STOP -> stringResource(Res.string.bl_read_state_stop)
    else -> stringResource(Res.string.bl_read_state_none)
}

@Composable
fun NavSection.labelRes(): String = when (this) {
    NavSection.BOOKSHELF -> stringResource(Res.string.bl_nav_bookshelf)
    NavSection.CALENDAR -> stringResource(Res.string.bl_nav_calendar)
    NavSection.DIARY -> stringResource(Res.string.bl_nav_diary)
    NavSection.WRITING -> stringResource(Res.string.bl_nav_writing)
    NavSection.BOOK_NOTES -> stringResource(Res.string.bl_nav_book_notes)
    NavSection.REPORT -> stringResource(Res.string.bl_nav_report)
    NavSection.PLANNING -> stringResource(Res.string.bl_nav_planning)
    NavSection.IMAGES -> stringResource(Res.string.bl_nav_images)
    NavSection.CATEGORY -> stringResource(Res.string.bl_nav_category)
}

@Composable
fun ThemePreference.labelRes(): String = when (this) {
    ThemePreference.SYSTEM -> stringResource(Res.string.bl_theme_system)
    ThemePreference.LIGHT -> stringResource(Res.string.bl_theme_light)
    ThemePreference.DARK -> stringResource(Res.string.bl_theme_dark)
}

@Composable
fun LanguagePreference.labelRes(): String = when (this) {
    LanguagePreference.SYSTEM -> stringResource(Res.string.bl_language_system)
    LanguagePreference.EN -> stringResource(Res.string.bl_language_en)
    LanguagePreference.KO -> stringResource(Res.string.bl_language_ko)
}
