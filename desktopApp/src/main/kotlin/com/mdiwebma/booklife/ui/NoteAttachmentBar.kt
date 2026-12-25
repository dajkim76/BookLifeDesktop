package com.mdiwebma.booklife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_attach_image
import writer.shared.generated.resources.bl_cancel
import writer.shared.generated.resources.bl_change_image
import writer.shared.generated.resources.bl_delete
import writer.shared.generated.resources.bl_pick_image_title
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Locale

private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "avif", "heic", "heif")

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

fun pickLocalImageFile(title: String = "첨부할 이미지 선택"): File? {
    val fd = FileDialog(null as Frame?, title, FileDialog.LOAD)
    fd.setFilenameFilter { _, name ->
        name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
    }
    fd.isVisible = true
    val dir = fd.directory ?: return null
    val file = fd.file ?: return null
    return File(dir, file).takeIf { it.exists() && it.isFile }
}

@Composable
fun NoteAttachmentControls(
    attachedFile: File?,
    onAttachPicked: (File) -> Unit,
    onClearAttachment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pickTitle = stringResource(Res.string.bl_pick_image_title)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = {
                pickLocalImageFile(pickTitle)?.let(onAttachPicked)
            },
        ) {
            Text(
                stringResource(if (attachedFile == null) Res.string.bl_attach_image else Res.string.bl_change_image),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        if (attachedFile != null && attachedFile.exists()) {
            val sizeLabel = remember(attachedFile.absolutePath, attachedFile.lastModified()) {
                formatFileSize(attachedFile.length())
            }
            Text(
                text = "${attachedFile.name} · $sizeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(onClick = onClearAttachment) {
                Text("✕", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun NoteAttachmentPreview(
    attachedFile: File?,
    modifier: Modifier = Modifier,
) {
    if (attachedFile == null || !attachedFile.exists()) return
    Surface(
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        AsyncImage(
            model = attachedFile,
            contentDescription = attachedFile.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp)),
        )
    }
}

@Composable
fun DeleteConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                onClick = onConfirm,
            ) {
                Text(stringResource(Res.string.bl_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_cancel)) }
        },
    )
}
