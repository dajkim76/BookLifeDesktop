package com.mdiwebma.booklife.data

import com.mdiwebma.gsync.FractionalIndex
import com.mdiwebma.gsync.SyncIdGenerator
import com.mdiwebma.gsync.sql.GSyncRow
import com.mdiwebma.gsync.sql.GSyncStore
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * BookLife Desktop 로컬 SQLite(v5) CRUD 및 FTS5 검색 저장소.
 */
class BookLifeRepository(
    val db: BookLifeDatabase,
) {
    private val driver: DesktopSqliteDriver get() = db.driver
    val imagesRootDir: File get() = db.imagesRootDir

    fun getPendingSyncChangeCount(): Int = GSyncStore(driver).getPendingChangeCount()

    // ==================== Bookshelves & Folders ====================

    fun listBookshelves(): List<SettingRecord> = listSettingsByType(BookLifeConst.TYPE_BOOKSHELF)

    fun listFolders(): List<SettingRecord> = listSettingsByType(BookLifeConst.TYPE_FOLDER)

    fun listSettingsByType(type: Int): List<SettingRecord> = driver.query(
        """
        SELECT id, sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
        FROM main_settings
        WHERE type = ?
        ORDER BY favorite DESC, updated_time ASC, id ASC
        """.trimIndent(),
        arrayOf(type),
        ::mapSetting,
    )

    fun listSettingsByOrder(type: Int): List<SettingRecord> = driver.query(
        """
        SELECT id, sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
        FROM main_settings
        WHERE type = ?
        ORDER BY updated_time ASC, created_time ASC, sync_id ASC
        """.trimIndent(),
        arrayOf(type),
        ::mapSetting,
    )

    fun createBookshelf(name: String): SettingRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val token = BookLifeConst.BOOKSHELF_PREFIX + SyncIdGenerator.newId(now)
        val order = FractionalIndex.nextOrder(listSettingsByOrder(BookLifeConst.TYPE_BOOKSHELF).map { it.updatedTime })
        val id = driver.insertAndReturnId(
            """
            INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
            VALUES (?, ?, ?, ?, ?, NULL, ?, NULL, 0)
            """.trimIndent(),
            arrayOf(syncId, now, order, BookLifeConst.TYPE_BOOKSHELF, name.trim(), token),
        )
        return SettingRecord(id, syncId, now, order, BookLifeConst.TYPE_BOOKSHELF, name.trim(), null, token, null, 0L)
    }

    fun createFolder(name: String): SettingRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val token = BookLifeConst.FOLDER_PREFIX + SyncIdGenerator.newId(now)
        val order = FractionalIndex.nextOrder(listSettingsByOrder(BookLifeConst.TYPE_FOLDER).map { it.updatedTime })
        val id = driver.insertAndReturnId(
            """
            INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
            VALUES (?, ?, ?, ?, ?, NULL, ?, NULL, 0)
            """.trimIndent(),
            arrayOf(syncId, now, order, BookLifeConst.TYPE_FOLDER, name.trim(), token),
        )
        return SettingRecord(id, syncId, now, order, BookLifeConst.TYPE_FOLDER, name.trim(), null, token, null, 0L)
    }

    /**
     * 책장/폴더의 `updated_time` 순서를 [targetIndex] 위치로 이동한다 (즐겨찾기 여부와 무관한 단일 순서 공간).
     * 평소에는 이동한 단일 레코드의 `updated_time`만 갱신하고, 간격 고갈 시에만 전체를 재할당한다.
     */
    fun moveSetting(type: Int, settingId: Long, targetIndex: Int): List<SettingRecord> {
        val current = listSettingsByOrder(type)
        val fromIndex = current.indexOfFirst { it.id == settingId }
        if (fromIndex < 0 || current.size <= 1) return current
        val clampedTo = targetIndex.coerceIn(0, current.lastIndex)
        val reordered = current.toMutableList()
        val moved = reordered.removeAt(fromIndex)
        reordered.add(clampedTo, moved)

        when (val plan = FractionalIndex.planMove(reordered.map { it.updatedTime }, movedIndex = clampedTo)) {
            FractionalIndex.MovePlan.NoOp -> return current
            is FractionalIndex.MovePlan.UpdateSingle -> {
                driver.exec(
                    "UPDATE main_settings SET updated_time = ? WHERE id = ? AND type = ?",
                    arrayOf(plan.newOrder, moved.id, type),
                )
            }
            is FractionalIndex.MovePlan.RebalanceAll -> {
                driver.inTransaction {
                    reordered.forEachIndexed { index, record ->
                        driver.exec(
                            "UPDATE main_settings SET updated_time = ? WHERE id = ? AND type = ?",
                            arrayOf(plan.newOrders[index], record.id, type),
                        )
                    }
                }
            }
        }
        return listSettingsByOrder(type)
    }

    fun renameSetting(id: Long, newName: String) {
        driver.exec(
            "UPDATE main_settings SET name = ? WHERE id = ?",
            arrayOf(newName.trim(), id),
        )
    }

    fun toggleSettingFavorite(id: Long, favorite: Boolean) {
        driver.exec(
            "UPDATE main_settings SET favorite = ? WHERE id = ?",
            arrayOf(if (favorite) System.currentTimeMillis() else 0L, id),
        )
    }

    fun deleteSetting(id: Long) {
        driver.exec("DELETE FROM main_settings WHERE id = ?", arrayOf(id))
    }

    data class BookCountsSummary(
        val totalCount: Int = 0,
        val favoriteCount: Int = 0,
        val readStateCounts: Map<String, Int> = emptyMap(),
        val noReadStateCount: Int = 0,
        val bookshelfCounts: Map<String, Int> = emptyMap(),
        val categoryCounts: Map<String, Int> = emptyMap(),
        val noCategoryCount: Int = 0,
    )

    fun getBookCountsSummary(): BookCountsSummary {
        val rows = driver.query(
            "SELECT app_tag, info, favorite FROM post WHERE type = ?",
            arrayOf(BookLifeConst.TYPE_BOOK),
        ) { cursor ->
            Triple(
                cursor.getString(0),
                cursor.getStringOrNull(1),
                cursor.getLong(2) != 0L,
            )
        }
        var favoriteCount = 0
        var noReadStateCount = 0
        var noCategoryCount = 0
        val readStateCounts = mutableMapOf<String, Int>()
        val bookshelfCounts = mutableMapOf<String, Int>()
        val categoryCounts = mutableMapOf<String, Int>()

        for ((appTag, infoRaw, isFav) in rows) {
            if (isFav) favoriteCount++
            val tokens = appTag.split(' ').filter { it.isNotBlank() }
            val readState = BookLifeConst.ALL_READ_STATES.firstOrNull { it in tokens }
            if (readState != null) {
                readStateCounts[readState] = (readStateCounts[readState] ?: 0) + 1
            } else {
                noReadStateCount++
            }
            tokens.filter { it.startsWith(BookLifeConst.BOOKSHELF_PREFIX) }.distinct().forEach { token ->
                bookshelfCounts[token] = (bookshelfCounts[token] ?: 0) + 1
            }
            val category = infoRaw?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { bookLifeJson.decodeFromString<BookInfoData>(raw).category }.getOrNull()
            }?.takeIf { it.isNotBlank() }
            if (category != null) {
                categoryCounts[category] = (categoryCounts[category] ?: 0) + 1
            } else {
                noCategoryCount++
            }
        }
        return BookCountsSummary(
            totalCount = rows.size,
            favoriteCount = favoriteCount,
            readStateCounts = readStateCounts,
            noReadStateCount = noReadStateCount,
            bookshelfCounts = bookshelfCounts,
            categoryCounts = categoryCounts,
            noCategoryCount = noCategoryCount,
        )
    }

    data class WritingCountsSummary(
        val totalCount: Int = 0,
        val folderCounts: Map<String, Int> = emptyMap(),
    )

    fun getWritingCountsSummary(): WritingCountsSummary {
        val rows = driver.query(
            "SELECT app_tag FROM post WHERE type = ?",
            arrayOf(BookLifeConst.TYPE_WRITING),
        ) { row -> row.getString(0) }
        val folderCounts = mutableMapOf<String, Int>()
        for (appTag in rows) {
            appTag.split(' ')
                .asSequence()
                .filter { it.startsWith(BookLifeConst.FOLDER_PREFIX) }
                .distinct()
                .forEach { token ->
                    folderCounts[token] = (folderCounts[token] ?: 0) + 1
                }
        }
        return WritingCountsSummary(
            totalCount = rows.size,
            folderCounts = folderCounts,
        )
    }

    // ==================== Books ====================

    fun listBooks(
        filterToken: String? = null,
        categoryToken: String? = null,
        favoriteOnly: Boolean = false,
        searchQuery: String = "",
        orderBy: String? = null,
        limit: Int? = null,
        offset: Int = 0,
    ): List<PostRecord> {
        val effectiveOrderBy = orderBy ?: "$EFFECTIVE_UPDATED_EXPR DESC, post.id DESC"
        val trimmedQuery = searchQuery.trim()
        if (trimmedQuery.isNotEmpty()) {
            return searchBooks(trimmedQuery, filterToken, categoryToken, favoriteOnly, effectiveOrderBy, limit, offset)
        }
        val where = mutableListOf("post.type = ?")
        val args = mutableListOf<Any?>(BookLifeConst.TYPE_BOOK)
        if (favoriteOnly) {
            where.add("post.favorite != 0")
        }
        if (filterToken == BookLifeConst.READ_STATE_NONE) {
            BookLifeConst.ALL_READ_STATES.forEach { rs ->
                where.add("(' ' || post.app_tag || ' ') NOT LIKE ?")
                args.add("% $rs %")
            }
        } else if (!filterToken.isNullOrBlank()) {
            where.add("(' ' || post.app_tag || ' ') LIKE ?")
            args.add("% $filterToken %")
        }
        if (categoryToken == BookLifeConst.CATEGORY_NONE) {
            where.add("(post.info IS NULL OR NOT json_valid(post.info) OR COALESCE(json_extract(post.info, '$.category'), '') = '')")
        } else if (!categoryToken.isNullOrBlank()) {
            where.add("post.info IS NOT NULL AND json_valid(post.info) AND json_extract(post.info, '$.category') = ?")
            args.add(categoryToken)
        }
        val limitClause = if (limit != null) {
            args.add(limit)
            args.add(offset.coerceAtLeast(0))
            "LIMIT ? OFFSET ?"
        } else {
            ""
        }
        return driver.query(
            """
            SELECT $POST_COLUMNS_WITH_ACTIVITY
            FROM post
            $COMMENT_MAX_TIME_JOIN
            WHERE ${where.joinToString(" AND ")}
            ORDER BY $effectiveOrderBy
            $limitClause
            """.trimIndent(),
            args.toTypedArray(),
            ::mapPostWithActivity,
        )
    }

    private fun searchBooks(
        query: String,
        filterToken: String?,
        categoryToken: String?,
        favoriteOnly: Boolean,
        orderBy: String,
        limit: Int? = null,
        offset: Int = 0,
    ): List<PostRecord> {
        val candidates = searchPostsByLike(
            type = BookLifeConst.TYPE_BOOK,
            query = query,
            includeComments = true,
            orderBy = orderBy,
        )
        val filtered = candidates.filter { post ->
            val matchesFilter = when {
                filterToken.isNullOrBlank() -> true
                filterToken == BookLifeConst.READ_STATE_NONE -> post.readStateOrNull() == null
                else -> filterToken in post.appTag.split(' ')
            }
            val matchesCategory = when {
                categoryToken.isNullOrBlank() -> true
                categoryToken == BookLifeConst.CATEGORY_NONE -> post.parsedBookInfo()?.category.isNullOrBlank()
                else -> post.parsedBookInfo()?.category == categoryToken
            }
            (!favoriteOnly || post.favorite) && matchesFilter && matchesCategory
        }
        return if (limit != null) {
            filtered.drop(offset.coerceAtLeast(0)).take(limit)
        } else {
            filtered
        }
    }

    fun createBookFromItem(
        bookItem: BookItemData,
        totalPages: Int = 0,
        readState: String = BookLifeConst.READ_STATE_READING,
        bookshelfToken: String? = null,
    ): PostRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val cleanTitle = bookItem.title.trim()
        val info = bookLifeJson.encodeToString(
            BookInfoData.serializer(),
            BookInfoData(
                bookItem = bookItem.copy(title = cleanTitle),
                page = totalPages.coerceAtLeast(0),
            ),
        )
        val tokens = buildList {
            if (readState.isNotBlank() && readState != BookLifeConst.READ_STATE_NONE) add(readState)
            if (!bookshelfToken.isNullOrBlank()) add(bookshelfToken)
            val cleanIsbn = bookItem.isbn.replace("-", "").trim()
            if (cleanIsbn.isNotBlank()) {
                cleanIsbn.split(' ').filter { it.isNotBlank() }.forEach { add(it) }
            }
        }
        val appTag = tokens.distinct().joinToString(" ")
        val calendarTime = if (readState == BookLifeConst.READ_STATE_DONE) now else 0L
        val id = driver.insertAndReturnId(
            """
            INSERT INTO post
            (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time)
            VALUES (?, ?, ?, ?, ?, '', ?, '', ?, 0, 0, ?)
            """.trimIndent(),
            arrayOf(syncId, now, now, BookLifeConst.TYPE_BOOK, cleanTitle, info, appTag, calendarTime),
        )
        return getPostById(id)!!
    }

    fun createBook(
        title: String,
        author: String = "",
        publisher: String = "",
        isbn: String = "",
        totalPages: Int = 0,
        readState: String = BookLifeConst.READ_STATE_READING,
        bookshelfToken: String? = null,
    ): PostRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val info = bookLifeJson.encodeToString(
            BookInfoData.serializer(),
            BookInfoData(
                bookItem = BookItemData(
                    title = title.trim(),
                    author = author.trim(),
                    publisher = publisher.trim(),
                    isbn = isbn.trim(),
                ),
                page = totalPages.coerceAtLeast(0),
            ),
        )
        val tokens = buildList {
            if (readState.isNotBlank() && readState != BookLifeConst.READ_STATE_NONE) add(readState)
            if (!bookshelfToken.isNullOrBlank()) add(bookshelfToken)
        }
        val appTag = tokens.joinToString(" ")
        val calendarTime = if (readState == BookLifeConst.READ_STATE_DONE) now else 0L
        val id = driver.insertAndReturnId(
            """
            INSERT INTO post
            (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time)
            VALUES (?, ?, ?, ?, ?, '', ?, '', ?, 0, 0, ?)
            """.trimIndent(),
            arrayOf(syncId, now, now, BookLifeConst.TYPE_BOOK, title.trim(), info, appTag, calendarTime),
        )
        return getPostById(id)!!
    }

    fun updateBookMeta(
        postId: Long,
        title: String,
        rating: Int,
        favorite: Boolean,
        readState: String,
        bookshelfTokens: List<String>,
        bookInfo: BookInfoData,
        calendarTimeOverride: Long? = null,
    ) {
        val now = System.currentTimeMillis()
        val existing = getPostById(postId) ?: return
        val otherTokens = existing.appTag.split(' ')
            .filter {
                it.isNotBlank() &&
                    it !in BookLifeConst.ALL_READ_STATES &&
                    it != BookLifeConst.READ_STATE_NONE &&
                    !it.startsWith(BookLifeConst.BOOKSHELF_PREFIX)
            }
        val stateTokens = if (readState.isNotBlank() && readState != BookLifeConst.READ_STATE_NONE) listOf(readState) else emptyList()
        val newAppTag = (stateTokens + bookshelfTokens + otherTokens).distinct().joinToString(" ")
        val calendarTime = when {
            calendarTimeOverride != null -> calendarTimeOverride
            readState == BookLifeConst.READ_STATE_DONE && existing.calendarTime == 0L -> now
            else -> existing.calendarTime
        }
        val infoJson = bookLifeJson.encodeToString(BookInfoData.serializer(), bookInfo)
        driver.exec(
            """
            UPDATE post
            SET title = ?, rating = ?, favorite = ?, app_tag = ?, info = ?, calendar_time = ?, updated_time = ?
            WHERE id = ?
            """.trimIndent(),
            arrayOf(title.trim(), rating.coerceIn(0, 10), if (favorite) 1 else 0, newAppTag, infoJson, calendarTime, now, postId),
        )
    }

    fun updateBookTitleAndText(postId: Long, title: String, text: String, tag: String? = null) {
        updatePostTitleAndTextIfChanged(postId, title, text, tag)
    }

    private fun updatePostTitleAndTextIfChanged(postId: Long, title: String, text: String, tag: String? = null) {
        val existing = getPostById(postId) ?: return
        val newTag = if (tag != null) BookLifeConst.normalizePostTagDbValue(tag) else existing.tag
        if (existing.title == title && existing.text == text && existing.tag == newTag) return
        driver.exec(
            "UPDATE post SET title = ?, text = ?, tag = ?, updated_time = ? WHERE id = ?",
            arrayOf(title, text, newTag, System.currentTimeMillis(), postId),
        )
    }

    // ==================== Writings ====================

    fun listWritings(
        folderToken: String? = null,
        searchQuery: String = "",
        orderBy: String? = null,
        limit: Int? = null,
        offset: Int = 0,
    ): List<PostRecord> {
        val effectiveOrderBy = orderBy ?: "$EFFECTIVE_UPDATED_EXPR DESC, post.id DESC"
        val trimmedQuery = searchQuery.trim()
        if (trimmedQuery.isNotEmpty()) {
            val candidates = searchPostsByLike(
                type = BookLifeConst.TYPE_WRITING,
                query = trimmedQuery,
                includeComments = true,
                orderBy = effectiveOrderBy,
            )
            val filtered = candidates.filter { post ->
                folderToken.isNullOrBlank() || folderToken in post.appTag.split(' ')
            }
            return if (limit != null) {
                filtered.drop(offset.coerceAtLeast(0)).take(limit)
            } else {
                filtered
            }
        }
        val where = mutableListOf("post.type = ?")
        val args = mutableListOf<Any?>(BookLifeConst.TYPE_WRITING)
        if (!folderToken.isNullOrBlank()) {
            where.add("(' ' || post.app_tag || ' ') LIKE ?")
            args.add("% $folderToken %")
        }
        val limitClause = if (limit != null) {
            args.add(limit)
            args.add(offset.coerceAtLeast(0))
            "LIMIT ? OFFSET ?"
        } else {
            ""
        }
        return driver.query(
            """
            SELECT $POST_COLUMNS_WITH_ACTIVITY
            FROM post
            $COMMENT_MAX_TIME_JOIN
            WHERE ${where.joinToString(" AND ")}
            ORDER BY $effectiveOrderBy
            $limitClause
            """.trimIndent(),
            args.toTypedArray(),
            ::mapPostWithActivity,
        )
    }

    fun createWriting(title: String = "", text: String = "", folderToken: String? = null): PostRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val appTag = folderToken?.trim().orEmpty()
        val id = driver.insertAndReturnId(
            """
            INSERT INTO post
            (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time)
            VALUES (?, ?, ?, ?, ?, ?, NULL, '', ?, 0, 0, 0)
            """.trimIndent(),
            arrayOf(syncId, now, now, BookLifeConst.TYPE_WRITING, title, text, appTag),
        )
        return getPostById(id)!!
    }

    fun updateWritingContent(postId: Long, title: String, text: String, tag: String? = null) {
        updatePostTitleAndTextIfChanged(postId, title, text, tag)
    }

    fun moveWritingToFolder(postId: Long, folderToken: String?) {
        updateWritingFolders(postId, listOfNotNull(folderToken?.takeIf { it.isNotBlank() }))
    }

    fun updateWritingFolders(postId: Long, folderTokens: List<String>) {
        val existing = getPostById(postId) ?: return
        val nonFolderTokens = existing.appTag.split(' ')
            .filter { it.isNotBlank() && !it.startsWith(BookLifeConst.FOLDER_PREFIX) }
        val cleanFolderTokens = folderTokens
            .filter { it.isNotBlank() && it.startsWith(BookLifeConst.FOLDER_PREFIX) }
            .distinct()
        val newAppTag = (nonFolderTokens + cleanFolderTokens).joinToString(" ")
        driver.exec(
            "UPDATE post SET app_tag = ?, updated_time = ? WHERE id = ?",
            arrayOf(newAppTag, System.currentTimeMillis(), postId),
        )
    }

    // ==================== Common Post & Backlinks ====================

    fun getPostById(id: Long): PostRecord? = driver.query(
        "SELECT $POST_COLUMNS FROM post WHERE id = ?",
        arrayOf(id),
        ::mapPost,
    ).firstOrNull()

    fun getPostBySyncId(syncId: String): PostRecord? = driver.query(
        "SELECT $POST_COLUMNS FROM post WHERE sync_id = ?",
        arrayOf(syncId),
        ::mapPost,
    ).firstOrNull()

    fun deletePost(postId: Long) {
        val existing = getPostById(postId) ?: return
        driver.inTransaction {
            driver.exec("DELETE FROM comment WHERE post_id = ?", arrayOf(postId))
            driver.exec("DELETE FROM post WHERE id = ?", arrayOf(postId))
        }
        val dir = File(imagesRootDir, existing.postDir)
        if (dir.exists()) {
            runCatching { dir.deleteRecursively() }
        }
    }

    fun listLinkedWritingsForBook(bookSyncId: String): List<PostRecord> {
        if (bookSyncId.isBlank()) return emptyList()
        return driver.query(
            """
            SELECT $POST_COLUMNS FROM post
            WHERE type = ? AND text LIKE ?
            ORDER BY updated_time DESC
            """.trimIndent(),
            arrayOf(BookLifeConst.TYPE_WRITING, "%book:$bookSyncId%"),
            ::mapPost,
        )
    }

    fun countPostsByType(type: Int): Int = driver.query(
        "SELECT COUNT(*) FROM post WHERE type = ?",
        arrayOf(type),
    ) { it.getInt(0) }.firstOrNull() ?: 0

    // ==================== Comments (Book Notes) ====================

    fun listCommentsForPost(postId: Long): List<CommentRecord> = driver.query(
        """
        SELECT id, sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time
        FROM comment
        WHERE post_id = ?
        ORDER BY created_time DESC, id DESC
        """.trimIndent(),
        arrayOf(postId),
        ::mapComment,
    )

    fun createBookNote(post: PostRecord, text: String, page: Int = 0, filename: String? = null): CommentRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val infoJson = if (page > 0 || !filename.isNullOrBlank()) {
            bookLifeJson.encodeToString(BookNoteInfoData.serializer(), BookNoteInfoData(page = page, filename = filename))
        } else {
            null
        }
        val id = driver.insertAndReturnId(
            """
            INSERT INTO comment
            (sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)
            """.trimIndent(),
            arrayOf(syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_BOOK_NOTE, text, infoJson),
        )
        return CommentRecord(id, syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_BOOK_NOTE, text, infoJson, 0L)
    }

    fun updateBookNote(commentId: Long, text: String, page: Int, filename: String? = null) {
        val now = System.currentTimeMillis()
        val infoJson = if (page > 0 || !filename.isNullOrBlank()) {
            bookLifeJson.encodeToString(BookNoteInfoData.serializer(), BookNoteInfoData(page = page, filename = filename))
        } else {
            null
        }
        driver.exec(
            "UPDATE comment SET text = ?, info = ?, updated_time = ? WHERE id = ?",
            arrayOf(text, infoJson, now, commentId),
        )
    }

    fun toggleCommentFavorite(commentId: Long, favorite: Boolean) {
        val now = System.currentTimeMillis()
        driver.exec(
            "UPDATE comment SET favorite_time = ?, updated_time = ? WHERE id = ?",
            arrayOf(if (favorite) now else 0L, now, commentId),
        )
    }

    fun deleteComment(commentId: Long) {
        driver.exec("DELETE FROM comment WHERE id = ?", arrayOf(commentId))
    }

    // ==================== Diaries & Routines ====================

    fun listDiaries(
        searchQuery: String = "",
        favoriteOnly: Boolean = false,
        limit: Int? = null,
        offset: Int = 0,
    ): List<PostRecord> {
        val trimmed = searchQuery.trim()
        if (trimmed.isNotEmpty()) {
            val extraWhere = if (favoriteOnly) " AND post.favorite != 0" else ""
            return searchPostsByLike(
                type = BookLifeConst.TYPE_DIARY,
                query = trimmed,
                includeComments = true,
                orderBy = "post.calendar_time DESC, post.id DESC",
                extraWhere = extraWhere,
                limit = limit,
                offset = offset,
            )
        }
        val where = mutableListOf("type = ?")
        val args = mutableListOf<Any?>(BookLifeConst.TYPE_DIARY)
        if (favoriteOnly) {
            where.add("favorite != 0")
        }
        val limitClause = if (limit != null) {
            args.add(limit)
            args.add(offset.coerceAtLeast(0))
            "LIMIT ? OFFSET ?"
        } else {
            ""
        }
        return driver.query(
            """
            SELECT $POST_COLUMNS FROM post
            WHERE ${where.joinToString(" AND ")}
            ORDER BY calendar_time DESC, id DESC
            $limitClause
            """.trimIndent(),
            args.toTypedArray(),
            ::mapPost,
        )
    }

    fun countDiaries(
        searchQuery: String = "",
        favoriteOnly: Boolean = false,
    ): Int {
        val trimmed = searchQuery.trim()
        if (trimmed.isNotEmpty()) {
            val escaped = trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
            val pattern = "%$escaped%"
            val favClause = if (favoriteOnly) " AND post.favorite != 0" else ""
            return driver.query(
                """
                SELECT COUNT(*) FROM post
                WHERE post.type = ?$favClause AND (
                    post.title LIKE ? ESCAPE '\' OR
                    post.text LIKE ? ESCAPE '\' OR
                    post.tag LIKE ? ESCAPE '\' OR
                    post.info LIKE ? ESCAPE '\' OR
                    post.id IN (SELECT post_id FROM comment WHERE text LIKE ? ESCAPE '\')
                )
                """.trimIndent(),
                arrayOf(BookLifeConst.TYPE_DIARY, pattern, pattern, pattern, pattern, pattern),
            ) { it.getInt(0) }.firstOrNull() ?: 0
        }
        val favClause = if (favoriteOnly) " AND favorite != 0" else ""
        return driver.query(
            "SELECT COUNT(*) FROM post WHERE type = ?$favClause",
            arrayOf(BookLifeConst.TYPE_DIARY),
        ) { it.getInt(0) }.firstOrNull() ?: 0
    }

    fun listDiariesInRange(fromMs: Long, toMs: Long): List<PostRecord> = driver.query(
        """
        SELECT $POST_COLUMNS FROM post
        WHERE type = ? AND calendar_time BETWEEN ? AND ?
        ORDER BY calendar_time DESC, id DESC
        """.trimIndent(),
        arrayOf(BookLifeConst.TYPE_DIARY, fromMs, toMs),
        ::mapPost,
    )

    fun listFiveYearDiaries(baseDate: LocalDate = LocalDate.now()): List<Pair<LocalDate, PostRecord?>> {
        val zone = ZoneId.systemDefault()
        val targetDates = (0L..4L).map { baseDate.minusYears(it) }
        val fromMs = targetDates.last().atStartOfDay(zone).toInstant().toEpochMilli()
        val toMs = targetDates.first().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        val diaryMap = buildMap {
            for (post in listDiariesInRange(fromMs, toMs)) {
                val ts = if (post.calendarTime > 0L) post.calendarTime else post.createdTime
                val date = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
                putIfAbsent(date, post)
            }
        }
        return targetDates.map { date -> date to diaryMap[date] }
    }

    fun createDiary(
        date: LocalDate = LocalDate.now(),
        title: String = "",
        text: String = "",
    ): PostRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val calTime = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 12L * 3600_000L
        val templateJson = getDiaryTemplate()?.let { template ->
            bookLifeJson.encodeToString(
                DiaryInfoData.serializer(),
                DiaryInfoData(
                    itemList = template.itemList?.map { it.copy(value = "") },
                    checkList = template.checkList?.map { it.copy(done = false) },
                ),
            )
        }
        val id = driver.insertAndReturnId(
            """
            INSERT INTO post
            (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time)
            VALUES (?, ?, ?, ?, ?, ?, ?, '', '', 0, 0, ?)
            """.trimIndent(),
            arrayOf(syncId, now, now, BookLifeConst.TYPE_DIARY, title, text, templateJson, calTime),
        )
        return getPostById(id)!!
    }

    fun getDiaryTemplate(): DiaryInfoData? {
        val raw = driver.query(
            "SELECT value FROM main_settings WHERE sync_id = ? LIMIT 1",
            arrayOf(DIARY_SETTINGS_SYNC_ID),
        ) { it.getString(0) }.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { bookLifeJson.decodeFromString(DiaryInfoData.serializer(), raw) }.getOrNull()
    }

    fun saveDiaryTemplate(template: DiaryInfoData) {
        val normalized = DiaryInfoData(
            itemList = template.itemList?.map { it.copy(value = "") },
            checkList = template.checkList?.map { it.copy(done = false) },
        )
        val json = bookLifeJson.encodeToString(DiaryInfoData.serializer(), normalized)
        val now = System.currentTimeMillis()
        driver.inTransaction {
            val existingId = driver.query(
                "SELECT id FROM main_settings WHERE sync_id = ? LIMIT 1",
                arrayOf(DIARY_SETTINGS_SYNC_ID),
            ) { it.getLong(0) }.firstOrNull()
            if (existingId != null) {
                driver.exec(
                    "UPDATE main_settings SET value = ?, updated_time = 0 WHERE id = ?",
                    arrayOf(json, existingId),
                )
            } else {
                driver.exec(
                    """
                    INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
                    VALUES (?, ?, 0, ?, '', NULL, ?, NULL, 0)
                    """.trimIndent(),
                    arrayOf(DIARY_SETTINGS_SYNC_ID, now, BookLifeConst.TYPE_PLAN, json),
                )
            }
        }
    }

    fun updateDiaryContent(postId: Long, title: String, text: String, tag: String? = null) {
        updatePostTitleAndTextIfChanged(postId, title, text, tag)
    }

    fun updateDiaryInfo(postId: Long, diaryInfo: DiaryInfoData) {
        val json = bookLifeJson.encodeToString(DiaryInfoData.serializer(), diaryInfo)
        driver.exec(
            "UPDATE post SET info = ?, updated_time = ? WHERE id = ?",
            arrayOf(json, System.currentTimeMillis(), postId),
        )
    }

    fun togglePostFavorite(postId: Long, favorite: Boolean) {
        driver.exec(
            "UPDATE post SET favorite = ?, updated_time = ? WHERE id = ?",
            arrayOf(if (favorite) 1 else 0, System.currentTimeMillis(), postId),
        )
    }

    fun createDiaryNote(post: PostRecord, text: String, filename: String? = null): CommentRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val infoJson = if (!filename.isNullOrBlank()) {
            buildJsonObject { put("filename", filename) }.toString()
        } else {
            null
        }
        val id = driver.insertAndReturnId(
            """
            INSERT INTO comment
            (sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)
            """.trimIndent(),
            arrayOf(syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_DIARY_NOTE, text, infoJson),
        )
        return CommentRecord(id, syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_DIARY_NOTE, text, infoJson, 0L)
    }

    fun createWritingNote(post: PostRecord, text: String, filename: String? = null): CommentRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val infoJson = if (!filename.isNullOrBlank()) {
            buildJsonObject { put("filename", filename) }.toString()
        } else {
            null
        }
        val id = driver.insertAndReturnId(
            """
            INSERT INTO comment
            (sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)
            """.trimIndent(),
            arrayOf(syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_WRITING_NOTE, text, infoJson),
        )
        return CommentRecord(id, syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_WRITING_NOTE, text, infoJson, 0L)
    }

    fun updateCommentText(commentId: Long, text: String) {
        driver.exec(
            "UPDATE comment SET text = ?, updated_time = ? WHERE id = ?",
            arrayOf(text, System.currentTimeMillis(), commentId),
        )
    }

    /**
     * 일기/루틴/글쓰기 노트의 본문과 첨부 이미지 파일명(info.filename)을 함께 갱신한다.
     * 기존 info JSON의 다른 필드(예: RoutineNoteInfo의 setting_id/name/tag/color)는 보존한다.
     */
    fun updateCommentTextAndAttachment(commentId: Long, text: String, filename: String?) {
        val now = System.currentTimeMillis()
        val existingInfo = driver.query(
            "SELECT info FROM comment WHERE id = ?",
            arrayOf(commentId),
        ) { it.getStringOrNull(0) }.firstOrNull()

        val updatedInfo: String? = runCatching {
            val existingObj = existingInfo?.takeIf { it.isNotBlank() }
                ?.let { bookLifeJson.parseToJsonElement(it).jsonObject }
                ?: JsonObject(emptyMap())
            val rebuilt = buildJsonObject {
                for ((k, v) in existingObj) {
                    if (k != "filename") put(k, v)
                }
                if (!filename.isNullOrBlank()) {
                    put("filename", filename)
                }
            }
            if (rebuilt.isEmpty()) null else rebuilt.toString()
        }.getOrElse {
            if (!filename.isNullOrBlank()) buildJsonObject { put("filename", filename) }.toString() else null
        }

        driver.exec(
            "UPDATE comment SET text = ?, info = ?, updated_time = ? WHERE id = ?",
            arrayOf(text, updatedInfo, now, commentId),
        )
    }

    fun listRoutines(): List<SettingRecord> = driver.query(
        """
        SELECT id, sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
        FROM main_settings
        WHERE type = ?
        ORDER BY updated_time ASC, created_time ASC, sync_id ASC
        """.trimIndent(),
        arrayOf(BookLifeConst.TYPE_ROUTINE),
        ::mapSetting,
    )

    fun createRoutine(name: String, tags: String = "", colorInt: Int = 0xFF4A90E2.toInt()): SettingRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val order = FractionalIndex.nextOrder(listRoutines().map { it.updatedTime })
        val id = driver.insertAndReturnId(
            """
            INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
            VALUES (?, ?, ?, ?, ?, NULL, ?, NULL, ?)
            """.trimIndent(),
            arrayOf(syncId, now, order, BookLifeConst.TYPE_ROUTINE, name.trim(), tags.trim(), colorInt.toLong()),
        )
        return SettingRecord(id, syncId, now, order, BookLifeConst.TYPE_ROUTINE, name.trim(), null, tags.trim(), null, colorInt.toLong())
    }

    /**
     * 루틴 순서를 [targetIndex] 위치로 이동한다.
     * 평소에는 이동한 단일 레코드의 `updated_time`만 갱신하고, 인접 간격 고갈(<= 1) 시에만 전체를 재할당한다.
     */
    fun moveRoutine(routineId: Long, targetIndex: Int): List<SettingRecord> {
        val current = listRoutines()
        val fromIndex = current.indexOfFirst { it.id == routineId }
        if (fromIndex < 0 || current.size <= 1) return current
        val clampedTo = targetIndex.coerceIn(0, current.lastIndex)
        val reordered = current.toMutableList()
        val moved = reordered.removeAt(fromIndex)
        reordered.add(clampedTo, moved)

        when (val plan = FractionalIndex.planMove(reordered.map { it.updatedTime }, movedIndex = clampedTo)) {
            FractionalIndex.MovePlan.NoOp -> return reordered
            is FractionalIndex.MovePlan.UpdateSingle -> {
                driver.exec(
                    "UPDATE main_settings SET updated_time = ? WHERE id = ? AND type = ?",
                    arrayOf(plan.newOrder, moved.id, BookLifeConst.TYPE_ROUTINE),
                )
            }
            is FractionalIndex.MovePlan.RebalanceAll -> {
                driver.inTransaction {
                    reordered.forEachIndexed { index, record ->
                        driver.exec(
                            "UPDATE main_settings SET updated_time = ? WHERE id = ? AND type = ?",
                            arrayOf(plan.newOrders[index], record.id, BookLifeConst.TYPE_ROUTINE),
                        )
                    }
                }
            }
        }
        return listRoutines()
    }

    fun updateRoutine(id: Long, name: String, tags: String, colorInt: Int) {
        driver.exec(
            "UPDATE main_settings SET name = ?, value = ?, favorite = ? WHERE id = ? AND type = ?",
            arrayOf(name.trim(), tags.trim(), colorInt.toLong(), id, BookLifeConst.TYPE_ROUTINE),
        )
    }

    fun deleteRoutine(id: Long) {
        driver.exec(
            "DELETE FROM main_settings WHERE id = ? AND type = ?",
            arrayOf(id, BookLifeConst.TYPE_ROUTINE),
        )
    }

    fun createRoutineNote(post: PostRecord, routine: SettingRecord, tag: String = "", noteText: String = ""): CommentRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val infoJson = bookLifeJson.encodeToString(
            RoutineNoteInfoData.serializer(),
            RoutineNoteInfoData(
                setting_id = routine.id,
                name = routine.name,
                tag = tag,
                color = routine.favoriteValue.toInt(),
            ),
        )
        val text = noteText.ifBlank { if (tag.isNotBlank()) "${routine.name} · $tag" else routine.name }
        val id = driver.insertAndReturnId(
            """
            INSERT INTO comment
            (sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)
            """.trimIndent(),
            arrayOf(syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_ROUTINE_NOTE, text, infoJson),
        )
        return CommentRecord(id, syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_ROUTINE_NOTE, text, infoJson, 0L)
    }

    // ==================== Calendar & Read Logs (byDevice CRDT) ====================

    fun listDoneBooksInRange(fromMs: Long, toMs: Long): List<PostRecord> = driver.query(
        """
        SELECT $POST_COLUMNS FROM post
        WHERE type = ? AND (' ' || app_tag || ' ') LIKE ? AND calendar_time BETWEEN ? AND ?
        ORDER BY calendar_time DESC, id DESC
        """.trimIndent(),
        arrayOf(BookLifeConst.TYPE_BOOK, "% ${BookLifeConst.READ_STATE_DONE} %", fromMs, toMs),
        ::mapPost,
    )

    /**
     * 지정 기간 내 독서 노트(comment.type = TYPE_BOOK_NOTE)가 작성된 날짜(created_time)와 책 쌍을 반환한다.
     */
    fun listBookNoteActivitiesInRange(fromMs: Long, toMs: Long): List<Pair<Long, PostRecord>> = driver.query(
        """
        SELECT c.created_time,
               p.id, p.sync_id, p.created_time, p.updated_time, p.type, p.title, p.text, p.info, p.tag, p.app_tag, p.rating, p.favorite, p.calendar_time
        FROM comment c
        JOIN post p ON p.id = c.post_id
        WHERE c.type = ? AND p.type = ? AND c.created_time BETWEEN ? AND ?
        ORDER BY c.created_time DESC, c.id DESC
        """.trimIndent(),
        arrayOf(BookLifeConst.TYPE_BOOK_NOTE, BookLifeConst.TYPE_BOOK, fromMs, toMs),
    ) { row ->
        val noteCreatedAt = row.getLong(0)
        val book = PostRecord(
            id = row.getLong(1),
            syncId = row.getString(2),
            createdTime = row.getLong(3),
            updatedTime = row.getLong(4),
            type = row.getInt(5),
            title = row.getString(6),
            text = row.getString(7),
            info = row.getStringOrNull(8),
            tag = row.getString(9),
            appTag = row.getString(10),
            rating = row.getInt(11),
            favorite = row.getInt(12) != 0,
            calendarTime = row.getLong(13),
        )
        noteCreatedAt to book
    }

    fun getMonthlyReadLog(year: Int, month: Int): Map<Int, DayReadLogSummary> {
        val rawInfo = driver.query(
            "SELECT info FROM main_settings WHERE type = ? AND updated_time = ? AND favorite = ?",
            arrayOf(BookLifeConst.TYPE_READ_LOG, year.toLong(), month.toLong()),
        ) { it.getStringOrNull(0) }.firstOrNull() ?: return emptyMap()

        val root = runCatching { bookLifeJson.parseToJsonElement(rawInfo).jsonObject }.getOrNull() ?: return emptyMap()
        val result = LinkedHashMap<Int, DayReadLogSummary>()
        for ((dayKey, dayEl) in root) {
            val day = dayKey.toIntOrNull() ?: continue
            val dayObj = runCatching { dayEl.jsonObject }.getOrNull() ?: continue
            val totalMins = dayObj["readMinutes"]?.jsonPrimitive?.intOrNull ?: 0
            val booksMap = LinkedHashMap<Long, Int>()
            val booksObj = runCatching { dayObj["books"]?.jsonObject }.getOrNull()
            if (booksObj != null) {
                for ((bKey, bMinsEl) in booksObj) {
                    val bId = bKey.toLongOrNull() ?: continue
                    val mins = bMinsEl.jsonPrimitive.intOrNull ?: 0
                    if (mins > 0) booksMap[bId] = mins
                }
            }
            if (totalMins > 0 || booksMap.isNotEmpty()) {
                result[day] = DayReadLogSummary(day, maxOf(totalMins, booksMap.values.sum()), booksMap)
            }
        }
        return result
    }

    /**
     * 독서 타이머/수동 독서 시간을 TYPE_READ_LOG에 기록한다.
     * Android BookLine과 동일하게 `byDevice.<deviceId>.<bookId>` CRDT G-Counter로 누적한다.
     */
    fun addReadLog(bookId: Long, readMinutes: Int, timestampMs: Long = System.currentTimeMillis()) {
        if (readMinutes <= 0) return
        val localDate = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val year = localDate.year.toLong()
        val month = localDate.monthValue.toLong()
        val day = localDate.dayOfMonth.toString()
        val bookIdStr = bookId.toString()
        val deviceId = GSyncStore(driver).getOrCreateDeviceId()

        driver.inTransaction {
            val existingId = driver.query(
                "SELECT id FROM main_settings WHERE type = ? AND updated_time = ? AND favorite = ?",
                arrayOf(BookLifeConst.TYPE_READ_LOG, year, month),
            ) { it.getLong(0) }.firstOrNull()

            if (existingId != null) {
                driver.exec(
                    """
                    UPDATE main_settings
                    SET info = json_set(
                        COALESCE(info, '{}'),
                        '$.' || ? || '.readMinutes',
                        COALESCE(JSON_EXTRACT(info, '$.' || ? || '.readMinutes'), 0) + ?,
                        '$.' || ? || '.books.' || ?,
                        COALESCE(JSON_EXTRACT(info, '$.' || ? || '.books.' || ?), 0) + ?,
                        '$.' || ? || '.byDevice.' || ? || '.' || ?,
                        COALESCE(JSON_EXTRACT(info, '$.' || ? || '.byDevice.' || ? || '.' || ?), 0) + ?
                    )
                    WHERE id = ?
                    """.trimIndent(),
                    arrayOf(
                        day, day, readMinutes,
                        day, bookIdStr, day, bookIdStr, readMinutes,
                        day, deviceId, bookIdStr, day, deviceId, bookIdStr, readMinutes,
                        existingId,
                    ),
                )
            } else {
                val initialJson = buildJsonObject {
                    putJsonObject(day) {
                        put("readMinutes", readMinutes)
                        putJsonObject("books") { put(bookIdStr, readMinutes) }
                        putJsonObject("byDevice") {
                            putJsonObject(deviceId) { put(bookIdStr, readMinutes) }
                        }
                    }
                }.toString()
                driver.exec(
                    """
                    INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
                    VALUES (?, ?, ?, ?, '', NULL, '', ?, ?)
                    """.trimIndent(),
                    arrayOf(
                        BookLifeConst.readLogSyncId(year, month),
                        timestampMs,
                        year,
                        BookLifeConst.TYPE_READ_LOG,
                        initialJson,
                        month,
                    ),
                )
            }

            // 책의 누적 readMinutes(post.info $.readMinutes)도 함께 증가
            val book = getPostById(bookId)
            if (book != null && book.type == BookLifeConst.TYPE_BOOK) {
                val info = book.parsedBookInfo() ?: BookInfoData()
                val updatedInfo = bookLifeJson.encodeToString(
                    BookInfoData.serializer(),
                    info.copy(readMinutes = info.readMinutes + readMinutes),
                )
                driver.exec(
                    "UPDATE post SET info = ?, updated_time = ? WHERE id = ?",
                    arrayOf(updatedInfo, System.currentTimeMillis(), bookId),
                )
            }
        }
    }

    // ==================== All Book Notes Feed ====================

    fun listAllBookNotes(
        searchQuery: String = "",
        favoriteOnly: Boolean = false,
        oldestFirst: Boolean = false,
        limit: Int = 300,
        offset: Int = 0,
    ): List<BookNoteWithBook> {
        val trimmed = searchQuery.trim()
        val where = mutableListOf("c.type = ?", "p.type = ?")
        val args = mutableListOf<Any?>(BookLifeConst.TYPE_BOOK_NOTE, BookLifeConst.TYPE_BOOK)
        if (favoriteOnly) {
            where.add("c.favorite_time > 0")
        }
        if (trimmed.isNotEmpty()) {
            where.add("(c.text LIKE ? OR p.title LIKE ?)")
            args.add("%$trimmed%")
            args.add("%$trimmed%")
        }
        args.add(limit)
        args.add(offset.coerceAtLeast(0))
        val orderClause = if (oldestFirst) "ORDER BY c.created_time ASC, c.id ASC" else "ORDER BY c.created_time DESC, c.id DESC"
        return driver.query(
            """
            SELECT c.id, c.sync_id, c.post_id, c.post_sync_id, c.created_time, c.updated_time, c.type, c.text, c.info, c.favorite_time,
                   p.id, p.sync_id, p.created_time, p.updated_time, p.type, p.title, p.text, p.info, p.tag, p.app_tag, p.rating, p.favorite, p.calendar_time
            FROM comment c
            JOIN post p ON p.id = c.post_id
            WHERE ${where.joinToString(" AND ")}
            $orderClause
            LIMIT ? OFFSET ?
            """.trimIndent(),
            args.toTypedArray(),
        ) { row ->
            val comment = CommentRecord(
                id = row.getLong(0),
                syncId = row.getString(1),
                postId = row.getLong(2),
                postSyncId = row.getString(3),
                createdTime = row.getLong(4),
                updatedTime = row.getLong(5),
                type = row.getInt(6),
                text = row.getString(7),
                info = row.getStringOrNull(8),
                favoriteTime = row.getLong(9),
            )
            val book = PostRecord(
                id = row.getLong(10),
                syncId = row.getString(11),
                createdTime = row.getLong(12),
                updatedTime = row.getLong(13),
                type = row.getInt(14),
                title = row.getString(15),
                text = row.getString(16),
                info = row.getStringOrNull(17),
                tag = row.getString(18),
                appTag = row.getString(19),
                rating = row.getInt(20),
                favorite = row.getInt(21) != 0,
                calendarTime = row.getLong(22),
            )
            BookNoteWithBook(comment, book)
        }
    }

    // ==================== Media ====================

    /**
     * 외부 이미지 파일을 현재 글의 로컬 postDir에 복사하고 파일명만 반환한다 (노트 info.filename 용).
     */
    fun copyImageToPostDir(postType: Int, postId: Long, sourceFile: File): String {
        val ext = sourceFile.extension.lowercase().ifBlank { "png" }
        val fileName = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext"
        val dir = File(imagesRootDir, BookLifeConst.postDirOf(postType, postId))
        if (!dir.exists()) dir.mkdirs()
        sourceFile.copyTo(File(dir, fileName), overwrite = true)
        return fileName
    }

    /**
     * 외부 이미지 파일을 현재 글의 로컬 postDir에 복사하고 본문에 삽입할 `./파일명` 경로를 반환한다.
     */
    fun savePostImage(postType: Int, postId: Long, sourceFile: File): String {
        return "./${copyImageToPostDir(postType, postId, sourceFile)}"
    }

    fun listPostImages(postType: Int, postId: Long): List<File> {
        val dir = File(imagesRootDir, BookLifeConst.postDirOf(postType, postId))
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && !it.name.startsWith(".") && !it.name.endsWith(".gsync.tmp") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    fun latestPostImage(postType: Int, postId: Long): File? {
        val imageExts = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "avif", "heic", "heif")
        return listPostImages(postType, postId).firstOrNull { file ->
            file.extension.lowercase() in imageExts
        }
    }

    fun listAllPostImages(filterType: Int? = null): List<GalleryImageItem> {
        val posts = if (filterType != null) {
            driver.query("SELECT $POST_COLUMNS FROM post WHERE type = ? ORDER BY updated_time DESC", arrayOf(filterType), ::mapPost)
        } else {
            driver.query("SELECT $POST_COLUMNS FROM post ORDER BY updated_time DESC", emptyArray(), ::mapPost)
        }
        val imageExts = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "avif", "heic", "heif")
        val result = ArrayList<GalleryImageItem>()
        for (post in posts) {
            val files = listPostImages(post.type, post.id)
            for (file in files) {
                val ext = file.extension.lowercase()
                if (file.name == "book_cover" || ext in imageExts) {
                    result.add(GalleryImageItem(file = file, post = post))
                }
            }
        }
        return result.sortedByDescending { it.file.lastModified() }
    }

    // ==================== Categories ====================

    fun listCategories(): List<SettingRecord> = driver.query(
        """
        SELECT id, sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
        FROM main_settings
        WHERE type = ?
        ORDER BY favorite DESC, updated_time ASC, created_time ASC, sync_id ASC
        """.trimIndent(),
        arrayOf(BookLifeConst.TYPE_CATEGORY),
        ::mapSetting,
    )

    /** 관리창 전용: 즐겨찾기 여부와 무관하게 단일 `updated_time` FractionalIndex 순서로 조회한다. */
    fun listCategoriesByOrder(): List<SettingRecord> = driver.query(
        """
        SELECT id, sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
        FROM main_settings
        WHERE type = ?
        ORDER BY updated_time ASC, created_time ASC, sync_id ASC
        """.trimIndent(),
        arrayOf(BookLifeConst.TYPE_CATEGORY),
        ::mapSetting,
    )

    fun createCategory(name: String): SettingRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val token = BookLifeConst.CATEGORY_PREFIX + SyncIdGenerator.newId(now)
        val order = FractionalIndex.nextOrder(listCategoriesByOrder().map { it.updatedTime })
        val id = driver.insertAndReturnId(
            """
            INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
            VALUES (?, ?, ?, ?, ?, NULL, ?, NULL, 0)
            """.trimIndent(),
            arrayOf(syncId, now, order, BookLifeConst.TYPE_CATEGORY, name.trim(), token),
        )
        return SettingRecord(id, syncId, now, order, BookLifeConst.TYPE_CATEGORY, name.trim(), null, token, null, 0L)
    }

    /**
     * 분류의 `updated_time` 순서를 [targetIndex] 위치로 이동한다 (즐겨찾기 여부와 무관한 단일 순서 공간).
     * 평소에는 이동한 단일 레코드의 `updated_time`만 갱신하고, 간격 고갈 시에만 전체를 재할당한다.
     */
    fun moveCategory(categoryId: Long, targetIndex: Int): List<SettingRecord> {
        val current = listCategoriesByOrder()
        val fromIndex = current.indexOfFirst { it.id == categoryId }
        if (fromIndex < 0 || current.size <= 1) return current
        val clampedTo = targetIndex.coerceIn(0, current.lastIndex)
        val reordered = current.toMutableList()
        val moved = reordered.removeAt(fromIndex)
        reordered.add(clampedTo, moved)

        when (val plan = FractionalIndex.planMove(reordered.map { it.updatedTime }, movedIndex = clampedTo)) {
            FractionalIndex.MovePlan.NoOp -> return current
            is FractionalIndex.MovePlan.UpdateSingle -> {
                driver.exec(
                    "UPDATE main_settings SET updated_time = ? WHERE id = ? AND type = ?",
                    arrayOf(plan.newOrder, moved.id, BookLifeConst.TYPE_CATEGORY),
                )
            }
            is FractionalIndex.MovePlan.RebalanceAll -> {
                driver.inTransaction {
                    reordered.forEachIndexed { index, record ->
                        driver.exec(
                            "UPDATE main_settings SET updated_time = ? WHERE id = ? AND type = ?",
                            arrayOf(plan.newOrders[index], record.id, BookLifeConst.TYPE_CATEGORY),
                        )
                    }
                }
            }
        }
        return listCategoriesByOrder()
    }

    fun listBooksByCategory(categoryToken: String): List<PostRecord> = driver.query(
        """
        SELECT $POST_COLUMNS FROM post
        WHERE type = ? AND info IS NOT NULL AND json_valid(info) AND json_extract(info, '$.category') = ?
        ORDER BY updated_time DESC, id DESC
        """.trimIndent(),
        arrayOf(BookLifeConst.TYPE_BOOK, categoryToken),
        ::mapPost,
    )

    // ==================== Planning (TYPE_PLAN) & Mission ====================

    fun getMissionStatement(): String {
        val synced = driver.query(
            "SELECT name FROM main_settings WHERE sync_id = ?",
            arrayOf(MISSION_SYNC_ID),
        ) { it.getString(0) }.firstOrNull()
        if (!synced.isNullOrBlank()) return synced
        return driver.query(
            "SELECT value FROM main_settings WHERE `key` = 'mission'",
        ) { it.getString(0) }.firstOrNull().orEmpty()
    }

    fun saveMissionStatement(text: String) {
        val now = System.currentTimeMillis()
        driver.inTransaction {
            val existingId = driver.query(
                "SELECT id FROM main_settings WHERE sync_id = ?",
                arrayOf(MISSION_SYNC_ID),
            ) { it.getLong(0) }.firstOrNull()
            if (existingId != null) {
                driver.exec(
                    "UPDATE main_settings SET name = ?, updated_time = 0 WHERE id = ?",
                    arrayOf(text, existingId),
                )
            } else {
                driver.exec(
                    """
                    INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
                    VALUES (?, ?, 0, ?, ?, NULL, '', NULL, 0)
                    """.trimIndent(),
                    arrayOf(MISSION_SYNC_ID, now, BookLifeConst.TYPE_PLAN, text),
                )
            }
        }
    }

    data class YearPlanningData(
        val year: Int,
        val annual: String = "",
        val monthly: Map<Int, String> = emptyMap(),
        val weekly: Map<Int, String> = emptyMap(),
    )

    fun getYearPlanning(year: Int): YearPlanningData {
        val row = driver.query(
            """
            SELECT name, value, info
            FROM main_settings
            WHERE type = ? AND updated_time = ?
            """.trimIndent(),
            arrayOf(BookLifeConst.TYPE_PLAN, year.toLong()),
        ) { Triple(it.getString(0), it.getStringOrNull(1).orEmpty(), it.getStringOrNull(2).orEmpty()) }.firstOrNull()
            ?: return YearPlanningData(year = year)

        fun parseIntMap(raw: String): Map<Int, String> {
            if (raw.isBlank()) return emptyMap()
            val obj = runCatching { bookLifeJson.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyMap()
            return buildMap {
                obj.forEach { (k, v) ->
                    val keyInt = k.toIntOrNull() ?: return@forEach
                    val text = runCatching { v.jsonPrimitive.content }.getOrNull().orEmpty()
                    if (text.isNotEmpty()) put(keyInt, text)
                }
            }
        }

        return YearPlanningData(
            year = year,
            annual = row.first,
            monthly = parseIntMap(row.second),
            weekly = parseIntMap(row.third),
        )
    }

    fun getPlanning(year: Int, month: Int, week: Int): PlanningData {
        val row = driver.query(
            """
            SELECT name,
                   COALESCE(json_extract(value, '$.' || ?), ''),
                   COALESCE(json_extract(info, '$.' || ?), '')
            FROM main_settings
            WHERE type = ? AND updated_time = ?
            """.trimIndent(),
            arrayOf(month.toString(), week.toString(), BookLifeConst.TYPE_PLAN, year.toLong()),
        ) { Triple(it.getString(0), it.getString(1), it.getString(2)) }.firstOrNull()
        return if (row != null) {
            PlanningData(year, month, week, annual = row.first, monthly = row.second, weekly = row.third)
        } else {
            PlanningData(year, month, week)
        }
    }

    fun saveAnnualPlanning(year: Int, annual: String) {
        driver.inTransaction {
            val existingId = ensureYearPlanRow(year)
            driver.exec("UPDATE main_settings SET name = ? WHERE id = ?", arrayOf(annual, existingId))
        }
    }

    fun saveMonthlyPlanning(year: Int, month: Int, monthly: String) {
        driver.inTransaction {
            val existingId = ensureYearPlanRow(year)
            driver.exec(
                """
                UPDATE main_settings
                SET value = json_set(CASE WHEN json_valid(value) THEN value ELSE '{}' END, '$.' || ?, ?)
                WHERE id = ?
                """.trimIndent(),
                arrayOf(month.toString(), monthly, existingId),
            )
        }
    }

    fun saveWeeklyPlanning(year: Int, week: Int, weekly: String) {
        driver.inTransaction {
            val existingId = ensureYearPlanRow(year)
            driver.exec(
                """
                UPDATE main_settings
                SET info = json_set(CASE WHEN info IS NOT NULL AND json_valid(info) THEN info ELSE '{}' END, '$.' || ?, ?)
                WHERE id = ?
                """.trimIndent(),
                arrayOf(week.toString(), weekly, existingId),
            )
        }
    }

    private fun ensureYearPlanRow(year: Int): Long {
        val existingId = driver.query(
            "SELECT id FROM main_settings WHERE type = ? AND updated_time = ?",
            arrayOf(BookLifeConst.TYPE_PLAN, year.toLong()),
        ) { it.getLong(0) }.firstOrNull()
        if (existingId != null) return existingId

        val monthlyInit = buildJsonObject { for (m in 1..12) put(m.toString(), "") }.toString()
        val weeklyInit = buildJsonObject { for (w in 1..53) put(w.toString(), "") }.toString()
        return driver.insertAndReturnId(
            """
            INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
            VALUES (?, ?, ?, ?, '', NULL, ?, ?, 0)
            """.trimIndent(),
            arrayOf(
                BookLifeConst.planSyncId(year.toLong()),
                System.currentTimeMillis(),
                year.toLong(),
                BookLifeConst.TYPE_PLAN,
                monthlyInit,
                weeklyInit,
            ),
        )
    }

    fun savePlanning(year: Int, month: Int, week: Int, annual: String, monthly: String, weekly: String) {
        driver.inTransaction {
            saveAnnualPlanning(year, annual)
            saveMonthlyPlanning(year, month, monthly)
            saveWeeklyPlanning(year, week, weekly)
        }
    }

    // ==================== Report Statistics ====================

    fun getReadingStreakDays(today: LocalDate = LocalDate.now()): Int {
        val cache = HashMap<Int, Map<Int, DayReadLogSummary>>()
        fun minsOn(date: LocalDate): Int {
            val key = date.year * 100 + date.monthValue
            val monthMap = cache.getOrPut(key) { getMonthlyReadLog(date.year, date.monthValue) }
            return monthMap[date.dayOfMonth]?.totalMinutes ?: 0
        }
        var streak = 0
        var cursor = if (minsOn(today) > 0) today else today.minusDays(1)
        while (minsOn(cursor) > 0) {
            streak++
            cursor = cursor.minusDays(1)
            if (streak > 3650) break
        }
        return streak
    }

    fun getRecent14DaysReadMinutes(today: LocalDate = LocalDate.now()): List<Pair<LocalDate, Int>> {
        val cache = HashMap<Int, Map<Int, DayReadLogSummary>>()
        return (13 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val key = d.year * 100 + d.monthValue
            val monthMap = cache.getOrPut(key) { getMonthlyReadLog(d.year, d.monthValue) }
            d to (monthMap[d.dayOfMonth]?.totalMinutes ?: 0)
        }
    }

    fun getYearlyMonthlyReadMinutes(year: Int): IntArray {
        val result = IntArray(12)
        for (m in 1..12) {
            result[m - 1] = getMonthlyReadLog(year, m).values.sumOf { it.totalMinutes }
        }
        return result
    }

    fun listDoneBooksForYear(year: Int): List<PostRecord> {
        val zone = ZoneId.systemDefault()
        val fromMs = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val toMs = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        return listDoneBooksInRange(fromMs, toMs)
    }

    fun getYearlyMonthlyDoneBooksCount(year: Int): IntArray {
        val zone = ZoneId.systemDefault()
        val fromMs = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val toMs = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        val doneBooks = listDoneBooksInRange(fromMs, toMs)
        val result = IntArray(12)
        for (book in doneBooks) {
            val month = Instant.ofEpochMilli(book.calendarTime).atZone(zone).toLocalDate().monthValue
            if (month in 1..12) result[month - 1]++
        }
        return result
    }

    fun getCategoryBookCounts(): List<Pair<String, Int>> {
        val categories = listCategories().associate { it.value to it.name }
        val rawTokens = driver.query(
            """
            SELECT COALESCE(json_extract(info, '$.category'), '')
            FROM post
            WHERE type = ? AND info IS NOT NULL AND json_valid(info)
            """.trimIndent(),
            arrayOf(BookLifeConst.TYPE_BOOK),
        ) { it.getString(0) }
        val counts = LinkedHashMap<String, Int>()
        for (token in rawTokens) {
            val label = when {
                token.isBlank() -> "미분류"
                else -> categories[token] ?: token
            }
            counts[label] = (counts[label] ?: 0) + 1
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    // ==================== Internal Helpers ====================

    fun countAllBookNotes(
        searchQuery: String = "",
        favoriteOnly: Boolean = false,
    ): Int {
        val trimmed = searchQuery.trim()
        val where = mutableListOf("c.type = ?", "p.type = ?")
        val args = mutableListOf<Any?>(BookLifeConst.TYPE_BOOK_NOTE, BookLifeConst.TYPE_BOOK)
        if (favoriteOnly) {
            where.add("c.favorite_time > 0")
        }
        if (trimmed.isNotEmpty()) {
            where.add("(c.text LIKE ? OR p.title LIKE ?)")
            args.add("%$trimmed%")
            args.add("%$trimmed%")
        }
        return driver.query(
            """
            SELECT COUNT(*)
            FROM comment c
            JOIN post p ON p.id = c.post_id
            WHERE ${where.joinToString(" AND ")}
            """.trimIndent(),
            args.toTypedArray(),
        ) { it.getInt(0) }.firstOrNull() ?: 0
    }

    private fun searchPostsByLike(
        type: Int,
        query: String,
        includeComments: Boolean,
        orderBy: String,
        extraWhere: String = "",
        limit: Int? = null,
        offset: Int = 0,
    ): List<PostRecord> {
        val escaped = query
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        val pattern = "%$escaped%"
        val args = mutableListOf<Any?>(type, pattern, pattern, pattern, pattern)
        if (includeComments) {
            args.add(pattern)
        }
        val limitClause = if (limit != null) {
            args.add(limit)
            args.add(offset.coerceAtLeast(0))
            "LIMIT ? OFFSET ?"
        } else {
            ""
        }
        val commentOr = if (includeComments) {
            " OR post.id IN (SELECT post_id FROM comment WHERE text LIKE ? ESCAPE '\\')"
        } else {
            ""
        }
        return driver.query(
            """
            SELECT $POST_COLUMNS_WITH_ACTIVITY FROM post
            $COMMENT_MAX_TIME_JOIN
            WHERE post.type = ?$extraWhere AND (
                post.title LIKE ? ESCAPE '\' OR
                post.text LIKE ? ESCAPE '\' OR
                post.tag LIKE ? ESCAPE '\' OR
                post.info LIKE ? ESCAPE '\'$commentOr
            )
            ORDER BY $orderBy
            $limitClause
            """.trimIndent(),
            args.toTypedArray(),
            ::mapPostWithActivity,
        )
    }

    private fun mapPostWithActivity(row: GSyncRow) = PostRecord(
        id = row.getLong(0),
        syncId = row.getString(1),
        createdTime = row.getLong(2),
        updatedTime = row.getLong(3),
        type = row.getInt(4),
        title = row.getString(5),
        text = row.getString(6),
        info = row.getStringOrNull(7),
        tag = row.getString(8),
        appTag = row.getString(9),
        rating = row.getInt(10),
        favorite = row.getInt(11) != 0,
        calendarTime = row.getLong(12),
        lastActivityTime = row.getLong(13),
    )

    private fun mapPost(row: GSyncRow) = PostRecord(
        id = row.getLong(0),
        syncId = row.getString(1),
        createdTime = row.getLong(2),
        updatedTime = row.getLong(3),
        type = row.getInt(4),
        title = row.getString(5),
        text = row.getString(6),
        info = row.getStringOrNull(7),
        tag = row.getString(8),
        appTag = row.getString(9),
        rating = row.getInt(10),
        favorite = row.getInt(11) != 0,
        calendarTime = row.getLong(12),
    )

    private fun mapComment(row: GSyncRow) = CommentRecord(
        id = row.getLong(0),
        syncId = row.getString(1),
        postId = row.getLong(2),
        postSyncId = row.getString(3),
        createdTime = row.getLong(4),
        updatedTime = row.getLong(5),
        type = row.getInt(6),
        text = row.getString(7),
        info = row.getStringOrNull(8),
        favoriteTime = row.getLong(9),
    )

    private fun mapSetting(row: GSyncRow) = SettingRecord(
        id = row.getLong(0),
        syncId = row.getString(1),
        createdTime = row.getLong(2),
        updatedTime = row.getLong(3),
        type = row.getInt(4),
        name = row.getString(5),
        key = row.getStringOrNull(6),
        value = row.getString(7),
        info = row.getStringOrNull(8),
        favoriteValue = row.getLong(9),
    )

    companion object {
        private const val POST_COLUMNS =
            "id, sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time"
        const val EFFECTIVE_UPDATED_EXPR =
            "MAX(post.updated_time, COALESCE(cm.max_comment_time, 0))"
        private const val POST_COLUMNS_WITH_ACTIVITY =
            "post.id, post.sync_id, post.created_time, post.updated_time, post.type, post.title, post.text, post.info, post.tag, post.app_tag, post.rating, post.favorite, post.calendar_time, $EFFECTIVE_UPDATED_EXPR"
        private const val COMMENT_MAX_TIME_JOIN =
            "LEFT JOIN (SELECT post_id, MAX(updated_time) AS max_comment_time FROM comment GROUP BY post_id) cm ON cm.post_id = post.id"
        private const val MISSION_SYNC_ID = "plan_mission"
        private const val DIARY_SETTINGS_SYNC_ID = "diary_settings"
    }
}
