package com.mdiwebma.booklife.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.GalleryImageItem

@Composable
fun ImageGalleryPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    var filterType by remember { mutableStateOf<Int?>(null) }
    val items = remember(filterType, state.books, state.writings, state.diaries) {
        state.repository.listAllPostImages(filterType)
    }
    var lightboxItem by remember { mutableStateOf<GalleryImageItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("🖼 이미지 모아보기 (${items.size})", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text("전체") })
            FilterChip(selected = filterType == BookLifeConst.TYPE_BOOK, onClick = { filterType = BookLifeConst.TYPE_BOOK }, label = { Text("책") })
            FilterChip(selected = filterType == BookLifeConst.TYPE_DIARY, onClick = { filterType = BookLifeConst.TYPE_DIARY }, label = { Text("일기") })
            FilterChip(selected = filterType == BookLifeConst.TYPE_WRITING, onClick = { filterType = BookLifeConst.TYPE_WRITING }, label = { Text("글쓰기") })
        }
        HorizontalDivider()

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("저장된 이미지가 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.file.absolutePath }) { item ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.clickable { lightboxItem = item },
                    ) {
                        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AsyncImage(
                                model = item.file,
                                contentDescription = item.post.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                            Text(
                                text = item.post.title.ifBlank { item.file.name },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    lightboxItem?.let { current ->
        AlertDialog(
            onDismissRequest = { lightboxItem = null },
            title = { Text(current.post.title.ifBlank { current.file.name }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(
                        model = current.file,
                        contentDescription = current.file.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Text(current.file.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (current.post.type) {
                            BookLifeConst.TYPE_BOOK -> {
                                state.activeSection = NavSection.BOOKSHELF
                                state.selectBook(current.post)
                            }
                            BookLifeConst.TYPE_DIARY -> {
                                state.activeSection = NavSection.DIARY
                                state.selectDiary(current.post)
                            }
                            BookLifeConst.TYPE_WRITING -> {
                                state.activeSection = NavSection.WRITING
                                state.selectWriting(current.post)
                            }
                        }
                        lightboxItem = null
                    },
                ) { Text("원본으로 이동") }
            },
            dismissButton = { TextButton(onClick = { lightboxItem = null }) { Text("닫기") } },
        )
    }
}
