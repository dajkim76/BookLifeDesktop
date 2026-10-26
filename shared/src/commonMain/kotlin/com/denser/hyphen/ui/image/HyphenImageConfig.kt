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
 * @property baseDir Base directory used to resolve relative paths starting with "./".
 * @property targetProvider Callback providing the target directory and URL prefix when attaching or selecting local images.
 * @property onImageClick Optional callback invoked when an image is clicked/tapped (e.g. to open full-screen viewer).
 */
data class HyphenImageConfig(
    val baseDir: File? = null,
    val targetProvider: (() -> HyphenImageTarget)? = null,
    val onImageClick: ((url: String) -> Unit)? = null,
)

/**
 * Resolves an image URL or local relative path to an appropriate Coil model.
 */
fun resolveImageModel(url: String, baseDir: File?): Any {
    val cleanUrl = com.denser.hyphen.markdown.MarkdownConstants.cleanDestinationUrl(url).trim()
    if (cleanUrl.startsWith("http://") ||
        cleanUrl.startsWith("https://") ||
        cleanUrl.startsWith("content://")
    ) {
        return cleanUrl
    }

    if (cleanUrl.startsWith("file://")) {
        val path = cleanUrl.removePrefix("file://")
        val file = File(path)
        if (file.exists()) return file
        return file
    }

    val directFile = File(cleanUrl)
    if (directFile.isAbsolute) {
        return directFile
    }

    val relativePath = cleanUrl.removePrefix("./")
    if (baseDir != null) {
        val candidate = File(baseDir, relativePath)
        if (candidate.exists()) return candidate
        val firstSegment = relativePath.substringBefore('/')
        if (firstSegment.isNotEmpty() && baseDir.name == firstSegment) {
            val remaining = relativePath.substringAfter('/')
            val cand2 = File(baseDir, remaining)
            if (cand2.exists()) return cand2
        }
        return candidate
    }

    return directFile
}

fun resolveImageModel(filesDir: File, url: String, baseDir: File?): Any {
    return resolveImageModel(url, baseDir ?: File(filesDir, "images"))
}

/**
 * Precomputes and caches the image height based on intrinsic dimensions.
 */
fun precomputeImageHeight(
    url: String,
    width: Int?,
    height: Int?,
    baseDir: File?,
    state: com.denser.hyphen.state.HyphenTextState
) {
    // No-op for multiplatform stub
}
