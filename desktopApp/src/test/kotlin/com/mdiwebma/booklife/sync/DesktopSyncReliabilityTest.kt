package com.mdiwebma.booklife.sync

import com.mdiwebma.booklife.data.BookLifeDatabase
import com.mdiwebma.booklife.data.DesktopSqliteDriver
import com.mdiwebma.gsync.model.SyncAttachment
import com.mdiwebma.gsync.model.SyncResult
import com.mdiwebma.gsync.sql.GSyncStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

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
}
