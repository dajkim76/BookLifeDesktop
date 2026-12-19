package com.denser.hyphen.ui.image

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter

private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif", "heif", "heic")

@Composable
internal actual fun rememberPlatformImageAttacher(
    getTarget: () -> HyphenImageTarget?,
    onAttached: (fileName: String, urlPrefix: String) -> Unit,
): (() -> Unit)? {
    val currentGetTarget by rememberUpdatedState(getTarget)
    val currentOnAttached by rememberUpdatedState(onAttached)

    return remember {
        {
            val target = currentGetTarget()
            if (target != null) {
                val fd = FileDialog(null as Frame?, "Select Image", FileDialog.LOAD).apply {
                    isMultipleMode = true
                    filenameFilter = FilenameFilter { _, name ->
                        name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
                    }
                }
                fd.isVisible = true
                val chosenFiles = fd.files?.filter { it.isFile }.orEmpty()
                if (chosenFiles.isNotEmpty()) {
                    val copiedNames = copyLocalFilesToDirectory(chosenFiles, target.directory)
                    if (copiedNames.isNotEmpty()) {
                        currentOnAttached(copiedNames.first(), target.urlPrefix)
                    }
                }
            }
        }
    }
}

private fun copyLocalFilesToDirectory(files: List<File>, dir: File): List<String> {
    if (!dir.exists()) dir.mkdirs()
    val copiedNames = mutableListOf<String>()
    for (src in files) {
        val originalName = src.name
        var targetFile = File(dir, originalName)
        if (targetFile.canonicalPath != src.canonicalPath && targetFile.exists()) {
            val baseName = originalName.substringBeforeLast(".")
            val ext = originalName.substringAfterLast(".", "jpg")
            var counter = 1
            while (targetFile.exists()) {
                targetFile = File(dir, "${baseName}_$counter.$ext")
                counter++
            }
        }
        try {
            if (targetFile.canonicalPath != src.canonicalPath) {
                src.copyTo(targetFile, overwrite = false)
            }
            copiedNames.add(targetFile.name)
        } catch (_: Exception) {
        }
    }
    return copiedNames
}
