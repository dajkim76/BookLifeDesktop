package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.denser.hyphen.ui.HyphenViewer
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.BookInfoData
import com.mdiwebma.booklife.data.BookItemData
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.BookLifeExportUtils
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import com.mdiwebma.writer.editor.toMarkdownClean
import kotlinx.coroutines.delay
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LEGACY_MD_IMAGE_REGEX = Regex("!\\[([^\\]]*)\\]\\((?:\\./)?[bdw]\\d+/([^)]+)\\)")

internal fun normalizeLegacyMarkdownImagePaths(markdown: String): String =
    LEGACY_MD_IMAGE_REGEX.replace(markdown) { m -> "![${m.groupValues[1]}](./${m.groupValues[2]})" }

private fun cleanBookHtml(raw: String): String = raw
    .replace(Regex("<[^>]+>"), "")
    .replace("&quot;", "\"")
    .replace("&apos;", "'")
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")
    .trim()

@Composable
fun BookCoverThumbnail(
    book: PostRecord,
    imagesRootDir: File,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val coverModel = remember(book.id, book.info, imagesRootDir) {
        val localFile = BookLifeConst.resolveBookCoverFile(imagesRootDir, book.id)
        val remoteUrl = book.parsedBookInfo()?.bookItem?.image?.trim().orEmpty()
        when {
            localFile != null -> localFile
            remoteUrl.isNotBlank() -> remoteUrl
            else -> null
        }
    }
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (coverModel != null) {
            AsyncImage(
                model = coverModel,
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text("📖", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun BookshelfListPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = state.bookSearchQuery,
                onValueChange = {
                    state.bookSearchQuery = it
                    state.reloadBooks()
                },
                placeholder = { Text("책·노트 FTS 검색", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { state.bookGridMode = !state.bookGridMode }) {
                Text(if (state.bookGridMode) "목록" else "그리드", style = MaterialTheme.typography.labelSmall)
            }
        }
        HorizontalDivider()

        if (state.books.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("표시할 책이 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.showAddBookDialog = true }) {
                        Text("+ 책 추가")
                    }
                }
            }
        } else if (state.bookGridMode) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 110.dp),
                modifier = Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.books, key = { it.id }) { book ->
                    val selected = state.selectedBook?.id == book.id
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        tonalElevation = if (selected) 4.dp else 1.dp,
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.clickable { state.selectBook(book) },
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            BookCoverThumbnail(
                                book = book,
                                imagesRootDir = state.repository.imagesRootDir,
                                width = 96.dp,
                                height = 132.dp,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            )
                            Text(
                                text = book.title.ifBlank { "(제목 없음)" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val author = book.parsedBookInfo()?.bookItem?.author.orEmpty()
                            if (author.isNotBlank()) {
                                Text(
                                    text = author,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.books, key = { it.id }) { book ->
                    val selected = state.selectedBook?.id == book.id
                    val bookInfo = book.parsedBookInfo()
                    val author = bookInfo?.bookItem?.author.orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { state.selectBook(book) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BookCoverThumbnail(
                            book = book,
                            imagesRootDir = state.repository.imagesRootDir,
                            width = 38.dp,
                            height = 54.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = book.title.ifBlank { "(제목 없음)" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (book.favorite) {
                                    Text("★", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = author.ifBlank { BookLifeConst.readStateLabel(book.readState()) },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (book.rating > 0) {
                                    Text(
                                        text = "★${book.rating}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookDetailPane(
    book: PostRecord,
    comments: List<CommentRecord>,
    backlinks: List<PostRecord>,
    state: BookLifeAppState,
    compactSplit: Boolean = false,
    onCloseSplit: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val bookInfo = remember(book.id, book.info) { book.parsedBookInfo() ?: BookInfoData() }
    var notePageDraft by remember(book.id) { mutableStateOf("") }
    var progressDraft by remember(book.id, bookInfo.upToPage) { mutableStateOf(bookInfo.upToPage.toString()) }
    var textCardQuote by remember(book.id) { mutableStateOf<String?>(null) }
    var showEditBookMetaDialog by remember(book.id) { mutableStateOf(false) }
    var showDeleteBookConfirm by remember(book.id) { mutableStateOf(false) }
    var pendingDeleteComment by remember(book.id) { mutableStateOf<CommentRecord?>(null) }

    val allCategories = remember(state.books) { state.repository.listCategories() }
    val categoryNameMap = remember(allCategories) { allCategories.associate { it.value to it.name } }
    val bookshelfNameMap = remember(state.bookshelves) { state.bookshelves.associate { it.value to it.name } }

    val dateFormat = remember { SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header
        var showFullDescription by remember(book.id) { mutableStateOf(false) }
        val descriptionText = remember(book.id, bookInfo.bookItem?.description) {
            cleanBookHtml(bookInfo.bookItem?.description.orEmpty())
        }
        Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BookCoverThumbnail(
                        book = book,
                        imagesRootDir = state.repository.imagesRootDir,
                        width = if (compactSplit) 56.dp else 82.dp,
                        height = if (compactSplit) 80.dp else 116.dp,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val displayBookTitle = bookInfo.bookItem?.title?.takeIf { it.isNotBlank() } ?: book.title.ifBlank { "(제목 없음)" }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = displayBookTitle,
                                style = if (compactSplit) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            if (onCloseSplit != null) {
                                TextButton(onClick = onCloseSplit) { Text("분할 닫기") }
                            } else {
                                val isTimingThisBook = state.readingTimer?.bookId == book.id
                                TextButton(onClick = {
                                    if (isTimingThisBook) {
                                        state.showReadingFinishDialog = true
                                    } else {
                                        state.startReadingTimer(book)
                                    }
                                }) {
                                    Text(if (isTimingThisBook) "⏹ 독서 완료" else "▶ 독서 시작")
                                }
                                TextButton(onClick = {
                                    state.updateSelectedBook(
                                        title = book.title,
                                        rating = book.rating,
                                        favorite = !book.favorite,
                                        readState = book.readState(),
                                        bookshelfTokens = book.bookshelfTokens(),
                                        bookInfo = bookInfo,
                                    )
                                }) {
                                    Text(if (book.favorite) "★ 즐겨찾기" else "☆ 즐겨찾기")
                                }
                                TextButton(onClick = { showEditBookMetaDialog = true }) {
                                    Text("정보 편집")
                                }
                                TextButton(onClick = {
                                    val fd = FileDialog(null as Frame?, "독서 노트 내보내기 (HTML/인쇄용 PDF)", FileDialog.SAVE)
                                    val safeTitle = book.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "book_notes" }
                                    fd.file = "$safeTitle.html"
                                    fd.isVisible = true
                                    val dir = fd.directory
                                    val fileName = fd.file
                                    if (dir != null && fileName != null) {
                                        val out = File(dir, if (fileName.endsWith(".html", true)) fileName else "$fileName.html")
                                        BookLifeExportUtils.exportBookNotesHtml(book, comments, out)
                                        runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(out.toURI()) }
                                    }
                                }) {
                                    Text("내보내기")
                                }
                                TextButton(onClick = { showDeleteBookConfirm = true }) {
                                    Text("삭제", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        val metaLine1 = listOfNotNull(
                            bookInfo.bookItem?.author?.takeIf { it.isNotBlank() }?.let { "저자: $it" },
                            bookInfo.bookItem?.publisher?.takeIf { it.isNotBlank() }?.let { "출판사: $it" },
                            bookInfo.bookItem?.pubdate?.takeIf { it.isNotBlank() }?.let { "출간: $it" },
                        ).joinToString(" · ")
                        if (metaLine1.isNotBlank()) {
                            Text(metaLine1, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        val metaLine2 = listOfNotNull(
                            bookInfo.bookItem?.isbn?.takeIf { it.isNotBlank() }?.let { "ISBN: $it" },
                            bookInfo.page.takeIf { it > 0 }?.let { "${it}쪽" },
                            bookInfo.readMinutes.takeIf { it > 0 }?.let { "누적 독서 ${it}분" },
                            bookInfo.category.takeIf { it.isNotBlank() }?.let { "분류: ${categoryNameMap[it] ?: it}" },
                            book.bookshelfTokens().takeIf { it.isNotEmpty() }?.let { tokens ->
                                "책장: " + tokens.joinToString(", ") { bookshelfNameMap[it] ?: it }
                            },
                        ).joinToString(" · ")
                        if (metaLine2.isNotBlank()) {
                            Text(
                                text = metaLine2,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { showEditBookMetaDialog = true },
                            )
                        }

                        if (!compactSplit && descriptionText.isNotBlank()) {
                            Text(
                                text = descriptionText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                maxLines = if (showFullDescription) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clickable { showFullDescription = !showFullDescription },
                            )
                        }
                    }
                }

                // Read State + Star Rating
                if (!compactSplit) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val currentReadState = book.readState()
                        BookLifeConst.ALL_READ_STATES.forEach { rs ->
                            FilterChip(
                                selected = currentReadState == rs,
                                onClick = {
                                    state.updateSelectedBook(
                                        title = book.title,
                                        rating = book.rating,
                                        favorite = book.favorite,
                                        readState = rs,
                                        bookshelfTokens = book.bookshelfTokens(),
                                        bookInfo = bookInfo,
                                    )
                                },
                                label = { Text(BookLifeConst.readStateLabel(rs), style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        (1..5).forEach { star ->
                            Text(
                                text = if (star <= book.rating) "★" else "☆",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable {
                                        val nextRating = if (book.rating == star) 0 else star
                                        state.updateSelectedBook(
                                            title = book.title,
                                            rating = nextRating,
                                            favorite = book.favorite,
                                            readState = book.readState(),
                                            bookshelfTokens = book.bookshelfTokens(),
                                            bookInfo = bookInfo,
                                        )
                                    }
                                    .padding(horizontal = 2.dp),
                            )
                        }
                    }

                    // Progress Bar
                    if (bookInfo.page > 0) {
                        val ratio = (bookInfo.upToPage.toFloat() / bookInfo.page.toFloat()).coerceIn(0f, 1f)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                            OutlinedTextField(
                                value = progressDraft,
                                onValueChange = { v -> progressDraft = v.filter { it.isDigit() } },
                                label = { Text("쪽") },
                                singleLine = true,
                                modifier = Modifier.width(80.dp),
                                textStyle = MaterialTheme.typography.labelSmall,
                            )
                            Text("/ ${bookInfo.page}p (${(ratio * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = {
                                val nextPage = progressDraft.toIntOrNull()?.coerceIn(0, bookInfo.page) ?: bookInfo.upToPage
                                state.updateSelectedBook(
                                    title = book.title,
                                    rating = book.rating,
                                    favorite = book.favorite,
                                    readState = book.readState(),
                                    bookshelfTokens = book.bookshelfTokens(),
                                    bookInfo = bookInfo.copy(upToPage = nextPage),
                                )
                            }) {
                                Text("적용", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider()

        val bookImagesDir = remember(book.id, book.type) {
            File(state.repository.imagesRootDir, book.postDir).also { if (!it.exists()) it.mkdirs() }
        }
        var lightboxImageFile by remember(book.id) { mutableStateOf<File?>(null) }
        var editingNote by remember(book.id) { mutableStateOf<CommentRecord?>(null) }
        var activeDetailTab by remember(book.id) { mutableStateOf(0) } // 0 = 독서 노트, 1 = 책 메모 (마크다운)

        val bookImageConfig = remember(bookImagesDir) {
            HyphenImageConfig(
                baseDir = bookImagesDir,
                targetProvider = { HyphenImageTarget(directory = bookImagesDir, urlPrefix = "./") },
                onImageClick = { url ->
                    val resolved = BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, book.type, book.id, url)
                    if (resolved.exists()) lightboxImageFile = resolved
                },
            )
        }
        val bookLinkConfig = remember(book.id) {
            HyphenLinkConfig(
                onFollowLink = { url ->
                    if (url.startsWith("book:")) {
                        state.openBookInSplitViewBySyncId(url.removePrefix("book:").trim())
                    }
                },
            )
        }

        // Sub-tab switcher: 독서 노트 vs 책 메모 (마크다운)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = activeDetailTab == 0,
                onClick = { activeDetailTab = 0 },
                label = { Text("📝 독서 노트 (${comments.size})", style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = activeDetailTab == 1,
                onClick = { activeDetailTab = 1 },
                label = { Text("✍️ 책 메모 (마크다운)", style = MaterialTheme.typography.labelSmall) },
            )
        }
        HorizontalDivider()

        if (activeDetailTab == 1) {
            // ==================== Book Markdown Memo (post.title + post.text) ====================
            var memoTitleDraft by remember(book.id) { mutableStateOf(book.title) }
            val bookMemoState = remember(book.id) {
                createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(book.text)) }
            }
            var memoIsRaw by remember(book.id) { mutableStateOf(false) }
            val memoRawState = rememberTextFieldState(initialText = normalizeLegacyMarkdownImagePaths(book.text))
            var memoDirtyCounter by remember(book.id) { mutableStateOf(0) }

            LaunchedEffect(book.id, memoTitleDraft, memoDirtyCounter) {
                if (memoDirtyCounter == 0 && memoTitleDraft == book.title) return@LaunchedEffect
                delay(500)
                val md = bookMemoState.toMarkdownClean()
                state.repository.updateBookTitleAndText(book.id, memoTitleDraft, md)
                val refreshed = state.repository.getPostById(book.id)
                if (refreshed != null) {
                    state.books = state.books.map { if (it.id == book.id) refreshed else it }
                    if (state.selectedBook?.id == book.id) state.selectedBook = refreshed
                }
            }
            DisposableEffect(book.id) {
                onDispose {
                    val md = bookMemoState.toMarkdownClean()
                    if (memoTitleDraft != book.title || (memoDirtyCounter > 0 && md != book.text)) {
                        state.repository.updateBookTitleAndText(book.id, memoTitleDraft, md)
                    }
                }
            }

            // 메모 제목 입력 (post.title)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = memoTitleDraft,
                    onValueChange = { memoTitleDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (memoTitleDraft.isEmpty()) {
                            Text(
                                "메모 제목을 입력하세요",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                        inner()
                    },
                )
            }
            HorizontalDivider()

            val memoScroll = rememberScrollState()
            BookLineMarkdownEditor(
                state = bookMemoState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                showToolbar = true,
                isRawMode = memoIsRaw,
                rawTextFieldState = memoRawState,
                onToggleRawMode = {
                    memoIsRaw = toggleHyphenRawMode(
                        state = bookMemoState,
                        currentIsRawMode = memoIsRaw,
                        rawTextFieldState = memoRawState,
                        onMarkdownChange = { memoDirtyCounter++ },
                    )
                },
                imageConfig = bookImageConfig,
                linkConfig = bookLinkConfig,
                editorScrollState = memoScroll,
                onMarkdownChange = { memoDirtyCounter++ },
            )
        } else {
            // ==================== Inline Markdown Book Note Composer ====================
            var composerResetKey by remember(book.id) { mutableStateOf(0) }
            val noteEditorState = remember(book.id, composerResetKey) { createBookLineHyphenState() }
            var noteComposerDirty by remember(book.id, composerResetKey) { mutableStateOf(0) }
            var pendingImageFile by remember(book.id, composerResetKey) { mutableStateOf<File?>(null) }
            val composerScroll = rememberScrollState()

            Surface(tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                    ) {
                        BookLineMarkdownEditor(
                            state = noteEditorState,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                            showToolbar = true,
                            imageConfig = bookImageConfig,
                            linkConfig = bookLinkConfig,
                            hintText = "독서 노트를 마크다운으로 작성하세요 (이미지·서식 지원)...",
                            editorScrollState = composerScroll,
                            onMarkdownChange = { noteComposerDirty++ },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = notePageDraft,
                            onValueChange = { v -> notePageDraft = v.filter { it.isDigit() } },
                            placeholder = { Text("페이지") },
                            singleLine = true,
                            modifier = Modifier.width(96.dp),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )
                        NoteAttachmentControls(
                            attachedFile = pendingImageFile,
                            onAttachPicked = { pendingImageFile = it },
                            onClearAttachment = { pendingImageFile = null },
                        )
                        Spacer(Modifier.weight(1f))
                        val currentMd = remember(noteComposerDirty, composerResetKey) { noteEditorState.toMarkdownClean() }
                        Button(
                            enabled = currentMd.isNotBlank() || pendingImageFile != null,
                            onClick = {
                                val mdToSave = noteEditorState.toMarkdownClean().trim()
                                val savedFilename = pendingImageFile?.let {
                                    state.repository.copyImageToPostDir(book.type, book.id, it)
                                }
                                if (mdToSave.isNotBlank() || savedFilename != null) {
                                    if (compactSplit) {
                                        state.repository.createBookNote(book, mdToSave, notePageDraft.toIntOrNull() ?: 0, savedFilename)
                                        state.reloadBooks()
                                    } else {
                                        state.addBookNote(mdToSave, notePageDraft.toIntOrNull() ?: 0, savedFilename)
                                    }
                                    notePageDraft = ""
                                    composerResetKey++
                                }
                            },
                        ) {
                            Text("노트 저장")
                        }
                    }
                }
            }
            HorizontalDivider()

            // ==================== Notes Timeline (Markdown + Images) ====================
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (comments.isEmpty()) {
                    item {
                        Text(
                            "아직 작성된 독서 노트가 없습니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        val noteInfo = comment.parsedBookNoteInfo()
                        val attachedFile = remember(comment.id, noteInfo?.filename, bookImagesDir) {
                            noteInfo?.filename?.takeIf { it.isNotBlank() }?.let { fn ->
                                BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, book.type, book.id, fn)
                                    .takeIf { it.exists() && it.isFile }
                            }
                        }
                        val renderedMarkdown = remember(comment.id, comment.text) {
                            normalizeLegacyMarkdownImagePaths(comment.text)
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val meta = buildList {
                                        if ((noteInfo?.page ?: 0) > 0) add("p.${noteInfo!!.page}")
                                        add(dateFormat.format(Date(comment.createdTime)))
                                    }.joinToString(" · ")
                                    Text(
                                        meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "편집",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { editingNote = comment }
                                            .padding(horizontal = 6.dp),
                                    )
                                    Text(
                                        text = "카드",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { textCardQuote = comment.text }
                                            .padding(horizontal = 6.dp),
                                    )
                                    Text(
                                        text = if (comment.isFavorite) "★" else "☆",
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable {
                                                state.repository.toggleCommentFavorite(comment.id, !comment.isFavorite)
                                                state.selectBook(book)
                                            }
                                            .padding(horizontal = 6.dp),
                                    )
                                    Text(
                                        text = "삭제",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.clickable {
                                            pendingDeleteComment = comment
                                        },
                                    )
                                }

                                // BookNoteInfo.filename 이미지 표시
                                if (attachedFile != null) {
                                    AsyncImage(
                                        model = attachedFile,
                                        contentDescription = attachedFile.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 260.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { lightboxImageFile = attachedFile },
                                    )
                                }

                                // 본문 마크다운 + 인라인 이미지 렌더링
                                if (renderedMarkdown.isNotBlank()) {
                                    HyphenViewer(
                                        markdown = renderedMarkdown,
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = TextStyle(
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        imageConfig = bookImageConfig,
                                        linkConfig = bookLinkConfig,
                                        onLinkClick = { url ->
                                            if (url.startsWith("book:")) {
                                                state.openBookInSplitViewBySyncId(url.removePrefix("book:").trim())
                                            }
                                        },
                                        onImageClick = { url ->
                                            val resolved = BookLifeConst.resolvePostImageFile(
                                                state.repository.imagesRootDir,
                                                book.type,
                                                book.id,
                                                url,
                                            )
                                            if (resolved.exists()) lightboxImageFile = resolved
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (backlinks.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "이 책을 연결한 글 (${backlinks.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(backlinks, key = { "bl_${it.id}" }) { writing ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    state.activeSection = NavSection.WRITING
                                    state.selectWriting(writing)
                                },
                        ) {
                            Text(
                                text = "✍️ ${writing.title.ifBlank { "(제목 없음)" }}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            }
        }

        // Note Image Lightbox
        lightboxImageFile?.let { imgFile ->
            AlertDialog(
                onDismissRequest = { lightboxImageFile = null },
                title = { Text(imgFile.name) },
                text = {
                    AsyncImage(
                        model = imgFile,
                        contentDescription = imgFile.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                },
                confirmButton = { TextButton(onClick = { lightboxImageFile = null }) { Text("닫기") } },
            )
        }

        // Note Markdown Edit Dialog
        editingNote?.let { targetNote ->
            val targetInfo = remember(targetNote.id) { targetNote.parsedBookNoteInfo() }
            val editState = remember(targetNote.id) {
                createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(targetNote.text)) }
            }
            var editPage by remember(targetNote.id) { mutableStateOf(targetInfo?.page?.takeIf { it > 0 }?.toString().orEmpty()) }
            var editFilename by remember(targetNote.id) { mutableStateOf(targetInfo?.filename) }
            var editNewImageFile by remember(targetNote.id) { mutableStateOf<File?>(null) }
            val currentAttachedFile = editNewImageFile ?: editFilename?.let { fn ->
                BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, book.type, book.id, fn).takeIf { it.exists() }
            }
            val editScroll = rememberScrollState()

            AlertDialog(
                onDismissRequest = { editingNote = null },
                title = { Text("독서 노트 편집") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = editPage,
                                onValueChange = { editPage = it.filter(Char::isDigit) },
                                label = { Text("페이지") },
                                singleLine = true,
                                modifier = Modifier.width(100.dp),
                            )
                            NoteAttachmentControls(
                                attachedFile = currentAttachedFile,
                                onAttachPicked = { editNewImageFile = it },
                                onClearAttachment = {
                                    editNewImageFile = null
                                    editFilename = null
                                },
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().height(260.dp),
                        ) {
                            BookLineMarkdownEditor(
                                state = editState,
                                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                                showToolbar = true,
                                imageConfig = bookImageConfig,
                                linkConfig = bookLinkConfig,
                                editorScrollState = editScroll,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val finalFilename = editNewImageFile?.let {
                                state.repository.copyImageToPostDir(book.type, book.id, it)
                            } ?: editFilename
                            state.repository.updateBookNote(
                                commentId = targetNote.id,
                                text = editState.toMarkdownClean().trim(),
                                page = editPage.toIntOrNull() ?: 0,
                                filename = finalFilename,
                            )
                            state.selectBook(book)
                            editingNote = null
                        },
                    ) { Text("저장") }
                },
                dismissButton = { TextButton(onClick = { editingNote = null }) { Text("취소") } },
            )
        }

        textCardQuote?.let { quote ->
            val footer = listOfNotNull(
                book.title.takeIf { it.isNotBlank() },
                bookInfo.bookItem?.author?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            TextStyleCardDialog(
                initialQuote = quote,
                initialFooter = footer,
                onDismiss = { textCardQuote = null },
            )
        }

        if (showEditBookMetaDialog) {
            EditBookMetaDialog(
                book = book,
                bookInfo = bookInfo,
                allBookshelves = state.bookshelves,
                allCategories = allCategories,
                onDismiss = { showEditBookMetaDialog = false },
                onSave = { updatedInfo, selectedShelves ->
                    state.updateSelectedBook(
                        title = book.title,
                        rating = book.rating,
                        favorite = book.favorite,
                        readState = book.readState(),
                        bookshelfTokens = selectedShelves,
                        bookInfo = updatedInfo,
                    )
                    showEditBookMetaDialog = false
                },
            )
        }

        if (showDeleteBookConfirm) {
            DeleteConfirmDialog(
                title = "책 삭제",
                message = "'${bookInfo.bookItem?.title?.ifBlank { book.title } ?: book.title}'과(와) 연결된 모든 독서 노트를 삭제하시겠습니까?",
                onConfirm = {
                    showDeleteBookConfirm = false
                    state.repository.deletePost(book.id)
                    state.reloadBooks()
                },
                onDismiss = { showDeleteBookConfirm = false },
            )
        }

        pendingDeleteComment?.let { target ->
            DeleteConfirmDialog(
                title = "독서 노트 삭제",
                message = "선택한 독서 노트를 삭제하시겠습니까?",
                onConfirm = {
                    pendingDeleteComment = null
                    state.repository.deleteComment(target.id)
                    state.selectBook(book)
                },
                onDismiss = { pendingDeleteComment = null },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditBookMetaDialog(
    book: PostRecord,
    bookInfo: BookInfoData,
    allBookshelves: List<com.mdiwebma.booklife.data.SettingRecord>,
    allCategories: List<com.mdiwebma.booklife.data.SettingRecord>,
    onDismiss: () -> Unit,
    onSave: (BookInfoData, List<String>) -> Unit,
) {
    val origItem = bookInfo.bookItem ?: BookItemData(title = book.title)
    var bookTitle by remember { mutableStateOf(origItem.title.ifBlank { book.title }) }
    var author by remember { mutableStateOf(origItem.author) }
    var publisher by remember { mutableStateOf(origItem.publisher) }
    var pubdate by remember { mutableStateOf(origItem.pubdate) }
    var isbn by remember { mutableStateOf(origItem.isbn) }
    var totalPages by remember { mutableStateOf(bookInfo.page.takeIf { it > 0 }?.toString().orEmpty()) }
    var upToPage by remember { mutableStateOf(bookInfo.upToPage.takeIf { it > 0 }?.toString().orEmpty()) }
    var selectedCategory by remember { mutableStateOf(bookInfo.category) }
    var selectedShelves by remember { mutableStateOf(book.bookshelfTokens().toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("책 정보 · 분류 · 책장 편집") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Bookshelf multi-selector (상단 배치로 즉시 접근)
                Text("책장 (복수 선택 가능)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                if (allBookshelves.isEmpty()) {
                    Text("등록된 책장이 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        allBookshelves.forEach { shelf ->
                            val isSelected = shelf.value in selectedShelves
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedShelves = if (isSelected) selectedShelves - shelf.value else selectedShelves + shelf.value
                                },
                                label = { Text(shelf.name, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Category selector
                Text("분류 (카테고리)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = selectedCategory.isBlank(),
                        onClick = { selectedCategory = "" },
                        label = { Text("미분류", style = MaterialTheme.typography.labelSmall) },
                    )
                    allCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.value,
                            onClick = { selectedCategory = cat.value },
                            label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                HorizontalDivider()

                // 서지/페이지 정보
                Text("서지 · 페이지 정보", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = bookTitle, onValueChange = { bookTitle = it }, label = { Text("책 제목") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("저자") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = publisher, onValueChange = { publisher = it }, label = { Text("출판사") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = totalPages, onValueChange = { totalPages = it.filter(Char::isDigit) }, label = { Text("총 페이지") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = upToPage, onValueChange = { upToPage = it.filter(Char::isDigit) }, label = { Text("읽은 페이지") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pubdate, onValueChange = { pubdate = it }, label = { Text("출간일") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = isbn, onValueChange = { isbn = it }, label = { Text("ISBN") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newPages = totalPages.toIntOrNull() ?: 0
                    val newUpTo = (upToPage.toIntOrNull() ?: 0).let { if (newPages > 0) it.coerceAtMost(newPages) else it }
                    val updatedInfo = bookInfo.copy(
                        bookItem = origItem.copy(
                            title = bookTitle.trim(),
                            author = author.trim(),
                            publisher = publisher.trim(),
                            pubdate = pubdate.trim(),
                            isbn = isbn.trim(),
                        ),
                        page = newPages,
                        upToPage = newUpTo,
                        category = selectedCategory,
                    )
                    onSave(updatedInfo, selectedShelves.toList())
                },
            ) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
fun AddBookDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, author: String, publisher: String, isbn: String, totalPages: Int, readState: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var publisher by remember { mutableStateOf("") }
    var isbn by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf("") }
    var readState by remember { mutableStateOf(BookLifeConst.READ_STATE_READING) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("새 책 추가") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("제목 *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("저자") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = publisher, onValueChange = { publisher = it }, label = { Text("출판사") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pages, onValueChange = { pages = it.filter(Char::isDigit) }, label = { Text("총 페이지") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = isbn, onValueChange = { isbn = it }, label = { Text("ISBN") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookLifeConst.ALL_READ_STATES.forEach { rs ->
                        FilterChip(
                            selected = readState == rs,
                            onClick = { readState = rs },
                            label = { Text(BookLifeConst.readStateLabel(rs), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onConfirm(title, author, publisher, isbn, pages.toIntOrNull() ?: 0, readState) },
            ) { Text("추가") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}
