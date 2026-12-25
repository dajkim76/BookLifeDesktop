package com.mdiwebma.writer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import com.mdiwebma.writer.document.WriterTabManager
import com.mdiwebma.writer.document.createPlatformDocumentStorage
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.writer.image.InstallWriterImageLoader
import com.mdiwebma.writer.settings.WriterSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_external_editor_title
import writer.shared.generated.resources.menu_clear_recent
import writer.shared.generated.resources.menu_file
import writer.shared.generated.resources.menu_new_file
import writer.shared.generated.resources.menu_no_recent_files
import writer.shared.generated.resources.menu_open
import writer.shared.generated.resources.menu_open_recent
import writer.shared.generated.resources.menu_reopen_closed_file
import writer.shared.generated.resources.menu_save
import writer.shared.generated.resources.menu_save_as
import writer.shared.generated.resources.menu_settings
import writer.shared.generated.resources.menu_settings_item
import writer.shared.generated.resources.reload_external_change_reload
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.io.File

private const val EXTERNAL_EDITOR_SAMPLE = """# External Markdown Editor

로컬 마크다운(.md) 파일을 탭으로 열어 편집하는 독립 창입니다. (BookLife DB와 분리됨)
"""

/**
 * BookLife DB 로직과 완전히 분리된 독립 외부 마크다운(.md) 편집기 윈도우.
 * 메뉴의 "외부 편집기 열기" 또는 OS에서 .md 파일을 열 때 별도 창으로 표시된다.
 */
@Composable
fun ExternalEditorWindow(
    isMac: Boolean,
    appIconPainter: Painter?,
    pendingFilePaths: List<String>,
    focusRequestNonce: Int = 0,
    onPendingFilesConsumed: () -> Unit,
    onCloseWindow: () -> Unit,
) {
    val writerSettings = remember { WriterSettings(BookLifePaths.createAppSettings()) }
    val documentStorage = remember { createPlatformDocumentStorage() }
    val tabManager = remember {
        WriterTabManager(writerSettings, documentStorage, EXTERNAL_EDITOR_SAMPLE)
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

    LaunchedEffect(pendingFilePaths) {
        if (pendingFilePaths.isNotEmpty()) {
            pendingFilePaths.forEach { openFileFromPath(it) }
            onPendingFilesConsumed()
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
        if (saved) refreshRecentFiles()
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

    fun finishCloseWindow() {
        tabManager.flushUnsavedNewDrafts()
        persistWindowBounds()
        onCloseWindow()
    }

    fun handleCloseRequest() {
        finishCloseWindow()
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
        onCloseRequest = { handleCloseRequest() },
        state = windowState,
        title = stringResource(Res.string.bl_external_editor_title),
        icon = appIconPainter,
    ) {
        DisposableEffect(window) {
            val listener = object : WindowFocusListener {
                override fun windowGainedFocus(e: WindowEvent?) {
                    tabManager.checkActiveTabExternalChange()
                }

                override fun windowLostFocus(e: WindowEvent?) = Unit
            }
            window.addWindowFocusListener(listener)
            onDispose {
                window.removeWindowFocusListener(listener)
            }
        }

        LaunchedEffect(focusRequestNonce) {
            if (focusRequestNonce > 0) {
                if (windowState.isMinimized) {
                    windowState.isMinimized = false
                }
                window.toFront()
                window.requestFocus()
            }
        }

        MenuBar {
            Menu(stringResource(Res.string.menu_file)) {
                Item(
                    text = stringResource(Res.string.menu_new_file),
                    shortcut = KeyShortcut(Key.T, meta = isMac, ctrl = !isMac),
                    onClick = { tabManager.newTab() },
                )
                Item(
                    text = stringResource(Res.string.menu_reopen_closed_file),
                    shortcut = KeyShortcut(Key.T, shift = true, meta = isMac, ctrl = !isMac),
                    enabled = tabManager.canReopenClosedTab,
                    onClick = {
                        if (tabManager.reopenLastClosedTab() != null) refreshRecentFiles()
                    },
                )
                Item(
                    text = stringResource(Res.string.menu_open),
                    shortcut = KeyShortcut(Key.O, meta = isMac, ctrl = !isMac),
                    onClick = { openFileDialog(window) },
                )
                Menu(stringResource(Res.string.menu_open_recent)) {
                    if (recentFiles.isEmpty()) {
                        Item(text = stringResource(Res.string.menu_no_recent_files), enabled = false, onClick = {})
                    } else {
                        recentFiles.forEach { path ->
                            val fileName = File(path).name.ifBlank { path }
                            Item(text = fileName, onClick = { openFileFromPath(path) })
                        }
                        Separator()
                        Item(
                            text = stringResource(Res.string.menu_clear_recent),
                            onClick = {
                                writerSettings.clearRecentFiles()
                                refreshRecentFiles()
                            },
                        )
                    }
                }
                Separator()
                Item(
                    text = stringResource(Res.string.menu_save),
                    shortcut = KeyShortcut(Key.S, meta = isMac, ctrl = !isMac),
                    onClick = { saveTabOrPrompt(tabManager.activeTabId, window) },
                )
                Item(
                    text = stringResource(Res.string.menu_save_as),
                    shortcut = KeyShortcut(Key.S, shift = true, meta = isMac, ctrl = !isMac),
                    onClick = { saveAsTab(tabManager.activeTabId, window) },
                )
                Item(
                    text = stringResource(Res.string.reload_external_change_reload),
                    enabled = tabManager.canReloadTab(tabManager.activeTab),
                    onClick = { tabManager.confirmReloadTab(tabManager.activeTabId) },
                )
            }
            Menu(stringResource(Res.string.menu_settings)) {
                Item(
                    text = stringResource(Res.string.menu_settings_item),
                    shortcut = KeyShortcut(Key.Comma, meta = isMac, ctrl = !isMac),
                    onClick = { showSettingsDialog = true },
                )
            }
        }

        InstallWriterImageLoader()

    WriterScreen(
            writerSettings = writerSettings,
            documentStorage = documentStorage,
            tabManager = tabManager,
            onRequestOpenFile = { openFileDialog(window) },
            onRequestSave = { tabId -> saveTabOrPrompt(tabId, window) },
            onRequestSaveAs = { tabId, onComplete -> onComplete(saveAsTab(tabId, window)) },
            externalShowSettingsDialog = showSettingsDialog,
            onOpenSettings = { showSettingsDialog = true },
            onDismissSettings = { showSettingsDialog = false },
            onSetDefaultMarkdownApp = { registerDefaultMarkdownHandler() },
            showExitConfirmDialog = showExitConfirmDialog,
            onDismissExitConfirm = { showExitConfirmDialog = false },
            onConfirmExitDiscard = {
                showExitConfirmDialog = false
                finishCloseWindow()
            },
            onConfirmExitSave = {
                val dirtyIds = tabManager.dirtySavedTabs().map { it.id }
                if (dirtyIds.all { tabManager.saveTab(it) }) {
                    refreshRecentFiles()
                    showExitConfirmDialog = false
                    finishCloseWindow()
                }
            },
            handleFileShortcuts = false,
            resolveRelativeImagesFromFile = true,
        )
    }
}
