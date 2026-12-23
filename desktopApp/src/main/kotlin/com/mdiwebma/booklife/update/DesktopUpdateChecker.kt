package com.mdiwebma.booklife.update

import com.mdiwebma.booklife.config.BookLifeBuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

const val UPDATE_REPO_URL = "https://github.com/dajkim76/BookLifeDesktop"
const val UPDATE_LATEST_JSON_URL = "$UPDATE_REPO_URL/releases/latest/download/latest.json"
const val UPDATE_RELEASES_LATEST_URL = "$UPDATE_REPO_URL/releases/latest"
const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

@Serializable
data class ReleaseManifest(
    val version: String,
    val dmgUrl: String = "",
    val sha256: String = "",
    val notes: String = "",
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val downloadUrl: String,
        val notes: String,
    ) : UpdateCheckResult

    data class UpToDate(val currentVersion: String) : UpdateCheckResult

    data class Failed(val message: String) : UpdateCheckResult
}

object DesktopUpdateChecker {
    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkForUpdates(
        currentVersion: String = BookLifeBuildConfig.APP_VERSION,
        manifestUrl: String = UPDATE_LATEST_JSON_URL,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Failed("HTTP ${response.code}")
                }
                val body = response.body.string()
                if (body.isBlank()) {
                    return@withContext UpdateCheckResult.Failed("Empty response")
                }
                val manifest = json.decodeFromString(ReleaseManifest.serializer(), body)
                val latest = manifest.version.trim()
                if (latest.isEmpty()) {
                    return@withContext UpdateCheckResult.Failed("Missing version")
                }
                if (isNewerVersion(latest, currentVersion)) {
                    UpdateCheckResult.UpdateAvailable(
                        currentVersion = currentVersion,
                        latestVersion = latest,
                        downloadUrl = manifest.dmgUrl.ifBlank { UPDATE_RELEASES_LATEST_URL },
                        notes = manifest.notes,
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersion)
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Failed(e.message ?: e::class.simpleName.orEmpty())
        }
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = parseVersionParts(latest)
        val currentParts = parseVersionParts(current)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { it.trim().toIntOrNull() }
    }
}
