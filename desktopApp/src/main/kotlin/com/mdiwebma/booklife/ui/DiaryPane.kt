package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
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
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.DiaryCheckItemData
import com.mdiwebma.booklife.data.DiaryInfoData
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import com.mdiwebma.writer.editor.toMarkdownClean
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_add
import writer.shared.generated.resources.bl_add_item_hint
import writer.shared.generated.resources.bl_add_routine_short
import writer.shared.generated.resources.bl_add_routine_title
import writer.shared.generated.resources.bl_all_count
import writer.shared.generated.resources.bl_badge_note
import writer.shared.generated.resources.bl_badge_routine
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_diary_msg
import writer.shared.generated.resources.bl_delete_diary_note_msg
import writer.shared.generated.resources.bl_delete_diary_note_title
import writer.shared.generated.resources.bl_delete_diary_title
import writer.shared.generated.resources.bl_diary_note_hint
import writer.shared.generated.resources.bl_diary_title_hint
import writer.shared.generated.resources.bl_edit
import writer.shared.generated.resources.bl_edit_diary_note_title
import writer.shared.generated.resources.bl_empty_content
import writer.shared.generated.resources.bl_favorite_star
import writer.shared.generated.resources.bl_next_older
import writer.shared.generated.resources.bl_no_diaries
import writer.shared.generated.resources.bl_no_diary_notes
import writer.shared.generated.resources.bl_no_routines
import writer.shared.generated.resources.bl_prev_latest
import writer.shared.generated.resources.bl_record_action
import writer.shared.generated.resources.bl_routine_checklist_title
import writer.shared.generated.resources.bl_routine_logs_header
import writer.shared.generated.resources.bl_routine_name_required
import writer.shared.generated.resources.bl_routine_tags_hint
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_save_note
import writer.shared.generated.resources.bl_search_diaries_hint
import writer.shared.generated.resources.bl_tab_diary_body
import writer.shared.generated.resources.bl_tab_diary_notes
import writer.shared.generated.resources.bl_today_checklist_header
import writer.shared.generated.resources.bl_today_short
import writer.shared.generated.resources.bl_write_today_diary

private val DIARY_MONTH_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    }

private val DIARY_DAY_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofPattern("MMM d (EEE)", Locale.getDefault())
    }

private val DIARY_FULL_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault())
    }

private fun diaryLocalDate(post: PostRecord): LocalDate {
    val ts = if (post.calendarTime > 0L) post.calendarTime else post.createdTime
    return Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()
}

@Composable
fun DiaryListPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(state.diaries) {
        state.diaries.groupBy { diaryLocalDate(it).format(DIARY_MONTH_FMT) }
    }

    Column(modifier = modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = state.diarySearchQuery,
                    onValueChange = {
                        state.diarySearchQuery = it
                        state.reloadDiaries()
                    },
                    placeholder = { Text(stringResource(Res.string.bl_search_diaries_hint), style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = {
                        SearchClearTrailingIcon(
                            query = state.diarySearchQuery,
                            onClear = {
                                state.diarySearchQuery = ""
                                state.reloadDiaries()
                            },
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { state.openOrCreateDiary(LocalDate.now()) }) {
                    Text(stringResource(Res.string.bl_today_short), style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !state.diaryFavoriteOnly,
                    onClick = {
                        state.diaryFavoriteOnly = false
                        state.reloadDiaries()
                    },
                    label = { Text(stringResource(Res.string.bl_all_count, state.diaries.size), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = state.diaryFavoriteOnly,
                    onClick = {
                        state.diaryFavoriteOnly = true
                        state.reloadDiaries()
                    },
                    label = { Text(stringResource(Res.string.bl_favorite_star), style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        HorizontalDivider()

        if (state.diaries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.bl_no_diaries), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.openOrCreateDiary(LocalDate.now()) }) {
                        Text(stringResource(Res.string.bl_write_today_diary))
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                grouped.forEach { (monthHeader, monthDiaries) ->
                    item(key = "hdr_$monthHeader") {
                        Text(
                            text = monthHeader,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    items(monthDiaries, key = { it.id }) { diary ->
                        val selected = state.selectedDiary?.id == diary.id
                        val dayLabel = diaryLocalDate(diary).format(DIARY_DAY_FMT)
                        val diaryImagesDir = remember(diary.id, diary.type) {
                            File(state.repository.imagesRootDir, diary.postDir)
                        }
                        val latestImage = remember(diary.id, diary.updatedTime) {
                            state.repository.latestPostImage(diary.type, diary.id)
                        }
                        val previewMarkdown = remember(diary.id, diary.text) {
                            normalizeLegacyMarkdownImagePaths(diary.text).trim()
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .clickable { state.selectDiary(diary) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (diary.favorite) {
                                    Text("★", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (latestImage != null) {
                                AsyncImage(
                                    model = latestImage,
                                    contentDescription = latestImage.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                )
                            }
                            if (diary.title.isNotBlank()) {
                                Text(
                                    text = diary.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (previewMarkdown.isNotBlank()) {
                                HyphenViewer(
                                    markdown = previewMarkdown,
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 10,
                                    expandable = false,
                                    textStyle = TextStyle(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    styleConfig = bookLineViewerStyleConfig(),
                                    imageConfig = HyphenImageConfig(baseDir = diaryImagesDir),
                                    onClick = { state.selectDiary(diary) },
                                )
                            } else if (diary.title.isBlank()) {
                                Text(
                                    text = stringResource(Res.string.bl_empty_content),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
fun DiaryDetailPane(
    diary: PostRecord,
    comments: List<CommentRecord>,
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    var titleDraft by remember(diary.id) { mutableStateOf(diary.title) }
    val hyphenState = remember(diary.id) {
        createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(diary.text)) }
    }
    var lastSavedTitle by remember(diary.id) { mutableStateOf(diary.title) }
    var lastSavedMarkdown by remember(diary.id) { mutableStateOf(hyphenState.toMarkdownClean()) }
    var isRawMode by remember(diary.id) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = normalizeLegacyMarkdownImagePaths(diary.text))
    var dirtyCounter by remember(diary.id) { mutableStateOf(0) }
    var activeDiaryTab by remember(diary.id) { mutableStateOf(0) } // 0 = 일기 본문, 1 = 노트 · 루틴
    var lightboxImageFile by remember(diary.id) { mutableStateOf<File?>(null) }
    var editingNote by remember(diary.id) { mutableStateOf<CommentRecord?>(null) }
    var showDeleteDiaryConfirm by remember(diary.id) { mutableStateOf(false) }
    var pendingDeleteNote by remember(diary.id) { mutableStateOf<CommentRecord?>(null) }

    val postImagesDir = remember(diary.id, diary.type) {
        File(state.repository.imagesRootDir, diary.postDir).also { if (!it.exists()) it.mkdirs() }
    }
    val imageConfig = remember(postImagesDir) {
        HyphenImageConfig(
            baseDir = postImagesDir,
            targetProvider = { HyphenImageTarget(directory = postImagesDir, urlPrefix = "./") },
            onImageClick = { url ->
                val resolved = BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, diary.type, diary.id, url)
                if (resolved.exists()) lightboxImageFile = resolved
            },
        )
    }
    val linkConfig = remember(diary.id) {
        HyphenLinkConfig(
            onFollowLink = { url ->
                if (url.startsWith("book:")) {
                    state.openBookBySyncId(url.removePrefix("book:").trim())
                }
            },
        )
    }

    LaunchedEffect(diary.id, titleDraft, dirtyCounter) {
        val currentMd = hyphenState.toMarkdownClean()
        if (currentMd == lastSavedMarkdown && titleDraft == lastSavedTitle) return@LaunchedEffect
        delay(500)
        val mdToSave = hyphenState.toMarkdownClean()
        if (mdToSave != lastSavedMarkdown || titleDraft != lastSavedTitle) {
            state.saveDiary(diary.id, titleDraft, mdToSave)
            lastSavedTitle = titleDraft
            lastSavedMarkdown = mdToSave
        }
    }

    DisposableEffect(diary.id) {
        val diaryIdAtMount = diary.id
        onDispose {
            val md = hyphenState.toMarkdownClean()
            if (md != lastSavedMarkdown || titleDraft != lastSavedTitle) {
                state.saveDiary(diaryIdAtMount, titleDraft, md)
            }
        }
    }

    val currentIndex = state.diaries.indexOfFirst { it.id == diary.id }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header with date + prev/next + favorite
        Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = diaryLocalDate(diary).format(DIARY_FULL_FMT),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        enabled = currentIndex > 0,
                        onClick = { if (currentIndex > 0) state.selectDiary(state.diaries[currentIndex - 1]) },
                    ) { Text(stringResource(Res.string.bl_prev_latest)) }
                    TextButton(
                        enabled = currentIndex in 0 until state.diaries.lastIndex,
                        onClick = {
                            if (currentIndex in 0 until state.diaries.lastIndex) {
                                state.selectDiary(state.diaries[currentIndex + 1])
                            }
                        },
                    ) { Text(stringResource(Res.string.bl_next_older)) }
                    TextButton(onClick = {
                        state.repository.togglePostFavorite(diary.id, !diary.favorite)
                        state.reloadDiaries()
                    }) {
                        Text(if (diary.favorite) "★" else "☆")
                    }
                    TextButton(onClick = { showDeleteDiaryConfirm = true }) {
                        Text(stringResource(Res.string.bl_delete), color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { state.showInspector = !state.showInspector }) {
                        Text(
                            text = "◨",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (state.showInspector) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                BasicTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.onBackground),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (titleDraft.isEmpty()) {
                            Text(
                                stringResource(Res.string.bl_diary_title_hint),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                        inner()
                    },
                )
            }
        }
        HorizontalDivider()

        // Sub-tab switcher: 일기 본문 vs 노트 · 루틴
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = activeDiaryTab == 0,
                onClick = { activeDiaryTab = 0 },
                label = { Text(stringResource(Res.string.bl_tab_diary_body), style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = activeDiaryTab == 1,
                onClick = { activeDiaryTab = 1 },
                label = { Text(stringResource(Res.string.bl_tab_diary_notes, comments.size), style = MaterialTheme.typography.labelSmall) },
            )
        }
        HorizontalDivider()

        if (activeDiaryTab == 0) {
            val editorScrollState = rememberScrollState()
            BookLineMarkdownEditor(
                state = hyphenState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                showToolbar = true,
                isRawMode = isRawMode,
                rawTextFieldState = rawTextFieldState,
                onToggleRawMode = {
                    isRawMode = toggleHyphenRawMode(
                        state = hyphenState,
                        currentIsRawMode = isRawMode,
                        rawTextFieldState = rawTextFieldState,
                        onMarkdownChange = { dirtyCounter++ },
                    )
                },
                imageConfig = imageConfig,
                linkConfig = linkConfig,
                editorScrollState = editorScrollState,
                textSizePreset = state.editorTextSizePreset,
                lineHeight = state.editorLineHeight,
                fontFamily = state.editorComposeFontFamily,
                onMarkdownChange = { dirtyCounter++ },
            )
        } else {
            // Inline Markdown Diary Note Composer
            var composerResetKey by remember(diary.id) { mutableStateOf(0) }
            val noteEditorState = remember(diary.id, composerResetKey) { createBookLineHyphenState() }
            var noteComposerDirty by remember(diary.id, composerResetKey) { mutableStateOf(0) }
            var pendingImageFile by remember(diary.id, composerResetKey) { mutableStateOf<File?>(null) }
            val composerScroll = rememberScrollState()

            Surface(tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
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
                            imageConfig = imageConfig,
                            linkConfig = linkConfig,
                            hintText = stringResource(Res.string.bl_diary_note_hint),
                            editorScrollState = composerScroll,
                            textSizePreset = state.editorTextSizePreset,
                            lineHeight = state.editorLineHeight,
                            fontFamily = state.editorComposeFontFamily,
                            onMarkdownChange = { noteComposerDirty++ },
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        NoteAttachmentControls(
                            attachedFile = pendingImageFile,
                            onAttachPicked = { pendingImageFile = it },
                            onClearAttachment = { pendingImageFile = null },
                        )
                        Spacer(Modifier.weight(1f))
                        val currentMd = remember(noteComposerDirty, composerResetKey) { noteEditorState.toMarkdownClean() }
                        Button(
                            enabled = currentMd.isNotBlank() || pendingImageFile != null,
                            onClick = {
                                val mdToSave = noteEditorState.toMarkdownClean().trim()
                                val savedFilename = pendingImageFile?.let {
                                    state.repository.copyImageToPostDir(diary.type, diary.id, it)
                                }
                                if (mdToSave.isNotBlank() || savedFilename != null) {
                                    state.repository.createDiaryNote(diary, mdToSave, savedFilename)
                                    state.selectDiary(diary)
                                    composerResetKey++
                                }
                            },
                        ) { Text(stringResource(Res.string.bl_save_note)) }
                    }
                }
            }
            HorizontalDivider()

            // Diary Notes & Routine Logs timeline (Markdown + Images + Edit)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (comments.isEmpty()) {
                    item {
                        Text(
                            stringResource(Res.string.bl_no_diary_notes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        val isRoutine = comment.type == BookLifeConst.TYPE_ROUTINE_NOTE
                        val routineInfo = if (isRoutine) comment.parsedRoutineNoteInfo() else null
                        val attachedFile = remember(comment.id, comment.info, postImagesDir) {
                            comment.attachedFilename()?.let { fn ->
                                BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, diary.type, diary.id, fn)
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
                                    val header = buildList {
                                        add(
                                            if (isRoutine) stringResource(Res.string.bl_badge_routine)
                                            else stringResource(Res.string.bl_badge_note),
                                        )
                                        add(timeFmt.format(Date(comment.createdTime)))
                                        if (routineInfo != null && routineInfo.tag.isNotBlank()) add("#${routineInfo.tag}")
                                    }.joinToString(" · ")
                                    Text(
                                        header,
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

                                if (renderedMd.isNotBlank()) {
                                    HyphenViewer(
                                        markdown = renderedMd,
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = TextStyle(fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface),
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
                                                diary.type,
                                                diary.id,
                                                url,
                                            )
                                            if (resolved.exists()) lightboxImageFile = resolved
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        lightboxImageFile?.let { imgFile ->
            AlertDialog(
                onDismissRequest = { lightboxImageFile = null },
                title = { Text(imgFile.name) },
                text = {
                    AsyncImage(
                        model = imgFile,
                        contentDescription = imgFile.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).clip(RoundedCornerShape(8.dp)),
                    )
                },
                confirmButton = { TextButton(onClick = { lightboxImageFile = null }) { Text(stringResource(Res.string.bl_close)) } },
            )
        }

        editingNote?.let { targetNote ->
            val editState = remember(targetNote.id) {
                createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(targetNote.text)) }
            }
            var editFilename by remember(targetNote.id) { mutableStateOf(targetNote.attachedFilename()) }
            var editNewImageFile by remember(targetNote.id) { mutableStateOf<File?>(null) }
            val currentAttachedFile = editNewImageFile ?: editFilename?.let { fn ->
                BookLifeConst.resolvePostImageFile(state.repository.imagesRootDir, diary.type, diary.id, fn).takeIf { it.exists() }
            }
            val editScroll = rememberScrollState()
            ResizableBookLifeDialogWindow(
                title = stringResource(Res.string.bl_edit_diary_note_title),
                prefKeyPrefix = "booklife_note_edit",
                defaultWidth = 680.dp,
                defaultHeight = 540.dp,
                onCloseRequest = { editingNote = null },
                actions = {
                    TextButton(onClick = { editingNote = null }) { Text(stringResource(Res.string.bl_cancel)) }
                    Button(
                        onClick = {
                            val finalFilename = editNewImageFile?.let {
                                state.repository.copyImageToPostDir(diary.type, diary.id, it)
                            } ?: editFilename
                            state.repository.updateCommentTextAndAttachment(
                                commentId = targetNote.id,
                                text = editState.toMarkdownClean().trim(),
                                filename = finalFilename,
                            )
                            state.selectDiary(diary)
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

        if (showDeleteDiaryConfirm) {
            DeleteConfirmDialog(
                title = stringResource(Res.string.bl_delete_diary_title),
                message = stringResource(Res.string.bl_delete_diary_msg, diaryLocalDate(diary).format(DIARY_FULL_FMT)),
                onConfirm = {
                    showDeleteDiaryConfirm = false
                    state.repository.deletePost(diary.id)
                    state.reloadDiaries()
                    state.reloadCalendarMonth()
                },
                onDismiss = { showDeleteDiaryConfirm = false },
            )
        }

        pendingDeleteNote?.let { target ->
            DeleteConfirmDialog(
                title = stringResource(Res.string.bl_delete_diary_note_title),
                message = stringResource(Res.string.bl_delete_diary_note_msg),
                onConfirm = {
                    pendingDeleteNote = null
                    state.repository.deleteComment(target.id)
                    state.selectDiary(diary)
                },
                onDismiss = { pendingDeleteNote = null },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryRoutineInspectorPane(
    diary: PostRecord,
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val diaryInfo = remember(diary.id, diary.info) { diary.parsedDiaryInfo() ?: DiaryInfoData() }
    val checkList = diaryInfo.checkList.orEmpty()
    var showAddRoutineDialog by remember { mutableStateOf(false) }
    var newCheckItemDraft by remember(diary.id) { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.bl_routine_checklist_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        HorizontalDivider()

        // Quick routine logger (TYPE_ROUTINE)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.bl_routine_logs_header),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showAddRoutineDialog = true }) {
                Text(stringResource(Res.string.bl_add_routine_short), style = MaterialTheme.typography.labelSmall)
            }
        }

        if (state.routines.isEmpty()) {
            Text(stringResource(Res.string.bl_no_routines), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            state.routines.forEach { routine ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                routine.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                state.repository.createRoutineNote(diary, routine)
                                state.selectDiary(diary)
                            }) {
                                Text(stringResource(Res.string.bl_record_action), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        val tags = routine.value.split(' ').filter { it.isNotBlank() }
                        if (tags.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                tags.forEach { tag ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            state.repository.createRoutineNote(diary, routine, tag = tag)
                                            state.selectDiary(diary)
                                        },
                                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // Diary checklist (DiaryInfo.checkList)
        Text(stringResource(Res.string.bl_today_checklist_header), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        checkList.forEachIndexed { idx, item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = item.done,
                    onCheckedChange = { checked ->
                        val updated = checkList.mapIndexed { i, it ->
                            if (i == idx) it.copy(done = checked) else it
                        }
                        state.repository.updateDiaryInfo(diary.id, diaryInfo.copy(checkList = updated))
                        state.reloadDiaries()
                    },
                )
                Text(item.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = newCheckItemDraft,
                onValueChange = { newCheckItemDraft = it },
                placeholder = { Text(stringResource(Res.string.bl_add_item_hint), style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodySmall,
            )
            TextButton(
                enabled = newCheckItemDraft.isNotBlank(),
                onClick = {
                    val updated = checkList + DiaryCheckItemData(name = newCheckItemDraft.trim(), done = false)
                    state.repository.updateDiaryInfo(diary.id, diaryInfo.copy(checkList = updated))
                    newCheckItemDraft = ""
                    state.reloadDiaries()
                },
            ) { Text(stringResource(Res.string.bl_add)) }
        }
    }

    if (showAddRoutineDialog) {
        var name by remember { mutableStateOf("") }
        var tags by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddRoutineDialog = false },
            title = { Text(stringResource(Res.string.bl_add_routine_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(Res.string.bl_routine_name_required)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text(stringResource(Res.string.bl_routine_tags_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        state.repository.createRoutine(name, tags)
                        state.routines = state.repository.listRoutines()
                        showAddRoutineDialog = false
                    },
                ) { Text(stringResource(Res.string.bl_add)) }
            },
            dismissButton = { TextButton(onClick = { showAddRoutineDialog = false }) { Text(stringResource(Res.string.bl_cancel)) } },
        )
    }
}
