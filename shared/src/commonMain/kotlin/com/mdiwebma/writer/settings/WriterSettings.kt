package com.mdiwebma.writer.settings

import com.russhwolf.settings.Settings

data class WindowBounds(
    val x: Float?,
    val y: Float?,
    val width: Float,
    val height: Float,
)

data class PersistedTab(
    val id: String,
    val title: String,
    val filePath: String? = null,
    val draftFileName: String? = null,
    val isDirty: Boolean = false,
    val lastLoadedModifiedTime: Long? = null,
)

data class PersistedTabsState(
    val tabs: List<PersistedTab> = emptyList(),
    val selectedTabId: String? = null,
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

    fun loadTabsState(): PersistedTabsState {
        val raw = settings.getString(KEY_TABS_LIST, "")
        val tabs = if (raw.isEmpty()) {
            emptyList()
        } else {
            raw.split('\n').mapNotNull { line ->
                if (line.isEmpty()) return@mapNotNull null
                val cols = line.split('\t')
                if (cols.size < 5) return@mapNotNull null
                PersistedTab(
                    id = decodeField(cols[0]) ?: return@mapNotNull null,
                    title = decodeField(cols[1]) ?: "Untitled",
                    filePath = decodeField(cols[2]),
                    draftFileName = decodeField(cols[3]),
                    isDirty = cols[4] == "1",
                    lastLoadedModifiedTime = cols.getOrNull(5)?.toLongOrNull(),
                )
            }
        }
        val selectedId = settings.getStringOrNull(KEY_SELECTED_TAB_ID)
        return PersistedTabsState(tabs = tabs, selectedTabId = selectedId)
    }

    fun saveTabsState(state: PersistedTabsState) {
        val serialized = state.tabs.joinToString("\n") { tab ->
            listOf(
                encodeField(tab.id),
                encodeField(tab.title),
                encodeField(tab.filePath),
                encodeField(tab.draftFileName),
                if (tab.isDirty) "1" else "0",
                tab.lastLoadedModifiedTime?.toString().orEmpty(),
            ).joinToString("\t")
        }
        settings.putString(KEY_TABS_LIST, serialized)
        val selected = state.selectedTabId
        if (selected != null) {
            settings.putString(KEY_SELECTED_TAB_ID, selected)
        } else {
            settings.remove(KEY_SELECTED_TAB_ID)
        }
    }

    fun loadRecentFiles(): List<String> {
        val raw = settings.getString(KEY_RECENT_FILES, "")
        if (raw.isEmpty()) return emptyList()
        return raw.split('\n').mapNotNull { decodeField(it) }.filter { it.isNotBlank() }
    }

    fun addRecentFile(path: String, maxItems: Int = MAX_RECENT_FILES) {
        if (path.isBlank()) return
        val updated = buildList {
            add(path)
            for (item in loadRecentFiles()) {
                if (item != path && size < maxItems) {
                    add(item)
                }
            }
        }
        settings.putString(KEY_RECENT_FILES, updated.joinToString("\n") { encodeField(it) })
    }

    fun clearRecentFiles() {
        settings.remove(KEY_RECENT_FILES)
    }

    fun loadTextSizeLevel(): Int {
        return settings.getInt(KEY_TEXT_SIZE_LEVEL, EditorTextSizePreset.DEFAULT_LEVEL)
            .coerceIn(0, EditorTextSizePreset.PRESETS.lastIndex)
    }

    fun saveTextSizeLevel(level: Int) {
        settings.putInt(KEY_TEXT_SIZE_LEVEL, level.coerceIn(0, EditorTextSizePreset.PRESETS.lastIndex))
    }

    fun loadFontFamily(): EditorFontFamily {
        val id = settings.getStringOrNull(KEY_FONT_FAMILY)
        return EditorFontFamily.fromId(id)
    }

    fun saveFontFamily(fontFamily: EditorFontFamily) {
        settings.putString(KEY_FONT_FAMILY, fontFamily.id)
    }

    fun loadLineHeightLevel(): Int {
        return settings.getInt(KEY_LINE_HEIGHT_LEVEL, EditorLineHeightPreset.DEFAULT_LEVEL)
            .coerceIn(0, EditorLineHeightPreset.PRESETS.lastIndex)
    }

    fun saveLineHeightLevel(level: Int) {
        settings.putInt(KEY_LINE_HEIGHT_LEVEL, level.coerceIn(0, EditorLineHeightPreset.PRESETS.lastIndex))
    }

    fun loadViewerFontFamily(): EditorFontFamily {
        val id = settings.getStringOrNull(KEY_VIEWER_FONT_FAMILY)
        return EditorFontFamily.fromId(id)
    }

    fun saveViewerFontFamily(fontFamily: EditorFontFamily) {
        settings.putString(KEY_VIEWER_FONT_FAMILY, fontFamily.id)
    }

    fun loadViewerLineHeightLevel(): Int {
        return settings.getInt(KEY_VIEWER_LINE_HEIGHT_LEVEL, EditorLineHeightPreset.DEFAULT_LEVEL)
            .coerceIn(0, EditorLineHeightPreset.PRESETS.lastIndex)
    }

    fun saveViewerLineHeightLevel(level: Int) {
        settings.putInt(KEY_VIEWER_LINE_HEIGHT_LEVEL, level.coerceIn(0, EditorLineHeightPreset.PRESETS.lastIndex))
    }

    private fun encodeField(value: String?): String {
        if (value == null) return NULL_MARKER
        return buildString(value.length + 1) {
            append('V')
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '\t' -> append("\\t")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    else -> append(ch)
                }
            }
        }
    }

    private fun decodeField(raw: String): String? {
        if (raw == NULL_MARKER || raw.isEmpty()) return null
        val body = if (raw.startsWith('V')) raw.substring(1) else raw
        val out = StringBuilder(body.length)
        var i = 0
        while (i < body.length) {
            val ch = body[i]
            if (ch == '\\' && i + 1 < body.length) {
                when (body[i + 1]) {
                    '\\' -> out.append('\\')
                    't' -> out.append('\t')
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    else -> out.append(body[i + 1])
                }
                i += 2
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }

    companion object {
        private const val KEY_WINDOW_X = "window_x"
        private const val KEY_WINDOW_Y = "window_y"
        private const val KEY_WINDOW_WIDTH = "window_width"
        private const val KEY_WINDOW_HEIGHT = "window_height"
        private const val KEY_TABS_LIST = "tabs_list"
        private const val KEY_SELECTED_TAB_ID = "selected_tab_id"
        private const val KEY_RECENT_FILES = "recent_files"
        private const val KEY_TEXT_SIZE_LEVEL = "text_size_level"
        private const val KEY_FONT_FAMILY = "editor_font_family"
        private const val KEY_LINE_HEIGHT_LEVEL = "line_height_level"
        private const val KEY_VIEWER_FONT_FAMILY = "viewer_font_family"
        private const val KEY_VIEWER_LINE_HEIGHT_LEVEL = "viewer_line_height_level"
        private const val NULL_MARKER = "N"

        const val DEFAULT_WINDOW_WIDTH = 1000f
        const val DEFAULT_WINDOW_HEIGHT = 760f
        const val MIN_WINDOW_WIDTH = 360f
        const val MIN_WINDOW_HEIGHT = 240f
        const val MAX_RECENT_FILES = 10
    }
}
