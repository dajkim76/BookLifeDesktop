package com.mdiwebma.booklife.sync

import com.mdiwebma.booklife.data.BookLifeDatabase
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.gsync.engine.SyncEngine
import com.mdiwebma.gsync.engine.SyncEngineConfig
import com.mdiwebma.gsync.model.SyncResult
import com.mdiwebma.gsync.model.SyncStorageProvider
import com.mdiwebma.gsync.sql.GSyncStore
import com.mdiwebma.gsync.storage.GoogleDriveStorageProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.net.InetAddress
import java.util.concurrent.TimeUnit

data class DesktopSyncUiState(
    val isSignedIn: Boolean = false,
    val accountEmail: String = "",
    val isSyncing: Boolean = false,
    val lastSyncTimeMs: Long = 0L,
    val lastSummary: String = "",
    val lastError: String? = null,
)

class DesktopSyncManager(
    private val db: BookLifeDatabase,
    dataDir: File = BookLifePaths.defaultDataDir(),
    private val onDataChanged: () -> Unit = {},
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val auth = DesktopGoogleDriveAuth(httpClient = httpClient, dataDir = dataDir)

    private val _uiState = MutableStateFlow(
        DesktopSyncUiState(
            isSignedIn = auth.isSignedIn(),
            accountEmail = auth.currentAccountEmail(),
        ),
    )
    val uiState: StateFlow<DesktopSyncUiState> = _uiState.asStateFlow()

    private val deviceLabel: String by lazy {
        runCatching { InetAddress.getLocalHost().hostName }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Desktop"
    }

    fun createEngine(
        storage: SyncStorageProvider,
        config: SyncEngineConfig = SyncEngineConfig(appSchemaVersion = BOOKLINE_SYNC_SCHEMA_VERSION),
    ): SyncEngine {
        val store = GSyncStore(db.driver)
        val adapters = listOf(
            DesktopSettingSyncAdapter(db.driver),
            DesktopPostSyncAdapter(
                driver = db.driver,
                imagesRootDir = db.imagesRootDir,
                deviceLabelProvider = { deviceLabel },
                nowProvider = config.nowProvider,
            ),
            DesktopCommentSyncAdapter(
                driver = db.driver,
                nowProvider = config.nowProvider,
            ),
        )
        val resolver = DesktopAttachmentResolver(db.driver, db.imagesRootDir)
        return SyncEngine(
            store = store,
            storage = storage,
            adapters = adapters,
            attachmentResolver = resolver,
            config = config,
            onTablesChanged = { changed ->
                if (changed.isNotEmpty()) onDataChanged()
            },
        )
    }

    suspend fun signIn(): Result<Unit> = runCatching {
        _uiState.value = _uiState.value.copy(isSyncing = true, lastError = null)
        val token = auth.signInInteractive()
        _uiState.value = _uiState.value.copy(
            isSignedIn = true,
            accountEmail = token.accountEmail,
            isSyncing = false,
            lastSummary = "로그인 완료",
            lastError = null,
        )
    }.onFailure { err ->
        _uiState.value = _uiState.value.copy(
            isSyncing = false,
            lastError = err.message ?: "로그인 실패",
        )
    }

    fun signOut() {
        auth.signOut()
        _uiState.value = DesktopSyncUiState(
            isSignedIn = false,
            accountEmail = "",
            lastSummary = "로그아웃됨",
        )
    }

    suspend fun syncNow(): Result<SyncResult> = withContext(Dispatchers.IO) {
        if (!auth.isSignedIn()) {
            val err = IllegalStateException("먼저 Google Drive에 로그인해 주세요.")
            _uiState.value = _uiState.value.copy(lastError = err.message)
            return@withContext Result.failure(err)
        }
        _uiState.value = _uiState.value.copy(isSyncing = true, lastError = null)
        runCatching {
            val storage = GoogleDriveStorageProvider(tokenProvider = auth, client = httpClient)
            val engine = createEngine(storage = storage)
            engine.sync()
        }.onSuccess { res ->
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                lastSyncTimeMs = System.currentTimeMillis(),
                lastSummary = "올림 ${res.pushedRecordsCount} · 받음 ${res.pulledOpsCount} · 충돌 ${res.conflictsCount}",
                lastError = null,
            )
            onDataChanged()
        }.onFailure { err ->
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                lastError = err.message ?: "동기화 오류",
            )
        }
    }

    companion object {
        const val BOOKLINE_SYNC_SCHEMA_VERSION = 1
    }
}
