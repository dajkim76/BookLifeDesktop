package com.denser.hyphen.ui.image

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import java.io.File

@Composable
internal actual fun rememberPlatformImageAttacher(
    getTarget: () -> HyphenImageTarget?,
    onAttached: (fileName: String, urlPrefix: String) -> Unit,
): (() -> Unit)? {
    val context = LocalContext.current
    val currentGetTarget by rememberUpdatedState(getTarget)
    val currentOnAttached by rememberUpdatedState(onAttached)

    val pickMultipleMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val target = currentGetTarget() ?: return@rememberLauncherForActivityResult
            val copied = copyUrisToDirectory(context, uris, target.directory)
            if (copied.isNotEmpty()) {
                currentOnAttached(copied.first(), target.urlPrefix)
            }
        }
    }

    return {
        pickMultipleMedia.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }
}

private fun copyUrisToDirectory(context: Context, uris: List<Uri>, dir: File): List<String> {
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
        } catch (_: Exception) {
        }
    }
    return copiedNames
}
