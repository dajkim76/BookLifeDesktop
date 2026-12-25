package com.mdiwebma.booklife.sync

import com.mdiwebma.booklife.data.BookLifeDatabase
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.gsync.engine.SyncEngine
import com.mdiwebma.gsync.engine.SyncEngineConfig
import com.mdiwebma.gsync.model.SyncAuthException
import com.mdiwebma.gsync.model.SyncInfo
import com.mdiwebma.gsync.model.SyncResult
import com.mdiwebma.gsync.model.SyncStorageProvider
import com.mdiwebma.gsync.sql.GSyncStore
import com.mdiwebma.gsync.sql.SyncAccountMismatchException
import com.mdiwebma.gsync.storage.GoogleDriveStorageProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.net.InetAddress
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed interface SyncSummary {
    data object SignedIn : SyncSummary
    data object SignedOut : SyncSummary
    data object DeletedAll : SyncSummary
    data class Synced(val pushed: Int, val pulled: Int, val conflicts: Int) : SyncSummary
}

sealed interface SyncError {
    data object NotSignedIn : SyncError
    data object SignInFailed : SyncError
    data object SyncFailed : SyncError
    data class AccountMismatch(val expectedEmail: String, val actualEmail: String) : SyncError
    data class Message(val detail: String) : SyncError
}

data class DesktopSyncUiState(
    val isSignedIn: Boolean = false,
    val accountEmail: String = "",
    val isSyncing: Boolean = false,
    val completedFiles: Int = 0,
    val totalFiles: Int = 0,
    val lastSyncTimeMs: Long = 0L,
    val hasRemoteChanges: Boolean = false,
    val lastSummary: SyncSummary? = null,
    val lastError: SyncError? = null,
    val reauthPromptMessage: String? = null,
)

class DesktopSyncManager(
    private val db: BookLifeDatabase,
    dataDir: File = BookLifePaths.defaultDataDir(),
    private val onDataChanged: () -> Unit = {},
) {
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isCheckingRemoteChanges = AtomicBoolean(false)
    private val isSyncingFlag = AtomicBoolean(false)

    @Volatile
    private var reauthJob: Job? = null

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
            hasRemoteChanges = if (auth.isSignedIn()) readHasRemoteChangesSafe() else false,
        ),
    )
    val uiState: StateFlow<DesktopSyncUiState> = _uiState.asStateFlow()

    private fun readHasRemoteChangesSafe(): Boolean =
        runCatching {
            val store = GSyncStore(db.driver)
            store.initSchema()
            // 원격 Op/manifest 변경뿐만 아니라 미다운로드 첨부파일이 남아 있어도 동기화 배지를 유지한다.
            store.hasRemoteChanges() || store.getPendingDownloadCount() > 0
        }.getOrDefault(false)

    fun getSyncInfo(): SyncInfo {
        val store = GSyncStore(db.driver)
        store.initSchema()
        store.getOrCreateDeviceId()
        return store.getSyncInfo()
    }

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
        val store = GSyncStore(db.driver)
        store.initSchema()
        store.verifySyncedAccountOrThrow(token.accountEmail)
        _uiState.value = _uiState.value.copy(
            isSignedIn = true,
            accountEmail = token.accountEmail,
            isSyncing = false,
            hasRemoteChanges = store.hasRemoteChanges() || store.getPendingDownloadCount() > 0,
            lastSummary = SyncSummary.SignedIn,
            lastError = null,
        )
        checkRemoteChangesInBackground(forceCheck = true)
    }.onFailure { err ->
        if (err is SyncAccountMismatchException) {
            auth.signOut()
            _uiState.value = _uiState.value.copy(
                isSignedIn = false,
                accountEmail = "",
                isSyncing = false,
                lastError = SyncError.AccountMismatch(err.expectedEmail, err.actualEmail),
            )
        } else {
            val detail = err.message?.takeIf { it.isNotBlank() }
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                lastError = if (detail != null) SyncError.Message(detail) else SyncError.SignInFailed,
            )
        }
    }

    fun signOut() {
        reauthJob?.cancel()
        reauthJob = null
        auth.signOut()
        _uiState.value = DesktopSyncUiState(
            isSignedIn = false,
            accountEmail = "",
            lastSummary = SyncSummary.SignedOut,
        )
    }

    fun dismissReauthPrompt() {
        _uiState.value = _uiState.value.copy(reauthPromptMessage = null)
    }

    /**
     * 재인증 얼럿 확인 시 연결을 해제하지 않고 브라우저 인증 페이지를 연다.
     * 브라우저 대기 중에도 `isSyncing`을 false로 유지해 앱 종료나 동기화 재시도가 막히지 않는다.
     */
    fun startReauthAndSyncInBackground() {
        reauthJob?.cancel()
        auth.cancelPendingSignIn()
        val expectedEmail = auth.currentAccountEmail()
        _uiState.value = _uiState.value.copy(
            reauthPromptMessage = null,
            lastError = null,
            isSyncing = false,
        )
        reauthJob = syncScope.launch {
            runCatching {
                val token = auth.signInInteractive(loginHint = expectedEmail.ifBlank { null })
                val store = GSyncStore(db.driver)
                store.initSchema()
                store.verifySyncedAccountOrThrow(token.accountEmail)
                _uiState.value = _uiState.value.copy(
                    isSignedIn = true,
                    accountEmail = token.accountEmail,
                    lastError = null,
                    reauthPromptMessage = null,
                )
                syncNow()
            }.onFailure { err ->
                when (err) {
                    is CancellationException -> Unit
                    is SyncAccountMismatchException -> {
                        auth.signOut()
                        _uiState.value = _uiState.value.copy(
                            isSignedIn = false,
                            accountEmail = "",
                            isSyncing = false,
                            lastError = SyncError.AccountMismatch(err.expectedEmail, err.actualEmail),
                        )
                    }
                    else -> {
                        val detail = err.message?.takeIf { it.isNotBlank() }
                        _uiState.value = _uiState.value.copy(
                            isSyncing = false,
                            lastError = if (detail != null) SyncError.Message(detail) else SyncError.SignInFailed,
                        )
                    }
                }
            }
        }
    }

    fun startSyncInBackground() {
        if (isSyncingFlag.get() || _uiState.value.isSyncing) return
        reauthJob?.cancel()
        reauthJob = null
        auth.cancelPendingSignIn()
        _uiState.value = _uiState.value.copy(reauthPromptMessage = null)
        syncScope.launch {
            syncNow()
        }
    }

    fun checkRemoteChangesInBackground(forceCheck: Boolean = false) {
        syncScope.launch {
            checkRemoteChangesIfNeeded(forceCheck = forceCheck)
        }
    }

    suspend fun checkRemoteChangesIfNeeded(
        forceCheck: Boolean = false,
        storageOverride: SyncStorageProvider? = null,
        nowProvider: () -> Long = { System.currentTimeMillis() },
    ): Boolean = withContext(Dispatchers.IO) {
        if (!auth.isSignedIn()) return@withContext false
        if (isSyncingFlag.get() || _uiState.value.isSyncing) return@withContext _uiState.value.hasRemoteChanges

        val minIntervalMs = if (forceCheck) 0L else getRemoteCheckIntervalMs()
        val store = GSyncStore(db.driver)
        val preCheck = runCatching {
            store.initSchema()
            if (store.hasRemoteChanges() || store.getPendingDownloadCount() > 0) return@runCatching true
            // 앱 재시작 시마다 6시간 간격을 무시하고 Drive API를 중복 호출하지 않도록 DB 체크 시각으로 사전 쓰로틀링한다.
            if (minIntervalMs > 0L) {
                val lastChecked = store.getLastRemoteChangesCheckTime()
                if (lastChecked > 0L && nowProvider() - lastChecked < minIntervalMs) {
                    return@runCatching false
                }
            }
            null
        }.getOrElse { return@withContext false }
        if (preCheck != null) {
            if (preCheck && !_uiState.value.hasRemoteChanges) {
                _uiState.value = _uiState.value.copy(hasRemoteChanges = true)
            }
            return@withContext preCheck
        }

        // 동시 원격 체크 호출 시 중복 Drive API 요청을 차단한다.
        if (!isCheckingRemoteChanges.compareAndSet(false, true)) {
            return@withContext _uiState.value.hasRemoteChanges
        }
        try {
            runCatching {
                val storage = storageOverride ?: GoogleDriveStorageProvider(
                    tokenProvider = auth,
                    client = httpClient,
                    rootDir = getDriveRootDir(),
                )
                val engine = createEngine(
                    storage = storage,
                    config = SyncEngineConfig(
                        appSchemaVersion = BOOKLINE_SYNC_SCHEMA_VERSION,
                        nowProvider = nowProvider,
                    ),
                )
                engine.checkRemoteChanges(minIntervalMs = minIntervalMs)
            }.onSuccess { hasChanges ->
                if (hasChanges) {
                    _uiState.value = _uiState.value.copy(hasRemoteChanges = true)
                }
            }.getOrDefault(false)
        } finally {
            isCheckingRemoteChanges.set(false)
        }
    }

    suspend fun syncNow(): Result<SyncResult> = withContext(Dispatchers.IO) {
        if (!auth.isSignedIn()) {
            val err = IllegalStateException("Not signed in to Google Drive.")
            _uiState.value = _uiState.value.copy(lastError = SyncError.NotSignedIn)
            return@withContext Result.failure(err)
        }
        // UI 더블 클릭이나 재인증 후 동시 호출로 syncNow()가 중복 진입하지 않도록 원자적 가드로 차단한다.
        if (!isSyncingFlag.compareAndSet(false, true)) {
            return@withContext Result.failure(IllegalStateException("Sync is already in progress."))
        }
        try {
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                completedFiles = 0,
                totalFiles = 0,
                lastError = null,
                reauthPromptMessage = null,
            )
            runCatching {
                // 기존 세션에 이메일이 비어 있더라도 원격에서 확보해 계정 불일치 검증이 우회되지 않도록 보장한다.
                val accountEmail = auth.ensureAccountEmail()
                if (_uiState.value.accountEmail != accountEmail) {
                    _uiState.value = _uiState.value.copy(accountEmail = accountEmail)
                }
                val store = GSyncStore(db.driver)
                store.initSchema()
                store.verifySyncedAccountOrThrow(accountEmail)
                val onProgress: (Int, Int) -> Unit = { completed, total ->
                    _uiState.value = _uiState.value.copy(
                        completedFiles = completed,
                        totalFiles = total,
                    )
                }
                runSyncOnce(accountEmail = accountEmail, onProgress = onProgress)
            }.onSuccess { res ->
                applySyncResultToUiState(res)
                onDataChanged()
            }.onFailure { err ->
                when (err) {
                    is SyncAuthException -> {
                        // 연결은 유지한 채 싱크 버튼을 즉시 다시 누를 수 있게 풀고, 에러 얼럿 후 재인증 페이지를 연다.
                        val detail = err.message?.takeIf { it.isNotBlank() }
                            ?: "OAuth token expired. Please re-authenticate."
                        _uiState.value = _uiState.value.copy(
                            isSyncing = false,
                            completedFiles = 0,
                            totalFiles = 0,
                            lastError = SyncError.Message(detail),
                            reauthPromptMessage = detail,
                        )
                    }
                    is SyncAccountMismatchException -> {
                        auth.signOut()
                        _uiState.value = _uiState.value.copy(
                            isSignedIn = false,
                            accountEmail = "",
                            isSyncing = false,
                            completedFiles = 0,
                            totalFiles = 0,
                            hasRemoteChanges = false,
                            lastError = SyncError.AccountMismatch(err.expectedEmail, err.actualEmail),
                            reauthPromptMessage = null,
                        )
                    }
                    else -> {
                        val detail = err.message?.takeIf { it.isNotBlank() }
                        _uiState.value = _uiState.value.copy(
                            isSyncing = false,
                            completedFiles = 0,
                            totalFiles = 0,
                            lastError = if (detail != null) SyncError.Message(detail) else SyncError.SyncFailed,
                            reauthPromptMessage = null,
                        )
                    }
                }
            }
        } finally {
            isSyncingFlag.set(false)
        }
    }

    internal fun applySyncResultToUiState(
        res: SyncResult,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val hasIncompleteMedia = res.failedMediaUploadsCount > 0 || res.pendingMediaDownloadsCount > 0
        if (hasIncompleteMedia) {
            // 네트워크 단절 등으로 미디어 업/다운로드가 미완료된 경우,
            // 거짓 완료(lastSyncTimeMs 갱신/배지 해제) 대신 명확한 미완료 오류를 보고한다.
            val msg = if (Locale.getDefault().language == "ko") {
                "일부 첨부파일 동기화가 완료되지 않았습니다. (업로드 실패: ${res.failedMediaUploadsCount}, 다운로드 대기: ${res.pendingMediaDownloadsCount})"
            } else {
                "Some attachments failed to sync. (Upload failed: ${res.failedMediaUploadsCount}, Pending downloads: ${res.pendingMediaDownloadsCount})"
            }
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                completedFiles = 0,
                totalFiles = 0,
                hasRemoteChanges = res.pendingMediaDownloadsCount > 0,
                lastSummary = null,
                lastError = SyncError.Message(msg),
                reauthPromptMessage = null,
            )
        } else {
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                completedFiles = 0,
                totalFiles = 0,
                lastSyncTimeMs = nowMs,
                hasRemoteChanges = false,
                lastSummary = SyncSummary.Synced(
                    pushed = res.pushedRecordsCount,
                    pulled = res.pulledOpsCount,
                    conflicts = res.conflictsCount,
                ),
                lastError = null,
                reauthPromptMessage = null,
            )
        }
    }

    private suspend fun runSyncOnce(
        accountEmail: String,
        onProgress: (Int, Int) -> Unit,
    ): SyncResult {
        val storage = GoogleDriveStorageProvider(
            tokenProvider = auth,
            client = httpClient,
            rootDir = getDriveRootDir(),
        )
        val engine = createEngine(storage = storage)
        val res = engine.sync(
            onMediaDownloadProgress = onProgress,
            onMediaUploadProgress = onProgress,
            onRemoteOpsDownloadProgress = onProgress,
            onMediaScanProgress = onProgress,
        )
        val store = GSyncStore(db.driver)
        store.setSyncedAccountEmail(accountEmail)
        return res
    }

    /**
     * Google Drive appDataFolder의 모든 동기화 파일을 삭제하고,
     * 로컬 DB의 gsync 동기화 정보(sync_settings, change_log 등)를 초기화한다.
     * Google 계정 인증 상태는 유지된다.
     */
    suspend fun deleteAllGoogleDriveFilesAndResetSyncState(): Result<Int> = withContext(Dispatchers.IO) {
        if (!auth.isSignedIn()) {
            val err = IllegalStateException("Not signed in to Google Drive.")
            _uiState.value = _uiState.value.copy(lastError = SyncError.NotSignedIn)
            return@withContext Result.failure(err)
        }
        _uiState.value = _uiState.value.copy(
            isSyncing = true,
            completedFiles = 0,
            totalFiles = 0,
            lastError = null,
            reauthPromptMessage = null,
        )
        runCatching {
            SyncEngine.processLock.withLock {
                val storage = GoogleDriveStorageProvider(
                    tokenProvider = auth,
                    client = httpClient,
                    rootDir = getDriveRootDir(),
                )
                val deletedCount = storage.deleteAllAppDataFiles()
                val store = GSyncStore(db.driver)
                store.initSchema()
                store.resetSyncState()
                deletedCount
            }
        }.onSuccess {
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                completedFiles = 0,
                totalFiles = 0,
                lastSyncTimeMs = 0L,
                hasRemoteChanges = false,
                lastSummary = SyncSummary.DeletedAll,
                lastError = null,
                reauthPromptMessage = null,
            )
        }.onFailure { err ->
            when (err) {
                is SyncAuthException -> {
                    val detail = err.message?.takeIf { it.isNotBlank() }
                        ?: "OAuth token expired. Please re-authenticate."
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        completedFiles = 0,
                        totalFiles = 0,
                        lastError = SyncError.Message(detail),
                        reauthPromptMessage = detail,
                    )
                }
                else -> {
                    val detail = err.message?.takeIf { it.isNotBlank() }
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        completedFiles = 0,
                        totalFiles = 0,
                        lastError = if (detail != null) SyncError.Message(detail) else SyncError.SyncFailed,
                        reauthPromptMessage = null,
                    )
                }
            }
        }
    }

    companion object {
        const val BOOKLINE_SYNC_SCHEMA_VERSION = 1
        const val REMOTE_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
        const val DEFAULT_DRIVE_ROOT_DIR = GoogleDriveStorageProvider.DEFAULT_ROOT_DIR

        private val _remoteCheckIntervalMs = MutableStateFlow(REMOTE_CHECK_INTERVAL_MS)
        val remoteCheckIntervalMs: StateFlow<Long> = _remoteCheckIntervalMs.asStateFlow()

        @Volatile
        private var driveRootDir: String = DEFAULT_DRIVE_ROOT_DIR

        fun getRemoteCheckIntervalMs(): Long = _remoteCheckIntervalMs.value

        fun setRemoteCheckIntervalMs(intervalMs: Long) {
            require(intervalMs > 0L) { "intervalMs must be positive: $intervalMs" }
            _remoteCheckIntervalMs.value = intervalMs
        }

        fun resetRemoteCheckIntervalMs() {
            _remoteCheckIntervalMs.value = REMOTE_CHECK_INTERVAL_MS
        }

        fun getDriveRootDir(): String = driveRootDir

        fun setDriveRootDir(rootDir: String) {
            driveRootDir = rootDir.trim().trimStart('/').trimEnd('/')
        }

        fun resetDriveRootDir() {
            driveRootDir = DEFAULT_DRIVE_ROOT_DIR
        }
    }
}
