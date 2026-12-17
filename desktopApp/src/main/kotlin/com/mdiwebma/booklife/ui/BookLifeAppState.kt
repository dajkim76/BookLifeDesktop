package com.mdiwebma.booklife.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mdiwebma.booklife.data.BookInfoData
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.BookLifeRepository
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.booklife.data.SettingRecord

enum class NavSection(val label: String, val icon: String, val phaseReady: Boolean) {
    BOOKSHELF("책장", "📚", true),
    CALENDAR("캘린더", "📅", false),
    DIARY("일기", "📓", false),
    WRITING("글쓰기", "✍️", true),
    BOOK_NOTES("전체 책노트", "📝", false),
    REPORT("리포트", "📊", false),
    PLANNING("플래닝", "🎯", false),
    IMAGES("이미지", "🖼", false),
    CATEGORY("카테고리", "🏷", false),
}

enum class ThemePreference(val label: String) {
    SYSTEM("시스템 설정"),
    LIGHT("라이트"),
    DARK("다크"),
}

class BookLifeAppState(
    val repository: BookLifeRepository,
) {
    var activeSection by mutableStateOf(NavSection.BOOKSHELF)

    // Layout toggles
    var showSidebar by mutableStateOf(true)
    var showListPane by mutableStateOf(true)
    var showInspector by mutableStateOf(true)
    var isFocusMode by mutableStateOf(false)
    var splitViewBook by mutableStateOf<PostRecord?>(null)
    var showSettingsDialog by mutableStateOf(false)
    var showAddBookDialog by mutableStateOf(false)
    var themePreference by mutableStateOf(ThemePreference.SYSTEM)

    // Bookshelf state
    var bookshelves by mutableStateOf<List<SettingRecord>>(emptyList())
    var selectedBookshelfFilter by mutableStateOf<String?>(null) // null = 전체, RS_* or BS_*
    var bookshelfFavoriteOnly by mutableStateOf(false)
    var bookSearchQuery by mutableStateOf("")
    var bookGridMode by mutableStateOf(false)
    var books by mutableStateOf<List<PostRecord>>(emptyList())
    var selectedBook by mutableStateOf<PostRecord?>(null)
    var selectedBookComments by mutableStateOf<List<CommentRecord>>(emptyList())
    var selectedBookBacklinks by mutableStateOf<List<PostRecord>>(emptyList())

    // Writing state
    var folders by mutableStateOf<List<SettingRecord>>(emptyList())
    var selectedFolderFilter by mutableStateOf<String?>(null) // null = 전체, FD_*
    var writingSearchQuery by mutableStateOf("")
    var writings by mutableStateOf<List<PostRecord>>(emptyList())
    var selectedWriting by mutableStateOf<PostRecord?>(null)

    init {
        reloadAll()
    }

    fun reloadAll() {
        bookshelves = repository.listBookshelves()
        folders = repository.listFolders()
        reloadBooks()
        reloadWritings()
        splitViewBook = splitViewBook?.let { repository.getPostById(it.id) }
    }

    fun reloadBooks() {
        books = repository.listBooks(
            filterToken = selectedBookshelfFilter,
            favoriteOnly = bookshelfFavoriteOnly,
            searchQuery = bookSearchQuery,
        )
        val currentId = selectedBook?.id
        val refreshed = if (currentId != null) {
            books.firstOrNull { it.id == currentId } ?: repository.getPostById(currentId)
        } else {
            books.firstOrNull()
        }
        selectBook(refreshed)
    }

    fun selectBook(book: PostRecord?) {
        selectedBook = book
        if (book != null) {
            selectedBookComments = repository.listCommentsForPost(book.id)
            selectedBookBacklinks = repository.listLinkedWritingsForBook(book.syncId)
        } else {
            selectedBookComments = emptyList()
            selectedBookBacklinks = emptyList()
        }
    }

    fun reloadWritings() {
        writings = repository.listWritings(
            folderToken = selectedFolderFilter,
            searchQuery = writingSearchQuery,
        )
        val currentId = selectedWriting?.id
        selectedWriting = if (currentId != null) {
            writings.firstOrNull { it.id == currentId } ?: repository.getPostById(currentId)
        } else {
            writings.firstOrNull()
        }
    }

    fun toggleFocusMode() {
        isFocusMode = !isFocusMode
        if (isFocusMode) {
            showSidebar = false
            showListPane = false
            showInspector = false
        } else {
            showSidebar = true
            showListPane = true
        }
    }

    fun toggleSplitView() {
        if (splitViewBook != null) {
            splitViewBook = null
        } else {
            splitViewBook = selectedBook ?: books.firstOrNull()
        }
    }

    fun openBookInSplitViewBySyncId(syncId: String) {
        val book = repository.getPostBySyncId(syncId) ?: return
        if (activeSection == NavSection.WRITING) {
            splitViewBook = book
        } else {
            activeSection = NavSection.BOOKSHELF
            selectBook(book)
        }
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
    }

    fun updateSelectedBook(
        title: String,
        rating: Int,
        favorite: Boolean,
        readState: String,
        bookshelfTokens: List<String>,
        bookInfo: BookInfoData,
    ) {
        val book = selectedBook ?: return
        repository.updateBookMeta(book.id, title, rating, favorite, readState, bookshelfTokens, bookInfo)
        reloadBooks()
    }

    fun addBookNote(text: String, page: Int) {
        val book = selectedBook ?: return
        if (text.isBlank()) return
        repository.createBookNote(book, text.trim(), page)
        selectedBookComments = repository.listCommentsForPost(book.id)
    }

    fun createNewWriting() {
        val folderToken = selectedFolderFilter?.takeIf { it.startsWith(BookLifeConst.FOLDER_PREFIX) }
        val created = repository.createWriting(title = "제목 없음", text = "", folderToken = folderToken)
        activeSection = NavSection.WRITING
        reloadWritings()
        selectedWriting = created
    }

    fun saveWriting(postId: Long, title: String, text: String) {
        repository.updateWritingContent(postId, title, text)
        val updated = repository.getPostById(postId)
        if (updated != null) {
            writings = writings.map { if (it.id == postId) updated else it }
            if (selectedWriting?.id == postId) {
                selectedWriting = updated
            }
        }
    }
}
