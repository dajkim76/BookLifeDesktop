package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CAL_MONTH_FMT = DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREAN)
private val CAL_DAY_DETAIL_FMT = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN)
private val DAY_HEADERS = listOf("일", "월", "화", "수", "목", "금", "토")

@Composable
fun CalendarWorkspacePane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val ym = state.calendarYearMonth
    val selectedDate = state.calendarSelectedDate
    var showBooksLayer by remember { mutableStateOf(true) }
    var showReadLogLayer by remember { mutableStateOf(true) }
    var showDiaryLayer by remember { mutableStateOf(true) }
    var rightTab by remember { mutableStateOf(0) } // 0 = 선택 날짜, 1 = 이번 달 완독
    var showAddReadLogDialog by remember { mutableStateOf(false) }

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
                TextButton(onClick = { state.reloadCalendarMonth(ym.minusMonths(1)) }) { Text("◀") }
                Text(
                    text = ym.format(CAL_MONTH_FMT),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = { state.reloadCalendarMonth(ym.plusMonths(1)) }) { Text("▶") }
                OutlinedButton(onClick = {
                    val today = LocalDate.now()
                    state.calendarSelectedDate = today
                    state.reloadCalendarMonth(YearMonth.from(today))
                }) { Text("오늘", style = MaterialTheme.typography.labelSmall) }
                Spacer(Modifier.weight(1f))
                FilterChip(
                    selected = showBooksLayer,
                    onClick = { showBooksLayer = !showBooksLayer },
                    label = { Text("📚 완독", style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = showReadLogLayer,
                    onClick = { showReadLogLayer = !showReadLogLayer },
                    label = { Text("⏱ 독서", style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = showDiaryLayer,
                    onClick = { showDiaryLayer = !showDiaryLayer },
                    label = { Text("📓 일기", style = MaterialTheme.typography.labelSmall) },
                )
            }
            Spacer(Modifier.height(10.dp))

            // Weekday header
            Row(modifier = Modifier.fillMaxWidth()) {
                DAY_HEADERS.forEach { d ->
                    Text(
                        text = d,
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                val dayBooks = doneBooksByDay[dayNum].orEmpty()
                                val dayDiaries = diariesByDay[dayNum].orEmpty()

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    tonalElevation = if (isSelected) 3.dp else 0.dp,
                                    border = when {
                                        isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        isToday -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(vertical = 2.dp)
                                        .clickable {
                                            state.calendarSelectedDate = cellDate
                                            rightTab = 0
                                        },
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Spacer(Modifier.weight(1f))
                                            if (showReadLogLayer && dayReadMins > 0) {
                                                Text(
                                                    text = "${dayReadMins}m",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                        if (showBooksLayer && dayBooks.isNotEmpty()) {
                                            Text(
                                                text = "📚 ${dayBooks.first().title}" + if (dayBooks.size > 1) " +${dayBooks.size - 1}" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (showDiaryLayer && dayDiaries.isNotEmpty()) {
                                            Text(
                                                text = "📓 ${dayDiaries.first().title.ifBlank { "일기" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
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
                    label = { Text("선택 날짜", style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = rightTab == 1,
                    onClick = { rightTab = 1 },
                    label = { Text("이번 달 완독 (${state.calendarMonthDoneBooks.size})", style = MaterialTheme.typography.labelSmall) },
                )
            }
            HorizontalDivider()

            if (rightTab == 0) {
                val dayNum = if (YearMonth.from(selectedDate) == ym) selectedDate.dayOfMonth else -1
                val readSummary = if (dayNum > 0) state.calendarMonthReadLogs[dayNum] else null
                val dayDiaries = if (dayNum > 0) diariesByDay[dayNum].orEmpty() else emptyList()
                val dayBooks = if (dayNum > 0) doneBooksByDay[dayNum].orEmpty() else emptyList()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = selectedDate.format(CAL_DAY_DETAIL_FMT),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showAddReadLogDialog = true }) {
                        Text("+ 독서 기록", style = MaterialTheme.typography.labelSmall)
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
                                    "⏱ 독서 시간: ${readSummary?.totalMinutes ?: 0}분",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                readSummary?.bookMinutes?.forEach { (bookId, mins) ->
                                    val book = state.repository.getPostById(bookId)
                                    Text(
                                        text = "• ${book?.title ?: "책 #$bookId"}: ${mins}분",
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
                            Text("📚 완독 도서", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
                                Text(book.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }

                    // Diaries on day
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("📓 일기 (${dayDiaries.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { state.createNewDiary(selectedDate) }) {
                                Text("+ 일기 쓰기", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    if (dayDiaries.isEmpty()) {
                        item {
                            Text("이 날짜에 작성된 일기가 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(dayDiaries, key = { "dd_${it.id}" }) { diary ->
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
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        diary.title.ifBlank { "(제목 없음)" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val preview = diary.text.take(120)
                                    if (preview.isNotBlank()) {
                                        Text(
                                            preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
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
                    "${ym.format(CAL_MONTH_FMT)} 요약: 완독 ${state.calendarMonthDoneBooks.size}권 · 총 독서 ${monthTotalMins}분",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.calendarMonthDoneBooks.isEmpty()) {
                        item {
                            Text("이번 달 완독한 책이 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Column(Modifier.padding(10.dp)) {
                                    Text(book.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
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

    if (showAddReadLogDialog) {
        var minutesDraft by remember { mutableStateOf("30") }
        var chosenBookId by remember { mutableStateOf(state.books.firstOrNull()?.id ?: 0L) }
        AlertDialog(
            onDismissRequest = { showAddReadLogDialog = false },
            title = { Text("${selectedDate.format(CAL_DAY_DETAIL_FMT)} 독서 기록 추가") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutesDraft,
                        onValueChange = { minutesDraft = it.filter(Char::isDigit) },
                        label = { Text("독서 시간 (분)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("책 선택", style = MaterialTheme.typography.labelMedium)
                    LazyColumn(modifier = Modifier.height(180.dp).fillMaxWidth()) {
                        items(state.books, key = { it.id }) { book ->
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
                ) { Text("저장") }
            },
            dismissButton = { TextButton(onClick = { showAddReadLogDialog = false }) { Text("취소") } },
        )
    }
}
