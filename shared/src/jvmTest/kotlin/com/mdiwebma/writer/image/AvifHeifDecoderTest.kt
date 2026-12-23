package com.mdiwebma.writer.image

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AvifHeifDecoderTest {

    private fun ftypHeader(brand: String): ByteArray {
        val brandBytes = brand.toByteArray(Charsets.US_ASCII)
        return byteArrayOf(
            0x00, 0x00, 0x00, 0x18,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            brandBytes[0], brandBytes[1], brandBytes[2], brandBytes[3],
        )
    }

    @Test
    fun detectsAvifAndHeifHeaders() {
        assertTrue(isAvifOrHeifHeader(ftypHeader("avif")))
        assertTrue(isAvifOrHeifHeader(ftypHeader("avis")))
        assertTrue(isAvifOrHeifHeader(ftypHeader("heic")))
        assertTrue(isAvifOrHeifHeader(ftypHeader("heix")))
        assertTrue(isAvifOrHeifHeader(ftypHeader("hevc")))
        assertTrue(isAvifOrHeifHeader(ftypHeader("mif1")))
        assertTrue(isAvifOrHeifHeader(ftypHeader("msf1")))
    }

    @Test
    fun ignoresNonAvifHeifHeaders() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01)
        val mp4 = ftypHeader("isom")
        val short = byteArrayOf(0x00, 0x01, 0x02)

        assertFalse(isAvifOrHeifHeader(png))
        assertFalse(isAvifOrHeifHeader(jpeg))
        assertFalse(isAvifOrHeifHeader(mp4))
        assertFalse(isAvifOrHeifHeader(short))
    }

    @Test
    fun buildsDeterministicSipsCacheKeys() {
        val bytes = "sample-avif-bytes".toByteArray()
        assertEquals(sipsCacheKeyForBytes(bytes), sipsCacheKeyForBytes(bytes))
        assertNotEquals(sipsCacheKeyForBytes(bytes), sipsCacheKeyForBytes("other-bytes".toByteArray()))

        val tmp = File.createTempFile("sips_key_test_", ".avif")
        try {
            tmp.writeBytes(bytes)
            assertEquals(sipsCacheKeyForFile(tmp), sipsCacheKeyForFile(tmp))
        } finally {
            tmp.delete()
        }
    }
}
