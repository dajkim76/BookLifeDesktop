package com.mdiwebma.writer.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuData
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    // Android uses system touch scrolling
}

@Composable
actual fun PlatformHorizontalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    // Android uses system touch scrolling
}

internal actual fun extractPlatformContextMenuItems(
    data: TextContextMenuData
): List<PlatformContextMenuItem> {
    return data.components.filterIsInstance<TextContextMenuItem>().map { item ->
        PlatformContextMenuItem(
            key = item.key,
            label = item.label,
            onClick = { session -> item.onClick.invoke(session) }
        )
    }
}
