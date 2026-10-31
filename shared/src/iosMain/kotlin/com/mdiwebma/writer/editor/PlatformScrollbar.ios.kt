package com.mdiwebma.writer.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuData
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    // iOS uses native touch scrolling
}

@Composable
actual fun PlatformHorizontalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    // iOS uses native touch scrolling
}

internal actual fun extractPlatformContextMenuItems(
    data: TextContextMenuData
): List<PlatformContextMenuItem> = emptyList()
