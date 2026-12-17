package com.mdiwebma.writer

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mdiwebma.booklife.data.BookLifeDatabase
import com.mdiwebma.booklife.data.BookLifeRepository
import com.mdiwebma.booklife.sync.DesktopSyncManager
import com.mdiwebma.booklife.ui.BookLifeAppState
import com.mdiwebma.booklife.ui.BookLifeDesktopApp
import com.mdiwebma.booklife.ui.NavSection
import com.mdiwebma.writer.settings.WindowBounds
import kotlinx.coroutines.launch
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Taskbar
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

fun main(args: Array<String>) = application {
    val isMac = remember {
        System.getProperty("os.name").orEmpty().lowercase().contains("mac")
    }

    // BookLife Desktop DB & Sync (외부 편집기 로직과 완전 분리)
    val bookLifeDb = remember { BookLifeDatabase.open() }
    val repository = remember { BookLifeRepository(bookLifeDb) }
    val appState = remember { BookLifeAppState(repository) }
    val syncManager = remember {
        DesktopSyncManager(
            db = bookLifeDb,
            onDataChanged = {
                SwingUtilities.invokeLater { appState.reloadAll() }
            },
        )
    }
    val scope = rememberCoroutineScope()

    DisposableEffect(bookLifeDb) {
        onDispose { bookLifeDb.close() }
    }

    // 외부 마크다운(.md) 편집기 별도 윈도우 상태
    val initialMdArgs = remember { args.filter { it.endsWith(".md", ignoreCase = true) || it.endsWith(".markdown", ignoreCase = true) } }
    var showExternalEditorWindow by remember { mutableStateOf(initialMdArgs.isNotEmpty()) }
    var pendingExternalFiles by remember { mutableStateOf(initialMdArgs) }
    var showBookLifeMainWindow by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        registerDesktopAppHandlers(
            onOpenFiles = { paths ->
                SwingUtilities.invokeLater {
                    pendingExternalFiles = pendingExternalFiles + paths
                    showExternalEditorWindow = true
                }
            },
            onOpenPreferences = {
                SwingUtilities.invokeLater {
                    appState.showSettingsDialog = true
                }
            },
        )
        onDispose {}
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

    fun checkExitIfNoWindows() {
        if (!showBookLifeMainWindow && !showExternalEditorWindow) {
            exitApplication()
        }
    }

    if (showBookLifeMainWindow) {
        val mainWindowState = rememberWindowState(
            position = WindowPosition.Aligned(Alignment.Center),
            size = DpSize(1320.dp, 860.dp),
        )
        Window(
            onCloseRequest = {
                showBookLifeMainWindow = false
                checkExitIfNoWindows()
            },
            state = mainWindowState,
            title = "BookLife Desktop",
            icon = appIconPainter,
        ) {
            MenuBar {
                Menu("파일") {
                    Item(
                        text = "새 글",
                        shortcut = KeyShortcut(Key.N, meta = isMac, ctrl = !isMac),
                        onClick = { appState.createNewWriting() },
                    )
                    Item(
                        text = "책 추가",
                        shortcut = KeyShortcut(Key.B, shift = true, meta = isMac, ctrl = !isMac),
                        onClick = { appState.showAddBookDialog = true },
                    )
                    Separator()
                    Item(
                        text = "외부 편집기 열기",
                        shortcut = KeyShortcut(Key.E, shift = true, meta = isMac, ctrl = !isMac),
                        onClick = { showExternalEditorWindow = true },
                    )
                    Separator()
                    Item(
                        text = "지금 동기화",
                        shortcut = KeyShortcut(Key.R, meta = isMac, ctrl = !isMac),
                        onClick = {
                            if (syncManager.auth.isSignedIn()) {
                                scope.launch { syncManager.syncNow() }
                            } else {
                                appState.showSettingsDialog = true
                            }
                        },
                    )
                }
                Menu("보기") {
                    Item(
                        text = "통합 검색 / 명령 팔레트",
                        shortcut = KeyShortcut(Key.K, meta = isMac, ctrl = !isMac),
                        onClick = { appState.showCommandPalette = true },
                    )
                    Separator()
                    Item(
                        text = "책장",
                        shortcut = KeyShortcut(Key.One, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.BOOKSHELF },
                    )
                    Item(
                        text = "캘린더",
                        shortcut = KeyShortcut(Key.Two, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.CALENDAR },
                    )
                    Item(
                        text = "일기",
                        shortcut = KeyShortcut(Key.Three, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.DIARY },
                    )
                    Item(
                        text = "글쓰기",
                        shortcut = KeyShortcut(Key.Four, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.WRITING },
                    )
                    Item(
                        text = "전체 책노트",
                        shortcut = KeyShortcut(Key.Five, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.BOOK_NOTES },
                    )
                    Item(
                        text = "리포트",
                        shortcut = KeyShortcut(Key.Six, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.REPORT },
                    )
                    Item(
                        text = "플래닝",
                        shortcut = KeyShortcut(Key.Seven, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.PLANNING },
                    )
                    Item(
                        text = "이미지 모아보기",
                        shortcut = KeyShortcut(Key.Eight, meta = isMac, ctrl = !isMac),
                        onClick = { appState.activeSection = NavSection.IMAGES },
                    )
                    Separator()
                    Item(
                        text = "집중 모드",
                        shortcut = KeyShortcut(Key.Backslash, meta = isMac, ctrl = !isMac),
                        onClick = { appState.toggleFocusMode() },
                    )
                    Item(
                        text = "분할 보기",
                        shortcut = KeyShortcut(Key.Backslash, shift = true, meta = isMac, ctrl = !isMac),
                        onClick = { appState.toggleSplitView() },
                    )
                    Item(
                        text = "인스펙터 토글",
                        shortcut = KeyShortcut(Key.I, meta = isMac, ctrl = !isMac),
                        onClick = { appState.showInspector = !appState.showInspector },
                    )
                }
                Menu("설정") {
                    Item(
                        text = "환경설정...",
                        shortcut = KeyShortcut(Key.Comma, meta = isMac, ctrl = !isMac),
                        onClick = { appState.showSettingsDialog = true },
                    )
                }
            }

            BookLifeDesktopApp(
                state = appState,
                syncManager = syncManager,
                onOpenExternalEditor = { showExternalEditorWindow = true },
            )
        }
    }

    if (showExternalEditorWindow) {
        ExternalEditorWindow(
            isMac = isMac,
            appIconPainter = appIconPainter,
            pendingFilePaths = pendingExternalFiles,
            onPendingFilesConsumed = { pendingExternalFiles = emptyList() },
            onCloseWindow = {
                showExternalEditorWindow = false
                checkExitIfNoWindows()
            },
        )
    }
}

internal fun resolveInitialWindowPosition(bounds: WindowBounds): WindowPosition {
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
