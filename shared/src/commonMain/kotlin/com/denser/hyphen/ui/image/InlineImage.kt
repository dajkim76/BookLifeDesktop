package com.denser.hyphen.ui.image

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.size.Size as CoilSize
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.LocalHyphenRawClipboard
import com.denser.hyphen.ui.LocalHyphenReadOnly
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.edit_square_24dp
import writer.shared.generated.resources.hyphen_image_load_failed

@Composable
internal fun InlineImage(
    span: MarkupStyleRange,
    state: HyphenTextState,
    imageConfig: HyphenImageConfig = HyphenImageConfig(),
    modifier: Modifier = Modifier,
) {
    val isReadOnly = LocalHyphenReadOnly.current
    val currentSpan = androidx.compose.runtime.rememberUpdatedState(span)
    val style = span.style as? MarkupStyle.Image ?: return

    val currentHeight = state.getImageHeight(style)

    val isClickEnabled = imageConfig.onImageClick != null || !isReadOnly
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(currentHeight.dp)
            .padding(vertical = 4.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = isClickEnabled,
            ) {
                if (imageConfig.onImageClick != null) {
                    imageConfig.onImageClick.invoke(style.url)
                } else if (!isReadOnly) {
                    state.activeImageForEditing = currentSpan.value
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val maxWidthPx = constraints.maxWidth.toFloat()
        val density = androidx.compose.ui.platform.LocalDensity.current.density

        val platformContext = LocalPlatformContext.current
        val imageModel: Any = remember(style.url, style.width, style.height, imageConfig.baseDir, platformContext) {
            precomputeImageHeight(style.url, style.width, style.height, imageConfig.baseDir, state)
            val resolved = resolveImageModel(style.url, imageConfig.baseDir)
            if (style.width == null && style.height == null) {
                ImageRequest.Builder(platformContext)
                    .data(resolved)
                    .size(CoilSize.ORIGINAL)
                    .build()
            } else {
                resolved
            }
        }

        val maxWidthDp = (maxWidthPx / density).dp
        var loadedIntrinsicSize by remember(style.url) { mutableStateOf<Size?>(null) }

        fun recalculateHeight(intrinsicSize: Size) {
            if (intrinsicSize.width > 0 && intrinsicSize.height > 0 && maxWidthPx > 0) {
                val aspectRatio = intrinsicSize.width / intrinsicSize.height
                val currentMaxWidthDp = maxWidthPx / density

                val targetHeightDp = if (style.width != null) {
                    val targetWidthDp = minOf(style.width.toFloat(), currentMaxWidthDp)
                    style.height?.toFloat() ?: (targetWidthDp / aspectRatio)
                } else if (style.height != null) {
                    val desiredWidthDp = style.height.toFloat() * aspectRatio
                    if (desiredWidthDp > currentMaxWidthDp) {
                        currentMaxWidthDp / aspectRatio
                    } else {
                        style.height.toFloat()
                    }
                } else {
                    // 사이즈 미지정 시 원본 크기로 표시하고, 프레임 폭보다 클 때만 프레임 width로 축소
                    calculateDefaultImageDisplaySizeDp(
                        intrinsicWidthPx = intrinsicSize.width,
                        intrinsicHeightPx = intrinsicSize.height,
                        maxWidthPx = maxWidthPx,
                        density = density,
                    ).second
                }

                // Add padding to height to account for the vertical padding (4.dp * 2 = 8.dp)
                val totalTargetHeightDp = targetHeightDp + 8f

                // Clamp height between reasonable limits to prevent giant images
                val clampedHeightDp = totalTargetHeightDp.coerceIn(20f, 800f)

                state.updateImageHeight(style.heightKey, clampedHeightDp)
            }
        }

        LaunchedEffect(style.width, style.height, maxWidthPx, loadedIntrinsicSize) {
            loadedIntrinsicSize?.let { recalculateHeight(it) }
        }

        val (imageModifier, contentScale) = remember(style.width, style.height, maxWidthDp, loadedIntrinsicSize, density) {
            when {
                style.width != null && style.height != null -> {
                    val w = minOf(style.width.dp, maxWidthDp)
                    val h = style.height.dp
                    Modifier.size(w, h) to ContentScale.Crop
                }
                style.width != null -> {
                    val w = minOf(style.width.dp, maxWidthDp)
                    Modifier.width(w).fillMaxHeight() to ContentScale.FillWidth
                }
                style.height != null -> {
                    Modifier.fillMaxHeight().widthIn(max = maxWidthDp) to ContentScale.FillHeight
                }
                else -> {
                    val intrinsic = loadedIntrinsicSize
                    if (intrinsic != null && intrinsic.width > 0f && intrinsic.height > 0f) {
                        val (targetWidthDp, _) = calculateDefaultImageDisplaySizeDp(
                            intrinsicWidthPx = intrinsic.width,
                            intrinsicHeightPx = intrinsic.height,
                            maxWidthPx = maxWidthPx,
                            density = density,
                        )
                        Modifier.width(targetWidthDp.dp).fillMaxHeight() to ContentScale.Fit
                    } else {
                        Modifier.fillMaxSize() to ContentScale.Inside
                    }
                }
            }
        }

        Box(modifier = imageModifier) {
            SubcomposeAsyncImage(
                model = imageModel,
                contentDescription = style.alt,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = contentScale,
                onSuccess = { imageState ->
                    val size = imageState.painter.intrinsicSize
                    loadedIntrinsicSize = size
                    recalculateHeight(size)
                },
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                error = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "⚠️",
                            fontSize = 22.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = style.alt.ifEmpty { stringResource(Res.string.hyphen_image_load_failed) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = style.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
            if (!isReadOnly) {
                InlineEditIconButton(
                    onClick = { state.activeImageForEditing = currentSpan.value },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }
        }
    }
}

@Composable
internal fun InlineEditIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    iconSize: Dp = 16.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(Res.drawable.edit_square_24dp),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Wraps inline editor blocks (code block, table) with raw clipboard access
 * so right-click Copy works without being overridden by the editor clipboard wrapper.
 */
@Composable
internal fun RawSelectableContainer(
    content: @Composable () -> Unit,
) {
    val rawClipboard = LocalHyphenRawClipboard.current ?: LocalClipboard.current
    CompositionLocalProvider(LocalClipboard provides rawClipboard) {
        SelectionContainer(content = content)
    }
}

internal fun calculateDefaultImageDisplaySizeDp(
    intrinsicWidthPx: Float,
    intrinsicHeightPx: Float,
    maxWidthPx: Float,
    density: Float,
): Pair<Float, Float> {
    val safeDensity = density.coerceAtLeast(0.01f)
    val intrinsicWidthDp = intrinsicWidthPx / safeDensity
    val intrinsicHeightDp = intrinsicHeightPx / safeDensity
    val maxWidthDp = maxWidthPx / safeDensity
    if (intrinsicWidthDp <= 0f || intrinsicHeightDp <= 0f || maxWidthDp <= 0f) {
        return 0f to 0f
    }
    return if (intrinsicWidthDp <= maxWidthDp) {
        intrinsicWidthDp to intrinsicHeightDp
    } else {
        val aspectRatio = intrinsicWidthDp / intrinsicHeightDp
        maxWidthDp to (maxWidthDp / aspectRatio)
    }
}

