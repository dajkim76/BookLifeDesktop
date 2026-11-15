package com.mdiwebma.writer.settings

import androidx.compose.ui.unit.isSpecified
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WriterSettingsTest {
    @Test
    fun loadWindowBoundsReturnsDefaultsWhenEmpty() {
        val writerSettings = WriterSettings(MapSettings())
        val bounds = writerSettings.loadWindowBounds()
        assertNull(bounds.x)
        assertNull(bounds.y)
        assertEquals(WriterSettings.DEFAULT_WINDOW_WIDTH, bounds.width)
        assertEquals(WriterSettings.DEFAULT_WINDOW_HEIGHT, bounds.height)
    }

    @Test
    fun saveAndLoadWindowBoundsPersistsValues() {
        val backing = MapSettings()
        val writerSettings = WriterSettings(backing)
        writerSettings.saveWindowBounds(120f, 80f, 1280f, 840f)

        val reloaded = WriterSettings(backing).loadWindowBounds()
        assertEquals(120f, reloaded.x)
        assertEquals(80f, reloaded.y)
        assertEquals(1280f, reloaded.width)
        assertEquals(840f, reloaded.height)
    }

    @Test
    fun saveWindowBoundsIgnoresInvalidValues() {
        val writerSettings = WriterSettings(MapSettings())
        writerSettings.saveWindowBounds(Float.NaN, 10f, 800f, 600f)
        writerSettings.saveWindowBounds(10f, 10f, 100f, 100f)

        val bounds = writerSettings.loadWindowBounds()
        assertNull(bounds.x)
        assertNull(bounds.y)
        assertEquals(WriterSettings.DEFAULT_WINDOW_WIDTH, bounds.width)
    }

    @Test
    fun textSizeLevelPersistsAndPresetsScaleProportionally() {
        val backing = MapSettings()
        val writerSettings = WriterSettings(backing)
        assertEquals(EditorTextSizePreset.DEFAULT_LEVEL, writerSettings.loadTextSizeLevel())

        writerSettings.saveTextSizeLevel(4)
        assertEquals(4, WriterSettings(backing).loadTextSizeLevel())

        writerSettings.saveTextSizeLevel(99)
        assertEquals(4, WriterSettings(backing).loadTextSizeLevel())

        val presets = EditorTextSizePreset.PRESETS
        assertEquals(5, presets.size)
        for (i in 0 until presets.lastIndex) {
            assert(presets[i].bodyFontSize < presets[i + 1].bodyFontSize)
            assert(presets[i].h1FontSize < presets[i + 1].h1FontSize)
            assert(presets[i].codeBlockFontSize <= presets[i + 1].codeBlockFontSize)
            assert(presets[i].tableFontSize <= presets[i + 1].tableFontSize)
            assert(presets[i].blockquoteFontSize <= presets[i + 1].blockquoteFontSize)
            assertEquals(presets[i].h6FontSize, presets[i].blockquoteFontSize)
        }
        assertEquals(presets.last().h6FontSize, presets.last().blockquoteFontSize)
    }

    @Test
    fun `font family persists and falls back to default`() {
        val backing = MapSettings()
        val writerSettings = WriterSettings(backing)
        assertEquals(EditorFontFamily.Default, writerSettings.loadFontFamily())

        writerSettings.saveFontFamily(EditorFontFamily.SeoulHangang)
        assertEquals(EditorFontFamily.SeoulHangang, WriterSettings(backing).loadFontFamily())

        writerSettings.saveFontFamily(EditorFontFamily.SeoulNamsan)
        assertEquals(EditorFontFamily.SeoulNamsan, WriterSettings(backing).loadFontFamily())

        val systemFont = EditorFontFamily.System("Apple SD Gothic Neo")
        writerSettings.saveFontFamily(systemFont)
        assertEquals(systemFont, WriterSettings(backing).loadFontFamily())

        assertEquals(EditorFontFamily.Default, EditorFontFamily.fromId("unknown_font"))
    }

    @Test
    fun `line height level persists and clamps`() {
        val backing = MapSettings()
        val writerSettings = WriterSettings(backing)
        assertEquals(EditorLineHeightPreset.DEFAULT_LEVEL, writerSettings.loadLineHeightLevel())

        writerSettings.saveLineHeightLevel(0)
        assertEquals(0, WriterSettings(backing).loadLineHeightLevel())

        writerSettings.saveLineHeightLevel(6)
        assertEquals(6, WriterSettings(backing).loadLineHeightLevel())

        writerSettings.saveLineHeightLevel(99)
        assertEquals(6, WriterSettings(backing).loadLineHeightLevel())

        val presets = EditorLineHeightPreset.PRESETS
        assertEquals(7, presets.size)
        assert(!presets[0].lineHeight.isSpecified)
        assertEquals(listOf(1.5f, 1.6f, 1.7f, 1.8f, 1.9f, 2.0f), presets.drop(1).map { it.lineHeight.value })
    }
}
