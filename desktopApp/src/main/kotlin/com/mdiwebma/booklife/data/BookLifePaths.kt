package com.mdiwebma.booklife.data

import java.io.File

object BookLifePaths {

    fun defaultDataDir(): File {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val userHome = System.getProperty("user.home").orEmpty()
        val base = when {
            os.contains("mac") -> File(userHome, "Library/Application Support/BookLife")
            os.contains("win") -> {
                val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: userHome
                File(appData, "BookLife")
            }
            else -> {
                val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                    ?: File(userHome, ".local/share").absolutePath
                File(xdg, "BookLife")
            }
        }
        if (!base.exists()) base.mkdirs()
        return base
    }

    fun databaseFile(dataDir: File = defaultDataDir()): File = File(dataDir, "bookline.db")

    fun imagesRootDir(dataDir: File = defaultDataDir()): File =
        File(dataDir, "images").also { if (!it.exists()) it.mkdirs() }

    fun tokenFallbackFile(dataDir: File = defaultDataDir()): File = File(dataDir, "oauth_token.json")
}
