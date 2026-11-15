package com.mdiwebma.writer.settings

import com.russhwolf.settings.Settings

data class WindowBounds(
    val x: Float?,
    val y: Float?,
    val width: Float,
    val height: Float,
)

class WriterSettings(
    private val settings: Settings = Settings(),
) {
    fun loadWindowBounds(): WindowBounds {
        val hasX = settings.hasKey(KEY_WINDOW_X)
        val hasY = settings.hasKey(KEY_WINDOW_Y)
        val x = if (hasX) settings.getFloat(KEY_WINDOW_X, 0f) else null
        val y = if (hasY) settings.getFloat(KEY_WINDOW_Y, 0f) else null
        val width = settings.getFloat(KEY_WINDOW_WIDTH, DEFAULT_WINDOW_WIDTH)
            .takeIf { it >= MIN_WINDOW_WIDTH } ?: DEFAULT_WINDOW_WIDTH
        val height = settings.getFloat(KEY_WINDOW_HEIGHT, DEFAULT_WINDOW_HEIGHT)
            .takeIf { it >= MIN_WINDOW_HEIGHT } ?: DEFAULT_WINDOW_HEIGHT
        return WindowBounds(
            x = x,
            y = y,
            width = width,
            height = height,
        )
    }

    fun saveWindowBounds(x: Float, y: Float, width: Float, height: Float) {
        if (!x.isFinite() || !y.isFinite() || !width.isFinite() || !height.isFinite()) return
        if (width < MIN_WINDOW_WIDTH || height < MIN_WINDOW_HEIGHT) return
        settings.putFloat(KEY_WINDOW_X, x)
        settings.putFloat(KEY_WINDOW_Y, y)
        settings.putFloat(KEY_WINDOW_WIDTH, width)
        settings.putFloat(KEY_WINDOW_HEIGHT, height)
    }

    companion object {
        private const val KEY_WINDOW_X = "window_x"
        private const val KEY_WINDOW_Y = "window_y"
        private const val KEY_WINDOW_WIDTH = "window_width"
        private const val KEY_WINDOW_HEIGHT = "window_height"

        const val DEFAULT_WINDOW_WIDTH = 1000f
        const val DEFAULT_WINDOW_HEIGHT = 760f
        const val MIN_WINDOW_WIDTH = 360f
        const val MIN_WINDOW_HEIGHT = 240f
    }
}
