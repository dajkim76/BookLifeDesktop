package com.mdiwebma.booklife.sync

import com.mdiwebma.booklife.data.BookLifeConst
import com.mdiwebma.gsync.SyncIdGenerator
import com.mdiwebma.gsync.model.AttachmentPathResolver
import com.mdiwebma.gsync.model.ConflictResolution
import com.mdiwebma.gsync.model.SyncTableAdapter
import com.mdiwebma.gsync.sql.GSyncRow
import com.mdiwebma.gsync.sql.GSyncSqlDriver
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DesktopPostSyncAdapter(
    private val driver: GSyncSqlDriver,
    private val imagesRootDir: File,
    private val deviceLabelProvider: () -> String = { "Mac" },
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : SyncTableAdapter {

    override val tableName: String = "post"
    override val applyOrder: Int = 10

    override fun readRecord(syncId: String): JsonObject? {
        return driver.query(
            """
            SELECT sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time
            FROM post WHERE sync_id = ?
            """.trimIndent(),
            arrayOf(syncId),
        ) { row -> mapPostRow(row).second }.firstOrNull()
    }

    override fun readAllRecords(): Map<String, JsonObject> {
        val rows = driver.query(
            """
            SELECT sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time
            FROM post WHERE sync_id != ''
            """.trimIndent(),
        ) { row -> mapPostRow(row) }
        val map = LinkedHashMap<String, JsonObject>(rows.size)
        for ((syncId, jsonObj) in rows) map[syncId] = jsonObj
        return map
    }

    private fun mapPostRow(row: GSyncRow): Pair<String, JsonObject> {
        val syncId = row.getString(0)
        val obj = buildJsonObject {
            put("createdTime", row.getLong(1))
            put("updatedTime", row.getLong(2))
            put("type", row.getInt(3))
            put("title", row.getString(4))
            put("text", row.getString(5))
            val info = row.getStringOrNull(6)
            if (info != null) put("info", info) else put("info", JsonNull)
            put("tag", row.getString(7))
            put("appTag", row.getString(8))
            put("rating", row.getInt(9))
            put("favorite", row.getInt(10) != 0)
            put("calendarTime", row.getLong(11))
        }
        return syncId to obj
    }

    override fun applyUpsert(syncId: String, data: JsonObject): Boolean {
        val type = data["type"]?.jsonPrimitive?.intOrNull ?: return true
        val createdTime = data["createdTime"]?.jsonPrimitive?.longOrNull ?: nowProvider()
        val updatedTime = data["updatedTime"]?.jsonPrimitive?.longOrNull ?: createdTime
        val title = data["title"]?.jsonPrimitive?.contentOrNull ?: ""
        val text = data["text"]?.jsonPrimitive?.contentOrNull ?: ""
        val info = data["info"]?.jsonPrimitive?.contentOrNull
        val tag = data["tag"]?.jsonPrimitive?.contentOrNull ?: ""
        val appTag = data["appTag"]?.jsonPrimitive?.contentOrNull ?: ""
        val rating = data["rating"]?.jsonPrimitive?.intOrNull ?: 0
        val favorite = if (data["favorite"]?.jsonPrimitive?.booleanOrNull == true) 1 else 0
        val calendarTime = data["calendarTime"]?.jsonPrimitive?.longOrNull ?: 0L

        val existingId = driver.query(
            "SELECT id FROM post WHERE sync_id = ?",
            arrayOf(syncId),
        ) { it.getLong(0) }.firstOrNull()

        if (existingId != null) {
            driver.exec(
                """
                UPDATE post
                SET created_time = ?, updated_time = ?, type = ?, title = ?, text = ?,
                    info = ?, tag = ?, app_tag = ?, rating = ?, favorite = ?,
                    calendar_time = ?
                WHERE id = ?
                """.trimIndent(),
                arrayOf(
                    createdTime, updatedTime, type, title, text,
                    info, tag, appTag, rating, favorite,
                    calendarTime, existingId,
                ),
            )
        } else {
            driver.exec(
                """
                INSERT INTO post
                (sync_id, created_time, updated_time, type, title, text, info, tag, app_tag, rating, favorite, calendar_time)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    syncId, createdTime, updatedTime, type, title, text,
                    info, tag, appTag, rating, favorite, calendarTime,
                ),
            )
        }
        return true
    }

    override fun applyDelete(syncId: String) {
        val existingId = driver.query("SELECT id FROM post WHERE sync_id = ?", arrayOf(syncId)) {
            it.getLong(0)
        }.firstOrNull() ?: return
        driver.exec("DELETE FROM comment WHERE post_id = ?", arrayOf(existingId))
        driver.exec("DELETE FROM post WHERE id = ?", arrayOf(existingId))
    }

    override fun collectPostDeleteCleanup(syncId: String): (() -> Unit)? {
        val existing = driver.query("SELECT id, type FROM post WHERE sync_id = ?", arrayOf(syncId)) {
            it.getLong(0) to it.getInt(1)
        }.firstOrNull() ?: return null
        val dir = File(imagesRootDir, BookLifeConst.postDirOf(existing.second, existing.first))
        return {
            if (dir.exists()) dir.deleteRecursively()
        }
    }

    override fun onConflict(
        syncId: String,
        localData: JsonObject?,
        remoteData: JsonObject,
        localHlc: String,
        remoteHlc: String,
    ): ConflictResolution {
        val localText = localData?.get("text")?.jsonPrimitive?.content.orEmpty()
        val remoteText = remoteData["text"]?.jsonPrimitive?.content.orEmpty()

        if (localData == null || localText == remoteText) {
            return if (remoteHlc >= localHlc) {
                applyUpsert(syncId, remoteData)
                ConflictResolution.AcceptRemote()
            } else {
                ConflictResolution.KeepLocal()
            }
        }

        val copySyncId = SyncIdGenerator.newId(nowProvider())
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(nowProvider()))
        val origTitle = localData["title"]?.jsonPrimitive?.content.orEmpty()
        val conflictLabel = if (Locale.getDefault().language == "ko") "충돌 사본" else "Conflict copy"
        val copyTitle = if (origTitle.isBlank()) {
            "$conflictLabel (${deviceLabelProvider()} $dateStr)"
        } else {
            "$origTitle ($conflictLabel - ${deviceLabelProvider()} $dateStr)"
        }
        val copyJson = buildJsonObject {
            put("createdTime", nowProvider())
            put("updatedTime", nowProvider())
            put("type", localData["type"]?.jsonPrimitive?.intOrNull ?: remoteData["type"]?.jsonPrimitive?.intOrNull ?: BookLifeConst.TYPE_WRITING)
            put("title", copyTitle)
            put("text", localText)
            val info = localData["info"]?.jsonPrimitive?.contentOrNull
            if (info != null) put("info", info) else put("info", JsonNull)
            put("tag", localData["tag"]?.jsonPrimitive?.contentOrNull ?: "")
            put("appTag", localData["appTag"]?.jsonPrimitive?.contentOrNull ?: "")
            put("rating", localData["rating"]?.jsonPrimitive?.intOrNull ?: 0)
            put("favorite", localData["favorite"]?.jsonPrimitive?.booleanOrNull ?: false)
            put("calendarTime", localData["calendarTime"]?.jsonPrimitive?.longOrNull ?: 0L)
        }
        val origRow = driver.query("SELECT id, type FROM post WHERE sync_id = ?", arrayOf(syncId)) {
            it.getLong(0) to it.getInt(1)
        }.firstOrNull()
        applyUpsert(copySyncId, copyJson)
        // DB 트랜잭션이 커밋된 뒤에만 사본 미디어 파일을 복사해,
        // 트랜잭션 롤백 시 디스크에 고아 디렉토리가 남지 않고 DB 쓰기 락 점유 시간도 줄인다.
        val postCommitActions = ArrayList<() -> Unit>(1)
        if (origRow != null) {
            val copyRow = driver.query("SELECT id, type FROM post WHERE sync_id = ?", arrayOf(copySyncId)) {
                it.getLong(0) to it.getInt(1)
            }.firstOrNull()
            if (copyRow != null) {
                val srcDir = File(imagesRootDir, BookLifeConst.postDirOf(origRow.second, origRow.first))
                val dstDir = File(imagesRootDir, BookLifeConst.postDirOf(copyRow.second, copyRow.first))
                postCommitActions.add {
                    copyPostMediaFiles(srcDir = srcDir, dstDir = dstDir)
                }
            }
        }
        applyUpsert(syncId, remoteData)
        return ConflictResolution.AcceptRemote(
            createdCopySyncIds = listOf(copySyncId),
            postCommitActions = postCommitActions,
        )
    }

    private fun copyPostMediaFiles(srcDir: File, dstDir: File) {
        if (!srcDir.exists() || !srcDir.isDirectory) return
        val files = srcDir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory || file.name.startsWith(".") || file.name.endsWith(".gsync.tmp")) continue
            if (!dstDir.exists()) dstDir.mkdirs()
            runCatching { file.copyTo(File(dstDir, file.name), overwrite = true) }
        }
    }
}

class DesktopCommentSyncAdapter(
    private val driver: GSyncSqlDriver,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : SyncTableAdapter {

    override val tableName: String = "comment"
    override val applyOrder: Int = 20

    override fun readRecord(syncId: String): JsonObject? {
        // 부모 post가 없는 고아 댓글을 원격에 전파하면 타 기기에서 영구 보류(deferredCount > 0) 루프에 빠지므로
        // 유효한 부모 post와 조인되는 댓글만 동기화한다.
        return driver.query(
            """
            SELECT c.sync_id, c.post_sync_id, c.created_time, c.updated_time, c.type, c.text, c.info, c.favorite_time,
                   p.sync_id
            FROM comment c
            INNER JOIN post p ON p.id = c.post_id
            WHERE c.sync_id = ? AND p.sync_id != ''
            """.trimIndent(),
            arrayOf(syncId),
        ) { row -> mapCommentRow(row).second }.firstOrNull()
    }

    override fun readAllRecords(): Map<String, JsonObject> {
        val rows = driver.query(
            """
            SELECT c.sync_id, c.post_sync_id, c.created_time, c.updated_time, c.type, c.text, c.info, c.favorite_time,
                   p.sync_id
            FROM comment c
            INNER JOIN post p ON p.id = c.post_id
            WHERE c.sync_id != '' AND p.sync_id != ''
            """.trimIndent(),
        ) { row -> mapCommentRow(row) }
        val map = LinkedHashMap<String, JsonObject>(rows.size)
        for ((syncId, jsonObj) in rows) map[syncId] = jsonObj
        return map
    }

    private fun mapCommentRow(row: GSyncRow): Pair<String, JsonObject> {
        val syncId = row.getString(0)
        val postSyncId = row.getString(1).ifEmpty { row.getStringOrNull(8).orEmpty() }
        val obj = buildJsonObject {
            put("postSyncId", postSyncId)
            put("createdTime", row.getLong(2))
            put("updatedTime", row.getLong(3))
            put("type", row.getInt(4))
            put("text", row.getString(5))
            val info = row.getStringOrNull(6)
            if (info != null) put("info", info) else put("info", JsonNull)
            put("favoriteTime", row.getLong(7))
        }
        return syncId to obj
    }

    override fun applyUpsert(syncId: String, data: JsonObject): Boolean {
        val postSyncId = data["postSyncId"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (postSyncId.isEmpty()) return true

        val postId = driver.query("SELECT id FROM post WHERE sync_id = ?", arrayOf(postSyncId)) {
            it.getLong(0)
        }.firstOrNull()
        if (postId == null) {
            val parentDeleted = driver.query(
                "SELECT deleted_hlc FROM sync_record_state WHERE table_name = 'post' AND sync_id = ?",
                arrayOf(postSyncId),
            ) { it.getStringOrNull(0) }.firstOrNull() != null
            return parentDeleted
        }

        val createdTime = data["createdTime"]?.jsonPrimitive?.longOrNull ?: nowProvider()
        val updatedTime = data["updatedTime"]?.jsonPrimitive?.longOrNull ?: createdTime
        val type = data["type"]?.jsonPrimitive?.intOrNull ?: return true
        val text = data["text"]?.jsonPrimitive?.contentOrNull ?: ""
        val info = data["info"]?.jsonPrimitive?.contentOrNull
        val favoriteTime = data["favoriteTime"]?.jsonPrimitive?.longOrNull ?: 0L

        val existingId = driver.query("SELECT id FROM comment WHERE sync_id = ?", arrayOf(syncId)) {
            it.getLong(0)
        }.firstOrNull()

        if (existingId != null) {
            driver.exec(
                """
                UPDATE comment
                SET post_id = ?, post_sync_id = ?, created_time = ?, updated_time = ?,
                    type = ?, text = ?, info = ?, favorite_time = ?
                WHERE id = ?
                """.trimIndent(),
                arrayOf(postId, postSyncId, createdTime, updatedTime, type, text, info, favoriteTime, existingId),
            )
        } else {
            driver.exec(
                """
                INSERT INTO comment
                (sync_id, post_id, post_sync_id, created_time, updated_time, type, text, info, favorite_time)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(syncId, postId, postSyncId, createdTime, updatedTime, type, text, info, favoriteTime),
            )
        }
        return true
    }

    override fun applyDelete(syncId: String) {
        driver.exec("DELETE FROM comment WHERE sync_id = ?", arrayOf(syncId))
    }

    override fun onConflict(
        syncId: String,
        localData: JsonObject?,
        remoteData: JsonObject,
        localHlc: String,
        remoteHlc: String,
    ): ConflictResolution {
        val localText = localData?.get("text")?.jsonPrimitive?.content.orEmpty()
        val remoteText = remoteData["text"]?.jsonPrimitive?.content.orEmpty()
        if (localData == null || localText == remoteText) {
            return if (remoteHlc >= localHlc) {
                applyUpsert(syncId, remoteData)
                ConflictResolution.AcceptRemote()
            } else {
                ConflictResolution.KeepLocal()
            }
        }
        // 노트 본문 동시 수정 충돌 -> 로컬 노트를 충돌 사본 접두사와 현재 시각으로 구분해 보존
        val copySyncId = SyncIdGenerator.newId(nowProvider())
        val conflictPrefix = if (Locale.getDefault().language == "ko") "[충돌 사본]" else "[Conflict copy]"
        val copyJson = buildJsonObject {
            put(
                "postSyncId",
                localData["postSyncId"]?.jsonPrimitive?.contentOrNull
                    ?: remoteData["postSyncId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
            put("createdTime", nowProvider())
            put("updatedTime", nowProvider())
            put("type", localData["type"]?.jsonPrimitive?.intOrNull ?: remoteData["type"]?.jsonPrimitive?.intOrNull ?: 0)
            put("text", "$conflictPrefix\n$localText")
            val info = localData["info"]?.jsonPrimitive?.contentOrNull
            if (info != null) put("info", info) else put("info", JsonNull)
            put("favoriteTime", localData["favoriteTime"]?.jsonPrimitive?.longOrNull ?: 0L)
        }
        applyUpsert(copySyncId, copyJson)
        applyUpsert(syncId, remoteData)
        return ConflictResolution.AcceptRemote(createdCopySyncIds = listOf(copySyncId))
    }
}

class DesktopSettingSyncAdapter(
    private val driver: GSyncSqlDriver,
) : SyncTableAdapter {

    private val json = Json { ignoreUnknownKeys = true }

    override val tableName: String = "main_settings"
    override val applyOrder: Int = 30

    override fun readRecord(syncId: String): JsonObject? {
        val idToSyncId by lazy { loadPostIdToSyncIdMap() }
        return driver.query(
            """
            SELECT sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
            FROM main_settings
            WHERE sync_id = ? AND type IN (${BookLifeConst.SYNCABLE_SETTING_TYPES_SQL})
            """.trimIndent(),
            arrayOf(syncId),
        ) { row -> mapSettingRow(row) { idToSyncId }.second }.firstOrNull()
    }

    override fun readAllRecords(): Map<String, JsonObject> {
        val idToSyncId by lazy { loadPostIdToSyncIdMap() }
        val rows = driver.query(
            """
            SELECT sync_id, created_time, updated_time, type, name, `key`, value, info, favorite
            FROM main_settings
            WHERE sync_id != '' AND type IN (${BookLifeConst.SYNCABLE_SETTING_TYPES_SQL})
            """.trimIndent(),
        ) { row -> mapSettingRow(row) { idToSyncId } }
        val map = LinkedHashMap<String, JsonObject>(rows.size)
        for ((syncId, jsonObj) in rows) map[syncId] = jsonObj
        return map
    }

    private fun mapSettingRow(
        row: GSyncRow,
        idToSyncIdProvider: () -> Map<String, String>,
    ): Pair<String, JsonObject> {
        val syncId = row.getString(0)
        val type = row.getInt(3)
        val rawInfo = row.getStringOrNull(7)
        val normalizedInfo = if (type == BookLifeConst.TYPE_READ_LOG && !rawInfo.isNullOrBlank()) {
            remapReadLogBookKeys(rawInfo, idToSyncIdProvider())
        } else {
            rawInfo
        }
        val obj = buildJsonObject {
            put("createdTime", row.getLong(1))
            put("updatedTime", row.getLong(2))
            put("type", type)
            put("name", row.getString(4))
            val key = row.getStringOrNull(5)
            if (key != null) put("key", key) else put("key", JsonNull)
            put("value", row.getString(6))
            if (normalizedInfo != null) put("info", normalizedInfo) else put("info", JsonNull)
            put("favorite", row.getLong(8))
        }
        return syncId to obj
    }

    private fun loadPostIdToSyncIdMap(): Map<String, String> =
        driver.query("SELECT id, sync_id FROM post") { it.getLong(0).toString() to it.getString(1) }.toMap()

    override fun applyUpsert(syncId: String, data: JsonObject): Boolean {
        val type = data["type"]?.jsonPrimitive?.intOrNull ?: return true
        if (type == BookLifeConst.TYPE_SETTING) return true

        val createdTime = data["createdTime"]?.jsonPrimitive?.longOrNull ?: 0L
        val updatedTime = data["updatedTime"]?.jsonPrimitive?.longOrNull ?: createdTime
        val name = data["name"]?.jsonPrimitive?.contentOrNull ?: ""
        val key = data["key"]?.jsonPrimitive?.contentOrNull
        val value = data["value"]?.jsonPrimitive?.contentOrNull ?: ""
        val rawInfo = data["info"]?.jsonPrimitive?.contentOrNull
        val localInfo = if (type == BookLifeConst.TYPE_READ_LOG && !rawInfo.isNullOrBlank()) {
            val syncIdToId = driver.query("SELECT sync_id, id FROM post") { it.getString(0) to it.getLong(1).toString() }.toMap()
            remapReadLogBookKeys(rawInfo, syncIdToId)
        } else {
            rawInfo
        }
        val favorite = data["favorite"]?.jsonPrimitive?.longOrNull ?: 0L

        val existingId = driver.query("SELECT id FROM main_settings WHERE sync_id = ?", arrayOf(syncId)) {
            it.getLong(0)
        }.firstOrNull()

        if (existingId != null) {
            driver.exec(
                """
                UPDATE main_settings
                SET created_time = ?, updated_time = ?, type = ?, name = ?, `key` = ?, value = ?, info = ?, favorite = ?
                WHERE id = ?
                """.trimIndent(),
                arrayOf(createdTime, updatedTime, type, name, key, value, localInfo, favorite, existingId),
            )
        } else {
            driver.exec(
                """
                INSERT INTO main_settings
                (sync_id, created_time, updated_time, type, name, `key`, value, info, favorite)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(syncId, createdTime, updatedTime, type, name, key, value, localInfo, favorite),
            )
        }
        return true
    }

    override fun applyDelete(syncId: String) {
        driver.exec("DELETE FROM main_settings WHERE sync_id = ?", arrayOf(syncId))
    }

    override fun onConflict(
        syncId: String,
        localData: JsonObject?,
        remoteData: JsonObject,
        localHlc: String,
        remoteHlc: String,
    ): ConflictResolution {
        val type = remoteData["type"]?.jsonPrimitive?.intOrNull
        if (type == BookLifeConst.TYPE_READ_LOG && localData != null) {
            val mergedInfo = mergeNormalizedReadLogJson(
                localInfo = localData["info"]?.jsonPrimitive?.contentOrNull,
                remoteInfo = remoteData["info"]?.jsonPrimitive?.contentOrNull,
            )
            val localCreated = localData["createdTime"]?.jsonPrimitive?.longOrNull ?: 0L
            val remoteCreated = remoteData["createdTime"]?.jsonPrimitive?.longOrNull ?: localCreated
            val merged = buildJsonObject {
                put("createdTime", minOf(localCreated, remoteCreated))
                put("updatedTime", remoteData["updatedTime"]?.jsonPrimitive?.longOrNull ?: localData["updatedTime"]?.jsonPrimitive?.longOrNull ?: 0L)
                put("type", BookLifeConst.TYPE_READ_LOG)
                put("name", "")
                put("key", JsonNull)
                put("value", "")
                put("info", mergedInfo)
                put("favorite", remoteData["favorite"]?.jsonPrimitive?.longOrNull ?: localData["favorite"]?.jsonPrimitive?.longOrNull ?: 0L)
            }
            applyUpsert(syncId, merged)
            return ConflictResolution.KeepLocal()
        }
        return if (remoteHlc >= localHlc) {
            applyUpsert(syncId, remoteData)
            ConflictResolution.AcceptRemote()
        } else {
            ConflictResolution.KeepLocal()
        }
    }

    private fun remapReadLogBookKeys(rawInfo: String, keyMap: Map<String, String>): String {
        val root = runCatching { json.parseToJsonElement(rawInfo).jsonObject }.getOrNull() ?: return rawInfo
        val converted = buildJsonObject {
            for ((day, dayEl) in root) {
                val dayObj = runCatching { dayEl.jsonObject }.getOrNull()
                if (dayObj == null) {
                    put(day, dayEl)
                    continue
                }
                putJsonObject(day) {
                    dayObj["readMinutes"]?.let { put("readMinutes", it) }
                    val booksObj = runCatching { dayObj["books"]?.jsonObject }.getOrNull()
                    if (booksObj != null) {
                        putJsonObject("books") {
                            for ((bookKey, minsEl) in booksObj) {
                                put(keyMap[bookKey] ?: bookKey, minsEl)
                            }
                        }
                    }
                    val byDeviceObj = runCatching { dayObj["byDevice"]?.jsonObject }.getOrNull()
                    if (byDeviceObj != null) {
                        putJsonObject("byDevice") {
                            for ((deviceId, devEl) in byDeviceObj) {
                                val devBooks = runCatching { devEl.jsonObject }.getOrNull()
                                if (devBooks == null) {
                                    put(deviceId, devEl)
                                    continue
                                }
                                putJsonObject(deviceId) {
                                    for ((bookKey, minsEl) in devBooks) {
                                        put(keyMap[bookKey] ?: bookKey, minsEl)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return converted.toString()
    }

    private fun mergeNormalizedReadLogJson(localInfo: String?, remoteInfo: String?): String {
        val localRoot = localInfo?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() } ?: JsonObject(emptyMap())
        val remoteRoot = remoteInfo?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() } ?: JsonObject(emptyMap())
        val allDays = (localRoot.keys + remoteRoot.keys).sorted()

        val merged = buildJsonObject {
            for (day in allDays) {
                val lDay = runCatching { localRoot[day]?.jsonObject }.getOrNull()
                val rDay = runCatching { remoteRoot[day]?.jsonObject }.getOrNull()
                val lByDevice = extractByDeviceWithLegacy(lDay)
                val rByDevice = extractByDeviceWithLegacy(rDay)

                val allDevices = (lByDevice.keys + rByDevice.keys).sorted()
                val mergedByDevice = linkedMapOf<String, LinkedHashMap<String, Int>>()
                val bookTotals = linkedMapOf<String, Int>()

                for (deviceId in allDevices) {
                    val lBooks = lByDevice[deviceId].orEmpty()
                    val rBooks = rByDevice[deviceId].orEmpty()
                    val mergedDevBooks = linkedMapOf<String, Int>()
                    for (bookSyncId in (lBooks.keys + rBooks.keys).sorted()) {
                        val m = maxOf(lBooks[bookSyncId] ?: 0, rBooks[bookSyncId] ?: 0)
                        if (m > 0) {
                            mergedDevBooks[bookSyncId] = m
                            bookTotals[bookSyncId] = (bookTotals[bookSyncId] ?: 0) + m
                        }
                    }
                    if (mergedDevBooks.isNotEmpty()) mergedByDevice[deviceId] = mergedDevBooks
                }

                var sumBookMins = 0
                val mergedBooks = buildJsonObject {
                    for (bookSyncId in bookTotals.keys.sorted()) {
                        val mins = bookTotals[bookSyncId] ?: 0
                        sumBookMins += mins
                        put(bookSyncId, mins)
                    }
                }
                val lTotal = lDay?.get("readMinutes")?.jsonPrimitive?.intOrNull ?: 0
                val rTotal = rDay?.get("readMinutes")?.jsonPrimitive?.intOrNull ?: 0
                val totalMins = maxOf(sumBookMins, maxOf(lTotal, rTotal))

                putJsonObject(day) {
                    put("readMinutes", totalMins)
                    put("books", mergedBooks)
                    if (mergedByDevice.isNotEmpty()) {
                        putJsonObject("byDevice") {
                            for ((deviceId, devBooks) in mergedByDevice) {
                                putJsonObject(deviceId) {
                                    for ((bookSyncId, mins) in devBooks) put(bookSyncId, mins)
                                }
                            }
                        }
                    }
                }
            }
        }
        return merged.toString()
    }

    private fun extractByDeviceWithLegacy(dayObj: JsonObject?): Map<String, Map<String, Int>> {
        if (dayObj == null) return emptyMap()
        val result = linkedMapOf<String, MutableMap<String, Int>>()
        val byDeviceObj = runCatching { dayObj["byDevice"]?.jsonObject }.getOrNull()
        if (byDeviceObj != null) {
            for ((deviceId, devEl) in byDeviceObj) {
                val devBooks = runCatching { devEl.jsonObject }.getOrNull() ?: continue
                val map = result.getOrPut(deviceId) { linkedMapOf() }
                for ((bookKey, minsEl) in devBooks) {
                    val mins = minsEl.jsonPrimitive.intOrNull ?: 0
                    if (mins > 0) map[bookKey] = mins
                }
            }
        }
        val booksObj = runCatching { dayObj["books"]?.jsonObject }.getOrNull()
        if (booksObj != null) {
            for ((bookKey, minsEl) in booksObj) {
                val totalForBook = minsEl.jsonPrimitive.intOrNull ?: 0
                if (totalForBook <= 0) continue
                val trackedSum = result.values.sumOf { it[bookKey] ?: 0 }
                val remainder = totalForBook - trackedSum
                if (remainder > 0) {
                    val legacyMap = result.getOrPut(LEGACY_DEVICE_KEY) { linkedMapOf() }
                    legacyMap[bookKey] = (legacyMap[bookKey] ?: 0) + remainder
                }
            }
        }
        return result
    }

    companion object {
        private const val LEGACY_DEVICE_KEY = "_legacy"
    }
}

class DesktopAttachmentResolver(
    private val driver: GSyncSqlDriver,
    private val imagesRootDir: File,
) : AttachmentPathResolver {

    override fun listLocalPostDirs(): Map<String, File> {
        return driver.query("SELECT sync_id, id, type FROM post WHERE sync_id != ''") { row ->
            row.getString(0) to File(imagesRootDir, BookLifeConst.postDirOf(row.getInt(2), row.getLong(1)))
        }.toMap()
    }

    override fun resolveLocalDir(postSyncId: String): File? {
        return driver.query("SELECT id, type FROM post WHERE sync_id = ?", arrayOf(postSyncId)) { row ->
            File(imagesRootDir, BookLifeConst.postDirOf(row.getInt(1), row.getLong(0)))
        }.firstOrNull()
    }

    override fun isMediaRootAvailable(): Boolean =
        imagesRootDir.exists() && imagesRootDir.isDirectory && imagesRootDir.listFiles() != null
}
