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
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_add
import writer.shared.generated.resources.bl_add_category_title
import writer.shared.generated.resources.bl_add_short
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_categories_title
import writer.shared.generated.resources.bl_category_books_header
import writer.shared.generated.resources.bl_category_name_hint
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_category_msg
import writer.shared.generated.resources.bl_delete_category_title
import writer.shared.generated.resources.bl_no_books_in_category
import writer.shared.generated.resources.bl_no_categories
import writer.shared.generated.resources.bl_select_category_msg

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
                Text(stringResource(Res.string.bl_categories_title, categories.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { showAddDialog = true }) { Text(stringResource(Res.string.bl_add_short), style = MaterialTheme.typography.labelSmall) }
            }
            HorizontalDivider()

            if (categories.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.bl_no_categories), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                text = stringResource(Res.string.bl_delete),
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
                    Text(stringResource(Res.string.bl_select_category_msg), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text(stringResource(Res.string.bl_category_books_header, cat.name, booksInCategory.size), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                HorizontalDivider()
                if (booksInCategory.isEmpty()) {
                    Text(stringResource(Res.string.bl_no_books_in_category), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            title = { Text(stringResource(Res.string.bl_add_category_title)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(stringResource(Res.string.bl_category_name_hint)) },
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
                ) { Text(stringResource(Res.string.bl_add)) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(stringResource(Res.string.bl_cancel)) } },
        )
    }

    pendingDeleteCategory?.let { target ->
        DeleteConfirmDialog(
            title = stringResource(Res.string.bl_delete_category_title),
            message = stringResource(Res.string.bl_delete_category_msg, target.name),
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
