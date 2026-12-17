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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate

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

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val entries = remember(query, state.books, state.writings, state.diaries, state.allBookNotes) {
        val q = query.trim()
        val list = mutableListOf<PaletteEntry>()

        // Quick commands
        val commands = listOf(
            PaletteEntry("cmd_new_writing", "⚡ 명령", "새 글 쓰기", "Cmd+N") { state.createNewWriting() },
            PaletteEntry("cmd_new_book", "⚡ 명령", "새 책 추가", "Cmd+Shift+B") { state.showAddBookDialog = true },
            PaletteEntry("cmd_new_diary", "⚡ 명령", "오늘 일기 쓰기", "일기") { state.createNewDiary(LocalDate.now()) },
            PaletteEntry("cmd_sync", "⚡ 명령", "Google Drive 지금 동기화", "Cmd+R") { onSyncNow() },
            PaletteEntry("cmd_ext", "⚡ 명령", "외부 마크다운 편집기 열기", "Cmd+Shift+E") { onOpenExternalEditor() },
            PaletteEntry("cmd_focus", "⚡ 명령", "집중 모드 토글", "Cmd+\\") { state.toggleFocusMode() },
            PaletteEntry("cmd_split", "⚡ 명령", "분할 보기 토글", "Cmd+Shift+\\") { state.toggleSplitView() },
            PaletteEntry("cmd_settings", "⚡ 명령", "환경설정 열기", "Cmd+,") { state.showSettingsDialog = true },
        )
        list += if (q.isEmpty()) commands else commands.filter { it.title.contains(q, ignoreCase = true) }

        // Books
        val matchedBooks = if (q.isEmpty()) state.books.take(5) else state.repository.listBooks(searchQuery = q).take(8)
        matchedBooks.forEach { book ->
            list += PaletteEntry(
                id = "book_${book.id}",
                badge = "📚 책",
                title = book.title.ifBlank { "(제목 없음)" },
                subtitle = book.parsedBookInfo()?.bookItem?.author.orEmpty(),
            ) {
                state.activeSection = NavSection.BOOKSHELF
                state.selectBook(book)
            }
        }

        // Writings
        val matchedWritings = if (q.isEmpty()) state.writings.take(5) else state.repository.listWritings(searchQuery = q).take(8)
        matchedWritings.forEach { w ->
            list += PaletteEntry(
                id = "writing_${w.id}",
                badge = "✍️ 글",
                title = w.title.ifBlank { "제목 없음" },
                subtitle = w.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60).orEmpty(),
            ) {
                state.activeSection = NavSection.WRITING
                state.selectedWriting = w
            }
        }

        // Diaries
        val matchedDiaries = if (q.isEmpty()) state.diaries.take(4) else state.repository.listDiaries(searchQuery = q).take(6)
        matchedDiaries.forEach { d ->
            list += PaletteEntry(
                id = "diary_${d.id}",
                badge = "📓 일기",
                title = d.title.ifBlank { d.text.take(40).ifBlank { "(일기)" } },
                subtitle = d.text.take(60),
            ) {
                state.activeSection = NavSection.DIARY
                state.selectDiary(d)
            }
        }

        // Book notes (only when searching)
        if (q.isNotEmpty()) {
            state.repository.listAllBookNotes(searchQuery = q, limit = 6).forEach { note ->
                list += PaletteEntry(
                    id = "note_${note.comment.id}",
                    badge = "📝 노트",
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
                placeholder = { Text("책 · 글 · 일기 · 노트 검색 또는 명령 실행 (Cmd+K)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (entries.isEmpty()) {
                    item {
                        Text(
                            "검색 결과가 없습니다.",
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
            TextButton(onClick = onDismiss) { Text("닫기 (Esc)") }
        },
    )
}
