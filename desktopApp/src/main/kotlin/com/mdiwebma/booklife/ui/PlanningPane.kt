package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.ui.HyphenViewer
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toMarkdownClean
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_plan_annual
import writer.shared.generated.resources.bl_plan_annual_fmt
import writer.shared.generated.resources.bl_plan_hint_annual
import writer.shared.generated.resources.bl_plan_hint_mission
import writer.shared.generated.resources.bl_plan_hint_monthly
import writer.shared.generated.resources.bl_plan_hint_weekly
import writer.shared.generated.resources.bl_plan_mission
import writer.shared.generated.resources.bl_plan_monthly_fmt
import writer.shared.generated.resources.bl_plan_no_content
import writer.shared.generated.resources.bl_plan_this_month
import writer.shared.generated.resources.bl_plan_this_week
import writer.shared.generated.resources.bl_plan_weekly_fmt
import writer.shared.generated.resources.bl_planning_title
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_year_label
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.WeekFields
import java.util.Locale

internal data class PlanSectionItem(
    val id: String,
    val type: PlanTab,
    val year: Int,
    val month: Int = 0,
    val week: Int = 0,
    val startDate: LocalDate? = null,
    val content: String,
)

private fun buildYearPlanSections(
    year: Int,
    missionText: String,
    annualText: String,
    monthlyMap: Map<Int, String>,
    weeklyMap: Map<Int, String>,
    locale: Locale = Locale.getDefault(),
): List<PlanSectionItem> {
    val weekFields = WeekFields.of(locale)
    val monthToWeeks = LinkedHashMap<Int, MutableList<Int>>()
    val weekToStartDate = HashMap<Int, LocalDate>()
    val weeksAdded = HashSet<Int>()

    var date = LocalDate.of(year, 1, 1)
    while (date.year == year) {
        val w = date.get(weekFields.weekOfYear())
        if (weeksAdded.add(w)) {
            val m = date.monthValue
            monthToWeeks.getOrPut(m) { mutableListOf() }.add(w)
            weekToStartDate[w] = date.with(weekFields.dayOfWeek(), 1)
        }
        date = date.plusDays(1)
    }

    val result = ArrayList<PlanSectionItem>(68)
    result.add(
        PlanSectionItem(
            id = "mission",
            type = PlanTab.MISSION,
            year = 0,
            content = missionText,
        ),
    )
    result.add(
        PlanSectionItem(
            id = "annual_$year",
            type = PlanTab.ANNUAL,
            year = year,
            content = annualText,
        ),
    )
    for (m in 1..12) {
        result.add(
            PlanSectionItem(
                id = "monthly_${year}_$m",
                type = PlanTab.MONTHLY,
                year = year,
                month = m,
                content = monthlyMap[m].orEmpty(),
            ),
        )
        monthToWeeks[m]?.forEach { w ->
            result.add(
                PlanSectionItem(
                    id = "weekly_${year}_$w",
                    type = PlanTab.WEEKLY,
                    year = year,
                    month = m,
                    week = w,
                    startDate = weekToStartDate[w],
                    content = weeklyMap[w].orEmpty(),
                ),
            )
        }
    }
    return result
}

private fun formatWeekStartDate(date: LocalDate, locale: Locale): String =
    if (locale.language == "ko") {
        "${date.monthValue}월 ${date.dayOfMonth}일~"
    } else {
        DateTimeFormatter.ofPattern("MMM d", locale).format(date) + "~"
    }

@Composable
internal fun planSectionTitle(item: PlanSectionItem, locale: Locale): String = when (item.type) {
    PlanTab.MISSION -> stringResource(Res.string.bl_plan_mission)
    PlanTab.ANNUAL -> stringResource(Res.string.bl_plan_annual_fmt, item.year)
    PlanTab.MONTHLY -> {
        val monthName = Month.of(item.month).getDisplayName(JavaTextStyle.FULL, locale)
        stringResource(Res.string.bl_plan_monthly_fmt, monthName)
    }
    PlanTab.WEEKLY -> {
        val base = stringResource(Res.string.bl_plan_weekly_fmt, item.week)
        val start = item.startDate
        if (start != null) "$base (${formatWeekStartDate(start, locale)})" else base
    }
}

@Composable
internal fun planSectionHint(item: PlanSectionItem): String = when (item.type) {
    PlanTab.MISSION -> stringResource(Res.string.bl_plan_hint_mission)
    PlanTab.ANNUAL -> stringResource(Res.string.bl_plan_hint_annual, item.year)
    PlanTab.MONTHLY -> stringResource(Res.string.bl_plan_hint_monthly, item.year, item.month)
    PlanTab.WEEKLY -> stringResource(Res.string.bl_plan_hint_weekly, item.year, item.week)
}

@Composable
fun PlanningBoardPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val locale = remember(state.languagePreference) { Locale.getDefault() }
    val currentWeek = remember(today, locale) { today.get(WeekFields.of(locale).weekOfYear()) }

    var year by remember { mutableStateOf(today.year) }
    var refreshNonce by remember { mutableStateOf(0) }
    var editingItem by remember { mutableStateOf<PlanSectionItem?>(null) }

    val sections = remember(year, refreshNonce, locale) {
        val missionText = state.repository.getMissionStatement()
        val yearData = state.repository.getYearPlanning(year)
        buildYearPlanSections(
            year = year,
            missionText = missionText,
            annualText = yearData.annual,
            monthlyMap = yearData.monthly,
            weeklyMap = yearData.weekly,
            locale = locale,
        )
    }

    var expandedMonthWeekIds by remember(year) {
        mutableStateOf(
            if (year == today.year) {
                setOf("monthly_${year}_${today.monthValue}", "weekly_${year}_$currentWeek")
            } else {
                emptySet()
            },
        )
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(year) {
        if (year == today.year) {
            val currentMonthIdx = sections.indexOfFirst { it.id == "monthly_${year}_${today.monthValue}" }
            if (currentMonthIdx >= 0) {
                listState.scrollToItem(currentMonthIdx)
            }
        } else {
            listState.scrollToItem(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top Header with Quick Jump Buttons & Year Selector
        Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.bl_planning_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        state.showPlanningMission = true
                        val idx = sections.indexOfFirst { it.id == "mission" }
                        if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                    },
                ) {
                    Text(stringResource(Res.string.bl_plan_mission))
                }
                TextButton(
                    onClick = {
                        state.showPlanningAnnual = true
                        val idx = sections.indexOfFirst { it.id == "annual_$year" }
                        if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                    },
                ) {
                    Text(stringResource(Res.string.bl_plan_annual))
                }
                TextButton(
                    onClick = {
                        val thisMonthId = "monthly_${today.year}_${today.monthValue}"
                        if (year != today.year) {
                            year = today.year
                        } else {
                            expandedMonthWeekIds = expandedMonthWeekIds + thisMonthId
                            val idx = sections.indexOfFirst { it.id == thisMonthId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        }
                    },
                ) {
                    Text(stringResource(Res.string.bl_plan_this_month))
                }
                TextButton(
                    onClick = {
                        val thisMonthId = "monthly_${today.year}_${today.monthValue}"
                        val thisWeekId = "weekly_${today.year}_$currentWeek"
                        if (year != today.year) {
                            year = today.year
                        } else {
                            expandedMonthWeekIds = expandedMonthWeekIds + thisMonthId + thisWeekId
                            val idx = sections.indexOfFirst { it.id == thisWeekId }
                                .takeIf { it >= 0 }
                                ?: sections.indexOfFirst { it.id == thisMonthId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        }
                    },
                ) {
                    Text(stringResource(Res.string.bl_plan_this_week))
                }
                TextButton(onClick = { year-- }) { Text("◀") }
                Text(
                    text = stringResource(Res.string.bl_year_label, year),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = { year++ }) { Text("▶") }
            }
        }
        HorizontalDivider()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
            items(sections, key = { it.id }) { item ->
                val isExpanded = when (item.type) {
                    PlanTab.MISSION -> state.showPlanningMission
                    PlanTab.ANNUAL -> state.showPlanningAnnual
                    PlanTab.MONTHLY, PlanTab.WEEKLY -> item.id in expandedMonthWeekIds
                }
                val isCurrentPeriod = year == today.year && (
                    (item.type == PlanTab.MONTHLY && item.month == today.monthValue) ||
                        (item.type == PlanTab.WEEKLY && item.week == currentWeek)
                    )

                PlanSectionRow(
                    item = item,
                    title = planSectionTitle(item, locale),
                    isExpanded = isExpanded,
                    isCurrentPeriod = isCurrentPeriod,
                    lineHeight = state.viewerLineHeight,
                    fontFamily = state.viewerComposeFontFamily,
                    onToggleExpand = {
                        when (item.type) {
                            PlanTab.MISSION -> state.showPlanningMission = !state.showPlanningMission
                            PlanTab.ANNUAL -> state.showPlanningAnnual = !state.showPlanningAnnual
                            PlanTab.MONTHLY, PlanTab.WEEKLY -> {
                                expandedMonthWeekIds = if (item.id in expandedMonthWeekIds) {
                                    expandedMonthWeekIds - item.id
                                } else {
                                    expandedMonthWeekIds + item.id
                                }
                            }
                        }
                    },
                    onClickContent = { editingItem = item },
                )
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
            },
        )
    }
}

@Composable
private fun PlanSectionRow(
    item: PlanSectionItem,
    title: String,
    isExpanded: Boolean,
    isCurrentPeriod: Boolean,
    lineHeight: TextUnit,
    fontFamily: FontFamily,
    onToggleExpand: () -> Unit,
    onClickContent: () -> Unit,
) {
    val startIndent = when (item.type) {
        PlanTab.MISSION, PlanTab.ANNUAL -> 0.dp
        PlanTab.MONTHLY -> 16.dp
        PlanTab.WEEKLY -> 32.dp
    }
    val headerBg = when (item.type) {
        PlanTab.MONTHLY -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surface
    }
    val titleColor = when {
        item.type == PlanTab.MISSION || item.type == PlanTab.ANNUAL -> MaterialTheme.colorScheme.primary
        item.type == PlanTab.MONTHLY -> MaterialTheme.colorScheme.onPrimaryContainer
        isCurrentPeriod -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val hasContent = item.content.isNotBlank()

    Surface(
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startIndent),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = when (item.type) {
                        PlanTab.MISSION, PlanTab.ANNUAL -> MaterialTheme.typography.titleSmall
                        PlanTab.MONTHLY -> MaterialTheme.typography.titleSmall
                        PlanTab.WEEKLY -> MaterialTheme.typography.bodyMedium
                    },
                    fontWeight = when {
                        item.type != PlanTab.WEEKLY || isCurrentPeriod -> FontWeight.Bold
                        else -> FontWeight.Medium
                    },
                    color = titleColor,
                    modifier = Modifier.weight(1f),
                )
                if (hasContent && !isExpanded) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    )
                }
                Text(
                    text = if (isExpanded) "▾" else "▸",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isExpanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onClickContent)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (hasContent) {
                        HyphenViewer(
                            markdown = item.content,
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

@Composable
internal fun PlanSectionEditDialog(
    item: PlanSectionItem,
    title: String,
    hint: String,
    state: BookLifeAppState,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val hyphenState = remember(item.id) {
        createBookLineHyphenState().apply { setMarkdown(item.content) }
    }
    var isRawMode by remember(item.id) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = item.content)
    val scrollState = rememberScrollState()

    ResizableBookLifeDialogWindow(
        title = title,
        prefKeyPrefix = "dialog_plan_edit",
        defaultWidth = 700.dp,
        defaultHeight = 560.dp,
        minWidth = 480.dp,
        minHeight = 380.dp,
        onCloseRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.bl_cancel))
            }
            Button(
                onClick = {
                    val md = if (isRawMode) rawTextFieldState.text.toString() else hyphenState.toMarkdownClean()
                    onSaved(md)
                },
            ) {
                Text(stringResource(Res.string.bl_save))
            }
        },
    ) {
        BookLineMarkdownEditor(
            state = hyphenState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            showToolbar = true,
            hintText = hint,
            isRawMode = isRawMode,
            rawTextFieldState = rawTextFieldState,
            onToggleRawMode = {
                isRawMode = toggleHyphenRawMode(
                    state = hyphenState,
                    currentIsRawMode = isRawMode,
                    rawTextFieldState = rawTextFieldState,
                )
            },
            editorScrollState = scrollState,
            textSizePreset = state.editorTextSizePreset,
            lineHeight = state.editorLineHeight,
            fontFamily = state.editorComposeFontFamily,
        )
    }
}
