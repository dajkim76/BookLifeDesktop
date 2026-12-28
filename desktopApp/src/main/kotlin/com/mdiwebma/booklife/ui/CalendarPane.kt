package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.ui.HyphenViewer
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.ic_read_done
import writer.shared.generated.resources.bl_add_read_log
import writer.shared.generated.resources.bl_add_read_log_title
import writer.shared.generated.resources.bl_book_fallback
import writer.shared.generated.resources.bl_book_minutes_item
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_diary_count_header
import writer.shared.generated.resources.bl_done_books_header
import writer.shared.generated.resources.bl_empty_content
import writer.shared.generated.resources.bl_layer_books
import writer.shared.generated.resources.bl_layer_diary
import writer.shared.generated.resources.bl_layer_reading
import writer.shared.generated.resources.bl_month_done_tab
import writer.shared.generated.resources.bl_month_summary
import writer.shared.generated.resources.bl_no_diary_on_date
import writer.shared.generated.resources.bl_no_done_books_month
import writer.shared.generated.resources.bl_noted_books_header
import writer.shared.generated.resources.bl_open_diary
import writer.shared.generated.resources.bl_read_log_color_title
import writer.shared.generated.resources.bl_read_minutes_label
import writer.shared.generated.resources.bl_reading_time_value
import writer.shared.generated.resources.bl_reset_default
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_select_book
import writer.shared.generated.resources.bl_selected_date_tab
import writer.shared.generated.resources.bl_today
import writer.shared.generated.resources.bl_write_diary

private val CAL_MONTH_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    }

private val CAL_DAY_DETAIL_FMT: DateTimeFormatter
    get() = if (Locale.getDefault().language == "ko") {
        DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN)
    } else {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
    }

private val SUNDAY_FIRST_DAYS = listOf(
    DayOfWeek.SUNDAY,
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
)

private val calendarPrefs by lazy { BookLifePaths.createAppSettings() }
private const val KEY_CALENDAR_READ_LOG_COLOR = "calendar_read_log_color"
private const val DEFAULT_READ_LOG_COLOR_ARGB: Int = 0xFF6ABC6D.toInt()
private val READ_LOG_COLOR_PALETTE: List<Int> = listOf(
    0xFF6ABC6D.toInt(), // Default Green (same as mobile)
    0xFF26A69A.toInt(), // Teal
    0xFF42A5F5.toInt(), // Blue
    0xFF5C6BC0.toInt(), // Indigo
    0xFF7E57C2.toInt(), // Purple
    0xFFEC407A.toInt(), // Pink
    0xFFEF5350.toInt(), // Red
    0xFFFF7043.toInt(), // Deep Orange
    0xFFFFA726.toInt(), // Orange
    0xFFFFCA28.toInt(), // Amber
    0xFF8D6E63.toInt(), // Brown
    0xFF78909C.toInt(), // Blue Grey
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarWorkspacePane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        state.reloadCalendarMonth()
    }

    val ym = state.calendarYearMonth
    val selectedDate = state.calendarSelectedDate
    var showBooksLayer by remember { mutableStateOf(true) }
    var showReadLogLayer by remember { mutableStateOf(true) }
    var showDiaryLayer by remember { mutableStateOf(true) }
    var rightTab by remember { mutableStateOf(0) } // 0 = 선택 날짜, 1 = 이번 달 완독
    var showAddReadLogDialog by remember { mutableStateOf(false) }
    var readLogColorArgb by remember {
        mutableStateOf(calendarPrefs.getInt(KEY_CALENDAR_READ_LOG_COLOR, DEFAULT_READ_LOG_COLOR_ARGB))
    }
    var showReadLogColorDialog by remember { mutableStateOf(false) }
    val readLogColor = Color(readLogColorArgb)

    val zone = ZoneId.systemDefault()
    val diariesByDay = remember(state.calendarMonthDiaries) {
        state.calendarMonthDiaries.groupBy {
            Instant.ofEpochMilli(it.calendarTime).atZone(zone).toLocalDate().dayOfMonth
        }
    }
    val doneBooksByDay = remember(state.calendarMonthDoneBooks) {
        state.calendarMonthDoneBooks.groupBy {
            Instant.ofEpochMilli(it.calendarTime).atZone(zone).toLocalDate().dayOfMonth
        }
    }

    Row(modifier = modifier.fillMaxSize()) {
        // Left: Expanded Monthly Calendar Grid (62%)
        Column(
            modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
        ) {
            // Month controls + Layer toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = {
                    val today = LocalDate.now()
                    state.calendarSelectedDate = today
                    state.reloadCalendarMonth(YearMonth.from(today))
                }) { Text(stringResource(Res.string.bl_today), style = MaterialTheme.typography.labelSmall) }
                TextButton(onClick = { state.reloadCalendarMonth(ym.minusMonths(1)) }) { Text("◀") }
                TextButton(onClick = { state.reloadCalendarMonth(ym.plusMonths(1)) }) { Text("▶") }
                Text(
                    text = ym.format(CAL_MONTH_FMT),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                FilterChip(
                    selected = showBooksLayer,
                    onClick = { showBooksLayer = !showBooksLayer },
                    label = { Text(stringResource(Res.string.bl_layer_books), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = showReadLogLayer,
                    onClick = { showReadLogLayer = !showReadLogLayer },
                    label = { Text(stringResource(Res.string.bl_layer_reading), style = MaterialTheme.typography.labelSmall) },
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(readLogColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                        .clickable { showReadLogColorDialog = true },
                )
                FilterChip(
                    selected = showDiaryLayer,
                    onClick = { showDiaryLayer = !showDiaryLayer },
                    label = { Text(stringResource(Res.string.bl_layer_diary), style = MaterialTheme.typography.labelSmall) },
                )
            }
            Spacer(Modifier.height(10.dp))

            // Weekday header
            Row(modifier = Modifier.fillMaxWidth()) {
                val locale = Locale.getDefault()
                SUNDAY_FIRST_DAYS.forEach { d ->
                    Text(
                        text = d.getDisplayName(JavaTextStyle.SHORT, locale),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                    )
                }
            }
            HorizontalDivider()

            // Month cells (6 rows x 7 cols)
            val firstDay = ym.atDay(1)
            val startOffset = firstDay.dayOfWeek.value % 7 // Sun=0..Sat=6
            val daysInMonth = ym.lengthOfMonth()
            val today = LocalDate.now()

            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                for (week in 0 until 6) {
                    val rowStartDay = week * 7 - startOffset + 1
                    if (week == 5 && rowStartDay > daysInMonth) break
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        for (dow in 0 until 7) {
                            val dayNum = rowStartDay + dow
                            if (dayNum !in 1..daysInMonth) {
                                Box(Modifier.weight(1f).fillMaxHeight())
                            } else {
                                val cellDate = ym.atDay(dayNum)
                                val isSelected = cellDate == selectedDate
                                val isToday = cellDate == today
                                val dayReadMins = state.calendarMonthReadLogs[dayNum]?.totalMinutes ?: 0
                                val dayDoneBooks = doneBooksByDay[dayNum].orEmpty()
                                val dayDoneBookIds = dayDoneBooks.map { it.id }.toSet()
                                val dayNoteBooks = state.calendarMonthNoteBooksByDay[dayNum].orEmpty()
                                val dayActivityBooks = (dayDoneBooks + dayNoteBooks).distinctBy { it.id }
                                val dayDiaries = diariesByDay[dayNum].orEmpty()

                                Surface(
                                    shape = RoundedCornerShape(0.dp),
                                    tonalElevation = if (isSelected) 3.dp else 0.dp,
                                    border = when {
                                        isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        isToday -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable {
                                            state.calendarSelectedDate = cellDate
                                            rightTab = 0
                                        },
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(20.dp)
                                                .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                            )
                                            Spacer(Modifier.weight(1f))
                                            if (showReadLogLayer && dayReadMins > 0) {
                                                Text(
                                                    text = "${dayReadMins}m",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = readLogColor,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        // Continuous reading-log line across adjacent days (matching mobile)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .background(if (showReadLogLayer && dayReadMins > 0) readLogColor else Color.Transparent),
                                        )
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            // Always reserve the diary title row height so thumbnails align across all cells
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(18.dp),
                                                contentAlignment = Alignment.CenterStart,
                                            ) {
                                                if (showDiaryLayer && dayDiaries.isNotEmpty()) {
                                                    val fallbackDiaryLabel = stringResource(Res.string.bl_layer_diary)
                                                    Text(
                                                        text = if (dayDiaries.first().title.isNotBlank()) "📓 ${dayDiaries.first().title}" else fallbackDiaryLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            if (showBooksLayer && dayActivityBooks.isNotEmpty()) {
                                                BoxWithConstraints(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .weight(1f),
                                                ) {
                                                    val gap = 3.dp
                                                    val thumbWidth = ((maxWidth - gap) / 2f).coerceAtLeast(1.dp)
                                                    val thumbHeight = ((maxHeight - gap) / 2f).coerceAtLeast(1.dp)
                                                    val displayBooks = dayActivityBooks.take(4)
                                                    val extraCount = (dayActivityBooks.size - 4).coerceAtLeast(0)
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        verticalArrangement = Arrangement.spacedBy(gap),
                                                    ) {
                                                        for (row in 0 until 2) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.spacedBy(gap),
                                                            ) {
                                                                for (col in 0 until 2) {
                                                                    val bookIndex = row * 2 + col
                                                                    val book = displayBooks.getOrNull(bookIndex)
                                                                    if (book != null) {
                                                                        Box(modifier = Modifier.size(thumbWidth, thumbHeight)) {
                                                                            BookCoverThumbnail(
                                                                                book = book,
                                                                                imagesRootDir = state.repository.imagesRootDir,
                                                                                width = thumbWidth,
                                                                                height = thumbHeight,
                                                                                imageAlignment = Alignment.Center,
                                                                                contentScale = ContentScale.Fit,
                                                                                transparentImageBackground = true,
                                                                                modifier = Modifier
                                                                                    .clip(RoundedCornerShape(6.dp))
                                                                                    .clickable {
                                                                                        state.activeSection = NavSection.BOOKSHELF
                                                                                        state.selectBook(book)
                                                                                    },
                                                                            )
                                                                            if (book.id in dayDoneBookIds) {
                                                                                ReadDoneBadge(
                                                                                    modifier = Modifier
                                                                                        .align(Alignment.BottomEnd)
                                                                                        .padding(4.dp),
                                                                                )
                                                                            }
                                                                            if (bookIndex == 3 && extraCount > 0) {
                                                                                Text(
                                                                                    text = "+$extraCount",
                                                                                    style = MaterialTheme.typography.labelSmall,
                                                                                    color = Color.White,
                                                                                    modifier = Modifier
                                                                                        .align(Alignment.TopEnd)
                                                                                        .padding(2.dp)
                                                                                        .clip(RoundedCornerShape(4.dp))
                                                                                        .background(Color.Black.copy(alpha = 0.65f))
                                                                                        .padding(horizontal = 3.dp, vertical = 1.dp),
                                                                                )
                                                                            }
                                                                        }
                                                                    } else {
                                                                        Spacer(modifier = Modifier.size(thumbWidth, thumbHeight))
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
                            }
                        }
                    }
                }
            }
        }

        VerticalDivider()

        // Right: Fixed Detail Panel (38%)
        Column(
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = rightTab == 0,
                    onClick = { rightTab = 0 },
                    label = { Text(stringResource(Res.string.bl_selected_date_tab), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = rightTab == 1,
                    onClick = { rightTab = 1 },
                    label = { Text(stringResource(Res.string.bl_month_done_tab, state.calendarMonthDoneBooks.size), style = MaterialTheme.typography.labelSmall) },
                )
            }
            HorizontalDivider()

            if (rightTab == 0) {
                val dayNum = if (YearMonth.from(selectedDate) == ym) selectedDate.dayOfMonth else -1
                val readSummary = if (dayNum > 0) state.calendarMonthReadLogs[dayNum] else null
                val dayDiaries = if (dayNum > 0) diariesByDay[dayNum].orEmpty() else emptyList()
                val dayBooks = if (dayNum > 0) doneBooksByDay[dayNum].orEmpty() else emptyList()
                val dayNoteBooks = if (dayNum > 0) {
                    state.calendarMonthNoteBooksByDay[dayNum].orEmpty()
                        .filter { nb -> dayBooks.none { it.id == nb.id } }
                } else emptyList()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = selectedDate.format(CAL_DAY_DETAIL_FMT),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showAddReadLogDialog = true }) {
                        Text(stringResource(Res.string.bl_add_read_log), style = MaterialTheme.typography.labelSmall)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Read log summary
                    item {
                        Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    stringResource(Res.string.bl_reading_time_value, readSummary?.totalMinutes ?: 0),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                readSummary?.bookMinutes?.forEach { (bookId, mins) ->
                                    val book = state.repository.getPostById(bookId)
                                    val bookLabel = book?.title ?: stringResource(Res.string.bl_book_fallback, bookId)
                                    Text(
                                        text = stringResource(Res.string.bl_book_minutes_item, bookLabel, mins),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.clickable {
                                            if (book != null) {
                                                state.activeSection = NavSection.BOOKSHELF
                                                state.selectBook(book)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Completed books on day
                    if (dayBooks.isNotEmpty()) {
                        item {
                            Text(stringResource(Res.string.bl_done_books_header), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        items(dayBooks, key = { "db_${it.id}" }) { book ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        state.activeSection = NavSection.BOOKSHELF
                                        state.selectBook(book)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(modifier = Modifier.size(28.dp, 40.dp)) {
                                        BookCoverThumbnail(
                                            book = book,
                                            imagesRootDir = state.repository.imagesRootDir,
                                            width = 28.dp,
                                            height = 40.dp,
                                        )
                                        ReadDoneBadge(
                                            size = 14.dp,
                                            iconSize = 11.dp,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(1.dp),
                                        )
                                    }
                                    Text(book.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // Books with notes written on day
                    if (dayNoteBooks.isNotEmpty()) {
                        item {
                            Text(stringResource(Res.string.bl_noted_books_header), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        items(dayNoteBooks, key = { "nb_${it.id}" }) { book ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        state.activeSection = NavSection.BOOKSHELF
                                        state.selectBook(book)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    BookCoverThumbnail(
                                        book = book,
                                        imagesRootDir = state.repository.imagesRootDir,
                                        width = 28.dp,
                                        height = 40.dp,
                                    )
                                    Text(book.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // Diaries on day
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(Res.string.bl_diary_count_header, dayDiaries.size), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { state.openOrCreateDiary(selectedDate) }) {
                                Text(
                                    text = if (dayDiaries.isNotEmpty()) stringResource(Res.string.bl_open_diary) else stringResource(Res.string.bl_write_diary),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                    if (dayDiaries.isEmpty()) {
                        item {
                            Text(stringResource(Res.string.bl_no_diary_on_date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(dayDiaries, key = { "dd_${it.id}" }) { diary ->
                            val diaryImagesDir = remember(diary.id, diary.type) {
                                File(state.repository.imagesRootDir, diary.postDir)
                            }
                            val renderedMd = remember(diary.id, diary.text) {
                                normalizeLegacyMarkdownImagePaths(diary.text)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        state.activeSection = NavSection.DIARY
                                        state.selectDiary(diary)
                                    },
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (diary.title.isNotBlank()) {
                                        Text(
                                            diary.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    if (renderedMd.isNotBlank()) {
                                        HyphenViewer(
                                            markdown = renderedMd,
                                            modifier = Modifier.fillMaxWidth(),
                                            maxLines = 10,
                                            expandable = false,
                                            textStyle = TextStyle(
                                                fontSize = 13.sp,
                                                lineHeight = state.viewerLineHeight,
                                                fontFamily = state.viewerComposeFontFamily,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            ),
                                            styleConfig = bookLineViewerStyleConfig(),
                                            imageConfig = HyphenImageConfig(baseDir = diaryImagesDir),
                                            linkConfig = HyphenLinkConfig(
                                                onFollowLink = { url ->
                                                    if (url.startsWith("book:")) {
                                                        state.openBookBySyncId(url.removePrefix("book:").trim())
                                                    }
                                                },
                                            ),
                                            onClick = {
                                                state.activeSection = NavSection.DIARY
                                                state.selectDiary(diary)
                                            },
                                        )
                                    } else if (diary.title.isBlank()) {
                                        Text(
                                            stringResource(Res.string.bl_empty_content),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Monthly completed books summary
                val monthTotalMins = state.calendarMonthReadLogs.values.sumOf { it.totalMinutes }
                Text(
                    stringResource(Res.string.bl_month_summary, ym.format(CAL_MONTH_FMT), state.calendarMonthDoneBooks.size, monthTotalMins),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.calendarMonthDoneBooks.isEmpty()) {
                        item {
                            Text(stringResource(Res.string.bl_no_done_books_month), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(state.calendarMonthDoneBooks, key = { "mb_${it.id}" }) { book ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        state.activeSection = NavSection.BOOKSHELF
                                        state.selectBook(book)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(modifier = Modifier.size(28.dp, 40.dp)) {
                                        BookCoverThumbnail(
                                            book = book,
                                            imagesRootDir = state.repository.imagesRootDir,
                                            width = 28.dp,
                                            height = 40.dp,
                                        )
                                        ReadDoneBadge(
                                            size = 14.dp,
                                            iconSize = 11.dp,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(1.dp),
                                        )
                                    }
                                    Column {
                                        Text(book.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val doneDate = Instant.ofEpochMilli(book.calendarTime).atZone(zone).toLocalDate()
                                        Text(doneDate.format(CAL_DAY_DETAIL_FMT), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddReadLogDialog) {
        val allBooksForLog = remember(showAddReadLogDialog) { state.repository.listBooks() }
        var minutesDraft by remember { mutableStateOf("30") }
        var chosenBookId by remember { mutableStateOf(allBooksForLog.firstOrNull()?.id ?: 0L) }
        AlertDialog(
            onDismissRequest = { showAddReadLogDialog = false },
            title = { Text(stringResource(Res.string.bl_add_read_log_title, selectedDate.format(CAL_DAY_DETAIL_FMT))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutesDraft,
                        onValueChange = { minutesDraft = it.filter(Char::isDigit) },
                        label = { Text(stringResource(Res.string.bl_read_minutes_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(Res.string.bl_select_book), style = MaterialTheme.typography.labelMedium)
                    LazyColumn(modifier = Modifier.height(180.dp).fillMaxWidth()) {
                        items(allBooksForLog, key = { it.id }) { book ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (chosenBookId == book.id) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surface,
                                    )
                                    .clickable { chosenBookId = book.id }
                                    .padding(8.dp),
                            ) {
                                Text(book.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = chosenBookId > 0L && (minutesDraft.toIntOrNull() ?: 0) > 0,
                    onClick = {
                        val ts = selectedDate.atStartOfDay(zone).toInstant().toEpochMilli() + 12L * 3600_000L
                        state.repository.addReadLog(chosenBookId, minutesDraft.toInt(), ts)
                        state.reloadCalendarMonth()
                        state.reloadBooks()
                        showAddReadLogDialog = false
                    },
                ) { Text(stringResource(Res.string.bl_save)) }
            },
            dismissButton = { TextButton(onClick = { showAddReadLogDialog = false }) { Text(stringResource(Res.string.bl_cancel)) } },
        )
    }

    if (showReadLogColorDialog) {
        AlertDialog(
            onDismissRequest = { showReadLogColorDialog = false },
            title = { Text(stringResource(Res.string.bl_read_log_color_title)) },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    READ_LOG_COLOR_PALETTE.forEach { argb ->
                        val isPicked = argb == readLogColorArgb
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (isPicked) 2.5.dp else 1.dp,
                                    color = if (isPicked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    shape = CircleShape,
                                )
                                .clickable {
                                    readLogColorArgb = argb
                                    calendarPrefs.putInt(KEY_CALENDAR_READ_LOG_COLOR, argb)
                                    showReadLogColorDialog = false
                                },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReadLogColorDialog = false }) {
                    Text(stringResource(Res.string.bl_cancel))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        readLogColorArgb = DEFAULT_READ_LOG_COLOR_ARGB
                        calendarPrefs.putInt(KEY_CALENDAR_READ_LOG_COLOR, DEFAULT_READ_LOG_COLOR_ARGB)
                        showReadLogColorDialog = false
                    },
                ) {
                    Text(stringResource(Res.string.bl_reset_default))
                }
            },
        )
    }
}

@Composable
private fun ReadDoneBadge(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    iconSize: Dp = 16.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(Color(0xA0000000), CircleShape)
            .border(1.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(Res.drawable.ic_read_done),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
        )
    }
}
