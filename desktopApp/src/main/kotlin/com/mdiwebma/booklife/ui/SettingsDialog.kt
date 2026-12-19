package com.mdiwebma.booklife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_backup_done
import writer.shared.generated.resources.bl_backup_failed
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_connected_account
import writer.shared.generated.resources.bl_export_zip_backup
import writer.shared.generated.resources.bl_google_account
import writer.shared.generated.resources.bl_google_drive_sign_in
import writer.shared.generated.resources.bl_language_section_title
import writer.shared.generated.resources.bl_last_sync_time
import writer.shared.generated.resources.bl_local_data_backup_title
import writer.shared.generated.resources.bl_markdown_editor_settings_title
import writer.shared.generated.resources.bl_oauth_not_configured
import writer.shared.generated.resources.bl_open_folder
import writer.shared.generated.resources.bl_open_markdown_editor_settings
import writer.shared.generated.resources.bl_save_zip_dialog_title
import writer.shared.generated.resources.bl_settings_dialog_title
import writer.shared.generated.resources.bl_sign_out
import writer.shared.generated.resources.bl_sync_guide_msg
import writer.shared.generated.resources.bl_sync_in_progress
import writer.shared.generated.resources.bl_sync_now_btn
import writer.shared.generated.resources.bl_sync_section_title
import writer.shared.generated.resources.bl_text_size_larger
import writer.shared.generated.resources.bl_text_size_reset
import writer.shared.generated.resources.bl_text_size_smaller
import writer.shared.generated.resources.bl_theme_section_title
import writer.shared.generated.resources.bl_ui_text_size_title
import writer.shared.generated.resources.bl_waiting_browser_auth
import kotlin.math.roundToInt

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
        title = { Text(stringResource(Res.string.bl_settings_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Google Drive Sync section
                Text(stringResource(Res.string.bl_sync_section_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (!syncManager.auth.isConfigured()) {
                    Text(
                        stringResource(Res.string.bl_oauth_not_configured),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (syncState.isSignedIn) {
                    Text(
                        stringResource(Res.string.bl_connected_account, syncState.accountEmail.ifBlank { stringResource(Res.string.bl_google_account) }),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (syncState.lastSyncTimeMs > 0L) {
                        Text(
                            stringResource(Res.string.bl_last_sync_time, dateFormat.format(Date(syncState.lastSyncTimeMs))),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    syncState.lastSummary?.let { summary ->
                        Text(summary.labelRes(), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !syncState.isSyncing,
                            onClick = { scope.launch { syncManager.syncNow() } },
                        ) {
                            val syncLabel = if (syncState.isSyncing) {
                                val base = stringResource(Res.string.bl_sync_in_progress)
                                if (syncState.totalFiles > 0) "$base (${syncState.completedFiles}/${syncState.totalFiles})" else base
                            } else {
                                stringResource(Res.string.bl_sync_now_btn)
                            }
                            Text(syncLabel)
                        }
                        OutlinedButton(
                            enabled = !syncState.isSyncing,
                            onClick = { syncManager.signOut() },
                        ) {
                            Text(stringResource(Res.string.bl_sign_out))
                        }
                    }
                } else {
                    Text(
                        stringResource(Res.string.bl_sync_guide_msg),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        enabled = !syncState.isSyncing,
                        onClick = { scope.launch { syncManager.signIn() } },
                    ) {
                        Text(if (syncState.isSyncing) stringResource(Res.string.bl_waiting_browser_auth) else stringResource(Res.string.bl_google_drive_sign_in))
                    }
                }
                syncState.lastError?.let { err ->
                    Text(err.labelRes(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                HorizontalDivider()

                // Theme section
                Text(stringResource(Res.string.bl_theme_section_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = state.themePreference == pref,
                            onClick = { state.themePreference = pref },
                            label = { Text(pref.labelRes(), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                HorizontalDivider()

                // Language section
                Text(stringResource(Res.string.bl_language_section_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguagePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = state.languagePreference == pref,
                            onClick = { state.languagePreference = pref },
                            label = { Text(pref.labelRes(), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                HorizontalDivider()

                // UI Text Size section
                Text(stringResource(Res.string.bl_ui_text_size_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        enabled = state.uiFontScale > 0.81f,
                        onClick = { state.stepUiFontScale(-1) },
                    ) {
                        Text(stringResource(Res.string.bl_text_size_smaller))
                    }
                    Text(
                        text = "${(state.uiFontScale * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(
                        enabled = state.uiFontScale < 1.49f,
                        onClick = { state.stepUiFontScale(+1) },
                    ) {
                        Text(stringResource(Res.string.bl_text_size_larger))
                    }
                    if ((state.uiFontScale * 100f).roundToInt() != 100) {
                        TextButton(onClick = { state.uiFontScale = 1.0f }) {
                            Text(stringResource(Res.string.bl_text_size_reset))
                        }
                    }
                }

                HorizontalDivider()

                // Markdown Editor Settings section
                Text(stringResource(Res.string.bl_markdown_editor_settings_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = { state.showMarkdownEditorSettingsDialog = true },
                ) {
                    Text(stringResource(Res.string.bl_open_markdown_editor_settings))
                }

                HorizontalDivider()

                // Data Folder & ZIP Backup
                var backupResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
                val saveZipTitle = stringResource(Res.string.bl_save_zip_dialog_title)
                Text(stringResource(Res.string.bl_local_data_backup_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(dataDir.absolutePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dataDir)
                            }
                        },
                    ) {
                        Text(stringResource(Res.string.bl_open_folder))
                    }
                    OutlinedButton(
                        onClick = {
                            val fd = FileDialog(null as Frame?, saveZipTitle, FileDialog.SAVE)
                            fd.file = "booklife_backup.zip"
                            fd.isVisible = true
                            val dir = fd.directory
                            val fileName = fd.file
                            if (dir != null && fileName != null) {
                                val out = File(dir, if (fileName.endsWith(".zip", true)) fileName else "$fileName.zip")
                                runCatching {
                                    BookLifeExportUtils.exportBackupZip(state.repository.db, dataDir, out)
                                    backupResult = true to out.name
                                }.onFailure { err ->
                                    backupResult = false to (err.message ?: "")
                                }
                            }
                        },
                    ) {
                        Text(stringResource(Res.string.bl_export_zip_backup))
                    }
                }
                backupResult?.let { (ok, detail) ->
                    val msg = if (ok) stringResource(Res.string.bl_backup_done, detail)
                    else stringResource(Res.string.bl_backup_failed, detail)
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_close)) }
        },
    )
}
