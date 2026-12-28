package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.denser.hyphen.ui.HyphenViewer
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.CommentRecord
import com.mdiwebma.booklife.data.DiaryCheckItemData
import com.mdiwebma.booklife.data.DiaryInfoData
import com.mdiwebma.booklife.data.DiaryItemData
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.booklife.data.SettingRecord
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.PlatformVerticalScrollbar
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
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_add
import writer.shared.generated.resources.bl_add_checklist_item
import writer.shared.generated.resources.bl_add_custom_item
import writer.shared.generated.resources.bl_add_item_hint
import writer.shared.generated.resources.bl_add_routine_short
import writer.shared.generated.resources.bl_add_routine_title
import writer.shared.generated.resources.bl_all_count
import writer.shared.generated.resources.bl_apply_on_new_diary
import writer.shared.generated.resources.bl_badge_note
import writer.shared.generated.resources.bl_badge_routine
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_delete_routine_msg
import writer.shared.generated.resources.bl_diary_custom_items_header
import writer.shared.generated.resources.bl_diary_custom_manage_title
import writer.shared.generated.resources.bl_edit_routine_title
import writer.shared.generated.resources.bl_item_name_hint
import writer.shared.generated.resources.bl_item_size_hint
import writer.shared.generated.resources.bl_item_value_hint
import writer.shared.generated.resources.bl_no_checklist_items
import writer.shared.generated.resources.bl_no_custom_items
import writer.shared.generated.resources.bl_routine_color_label
import writer.shared.generated.resources.bl_routine_manage
import writer.shared.generated.resources.bl_routine_manage_title
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_delete_diary_msg
import writer.shared.generated.resources.bl_delete_diary_note_msg
import writer.shared.generated.resources.bl_delete_diary_note_title
import writer.shared.generated.resources.bl_delete_diary_title
import writer.shared.generated.resources.bl_diary_note_hint
import writer.shared.generated.resources.bl_diary_title_hint
import writer.shared.generated.resources.bl_edit
import writer.shared.generated.resources.bl_edit_diary_note_title
import writer.shared.generated.resources.bl_new_diary_note_title
import writer.shared.generated.resources.bl_scroll_to_body
import writer.shared.generated.resources.bl_scroll_to_notes
import writer.shared.generated.resources.bl_write_note
import writer.shared.generated.resources.bl_empty_content
import writer.shared.generated.resources.bl_favorite_star
import writer.shared.generated.resources.bl_five_diary_empty
import writer.shared.generated.resources.bl_five_diary_write_confirm
import writer.shared.generated.resources.bl_five_year_diary
import writer.shared.generated.resources.bl_next_older
import writer.shared.generated.resources.bl_no_diaries
import writer.shared.generated.resources.bl_no_diary_notes
import writer.shared.generated.resources.bl_no_routines
import writer.shared.generated.resources.bl_plan_no_content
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
import writer.shared.generated.resources.bl_write_action
import writer.shared.generated.resources.bl_write_today_diary
import writer.shared.generated.resources.bl_year_label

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

internal val DIARY_FULL_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofPattern("MMMM d, yyyy (EEEE)", Locale.getDefault())
    }

private val DIARY_FIVE_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("yyyy. M. d. (E)", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofPattern("yyyy-MM-dd (EEE)", Locale.getDefault())
    }

private val DIARY_DATE_DIALOG_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("yyyy년 M월 d일", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
    }

internal fun diaryLocalDate(post: PostRecord): LocalDate {
    val ts = if (post.calendarTime > 0L) post.calendarTime else post.createdTime
    return Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryListPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(state.diaries) {
        state.diaries.groupBy { diaryLocalDate(it).format(DIARY_MONTH_FMT) }
    }
    var pendingCreateDiaryDate by remember { mutableStateOf<LocalDate?>(null) }
    val listState = rememberLazyListState()
    var prevShowFiveYear by remember { mutableStateOf(state.showFiveYearDiary) }
    var prevFiveYearBaseDate by remember { mutableStateOf(state.fiveYearBaseDate) }
    LaunchedEffect(state.showFiveYearDiary, state.fiveYearBaseDate) {
        val turnedOn = state.showFiveYearDiary && !prevShowFiveYear
        val dateChanged = state.showFiveYearDiary && state.fiveYearBaseDate != prevFiveYearBaseDate
        prevShowFiveYear = state.showFiveYearDiary
        prevFiveYearBaseDate = state.fiveYearBaseDate
        if (turnedOn || dateChanged) {
            listState.animateScrollToItem(0)
        }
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
                CompactOutlinedInput(
                    value = state.diarySearchQuery,
                    onValueChange = {
                        state.diarySearchQuery = it
                        state.reloadDiaries()
                    },
                    placeholder = stringResource(Res.string.bl_search_diaries_hint),
                    showClearButton = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { state.openOrCreateDiary(LocalDate.now()) }) {
                    Text(stringResource(Res.string.bl_today_short), style = MaterialTheme.typography.labelSmall)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !state.diaryFavoriteOnly,
                    onClick = {
                        state.diaryFavoriteOnly = false
                        state.reloadDiaries()
                    },
                    label = { Text(stringResource(Res.string.bl_all_count, state.diaryTotalCount), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = state.diaryFavoriteOnly,
                    onClick = {
                        state.diaryFavoriteOnly = true
                        state.reloadDiaries()
                    },
                    label = { Text(stringResource(Res.string.bl_favorite_star), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = state.showFiveYearDiary,
                    onClick = { state.toggleFiveYearDiary() },
                    label = { Text(stringResource(Res.string.bl_five_year_diary), style = MaterialTheme.typography.labelSmall) },
                )
                if (state.showFiveYearDiary) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        TextButton(
                            onClick = { state.shiftFiveYearBaseDate(-1) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text("‹", style = MaterialTheme.typography.titleSmall)
                        }
                        TextButton(
                            onClick = { state.shiftFiveYearBaseDate(1) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text("›", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
        HorizontalDivider()

        if (state.diaries.isEmpty() && !state.showFiveYearDiary) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.bl_no_diaries), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.openOrCreateDiary(LocalDate.now()) }) {
                        Text(stringResource(Res.string.bl_write_today_diary))
                    }
                }
            }
        } else {
            InfiniteScrollEffect(
                listState = listState,
                hasMore = state.diariesHasMore,
                itemCount = state.diaries.size,
                onLoadMore = { state.loadMoreDiaries() },
            )
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                if (state.showFiveYearDiary && state.fiveYearDiaries.isNotEmpty()) {
                    val fiveEntries = state.fiveYearDiaries
                    item(key = "five_row_0") {
                        val (date, post) = fiveEntries[0]
                        FiveYearDiaryCard(
                            date = date,
                            post = post,
                            state = state,
                            isFullWidth = true,
                            onEmptyClick = { pendingCreateDiaryDate = date },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (fiveEntries.size >= 3) {
                        item(key = "five_row_1") {
                            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                                FiveYearDiaryCard(
                                    date = fiveEntries[1].first,
                                    post = fiveEntries[1].second,
                                    state = state,
                                    isFullWidth = false,
                                    onEmptyClick = { pendingCreateDiaryDate = fiveEntries[1].first },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                FiveYearDiaryCard(
                                    date = fiveEntries[2].first,
                                    post = fiveEntries[2].second,
                                    state = state,
                                    isFullWidth = false,
                                    onEmptyClick = { pendingCreateDiaryDate = fiveEntries[2].first },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    if (fiveEntries.size >= 5) {
                        item(key = "five_row_2") {
                            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                                FiveYearDiaryCard(
                                    date = fiveEntries[3].first,
                                    post = fiveEntries[3].second,
                                    state = state,
                                    isFullWidth = false,
                                    onEmptyClick = { pendingCreateDiaryDate = fiveEntries[3].first },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                FiveYearDiaryCard(
                                    date = fiveEntries[4].first,
                                    post = fiveEntries[4].second,
                                    state = state,
                                    isFullWidth = false,
                                    onEmptyClick = { pendingCreateDiaryDate = fiveEntries[4].first },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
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
                        val previewMarkdown = remember(diary.id, diary.text) {
                            normalizeLegacyMarkdownImagePaths(diary.text).trim()
                        }
                        val latestImage = remember(diary.id, diary.updatedTime, previewMarkdown) {
                            state.repository.latestPostImage(diary.type, diary.id)
                                ?.takeUnless { previewMarkdown.contains(it.name) }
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
                                        lineHeight = state.viewerLineHeight,
                                        fontFamily = state.viewerComposeFontFamily,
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
                if (state.diariesHasMore) {
                    item(key = "diaries_list_load_more") {
                        LoadMoreFooterItem(
                            isLoading = state.diariesLoadingMore,
                            onClick = { state.loadMoreDiaries() },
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

    pendingCreateDiaryDate?.let { targetDate ->
        val dateLabel = targetDate.format(DIARY_DATE_DIALOG_FMT)
        AlertDialog(
            onDismissRequest = { pendingCreateDiaryDate = null },
            title = { Text(dateLabel) },
            text = { Text(stringResource(Res.string.bl_five_diary_write_confirm, dateLabel)) },
            confirmButton = {
                Button(onClick = {
                    pendingCreateDiaryDate = null
                    state.createNewDiary(targetDate)
                }) {
                    Text(stringResource(Res.string.bl_write_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCreateDiaryDate = null }) {
                    Text(stringResource(Res.string.bl_cancel))
                }
            },
        )
    }
}

@Composable
private fun FiveYearDiaryCard(
    date: LocalDate,
    post: PostRecord?,
    state: BookLifeAppState,
    isFullWidth: Boolean,
    onEmptyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val selected = post != null && state.selectedDiary?.id == post.id
    val isToday = date == LocalDate.now()
    val backgroundColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        isToday -> if (isDark) Color(0xFF3E3820) else Color(0xFFFFF9C4)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val dateLabel = date.format(DIARY_FIVE_FMT)
    val previewMarkdown = if (post != null) {
        remember(post.id, post.text) {
            normalizeLegacyMarkdownImagePaths(post.text).trim()
        }
    } else {
        ""
    }
    val latestImage = if (post != null) {
        remember(post.id, post.updatedTime, previewMarkdown) {
            state.repository.latestPostImage(post.type, post.id)
                ?.takeUnless { previewMarkdown.contains(it.name) }
        }
    } else {
        null
    }
    val diaryImagesDir = if (post != null) {
        remember(post.id, post.type) {
            File(state.repository.imagesRootDir, post.postDir)
        }
    } else {
        null
    }
    val onClick = {
        if (post != null) state.selectDiary(post) else onEmptyClick()
    }

    Column(
        modifier = modifier
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = if (isFullWidth) 14.dp else 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (post?.favorite == true) {
                Text("★", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (post == null) {
            Text(
                text = stringResource(Res.string.bl_five_diary_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            if (latestImage != null) {
                AsyncImage(
                    model = latestImage,
                    contentDescription = latestImage.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isFullWidth) 100.dp else 72.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            }
            if (post.title.isNotBlank()) {
                Text(
                    text = post.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (previewMarkdown.isNotBlank() && diaryImagesDir != null) {
                HyphenViewer(
                    markdown = previewMarkdown,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = if (isFullWidth) 4 else 5,
                    expandable = false,
                    textStyle = TextStyle(
                        fontSize = 12.sp,
                        lineHeight = state.viewerLineHeight,
                        fontFamily = state.viewerComposeFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    styleConfig = bookLineViewerStyleConfig(),
                    imageConfig = HyphenImageConfig(baseDir = diaryImagesDir),
                    onClick = { onClick() },
                )
            } else if (post.title.isBlank()) {
                Text(
                    text = stringResource(Res.string.bl_empty_content),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
    var tagDraft by remember(diary.id) { mutableStateOf(diary.tag.trim()) }
    val hyphenState = remember(diary.id) {
        createBookLineHyphenState().apply { setMarkdown(normalizeLegacyMarkdownImagePaths(diary.text)) }
    }
    var lastSavedTitle by remember(diary.id) { mutableStateOf(diary.title) }
    var lastSavedTag by remember(diary.id) { mutableStateOf(diary.tag.trim()) }
    var lastSavedMarkdown by remember(diary.id) { mutableStateOf(hyphenState.toMarkdownClean()) }
    var isRawMode by remember(diary.id) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = normalizeLegacyMarkdownImagePaths(diary.text))
    var dirtyCounter by remember(diary.id) { mutableStateOf(0) }
    val bodyScrollState = remember(diary.id) { ScrollState(0) }
    var notesSectionY by remember(diary.id) { mutableStateOf(0) }
    val coroutineScope = rememberCoroutineScope()
    var lightboxImageFile by remember(diary.id) { mutableStateOf<File?>(null) }
    var editingNote by remember(diary.id) { mutableStateOf<CommentRecord?>(null) }
    var showNewNoteDialog by remember(diary.id) { mutableStateOf(false) }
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

    val currentMarkdown = remember(diary.id, dirtyCounter, isRawMode) {
        if (isRawMode) rawTextFieldState.text.toString() else hyphenState.toMarkdownClean()
    }
    val normalizedTag = BookLifeConst.normalizePostTagDbValue(tagDraft)
    val normalizedLastSavedTag = BookLifeConst.normalizePostTagDbValue(lastSavedTag)
    val isDirty = titleDraft != lastSavedTitle ||
        currentMarkdown != lastSavedMarkdown ||
        normalizedTag != normalizedLastSavedTag

    val saveNow: () -> Unit = {
        val mdToSave = if (isRawMode) rawTextFieldState.text.toString() else hyphenState.toMarkdownClean()
        val tagToSave = BookLifeConst.normalizePostTagDbValue(tagDraft)
        val prevTag = BookLifeConst.normalizePostTagDbValue(lastSavedTag)
        if (mdToSave != lastSavedMarkdown || titleDraft != lastSavedTitle || tagToSave != prevTag) {
            state.saveDiary(diary.id, titleDraft, mdToSave, tag = tagDraft)
            lastSavedTitle = titleDraft
            lastSavedMarkdown = mdToSave
            lastSavedTag = tagToSave.trim()
            tagDraft = tagToSave.trim()
            if (isRawMode) {
                hyphenState.rawInitialMarkdown = mdToSave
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
        dirtyCounter++
    }
    val currentSaveNow by rememberUpdatedState(saveNow)
    val currentDiscardNow by rememberUpdatedState(discardNow)

    LaunchedEffect(diary.id, isDirty) {
        state.hasUnsavedPostChanges = isDirty
    }

    DisposableEffect(diary.id) {
        state.registerEditorDirtyHandlers(
            onSave = { currentSaveNow() },
            onDiscard = { currentDiscardNow() },
        )
        onDispose {
            state.clearEditorDirtyHandlers()
        }
    }

    val currentIndex = state.diaries.indexOfFirst { it.id == diary.id }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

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
        // Header with top-right compact actions + date + title
        val compactActionPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
        Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        enabled = currentIndex > 0,
                        onClick = { if (currentIndex > 0) state.selectDiary(state.diaries[currentIndex - 1]) },
                        contentPadding = compactActionPadding,
                        modifier = Modifier.heightIn(min = 26.dp),
                    ) { Text(stringResource(Res.string.bl_prev_latest)) }
                    TextButton(
                        enabled = currentIndex in 0 until state.diaries.lastIndex,
                        onClick = {
                            if (currentIndex in 0 until state.diaries.lastIndex) {
                                state.selectDiary(state.diaries[currentIndex + 1])
                            }
                        },
                        contentPadding = compactActionPadding,
                        modifier = Modifier.heightIn(min = 26.dp),
                    ) { Text(stringResource(Res.string.bl_next_older)) }
                    TextButton(
                        onClick = {
                            state.repository.togglePostFavorite(diary.id, !diary.favorite)
                            state.reloadDiaries()
                        },
                        contentPadding = compactActionPadding,
                        modifier = Modifier.heightIn(min = 26.dp),
                    ) {
                        Text(if (diary.favorite) "★" else "☆")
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
                        onClick = { showDeleteDiaryConfirm = true },
                        contentPadding = compactActionPadding,
                        modifier = Modifier.heightIn(min = 26.dp),
                    ) {
                        Text(stringResource(Res.string.bl_delete), color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(
                        onClick = { state.showDiaryInspector = !state.showDiaryInspector },
                        contentPadding = compactActionPadding,
                        modifier = Modifier.heightIn(min = 26.dp),
                    ) {
                        Text(
                            text = "◨",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (state.showDiaryInspector) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = diaryLocalDate(diary).format(DIARY_FULL_FMT),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                )
                PostTitleInputField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    placeholder = stringResource(Res.string.bl_diary_title_hint),
                    textStyle = MaterialTheme.typography.titleSmall.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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
                label = stringResource(Res.string.bl_scroll_to_notes, comments.size),
                isDown = true,
                enabled = comments.isNotEmpty(),
                onClick = {
                    coroutineScope.launch {
                        bodyScrollState.animateScrollTo(notesSectionY)
                    }
                },
            )
            NoteDateSortIconButton(
                currentOrder = state.diaryNoteSortOrder,
                onSelectOrder = { state.diaryNoteSortOrder = it },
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

        val sortedComments = remember(comments, state.diaryNoteSortOrder) {
            comments.sortedByNoteDateOrder(state.diaryNoteSortOrder)
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(bodyScrollState),
            ) {
                // Diary Body Editor Card (same bordered style as note composer)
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
                                    onMarkdownChange = { dirtyCounter++ },
                                )
                            },
                            imageConfig = imageConfig,
                            linkConfig = linkConfig,
                            autoHeight = true,
                            minHeight = 160.dp,
                            textSizePreset = state.editorTextSizePreset,
                            lineHeight = state.editorLineHeight,
                            fontFamily = state.editorComposeFontFamily,
                            onMarkdownChange = { dirtyCounter++ },
                        )
                    }
                }
                HorizontalDivider()
                DiaryPlanningSections(
                    diary = diary,
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                )
                HorizontalDivider()

                // Diary Notes & Routine Logs Section (below planning sections)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { notesSectionY = it.positionInParent().y.toInt() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.bl_tab_diary_notes, comments.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (sortedComments.isEmpty()) {
                        Text(
                            stringResource(Res.string.bl_no_diary_notes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        sortedComments.forEach { comment ->
                            key(comment.id) {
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
                                val routineColorInt = routineInfo?.color ?: 0
                                val hasRoutineColor = isRoutine && routineColorInt != 0

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (hasRoutineColor) {
                                        Color(routineColorInt).copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = if (hasRoutineColor) {
                                        BorderStroke(1.dp, Color(routineColorInt).copy(alpha = 0.45f))
                                    } else {
                                        null
                                    },
                                    tonalElevation = if (hasRoutineColor) 0.dp else 1.dp,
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
                                            if (!isRoutine) {
                                                Text(
                                                    text = if (comment.isFavorite) "★" else "☆",
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .clickable {
                                                            state.repository.toggleCommentFavorite(comment.id, !comment.isFavorite)
                                                            state.selectDiary(diary)
                                                        }
                                                        .padding(horizontal = 6.dp),
                                                )
                                            }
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
                                                        diary.type,
                                                        diary.id,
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

        var imageRefreshTick by remember(diary.id) { mutableStateOf(0) }
        lightboxImageFile?.let { imgFile ->
            val entries = remember(postImagesDir, diary.title, imgFile, imageRefreshTick) {
                listPostImageEntries(postImagesDir, diary.title.ifBlank { diaryLocalDate(diary).format(DIARY_FULL_FMT) }, fallbackFile = imgFile)
            }
            ImageLightboxWindow(
                entries = entries,
                currentFile = imgFile,
                onSelectFile = { lightboxImageFile = it },
                onClose = { lightboxImageFile = null },
                onDeleteFile = { fileToDelete ->
                    runCatching { fileToDelete.delete() }
                    imageRefreshTick++
                    state.reloadDiaries()
                },
            )
        }

        if (showNewNoteDialog) {
            val newNoteState = remember(diary.id) { createBookLineHyphenState() }
            var newNoteDirtyCounter by remember(diary.id) { mutableStateOf(0) }
            var newNoteImageFile by remember(diary.id) { mutableStateOf<File?>(null) }
            val newNoteScroll = rememberScrollState()
            val canSaveNewNote = remember(newNoteDirtyCounter, newNoteImageFile) {
                newNoteState.toMarkdownClean().isNotBlank() || newNoteImageFile != null
            }
            val saveNewNote: () -> Unit = {
                val mdToSave = newNoteState.toMarkdownClean().trim()
                val savedFilename = newNoteImageFile?.let {
                    state.repository.copyImageToPostDir(diary.type, diary.id, it)
                }
                if (mdToSave.isNotBlank() || savedFilename != null) {
                    state.repository.createDiaryNote(diary, mdToSave, savedFilename)
                    state.selectDiary(diary, force = true)
                    showNewNoteDialog = false
                }
            }

            ResizableBookLifeDialogWindow(
                title = stringResource(Res.string.bl_new_diary_note_title),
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
                            hintText = stringResource(Res.string.bl_diary_note_hint),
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

        if (showDeleteDiaryConfirm) {
            DeleteConfirmDialog(
                title = stringResource(Res.string.bl_delete_diary_title),
                message = stringResource(Res.string.bl_delete_diary_msg, diaryLocalDate(diary).format(DIARY_FULL_FMT)),
                onConfirm = {
                    showDeleteDiaryConfirm = false
                    state.clearEditorDirtyHandlers()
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
    val itemList = diaryInfo.itemList.orEmpty()
    val checkList = diaryInfo.checkList.orEmpty()
    var showManageRoutinesDialog by remember { mutableStateOf(false) }
    var showManageDiaryTemplateDialog by remember { mutableStateOf(false) }
    var itemValuesDraft by remember(diary.id, diary.info) {
        mutableStateOf(itemList.map { it.value })
    }

    LaunchedEffect(diary.id, itemValuesDraft) {
        if (itemValuesDraft.size != itemList.size) return@LaunchedEffect
        val changed = itemValuesDraft.indices.any { idx -> itemValuesDraft[idx] != itemList[idx].value }
        if (!changed) return@LaunchedEffect
        delay(450)
        val updatedItems = itemList.mapIndexed { idx, item ->
            item.copy(value = itemValuesDraft.getOrElse(idx) { item.value })
        }
        state.repository.updateDiaryInfo(diary.id, diaryInfo.copy(itemList = updatedItems))
        state.reloadDiaries()
    }

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        val compactBtnPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
        Column(
            modifier = modifier
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(Res.string.bl_routine_checklist_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            HorizontalDivider()

            // 1. Custom Items (DiaryInfo.itemList)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.bl_diary_custom_items_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { showManageDiaryTemplateDialog = true },
                    contentPadding = compactBtnPadding,
                    modifier = Modifier.heightIn(min = 24.dp),
                ) {
                    Text(stringResource(Res.string.bl_routine_manage), style = MaterialTheme.typography.labelSmall)
                }
            }
            if (itemList.isEmpty()) {
                Text(
                    stringResource(Res.string.bl_no_custom_items),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemList.forEachIndexed { idx, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(3f),
                            )
                            CompactOutlinedInput(
                                value = itemValuesDraft.getOrElse(idx) { item.value },
                                onValueChange = { next ->
                                    itemValuesDraft = itemValuesDraft.toMutableList().also { list ->
                                        if (idx in list.indices) list[idx] = next
                                    }
                                },
                                placeholder = stringResource(Res.string.bl_item_value_hint),
                                modifier = Modifier.weight(2f),
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // 2. Daily Checklist (DiaryInfo.checkList)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.bl_today_checklist_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { showManageDiaryTemplateDialog = true },
                    contentPadding = compactBtnPadding,
                    modifier = Modifier.heightIn(min = 24.dp),
                ) {
                    Text(stringResource(Res.string.bl_routine_manage), style = MaterialTheme.typography.labelSmall)
                }
            }
            if (checkList.isEmpty()) {
                Text(
                    stringResource(Res.string.bl_no_checklist_items),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    checkList.forEachIndexed { idx, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val updated = checkList.mapIndexed { i, it ->
                                        if (i == idx) it.copy(done = !item.done) else it
                                    }
                                    state.repository.updateDiaryInfo(diary.id, diaryInfo.copy(checkList = updated))
                                    state.reloadDiaries()
                                }
                                .padding(vertical = 2.dp),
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
                                modifier = Modifier.size(20.dp),
                            )
                            Text(item.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            HorizontalDivider()

            // 3. Quick routine logger (TYPE_ROUTINE)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.bl_routine_logs_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { showManageRoutinesDialog = true },
                    contentPadding = compactBtnPadding,
                    modifier = Modifier.heightIn(min = 24.dp),
                ) {
                    Text(stringResource(Res.string.bl_routine_manage), style = MaterialTheme.typography.labelSmall)
                }
            }

            if (state.routines.isEmpty()) {
                Text(stringResource(Res.string.bl_no_routines), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.routines.forEach { routine ->
                        val routineColorInt = routine.favoriteValue.toInt()
                        val hasRoutineColor = routineColorInt != 0
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasRoutineColor) {
                                Color(routineColorInt).copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = if (hasRoutineColor) {
                                BorderStroke(1.dp, Color(routineColorInt).copy(alpha = 0.35f))
                            } else {
                                null
                            },
                            tonalElevation = if (hasRoutineColor) 0.dp else 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (routineColorInt != 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(routineColorInt)),
                                        )
                                    }
                                    Text(
                                        routine.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = {
                                            state.repository.createRoutineNote(diary, routine)
                                            state.selectDiary(diary)
                                        },
                                        contentPadding = compactBtnPadding,
                                        modifier = Modifier.heightIn(min = 24.dp),
                                    ) {
                                        Text(stringResource(Res.string.bl_record_action), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                val tags = routine.value.split(' ').filter { it.isNotBlank() }
                                if (tags.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        tags.forEach { tag ->
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    state.repository.createRoutineNote(diary, routine, tag = tag)
                                                    state.selectDiary(diary)
                                                },
                                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.heightIn(min = 26.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManageDiaryTemplateDialog) {
        val initialTemplate = remember(diary.id, diary.info) {
            val savedTemplate = state.repository.getDiaryTemplate()
            DiaryInfoData(
                itemList = if (itemList.isNotEmpty()) itemList else savedTemplate?.itemList.orEmpty(),
                checkList = if (checkList.isNotEmpty()) checkList else savedTemplate?.checkList.orEmpty(),
            )
        }
        DiaryTemplateManageDialog(
            initialInfo = initialTemplate,
            onSave = { updatedInfo, applyToNewDiaries ->
                state.repository.updateDiaryInfo(diary.id, updatedInfo)
                if (applyToNewDiaries) {
                    state.repository.saveDiaryTemplate(updatedInfo)
                }
                state.reloadDiaries()
                showManageDiaryTemplateDialog = false
            },
            onDismiss = { showManageDiaryTemplateDialog = false },
        )
    }

    if (showManageRoutinesDialog) {
        RoutineManageDialog(
            routines = state.routines,
            onAdd = { name, tags, colorInt ->
                state.repository.createRoutine(name, tags, colorInt)
                state.routines = state.repository.listRoutines()
                state.refreshPendingSyncCount()
            },
            onUpdate = { id, name, tags, colorInt ->
                state.repository.updateRoutine(id, name, tags, colorInt)
                state.routines = state.repository.listRoutines()
                state.refreshPendingSyncCount()
            },
            onDelete = { id ->
                state.repository.deleteRoutine(id)
                state.routines = state.repository.listRoutines()
                state.refreshPendingSyncCount()
            },
            onMove = { id, targetIndex ->
                state.routines = state.repository.moveRoutine(id, targetIndex)
                state.refreshPendingSyncCount()
            },
            onDismiss = { showManageRoutinesDialog = false },
        )
    }
}

private data class EditableDiaryItem(val rowId: Long, val data: DiaryItemData)
private data class EditableCheckItem(val rowId: Long, val data: DiaryCheckItemData)

@Composable
internal fun DragHandleDots(modifier: Modifier = Modifier) {
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    Column(
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                Box(modifier = Modifier.size(3.dp).background(dotColor, CircleShape))
                Box(modifier = Modifier.size(3.dp).background(dotColor, CircleShape))
            }
        }
    }
}

@Composable
internal fun <T> DragReorderColumn(
    items: List<T>,
    itemKey: (T) -> Any,
    spacing: Dp = 6.dp,
    modifier: Modifier = Modifier,
    onMove: (from: Int, to: Int) -> Unit,
    onDragEnd: ((movedKey: Any, startIndex: Int, finalIndex: Int) -> Unit)? = null,
    rowContent: @Composable (index: Int, item: T, isDragging: Boolean, dragHandleModifier: Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val spacingPx = with(density) { spacing.toPx() }
    val latestItems by rememberUpdatedState(items)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val itemHeights = remember { mutableStateMapOf<Any, Int>() }
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        items.forEachIndexed { idx, item ->
            val currentKey = itemKey(item)
            key(currentKey) {
                val isDragging = draggingKey == currentKey
                val handleModifier = Modifier.pointerInput(currentKey) {
                    var activeStartIndex = -1
                    var activeIndex = -1
                    detectDragGestures(
                        onDragStart = {
                            val start = latestItems.indexOfFirst { itemKey(it) == currentKey }
                            if (start >= 0) {
                                activeStartIndex = start
                                activeIndex = start
                                draggingKey = currentKey
                                dragOffsetY = 0f
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (activeIndex < 0) return@detectDragGestures
                            change.consume()
                            dragOffsetY += dragAmount.y
                            val curList = latestItems
                            if (activeIndex + 1 in curList.indices) {
                                val nextKey = itemKey(curList[activeIndex + 1])
                                val threshold = ((itemHeights[nextKey] ?: 40) + spacingPx) / 2f
                                if (dragOffsetY > threshold) {
                                    latestOnMove(activeIndex, activeIndex + 1)
                                    dragOffsetY -= (itemHeights[nextKey] ?: 40) + spacingPx
                                    activeIndex += 1
                                    return@detectDragGestures
                                }
                            }
                            if (activeIndex - 1 in curList.indices) {
                                val prevKey = itemKey(curList[activeIndex - 1])
                                val threshold = ((itemHeights[prevKey] ?: 40) + spacingPx) / 2f
                                if (dragOffsetY < -threshold) {
                                    latestOnMove(activeIndex, activeIndex - 1)
                                    dragOffsetY += (itemHeights[prevKey] ?: 40) + spacingPx
                                    activeIndex -= 1
                                }
                            }
                        },
                        onDragEnd = {
                            val start = activeStartIndex
                            val end = activeIndex
                            activeStartIndex = -1
                            activeIndex = -1
                            draggingKey = null
                            dragOffsetY = 0f
                            if (start >= 0 && end >= 0 && start != end) {
                                latestOnDragEnd?.invoke(currentKey, start, end)
                            }
                        },
                        onDragCancel = {
                            activeStartIndex = -1
                            activeIndex = -1
                            draggingKey = null
                            dragOffsetY = 0f
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            shadowElevation = if (isDragging) 6f else 0f
                            alpha = if (isDragging) 0.92f else 1f
                        }
                        .onSizeChanged { itemHeights[currentKey] = it.height },
                ) {
                    rowContent(idx, item, isDragging, handleModifier)
                }
            }
        }
    }
}

private val ROUTINE_COLOR_PALETTE: List<Int> = listOf(
    0, // None (transparent)
    0xFF4A90E2.toInt(),
    0xFF5C6BC0.toInt(),
    0xFF7E57C2.toInt(),
    0xFFEC407A.toInt(),
    0xFFEF5350.toInt(),
    0xFFFF7043.toInt(),
    0xFFFFA726.toInt(),
    0xFFFFCA28.toInt(),
    0xFF66BB6A.toInt(),
    0xFF26A69A.toInt(),
    0xFF26C6DA.toInt(),
    0xFF8D6E63.toInt(),
    0xFF78909C.toInt(),
)

@Composable
private fun RoutineManageDialog(
    routines: List<SettingRecord>,
    onAdd: (name: String, tags: String, colorInt: Int) -> Unit,
    onUpdate: (id: Long, name: String, tags: String, colorInt: Int) -> Unit,
    onDelete: (id: Long) -> Unit,
    onMove: (id: Long, targetIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var orderedRoutines by remember(routines) { mutableStateOf(routines) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<SettingRecord?>(null) }
    var deletingRoutine by remember { mutableStateOf<SettingRecord?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.bl_routine_manage_title),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { showAddDialog = true }) {
                    Text(stringResource(Res.string.bl_add_routine_short))
                }
            }
        },
        text = {
            if (routines.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.bl_no_routines),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                DragReorderColumn(
                    items = orderedRoutines,
                    itemKey = { it.id },
                    spacing = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    onMove = { from, to ->
                        orderedRoutines = orderedRoutines.toMutableList().also { list ->
                            val moved = list.removeAt(from)
                            list.add(to, moved)
                        }
                    },
                    onDragEnd = { movedKey, _, finalIndex ->
                        onMove(movedKey as Long, finalIndex)
                    },
                ) { _, routine, isDragging, dragHandleModifier ->
                    val colorInt = routine.favoriteValue.toInt()
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        tonalElevation = if (isDragging) 4.dp else 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DragHandleDots(modifier = dragHandleModifier)
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (colorInt != 0) Color(colorInt) else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (colorInt != 0) Color.Black.copy(alpha = 0.15f) else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape,
                                    ),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = routine.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (routine.value.isNotBlank()) {
                                    Text(
                                        text = routine.value,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            TextButton(onClick = { editingRoutine = routine }) {
                                Text(stringResource(Res.string.bl_edit), style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { deletingRoutine = routine }) {
                                Text(
                                    stringResource(Res.string.bl_delete),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(Res.string.bl_close))
            }
        },
    )

    if (showAddDialog) {
        RoutineEditorDialog(
            title = stringResource(Res.string.bl_add_routine_title),
            confirmLabel = stringResource(Res.string.bl_add),
            initialName = "",
            initialTags = "",
            initialColorInt = ROUTINE_COLOR_PALETTE[1],
            onConfirm = { name, tags, colorInt ->
                onAdd(name, tags, colorInt)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    editingRoutine?.let { target ->
        RoutineEditorDialog(
            title = stringResource(Res.string.bl_edit_routine_title),
            confirmLabel = stringResource(Res.string.bl_save),
            initialName = target.name,
            initialTags = target.value,
            initialColorInt = target.favoriteValue.toInt(),
            onConfirm = { name, tags, colorInt ->
                onUpdate(target.id, name, tags, colorInt)
                editingRoutine = null
            },
            onDismiss = { editingRoutine = null },
        )
    }

    deletingRoutine?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingRoutine = null },
            title = { Text(stringResource(Res.string.bl_delete)) },
            text = { Text(stringResource(Res.string.bl_delete_routine_msg, target.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target.id)
                        deletingRoutine = null
                    },
                ) {
                    Text(stringResource(Res.string.bl_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRoutine = null }) {
                    Text(stringResource(Res.string.bl_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineEditorDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialTags: String,
    initialColorInt: Int,
    onConfirm: (name: String, tags: String, colorInt: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var tags by remember(initialTags) { mutableStateOf(initialTags) }
    var selectedColorInt by remember(initialColorInt) { mutableStateOf(initialColorInt) }

    val palette = remember(initialColorInt) {
        if (initialColorInt != 0 && initialColorInt !in ROUTINE_COLOR_PALETTE) {
            listOf(initialColorInt) + ROUTINE_COLOR_PALETTE
        } else {
            ROUTINE_COLOR_PALETTE
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.bl_routine_name_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text(stringResource(Res.string.bl_routine_tags_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(Res.string.bl_routine_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    palette.forEach { colorInt ->
                        val isSelected = selectedColorInt == colorInt
                        val isNone = colorInt == 0
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (isNone) MaterialTheme.colorScheme.surfaceVariant else Color(colorInt))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                )
                                .clickable { selectedColorInt = colorInt },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNone) MaterialTheme.colorScheme.onSurface else Color.White,
                                )
                            } else if (isNone) {
                                Text(
                                    text = "∅",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim(), tags.trim(), selectedColorInt) },
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.bl_cancel))
            }
        },
    )
}

@Composable
private fun DiaryTemplateManageDialog(
    initialInfo: DiaryInfoData,
    onSave: (updatedInfo: DiaryInfoData, applyToNewDiaries: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var nextRowId by remember(initialInfo) {
        mutableStateOf(
            (initialInfo.itemList?.size ?: 0).toLong() + (initialInfo.checkList?.size ?: 0).toLong() + 1L,
        )
    }
    var items by remember(initialInfo) {
        mutableStateOf(
            initialInfo.itemList.orEmpty().mapIndexed { idx, data ->
                EditableDiaryItem(rowId = idx + 1L, data = data)
            },
        )
    }
    var checks by remember(initialInfo) {
        val offset = (initialInfo.itemList?.size ?: 0).toLong()
        mutableStateOf(
            initialInfo.checkList.orEmpty().mapIndexed { idx, data ->
                EditableCheckItem(rowId = offset + idx + 1L, data = data)
            },
        )
    }
    var applyToNewDiaries by remember { mutableStateOf(true) }

    ResizableBookLifeDialogWindow(
        title = stringResource(Res.string.bl_diary_custom_manage_title),
        prefKeyPrefix = "dialog_diary_custom_manage",
        defaultWidth = 620.dp,
        defaultHeight = 540.dp,
        minWidth = 460.dp,
        minHeight = 380.dp,
        onCloseRequest = onDismiss,
        actions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Checkbox(
                    checked = applyToNewDiaries,
                    onCheckedChange = { applyToNewDiaries = it },
                )
                Text(
                    text = stringResource(Res.string.bl_apply_on_new_diary),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable { applyToNewDiaries = !applyToNewDiaries },
                )
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.bl_cancel))
            }
            Button(
                onClick = {
                    val cleanedItems = items
                        .map { it.data.copy(name = it.data.name.trim(), value = it.data.value.trim(), size = it.data.size.coerceIn(1, 50)) }
                        .filter { it.name.isNotEmpty() }
                    val cleanedChecks = checks
                        .map { it.data.copy(name = it.data.name.trim()) }
                        .filter { it.name.isNotEmpty() }
                    onSave(
                        DiaryInfoData(
                            itemList = cleanedItems,
                            checkList = cleanedChecks,
                        ),
                        applyToNewDiaries,
                    )
                },
            ) {
                Text(stringResource(Res.string.bl_save))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Section 1: Custom Items
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.bl_diary_custom_items_header),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        val rowId = nextRowId++
                        items = items + EditableDiaryItem(rowId, DiaryItemData(name = "", value = "", size = 5))
                    },
                ) {
                    Text(stringResource(Res.string.bl_add_custom_item), style = MaterialTheme.typography.labelSmall)
                }
            }
            if (items.isEmpty()) {
                Text(
                    text = stringResource(Res.string.bl_no_custom_items),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                DragReorderColumn(
                    items = items,
                    itemKey = { it.rowId },
                    spacing = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onMove = { from, to ->
                        items = items.toMutableList().also { list ->
                            val moved = list.removeAt(from)
                            list.add(to, moved)
                        }
                    },
                ) { idx, entry, _, dragHandleModifier ->
                    val item = entry.data
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DragHandleDots(modifier = dragHandleModifier)
                        CompactOutlinedInput(
                            value = item.name,
                            onValueChange = { next ->
                                items = items.toMutableList().also { it[idx] = entry.copy(data = item.copy(name = next)) }
                            },
                            placeholder = stringResource(Res.string.bl_item_name_hint),
                            modifier = Modifier.weight(1.3f),
                        )
                        CompactOutlinedInput(
                            value = item.value,
                            onValueChange = { next ->
                                items = items.toMutableList().also { it[idx] = entry.copy(data = item.copy(value = next)) }
                            },
                            placeholder = stringResource(Res.string.bl_item_value_hint),
                            modifier = Modifier.weight(1.2f),
                        )
                        CompactOutlinedInput(
                            value = item.size.toString(),
                            onValueChange = { next ->
                                val parsed = next.filter(Char::isDigit).toIntOrNull() ?: 5
                                items = items.toMutableList().also { it[idx] = entry.copy(data = item.copy(size = parsed)) }
                            },
                            placeholder = stringResource(Res.string.bl_item_size_hint),
                            modifier = Modifier.width(56.dp),
                        )
                        TextButton(
                            onClick = {
                                items = items.toMutableList().also { list -> list.removeAll { it.rowId == entry.rowId } }
                            },
                        ) {
                            Text(
                                stringResource(Res.string.bl_delete),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // Section 2: Daily Checklist
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.bl_today_checklist_header),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        val rowId = nextRowId++
                        checks = checks + EditableCheckItem(rowId, DiaryCheckItemData(name = "", done = false))
                    },
                ) {
                    Text(stringResource(Res.string.bl_add_checklist_item), style = MaterialTheme.typography.labelSmall)
                }
            }
            if (checks.isEmpty()) {
                Text(
                    text = stringResource(Res.string.bl_no_checklist_items),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                DragReorderColumn(
                    items = checks,
                    itemKey = { it.rowId },
                    spacing = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onMove = { from, to ->
                        checks = checks.toMutableList().also { list ->
                            val moved = list.removeAt(from)
                            list.add(to, moved)
                        }
                    },
                ) { idx, entry, _, dragHandleModifier ->
                    val item = entry.data
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DragHandleDots(modifier = dragHandleModifier)
                        Checkbox(
                            checked = item.done,
                            onCheckedChange = { checked ->
                                checks = checks.toMutableList().also { it[idx] = entry.copy(data = item.copy(done = checked)) }
                            },
                        )
                        CompactOutlinedInput(
                            value = item.name,
                            onValueChange = { next ->
                                checks = checks.toMutableList().also { it[idx] = entry.copy(data = item.copy(name = next)) }
                            },
                            placeholder = stringResource(Res.string.bl_add_item_hint),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                checks = checks.toMutableList().also { list -> list.removeAll { it.rowId == entry.rowId } }
                            },
                        ) {
                            Text(
                                stringResource(Res.string.bl_delete),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryPlanningSections(
    diary: PostRecord,
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val diaryDate = remember(diary.id, diary.calendarTime, diary.createdTime) { diaryLocalDate(diary) }
    val locale = Locale.getDefault()
    val diaryWeek = remember(diaryDate, locale) {
        diaryDate.get(WeekFields.of(locale).weekOfYear())
    }
    var refreshNonce by remember(diary.id) { mutableStateOf(0) }
    var editingItem by remember(diary.id) { mutableStateOf<PlanSectionItem?>(null) }

    val missionText = remember(diary.id, diaryDate, refreshNonce) {
        state.repository.getMissionStatement()
    }
    val planning = remember(diary.id, diaryDate, diaryWeek, refreshNonce) {
        state.repository.getPlanning(diaryDate.year, diaryDate.monthValue, diaryWeek)
    }

    val missionItem = remember(missionText) {
        PlanSectionItem(
            id = "mission",
            type = PlanTab.MISSION,
            year = 0,
            content = missionText,
        )
    }
    val annualItem = remember(diaryDate.year, planning.annual) {
        PlanSectionItem(
            id = "annual_${diaryDate.year}",
            type = PlanTab.ANNUAL,
            year = diaryDate.year,
            content = planning.annual,
        )
    }
    val monthlyItem = remember(diaryDate.year, diaryDate.monthValue, planning.monthly) {
        PlanSectionItem(
            id = "monthly_${diaryDate.year}_${diaryDate.monthValue}",
            type = PlanTab.MONTHLY,
            year = diaryDate.year,
            month = diaryDate.monthValue,
            content = planning.monthly,
        )
    }
    val weeklyItem = remember(diaryDate.year, diaryDate.monthValue, diaryWeek, planning.weekly) {
        PlanSectionItem(
            id = "weekly_${diaryDate.year}_$diaryWeek",
            type = PlanTab.WEEKLY,
            year = diaryDate.year,
            month = diaryDate.monthValue,
            week = diaryWeek,
            content = planning.weekly,
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CollapsiblePlanCard(
            title = planSectionTitle(missionItem, locale),
            content = missionItem.content,
            expanded = state.showDiaryMission,
            lineHeight = state.viewerLineHeight,
            fontFamily = state.viewerComposeFontFamily,
            onToggle = { state.showDiaryMission = !state.showDiaryMission },
            onClickContent = { editingItem = missionItem },
        )
        CollapsiblePlanCard(
            title = planSectionTitle(annualItem, locale),
            content = annualItem.content,
            expanded = state.showDiaryAnnual,
            lineHeight = state.viewerLineHeight,
            fontFamily = state.viewerComposeFontFamily,
            onToggle = { state.showDiaryAnnual = !state.showDiaryAnnual },
            onClickContent = { editingItem = annualItem },
        )
        CollapsiblePlanCard(
            title = planSectionTitle(monthlyItem, locale),
            content = monthlyItem.content,
            expanded = state.showDiaryMonthly,
            lineHeight = state.viewerLineHeight,
            fontFamily = state.viewerComposeFontFamily,
            onToggle = { state.showDiaryMonthly = !state.showDiaryMonthly },
            onClickContent = { editingItem = monthlyItem },
        )
        CollapsiblePlanCard(
            title = planSectionTitle(weeklyItem, locale),
            content = weeklyItem.content,
            expanded = state.showDiaryWeekly,
            lineHeight = state.viewerLineHeight,
            fontFamily = state.viewerComposeFontFamily,
            onToggle = { state.showDiaryWeekly = !state.showDiaryWeekly },
            onClickContent = { editingItem = weeklyItem },
        )
    }

    val target = editingItem
    if (target != null) {
        val dialogTitle = when (target.type) {
            PlanTab.MISSION, PlanTab.ANNUAL -> planSectionTitle(target, locale)
            PlanTab.MONTHLY, PlanTab.WEEKLY -> "${stringResource(Res.string.bl_year_label, target.year)} ${planSectionTitle(target, locale)}"
        }
        PlanSectionEditDialog(
            item = target,
            title = dialogTitle,
            hint = planSectionHint(target),
            state = state,
            onDismiss = { editingItem = null },
            onSaved = { newMarkdown ->
                when (target.type) {
                    PlanTab.MISSION -> state.repository.saveMissionStatement(newMarkdown)
                    PlanTab.ANNUAL -> state.repository.saveAnnualPlanning(target.year, newMarkdown)
                    PlanTab.MONTHLY -> state.repository.saveMonthlyPlanning(target.year, target.month, newMarkdown)
                    PlanTab.WEEKLY -> state.repository.saveWeeklyPlanning(target.year, target.week, newMarkdown)
                }
                editingItem = null
                refreshNonce++
                state.refreshPendingSyncCount()
            },
        )
    }
}

@Composable
private fun CollapsiblePlanCard(
    title: String,
    content: String,
    expanded: Boolean,
    lineHeight: TextUnit,
    fontFamily: FontFamily,
    onToggle: () -> Unit,
    onClickContent: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (expanded) "▾" else "▸",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClickContent)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    val trimmed = content.trim()
                    if (trimmed.isNotEmpty()) {
                        HyphenViewer(
                            markdown = trimmed,
                            modifier = Modifier.fillMaxWidth(),
                            expandable = false,
                            textStyle = TextStyle(
                                fontSize = 14.sp,
                                lineHeight = lineHeight,
                                fontFamily = fontFamily,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            styleConfig = bookLineViewerStyleConfig(),
                            onClick = onClickContent,
                        )
                    } else {
                        Text(
                            text = stringResource(Res.string.bl_plan_no_content),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
