package com.mdiwebma.booklife.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mdiwebma.booklife.config.BookLifeBuildConfig
import com.mdiwebma.booklife.data.BookLifeExportUtils
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.booklife.sync.DesktopSyncManager
import com.mdiwebma.gsync.model.SyncInfo
import com.mdiwebma.writer.editor.PlatformVerticalScrollbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.text.DecimalFormat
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
import writer.shared.generated.resources.bl_menu_check_updates
import writer.shared.generated.resources.bl_oauth_not_configured
import writer.shared.generated.resources.bl_open_folder
import writer.shared.generated.resources.bl_open_markdown_editor_settings
import writer.shared.generated.resources.bl_save_zip_dialog_title
import writer.shared.generated.resources.bl_settings_dialog_title
import writer.shared.generated.resources.bl_sign_out
import writer.shared.generated.resources.bl_sync_guide_msg
import writer.shared.generated.resources.bl_sync_in_progress
import writer.shared.generated.resources.bl_sync_info_blobs_empty
import writer.shared.generated.resources.bl_sync_info_blobs_fmt
import writer.shared.generated.resources.bl_sync_info_blobs_label
import writer.shared.generated.resources.bl_sync_info_blobs_with_time_fmt
import writer.shared.generated.resources.bl_sync_info_btn
import writer.shared.generated.resources.bl_sync_info_device_id
import writer.shared.generated.resources.bl_sync_info_none
import writer.shared.generated.resources.bl_sync_info_snapshot_device_id
import writer.shared.generated.resources.bl_sync_info_snapshot_header
import writer.shared.generated.resources.bl_sync_info_snapshot_revision
import writer.shared.generated.resources.bl_sync_info_snapshot_size
import writer.shared.generated.resources.bl_sync_info_snapshot_time
import writer.shared.generated.resources.bl_sync_info_title
import writer.shared.generated.resources.bl_sync_now_btn
import writer.shared.generated.resources.bl_sync_section_title
import writer.shared.generated.resources.bl_text_size_larger
import writer.shared.generated.resources.bl_text_size_reset
import writer.shared.generated.resources.bl_text_size_smaller
import writer.shared.generated.resources.bl_theme_section_title
import writer.shared.generated.resources.bl_ui_text_size_title
import writer.shared.generated.resources.bl_update_auto_check_24h
import writer.shared.generated.resources.bl_update_current_version
import writer.shared.generated.resources.bl_update_section_title
import writer.shared.generated.resources.bl_waiting_browser_auth
import kotlin.math.roundToInt

@Composable
fun BookLifeSettingsDialog(
    state: BookLifeAppState,
    syncManager: DesktopSyncManager,
    dataDir: File = BookLifePaths.defaultDataDir(),
    onCheckForUpdates: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val syncState by syncManager.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val dateFormat = remember { SimpleDateFormat("yyyy.MM.dd HH:mm:ss", Locale.getDefault()) }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    var viewportHeightPx by remember { mutableStateOf(0) }
    var syncInfoForDialog by remember { mutableStateOf<SyncInfo?>(null) }

    val openSyncInfo: () -> Unit = {
        scope.launch {
            syncInfoForDialog = withContext(Dispatchers.IO) {
                runCatching { syncManager.getSyncInfo() }.getOrNull()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.bl_settings_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (scrollState.maxValue > 0) 12.dp else 0.dp)
                        .onSizeChanged { viewportHeightPx = it.height }
                        .verticalScroll(scrollState),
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
                            onClick = { state.requestLeaveIfDirty { syncManager.startSyncInBackground() } },
                        ) {
                            val syncLabel = if (syncState.isSyncing) {
                                syncProgressText(
                                    base = stringResource(Res.string.bl_sync_in_progress),
                                    completed = syncState.completedFiles,
                                    total = syncState.totalFiles,
                                )
                            } else {
                                AnnotatedString(stringResource(Res.string.bl_sync_now_btn))
                            }
                            Text(syncLabel)
                        }
                        OutlinedButton(onClick = openSyncInfo) {
                            Text(stringResource(Res.string.bl_sync_info_btn))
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !syncState.isSyncing,
                            onClick = { scope.launch { syncManager.signIn() } },
                        ) {
                            Text(if (syncState.isSyncing) stringResource(Res.string.bl_waiting_browser_auth) else stringResource(Res.string.bl_google_drive_sign_in))
                        }
                        OutlinedButton(onClick = openSyncInfo) {
                            Text(stringResource(Res.string.bl_sync_info_btn))
                        }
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

                // Updates section
                Text(stringResource(Res.string.bl_update_section_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(Res.string.bl_update_current_version, BookLifeBuildConfig.APP_VERSION),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = state.autoCheckUpdates,
                        onCheckedChange = { state.autoCheckUpdates = it },
                    )
                    Text(
                        stringResource(Res.string.bl_update_auto_check_24h),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedButton(
                    enabled = !state.isCheckingForUpdates,
                    onClick = onCheckForUpdates,
                ) {
                    Text(stringResource(Res.string.bl_menu_check_updates))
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
                if (scrollState.maxValue > 0 && viewportHeightPx > 0) {
                    PlatformVerticalScrollbar(
                        scrollState = scrollState,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .height(with(density) { viewportHeightPx.toDp() }),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_close)) }
        },
    )

    syncInfoForDialog?.let { info ->
        DesktopSyncInfoDialog(
            info = info,
            onDismiss = { syncInfoForDialog = null },
        )
    }
}

@Composable
private fun DesktopSyncInfoDialog(
    info: SyncInfo,
    onDismiss: () -> Unit,
) {
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    val none = stringResource(Res.string.bl_sync_info_none)
    val deviceId = info.deviceId ?: none
    val hasSnapshot = !info.lastSnapshotId.isNullOrBlank() || info.lastSnapshotRevision > 0L
    val snapRevisionBase = if (info.lastSnapshotRevision > 0L) "#${info.lastSnapshotRevision}" else none
    val snapRevision = "$snapRevisionBase (Operation Sequence: ${info.localOpSeq})"
    val snapDeviceId = info.lastSnapshotDeviceId ?: none
    val snapSize = if (info.lastSnapshotSizeBytes > 0L) formatSyncByteSize(info.lastSnapshotSizeBytes) else none
    val snapTime = if (info.lastSnapshotTimeMs > 0L) dateFormat.format(Date(info.lastSnapshotTimeMs)) else none
    val blobsText = if (info.remoteBlobsCount != null && info.remoteBlobsTotalBytes != null) {
        val sizeStr = formatSyncByteSize(info.remoteBlobsTotalBytes!!)
        if (info.remoteBlobsUpdatedAtMs > 0L) {
            stringResource(
                Res.string.bl_sync_info_blobs_with_time_fmt,
                info.remoteBlobsCount!!,
                sizeStr,
                dateFormat.format(Date(info.remoteBlobsUpdatedAtMs)),
            )
        } else {
            stringResource(Res.string.bl_sync_info_blobs_fmt, info.remoteBlobsCount!!, sizeStr)
        }
    } else {
        stringResource(Res.string.bl_sync_info_blobs_empty)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.bl_sync_info_title), fontWeight = FontWeight.Bold) },
        text = {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(Res.string.bl_sync_info_device_id, deviceId),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(Res.string.bl_sync_info_snapshot_header),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (hasSnapshot) {
                        Text(
                            stringResource(Res.string.bl_sync_info_snapshot_revision, snapRevision),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            stringResource(Res.string.bl_sync_info_snapshot_device_id, snapDeviceId),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            stringResource(Res.string.bl_sync_info_snapshot_size, snapSize),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            stringResource(Res.string.bl_sync_info_snapshot_time, snapTime),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        Text(
                            none,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(Res.string.bl_sync_info_blobs_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        blobsText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_close)) }
        },
    )
}

private fun formatSyncByteSize(bytes: Long): String {
    if (bytes < 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024.0 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    val readable = if (idx == 0) "$bytes B" else "${DecimalFormat("#.##").format(value)} ${units[idx]}"
    val exact = DecimalFormat("###,###").format(bytes)
    return if (idx == 0) readable else "$readable ($exact B)"
}
