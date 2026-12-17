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

private enum class PlanTab(val label: String, val icon: String) {
    MISSION("사명서", "📜"),
    ANNUAL("연간 목표", "📅"),
    MONTHLY("월간 계획", "🗓"),
    WEEKLY("주간 실행", "✅"),
}

@Composable
fun PlanningBoardPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val defaultWeek = remember(today) { today.get(WeekFields.of(Locale.getDefault()).weekOfYear()) }

    var activeTab by remember { mutableStateOf(PlanTab.MISSION) }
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
    val placeholderHint = remember(editorKey) {
        when (capturedTab) {
            PlanTab.MISSION -> "나의 사명서를 마크다운으로 작성하세요..."
            PlanTab.ANNUAL -> "${capturedYear}년 연간 목표를 마크다운으로 작성하세요..."
            PlanTab.MONTHLY -> "${capturedYear}년 ${capturedMonth}월 계획을 마크다운으로 작성하세요..."
            PlanTab.WEEKLY -> "${capturedYear}년 ${capturedWeek}주차 실행 계획을 마크다운으로 작성하세요..."
        }
    }

    val hyphenState = remember(editorKey) {
        createBookLineHyphenState().apply { setMarkdown(rawDbMarkdown) }
    }
    var lastSavedMarkdown by remember(editorKey) { mutableStateOf(hyphenState.toMarkdownClean()) }
    var isRawMode by remember(editorKey) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = rawDbMarkdown)
    var dirtyCounter by remember(editorKey) { mutableStateOf(0) }
    var savedNotice by remember(editorKey) { mutableStateOf("") }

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
        savedNotice = "저장됨 ✓"
    }

    LaunchedEffect(editorKey, dirtyCounter) {
        if (dirtyCounter == 0) return@LaunchedEffect
        val currentMd = hyphenState.toMarkdownClean()
        if (currentMd == lastSavedMarkdown) return@LaunchedEffect
        savedNotice = "편집 중..."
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
                    Text("🎯 사명서 · 플래닝", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))

                    if (activeTab != PlanTab.MISSION) {
                        TextButton(onClick = { year-- }) { Text("◀") }
                        Text("${year}년", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { year++ }) { Text("▶") }
                    }
                    if (activeTab == PlanTab.MONTHLY) {
                        TextButton(onClick = { if (month > 1) month-- else { month = 12; year-- } }) { Text("◀") }
                        Text("${month}월", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { if (month < 12) month++ else { month = 1; year++ } }) { Text("▶") }
                    }
                    if (activeTab == PlanTab.WEEKLY) {
                        TextButton(onClick = { if (week > 1) week-- }) { Text("◀") }
                        Text("${week}주차", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { if (week < 53) week++ }) { Text("▶") }
                    }

                    if (savedNotice.isNotBlank()) {
                        Text(savedNotice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Button(onClick = {
                        persistFor(capturedTab, capturedYear, capturedMonth, capturedWeek, hyphenState.toMarkdownClean())
                    }) { Text("저장") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlanTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text("${tab.icon} ${tab.label}", style = MaterialTheme.typography.labelMedium) },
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
            onMarkdownChange = {
                if (hyphenState.toMarkdownClean() != lastSavedMarkdown) dirtyCounter++
            },
        )
    }
}
