package com.mdiwebma.booklife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mdiwebma.booklife.data.ReadingTimerState
import kotlinx.coroutines.delay

@Composable
fun SidebarReadingTimerWidget(
    timer: ReadingTimerState,
    onTogglePause: () -> Unit,
    onRequestFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer.isRunning, timer.bookId) {
        while (timer.isRunning) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }

    val totalSec = (timer.elapsedMillis(nowMs) / 1000L).coerceAtLeast(0L)
    val hh = totalSec / 3600L
    val mm = (totalSec % 3600L) / 60L
    val ss = totalSec % 60L
    val formatted = "%02d:%02d:%02d".format(hh, mm, ss)

    Surface(
        shape = RoundedCornerShape(8.dp),
        tonalElevation = 3.dp,
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "⏱ ${timer.bookTitle}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatted + if (!timer.isRunning) " (일시정지)" else "",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTogglePause) {
                    Text(if (timer.isRunning) "⏸ 정지" else "▶ 재개", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onRequestFinish) {
                    Text("⏹ 완료", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun ReadingFinishConfirmDialog(
    timer: ReadingTimerState,
    state: BookLifeAppState,
    onDismiss: () -> Unit,
) {
    val book = remember(timer.bookId) { state.repository.getPostById(timer.bookId) }
    val bookInfo = remember(book) { book?.parsedBookInfo() }
    val initialMins = remember(timer) { timer.elapsedMinutes().coerceAtLeast(1) }

    var minutesDraft by remember(timer) { mutableStateOf(initialMins.toString()) }
    var upToPageDraft by remember(timer, bookInfo) { mutableStateOf(bookInfo?.upToPage?.takeIf { it > 0 }?.toString().orEmpty()) }
    var quickNoteDraft by remember(timer) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("독서 기록 저장") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📖 ${timer.bookTitle}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = minutesDraft,
                    onValueChange = { minutesDraft = it.filter(Char::isDigit) },
                    label = { Text("독서 시간 (분)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = upToPageDraft,
                    onValueChange = { upToPageDraft = it.filter(Char::isDigit) },
                    label = { Text("읽은 페이지 (선택${bookInfo?.page?.takeIf { it > 0 }?.let { " / 총 ${it}p" }.orEmpty()})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = quickNoteDraft,
                    onValueChange = { quickNoteDraft = it },
                    label = { Text("간단한 독서 메모 (선택)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = minutesDraft.toIntOrNull() ?: 0
                    val page = upToPageDraft.toIntOrNull()
                    state.finishReadingTimer(mins, page, quickNoteDraft)
                },
            ) { Text("저장") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { state.discardReadingTimer() }) {
                    Text("기록 안 함", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("계속 읽기") }
            }
        },
    )
}
