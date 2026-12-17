package com.mdiwebma.booklife.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_book_fallback
import writer.shared.generated.resources.bl_books_count_value
import writer.shared.generated.resources.bl_category_distribution
import writer.shared.generated.resources.bl_chart_monthly_books
import writer.shared.generated.resources.bl_chart_monthly_time
import writer.shared.generated.resources.bl_chart_recent_14
import writer.shared.generated.resources.bl_days_value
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
import writer.shared.generated.resources.bl_no_read_logs_month
import writer.shared.generated.resources.bl_report_title
import writer.shared.generated.resources.bl_year_label

@Composable
fun ReportDashboardPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    var selectedYear by remember { mutableStateOf(today.year) }
    var drilldownMonth by remember(selectedYear) { mutableStateOf<Int?>(today.monthValue) }

    val streakDays = remember(state.books, state.calendarMonthReadLogs) { state.repository.getReadingStreakDays(today) }
    val recent14 = remember(state.books, state.calendarMonthReadLogs) { state.repository.getRecent14DaysReadMinutes(today) }
    val monthlyMins = remember(selectedYear, state.calendarMonthReadLogs) { state.repository.getYearlyMonthlyReadMinutes(selectedYear) }
    val monthlyBooks = remember(selectedYear, state.books) { state.repository.getYearlyMonthlyDoneBooksCount(selectedYear) }
    val categoryCounts = remember(state.books) { state.repository.getCategoryBookCounts() }

    val thisMonthMins = if (selectedYear == today.year) monthlyMins[today.monthValue - 1] else monthlyMins.sum()
    val thisMonthBooks = if (selectedYear == today.year) monthlyBooks[today.monthValue - 1] else monthlyBooks.sum()
    val yearTotalMins = monthlyMins.sum()
    val yearTotalBooks = monthlyBooks.sum()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Header + Year switcher
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.bl_report_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { selectedYear-- }) { Text("◀") }
            Text(stringResource(Res.string.bl_year_label, selectedYear), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = { selectedYear++ }) { Text("▶") }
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
                stringResource(Res.string.bl_books_count_value, state.books.size),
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

        // Yearly monthly read minutes & done books
        val monthLabels = remember {
            val locale = Locale.getDefault()
            (1..12).map { Month.of(it).getDisplayName(JavaTextStyle.SHORT, locale) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(Res.string.bl_chart_monthly_time, selectedYear), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    SimpleBarChart(
                        labels = monthLabels,
                        values = monthlyMins.toList(),
                        barColor = MaterialTheme.colorScheme.primary,
                        selectedIndex = drilldownMonth?.minus(1),
                        onBarClick = { idx -> drilldownMonth = idx + 1 },
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                    )
                }
            }
            Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(Res.string.bl_chart_monthly_books, selectedYear), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    SimpleBarChart(
                        labels = monthLabels,
                        values = monthlyBooks.toList(),
                        barColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                    )
                }
            }
        }

        // Month Drilldown
        drilldownMonth?.let { month ->
            val monthLogs = remember(selectedYear, month, state.calendarMonthReadLogs) {
                state.repository.getMonthlyReadLog(selectedYear, month)
            }
            val dayFmt = remember {
                if (Locale.getDefault().language == "ko") DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
                else DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
            }
            Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            val fallbackBookList = summary.bookMinutes.entries.map { (bId, mins) ->
                                val title = state.repository.getPostById(bId)?.title ?: stringResource(Res.string.bl_book_fallback, bId)
                                "$title (${stringResource(Res.string.bl_duration_min, mins)})"
                            }
                            val bookNames = fallbackBookList.joinToString(", ")
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(LocalDate.of(selectedYear, month, day).format(dayFmt), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(80.dp))
                                Text(stringResource(Res.string.bl_duration_min, summary.totalMinutes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(64.dp))
                                Text(bookNames, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Category Distribution
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.bl_category_distribution), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                HorizontalDivider()
                if (categoryCounts.isEmpty()) {
                    Text(stringResource(Res.string.bl_no_book_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val maxCount = categoryCounts.maxOf { it.second }.coerceAtLeast(1)
                    categoryCounts.take(10).forEach { (label, count) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction = count.toFloat() / maxCount.toFloat())
                                        .height(14.dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)),
                                )
                            }
                            Text(stringResource(Res.string.bl_books_count_value, count), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                        }
                    }
                }
            }
        }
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
                        .let { m -> if (onBarClick != null) m.clickable { onBarClick(idx) } else m },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (v > 0) {
                        Text(v.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Canvas(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                        if (ratio > 0f) {
                            val barH = (size.height * ratio).coerceAtLeast(4.dp.toPx())
                            drawRoundRect(
                                color = fill,
                                topLeft = Offset(0f, size.height - barH),
                                size = Size(size.width, barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    if (minutes < 60) return stringResource(Res.string.bl_duration_min, minutes)
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) stringResource(Res.string.bl_duration_hour, h)
    else stringResource(Res.string.bl_duration_hour_min, h, m)
}
