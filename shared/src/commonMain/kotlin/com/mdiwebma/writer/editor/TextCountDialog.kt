package com.mdiwebma.writer.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.model.HyphenTextCounts
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.ok
import writer.shared.generated.resources.text_count_chars_with_spaces
import writer.shared.generated.resources.text_count_chars_without_spaces
import writer.shared.generated.resources.text_count_info
import writer.shared.generated.resources.text_count_lines
import writer.shared.generated.resources.text_count_words

private fun formatWithGrouping(value: Int): String {
    val raw = value.toString()
    if (raw.length <= 3) return raw
    val sb = StringBuilder(raw.length + raw.length / 3)
    var count = 0
    for (i in raw.lastIndex downTo 0) {
        val c = raw[i]
        if (count == 3 && c != '-') {
            sb.append(',')
            count = 0
        }
        sb.append(c)
        if (c != '-') count++
    }
    return sb.reverse().toString()
}

/**
 * Displays an alert dialog with line, word, and character count statistics
 * (both including and excluding spaces).
 */
@Composable
fun TextCountDialog(
    counts: HyphenTextCounts,
    onDismiss: () -> Unit,
) {
    val rows = remember(counts) {
        listOf(
            Res.string.text_count_lines to counts.lineCount,
            Res.string.text_count_words to counts.wordCount,
            Res.string.text_count_chars_with_spaces to counts.charCount,
            Res.string.text_count_chars_without_spaces to counts.charCountWithoutSpaces,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(Res.string.text_count_info),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEachIndexed { index, (labelRes, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatWithGrouping(value),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(Res.string.ok))
            }
        },
    )
}
