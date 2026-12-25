package com.mdiwebma.booklife.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.GalleryImageItem
import java.io.File
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_all
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_image_msg
import writer.shared.generated.resources.bl_delete_image_title
import writer.shared.generated.resources.bl_filter_books
import writer.shared.generated.resources.bl_filter_diaries
import writer.shared.generated.resources.bl_filter_writings
import writer.shared.generated.resources.bl_gallery_title
import writer.shared.generated.resources.bl_go_to_source
import writer.shared.generated.resources.bl_no_images
import writer.shared.generated.resources.ic_delete_24dp

private val LIGHTBOX_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif", "heif", "heic")

data class LightboxImageEntry(
    val file: File,
    val title: String = file.name,
)

fun listPostImageEntries(imagesDir: File, postTitle: String, fallbackFile: File? = null): List<LightboxImageEntry> {
    val label = postTitle.ifBlank { "" }
    val fromDir = if (imagesDir.exists() && imagesDir.isDirectory) {
        imagesDir.listFiles { f -> f.isFile && f.extension.lowercase() in LIGHTBOX_IMAGE_EXTENSIONS }
            ?.sortedByDescending { it.lastModified() }
            ?.map { LightboxImageEntry(file = it, title = label.ifBlank { it.name }) }
            .orEmpty()
    } else {
        emptyList()
    }
    if (fallbackFile != null && fallbackFile.exists() && fromDir.none { it.file.absolutePath == fallbackFile.absolutePath }) {
        return listOf(LightboxImageEntry(file = fallbackFile, title = label.ifBlank { fallbackFile.name })) + fromDir
    }
    return fromDir
}

@Composable
fun ImageLightboxWindow(
    entries: List<LightboxImageEntry>,
    currentFile: File,
    onSelectFile: (File) -> Unit,
    onClose: () -> Unit,
    onDeleteFile: ((File) -> Unit)? = null,
    extraActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val effectiveEntries = remember(entries, currentFile) {
        if (entries.any { it.file.absolutePath == currentFile.absolutePath }) {
            entries
        } else if (currentFile.exists()) {
            listOf(LightboxImageEntry(file = currentFile)) + entries
        } else {
            entries
        }
    }
    if (effectiveEntries.isEmpty()) {
        onClose()
        return
    }
    val currentIndex = effectiveEntries.indexOfFirst { it.file.absolutePath == currentFile.absolutePath }
        .let { if (it >= 0) it else 0 }
    val current = effectiveEntries[currentIndex]
    val hasPrev = currentIndex > 0
    val hasNext = currentIndex < effectiveEntries.lastIndex
    val focusRequester = remember { FocusRequester() }
    var showDeleteConfirm by remember(current.file.absolutePath) { mutableStateOf(false) }

    val goPrev = {
        val idx = effectiveEntries.indexOfFirst { it.file.absolutePath == current.file.absolutePath }
        if (idx > 0) onSelectFile(effectiveEntries[idx - 1].file)
    }
    val goNext = {
        val idx = effectiveEntries.indexOfFirst { it.file.absolutePath == current.file.absolutePath }
        if (idx in 0 until effectiveEntries.lastIndex) onSelectFile(effectiveEntries[idx + 1].file)
    }

    val baseTitle = current.title.ifBlank { current.file.name }
    val windowTitle = if (effectiveEntries.size > 1) {
        "$baseTitle (${currentIndex + 1} / ${effectiveEntries.size})"
    } else {
        baseTitle
    }

    ResizableBookLifeDialogWindow(
        title = windowTitle,
        prefKeyPrefix = "gallery_image_viewer",
        defaultWidth = 820.dp,
        defaultHeight = 680.dp,
        minWidth = 480.dp,
        minHeight = 380.dp,
        onPreviewKeyEvent = { event ->
            if (showDeleteConfirm) {
                false
            } else if (event.type == KeyEventType.KeyDown) {
                when (event.key) {
                    Key.Spacebar, Key.DirectionRight -> {
                        goNext()
                        true
                    }
                    Key.DirectionLeft -> {
                        goPrev()
                        true
                    }
                    Key.Escape -> {
                        onClose()
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        },
        onCloseRequest = onClose,
        actions = {
            Text(
                text = current.file.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) {
                Text(stringResource(Res.string.bl_close))
            }
            extraActions?.invoke(this)
        },
    ) {
        val thumbListState = rememberLazyListState()
        val platformContext = LocalPlatformContext.current
        val imageLoader = remember(platformContext) { SingletonImageLoader.get(platformContext) }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
        LaunchedEffect(currentIndex, effectiveEntries) {
            if (currentIndex in effectiveEntries.indices) {
                val isVisible = thumbListState.layoutInfo.visibleItemsInfo.any { it.index == currentIndex }
                if (!isVisible) {
                    thumbListState.scrollToItem(currentIndex)
                }
            }
            // 이전/다음 이미지를 미리 디코딩해 전환 지연을 줄인다.
            listOf(currentIndex - 1, currentIndex + 1)
                .filter { it in effectiveEntries.indices }
                .forEach { idx ->
                    val req = ImageRequest.Builder(platformContext)
                        .data(effectiveEntries[idx].file)
                        .size(1600)
                        .build()
                    imageLoader.enqueue(req)
                }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val mainRequest = remember(current.file, platformContext) {
                    ImageRequest.Builder(platformContext)
                        .data(current.file)
                        .size(1600)
                        .build()
                }
                AsyncImage(
                    model = mainRequest,
                    contentDescription = current.file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp)),
                )
                if (onDeleteFile != null) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.5f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 8.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { showDeleteConfirm = true },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_delete_24dp),
                                contentDescription = stringResource(Res.string.bl_delete),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (hasPrev) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 8.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = goPrev),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("‹", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (hasNext) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = goNext),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("›", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (effectiveEntries.size > 1) {
                LazyRow(
                    state = thumbListState,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(effectiveEntries, key = { _, item -> item.file.absolutePath }) { idx, item ->
                        val isSelected = idx == currentIndex
                        val thumbRequest = remember(item.file, platformContext) {
                            ImageRequest.Builder(platformContext)
                                .data(item.file)
                                .size(128)
                                .build()
                        }
                        AsyncImage(
                            model = thumbRequest,
                            contentDescription = item.file.name,
                            contentScale = ContentScale.Crop,
                            alpha = if (isSelected) 1f else 0.6f,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .clickable { onSelectFile(item.file) },
                        )
                    }
                }
            }
        }

        if (showDeleteConfirm && onDeleteFile != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text(stringResource(Res.string.bl_delete_image_title)) },
                text = { Text(stringResource(Res.string.bl_delete_image_msg, current.file.name)) },
                confirmButton = {
                    Button(
                        onClick = {
                            val fileToDelete = current.file
                            val nextFile = when {
                                currentIndex + 1 < effectiveEntries.size -> effectiveEntries[currentIndex + 1].file
                                currentIndex - 1 >= 0 -> effectiveEntries[currentIndex - 1].file
                                else -> null
                            }
                            showDeleteConfirm = false
                            onDeleteFile(fileToDelete)
                            if (nextFile != null) {
                                onSelectFile(nextFile)
                            } else {
                                onClose()
                            }
                        },
                    ) { Text(stringResource(Res.string.bl_delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text(stringResource(Res.string.bl_cancel))
                    }
                },
            )
        }
    }
}

@Composable
fun ImageGalleryPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val filterType = state.imageGalleryFilterType
    val coroutineScope = rememberCoroutineScope()
    val setFilter: (Int?) -> Unit = { newFilter ->
        if (state.imageGalleryFilterType != newFilter) {
            state.updateImageGalleryFilterType(newFilter)
            coroutineScope.launch {
                state.imageGalleryGridState.scrollToItem(0)
            }
        }
    }
    var imageRefreshTick by remember { mutableStateOf(0) }
    val items = remember(filterType, state.books, state.writings, state.diaries, imageRefreshTick) {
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
            Text(stringResource(Res.string.bl_gallery_title, items.size), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            FilterChip(selected = filterType == null, onClick = { setFilter(null) }, label = { Text(stringResource(Res.string.bl_all)) })
            FilterChip(selected = filterType == BookLifeConst.TYPE_BOOK, onClick = { setFilter(BookLifeConst.TYPE_BOOK) }, label = { Text(stringResource(Res.string.bl_filter_books)) })
            FilterChip(selected = filterType == BookLifeConst.TYPE_DIARY, onClick = { setFilter(BookLifeConst.TYPE_DIARY) }, label = { Text(stringResource(Res.string.bl_filter_diaries)) })
            FilterChip(selected = filterType == BookLifeConst.TYPE_WRITING, onClick = { setFilter(BookLifeConst.TYPE_WRITING) }, label = { Text(stringResource(Res.string.bl_filter_writings)) })
        }
        HorizontalDivider()

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.bl_no_images), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyVerticalGrid(
                    state = state.imageGalleryGridState,
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    modifier = Modifier.fillMaxSize(),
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
                                    text = item.post.title.ifBlank { diaryLocalDate(item.post).format(DIARY_FULL_FMT) },
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                ThemedVerticalScrollbar(
                    gridState = state.imageGalleryGridState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                )
            }
        }
    }

    lightboxItem?.let { current ->
        val entries = remember(items) {
            items.map { LightboxImageEntry(file = it.file, title = it.post.title.ifBlank { diaryLocalDate(it.post).format(DIARY_FULL_FMT) }) }
        }
        ImageLightboxWindow(
            entries = entries,
            currentFile = current.file,
            onSelectFile = { selectedFile ->
                lightboxItem = items.firstOrNull { it.file.absolutePath == selectedFile.absolutePath }
            },
            onClose = { lightboxItem = null },
            onDeleteFile = { fileToDelete ->
                runCatching { fileToDelete.delete() }
                imageRefreshTick++
            },
            extraActions = {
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
                ) { Text(stringResource(Res.string.bl_go_to_source)) }
            },
        )
    }
}
