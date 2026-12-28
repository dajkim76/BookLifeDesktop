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
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.close
import writer.shared.generated.resources.settings_file_association
import writer.shared.generated.resources.settings_font_header
import writer.shared.generated.resources.settings_line_spacing_header
import writer.shared.generated.resources.settings_selected
import writer.shared.generated.resources.settings_set_default_md_app
import writer.shared.generated.resources.settings_system_font_dialog_title
import writer.shared.generated.resources.settings_system_font_search_hint
import writer.shared.generated.resources.settings_system_font_select
import writer.shared.generated.resources.settings_system_font_selected
import writer.shared.generated.resources.settings_text_size_detail
import writer.shared.generated.resources.settings_text_size_header
import writer.shared.generated.resources.settings_title

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriterSettingsDialog(
    selectedTextSizeLevel: Int,
    onSelectTextSizeLevel: (Int) -> Unit,
    selectedLineHeightLevel: Int = EditorLineHeightPreset.DEFAULT_LEVEL,
    onSelectLineHeightLevel: (Int) -> Unit = {},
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
        title = { Text(stringResource(Res.string.settings_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                            Res.string.settings_text_size_header,
                            currentPreset.localizedLabel(),
                            currentPreset.bodyFontSize.value.toInt(),
                        ),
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
                                    text = preset.localizedLabel(),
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
                        text = stringResource(
                            Res.string.settings_text_size_detail,
                            currentPreset.h1FontSize.value.toInt(),
                            currentPreset.codeBlockFontSize.value.toInt(),
                            currentPreset.tableFontSize.value.toInt(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                LineHeightSettingsSection(
                    selectedLineHeightLevel = selectedLineHeightLevel,
                    onSelectLineHeightLevel = onSelectLineHeightLevel,
                )

                FontFamilySettingsSection(
                    selectedFontFamily = selectedFontFamily,
                    systemFonts = systemFonts,
                    onSelectFontFamily = onSelectFontFamily,
                    onOpenSystemFontPicker = { showSystemFontPicker = true },
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(Res.string.settings_file_association),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(
                        onClick = { defaultAppStatus = onSetDefaultMarkdownApp() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(Res.string.settings_set_default_md_app))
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
                Text(stringResource(Res.string.close))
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
fun MarkdownViewerSettingsDialog(
    title: String,
    selectedLineHeightLevel: Int = EditorLineHeightPreset.DEFAULT_LEVEL,
    onSelectLineHeightLevel: (Int) -> Unit = {},
    selectedFontFamily: EditorFontFamily = EditorFontFamily.Default,
    onSelectFontFamily: (EditorFontFamily) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var showSystemFontPicker by remember { mutableStateOf(false) }
    val systemFonts = remember { listSystemFontFamilies() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LineHeightSettingsSection(
                    selectedLineHeightLevel = selectedLineHeightLevel,
                    onSelectLineHeightLevel = onSelectLineHeightLevel,
                )

                FontFamilySettingsSection(
                    selectedFontFamily = selectedFontFamily,
                    systemFonts = systemFonts,
                    onSelectFontFamily = onSelectFontFamily,
                    onOpenSystemFontPicker = { showSystemFontPicker = true },
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(Res.string.close))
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LineHeightSettingsSection(
    selectedLineHeightLevel: Int,
    onSelectLineHeightLevel: (Int) -> Unit,
) {
    val currentLineHeightPreset = EditorLineHeightPreset.fromLevel(selectedLineHeightLevel)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(
                Res.string.settings_line_spacing_header,
                currentLineHeightPreset.localizedLabel(),
            ),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EditorLineHeightPreset.PRESETS.forEach { preset ->
                val isSelected = preset.level == selectedLineHeightLevel
                Surface(
                    onClick = { onSelectLineHeightLevel(preset.level) },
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
                        text = preset.localizedLabel(),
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontFamilySettingsSection(
    selectedFontFamily: EditorFontFamily,
    systemFonts: List<String>,
    onSelectFontFamily: (EditorFontFamily) -> Unit,
    onOpenSystemFontPicker: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.settings_font_header, selectedFontFamily.localizedLabel()),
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
                        text = fontOption.localizedLabel(),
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
                onClick = onOpenSystemFontPicker,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val buttonLabel = if (selectedFontFamily is EditorFontFamily.System) {
                    stringResource(Res.string.settings_system_font_selected, selectedFontFamily.familyName)
                } else {
                    stringResource(Res.string.settings_system_font_select)
                }
                Text(buttonLabel)
            }
        }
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
        title = { Text(stringResource(Res.string.settings_system_font_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(Res.string.settings_system_font_search_hint)) },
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
                                    text = stringResource(Res.string.settings_selected),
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
                Text(stringResource(Res.string.close))
            }
        },
    )
}
