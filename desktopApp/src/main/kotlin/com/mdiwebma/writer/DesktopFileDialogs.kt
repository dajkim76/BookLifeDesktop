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

internal fun registerDefaultMarkdownHandler(
    bundleId: String = "com.mdiwebma.booklife.desktop",
): String {
    val osName = System.getProperty("os.name").orEmpty().lowercase()
    if (!osName.contains("mac")) {
        return "현재 OS에서는 파일 탐색기에서 .md 파일 > 연결 프로그램으로 직접 지정해 주세요."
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
        return ".md / .markdown 기본 연결 프로그램으로 지정했습니다."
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
        ".md 기본 연결 프로그램으로 지정했습니다."
    } else {
        "자동 지정이 시스템 정책으로 제한되었거나 .app 패키지로 실행 중이 아닙니다.\n" +
            "Finder에서 .md 파일 선택 > Cmd+I(정보 가져오기) > '다음으로 열기'에서 BookLife Desktop을 선택한 뒤 '모두 변경...'을 눌러주세요."
    }
}
