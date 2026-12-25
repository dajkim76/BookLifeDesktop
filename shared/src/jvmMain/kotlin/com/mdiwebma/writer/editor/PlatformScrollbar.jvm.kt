package com.mdiwebma.writer.editor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuData
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun themedScrollbarStyle(isScrolling: Boolean = false): ScrollbarStyle {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val unhoverAlpha by animateFloatAsState(
        targetValue = if (isScrolling) 0.35f else 0f,
        animationSpec = tween(durationMillis = if (isScrolling) 100 else 600),
    )
    return remember(onSurface, unhoverAlpha) {
        ScrollbarStyle(
            minimalHeight = 24.dp,
            thickness = 7.dp,
            shape = RoundedCornerShape(4.dp),
            hoverDurationMillis = 300,
            unhoverColor = onSurface.copy(alpha = unhoverAlpha),
            hoverColor = onSurface.copy(alpha = 0.58f),
        )
    }
}

@Composable
actual fun PlatformVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(scrollState),
        modifier = modifier,
        style = themedScrollbarStyle(isScrolling = scrollState.isScrollInProgress),
    )
}

@Composable
actual fun PlatformHorizontalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier
) {
    HorizontalScrollbar(
        adapter = rememberScrollbarAdapter(scrollState),
        modifier = modifier,
        style = themedScrollbarStyle(isScrolling = scrollState.isScrollInProgress),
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
