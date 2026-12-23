package com.mdiwebma.writer.image

import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.disk.DiskCache
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.Scale
import coil3.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private val AVIF_HEIF_BRANDS = setOf(
    "avif", "avis",
    "heic", "heix", "hevc", "hevx",
    "heim", "heis", "hevm", "hevs",
    "mif1", "msf1",
)

private val AVIF_HEIF_MIMES = setOf(
    "image/avif",
    "image/heif",
    "image/heic",
    "image/heif-sequence",
    "image/heic-sequence",
)

internal fun isAvifOrHeifHeader(header: ByteArray): Boolean {
    if (header.size < 12) return false
    // ISO Base Media File Format: bytes 4..7 == "ftyp", bytes 8..11 == major brand
    if (header[4] != 'f'.code.toByte() ||
        header[5] != 't'.code.toByte() ||
        header[6] != 'y'.code.toByte() ||
        header[7] != 'p'.code.toByte()
    ) {
        return false
    }
    val brand = String(header, 8, 4, Charsets.US_ASCII).lowercase()
    return brand in AVIF_HEIF_BRANDS
}

internal fun sipsCacheKeyForFile(file: File): String =
    sha256Hex("file|${file.absolutePath}|${file.length()}|${file.lastModified()}".toByteArray(Charsets.UTF_8))

internal fun sipsCacheKeyForBytes(bytes: ByteArray): String =
    sha256Hex(bytes)

private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

private fun sipsCacheDir(): File {
    val userHome = System.getProperty("user.home").orEmpty()
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val dirName = System.getProperty("booklife.dataDirName")?.takeIf { it.isNotBlank() } ?: "BookLife"
    val cacheDir = when {
        os.contains("mac") && userHome.isNotBlank() -> File(userHome, "Library/Caches/$dirName/sips_cache")
        else -> File(System.getProperty("java.io.tmpdir"), "${dirName.lowercase()}_sips_cache")
    }
    if (!cacheDir.exists()) cacheDir.mkdirs()
    return cacheDir
}

private val sipsSemaphore = Semaphore(permits = 2)

internal class MacOsAvifHeifDecoder(
    private val result: SourceFetchResult,
    private val options: Options,
) : Decoder {

    override suspend fun decode(): DecodeResult? = withContext(Dispatchers.IO) {
        val sips = File("/usr/bin/sips")
        if (!sips.exists()) return@withContext null

        val existingFile = result.source.fileOrNull()?.toFile()
        var tempInput: File? = null
        var tempOutput: File? = null

        try {
            val cacheDir = sipsCacheDir()
            val rawBytes: ByteArray?
            val cacheFile: File
            if (existingFile != null) {
                rawBytes = null
                cacheFile = File(cacheDir, "${sipsCacheKeyForFile(existingFile)}.png")
                tryDecodeCachedPng(cacheFile)?.let { return@withContext it }
            } else {
                val bytes = result.source.source().use { it.readByteArray() }
                rawBytes = bytes
                cacheFile = File(cacheDir, "${sipsCacheKeyForBytes(bytes)}.png")
                tryDecodeCachedPng(cacheFile)?.let { return@withContext it }
            }

            val pngBytes = sipsSemaphore.withPermit {
                // 대기하는 동안 다른 코루틴이 이미 같은 파일을 변환해 둔 경우 캐시 재사용
                tryDecodeCachedPng(cacheFile)?.let { return@withContext it }

                val inputFile = existingFile ?: run {
                    val created = Files.createTempFile("coil_sips_in_", ".img").toFile()
                    tempInput = created
                    created.writeBytes(rawBytes!!)
                    created
                }

                val outTemp = Files.createTempFile(cacheDir.toPath(), "coil_sips_out_", ".png").toFile()
                tempOutput = outTemp

                val cmd = listOf(
                    sips.absolutePath,
                    "-s",
                    "format",
                    "png",
                    inputFile.absolutePath,
                    "--out",
                    outTemp.absolutePath,
                )

                val proc = ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .start()

                val finished = proc.waitFor(15, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    return@withPermit null
                }
                if (proc.exitValue() != 0 || !outTemp.exists() || outTemp.length() == 0L) {
                    return@withPermit null
                }

                val bytes = outTemp.readBytes()
                runCatching {
                    try {
                        Files.move(outTemp.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                    } catch (_: Exception) {
                        Files.move(outTemp.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    }
                }
                bytes
            } ?: return@withContext null

            decodeDownsampledBitmap(pngBytes)
        } finally {
            tempInput?.delete()
            tempOutput?.delete()
        }
    }

    private fun tryDecodeCachedPng(cacheFile: File): DecodeResult? {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return null
        return runCatching {
            decodeDownsampledBitmap(cacheFile.readBytes())
        }.onFailure {
            cacheFile.delete()
        }.getOrNull()
    }

    private fun decodeDownsampledBitmap(pngBytes: ByteArray): DecodeResult {
        val skiaImage = SkiaImage.makeFromEncoded(pngBytes)
        val srcW = skiaImage.width
        val srcH = skiaImage.height
        val reqW = options.size.width.pxOrElse { 0 }
        val reqH = options.size.height.pxOrElse { 0 }
        if (srcW <= 0 || srcH <= 0 || (reqW <= 0 && reqH <= 0)) {
            return DecodeResult(image = Bitmap.makeFromImage(skiaImage).asImage(), isSampled = false)
        }
        val scaleW = if (reqW > 0) reqW.toFloat() / srcW else Float.POSITIVE_INFINITY
        val scaleH = if (reqH > 0) reqH.toFloat() / srcH else Float.POSITIVE_INFINITY
        val scale = if (options.scale == Scale.FILL && scaleW.isFinite() && scaleH.isFinite()) {
            maxOf(scaleW, scaleH)
        } else {
            minOf(scaleW, scaleH)
        }
        if (!scale.isFinite() || scale >= 1f) {
            return DecodeResult(image = Bitmap.makeFromImage(skiaImage).asImage(), isSampled = false)
        }
        val dstW = (srcW * scale).toInt().coerceAtLeast(1)
        val dstH = (srcH * scale).toInt().coerceAtLeast(1)
        val surface = Surface.makeRasterN32Premul(dstW, dstH)
        try {
            surface.canvas.drawImageRect(
                image = skiaImage,
                src = Rect.makeWH(srcW.toFloat(), srcH.toFloat()),
                dst = Rect.makeWH(dstW.toFloat(), dstH.toFloat()),
                samplingMode = SamplingMode.LINEAR,
                paint = null,
                strict = false,
            )
            val resized = surface.makeImageSnapshot()
            try {
                return DecodeResult(
                    image = Bitmap.makeFromImage(resized).asImage(),
                    isSampled = true,
                )
            } finally {
                resized.close()
            }
        } finally {
            surface.close()
            skiaImage.close()
        }
    }

    class Factory : Decoder.Factory {
        override fun create(
            result: SourceFetchResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder? {
            if (!isMacOs()) return null
            val mimeMatch = result.mimeType?.lowercase() in AVIF_HEIF_MIMES
            val headerMatch = runCatching {
                val peek = result.source.source().peek()
                if (peek.request(12)) {
                    val buf = ByteArray(12)
                    peek.readFully(buf)
                    isAvifOrHeifHeader(buf)
                } else {
                    false
                }
            }.getOrDefault(false)

            if (!mimeMatch && !headerMatch) return null
            return MacOsAvifHeifDecoder(result, options)
        }

        private fun isMacOs(): Boolean =
            System.getProperty("os.name").orEmpty().lowercase().contains("mac")
    }
}

actual fun platformAvifHeifDecoderFactory(): Decoder.Factory? = MacOsAvifHeifDecoder.Factory()

actual fun platformImageDiskCache(): DiskCache? {
    val userHome = System.getProperty("user.home").orEmpty()
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val dirName = System.getProperty("booklife.dataDirName")?.takeIf { it.isNotBlank() } ?: "BookLife"
    val cacheDir = when {
        os.contains("mac") && userHome.isNotBlank() -> File(userHome, "Library/Caches/$dirName/coil_cache")
        else -> File(System.getProperty("java.io.tmpdir"), "${dirName.lowercase()}_coil_cache")
    }
    if (!cacheDir.exists()) cacheDir.mkdirs()
    return DiskCache.Builder()
        .directory(cacheDir.toOkioPath())
        .maxSizeBytes(512L * 1024 * 1024)
        .build()
}
