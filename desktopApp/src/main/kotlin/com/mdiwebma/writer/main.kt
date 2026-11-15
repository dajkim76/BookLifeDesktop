package com.mdiwebma.writer

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mdiwebma.writer.settings.WindowBounds
import com.mdiwebma.writer.settings.WriterSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.awt.GraphicsEnvironment
import java.awt.Rectangle

fun main() = application {
    val writerSettings = remember { WriterSettings() }
    val initialBounds = remember { writerSettings.loadWindowBounds() }
    val initialPosition = remember(initialBounds) { resolveInitialWindowPosition(initialBounds) }
    val windowState = rememberWindowState(
        position = initialPosition,
        size = DpSize(initialBounds.width.dp, initialBounds.height.dp),
    )

    fun persistWindowBounds() {
        if (windowState.placement != WindowPlacement.Floating || windowState.isMinimized) return
        val pos = windowState.position
        if (!pos.isSpecified) return
        writerSettings.saveWindowBounds(
            x = pos.x.value,
            y = pos.y.value,
            width = windowState.size.width.value,
            height = windowState.size.height.value,
        )
    }

    LaunchedEffect(windowState) {
        snapshotFlow {
            Triple(windowState.position, windowState.size, windowState.placement to windowState.isMinimized)
        }.collectLatest {
            delay(300)
            persistWindowBounds()
        }
    }

    Window(
        onCloseRequest = {
            persistWindowBounds()
            exitApplication()
        },
        state = windowState,
        title = "BookLife Desktop",
    ) {
        App()
    }
}

private fun resolveInitialWindowPosition(bounds: WindowBounds): WindowPosition {
    val x = bounds.x ?: return WindowPosition.Aligned(Alignment.Center)
    val y = bounds.y ?: return WindowPosition.Aligned(Alignment.Center)
    val windowRect = Rectangle(
        x.toInt(),
        y.toInt(),
        bounds.width.toInt(),
        bounds.height.toInt(),
    )
    val isVisibleOnAnyScreen = runCatching {
        GraphicsEnvironment.getLocalGraphicsEnvironment()
            .screenDevices
            .any { device ->
                val screenBounds = device.defaultConfiguration.bounds
                val intersection = screenBounds.intersection(windowRect)
                !intersection.isEmpty && intersection.width >= 100 && intersection.height >= 40
            }
    }.getOrDefault(false)

    return if (isVisibleOnAnyScreen) {
        WindowPosition.Absolute(x.dp, y.dp)
    } else {
        WindowPosition.Aligned(Alignment.Center)
    }
}
