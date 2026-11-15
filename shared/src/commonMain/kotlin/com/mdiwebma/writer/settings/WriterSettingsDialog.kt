package com.mdiwebma.writer.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriterSettingsDialog(
    selectedTextSizeLevel: Int,
    onSelectTextSizeLevel: (Int) -> Unit,
    selectedFontFamily: EditorFontFamily = EditorFontFamily.Default,
    onSelectFontFamily: (EditorFontFamily) -> Unit = {},
    onSetDefaultMarkdownApp: () -> String,
    onDismiss: () -> Unit,
) {
    var defaultAppStatus by remember { mutableStateOf<String?>(null) }
    var showSystemFontPicker by remember { mutableStateOf(false) }
    val systemFonts = remember { listSystemFontFamilies() }
    val currentPreset = EditorTextSizePreset.fromLevel(selectedTextSizeLevel)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("설정") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "텍스트 크기 (${currentPreset.label}, 본문 ${currentPreset.bodyFontSize.value.toInt()}sp)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EditorTextSizePreset.PRESETS.forEach { preset ->
                            val isSelected = preset.level == selectedTextSizeLevel
                            Surface(
                                onClick = { onSelectTextSizeLevel(preset.level) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "제목 H1 ${currentPreset.h1FontSize.value.toInt()}sp · 코드 ${currentPreset.codeBlockFontSize.value.toInt()}sp · 표 ${currentPreset.tableFontSize.value.toInt()}sp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "폰트 (${selectedFontFamily.label})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EditorFontFamily.BUILTIN_OPTIONS.forEach { fontOption ->
                            val isSelected = fontOption == selectedFontFamily
                            Surface(
                                onClick = { onSelectFontFamily(fontOption) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                            ) {
                                Text(
                                    text = fontOption.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    if (systemFonts.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showSystemFontPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val buttonLabel = if (selectedFontFamily is EditorFontFamily.System) {
                                "시스템 폰트: ${selectedFontFamily.familyName} (변경)"
                            } else {
                                "시스템 폰트 선택..."
                            }
                            Text(buttonLabel)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "파일 연결",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(
                        onClick = { defaultAppStatus = onSetDefaultMarkdownApp() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("md 확장자 기본 연결 프로그램으로 지정")
                    }
                    defaultAppStatus?.let { status ->
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("닫기")
            }
        },
    )

    if (showSystemFontPicker) {
        SystemFontPickerDialog(
            systemFonts = systemFonts,
            selectedFamilyName = (selectedFontFamily as? EditorFontFamily.System)?.familyName,
            onSelectFont = { familyName ->
                onSelectFontFamily(EditorFontFamily.System(familyName))
                showSystemFontPicker = false
            },
            onDismiss = { showSystemFontPicker = false },
        )
    }
}

@Composable
private fun SystemFontPickerDialog(
    systemFonts: List<String>,
    selectedFamilyName: String?,
    onSelectFont: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filteredFonts = remember(systemFonts, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) systemFonts
        else systemFonts.filter { it.contains(trimmed, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("시스템 폰트 선택") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("폰트 이름 검색...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    items(filteredFonts, key = { it }) { familyName ->
                        val isSelected = familyName == selectedFamilyName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectFont(familyName) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = familyName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            if (isSelected) {
                                Text(
                                    text = "선택됨",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("닫기")
            }
        },
    )
}
