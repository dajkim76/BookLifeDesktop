package com.mdiwebma.booklife.data

import com.mdiwebma.gsync.sql.GSyncStore
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO

data class TextCardTheme(
    val name: String,
    val bgTop: Color,
    val bgBottom: Color,
    val textColor: Color,
    val accentColor: Color,
)

object BookLifeExportUtils {

    val TEXT_CARD_THEMES = listOf(
        TextCardTheme("크림 페이퍼", Color(0xFDFBF7), Color(0xF3ECE1), Color(0x2B2623), Color(0x8C7B6B)),
        TextCardTheme("미드나잇 잉크", Color(0x1A1F2C), Color(0x2D3548), Color(0xF5F7FA), Color(0x8AB4F8)),
        TextCardTheme("포레스트 그린", Color(0x1B3B2F), Color(0x2B5443), Color(0xF2F7F4), Color(0xA3D9B8)),
        TextCardTheme("선셋 로즈", Color(0xFFF0EC), Color(0xFADCD5), Color(0x3A2320), Color(0xC26A5B)),
        TextCardTheme("모노 슬레이트", Color(0x2B2B2B), Color(0x181818), Color(0xEEEEEE), Color(0x9E9E9E)),
    )

    // ==================== ZIP Backup & Restore ====================

    fun exportBackupZip(db: BookLifeDatabase, dataDir: File, targetZipFile: File) {
        // WAL 내용을 메인 DB 파일로 안전하게 플러시
        runCatching { db.driver.exec("PRAGMA wal_checkpoint(TRUNCATE)") }
        val dbFile = BookLifePaths.databaseFile(dataDir)
        val imagesDir = BookLifePaths.imagesRootDir(dataDir)

        targetZipFile.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(targetZipFile)).use { zos ->
            if (dbFile.exists()) {
                addFileToZip(zos, dbFile, "bookline.db")
            }
            if (imagesDir.exists() && imagesDir.isDirectory) {
                imagesDir.walkTopDown()
                    .filter { it.isFile && !it.name.startsWith(".") && !it.name.endsWith(".gsync.tmp") }
                    .forEach { file ->
                        val rel = file.relativeTo(imagesDir).invariantSeparatorsPath
                        addFileToZip(zos, file, "images/$rel")
                    }
            }
        }
    }

    /**
     * 백업 ZIP을 복원하고 `GSyncStore.resetForRestoredBackup()`을 호출해
     * 새 device_id 발급 및 원격 우선 복원 상태를 안전하게 설정한다.
     * 호출 전 기존 DB 연결을 닫고, 호출 후 DB를 다시 열어야 한다.
     */
    fun restoreBackupZip(zipFile: File, dataDir: File) {
        val canonicalRoot = dataDir.canonicalFile
        val dbFile = BookLifePaths.databaseFile(dataDir)
        val imagesDir = BookLifePaths.imagesRootDir(dataDir)

        // 기존 WAL/SHM 잔여 파일 제거
        File(dataDir, "bookline.db-wal").delete()
        File(dataDir, "bookline.db-shm").delete()

        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    val destFile = when {
                        name == "bookline.db" || name.endsWith("/bookline.db") -> dbFile
                        name.startsWith("images/") -> File(imagesDir, name.removePrefix("images/"))
                        else -> null
                    }
                    if (destFile != null) {
                        val canonicalDest = destFile.canonicalFile
                        require(canonicalDest.path.startsWith(canonicalRoot.path + File.separator) || canonicalDest == canonicalRoot) {
                            "Invalid zip entry path: $name"
                        }
                        canonicalDest.parentFile?.mkdirs()
                        FileOutputStream(canonicalDest).use { out -> zis.copyTo(out) }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        // 복원된 DB 스키마 보정 + 새 deviceId 발급
        BookLifeDatabase.open(dataDir).use { restoredDb ->
            GSyncStore(restoredDb.driver).resetForRestoredBackup()
        }
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { it.copyTo(zos) }
        zos.closeEntry()
    }

    // ==================== Text Style Card (PNG) ====================

    fun renderTextStyleCard(
        quote: String,
        footer: String,
        theme: TextCardTheme,
        sizePx: Int = 1080,
    ): BufferedImage {
        val image = BufferedImage(sizePx, sizePx, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

            g.paint = GradientPaint(0f, 0f, theme.bgTop, sizePx.toFloat(), sizePx.toFloat(), theme.bgBottom)
            g.fillRect(0, 0, sizePx, sizePx)

            // Decorative quote mark
            g.color = theme.accentColor
            g.font = Font(Font.SERIF, Font.BOLD, (sizePx * 0.08).toInt())
            g.drawString("“", (sizePx * 0.10).toInt(), (sizePx * 0.18).toInt())

            // Quote body wrapped
            val bodyFontSize = when {
                quote.length > 260 -> (sizePx * 0.032).toInt()
                quote.length > 140 -> (sizePx * 0.040).toInt()
                else -> (sizePx * 0.048).toInt()
            }
            g.color = theme.textColor
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, bodyFontSize)
            val fm = g.fontMetrics
            val maxWidth = (sizePx * 0.78).toInt()
            val lines = wrapText(quote.trim(), fm, maxWidth).take(14)
            val lineHeight = (fm.height * 1.45).toInt()
            val totalHeight = lines.size * lineHeight
            var y = ((sizePx - totalHeight) / 2).coerceAtLeast((sizePx * 0.24).toInt()) + fm.ascent
            val x = (sizePx * 0.11).toInt()
            for (line in lines) {
                g.drawString(line, x, y)
                y += lineHeight
            }

            // Footer
            if (footer.isNotBlank()) {
                g.color = theme.accentColor
                g.font = Font(Font.SANS_SERIF, Font.BOLD, (sizePx * 0.028).toInt())
                g.drawString("— $footer", x, (sizePx * 0.88).toInt())
            }
        } finally {
            g.dispose()
        }
        return image
    }

    fun saveTextStyleCardPng(quote: String, footer: String, theme: TextCardTheme, targetFile: File) {
        val img = renderTextStyleCard(quote, footer, theme)
        targetFile.parentFile?.mkdirs()
        ImageIO.write(img, "png", targetFile)
    }

    fun copyImageToClipboard(image: BufferedImage): Boolean = runCatching {
        val transferable = object : Transferable {
            override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)
            override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.imageFlavor
            override fun getTransferData(flavor: DataFlavor): Any {
                if (flavor != DataFlavor.imageFlavor) throw UnsupportedFlavorException(flavor)
                return image
            }
        }
        Toolkit.getDefaultToolkit().systemClipboard.setContents(transferable, null)
        true
    }.getOrDefault(false)

    private fun wrapText(text: String, fm: java.awt.FontMetrics, maxWidth: Int): List<String> {
        val out = mutableListOf<String>()
        for (paragraph in text.split('\n')) {
            if (paragraph.isBlank()) {
                out.add("")
                continue
            }
            val current = StringBuilder()
            for (ch in paragraph) {
                if (fm.stringWidth(current.toString() + ch) > maxWidth && current.isNotEmpty()) {
                    out.add(current.toString())
                    current.clear()
                }
                current.append(ch)
            }
            if (current.isNotEmpty()) out.add(current.toString())
        }
        return out
    }

    // ==================== Print-Ready HTML/PDF Export ====================

    fun exportBookNotesHtml(book: PostRecord, comments: List<CommentRecord>, outputFile: File) {
        val bookInfo = book.parsedBookInfo()
        val dateFmt = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault())
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\n", "<br/>")

        val html = buildString {
            append("<!DOCTYPE html><html lang='ko'><head><meta charset='utf-8'/>")
            append("<title>${esc(book.title)} - BookLife 독서 노트</title>")
            append("<style>")
            append("body{font-family:-apple-system,BlinkMacSystemFont,'Apple SD Gothic Neo',sans-serif;max-width:760px;margin:40px auto;padding:0 24px;color:#222;line-height:1.7;}")
            append("h1{margin-bottom:4px;} .meta{color:#666;font-size:14px;margin-bottom:24px;}")
            append(".note{border:1px solid #e5e5e5;border-radius:8px;padding:14px 16px;margin-bottom:14px;page-break-inside:avoid;}")
            append(".note-meta{font-size:12px;color:#888;margin-bottom:6px;}")
            append("@media print{body{margin:16px;}}")
            append("</style></head><body>")
            append("<h1>${esc(book.title)}</h1>")
            val meta = listOfNotNull(
                bookInfo?.bookItem?.author?.takeIf { it.isNotBlank() },
                bookInfo?.bookItem?.publisher?.takeIf { it.isNotBlank() },
                bookInfo?.bookItem?.pubdate?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (meta.isNotBlank()) append("<div class='meta'>${esc(meta)}</div>")
            append("<hr/>")
            comments.forEach { c ->
                val page = c.parsedBookNoteInfo()?.page ?: 0
                val head = buildList {
                    if (page > 0) add("p.$page")
                    add(dateFmt.format(Date(c.createdTime)))
                }.joinToString(" · ")
                append("<div class='note'><div class='note-meta'>${esc(head)}</div><div>${esc(c.text)}</div></div>")
            }
            append("</body></html>")
        }
        outputFile.parentFile?.mkdirs()
        outputFile.writeText(html, Charsets.UTF_8)
    }
}
