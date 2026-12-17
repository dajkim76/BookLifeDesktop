package com.mdiwebma.booklife.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mdiwebma.booklife.data.SettingRecord

@Composable
fun CategoryManagerPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    var categories by remember(state.books) { mutableStateOf(state.repository.listCategories()) }
    var selectedCategory by remember(categories) { mutableStateOf(categories.firstOrNull()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDeleteCategory by remember { mutableStateOf<SettingRecord?>(null) }

    val booksInCategory = remember(selectedCategory, state.books) {
        val cat = selectedCategory ?: return@remember emptyList()
        state.repository.listBooksByCategory(cat.value)
    }

    Row(modifier = modifier.fillMaxSize()) {
        // Left: Category List
        Column(modifier = Modifier.width(280.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("🏷 카테고리 (${categories.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { showAddDialog = true }) { Text("+ 추가", style = MaterialTheme.typography.labelSmall) }
            }
            HorizontalDivider()

            if (categories.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    Text("등록된 카테고리가 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(categories, key = { it.id }) { cat ->
                        val selected = selectedCategory?.id == cat.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "삭제",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable {
                                    pendingDeleteCategory = cat
                                },
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }

        VerticalDivider()

        // Right: Books in Selected Category
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val cat = selectedCategory
            if (cat == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("카테고리를 선택해 주세요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text("${cat.name} (${booksInCategory.size}권)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                HorizontalDivider()
                if (booksInCategory.isEmpty()) {
                    Text("이 카테고리에 속한 책이 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(booksInCategory, key = { it.id }) { book ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        state.activeSection = NavSection.BOOKSHELF
                                        state.selectBook(book)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                BookCoverThumbnail(
                                    book = book,
                                    imagesRootDir = state.repository.imagesRootDir,
                                    width = 40.dp,
                                    height = 56.dp,
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(book.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    val author = book.parsedBookInfo()?.bookItem?.author.orEmpty()
                                    if (author.isNotBlank()) {
                                        Text(author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("새 카테고리 추가") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("카테고리 이름") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val created = state.repository.createCategory(name)
                        categories = state.repository.listCategories()
                        selectedCategory = created
                        showAddDialog = false
                    },
                ) { Text("추가") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("취소") } },
        )
    }

    pendingDeleteCategory?.let { target ->
        DeleteConfirmDialog(
            title = "카테고리 삭제",
            message = "'${target.name}' 카테고리를 삭제하시겠습니까?",
            onConfirm = {
                pendingDeleteCategory = null
                state.repository.deleteSetting(target.id)
                categories = state.repository.listCategories()
                if (selectedCategory?.id == target.id) selectedCategory = categories.firstOrNull()
            },
            onDismiss = { pendingDeleteCategory = null },
        )
    }
}
