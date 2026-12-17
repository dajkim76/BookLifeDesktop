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

@Composable
fun TextStyleCardDialog(
    initialQuote: String,
    initialFooter: String,
    onDismiss: () -> Unit,
) {
    var quote by remember { mutableStateOf(initialQuote) }
    var footer by remember { mutableStateOf(initialFooter) }
    var selectedThemeIdx by remember { mutableStateOf(0) }
    var statusMessage by remember { mutableStateOf("") }

    val theme = BookLifeExportUtils.TEXT_CARD_THEMES[selectedThemeIdx]
    val previewBitmap = remember(quote, footer, selectedThemeIdx) {
        BookLifeExportUtils.renderTextStyleCard(quote, footer, theme, sizePx = 540).toComposeImageBitmap()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("텍스트 스타일 카드 만들기") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = "텍스트 카드 미리보기",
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
                    label = { Text("문장") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = footer,
                    onValueChange = { footer = it },
                    label = { Text("출처 (책 제목 / 저자)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (statusMessage.isNotBlank()) {
                    Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val img = BookLifeExportUtils.renderTextStyleCard(quote, footer, theme, sizePx = 1080)
                        val ok = BookLifeExportUtils.copyImageToClipboard(img)
                        statusMessage = if (ok) "클립보드에 복사되었습니다 ✓" else "클립보드 복사 실패"
                    },
                ) { Text("클립보드 복사") }
                Button(
                    onClick = {
                        val fd = FileDialog(null as Frame?, "텍스트 카드 PNG 저장", FileDialog.SAVE)
                        fd.file = "booklife_card.png"
                        fd.isVisible = true
                        val dir = fd.directory
                        val fileName = fd.file
                        if (dir != null && fileName != null) {
                            val out = File(dir, if (fileName.endsWith(".png", true)) fileName else "$fileName.png")
                            BookLifeExportUtils.saveTextStyleCardPng(quote, footer, theme, out)
                            statusMessage = "저장 완료: ${out.name} ✓"
                        }
                    },
                ) { Text("PNG 저장") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
    )
}
