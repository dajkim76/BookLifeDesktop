package com.mdiwebma.booklife.ui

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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.DiaryCheckItemData
import com.mdiwebma.booklife.data.DiaryInfoData
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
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
import java.util.Date
import java.util.Locale

private val DIARY_MONTH_FMT = DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREAN)
private val DIARY_DAY_FMT = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
private val DIARY_FULL_FMT = DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREAN)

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
                    placeholder = { Text("일기 FTS 검색", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { state.createNewDiary(LocalDate.now()) }) {
                    Text("+ 오늘", style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !state.diaryFavoriteOnly,
                    onClick = {
                        state.diaryFavoriteOnly = false
                        state.reloadDiaries()
                    },
                    label = { Text("전체 (${state.diaries.size})", style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = state.diaryFavoriteOnly,
                    onClick = {
                        state.diaryFavoriteOnly = true
                        state.reloadDiaries()
                    },
                    label = { Text("★ 즐겨찾기", style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        HorizontalDivider()

        if (state.diaries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("작성된 일기가 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.createNewDiary(LocalDate.now()) }) {
                        Text("+ 오늘 일기 쓰기")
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .clickable { state.selectDiary(diary) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            val titleOrPreview = diary.title.ifBlank {
                                diary.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60) ?: "(내용 없음)"
                            }
                            Text(
                                text = titleOrPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
        createBookLineHyphenState().apply { setMarkdown(diary.text) }
    }
    var isRawMode by remember(diary.id) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = diary.text)
    var dirtyCounter by remember(diary.id) { mutableStateOf(0) }
    var memoDraft by remember(diary.id) { mutableStateOf("") }

    val postImagesDir = remember(diary.id, diary.type) {
        File(state.repository.imagesRootDir, diary.postDir).also { if (!it.exists()) it.mkdirs() }
    }
    val imageConfig = remember(postImagesDir) {
        HyphenImageConfig(
            baseDir = postImagesDir,
            targetProvider = { HyphenImageTarget(directory = postImagesDir, urlPrefix = "./") },
        )
    }

    LaunchedEffect(diary.id, titleDraft, dirtyCounter) {
        if (dirtyCounter == 0 && titleDraft == diary.title) return@LaunchedEffect
        delay(500)
        state.saveDiary(diary.id, titleDraft, hyphenState.toMarkdownClean())
    }

    DisposableEffect(diary.id) {
        onDispose {
            val md = hyphenState.toMarkdownClean()
            if (md != diary.text || titleDraft != diary.title) {
                state.saveDiary(diary.id, titleDraft, md)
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
                    ) { Text("← 최신") }
                    TextButton(
                        enabled = currentIndex in 0 until state.diaries.lastIndex,
                        onClick = {
                            if (currentIndex in 0 until state.diaries.lastIndex) {
                                state.selectDiary(state.diaries[currentIndex + 1])
                            }
                        },
                    ) { Text("이전 →") }
                    TextButton(onClick = {
                        state.repository.togglePostFavorite(diary.id, !diary.favorite)
                        state.reloadDiaries()
                    }) {
                        Text(if (diary.favorite) "★" else "☆")
                    }
                    TextButton(onClick = {
                        state.repository.deletePost(diary.id)
                        state.reloadDiaries()
                        state.reloadCalendarMonth()
                    }) {
                        Text("삭제", color = MaterialTheme.colorScheme.error)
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
                                "오늘의 한 줄 제목 (선택)",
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
            editorScrollState = editorScrollState,
            onMarkdownChange = { dirtyCounter++ },
        )

        HorizontalDivider()

        // Diary Notes & Routine Logs timeline (하단 패널)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "타임라인 메모 · 루틴 기록 (${comments.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = memoDraft,
                    onValueChange = { memoDraft = it },
                    placeholder = { Text("짧은 타임라인 메모 추가...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall,
                )
                Button(
                    enabled = memoDraft.isNotBlank(),
                    onClick = {
                        state.repository.createDiaryNote(diary, memoDraft.trim())
                        memoDraft = ""
                        state.selectDiary(diary)
                    },
                ) { Text("추가") }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(comments, key = { it.id }) { comment ->
                    val isRoutine = comment.type == BookLifeConst.TYPE_ROUTINE_NOTE
                    val routineInfo = if (isRoutine) comment.parsedRoutineNoteInfo() else null
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (isRoutine) "✅" else "💬",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Column(Modifier.weight(1f)) {
                                val header = buildList {
                                    add(timeFmt.format(Date(comment.createdTime)))
                                    if (routineInfo != null && routineInfo.tag.isNotBlank()) add("#${routineInfo.tag}")
                                }.joinToString(" · ")
                                Text(header, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(comment.text, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "삭제",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable {
                                    state.repository.deleteComment(comment.id)
                                    state.selectDiary(diary)
                                },
                            )
                        }
                    }
                }
            }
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
        Text("루틴 · 체크리스트", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        HorizontalDivider()

        // Quick routine logger (TYPE_ROUTINE)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "루틴 기록",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showAddRoutineDialog = true }) {
                Text("+ 루틴", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (state.routines.isEmpty()) {
            Text("등록된 루틴이 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Text("기록", style = MaterialTheme.typography.labelSmall)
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
        Text("오늘의 체크리스트", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                placeholder = { Text("항목 추가", style = MaterialTheme.typography.bodySmall) },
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
            ) { Text("추가") }
        }
    }

    if (showAddRoutineDialog) {
        var name by remember { mutableStateOf("") }
        var tags by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddRoutineDialog = false },
            title = { Text("새 루틴 추가") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("루틴 이름 *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("태그 (공백 구분, 선택)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                ) { Text("추가") }
            },
            dismissButton = { TextButton(onClick = { showAddRoutineDialog = false }) { Text("취소") } },
        )
    }
}
