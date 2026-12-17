package com.mdiwebma.booklife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mdiwebma.booklife.data.BookLifeExportUtils
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.booklife.sync.DesktopSyncManager
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BookLifeSettingsDialog(
    state: BookLifeAppState,
    syncManager: DesktopSyncManager,
    dataDir: File = BookLifePaths.defaultDataDir(),
    onDismiss: () -> Unit,
) {
    val syncState by syncManager.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val dateFormat = remember { SimpleDateFormat("yyyy.MM.dd HH:mm:ss", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("BookLife Desktop 설정", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Google Drive Sync section
                Text("Google Drive 동기화 (appDataFolder)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (!syncManager.auth.isConfigured()) {
                    Text(
                        "local.properties에 Google OAuth Client ID/Secret이 설정되지 않았습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (syncState.isSignedIn) {
                    Text(
                        "연결된 계정: ${syncState.accountEmail.ifBlank { "Google 계정" }}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (syncState.lastSyncTimeMs > 0L) {
                        Text(
                            "마지막 동기화: ${dateFormat.format(Date(syncState.lastSyncTimeMs))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (syncState.lastSummary.isNotBlank()) {
                        Text(syncState.lastSummary, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !syncState.isSyncing,
                            onClick = { scope.launch { syncManager.syncNow() } },
                        ) {
                            Text(if (syncState.isSyncing) "동기화 중..." else "지금 동기화")
                        }
                        OutlinedButton(
                            enabled = !syncState.isSyncing,
                            onClick = { syncManager.signOut() },
                        ) {
                            Text("로그아웃")
                        }
                    }
                } else {
                    Text(
                        "Android BookLine과 동일한 Google 계정으로 로그인하면 책장·노트·일기·글쓰기가 자동 동기화됩니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        enabled = !syncState.isSyncing,
                        onClick = { scope.launch { syncManager.signIn() } },
                    ) {
                        Text(if (syncState.isSyncing) "브라우저 인증 대기 중..." else "Google Drive 로그인")
                    }
                }
                syncState.lastError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                HorizontalDivider()

                // Theme section
                Text("화면 테마", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = state.themePreference == pref,
                            onClick = { state.themePreference = pref },
                            label = { Text(pref.label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                HorizontalDivider()

                // Data Folder & ZIP Backup
                var backupMessage by remember { mutableStateOf("") }
                Text("로컬 데이터 · ZIP 백업", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(dataDir.absolutePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dataDir)
                            }
                        },
                    ) {
                        Text("폴더 열기")
                    }
                    OutlinedButton(
                        onClick = {
                            val fd = FileDialog(null as Frame?, "BookLife ZIP 백업 저장", FileDialog.SAVE)
                            fd.file = "booklife_backup.zip"
                            fd.isVisible = true
                            val dir = fd.directory
                            val fileName = fd.file
                            if (dir != null && fileName != null) {
                                val out = File(dir, if (fileName.endsWith(".zip", true)) fileName else "$fileName.zip")
                                runCatching {
                                    BookLifeExportUtils.exportBackupZip(state.repository.db, dataDir, out)
                                    backupMessage = "백업 완료: ${out.name}"
                                }.onFailure { err ->
                                    backupMessage = "백업 실패: ${err.message}"
                                }
                            }
                        },
                    ) {
                        Text("ZIP 백업 내보내기")
                    }
                }
                if (backupMessage.isNotBlank()) {
                    Text(backupMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}
