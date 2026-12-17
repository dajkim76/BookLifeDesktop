package com.mdiwebma.booklife.data

import com.mdiwebma.gsync.SyncIdGenerator
import com.mdiwebma.gsync.sql.GSyncRow
import java.io.File
import java.util.UUID

/**
 * BookLife Desktop 로컬 SQLite(v5) CRUD 및 FTS5 검색 저장소.
 */
class BookLifeRepository(
    val db: BookLifeDatabase,
) {
    private val driver: DesktopSqliteDriver get() = db.driver
    val imagesRootDir: File get() = db.imagesRootDir

    // ==================== Bookshelves & Folders ====================

    fun listBookshelves(): List<SettingRecord> = listSettingsByType(BookLifeConst.TYPE_BOOKSHELF)

    fun listFolders(): List<SettingRecord> = listSettingsByType(BookLifeConst.TYPE_FOLDER)

    fun listSettingsByType(type: Int): List<SettingRecord> = driver.query(
        """
        SELECT id, sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
        FROM main_settings
        WHERE type = ?
        ORDER BY updated_time ASC, id ASC
        """.trimIndent(),
        arrayOf(type),
        ::mapSetting,
    )

    fun createBookshelf(name: String): SettingRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val token = BookLifeConst.BOOKSHELF_PREFIX + SyncIdGenerator.newId(now)
        val id = driver.insertAndReturnId(
            """
            INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
            VALUES (?, ?, ?, ?, ?, NULL, ?, NULL, 0)
            """.trimIndent(),
            arrayOf(syncId, now, now, BookLifeConst.TYPE_BOOKSHELF, name.trim(), token),
        )
        return SettingRecord(id, syncId, now, now, BookLifeConst.TYPE_BOOKSHELF, name.trim(), null, token, null, 0L)
    }

    fun createFolder(name: String): SettingRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val token = BookLifeConst.FOLDER_PREFIX + SyncIdGenerator.newId(now)
        val id = driver.insertAndReturnId(
            """
            INSERT INTO main_settings (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
            VALUES (?, ?, ?, ?, ?, NULL, ?, NULL, 0)
            """.trimIndent(),
            arrayOf(syncId, now, now, BookLifeConst.TYPE_FOLDER, name.trim(), token),
        )
        return SettingRecord(id, syncId, now, now, BookLifeConst.TYPE_FOLDER, name.trim(), null, token, null, 0L)
    }

    fun renameSetting(id: Long, newName: String) {
        driver.exec(
            "UPDATE main_settings SET name = ?, updated_time = ? WHERE id = ?",
            arrayOf(newName.trim(), System.currentTimeMillis(), id),
        )
    }

    fun deleteSetting(id: Long) {
        driver.exec("DELETE FROM main_settings WHERE id = ?", arrayOf(id))
    }

    // ==================== Books ====================

    fun listBooks(
        filterToken: String? = null,
        favoriteOnly: Boolean = false,
        searchQuery: String = "",
    ): List<PostRecord> {
        val trimmedQuery = searchQuery.trim()
        if (trimmedQuery.isNotEmpty()) {
            return searchBooks(trimmedQuery, filterToken, favoriteOnly)
        }
        val where = mutableListOf("type = ?")
        val args = mutableListOf<Any?>(BookLifeConst.TYPE_BOOK)
        if (favoriteOnly) {
            where.add("favorite != 0")
        }
        if (!filterToken.isNullOrBlank()) {
            where.add("(' ' || app_tag || ' ') LIKE ?")
            args.add("% $filterToken %")
        }
        return driver.query(
            """
            SELECT $POST_COLUMNS
            FROM post
            WHERE ${where.joinToString(" AND ")}
            ORDER BY updated_time DESC, id DESC
            """.trimIndent(),
            args.toTypedArray(),
            ::mapPost,
        )
    }

    private fun searchBooks(
        query: String,
        filterToken: String?,
        favoriteOnly: Boolean,
    ): List<PostRecord> {
        val ftsQuery = toFtsPrefixQuery(query)
        val candidates = if (ftsQuery != null) {
            runCatching {
                driver.query(
                    """
                    SELECT $POST_COLUMNS FROM post
                    WHERE id IN (
                        SELECT rowid FROM post_fts WHERE post_fts MATCH ?
                        UNION
                        SELECT post_id FROM comment_fts WHERE comment_fts MATCH ?
                    ) AND type = ?
                    ORDER BY updated_time DESC, id DESC
                    """.trimIndent(),
                    arrayOf(ftsQuery, ftsQuery, BookLifeConst.TYPE_BOOK),
                    ::mapPost,
                )
            }.getOrElse { fallbackLikeSearch(BookLifeConst.TYPE_BOOK, query) }
        } else {
            fallbackLikeSearch(BookLifeConst.TYPE_BOOK, query)
        }
        return candidates.filter { post ->
            (!favoriteOnly || post.favorite) &&
                (filterToken.isNullOrBlank() || filterToken in post.appTag.split(' '))
        }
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
            add(readState)
            if (!bookshelfToken.isNullOrBlank()) add(bookshelfToken)
        }
        val appTag = tokens.joinToString(" ")
        val calendarTime = if (readState == BookLifeConst.READ_STATE_DONE) now else 0L
        val id = driver.insertAndReturnId(
            """
            INSERT INTO post
            (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time, is_mark_down)
            VALUES (?, ?, ?, ?, ?, '', ?, '', ?, 0, 0, ?, 1)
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
    ) {
        val now = System.currentTimeMillis()
        val existing = getPostById(postId) ?: return
        val otherTokens = existing.appTag.split(' ')
            .filter { it.isNotBlank() && it !in BookLifeConst.ALL_READ_STATES && !it.startsWith(BookLifeConst.BOOKSHELF_PREFIX) }
        val newAppTag = (listOf(readState) + bookshelfTokens + otherTokens).distinct().joinToString(" ")
        val calendarTime = when {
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
            arrayOf(title.trim(), rating.coerceIn(0, 5), if (favorite) 1 else 0, newAppTag, infoJson, calendarTime, now, postId),
        )
    }

    // ==================== Writings ====================

    fun listWritings(
        folderToken: String? = null,
        searchQuery: String = "",
    ): List<PostRecord> {
        val trimmedQuery = searchQuery.trim()
        if (trimmedQuery.isNotEmpty()) {
            val ftsQuery = toFtsPrefixQuery(trimmedQuery)
            val candidates = if (ftsQuery != null) {
                runCatching {
                    driver.query(
                        """
                        SELECT $POST_COLUMNS FROM post
                        WHERE id IN (SELECT rowid FROM post_fts WHERE post_fts MATCH ?)
                          AND type = ?
                        ORDER BY updated_time DESC, id DESC
                        """.trimIndent(),
                        arrayOf(ftsQuery, BookLifeConst.TYPE_WRITING),
                        ::mapPost,
                    )
                }.getOrElse { fallbackLikeSearch(BookLifeConst.TYPE_WRITING, trimmedQuery) }
            } else {
                fallbackLikeSearch(BookLifeConst.TYPE_WRITING, trimmedQuery)
            }
            return candidates.filter { post ->
                folderToken.isNullOrBlank() || folderToken in post.appTag.split(' ')
            }
        }
        val where = mutableListOf("type = ?")
        val args = mutableListOf<Any?>(BookLifeConst.TYPE_WRITING)
        if (!folderToken.isNullOrBlank()) {
            where.add("(' ' || app_tag || ' ') LIKE ?")
            args.add("% $folderToken %")
        }
        return driver.query(
            """
            SELECT $POST_COLUMNS
            FROM post
            WHERE ${where.joinToString(" AND ")}
            ORDER BY updated_time DESC, id DESC
            """.trimIndent(),
            args.toTypedArray(),
            ::mapPost,
        )
    }

    fun createWriting(title: String = "제목 없음", text: String = "", folderToken: String? = null): PostRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val appTag = folderToken?.trim().orEmpty()
        val id = driver.insertAndReturnId(
            """
            INSERT INTO post
            (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time, is_mark_down)
            VALUES (?, ?, ?, ?, ?, ?, NULL, '', ?, 0, 0, 0, 1)
            """.trimIndent(),
            arrayOf(syncId, now, now, BookLifeConst.TYPE_WRITING, title, text, appTag),
        )
        return getPostById(id)!!
    }

    fun updateWritingContent(postId: Long, title: String, text: String) {
        driver.exec(
            "UPDATE post SET title = ?, text = ?, updated_time = ?, is_mark_down = 1 WHERE id = ?",
            arrayOf(title, text, System.currentTimeMillis(), postId),
        )
    }

    fun moveWritingToFolder(postId: Long, folderToken: String?) {
        val existing = getPostById(postId) ?: return
        val nonFolderTokens = existing.appTag.split(' ')
            .filter { it.isNotBlank() && !it.startsWith(BookLifeConst.FOLDER_PREFIX) }
        val newAppTag = (nonFolderTokens + listOfNotNull(folderToken?.takeIf { it.isNotBlank() })).joinToString(" ")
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

    fun createBookNote(post: PostRecord, text: String, page: Int = 0): CommentRecord {
        val now = System.currentTimeMillis()
        val syncId = SyncIdGenerator.newId(now)
        val infoJson = if (page > 0) {
            bookLifeJson.encodeToString(BookNoteInfoData.serializer(), BookNoteInfoData(page = page))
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
        driver.exec("UPDATE post SET updated_time = ? WHERE id = ?", arrayOf(now, post.id))
        return CommentRecord(id, syncId, post.id, post.syncId, now, now, BookLifeConst.TYPE_BOOK_NOTE, text, infoJson, 0L)
    }

    fun updateBookNote(commentId: Long, text: String, page: Int) {
        val now = System.currentTimeMillis()
        val infoJson = if (page > 0) {
            bookLifeJson.encodeToString(BookNoteInfoData.serializer(), BookNoteInfoData(page = page))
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

    // ==================== Media ====================

    /**
     * 외부 이미지 파일을 현재 글의 로컬 postDir에 복사하고 본문에 삽입할 `./파일명` 경로를 반환한다.
     */
    fun savePostImage(postType: Int, postId: Long, sourceFile: File): String {
        val ext = sourceFile.extension.lowercase().ifBlank { "png" }
        val fileName = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext"
        val dir = File(imagesRootDir, BookLifeConst.postDirOf(postType, postId))
        if (!dir.exists()) dir.mkdirs()
        sourceFile.copyTo(File(dir, fileName), overwrite = true)
        return "./$fileName"
    }

    fun listPostImages(postType: Int, postId: Long): List<File> {
        val dir = File(imagesRootDir, BookLifeConst.postDirOf(postType, postId))
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && !it.name.startsWith(".") && !it.name.endsWith(".gsync.tmp") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    // ==================== Internal Helpers ====================

    private fun fallbackLikeSearch(type: Int, query: String): List<PostRecord> {
        val pattern = "%$query%"
        return driver.query(
            """
            SELECT $POST_COLUMNS FROM post
            WHERE type = ? AND (title LIKE ? OR text LIKE ? OR tag LIKE ? OR info LIKE ?)
            ORDER BY updated_time DESC, id DESC
            """.trimIndent(),
            arrayOf(type, pattern, pattern, pattern, pattern),
            ::mapPost,
        )
    }

    private fun toFtsPrefixQuery(raw: String): String? {
        val tokens = raw.trim().split(Regex("\\s+"))
            .map { it.replace("\"", "").replace("*", "").trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "\"$it\"*" }
    }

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
        isMarkDown = row.getInt(13) != 0,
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
            "id, sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time, is_mark_down"
    }
}
