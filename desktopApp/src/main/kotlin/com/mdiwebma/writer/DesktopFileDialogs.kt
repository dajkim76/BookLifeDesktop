package com.mdiwebma.writer

import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter

internal fun showOpenMarkdownDialog(parent: Frame? = null): String? {
    val dialog = FileDialog(parent, "마크다운 파일 열기", FileDialog.LOAD).apply {
        filenameFilter = FilenameFilter { _, name ->
            val lower = name.lowercase()
            lower.endsWith(".md") || lower.endsWith(".markdown") || lower.endsWith(".txt")
        }
        isVisible = true
    }
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return File(dir, file).absolutePath
}

internal fun showSaveMarkdownDialog(
    defaultFileName: String,
    parent: Frame? = null,
): String? {
    val suggested = if (
        defaultFileName.lowercase().endsWith(".md") ||
        defaultFileName.lowercase().endsWith(".markdown")
    ) {
        defaultFileName
    } else {
        "$defaultFileName.md"
    }
    val dialog = FileDialog(parent, "다른 이름으로 저장", FileDialog.SAVE).apply {
        file = suggested
        isVisible = true
    }
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return null
    val chosen = File(dir, file)
    return if (!chosen.name.contains('.')) {
        File(dir, "${chosen.name}.md").absolutePath
    } else {
        chosen.absolutePath
    }
}

internal fun registerDesktopAppHandlers(
    onOpenFiles: (List<String>) -> Unit,
    onOpenPreferences: () -> Unit,
) {
    if (!Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    runCatching {
        if (desktop.isSupported(Desktop.Action.APP_OPEN_FILE)) {
            desktop.setOpenFileHandler { event ->
                val paths = event.files.map { it.absolutePath }
                if (paths.isNotEmpty()) {
                    onOpenFiles(paths)
                }
            }
        }
    }
    runCatching {
        if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) {
            desktop.setPreferencesHandler {
                onOpenPreferences()
            }
        }
    }
}
