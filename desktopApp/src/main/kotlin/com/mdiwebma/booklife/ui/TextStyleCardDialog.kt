package com.mdiwebma.booklife.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import com.mdiwebma.booklife.data.BookLifeExportUtils
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.bl_close
import writer.shared.generated.resources.bl_copied_clipboard_fail
import writer.shared.generated.resources.bl_copied_clipboard_ok
import writer.shared.generated.resources.bl_copy_clipboard
import writer.shared.generated.resources.bl_save_png
import writer.shared.generated.resources.bl_save_png_dialog_title
import writer.shared.generated.resources.bl_saved_file_ok
import writer.shared.generated.resources.bl_text_card_quote
import writer.shared.generated.resources.bl_text_card_source
import writer.shared.generated.resources.bl_text_card_title

private sealed interface CardStatus {
    data object CopiedOk : CardStatus
    data object CopiedFail : CardStatus
    data class SavedFile(val fileName: String) : CardStatus
}

@Composable
fun TextStyleCardDialog(
    initialQuote: String,
    initialFooter: String,
    onDismiss: () -> Unit,
) {
    var quote by remember { mutableStateOf(initialQuote) }
    var footer by remember { mutableStateOf(initialFooter) }
    var selectedThemeIdx by remember { mutableStateOf(0) }
    var cardStatus by remember { mutableStateOf<CardStatus?>(null) }
    val pngDialogTitle = stringResource(Res.string.bl_save_png_dialog_title)

    val theme = BookLifeExportUtils.TEXT_CARD_THEMES[selectedThemeIdx]
    val previewBitmap = remember(quote, footer, selectedThemeIdx) {
        BookLifeExportUtils.renderTextStyleCard(quote, footer, theme, sizePx = 540).toComposeImageBitmap()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.bl_text_card_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = stringResource(Res.string.bl_text_card_title),
                    modifier = Modifier.size(260.dp).clip(RoundedCornerShape(10.dp)),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookLifeExportUtils.TEXT_CARD_THEMES.forEachIndexed { idx, t ->
                        FilterChip(
                            selected = selectedThemeIdx == idx,
                            onClick = { selectedThemeIdx = idx },
                            label = { Text(t.name, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(
                    value = quote,
                    onValueChange = { quote = it },
                    label = { Text(stringResource(Res.string.bl_text_card_quote)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = footer,
                    onValueChange = { footer = it },
                    label = { Text(stringResource(Res.string.bl_text_card_source)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val statusText = when (val s = cardStatus) {
                    CardStatus.CopiedOk -> stringResource(Res.string.bl_copied_clipboard_ok)
                    CardStatus.CopiedFail -> stringResource(Res.string.bl_copied_clipboard_fail)
                    is CardStatus.SavedFile -> stringResource(Res.string.bl_saved_file_ok, s.fileName)
                    null -> ""
                }
                if (statusText.isNotBlank()) {
                    Text(statusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val img = BookLifeExportUtils.renderTextStyleCard(quote, footer, theme, sizePx = 1080)
                        val ok = BookLifeExportUtils.copyImageToClipboard(img)
                        cardStatus = if (ok) CardStatus.CopiedOk else CardStatus.CopiedFail
                    },
                ) { Text(stringResource(Res.string.bl_copy_clipboard)) }
                Button(
                    onClick = {
                        val fd = FileDialog(null as Frame?, pngDialogTitle, FileDialog.SAVE)
                        fd.file = "booklife_card.png"
                        fd.isVisible = true
                        val dir = fd.directory
                        val fileName = fd.file
                        if (dir != null && fileName != null) {
                            val out = File(dir, if (fileName.endsWith(".png", true)) fileName else "$fileName.png")
                            BookLifeExportUtils.saveTextStyleCardPng(quote, footer, theme, out)
                            cardStatus = CardStatus.SavedFile(out.name)
                        }
                    },
                ) { Text(stringResource(Res.string.bl_save_png)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_close)) } },
    )
}
