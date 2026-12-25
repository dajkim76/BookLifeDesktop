package com.mdiwebma.writer.document

import java.io.File
import java.nio.charset.StandardCharsets

private class JvmDocumentStorage : DocumentStorage {
    private val draftsDir: File by lazy {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        val userHome = System.getProperty("user.home").orEmpty()
        val baseDir = when {
            osName.contains("mac") -> File(userHome, "Library/Application Support/BookLife Desktop")
            osName.contains("win") -> {
                val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: userHome
                File(appData, "BookLife Desktop")
            }
            else -> {
                val xdgData = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                    ?: "$userHome/.local/share"
                File(xdgData, "BookLife Desktop")
            }
        }
        File(baseDir, "drafts").apply { mkdirs() }
    }

    override fun readFile(path: String): String? = runCatching {
        val file = File(path)
        if (file.isFile) file.readText(StandardCharsets.UTF_8) else null
    }.getOrNull()

    override fun writeFile(path: String, content: String): Boolean = runCatching {
        val file = File(path)
        file.parentFile?.mkdirs()
        file.writeText(content, StandardCharsets.UTF_8)
        true
    }.getOrDefault(false)

    override fun fileLastModified(path: String): Long? = runCatching {
        File(path).takeIf { it.isFile }?.lastModified()?.takeIf { it > 0L }
    }.getOrNull()

    override fun readDraft(draftFileName: String): String? = runCatching {
        val file = File(draftsDir, draftFileName)
        if (file.isFile) file.readText(StandardCharsets.UTF_8) else null
    }.getOrNull()

    override fun writeDraft(draftFileName: String, content: String): Boolean = runCatching {
        draftsDir.mkdirs()
        File(draftsDir, draftFileName).writeText(content, StandardCharsets.UTF_8)
        true
    }.getOrDefault(false)

    override fun deleteDraft(draftFileName: String) {
        runCatching {
            val file = File(draftsDir, draftFileName)
            if (file.exists()) file.delete()
        }
    }

    override fun fileNameFromPath(path: String): String = File(path).name.ifBlank { path }
}

actual fun createPlatformDocumentStorage(): DocumentStorage = JvmDocumentStorage()
