package com.mdiwebma.booklife.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import com.mdiwebma.writer.editor.toMarkdownClean
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_editing_status
import writer.shared.generated.resources.bl_month_num_label
import writer.shared.generated.resources.bl_plan_annual
import writer.shared.generated.resources.bl_plan_hint_annual
import writer.shared.generated.resources.bl_plan_hint_mission
import writer.shared.generated.resources.bl_plan_hint_monthly
import writer.shared.generated.resources.bl_plan_hint_weekly
import writer.shared.generated.resources.bl_plan_mission
import writer.shared.generated.resources.bl_plan_monthly
import writer.shared.generated.resources.bl_plan_weekly
import writer.shared.generated.resources.bl_planning_title
import writer.shared.generated.resources.bl_save
import writer.shared.generated.resources.bl_saved_check
import writer.shared.generated.resources.bl_week_num_label
import writer.shared.generated.resources.bl_year_label

private fun PlanTab.labelRes(): StringResource = when (this) {
    PlanTab.MISSION -> Res.string.bl_plan_mission
    PlanTab.ANNUAL -> Res.string.bl_plan_annual
    PlanTab.MONTHLY -> Res.string.bl_plan_monthly
    PlanTab.WEEKLY -> Res.string.bl_plan_weekly
}

private fun PlanTab.icon(): String = when (this) {
    PlanTab.MISSION -> "📜"
    PlanTab.ANNUAL -> "📅"
    PlanTab.MONTHLY -> "🗓"
    PlanTab.WEEKLY -> "✅"
}

@Composable
fun PlanningBoardPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val defaultWeek = remember(today) { today.get(WeekFields.of(Locale.getDefault()).weekOfYear()) }

    val activeTab = state.activePlanTab
    var year by remember { mutableStateOf(today.year) }
    var month by remember { mutableStateOf(today.monthValue) }
    var week by remember { mutableStateOf(defaultWeek) }

    val capturedTab = activeTab
    val capturedYear = year
    val capturedMonth = month
    val capturedWeek = week

    val editorKey = when (capturedTab) {
        PlanTab.MISSION -> "mission"
        PlanTab.ANNUAL -> "annual_$capturedYear"
        PlanTab.MONTHLY -> "monthly_${capturedYear}_$capturedMonth"
        PlanTab.WEEKLY -> "weekly_${capturedYear}_$capturedWeek"
    }

    val rawDbMarkdown = remember(editorKey) {
        when (capturedTab) {
            PlanTab.MISSION -> state.repository.getMissionStatement()
            PlanTab.ANNUAL -> state.repository.getPlanning(capturedYear, capturedMonth, capturedWeek).annual
            PlanTab.MONTHLY -> state.repository.getPlanning(capturedYear, capturedMonth, capturedWeek).monthly
            PlanTab.WEEKLY -> state.repository.getPlanning(capturedYear, capturedMonth, capturedWeek).weekly
        }
    }
    val placeholderHint = when (capturedTab) {
        PlanTab.MISSION -> stringResource(Res.string.bl_plan_hint_mission)
        PlanTab.ANNUAL -> stringResource(Res.string.bl_plan_hint_annual, capturedYear)
        PlanTab.MONTHLY -> stringResource(Res.string.bl_plan_hint_monthly, capturedYear, capturedMonth)
        PlanTab.WEEKLY -> stringResource(Res.string.bl_plan_hint_weekly, capturedYear, capturedWeek)
    }

    val hyphenState = remember(editorKey) {
        createBookLineHyphenState().apply { setMarkdown(rawDbMarkdown) }
    }
    var lastSavedMarkdown by remember(editorKey) { mutableStateOf(hyphenState.toMarkdownClean()) }
    var isRawMode by remember(editorKey) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = rawDbMarkdown)
    var dirtyCounter by remember(editorKey) { mutableStateOf(0) }
    var savedNotice by remember(editorKey) { mutableStateOf("") }
    val savedLabel = stringResource(Res.string.bl_saved_check)
    val editingLabel = stringResource(Res.string.bl_editing_status)

    // 각 editorKey 시점의 (tab, year, month, week)를 값으로 고정 캡처해,
    // 탭 전환 직후 DisposableEffect.onDispose가 새 탭으로 덮어쓰는 버그를 원천 차단한다.
    fun persistFor(tab: PlanTab, y: Int, m: Int, w: Int, md: String) {
        if (md == lastSavedMarkdown) return
        when (tab) {
            PlanTab.MISSION -> state.repository.saveMissionStatement(md)
            PlanTab.ANNUAL -> state.repository.saveAnnualPlanning(y, md)
            PlanTab.MONTHLY -> state.repository.saveMonthlyPlanning(y, m, md)
            PlanTab.WEEKLY -> state.repository.saveWeeklyPlanning(y, w, md)
        }
        lastSavedMarkdown = md
        savedNotice = savedLabel
    }

    LaunchedEffect(editorKey, dirtyCounter) {
        if (dirtyCounter == 0) return@LaunchedEffect
        val currentMd = hyphenState.toMarkdownClean()
        if (currentMd == lastSavedMarkdown) return@LaunchedEffect
        savedNotice = editingLabel
        delay(600)
        persistFor(capturedTab, capturedYear, capturedMonth, capturedWeek, hyphenState.toMarkdownClean())
    }

    DisposableEffect(editorKey) {
        val tabAtMount = capturedTab
        val yearAtMount = capturedYear
        val monthAtMount = capturedMonth
        val weekAtMount = capturedWeek
        onDispose {
            val md = hyphenState.toMarkdownClean()
            if (md != lastSavedMarkdown) {
                when (tabAtMount) {
                    PlanTab.MISSION -> state.repository.saveMissionStatement(md)
                    PlanTab.ANNUAL -> state.repository.saveAnnualPlanning(yearAtMount, md)
                    PlanTab.MONTHLY -> state.repository.saveMonthlyPlanning(yearAtMount, monthAtMount, md)
                    PlanTab.WEEKLY -> state.repository.saveWeeklyPlanning(yearAtMount, weekAtMount, md)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header + Tabs + Period controls
        Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(Res.string.bl_planning_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))

                    if (activeTab != PlanTab.MISSION) {
                        TextButton(onClick = { year-- }) { Text("◀") }
                        Text(stringResource(Res.string.bl_year_label, year), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { year++ }) { Text("▶") }
                    }
                    if (activeTab == PlanTab.MONTHLY) {
                        TextButton(onClick = { if (month > 1) month-- else { month = 12; year-- } }) { Text("◀") }
                        Text(stringResource(Res.string.bl_month_num_label, month), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { if (month < 12) month++ else { month = 1; year++ } }) { Text("▶") }
                    }
                    if (activeTab == PlanTab.WEEKLY) {
                        TextButton(onClick = { if (week > 1) week-- }) { Text("◀") }
                        Text(stringResource(Res.string.bl_week_num_label, week), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { if (week < 53) week++ }) { Text("▶") }
                    }

                    if (savedNotice.isNotBlank()) {
                        Text(savedNotice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Button(onClick = {
                        persistFor(capturedTab, capturedYear, capturedMonth, capturedWeek, hyphenState.toMarkdownClean())
                    }) { Text(stringResource(Res.string.bl_save)) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlanTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { state.activePlanTab = tab },
                            label = { Text("${tab.icon()} ${stringResource(tab.labelRes())}", style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
            }
        }
        HorizontalDivider()

        val scrollState = rememberScrollState()
        BookLineMarkdownEditor(
            state = hyphenState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            showToolbar = true,
            hintText = placeholderHint,
            isRawMode = isRawMode,
            rawTextFieldState = rawTextFieldState,
            onToggleRawMode = {
                isRawMode = toggleHyphenRawMode(
                    state = hyphenState,
                    currentIsRawMode = isRawMode,
                    rawTextFieldState = rawTextFieldState,
                    onMarkdownChange = {
                        if (hyphenState.toMarkdownClean() != lastSavedMarkdown) dirtyCounter++
                    },
                )
            },
            editorScrollState = scrollState,
            textSizePreset = state.editorTextSizePreset,
            lineHeight = state.editorLineHeight,
            fontFamily = state.editorComposeFontFamily,
            onMarkdownChange = {
                if (hyphenState.toMarkdownClean() != lastSavedMarkdown) dirtyCounter++
            },
        )
    }
}
