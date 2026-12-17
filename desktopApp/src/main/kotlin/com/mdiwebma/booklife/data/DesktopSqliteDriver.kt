package com.mdiwebma.booklife.data

import com.mdiwebma.gsync.sql.GSyncRow
import com.mdiwebma.gsync.sql.GSyncSqlDriver
import java.io.Closeable
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Statement

/**
 * org.xerial:sqlite-jdbc 기반 GSyncSqlDriver.
 * 단일 Connection을 모니터 락으로 직렬화하고 WAL 모드 + 중첩 트랜잭션을 지원한다.
 */
class DesktopSqliteDriver(
    dbUrl: String,
) : GSyncSqlDriver, Closeable {

    constructor(dbFile: File) : this("jdbc:sqlite:${dbFile.absolutePath}") {
        dbFile.parentFile?.mkdirs()
    }

    private val lock = Any()
    private val connection: Connection = DriverManager.getConnection(dbUrl).apply {
        createStatement().use { stmt ->
            stmt.execute("PRAGMA journal_mode = WAL")
            stmt.execute("PRAGMA synchronous = NORMAL")
            stmt.execute("PRAGMA foreign_keys = OFF")
            stmt.execute("PRAGMA busy_timeout = 5000")
        }
    }
    private var txDepth = 0

    override fun exec(sql: String, args: Array<Any?>) {
        synchronized(lock) {
            if (args.isEmpty()) {
                connection.createStatement().use { it.execute(sql) }
            } else {
                connection.prepareStatement(sql).use { stmt ->
                    bind(stmt, args)
                    stmt.executeUpdate()
                }
            }
        }
    }

    fun insertAndReturnId(sql: String, args: Array<Any?> = emptyArray()): Long {
        synchronized(lock) {
            connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS).use { stmt ->
                bind(stmt, args)
                stmt.executeUpdate()
                stmt.generatedKeys.use { keys ->
                    if (keys.next()) return keys.getLong(1)
                }
            }
            return query("SELECT last_insert_rowid()") { it.getLong(0) }.firstOrNull() ?: 0L
        }
    }

    override fun <T> query(sql: String, args: Array<Any?>, mapper: (GSyncRow) -> T): List<T> {
        synchronized(lock) {
            connection.prepareStatement(sql).use { stmt ->
                bind(stmt, args)
                stmt.executeQuery().use { rs ->
                    val row = JdbcRow(rs)
                    val list = ArrayList<T>()
                    while (rs.next()) {
                        list.add(mapper(row))
                    }
                    return list
                }
            }
        }
    }

    override fun <T> inTransaction(block: () -> T): T {
        synchronized(lock) {
            val outer = txDepth == 0
            txDepth++
            if (outer) {
                connection.autoCommit = false
            }
            return try {
                val res = block()
                if (outer) {
                    connection.commit()
                }
                res
            } catch (t: Throwable) {
                if (outer) {
                    runCatching { connection.rollback() }
                }
                throw t
            } finally {
                txDepth--
                if (outer) {
                    connection.autoCommit = true
                }
            }
        }
    }

    override fun close() {
        synchronized(lock) {
            if (!connection.isClosed) {
                connection.close()
            }
        }
    }

    private fun bind(stmt: PreparedStatement, args: Array<Any?>) {
        args.forEachIndexed { idx, value ->
            val pos = idx + 1
            when (value) {
                null -> stmt.setNull(pos, java.sql.Types.NULL)
                is String -> stmt.setString(pos, value)
                is Int -> stmt.setInt(pos, value)
                is Long -> stmt.setLong(pos, value)
                is Double -> stmt.setDouble(pos, value)
                is Float -> stmt.setFloat(pos, value)
                is Boolean -> stmt.setInt(pos, if (value) 1 else 0)
                is ByteArray -> stmt.setBytes(pos, value)
                else -> stmt.setObject(pos, value)
            }
        }
    }

    private class JdbcRow(private val rs: ResultSet) : GSyncRow {
        override fun getString(index: Int): String = rs.getString(index + 1) ?: ""
        override fun getStringOrNull(index: Int): String? = rs.getString(index + 1)
        override fun getLong(index: Int): Long = rs.getLong(index + 1)
        override fun getLongOrNull(index: Int): Long? = rs.getLong(index + 1).takeUnless { rs.wasNull() }
        override fun getInt(index: Int): Int = rs.getInt(index + 1)
        override fun getIntOrNull(index: Int): Int? = rs.getInt(index + 1).takeUnless { rs.wasNull() }
    }
}
