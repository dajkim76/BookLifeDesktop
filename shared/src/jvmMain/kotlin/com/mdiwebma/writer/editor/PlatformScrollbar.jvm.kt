package com.mdiwebma.writer.editor

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuData
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun PlatformVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(scrollState),
        modifier = modifier
    )
}

@Composable
actual fun PlatformHorizontalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    HorizontalScrollbar(
        adapter = rememberScrollbarAdapter(scrollState),
        modifier = modifier
    )
}

@Suppress("UNCHECKED_CAST")
internal actual fun extractPlatformContextMenuItems(
    data: TextContextMenuData
): List<PlatformContextMenuItem> {
    return data.components.mapNotNull { component ->
        try {
            val clazz = component.javaClass
            val label = clazz.getMethod("getLabel").invoke(component) as? String ?: return@mapNotNull null
            val onClick = clazz.getMethod("getOnClick").invoke(component) as? (TextContextMenuSession.() -> Unit)
                ?: return@mapNotNull null
            PlatformContextMenuItem(
                key = component.key,
                label = label,
                onClick = { session -> onClick.invoke(session) }
            )
        } catch (_: Exception) {
            null
        }
    }
}
