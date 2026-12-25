package com.mdiwebma.booklife.data

import com.mdiwebma.gsync.engine.SyncEngine
import com.mdiwebma.gsync.sql.GSyncStore
import com.mdiwebma.writer.editor.renderBookLineMarkdownToHtml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
import java.util.Base64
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

data class BookExportLabels(
    val lang: String = "en",
    val pageTitle: (bookTitle: String) -> String = { "$it - BookLife Reading Notes" },
    val isbn: String = "ISBN",
    val readState: String = "Status",
    val readStateValue: (String) -> String = { state ->
        when (state) {
            BookLifeConst.READ_STATE_READING -> "Reading"
            BookLifeConst.READ_STATE_DONE -> "Completed"
            BookLifeConst.READ_STATE_READY -> "Want to Read"
            BookLifeConst.READ_STATE_STOP -> "Stopped"
            else -> "No Status"
        }
    },
    val rating: String = "Rating",
    val page: String = "Page",
    val readTime: String = "Reading Time",
    val readMinutes: (Int) -> String = { "$it min" },
    val category: String = "Category",
    val tag: String = "Tag",
    val link: String = "Link",
    val bookMemo: String = "Book Memo",
    val bookNotes: (Int) -> String = { "Book Notes ($it)" },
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

    /**
     * 백그라운드/수동 동기화의 WAL 쓰기·임시 파일과 경합하지 않도록 `SyncEngine.processLock`을 획득한 뒤
     * IO 스레드에서 백업 ZIP을 생성한다.
     */
    suspend fun exportBackupZipLocked(db: BookLifeDatabase, dataDir: File, targetZipFile: File) {
        withContext(Dispatchers.IO) {
            SyncEngine.processLock.withLock {
                exportBackupZip(db, dataDir, targetZipFile)
            }
        }
    }

    /**
     * 동기화 작업과 DB 파일 교체가 겹치지 않도록 `SyncEngine.processLock` 안에서 백업 ZIP을 복원한다.
     */
    suspend fun restoreBackupZipLocked(zipFile: File, dataDir: File) {
        withContext(Dispatchers.IO) {
            SyncEngine.processLock.withLock {
                restoreBackupZip(zipFile, dataDir)
            }
        }
    }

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

    fun exportBookNotesHtml(
        book: PostRecord,
        comments: List<CommentRecord>,
        outputFile: File,
        imagesRootDir: File? = null,
        categoryName: String? = null,
        bookshelfNames: List<String> = emptyList(),
        labels: BookExportLabels = BookExportLabels(
            lang = Locale.getDefault().language.ifBlank { "en" },
        ),
    ) {
        val bookInfo = book.parsedBookInfo()
        val bookItem = bookInfo?.bookItem
        val dateFmt = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault())
        val displayTitle = bookItem?.title?.takeIf { it.isNotBlank() } ?: book.title

        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\n", "<br/>")

        fun escAttr(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

        fun cleanDescription(raw: String): String = raw
            .replace(Regex("<[^>]+>"), "")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .trim()

        val resolveImageSrc: (String) -> String = { rawUrl ->
            val trimmed = rawUrl.trim()
            when {
                trimmed.isEmpty() -> trimmed
                trimmed.startsWith("data:", ignoreCase = true) ||
                    trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("file://", ignoreCase = true) -> {
                    val file = runCatching { File(java.net.URI(trimmed)) }.getOrNull()
                    if (file != null) fileToDataUri(file) ?: trimmed else trimmed
                }
                imagesRootDir != null -> {
                    val file = BookLifeConst.resolvePostImageFile(imagesRootDir, book.type, book.id, trimmed)
                    fileToDataUri(file) ?: trimmed
                }
                else -> trimmed
            }
        }

        val coverSrc = imagesRootDir
            ?.let { BookLifeConst.resolveBookCoverFile(it, book.id) }
            ?.let(::fileToDataUri)
            ?: bookItem?.image?.trim()?.takeIf { it.isNotBlank() }

        val resolvedCategory = categoryName?.takeIf { it.isNotBlank() }
            ?: bookInfo?.category?.takeIf { it.isNotBlank() }
        val description = cleanDescription(bookItem?.description.orEmpty())
        val tagText = book.tag.trim()
        val readState = book.readState()
        val hasReadState = readState in BookLifeConst.ALL_READ_STATES

        val html = buildString {
            append("<!DOCTYPE html><html lang='${escAttr(labels.lang)}'><head><meta charset='utf-8'/>")
            append("<title>${esc(labels.pageTitle(displayTitle))}</title>")
            append("<style>")
            append("body{font-family:-apple-system,BlinkMacSystemFont,'Apple SD Gothic Neo',sans-serif;max-width:780px;margin:40px auto;padding:0 24px;color:#222;line-height:1.7;background:#fff;}")
            append(".book-header{display:flex;gap:20px;align-items:flex-start;margin-bottom:20px;}")
            append(".book-cover{width:130px;max-width:130px;flex-shrink:0;border-radius:8px;box-shadow:0 2px 10px rgba(0,0,0,0.12);}")
            append(".book-details{flex:1;min-width:0;}")
            append("h1{margin:0 0 6px;font-size:24px;line-height:1.3;}")
            append(".meta{color:#555;font-size:14px;margin-bottom:6px;}")
            append(".meta-grid{display:grid;grid-template-columns:auto 1fr;gap:4px 12px;font-size:13px;color:#444;margin-top:10px;}")
            append(".meta-label{color:#888;white-space:nowrap;}")
            append(".book-link{color:#1565c0;text-decoration:none;word-break:break-all;}")
            append(".book-desc{margin-top:14px;padding:12px 14px;background:#f7f7f9;border-radius:8px;font-size:13px;color:#444;line-height:1.65;}")
            append(".book-tags{margin-top:10px;font-size:13px;color:#1565c0;}")
            append("h2{font-size:18px;margin:24px 0 12px;}")
            append(".book-memo,.note{border:1px solid #e5e5e5;border-radius:8px;padding:14px 16px;margin-bottom:14px;page-break-inside:avoid;}")
            append(".book-memo{background:#fafafa;}")
            append(".note-meta{font-size:12px;color:#888;margin-bottom:8px;}")
            append(".note-image{display:block;max-width:100%;height:auto;border-radius:6px;margin-top:10px;}")
            append(".md-p{margin:0 0 8px;} .md-p:last-child{margin-bottom:0;}")
            append(".md-spacer{height:8px;}")
            append(".md-h1{font-size:22px;margin:14px 0 6px;} .md-h2{font-size:19px;margin:12px 0 6px;} .md-h3{font-size:16px;margin:10px 0 4px;} .md-h4,.md-h5,.md-h6{font-size:15px;margin:8px 0 4px;}")
            append(".md-blockquote{margin:8px 0;padding:6px 12px;border-left:3px solid #cbd5e1;background:#f8fafc;color:#475569;border-radius:0 4px 4px 0;}")
            append(".md-bq-2{border-left-width:5px;} .md-bq-3{border-left-width:7px;}")
            append(".md-ul,.md-ol{margin:6px 0;padding-left:22px;} .md-checkbox-list{margin:6px 0;}")
            append(".md-checkbox-item{display:flex;align-items:baseline;gap:6px;margin:2px 0;} .md-checkbox-checked{text-decoration:line-through;color:#888;}")
            append(".md-inline-code{background:#f1f5f9;padding:1px 5px;border-radius:4px;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:0.9em;}")
            append(".md-code-block{background:#f8fafc;border:1px solid #e2e8f0;border-radius:6px;padding:10px 12px;overflow-x:auto;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:13px;line-height:1.5;}")
            append(".md-highlight{background:#fff59d;padding:0 2px;border-radius:2px;}")
            append(".md-custom-style{padding:0 2px;border-radius:3px;}")
            append(".md-table{border-collapse:collapse;width:100%;margin:8px 0;font-size:13px;}")
            append(".md-table th,.md-table td{border:1px solid #d1d5db;padding:6px 8px;text-align:left;vertical-align:top;}")
            append(".md-table th{background:#f3f4f6;font-weight:600;}")
            append(".md-hr{border:none;border-top:1px solid #e5e5e5;margin:12px 0;}")
            append(".md-image-wrap{margin:8px 0;} .md-image-wrap img{display:block;}")
            append(".md-footnotes{margin-top:12px;font-size:12px;color:#666;}")
            append("@media print{body{margin:16px;} .book-cover{box-shadow:none;}}")
            append("</style></head><body>")

            append("<div class='book-header'>")
            if (!coverSrc.isNullOrBlank()) {
                append("<img class='book-cover' src='${escAttr(coverSrc)}' alt='${escAttr(displayTitle)}'/>")
            }
            append("<div class='book-details'>")
            append("<h1>${esc(displayTitle)}</h1>")
            val metaLine = listOfNotNull(
                bookItem?.author?.takeIf { it.isNotBlank() },
                bookItem?.publisher?.takeIf { it.isNotBlank() },
                bookItem?.pubdate?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (metaLine.isNotBlank()) append("<div class='meta'>${esc(metaLine)}</div>")

            val infoRows = buildList {
                bookItem?.isbn?.takeIf { it.isNotBlank() }?.let { add(labels.isbn to it) }
                if (hasReadState) add(labels.readState to labels.readStateValue(readState))
                if (book.rating > 0) {
                    val full = book.rating / 2
                    val half = if (book.rating % 2 == 1) "½" else ""
                    add(labels.rating to "${"★".repeat(full)}$half (${String.format(Locale.US, "%.1f", book.rating / 2.0)} / 5.0)")
                }
                if ((bookInfo?.page ?: 0) > 0) {
                    val pageText = if (bookInfo!!.upToPage > 0) {
                        "${bookInfo.upToPage} / ${bookInfo.page}p"
                    } else {
                        "${bookInfo.page}p"
                    }
                    add(labels.page to pageText)
                }
                if ((bookInfo?.readMinutes ?: 0) > 0) add(labels.readTime to labels.readMinutes(bookInfo!!.readMinutes))
                resolvedCategory?.let { add(labels.category to it) }
                if (bookshelfNames.isNotEmpty()) add(labels.tag to bookshelfNames.joinToString(", "))
                bookItem?.link?.trim()?.takeIf { it.isNotBlank() }?.let { add(labels.link to it) }
            }
            if (infoRows.isNotEmpty()) {
                append("<div class='meta-grid'>")
                infoRows.forEach { (label, value) ->
                    append("<span class='meta-label'>${esc(label)}</span>")
                    if (label == labels.link && (value.startsWith("http://", true) || value.startsWith("https://", true))) {
                        append("<a class='book-link' href='${escAttr(value)}' target='_blank' rel='noopener noreferrer'>${esc(value)}</a>")
                    } else {
                        append("<span>${esc(value)}</span>")
                    }
                }
                append("</div>")
            }
            if (tagText.isNotBlank()) {
                append("<div class='book-tags'>")
                append(esc(tagText.split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" ") { "#$it" }))
                append("</div>")
            }
            append("</div></div>")

            if (description.isNotBlank()) {
                append("<div class='book-desc'>${esc(description)}</div>")
            }

            if (book.text.isNotBlank()) {
                append("<h2>${esc(labels.bookMemo)}</h2>")
                append("<div class='book-memo'>")
                append(renderBookLineMarkdownToHtml(book.text, imageSrcResolver = resolveImageSrc))
                append("</div>")
            }

            append("<hr class='md-hr'/>")
            if (comments.isNotEmpty()) {
                append("<h2>${esc(labels.bookNotes(comments.size))}</h2>")
                comments.forEach { c ->
                    val noteInfo = c.parsedBookNoteInfo()
                    val page = noteInfo?.page ?: 0
                    val head = buildList {
                        if (page > 0) add("p.$page")
                        add(dateFmt.format(Date(c.createdTime)))
                    }.joinToString(" · ")
                    append("<div class='note'><div class='note-meta'>${esc(head)}</div>")
                    if (c.text.isNotBlank()) {
                        append("<div class='note-content'>")
                        append(renderBookLineMarkdownToHtml(c.text, imageSrcResolver = resolveImageSrc))
                        append("</div>")
                    }
                    val attachedFilename = noteInfo?.filename?.takeIf { it.isNotBlank() }
                    if (attachedFilename != null && imagesRootDir != null) {
                        val imgFile = BookLifeConst.resolvePostImageFile(imagesRootDir, book.type, book.id, attachedFilename)
                        val dataUri = fileToDataUri(imgFile)
                        if (dataUri != null) {
                            append("<img class='note-image' src='${escAttr(dataUri)}' alt='${escAttr(attachedFilename)}'/>")
                        }
                    }
                    append("</div>")
                }
            }
            append("</body></html>")
        }
        outputFile.parentFile?.mkdirs()
        outputFile.writeText(html, Charsets.UTF_8)
    }

    internal fun fileToDataUri(file: File): String? {
        if (!file.exists() || !file.isFile) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        val mime = detectImageMimeType(file, bytes)
        val encoded = Base64.getEncoder().encodeToString(bytes)
        return "data:$mime;base64,$encoded"
    }

    internal fun detectImageMimeType(file: File, bytes: ByteArray): String {
        if (bytes.size >= 12 &&
            bytes[4] == 'f'.code.toByte() &&
            bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() &&
            bytes[7] == 'p'.code.toByte()
        ) {
            val brand = String(bytes, 8, 4, Charsets.US_ASCII)
            when (brand) {
                "avif", "avis" -> return "image/avif"
                "heic", "heix", "hevc", "hevx", "msf1" -> return "image/heic"
                "mif1" -> {
                    val ext = file.extension.lowercase(Locale.US)
                    return if (ext == "heic" || ext == "heif") "image/heic" else "image/avif"
                }
            }
        }
        if (bytes.size >= 3 &&
            (bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xD8 &&
            (bytes[2].toInt() and 0xFF) == 0xFF
        ) {
            return "image/jpeg"
        }
        if (bytes.size >= 8 &&
            (bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() &&
            bytes[3] == 'G'.code.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return "image/png"
        }
        if (bytes.size >= 6) {
            val header = String(bytes, 0, 6, Charsets.US_ASCII)
            if (header == "GIF87a" || header == "GIF89a") return "image/gif"
        }
        if (bytes.size >= 12 &&
            String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
        ) {
            return "image/webp"
        }
        if (bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()) {
            return "image/bmp"
        }
        val textPrefix = String(bytes, 0, minOf(bytes.size, 256), Charsets.UTF_8).trimStart()
        if (textPrefix.startsWith("<svg", ignoreCase = true) ||
            (textPrefix.startsWith("<?xml", ignoreCase = true) && textPrefix.contains("<svg", ignoreCase = true))
        ) {
            return "image/svg+xml"
        }
        return when (file.extension.lowercase(Locale.US)) {
            "avif" -> "image/avif"
            "heic", "heif" -> "image/heic"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "svg" -> "image/svg+xml"
            else -> "application/octet-stream"
        }
    }
}
