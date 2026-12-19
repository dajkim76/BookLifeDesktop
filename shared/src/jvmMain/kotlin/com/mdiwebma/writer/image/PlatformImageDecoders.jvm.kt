package com.mdiwebma.writer.image

import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.disk.DiskCache
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image as SkiaImage
import java.io.File
import java.nio.file.Files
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

internal class MacOsAvifHeifDecoder(
    private val result: SourceFetchResult,
    private val options: Options,
) : Decoder {

    override suspend fun decode(): DecodeResult? = withContext(Dispatchers.IO) {
        val sips = File("/usr/bin/sips")
        if (!sips.exists()) return@withContext null

        val existingFile = result.source.fileOrNull()?.toFile()
        var tempInput: File? = null
        val tempOutput = Files.createTempFile("coil_sips_out_", ".png").toFile()

        try {
            val inputFile = existingFile ?: run {
                val created = Files.createTempFile("coil_sips_in_", ".img").toFile()
                tempInput = created
                result.source.source().use { src ->
                    created.outputStream().use { out ->
                        out.write(src.readByteArray())
                    }
                }
                created
            }

            val targetWidth = options.size.width.pxOrElse { 0 }
            val targetHeight = options.size.height.pxOrElse { 0 }
            val maxTargetDim = maxOf(targetWidth, targetHeight)

            val cmd = buildList {
                add(sips.absolutePath)
                if (maxTargetDim in 64..2048) {
                    add("-Z")
                    add(maxTargetDim.toString())
                }
                add("-s")
                add("format")
                add("png")
                add(inputFile.absolutePath)
                add("--out")
                add(tempOutput.absolutePath)
            }

            val proc = ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start()

            val finished = proc.waitFor(15, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return@withContext null
            }
            if (proc.exitValue() != 0 || !tempOutput.exists() || tempOutput.length() == 0L) {
                return@withContext null
            }

            val pngBytes = tempOutput.readBytes()
            val skiaImage = SkiaImage.makeFromEncoded(pngBytes)
            val bitmap = Bitmap.makeFromImage(skiaImage)
            DecodeResult(
                image = bitmap.asImage(),
                isSampled = maxTargetDim in 64..2048,
            )
        } finally {
            tempInput?.delete()
            tempOutput.delete()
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
