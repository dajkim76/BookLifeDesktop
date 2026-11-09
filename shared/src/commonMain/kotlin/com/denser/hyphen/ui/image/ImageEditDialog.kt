package com.denser.hyphen.ui.image

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import java.io.File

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

    val context = LocalContext.current
    val urlFocusRequester = remember { FocusRequester() }

    var resolvedTarget by remember { mutableStateOf<HyphenImageTarget?>(null) }
    val getOrResolveTarget: () -> HyphenImageTarget = {
        resolvedTarget ?: run {
            val target = imageConfig.targetProvider?.invoke()
                ?: HyphenImageTarget(
                    directory = imageConfig.baseDir ?: File(context.filesDir, "images"),
                    urlPrefix = "./"
                )
            resolvedTarget = target
            target
        }
    }

    val pickMultipleMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val target = getOrResolveTarget()
            val copied = copyImagesToDirectory(context, uris, target.directory)
            if (copied.isNotEmpty()) {
                val firstFileName = copied.first()
                val prefix = if (target.urlPrefix.endsWith("/")) target.urlPrefix else "${target.urlPrefix}/"
                url = "$prefix$firstFileName"
                if (alt.isBlank()) {
                    alt = firstFileName.substringBeforeLast(".")
                }
            }
        }
    }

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
                    text = if (initialUrl.isEmpty()) "Insert Image" else "Edit Image",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            painter = painterResource(com.denser.hyphen.R.drawable.ic_delete_24dp),
                            contentDescription = "Delete Image",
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
                    label = "Placeholder (Alt text)",
                    value = alt,
                    onValueChange = { alt = it },
                    placeholder = "Image description",
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Next,
                    ),
                    onImeAction = { urlFocusRequester.requestFocus() },
                )

                ImageField(
                    label = "Image URL or Path",
                    value = url,
                    onValueChange = { url = it },
                    placeholder = "https:// or ./filename.jpg",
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
                        label = "Width (dp, opt)",
                        value = widthText,
                        onValueChange = { widthText = it.filter { c -> c.isDigit() } },
                        placeholder = "Auto",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                    )

                    ImageField(
                        label = "Height (dp, opt)",
                        value = heightText,
                        onValueChange = { heightText = it.filter { c -> c.isDigit() } },
                        placeholder = "Auto",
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

                // Attach & Select buttons row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            pickMultipleMedia.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        Text(text = "Attach", fontSize = 13.sp)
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
                        Text(text = "Select", fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (url.isBlank()) {
                        android.widget.Toast.makeText(
                            context,
                            "Please enter an image URL or attach an image",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        onConfirm(
                            url.trim(),
                            alt.trim(),
                            widthText.toIntOrNull(),
                            heightText.toIntOrNull()
                        )
                    }
                }
            ) {
                Text(
                    text = "OK",
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
        modifier = Modifier.fillMaxWidth(0.92f)
    )

    if (showSelectSheet) {
        val target = getOrResolveTarget()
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
            }
        )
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
                    text = "Select Image",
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
                            text = "No images found in ${targetDir.name}.\nUse 'Attach' to add images.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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
                                    }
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
                        Text("Close")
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = when {
                        isFocused -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = MaterialTheme.shapes.small,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                keyboardOptions = keyboardOptions,
                keyboardActions = KeyboardActions(
                    onDone = { onImeAction() },
                    onNext = { onImeAction() }
                ),
            )
        }
    }
}

private fun copyImagesToDirectory(context: Context, uris: List<Uri>, dir: File): List<String> {
    if (!dir.exists()) dir.mkdirs()

    val copiedNames = mutableListOf<String>()
    val contentResolver = context.contentResolver

    uris.forEachIndexed { index, uri ->
        var displayName: String? = null
        try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    displayName = cursor.getString(nameIndex)
                }
            }
        } catch (_: Exception) {
        }

        if (displayName.isNullOrBlank()) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(contentResolver.getType(uri)) ?: "jpg"
            displayName = "img_${System.currentTimeMillis()}_$index.$ext"
        }

        var targetFile = File(dir, displayName!!)
        if (targetFile.exists()) {
            val baseName = displayName!!.substringBeforeLast(".")
            val ext = displayName!!.substringAfterLast(".", "jpg")
            var counter = 1
            while (targetFile.exists()) {
                targetFile = File(dir, "${baseName}_$counter.$ext")
                counter++
            }
        }

        try {
            contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            copiedNames.add(targetFile.name)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    return copiedNames
}
