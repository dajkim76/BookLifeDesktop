package com.mdiwebma.booklife.data

import com.mdiwebma.booklife.config.BookLifeBuildConfig
import com.russhwolf.settings.PreferencesSettings
import com.russhwolf.settings.Settings
import java.io.File
import java.util.prefs.Preferences

object BookLifePaths {

    fun defaultDataDir(): File {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val userHome = System.getProperty("user.home").orEmpty()
        val dirName = BookLifeBuildConfig.DATA_DIR_NAME
        val base = when {
            os.contains("mac") -> File(userHome, "Library/Application Support/$dirName")
            os.contains("win") -> {
                val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: userHome
                File(appData, dirName)
            }
            else -> {
                val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                    ?: File(userHome, ".local/share").absolutePath
                File(xdg, dirName)
            }
        }
        if (!base.exists()) base.mkdirs()
        return base
    }

    fun databaseFile(dataDir: File = defaultDataDir()): File = File(dataDir, "bookline.db")

    fun imagesRootDir(dataDir: File = defaultDataDir()): File =
        File(dataDir, "images").also { if (!it.exists()) it.mkdirs() }

    fun tokenFallbackFile(dataDir: File = defaultDataDir()): File = File(dataDir, "oauth_token.json")

    fun createAppSettings(): Settings =
        PreferencesSettings(Preferences.userRoot().node(BookLifeBuildConfig.PREFS_NODE_NAME))
}
