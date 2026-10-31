package com.mdiwebma.writer.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuData
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun PlatformVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformHorizontalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier
)

internal data class PlatformContextMenuItem(
    val key: Any,
    val label: String,
    val onClick: (TextContextMenuSession) -> Unit
)

internal expect fun extractPlatformContextMenuItems(
    data: TextContextMenuData
): List<PlatformContextMenuItem>
