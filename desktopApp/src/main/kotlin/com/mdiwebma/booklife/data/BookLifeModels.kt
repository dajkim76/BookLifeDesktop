package com.mdiwebma.booklife.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

object BookLifeConst {
    // post.type
    const val TYPE_BOOK = 1
    const val TYPE_DIARY = 2
    const val TYPE_WRITING = 3

    // comment.type
    const val TYPE_BOOK_NOTE = 1
    const val TYPE_DIARY_NOTE = 2
    const val TYPE_ROUTINE_NOTE = 3
    const val TYPE_WRITING_NOTE = 4

    // main_settings.type
    const val TYPE_BOOKSHELF = 1
    const val TYPE_SETTING = 2
    const val TYPE_FOLDER = 3
    const val TYPE_ROUTINE = 4
    const val TYPE_PLAN = 5
    const val TYPE_CATEGORY = 6
    const val TYPE_READ_LOG = 7

    const val SYNCABLE_SETTING_TYPES_SQL =
        "$TYPE_BOOKSHELF, $TYPE_FOLDER, $TYPE_ROUTINE, $TYPE_PLAN, $TYPE_CATEGORY, $TYPE_READ_LOG"

    // book read state tokens in post.app_tag
    const val READ_STATE_READY = "RS_READY"
    const val READ_STATE_READING = "RS_READING"
    const val READ_STATE_DONE = "RS_DONE"
    const val READ_STATE_STOP = "RS_STOP"

    val ALL_READ_STATES = listOf(READ_STATE_READING, READ_STATE_DONE, READ_STATE_READY, READ_STATE_STOP)

    // token prefixes
    const val BOOKSHELF_PREFIX = "BS_"
    const val FOLDER_PREFIX = "FD_"
    const val CATEGORY_PREFIX = "CA_"

    fun planSyncId(year: Long): String = "plan_$year"
    fun readLogSyncId(year: Long, month: Long): String = "readlog_${year}_$month"

    fun postDirOf(type: Int, id: Long): String = when (type) {
        TYPE_BOOK -> "b$id"
        TYPE_DIARY -> "d$id"
        TYPE_WRITING -> "w$id"
        else -> id.toString()
    }

    private val LEGACY_POST_DIR_PREFIX = Regex("^(?:\\./)?(?:[bdw]\\d+)/+")

    /**
     * `./파일명` 또는 레거시 `b12/파일명` / `./w5/파일명` 경로에서 파일명만 추출해
     * 현재 기기의 로컬 postDir 파일로 해석한다.
     */
    fun resolvePostImageFile(imagesRootDir: File, type: Int, id: Long, rawPath: String): File {
        val cleaned = rawPath.trim()
            .removePrefix("./")
            .replace(LEGACY_POST_DIR_PREFIX, "")
        return File(File(imagesRootDir, postDirOf(type, id)), cleaned)
    }

    fun readStateLabel(state: String): String = when (state) {
        READ_STATE_READING -> "읽는 중"
        READ_STATE_DONE -> "완독"
        READ_STATE_READY -> "읽고 싶은"
        READ_STATE_STOP -> "중단"
        else -> "미지정"
    }
}

val bookLifeJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class BookItemData(
    val title: String = "",
    val author: String = "",
    val publisher: String = "",
    val pubDate: String = "",
    val isbn: String = "",
    val cover: String = "",
    val description: String = "",
    val link: String = "",
)

@Serializable
data class BookInfoData(
    val bookItem: BookItemData? = null,
    val page: Int = 0,
    val category: String = "",
    val readMinutes: Int = 0,
    val upToPage: Int = 0,
)

@Serializable
data class BookNoteInfoData(
    val page: Int = 0,
    val color: Int = 0,
    val imageName: String? = null,
)

data class PostRecord(
    val id: Long,
    val syncId: String,
    val createdTime: Long,
    val updatedTime: Long,
    val type: Int,
    val title: String,
    val text: String,
    val info: String?,
    val tag: String,
    val appTag: String,
    val rating: Int,
    val favorite: Boolean,
    val calendarTime: Long,
    val isMarkDown: Boolean,
) {
    val postDir: String get() = BookLifeConst.postDirOf(type, id)

    fun parsedBookInfo(): BookInfoData? {
        if (type != BookLifeConst.TYPE_BOOK) return null
        val raw = info?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { bookLifeJson.decodeFromString<BookInfoData>(raw) }.getOrNull()
    }

    fun readState(): String {
        val tokens = appTag.split(' ')
        return BookLifeConst.ALL_READ_STATES.firstOrNull { it in tokens } ?: BookLifeConst.READ_STATE_READY
    }

    fun bookshelfTokens(): List<String> =
        appTag.split(' ').filter { it.startsWith(BookLifeConst.BOOKSHELF_PREFIX) }

    fun folderTokens(): List<String> =
        appTag.split(' ').filter { it.startsWith(BookLifeConst.FOLDER_PREFIX) }
}

data class CommentRecord(
    val id: Long,
    val syncId: String,
    val postId: Long,
    val postSyncId: String,
    val createdTime: Long,
    val updatedTime: Long,
    val type: Int,
    val text: String,
    val info: String?,
    val favoriteTime: Long,
) {
    val isFavorite: Boolean get() = favoriteTime > 0L

    fun parsedBookNoteInfo(): BookNoteInfoData? {
        if (type != BookLifeConst.TYPE_BOOK_NOTE) return null
        val raw = info?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { bookLifeJson.decodeFromString<BookNoteInfoData>(raw) }.getOrNull()
    }
}

data class SettingRecord(
    val id: Long,
    val syncId: String,
    val createdTime: Long,
    val updatedTime: Long,
    val type: Int,
    val name: String,
    val key: String?,
    val value: String,
    val info: String?,
    val favoriteValue: Long,
)
