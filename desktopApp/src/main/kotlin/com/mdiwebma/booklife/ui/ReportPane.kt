package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.PlatformVerticalScrollbar
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_book_fallback
import writer.shared.generated.resources.bl_books_count_value
import writer.shared.generated.resources.bl_category_distribution_read
import writer.shared.generated.resources.bl_category_drilldown_header
import writer.shared.generated.resources.bl_category_empty
import writer.shared.generated.resources.bl_chart_monthly_books
import writer.shared.generated.resources.bl_chart_monthly_pages
import writer.shared.generated.resources.bl_chart_monthly_time
import writer.shared.generated.resources.bl_chart_recent_14
import writer.shared.generated.resources.bl_days_value
import writer.shared.generated.resources.bl_done_books_drilldown_header
import writer.shared.generated.resources.bl_year_done_books_drilldown_header
import writer.shared.generated.resources.bl_drilldown_header
import writer.shared.generated.resources.bl_duration_hour
import writer.shared.generated.resources.bl_duration_hour_min
import writer.shared.generated.resources.bl_duration_min
import writer.shared.generated.resources.bl_kpi_library_sub
import writer.shared.generated.resources.bl_kpi_month_books
import writer.shared.generated.resources.bl_kpi_month_time
import writer.shared.generated.resources.bl_kpi_streak
import writer.shared.generated.resources.bl_kpi_streak_sub
import writer.shared.generated.resources.bl_kpi_total_library
import writer.shared.generated.resources.bl_kpi_year_books_sub
import writer.shared.generated.resources.bl_kpi_year_time_sub
import writer.shared.generated.resources.bl_no_book_data
import writer.shared.generated.resources.bl_no_done_books_month
import writer.shared.generated.resources.bl_no_read_logs_month
import writer.shared.generated.resources.bl_no_tag_data
import writer.shared.generated.resources.bl_pages_drilldown_header
import writer.shared.generated.resources.bl_pages_unit
import writer.shared.generated.resources.bl_report_title
import writer.shared.generated.resources.bl_tag_distribution_read
import writer.shared.generated.resources.bl_tag_drilldown_header
import writer.shared.generated.resources.bl_untitled
import writer.shared.generated.resources.bl_year_label
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

enum class TopChartDrilldownMode {
    TIME,
    PAGES,
}

private data class CategoryPieSlice(
    val token: String,
    val label: String,
    val books: List<PostRecord>,
    val color: Color,
)

private val PIE_PALETTE = listOf(
    Color(0xFF4285F4),
    Color(0xFF34A853),
    Color(0xFFFBBC05),
    Color(0xFFEA4335),
    Color(0xFF9C27B0),
    Color(0xFF00ACC1),
    Color(0xFFFF7043),
    Color(0xFF5C6BC0),
    Color(0xFF26A69A),
    Color(0xFF8D6E63),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportDashboardPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val selectedYear = state.reportSelectedYear
    val topDrilldownMode = state.reportTopDrilldownMode
    val topDrilldownMonth = state.reportTopDrilldownMonth
    val doneBooksDrilldownMonth = state.reportDoneBooksDrilldownMonth
    val showAllYearDoneBooks = state.reportShowAllYearDoneBooks
    val selectedCategoryToken = state.reportSelectedCategoryToken
    val selectedTag = state.reportSelectedTag

    val streakDays = remember(state.books, state.calendarMonthReadLogs) { state.repository.getReadingStreakDays(today) }
    val recent14 = remember(state.books, state.calendarMonthReadLogs) { state.repository.getRecent14DaysReadMinutes(today) }
    val monthlyMins = remember(selectedYear, state.calendarMonthReadLogs) { state.repository.getYearlyMonthlyReadMinutes(selectedYear) }
    val yearDoneBooks = remember(selectedYear, state.books) { state.repository.listDoneBooksForYear(selectedYear) }

    val zone = remember { ZoneId.systemDefault() }
    val doneBooksByMonth = remember(yearDoneBooks) {
        yearDoneBooks.groupBy { book ->
            Instant.ofEpochMilli(book.calendarTime).atZone(zone).toLocalDate().monthValue
        }
    }
    val monthlyBooks = remember(doneBooksByMonth) {
        IntArray(12) { idx -> doneBooksByMonth[idx + 1]?.size ?: 0 }
    }
    val monthlyPages = remember(doneBooksByMonth) {
        IntArray(12) { idx ->
            doneBooksByMonth[idx + 1]?.sumOf { it.parsedBookInfo()?.page ?: 0 } ?: 0
        }
    }

    val emptyCategoryLabel = stringResource(Res.string.bl_category_empty)
    val categoryNameMap = remember(state.categories) { state.categories.associate { it.value to it.name } }
    val categorySlices = remember(yearDoneBooks, categoryNameMap, emptyCategoryLabel) {
        yearDoneBooks
            .groupBy { it.parsedBookInfo()?.category?.trim().orEmpty() }
            .entries
            .sortedByDescending { it.value.size }
            .mapIndexed { idx, (token, books) ->
                val label = if (token.isBlank()) emptyCategoryLabel else (categoryNameMap[token] ?: token)
                CategoryPieSlice(
                    token = token,
                    label = label,
                    books = books,
                    color = PIE_PALETTE[idx % PIE_PALETTE.size],
                )
            }
    }
    val tagGroups = remember(yearDoneBooks) {
        val map = LinkedHashMap<String, MutableList<PostRecord>>()
        yearDoneBooks.forEach { book ->
            val tags = book.tag.trim()
                .split(Regex("\\s+"))
                .map { it.trim().trimStart('#') }
                .filter { it.isNotEmpty() }
                .distinct()
            tags.forEach { tag ->
                map.getOrPut(tag) { mutableListOf() }.add(book)
            }
        }
        map.entries
            .sortedWith(compareByDescending<Map.Entry<String, MutableList<PostRecord>>> { it.value.size }.thenBy { it.key.lowercase() })
            .map { it.key to it.value.toList() }
    }

    val thisMonthMins = if (selectedYear == today.year) monthlyMins[today.monthValue - 1] else monthlyMins.sum()
    val thisMonthBooks = if (selectedYear == today.year) monthlyBooks[today.monthValue - 1] else monthlyBooks.sum()
    val yearTotalMins = monthlyMins.sum()
    val yearTotalBooks = monthlyBooks.sum()

    val monthLabels = remember {
        val locale = Locale.getDefault()
        (1..12).map { Month.of(it).getDisplayName(JavaTextStyle.SHORT, locale) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(state.reportScrollState)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
        // Header + Year switcher
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.bl_report_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { state.changeReportYear(selectedYear - 1) }) { Text("◀") }
            Text(stringResource(Res.string.bl_year_label, selectedYear), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = { state.changeReportYear(selectedYear + 1) }) { Text("▶") }
        }

        // KPI Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KpiCard(
                stringResource(Res.string.bl_kpi_streak),
                stringResource(Res.string.bl_days_value, streakDays),
                stringResource(Res.string.bl_kpi_streak_sub),
                Modifier.weight(1f),
            )
            KpiCard(
                stringResource(Res.string.bl_kpi_month_books),
                stringResource(Res.string.bl_books_count_value, thisMonthBooks),
                stringResource(Res.string.bl_kpi_year_books_sub, selectedYear, yearTotalBooks),
                Modifier.weight(1f),
            )
            KpiCard(
                stringResource(Res.string.bl_kpi_month_time),
                formatMinutesLabel(thisMonthMins),
                stringResource(Res.string.bl_kpi_year_time_sub, selectedYear, formatMinutesLabel(yearTotalMins)),
                Modifier.weight(1f),
            )
            KpiCard(
                stringResource(Res.string.bl_kpi_total_library),
                stringResource(Res.string.bl_books_count_value, state.bookCountsSummary.totalCount),
                stringResource(Res.string.bl_kpi_library_sub),
                Modifier.weight(1f),
            )
        }

        // Recent 14 days bar chart
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(Res.string.bl_chart_recent_14), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val dateFmt = remember { DateTimeFormatter.ofPattern("M/d") }
                SimpleBarChart(
                    labels = recent14.map { it.first.format(dateFmt) },
                    values = recent14.map { it.second },
                    barColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                )
            }
        }

        // Yearly monthly read minutes & monthly read pages
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(Res.string.bl_chart_monthly_time, selectedYear), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    SimpleBarChart(
                        labels = monthLabels,
                        values = monthlyMins.toList(),
                        barColor = MaterialTheme.colorScheme.primary,
                        selectedIndex = if (topDrilldownMode == TopChartDrilldownMode.TIME) topDrilldownMonth?.minus(1) else null,
                        onBarClick = { idx ->
                            state.reportTopDrilldownMode = TopChartDrilldownMode.TIME
                            state.reportTopDrilldownMonth = idx + 1
                        },
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                    )
                }
            }
            Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(Res.string.bl_chart_monthly_pages, selectedYear), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    SimpleBarChart(
                        labels = monthLabels,
                        values = monthlyPages.toList(),
                        barColor = MaterialTheme.colorScheme.tertiary,
                        selectedIndex = if (topDrilldownMode == TopChartDrilldownMode.PAGES) topDrilldownMonth?.minus(1) else null,
                        onBarClick = { idx ->
                            state.reportTopDrilldownMode = TopChartDrilldownMode.PAGES
                            state.reportTopDrilldownMonth = idx + 1
                        },
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                    )
                }
            }
        }

        // Drilldown for Monthly Read Time OR Monthly Read Pages
        topDrilldownMonth?.let { month ->
            Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (topDrilldownMode == TopChartDrilldownMode.TIME) {
                        val monthLogs = remember(selectedYear, month, state.calendarMonthReadLogs) {
                            state.repository.getMonthlyReadLog(selectedYear, month)
                        }
                        val dayFmt = remember {
                            if (Locale.getDefault().language == "ko") DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
                            else DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
                        }
                        Text(
                            stringResource(
                                Res.string.bl_drilldown_header,
                                selectedYear,
                                month,
                                monthLogs.size,
                                formatMinutesLabel(monthLogs.values.sumOf { it.totalMinutes }),
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (monthLogs.isEmpty()) {
                            Text(stringResource(Res.string.bl_no_read_logs_month), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            monthLogs.entries.sortedByDescending { it.key }.forEach { (day, summary) ->
                                val bookEntries = summary.bookMinutes.entries.map { (bId, mins) ->
                                    Triple(bId, state.repository.getPostById(bId), mins)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(LocalDate.of(selectedYear, month, day).format(dayFmt), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(80.dp))
                                    Text(stringResource(Res.string.bl_duration_min, summary.totalMinutes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(64.dp))
                                    FlowRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        bookEntries.forEach { (bId, book, mins) ->
                                            val title = book?.title?.ifBlank { stringResource(Res.string.bl_untitled) }
                                                ?: stringResource(Res.string.bl_book_fallback, bId)
                                            val label = "$title (${stringResource(Res.string.bl_duration_min, mins)})"
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (book != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = if (book != null) {
                                                    Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .clickable {
                                                            state.activeSection = NavSection.BOOKSHELF
                                                            state.selectBook(book)
                                                        }
                                                        .padding(horizontal = 2.dp)
                                                } else {
                                                    Modifier
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val monthBooks = doneBooksByMonth[month].orEmpty()
                        val totalPages = monthBooks.sumOf { it.parsedBookInfo()?.page ?: 0 }
                        Text(
                            stringResource(Res.string.bl_pages_drilldown_header, selectedYear, month, monthBooks.size, totalPages),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        ReportBookList(
                            books = monthBooks,
                            emptyMessage = stringResource(Res.string.bl_no_done_books_month),
                            state = state,
                        )
                    }
                }
            }
        }

        // Monthly Done Books Chart + Drilldown List
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${stringResource(Res.string.bl_chart_monthly_books, selectedYear)} ${if (showAllYearDoneBooks) "▾" else "▸"}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            val next = !showAllYearDoneBooks
                            state.reportShowAllYearDoneBooks = next
                            if (next) state.reportDoneBooksDrilldownMonth = null
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
                SimpleBarChart(
                    labels = monthLabels,
                    values = monthlyBooks.toList(),
                    barColor = MaterialTheme.colorScheme.secondary,
                    selectedIndex = doneBooksDrilldownMonth?.minus(1),
                    onBarClick = { idx ->
                        val clickedMonth = idx + 1
                        state.reportShowAllYearDoneBooks = false
                        state.reportDoneBooksDrilldownMonth = if (doneBooksDrilldownMonth == clickedMonth) null else clickedMonth
                    },
                    modifier = Modifier.fillMaxWidth().height(170.dp),
                )
                if (showAllYearDoneBooks) {
                    HorizontalDivider()
                    Text(
                        stringResource(Res.string.bl_year_done_books_drilldown_header, selectedYear, yearDoneBooks.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (yearDoneBooks.isEmpty()) {
                        Text(
                            stringResource(Res.string.bl_no_book_data),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val monthFullLabels = remember {
                            val locale = Locale.getDefault()
                            (1..12).map { Month.of(it).getDisplayName(JavaTextStyle.FULL, locale) }
                        }
                        doneBooksByMonth.entries.sortedBy { it.key }.forEach { (month, books) ->
                            Text(
                                text = "${monthFullLabels[month - 1]} (${books.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            ReportBookList(
                                books = books,
                                emptyMessage = stringResource(Res.string.bl_no_done_books_month),
                                state = state,
                            )
                        }
                    }
                } else {
                    doneBooksDrilldownMonth?.let { month ->
                        val monthBooks = doneBooksByMonth[month].orEmpty()
                        HorizontalDivider()
                        Text(
                            stringResource(Res.string.bl_done_books_drilldown_header, selectedYear, month, monthBooks.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        ReportBookList(
                            books = monthBooks,
                            emptyMessage = stringResource(Res.string.bl_no_done_books_month),
                            state = state,
                        )
                    }
                }
            }
        }

        // Category Distribution of Read (Done) Books — Pie Chart + Drilldown
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.bl_category_distribution_read, selectedYear), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                HorizontalDivider()
                if (categorySlices.isEmpty()) {
                    Text(stringResource(Res.string.bl_no_book_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val totalReadBooks = categorySlices.sumOf { it.books.size }.coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryPieChart(
                            slices = categorySlices,
                            selectedToken = selectedCategoryToken,
                            onSelectToken = { token ->
                                state.reportSelectedCategoryToken = if (selectedCategoryToken == token) null else token
                            },
                            modifier = Modifier.size(190.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            categorySlices.forEach { slice ->
                                val isSelected = selectedCategoryToken == slice.token
                                val pct = (slice.books.size * 100f / totalReadBooks).toInt()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            else Color.Transparent,
                                        )
                                        .clickable {
                                            state.reportSelectedCategoryToken = if (isSelected) null else slice.token
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(slice.color),
                                    )
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${stringResource(Res.string.bl_books_count_value, slice.books.size)} ($pct%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    val selectedSlice = categorySlices.firstOrNull { it.token == selectedCategoryToken }
                    if (selectedSlice != null) {
                        HorizontalDivider()
                        Text(
                            stringResource(Res.string.bl_category_drilldown_header, selectedSlice.label, selectedSlice.books.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        ReportBookList(
                            books = selectedSlice.books,
                            emptyMessage = stringResource(Res.string.bl_no_book_data),
                            state = state,
                        )
                    }
                }
            }
        }

        // Tag Distribution of Read (Done) Books — Chips (tag + count only) + Drilldown
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.bl_tag_distribution_read, selectedYear), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                HorizontalDivider()
                if (tagGroups.isEmpty()) {
                    Text(stringResource(Res.string.bl_no_tag_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tagGroups.forEach { (tag, books) ->
                            val isSelected = selectedTag == tag
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        state.reportSelectedTag = if (isSelected) null else tag
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(Res.string.bl_books_count_value, books.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    val selectedTagEntry = tagGroups.firstOrNull { it.first == selectedTag }
                    if (selectedTagEntry != null) {
                        HorizontalDivider()
                        Text(
                            stringResource(Res.string.bl_tag_drilldown_header, selectedTagEntry.first, selectedTagEntry.second.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        ReportBookList(
                            books = selectedTagEntry.second,
                            emptyMessage = stringResource(Res.string.bl_no_book_data),
                            state = state,
                        )
                    }
                }
            }
        }
    }
        PlatformVerticalScrollbar(
            scrollState = state.reportScrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(vertical = 4.dp, horizontal = 2.dp),
        )
    }
}

@Composable
private fun ReportBookList(
    books: List<PostRecord>,
    emptyMessage: String,
    state: BookLifeAppState,
) {
    if (books.isEmpty()) {
        Text(emptyMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        books.forEach { book ->
            val info = book.parsedBookInfo()
            val author = info?.bookItem?.author.orEmpty()
            val pages = info?.page ?: 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        state.activeSection = NavSection.BOOKSHELF
                        state.selectBook(book)
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BookCoverThumbnail(
                    book = book,
                    imagesRootDir = state.repository.imagesRootDir,
                    width = 30.dp,
                    height = 42.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book.title.ifBlank { stringResource(Res.string.bl_untitled) },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (author.isNotBlank()) {
                        Text(
                            text = author,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (pages > 0) {
                    Text(
                        text = stringResource(Res.string.bl_pages_unit, pages),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryPieChart(
    slices: List<CategoryPieSlice>,
    selectedToken: String?,
    onSelectToken: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = slices.sumOf { it.books.size }.coerceAtLeast(1).toFloat()
    val holeColor = MaterialTheme.colorScheme.surface

    Canvas(
        modifier = modifier.pointerInput(slices) {
            detectTapGestures { offset ->
                val cx = size.width / 2f
                val cy = size.height / 2f
                val dx = offset.x - cx
                val dy = offset.y - cy
                val radius = minOf(cx, cy)
                val dist = hypot(dx, dy)
                if (dist < radius * 0.35f || dist > radius) return@detectTapGestures
                var angle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 90f
                if (angle < 0f) angle += 360f
                var acc = 0f
                for (slice in slices) {
                    val sweep = (slice.books.size / total) * 360f
                    if (angle >= acc && angle < acc + sweep) {
                        onSelectToken(slice.token)
                        break
                    }
                    acc += sweep
                }
            }
        },
    ) {
        val diameter = minOf(size.width, size.height)
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        var startAngle = -90f
        slices.forEach { slice ->
            val sweep = (slice.books.size / total) * 360f
            val isSelected = selectedToken == slice.token
            val drawColor = if (selectedToken == null || isSelected) slice.color else slice.color.copy(alpha = 0.45f)
            drawArc(
                color = drawColor,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = topLeft,
                size = arcSize,
            )
            startAngle += sweep
        }
        // Donut inner hole for crisp readability
        drawCircle(
            color = holeColor,
            radius = diameter * 0.28f,
            center = Offset(size.width / 2f, size.height / 2f),
        )
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SimpleBarChart(
    labels: List<String>,
    values: List<Int>,
    barColor: Color,
    selectedIndex: Int? = null,
    onBarClick: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val maxVal = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val highlightColor = MaterialTheme.colorScheme.secondary

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            values.forEachIndexed { idx, v ->
                val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val fill = if (selectedIndex == idx) highlightColor else barColor
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .then(if (onBarClick != null) Modifier.clickable { onBarClick(idx) } else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (v > 0) {
                        Text(
                            text = v.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Canvas(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 3.dp, vertical = 2.dp)) {
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        val barH = size.height * ratio
                        if (barH > 0f) {
                            drawRoundRect(
                                color = fill,
                                topLeft = Offset(0f, size.height - barH),
                                size = Size(size.width, barH),
                                cornerRadius = CornerRadius(4f, 4f),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedIndex == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun formatMinutesLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> stringResource(Res.string.bl_duration_hour_min, h, m)
        h > 0 -> stringResource(Res.string.bl_duration_hour, h)
        else -> stringResource(Res.string.bl_duration_min, m)
    }
}
