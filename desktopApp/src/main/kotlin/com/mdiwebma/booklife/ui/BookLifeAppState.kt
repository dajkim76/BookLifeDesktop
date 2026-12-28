package com.mdiwebma.booklife.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import com.mdiwebma.booklife.config.BookLifeBuildConfig
import com.mdiwebma.booklife.data.BookInfoData
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.booklife.data.BookLifeRepository
import com.mdiwebma.booklife.data.BookNoteWithBook
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.DayReadLogSummary
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.booklife.data.ReadingTimerState
import com.mdiwebma.booklife.data.SettingRecord
import com.mdiwebma.booklife.update.UpdateCheckResult
import com.mdiwebma.writer.settings.EditorFontFamily
import com.mdiwebma.writer.settings.EditorLineHeightPreset
import com.mdiwebma.writer.settings.EditorTextSizePreset
import com.mdiwebma.writer.settings.WriterSettings
import com.mdiwebma.writer.settings.toComposeFontFamily
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

enum class NavSection(val label: String, val icon: String, val phaseReady: Boolean) {
    BOOKSHELF("책장", "📚", true),
    CALENDAR("캘린더", "📅", true),
    DIARY("일기", "📓", true),
    WRITING("글쓰기", "✍️", true),
    BOOK_NOTES("전체 책노트", "📝", true),
    REPORT("리포트", "📊", true),
    PLANNING("플래닝", "🎯", true),
    IMAGES("이미지", "🖼", true),
}

enum class SidebarOverlayLayer {
    BOOKSHELF,
    WRITING,
}

enum class BookshelfLayerTab {
    BOOKSHELF,
    CATEGORY,
}

enum class CollectionSortOrder {
    OLDEST,
    NEWEST,
    NAME,
    CUSTOM,
}

enum class PostSortOrder {
    OLDEST_CREATED,
    NEWEST_CREATED,
    NAME,
    RECENT_UPDATED,
}

enum class BookNoteSortOrder {
    OLDEST_CREATED,
    NEWEST_CREATED,
    PAGE_ASC,
    PAGE_DESC,
}

enum class AllBookNotesSortOrder {
    NEWEST,
    OLDEST,
}

enum class PlanTab {
    MISSION,
    ANNUAL,
    MONTHLY,
    WEEKLY,
}

fun List<CommentRecord>.sortedByBookNoteOrder(order: BookNoteSortOrder): List<CommentRecord> = when (order) {
    BookNoteSortOrder.OLDEST_CREATED -> sortedWith(
        compareBy<CommentRecord> { it.createdTime }.thenBy { it.id },
    )
    BookNoteSortOrder.NEWEST_CREATED -> sortedWith(
        compareByDescending<CommentRecord> { it.createdTime }.thenByDescending { it.id },
    )
    BookNoteSortOrder.PAGE_ASC -> sortedWith(
        compareBy<CommentRecord> {
            val page = it.parsedBookNoteInfo()?.page ?: 0
            if (page > 0) page else Int.MAX_VALUE
        }.thenBy { it.createdTime }.thenBy { it.id },
    )
    BookNoteSortOrder.PAGE_DESC -> sortedWith(
        compareByDescending<CommentRecord> { it.parsedBookNoteInfo()?.page ?: 0 }
            .thenByDescending { it.createdTime }
            .thenByDescending { it.id },
    )
}

fun List<SettingRecord>.sortedByCollectionOrder(order: CollectionSortOrder): List<SettingRecord> = when (order) {
    CollectionSortOrder.OLDEST -> sortedWith(
        compareByDescending<SettingRecord> { it.favoriteValue }
            .thenBy { it.createdTime }
            .thenBy { it.id },
    )
    CollectionSortOrder.NEWEST -> sortedWith(
        compareByDescending<SettingRecord> { it.favoriteValue }
            .thenByDescending { it.createdTime }
            .thenByDescending { it.id },
    )
    CollectionSortOrder.NAME -> sortedWith(
        compareByDescending<SettingRecord> { it.favoriteValue }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
    )
    CollectionSortOrder.CUSTOM -> sortedWith(
        compareByDescending<SettingRecord> { it.isFavorite }
            .thenBy { it.updatedTime }
            .thenBy { it.createdTime }
            .thenBy { it.syncId },
    )
}

fun List<PostRecord>.sortedByPostOrder(
    order: PostSortOrder,
    favoritesFirst: Boolean = false,
): List<PostRecord> {
    val baseComparator: Comparator<PostRecord> = when (order) {
        PostSortOrder.OLDEST_CREATED -> compareBy<PostRecord> { it.createdTime }.thenBy { it.id }
        PostSortOrder.NEWEST_CREATED -> compareByDescending<PostRecord> { it.createdTime }.thenByDescending { it.id }
        PostSortOrder.NAME -> compareBy<PostRecord, String>(String.CASE_INSENSITIVE_ORDER) { it.title.trim() }
            .thenByDescending { it.updatedTime }
        PostSortOrder.RECENT_UPDATED -> compareByDescending<PostRecord> { it.lastActivityTime }.thenByDescending { it.id }
    }
    return if (favoritesFirst) {
        sortedWith(compareByDescending<PostRecord> { it.favorite }.then(baseComparator))
    } else {
        sortedWith(baseComparator)
    }
}

fun PostSortOrder.toSqlOrderBy(favoritesFirst: Boolean = false): String {
    val base = when (this) {
        PostSortOrder.OLDEST_CREATED -> "post.created_time ASC, post.id ASC"
        PostSortOrder.NEWEST_CREATED -> "post.created_time DESC, post.id DESC"
        PostSortOrder.NAME -> "TRIM(post.title) COLLATE NOCASE ASC, post.updated_time DESC, post.id DESC"
        PostSortOrder.RECENT_UPDATED -> "${BookLifeRepository.EFFECTIVE_UPDATED_EXPR} DESC, post.id DESC"
    }
    return if (favoritesFirst) "(post.favorite != 0) DESC, $base" else base
}

enum class ThemePreference(val label: String) {
    SYSTEM("시스템 설정"),
    LIGHT("라이트"),
    DARK("다크"),
}

enum class LanguagePreference {
    SYSTEM,
    EN,
    KO,
}

class BookLifeAppState(
    val repository: BookLifeRepository,
    val writerSettings: WriterSettings = WriterSettings(),
) {
    var activeSection by mutableStateOf(NavSection.BOOKSHELF)

    // Layout toggles
    var showSidebar by mutableStateOf(true)
    var sidebarWidthDp by mutableStateOf(DEFAULT_SIDEBAR_WIDTH_DP)
    var showListPane by mutableStateOf(true)
    var listPaneWidthDp by mutableStateOf(DEFAULT_LIST_PANE_WIDTH_DP)
    var showDiaryInspector by mutableStateOf(true)
    var showWritingInspector by mutableStateOf(true)
    var diaryInspectorWidthDp by mutableStateOf(DEFAULT_INSPECTOR_WIDTH_DP)
    var writingInspectorWidthDp by mutableStateOf(DEFAULT_INSPECTOR_WIDTH_DP)
    private var showDiaryInspectorBeforeFocus = true
    private var showWritingInspectorBeforeFocus = true
    var isFocusMode by mutableStateOf(false)
    var activeSidebarLayer by mutableStateOf<SidebarOverlayLayer?>(null)
    var bookshelfLayerTab by mutableStateOf(BookshelfLayerTab.BOOKSHELF)
    var bookshelfSortOrder by mutableStateOf(CollectionSortOrder.OLDEST)
    var categorySortOrder by mutableStateOf(CollectionSortOrder.CUSTOM)
    var folderSortOrder by mutableStateOf(CollectionSortOrder.OLDEST)
    var bookSortOrder by mutableStateOf(PostSortOrder.RECENT_UPDATED)
    var writingSortOrder by mutableStateOf(PostSortOrder.RECENT_UPDATED)
    var bookNoteSortOrder by mutableStateOf(BookNoteSortOrder.NEWEST_CREATED)
    var allBookNotesSortOrder by mutableStateOf(AllBookNotesSortOrder.NEWEST)
    var diaryNoteSortOrder by mutableStateOf(AllBookNotesSortOrder.NEWEST)
    var writingNoteSortOrder by mutableStateOf(AllBookNotesSortOrder.NEWEST)
    var activePlanTab by mutableStateOf(PlanTab.MISSION)
    var showPlanningMission by mutableStateOf(true)
    var showPlanningAnnual by mutableStateOf(true)
    var showDiaryMission by mutableStateOf(true)
    var showDiaryAnnual by mutableStateOf(true)
    var showDiaryMonthly by mutableStateOf(true)
    var showDiaryWeekly by mutableStateOf(true)
    var showSettingsDialog by mutableStateOf(false)
    var showAboutDialog by mutableStateOf(false)
    var showMarkdownEditorSettingsDialog by mutableStateOf(false)
    var showMarkdownViewerSettingsDialog by mutableStateOf(false)
    var showAddBookDialog by mutableStateOf(false)
    var showCommandPalette by mutableStateOf(false)
    var showSyncExitBlockedDialog by mutableStateOf(false)
    var autoCheckUpdates by mutableStateOf(true)
    var isCheckingForUpdates by mutableStateOf(false)
    var updateCheckResult by mutableStateOf<UpdateCheckResult?>(null)
    var pendingSyncChangeCount by mutableStateOf(0)

    // Explicit-save dirty guard for active Diary / Writing editor
    var hasUnsavedPostChanges by mutableStateOf(false)
    var pendingLeaveAction by mutableStateOf<(() -> Unit)?>(null)
    private var activeEditorSaveAction: (() -> Unit)? = null
    private var activeEditorDiscardAction: (() -> Unit)? = null

    fun registerEditorDirtyHandlers(onSave: () -> Unit, onDiscard: () -> Unit) {
        activeEditorSaveAction = onSave
        activeEditorDiscardAction = onDiscard
    }

    fun clearEditorDirtyHandlers() {
        activeEditorSaveAction = null
        activeEditorDiscardAction = null
        hasUnsavedPostChanges = false
    }

    fun saveCurrentEditor() {
        activeEditorSaveAction?.invoke()
    }

    fun requestLeaveIfDirty(action: () -> Unit) {
        if (hasUnsavedPostChanges) {
            pendingLeaveAction = action
        } else {
            action()
        }
    }

    fun confirmLeaveWithSave() {
        val next = pendingLeaveAction
        pendingLeaveAction = null
        activeEditorSaveAction?.invoke()
        hasUnsavedPostChanges = false
        next?.invoke()
    }

    fun confirmLeaveWithoutSave() {
        val next = pendingLeaveAction
        pendingLeaveAction = null
        activeEditorDiscardAction?.invoke()
        hasUnsavedPostChanges = false
        next?.invoke()
    }

    fun cancelLeave() {
        pendingLeaveAction = null
    }

    fun navigateToSection(target: NavSection) {
        if (target == activeSection) return
        requestLeaveIfDirty {
            activeSection = target
        }
    }
    var themePreference by mutableStateOf(ThemePreference.SYSTEM)
    var languagePreference by mutableStateOf(LanguagePreference.SYSTEM)
    var uiFontScale by mutableStateOf(1.0f)

    // Markdown editor settings (shared with ExternalEditorWindow via WriterSettings)
    var editorTextSizeLevel by mutableStateOf(writerSettings.loadTextSizeLevel())
    var editorLineHeightLevel by mutableStateOf(writerSettings.loadLineHeightLevel())
    var editorFontFamily by mutableStateOf(writerSettings.loadFontFamily())

    // Markdown viewer (HyphenViewer) settings
    var viewerLineHeightLevel by mutableStateOf(writerSettings.loadViewerLineHeightLevel())
    var viewerFontFamily by mutableStateOf(writerSettings.loadViewerFontFamily())

    val editorTextSizePreset: EditorTextSizePreset
        get() = EditorTextSizePreset.fromLevel(editorTextSizeLevel)

    val editorLineHeight: TextUnit
        get() = EditorLineHeightPreset.fromLevel(editorLineHeightLevel).lineHeight

    val editorComposeFontFamily: FontFamily
        @Composable get() = editorFontFamily.toComposeFontFamily()

    val viewerLineHeight: TextUnit
        get() = EditorLineHeightPreset.fromLevel(viewerLineHeightLevel).lineHeight

    val viewerComposeFontFamily: FontFamily
        @Composable get() = viewerFontFamily.toComposeFontFamily()

    fun stepUiFontScale(deltaSteps: Int) {
        val currentSteps = (uiFontScale * 20f).roundToInt()
        uiFontScale = (currentSteps + deltaSteps).coerceIn(16, 30) / 20f
    }

    fun updateEditorTextSizeLevel(level: Int) {
        editorTextSizeLevel = level
        writerSettings.saveTextSizeLevel(level)
    }

    fun updateEditorLineHeightLevel(level: Int) {
        editorLineHeightLevel = level
        writerSettings.saveLineHeightLevel(level)
    }

    fun updateEditorFontFamily(fontFamily: EditorFontFamily) {
        editorFontFamily = fontFamily
        writerSettings.saveFontFamily(fontFamily)
    }

    fun updateViewerLineHeightLevel(level: Int) {
        viewerLineHeightLevel = level
        writerSettings.saveViewerLineHeightLevel(level)
    }

    fun updateViewerFontFamily(fontFamily: EditorFontFamily) {
        viewerFontFamily = fontFamily
        writerSettings.saveViewerFontFamily(fontFamily)
    }

    // Reading timer state
    var readingTimer by mutableStateOf<ReadingTimerState?>(null)
    var showReadingFinishDialog by mutableStateOf(false)

    // Bookshelf state
    var bookshelves by mutableStateOf<List<SettingRecord>>(emptyList())
    var categories by mutableStateOf<List<SettingRecord>>(emptyList())
    var bookCountsSummary by mutableStateOf(BookLifeRepository.BookCountsSummary())
    var selectedBookshelfFilter by mutableStateOf<String?>(null) // null = 전체, RS_* or BS_*
    var selectedCategoryFilter by mutableStateOf<String?>(null) // null = 전체, CA_*
    var bookshelfFavoriteOnly by mutableStateOf(false)
    var bookSearchQuery by mutableStateOf("")
    var bookGridMode by mutableStateOf(false)
    var books by mutableStateOf<List<PostRecord>>(emptyList())
    var booksHasMore by mutableStateOf(false)
    var booksLoadingMore by mutableStateOf(false)
    var selectedBook by mutableStateOf<PostRecord?>(null)
    var selectedBookComments by mutableStateOf<List<CommentRecord>>(emptyList())
    var selectedBookBacklinks by mutableStateOf<List<PostRecord>>(emptyList())

    // Writing state
    var folders by mutableStateOf<List<SettingRecord>>(emptyList())
    var selectedFolderFilter by mutableStateOf<String?>(null) // null = 전체, FD_*
    var writingSearchQuery by mutableStateOf("")
    var writings by mutableStateOf<List<PostRecord>>(emptyList())
    var writingsHasMore by mutableStateOf(false)
    var writingsLoadingMore by mutableStateOf(false)
    var selectedWriting by mutableStateOf<PostRecord?>(null)
    var selectedWritingComments by mutableStateOf<List<CommentRecord>>(emptyList())

    // Diary & Routine state
    var diaries by mutableStateOf<List<PostRecord>>(emptyList())
    var diaryTotalCount by mutableStateOf(0)
    var diariesHasMore by mutableStateOf(false)
    var diariesLoadingMore by mutableStateOf(false)
    var diarySearchQuery by mutableStateOf("")
    var diaryFavoriteOnly by mutableStateOf(false)
    var showFiveYearDiary by mutableStateOf(false)
    var fiveYearBaseDate by mutableStateOf(LocalDate.now())
    var fiveYearDiaries by mutableStateOf<List<Pair<LocalDate, PostRecord?>>>(emptyList())
    var selectedDiary by mutableStateOf<PostRecord?>(null)
    var selectedDiaryComments by mutableStateOf<List<CommentRecord>>(emptyList())
    var routines by mutableStateOf<List<SettingRecord>>(emptyList())

    // Calendar state
    var calendarYearMonth by mutableStateOf(YearMonth.now())
    var calendarSelectedDate by mutableStateOf(LocalDate.now())
    var calendarMonthDiaries by mutableStateOf<List<PostRecord>>(emptyList())
    var calendarMonthDoneBooks by mutableStateOf<List<PostRecord>>(emptyList())
    var calendarMonthNoteBooksByDay by mutableStateOf<Map<Int, List<PostRecord>>>(emptyMap())
    var calendarMonthReadLogs by mutableStateOf<Map<Int, DayReadLogSummary>>(emptyMap())

    // All Book Notes state
    var allBookNotes by mutableStateOf<List<BookNoteWithBook>>(emptyList())
    var bookNotesTotalCount by mutableStateOf(0)
    var bookNotesHasMore by mutableStateOf(false)
    var bookNotesLoadingMore by mutableStateOf(false)
    var bookNotesSearchQuery by mutableStateOf("")
    var bookNotesFavoriteOnly by mutableStateOf(false)
    var selectedBookNote by mutableStateOf<BookNoteWithBook?>(null)

    // Image Gallery state (persisted across tab switches and restarts)
    private val uiPrefs = BookLifePaths.createAppSettings()
    var imageGalleryFilterType by mutableStateOf<Int?>(loadImageGalleryFilterType())
    val imageGalleryGridState = LazyGridState()

    fun updateImageGalleryFilterType(filterType: Int?) {
        imageGalleryFilterType = filterType
        uiPrefs.putInt(KEY_IMAGE_GALLERY_FILTER_TYPE, filterType ?: IMAGE_GALLERY_FILTER_ALL)
    }

    private fun loadImageGalleryFilterType(): Int? {
        val saved = uiPrefs.getInt(KEY_IMAGE_GALLERY_FILTER_TYPE, IMAGE_GALLERY_FILTER_ALL)
        return when (saved) {
            BookLifeConst.TYPE_BOOK,
            BookLifeConst.TYPE_DIARY,
            BookLifeConst.TYPE_WRITING,
            -> saved
            else -> null
        }
    }

    // Report state (persisted across tab switches)
    val reportScrollState = ScrollState(0)
    var reportSelectedYear by mutableStateOf(LocalDate.now().year)
    var reportTopDrilldownMode by mutableStateOf(TopChartDrilldownMode.TIME)
    var reportTopDrilldownMonth by mutableStateOf<Int?>(LocalDate.now().monthValue)
    var reportDoneBooksDrilldownMonth by mutableStateOf<Int?>(null)
    var reportShowAllYearDoneBooks by mutableStateOf(false)
    var reportSelectedCategoryToken by mutableStateOf<String?>(null)
    var reportSelectedTag by mutableStateOf<String?>(null)

    fun changeReportYear(newYear: Int) {
        if (reportSelectedYear == newYear) return
        reportSelectedYear = newYear
        reportTopDrilldownMode = TopChartDrilldownMode.TIME
        reportTopDrilldownMonth = if (newYear == LocalDate.now().year) LocalDate.now().monthValue else 1
        reportDoneBooksDrilldownMonth = null
        reportShowAllYearDoneBooks = false
        reportSelectedCategoryToken = null
        reportSelectedTag = null
    }

    companion object {
        private const val KEY_IMAGE_GALLERY_FILTER_TYPE = "image_gallery_filter_type"
        private const val IMAGE_GALLERY_FILTER_ALL = -1
        const val DEFAULT_SIDEBAR_WIDTH_DP = 296f
        const val MIN_SIDEBAR_WIDTH_DP = 296f
        const val MAX_SIDEBAR_WIDTH_DP = 520f
        const val DEFAULT_LIST_PANE_WIDTH_DP = 420f
        const val MIN_LIST_PANE_WIDTH_DP = 320f
        const val MAX_LIST_PANE_WIDTH_DP = 640f
        const val DEFAULT_INSPECTOR_WIDTH_DP = 250f
        const val MIN_INSPECTOR_WIDTH_DP = 220f
        const val MAX_INSPECTOR_WIDTH_DP = 520f
        const val MIN_MAIN_PANE_WIDTH_DP = 200f
        val PAGE_SIZE: Int = if (BookLifeBuildConfig.IS_RELEASE) 100 else 10
    }

    init {
        reloadAll()
    }

    fun refreshPendingSyncCount() {
        pendingSyncChangeCount = repository.getPendingSyncChangeCount()
    }

    fun reloadAll() {
        bookshelves = repository.listBookshelves()
        categories = repository.listCategories()
        folders = repository.listFolders()
        routines = repository.listRoutines()
        reloadBooks()
        reloadWritings()
        reloadDiaries()
        reloadCalendarMonth()
        reloadAllBookNotes()
        refreshPendingSyncCount()
    }

    fun reloadBooks() {
        bookCountsSummary = repository.getBookCountsSummary()
        val page = repository.listBooks(
            filterToken = selectedBookshelfFilter,
            categoryToken = selectedCategoryFilter,
            favoriteOnly = bookshelfFavoriteOnly,
            searchQuery = bookSearchQuery,
            orderBy = bookSortOrder.toSqlOrderBy(favoritesFirst = true),
            limit = PAGE_SIZE,
            offset = 0,
        )
        books = page
        booksHasMore = page.size == PAGE_SIZE
        booksLoadingMore = false
        val currentId = selectedBook?.id
        val refreshed = if (currentId != null) {
            books.firstOrNull { it.id == currentId } ?: repository.getPostById(currentId)
        } else {
            books.firstOrNull()
        }
        selectBook(refreshed, force = true)
    }

    fun loadMoreBooks() {
        if (!booksHasMore || booksLoadingMore) return
        booksLoadingMore = true
        val nextPage = repository.listBooks(
            filterToken = selectedBookshelfFilter,
            categoryToken = selectedCategoryFilter,
            favoriteOnly = bookshelfFavoriteOnly,
            searchQuery = bookSearchQuery,
            orderBy = bookSortOrder.toSqlOrderBy(favoritesFirst = true),
            limit = PAGE_SIZE,
            offset = books.size,
        )
        val existingIds = books.mapTo(HashSet()) { it.id }
        val appended = nextPage.filter { existingIds.add(it.id) }
        if (appended.isNotEmpty()) {
            books = books + appended
        }
        booksHasMore = nextPage.size == PAGE_SIZE
        booksLoadingMore = false
    }

    fun selectBook(book: PostRecord?, force: Boolean = false) {
        if (!force && activeSection == NavSection.BOOKSHELF && book?.id != selectedBook?.id && hasUnsavedPostChanges) {
            pendingLeaveAction = { selectBook(book, force = true) }
            return
        }
        selectedBook = book
        if (book != null) {
            selectedBookComments = repository.listCommentsForPost(book.id)
            selectedBookBacklinks = repository.listLinkedWritingsForBook(book.syncId)
        } else {
            selectedBookComments = emptyList()
            selectedBookBacklinks = emptyList()
        }
        refreshPendingSyncCount()
    }

    fun reloadWritings() {
        val page = repository.listWritings(
            folderToken = selectedFolderFilter,
            searchQuery = writingSearchQuery,
            orderBy = writingSortOrder.toSqlOrderBy(favoritesFirst = false),
            limit = PAGE_SIZE,
            offset = 0,
        )
        writings = page
        writingsHasMore = page.size == PAGE_SIZE
        writingsLoadingMore = false
        val currentId = selectedWriting?.id
        val refreshed = if (currentId != null) {
            writings.firstOrNull { it.id == currentId } ?: repository.getPostById(currentId)
        } else {
            writings.firstOrNull()
        }
        selectWriting(refreshed, force = true)
    }

    fun loadMoreWritings() {
        if (!writingsHasMore || writingsLoadingMore) return
        writingsLoadingMore = true
        val nextPage = repository.listWritings(
            folderToken = selectedFolderFilter,
            searchQuery = writingSearchQuery,
            orderBy = writingSortOrder.toSqlOrderBy(favoritesFirst = false),
            limit = PAGE_SIZE,
            offset = writings.size,
        )
        val existingIds = writings.mapTo(HashSet()) { it.id }
        val appended = nextPage.filter { existingIds.add(it.id) }
        if (appended.isNotEmpty()) {
            writings = writings + appended
        }
        writingsHasMore = nextPage.size == PAGE_SIZE
        writingsLoadingMore = false
    }

    fun selectWriting(post: PostRecord?, force: Boolean = false) {
        if (!force && activeSection == NavSection.WRITING && post?.id != selectedWriting?.id && hasUnsavedPostChanges) {
            pendingLeaveAction = { selectWriting(post, force = true) }
            return
        }
        selectedWriting = post
        selectedWritingComments = if (post != null) repository.listCommentsForPost(post.id) else emptyList()
        refreshPendingSyncCount()
    }

    fun toggleFocusMode() {
        isFocusMode = !isFocusMode
        activeSidebarLayer = null
        if (isFocusMode) {
            showDiaryInspectorBeforeFocus = showDiaryInspector
            showWritingInspectorBeforeFocus = showWritingInspector
            showSidebar = false
            showListPane = false
            showDiaryInspector = false
            showWritingInspector = false
        } else {
            showSidebar = true
            showListPane = true
            showDiaryInspector = showDiaryInspectorBeforeFocus
            showWritingInspector = showWritingInspectorBeforeFocus
        }
    }

    fun openBookBySyncId(syncId: String) {
        val book = repository.getPostBySyncId(syncId) ?: return
        requestLeaveIfDirty {
            activeSection = NavSection.BOOKSHELF
            selectBook(book, force = true)
        }
    }

    fun createNewBookFromItem(
        bookItem: com.mdiwebma.booklife.data.BookItemData,
        readState: String,
    ) {
        val shelfToken = selectedBookshelfFilter?.takeIf { it.startsWith(BookLifeConst.BOOKSHELF_PREFIX) }
        val created = repository.createBookFromItem(
            bookItem = bookItem,
            readState = readState,
            bookshelfToken = shelfToken,
        )
        reloadBooks()
        selectBook(created)
        reloadCalendarMonth()
    }

    fun createNewBook(
        title: String,
        author: String,
        publisher: String,
        isbn: String,
        totalPages: Int,
        readState: String,
    ) {
        val shelfToken = selectedBookshelfFilter?.takeIf { it.startsWith(BookLifeConst.BOOKSHELF_PREFIX) }
        val created = repository.createBook(
            title = title,
            author = author,
            publisher = publisher,
            isbn = isbn,
            totalPages = totalPages,
            readState = readState,
            bookshelfToken = shelfToken,
        )
        reloadBooks()
        selectBook(created)
        reloadCalendarMonth()
    }

    fun updateSelectedBook(
        title: String,
        rating: Int,
        favorite: Boolean,
        readState: String,
        bookshelfTokens: List<String>,
        bookInfo: BookInfoData,
        calendarTimeOverride: Long? = null,
    ) {
        val book = selectedBook ?: return
        repository.updateBookMeta(book.id, title, rating, favorite, readState, bookshelfTokens, bookInfo, calendarTimeOverride)
        reloadBooks()
        reloadCalendarMonth()
    }

    fun reloadBooksIfSortedByUpdated() {
        if (bookSortOrder == PostSortOrder.RECENT_UPDATED) {
            reloadBooks()
        }
    }

    fun addBookNote(text: String, page: Int, filename: String? = null) {
        val book = selectedBook ?: return
        if (text.isBlank() && filename.isNullOrBlank()) return
        repository.createBookNote(book, text.trim(), page, filename)
        selectedBookComments = repository.listCommentsForPost(book.id)
        reloadAllBookNotes()
        reloadCalendarMonth()
        reloadBooksIfSortedByUpdated()
    }

    fun createNewWriting() {
        requestLeaveIfDirty {
            val folderToken = selectedFolderFilter?.takeIf { it.startsWith(BookLifeConst.FOLDER_PREFIX) }
            val created = repository.createWriting(title = "", text = "", folderToken = folderToken)
            activeSection = NavSection.WRITING
            reloadWritings()
            selectWriting(created, force = true)
        }
    }

    fun saveWriting(postId: Long, title: String, text: String, tag: String? = null) {
        repository.updateWritingContent(postId, title, text, tag)
        val updated = repository.getPostById(postId)
        if (updated != null) {
            writings = writings.map { if (it.id == postId) updated else it }
            if (selectedWriting?.id == postId) {
                selectedWriting = updated
            }
        }
        refreshPendingSyncCount()
    }

    // ==================== Diary & Routine ====================

    fun reloadDiaries() {
        diaryTotalCount = repository.countDiaries(
            searchQuery = diarySearchQuery,
            favoriteOnly = diaryFavoriteOnly,
        )
        val page = repository.listDiaries(
            searchQuery = diarySearchQuery,
            favoriteOnly = diaryFavoriteOnly,
            limit = PAGE_SIZE,
            offset = 0,
        )
        diaries = page
        diariesHasMore = page.size == PAGE_SIZE && diaries.size < diaryTotalCount
        diariesLoadingMore = false
        if (showFiveYearDiary) {
            reloadFiveYearDiaries()
        }
        val currentId = selectedDiary?.id
        val refreshed = if (currentId != null) {
            diaries.firstOrNull { it.id == currentId } ?: repository.getPostById(currentId)
        } else {
            diaries.firstOrNull()
        }
        selectDiary(refreshed, force = true)
    }

    fun loadMoreDiaries() {
        if (!diariesHasMore || diariesLoadingMore) return
        diariesLoadingMore = true
        val nextPage = repository.listDiaries(
            searchQuery = diarySearchQuery,
            favoriteOnly = diaryFavoriteOnly,
            limit = PAGE_SIZE,
            offset = diaries.size,
        )
        val existingIds = diaries.mapTo(HashSet()) { it.id }
        val appended = nextPage.filter { existingIds.add(it.id) }
        if (appended.isNotEmpty()) {
            diaries = diaries + appended
        }
        diariesHasMore = nextPage.size == PAGE_SIZE && diaries.size < diaryTotalCount
        diariesLoadingMore = false
    }

    fun reloadFiveYearDiaries() {
        fiveYearDiaries = repository.listFiveYearDiaries(fiveYearBaseDate)
    }

    fun toggleFiveYearDiary() {
        showFiveYearDiary = !showFiveYearDiary
        if (showFiveYearDiary) {
            fiveYearBaseDate = LocalDate.now()
            reloadFiveYearDiaries()
        }
    }

    fun shiftFiveYearBaseDate(days: Long) {
        fiveYearBaseDate = fiveYearBaseDate.plusDays(days)
        reloadFiveYearDiaries()
    }

    fun selectDiary(diary: PostRecord?, force: Boolean = false) {
        if (!force && activeSection == NavSection.DIARY && diary?.id != selectedDiary?.id && hasUnsavedPostChanges) {
            pendingLeaveAction = { selectDiary(diary, force = true) }
            return
        }
        selectedDiary = diary
        selectedDiaryComments = if (diary != null) repository.listCommentsForPost(diary.id) else emptyList()
        refreshPendingSyncCount()
    }

    fun createNewDiary(date: LocalDate = LocalDate.now()) {
        requestLeaveIfDirty {
            val created = repository.createDiary(date = date)
            activeSection = NavSection.DIARY
            reloadDiaries()
            selectDiary(created, force = true)
            reloadCalendarMonth()
        }
    }

    fun openOrCreateDiary(date: LocalDate = LocalDate.now()) {
        requestLeaveIfDirty {
            val zone = ZoneId.systemDefault()
            val fromMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val toMs = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
            val existing = repository.listDiariesInRange(fromMs, toMs).firstOrNull()
            if (existing != null) {
                activeSection = NavSection.DIARY
                selectDiary(existing, force = true)
            } else {
                val created = repository.createDiary(date = date)
                activeSection = NavSection.DIARY
                reloadDiaries()
                selectDiary(created, force = true)
                reloadCalendarMonth()
            }
        }
    }

    fun saveDiary(postId: Long, title: String, text: String, tag: String? = null) {
        repository.updateDiaryContent(postId, title, text, tag)
        val updated = repository.getPostById(postId)
        if (updated != null) {
            diaries = diaries.map { if (it.id == postId) updated else it }
            if (showFiveYearDiary) {
                fiveYearDiaries = fiveYearDiaries.map { (date, post) ->
                    if (post?.id == postId) date to updated else date to post
                }
            }
            if (selectedDiary?.id == postId) selectedDiary = updated
        }
        refreshPendingSyncCount()
    }

    // ==================== Calendar ====================

    fun reloadCalendarMonth(ym: YearMonth = calendarYearMonth) {
        calendarYearMonth = ym
        val zone = ZoneId.systemDefault()
        val fromMs = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val toMs = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        calendarMonthDiaries = repository.listDiariesInRange(fromMs, toMs)
        calendarMonthDoneBooks = repository.listDoneBooksInRange(fromMs, toMs)
        val noteActivities = repository.listBookNoteActivitiesInRange(fromMs, toMs)
        calendarMonthNoteBooksByDay = noteActivities
            .groupBy { java.time.Instant.ofEpochMilli(it.first).atZone(zone).toLocalDate().dayOfMonth }
            .mapValues { (_, list) -> list.map { it.second }.distinctBy { it.id } }
        calendarMonthReadLogs = repository.getMonthlyReadLog(ym.year, ym.monthValue)
        refreshPendingSyncCount()
    }

    // ==================== All Book Notes ====================

    fun reloadAllBookNotes() {
        bookNotesTotalCount = repository.countAllBookNotes(
            searchQuery = bookNotesSearchQuery,
            favoriteOnly = bookNotesFavoriteOnly,
        )
        val page = repository.listAllBookNotes(
            searchQuery = bookNotesSearchQuery,
            favoriteOnly = bookNotesFavoriteOnly,
            oldestFirst = allBookNotesSortOrder == AllBookNotesSortOrder.OLDEST,
            limit = PAGE_SIZE,
            offset = 0,
        )
        allBookNotes = page
        bookNotesHasMore = page.size == PAGE_SIZE && allBookNotes.size < bookNotesTotalCount
        bookNotesLoadingMore = false
        val currentId = selectedBookNote?.comment?.id
        selectedBookNote = if (currentId != null) {
            allBookNotes.firstOrNull { it.comment.id == currentId } ?: allBookNotes.firstOrNull()
        } else {
            allBookNotes.firstOrNull()
        }
        reloadCalendarMonth()
    }

    fun loadMoreBookNotes() {
        if (!bookNotesHasMore || bookNotesLoadingMore) return
        bookNotesLoadingMore = true
        val nextPage = repository.listAllBookNotes(
            searchQuery = bookNotesSearchQuery,
            favoriteOnly = bookNotesFavoriteOnly,
            oldestFirst = allBookNotesSortOrder == AllBookNotesSortOrder.OLDEST,
            limit = PAGE_SIZE,
            offset = allBookNotes.size,
        )
        val existingIds = allBookNotes.mapTo(HashSet()) { it.comment.id }
        val appended = nextPage.filter { existingIds.add(it.comment.id) }
        if (appended.isNotEmpty()) {
            allBookNotes = allBookNotes + appended
        }
        bookNotesHasMore = nextPage.size == PAGE_SIZE && allBookNotes.size < bookNotesTotalCount
        bookNotesLoadingMore = false
    }

    // ==================== Reading Timer ====================

    fun startReadingTimer(book: PostRecord) {
        val current = readingTimer
        if (current != null) {
            if (current.bookId == book.id) {
                if (!current.isRunning) togglePauseResumeTimer()
                return
            }
            // 다른 책이 이미 측정 중이면 종료 다이얼로그 표시
            showReadingFinishDialog = true
            return
        }
        val now = System.currentTimeMillis()
        readingTimer = ReadingTimerState(
            bookId = book.id,
            bookTitle = book.title,
            accumulatedMillis = 0L,
            startTimestampMs = now,
            resumeTimestampMs = now,
        )
    }

    fun togglePauseResumeTimer() {
        val current = readingTimer ?: return
        val now = System.currentTimeMillis()
        readingTimer = if (current.isRunning) {
            current.copy(
                accumulatedMillis = current.elapsedMillis(now),
                resumeTimestampMs = 0L,
            )
        } else {
            current.copy(resumeTimestampMs = now)
        }
    }

    fun finishReadingTimer(minutes: Int, updatedUpToPage: Int?, quickNote: String) {
        val timer = readingTimer ?: return
        if (minutes > 0) {
            repository.addReadLog(timer.bookId, minutes, timer.startTimestampMs)
        }
        val book = repository.getPostById(timer.bookId)
        if (book != null) {
            if (updatedUpToPage != null) {
                val info = book.parsedBookInfo() ?: BookInfoData()
                repository.updateBookMeta(
                    postId = book.id,
                    title = book.title,
                    rating = book.rating,
                    favorite = book.favorite,
                    readState = book.readState(),
                    bookshelfTokens = book.bookshelfTokens(),
                    bookInfo = info.copy(upToPage = updatedUpToPage),
                )
            }
            if (quickNote.isNotBlank()) {
                repository.createBookNote(book, quickNote.trim(), updatedUpToPage ?: 0)
            }
        }
        readingTimer = null
        showReadingFinishDialog = false
        reloadBooks()
        reloadCalendarMonth()
        reloadAllBookNotes()
    }

    fun discardReadingTimer() {
        readingTimer = null
        showReadingFinishDialog = false
    }
}
