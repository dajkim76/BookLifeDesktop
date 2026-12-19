package com.mdiwebma.booklife.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_all_count
import writer.shared.generated.resources.bl_favorite_star
import writer.shared.generated.resources.bl_no_notes_found
import writer.shared.generated.resources.bl_search_all_notes_hint

@Composable
fun BookNotesFeedPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val dateFmt = remember { SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = state.bookNotesSearchQuery,
                onValueChange = {
                    state.bookNotesSearchQuery = it
                    state.reloadAllBookNotes()
                },
                placeholder = { Text(stringResource(Res.string.bl_search_all_notes_hint), style = MaterialTheme.typography.bodySmall) },
                trailingIcon = {
                    SearchClearTrailingIcon(
                        query = state.bookNotesSearchQuery,
                        onClear = {
                            state.bookNotesSearchQuery = ""
                            state.reloadAllBookNotes()
                        },
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !state.bookNotesFavoriteOnly,
                    onClick = {
                        state.bookNotesFavoriteOnly = false
                        state.reloadAllBookNotes()
                    },
                    label = { Text(stringResource(Res.string.bl_all_count, state.allBookNotes.size), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = state.bookNotesFavoriteOnly,
                    onClick = {
                        state.bookNotesFavoriteOnly = true
                        state.reloadAllBookNotes()
                    },
                    label = { Text(stringResource(Res.string.bl_favorite_star), style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        HorizontalDivider()

        if (state.allBookNotes.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.bl_no_notes_found), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                        }
                        if (renderedMarkdown.isNotBlank()) {
                            HyphenViewer(
                                markdown = renderedMarkdown,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                styleConfig = bookLineViewerStyleConfig(),
                                imageConfig = HyphenImageConfig(baseDir = bookImagesDir),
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
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        }
                        val meta = buildList {
                            if ((noteInfo?.page ?: 0) > 0) add("p.${noteInfo!!.page}")
                            add(dateFmt.format(Date(item.comment.createdTime)))
                        }.joinToString(" · ")
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}
