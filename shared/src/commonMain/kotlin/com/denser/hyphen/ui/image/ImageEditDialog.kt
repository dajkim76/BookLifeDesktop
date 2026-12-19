package com.denser.hyphen.ui.image

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.SubcomposeAsyncImage
import java.io.File
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageEditDialog(
    initialAlt: String = "",
    initialUrl: String = "",
    initialWidth: Int? = null,
    initialHeight: Int? = null,
    imageConfig: HyphenImageConfig = HyphenImageConfig(),
    onDismiss: () -> Unit,
    onConfirm: (url: String, alt: String, width: Int?, height: Int?) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var alt by remember { mutableStateOf(initialAlt) }
    var url by remember { mutableStateOf(initialUrl) }
    var widthText by remember { mutableStateOf(initialWidth?.toString() ?: "") }
    var heightText by remember { mutableStateOf(initialHeight?.toString() ?: "") }
    var showSelectSheet by remember { mutableStateOf(false) }

    val urlFocusRequester = remember { FocusRequester() }

    var resolvedTarget by remember { mutableStateOf<HyphenImageTarget?>(null) }
    val getOrResolveTarget: () -> HyphenImageTarget? = {
        resolvedTarget ?: run {
            val target = imageConfig.targetProvider?.invoke()
                ?: imageConfig.baseDir?.let { HyphenImageTarget(directory = it, urlPrefix = "./") }
            resolvedTarget = target
            target
        }
    }
    val hasLocalTarget = imageConfig.targetProvider != null || imageConfig.baseDir != null

    val launchAttach = rememberPlatformImageAttacher(
        getTarget = getOrResolveTarget,
        onAttached = { fileName, urlPrefix ->
            val prefix = if (urlPrefix.endsWith("/")) urlPrefix else "$urlPrefix/"
            url = "$prefix$fileName"
            if (alt.isBlank()) {
                alt = fileName.substringBeforeLast(".")
            }
        },
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialUrl.isEmpty()) stringResource(Res.string.hyphen_image_insert) else stringResource(Res.string.hyphen_image_edit),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_delete_24dp),
                            contentDescription = stringResource(Res.string.hyphen_image_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ImageField(
                    label = stringResource(Res.string.hyphen_image_alt_label),
                    value = alt,
                    onValueChange = { alt = it },
                    placeholder = stringResource(Res.string.hyphen_image_alt_hint),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Next,
                    ),
                    onImeAction = { urlFocusRequester.requestFocus() },
                )

                ImageField(
                    label = stringResource(Res.string.hyphen_image_url_label),
                    value = url,
                    onValueChange = { url = it },
                    placeholder = stringResource(Res.string.hyphen_image_url_hint),
                    monospace = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.focusRequester(urlFocusRequester),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ImageField(
                        label = stringResource(Res.string.hyphen_image_width_label),
                        value = widthText,
                        onValueChange = { widthText = it.filter { c -> c.isDigit() } },
                        placeholder = stringResource(Res.string.hyphen_image_auto),
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                    )

                    ImageField(
                        label = stringResource(Res.string.hyphen_image_height_label),
                        value = heightText,
                        onValueChange = { heightText = it.filter { c -> c.isDigit() } },
                        placeholder = stringResource(Res.string.hyphen_image_auto),
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        onImeAction = {
                            if (url.isNotBlank()) {
                                onConfirm(
                                    url.trim(),
                                    alt.trim(),
                                    widthText.toIntOrNull(),
                                    heightText.toIntOrNull()
                                )
                            }
                        },
                    )
                }

                if (hasLocalTarget) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (launchAttach != null) {
                            OutlinedButton(
                                onClick = { launchAttach() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(vertical = 8.dp),
                            ) {
                                Text(text = stringResource(Res.string.hyphen_image_attach), fontSize = 13.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                getOrResolveTarget()
                                showSelectSheet = true
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(vertical = 8.dp),
                        ) {
                            Text(text = stringResource(Res.string.hyphen_image_select), fontSize = 13.sp)
                        }
                    }
                }

                if (url.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        SubcomposeAsyncImage(
                            model = resolveImageModel(url.trim(), imageConfig.baseDir),
                            contentDescription = alt.ifBlank { null },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.matchParentSize(),
                            loading = {
                                Box(
                                    modifier = Modifier.matchParentSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                            },
                            error = {
                                Box(
                                    modifier = Modifier.matchParentSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Preview not available",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (url.isNotBlank()) {
                        onConfirm(
                            url.trim(),
                            alt.trim(),
                            widthText.toIntOrNull(),
                            heightText.toIntOrNull()
                        )
                    }
                },
                enabled = url.isNotBlank(),
            ) {
                Text(stringResource(Res.string.hyphen_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.hyphen_cancel))
            }
        },
    )

    if (showSelectSheet) {
        val target = getOrResolveTarget()
        if (target != null) {
            SelectImageFromFolderDialog(
                targetDir = target.directory,
                onDismiss = { showSelectSheet = false },
                onSelect = { selectedFile ->
                    val prefix = if (target.urlPrefix.endsWith("/")) target.urlPrefix else "${target.urlPrefix}/"
                    url = "$prefix${selectedFile.name}"
                    if (alt.isBlank()) {
                        alt = selectedFile.nameWithoutExtension
                    }
                    showSelectSheet = false
                },
            )
        }
    }
}

@Composable
private fun SelectImageFromFolderDialog(
    targetDir: File,
    onDismiss: () -> Unit,
    onSelect: (File) -> Unit,
) {
    val imageFiles = remember(targetDir) {
        if (targetDir.exists()) {
            targetDir.listFiles { file ->
                val ext = file.extension.lowercase()
                ext in listOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif", "heif", "heic")
            }?.sortedByDescending { it.lastModified() }?.toList() ?: emptyList()
        } else {
            emptyList()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 500.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(Res.string.hyphen_image_select_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (imageFiles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(Res.string.hyphen_image_empty_folder, targetDir.name),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        items(imageFiles) { file ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .clickable { onSelect(file) }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                SubcomposeAsyncImage(
                                    model = file,
                                    contentDescription = file.name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop,
                                    loading = {
                                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                        }
                                    },
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = file.name,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.hyphen_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onImeAction: () -> Unit = {},
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val borderColor = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                keyboardOptions = keyboardOptions,
                keyboardActions = KeyboardActions(onAny = { onImeAction() }),
            )
        }
    }
}
