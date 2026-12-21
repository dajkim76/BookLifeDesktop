package com.mdiwebma.booklife.data

import com.mdiwebma.gsync.sql.GSyncSchema
import com.mdiwebma.gsync.sql.GSyncSqlDriver
import java.io.Closeable
import java.io.File

/**
 * Android BookLine v5와 100% 동일한 SQLite 스키마(post, comment, main_settings, FTS5, gsync CDC 트리거)를
 * 초기화·관리하는 Desktop 데이터베이스 진입점.
 */
class BookLifeDatabase(
    val driver: DesktopSqliteDriver,
    val imagesRootDir: File,
) : Closeable {

    init {
        ensureSchemaInitialized(driver)
    }

    override fun close() {
        driver.close()
    }

    companion object {
        private const val GSYNC_INIT_VERSION_KEY = "bookline_gsync_schema_version"
        private const val GSYNC_INIT_VERSION = "1"

        fun open(dataDir: File = BookLifePaths.defaultDataDir()): BookLifeDatabase {
            val dbFile = BookLifePaths.databaseFile(dataDir)
            val imagesDir = BookLifePaths.imagesRootDir(dataDir)
            return BookLifeDatabase(DesktopSqliteDriver(dbFile), imagesDir)
        }

        fun ensureSchemaInitialized(driver: GSyncSqlDriver) {
            driver.inTransaction {
                // 1. 핵심 3개 테이블 (BookLine Android Room v5와 컬럼/인덱스 동일)
                driver.exec(
                    """
                    CREATE TABLE IF NOT EXISTS post (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sync_id TEXT NOT NULL DEFAULT '',
                        created_time INTEGER NOT NULL,
                        updated_time INTEGER NOT NULL,
                        type INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        text TEXT NOT NULL,
                        info TEXT,
                        tag TEXT NOT NULL,
                        app_tag TEXT NOT NULL,
                        rating INTEGER NOT NULL,
                        favorite INTEGER NOT NULL,
                        calendar_time INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                driver.exec("CREATE INDEX IF NOT EXISTS index_post_created_time ON post (created_time)")
                driver.exec("CREATE INDEX IF NOT EXISTS index_post_calendar_time ON post (calendar_time)")
                driver.exec("CREATE UNIQUE INDEX IF NOT EXISTS index_post_sync_id ON post (sync_id)")

                driver.exec(
                    """
                    CREATE TABLE IF NOT EXISTS comment (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sync_id TEXT NOT NULL DEFAULT '',
                        post_id INTEGER NOT NULL,
                        post_sync_id TEXT NOT NULL DEFAULT '',
                        created_time INTEGER NOT NULL,
                        updated_time INTEGER NOT NULL,
                        type INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        info TEXT,
                        favorite_time INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )
                driver.exec("CREATE UNIQUE INDEX IF NOT EXISTS index_comment_sync_id ON comment (sync_id)")
                driver.exec("CREATE INDEX IF NOT EXISTS index_comment_post_sync_id ON comment (post_sync_id)")
                driver.exec("CREATE INDEX IF NOT EXISTS index_comment_post_id_updated_time ON comment (post_id, updated_time)")

                driver.exec(
                    """
                    CREATE TABLE IF NOT EXISTS main_settings (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sync_id TEXT NOT NULL DEFAULT '',
                        created_time INTEGER NOT NULL,
                        updated_time INTEGER NOT NULL,
                        type INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        `key` TEXT,
                        value TEXT NOT NULL,
                        info TEXT,
                        favorite INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                driver.exec("CREATE UNIQUE INDEX IF NOT EXISTS index_main_settings_key ON main_settings (`key`)")
                driver.exec("CREATE UNIQUE INDEX IF NOT EXISTS index_main_settings_sync_id ON main_settings (sync_id)")

                // 2. FTS5 가상 테이블 및 트리거 (Android BookLine과 동일 토크나이저: unicode61 tokenchars _)
                val hasPostFts = driver.query(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'post_fts'",
                ) { it.getInt(0) }.firstOrNull() ?: 0
                if (hasPostFts == 0) {
                    driver.exec("CREATE VIRTUAL TABLE post_fts USING fts5(title, text, tag, app_tag, tokenize = 'unicode61  tokenchars _')")
                    driver.exec(
                        """
                        CREATE TRIGGER post_fts_ai AFTER INSERT ON post BEGIN
                            INSERT INTO post_fts(rowid, title, text, tag, app_tag)
                            VALUES (new.id, new.title, new.text, new.tag, new.app_tag);
                        END
                        """.trimIndent(),
                    )
                    driver.exec(
                        """
                        CREATE TRIGGER post_fts_ad AFTER DELETE ON post BEGIN
                            DELETE FROM post_fts WHERE rowid = old.id;
                        END
                        """.trimIndent(),
                    )
                    driver.exec(
                        """
                        CREATE TRIGGER post_fts_au AFTER UPDATE ON post BEGIN
                            DELETE FROM post_fts WHERE rowid = old.id;
                            INSERT INTO post_fts(rowid, title, text, tag, app_tag)
                            VALUES (new.id, new.title, new.text, new.tag, new.app_tag);
                        END
                        """.trimIndent(),
                    )
                }

                val hasCommentFts = driver.query(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'comment_fts'",
                ) { it.getInt(0) }.firstOrNull() ?: 0
                if (hasCommentFts == 0) {
                    driver.exec("CREATE VIRTUAL TABLE comment_fts USING fts5(post_id UNINDEXED, text)")
                    driver.exec(
                        """
                        CREATE TRIGGER comment_fts_ai AFTER INSERT ON comment BEGIN
                            INSERT INTO comment_fts(rowid, post_id, text)
                            VALUES (new.id, new.post_id, new.text);
                        END
                        """.trimIndent(),
                    )
                    driver.exec(
                        """
                        CREATE TRIGGER comment_fts_ad AFTER DELETE ON comment BEGIN
                            DELETE FROM comment_fts WHERE rowid = old.id;
                        END
                        """.trimIndent(),
                    )
                    driver.exec(
                        """
                        CREATE TRIGGER comment_fts_au AFTER UPDATE ON comment BEGIN
                            DELETE FROM comment_fts WHERE rowid = old.id;
                            INSERT INTO comment_fts(rowid, post_id, text)
                            VALUES (new.id, new.post_id, new.text);
                        END
                        """.trimIndent(),
                    )
                }

                // 3. gsync 내부 테이블 및 CDC 트리거
                val hasSyncSettings = driver.query(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'sync_settings'",
                ) { it.getInt(0) }.firstOrNull() ?: 0
                val currentVer = if (hasSyncSettings > 0) {
                    driver.query(
                        "SELECT value FROM sync_settings WHERE key = ?",
                        arrayOf(GSYNC_INIT_VERSION_KEY),
                    ) { it.getString(0) }.firstOrNull()
                } else {
                    null
                }
                if (currentVer != GSYNC_INIT_VERSION) {
                    GSyncSchema.initSchema(driver)
                    GSyncSchema.installTriggers(driver, tableName = "post", forceRecreate = true)
                    GSyncSchema.installTriggers(driver, tableName = "comment", forceRecreate = true)
                    GSyncSchema.installTriggers(
                        driver = driver,
                        tableName = "main_settings",
                        newCondition = "NEW.type IN (${BookLifeConst.SYNCABLE_SETTING_TYPES_SQL})",
                        oldCondition = "OLD.type IN (${BookLifeConst.SYNCABLE_SETTING_TYPES_SQL})",
                        forceRecreate = true,
                    )
                    driver.exec(
                        "INSERT OR REPLACE INTO sync_settings (key, value) VALUES (?, ?)",
                        arrayOf(GSYNC_INIT_VERSION_KEY, GSYNC_INIT_VERSION),
                    )
                }
            }
        }
    }
}
