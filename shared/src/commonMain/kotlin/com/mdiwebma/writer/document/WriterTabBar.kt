package com.mdiwebma.writer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.action_save
import writer.shared.generated.resources.hyphen_cancel
import writer.shared.generated.resources.menu_save
import writer.shared.generated.resources.menu_save_as
import writer.shared.generated.resources.reload_external_change_keep
import writer.shared.generated.resources.reload_external_change_message
import writer.shared.generated.resources.reload_external_change_reload
import writer.shared.generated.resources.reload_external_change_title
import writer.shared.generated.resources.unsaved_changes_discard
import writer.shared.generated.resources.unsaved_changes_message
import writer.shared.generated.resources.unsaved_changes_title
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

private val DirtyDotColor = Color(0xFF4CAF50)
private val TabSpacing = 4.dp

@Composable
fun WriterTabBar(
    tabs: List<TabDocument>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onMoveTab: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onSaveTab: ((String) -> Unit)? = null,
    onSaveTabAs: ((String) -> Unit)? = null,
    canReloadTab: (TabDocument) -> Boolean = { false },
    onReloadTab: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tabBounds = remember { mutableStateMapOf<String, Pair<Float, Int>>() }
    var draggedTabId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    var contextMenuTabId by remember { mutableStateOf<String?>(null) }
    val currentTabs by rememberUpdatedState(tabs)
    val currentOnMoveTab by rememberUpdatedState(onMoveTab)
    val currentOnCloseTab by rememberUpdatedState(onCloseTab)
    val currentOnSaveTab by rememberUpdatedState(onSaveTab)
    val currentOnSaveTabAs by rememberUpdatedState(onSaveTabAs)
    val currentCanReloadTab by rememberUpdatedState(canReloadTab)
    val currentOnReloadTab by rememberUpdatedState(onReloadTab)
    val spacingPx = with(LocalDensity.current) { TabSpacing.toPx() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TabSpacing),
    ) {
        tabs.forEach { tab ->
            key(tab.id) {
                val isActive = tab.id == activeTabId
                val isDragging = tab.id == draggedTabId
                val containerColor = if (isActive) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                }
                val contentColor = if (isActive) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }

                Box(
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (isDragging) dragOffsetX else 0f
                        }
                        .onGloballyPositioned { coords ->
                            tabBounds[tab.id] = coords.positionInParent().x to coords.size.width
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .widthIn(min = 84.dp, max = 200.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(containerColor)
                            .focusProperties { canFocus = false }
                            .pointerInput(tab.id) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        if (event.type == PointerEventType.Press) {
                                            when {
                                                event.buttons.isTertiaryPressed -> {
                                                    event.changes.forEach { it.consume() }
                                                    currentOnCloseTab(tab.id)
                                                }
                                                event.buttons.isSecondaryPressed -> {
                                                    val hasContextMenu = currentOnSaveTab != null ||
                                                        currentOnSaveTabAs != null ||
                                                        currentOnReloadTab != null
                                                    if (hasContextMenu) {
                                                        event.changes.forEach { it.consume() }
                                                        contextMenuTabId = tab.id
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            .pointerInput(tab.id) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        draggedTabId = tab.id
                                        dragOffsetX = 0f
                                    },
                                    onDragEnd = {
                                        draggedTabId = null
                                        dragOffsetX = 0f
                                    },
                                    onDragCancel = {
                                        draggedTabId = null
                                        dragOffsetX = 0f
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetX += dragAmount
                                        val list = currentTabs
                                        val currentIndex = list.indexOfFirst { it.id == tab.id }
                                        val bounds = tabBounds[tab.id] ?: return@detectHorizontalDragGestures
                                        if (currentIndex < 0) return@detectHorizontalDragGestures
                                        val center = bounds.first + bounds.second / 2f + dragOffsetX

                                        if (dragOffsetX > 0f && currentIndex < list.lastIndex) {
                                            val nextTab = list[currentIndex + 1]
                                            val nextBounds = tabBounds[nextTab.id]
                                            if (nextBounds != null && center > nextBounds.first + nextBounds.second / 2f) {
                                                currentOnMoveTab(currentIndex, currentIndex + 1)
                                                dragOffsetX -= (nextBounds.second + spacingPx)
                                            }
                                        } else if (dragOffsetX < 0f && currentIndex > 0) {
                                            val prevTab = list[currentIndex - 1]
                                            val prevBounds = tabBounds[prevTab.id]
                                            if (prevBounds != null && center < prevBounds.first + prevBounds.second / 2f) {
                                                currentOnMoveTab(currentIndex, currentIndex - 1)
                                                dragOffsetX += (prevBounds.second + spacingPx)
                                            }
                                        }
                                    },
                                )
                            }
                            .clickable { onSelectTab(tab.id) }
                            .padding(start = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (tab.isDirty) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(DirtyDotColor)
                                    .semantics {
                                        contentDescription = "Unsaved changes: ${tab.title}"
                                    }
                            )
                        }
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .focusProperties { canFocus = false }
                                .clickable { onCloseTab(tab.id) }
                                .semantics { contentDescription = "Close ${tab.title}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "×",
                                fontSize = 14.sp,
                                color = contentColor.copy(alpha = 0.8f),
                            )
                        }
                    }

                    val saveAction = currentOnSaveTab
                    val saveAsAction = currentOnSaveTabAs
                    val reloadAction = currentOnReloadTab
                    val hasContextMenu = saveAction != null || saveAsAction != null || reloadAction != null
                    DropdownMenu(
                        expanded = contextMenuTabId == tab.id && hasContextMenu,
                        onDismissRequest = { contextMenuTabId = null },
                    ) {
                        if (saveAction != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.menu_save)) },
                                onClick = {
                                    contextMenuTabId = null
                                    saveAction.invoke(tab.id)
                                },
                            )
                        }
                        if (saveAsAction != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.menu_save_as)) },
                                onClick = {
                                    contextMenuTabId = null
                                    saveAsAction.invoke(tab.id)
                                },
                            )
                        }
                        if (reloadAction != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.reload_external_change_reload)) },
                                enabled = currentCanReloadTab(tab),
                                onClick = {
                                    contextMenuTabId = null
                                    reloadAction.invoke(tab.id)
                                },
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .focusProperties { canFocus = false }
                .clickable(onClick = onNewTab)
                .semantics { contentDescription = "New Tab" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun UnsavedChangesDialog(
    tabTitle: String,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(Res.string.unsaved_changes_title)) },
        text = { Text(stringResource(Res.string.unsaved_changes_message, tabTitle)) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(Res.string.hyphen_cancel))
                }
                TextButton(onClick = onDiscard) {
                    Text(stringResource(Res.string.unsaved_changes_discard))
                }
                Button(onClick = onSave) {
                    Text(stringResource(Res.string.action_save))
                }
            }
        },
    )
}

@Composable
fun ExternalFileChangedDialog(
    tabTitle: String,
    onReload: () -> Unit,
    onKeep: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(Res.string.reload_external_change_title)) },
        text = { Text(stringResource(Res.string.reload_external_change_message, tabTitle)) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onKeep) {
                    Text(stringResource(Res.string.reload_external_change_keep))
                }
                Button(onClick = onReload) {
                    Text(stringResource(Res.string.reload_external_change_reload))
                }
            }
        },
    )
}
