package com.denser.hyphen.ui.image

import java.io.File

/**
 * Target location and URL prefix for newly inserted or attached local images.
 *
 * @property directory The directory on disk where image files are saved.
 * @property urlPrefix The markdown URL prefix prepended to the image filename (e.g. "./w123/").
 */
data class HyphenImageTarget(
    val directory: File,
    val urlPrefix: String = "./",
)

/**
 * Configuration for image handling in Hyphen markdown editor.
 *
 * @property baseDir Base directory used to resolve relative paths starting with "./" (defaults to context.filesDir/images).
 * @property targetProvider Callback providing the target directory and URL prefix when attaching or selecting local images.
 * @property onImageClick Optional callback invoked when an image is clicked/tapped (e.g. to open full-screen viewer).
 */
data class HyphenImageConfig(
    val baseDir: File? = null,
    val targetProvider: (() -> HyphenImageTarget)? = null,
    val onImageClick: ((url: String) -> Unit)? = null,
)

/**
 * Resolves an image URL or local relative path to an appropriate Coil model
 * (either a URL String or a local java.io.File).
 */
fun resolveImageModel(context: android.content.Context, url: String, baseDir: File?): Any {
    return resolveImageModel(context.filesDir, url, baseDir)
}

/**
 * Resolves an image URL or local relative path to an appropriate Coil model
 * (either a URL String or a local java.io.File).
 */
fun resolveImageModel(filesDir: File, url: String, baseDir: File?): Any {
    val cleanUrl = com.denser.hyphen.markdown.MarkdownConstants.cleanDestinationUrl(url)
    if (cleanUrl.startsWith("http://") ||
        cleanUrl.startsWith("https://") ||
        cleanUrl.startsWith("content://") ||
        cleanUrl.startsWith("file://") ||
        cleanUrl.startsWith("android.resource://")
    ) {
        return cleanUrl
    }

    val relativePath = cleanUrl.removePrefix("./")
    val defaultImagesDir = File(filesDir, "images")
    val base = baseDir ?: defaultImagesDir

    val candidates = mutableListOf<File>()

    // 1. base/relativePath
    candidates.add(File(base, relativePath))

    // 2. base의 디렉토리명과 relativePath의 첫 디렉토리가 중복되는 경우:
    // 예: base = /files/images/w123, relativePath = w123/img.png -> /files/images/w123/img.png
    val firstSegment = relativePath.substringBefore('/')
    if (firstSegment.isNotEmpty() && base.name == firstSegment) {
        val remaining = relativePath.substringAfter('/')
        candidates.add(File(base, remaining))
    }

    // 3. base.parent/relativePath (base가 서브디렉토리인데 relativePath에 서브디렉토리가 이미 포함된 경우)
    base.parentFile?.let { parent ->
        candidates.add(File(parent, relativePath))
    }

    // 4. defaultImagesDir/relativePath
    candidates.add(File(defaultImagesDir, relativePath))

    // 5. fallback: markdown_images/relativePath
    candidates.add(File(filesDir, "markdown_images/$relativePath"))

    return candidates.firstOrNull { it.exists() } ?: candidates.first()
}

/**
 * Precomputes and caches the image height based on the image file's intrinsic dimensions.
 * This ensures that on first insertion, the editor immediately allocates the exact aspect-ratio
 * height rather than using an arbitrary default height, preventing shrunk width on first render.
 */
fun precomputeImageHeight(
    context: android.content.Context,
    url: String,
    width: Int?,
    height: Int?,
    baseDir: File?,
    state: com.denser.hyphen.state.HyphenTextState
) {
    val model = resolveImageModel(context, url, baseDir)
    if (model is File && model.exists()) {
        try {
            val options = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            android.graphics.BitmapFactory.decodeFile(model.absolutePath, options)
            if (options.outWidth > 0 && options.outHeight > 0) {
                val aspectRatio = options.outWidth.toFloat() / options.outHeight.toFloat()
                val displayMetrics = context.resources.displayMetrics
                val screenWidthDp = displayMetrics.widthPixels / displayMetrics.density
                val maxWidthDp = (screenWidthDp - 32f).coerceAtLeast(100f)

                val targetHeightDp = if (width != null) {
                    val targetWidthDp = minOf(width.toFloat(), maxWidthDp)
                    height?.toFloat() ?: (targetWidthDp / aspectRatio)
                } else if (height != null) {
                    val desiredWidthDp = height.toFloat() * aspectRatio
                    if (desiredWidthDp > maxWidthDp) {
                        maxWidthDp / aspectRatio
                    } else {
                        height.toFloat()
                    }
                } else {
                    maxWidthDp / aspectRatio
                }

                val totalTargetHeightDp = targetHeightDp + 8f
                val clampedHeightDp = totalTargetHeightDp.coerceIn(40f, 800f)
                val heightKey = "$url|w=$width|h=$height"
                state.updateImageHeight(heightKey, clampedHeightDp)
            }
        } catch (_: Exception) {
        }
    }
}
