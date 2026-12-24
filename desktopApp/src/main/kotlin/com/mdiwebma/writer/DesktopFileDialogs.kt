package com.mdiwebma.writer

import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.default_app_linux_success
import writer.shared.generated.resources.default_app_mac_manual
import writer.shared.generated.resources.default_app_mac_success
import writer.shared.generated.resources.default_app_unsupported_os
import writer.shared.generated.resources.dialog_open_markdown_title
import writer.shared.generated.resources.dialog_save_as_title
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.desktop.AppReopenedListener
import java.io.File
import java.io.FilenameFilter

internal fun showOpenMarkdownDialog(parent: Frame? = null): String? {
    val title = runBlocking { getString(Res.string.dialog_open_markdown_title) }
    val dialog = FileDialog(parent, title, FileDialog.LOAD).apply {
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
    val title = runBlocking { getString(Res.string.dialog_save_as_title) }
    val dialog = FileDialog(parent, title, FileDialog.SAVE).apply {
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
    onOpenAbout: () -> Unit = {},
    onReopen: () -> Unit = {},
    canQuit: () -> Boolean = { true },
    onQuitBlocked: () -> Unit = {},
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
    runCatching {
        if (desktop.isSupported(Desktop.Action.APP_ABOUT)) {
            desktop.setAboutHandler {
                onOpenAbout()
            }
        }
    }
    runCatching {
        if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            desktop.setQuitHandler { _, response ->
                if (canQuit()) {
                    response.performQuit()
                } else {
                    response.cancelQuit()
                    onQuitBlocked()
                }
            }
        }
    }
    runCatching {
        desktop.addAppEventListener(AppReopenedListener {
            onReopen()
        })
    }
}

internal fun registerDefaultMarkdownHandler(
    bundleId: String = "com.mdiwebma.booklife.desktop",
): String {
    val osName = System.getProperty("os.name").orEmpty().lowercase()
    if (!osName.contains("mac")) {
        return runBlocking { getString(Res.string.default_app_unsupported_os) }
    }

    val dutiResult = runCatching {
        val process = ProcessBuilder("duti", "-s", bundleId, ".md", "all")
            .redirectErrorStream(true)
            .start()
        val exitCode = process.waitFor()
        if (exitCode == 0) {
            ProcessBuilder("duti", "-s", bundleId, ".markdown", "all")
                .redirectErrorStream(true)
                .start()
                .waitFor()
        }
        exitCode
    }.getOrNull()

    if (dutiResult == 0) {
        return runBlocking { getString(Res.string.default_app_linux_success) }
    }

    val lsResult = runCatching {
        val swiftScript = """
            import CoreServices
            let status = LSSetDefaultRoleHandlerForContentType("net.daringfireball.markdown" as CFString, .all, "$bundleId" as CFString)
            exit(status == noErr ? 0 : 1)
        """.trimIndent()
        val process = ProcessBuilder("swift", "-e", swiftScript)
            .redirectErrorStream(true)
            .start()
        process.waitFor()
    }.getOrNull()

    return if (lsResult == 0) {
        runBlocking { getString(Res.string.default_app_mac_success) }
    } else {
        runBlocking { getString(Res.string.default_app_mac_manual) }
    }
}
