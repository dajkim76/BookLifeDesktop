package com.mdiwebma.writer

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mdiwebma.writer.document.WriterTabManager
import com.mdiwebma.writer.document.createPlatformDocumentStorage
import com.mdiwebma.writer.settings.WindowBounds
import com.mdiwebma.writer.settings.WriterSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Taskbar
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

private const val FIRST_LAUNCH_SAMPLE = """# Hyphen Markdown Editor

Compose Multiplatform으로 마이그레이션된 **마크다운 에디터**입니다.
"""

fun main() = application {
    val isMac = remember {
        System.getProperty("os.name").orEmpty().lowercase().contains("mac")
    }
    val writerSettings = remember { WriterSettings() }
    val documentStorage = remember { createPlatformDocumentStorage() }
    val tabManager = remember {
        WriterTabManager(writerSettings, documentStorage, FIRST_LAUNCH_SAMPLE)
    }
    var recentFiles by remember { mutableStateOf(writerSettings.loadRecentFiles()) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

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

    fun refreshRecentFiles() {
        recentFiles = writerSettings.loadRecentFiles()
        tabManager.notifyRecentFilesChanged()
    }

    fun openFileFromPath(path: String) {
        if (tabManager.openFile(path) != null) {
            refreshRecentFiles()
        }
    }

    val fileDialogGuard = remember {
        object {
            var isOpen = false
            var lastClosedAtMs = 0L
        }
    }

    fun <T> runGuardedFileDialog(block: () -> T): T? {
        if (fileDialogGuard.isOpen) return null
        if (System.currentTimeMillis() - fileDialogGuard.lastClosedAtMs < 300L) return null
        fileDialogGuard.isOpen = true
        return try {
            block()
        } finally {
            fileDialogGuard.isOpen = false
            fileDialogGuard.lastClosedAtMs = System.currentTimeMillis()
        }
    }

    fun openFileDialog(parent: java.awt.Frame?) {
        val path = runGuardedFileDialog { showOpenMarkdownDialog(parent) } ?: return
        openFileFromPath(path)
    }

    fun saveAsTab(tabId: String, parent: java.awt.Frame?): Boolean {
        val tab = tabManager.tabs.firstOrNull { it.id == tabId } ?: return false
        val chosen = runGuardedFileDialog { showSaveMarkdownDialog(tab.title, parent) } ?: return false
        val saved = tabManager.saveTabAs(tabId, chosen)
        if (saved) {
            refreshRecentFiles()
        }
        return saved
    }

    fun saveTabOrPrompt(tabId: String, parent: java.awt.Frame?): Boolean {
        val saved = tabManager.saveTab(tabId)
        if (saved) {
            refreshRecentFiles()
            return true
        }
        return saveAsTab(tabId, parent)
    }

    fun finishApplicationExit() {
        tabManager.flushUnsavedNewDrafts()
        persistWindowBounds()
        exitApplication()
    }

    fun handleAppCloseRequest() {
        val dirtySaved = tabManager.dirtySavedTabs()
        if (dirtySaved.isNotEmpty()) {
            showExitConfirmDialog = true
        } else {
            finishApplicationExit()
        }
    }

    DisposableEffect(Unit) {
        registerDesktopAppHandlers(
            onOpenFiles = { paths ->
                SwingUtilities.invokeLater {
                    paths.forEach { openFileFromPath(it) }
                }
            },
            onOpenPreferences = {
                SwingUtilities.invokeLater {
                    showSettingsDialog = true
                }
            },
        )
        onDispose {}
    }

    LaunchedEffect(windowState) {
        snapshotFlow {
            Triple(windowState.position, windowState.size, windowState.placement to windowState.isMinimized)
        }.collectLatest {
            delay(300)
            persistWindowBounds()
        }
    }

    val appIconImage = remember {
        Thread.currentThread().contextClassLoader
            ?.getResourceAsStream("app_icon.png")
            ?.use { ImageIO.read(it) }
    }
    val appIconPainter = remember(appIconImage) {
        appIconImage?.let { BitmapPainter(it.toComposeImageBitmap()) }
    }

    LaunchedEffect(appIconImage) {
        if (appIconImage != null && Taskbar.isTaskbarSupported()) {
            try {
                val taskbar = Taskbar.getTaskbar()
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                    taskbar.iconImage = appIconImage
                }
            } catch (_: Exception) {
            }
        }
    }

    Window(
        onCloseRequest = { handleAppCloseRequest() },
        state = windowState,
        title = "BookLife Desktop",
        icon = appIconPainter,
    ) {
        MenuBar {
            Menu("파일") {
                Item(
                    text = "새 파일",
                    shortcut = KeyShortcut(Key.T, meta = isMac, ctrl = !isMac),
                    onClick = { tabManager.newTab() },
                )
                Item(
                    text = "닫힌 파일 다시 열기",
                    shortcut = KeyShortcut(Key.T, shift = true, meta = isMac, ctrl = !isMac),
                    enabled = tabManager.canReopenClosedTab,
                    onClick = {
                        if (tabManager.reopenLastClosedTab() != null) {
                            refreshRecentFiles()
                        }
                    },
                )
                Item(
                    text = "열기...",
                    shortcut = KeyShortcut(Key.O, meta = isMac, ctrl = !isMac),
                    onClick = { openFileDialog(window) },
                )
                Menu("최근 열기...") {
                    if (recentFiles.isEmpty()) {
                        Item(
                            text = "최근 파일 없음",
                            enabled = false,
                            onClick = {},
                        )
                    } else {
                        recentFiles.forEach { path ->
                            val fileName = File(path).name.ifBlank { path }
                            Item(
                                text = fileName,
                                onClick = { openFileFromPath(path) },
                            )
                        }
                        Separator()
                        Item(
                            text = "목록 지우기",
                            onClick = {
                                writerSettings.clearRecentFiles()
                                refreshRecentFiles()
                            },
                        )
                    }
                }
                Separator()
                Item(
                    text = "저장",
                    shortcut = KeyShortcut(Key.S, meta = isMac, ctrl = !isMac),
                    onClick = { saveTabOrPrompt(tabManager.activeTabId, window) },
                )
                Item(
                    text = "다른 이름으로 저장",
                    shortcut = KeyShortcut(Key.S, shift = true, meta = isMac, ctrl = !isMac),
                    onClick = { saveAsTab(tabManager.activeTabId, window) },
                )
            }
            Menu("설정") {
                Item(
                    text = "설정...",
                    shortcut = KeyShortcut(Key.Comma, meta = isMac, ctrl = !isMac),
                    onClick = { showSettingsDialog = true },
                )
            }
        }

        WriterDesktopApp(
            writerSettings = writerSettings,
            documentStorage = documentStorage,
            tabManager = tabManager,
            onRequestOpenFile = { openFileDialog(window) },
            onRequestSave = { tabId -> saveTabOrPrompt(tabId, window) },
            onRequestSaveAs = { tabId, onComplete ->
                onComplete(saveAsTab(tabId, window))
            },
            showSettingsDialog = showSettingsDialog,
            onOpenSettings = { showSettingsDialog = true },
            onDismissSettings = { showSettingsDialog = false },
            onSetDefaultMarkdownApp = { registerDefaultMarkdownHandler() },
            showExitConfirmDialog = showExitConfirmDialog,
            onDismissExitConfirm = { showExitConfirmDialog = false },
            onConfirmExitDiscard = {
                showExitConfirmDialog = false
                finishApplicationExit()
            },
            onConfirmExitSave = {
                val dirtyIds = tabManager.dirtySavedTabs().map { it.id }
                val allSaved = dirtyIds.all { tabManager.saveTab(it) }
                if (allSaved) {
                    refreshRecentFiles()
                    showExitConfirmDialog = false
                    finishApplicationExit()
                }
            },
        )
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
