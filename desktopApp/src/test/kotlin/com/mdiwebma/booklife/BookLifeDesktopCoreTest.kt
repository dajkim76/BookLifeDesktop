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

    @Test
    fun `diaries, routines, book notes feed, and concurrent byDevice read logs work end-to-end`() = runTest {
        val storage = InMemorySyncStorage()
        val dirA = tempFolder.newFolder("phase2_A")
        val dirB = tempFolder.newFolder("phase2_B")

        BookLifeDatabase.open(dirA).use { dbA ->
            BookLifeDatabase.open(dirB).use { dbB ->
                val repoA = BookLifeRepository(dbA)
                val repoB = BookLifeRepository(dbB)
                val syncA = DesktopSyncManager(dbA, dirA)
                val syncB = DesktopSyncManager(dbB, dirB)

                val day = java.time.LocalDate.of(2026, 12, 17)
                val dayTs = day.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + 12L * 3600_000L

                // 1. 같은 날 일기 2개(기기 A, B 각각 생성) + 루틴 기록
                val diaryA = repoA.createDiary(date = day, title = "아침 일기", text = "산책하고 독서함")
                val routine = repoA.createRoutine("운동", "러닝 스트레칭")
                repoA.createRoutineNote(diaryA, routine, tag = "러닝")
                repoB.createDiary(date = day, title = "저녁 일기", text = "맥에서 회고 작성")

                // 2. 공통 책 생성 후 양쪽 동기화
                val bookA = repoA.createBook(title = "팩트풀니스", author = "한스 로슬링")
                val note1 = repoA.createBookNote(bookA, "통계로 세상을 보자", page = 55)
                repoA.toggleCommentFavorite(note1.id, true)

                syncA.createEngine(storage).sync()
                syncB.createEngine(storage).sync()
                syncA.createEngine(storage).sync()

                // 중복 일기 둘 다 양쪽에 표시되는지 확인
                assertEquals(2, repoA.listDiaries().size)
                assertEquals(2, repoB.listDiaries().size)
                assertEquals(1, repoB.listDiaries(searchQuery = "산책").size)

                // 전체 책노트 피드 (즐겨찾기 필터 포함)
                val favNotesOnB = repoB.listAllBookNotes(favoriteOnly = true)
                assertEquals(1, favNotesOnB.size)
                assertEquals("팩트풀니스", favNotesOnB.first().book.title)

                // 3. 같은 날 같은 책 동시 독서 타이머 기록 (byDevice CRDT): A 20분 + B 30분 = 50분
                val bookOnB = repoB.getPostBySyncId(bookA.syncId)!!
                repoA.addReadLog(bookA.id, 20, dayTs)
                repoB.addReadLog(bookOnB.id, 30, dayTs)

                syncA.createEngine(storage).sync()
                syncB.createEngine(storage).sync()
                syncA.createEngine(storage).sync()

                val monthLogA = repoA.getMonthlyReadLog(2026, 12)
                val monthLogB = repoB.getMonthlyReadLog(2026, 12)
                assertEquals(50, monthLogA[17]?.totalMinutes)
                assertEquals(50, monthLogA[17]?.bookMinutes?.get(bookA.id))
                assertEquals(50, monthLogB[17]?.totalMinutes)
                assertEquals(50, monthLogB[17]?.bookMinutes?.get(bookOnB.id))
            }
        }
    }

    @Test
    fun `report stats, planning, categories, image gallery, text card, html export, and zip backup-restore work`() {
        val dataDir = tempFolder.newFolder("phase3_src")
        val restoredDir = tempFolder.newFolder("phase3_restored")
        val exportDir = tempFolder.newFolder("phase3_exports")
        val zipFile = File(exportDir, "backup.zip")

        val origDeviceId: String
        BookLifeDatabase.open(dataDir).use { db ->
            val repo = BookLifeRepository(db)
            origDeviceId = com.mdiwebma.gsync.sql.GSyncStore(db.driver).getOrCreateDeviceId()

            // Category + Book + Read Log (3-day streak)
            val cat = repo.createCategory("철학")
            val book = repo.createBook(title = "명상록", author = "마르쿠스 아우렐리우스", readState = BookLifeConst.READ_STATE_DONE)
            val info = book.parsedBookInfo()!!.copy(category = cat.value)
            repo.updateBookMeta(book.id, book.title, 5, true, BookLifeConst.READ_STATE_DONE, emptyList(), info)
            val note = repo.createBookNote(book, "삶의 본질에 집중하라", page = 88)

            val today = java.time.LocalDate.of(2026, 12, 17)
            val zone = java.time.ZoneId.systemDefault()
            for (d in 0L..2L) {
                val ts = today.minusDays(d).atStartOfDay(zone).toInstant().toEpochMilli() + 12L * 3600_000L
                repo.addReadLog(book.id, 25, ts)
            }

            assertEquals(3, repo.getReadingStreakDays(today))
            assertEquals(14, repo.getRecent14DaysReadMinutes(today).size)
            assertEquals(75, repo.getYearlyMonthlyReadMinutes(2026)[11])
            assertEquals(1, repo.listBooksByCategory(cat.value).size)
            assertEquals("철학", repo.getCategoryBookCounts().first().first)

            // Planning
            repo.savePlanning(2026, 12, 51, annual = "연간 목표", monthly = "12월 목표", weekly = "51주차 실행")
            val plan = repo.getPlanning(2026, 12, 51)
            assertEquals("연간 목표", plan.annual)
            assertEquals("12월 목표", plan.monthly)
            assertEquals("51주차 실행", plan.weekly)

            // Image gallery + Text card PNG + HTML export
            val coverFile = File(File(db.imagesRootDir, book.postDir).apply { mkdirs() }, "book_cover")
            coverFile.writeBytes(byteArrayOf(9, 8, 7, 6))
            assertEquals(1, repo.listAllPostImages(BookLifeConst.TYPE_BOOK).size)

            val pngFile = File(exportDir, "card.png")
            com.mdiwebma.booklife.data.BookLifeExportUtils.saveTextStyleCardPng(
                note.text,
                book.title,
                com.mdiwebma.booklife.data.BookLifeExportUtils.TEXT_CARD_THEMES.first(),
                pngFile,
            )
            assertTrue(pngFile.exists() && pngFile.length() > 100L)

            val htmlFile = File(exportDir, "notes.html")
            com.mdiwebma.booklife.data.BookLifeExportUtils.exportBookNotesHtml(book, listOf(note), htmlFile)
            assertTrue(htmlFile.exists() && htmlFile.readText().contains("명상록"))

            // ZIP Backup
            com.mdiwebma.booklife.data.BookLifeExportUtils.exportBackupZip(db, dataDir, zipFile)
            assertTrue(zipFile.exists() && zipFile.length() > 0L)
        }

        // ZIP Restore -> verify fresh deviceId & restored book + image
        com.mdiwebma.booklife.data.BookLifeExportUtils.restoreBackupZip(zipFile, restoredDir)
        BookLifeDatabase.open(restoredDir).use { restoredDb ->
            val restoredRepo = BookLifeRepository(restoredDb)
            val newDeviceId = com.mdiwebma.gsync.sql.GSyncStore(restoredDb.driver).getOrCreateDeviceId()
            assertTrue("복원된 DB는 새 deviceId를 발급받아야 함", newDeviceId != origDeviceId)
            assertEquals(1, restoredRepo.listBooks().size)
            assertEquals("명상록", restoredRepo.listBooks().first().title)
            assertEquals(1, restoredRepo.listAllPostImages(BookLifeConst.TYPE_BOOK).size)
        }
    }

    @Test
    fun `diary and writing notes preserve attached filename and support text updates`() {
        val dataDir = tempFolder.newFolder("notes_check")
        BookLifeDatabase.open(dataDir).use { db ->
            val repo = BookLifeRepository(db)
            val diary = repo.createDiary(title = "오늘", text = "일기 본문")
            val dNote = repo.createDiaryNote(diary, "일기 메모", filename = "diary_pic.jpg")
            assertEquals("diary_pic.jpg", dNote.attachedFilename())
            repo.updateCommentText(dNote.id, "일기 메모 수정됨")
            val updatedDNote = repo.listCommentsForPost(diary.id).first()
            assertEquals("일기 메모 수정됨", updatedDNote.text)
            assertEquals("diary_pic.jpg", updatedDNote.attachedFilename())

            val writing = repo.createWriting(title = "에세이", text = "초안")
            val wNote = repo.createWritingNote(writing, "글 메모", filename = "writing_pic.png")
            assertEquals("writing_pic.png", wNote.attachedFilename())
            repo.updateCommentText(wNote.id, "글 메모 수정됨")
            val updatedWNote = repo.listCommentsForPost(writing.id).first()
            assertEquals("글 메모 수정됨", updatedWNote.text)
            assertEquals("writing_pic.png", updatedWNote.attachedFilename())
        }
    }

    @Test
    fun `substring LIKE search matches books writings diaries and notes`() {
        val dataDir = tempFolder.newFolder("like_search")
        BookLifeDatabase.open(dataDir).use { db ->
            val repo = BookLifeRepository(db)
            val book = repo.createBook(title = "코스모스 특별판", author = "칼 세이건")
            repo.createBookNote(book, "창백한 푸른 점에 대한 독후감")
            val writing = repo.createWriting(title = "안드로이드 아키텍처", text = "클린 코드 정리")
            val diary = repo.createDiary(title = "주말 산책", text = "북한산 등반 완료")

            assertEquals(1, repo.listBooks(searchQuery = "모스").size)
            assertEquals(1, repo.listBooks(searchQuery = "푸른 점").size)
            assertEquals(1, repo.listWritings(searchQuery = "아키텍").size)
            assertEquals(1, repo.listWritings(searchQuery = "코드").size)
            assertEquals(1, repo.listDiaries(searchQuery = "산책").size)
            assertEquals(1, repo.listDiaries(searchQuery = "한산").size)
        }
    }

    @Test
    fun `routine ordering supports zero negative single-row fractional move and rebalance on exhaustion`() {
        val dir = tempFolder.newFolder("routine_order")
        BookLifeDatabase.open(dir).use { db ->
            val repo = BookLifeRepository(db)
            val gap = com.mdiwebma.gsync.FractionalIndex.DEFAULT_GAP

            val r1 = repo.createRoutine("첫째", "t1", colorInt = 0xFF111111.toInt())
            val r2 = repo.createRoutine("둘째", "t2", colorInt = 0xFF222222.toInt())
            val r3 = repo.createRoutine("셋째", "t3", colorInt = 0xFF333333.toInt())
            assertEquals(listOf(0L, gap, gap * 2), listOf(r1.updatedTime, r2.updatedTime, r3.updatedTime))
            assertEquals(
                listOf(0xFF111111.toInt().toLong(), 0xFF222222.toInt().toLong(), 0xFF333333.toInt().toLong()),
                listOf(r1.favoriteValue, r2.favoriteValue, r3.favoriteValue),
            )

            // gsync trigger 활성화 후 '셋째'를 맨 앞으로 이동 -> 음수(-gap)로 단일 레코드만 기록
            val store = com.mdiwebma.gsync.sql.GSyncStore(db.driver)
            store.resetTriggerSuppress()
            val afterHeadMove = repo.moveRoutine(r3.id, targetIndex = 0)
            assertEquals(listOf("셋째", "첫째", "둘째"), afterHeadMove.map { it.name })
            assertEquals(listOf(-gap, 0L, gap), afterHeadMove.map { it.updatedTime })
            assertEquals(listOf(r3.syncId), store.getPendingChanges().map { it.syncId })

            // '둘째'를 음수(-gap)와 0 사이로 이동 -> -gap/2
            val afterMidMove = repo.moveRoutine(r2.id, targetIndex = 1)
            assertEquals(listOf("셋째", "둘째", "첫째"), afterMidMove.map { it.name })
            assertEquals(listOf(-gap, -gap / 2, 0L), afterMidMove.map { it.updatedTime })

            // 컬러 수정 시 순서(updated_time)는 유지되고 favorite만 변경
            repo.updateRoutine(r2.id, "둘째", "t2", 0xFF444444.toInt())
            val afterColorUpdate = repo.listRoutines()
            assertEquals(listOf("셋째", "둘째", "첫째"), afterColorUpdate.map { it.name })
            assertEquals(0xFF444444.toInt().toLong(), afterColorUpdate[1].favoriteValue)

            // 인접 간격이 1(-1, 0)인 상태에서 사이 이동 시 전체 리밸런싱
            db.driver.exec("UPDATE main_settings SET updated_time = -1 WHERE id = ?", arrayOf(r3.id))
            db.driver.exec("UPDATE main_settings SET updated_time = 0 WHERE id = ?", arrayOf(r2.id))
            db.driver.exec("UPDATE main_settings SET updated_time = 10 WHERE id = ?", arrayOf(r1.id))
            val rebalanced = repo.moveRoutine(r1.id, targetIndex = 1)
            assertEquals(listOf("셋째", "첫째", "둘째"), rebalanced.map { it.name })
            assertEquals(listOf(0L, gap, gap * 2), rebalanced.map { it.updatedTime })

            // 신규 루틴 추가 시 max + gap
            val added = repo.createRoutine("넷째", "t4")
            assertEquals(gap * 3, added.updatedTime)
        }
    }

    @Test
    fun `category ordering uses updated_time fractional index with favorites on top and preserves order on rename`() {
        val dir = tempFolder.newFolder("category_order")
        BookLifeDatabase.open(dir).use { db ->
            val repo = BookLifeRepository(db)
            val gap = com.mdiwebma.gsync.FractionalIndex.DEFAULT_GAP

            val c1 = repo.createCategory("소설")
            val c2 = repo.createCategory("역사")
            val c3 = repo.createCategory("과학")
            assertEquals(listOf(0L, gap, gap * 2), listOf(c1.updatedTime, c2.updatedTime, c3.updatedTime))

            // 이름 변경 및 즐겨찾기 토글 시 updated_time(순서)이 덮어써지지 않아야 함
            repo.renameSetting(c2.id, "세계사")
            val afterRename = repo.listCategories()
            assertEquals(listOf(0L, gap, gap * 2), afterRename.map { it.updatedTime })
            assertEquals(listOf("소설", "세계사", "과학"), afterRename.map { it.name })

            // 즐겨찾기 시 목록(listCategories)에서는 맨 위로 올라오되, 관리창 순서(listCategoriesByOrder)와 updated_time은 유지
            repo.toggleSettingFavorite(c3.id, true)
            Thread.sleep(2)
            repo.toggleSettingFavorite(c1.id, true)
            val afterFavList = repo.listCategories()
            // 가장 최근에 즐겨찾기한 c1(소설)이 c3(과학)보다 위
            assertEquals(listOf("소설", "과학", "세계사"), afterFavList.map { it.name })
            assertTrue(afterFavList[0].favoriteValue > afterFavList[1].favoriteValue)
            assertEquals(0L, afterFavList[2].favoriteValue)
            assertEquals(listOf(0L, gap * 2, gap), afterFavList.map { it.updatedTime })
            assertEquals(listOf("소설", "세계사", "과학"), repo.listCategoriesByOrder().map { it.name })

            // 관리창 단일 순서 공간에서 이동: '세계사'(index 1)를 맨 앞(index 0)으로 이동 -> -gap으로 단일 레코드만 change_log에 기록
            val store = com.mdiwebma.gsync.sql.GSyncStore(db.driver)
            store.resetTriggerSuppress()
            val afterMove = repo.moveCategory(c2.id, targetIndex = 0)
            assertEquals(listOf("세계사", "소설", "과학"), afterMove.map { it.name })
            assertEquals(listOf(-gap, 0L, gap * 2), afterMove.map { it.updatedTime })
            assertEquals(listOf("소설", "과학", "세계사"), repo.listCategories().map { it.name })
            assertEquals(listOf(c2.syncId), store.getPendingChanges().map { it.syncId })
        }
    }

    @Test
    fun `bookshelf and folder ordering uses updated_time fractional index and preserves order on rename`() {
        val dir = tempFolder.newFolder("collection_order")
        BookLifeDatabase.open(dir).use { db ->
            val repo = BookLifeRepository(db)
            val gap = com.mdiwebma.gsync.FractionalIndex.DEFAULT_GAP

            val s1 = repo.createBookshelf("책장1")
            val s2 = repo.createBookshelf("책장2")
            val s3 = repo.createBookshelf("책장3")
            assertEquals(listOf(0L, gap, gap * 2), listOf(s1.updatedTime, s2.updatedTime, s3.updatedTime))

            repo.renameSetting(s2.id, "책장2-수정")
            val afterRename = repo.listSettingsByOrder(BookLifeConst.TYPE_BOOKSHELF)
            assertEquals(listOf(0L, gap, gap * 2), afterRename.map { it.updatedTime })

            val store = com.mdiwebma.gsync.sql.GSyncStore(db.driver)
            store.resetTriggerSuppress()
            val afterMove = repo.moveSetting(BookLifeConst.TYPE_BOOKSHELF, s3.id, targetIndex = 0)
            assertEquals(listOf("책장3", "책장1", "책장2-수정"), afterMove.map { it.name })
            assertEquals(listOf(-gap, 0L, gap), afterMove.map { it.updatedTime })
            assertEquals(listOf(s3.syncId), store.getPendingChanges().map { it.syncId })

            val f1 = repo.createFolder("폴더1")
            val f2 = repo.createFolder("폴더2")
            assertEquals(listOf(0L, gap), listOf(f1.updatedTime, f2.updatedTime))
            val movedFolders = repo.moveSetting(BookLifeConst.TYPE_FOLDER, f2.id, targetIndex = 0)
            assertEquals(listOf("폴더2", "폴더1"), movedFolders.map { it.name })
            assertEquals(listOf(-gap, 0L), movedFolders.map { it.updatedTime })
        }
    }

    @Test
    fun `post tags normalize like TagHelper and save for book, writing, and diary`() {
        assertEquals("", BookLifeConst.normalizePostTagDbValue("   "))
        assertEquals("", BookLifeConst.normalizePostTagDbValue("# ## "))
        assertEquals(" 에세이 독서 ", BookLifeConst.normalizePostTagDbValue("#에세이  독서 에세이 #독서"))

        val dir = tempFolder.newFolder("post_tags")
        BookLifeDatabase.open(dir).use { db ->
            val repo = BookLifeRepository(db)

            val book = repo.createBook(title = "테스트 책")
            repo.updateBookTitleAndText(book.id, "메모 제목", "메모 본문", tag = "#소설  명작 소설")
            val savedBook = repo.getPostById(book.id)!!
            assertEquals(" 소설 명작 ", savedBook.tag)

            val beforeNoopTime = savedBook.updatedTime
            repo.updateBookTitleAndText(book.id, "메모 제목", "메모 본문", tag = "소설 명작")
            assertEquals(beforeNoopTime, repo.getPostById(book.id)!!.updatedTime)

            val writing = repo.createWriting(title = "글 제목", text = "글 본문")
            repo.updateWritingContent(writing.id, "글 제목", "글 본문", tag = "#일상 #회고")
            assertEquals(" 일상 회고 ", repo.getPostById(writing.id)!!.tag)

            // tag 파라미터 생략 시 기존 태그 유지
            repo.updateWritingContent(writing.id, "글 제목 수정", "글 본문")
            assertEquals(" 일상 회고 ", repo.getPostById(writing.id)!!.tag)

            val diary = repo.createDiary(title = "일기 제목", text = "일기 본문")
            repo.updateDiaryContent(diary.id, "일기 제목", "일기 본문", tag = "감사 기록")
            assertEquals(" 감사 기록 ", repo.getPostById(diary.id)!!.tag)

            // 빈 태그 저장 시 ""로 초기화
            repo.updateDiaryContent(diary.id, "일기 제목", "일기 본문", tag = "  ")
            assertEquals("", repo.getPostById(diary.id)!!.tag)
        }
    }

    @Test
    fun `html export embeds book metadata, cover, markdown custom styles, and base64 images`() {
        val dataDir = tempFolder.newFolder("html_export_data")
        val exportFile = File(tempFolder.newFolder("html_export_out"), "book.html")
        val fakeAvif = byteArrayOf(0, 0, 0, 0x1C, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'a'.code.toByte(), 'v'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 1, 2, 3)
        val fakePng = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 1)

        BookLifeDatabase.open(dataDir).use { db ->
            val repo = BookLifeRepository(db)
            val book = repo.createBook(
                title = "내보내기 테스트",
                author = "김작가",
                publisher = "테스트출판사",
                isbn = "9781234567890",
                totalPages = 320,
            )
            val info = book.parsedBookInfo()!!.let {
                it.copy(
                    bookItem = it.bookItem!!.copy(description = "<b>핵심</b> 설명입니다."),
                    upToPage = 120,
                )
            }
            repo.updateBookMeta(
                postId = book.id,
                title = book.title,
                rating = 9,
                favorite = false,
                readState = BookLifeConst.READ_STATE_READING,
                bookshelfTokens = emptyList(),
                bookInfo = info,
            )
            repo.updateBookTitleAndText(book.id, book.title, "메모 **강조** --s성공--", tag = "소설 추천")

            val postDir = File(db.imagesRootDir, book.postDir).apply { mkdirs() }
            File(postDir, "book_cover").writeBytes(fakeAvif)
            File(postDir, "inline.avif").writeBytes(fakeAvif)
            File(postDir, "attached.png").writeBytes(fakePng)

            val note = repo.createBookNote(
                post = repo.getPostById(book.id)!!,
                text = "## 요약\n**굵게** --s성공-- ==하이라이트==\n![예시](./inline.avif)",
                page = 42,
                filename = "attached.png",
            )
            val refreshed = repo.getPostById(book.id)!!

            com.mdiwebma.booklife.data.BookLifeExportUtils.exportBookNotesHtml(
                book = refreshed,
                comments = listOf(note),
                outputFile = exportFile,
                imagesRootDir = db.imagesRootDir,
                categoryName = "에세이",
                bookshelfNames = listOf("인생책"),
            )
        }

        val html = exportFile.readText(Charsets.UTF_8)
        assertTrue(html.contains("data:image/avif;base64,"))
        assertTrue(html.contains("data:image/png;base64,"))
        assertTrue(html.contains("BookLife Reading Notes"))
        assertTrue(html.contains("<span class='meta-label'>Tag</span>"))
        assertTrue(html.contains("<h2>Book Memo</h2>"))
        assertTrue(html.contains("<h2>Book Notes (1)</h2>"))
        assertTrue(html.contains("9781234567890"))
        assertTrue(html.contains("핵심 설명입니다."))
        assertTrue(html.contains("120 / 320p"))
        assertTrue(html.contains("에세이"))
        assertTrue(html.contains("인생책"))
        assertTrue(html.contains("#소설 #추천"))
        assertTrue(html.contains("<h2 class=\"md-h2\">요약</h2>"))
        assertTrue(html.contains("<strong>굵게</strong>"))
        assertTrue(html.contains("color:#2e7d32;background-color:#e8f5e9;font-weight:bold"))
        assertTrue(html.contains("<mark class=\"md-highlight\">하이라이트</mark>"))
        assertTrue(html.contains("class='note-image'"))
        // 텍스트가 첨부 이미지보다 먼저 나오는지 검증
        assertTrue(html.indexOf("요약") < html.indexOf("class='note-image'"))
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
