package com.mdiwebma.booklife.sync

import com.mdiwebma.booklife.data.BookLifeDatabase
import com.mdiwebma.booklife.data.DesktopSqliteDriver
import com.mdiwebma.gsync.HlcClock
import com.mdiwebma.gsync.engine.SyncCodec
import com.mdiwebma.gsync.engine.SyncEngine
import com.mdiwebma.gsync.engine.SyncEngineConfig
import com.mdiwebma.gsync.model.OpLogRecord
import com.mdiwebma.gsync.model.RemoteFileMeta
import com.mdiwebma.gsync.model.SyncAttachment
import com.mdiwebma.gsync.model.SyncAuthException
import com.mdiwebma.gsync.model.SyncResult
import com.mdiwebma.gsync.model.SyncStorageProvider
import com.mdiwebma.gsync.model.SyncTableAdapter
import com.mdiwebma.gsync.sql.GSyncStore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class DesktopSyncReliabilityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `applySyncResultToUiState reports error and keeps badge when media transfers are incomplete`() {
        val dataDir = tempFolder.newFolder("desktop_incomplete_media")
        val db = BookLifeDatabase(
            driver = DesktopSqliteDriver(tempFolder.newFile("test.db")),
            imagesRootDir = tempFolder.newFolder("images"),
        )
        db.use {
            val manager = DesktopSyncManager(db = db, dataDir = dataDir)

            // 1. 정상 완료 시 lastSyncTimeMs 갱신 및 에러 없음
            manager.applySyncResultToUiState(
                SyncResult(pushedRecordsCount = 2, pulledOpsCount = 1),
                nowMs = 10_000L,
            )
            assertEquals(10_000L, manager.uiState.value.lastSyncTimeMs)
            assertFalse(manager.uiState.value.hasRemoteChanges)
            assertNull(manager.uiState.value.lastError)
            assertEquals(SyncSummary.Synced(pushed = 2, pulled = 1, conflicts = 0), manager.uiState.value.lastSummary)

            // 2. 미디어 업로드/다운로드 미완료 시 lastSyncTimeMs 미갱신, 에러 보고, 미다운로드 배지 유지
            manager.applySyncResultToUiState(
                SyncResult(failedMediaUploadsCount = 3, pendingMediaDownloadsCount = 5),
                nowMs = 20_000L,
            )
            assertEquals(10_000L, manager.uiState.value.lastSyncTimeMs)
            assertTrue(manager.uiState.value.hasRemoteChanges)
            assertNull(manager.uiState.value.lastSummary)
            val err = manager.uiState.value.lastError
            assertTrue(err is SyncError.Message && err.detail.contains("3") && err.detail.contains("5"))
        }
    }

    @Test
    fun `hasRemoteChanges reflects pending media downloads stored in DB`() {
        val dataDir = tempFolder.newFolder("desktop_pending_dl_badge")
        val dbFile = tempFolder.newFile("pending_dl.db")
        val imagesDir = tempFolder.newFolder("images_pending_dl")
        BookLifeDatabase(DesktopSqliteDriver(dbFile), imagesDir).use { db ->
            val store = GSyncStore(db.driver)
            store.initSchema()
            store.setHasRemoteChanges(false)
            store.upsertAttachment(
                SyncAttachment(
                    postSyncId = "post_1",
                    filename = "pic.webp",
                    sha256 = "abc123",
                    fileSize = 100L,
                    localMtime = 0L,
                    hlc = "0001734330000-0001-devA",
                    deletedHlc = null,
                    uploadState = SyncAttachment.STATE_DONE,
                    downloadState = SyncAttachment.STATE_PENDING,
                ),
            )
            assertEquals(1, store.getPendingDownloadCount())
            val manager = DesktopSyncManager(db = db, dataDir = dataDir)
            // 미다운로드 첨부가 있으면 has_remote_changes == false여도 재동기화 필요 상태로 인식해야 함
            manager.applySyncResultToUiState(SyncResult(pendingMediaDownloadsCount = 1), nowMs = 30_000L)
            assertTrue(manager.uiState.value.hasRemoteChanges)
        }
    }

    @Test
    fun `DesktopCommentSyncAdapter excludes orphan comments and prefixes conflict copy`() {
        val db = BookLifeDatabase(
            driver = DesktopSqliteDriver(tempFolder.newFile("adapters_cmt.db")),
            imagesRootDir = tempFolder.newFolder("images_cmt"),
        )
        db.use {
            db.driver.exec(
                """
                INSERT INTO post (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time)
                VALUES ('post_1', 1000, 1000, 1, '책1', '본문', NULL, '', '', 0, 0, 0)
                """.trimIndent(),
            )
            val postId = db.driver.query("SELECT id FROM post WHERE sync_id = 'post_1'") { it.getLong(0) }.first()
            db.driver.exec(
                """
                INSERT INTO comment (sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time)
                VALUES ('cmt_valid', ?, 'post_1', 1001, 1001, 1, '로컬 노트', NULL, 0)
                """.trimIndent(),
                arrayOf(postId),
            )
            db.driver.exec(
                """
                INSERT INTO comment (sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time)
                VALUES ('cmt_orphan', 999999, 'missing_post', 1002, 1002, 1, '고아 노트', NULL, 0)
                """.trimIndent(),
            )

            val adapter = DesktopCommentSyncAdapter(db.driver, nowProvider = { 5_000L })
            assertNull(adapter.readRecord("cmt_orphan"))
            assertNotNull(adapter.readRecord("cmt_valid"))
            assertEquals(setOf("cmt_valid"), adapter.readAllRecords().keys)

            // 댓글 본문 충돌 시 충돌 사본 접두사와 새 타임스탬프로 보존
            val localData = adapter.readRecord("cmt_valid")!!
            val remoteData = buildJsonObject {
                put("postSyncId", JsonPrimitive("post_1"))
                put("createdTime", JsonPrimitive(1001L))
                put("updatedTime", JsonPrimitive(2000L))
                put("type", JsonPrimitive(1))
                put("text", JsonPrimitive("원격 노트"))
                put("favoriteTime", JsonPrimitive(0L))
            }
            val resolution = adapter.onConflict(
                syncId = "cmt_valid",
                localData = localData,
                remoteData = remoteData,
                localHlc = "0000000001001-0001-devA",
                remoteHlc = "0000000002000-0001-devB",
            )
            assertEquals(1, resolution.createdCopySyncIds.size)
            val copyText = db.driver.query(
                "SELECT text FROM comment WHERE sync_id = ?",
                arrayOf(resolution.createdCopySyncIds.single()),
            ) { it.getString(0) }.first()
            assertTrue(copyText.contains("로컬 노트"))
            assertTrue(copyText.startsWith("[충돌 사본]") || copyText.startsWith("[Conflict copy]"))
        }
    }

    @Test
    fun `DesktopPostSyncAdapter defers conflict media copy until DB transaction commits`() = runTest {
        val storage = SimpleInMemoryStorage()
        val imagesDir = tempFolder.newFolder("images_post_rollback")
        val db = BookLifeDatabase(
            driver = DesktopSqliteDriver(tempFolder.newFile("post_rollback.db")),
            imagesRootDir = imagesDir,
        )
        db.use {
            val manager = DesktopSyncManager(db = db, dataDir = tempFolder.newFolder("data_rollback"))
            val engine = manager.createEngine(storage = storage, config = SyncEngineConfig(nowProvider = { 10_000L }))

            db.driver.exec(
                """
                INSERT INTO post (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time)
                VALUES ('post_c1', 1000, 1000, 3, '에세이', '초기 본문', NULL, '', '', 0, 0, 0)
                """.trimIndent(),
            )
            val origId = db.driver.query("SELECT id FROM post WHERE sync_id = 'post_c1'") { it.getLong(0) }.first()
            val origDir = File(imagesDir, "w$origId").apply { mkdirs() }
            File(origDir, "pic.webp").writeBytes("img-bytes".toByteArray())
            engine.sync()

            // 로컬 수정 후 원격 충돌 + 후속 테이블 예외로 트랜잭션 롤백 유도
            db.driver.exec("UPDATE post SET text = '로컬 수정' WHERE sync_id = 'post_c1'")
            val dirsBefore = imagesDir.listFiles()?.map { it.name }?.toSet().orEmpty()
            val op = listOf(
                OpLogRecord(
                    table = "post",
                    syncId = "post_c1",
                    op = "UPSERT",
                    hlc = HlcClock.format(20_000L, 1, "remote01"),
                    data = buildJsonObject {
                        put("createdTime", JsonPrimitive(1000L))
                        put("updatedTime", JsonPrimitive(20_000L))
                        put("type", JsonPrimitive(3))
                        put("title", JsonPrimitive("에세이"))
                        put("text", JsonPrimitive("원격 충돌 수정"))
                        put("tag", JsonPrimitive(""))
                        put("appTag", JsonPrimitive(""))
                        put("rating", JsonPrimitive(0))
                        put("favorite", JsonPrimitive(false))
                        put("calendarTime", JsonPrimitive(0L))
                    },
                ),
                OpLogRecord(
                    table = "boom",
                    syncId = "b1",
                    op = "UPSERT",
                    hlc = HlcClock.format(20_001L, 1, "remote01"),
                    data = buildJsonObject { put("x", JsonPrimitive(1)) },
                ),
            )
            storage.uploadBytes(
                SyncCodec.opPath("oplog_remote01_000001"),
                SyncCodec.encodeOpLog(op),
                "application/gzip",
            )

            val failingAdapter = object : SyncTableAdapter {
                override val tableName: String = "boom"
                override val applyOrder: Int = 999
                override fun readRecord(syncId: String): JsonObject? = null
                override fun readAllRecords(): Map<String, JsonObject> = emptyMap()
                override fun applyUpsert(syncId: String, data: JsonObject): Boolean {
                    throw IllegalStateException("Injected transaction rollback")
                }
                override fun applyDelete(syncId: String) = Unit
            }
            val rollbackEngine = SyncEngine(
                store = GSyncStore(db.driver),
                storage = storage,
                adapters = listOf(
                    DesktopPostSyncAdapter(db.driver, imagesDir, nowProvider = { 25_000L }),
                    failingAdapter,
                ),
                attachmentResolver = DesktopAttachmentResolver(db.driver, imagesDir),
                config = SyncEngineConfig(nowProvider = { 25_000L }),
            )
            assertTrue(runCatching { rollbackEngine.sync() }.isFailure)
            // 트랜잭션 롤백 시 디스크에 충돌 사본 미디어 디렉토리가 생성되지 않아야 함
            val dirsAfter = imagesDir.listFiles()?.map { it.name }?.toSet().orEmpty()
            assertEquals(dirsBefore, dirsAfter)
        }
    }

    @Test
    fun `DesktopGoogleDriveAuth deduplicates concurrent 401 refresh and retries transient failures`() = runTest {
        val tokenEndpointCalls = AtomicInteger(0)
        val failNextAttempts = AtomicInteger(2) // 1회 IOException + 1회 HTTP 503 후 성공
        val mockClient = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    val req = chain.request()
                    val callIdx = tokenEndpointCalls.incrementAndGet()
                    val rem = failNextAttempts.getAndDecrement()
                    if (rem == 2) throw IOException("Transient network reset")
                    if (rem == 1) {
                        return@Interceptor Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(503)
                            .message("Service Unavailable")
                            .body("{}".toResponseBody("application/json".toMediaType()))
                            .build()
                    }
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"access_token":"fresh_tok_$callIdx","expires_in":3600}""".toResponseBody("application/json".toMediaType()))
                        .build()
                },
            )
            .build()

        val auth = DesktopGoogleDriveAuth(
            httpClient = mockClient,
            dataDir = tempFolder.newFolder("auth_dedup"),
            clientId = "cid",
            clientSecret = "csec",
            useSystemKeychain = false,
        )
        auth.setTokenForTest(
            OAuthTokenState(
                accessToken = "old_tok",
                refreshToken = "rt_1",
                expiresAtMs = System.currentTimeMillis() + 3_600_000L,
                accountEmail = "user@example.com",
            ),
        )

        // 4개 코루틴이 동시에 forceRefresh=true 호출 -> 일시 장애 2회 재시도 포함해 성공 1회만 수행되어야 함
        val results = coroutineScope {
            (1..4).map { async { auth.getAccessToken(forceRefresh = true) } }.awaitAll()
        }
        assertEquals(setOf("fresh_tok_3"), results.toSet())
        assertEquals(3, tokenEndpointCalls.get())

        // 직후(보호 윈도우 내) 후행 401 코루틴이 뒤늦게 forceRefresh=true로 진입해도 중복 갱신하지 않아야 함
        assertEquals("fresh_tok_3", auth.getAccessToken(forceRefresh = true))
        assertEquals(3, tokenEndpointCalls.get())
    }

    @Test
    fun `DesktopGoogleDriveAuth throws SyncAuthException without retry on invalid_grant and falls back to Drive about for email`() = runTest {
        val tokenCalls = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    val req = chain.request()
                    val url = req.url.toString()
                    when {
                        url.contains("oauth2.googleapis.com/token") -> {
                            tokenCalls.incrementAndGet()
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(400)
                                .message("Bad Request")
                                .body("""{"error":"invalid_grant"}""".toResponseBody("application/json".toMediaType()))
                                .build()
                        }
                        url.contains("oauth2/v2/userinfo") -> {
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(503)
                                .message("Unavailable")
                                .body("{}".toResponseBody("application/json".toMediaType()))
                                .build()
                        }
                        url.contains("drive/v3/about") -> {
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(200)
                                .message("OK")
                                .body("""{"user":{"emailAddress":"fallback@example.com"}}""".toResponseBody("application/json".toMediaType()))
                                .build()
                        }
                        else -> error("Unexpected URL: $url")
                    }
                },
            )
            .build()

        val auth = DesktopGoogleDriveAuth(
            httpClient = mockClient,
            dataDir = tempFolder.newFolder("auth_fallback"),
            clientId = "cid",
            clientSecret = "csec",
            useSystemKeychain = false,
        )
        auth.setTokenForTest(
            OAuthTokenState(
                accessToken = "valid_tok",
                refreshToken = "rt_revoked",
                expiresAtMs = System.currentTimeMillis() + 3_600_000L,
                accountEmail = "",
            ),
        )

        // 1. userinfo가 503 실패해도 Drive /about 폴백으로 이메일을 복구해야 함
        assertEquals("fallback@example.com", auth.ensureAccountEmail())
        assertEquals("fallback@example.com", auth.currentAccountEmail())

        // 2. invalid_grant는 재시도 없이 1회 호출 후 즉시 SyncAuthException 발생
        val thrown = runCatching { auth.getAccessToken(forceRefresh = true) }.exceptionOrNull()
        assertTrue(thrown is SyncAuthException)
        assertEquals(1, tokenCalls.get())
    }

    @Test
    fun `DesktopSyncManager throttles checkRemoteChangesIfNeeded by minIntervalMs unless forceCheck is true`() = runTest {
        val db = BookLifeDatabase(
            driver = DesktopSqliteDriver(tempFolder.newFile("throttle.db")),
            imagesRootDir = tempFolder.newFolder("images_throttle"),
        )
        db.use {
            val manager = DesktopSyncManager(db = db, dataDir = tempFolder.newFolder("data_throttle"))
            manager.auth.setTokenForTest(
                OAuthTokenState(
                    accessToken = "tok",
                    refreshToken = "rt",
                    expiresAtMs = System.currentTimeMillis() + 3_600_000L,
                    accountEmail = "user@example.com",
                ),
            )

            val probeCalls = AtomicInteger(0)
            val probeStorage = object : SyncStorageProvider by SimpleInMemoryStorage() {
                override suspend fun probeRecentChanges(modifiedAfterIso: String?): com.mdiwebma.gsync.model.DryRunProbeResult {
                    probeCalls.incrementAndGet()
                    return com.mdiwebma.gsync.model.DryRunProbeResult(emptyList(), hasMorePages = false)
                }
            }

            var nowMs = 1_797_854_400_000L
            // 1. 최초 체크는 API 1회 호출
            assertFalse(manager.checkRemoteChangesIfNeeded(forceCheck = false, storageOverride = probeStorage, nowProvider = { nowMs }))
            assertEquals(1, probeCalls.get())

            // 2. 6시간(기본 간격) 미만 경과 시 API 호출 0회로 스킵
            nowMs += DesktopSyncManager.REMOTE_CHECK_INTERVAL_MS - 1_000L
            assertFalse(manager.checkRemoteChangesIfNeeded(forceCheck = false, storageOverride = probeStorage, nowProvider = { nowMs }))
            assertEquals(1, probeCalls.get())

            // 3. forceCheck = true면 간격과 무관하게 즉시 조회
            assertFalse(manager.checkRemoteChangesIfNeeded(forceCheck = true, storageOverride = probeStorage, nowProvider = { nowMs }))
            assertEquals(2, probeCalls.get())
        }
    }

    @Test
    fun `exportBackupZipLocked serializes with SyncEngine processLock and excludes gsync temp files`() = runTest {
        val dataDir = tempFolder.newFolder("backup_lock_data")
        val targetZip = File(tempFolder.root, "backup_locked.zip")
        val db = BookLifeDatabase.open(dataDir)
        db.use {
            val postDir = File(db.imagesRootDir, "w1").apply { mkdirs() }
            File(postDir, "ok.webp").writeBytes("real-image".toByteArray())
            File(postDir, "inflight.webp.gsync.tmp").writeBytes("tmp-bytes".toByteArray())

            // SyncEngine.processLock을 잡고 있는 동안 exportBackupZipLocked는 대기했다가 락 해제 후 실행되어야 함
            SyncEngine.processLock.lock()
            var completedBeforeUnlock = false
            val backupJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).async {
                com.mdiwebma.booklife.data.BookLifeExportUtils.exportBackupZipLocked(db, dataDir, targetZip)
                completedBeforeUnlock = true
            }
            kotlinx.coroutines.delay(80)
            assertFalse(completedBeforeUnlock)
            SyncEngine.processLock.unlock()
            backupJob.await()
            assertTrue(completedBeforeUnlock)
            assertTrue(targetZip.exists())

            val entries = mutableSetOf<String>()
            java.util.zip.ZipInputStream(targetZip.inputStream()).use { zis ->
                while (true) {
                    val e = zis.nextEntry ?: break
                    entries.add(e.name)
                    zis.closeEntry()
                }
            }
            assertTrue("bookline.db" in entries)
            assertTrue("images/w1/ok.webp" in entries)
            assertFalse(entries.any { it.endsWith(".gsync.tmp") })
        }
    }

    private class SimpleInMemoryStorage : SyncStorageProvider {
        private val files = ConcurrentHashMap<String, ByteArray>()

        override suspend fun listFiles(folderPath: String): List<RemoteFileMeta> {
            val prefix = if (folderPath.endsWith("/")) folderPath else "$folderPath/"
            return files.entries
                .filter { (k, _) -> k.startsWith(prefix) && '/' !in k.removePrefix(prefix) }
                .map { (k, v) -> RemoteFileMeta(k, k.removePrefix(prefix), v.size.toLong(), k) }
                .sortedBy { it.name }
        }

        override suspend fun exists(remotePath: String): Boolean = files.containsKey(remotePath)
        override suspend fun downloadBytes(remotePath: String): ByteArray? = files[remotePath]?.copyOf()
        override suspend fun uploadBytes(remotePath: String, data: ByteArray, contentType: String) {
            files[remotePath] = data.copyOf()
        }
        override suspend fun downloadToStream(remotePath: String, output: OutputStream): Boolean {
            val b = files[remotePath] ?: return false
            output.write(b)
            return true
        }
        override suspend fun uploadFromStream(
            remotePath: String,
            input: InputStream,
            contentLength: Long,
            contentType: String,
        ) {
            val bos = ByteArrayOutputStream()
            input.copyTo(bos)
            files[remotePath] = bos.toByteArray()
        }
        override suspend fun deleteFile(remotePath: String) {
            files.remove(remotePath)
        }
    }
}
