package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.denser.hyphen.ui.HyphenViewer
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.BookNoteWithBook
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toMarkdownClean
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_all_count
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_card
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_book_note_msg
import writer.shared.generated.resources.bl_delete_book_note_title
import writer.shared.generated.resources.bl_edit
import writer.shared.generated.resources.bl_edit_book_note_title
import writer.shared.generated.resources.bl_favorite
import writer.shared.generated.resources.bl_favorite_star
import writer.shared.generated.resources.bl_no_notes_found
import writer.shared.generated.resources.bl_page_short
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_search_all_notes_hint
import writer.shared.generated.resources.bl_sort_newest_date
import writer.shared.generated.resources.bl_sort_oldest_date
import writer.shared.generated.resources.bl_unfavorite

@Composable
fun BookNotesFeedPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val dateFmt = remember { SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()) }
    var editingItem by remember { mutableStateOf<BookNoteWithBook?>(null) }
    var cardItem by remember { mutableStateOf<BookNoteWithBook?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<BookNoteWithBook?>(null) }
    var lightboxTarget by remember { mutableStateOf<Triple<File, File, String>?>(null) } // (imagesDir, file, title)
    var imageRefreshTick by remember { mutableStateOf(0) }

    Column(modifier = modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompactOutlinedInput(
                value = state.bookNotesSearchQuery,
                onValueChange = {
                    state.bookNotesSearchQuery = it
                    state.reloadAllBookNotes()
                },
                placeholder = stringResource(Res.string.bl_search_all_notes_hint),
                showClearButton = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !state.bookNotesFavoriteOnly,
                    onClick = {
                        state.bookNotesFavoriteOnly = false
                        state.reloadAllBookNotes()
                    },
                    label = { Text(stringResource(Res.string.bl_all_count, state.bookNotesTotalCount), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = state.bookNotesFavoriteOnly,
                    onClick = {
                        state.bookNotesFavoriteOnly = true
                        state.reloadAllBookNotes()
                    },
                    label = { Text(stringResource(Res.string.bl_favorite_star), style = MaterialTheme.typography.labelSmall) },
                )
                Spacer(Modifier.weight(1f))
                var sortMenuExpanded by remember { mutableStateOf(false) }
                Box {
                    Text(
                        text = "⇅",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { sortMenuExpanded = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = (if (state.allBookNotesSortOrder == AllBookNotesSortOrder.NEWEST) "✓ " else "   ") +
                                        stringResource(Res.string.bl_sort_newest_date),
                                )
                            },
                            onClick = {
                                state.allBookNotesSortOrder = AllBookNotesSortOrder.NEWEST
                                state.reloadAllBookNotes()
                                sortMenuExpanded = false
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = (if (state.allBookNotesSortOrder == AllBookNotesSortOrder.OLDEST) "✓ " else "   ") +
                                        stringResource(Res.string.bl_sort_oldest_date),
                                )
                            },
                            onClick = {
                                state.allBookNotesSortOrder = AllBookNotesSortOrder.OLDEST
                                state.reloadAllBookNotes()
                                sortMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }
        HorizontalDivider()

        if (state.allBookNotes.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.bl_no_notes_found), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val notesFeedListState = rememberLazyListState()
            InfiniteScrollEffect(
                listState = notesFeedListState,
                hasMore = state.bookNotesHasMore,
                itemCount = state.allBookNotes.size,
                onLoadMore = { state.loadMoreBookNotes() },
            )
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(state = notesFeedListState, modifier = Modifier.fillMaxSize()) {
                items(state.allBookNotes, key = { it.comment.id }) { item ->
                    val selected = state.selectedBookNote?.comment?.id == item.comment.id
                    val noteInfo = item.comment.parsedBookNoteInfo()
                    val bookImagesDir = remember(item.book.id, item.book.type) {
                        File(state.repository.imagesRootDir, item.book.postDir)
                    }
                    val attachedFile = remember(item.comment.id, noteInfo?.filename, bookImagesDir) {
                        noteInfo?.filename?.takeIf { it.isNotBlank() }?.let { fn ->
                            BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, item.book.type, item.book.id, fn)
                                .takeIf { it.exists() && it.isFile }
                        }
                    }
                    val renderedMarkdown = remember(item.comment.id, item.comment.text) {
                        normalizeLegacyMarkdownImagePaths(item.comment.text).trim()
                    }
                    var menuExpanded by remember(item.comment.id) { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable {
                                state.selectedBookNote = item
                                state.selectBook(item.book)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "📖 ${item.book.title}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (item.comment.isFavorite) {
                                Text("★", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                            }
                            Box {
                                Text(
                                    text = "⋮",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { menuExpanded = true }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.bl_edit)) },
                                        onClick = {
                                            menuExpanded = false
                                            editingItem = item
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    if (item.comment.isFavorite) Res.string.bl_unfavorite else Res.string.bl_favorite,
                                                ),
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            state.repository.toggleCommentFavorite(item.comment.id, !item.comment.isFavorite)
                                            state.reloadAllBookNotes()
                                            state.reloadBooksIfSortedByUpdated()
                                            if (state.selectedBook?.id == item.book.id) {
                                                state.selectBook(item.book)
                                            }
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.bl_card)) },
                                        onClick = {
                                            menuExpanded = false
                                            cardItem = item
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.bl_delete), color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpanded = false
                                            pendingDeleteItem = item
                                        },
                                    )
                                }
                            }
                        }
                        if (renderedMarkdown.isNotBlank()) {
                            HyphenViewer(
                                markdown = renderedMarkdown,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    lineHeight = state.viewerLineHeight,
                                    fontFamily = state.viewerComposeFontFamily,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                styleConfig = bookLineViewerStyleConfig(),
                                imageConfig = HyphenImageConfig(
                                    baseDir = bookImagesDir,
                                    onImageClick = { url ->
                                        val resolved = BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, item.book.type, item.book.id, url)
                                        if (resolved.exists()) {
                                            lightboxTarget = Triple(bookImagesDir, resolved, item.book.title)
                                        }
                                    },
                                ),
                                linkConfig = HyphenLinkConfig(
                                    onFollowLink = { url ->
                                        if (url.startsWith("book:")) {
                                            state.openBookBySyncId(url.removePrefix("book:").trim())
                                        }
                                    },
                                ),
                                onLinkClick = { url ->
                                    if (url.startsWith("book:")) {
                                        state.openBookBySyncId(url.removePrefix("book:").trim())
                                    }
                                },
                                onClick = {
                                    state.selectedBookNote = item
                                    state.selectBook(item.book)
                                },
                            )
                        }
                        if (attachedFile != null) {
                            AsyncImage(
                                model = attachedFile,
                                contentDescription = attachedFile.name,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        lightboxTarget = Triple(bookImagesDir, attachedFile, item.book.title)
                                    },
                            )
                        }
                        val meta = buildList {
                            add(dateFmt.format(Date(item.comment.createdTime)))
                            if ((noteInfo?.page ?: 0) > 0) add("p.${noteInfo!!.page}")
                        }.joinToString(" · ")
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                if (state.bookNotesHasMore) {
                    item(key = "all_book_notes_load_more") {
                        LoadMoreFooterItem(
                            isLoading = state.bookNotesLoadingMore,
                            onClick = { state.loadMoreBookNotes() },
                        )
                    }
                }
            }
                ThemedVerticalScrollbar(
                    listState = notesFeedListState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                )
            }
        }
    }

    // Image Lightbox
    lightboxTarget?.let { (imagesDir, imgFile, title) ->
        val entries = remember(imagesDir, title, imgFile, imageRefreshTick) {
            listPostImageEntries(imagesDir, title, fallbackFile = imgFile)
        }
        ImageLightboxWindow(
            entries = entries,
            currentFile = imgFile,
            onSelectFile = { lightboxTarget = Triple(imagesDir, it, title) },
            onClose = { lightboxTarget = null },
            onDeleteFile = { fileToDelete ->
                runCatching { fileToDelete.delete() }
                imageRefreshTick++
                state.reloadAllBookNotes()
            },
        )
    }

    // Resizable Book Note Edit Dialog
    editingItem?.let { target ->
        val targetNote = target.comment
        val targetBook = target.book
        val targetInfo = remember(targetNote.id) { targetNote.parsedBookNoteInfo() }
        val bookImagesDir = remember(targetBook.id, targetBook.type) {
            File(state.repository.imagesRootDir, targetBook.postDir).also { if (!it.exists()) it.mkdirs() }
        }
        val bookImageConfig = remember(bookImagesDir) {
            HyphenImageConfig(
                baseDir = bookImagesDir,
                targetProvider = { HyphenImageTarget(directory = bookImagesDir, urlPrefix = "./") },
            )
        }
        val bookLinkConfig = remember(targetBook.id) {
            HyphenLinkConfig(
                onFollowLink = { url ->
                    if (url.startsWith("book:")) {
                        state.openBookBySyncId(url.removePrefix("book:").trim())
                    }
                },
            )
        }
        val editState = remember(targetNote.id) {
            createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(targetNote.text)) }
        }
        var editPage by remember(targetNote.id) { mutableStateOf(targetInfo?.page?.takeIf { it > 0 }?.toString().orEmpty()) }
        var editFilename by remember(targetNote.id) { mutableStateOf(targetInfo?.filename) }
        var editNewImageFile by remember(targetNote.id) { mutableStateOf<File?>(null) }
        val currentAttachedFile = editNewImageFile ?: editFilename?.let { fn ->
            BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, targetBook.type, targetBook.id, fn).takeIf { it.exists() }
        }
        val editScroll = rememberScrollState()

        ResizableBookLifeDialogWindow(
            title = stringResource(Res.string.bl_edit_book_note_title),
            prefKeyPrefix = "booklife_note_edit",
            defaultWidth = 680.dp,
            defaultHeight = 540.dp,
            onCloseRequest = { editingItem = null },
            actions = {
                TextButton(onClick = { editingItem = null }) { Text(stringResource(Res.string.bl_cancel)) }
                Button(
                    onClick = {
                        val finalFilename = editNewImageFile?.let {
                            state.repository.copyImageToPostDir(targetBook.type, targetBook.id, it)
                        } ?: editFilename
                        state.repository.updateBookNote(
                            commentId = targetNote.id,
                            text = editState.toMarkdownClean().trim(),
                            page = editPage.toIntOrNull() ?: 0,
                            filename = finalFilename,
                        )
                        state.reloadAllBookNotes()
                        state.reloadBooksIfSortedByUpdated()
                        if (state.selectedBook?.id == targetBook.id) {
                            state.selectBook(targetBook)
                        }
                        editingItem = null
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
                NoteAttachmentPreview(attachedFile = currentAttachedFile)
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

    // Text Style Card Dialog
    cardItem?.let { target ->
        val bookInfo = remember(target.book.id, target.book.info) { target.book.parsedBookInfo() }
        val footer = listOfNotNull(
            target.book.title.takeIf { it.isNotBlank() },
            bookInfo?.bookItem?.author?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        val bookImagesDir = remember(target.book.id, target.book.type) {
            File(state.repository.imagesRootDir, target.book.postDir)
        }
        val noteInfo = target.comment.parsedBookNoteInfo()
        val attachedImg = remember(target.comment.id, bookImagesDir) {
            noteInfo?.filename?.takeIf { it.isNotBlank() }?.let { fn ->
                BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, target.book.type, target.book.id, fn)
                    .takeIf { it.exists() && it.isFile }
            }
        }
        TextStyleCardDialog(
            initialQuote = target.comment.text,
            initialFooter = footer,
            book = target.book,
            imagesRootDir = state.repository.imagesRootDir,
            page = noteInfo?.page ?: 0,
            attachedImageFile = attachedImg,
            imagesBaseDir = bookImagesDir,
            lineHeight = state.viewerLineHeight,
            fontFamily = state.viewerComposeFontFamily,
            onDismiss = { cardItem = null },
        )
    }

    // Delete Confirm Dialog
    pendingDeleteItem?.let { target ->
        DeleteConfirmDialog(
            title = stringResource(Res.string.bl_delete_book_note_title),
            message = stringResource(Res.string.bl_delete_book_note_msg),
            onConfirm = {
                pendingDeleteItem = null
                state.repository.deleteComment(target.comment.id)
                state.reloadAllBookNotes()
                state.reloadBooksIfSortedByUpdated()
                if (state.selectedBook?.id == target.book.id) {
                    state.selectBook(target.book)
                }
            },
            onDismiss = { pendingDeleteItem = null },
        )
    }
}
