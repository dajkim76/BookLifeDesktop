package com.mdiwebma.booklife.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_close_esc
import writer.shared.generated.resources.bl_cmd_badge
import writer.shared.generated.resources.bl_cmd_external_editor
import writer.shared.generated.resources.bl_cmd_focus
import writer.shared.generated.resources.bl_cmd_new_book
import writer.shared.generated.resources.bl_cmd_new_writing
import writer.shared.generated.resources.bl_cmd_settings
import writer.shared.generated.resources.bl_cmd_sync_now
import writer.shared.generated.resources.bl_cmd_today_diary
import writer.shared.generated.resources.bl_empty_content
import writer.shared.generated.resources.bl_layer_books
import writer.shared.generated.resources.bl_layer_diary
import writer.shared.generated.resources.bl_nav_book_notes
import writer.shared.generated.resources.bl_nav_diary
import writer.shared.generated.resources.bl_nav_writing
import writer.shared.generated.resources.bl_no_search_results
import writer.shared.generated.resources.bl_palette_hint
import writer.shared.generated.resources.bl_untitled

private data class PaletteEntry(
    val id: String,
    val badge: String,
    val title: String,
    val subtitle: String,
    val onSelect: () -> Unit,
)

@Composable
fun CommandPaletteDialog(
    state: BookLifeAppState,
    onSyncNow: () -> Unit,
    onOpenExternalEditor: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val maxListHeight = 380.dp
    var maxListHeightPx by remember { mutableStateOf(0) }
    val minListHeight = with(density) { maxListHeightPx.toDp() }.coerceAtMost(maxListHeight)

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val cmdBadge = stringResource(Res.string.bl_cmd_badge)
    val cmdNewWriting = stringResource(Res.string.bl_cmd_new_writing)
    val cmdNewBook = stringResource(Res.string.bl_cmd_new_book)
    val cmdTodayDiary = stringResource(Res.string.bl_cmd_today_diary)
    val diarySubtitle = stringResource(Res.string.bl_nav_diary)
    val cmdSyncNow = stringResource(Res.string.bl_cmd_sync_now)
    val cmdExtEditor = stringResource(Res.string.bl_cmd_external_editor)
    val cmdFocus = stringResource(Res.string.bl_cmd_focus)
    val cmdSettings = stringResource(Res.string.bl_cmd_settings)
    val bookBadge = stringResource(Res.string.bl_layer_books)
    val writingBadge = "✍️ ${stringResource(Res.string.bl_nav_writing)}"
    val diaryBadge = stringResource(Res.string.bl_layer_diary)
    val noteBadge = "📝 ${stringResource(Res.string.bl_nav_book_notes)}"
    val untitledLabel = stringResource(Res.string.bl_untitled)
    val emptyLabel = stringResource(Res.string.bl_empty_content)

    val entries = remember(query, state.books, state.writings, state.diaries, state.allBookNotes, cmdBadge) {
        val q = query.trim()
        val list = mutableListOf<PaletteEntry>()

        // Quick commands
        val commands = listOf(
            PaletteEntry("cmd_new_writing", cmdBadge, cmdNewWriting, "Cmd+N") { state.createNewWriting() },
            PaletteEntry("cmd_new_book", cmdBadge, cmdNewBook, "Cmd+Shift+B") { state.showAddBookDialog = true },
            PaletteEntry("cmd_new_diary", cmdBadge, cmdTodayDiary, diarySubtitle) { state.openOrCreateDiary(LocalDate.now()) },
            PaletteEntry("cmd_sync", cmdBadge, cmdSyncNow, "Cmd+R") { onSyncNow() },
            PaletteEntry("cmd_ext", cmdBadge, cmdExtEditor, "Cmd+Shift+E") { onOpenExternalEditor() },
            PaletteEntry("cmd_focus", cmdBadge, cmdFocus, "Cmd+\\") { state.toggleFocusMode() },
            PaletteEntry("cmd_settings", cmdBadge, cmdSettings, "Cmd+,") { state.showSettingsDialog = true },
        )
        list += if (q.isEmpty()) commands else commands.filter { it.title.contains(q, ignoreCase = true) }

        // Books
        val matchedBooks = if (q.isEmpty()) state.books.take(5) else state.repository.listBooks(searchQuery = q).take(8)
        matchedBooks.forEach { book ->
            list += PaletteEntry(
                id = "book_${book.id}",
                badge = bookBadge,
                title = book.title.ifBlank { untitledLabel },
                subtitle = book.parsedBookInfo()?.bookItem?.author.orEmpty(),
            ) {
                state.requestLeaveIfDirty {
                    state.activeSection = NavSection.BOOKSHELF
                    state.selectBook(book, force = true)
                }
            }
        }

        // Writings
        val matchedWritings = if (q.isEmpty()) state.writings.take(5) else state.repository.listWritings(searchQuery = q).take(8)
        matchedWritings.forEach { w ->
            list += PaletteEntry(
                id = "writing_${w.id}",
                badge = writingBadge,
                title = w.title.ifBlank { untitledLabel },
                subtitle = w.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60).orEmpty(),
            ) {
                state.requestLeaveIfDirty {
                    state.activeSection = NavSection.WRITING
                    state.selectWriting(w, force = true)
                }
            }
        }

        // Diaries
        val matchedDiaries = if (q.isEmpty()) state.diaries.take(4) else state.repository.listDiaries(searchQuery = q).take(6)
        matchedDiaries.forEach { d ->
            list += PaletteEntry(
                id = "diary_${d.id}",
                badge = diaryBadge,
                title = d.title.ifBlank { d.text.take(40).ifBlank { emptyLabel } },
                subtitle = d.text.take(60),
            ) {
                state.requestLeaveIfDirty {
                    state.activeSection = NavSection.DIARY
                    state.selectDiary(d, force = true)
                }
            }
        }

        // Book notes (only when searching)
        if (q.isNotEmpty()) {
            state.repository.listAllBookNotes(searchQuery = q, limit = 6).forEach { note ->
                list += PaletteEntry(
                    id = "note_${note.comment.id}",
                    badge = noteBadge,
                    title = note.comment.text.take(60),
                    subtitle = note.book.title,
                ) {
                    state.activeSection = NavSection.BOOK_NOTES
                    state.selectedBookNote = note
                    state.selectBook(note.book)
                }
            }
        }

        list
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(Res.string.bl_palette_hint)) },
                trailingIcon = {
                    SearchClearTrailingIcon(
                        query = query,
                        onClear = { query = "" },
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (size.height > maxListHeightPx) maxListHeightPx = size.height
                    }
                    .heightIn(min = minListHeight, max = maxListHeight),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (entries.isEmpty()) {
                    item {
                        Text(
                            stringResource(Res.string.bl_no_search_results),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    items(entries, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    entry.onSelect()
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = entry.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (entry.subtitle.isNotBlank()) {
                                    Text(
                                        text = entry.subtitle,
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_close_esc)) }
        },
    )
}
