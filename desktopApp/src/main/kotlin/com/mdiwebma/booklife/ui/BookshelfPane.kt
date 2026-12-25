package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.denser.hyphen.ui.HyphenViewer
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.BookExportLabels
import com.mdiwebma.booklife.data.BookInfoData
import com.mdiwebma.booklife.data.BookItemData
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.BookLifeExportUtils
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.booklife.data.BookSearchApi
import com.mdiwebma.booklife.data.BookSearchProvider
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.OpenLibraryQueryTooShortException
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import com.mdiwebma.writer.editor.toMarkdownClean
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_add
import writer.shared.generated.resources.bl_add_book
import writer.shared.generated.resources.bl_add_book_title
import writer.shared.generated.resources.bl_add_selected_books
import writer.shared.generated.resources.bl_apply
import writer.shared.generated.resources.bl_author
import writer.shared.generated.resources.bl_author_label
import writer.shared.generated.resources.bl_back_to_search
import writer.shared.generated.resources.bl_biblio_pages_section
import writer.shared.generated.resources.bl_book_api_search_hint
import writer.shared.generated.resources.bl_book_note_hint
import writer.shared.generated.resources.bl_book_search_error
import writer.shared.generated.resources.bl_book_search_guide
import writer.shared.generated.resources.bl_book_title
import writer.shared.generated.resources.bl_book_title_required
import writer.shared.generated.resources.bl_bookshelf_label
import writer.shared.generated.resources.bl_bookshelf_tab
import writer.shared.generated.resources.bl_bookshelves_multi
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_card
import writer.shared.generated.resources.bl_category_label
import writer.shared.generated.resources.bl_category_section
import writer.shared.generated.resources.bl_category_tab
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_custom_add_book
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_book_msg
import writer.shared.generated.resources.bl_delete_book_note_msg
import writer.shared.generated.resources.bl_delete_book_note_title
import writer.shared.generated.resources.bl_delete_book_title
import writer.shared.generated.resources.bl_edit
import writer.shared.generated.resources.bl_edit_book_meta_title
import writer.shared.generated.resources.bl_edit_book_note_title
import writer.shared.generated.resources.bl_edit_info
import writer.shared.generated.resources.bl_export
import writer.shared.generated.resources.bl_export_book_memo
import writer.shared.generated.resources.bl_export_book_notes_fmt
import writer.shared.generated.resources.bl_export_html_title_fmt
import writer.shared.generated.resources.bl_export_link
import writer.shared.generated.resources.bl_export_notes_dialog_title
import writer.shared.generated.resources.bl_export_rating
import writer.shared.generated.resources.bl_export_read_minutes_fmt
import writer.shared.generated.resources.bl_export_read_state
import writer.shared.generated.resources.bl_export_read_time
import writer.shared.generated.resources.bl_favorite
import writer.shared.generated.resources.bl_favorite_star
import writer.shared.generated.resources.bl_finish_reading
import writer.shared.generated.resources.bl_isbn
import writer.shared.generated.resources.bl_isbn_label
import writer.shared.generated.resources.bl_linked_writings_header
import writer.shared.generated.resources.bl_memo_title_hint
import writer.shared.generated.resources.bl_no_book_notes
import writer.shared.generated.resources.bl_no_books
import writer.shared.generated.resources.bl_no_bookshelves
import writer.shared.generated.resources.bl_no_search_results
import writer.shared.generated.resources.bl_open_library_query_too_short
import writer.shared.generated.resources.bl_open_website
import writer.shared.generated.resources.bl_page_short
import writer.shared.generated.resources.bl_pages_unit
import writer.shared.generated.resources.bl_pubdate
import writer.shared.generated.resources.bl_pubdate_label
import writer.shared.generated.resources.bl_publisher
import writer.shared.generated.resources.bl_publisher_label
import writer.shared.generated.resources.bl_read_pages
import writer.shared.generated.resources.bl_read_state_done
import writer.shared.generated.resources.bl_read_state_none
import writer.shared.generated.resources.bl_read_state_reading
import writer.shared.generated.resources.bl_read_state_ready
import writer.shared.generated.resources.bl_read_state_stop
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_save_note
import writer.shared.generated.resources.bl_search_action
import writer.shared.generated.resources.bl_tag_hint
import writer.shared.generated.resources.bl_search_books_hint
import writer.shared.generated.resources.bl_searching
import writer.shared.generated.resources.bl_sort_newest
import writer.shared.generated.resources.bl_sort_oldest
import writer.shared.generated.resources.bl_sort_page_asc
import writer.shared.generated.resources.bl_sort_page_desc
import writer.shared.generated.resources.bl_start_reading
import writer.shared.generated.resources.bl_tab_book_memo
import writer.shared.generated.resources.bl_tab_book_notes
import writer.shared.generated.resources.bl_total_pages
import writer.shared.generated.resources.bl_total_read_minutes
import writer.shared.generated.resources.bl_uncategorized
import writer.shared.generated.resources.bl_untitled
import writer.shared.generated.resources.bl_view_grid
import writer.shared.generated.resources.bl_view_list
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

internal fun formatBookRating(rating: Int): String {
    val clamped = rating.coerceIn(0, 10)
    return String.format(Locale.US, "%.1f", clamped / 2.0)
}

@Composable
private fun HalfStarRatingBar(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    starSize: Dp = 22.dp,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val clamped = rating.coerceIn(0, 10)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        (1..5).forEach { starIndex ->
            val halfVal = starIndex * 2 - 1
            val fullVal = starIndex * 2
            val fillFraction = when {
                clamped >= fullVal -> 1f
                clamped == halfVal -> 0.5f
                else -> 0f
            }
            Box(modifier = Modifier.size(starSize)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = buildStarPath(size.width, size.height)
                    // Outline for empty / right half
                    drawPath(
                        path = path,
                        color = inactiveColor,
                        style = Stroke(width = size.minDimension * 0.08f),
                    )
                    if (fillFraction > 0f) {
                        clipRect(right = size.width * fillFraction) {
                            drawPath(path = path, color = activeColor)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable {
                                onRatingChange(if (clamped == halfVal) 0 else halfVal)
                            },
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable {
                                onRatingChange(if (clamped == fullVal) 0 else fullVal)
                            },
                    )
                }
            }
        }
        if (clamped > 0) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = formatBookRating(clamped),
                style = MaterialTheme.typography.labelMedium,
                color = activeColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun buildStarPath(width: Float, height: Float): Path {
    val cx = width / 2f
    val cy = height / 2f
    val outerRadius = minOf(width, height) * 0.46f
    val innerRadius = outerRadius * 0.42f
    val path = Path()
    for (i in 0 until 10) {
        val angle = (-90.0 + i * 36.0) * PI / 180.0
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

@Composable
fun BookCoverThumbnail(
    book: PostRecord,
    imagesRootDir: File,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    imageAlignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Crop,
    transparentImageBackground: Boolean = false,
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
            .background(
                if (coverModel != null && transparentImageBackground) Color.Transparent
                else MaterialTheme.colorScheme.secondaryContainer,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (coverModel != null) {
            AsyncImage(
                model = coverModel,
                contentDescription = book.title,
                contentScale = contentScale,
                alignment = imageAlignment,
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
            CompactOutlinedInput(
                value = state.bookSearchQuery,
                onValueChange = {
                    state.bookSearchQuery = it
                    state.reloadBooks()
                },
                placeholder = stringResource(Res.string.bl_search_books_hint),
                showClearButton = true,
                modifier = Modifier.weight(1f),
            )
            PostSortIconButton(
                currentOrder = state.bookSortOrder,
                onSelectOrder = {
                    state.bookSortOrder = it
                    state.reloadBooks()
                },
            )
            TextButton(onClick = { state.bookGridMode = !state.bookGridMode }) {
                Text(stringResource(if (state.bookGridMode) Res.string.bl_view_list else Res.string.bl_view_grid), style = MaterialTheme.typography.labelSmall)
            }
        }
        HorizontalDivider()

        if (state.books.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.bl_no_books), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.showAddBookDialog = true }) {
                        Text(stringResource(Res.string.bl_add_book))
                    }
                }
            }
        } else if (state.bookGridMode) {
            val gridState = remember(
                state.bookSortOrder,
                state.selectedBookshelfFilter,
                state.selectedCategoryFilter,
                state.bookshelfFavoriteOnly,
            ) { LazyGridState(0, 0) }
            LazyVerticalGrid(
                state = gridState,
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
                                text = book.title.ifBlank { stringResource(Res.string.bl_untitled) },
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
                            book.readStateOrNull()?.let { rs ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        text = readStateLabelRes(rs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val listState = remember(
                state.bookSortOrder,
                state.selectedBookshelfFilter,
                state.selectedCategoryFilter,
                state.bookshelfFavoriteOnly,
            ) { LazyListState(0, 0) }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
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
                                    text = book.title.ifBlank { stringResource(Res.string.bl_untitled) },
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                book.readStateOrNull()?.let { rs ->
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                    ) {
                                        Text(
                                            text = readStateLabelRes(rs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = author,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (book.rating > 0) {
                                    Text(
                                        text = "★${formatBookRating(book.rating)}",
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BookDetailPane(
    book: PostRecord,
    comments: List<CommentRecord>,
    backlinks: List<PostRecord>,
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val bookInfo = remember(book.id, book.info) { book.parsedBookInfo() ?: BookInfoData() }
    var notePageDraft by remember(book.id) { mutableStateOf("") }
    var progressDraft by remember(book.id, bookInfo.upToPage) { mutableStateOf(bookInfo.upToPage.toString()) }
    var textCardComment by remember(book.id) { mutableStateOf<CommentRecord?>(null) }
    var showEditBookMetaDialog by remember(book.id) { mutableStateOf(false) }
    var showDoneDatePicker by remember(book.id) { mutableStateOf(false) }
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
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BookCoverThumbnail(
                        book = book,
                        imagesRootDir = state.repository.imagesRootDir,
                        width = 112.dp,
                        height = 158.dp,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Top action buttons row (right-aligned)
                        val compactActionPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            val isTimingThisBook = state.readingTimer?.bookId == book.id
                            TextButton(
                                onClick = {
                                    if (isTimingThisBook) {
                                        state.showReadingFinishDialog = true
                                    } else {
                                        state.startReadingTimer(book)
                                    }
                                },
                                contentPadding = compactActionPadding,
                                modifier = Modifier.heightIn(min = 26.dp),
                            ) {
                                Text(stringResource(if (isTimingThisBook) Res.string.bl_finish_reading else Res.string.bl_start_reading))
                            }
                            TextButton(
                                onClick = {
                                    state.updateSelectedBook(
                                        title = book.title,
                                        rating = book.rating,
                                        favorite = !book.favorite,
                                        readState = book.readState(),
                                        bookshelfTokens = book.bookshelfTokens(),
                                        bookInfo = bookInfo,
                                    )
                                },
                                contentPadding = compactActionPadding,
                                modifier = Modifier.heightIn(min = 26.dp),
                            ) {
                                Text(if (book.favorite) stringResource(Res.string.bl_favorite_star) else "☆ ${stringResource(Res.string.bl_favorite)}")
                            }
                            val bookWebsiteUrl = bookInfo.bookItem?.link?.trim().orEmpty()
                            if (bookWebsiteUrl.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                                                Desktop.getDesktop().browse(URI(bookWebsiteUrl))
                                            }
                                        }
                                    },
                                    contentPadding = compactActionPadding,
                                    modifier = Modifier.heightIn(min = 26.dp),
                                ) {
                                    Text(stringResource(Res.string.bl_open_website))
                                }
                            }
                            TextButton(
                                onClick = { showEditBookMetaDialog = true },
                                contentPadding = compactActionPadding,
                                modifier = Modifier.heightIn(min = 26.dp),
                            ) {
                                Text(stringResource(Res.string.bl_edit_info))
                            }
                            val exportTitle = stringResource(Res.string.bl_export_notes_dialog_title)
                            val exportDisplayTitle = bookInfo.bookItem?.title?.takeIf { it.isNotBlank() } ?: book.title
                            val exportPageTitle = stringResource(Res.string.bl_export_html_title_fmt, exportDisplayTitle)
                            val exportReadMinutes = stringResource(Res.string.bl_export_read_minutes_fmt, bookInfo.readMinutes)
                            val exportBookNotesTitle = stringResource(Res.string.bl_export_book_notes_fmt, comments.size)
                            val exportReadStateLabels = mapOf(
                                BookLifeConst.READ_STATE_READING to stringResource(Res.string.bl_read_state_reading),
                                BookLifeConst.READ_STATE_DONE to stringResource(Res.string.bl_read_state_done),
                                BookLifeConst.READ_STATE_READY to stringResource(Res.string.bl_read_state_ready),
                                BookLifeConst.READ_STATE_STOP to stringResource(Res.string.bl_read_state_stop),
                                BookLifeConst.READ_STATE_NONE to stringResource(Res.string.bl_read_state_none),
                            )
                            val exportLabels = BookExportLabels(
                                lang = Locale.getDefault().language.ifBlank { "en" },
                                pageTitle = { exportPageTitle },
                                isbn = stringResource(Res.string.bl_isbn),
                                readState = stringResource(Res.string.bl_export_read_state),
                                readStateValue = { exportReadStateLabels[it] ?: exportReadStateLabels[BookLifeConst.READ_STATE_NONE].orEmpty() },
                                rating = stringResource(Res.string.bl_export_rating),
                                page = stringResource(Res.string.bl_page_short),
                                readTime = stringResource(Res.string.bl_export_read_time),
                                readMinutes = { exportReadMinutes },
                                category = stringResource(Res.string.bl_category_tab),
                                tag = stringResource(Res.string.bl_bookshelf_tab),
                                link = stringResource(Res.string.bl_export_link),
                                bookMemo = stringResource(Res.string.bl_export_book_memo),
                                bookNotes = { exportBookNotesTitle },
                            )
                            TextButton(
                                onClick = {
                                    val fd = FileDialog(null as Frame?, exportTitle, FileDialog.SAVE)
                                    val safeTitle = exportDisplayTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "book_notes" }
                                    fd.file = "$safeTitle.html"
                                    fd.isVisible = true
                                    val dir = fd.directory
                                    val fileName = fd.file
                                    if (dir != null && fileName != null) {
                                        val out = File(dir, if (fileName.endsWith(".html", true)) fileName else "$fileName.html")
                                        BookLifeExportUtils.exportBookNotesHtml(
                                            book = book,
                                            comments = comments,
                                            outputFile = out,
                                            imagesRootDir = state.repository.imagesRootDir,
                                            categoryName = bookInfo.category.takeIf { it.isNotBlank() }?.let { categoryNameMap[it] ?: it },
                                            bookshelfNames = book.bookshelfTokens().map { bookshelfNameMap[it] ?: it },
                                            labels = exportLabels,
                                        )
                                        runCatching {
                                            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                                                Desktop.getDesktop().open(out)
                                            }
                                        }
                                    }
                                },
                                contentPadding = compactActionPadding,
                                modifier = Modifier.heightIn(min = 26.dp),
                            ) {
                                Text(stringResource(Res.string.bl_export))
                            }
                            TextButton(
                                onClick = { showDeleteBookConfirm = true },
                                contentPadding = compactActionPadding,
                                modifier = Modifier.heightIn(min = 26.dp),
                            ) {
                                Text(stringResource(Res.string.bl_delete), color = MaterialTheme.colorScheme.error)
                            }
                        }

                        val displayBookTitle = bookInfo.bookItem?.title?.takeIf { it.isNotBlank() } ?: book.title.ifBlank { stringResource(Res.string.bl_untitled) }
                        Text(
                            text = displayBookTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        val metaLine1 = listOfNotNull(
                            bookInfo.bookItem?.author?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.bl_author_label, it) },
                            bookInfo.bookItem?.publisher?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.bl_publisher_label, it) },
                            bookInfo.bookItem?.pubdate?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.bl_pubdate_label, it) },
                        ).joinToString(" · ")
                        if (metaLine1.isNotBlank()) {
                            Text(metaLine1, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        val metaLine2 = listOfNotNull(
                            bookInfo.bookItem?.isbn?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.bl_isbn_label, it) },
                            bookInfo.page.takeIf { it > 0 }?.let { stringResource(Res.string.bl_pages_unit, it) },
                            bookInfo.readMinutes.takeIf { it > 0 }?.let { stringResource(Res.string.bl_total_read_minutes, it) },
                            bookInfo.category.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.bl_category_label, categoryNameMap[it] ?: it) },
                            book.bookshelfTokens().takeIf { it.isNotEmpty() }?.let { tokens ->
                                stringResource(Res.string.bl_bookshelf_label, tokens.joinToString(", ") { bookshelfNameMap[it] ?: it })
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

                        if (descriptionText.isNotBlank()) {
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val currentReadState = book.readState()
                    BookLifeConst.ALL_READ_STATES_WITH_NONE.forEach { rs ->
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
                            label = { Text(readStateLabelRes(rs), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    if (currentReadState == BookLifeConst.READ_STATE_DONE) {
                        val doneDateStr = remember(book.calendarTime) {
                            val ts = if (book.calendarTime > 0L) book.calendarTime else System.currentTimeMillis()
                            Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()
                                .format(DateTimeFormatter.ISO_LOCAL_DATE)
                        }
                        AssistChip(
                            onClick = { showDoneDatePicker = true },
                            label = { Text("📅 $doneDateStr", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    HalfStarRatingBar(
                        rating = book.rating,
                        onRatingChange = { nextRating ->
                            state.updateSelectedBook(
                                title = book.title,
                                rating = nextRating,
                                favorite = book.favorite,
                                readState = book.readState(),
                                bookshelfTokens = book.bookshelfTokens(),
                                bookInfo = bookInfo,
                            )
                        },
                    )
                }

                // Progress Bar
                if (bookInfo.page > 0) {
                    val ratio = (bookInfo.upToPage.toFloat() / bookInfo.page.toFloat()).coerceIn(0f, 1f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                        )
                        CompactOutlinedInput(
                            value = progressDraft,
                            onValueChange = { v -> progressDraft = v.filter { it.isDigit() } },
                            placeholder = stringResource(Res.string.bl_page_short),
                            modifier = Modifier.width(72.dp),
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
                            Text(stringResource(Res.string.bl_apply), style = MaterialTheme.typography.labelSmall)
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
        var memoTitleDraft by remember(book.id) { mutableStateOf(book.title) }
        var memoTagDraft by remember(book.id) { mutableStateOf(book.tag.trim()) }
        val bookMemoState = remember(book.id) {
            createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(book.text)) }
        }
        var lastSavedMemoTitle by remember(book.id) { mutableStateOf(book.title) }
        var lastSavedMemoTag by remember(book.id) { mutableStateOf(book.tag.trim()) }
        var lastSavedMemoMarkdown by remember(book.id) { mutableStateOf(bookMemoState.toMarkdownClean()) }
        var memoIsRaw by remember(book.id) { mutableStateOf(false) }
        val memoRawState = rememberTextFieldState(initialText = normalizeLegacyMarkdownImagePaths(book.text))
        var memoDirtyCounter by remember(book.id) { mutableStateOf(0) }

        val currentMemoMd = remember(book.id, memoDirtyCounter, memoIsRaw) {
            if (memoIsRaw) memoRawState.text.toString() else bookMemoState.toMarkdownClean()
        }
        val normalizedMemoTag = BookLifeConst.normalizePostTagDbValue(memoTagDraft)
        val normalizedLastSavedMemoTag = BookLifeConst.normalizePostTagDbValue(lastSavedMemoTag)
        val isTitleOrTagDirty = memoTitleDraft != lastSavedMemoTitle ||
            normalizedMemoTag != normalizedLastSavedMemoTag
        val isMemoDirty = isTitleOrTagDirty || currentMemoMd != lastSavedMemoMarkdown

        val saveMemoNow: () -> Unit = {
            val md = if (memoIsRaw) memoRawState.text.toString() else bookMemoState.toMarkdownClean()
            val tagToSave = BookLifeConst.normalizePostTagDbValue(memoTagDraft)
            val prevTag = BookLifeConst.normalizePostTagDbValue(lastSavedMemoTag)
            if (md != lastSavedMemoMarkdown || memoTitleDraft != lastSavedMemoTitle || tagToSave != prevTag) {
                state.repository.updateBookTitleAndText(book.id, memoTitleDraft, md, tag = memoTagDraft)
                lastSavedMemoTitle = memoTitleDraft
                lastSavedMemoMarkdown = md
                lastSavedMemoTag = tagToSave.trim()
                memoTagDraft = tagToSave.trim()
                if (memoIsRaw) {
                    bookMemoState.rawInitialMarkdown = md
                }
                val refreshed = state.repository.getPostById(book.id)
                if (refreshed != null) {
                    state.books = state.books.map { if (it.id == book.id) refreshed else it }
                    if (state.selectedBook?.id == book.id) state.selectedBook = refreshed
                }
                state.refreshPendingSyncCount()
            }
        }
        val discardMemoNow: () -> Unit = {
            memoTitleDraft = lastSavedMemoTitle
            memoTagDraft = lastSavedMemoTag
            if (memoIsRaw) {
                memoRawState.edit { replace(0, length, lastSavedMemoMarkdown) }
                bookMemoState.rawInitialMarkdown = lastSavedMemoMarkdown
                bookMemoState.currentRawMarkdown = lastSavedMemoMarkdown
            } else {
                bookMemoState.setMarkdown(lastSavedMemoMarkdown)
            }
            memoDirtyCounter++
        }
        val currentSaveMemoNow by rememberUpdatedState(saveMemoNow)
        val currentDiscardMemoNow by rememberUpdatedState(discardMemoNow)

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
                        state.openBookBySyncId(url.removePrefix("book:").trim())
                    }
                },
            )
        }

        // Always-visible book memo title (post.title) + save button above sub-tabs
        val isSaveEnabled = if (activeDetailTab == 1) isMemoDirty else isTitleOrTagDirty
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.isMetaPressed || event.isCtrlPressed) &&
                        event.key == Key.S
                    ) {
                        currentSaveMemoNow()
                        true
                    } else {
                        false
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PostTitleInputField(
                value = memoTitleDraft,
                onValueChange = { memoTitleDraft = it },
                placeholder = stringResource(Res.string.bl_memo_title_hint),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.weight(1f),
            )
            Button(
                enabled = isSaveEnabled,
                onClick = { saveMemoNow() },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 26.dp),
            ) {
                Text(
                    text = if (isSaveEnabled) "${stringResource(Res.string.bl_save)} *" else stringResource(Res.string.bl_save),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        HorizontalDivider()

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
                onClick = {
                    if (activeDetailTab != 0) {
                        state.requestLeaveIfDirty { activeDetailTab = 0 }
                    }
                },
                label = { Text(stringResource(Res.string.bl_tab_book_notes, comments.size), style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = activeDetailTab == 1,
                onClick = {
                    if (activeDetailTab != 1) {
                        state.requestLeaveIfDirty { activeDetailTab = 1 }
                    }
                },
                label = { Text(stringResource(Res.string.bl_tab_book_memo), style = MaterialTheme.typography.labelSmall) },
            )
            if (activeDetailTab == 0) {
                Spacer(Modifier.weight(1f))
                BookNoteSortIconButton(
                    currentOrder = state.bookNoteSortOrder,
                    onSelectOrder = { state.bookNoteSortOrder = it },
                )
            } else {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    PostTagInputField(
                        value = memoTagDraft,
                        onValueChange = { memoTagDraft = it },
                        modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth(),
                    )
                }
            }
        }
        HorizontalDivider()

        if (activeDetailTab == 1) {
            // ==================== Book Markdown Memo (post.title + post.text) ====================
            LaunchedEffect(book.id, activeDetailTab, isMemoDirty) {
                state.hasUnsavedPostChanges = isMemoDirty
            }
            DisposableEffect(book.id, activeDetailTab) {
                state.registerEditorDirtyHandlers(
                    onSave = { currentSaveMemoNow() },
                    onDiscard = { currentDiscardMemoNow() },
                )
                onDispose {
                    state.clearEditorDirtyHandlers()
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.isMetaPressed || event.isCtrlPressed) &&
                            event.key == Key.S
                        ) {
                            currentSaveMemoNow()
                            true
                        } else {
                            false
                        }
                    },
            ) {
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
                    textSizePreset = state.editorTextSizePreset,
                    lineHeight = state.editorLineHeight,
                    fontFamily = state.editorComposeFontFamily,
                    onMarkdownChange = { memoDirtyCounter++ },
                )
            }
        } else {
            // ==================== Inline Markdown Book Note Composer ====================
            var composerResetKey by remember(book.id) { mutableStateOf(0) }
            val noteEditorState = remember(book.id, composerResetKey) { createBookLineHyphenState() }
            var noteComposerDirty by remember(book.id, composerResetKey) { mutableStateOf(0) }
            var pendingImageFile by remember(book.id, composerResetKey) { mutableStateOf<File?>(null) }
            val composerScroll = rememberScrollState()

            val currentNoteMd = remember(noteComposerDirty, composerResetKey) { noteEditorState.toMarkdownClean() }
            val isNoteDirty = currentNoteMd.isNotBlank() || pendingImageFile != null
            val saveNoteNow: () -> Unit = {
                val mdToSave = noteEditorState.toMarkdownClean().trim()
                val savedFilename = pendingImageFile?.let {
                    state.repository.copyImageToPostDir(book.type, book.id, it)
                }
                if (mdToSave.isNotBlank() || savedFilename != null) {
                    state.addBookNote(mdToSave, notePageDraft.toIntOrNull() ?: 0, savedFilename)
                    notePageDraft = ""
                    composerResetKey++
                }
            }
            val discardNoteNow: () -> Unit = {
                notePageDraft = ""
                composerResetKey++
            }
            val currentSaveNoteNow by rememberUpdatedState(saveNoteNow)
            val currentDiscardNoteNow by rememberUpdatedState(discardNoteNow)

            val isNoteOrTitleDirty = isNoteDirty || isTitleOrTagDirty
            LaunchedEffect(book.id, activeDetailTab, isNoteOrTitleDirty) {
                state.hasUnsavedPostChanges = isNoteOrTitleDirty
            }
            DisposableEffect(book.id, activeDetailTab) {
                state.registerEditorDirtyHandlers(
                    onSave = {
                        currentSaveNoteNow()
                        currentSaveMemoNow()
                    },
                    onDiscard = {
                        currentDiscardNoteNow()
                        currentDiscardMemoNow()
                    },
                )
                onDispose {
                    state.clearEditorDirtyHandlers()
                }
            }

            Surface(
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.isMetaPressed || event.isCtrlPressed) &&
                            event.key == Key.S &&
                            isNoteDirty
                        ) {
                            currentSaveNoteNow()
                            true
                        } else {
                            false
                        }
                    },
            ) {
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
                            hintText = stringResource(Res.string.bl_book_note_hint),
                            editorScrollState = composerScroll,
                            textSizePreset = state.editorTextSizePreset,
                            lineHeight = state.editorLineHeight,
                            fontFamily = state.editorComposeFontFamily,
                            onMarkdownChange = { noteComposerDirty++ },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CompactOutlinedInput(
                            value = notePageDraft,
                            onValueChange = { v -> notePageDraft = v.filter { it.isDigit() } },
                            placeholder = stringResource(Res.string.bl_page_short),
                            modifier = Modifier.width(84.dp),
                        )
                        NoteAttachmentControls(
                            attachedFile = pendingImageFile,
                            onAttachPicked = { pendingImageFile = it },
                            onClearAttachment = { pendingImageFile = null },
                        )
                        Spacer(Modifier.weight(1f))
                        Button(
                            enabled = isNoteDirty,
                            onClick = { saveNoteNow() },
                        ) {
                            Text(stringResource(Res.string.bl_save_note))
                        }
                    }
                }
            }
            HorizontalDivider()

            // ==================== Notes Timeline (Markdown + Images) ====================
            val sortedComments = remember(comments, state.bookNoteSortOrder) {
                comments.sortedByBookNoteOrder(state.bookNoteSortOrder)
            }
            val notesListState = remember(book.id, state.bookNoteSortOrder) { LazyListState(0, 0) }
            LazyColumn(
                state = notesListState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (sortedComments.isEmpty()) {
                    item {
                        Text(
                            stringResource(Res.string.bl_no_book_notes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    items(sortedComments, key = { it.id }) { comment ->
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
                            modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val meta = buildList {
                                        add(dateFormat.format(Date(comment.createdTime)))
                                        if ((noteInfo?.page ?: 0) > 0) add("p.${noteInfo!!.page}")
                                    }.joinToString(" · ")
                                    Text(
                                        meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = stringResource(Res.string.bl_edit),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { editingNote = comment }
                                            .padding(horizontal = 6.dp),
                                    )
                                    Text(
                                        text = stringResource(Res.string.bl_card),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { textCardComment = comment }
                                            .padding(horizontal = 6.dp),
                                    )
                                    Text(
                                        text = if (comment.isFavorite) "★" else "☆",
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable {
                                                state.repository.toggleCommentFavorite(comment.id, !comment.isFavorite)
                                                state.selectBook(book)
                                                state.reloadAllBookNotes()
                                                state.reloadBooksIfSortedByUpdated()
                                            }
                                            .padding(horizontal = 6.dp),
                                    )
                                    Text(
                                        text = stringResource(Res.string.bl_delete),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.clickable {
                                            pendingDeleteComment = comment
                                        },
                                    )
                                }

                                // 본문 마크다운 + 인라인 이미지 렌더링 (텍스트 먼저 표시)
                                if (renderedMarkdown.isNotBlank()) {
                                    HyphenViewer(
                                        markdown = renderedMarkdown,
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = TextStyle(
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        styleConfig = bookLineViewerStyleConfig(),
                                        imageConfig = bookImageConfig,
                                        linkConfig = bookLinkConfig,
                                        onLinkClick = { url ->
                                            if (url.startsWith("book:")) {
                                                state.openBookBySyncId(url.removePrefix("book:").trim())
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

                                // BookNoteInfo.filename 싱글 이미지 표시 (텍스트 다음, 가로 최대)
                                if (attachedFile != null) {
                                    AsyncImage(
                                        model = attachedFile,
                                        contentDescription = attachedFile.name,
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { lightboxImageFile = attachedFile },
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
                            stringResource(Res.string.bl_linked_writings_header, backlinks.size),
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
                                text = "✍️ ${writing.title.ifBlank { stringResource(Res.string.bl_untitled) }}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            }
        }

        // Note & Memo Image Lightbox
        var imageRefreshTick by remember(book.id) { mutableStateOf(0) }
        lightboxImageFile?.let { imgFile ->
            val entries = remember(bookImagesDir, book.title, imgFile, imageRefreshTick) {
                listPostImageEntries(bookImagesDir, book.title, fallbackFile = imgFile)
            }
            ImageLightboxWindow(
                entries = entries,
                currentFile = imgFile,
                onSelectFile = { lightboxImageFile = it },
                onClose = { lightboxImageFile = null },
                onDeleteFile = { fileToDelete ->
                    runCatching { fileToDelete.delete() }
                    imageRefreshTick++
                    state.reloadAllBookNotes()
                    state.selectBook(book)
                },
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

            ResizableBookLifeDialogWindow(
                title = stringResource(Res.string.bl_edit_book_note_title),
                prefKeyPrefix = "booklife_note_edit",
                defaultWidth = 680.dp,
                defaultHeight = 540.dp,
                onCloseRequest = { editingNote = null },
                actions = {
                    TextButton(onClick = { editingNote = null }) { Text(stringResource(Res.string.bl_cancel)) }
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
                            state.reloadAllBookNotes()
                            state.reloadBooksIfSortedByUpdated()
                            editingNote = null
                        },
                    ) { Text(stringResource(Res.string.bl_save)) }
                },
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CompactOutlinedInput(
                            value = editPage,
                            onValueChange = { editPage = it.filter(Char::isDigit) },
                            placeholder = stringResource(Res.string.bl_page_short),
                            modifier = Modifier.width(88.dp),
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
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        BookLineMarkdownEditor(
                            state = editState,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                            showToolbar = true,
                            imageConfig = bookImageConfig,
                            linkConfig = bookLinkConfig,
                            editorScrollState = editScroll,
                            textSizePreset = state.editorTextSizePreset,
                            lineHeight = state.editorLineHeight,
                            fontFamily = state.editorComposeFontFamily,
                        )
                    }
                }
            }
        }

        textCardComment?.let { noteComment ->
            val footer = listOfNotNull(
                book.title.takeIf { it.isNotBlank() },
                bookInfo.bookItem?.author?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            val noteInfo = noteComment.parsedBookNoteInfo()
            val attachedImg = remember(noteComment.id, bookImagesDir) {
                noteInfo?.filename?.takeIf { it.isNotBlank() }?.let { fn ->
                    BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, book.type, book.id, fn)
                        .takeIf { it.exists() && it.isFile }
                }
            }
            TextStyleCardDialog(
                initialQuote = noteComment.text,
                initialFooter = footer,
                book = book,
                imagesRootDir = state.repository.imagesRootDir,
                page = noteInfo?.page ?: 0,
                attachedImageFile = attachedImg,
                imagesBaseDir = bookImagesDir,
                onDismiss = { textCardComment = null },
            )
        }

        if (showDoneDatePicker) {
        val initialLocalDate = remember(book.calendarTime) {
            val ts = if (book.calendarTime > 0L) book.calendarTime else System.currentTimeMillis()
            Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()
        }
        val initialUtcMillis = remember(initialLocalDate) {
            initialLocalDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDoneDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedUtcMillis = datePickerState.selectedDateMillis
                        if (pickedUtcMillis != null) {
                            val pickedDate = Instant.ofEpochMilli(pickedUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            val localNoonMillis = pickedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 12L * 3600_000L
                            state.updateSelectedBook(
                                title = book.title,
                                rating = book.rating,
                                favorite = book.favorite,
                                readState = book.readState(),
                                bookshelfTokens = book.bookshelfTokens(),
                                bookInfo = bookInfo,
                                calendarTimeOverride = localNoonMillis,
                            )
                        }
                        showDoneDatePicker = false
                    },
                ) { Text(stringResource(Res.string.bl_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showDoneDatePicker = false }) { Text(stringResource(Res.string.bl_cancel)) }
            },
        ) {
            DatePicker(state = datePickerState)
        }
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
                title = stringResource(Res.string.bl_delete_book_title),
                message = stringResource(Res.string.bl_delete_book_msg, bookInfo.bookItem?.title?.ifBlank { book.title } ?: book.title),
                onConfirm = {
                    showDeleteBookConfirm = false
                    state.clearEditorDirtyHandlers()
                    state.repository.deletePost(book.id)
                    state.reloadBooks()
                },
                onDismiss = { showDeleteBookConfirm = false },
            )
        }

        pendingDeleteComment?.let { target ->
            DeleteConfirmDialog(
                title = stringResource(Res.string.bl_delete_book_note_title),
                message = stringResource(Res.string.bl_delete_book_note_msg),
                onConfirm = {
                    pendingDeleteComment = null
                    state.repository.deleteComment(target.id)
                    state.selectBook(book)
                    state.reloadAllBookNotes()
                    state.reloadBooksIfSortedByUpdated()
                },
                onDismiss = { pendingDeleteComment = null },
            )
        }
    }
}

@Composable
private fun BookNoteSortIconButton(
    currentOrder: BookNoteSortOrder,
    onSelectOrder: (BookNoteSortOrder) -> Unit,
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
                BookNoteSortOrder.OLDEST_CREATED to stringResource(Res.string.bl_sort_oldest),
                BookNoteSortOrder.NEWEST_CREATED to stringResource(Res.string.bl_sort_newest),
                BookNoteSortOrder.PAGE_ASC to stringResource(Res.string.bl_sort_page_asc),
                BookNoteSortOrder.PAGE_DESC to stringResource(Res.string.bl_sort_page_desc),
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

internal fun List<CommentRecord>.sortedByNoteDateOrder(order: AllBookNotesSortOrder): List<CommentRecord> = when (order) {
    AllBookNotesSortOrder.OLDEST -> sortedWith(compareBy<CommentRecord> { it.createdTime }.thenBy { it.id })
    AllBookNotesSortOrder.NEWEST -> sortedWith(compareByDescending<CommentRecord> { it.createdTime }.thenByDescending { it.id })
}

@Composable
internal fun PostTitleInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            },
        )
    }
}

@Composable
internal fun PostTagInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "#",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CompactOutlinedInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(Res.string.bl_tag_hint),
            showClearButton = true,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun NoteDateSortIconButton(
    currentOrder: AllBookNotesSortOrder,
    onSelectOrder: (AllBookNotesSortOrder) -> Unit,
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
                AllBookNotesSortOrder.OLDEST to stringResource(Res.string.bl_sort_oldest),
                AllBookNotesSortOrder.NEWEST to stringResource(Res.string.bl_sort_newest),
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

    ResizableBookLifeDialogWindow(
        title = stringResource(Res.string.bl_edit_book_meta_title),
        prefKeyPrefix = "booklife_book_meta_edit",
        defaultWidth = 620.dp,
        defaultHeight = 640.dp,
        onCloseRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_cancel)) }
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
            ) { Text(stringResource(Res.string.bl_save)) }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Bookshelf multi-selector (상단 배치로 즉시 접근)
            Text(stringResource(Res.string.bl_bookshelves_multi), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            if (allBookshelves.isEmpty()) {
                Text(stringResource(Res.string.bl_no_bookshelves), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text(stringResource(Res.string.bl_category_section), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = selectedCategory.isBlank(),
                    onClick = { selectedCategory = "" },
                    label = { Text(stringResource(Res.string.bl_uncategorized), style = MaterialTheme.typography.labelSmall) },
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
            Text(stringResource(Res.string.bl_biblio_pages_section), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(value = bookTitle, onValueChange = { bookTitle = it }, label = { Text(stringResource(Res.string.bl_book_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text(stringResource(Res.string.bl_author)) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = publisher, onValueChange = { publisher = it }, label = { Text(stringResource(Res.string.bl_publisher)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = totalPages, onValueChange = { totalPages = it.filter(Char::isDigit) }, label = { Text(stringResource(Res.string.bl_total_pages)) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = upToPage, onValueChange = { upToPage = it.filter(Char::isDigit) }, label = { Text(stringResource(Res.string.bl_read_pages)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = pubdate, onValueChange = { pubdate = it }, label = { Text(stringResource(Res.string.bl_pubdate)) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = isbn, onValueChange = { isbn = it }, label = { Text(stringResource(Res.string.bl_isbn)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

private val bookSearchPrefs by lazy { BookLifePaths.createAppSettings() }
private const val KEY_LAST_BOOK_SEARCH_PROVIDER = "book_search_last_provider"

@Composable
fun AddBookDialog(
    onDismiss: () -> Unit,
    onConfirmCustom: (title: String, author: String, publisher: String, isbn: String, totalPages: Int, readState: String) -> Unit,
    onConfirmBookItems: (items: List<BookItemData>, readState: String) -> Unit,
) {
    var isCustomMode by remember { mutableStateOf(false) }
    var readState by remember { mutableStateOf(BookLifeConst.READ_STATE_NONE) }

    // API search state
    var provider by remember {
        val savedName = bookSearchPrefs.getStringOrNull(KEY_LAST_BOOK_SEARCH_PROVIDER)
        val initial = BookSearchProvider.entries.firstOrNull { it.name == savedName } ?: BookSearchProvider.KAKAO
        mutableStateOf(initial)
    }
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var isOpenLibraryTooShort by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<BookItemData>>(emptyList()) }
    var selectedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val scope = rememberCoroutineScope()

    // Custom add state
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var publisher by remember { mutableStateOf("") }
    var isbn by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf("") }

    fun executeSearch() {
        val q = query.trim()
        if (q.isEmpty() || isSearching) return
        scope.launch {
            isSearching = true
            searchError = null
            isOpenLibraryTooShort = false
            selectedIndices = emptySet()
            val result = BookSearchApi.search(provider, q)
            isSearching = false
            hasSearched = true
            result.onSuccess { list ->
                searchResults = list
            }.onFailure { err ->
                searchResults = emptyList()
                if (err is OpenLibraryQueryTooShortException) {
                    isOpenLibraryTooShort = true
                } else {
                    searchError = err.message ?: err.javaClass.simpleName
                }
            }
        }
    }

    ResizableBookLifeDialogWindow(
        title = stringResource(Res.string.bl_add_book_title),
        prefKeyPrefix = "booklife_add_book",
        defaultWidth = 700.dp,
        defaultHeight = 620.dp,
        minWidth = 520.dp,
        minHeight = 460.dp,
        onCloseRequest = onDismiss,
        actions = {
            if (isCustomMode) {
                TextButton(onClick = { isCustomMode = false }) {
                    Text(stringResource(Res.string.bl_back_to_search))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_cancel)) }
                Button(
                    enabled = title.isNotBlank(),
                    onClick = { onConfirmCustom(title, author, publisher, isbn, pages.toIntOrNull() ?: 0, readState) },
                ) { Text(stringResource(Res.string.bl_add)) }
            } else {
                OutlinedButton(onClick = { isCustomMode = true }) {
                    Text(stringResource(Res.string.bl_custom_add_book))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_cancel)) }
                Button(
                    enabled = selectedIndices.isNotEmpty(),
                    onClick = {
                        val chosen = selectedIndices.sorted().mapNotNull { searchResults.getOrNull(it) }
                        if (chosen.isNotEmpty()) {
                            onConfirmBookItems(chosen, readState)
                        }
                    },
                ) { Text(stringResource(Res.string.bl_add_selected_books, selectedIndices.size)) }
            }
        },
    ) {
        if (isCustomMode) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(Res.string.bl_book_title_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text(stringResource(Res.string.bl_author)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = publisher,
                    onValueChange = { publisher = it },
                    label = { Text(stringResource(Res.string.bl_publisher)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pages,
                        onValueChange = { pages = it.filter(Char::isDigit) },
                        label = { Text(stringResource(Res.string.bl_total_pages)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = isbn,
                        onValueChange = { isbn = it },
                        label = { Text(stringResource(Res.string.bl_isbn)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookLifeConst.ALL_READ_STATES_WITH_NONE.forEach { rs ->
                        FilterChip(
                            selected = readState == rs,
                            onClick = { readState = rs },
                            label = { Text(readStateLabelRes(rs), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Provider chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BookSearchProvider.entries.forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = {
                                provider = p
                                bookSearchPrefs.putString(KEY_LAST_BOOK_SEARCH_PROVIDER, p.name)
                                if (query.isNotBlank()) executeSearch()
                            },
                            label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                // Search bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(Res.string.bl_book_api_search_hint), style = MaterialTheme.typography.bodySmall) },
                        trailingIcon = {
                            SearchClearTrailingIcon(query = query, onClear = { query = "" })
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { executeSearch() }),
                        modifier = Modifier
                            .weight(1f)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                                    executeSearch()
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                    Button(
                        enabled = query.isNotBlank() && !isSearching,
                        onClick = { executeSearch() },
                    ) { Text(stringResource(Res.string.bl_search_action)) }
                }

                // Read state selector for books to add
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BookLifeConst.ALL_READ_STATES_WITH_NONE.forEach { rs ->
                        FilterChip(
                            selected = readState == rs,
                            onClick = { readState = rs },
                            label = { Text(readStateLabelRes(rs), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                HorizontalDivider()

                // Search results area
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        isSearching -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                Text(
                                    stringResource(Res.string.bl_searching),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        isOpenLibraryTooShort -> {
                            Text(
                                text = stringResource(Res.string.bl_open_library_query_too_short),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                            )
                        }
                        searchError != null -> {
                            Text(
                                text = stringResource(Res.string.bl_book_search_error, searchError.orEmpty()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                            )
                        }
                        !hasSearched -> {
                            Text(
                                text = stringResource(Res.string.bl_book_search_guide),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        searchResults.isEmpty() -> {
                            Text(
                                text = stringResource(Res.string.bl_no_search_results),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        else -> {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(searchResults.indices.toList(), key = { idx -> "${provider.name}_$idx" }) { idx ->
                                    val item = searchResults[idx]
                                    val isSelected = idx in selectedIndices
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                                else Color.Transparent,
                                            )
                                            .clickable {
                                                selectedIndices = if (isSelected) selectedIndices - idx else selectedIndices + idx
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedIndices = if (checked) selectedIndices + idx else selectedIndices - idx
                                            },
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(width = 42.dp, height = 60.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (item.image.isNotBlank()) {
                                                AsyncImage(
                                                    model = item.image,
                                                    contentDescription = item.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Text("📖", style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = item.title.ifBlank { stringResource(Res.string.bl_untitled) },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = listOfNotNull(
                                                item.author.takeIf { it.isNotBlank() },
                                                item.publisher.takeIf { it.isNotBlank() },
                                                item.pubdate.takeIf { it.isNotBlank() },
                                            ).joinToString(" · ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (item.isbn.isNotBlank()) {
                                                Text(
                                                    text = "ISBN: ${item.isbn}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
