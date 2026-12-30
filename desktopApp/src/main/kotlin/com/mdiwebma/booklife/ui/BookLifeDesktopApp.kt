package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.denser.hyphen.ui.internal.OrphanNavigationKeyEffect
import com.mdiwebma.booklife.config.BookLifeBuildConfig
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.SettingRecord
import com.mdiwebma.writer.image.InstallWriterImageLoader
import com.mdiwebma.writer.registerDefaultMarkdownHandler
import com.mdiwebma.writer.settings.MarkdownViewerSettingsDialog
import com.mdiwebma.writer.settings.WriterSettingsDialog
import com.mdiwebma.booklife.sync.DesktopSyncManager
import com.mdiwebma.booklife.update.UpdateCheckResult
import kotlinx.coroutines.launch
import java.awt.Cursor
import java.awt.Desktop
import java.net.URI
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_add_book
import writer.shared.generated.resources.bl_markdown_viewer_settings_title
import writer.shared.generated.resources.bl_add_category_title
import writer.shared.generated.resources.bl_add_short
import writer.shared.generated.resources.bl_all_books
import writer.shared.generated.resources.bl_all_writings
import writer.shared.generated.resources.bl_bookshelf_tab
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_category_empty
import writer.shared.generated.resources.bl_category_tab
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_create
import writer.shared.generated.resources.bl_create_bookshelf_title
import writer.shared.generated.resources.bl_create_folder_title
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_bookshelf_msg
import writer.shared.generated.resources.bl_delete_bookshelf_title
import writer.shared.generated.resources.bl_delete_category_msg
import writer.shared.generated.resources.bl_delete_category_title
import writer.shared.generated.resources.bl_delete_folder_msg
import writer.shared.generated.resources.bl_delete_folder_title
import writer.shared.generated.resources.bl_empty_bookshelf_msg
import writer.shared.generated.resources.bl_empty_diary_msg
import writer.shared.generated.resources.bl_empty_notes_msg
import writer.shared.generated.resources.bl_empty_writing_msg
import writer.shared.generated.resources.bl_enter_name_hint
import writer.shared.generated.resources.bl_external_editor
import writer.shared.generated.resources.bl_favorite
import writer.shared.generated.resources.bl_favorite_star
import writer.shared.generated.resources.bl_focus_off
import writer.shared.generated.resources.bl_focus_on
import writer.shared.generated.resources.bl_go_to_bookshelf
import writer.shared.generated.resources.bl_nav_bookshelf
import writer.shared.generated.resources.bl_nav_calendar
import writer.shared.generated.resources.bl_nav_diary
import writer.shared.generated.resources.bl_nav_writing
import writer.shared.generated.resources.bl_new_bookshelf
import writer.shared.generated.resources.bl_manage_categories
import writer.shared.generated.resources.bl_no_categories
import writer.shared.generated.resources.bl_new_folder
import writer.shared.generated.resources.bl_new_writing
import writer.shared.generated.resources.bl_today_diary
import writer.shared.generated.resources.bl_read_state_empty
import writer.shared.generated.resources.bl_rename
import writer.shared.generated.resources.bl_rename_title
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_search_cmd_k
import writer.shared.generated.resources.bl_settings
import writer.shared.generated.resources.bl_sign_in
import writer.shared.generated.resources.bl_sort_custom
import writer.shared.generated.resources.bl_change_order
import writer.shared.generated.resources.bl_sort_name
import writer.shared.generated.resources.bl_sort_newest
import writer.shared.generated.resources.bl_sort_oldest
import writer.shared.generated.resources.bl_sort_updated
import writer.shared.generated.resources.bl_sync_connected
import writer.shared.generated.resources.bl_sync_disconnected
import writer.shared.generated.resources.bl_sync_exit_blocked_msg
import writer.shared.generated.resources.bl_sync_exit_blocked_title
import writer.shared.generated.resources.bl_sync_now
import writer.shared.generated.resources.bl_reauth_confirm
import writer.shared.generated.resources.bl_reauth_title
import writer.shared.generated.resources.bl_syncing
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_discard_changes
import writer.shared.generated.resources.bl_unfavorite
import writer.shared.generated.resources.bl_unsaved_changes_msg
import writer.shared.generated.resources.bl_unsaved_changes_title
import writer.shared.generated.resources.bl_update_available_msg
import writer.shared.generated.resources.bl_update_available_title
import writer.shared.generated.resources.bl_update_current_version
import writer.shared.generated.resources.bl_update_download
import writer.shared.generated.resources.bl_update_failed_msg
import writer.shared.generated.resources.bl_update_failed_title
import writer.shared.generated.resources.bl_update_up_to_date_msg
import writer.shared.generated.resources.bl_update_up_to_date_title
import writer.shared.generated.resources.bl_write_today_diary

internal fun syncProgressText(base: String, completed: Int, total: Int): AnnotatedString = buildAnnotatedString {
    append(base)
    if (total > 0) {
        append(" ")
        withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
            append("($completed/$total)")
        }
    }
}

@Composable
fun BookLifeDesktopApp(
    state: BookLifeAppState,
    syncManager: DesktopSyncManager,
    onOpenExternalEditor: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    appIconPainter: Painter? = null,
) {
    OrphanNavigationKeyEffect(enabled = true)

    val isDark = when (state.themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    val colorScheme = remember(isDark) {
        if (isDark) {
            darkColorScheme(
                primary = Color(0xFF8AB4F8),
                surface = Color(0xFF1E1F22),
                background = Color(0xFF141518),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF1967D2),
                surface = Color(0xFFF7F8FA),
                background = Color(0xFFFFFFFF),
            )
        }
    }

    val syncState by syncManager.uiState.collectAsState()
    LaunchedEffect(syncState.isSignedIn, syncState.isSyncing, state.activeSection) {
        if (syncState.isSignedIn && !syncState.isSyncing) {
            state.refreshPendingSyncCount()
        } else if (!syncState.isSignedIn) {
            state.pendingSyncChangeCount = 0
        }
    }
    val scope = rememberCoroutineScope()
    var liveWritingMarkdown by remember { mutableStateOf("") }
    var writingHeadingJumpRequest by remember(state.selectedWriting?.id) {
        mutableStateOf<Pair<Int, Long>?>(null)
    }
    var newCollectionDialogType by remember { mutableStateOf<Int?>(null) } // TYPE_BOOKSHELF, TYPE_FOLDER, TYPE_CATEGORY
    var showManageCategoriesDialog by remember { mutableStateOf(false) }
    var reorderDialogType by remember { mutableStateOf<Int?>(null) } // TYPE_BOOKSHELF, TYPE_FOLDER
    var renamingSetting by remember { mutableStateOf<SettingRecord?>(null) }
    var pendingDeleteSetting by remember { mutableStateOf<SettingRecord?>(null) }

    InstallWriterImageLoader()

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, state.uiFontScale) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * state.uiFontScale,
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(colorScheme = colorScheme) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ==================== Top Toolbar ====================
                Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TopBarButton(onClick = {
                            state.showSidebar = !state.showSidebar
                            if (!state.showSidebar) state.activeSidebarLayer = null
                        }) {
                            Text(if (state.showSidebar) "◧" else "☰", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = BookLifeBuildConfig.APP_NAME,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        TopBarButton(onClick = { state.showCommandPalette = true }) {
                            Text(stringResource(Res.string.bl_search_cmd_k), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.weight(1f))
                        TopBarButton(onClick = { state.openOrCreateDiary() }) {
                            Text(stringResource(Res.string.bl_today_diary), style = MaterialTheme.typography.labelMedium)
                        }
                        TopBarButton(onClick = { state.createNewWriting() }) {
                            Text(stringResource(Res.string.bl_new_writing), style = MaterialTheme.typography.labelMedium)
                        }
                        TopBarButton(onClick = { state.showAddBookDialog = true }) {
                            Text(stringResource(Res.string.bl_add_book), style = MaterialTheme.typography.labelMedium)
                        }
                        TopBarButton(onClick = { state.toggleFocusMode() }) {
                            Text(
                                text = stringResource(if (state.isFocusMode) Res.string.bl_focus_off else Res.string.bl_focus_on),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        TopBarButton(onClick = onOpenExternalEditor) {
                            Text(stringResource(Res.string.bl_external_editor), style = MaterialTheme.typography.labelMedium)
                        }
                        TopBarButton(
                            enabled = !syncState.isSyncing,
                            onClick = {
                                if (syncState.isSignedIn) {
                                    state.requestLeaveIfDirty { syncManager.startSyncInBackground() }
                                } else {
                                    state.showSettingsDialog = true
                                }
                            },
                        ) {
                            val label = when {
                                syncState.isSyncing -> syncProgressText(
                                    base = stringResource(Res.string.bl_syncing),
                                    completed = syncState.completedFiles,
                                    total = syncState.totalFiles,
                                )
                                syncState.isSignedIn -> AnnotatedString(stringResource(Res.string.bl_sync_now))
                                else -> AnnotatedString(stringResource(Res.string.bl_sign_in))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                                if (syncState.isSignedIn && !syncState.isSyncing) {
                                    val badgeParts = buildList {
                                        if (syncState.hasRemoteChanges) add("↓")
                                        if (state.pendingSyncChangeCount > 0) {
                                            val countText = if (state.pendingSyncChangeCount > 9) "9+" else state.pendingSyncChangeCount.toString()
                                            add("↑$countText")
                                        }
                                    }
                                    if (badgeParts.isNotEmpty()) {
                                        Text(
                                            text = badgeParts.joinToString(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier
                                                .background(
                                                    color = Color(0xFFD93025),
                                                    shape = RoundedCornerShape(50),
                                                )
                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        }
                        TopBarButton(onClick = { state.showSettingsDialog = true }) {
                            Text(stringResource(Res.string.bl_settings), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                HorizontalDivider()

                // ==================== 3-Pane Body + Sidebar Overlay Layer ====================
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val showsMiddlePane = state.showListPane &&
                        (state.activeSection == NavSection.BOOKSHELF ||
                            state.activeSection == NavSection.WRITING ||
                            state.activeSection == NavSection.DIARY ||
                            state.activeSection == NavSection.BOOK_NOTES)
                    val showWritingInspector = state.showWritingInspector &&
                        state.activeSection == NavSection.WRITING &&
                        state.selectedWriting != null
                    val showDiaryInspector = state.showDiaryInspector &&
                        state.activeSection == NavSection.DIARY &&
                        state.selectedDiary != null
                    val showInspector = showWritingInspector || showDiaryInspector

                    val activeInspectorWidthDp = when {
                        showWritingInspector -> state.writingInspectorWidthDp
                        showDiaryInspector -> state.diaryInspectorWidthDp
                        else -> 0f
                    }
                    val reservedListPaneWidthDp = if (showsMiddlePane) {
                        state.listPaneWidthDp.coerceIn(
                            BookLifeAppState.MIN_LIST_PANE_WIDTH_DP,
                            BookLifeAppState.MAX_LIST_PANE_WIDTH_DP,
                        )
                    } else {
                        0f
                    }
                    val reservedInspectorWidthDp = if (showInspector) {
                        activeInspectorWidthDp.coerceIn(
                            BookLifeAppState.MIN_INSPECTOR_WIDTH_DP,
                            BookLifeAppState.MAX_INSPECTOR_WIDTH_DP,
                        )
                    } else {
                        0f
                    }
                    val maxSidebarWidth = (maxWidth.value - reservedListPaneWidthDp - reservedInspectorWidthDp - BookLifeAppState.MIN_MAIN_PANE_WIDTH_DP)
                        .coerceIn(BookLifeAppState.MIN_SIDEBAR_WIDTH_DP, BookLifeAppState.MAX_SIDEBAR_WIDTH_DP)
                    val resolvedSidebarWidth = if (state.showSidebar) {
                        state.sidebarWidthDp.coerceIn(BookLifeAppState.MIN_SIDEBAR_WIDTH_DP, maxSidebarWidth)
                    } else {
                        0f
                    }
                    val maxListPaneWidth = (maxWidth.value - resolvedSidebarWidth - reservedInspectorWidthDp - BookLifeAppState.MIN_MAIN_PANE_WIDTH_DP)
                        .coerceIn(BookLifeAppState.MIN_LIST_PANE_WIDTH_DP, BookLifeAppState.MAX_LIST_PANE_WIDTH_DP)
                    val resolvedListPaneWidth = if (showsMiddlePane) {
                        state.listPaneWidthDp.coerceIn(BookLifeAppState.MIN_LIST_PANE_WIDTH_DP, maxListPaneWidth)
                    } else {
                        0f
                    }
                    val maxInspectorWidth = (maxWidth.value - resolvedSidebarWidth - resolvedListPaneWidth - BookLifeAppState.MIN_MAIN_PANE_WIDTH_DP)
                        .coerceIn(BookLifeAppState.MIN_INSPECTOR_WIDTH_DP, BookLifeAppState.MAX_INSPECTOR_WIDTH_DP)
                    val resolvedInspectorWidth = if (showInspector) {
                        activeInspectorWidthDp.coerceIn(BookLifeAppState.MIN_INSPECTOR_WIDTH_DP, maxInspectorWidth)
                    } else {
                        0f
                    }

                    Row(modifier = Modifier.fillMaxSize()) {
                        // 1. Left Navigation Sidebar
                        if (state.showSidebar) {
                            val lastSummary = syncState.lastSummary
                            val sidebarSyncSummary = when {
                                syncState.isSyncing -> {
                                    val base = stringResource(Res.string.bl_syncing)
                                    if (syncState.totalFiles > 0) "$base (${syncState.completedFiles}/${syncState.totalFiles})" else base
                                }
                                lastSummary != null -> lastSummary.labelRes()
                                syncState.isSignedIn -> syncState.accountEmail.ifBlank { stringResource(Res.string.bl_sync_connected) }
                                else -> stringResource(Res.string.bl_sync_disconnected)
                            }
                            NavigationSidebar(
                                state = state,
                                syncSummary = sidebarSyncSummary,
                                overlayContent = {
                                    val overlayLayer = state.activeSidebarLayer
                                    if (overlayLayer != null) {
                                        SidebarOverlayPanel(
                                            layer = overlayLayer,
                                            state = state,
                                            isDark = isDark,
                                            onManageCategories = { showManageCategoriesDialog = true },
                                            onReorderBookshelves = { reorderDialogType = BookLifeConst.TYPE_BOOKSHELF },
                                            onReorderFolders = { reorderDialogType = BookLifeConst.TYPE_FOLDER },
                                            onRenameSetting = { renamingSetting = it },
                                            onDeleteSetting = { pendingDeleteSetting = it },
                                            onDismiss = { state.activeSidebarLayer = null },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(start = 74.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
                                        )
                                    }
                                },
                                modifier = Modifier.width(resolvedSidebarWidth.dp),
                            )
                            VerticalDivider()
                        }

                        // 2. Middle List Pane (context-aware)
                        if (showsMiddlePane) {
                            when (state.activeSection) {
                                NavSection.BOOKSHELF -> BookshelfListPane(state = state, modifier = Modifier.width(resolvedListPaneWidth.dp))
                                NavSection.WRITING -> WritingListPane(state = state, modifier = Modifier.width(resolvedListPaneWidth.dp))
                                NavSection.DIARY -> DiaryListPane(state = state, modifier = Modifier.width(resolvedListPaneWidth.dp))
                                NavSection.BOOK_NOTES -> BookNotesFeedPane(state = state, modifier = Modifier.width(resolvedListPaneWidth.dp))
                                else -> Unit
                            }
                            VerticalDivider()
                        }

                        // 3. Main Workspace (+ Optional Right Inspector)
                        Row(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            // Primary main pane
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                when (state.activeSection) {
                                    NavSection.BOOKSHELF -> {
                                        val book = state.selectedBook
                                        if (book != null) {
                                            BookDetailPane(
                                                book = book,
                                                comments = state.selectedBookComments,
                                                backlinks = state.selectedBookBacklinks,
                                                state = state,
                                            )
                                        } else {
                                            EmptyWorkspaceState(
                                                title = stringResource(Res.string.bl_empty_bookshelf_msg),
                                                actionLabel = stringResource(Res.string.bl_add_book),
                                                onAction = { state.showAddBookDialog = true },
                                            )
                                        }
                                    }
                                    NavSection.WRITING -> {
                                        val writing = state.selectedWriting
                                        if (writing != null) {
                                            WritingEditorPane(
                                                post = writing,
                                                state = state,
                                                onMarkdownSnapshotChanged = { liveWritingMarkdown = it },
                                                jumpHeadingRequest = writingHeadingJumpRequest,
                                            )
                                        } else {
                                            EmptyWorkspaceState(
                                                title = stringResource(Res.string.bl_empty_writing_msg),
                                                actionLabel = stringResource(Res.string.bl_new_writing),
                                                onAction = { state.createNewWriting() },
                                            )
                                        }
                                    }
                                    NavSection.DIARY -> {
                                        val diary = state.selectedDiary
                                        if (diary != null) {
                                            DiaryDetailPane(
                                                diary = diary,
                                                comments = state.selectedDiaryComments,
                                                state = state,
                                            )
                                        } else {
                                            EmptyWorkspaceState(
                                                title = stringResource(Res.string.bl_empty_diary_msg),
                                                actionLabel = stringResource(Res.string.bl_write_today_diary),
                                                onAction = { state.openOrCreateDiary() },
                                            )
                                        }
                                    }
                                    NavSection.CALENDAR -> {
                                        CalendarWorkspacePane(state = state)
                                    }
                                    NavSection.BOOK_NOTES -> {
                                        val noteBook = state.selectedBookNote?.book ?: state.selectedBook
                                        if (noteBook != null) {
                                            val isSelectedBook = state.selectedBook?.id == noteBook.id
                                            BookDetailPane(
                                                book = noteBook,
                                                comments = if (isSelectedBook) {
                                                    state.selectedBookComments
                                                } else {
                                                    state.repository.listCommentsForPost(noteBook.id)
                                                },
                                                backlinks = if (isSelectedBook) {
                                                    state.selectedBookBacklinks
                                                } else {
                                                    state.repository.listLinkedWritingsForBook(noteBook.syncId)
                                                },
                                                state = state,
                                            )
                                        } else {
                                            EmptyWorkspaceState(
                                                title = stringResource(Res.string.bl_empty_notes_msg),
                                                actionLabel = stringResource(Res.string.bl_go_to_bookshelf),
                                                onAction = { state.activeSection = NavSection.BOOKSHELF },
                                            )
                                        }
                                    }
                                    NavSection.REPORT -> ReportDashboardPane(state = state)
                                    NavSection.PLANNING -> PlanningBoardPane(state = state)
                                    NavSection.IMAGES -> ImageGalleryPane(state = state)
                                }
                            }

                            // 4. Optional Right Inspector
                            if (showWritingInspector) {
                                VerticalDivider()
                                WritingInspectorPane(
                                    post = state.selectedWriting!!,
                                    markdownText = liveWritingMarkdown,
                                    state = state,
                                    onSelectHeading = { idx ->
                                        writingHeadingJumpRequest = idx to System.nanoTime()
                                    },
                                    modifier = Modifier.width(resolvedInspectorWidth.dp),
                                )
                            } else if (showDiaryInspector) {
                                VerticalDivider()
                                DiaryRoutineInspectorPane(
                                    diary = state.selectedDiary!!,
                                    state = state,
                                    modifier = Modifier.width(resolvedInspectorWidth.dp),
                                )
                            }
                        }
                    }

                    if (state.showSidebar) {
                        PaneResizeHandle(
                            currentWidthDp = resolvedSidebarWidth,
                            minWidthDp = BookLifeAppState.MIN_SIDEBAR_WIDTH_DP,
                            maxWidthDp = maxSidebarWidth,
                            increasesToRight = true,
                            onWidthChange = { state.sidebarWidthDp = it },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (resolvedSidebarWidth - 4f).dp),
                        )
                    }

                    if (showsMiddlePane) {
                        val listPaneDividerX = if (state.showSidebar) {
                            resolvedSidebarWidth + 1f + resolvedListPaneWidth
                        } else {
                            resolvedListPaneWidth
                        }
                        PaneResizeHandle(
                            currentWidthDp = resolvedListPaneWidth,
                            minWidthDp = BookLifeAppState.MIN_LIST_PANE_WIDTH_DP,
                            maxWidthDp = maxListPaneWidth,
                            increasesToRight = true,
                            onWidthChange = { state.listPaneWidthDp = it },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (listPaneDividerX - 4f).dp),
                        )
                    }

                    if (showInspector) {
                        PaneResizeHandle(
                            currentWidthDp = resolvedInspectorWidth,
                            minWidthDp = BookLifeAppState.MIN_INSPECTOR_WIDTH_DP,
                            maxWidthDp = maxInspectorWidth,
                            increasesToRight = false,
                            onWidthChange = { nextWidth ->
                                if (showWritingInspector) {
                                    state.writingInspectorWidthDp = nextWidth
                                } else if (showDiaryInspector) {
                                    state.diaryInspectorWidthDp = nextWidth
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(x = -(resolvedInspectorWidth - 4f).dp),
                        )
                    }
                }
            }
        }

        if (state.pendingLeaveAction != null) {
            AlertDialog(
                onDismissRequest = { state.cancelLeave() },
                title = { Text(stringResource(Res.string.bl_unsaved_changes_title)) },
                text = { Text(stringResource(Res.string.bl_unsaved_changes_msg)) },
                confirmButton = {
                    Button(onClick = { state.confirmLeaveWithSave() }) {
                        Text(stringResource(Res.string.bl_save))
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { state.confirmLeaveWithoutSave() }) {
                            Text(
                                stringResource(Res.string.bl_discard_changes),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        TextButton(onClick = { state.cancelLeave() }) {
                            Text(stringResource(Res.string.bl_cancel))
                        }
                    }
                },
            )
        }

        if (state.showSyncExitBlockedDialog) {
            if (!syncState.isSyncing) {
                state.showSyncExitBlockedDialog = false
            } else {
                AlertDialog(
                    onDismissRequest = { state.showSyncExitBlockedDialog = false },
                    title = { Text(stringResource(Res.string.bl_sync_exit_blocked_title)) },
                    text = { Text(stringResource(Res.string.bl_sync_exit_blocked_msg)) },
                    confirmButton = {
                        Button(onClick = { state.showSyncExitBlockedDialog = false }) {
                            Text(stringResource(Res.string.bl_close))
                        }
                    },
                )
            }
        }

        if (state.showAboutDialog) {
            BookLifeAboutDialog(
                appIconPainter = appIconPainter,
                onDismiss = { state.showAboutDialog = false },
            )
        }

        if (state.showSettingsDialog) {
            BookLifeSettingsDialog(
                state = state,
                syncManager = syncManager,
                onCheckForUpdates = onCheckForUpdates,
                onDismiss = { state.showSettingsDialog = false },
            )
        }

        state.updateCheckResult?.let { result ->
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val baseMsg = stringResource(
                        Res.string.bl_update_available_msg,
                        result.latestVersion,
                        result.currentVersion,
                    )
                    val fullMsg = if (result.notes.isNotBlank()) "$baseMsg\n\n${result.notes.trim()}" else baseMsg
                    AlertDialog(
                        onDismissRequest = { state.updateCheckResult = null },
                        title = { Text(stringResource(Res.string.bl_update_available_title)) },
                        text = { Text(fullMsg) },
                        confirmButton = {
                            Button(onClick = {
                                runCatching {
                                    if (Desktop.isDesktopSupported()) {
                                        Desktop.getDesktop().browse(URI(result.downloadUrl))
                                    }
                                }
                                state.updateCheckResult = null
                            }) {
                                Text(stringResource(Res.string.bl_update_download))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { state.updateCheckResult = null }) {
                                Text(stringResource(Res.string.bl_close))
                            }
                        },
                    )
                }
                is UpdateCheckResult.UpToDate -> {
                    AlertDialog(
                        onDismissRequest = { state.updateCheckResult = null },
                        title = { Text(stringResource(Res.string.bl_update_up_to_date_title)) },
                        text = { Text(stringResource(Res.string.bl_update_up_to_date_msg, result.currentVersion)) },
                        confirmButton = {
                            Button(onClick = { state.updateCheckResult = null }) {
                                Text(stringResource(Res.string.bl_close))
                            }
                        },
                    )
                }
                is UpdateCheckResult.Failed -> {
                    AlertDialog(
                        onDismissRequest = { state.updateCheckResult = null },
                        title = { Text(stringResource(Res.string.bl_update_failed_title)) },
                        text = { Text(stringResource(Res.string.bl_update_failed_msg, result.message)) },
                        confirmButton = {
                            Button(onClick = { state.updateCheckResult = null }) {
                                Text(stringResource(Res.string.bl_close))
                            }
                        },
                    )
                }
            }
        }

        if (state.showMarkdownEditorSettingsDialog) {
            WriterSettingsDialog(
                selectedTextSizeLevel = state.editorTextSizeLevel,
                onSelectTextSizeLevel = { state.updateEditorTextSizeLevel(it) },
                selectedLineHeightLevel = state.editorLineHeightLevel,
                onSelectLineHeightLevel = { state.updateEditorLineHeightLevel(it) },
                selectedFontFamily = state.editorFontFamily,
                onSelectFontFamily = { state.updateEditorFontFamily(it) },
                onSetDefaultMarkdownApp = { registerDefaultMarkdownHandler() },
                onDismiss = { state.showMarkdownEditorSettingsDialog = false },
            )
        }

        if (state.showMarkdownViewerSettingsDialog) {
            MarkdownViewerSettingsDialog(
                title = stringResource(Res.string.bl_markdown_viewer_settings_title),
                selectedLineHeightLevel = state.viewerLineHeightLevel,
                onSelectLineHeightLevel = { state.updateViewerLineHeightLevel(it) },
                selectedFontFamily = state.viewerFontFamily,
                onSelectFontFamily = { state.updateViewerFontFamily(it) },
                onDismiss = { state.showMarkdownViewerSettingsDialog = false },
            )
        }

        if (state.showAddBookDialog) {
            AddBookDialog(
                onDismiss = { state.showAddBookDialog = false },
                onConfirmCustom = { title, author, publisher, isbn, pages, readState ->
                    state.createNewBook(title, author, publisher, isbn, pages, readState)
                    state.showAddBookDialog = false
                },
                onConfirmBookItems = { items, readState ->
                    items.forEach { item ->
                        state.createNewBookFromItem(item, readState)
                    }
                    state.showAddBookDialog = false
                },
            )
        }

        if (state.showCommandPalette) {
            CommandPaletteDialog(
                state = state,
                onSyncNow = {
                    if (syncState.isSignedIn) {
                        scope.launch { syncManager.syncNow() }
                    } else {
                        state.showSettingsDialog = true
                    }
                },
                onOpenExternalEditor = onOpenExternalEditor,
                onDismiss = { state.showCommandPalette = false },
            )
        }

        syncState.reauthPromptMessage?.let { reauthMessage ->
            AlertDialog(
                onDismissRequest = { syncManager.dismissReauthPrompt() },
                title = { Text(stringResource(Res.string.bl_reauth_title)) },
                text = { Text(reauthMessage) },
                confirmButton = {
                    Button(onClick = { syncManager.startReauthAndSyncInBackground() }) {
                        Text(stringResource(Res.string.bl_reauth_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { syncManager.dismissReauthPrompt() }) {
                        Text(stringResource(Res.string.bl_cancel))
                    }
                },
            )
        }

        val activeTimer = state.readingTimer
        if (state.showReadingFinishDialog && activeTimer != null) {
            ReadingFinishConfirmDialog(
                timer = activeTimer,
                state = state,
                onDismiss = { state.showReadingFinishDialog = false },
            )
        }

        newCollectionDialogType?.let { type ->
            var nameDraft by remember(type) { mutableStateOf("") }
            val titleText = stringResource(
                when (type) {
                    BookLifeConst.TYPE_BOOKSHELF -> Res.string.bl_create_bookshelf_title
                    BookLifeConst.TYPE_CATEGORY -> Res.string.bl_add_category_title
                    else -> Res.string.bl_create_folder_title
                },
            )
            AlertDialog(
                onDismissRequest = { newCollectionDialogType = null },
                title = { Text(titleText) },
                text = {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        placeholder = { Text(stringResource(Res.string.bl_enter_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = nameDraft.isNotBlank(),
                        onClick = {
                            when (type) {
                                BookLifeConst.TYPE_BOOKSHELF -> state.repository.createBookshelf(nameDraft)
                                BookLifeConst.TYPE_CATEGORY -> state.repository.createCategory(nameDraft)
                                else -> state.repository.createFolder(nameDraft)
                            }
                            state.reloadAll()
                            newCollectionDialogType = null
                        },
                    ) { Text(stringResource(Res.string.bl_create)) }
                },
                dismissButton = { TextButton(onClick = { newCollectionDialogType = null }) { Text(stringResource(Res.string.bl_cancel)) } },
            )
        }

        renamingSetting?.let { target ->
            var renameDraft by remember(target.id) { mutableStateOf(target.name) }
            AlertDialog(
                onDismissRequest = { renamingSetting = null },
                title = { Text(stringResource(Res.string.bl_rename_title)) },
                text = {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        placeholder = { Text(stringResource(Res.string.bl_enter_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = renameDraft.isNotBlank(),
                        onClick = {
                            state.repository.renameSetting(target.id, renameDraft)
                            state.reloadAll()
                            renamingSetting = null
                        },
                    ) { Text(stringResource(Res.string.bl_save)) }
                },
                dismissButton = { TextButton(onClick = { renamingSetting = null }) { Text(stringResource(Res.string.bl_cancel)) } },
            )
        }

        reorderDialogType?.let { type ->
            val items = remember(type, state.bookshelves, state.folders) {
                state.repository.listSettingsByOrder(type)
            }
            val isBookshelf = type == BookLifeConst.TYPE_BOOKSHELF
            CollectionOrderDialog(
                title = stringResource(Res.string.bl_change_order),
                prefKeyPrefix = if (isBookshelf) "dialog_bookshelf_order" else "dialog_folder_order",
                addLabel = stringResource(if (isBookshelf) Res.string.bl_new_bookshelf else Res.string.bl_new_folder),
                addDialogTitle = stringResource(if (isBookshelf) Res.string.bl_create_bookshelf_title else Res.string.bl_create_folder_title),
                deleteDialogTitle = stringResource(if (isBookshelf) Res.string.bl_delete_bookshelf_title else Res.string.bl_delete_folder_title),
                deleteDialogMessage = { target ->
                    stringResource(if (isBookshelf) Res.string.bl_delete_bookshelf_msg else Res.string.bl_delete_folder_msg, target.name)
                },
                items = items,
                onAdd = { name ->
                    if (isBookshelf) {
                        state.repository.createBookshelf(name)
                    } else {
                        state.repository.createFolder(name)
                    }
                    state.reloadAll()
                },
                onRename = { id, newName ->
                    state.repository.renameSetting(id, newName)
                    state.reloadAll()
                },
                onToggleFavorite = { id, favorite ->
                    state.repository.toggleSettingFavorite(id, favorite)
                    state.reloadAll()
                },
                onDelete = { target ->
                    state.repository.deleteSetting(target.id)
                    if (isBookshelf && state.selectedBookshelfFilter == target.value) state.selectedBookshelfFilter = null
                    if (!isBookshelf && state.selectedFolderFilter == target.value) state.selectedFolderFilter = null
                    state.reloadAll()
                },
                onMove = { id, targetIndex ->
                    state.repository.moveSetting(type, id, targetIndex)
                    state.reloadAll()
                },
                onDismiss = { reorderDialogType = null },
            )
        }

        if (showManageCategoriesDialog) {
            val orderedCategories = remember(state.categories) {
                state.repository.listCategoriesByOrder()
            }
            CategoryManageDialog(
                categories = orderedCategories,
                onAdd = { name ->
                    state.repository.createCategory(name)
                    state.reloadAll()
                },
                onRename = { id, newName ->
                    state.repository.renameSetting(id, newName)
                    state.reloadAll()
                },
                onToggleFavorite = { id, favorite ->
                    state.repository.toggleSettingFavorite(id, favorite)
                    state.reloadAll()
                },
                onDelete = { target ->
                    state.repository.deleteSetting(target.id)
                    if (state.selectedCategoryFilter == target.value) state.selectedCategoryFilter = null
                    state.reloadAll()
                },
                onMove = { id, targetIndex ->
                    state.repository.moveCategory(id, targetIndex)
                    state.reloadAll()
                },
                onDismiss = { showManageCategoriesDialog = false },
            )
        }

        pendingDeleteSetting?.let { target ->
            val (delTitle, delMsg) = when (target.type) {
                BookLifeConst.TYPE_BOOKSHELF -> stringResource(Res.string.bl_delete_bookshelf_title) to
                    stringResource(Res.string.bl_delete_bookshelf_msg, target.name)
                BookLifeConst.TYPE_CATEGORY -> stringResource(Res.string.bl_delete_category_title) to
                    stringResource(Res.string.bl_delete_category_msg, target.name)
                else -> stringResource(Res.string.bl_delete_folder_title) to
                    stringResource(Res.string.bl_delete_folder_msg, target.name)
            }
            DeleteConfirmDialog(
                title = delTitle,
                message = delMsg,
                onConfirm = {
                    pendingDeleteSetting = null
                    state.repository.deleteSetting(target.id)
                    if (state.selectedBookshelfFilter == target.value) state.selectedBookshelfFilter = null
                    if (state.selectedCategoryFilter == target.value) state.selectedCategoryFilter = null
                    if (state.selectedFolderFilter == target.value) state.selectedFolderFilter = null
                    state.reloadAll()
                },
                onDismiss = { pendingDeleteSetting = null },
            )
        }
        }
    }
}

@Composable
private fun NavigationSidebar(
    state: BookLifeAppState,
    syncSummary: String,
    overlayContent: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (state.activeSidebarLayer != null) state.activeSidebarLayer = null },
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Primary 4 sections
                SidebarSectionRow(
                    label = "📚 ${stringResource(Res.string.bl_nav_bookshelf)}",
                    selected = state.activeSection == NavSection.BOOKSHELF,
                    trailing = "▸",
                    onClick = {
                        if (state.activeSection == NavSection.BOOKSHELF) {
                            state.activeSidebarLayer = if (state.activeSidebarLayer == SidebarOverlayLayer.BOOKSHELF) {
                                null
                            } else {
                                SidebarOverlayLayer.BOOKSHELF
                            }
                        } else {
                            state.requestLeaveIfDirty {
                                state.activeSection = NavSection.BOOKSHELF
                                state.activeSidebarLayer = SidebarOverlayLayer.BOOKSHELF
                            }
                        }
                    },
                )

                SidebarSectionRow(
                    label = "📅 ${stringResource(Res.string.bl_nav_calendar)}",
                    selected = state.activeSection == NavSection.CALENDAR,
                    onClick = {
                        state.requestLeaveIfDirty {
                            state.activeSidebarLayer = null
                            state.activeSection = NavSection.CALENDAR
                        }
                    },
                )
                SidebarSectionRow(
                    label = "📓 ${stringResource(Res.string.bl_nav_diary)}",
                    selected = state.activeSection == NavSection.DIARY,
                    onClick = {
                        state.requestLeaveIfDirty {
                            state.activeSidebarLayer = null
                            state.activeSection = NavSection.DIARY
                        }
                    },
                )
                SidebarSectionRow(
                    label = "✍️ ${stringResource(Res.string.bl_nav_writing)}",
                    selected = state.activeSection == NavSection.WRITING,
                    trailing = "▸",
                    onClick = {
                        if (state.activeSection == NavSection.WRITING) {
                            state.activeSidebarLayer = if (state.activeSidebarLayer == SidebarOverlayLayer.WRITING) {
                                null
                            } else {
                                SidebarOverlayLayer.WRITING
                            }
                        } else {
                            state.requestLeaveIfDirty {
                                state.activeSection = NavSection.WRITING
                                state.activeSidebarLayer = SidebarOverlayLayer.WRITING
                            }
                        }
                    },
                )

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // Secondary sections
                listOf(
                    NavSection.BOOK_NOTES,
                    NavSection.REPORT,
                    NavSection.PLANNING,
                    NavSection.IMAGES,
                ).forEach { section ->
                    SidebarSectionRow(
                        label = "${section.icon} ${section.labelRes()}",
                        selected = state.activeSection == section,
                        onClick = {
                            state.requestLeaveIfDirty {
                                state.activeSidebarLayer = null
                                state.activeSection = section
                            }
                        },
                    )
                }
            }

            overlayContent()
        }

        state.readingTimer?.let { timer ->
            HorizontalDivider()
            SidebarReadingTimerWidget(
                timer = timer,
                onTogglePause = { state.togglePauseResumeTimer() },
                onRequestFinish = { state.showReadingFinishDialog = true },
            )
        }

        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (state.activeSidebarLayer != null) state.activeSidebarLayer = null },
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = syncSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SidebarSectionRow(
                label = stringResource(Res.string.bl_settings),
                selected = false,
                onClick = {
                    state.activeSidebarLayer = null
                    state.showSettingsDialog = true
                },
            )
        }
    }
}

@Composable
private fun SidebarOverlayPanel(
    layer: SidebarOverlayLayer,
    state: BookLifeAppState,
    isDark: Boolean,
    onManageCategories: () -> Unit,
    onReorderBookshelves: () -> Unit,
    onReorderFolders: () -> Unit,
    onRenameSetting: (SettingRecord) -> Unit,
    onDeleteSetting: (SettingRecord) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val panelBg = if (isDark) Color(0xFF15171D) else Color(0xFF222630)
    val contentPrimary = Color(0xFFF3F5F9)
    val contentSecondary = Color(0xFFB7C0CE)
    val accentColor = MaterialTheme.colorScheme.primary
    val selectedBg = accentColor.copy(alpha = 0.34f)
    val dividerColor = Color.White.copy(alpha = 0.14f)

    Surface(
        color = panelBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        shadowElevation = 12.dp,
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
        ),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(vertical = 10.dp)) {
            when (layer) {
                SidebarOverlayLayer.BOOKSHELF -> {
                    // Header with Bookshelf / Category toggle + sort + close
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OverlayToggleTab(
                            label = stringResource(Res.string.bl_bookshelf_tab),
                            selected = state.bookshelfLayerTab == BookshelfLayerTab.BOOKSHELF,
                            onClick = { state.bookshelfLayerTab = BookshelfLayerTab.BOOKSHELF },
                            modifier = Modifier.weight(1f),
                        )
                        OverlayToggleTab(
                            label = stringResource(Res.string.bl_category_tab),
                            selected = state.bookshelfLayerTab == BookshelfLayerTab.CATEGORY,
                            onClick = { state.bookshelfLayerTab = BookshelfLayerTab.CATEGORY },
                            modifier = Modifier.weight(1f),
                        )
                        OverlaySortIconButton(
                            currentOrder = if (state.bookshelfLayerTab == BookshelfLayerTab.BOOKSHELF) {
                                state.bookshelfSortOrder
                            } else {
                                state.categorySortOrder
                            },
                            onSelectOrder = { order ->
                                if (state.bookshelfLayerTab == BookshelfLayerTab.BOOKSHELF) {
                                    state.bookshelfSortOrder = order
                                } else {
                                    state.categorySortOrder = order
                                }
                            },
                            tint = contentSecondary,
                        )
                        Text(
                            text = "✕",
                            color = contentSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 6.dp))

                    val sortedBookshelves = remember(state.bookshelves, state.bookshelfSortOrder) {
                        state.bookshelves.sortedByCollectionOrder(state.bookshelfSortOrder)
                    }
                    val counts = state.bookCountsSummary

                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (state.bookshelfLayerTab == BookshelfLayerTab.BOOKSHELF) {
                            OverlayItemRow(
                                label = "📚 ${stringResource(Res.string.bl_all_books)}",
                                count = counts.totalCount,
                                selected = state.selectedBookshelfFilter == null && state.selectedCategoryFilter == null && !state.bookshelfFavoriteOnly,
                                textColor = contentPrimary,
                                selectedBg = selectedBg,
                                onClick = {
                                    state.activeSection = NavSection.BOOKSHELF
                                    state.selectedBookshelfFilter = null
                                    state.selectedCategoryFilter = null
                                    state.bookshelfFavoriteOnly = false
                                    state.reloadBooks()
                                },
                            )
                            BookLifeConst.ALL_READ_STATES.forEach { rs ->
                                OverlayItemRow(
                                    label = readStateLabelRes(rs),
                                    count = counts.readStateCounts[rs] ?: 0,
                                    selected = state.selectedBookshelfFilter == rs && state.selectedCategoryFilter == null && !state.bookshelfFavoriteOnly,
                                    textColor = contentSecondary,
                                    selectedBg = selectedBg,
                                    onClick = {
                                        state.activeSection = NavSection.BOOKSHELF
                                        state.selectedBookshelfFilter = rs
                                        state.selectedCategoryFilter = null
                                        state.bookshelfFavoriteOnly = false
                                        state.reloadBooks()
                                    },
                                )
                            }
                            OverlayItemRow(
                                label = stringResource(Res.string.bl_read_state_empty),
                                count = counts.noReadStateCount,
                                selected = state.selectedBookshelfFilter == BookLifeConst.READ_STATE_NONE && state.selectedCategoryFilter == null && !state.bookshelfFavoriteOnly,
                                textColor = contentSecondary,
                                selectedBg = selectedBg,
                                onClick = {
                                    state.activeSection = NavSection.BOOKSHELF
                                    state.selectedBookshelfFilter = BookLifeConst.READ_STATE_NONE
                                    state.selectedCategoryFilter = null
                                    state.bookshelfFavoriteOnly = false
                                    state.reloadBooks()
                                },
                            )
                            OverlayItemRow(
                                label = stringResource(Res.string.bl_favorite_star),
                                count = counts.favoriteCount,
                                selected = state.bookshelfFavoriteOnly,
                                textColor = contentSecondary,
                                selectedBg = selectedBg,
                                onClick = {
                                    state.activeSection = NavSection.BOOKSHELF
                                    state.selectedBookshelfFilter = null
                                    state.selectedCategoryFilter = null
                                    state.bookshelfFavoriteOnly = true
                                    state.reloadBooks()
                                },
                            )

                            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 6.dp))

                            sortedBookshelves.forEach { shelf ->
                                OverlaySettingRow(
                                    setting = shelf,
                                    icon = "#",
                                    count = counts.bookshelfCounts[shelf.value] ?: 0,
                                    selected = state.selectedBookshelfFilter == shelf.value,
                                    textColor = contentPrimary,
                                    selectedBg = selectedBg,
                                    onClick = {
                                        state.activeSection = NavSection.BOOKSHELF
                                        state.selectedBookshelfFilter = shelf.value
                                        state.selectedCategoryFilter = null
                                        state.bookshelfFavoriteOnly = false
                                        state.reloadBooks()
                                    },
                                    onRename = { onRenameSetting(shelf) },
                                    onToggleFavorite = {
                                        state.repository.toggleSettingFavorite(shelf.id, !shelf.isFavorite)
                                        state.reloadAll()
                                    },
                                    onDelete = { onDeleteSetting(shelf) },
                                )
                            }

                            Spacer(Modifier.height(4.dp))
                            OverlayItemRow(
                                label = stringResource(Res.string.bl_change_order),
                                selected = false,
                                textColor = Color(0xFF8AB4F8),
                                selectedBg = selectedBg,
                                onClick = onReorderBookshelves,
                            )
                        } else {
                            OverlayItemRow(
                                label = "📚 ${stringResource(Res.string.bl_all_books)}",
                                count = counts.totalCount,
                                selected = state.selectedBookshelfFilter == null && state.selectedCategoryFilter == null && !state.bookshelfFavoriteOnly,
                                textColor = contentPrimary,
                                selectedBg = selectedBg,
                                onClick = {
                                    state.activeSection = NavSection.BOOKSHELF
                                    state.selectedBookshelfFilter = null
                                    state.selectedCategoryFilter = null
                                    state.bookshelfFavoriteOnly = false
                                    state.reloadBooks()
                                },
                            )
                            OverlayItemRow(
                                label = "🏷 ${stringResource(Res.string.bl_category_empty)}",
                                count = counts.noCategoryCount,
                                selected = state.selectedCategoryFilter == BookLifeConst.CATEGORY_NONE,
                                textColor = contentSecondary,
                                selectedBg = selectedBg,
                                onClick = {
                                    state.activeSection = NavSection.BOOKSHELF
                                    state.selectedCategoryFilter = BookLifeConst.CATEGORY_NONE
                                    state.selectedBookshelfFilter = null
                                    state.bookshelfFavoriteOnly = false
                                    state.reloadBooks()
                                },
                            )
                            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 6.dp))

                            val sortedCategories = remember(state.categories, state.categorySortOrder) {
                                state.categories.sortedByCollectionOrder(state.categorySortOrder)
                            }
                            sortedCategories
                                .filter { (counts.categoryCounts[it.value] ?: 0) > 0 }
                                .forEach { cat ->
                                OverlaySettingRow(
                                    setting = cat,
                                    icon = "🏷",
                                    count = counts.categoryCounts[cat.value] ?: 0,
                                    selected = state.selectedCategoryFilter == cat.value,
                                    textColor = contentPrimary,
                                    selectedBg = selectedBg,
                                    onClick = {
                                        state.activeSection = NavSection.BOOKSHELF
                                        state.selectedCategoryFilter = cat.value
                                        state.selectedBookshelfFilter = null
                                        state.bookshelfFavoriteOnly = false
                                        state.reloadBooks()
                                    },
                                    onRename = { onRenameSetting(cat) },
                                    onToggleFavorite = {
                                        state.repository.toggleSettingFavorite(cat.id, !cat.isFavorite)
                                        state.reloadAll()
                                    },
                                    onDelete = { onDeleteSetting(cat) },
                                )
                            }

                            Spacer(Modifier.height(4.dp))
                            OverlayItemRow(
                                label = stringResource(Res.string.bl_manage_categories),
                                selected = false,
                                textColor = Color(0xFF8AB4F8),
                                selectedBg = selectedBg,
                                onClick = onManageCategories,
                            )
                        }
                    }
                }

                SidebarOverlayLayer.WRITING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "✍️ ${stringResource(Res.string.bl_nav_writing)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = contentPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        OverlaySortIconButton(
                            currentOrder = state.folderSortOrder,
                            onSelectOrder = { state.folderSortOrder = it },
                            tint = contentSecondary,
                        )
                        Text(
                            text = "✕",
                            color = contentSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 6.dp))

                    val sortedFolders = remember(state.folders, state.folderSortOrder) {
                        state.folders.sortedByCollectionOrder(state.folderSortOrder)
                    }
                    val writingCounts = remember(state.writings, state.folders) {
                        state.repository.getWritingCountsSummary()
                    }

                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        OverlayItemRow(
                            label = "✍️ ${stringResource(Res.string.bl_all_writings)}",
                            count = writingCounts.totalCount,
                            selected = state.selectedFolderFilter == null,
                            textColor = contentPrimary,
                            selectedBg = selectedBg,
                            onClick = {
                                state.activeSection = NavSection.WRITING
                                state.selectedFolderFilter = null
                                state.reloadWritings()
                            },
                        )
                        HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 6.dp))

                        sortedFolders.forEach { folder ->
                            OverlaySettingRow(
                                setting = folder,
                                icon = "#",
                                count = writingCounts.folderCounts[folder.value] ?: 0,
                                selected = state.selectedFolderFilter == folder.value,
                                textColor = contentPrimary,
                                selectedBg = selectedBg,
                                onClick = {
                                    state.activeSection = NavSection.WRITING
                                    state.selectedFolderFilter = folder.value
                                    state.reloadWritings()
                                },
                                onRename = { onRenameSetting(folder) },
                                onToggleFavorite = {
                                    state.repository.toggleSettingFavorite(folder.id, !folder.isFavorite)
                                    state.reloadAll()
                                },
                                onDelete = { onDeleteSetting(folder) },
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        OverlayItemRow(
                            label = stringResource(Res.string.bl_change_order),
                            selected = false,
                            textColor = Color(0xFF8AB4F8),
                            selectedBg = selectedBg,
                            onClick = onReorderFolders,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlaySortIconButton(
    currentOrder: CollectionSortOrder,
    onSelectOrder: (CollectionSortOrder) -> Unit,
    tint: Color,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Text(
            text = "⇅",
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable { expanded = true }
                .padding(horizontal = 4.dp, vertical = 4.dp),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            listOf(
                CollectionSortOrder.OLDEST to stringResource(Res.string.bl_sort_oldest),
                CollectionSortOrder.NEWEST to stringResource(Res.string.bl_sort_newest),
                CollectionSortOrder.NAME to stringResource(Res.string.bl_sort_name),
                CollectionSortOrder.CUSTOM to stringResource(Res.string.bl_sort_custom),
            ).forEach { (order, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (currentOrder == order) "✓ $label" else "   $label",
                            fontWeight = if (currentOrder == order) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSelectOrder(order)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun OverlayToggleTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else Color(0xFFB7C0CE),
        )
    }
}

@Composable
private fun OverlayItemRow(
    label: String,
    selected: Boolean,
    textColor: Color,
    selectedBg: Color,
    count: Int? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(
                text = "($count)",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White.copy(alpha = 0.9f) else Color(0xFF9AA4B5),
            )
        }
    }
}

@Composable
private fun OverlaySettingRow(
    setting: SettingRecord,
    icon: String,
    selected: Boolean,
    textColor: Color,
    selectedBg: Color,
    count: Int? = null,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember(setting.id) { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(if (selected) selectedBg else Color.Transparent)
                .pointerInput(setting.id) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                event.changes.forEach { it.consume() }
                                menuExpanded = true
                            }
                        }
                    }
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "$icon ${setting.name}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) Color.White else textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (setting.isFavorite) {
                Text(
                    text = "★",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFD54F),
                )
            }
            if (count != null) {
                Text(
                    text = "($count)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White.copy(alpha = 0.9f) else Color(0xFF9AA4B5),
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.bl_rename)) },
                onClick = {
                    menuExpanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (setting.isFavorite) Res.string.bl_unfavorite else Res.string.bl_favorite,
                        ),
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleFavorite()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.bl_delete), color = MaterialTheme.colorScheme.error) },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun SidebarSectionRow(
    label: String,
    selected: Boolean,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun PostSortIconButton(
    currentOrder: PostSortOrder,
    onSelectOrder: (PostSortOrder) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Text(
            text = "⇅",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { expanded = true }
                .padding(horizontal = 6.dp, vertical = 6.dp),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            listOf(
                PostSortOrder.OLDEST_CREATED to stringResource(Res.string.bl_sort_oldest),
                PostSortOrder.NEWEST_CREATED to stringResource(Res.string.bl_sort_newest),
                PostSortOrder.NAME to stringResource(Res.string.bl_sort_name),
                PostSortOrder.RECENT_UPDATED to stringResource(Res.string.bl_sort_updated),
            ).forEach { (order, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (currentOrder == order) "✓ $label" else "   $label",
                            fontWeight = if (currentOrder == order) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSelectOrder(order)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CollectionOrderDialog(
    title: String,
    prefKeyPrefix: String,
    addLabel: String,
    addDialogTitle: String,
    deleteDialogTitle: String,
    deleteDialogMessage: @Composable (SettingRecord) -> String,
    items: List<SettingRecord>,
    onAdd: (name: String) -> Unit,
    onRename: (id: Long, newName: String) -> Unit,
    onToggleFavorite: (id: Long, favorite: Boolean) -> Unit,
    onDelete: (SettingRecord) -> Unit,
    onMove: (id: Long, targetIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var orderedItems by remember(items) { mutableStateOf(items) }
    var showAddDialog by remember { mutableStateOf(false) }
    var renamingItem by remember { mutableStateOf<SettingRecord?>(null) }
    var deletingItem by remember { mutableStateOf<SettingRecord?>(null) }

    ResizableBookLifeDialogWindow(
        title = title,
        prefKeyPrefix = prefKeyPrefix,
        defaultWidth = 420.dp,
        defaultHeight = 440.dp,
        minWidth = 320.dp,
        minHeight = 280.dp,
        onCloseRequest = onDismiss,
        actions = {
            TextButton(onClick = { showAddDialog = true }) {
                Text(addLabel)
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = onDismiss) {
                Text(stringResource(Res.string.bl_close))
            }
        },
    ) {
        if (orderedItems.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "-",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            DragReorderColumn(
                items = orderedItems,
                itemKey = { it.id },
                spacing = 6.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                onMove = { from, to ->
                    orderedItems = orderedItems.toMutableList().also { list ->
                        val moved = list.removeAt(from)
                        list.add(to, moved)
                    }
                },
                onDragEnd = { movedKey, _, finalIndex ->
                    onMove(movedKey as Long, finalIndex)
                },
            ) { _, item, isDragging, dragHandleModifier ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    tonalElevation = if (isDragging) 4.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clickable { renamingItem = item }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (item.isFavorite) "★" else "☆",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (item.isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onToggleFavorite(item.id, !item.isFavorite) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(Res.string.bl_delete),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { deletingItem = item }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        DragHandleDots(modifier = dragHandleModifier)
                    }
                }
            }
        }

        if (showAddDialog) {
            var nameDraft by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text(addDialogTitle) },
                text = {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        placeholder = { Text(stringResource(Res.string.bl_enter_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = nameDraft.isNotBlank(),
                        onClick = {
                            onAdd(nameDraft.trim())
                            showAddDialog = false
                        },
                    ) { Text(stringResource(Res.string.bl_create)) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text(stringResource(Res.string.bl_cancel)) }
                },
            )
        }

        renamingItem?.let { target ->
            var nameDraft by remember(target.id) { mutableStateOf(target.name) }
            AlertDialog(
                onDismissRequest = { renamingItem = null },
                title = { Text(stringResource(Res.string.bl_rename_title)) },
                text = {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        placeholder = { Text(stringResource(Res.string.bl_enter_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = nameDraft.isNotBlank(),
                        onClick = {
                            onRename(target.id, nameDraft.trim())
                            renamingItem = null
                        },
                    ) { Text(stringResource(Res.string.bl_save)) }
                },
                dismissButton = {
                    TextButton(onClick = { renamingItem = null }) { Text(stringResource(Res.string.bl_cancel)) }
                },
            )
        }

        deletingItem?.let { target ->
            DeleteConfirmDialog(
                title = deleteDialogTitle,
                message = deleteDialogMessage(target),
                onConfirm = {
                    onDelete(target)
                    deletingItem = null
                },
                onDismiss = { deletingItem = null },
            )
        }
    }
}

@Composable
private fun CategoryManageDialog(
    categories: List<SettingRecord>,
    onAdd: (name: String) -> Unit,
    onRename: (id: Long, newName: String) -> Unit,
    onToggleFavorite: (id: Long, favorite: Boolean) -> Unit,
    onDelete: (SettingRecord) -> Unit,
    onMove: (id: Long, targetIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var orderedCategories by remember(categories) { mutableStateOf(categories) }
    var showAddDialog by remember { mutableStateOf(false) }
    var renamingCategory by remember { mutableStateOf<SettingRecord?>(null) }
    var deletingCategory by remember { mutableStateOf<SettingRecord?>(null) }

    ResizableBookLifeDialogWindow(
        title = stringResource(Res.string.bl_manage_categories),
        prefKeyPrefix = "dialog_category_manage",
        defaultWidth = 480.dp,
        defaultHeight = 460.dp,
        minWidth = 360.dp,
        minHeight = 300.dp,
        onCloseRequest = onDismiss,
        actions = {
            TextButton(onClick = { showAddDialog = true }) {
                Text(stringResource(Res.string.bl_add_short))
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = onDismiss) {
                Text(stringResource(Res.string.bl_close))
            }
        },
    ) {
        if (orderedCategories.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(Res.string.bl_no_categories),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            DragReorderColumn(
                items = orderedCategories,
                itemKey = { it.id },
                spacing = 6.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                onMove = { from, to ->
                    orderedCategories = orderedCategories.toMutableList().also { list ->
                        val moved = list.removeAt(from)
                        list.add(to, moved)
                    }
                },
                onDragEnd = { movedKey, _, finalIndex ->
                    onMove(movedKey as Long, finalIndex)
                },
            ) { _, cat, isDragging, dragHandleModifier ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    tonalElevation = if (isDragging) 4.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clickable { renamingCategory = cat }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (cat.isFavorite) "★" else "☆",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (cat.isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onToggleFavorite(cat.id, !cat.isFavorite) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(Res.string.bl_delete),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { deletingCategory = cat }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        DragHandleDots(modifier = dragHandleModifier)
                    }
                }
            }
        }

        if (showAddDialog) {
            var nameDraft by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text(stringResource(Res.string.bl_add_category_title)) },
                text = {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        placeholder = { Text(stringResource(Res.string.bl_enter_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = nameDraft.isNotBlank(),
                        onClick = {
                            onAdd(nameDraft.trim())
                            showAddDialog = false
                        },
                    ) { Text(stringResource(Res.string.bl_create)) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text(stringResource(Res.string.bl_cancel)) }
                },
            )
        }

        renamingCategory?.let { target ->
            var nameDraft by remember(target.id) { mutableStateOf(target.name) }
            AlertDialog(
                onDismissRequest = { renamingCategory = null },
                title = { Text(stringResource(Res.string.bl_rename_title)) },
                text = {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        placeholder = { Text(stringResource(Res.string.bl_enter_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = nameDraft.isNotBlank(),
                        onClick = {
                            onRename(target.id, nameDraft.trim())
                            renamingCategory = null
                        },
                    ) { Text(stringResource(Res.string.bl_save)) }
                },
                dismissButton = {
                    TextButton(onClick = { renamingCategory = null }) { Text(stringResource(Res.string.bl_cancel)) }
                },
            )
        }

        deletingCategory?.let { target ->
            DeleteConfirmDialog(
                title = stringResource(Res.string.bl_delete_category_title),
                message = stringResource(Res.string.bl_delete_category_msg, target.name),
                onConfirm = {
                    onDelete(target)
                    deletingCategory = null
                },
                onDismiss = { deletingCategory = null },
            )
        }
    }
}

@Composable
private fun BookLifeAboutDialog(
    appIconPainter: Painter?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (appIconPainter != null) {
                    Image(
                        painter = appIconPainter,
                        contentDescription = BookLifeBuildConfig.APP_NAME,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = "BookLife",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(Res.string.bl_update_current_version, BookLifeBuildConfig.APP_VERSION),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (BookLifeBuildConfig.BUILD_TIME.isNotBlank()) {
                    val buildTimeDisplay = if (BookLifeBuildConfig.IS_RELEASE && BookLifeBuildConfig.GIT_HASH.isNotBlank()) {
                        "${BookLifeBuildConfig.BUILD_TIME} (${BookLifeBuildConfig.GIT_HASH})"
                    } else {
                        BookLifeBuildConfig.BUILD_TIME
                    }
                    Text(
                        text = buildTimeDisplay,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                ClickableAboutLink(
                    label = "Github",
                    url = "https://github.com/dajkim76/BookLifeDesktop",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Developed by:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ClickableAboutLink(
                    label = "Daejeong Kim",
                    url = "https://solutionapps2025.blogspot.com/",
                )
                ClickableAboutLink(
                    label = "kimdaejeong@gmail.com",
                    url = "mailto:kimdaejeong@gmail.com",
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.bl_close))
            }
        },
    )
}

@Composable
private fun ClickableAboutLink(
    label: String,
    url: String,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
        ),
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable {
                runCatching {
                    if (!Desktop.isDesktopSupported()) return@runCatching
                    val desktop = Desktop.getDesktop()
                    val uri = URI(url)
                    if (url.startsWith("mailto:") && desktop.isSupported(Desktop.Action.MAIL)) {
                        desktop.mail(uri)
                    } else if (desktop.isSupported(Desktop.Action.BROWSE)) {
                        desktop.browse(uri)
                    }
                }
            },
    )
}

@Composable
private fun TopBarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        color = Color.Transparent,
        contentColor = contentColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.height(28.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
internal fun CompactOutlinedInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    showClearButton: Boolean = false,
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                },
            )
        }
        if (showClearButton && value.isNotEmpty()) {
            SearchClearTrailingIcon(query = value, onClear = { onValueChange("") })
        }
    }
}

@Composable
internal fun SearchClearTrailingIcon(
    query: String,
    onClear: () -> Unit,
) {
    if (query.isNotEmpty()) {
        Text(
            text = "✕",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable(onClick = onClear)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun EmptyWorkspaceState(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun PaneResizeHandle(
    currentWidthDp: Float,
    minWidthDp: Float,
    maxWidthDp: Float,
    increasesToRight: Boolean,
    onWidthChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestCurrentWidth by rememberUpdatedState(currentWidthDp)
    val latestMinWidth by rememberUpdatedState(minWidthDp)
    val latestMaxWidth by rememberUpdatedState(maxWidthDp)
    val latestIncreasesToRight by rememberUpdatedState(increasesToRight)
    val latestOnWidthChange by rememberUpdatedState(onWidthChange)
    val latestDensity by rememberUpdatedState(LocalDensity.current.density)
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .width(9.dp)
            .fillMaxHeight()
            .onGloballyPositioned { handleCoords = it }
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startCoords = handleCoords?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val startPointerX = startCoords.positionInWindow().x + down.position.x
                    val startWidth = latestCurrentWidth
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        val currentCoords = handleCoords?.takeIf { it.isAttached } ?: continue
                        val currentPointerX = currentCoords.positionInWindow().x + change.position.x
                        val deltaDp = (currentPointerX - startPointerX) / latestDensity
                        val signedDelta = if (latestIncreasesToRight) deltaDp else -deltaDp
                        val nextWidth = (startWidth + signedDelta).coerceIn(latestMinWidth, latestMaxWidth)
                        latestOnWidthChange(nextWidth)
                    }
                }
            },
    )
}
