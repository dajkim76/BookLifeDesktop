package com.mdiwebma.booklife.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil3.compose.setSingletonImageLoaderFactory
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.writer.image.createWriterImageLoader
import com.mdiwebma.writer.registerDefaultMarkdownHandler
import com.mdiwebma.writer.settings.WriterSettingsDialog
import com.mdiwebma.booklife.sync.DesktopSyncManager
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_add_book
import writer.shared.generated.resources.bl_app_title
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_create
import writer.shared.generated.resources.bl_create_bookshelf_title
import writer.shared.generated.resources.bl_create_folder_title
import writer.shared.generated.resources.bl_empty_bookshelf_msg
import writer.shared.generated.resources.bl_empty_diary_msg
import writer.shared.generated.resources.bl_empty_notes_msg
import writer.shared.generated.resources.bl_empty_writing_msg
import writer.shared.generated.resources.bl_enter_name_hint
import writer.shared.generated.resources.bl_external_editor
import writer.shared.generated.resources.bl_favorite_star
import writer.shared.generated.resources.bl_focus_off
import writer.shared.generated.resources.bl_focus_on
import writer.shared.generated.resources.bl_go_to_bookshelf
import writer.shared.generated.resources.bl_inspector_off
import writer.shared.generated.resources.bl_inspector_on
import writer.shared.generated.resources.bl_nav_bookshelf
import writer.shared.generated.resources.bl_nav_calendar
import writer.shared.generated.resources.bl_nav_diary
import writer.shared.generated.resources.bl_nav_writing
import writer.shared.generated.resources.bl_new_bookshelf
import writer.shared.generated.resources.bl_new_folder
import writer.shared.generated.resources.bl_new_writing
import writer.shared.generated.resources.bl_search_cmd_k
import writer.shared.generated.resources.bl_settings
import writer.shared.generated.resources.bl_sign_in
import writer.shared.generated.resources.bl_split_off
import writer.shared.generated.resources.bl_split_on
import writer.shared.generated.resources.bl_sync_connected
import writer.shared.generated.resources.bl_sync_disconnected
import writer.shared.generated.resources.bl_sync_now
import writer.shared.generated.resources.bl_syncing
import writer.shared.generated.resources.bl_write_today_diary

@Composable
fun BookLifeDesktopApp(
    state: BookLifeAppState,
    syncManager: DesktopSyncManager,
    onOpenExternalEditor: () -> Unit,
) {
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
    val scope = rememberCoroutineScope()
    var liveWritingMarkdown by remember { mutableStateOf("") }
    var newCollectionDialogType by remember { mutableStateOf<Int?>(null) } // TYPE_BOOKSHELF or TYPE_FOLDER

    setSingletonImageLoaderFactory { context ->
        createWriterImageLoader(context)
    }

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
                        TextButton(onClick = { state.showSidebar = !state.showSidebar }) {
                            Text(if (state.showSidebar) "◧" else "☰", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = stringResource(Res.string.bl_app_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(onClick = { state.showCommandPalette = true }) {
                            Text(stringResource(Res.string.bl_search_cmd_k), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { state.createNewWriting() }) {
                            Text(stringResource(Res.string.bl_new_writing), style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = { state.showAddBookDialog = true }) {
                            Text(stringResource(Res.string.bl_add_book), style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = { state.toggleSplitView() }) {
                            Text(
                                text = stringResource(if (state.splitViewBook != null) Res.string.bl_split_off else Res.string.bl_split_on),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        TextButton(onClick = { state.showInspector = !state.showInspector }) {
                            Text(
                                text = stringResource(if (state.showInspector) Res.string.bl_inspector_off else Res.string.bl_inspector_on),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        TextButton(onClick = { state.toggleFocusMode() }) {
                            Text(
                                text = stringResource(if (state.isFocusMode) Res.string.bl_focus_off else Res.string.bl_focus_on),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        TextButton(onClick = onOpenExternalEditor) {
                            Text(stringResource(Res.string.bl_external_editor), style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            enabled = !syncState.isSyncing,
                            onClick = {
                                if (syncState.isSignedIn) {
                                    scope.launch { syncManager.syncNow() }
                                } else {
                                    state.showSettingsDialog = true
                                }
                            },
                        ) {
                            val label = when {
                                syncState.isSyncing -> stringResource(Res.string.bl_syncing)
                                syncState.isSignedIn -> stringResource(Res.string.bl_sync_now)
                                else -> stringResource(Res.string.bl_sign_in)
                            }
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                HorizontalDivider()

                // ==================== 3-Pane Body ====================
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // 1. Left Navigation Sidebar
                    if (state.showSidebar) {
                        NavigationSidebar(
                            state = state,
                            syncSummary = syncState.lastSummary.ifBlank {
                                if (syncState.isSignedIn) syncState.accountEmail.ifBlank { stringResource(Res.string.bl_sync_connected) }
                                else stringResource(Res.string.bl_sync_disconnected)
                            },
                            onAddBookshelf = { newCollectionDialogType = BookLifeConst.TYPE_BOOKSHELF },
                            onAddFolder = { newCollectionDialogType = BookLifeConst.TYPE_FOLDER },
                            modifier = Modifier.width(220.dp),
                        )
                        VerticalDivider()
                    }

                    // 2. Middle List Pane (context-aware)
                    val showsMiddlePane = state.showListPane &&
                        (state.activeSection == NavSection.BOOKSHELF ||
                            state.activeSection == NavSection.WRITING ||
                            state.activeSection == NavSection.DIARY ||
                            state.activeSection == NavSection.BOOK_NOTES)
                    if (showsMiddlePane) {
                        when (state.activeSection) {
                            NavSection.BOOKSHELF -> BookshelfListPane(state = state, modifier = Modifier.width(290.dp))
                            NavSection.WRITING -> WritingListPane(state = state, modifier = Modifier.width(280.dp))
                            NavSection.DIARY -> DiaryListPane(state = state, modifier = Modifier.width(280.dp))
                            NavSection.BOOK_NOTES -> BookNotesFeedPane(state = state, modifier = Modifier.width(310.dp))
                            else -> Unit
                        }
                        VerticalDivider()
                    }

                    // 3. Main Workspace (+ Optional Split View)
                    Row(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        // Left split pane (book detail when writing in split mode)
                        val splitBook = state.splitViewBook
                        if (splitBook != null && state.activeSection == NavSection.WRITING) {
                            val splitComments = remember(splitBook.id, state.selectedBookComments) {
                                state.repository.listCommentsForPost(splitBook.id)
                            }
                            BookDetailPane(
                                book = splitBook,
                                comments = splitComments,
                                backlinks = emptyList(),
                                state = state,
                                compactSplit = true,
                                onCloseSplit = { state.splitViewBook = null },
                                modifier = Modifier.weight(0.45f).fillMaxHeight(),
                            )
                            VerticalDivider()
                        }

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
                                            onAction = { state.createNewDiary() },
                                        )
                                    }
                                }
                                NavSection.CALENDAR -> {
                                    CalendarWorkspacePane(state = state)
                                }
                                NavSection.BOOK_NOTES -> {
                                    val noteBook = state.selectedBookNote?.book ?: state.selectedBook
                                    if (noteBook != null) {
                                        BookDetailPane(
                                            book = noteBook,
                                            comments = state.repository.listCommentsForPost(noteBook.id),
                                            backlinks = state.repository.listLinkedWritingsForBook(noteBook.syncId),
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
                                NavSection.CATEGORY -> CategoryManagerPane(state = state)
                            }
                        }

                        // 4. Optional Right Inspector
                        if (state.showInspector && state.activeSection == NavSection.WRITING && state.selectedWriting != null) {
                            VerticalDivider()
                            WritingInspectorPane(
                                post = state.selectedWriting!!,
                                markdownText = liveWritingMarkdown,
                                state = state,
                                modifier = Modifier.width(250.dp),
                            )
                        } else if (state.showInspector && state.activeSection == NavSection.DIARY && state.selectedDiary != null) {
                            VerticalDivider()
                            DiaryRoutineInspectorPane(
                                diary = state.selectedDiary!!,
                                state = state,
                                modifier = Modifier.width(250.dp),
                            )
                        }
                    }
                }
            }
        }

        if (state.showSettingsDialog) {
            BookLifeSettingsDialog(
                state = state,
                syncManager = syncManager,
                onDismiss = { state.showSettingsDialog = false },
            )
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

        if (state.showAddBookDialog) {
            AddBookDialog(
                onDismiss = { state.showAddBookDialog = false },
                onConfirm = { title, author, publisher, isbn, pages, readState ->
                    state.createNewBook(title, author, publisher, isbn, pages, readState)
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
                if (type == BookLifeConst.TYPE_BOOKSHELF) Res.string.bl_create_bookshelf_title else Res.string.bl_create_folder_title,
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
                            if (type == BookLifeConst.TYPE_BOOKSHELF) {
                                state.repository.createBookshelf(nameDraft)
                            } else {
                                state.repository.createFolder(nameDraft)
                            }
                            state.reloadAll()
                            newCollectionDialogType = null
                        },
                    ) { Text(stringResource(Res.string.bl_create)) }
                },
                dismissButton = { TextButton(onClick = { newCollectionDialogType = null }) { Text(stringResource(Res.string.bl_cancel)) } },
            )
        }
        }
    }
}

@Composable
private fun NavigationSidebar(
    state: BookLifeAppState,
    syncSummary: String,
    onAddBookshelf: () -> Unit,
    onAddFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Primary 4 sections
            SidebarSectionRow(
                label = "📚 ${stringResource(Res.string.bl_nav_bookshelf)}",
                selected = state.activeSection == NavSection.BOOKSHELF && state.selectedBookshelfFilter == null && !state.bookshelfFavoriteOnly,
                onClick = {
                    state.activeSection = NavSection.BOOKSHELF
                    state.selectedBookshelfFilter = null
                    state.bookshelfFavoriteOnly = false
                    state.reloadBooks()
                },
            )
            // Bookshelf sub-tree
            if (state.activeSection == NavSection.BOOKSHELF) {
                BookLifeConst.ALL_READ_STATES.forEach { rs ->
                    SidebarSubRow(
                        label = readStateLabelRes(rs),
                        selected = state.selectedBookshelfFilter == rs && !state.bookshelfFavoriteOnly,
                        onClick = {
                            state.selectedBookshelfFilter = rs
                            state.bookshelfFavoriteOnly = false
                            state.reloadBooks()
                        },
                    )
                }
                SidebarSubRow(
                    label = stringResource(Res.string.bl_favorite_star),
                    selected = state.bookshelfFavoriteOnly,
                    onClick = {
                        state.selectedBookshelfFilter = null
                        state.bookshelfFavoriteOnly = true
                        state.reloadBooks()
                    },
                )
                state.bookshelves.forEach { shelf ->
                    SidebarSubRow(
                        label = "📁 ${shelf.name}",
                        selected = state.selectedBookshelfFilter == shelf.value,
                        onClick = {
                            state.selectedBookshelfFilter = shelf.value
                            state.bookshelfFavoriteOnly = false
                            state.reloadBooks()
                        },
                    )
                }
                SidebarSubRow(label = stringResource(Res.string.bl_new_bookshelf), selected = false, onClick = onAddBookshelf)
            }

            SidebarSectionRow(
                label = "📅 ${stringResource(Res.string.bl_nav_calendar)}",
                selected = state.activeSection == NavSection.CALENDAR,
                onClick = { state.activeSection = NavSection.CALENDAR },
            )
            SidebarSectionRow(
                label = "📓 ${stringResource(Res.string.bl_nav_diary)}",
                selected = state.activeSection == NavSection.DIARY,
                onClick = { state.activeSection = NavSection.DIARY },
            )
            SidebarSectionRow(
                label = "✍️ ${stringResource(Res.string.bl_nav_writing)}",
                selected = state.activeSection == NavSection.WRITING && state.selectedFolderFilter == null,
                onClick = {
                    state.activeSection = NavSection.WRITING
                    state.selectedFolderFilter = null
                    state.reloadWritings()
                },
            )
            if (state.activeSection == NavSection.WRITING) {
                state.folders.forEach { folder ->
                    SidebarSubRow(
                        label = "📂 ${folder.name}",
                        selected = state.selectedFolderFilter == folder.value,
                        onClick = {
                            state.selectedFolderFilter = folder.value
                            state.reloadWritings()
                        },
                    )
                }
                SidebarSubRow(label = stringResource(Res.string.bl_new_folder), selected = false, onClick = onAddFolder)
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            // Secondary sections
            listOf(
                NavSection.BOOK_NOTES,
                NavSection.REPORT,
                NavSection.PLANNING,
                NavSection.IMAGES,
                NavSection.CATEGORY,
            ).forEach { section ->
                SidebarSectionRow(
                    label = "${section.icon} ${section.labelRes()}",
                    selected = state.activeSection == section,
                    onClick = { state.activeSection = section },
                )
            }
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
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                onClick = { state.showSettingsDialog = true },
            )
        }
    }
}

@Composable
private fun SidebarSectionRow(label: String, selected: Boolean, onClick: () -> Unit) {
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
        )
    }
}

@Composable
private fun SidebarSubRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
