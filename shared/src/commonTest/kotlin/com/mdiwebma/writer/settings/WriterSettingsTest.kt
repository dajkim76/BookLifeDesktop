package com.mdiwebma.writer.settings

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
}
