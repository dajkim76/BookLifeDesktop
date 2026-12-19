package com.mdiwebma.booklife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import com.mdiwebma.booklife.data.BookLifePaths
import com.russhwolf.settings.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.awt.Dimension

private val dialogSizePrefs: Settings by lazy { BookLifePaths.createAppSettings() }

internal fun loadSavedDialogSize(
    prefKeyPrefix: String,
    defaultWidth: Float,
    defaultHeight: Float,
    minWidth: Float,
    minHeight: Float,
): Pair<Float, Float> {
    val w = dialogSizePrefs.getFloat("${prefKeyPrefix}_w", defaultWidth)
        .takeIf { it.isFinite() && it >= minWidth } ?: defaultWidth
    val h = dialogSizePrefs.getFloat("${prefKeyPrefix}_h", defaultHeight)
        .takeIf { it.isFinite() && it >= minHeight } ?: defaultHeight
    return w to h
}

internal fun saveDialogSize(
    prefKeyPrefix: String,
    width: Float,
    height: Float,
    minWidth: Float,
    minHeight: Float,
) {
    if (!width.isFinite() || !height.isFinite()) return
    if (width < minWidth || height < minHeight) return
    dialogSizePrefs.putFloat("${prefKeyPrefix}_w", width)
    dialogSizePrefs.putFloat("${prefKeyPrefix}_h", height)
}

@Composable
fun ResizableBookLifeDialogWindow(
    title: String,
    prefKeyPrefix: String,
    defaultWidth: Dp = 640.dp,
    defaultHeight: Dp = 520.dp,
    minWidth: Dp = 440.dp,
    minHeight: Dp = 360.dp,
    onPreviewKeyEvent: (KeyEvent) -> Boolean = { false },
    onCloseRequest: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val parentColorScheme = MaterialTheme.colorScheme
    val parentDensity = LocalDensity.current
    val (savedW, savedH) = remember(prefKeyPrefix) {
        loadSavedDialogSize(
            prefKeyPrefix = prefKeyPrefix,
            defaultWidth = defaultWidth.value,
            defaultHeight = defaultHeight.value,
            minWidth = minWidth.value,
            minHeight = minHeight.value,
        )
    }
    val dialogState = rememberDialogState(
        position = WindowPosition.Aligned(Alignment.Center),
        size = DpSize(savedW.dp, savedH.dp),
    )

    fun persistCurrentSize() {
        saveDialogSize(
            prefKeyPrefix = prefKeyPrefix,
            width = dialogState.size.width.value,
            height = dialogState.size.height.value,
            minWidth = minWidth.value,
            minHeight = minHeight.value,
        )
    }

    LaunchedEffect(dialogState, prefKeyPrefix) {
        snapshotFlow { dialogState.size }.collectLatest {
            delay(250)
            persistCurrentSize()
        }
    }

    DisposableEffect(prefKeyPrefix) {
        onDispose { persistCurrentSize() }
    }

    val currentOnPreviewKeyEvent by rememberUpdatedState(onPreviewKeyEvent)

    DialogWindow(
        onCloseRequest = {
            persistCurrentSize()
            onCloseRequest()
        },
        state = dialogState,
        title = title,
        resizable = true,
        onPreviewKeyEvent = { currentOnPreviewKeyEvent(it) },
    ) {
        LaunchedEffect(window, minWidth, minHeight) {
            window.minimumSize = Dimension(minWidth.value.toInt(), minHeight.value.toInt())
        }

        CompositionLocalProvider(LocalDensity provides parentDensity) {
            MaterialTheme(colorScheme = parentColorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(16.dp),
                            content = content,
                        )
                        HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                }
            }
        }
    }
}
