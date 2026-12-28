package com.mdiwebma.booklife.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.denser.hyphen.ui.HyphenViewer
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.mdiwebma.booklife.data.BookLifeExportUtils
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.bookLineViewerStyleConfig
import kotlinx.coroutines.launch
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
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.imageio.ImageIO

private sealed interface CardStatus {
    data object CopiedOk : CardStatus
    data object CopiedFail : CardStatus
    data class SavedFile(val fileName: String) : CardStatus
}

private fun java.awt.Color.toComposeColor(): Color = Color(red, green, blue, alpha)

@Composable
fun TextStyleCardDialog(
    initialQuote: String,
    initialFooter: String,
    book: PostRecord? = null,
    imagesRootDir: File? = null,
    page: Int = 0,
    attachedImageFile: File? = null,
    imagesBaseDir: File? = null,
    lineHeight: TextUnit = 22.sp,
    fontFamily: FontFamily? = null,
    onDismiss: () -> Unit,
) {
    var quote by remember { mutableStateOf(initialQuote) }
    var footer by remember { mutableStateOf(initialFooter) }
    var selectedThemeIdx by remember { mutableStateOf(0) }
    var cardStatus by remember { mutableStateOf<CardStatus?>(null) }
    val pngDialogTitle = stringResource(Res.string.bl_save_png_dialog_title)
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()

    val appIconBitmap = remember {
        runCatching {
            Thread.currentThread().contextClassLoader
                ?.getResourceAsStream("app_icon.png")
                ?.use { ImageIO.read(it) }
                ?.toComposeImageBitmap()
        }.getOrNull()
    }

    val theme = BookLifeExportUtils.TEXT_CARD_THEMES[selectedThemeIdx]
    val bgTop = remember(theme) { theme.bgTop.toComposeColor() }
    val bgBottom = remember(theme) { theme.bgBottom.toComposeColor() }
    val textColor = remember(theme) { theme.textColor.toComposeColor() }
    val accentColor = remember(theme) { theme.accentColor.toComposeColor() }
    val renderedMarkdown = remember(quote) { normalizeLegacyMarkdownImagePaths(quote).trim() }
    val imageConfig = remember(imagesBaseDir) {
        if (imagesBaseDir != null) HyphenImageConfig(baseDir = imagesBaseDir) else HyphenImageConfig()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.bl_text_card_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Live Compose-rendered card (captured directly for PNG / clipboard)
                Box(
                    modifier = Modifier
                        .width(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .drawWithContent {
                            graphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(graphicsLayer)
                        }
                        .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Top header: Book cover on left + book title on right
                        if ((book != null && imagesRootDir != null) || footer.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (book != null && imagesRootDir != null) {
                                    BookCoverThumbnail(
                                        book = book,
                                        imagesRootDir = imagesRootDir,
                                        width = 42.dp,
                                        height = 60.dp,
                                    )
                                }
                                if (footer.isNotBlank()) {
                                    Text(
                                        text = footer,
                                        color = textColor,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            HorizontalDivider(color = accentColor.copy(alpha = 0.22f))
                        }

                        if (renderedMarkdown.isNotBlank()) {
                            HyphenViewer(
                                markdown = renderedMarkdown,
                                modifier = Modifier.fillMaxWidth(),
                                expandable = false,
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    lineHeight = lineHeight,
                                    fontFamily = fontFamily,
                                    color = textColor,
                                ),
                                styleConfig = bookLineViewerStyleConfig(),
                                imageConfig = imageConfig,
                            )
                        }

                        if (attachedImageFile != null && attachedImageFile.exists()) {
                            AsyncImage(
                                model = attachedImageFile,
                                contentDescription = attachedImageFile.name,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        }

                        // Bottom footer: Page info on left + App icon & name on right
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (page > 0) {
                                Text(
                                    text = "p.$page",
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (appIconBitmap != null) {
                                    Image(
                                        bitmap = appIconBitmap,
                                        contentDescription = "BookLife",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    )
                                }
                                Text(
                                    text = "BookLife",
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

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
                        scope.launch {
                            val ok = runCatching {
                                val awtImg = graphicsLayer.toImageBitmap().toAwtImage()
                                BookLifeExportUtils.copyImageToClipboard(awtImg)
                            }.getOrDefault(false)
                            cardStatus = if (ok) CardStatus.CopiedOk else CardStatus.CopiedFail
                        }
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
                            scope.launch {
                                runCatching {
                                    val awtImg = graphicsLayer.toImageBitmap().toAwtImage()
                                    out.parentFile?.mkdirs()
                                    ImageIO.write(awtImg, "png", out)
                                    cardStatus = CardStatus.SavedFile(out.name)
                                }
                            }
                        }
                    },
                ) { Text(stringResource(Res.string.bl_save_png)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.bl_close)) } },
    )
}
