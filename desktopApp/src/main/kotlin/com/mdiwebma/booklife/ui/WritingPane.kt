package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.HyphenViewer
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.PlatformVerticalScrollbar
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import com.mdiwebma.writer.editor.toMarkdownClean
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_attachments_count
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_chars_no_spaces
import writer.shared.generated.resources.bl_chars_with_spaces
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_writing_msg
import writer.shared.generated.resources.bl_delete_writing_note_msg
import writer.shared.generated.resources.bl_delete_writing_note_title
import writer.shared.generated.resources.bl_delete_writing_title
import writer.shared.generated.resources.bl_doc_stats
import writer.shared.generated.resources.bl_edit
import writer.shared.generated.resources.bl_edit_writing_note_title
import writer.shared.generated.resources.bl_new_writing_note_title
import writer.shared.generated.resources.bl_scroll_to_body
import writer.shared.generated.resources.bl_scroll_to_notes
import writer.shared.generated.resources.bl_write_note
import writer.shared.generated.resources.bl_insert_book_link_title
import writer.shared.generated.resources.bl_inspector_title
import writer.shared.generated.resources.bl_link_book
import writer.shared.generated.resources.bl_linked_books_count
import writer.shared.generated.resources.bl_new_writing
import writer.shared.generated.resources.bl_new_writing_short
import writer.shared.generated.resources.bl_no_attachments
import writer.shared.generated.resources.bl_no_folder_item
import writer.shared.generated.resources.bl_no_headings
import writer.shared.generated.resources.bl_no_linked_books
import writer.shared.generated.resources.bl_no_writing_notes
import writer.shared.generated.resources.bl_no_writings
import writer.shared.generated.resources.bl_outline_count
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_save_note
import writer.shared.generated.resources.bl_search_writings_hint
import writer.shared.generated.resources.bl_select_folder_title
import writer.shared.generated.resources.bl_tab_writing_body
import writer.shared.generated.resources.bl_tab_writing_notes
import writer.shared.generated.resources.bl_uncategorized
import writer.shared.generated.resources.bl_untitled
import writer.shared.generated.resources.bl_word_count
import writer.shared.generated.resources.bl_writing_note_hint
import writer.shared.generated.resources.bl_writing_title_hint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BOOK_LINK_REGEX = Regex("book:([0-9a-zA-Z_]+)")

@Composable
fun WritingListPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val dateFormat = remember { SimpleDateFormat("MM.dd HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompactOutlinedInput(
                value = state.writingSearchQuery,
                onValueChange = {
                    state.writingSearchQuery = it
                    state.reloadWritings()
                },
                placeholder = stringResource(Res.string.bl_search_writings_hint),
                showClearButton = true,
                modifier = Modifier.weight(1f),
            )
            PostSortIconButton(
                currentOrder = state.writingSortOrder,
                onSelectOrder = {
                    state.writingSortOrder = it
                    state.reloadWritings()
                },
            )
            TextButton(onClick = { state.createNewWriting() }) {
                Text(stringResource(Res.string.bl_new_writing_short), style = MaterialTheme.typography.labelSmall)
            }
        }
        HorizontalDivider()

        if (state.writings.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.bl_no_writings), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.createNewWriting() }) { Text(stringResource(Res.string.bl_new_writing)) }
                }
            }
        } else {
            val listState = remember(state.writingSortOrder, state.selectedFolderFilter) { LazyListState(0, 0) }
            InfiniteScrollEffect(
                listState = listState,
                hasMore = state.writingsHasMore,
                itemCount = state.writings.size,
                onLoadMore = { state.loadMoreWritings() },
            )
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(state.writings, key = { it.id }) { post ->
                    val selected = state.selectedWriting?.id == post.id
                    val postImagesDir = remember(post.id, post.type) {
                        File(state.repository.imagesRootDir, post.postDir)
                    }
                    val previewMarkdown = remember(post.id, post.text) {
                        normalizeLegacyMarkdownImagePaths(post.text).trim()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { state.selectWriting(post) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = post.title.ifBlank { stringResource(Res.string.bl_untitled) },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                lineHeight = 24.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (previewMarkdown.isNotBlank()) {
                            HyphenViewer(
                                markdown = previewMarkdown,
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 10,
                                expandable = false,
                                textStyle = TextStyle(
                                    fontSize = 13.sp,
                                    lineHeight = state.viewerLineHeight,
                                    fontFamily = state.viewerComposeFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                styleConfig = bookLineViewerStyleConfig(),
                                imageConfig = HyphenImageConfig(baseDir = postImagesDir),
                                onClick = { state.selectWriting(post) },
                            )
                        }
                        Text(
                            text = dateFormat.format(Date(post.updatedTime)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                if (state.writingsHasMore) {
                    item(key = "writings_list_load_more") {
                        LoadMoreFooterItem(
                            isLoading = state.writingsLoadingMore,
                            onClick = { state.loadMoreWritings() },
                        )
                    }
                }
            }
                ThemedVerticalScrollbar(
                    listState = listState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                )
            }
        }
    }
}

@Composable
fun WritingEditorPane(
    post: PostRecord,
    state: BookLifeAppState,
    onMarkdownSnapshotChanged: (String) -> Unit,
    jumpHeadingRequest: Pair<Int, Long>? = null,
    modifier: Modifier = Modifier,
) {
    var titleDraft by remember(post.id) { mutableStateOf(post.title) }
    var tagDraft by remember(post.id) { mutableStateOf(post.tag.trim()) }
    val hyphenState = remember(post.id) {
        createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(post.text)) }
    }
    var lastSavedTitle by remember(post.id) { mutableStateOf(post.title) }
    var lastSavedTag by remember(post.id) { mutableStateOf(post.tag.trim()) }
    var lastSavedMarkdown by remember(post.id) { mutableStateOf(hyphenState.toMarkdownClean()) }
    var isRawMode by remember(post.id) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = normalizeLegacyMarkdownImagePaths(post.text))
    var dirtyCounter by remember(post.id) { mutableStateOf(0) }
    var showBookLinkPicker by remember(post.id) { mutableStateOf(false) }
    val bodyScrollState = remember(post.id) { ScrollState(0) }
    var notesSectionY by remember(post.id) { mutableStateOf(0) }
    val coroutineScope = rememberCoroutineScope()
    var lightboxImageFile by remember(post.id) { mutableStateOf<File?>(null) }
    var editingNote by remember(post.id) { mutableStateOf<CommentRecord?>(null) }
    var showNewNoteDialog by remember(post.id) { mutableStateOf(false) }
    var showFolderPicker by remember(post.id) { mutableStateOf(false) }
    var showDeleteWritingConfirm by remember(post.id) { mutableStateOf(false) }
    var pendingDeleteNote by remember(post.id) { mutableStateOf<CommentRecord?>(null) }

    val currentFolderTokens = post.folderTokens()
    val folderNameMap = remember(state.folders) { state.folders.associate { it.value to it.name } }
    val currentFolderName = currentFolderTokens
        .mapNotNull { folderNameMap[it] }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(", ")
        ?: stringResource(Res.string.bl_uncategorized)

    val writingComments = state.selectedWritingComments
    val noteDateFmt = remember { SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault()) }

    val postImagesDir = remember(post.id, post.type) {
        File(state.repository.imagesRootDir, post.postDir).also { if (!it.exists()) it.mkdirs() }
    }

    LaunchedEffect(post.id) {
        onMarkdownSnapshotChanged(post.text)
    }

    LaunchedEffect(jumpHeadingRequest) {
        val (headingIndex, _) = jumpHeadingRequest ?: return@LaunchedEffect
        if (isRawMode) {
            val headings = HyphenTextState.extractMarkdownHeadingOutline(rawTextFieldState.text.toString())
            val target = headings.getOrNull(headingIndex) ?: return@LaunchedEffect
            rawTextFieldState.edit {
                selection = TextRange(target.offset.coerceIn(0, length))
            }
        } else {
            val headings = hyphenState.getHeadingOutline()
            val target = headings.getOrNull(headingIndex) ?: return@LaunchedEffect
            hyphenState.scrollToOffset(target.offset)
        }
    }

    val currentMarkdown = remember(post.id, dirtyCounter, isRawMode) {
        if (isRawMode) rawTextFieldState.text.toString() else hyphenState.toMarkdownClean()
    }
    val normalizedTag = BookLifeConst.normalizePostTagDbValue(tagDraft)
    val normalizedLastSavedTag = BookLifeConst.normalizePostTagDbValue(lastSavedTag)
    val isDirty = titleDraft != lastSavedTitle ||
        currentMarkdown != lastSavedMarkdown ||
        normalizedTag != normalizedLastSavedTag

    LaunchedEffect(post.id, currentMarkdown) {
        onMarkdownSnapshotChanged(currentMarkdown)
    }

    val saveNow: () -> Unit = {
        val md = if (isRawMode) rawTextFieldState.text.toString() else hyphenState.toMarkdownClean()
        val tagToSave = BookLifeConst.normalizePostTagDbValue(tagDraft)
        val prevTag = BookLifeConst.normalizePostTagDbValue(lastSavedTag)
        if (md != lastSavedMarkdown || titleDraft != lastSavedTitle || tagToSave != prevTag) {
            onMarkdownSnapshotChanged(md)
            state.saveWriting(post.id, titleDraft, md, tag = tagDraft)
            lastSavedTitle = titleDraft
            lastSavedMarkdown = md
            lastSavedTag = tagToSave.trim()
            tagDraft = tagToSave.trim()
            if (isRawMode) {
                hyphenState.rawInitialMarkdown = md
            }
        }
    }
    val discardNow: () -> Unit = {
        titleDraft = lastSavedTitle
        tagDraft = lastSavedTag
        if (isRawMode) {
            rawTextFieldState.edit { replace(0, length, lastSavedMarkdown) }
            hyphenState.rawInitialMarkdown = lastSavedMarkdown
            hyphenState.currentRawMarkdown = lastSavedMarkdown
        } else {
            hyphenState.setMarkdown(lastSavedMarkdown)
        }
        onMarkdownSnapshotChanged(lastSavedMarkdown)
        dirtyCounter++
    }
    val currentSaveNow by rememberUpdatedState(saveNow)
    val currentDiscardNow by rememberUpdatedState(discardNow)

    LaunchedEffect(post.id, isDirty) {
        state.hasUnsavedPostChanges = isDirty
    }

    DisposableEffect(post.id) {
        state.registerEditorDirtyHandlers(
            onSave = { currentSaveNow() },
            onDiscard = { currentDiscardNow() },
        )
        onDispose {
            state.clearEditorDirtyHandlers()
        }
    }

    val linkConfig = remember(post.id) {
        HyphenLinkConfig(
            onFollowLink = { url ->
                if (url.startsWith("book:")) {
                    state.openBookBySyncId(url.removePrefix("book:").trim())
                }
            },
        )
    }

    val imageConfig = remember(postImagesDir) {
        HyphenImageConfig(
            baseDir = postImagesDir,
            targetProvider = { HyphenImageTarget(directory = postImagesDir, urlPrefix = "./") },
            onImageClick = { url ->
                val resolved = BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, post.type, post.id, url)
                if (resolved.exists()) lightboxImageFile = resolved
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.isMetaPressed || event.isCtrlPressed) &&
                    event.key == Key.S
                ) {
                    state.saveCurrentEditor()
                    true
                } else {
                    false
                }
            },
    ) {
        // Editor Header (Top-right compact actions + Full-width Title)
        val compactActionPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { showFolderPicker = true },
                    contentPadding = compactActionPadding,
                    modifier = Modifier.heightIn(min = 26.dp),
                ) {
                    Text("# $currentFolderName", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = { showBookLinkPicker = true },
                    contentPadding = compactActionPadding,
                    modifier = Modifier.heightIn(min = 26.dp),
                ) {
                    Text(stringResource(Res.string.bl_link_book), style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    enabled = isDirty,
                    onClick = { saveNow() },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 26.dp),
                ) {
                    Text(
                        text = if (isDirty) "${stringResource(Res.string.bl_save)} *" else stringResource(Res.string.bl_save),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                TextButton(
                    onClick = { showDeleteWritingConfirm = true },
                    contentPadding = compactActionPadding,
                    modifier = Modifier.heightIn(min = 26.dp),
                ) {
                    Text(stringResource(Res.string.bl_delete), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = { state.showWritingInspector = !state.showWritingInspector },
                    contentPadding = compactActionPadding,
                    modifier = Modifier.heightIn(min = 26.dp),
                ) {
                    Text(
                        text = "◨",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.showWritingInspector) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            PostTitleInputField(
                value = titleDraft,
                onValueChange = { titleDraft = it },
                placeholder = stringResource(Res.string.bl_writing_title_hint),
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
            )
        }
        HorizontalDivider()

        // Unified action bar: 본문/노트 스크롤 이동 + 정렬 아이콘 + 노트 쓰기 + 태그(우측)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScrollJumpButton(
                label = stringResource(Res.string.bl_scroll_to_body),
                isDown = false,
                onClick = {
                    coroutineScope.launch {
                        bodyScrollState.animateScrollTo(0)
                    }
                },
            )
            ScrollJumpButton(
                label = stringResource(Res.string.bl_scroll_to_notes, writingComments.size),
                isDown = true,
                enabled = writingComments.isNotEmpty(),
                onClick = {
                    coroutineScope.launch {
                        bodyScrollState.animateScrollTo(notesSectionY)
                    }
                },
            )
            NoteDateSortIconButton(
                currentOrder = state.writingNoteSortOrder,
                onSelectOrder = { state.writingNoteSortOrder = it },
            )
            FilterChip(
                selected = false,
                onClick = { showNewNoteDialog = true },
                label = { Text(stringResource(Res.string.bl_write_note), style = MaterialTheme.typography.labelSmall) },
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                PostTagInputField(
                    value = tagDraft,
                    onValueChange = { tagDraft = it },
                    modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth(),
                )
            }
        }
        HorizontalDivider()

        val sortedWritingComments = remember(writingComments, state.writingNoteSortOrder) {
            writingComments.sortedByNoteDateOrder(state.writingNoteSortOrder)
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(bodyScrollState),
            ) {
                // Writing Body Editor Card (same bordered style as note composer)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BookLineMarkdownEditor(
                            state = hyphenState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp),
                            showToolbar = true,
                            isRawMode = isRawMode,
                            rawTextFieldState = rawTextFieldState,
                            onToggleRawMode = {
                                isRawMode = toggleHyphenRawMode(
                                    state = hyphenState,
                                    currentIsRawMode = isRawMode,
                                    rawTextFieldState = rawTextFieldState,
                                    onMarkdownChange = {
                                        dirtyCounter++
                                        onMarkdownSnapshotChanged(hyphenState.toMarkdownClean())
                                    },
                                )
                            },
                            imageConfig = imageConfig,
                            linkConfig = linkConfig,
                            autoHeight = true,
                            minHeight = 150.dp,
                            textSizePreset = state.editorTextSizePreset,
                            lineHeight = state.editorLineHeight,
                            fontFamily = state.editorComposeFontFamily,
                            onMarkdownChange = {
                                dirtyCounter++
                                onMarkdownSnapshotChanged(hyphenState.toMarkdownClean())
                            },
                        )
                    }
                }
                HorizontalDivider()

                // Writing Notes Section (Timeline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { notesSectionY = it.positionInParent().y.toInt() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.bl_tab_writing_notes, writingComments.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (sortedWritingComments.isEmpty()) {
                        Text(
                            stringResource(Res.string.bl_no_writing_notes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        sortedWritingComments.forEach { comment ->
                            key(comment.id) {
                                val attachedFile = remember(comment.id, comment.info, postImagesDir) {
                                    comment.attachedFilename()?.let { fn ->
                                        BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, post.type, post.id, fn)
                                            .takeIf { it.exists() && it.isFile }
                                    }
                                }
                                val renderedMd = remember(comment.id, comment.text) {
                                    normalizeLegacyMarkdownImagePaths(comment.text)
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                noteDateFmt.format(Date(comment.createdTime)),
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
                                                text = stringResource(Res.string.bl_delete),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.clickable {
                                                    pendingDeleteNote = comment
                                                },
                                            )
                                        }

                                        if (renderedMd.isNotBlank()) {
                                            HyphenViewer(
                                                markdown = renderedMd,
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = TextStyle(
                                                    fontSize = 14.sp,
                                                    lineHeight = state.viewerLineHeight,
                                                    fontFamily = state.viewerComposeFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                ),
                                                styleConfig = bookLineViewerStyleConfig(),
                                                imageConfig = imageConfig,
                                                linkConfig = linkConfig,
                                                onLinkClick = { url ->
                                                    if (url.startsWith("book:")) {
                                                        state.openBookBySyncId(url.removePrefix("book:").trim())
                                                    }
                                                },
                                                onImageClick = { url ->
                                                    val resolved = BookLifeConst.resolvePostImageFile(
                                                        state.repository.imagesRootDir,
                                                        post.type,
                                                        post.id,
                                                        url,
                                                    )
                                                    if (resolved.exists()) lightboxImageFile = resolved
                                                },
                                            )
                                        }

                                        if (attachedFile != null) {
                                            AsyncImage(
                                                model = attachedFile,
                                                contentDescription = attachedFile.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 260.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { lightboxImageFile = attachedFile },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            PlatformVerticalScrollbar(
                scrollState = bodyScrollState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }

        var imageRefreshTick by remember(post.id) { mutableStateOf(0) }
        lightboxImageFile?.let { imgFile ->
            val entries = remember(postImagesDir, post.title, post.calendarTime, post.createdTime, imgFile, imageRefreshTick) {
                listPostImageEntries(postImagesDir, post.title.ifBlank { diaryLocalDate(post).format(DIARY_FULL_FMT) }, fallbackFile = imgFile)
            }
            ImageLightboxWindow(
                entries = entries,
                currentFile = imgFile,
                onSelectFile = { lightboxImageFile = it },
                onClose = { lightboxImageFile = null },
                onDeleteFile = { fileToDelete ->
                    runCatching { fileToDelete.delete() }
                    imageRefreshTick++
                    state.reloadWritings()
                },
            )
        }

        if (showNewNoteDialog) {
            val newNoteState = remember(post.id) { createBookLineHyphenState() }
            var newNoteDirtyCounter by remember(post.id) { mutableStateOf(0) }
            var newNoteImageFile by remember(post.id) { mutableStateOf<File?>(null) }
            val newNoteScroll = rememberScrollState()
            val canSaveNewNote = remember(newNoteDirtyCounter, newNoteImageFile) {
                newNoteState.toMarkdownClean().isNotBlank() || newNoteImageFile != null
            }
            val saveNewNote: () -> Unit = {
                val mdToSave = newNoteState.toMarkdownClean().trim()
                val savedFilename = newNoteImageFile?.let {
                    state.repository.copyImageToPostDir(post.type, post.id, it)
                }
                if (mdToSave.isNotBlank() || savedFilename != null) {
                    state.repository.createWritingNote(post, mdToSave, savedFilename)
                    state.selectWriting(post, force = true)
                    showNewNoteDialog = false
                }
            }

            ResizableBookLifeDialogWindow(
                title = stringResource(Res.string.bl_new_writing_note_title),
                prefKeyPrefix = "booklife_note_edit",
                defaultWidth = 680.dp,
                defaultHeight = 540.dp,
                onPreviewKeyEvent = { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.isMetaPressed || event.isCtrlPressed) &&
                        event.key == Key.S &&
                        canSaveNewNote
                    ) {
                        saveNewNote()
                        true
                    } else {
                        false
                    }
                },
                onCloseRequest = { showNewNoteDialog = false },
                actions = {
                    TextButton(onClick = { showNewNoteDialog = false }) { Text(stringResource(Res.string.bl_cancel)) }
                    Button(
                        enabled = canSaveNewNote,
                        onClick = saveNewNote,
                    ) { Text(stringResource(Res.string.bl_save_note)) }
                },
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteAttachmentControls(
                        attachedFile = newNoteImageFile,
                        onAttachPicked = { newNoteImageFile = it },
                        onClearAttachment = { newNoteImageFile = null },
                    )
                    NoteAttachmentPreview(attachedFile = newNoteImageFile)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        BookLineMarkdownEditor(
                            state = newNoteState,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                            showToolbar = true,
                            imageConfig = imageConfig,
                            linkConfig = linkConfig,
                            hintText = stringResource(Res.string.bl_writing_note_hint),
                            editorScrollState = newNoteScroll,
                            textSizePreset = state.editorTextSizePreset,
                            lineHeight = state.editorLineHeight,
                            fontFamily = state.editorComposeFontFamily,
                            onMarkdownChange = { newNoteDirtyCounter++ },
                        )
                    }
                }
            }
        }

        editingNote?.let { targetNote ->
            val editState = remember(targetNote.id) {
                createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(targetNote.text)) }
            }
            var editFilename by remember(targetNote.id) { mutableStateOf(targetNote.attachedFilename()) }
            var editNewImageFile by remember(targetNote.id) { mutableStateOf<File?>(null) }
            val currentAttachedFile = editNewImageFile ?: editFilename?.let { fn ->
                BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, post.type, post.id, fn).takeIf { it.exists() }
            }
            val editScroll = rememberScrollState()
            ResizableBookLifeDialogWindow(
                title = stringResource(Res.string.bl_edit_writing_note_title),
                prefKeyPrefix = "booklife_note_edit",
                defaultWidth = 680.dp,
                defaultHeight = 540.dp,
                onCloseRequest = { editingNote = null },
                actions = {
                    TextButton(onClick = { editingNote = null }) { Text(stringResource(Res.string.bl_cancel)) }
                    Button(
                        onClick = {
                            val finalFilename = editNewImageFile?.let {
                                state.repository.copyImageToPostDir(post.type, post.id, it)
                            } ?: editFilename
                            state.repository.updateCommentTextAndAttachment(
                                commentId = targetNote.id,
                                text = editState.toMarkdownClean().trim(),
                                filename = finalFilename,
                            )
                            state.selectWriting(post)
                            editingNote = null
                        },
                    ) { Text(stringResource(Res.string.bl_save)) }
                },
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteAttachmentControls(
                        attachedFile = currentAttachedFile,
                        onAttachPicked = { editNewImageFile = it },
                        onClearAttachment = {
                            editNewImageFile = null
                            editFilename = null
                        },
                    )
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
                            imageConfig = imageConfig,
                            linkConfig = linkConfig,
                            editorScrollState = editScroll,
                            textSizePreset = state.editorTextSizePreset,
                            lineHeight = state.editorLineHeight,
                            fontFamily = state.editorComposeFontFamily,
                        )
                    }
                }
            }
        }
        if (showFolderPicker) {
            var selectedFolderTokens by remember(post.id, showFolderPicker) {
                mutableStateOf(currentFolderTokens.toSet())
            }
            AlertDialog(
                onDismissRequest = { showFolderPicker = false },
                title = { Text(stringResource(Res.string.bl_select_folder_title)) },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp).fillMaxWidth()) {
                        item(key = "folder_none") {
                            val isNone = selectedFolderTokens.isEmpty()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isNone) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surface,
                                    )
                                    .clickable { selectedFolderTokens = emptySet() }
                                    .padding(vertical = 6.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = isNone,
                                    onCheckedChange = { if (it) selectedFolderTokens = emptySet() },
                                )
                                Text(stringResource(Res.string.bl_no_folder_item), style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider()
                        }
                        items(state.folders, key = { it.id }) { folder ->
                            val isSelected = folder.value in selectedFolderTokens
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surface,
                                    )
                                    .clickable {
                                        selectedFolderTokens = if (isSelected) {
                                            selectedFolderTokens - folder.value
                                        } else {
                                            selectedFolderTokens + folder.value
                                        }
                                    }
                                    .padding(vertical = 6.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedFolderTokens = if (checked) {
                                            selectedFolderTokens + folder.value
                                        } else {
                                            selectedFolderTokens - folder.value
                                        }
                                    },
                                )
                                Text("# ${folder.name}", style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider()
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            state.repository.updateWritingFolders(post.id, selectedFolderTokens.toList())
                            state.reloadWritings()
                            showFolderPicker = false
                        },
                    ) { Text(stringResource(Res.string.bl_save)) }
                },
                dismissButton = {
                    TextButton(onClick = { showFolderPicker = false }) { Text(stringResource(Res.string.bl_cancel)) }
                },
            )
        }

        if (showDeleteWritingConfirm) {
            DeleteConfirmDialog(
                title = stringResource(Res.string.bl_delete_writing_title),
                message = stringResource(Res.string.bl_delete_writing_msg, post.title.ifBlank { stringResource(Res.string.bl_untitled) }),
                onConfirm = {
                    showDeleteWritingConfirm = false
                    state.clearEditorDirtyHandlers()
                    state.repository.deletePost(post.id)
                    state.reloadWritings()
                },
                onDismiss = { showDeleteWritingConfirm = false },
            )
        }

        pendingDeleteNote?.let { target ->
            DeleteConfirmDialog(
                title = stringResource(Res.string.bl_delete_writing_note_title),
                message = stringResource(Res.string.bl_delete_writing_note_msg),
                onConfirm = {
                    pendingDeleteNote = null
                    state.repository.deleteComment(target.id)
                    state.selectWriting(post)
                },
                onDismiss = { pendingDeleteNote = null },
            )
        }
    }

    if (showBookLinkPicker) {
        val allBooksForLink = remember(showBookLinkPicker) { state.repository.listBooks() }
        AlertDialog(
            onDismissRequest = { showBookLinkPicker = false },
            title = { Text(stringResource(Res.string.bl_insert_book_link_title)) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp).fillMaxWidth()) {
                    items(allBooksForLink, key = { it.id }) { book ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val displayTitle = book.title.ifBlank { "Book" }
                                    val url = "book:${book.syncId}"
                                    if (isRawMode) {
                                        val linkMd = "[$displayTitle]($url)"
                                        rawTextFieldState.edit {
                                            val selStart = minOf(selection.start, selection.end).coerceIn(0, length)
                                            val selEnd = maxOf(selection.start, selection.end).coerceIn(selStart, length)
                                            replace(selStart, selEnd, linkMd)
                                        }
                                        val rawMd = rawTextFieldState.text.toString()
                                        hyphenState.setMarkdown(rawMd)
                                        dirtyCounter++
                                        onMarkdownSnapshotChanged(rawMd)
                                    } else {
                                        hyphenState.insertLink(display = displayTitle, url = url)
                                        dirtyCounter++
                                        onMarkdownSnapshotChanged(hyphenState.toMarkdownClean())
                                    }
                                    showBookLinkPicker = false
                                }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                        ) {
                            Text("📖 ${book.title}", style = MaterialTheme.typography.bodyMedium)
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBookLinkPicker = false }) { Text(stringResource(Res.string.bl_close)) } },
        )
    }
}

@Composable
fun WritingInspectorPane(
    post: PostRecord,
    markdownText: String,
    state: BookLifeAppState,
    onSelectHeading: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val headings = remember(markdownText) {
        HyphenTextState.extractMarkdownHeadingOutline(markdownText)
    }
    val linkedBookSyncIds = remember(markdownText) {
        BOOK_LINK_REGEX.findAll(markdownText).map { it.groupValues[1] }.distinct().toList()
    }
    val linkedBooks = remember(linkedBookSyncIds, state.books) {
        linkedBookSyncIds.mapNotNull { state.repository.getPostBySyncId(it) }
    }
    val charCount = markdownText.length
    val charNoSpace = markdownText.count { !it.isWhitespace() }
    val wordCount = remember(markdownText) {
        markdownText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val images = remember(post.id, markdownText) {
        state.repository.listPostImages(post.type, post.id)
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(Res.string.bl_inspector_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        HorizontalDivider()

        // Stats
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.bl_doc_stats), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.bl_chars_with_spaces, charCount), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(Res.string.bl_chars_no_spaces, charNoSpace), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(Res.string.bl_word_count, wordCount), style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider()

        // Outline
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.bl_outline_count, headings.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (headings.isEmpty()) {
                Text(stringResource(Res.string.bl_no_headings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                headings.forEachIndexed { index, heading ->
                    Text(
                        text = heading.title,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onSelectHeading(index) }
                            .padding(start = ((heading.level - 1) * 10 + 4).dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider()

        // Linked books
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.bl_linked_books_count, linkedBooks.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (linkedBooks.isEmpty()) {
                Text(stringResource(Res.string.bl_no_linked_books), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                linkedBooks.forEach { book ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                state.activeSection = NavSection.BOOKSHELF
                                state.selectBook(book)
                            },
                    ) {
                        Text(
                            text = "📖 ${book.title}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        HorizontalDivider()

        // Images
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.bl_attachments_count, images.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (images.isEmpty()) {
                Text(stringResource(Res.string.bl_no_attachments), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                images.forEach { file ->
                    Text("• ${file.name}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
