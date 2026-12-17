package com.mdiwebma.booklife

import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.booklife.data.BookLifeDatabase
import com.mdiwebma.booklife.data.BookLifeRepository
import com.mdiwebma.booklife.sync.DesktopSyncManager
import com.mdiwebma.gsync.model.RemoteFileMeta
import com.mdiwebma.gsync.model.SyncStorageProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BookLifeDesktopCoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `v5 sqlite schema supports FTS5 search, backlinks, and image path resolution`() {
        val dataDir = tempFolder.newFolder("bl_data_1")
        BookLifeDatabase.open(dataDir).use { db ->
            val repo = BookLifeRepository(db)

            val shelf = repo.createBookshelf("개발 서적")
            val book = repo.createBook(
                title = "클린 아키텍처",
                author = "로버트 마틴",
                totalPages = 400,
                readState = BookLifeConst.READ_STATE_READING,
                bookshelfToken = shelf.value,
            )
            repo.createBookNote(book, "의존성 역전 원칙이 핵심이다", page = 120)

            val folder = repo.createFolder("서평")
            val writing = repo.createWriting(
                title = "클린 아키텍처 서평",
                text = "# 서론\n[클린 아키텍처](book:${book.syncId}) 를 읽고 정리함.\n![pic](./sample.png)",
                folderToken = folder.value,
            )

            // FTS5 책 제목/노트 검색
            val foundByTitle = repo.listBooks(searchQuery = "아키텍처")
            assertEquals(1, foundByTitle.size)
            assertEquals(book.id, foundByTitle.first().id)

            val foundByNote = repo.listBooks(searchQuery = "의존성")
            assertEquals(1, foundByNote.size)
            assertEquals(book.id, foundByNote.first().id)

            // FTS5 글쓰기 검색
            val foundWritings = repo.listWritings(searchQuery = "서론")
            assertEquals(1, foundWritings.size)
            assertEquals(writing.id, foundWritings.first().id)

            // 백링크(book:<syncId>)
            val backlinks = repo.listLinkedWritingsForBook(book.syncId)
            assertEquals(1, backlinks.size)
            assertEquals(writing.id, backlinks.first().id)

            // ./파일명 및 레거시 postDir prefix 스트립 호환
            val resolvedNew = BookLifeConst.resolvePostImageFile(db.imagesRootDir, writing.type, writing.id, "./sample.png")
            val resolvedLegacy = BookLifeConst.resolvePostImageFile(db.imagesRootDir, writing.type, writing.id, "./w999/sample.png")
            assertEquals(resolvedNew.canonicalPath, resolvedLegacy.canonicalPath)
        }
    }

    @Test
    fun `two desktop instances sync books, notes, writings, and images via gsync-core`() = runTest {
        val storage = InMemorySyncStorage()
        val dirA = tempFolder.newFolder("devA")
        val dirB = tempFolder.newFolder("devB")

        BookLifeDatabase.open(dirA).use { dbA ->
            BookLifeDatabase.open(dirB).use { dbB ->
                val repoA = BookLifeRepository(dbA)
                val repoB = BookLifeRepository(dbB)
                val syncA = DesktopSyncManager(dbA, dirA)
                val syncB = DesktopSyncManager(dbB, dirB)

                val bookA = repoA.createBook(title = "사피엔스", author = "유발 하라리", totalPages = 600)
                repoA.createBookNote(bookA, "인지 혁명 메모", page = 42)

                val writingA = repoA.createWriting(
                    title = "독후감",
                    text = "[사피엔스](book:${bookA.syncId})\n![img](./cover.png)",
                )
                val imgBytes = byteArrayOf(1, 2, 3, 4, 5, 6)
                val imgDirA = File(dbA.imagesRootDir, writingA.postDir).apply { mkdirs() }
                File(imgDirA, "cover.png").writeBytes(imgBytes)

                // A -> Storage -> B
                syncA.createEngine(storage).sync()
                syncB.createEngine(storage).sync()

                val bookOnB = repoB.getPostBySyncId(bookA.syncId)
                assertNotNull(bookOnB)
                assertEquals("사피엔스", bookOnB!!.title)

                val notesOnB = repoB.listCommentsForPost(bookOnB.id)
                assertEquals(1, notesOnB.size)
                assertEquals("인지 혁명 메모", notesOnB.first().text)

                val writingOnB = repoB.getPostBySyncId(writingA.syncId)
                assertNotNull(writingOnB)
                assertTrue(writingOnB!!.text.contains("book:${bookA.syncId}"))

                val downloadedImg = BookLifeConst.resolvePostImageFile(dbB.imagesRootDir, writingOnB.type, writingOnB.id, "./cover.png")
                assertTrue("이미지가 B에 다운로드되어야 함: $downloadedImg", downloadedImg.exists())
                assertArrayEquals(imgBytes, downloadedImg.readBytes())
            }
        }
    }

    private class InMemorySyncStorage : SyncStorageProvider {
        private val files = LinkedHashMap<String, ByteArray>()

        override suspend fun exists(remotePath: String): Boolean = files.containsKey(remotePath)

        override suspend fun listFiles(prefix: String): List<RemoteFileMeta> =
            files.filterKeys { it.startsWith(prefix) }
                .map { (k, v) ->
                    RemoteFileMeta(
                        path = k,
                        name = k.substringAfterLast('/'),
                        size = v.size.toLong(),
                    )
                }

        override suspend fun downloadBytes(remotePath: String): ByteArray? = files[remotePath]?.copyOf()

        override suspend fun uploadBytes(remotePath: String, data: ByteArray, contentType: String) {
            files[remotePath] = data.copyOf()
        }

        override suspend fun downloadToStream(remotePath: String, output: java.io.OutputStream): Boolean {
            val bytes = files[remotePath] ?: return false
            output.write(bytes)
            return true
        }

        override suspend fun uploadFromStream(
            remotePath: String,
            input: java.io.InputStream,
            contentLength: Long,
            contentType: String,
        ) {
            files[remotePath] = input.readBytes()
        }

        override suspend fun deleteFile(remotePath: String) {
            files.remove(remotePath)
        }
    }
}
