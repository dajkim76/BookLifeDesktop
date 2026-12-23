package com.mdiwebma.writer

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.mdiwebma.booklife.config.BookLifeBuildConfig
import com.mdiwebma.booklife.data.BookLifeDatabase
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.booklife.data.BookLifeRepository
import com.mdiwebma.booklife.sync.DesktopSyncManager
import com.mdiwebma.booklife.update.DesktopUpdateChecker
import com.mdiwebma.booklife.update.UPDATE_CHECK_INTERVAL_MS
import com.mdiwebma.booklife.update.UpdateCheckResult
import com.mdiwebma.booklife.ui.AllBookNotesSortOrder
import com.mdiwebma.booklife.ui.BookLifeAppState
import com.mdiwebma.booklife.ui.BookLifeDesktopApp
import com.mdiwebma.booklife.ui.BookNoteSortOrder
import com.mdiwebma.booklife.ui.BookshelfLayerTab
import com.mdiwebma.booklife.ui.CollectionSortOrder
import com.mdiwebma.booklife.ui.LanguagePreference
import com.mdiwebma.booklife.ui.NavSection
import com.mdiwebma.booklife.ui.PlanTab
import com.mdiwebma.booklife.ui.PostSortOrder
import com.mdiwebma.writer.settings.WindowBounds
import com.mdiwebma.writer.settings.WriterSettings
import com.russhwolf.settings.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_menu_add_book
import writer.shared.generated.resources.bl_menu_check_updates
import writer.shared.generated.resources.bl_menu_command_palette
import writer.shared.generated.resources.bl_menu_focus_mode
import writer.shared.generated.resources.bl_menu_new_writing
import writer.shared.generated.resources.bl_menu_open_external_editor
import writer.shared.generated.resources.bl_menu_preferences
import writer.shared.generated.resources.bl_menu_sync_now
import writer.shared.generated.resources.bl_menu_today_diary
import writer.shared.generated.resources.bl_menu_view
import writer.shared.generated.resources.bl_nav_book_notes
import writer.shared.generated.resources.bl_nav_bookshelf
import writer.shared.generated.resources.bl_nav_calendar
import writer.shared.generated.resources.bl_nav_diary
import writer.shared.generated.resources.bl_nav_images
import writer.shared.generated.resources.bl_nav_planning
import writer.shared.generated.resources.bl_nav_report
import writer.shared.generated.resources.bl_nav_writing
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.menu_file
import writer.shared.generated.resources.menu_settings
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Taskbar
import java.util.Locale
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

private val SYSTEM_DEFAULT_LOCALE: Locale = Locale.getDefault()

private fun applyLanguageLocale(preference: LanguagePreference) {
    val target = when (preference) {
        LanguagePreference.SYSTEM -> SYSTEM_DEFAULT_LOCALE
        LanguagePreference.EN -> Locale.ENGLISH
        LanguagePreference.KO -> Locale.KOREAN
    }
    if (Locale.getDefault() != target) {
        Locale.setDefault(target)
    }
}

fun main(args: Array<String>) = application {
    System.setProperty("booklife.dataDirName", BookLifeBuildConfig.DATA_DIR_NAME)

    val isMac = remember {
        System.getProperty("os.name").orEmpty().lowercase().contains("mac")
    }

    // BookLife Desktop DB & Sync (외부 편집기 로직과 완전 분리)
    val prefs = remember { BookLifePaths.createAppSettings() }
    val bookLifeDb = remember { BookLifeDatabase.open() }
    val repository = remember { BookLifeRepository(bookLifeDb) }
    val appState = remember {
        BookLifeAppState(repository, WriterSettings(prefs)).apply {
            val savedSectionName = prefs.getStringOrNull("booklife_last_section")
            NavSection.entries.firstOrNull { it.name == savedSectionName }?.let {
                activeSection = it
            }
            val savedLangName = prefs.getStringOrNull("booklife_language")
            LanguagePreference.entries.firstOrNull { it.name == savedLangName }?.let {
                languagePreference = it
            }
            if (prefs.hasKey("booklife_ui_font_scale")) {
                uiFontScale = prefs.getFloat("booklife_ui_font_scale", 1.0f).coerceIn(0.8f, 1.5f)
            }
            val savedBookshelfLayerTab = prefs.getStringOrNull("booklife_bookshelf_layer_tab")
            BookshelfLayerTab.entries.firstOrNull { it.name == savedBookshelfLayerTab }?.let {
                bookshelfLayerTab = it
            }
            val savedBookshelfSort = prefs.getStringOrNull("booklife_bookshelf_sort")
            CollectionSortOrder.entries.firstOrNull { it.name == savedBookshelfSort }?.let {
                bookshelfSortOrder = it
            }
            val savedCategorySort = prefs.getStringOrNull("booklife_category_sort")
            CollectionSortOrder.entries.firstOrNull { it.name == savedCategorySort }?.let {
                categorySortOrder = it
            }
            val savedFolderSort = prefs.getStringOrNull("booklife_folder_sort")
            CollectionSortOrder.entries.firstOrNull { it.name == savedFolderSort }?.let {
                folderSortOrder = it
            }
            val savedBookSort = prefs.getStringOrNull("booklife_book_sort")
            PostSortOrder.entries.firstOrNull { it.name == savedBookSort }?.let {
                bookSortOrder = it
            }
            val savedWritingSort = prefs.getStringOrNull("booklife_writing_sort")
            PostSortOrder.entries.firstOrNull { it.name == savedWritingSort }?.let {
                writingSortOrder = it
            }
            val savedBookNoteSort = prefs.getStringOrNull("booklife_book_note_sort")
            BookNoteSortOrder.entries.firstOrNull { it.name == savedBookNoteSort }?.let {
                bookNoteSortOrder = it
            }
            val savedAllBookNotesSort = prefs.getStringOrNull("booklife_all_book_notes_sort")
            AllBookNotesSortOrder.entries.firstOrNull { it.name == savedAllBookNotesSort }?.let {
                allBookNotesSortOrder = it
            }
            val savedDiaryNoteSort = prefs.getStringOrNull("booklife_diary_note_sort")
            AllBookNotesSortOrder.entries.firstOrNull { it.name == savedDiaryNoteSort }?.let {
                diaryNoteSortOrder = it
            }
            val savedWritingNoteSort = prefs.getStringOrNull("booklife_writing_note_sort")
            AllBookNotesSortOrder.entries.firstOrNull { it.name == savedWritingNoteSort }?.let {
                writingNoteSortOrder = it
            }
            val savedPlanTab = prefs.getStringOrNull("booklife_plan_tab")
            PlanTab.entries.firstOrNull { it.name == savedPlanTab }?.let {
                activePlanTab = it
            }
            showSidebar = prefs.getBoolean("booklife_show_sidebar", true)
            showPlanningMission = prefs.getBoolean("booklife_planning_show_mission", true)
            showPlanningAnnual = prefs.getBoolean("booklife_planning_show_annual", true)
            showDiaryMission = prefs.getBoolean("booklife_diary_show_mission", true)
            showDiaryAnnual = prefs.getBoolean("booklife_diary_show_annual", true)
            showDiaryMonthly = prefs.getBoolean("booklife_diary_show_monthly", true)
            showDiaryWeekly = prefs.getBoolean("booklife_diary_show_weekly", true)
            showFiveYearDiary = prefs.getBoolean("booklife_show_five_year_diary", false)
            if (showFiveYearDiary) {
                reloadFiveYearDiaries()
            }
            autoCheckUpdates = prefs.getBoolean("booklife_auto_check_updates", true)
            reloadBooks()
            reloadWritings()
            reloadAllBookNotes()
            applyLanguageLocale(languagePreference)
        }
    }

    LaunchedEffect(appState) {
        snapshotFlow { appState.activeSection }.collectLatest { section ->
            prefs.putString("booklife_last_section", section.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.languagePreference }.collectLatest { lang ->
            prefs.putString("booklife_language", lang.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.uiFontScale }.collectLatest { scale ->
            prefs.putFloat("booklife_ui_font_scale", scale)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.bookshelfLayerTab }.collectLatest { tab ->
            prefs.putString("booklife_bookshelf_layer_tab", tab.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.bookshelfSortOrder }.collectLatest { order ->
            prefs.putString("booklife_bookshelf_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.categorySortOrder }.collectLatest { order ->
            prefs.putString("booklife_category_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.folderSortOrder }.collectLatest { order ->
            prefs.putString("booklife_folder_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.bookSortOrder }.collectLatest { order ->
            prefs.putString("booklife_book_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.writingSortOrder }.collectLatest { order ->
            prefs.putString("booklife_writing_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.bookNoteSortOrder }.collectLatest { order ->
            prefs.putString("booklife_book_note_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.allBookNotesSortOrder }.collectLatest { order ->
            prefs.putString("booklife_all_book_notes_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.diaryNoteSortOrder }.collectLatest { order ->
            prefs.putString("booklife_diary_note_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.writingNoteSortOrder }.collectLatest { order ->
            prefs.putString("booklife_writing_note_sort", order.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.activePlanTab }.collectLatest { tab ->
            prefs.putString("booklife_plan_tab", tab.name)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { if (appState.isFocusMode) null else appState.showSidebar }.collectLatest { show ->
            if (show != null) prefs.putBoolean("booklife_show_sidebar", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.showPlanningMission }.collectLatest { show ->
            prefs.putBoolean("booklife_planning_show_mission", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.showPlanningAnnual }.collectLatest { show ->
            prefs.putBoolean("booklife_planning_show_annual", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.showDiaryMission }.collectLatest { show ->
            prefs.putBoolean("booklife_diary_show_mission", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.showDiaryAnnual }.collectLatest { show ->
            prefs.putBoolean("booklife_diary_show_annual", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.showDiaryMonthly }.collectLatest { show ->
            prefs.putBoolean("booklife_diary_show_monthly", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.showDiaryWeekly }.collectLatest { show ->
            prefs.putBoolean("booklife_diary_show_weekly", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.showFiveYearDiary }.collectLatest { show ->
            prefs.putBoolean("booklife_show_five_year_diary", show)
        }
    }
    LaunchedEffect(appState) {
        snapshotFlow { appState.autoCheckUpdates }.collectLatest { enabled ->
            prefs.putBoolean("booklife_auto_check_updates", enabled)
        }
    }
    val syncManager = remember {
        DesktopSyncManager(
            db = bookLifeDb,
            onDataChanged = {
                SwingUtilities.invokeLater { appState.reloadAll() }
            },
        )
    }
    val scope = rememberCoroutineScope()

    fun runUpdateCheck(manual: Boolean) {
        if (appState.isCheckingForUpdates) return
        appState.isCheckingForUpdates = true
        scope.launch {
            try {
                prefs.putLong("booklife_last_update_check_ms", System.currentTimeMillis())
                val result = DesktopUpdateChecker.checkForUpdates()
                if (manual || result is UpdateCheckResult.UpdateAvailable) {
                    appState.updateCheckResult = result
                }
            } finally {
                appState.isCheckingForUpdates = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (appState.autoCheckUpdates) {
            val lastCheckMs = prefs.getLong("booklife_last_update_check_ms", 0L)
            if (System.currentTimeMillis() - lastCheckMs >= UPDATE_CHECK_INTERVAL_MS) {
                runUpdateCheck(manual = false)
            }
        }
    }

    LaunchedEffect(syncManager) {
        DesktopSyncManager.remoteCheckIntervalMs.collectLatest { intervalMs ->
            while (true) {
                syncManager.checkRemoteChangesIfNeeded()
                delay(intervalMs)
            }
        }
    }

    DisposableEffect(bookLifeDb) {
        onDispose { bookLifeDb.close() }
    }

    // 외부 마크다운(.md) 편집기 별도 윈도우 상태
    val initialMdArgs = remember { args.filter { it.endsWith(".md", ignoreCase = true) || it.endsWith(".markdown", ignoreCase = true) } }
    var showExternalEditorWindow by remember { mutableStateOf(initialMdArgs.isNotEmpty()) }
    var externalEditorFocusNonce by remember { mutableStateOf(0) }
    var pendingExternalFiles by remember { mutableStateOf(initialMdArgs) }
    var showBookLifeMainWindow by remember { mutableStateOf(true) }

    fun openExternalEditor() {
        showExternalEditorWindow = true
        externalEditorFocusNonce++
    }

    DisposableEffect(Unit) {
        registerDesktopAppHandlers(
            onOpenFiles = { paths ->
                SwingUtilities.invokeLater {
                    pendingExternalFiles = pendingExternalFiles + paths
                    openExternalEditor()
                }
            },
            onOpenPreferences = {
                SwingUtilities.invokeLater {
                    appState.showSettingsDialog = true
                }
            },
            onOpenAbout = {
                SwingUtilities.invokeLater {
                    appState.showAboutDialog = true
                }
            },
            canQuit = { !syncManager.uiState.value.isSyncing && !appState.hasUnsavedPostChanges },
            onQuitBlocked = {
                SwingUtilities.invokeLater {
                    if (syncManager.uiState.value.isSyncing) {
                        appState.showSyncExitBlockedDialog = true
                    } else if (appState.hasUnsavedPostChanges) {
                        appState.requestLeaveIfDirty { exitApplication() }
                    }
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
        val initialMainBounds = remember { loadMainWindowBounds(prefs) }
        val initialMainPlacement = remember { loadMainWindowPlacement(prefs) }
        val startupBounds = remember(initialMainBounds, initialMainPlacement) {
            val usable = resolveMaximizedScreenBounds(initialMainBounds)
            if (initialMainPlacement != WindowPlacement.Floating) {
                usable ?: initialMainBounds
            } else if (usable != null) {
                clampBoundsToUsableArea(initialMainBounds, usable)
            } else {
                initialMainBounds
            }
        }
        val initialMainPos = remember(startupBounds) { resolveInitialWindowPosition(startupBounds) }
        // macOS에서는 AWT MAXIMIZED_BOTH가 보조 모니터의 position을 무시하고 주 모니터로 이동시키는
        // 이슈가 있으므로, Maximized 복원 시 계산된 해당 모니터 전체 영역(startupBounds)을 Floating으로 적용한다.
        val effectiveInitialPlacement = if (isMac && initialMainPlacement == WindowPlacement.Maximized) {
            WindowPlacement.Floating
        } else {
            initialMainPlacement
        }
        val mainWindowState = rememberWindowState(
            placement = effectiveInitialPlacement,
            position = initialMainPos,
            size = DpSize(startupBounds.width.dp, startupBounds.height.dp),
        )

        fun persistMainWindowBounds() {
            if (mainWindowState.isMinimized) return
            prefs.putString("booklife_win_placement", mainWindowState.placement.name)
            if (mainWindowState.placement == WindowPlacement.Fullscreen) return
            val pos = mainWindowState.position
            if (!pos.isSpecified) return
            saveMainWindowBounds(
                prefs = prefs,
                x = pos.x.value,
                y = pos.y.value,
                width = mainWindowState.size.width.value,
                height = mainWindowState.size.height.value,
            )
        }

        LaunchedEffect(mainWindowState) {
            snapshotFlow {
                Triple(mainWindowState.position, mainWindowState.size, mainWindowState.placement to mainWindowState.isMinimized)
            }.collectLatest {
                delay(300)
                persistMainWindowBounds()
            }
        }

        applyLanguageLocale(appState.languagePreference)
        val appTitle = BookLifeBuildConfig.APP_NAME

        Window(
            onCloseRequest = {
                if (syncManager.uiState.value.isSyncing) {
                    appState.showSyncExitBlockedDialog = true
                    return@Window
                }
                appState.requestLeaveIfDirty {
                    persistMainWindowBounds()
                    showBookLifeMainWindow = false
                    checkExitIfNoWindows()
                }
            },
            state = mainWindowState,
            title = appTitle,
            icon = appIconPainter,
        ) {
            key(appState.languagePreference) {
                MenuBar {
                Menu(stringResource(Res.string.menu_file)) {
                    Item(
                        text = stringResource(Res.string.bl_menu_today_diary),
                        shortcut = KeyShortcut(Key.D, shift = true, meta = isMac, ctrl = !isMac),
                        onClick = { appState.openOrCreateDiary() },
                    )
                    Item(
                        text = stringResource(Res.string.bl_menu_new_writing),
                        shortcut = KeyShortcut(Key.N, meta = isMac, ctrl = !isMac),
                        onClick = { appState.createNewWriting() },
                    )
                    Item(
                        text = stringResource(Res.string.bl_menu_add_book),
                        shortcut = KeyShortcut(Key.B, shift = true, meta = isMac, ctrl = !isMac),
                        onClick = { appState.showAddBookDialog = true },
                    )
                    Separator()
                    Item(
                        text = stringResource(Res.string.bl_menu_open_external_editor),
                        shortcut = KeyShortcut(Key.E, shift = true, meta = isMac, ctrl = !isMac),
                        onClick = { openExternalEditor() },
                    )
                    Separator()
                    Item(
                        text = stringResource(Res.string.bl_save),
                        shortcut = KeyShortcut(Key.S, meta = isMac, ctrl = !isMac),
                        enabled = appState.hasUnsavedPostChanges,
                        onClick = { appState.saveCurrentEditor() },
                    )
                    Separator()
                    Item(
                        text = stringResource(Res.string.bl_menu_sync_now),
                        shortcut = KeyShortcut(Key.R, meta = isMac, ctrl = !isMac),
                        onClick = {
                            if (syncManager.auth.isSignedIn()) {
                                appState.requestLeaveIfDirty { syncManager.startSyncInBackground() }
                            } else {
                                appState.showSettingsDialog = true
                            }
                        },
                    )
                }
                Menu(stringResource(Res.string.bl_menu_view)) {
                    Item(
                        text = stringResource(Res.string.bl_menu_command_palette),
                        shortcut = KeyShortcut(Key.K, meta = isMac, ctrl = !isMac),
                        onClick = { appState.showCommandPalette = true },
                    )
                    Separator()
                    Item(
                        text = stringResource(Res.string.bl_nav_bookshelf),
                        shortcut = KeyShortcut(Key.One, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.BOOKSHELF) },
                    )
                    Item(
                        text = stringResource(Res.string.bl_nav_calendar),
                        shortcut = KeyShortcut(Key.Two, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.CALENDAR) },
                    )
                    Item(
                        text = stringResource(Res.string.bl_nav_diary),
                        shortcut = KeyShortcut(Key.Three, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.DIARY) },
                    )
                    Item(
                        text = stringResource(Res.string.bl_nav_writing),
                        shortcut = KeyShortcut(Key.Four, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.WRITING) },
                    )
                    Item(
                        text = stringResource(Res.string.bl_nav_book_notes),
                        shortcut = KeyShortcut(Key.Five, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.BOOK_NOTES) },
                    )
                    Item(
                        text = stringResource(Res.string.bl_nav_report),
                        shortcut = KeyShortcut(Key.Six, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.REPORT) },
                    )
                    Item(
                        text = stringResource(Res.string.bl_nav_planning),
                        shortcut = KeyShortcut(Key.Seven, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.PLANNING) },
                    )
                    Item(
                        text = stringResource(Res.string.bl_nav_images),
                        shortcut = KeyShortcut(Key.Eight, meta = isMac, ctrl = !isMac),
                        onClick = { appState.navigateToSection(NavSection.IMAGES) },
                    )
                    Separator()
                    Item(
                        text = stringResource(Res.string.bl_menu_focus_mode),
                        shortcut = KeyShortcut(Key.Backslash, meta = isMac, ctrl = !isMac),
                        onClick = { appState.toggleFocusMode() },
                    )
                }
                Menu(stringResource(Res.string.menu_settings)) {
                    Item(
                        text = stringResource(Res.string.bl_menu_preferences),
                        shortcut = KeyShortcut(Key.Comma, meta = isMac, ctrl = !isMac),
                        onClick = { appState.showSettingsDialog = true },
                    )
                    Item(
                        text = stringResource(Res.string.bl_menu_check_updates),
                        enabled = !appState.isCheckingForUpdates,
                        onClick = { runUpdateCheck(manual = true) },
                    )
                }
            }

            BookLifeDesktopApp(
                state = appState,
                syncManager = syncManager,
                onOpenExternalEditor = { openExternalEditor() },
                onCheckForUpdates = { runUpdateCheck(manual = true) },
                appIconPainter = appIconPainter,
            )
            }
        }
    }

    if (showExternalEditorWindow) {
        ExternalEditorWindow(
            isMac = isMac,
            appIconPainter = appIconPainter,
            pendingFilePaths = pendingExternalFiles,
            focusRequestNonce = externalEditorFocusNonce,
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
    return if (isWindowVisibleOnAnyScreen(bounds)) {
        WindowPosition.Absolute(x.dp, y.dp)
    } else {
        WindowPosition.Aligned(Alignment.Center)
    }
}

private fun isWindowVisibleOnAnyScreen(bounds: WindowBounds): Boolean {
    val x = bounds.x ?: return false
    val y = bounds.y ?: return false
    val windowRect = Rectangle(
        x.toInt(),
        y.toInt(),
        bounds.width.toInt(),
        bounds.height.toInt(),
    )
    return runCatching {
        GraphicsEnvironment.getLocalGraphicsEnvironment()
            .screenDevices
            .any { device ->
                val screenBounds = device.defaultConfiguration.bounds
                val intersection = screenBounds.intersection(windowRect)
                !intersection.isEmpty && intersection.width >= 100 && intersection.height >= 40
            }
    }.getOrDefault(false)
}

private fun loadMainWindowPlacement(prefs: Settings): WindowPlacement {
    val saved = prefs.getStringOrNull("booklife_win_placement") ?: return WindowPlacement.Floating
    return WindowPlacement.entries.firstOrNull { it.name == saved } ?: WindowPlacement.Floating
}

private fun resolveMaximizedScreenBounds(lastFloating: WindowBounds): WindowBounds? {
    return runCatching {
        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        val fx = lastFloating.x?.toInt()
        val fy = lastFloating.y?.toInt()
        val targetDevice = if (fx != null && fy != null) {
            val rect = Rectangle(fx, fy, lastFloating.width.toInt(), lastFloating.height.toInt())
            ge.screenDevices.maxByOrNull { device ->
                val inter = device.defaultConfiguration.bounds.intersection(rect)
                if (inter.isEmpty) 0L else inter.width.toLong() * inter.height.toLong()
            }?.takeIf { device ->
                !device.defaultConfiguration.bounds.intersection(rect).isEmpty
            }
        } else {
            null
        } ?: ge.defaultScreenDevice
        val gc = targetDevice.defaultConfiguration
        val screenBounds = gc.bounds
        val insets = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
        WindowBounds(
            x = (screenBounds.x + insets.left).toFloat(),
            y = (screenBounds.y + insets.top).toFloat(),
            width = (screenBounds.width - insets.left - insets.right).coerceAtLeast(640).toFloat(),
            height = (screenBounds.height - insets.top - insets.bottom).coerceAtLeast(480).toFloat(),
        )
    }.getOrNull()
}

private fun clampBoundsToUsableArea(bounds: WindowBounds, usable: WindowBounds): WindowBounds {
    val bx = bounds.x
    val by = bounds.y
    // 첫 실행이거나 화면 밖에서 중앙 정렬로 복구되는 경우에만 타이틀바가 잘리지 않도록 크기를 제한한다.
    if (bx == null || by == null || !isWindowVisibleOnAnyScreen(bounds)) {
        val w = bounds.width.coerceAtMost(usable.width).coerceAtLeast(640f.coerceAtMost(usable.width))
        val h = bounds.height.coerceAtMost(usable.height).coerceAtLeast(480f.coerceAtMost(usable.height))
        return WindowBounds(x = bx, y = by, width = w, height = h)
    }
    // 어느 모니터의 사용 가능 영역 안에 타이틀바(상단 40px)가 보이면 위치·크기(하단/듀얼 모니터 걸침 포함)를 그대로 유지한다.
    val titleBar = Rectangle(bx.toInt(), by.toInt(), bounds.width.toInt().coerceAtLeast(1), 40)
    val hasVisibleTitleBar = runCatching {
        GraphicsEnvironment.getLocalGraphicsEnvironment()
            .screenDevices
            .any { device ->
                val gc = device.defaultConfiguration
                val sb = gc.bounds
                val insets = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
                val usableRect = Rectangle(
                    sb.x + insets.left,
                    sb.y + insets.top,
                    (sb.width - insets.left - insets.right).coerceAtLeast(1),
                    (sb.height - insets.top - insets.bottom).coerceAtLeast(1),
                )
                val inter = usableRect.intersection(titleBar)
                !inter.isEmpty && inter.width >= 100 && inter.height >= 20
            }
    }.getOrDefault(true)
    if (hasVisibleTitleBar) return bounds
    val uy = usable.y ?: 0f
    return bounds.copy(y = by.coerceAtLeast(uy))
}

private fun loadMainWindowBounds(prefs: Settings): WindowBounds {
    val x = if (prefs.hasKey("booklife_win_x")) prefs.getFloat("booklife_win_x", 0f) else null
    val y = if (prefs.hasKey("booklife_win_y")) prefs.getFloat("booklife_win_y", 0f) else null
    val width = prefs.getFloat("booklife_win_w", 1320f).takeIf { it >= 640f } ?: 1320f
    val height = prefs.getFloat("booklife_win_h", 860f).takeIf { it >= 480f } ?: 860f
    return WindowBounds(x = x, y = y, width = width, height = height)
}

private fun saveMainWindowBounds(prefs: Settings, x: Float, y: Float, width: Float, height: Float) {
    if (!x.isFinite() || !y.isFinite() || !width.isFinite() || !height.isFinite()) return
    if (width < 640f || height < 480f) return
    prefs.putFloat("booklife_win_x", x)
    prefs.putFloat("booklife_win_y", y)
    prefs.putFloat("booklife_win_w", width)
    prefs.putFloat("booklife_win_h", height)
}
