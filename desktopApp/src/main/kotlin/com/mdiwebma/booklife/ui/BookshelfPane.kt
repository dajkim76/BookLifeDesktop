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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mdiwebma.booklife.data.BookInfoData
import com.mdiwebma.booklife.data.BookItemData
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.PostRecord
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var noteDraft by remember(book.id) { mutableStateOf("") }
    var notePageDraft by remember(book.id) { mutableStateOf("") }
    var progressDraft by remember(book.id, bookInfo.upToPage) { mutableStateOf(bookInfo.upToPage.toString()) }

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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = book.title.ifBlank { "(제목 없음)" },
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
                                TextButton(onClick = {
                                    state.repository.deletePost(book.id)
                                    state.reloadBooks()
                                }) {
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
                        ).joinToString(" · ")
                        if (metaLine2.isNotBlank()) {
                            Text(metaLine2, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        if (!compactSplit && book.text.isNotBlank()) {
                            Text(
                                text = "메모: ${book.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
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

        // Inline Book Note Composer
        Surface(tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("독서 노트를 입력하세요 (마크다운 지원)...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                    Spacer(Modifier.weight(1f))
                    Button(
                        enabled = noteDraft.isNotBlank(),
                        onClick = {
                            if (compactSplit) {
                                state.repository.createBookNote(book, noteDraft.trim(), notePageDraft.toIntOrNull() ?: 0)
                                state.reloadBooks()
                            } else {
                                state.addBookNote(noteDraft, notePageDraft.toIntOrNull() ?: 0)
                            }
                            noteDraft = ""
                            notePageDraft = ""
                        },
                    ) {
                        Text("노트 저장")
                    }
                }
            }
        }
        HorizontalDivider()

        // Notes Timeline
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
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                        state.repository.deleteComment(comment.id)
                                        state.selectBook(book)
                                    },
                                )
                            }
                            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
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
                                state.selectedWriting = writing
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
